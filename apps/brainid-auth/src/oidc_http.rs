use std::collections::{BTreeMap, BTreeSet};
use std::sync::Arc;

use async_trait::async_trait;
use axum::Json;
use axum::body::Bytes;
use axum::extract::State;
use axum::http::{HeaderMap, HeaderValue, Method, StatusCode, Uri, header};
use axum::response::{IntoResponse, Response};
use base64::Engine;
use base64::engine::general_purpose::{STANDARD, URL_SAFE, URL_SAFE_NO_PAD};
use brainid_core::web;
use brainid_protocol_hosting::consent::{
    ConsentGateOutcome, ConsentGateRequest, ConsentProtocol, ConsentService, ResumeRequest,
    enforce_consent_gate,
};
use brainid_protocol_oidc::authorization::{
    AuthorizationRequest, OAuth2Authorization, STATE_ATTRIBUTE,
};
use brainid_protocol_oidc::client::{RegisteredClient, RegisteredClientRepository};
use brainid_protocol_oidc::constants::{
    AUTHORIZATION_REQUEST_ERROR_URI, LOGOUT_VALIDATION_ERROR_URI, OIDC_ERROR_URI,
    TOKEN_REQUEST_ERROR_URI, client_authentication_methods, grant_types, parameter_names, scopes,
};
use brainid_protocol_oidc::error::{
    ImplicitAuthorizationError, ImplicitProviderError, OAuth2Error, OidcError, error_codes,
};
use brainid_protocol_oidc::introspection::introspect_token;
use brainid_protocol_oidc::logout::{LogoutProvider, LogoutRequest};
use brainid_protocol_oidc::principal::{
    AuthenticationDetails, FactorAuthority, PrincipalAuthentication, SessionRegistry, UserPrincipal,
};
use brainid_protocol_oidc::providers::{
    AuthorizationCodeAuthenticationProvider, ImplicitRequestAuthenticationProvider,
    RefreshTokenAuthenticationProvider, ResourceOwnerPasswordAuthenticationProvider,
    TokenRevocationProvider,
};
use brainid_protocol_oidc::request::{
    AccessTokenAuthentication, AuthorizationCodeGrantRequest, ClientPrincipal,
    ImplicitAuthenticationResult, ImplicitRequestToken, OAuth2ErrorResponse,
    RefreshTokenGrantRequest, TokenEndpointResponse, TokenRevocationRequest,
};
use brainid_protocol_oidc::responses::{
    authorization_code_success_redirect, authorization_error_redirect, implicit_success_redirect,
};
use brainid_protocol_oidc::services::{
    AuthorizationConsentService, AuthorizationService, OAuth2AuthorizationConsent,
};
use brainid_protocol_oidc::token::{OAuth2AuthorizationCode, TokenType};
use brainid_protocol_oidc::token_generation::{ExchangeLock, TokenGenerator};
use brainid_protocol_oidc::token_generation::{PasswordAuthenticationError, PasswordAuthenticator};
use brainid_protocol_oidc::validation::{
    ImplicitRequestConverter, ImplicitRequestValidator, PasswordGrantConverter, RequestParameters,
    has_text, is_loopback_address, validate_pkce_authorization_request,
    validate_pkce_token_request,
};
use brainid_support::constant::FIRST_PARTY_APP_ID_PREFIX;
use brainid_support::exception::BrainIdException;
use brainid_support::security::savedredirect::SavedRedirect;
use brainid_support::security::userdetails::UserType;
use chrono::{DateTime, Utc};
use serde_json::Value;
use sqlx::PgPool;

use crate::audit::{AppSsoAudit, publish_app_sso_success};
use crate::oidc::{InternalJwkSource, LogoutTokenDispatch, SigningMaterial};
use crate::oidc_device::DeviceAuthorizationStore;
use crate::password::Argon2PasswordEncoder;
use crate::ports::{PasswordEncoder, SessionRevocation};
use crate::token_generator::JwtTokenGenerator;

pub const SESSION_AUTHENTICATION_ATTRIBUTE: &str = "brainid.auth.authentication";
pub const BRAINID_SAVED_REQUEST_ATTRIBUTE: &str = "BRAINID_SECURITY_SAVED_REQUEST";
pub const CLIENT_IP_HEADER: &str = "x-brainid-client-ip";
const IMPLICIT_REQUEST_ATTRIBUTE: &str = "implicit_request";
const CLIENT_ASSERTION_MAX_LIFETIME_SECONDS: i64 = 300;
const CLIENT_ASSERTION_SKEW_SECONDS: i64 = 60;
const CLIENT_ASSERTION_REPLAY_PREFIX: &str = "brainid:auth:client_assertion:v1:";
const CLIENT_ASSERTION_MEMORY_MAX_ENTRIES: usize = 10_000;

static CLIENT_ASSERTION_MEMORY_REPLAY: std::sync::OnceLock<
    std::sync::Mutex<BTreeMap<String, i64>>,
> = std::sync::OnceLock::new();

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SessionAuthentication {
    pub user_id: String,
    pub username: String,
    pub need_change_password: bool,
    pub authenticated_at: Option<DateTime<Utc>>,
    pub applications: Vec<String>,
    pub authorities: Vec<String>,
    pub provider_type: Option<String>,
}

impl SessionAuthentication {
    pub fn factor_authorities(&self, issued_at: DateTime<Utc>) -> Vec<FactorAuthority> {
        let authorities: Vec<FactorAuthority> = self
            .authorities
            .iter()
            .filter(|authority| authority.starts_with("FACTOR_"))
            .map(|authority| FactorAuthority::from_authority(authority.clone(), Some(issued_at)))
            .collect();
        if authorities.is_empty() {
            vec![FactorAuthority::password(Some(issued_at))]
        } else {
            authorities
        }
    }
}

#[async_trait]
pub trait OidcSessions: Send + Sync {
    async fn authentication(
        &self,
        session_id: &str,
    ) -> Result<Option<SessionAuthentication>, BrainIdException>;

    async fn save_saved_request(
        &self,
        session_id: &str,
        saved: &SavedRedirect,
    ) -> Result<(), BrainIdException>;

    async fn remove_saved_request(&self, session_id: &str) -> Result<(), BrainIdException>;

    async fn remove_session(&self, session_id: &str) -> Result<(), BrainIdException>;

    async fn touch_last_access(&self, session_id: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait OidcUserLookup: Send + Sync {
    async fn find_user_principal(
        &self,
        user_id: &str,
    ) -> Result<Option<UserPrincipal>, BrainIdException>;
}

#[async_trait]
pub trait OidcPasswordAuthenticator: Send + Sync {
    async fn authenticate_password(
        &self,
        username: &str,
        password: &str,
    ) -> Result<PrincipalAuthentication, PasswordAuthenticationError>;

    async fn authenticate_password_from(
        &self,
        username: &str,
        password: &str,
        _client_ip: Option<&str>,
    ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
        self.authenticate_password(username, password).await
    }
}

#[derive(Clone)]
pub struct OidcState {
    pub issuer: String,
    pub auth_login_url: String,
    pub jwk_source: Arc<InternalJwkSource>,
    pub clients: Arc<dyn RegisteredClientRepository>,
    pub authorizations: Arc<dyn AuthorizationService>,
    pub consents: Arc<dyn AuthorizationConsentService>,
    pub exchange_lock: Arc<dyn ExchangeLock>,
    pub session_registry: Arc<dyn SessionRegistry>,
    pub sessions: Arc<dyn OidcSessions>,
    pub users: Arc<dyn OidcUserLookup>,
    pub back_channel_logout: Option<Arc<dyn LogoutTokenDispatch>>,
    pub session_revoked:
        Option<Arc<dyn brainid_core::security::session_termination::SessionRevokedNotifier>>,

    pub authorization_endpoint: String,
    pub password_authenticator: Option<Arc<dyn OidcPasswordAuthenticator>>,
    pub app_access: Option<Arc<dyn crate::oidc_app::AppAccessChecker>>,

    pub device_authorizations: Option<Arc<dyn DeviceAuthorizationStore>>,

    pub device_verification_uri: String,

    pub app_scoped: bool,

    pub id_token_time_to_live: Option<chrono::Duration>,

    pub app_config: Option<brainid_application_oidc::OidcProtocolConfig>,

    pub pool: Option<sqlx::PgPool>,

    pub redis: Option<redis::aio::ConnectionManager>,

    pub auth_public_base_url: String,

    pub unified_consent: Option<Arc<dyn ConsentService>>,

    pub audit: Option<brainid_audit::runtime::AuditRuntime>,
}

#[derive(Debug, Clone)]
struct AuthorizeRequest {
    client: RegisteredClient,
    redirect_uri: String,
    scopes: BTreeSet<String>,
    state: Option<String>,
    authorization_uri: String,
    additional_parameters: BTreeMap<String, Value>,
    prompt_none: bool,
    prompt_consent: bool,
    prompt_login: bool,
    prompt_select_account: bool,
    max_age: Option<i64>,
}

#[derive(Debug)]
struct AuthorizeFailure {
    error: OAuth2Error,
    redirect_uri: Option<String>,
    state: Option<String>,
}

enum FlowError {
    Authorize(AuthorizeFailure),
    OAuth(OAuth2Error),
    Internal,
}

enum AuthorizeOutcome {
    Redirect(String),
    ConsentPage(String),
    ImplicitConsentRedirect(String),
}

struct LogoutSuccess {
    redirect: String,
    should_logout_session: bool,
    session_id: Option<String>,
}

pub fn session_id_from_headers(headers: &HeaderMap) -> Option<String> {
    let cookie = headers.get(header::COOKIE)?.to_str().ok()?;
    let value = web::cookie_value(cookie, web::SESSION_COOKIE_NAME)?;
    web::parse_session_cookie(&value)
}

fn csrf_cookie(headers: &HeaderMap) -> Option<String> {
    let cookie_header = headers.get(header::COOKIE)?.to_str().ok()?;
    web::cookie_value(cookie_header, web::CSRF_COOKIE_NAME).filter(|value| !value.is_empty())
}

pub(crate) fn csrf_form_token(headers: &HeaderMap) -> Option<String> {
    let cookie = csrf_cookie(headers)?;
    let random = brainid_support::crypto::random_bytes(cookie.len());
    let masked: Vec<u8> = cookie
        .as_bytes()
        .iter()
        .zip(random.iter())
        .map(|(left, right)| left ^ right)
        .collect();
    let mut combined = random;
    combined.extend(masked);
    Some(URL_SAFE_NO_PAD.encode(combined))
}

fn decode_csrf_parameter(value: &str, expected_len: usize) -> Option<String> {
    let encoded = value.trim_end_matches('=');
    let bytes = URL_SAFE_NO_PAD.decode(encoded).ok()?;
    if expected_len == 0 || bytes.len() != expected_len * 2 {
        return None;
    }
    let (random, masked) = bytes.split_at(expected_len);
    let decoded: Vec<u8> = random
        .iter()
        .zip(masked)
        .map(|(left, right)| left ^ right)
        .collect();
    String::from_utf8(decoded).ok()
}

pub(crate) fn csrf_request_valid(headers: &HeaderMap, params: &RequestParameters) -> bool {
    let Some(expected) = csrf_cookie(headers) else {
        return false;
    };
    if let Some(value) = headers.get(brainid_core::csrf::CSRF_HEADER_NAME) {
        return value.to_str().ok().is_some_and(|value| {
            has_text(value)
                && brainid_support::crypto::constant_time_equals(
                    expected.as_bytes(),
                    value.as_bytes(),
                )
        });
    }
    let Some(actual) = params.get_first(brainid_core::csrf::CSRF_PARAMETER_NAME) else {
        return false;
    };
    decode_csrf_parameter(actual, expected.len()).is_some_and(|value| {
        brainid_support::crypto::constant_time_equals(expected.as_bytes(), value.as_bytes())
    })
}

pub(crate) fn authorization_header(headers: &HeaderMap) -> Option<String> {
    headers
        .get(header::AUTHORIZATION)
        .and_then(|value| value.to_str().ok())
        .map(str::to_string)
}

fn bearer_token(headers: &HeaderMap) -> Option<String> {
    let header = authorization_header(headers)?;
    let (scheme, token) = header.trim().split_once(' ')?;
    if !scheme.eq_ignore_ascii_case("Bearer") {
        return None;
    }
    let token = token.trim();
    if token.is_empty() {
        None
    } else {
        Some(token.to_string())
    }
}

pub(crate) fn no_store(response: &mut Response) {
    response
        .headers_mut()
        .insert(header::CACHE_CONTROL, HeaderValue::from_static("no-store"));
    response
        .headers_mut()
        .insert(header::PRAGMA, HeaderValue::from_static("no-cache"));
}

pub(crate) fn redirect(location: &str) -> Response {
    match HeaderValue::from_str(location) {
        Ok(value) => {
            let mut response = Response::new(axum::body::Body::empty());
            *response.status_mut() = StatusCode::FOUND;
            response.headers_mut().insert(header::LOCATION, value);
            response
        }
        Err(_) => oauth_error(&OAuth2Error::new(error_codes::SERVER_ERROR)),
    }
}

pub(crate) fn html_response(html: String) -> Response {
    let mut response = Response::new(axum::body::Body::from(html));
    response.headers_mut().insert(
        header::CONTENT_TYPE,
        HeaderValue::from_static("text/html; charset=utf-8"),
    );
    response
}

pub(crate) fn oauth_error(error: &OAuth2Error) -> Response {
    oauth_error_with_status(StatusCode::BAD_REQUEST, error)
}

pub(crate) fn oauth_error_with_status(status: StatusCode, error: &OAuth2Error) -> Response {
    let body = OAuth2ErrorResponse::from_error(error);
    let mut response = (status, Json(body)).into_response();
    no_store(&mut response);
    response
}

pub(crate) fn internal_error_response() -> Response {
    oauth_error_with_status(
        StatusCode::INTERNAL_SERVER_ERROR,
        &OAuth2Error::new(error_codes::SERVER_ERROR),
    )
}

fn oidc_error_response(error: OidcError) -> Response {
    match error {
        OidcError::OAuth(error) => oauth_error(&error),
        OidcError::Internal(message) => {
            tracing::error!(%message, "{}", brainid_support::i18n::Messages::get0("log.auth.oidc.internal_error"));
            internal_error_response()
        }
    }
}

pub(crate) fn client_auth_failure(error: &OAuth2Error) -> Response {
    let status = if error.error_code == error_codes::INVALID_CLIENT {
        StatusCode::UNAUTHORIZED
    } else {
        StatusCode::BAD_REQUEST
    };
    oauth_error_with_status(status, error)
}

fn authorize_failure_response(failure: AuthorizeFailure) -> Response {
    match failure.redirect_uri.as_deref() {
        Some(redirect_uri) => match authorization_error_redirect(
            redirect_uri,
            &failure.error,
            failure.state.as_deref(),
        ) {
            Ok(location) => redirect(&location),
            Err(error) => oauth_error(&error),
        },
        None => oauth_error(&failure.error),
    }
}

fn invalid_client() -> OAuth2Error {
    OAuth2Error::new(error_codes::INVALID_CLIENT)
}

fn form_decode(value: &str) -> String {
    let replaced = value.replace('+', " ");
    urlencoding::decode(&replaced)
        .map(|decoded| decoded.into_owned())
        .unwrap_or(replaced)
}

fn verify_client_secret(
    client: &RegisteredClient,
    method: &str,
    presented: &str,
    _noop: bool,
) -> Result<(), OAuth2Error> {
    if !client.has_authentication_method(method) {
        return Err(invalid_client());
    }
    if let Some(expires_at) = client.client_secret_expires_at
        && expires_at <= Utc::now()
    {
        return Err(invalid_client());
    }
    let stored = client
        .client_secret
        .as_deref()
        .filter(|value| has_text(value))
        .ok_or_else(invalid_client)?;
    if let Some((hash, _)) = brainid_support::crypto::parse_client_secret_envelope(stored) {
        if Argon2PasswordEncoder.matches(presented, hash) {
            return Ok(());
        }
        return Err(invalid_client());
    }
    let encoded_hash = stored.starts_with("$argon2")
        || stored.starts_with("{argon2}")
        || stored.starts_with("{bcrypt}")
        || stored.starts_with("{pbkdf2}");
    let matches = if encoded_hash {
        // Argon2id (or legacy password-hash encodings) are verified through the password encoder
        // for every client scope; the legacy plaintext path is never used for hashed secrets.
        Argon2PasswordEncoder.matches(presented, stored)
    } else {
        // Legacy plaintext rows: compare fixed-length SHA-256 digests in constant time so a
        // mismatched secret length cannot be distinguished by an early return.
        let presented_digest = brainid_support::crypto::sha256(presented.as_bytes());
        let stored_digest = brainid_support::crypto::sha256(stored.as_bytes());
        brainid_support::crypto::constant_time_equals(&presented_digest, &stored_digest)
    };
    if !matches {
        return Err(invalid_client());
    }
    Ok(())
}

fn resolve_client_secret_plaintext(pool: Option<&PgPool>, stored: &str) -> Option<String> {
    let Some((_, encrypted)) = brainid_support::crypto::parse_client_secret_envelope(stored) else {
        return Some(stored.to_string());
    };
    let pool = pool?.clone();
    let encrypted = encrypted.to_string();
    let handle = tokio::runtime::Handle::try_current().ok()?;
    handle.block_on(async move {
        let key = crate::infra::effective_aes_key(&pool).await.ok()??;
        brainid_support::crypto::decrypt_at_rest(&encrypted, Some(&key)).ok()
    })
}

/// Best-effort upgrade of a legacy plaintext client secret after successful authentication.
fn upgrade_legacy_client_secret(
    pool: Option<&PgPool>,
    client: &RegisteredClient,
    presented: &str,
    stored: &str,
) {
    if stored.trim().is_empty() || brainid_support::crypto::is_client_secret_envelope(stored) {
        return;
    }
    let Some(pool) = pool.cloned() else {
        return;
    };
    let Ok(handle) = tokio::runtime::Handle::try_current() else {
        return;
    };
    let Ok(hash) = Argon2PasswordEncoder.encode(presented) else {
        return;
    };
    let client_row_id = client.id.clone();
    let presented = presented.to_string();
    let stored = stored.to_string();
    handle.block_on(async move {
        let Ok(Some(key)) = crate::infra::effective_aes_key(&pool).await else {
            return;
        };
        let Ok(encrypted) = brainid_support::crypto::encrypt_at_rest(&presented, Some(&key)) else {
            return;
        };
        let envelope = brainid_support::crypto::encode_client_secret_envelope(&hash, &encrypted);
        let _ = sqlx::query(
            "UPDATE brainid_app SET client_secret = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND client_secret = $3",
        )
        .bind(&client_row_id)
        .bind(&envelope)
        .bind(&stored)
        .execute(&pool)
        .await;
    });
}

#[cfg(test)]
pub(crate) fn authenticate_client(
    clients: &Arc<dyn RegisteredClientRepository>,
    authorization: Option<&str>,
    params: &RequestParameters,
    app_scoped: bool,
) -> Result<ClientPrincipal, OAuth2Error> {
    authenticate_client_with(clients, authorization, params, app_scoped, &[], None, None)
}

const JWT_CLIENT_ASSERTION_TYPE: &str = "urn:ietf:params:oauth:client-assertion-type:jwt-bearer";

fn client_assertion_audiences(state: &OidcState) -> Vec<String> {
    let issuer = state.issuer.trim_end_matches('/').to_string();
    let mut audiences = vec![issuer.clone()];
    if state.app_scoped {
        use brainid_communal::constant::protocol_constants::oidc_endpoint_constants as endpoint;
        let app_code = state
            .app_config
            .as_ref()
            .map(|config| config.app_code.as_str())
            .unwrap_or_default();
        for path in [
            endpoint::TOKEN_ENDPOINT,
            endpoint::TOKEN_INTROSPECTION_ENDPOINT,
            endpoint::TOKEN_REVOCATION_ENDPOINT,
        ] {
            audiences.push(format!("{issuer}{}", path.replace("{appCode}", app_code)));
        }
    } else {
        for path in [
            "/oauth2/token",
            "/oauth2/introspect",
            "/oauth2/revoke",
            "/oauth2/par",
        ] {
            audiences.push(format!("{issuer}{path}"));
        }
    }
    audiences
}

pub(crate) fn authenticate_client_for_state(
    state: &OidcState,
    authorization: Option<&str>,
    params: &RequestParameters,
) -> Result<ClientPrincipal, OAuth2Error> {
    authenticate_client_with(
        &state.clients,
        authorization,
        params,
        state.app_scoped,
        &client_assertion_audiences(state),
        state.redis.as_ref(),
        state.pool.as_ref(),
    )
}

#[derive(Clone, Copy)]
enum HmacHash {
    Sha256,
    Sha384,
    Sha512,
}

impl HmacHash {
    fn from_jws_algorithm(algorithm: &str) -> Option<Self> {
        match algorithm {
            "HS256" => Some(Self::Sha256),
            "HS384" => Some(Self::Sha384),
            "HS512" => Some(Self::Sha512),
            _ => None,
        }
    }
}

fn decode_jwt_json(part: &str) -> Option<Value> {
    let bytes = URL_SAFE_NO_PAD.decode(part).ok()?;
    serde_json::from_slice(&bytes).ok()
}

fn audience_matches(claim: Option<&Value>, audiences: &[String]) -> bool {
    match claim {
        Some(Value::String(value)) => audiences.iter().any(|audience| audience == value),
        Some(Value::Array(values)) => values
            .iter()
            .filter_map(Value::as_str)
            .any(|value| audiences.iter().any(|audience| audience == value)),
        _ => false,
    }
}

fn authenticate_jwt_client_assertion(
    clients: &Arc<dyn RegisteredClientRepository>,
    params: &RequestParameters,
    audiences: &[String],
    redis: Option<&redis::aio::ConnectionManager>,
    pool: Option<&PgPool>,
) -> Result<ClientPrincipal, OAuth2Error> {
    if params.len(parameter_names::CLIENT_ASSERTION_TYPE) != 1
        || params.len(parameter_names::CLIENT_ASSERTION) != 1
    {
        return Err(OAuth2Error::new(error_codes::INVALID_REQUEST));
    }
    let client_id = params
        .get_first(parameter_names::CLIENT_ID)
        .filter(|value| has_text(value))
        .ok_or_else(|| OAuth2Error::new(error_codes::INVALID_REQUEST))?;
    if params.len(parameter_names::CLIENT_ID) != 1 {
        return Err(OAuth2Error::new(error_codes::INVALID_REQUEST));
    }
    let client = clients
        .find_by_client_id(client_id)
        .map_err(|_| invalid_client())?
        .ok_or_else(invalid_client)?;
    if !client.has_authentication_method(client_authentication_methods::CLIENT_SECRET_JWT) {
        return Err(invalid_client());
    }
    let algorithm = client
        .client_settings
        .token_endpoint_authentication_signing_algorithm
        .as_deref()
        .ok_or_else(invalid_client)?;
    let Some(hash) = HmacHash::from_jws_algorithm(algorithm) else {
        return Err(invalid_client());
    };
    let stored_secret = client
        .client_secret
        .as_deref()
        .filter(|value| has_text(value))
        .ok_or_else(invalid_client)?;
    let secret = resolve_client_secret_plaintext(pool, stored_secret).ok_or_else(invalid_client)?;
    if let Some(expires_at) = client.client_secret_expires_at
        && Utc::now() > expires_at
    {
        return Err(invalid_client());
    }
    let assertion = params
        .get_first(parameter_names::CLIENT_ASSERTION)
        .unwrap_or_default();
    let mut segments = assertion.split('.');
    let (Some(encoded_header), Some(encoded_payload), Some(encoded_signature), None) = (
        segments.next(),
        segments.next(),
        segments.next(),
        segments.next(),
    ) else {
        return Err(invalid_client());
    };
    let header = decode_jwt_json(encoded_header).ok_or_else(invalid_client)?;
    if header.get("alg").and_then(Value::as_str) != Some(algorithm) {
        return Err(invalid_client());
    }
    let signature = URL_SAFE_NO_PAD
        .decode(encoded_signature)
        .map_err(|_| invalid_client())?;
    let signing_input = format!("{encoded_header}.{encoded_payload}");
    let expected = match hash {
        HmacHash::Sha256 => {
            brainid_support::crypto::hmac_sha256(secret.as_bytes(), signing_input.as_bytes())
        }
        HmacHash::Sha384 => {
            brainid_support::crypto::hmac_sha384(secret.as_bytes(), signing_input.as_bytes())
        }
        HmacHash::Sha512 => {
            brainid_support::crypto::hmac_sha512(secret.as_bytes(), signing_input.as_bytes())
        }
    }
    .map_err(|_| invalid_client())?;
    if !brainid_support::crypto::constant_time_equals(&signature, &expected) {
        return Err(invalid_client());
    }
    let claims = decode_jwt_json(encoded_payload).ok_or_else(invalid_client)?;
    if claims.get("iss").and_then(Value::as_str) != Some(client_id)
        || claims.get("sub").and_then(Value::as_str) != Some(client_id)
        || !audience_matches(claims.get("aud"), audiences)
    {
        return Err(invalid_client());
    }
    let exp = claims
        .get("exp")
        .and_then(|value| {
            value
                .as_i64()
                .or_else(|| value.as_f64().map(|number| number as i64))
        })
        .ok_or_else(invalid_client)?;
    let iat = claims
        .get("iat")
        .and_then(|value| {
            value
                .as_i64()
                .or_else(|| value.as_f64().map(|number| number as i64))
        })
        .ok_or_else(invalid_client)?;
    let jti = claims
        .get("jti")
        .and_then(Value::as_str)
        .filter(|value| has_text(value) && value.len() <= 256)
        .ok_or_else(invalid_client)?;
    let now = Utc::now().timestamp();
    if now > exp.saturating_add(CLIENT_ASSERTION_SKEW_SECONDS) {
        return Err(invalid_client());
    }
    if iat > now.saturating_add(CLIENT_ASSERTION_SKEW_SECONDS) {
        return Err(invalid_client());
    }
    if exp <= iat || exp.saturating_sub(iat) > CLIENT_ASSERTION_MAX_LIFETIME_SECONDS {
        return Err(invalid_client());
    }
    if let Some(nbf) = claims.get("nbf").and_then(Value::as_i64)
        && now + CLIENT_ASSERTION_SKEW_SECONDS < nbf
    {
        return Err(invalid_client());
    }
    enforce_client_assertion_replay(redis, client_id, jti, exp, now)?;
    upgrade_legacy_client_secret(pool, &client, &secret, stored_secret);
    Ok(ClientPrincipal::authenticated(
        client,
        client_authentication_methods::CLIENT_SECRET_JWT,
    ))
}

fn enforce_client_assertion_replay(
    redis: Option<&redis::aio::ConnectionManager>,
    client_id: &str,
    jti: &str,
    exp: i64,
    now: i64,
) -> Result<(), OAuth2Error> {
    let replay_key = format!("{CLIENT_ASSERTION_REPLAY_PREFIX}{client_id}:{jti}");
    let ttl = exp
        .saturating_add(CLIENT_ASSERTION_SKEW_SECONDS)
        .saturating_sub(now);
    if ttl <= 0 {
        return Err(invalid_client());
    }
    if let Some(connection) = redis {
        let mut connection = connection.clone();
        let key = replay_key.clone();
        let result = tokio::runtime::Handle::current().block_on(async move {
            let acquired: Result<Option<String>, redis::RedisError> = redis::cmd("SET")
                .arg(&key)
                .arg("1")
                .arg("NX")
                .arg("EX")
                .arg(ttl as u64)
                .query_async(&mut connection)
                .await;
            acquired
        });
        match result {
            Ok(Some(_)) => Ok(()),
            Ok(None) => Err(invalid_client()),
            Err(error) => {
                tracing::warn!(
                    %error,
                    "{}",
                    brainid_support::i18n::Messages::get0(
                        "log.auth.client_assertion.replay_check_failed"
                    )
                );
                Err(invalid_client())
            }
        }
    } else {
        let expires_at = exp.saturating_add(CLIENT_ASSERTION_SKEW_SECONDS);
        let mut replay = CLIENT_ASSERTION_MEMORY_REPLAY
            .get_or_init(|| std::sync::Mutex::new(BTreeMap::new()))
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner());
        replay.retain(|_, expires| *expires > now);
        if replay.contains_key(&replay_key) {
            return Err(invalid_client());
        }
        if replay.len() >= CLIENT_ASSERTION_MEMORY_MAX_ENTRIES {
            return Err(invalid_client());
        }
        replay.insert(replay_key, expires_at);
        Ok(())
    }
}

fn authenticate_client_with(
    clients: &Arc<dyn RegisteredClientRepository>,
    authorization: Option<&str>,
    params: &RequestParameters,
    app_scoped: bool,
    audiences: &[String],
    redis: Option<&redis::aio::ConnectionManager>,
    pool: Option<&PgPool>,
) -> Result<ClientPrincipal, OAuth2Error> {
    if params
        .get_first(parameter_names::CLIENT_ASSERTION_TYPE)
        .is_some()
        && params
            .get_first(parameter_names::CLIENT_ASSERTION)
            .is_some()
    {
        if params.len(parameter_names::CLIENT_ASSERTION_TYPE) != 1 {
            return Err(OAuth2Error::new(error_codes::INVALID_REQUEST));
        }
        if params
            .get_first(parameter_names::CLIENT_ASSERTION_TYPE)
            .is_some_and(|value| value == JWT_CLIENT_ASSERTION_TYPE)
        {
            return authenticate_jwt_client_assertion(clients, params, audiences, redis, pool);
        }
    }
    if let Some(header_value) = authorization.filter(|value| has_text(value)) {
        let (scheme, value) = header_value
            .trim()
            .split_once(' ')
            .ok_or_else(invalid_client)?;
        if !scheme.eq_ignore_ascii_case("Basic") {
            return Err(invalid_client());
        }
        let decoded = STANDARD
            .decode(value.trim())
            .map_err(|_| invalid_client())?;
        let decoded = String::from_utf8(decoded).map_err(|_| invalid_client())?;
        let (client_id, client_secret) = decoded.split_once(':').ok_or_else(invalid_client)?;
        let client_id = form_decode(client_id);
        let client_secret = form_decode(client_secret);
        let client = clients
            .find_by_client_id(&client_id)
            .map_err(|_| invalid_client())?
            .ok_or_else(invalid_client)?;
        verify_client_secret(
            &client,
            client_authentication_methods::CLIENT_SECRET_BASIC,
            &client_secret,
            app_scoped,
        )?;
        if let Some(stored) = client.client_secret.as_deref() {
            upgrade_legacy_client_secret(pool, &client, &client_secret, stored);
        }
        return Ok(ClientPrincipal::authenticated(
            client,
            client_authentication_methods::CLIENT_SECRET_BASIC,
        ));
    }
    let client_id = params
        .get_first(parameter_names::CLIENT_ID)
        .filter(|value| has_text(value))
        .ok_or_else(invalid_client)?;
    let client = clients
        .find_by_client_id(client_id)
        .map_err(|_| invalid_client())?
        .ok_or_else(invalid_client)?;
    if let Some(client_secret) = params
        .get_first(parameter_names::CLIENT_SECRET)
        .filter(|value| has_text(value))
    {
        verify_client_secret(
            &client,
            client_authentication_methods::CLIENT_SECRET_POST,
            client_secret,
            app_scoped,
        )?;
        if let Some(stored) = client.client_secret.as_deref() {
            upgrade_legacy_client_secret(pool, &client, client_secret, stored);
        }
        return Ok(ClientPrincipal::authenticated(
            client,
            client_authentication_methods::CLIENT_SECRET_POST,
        ));
    }
    if client.has_authentication_method(client_authentication_methods::NONE) {
        return Ok(ClientPrincipal::authenticated(
            client,
            client_authentication_methods::NONE,
        ));
    }
    Err(invalid_client())
}

pub(crate) fn single_param(
    params: &RequestParameters,
    name: &str,
    error_uri: &str,
) -> Result<Option<String>, OAuth2Error> {
    let Some(value) = params.get_first(name) else {
        return Ok(None);
    };
    if has_text(value) && params.len(name) != 1 {
        return Err(OAuth2Error::parameter(
            error_codes::INVALID_REQUEST,
            name,
            Some(error_uri),
        ));
    }
    if !has_text(value) {
        return Ok(None);
    }
    Ok(Some(value.to_string()))
}

pub(crate) fn required_param(
    params: &RequestParameters,
    name: &str,
    error_uri: &str,
) -> Result<String, OAuth2Error> {
    single_param(params, name, error_uri)?
        .ok_or_else(|| OAuth2Error::parameter(error_codes::INVALID_REQUEST, name, Some(error_uri)))
}

fn converter_failure(code: &str, parameter: &str, uri: &str) -> AuthorizeFailure {
    AuthorizeFailure {
        error: OAuth2Error::parameter(code, parameter, Some(uri)),
        redirect_uri: None,
        state: None,
    }
}

fn provider_failure(
    client: &RegisteredClient,
    requested_redirect: Option<&str>,
    state: Option<&str>,
    error: OAuth2Error,
) -> AuthorizeFailure {
    let redirect_uri = requested_redirect
        .filter(|uri| has_text(uri))
        .map(str::to_string)
        .or_else(|| client.redirect_uris.iter().next().cloned());
    AuthorizeFailure {
        error,
        redirect_uri,
        state: state.map(str::to_string),
    }
}

fn redirect_uri_matches(client: &RegisteredClient, requested: &str) -> bool {
    let Ok(requested_url) = url::Url::parse(requested) else {
        return false;
    };
    if requested_url.fragment().is_some() {
        return false;
    }
    let host = requested_url.host_str().unwrap_or_default();
    if !is_loopback_address(host) {
        return client.redirect_uris.contains(requested);
    }
    client.redirect_uris.iter().any(|registered| {
        let Ok(mut registered_url) = url::Url::parse(registered) else {
            return false;
        };
        registered_url.set_port(requested_url.port()).is_ok() && registered_url == requested_url
    })
}

fn parse_max_age(params: &RequestParameters) -> Result<Option<i64>, OAuth2Error> {
    let invalid = || {
        OAuth2Error::parameter(
            error_codes::INVALID_REQUEST,
            "max_age",
            Some(AUTHORIZATION_REQUEST_ERROR_URI),
        )
    };
    if params.len("max_age") == 0 {
        return Ok(None);
    }
    if params.len("max_age") != 1 {
        return Err(invalid());
    }
    let value = params.get_first("max_age").ok_or_else(invalid)?;
    if value.is_empty()
        || value.starts_with('-')
        || !value.bytes().all(|byte| byte.is_ascii_digit())
    {
        return Err(invalid());
    }
    value
        .parse::<i64>()
        .ok()
        .filter(|seconds| *seconds >= 0)
        .map(Some)
        .ok_or_else(invalid)
}

fn validate_authorize_request(
    state: &OidcState,
    params: &RequestParameters,
    authorization_uri: &str,
) -> Result<AuthorizeRequest, AuthorizeFailure> {
    let response_type = required_param(
        params,
        parameter_names::RESPONSE_TYPE,
        AUTHORIZATION_REQUEST_ERROR_URI,
    )
    .map_err(|error| AuthorizeFailure {
        error,
        redirect_uri: None,
        state: None,
    })?;
    if response_type != "code" {
        return Err(converter_failure(
            error_codes::UNSUPPORTED_RESPONSE_TYPE,
            parameter_names::RESPONSE_TYPE,
            AUTHORIZATION_REQUEST_ERROR_URI,
        ));
    }
    let client_id = required_param(
        params,
        parameter_names::CLIENT_ID,
        AUTHORIZATION_REQUEST_ERROR_URI,
    )
    .map_err(|error| AuthorizeFailure {
        error,
        redirect_uri: None,
        state: None,
    })?;
    let redirect_uri = single_param(
        params,
        parameter_names::REDIRECT_URI,
        AUTHORIZATION_REQUEST_ERROR_URI,
    )
    .map_err(|error| AuthorizeFailure {
        error,
        redirect_uri: None,
        state: None,
    })?;
    let scope = single_param(
        params,
        parameter_names::SCOPE,
        AUTHORIZATION_REQUEST_ERROR_URI,
    )
    .map_err(|error| AuthorizeFailure {
        error,
        redirect_uri: None,
        state: None,
    })?;
    let original_state = single_param(
        params,
        parameter_names::STATE,
        AUTHORIZATION_REQUEST_ERROR_URI,
    )
    .map_err(|error| AuthorizeFailure {
        error,
        redirect_uri: None,
        state: None,
    })?;
    single_param(
        params,
        parameter_names::CODE_CHALLENGE,
        brainid_protocol_oidc::constants::PKCE_ERROR_URI,
    )
    .map_err(|error| AuthorizeFailure {
        error,
        redirect_uri: None,
        state: None,
    })?;
    single_param(
        params,
        parameter_names::CODE_CHALLENGE_METHOD,
        brainid_protocol_oidc::constants::PKCE_ERROR_URI,
    )
    .map_err(|error| AuthorizeFailure {
        error,
        redirect_uri: None,
        state: None,
    })?;
    let scopes: BTreeSet<String> = scope
        .unwrap_or_default()
        .split_whitespace()
        .map(str::to_string)
        .collect();
    let prompt = if scopes.contains(scopes::OPENID) {
        single_param(params, "prompt", AUTHORIZATION_REQUEST_ERROR_URI).map_err(|error| {
            AuthorizeFailure {
                error,
                redirect_uri: None,
                state: None,
            }
        })?
    } else {
        None
    };
    let mut additional_parameters = BTreeMap::new();
    for (name, values) in params.iter() {
        if matches!(
            name.as_str(),
            parameter_names::RESPONSE_TYPE
                | parameter_names::CLIENT_ID
                | parameter_names::REDIRECT_URI
                | parameter_names::SCOPE
                | parameter_names::STATE
        ) {
            continue;
        }
        let value = if values.len() == 1 {
            Value::String(values[0].clone())
        } else {
            Value::Array(values.iter().cloned().map(Value::String).collect())
        };
        additional_parameters.insert(name.clone(), value);
    }
    let client = state
        .clients
        .find_by_client_id(&client_id)
        .map_err(|_| AuthorizeFailure {
            error: OAuth2Error::new(error_codes::SERVER_ERROR),
            redirect_uri: None,
            state: None,
        })?
        .ok_or_else(|| {
            converter_failure(
                error_codes::INVALID_REQUEST,
                parameter_names::CLIENT_ID,
                AUTHORIZATION_REQUEST_ERROR_URI,
            )
        })?;
    if !client.has_grant_type(grant_types::AUTHORIZATION_CODE) {
        return Err(converter_failure(
            error_codes::UNAUTHORIZED_CLIENT,
            parameter_names::CLIENT_ID,
            AUTHORIZATION_REQUEST_ERROR_URI,
        ));
    }
    let fail = |error: OAuth2Error| {
        provider_failure(
            &client,
            redirect_uri.as_deref(),
            original_state.as_deref(),
            error,
        )
    };
    if let Some(requested_redirect) = redirect_uri.as_deref().filter(|uri| has_text(uri)) {
        if !redirect_uri_matches(&client, requested_redirect) {
            return Err(converter_failure(
                error_codes::INVALID_REQUEST,
                parameter_names::REDIRECT_URI,
                AUTHORIZATION_REQUEST_ERROR_URI,
            ));
        }
    } else if scopes.contains(scopes::OPENID) || client.redirect_uris.len() != 1 {
        return Err(converter_failure(
            error_codes::INVALID_REQUEST,
            parameter_names::REDIRECT_URI,
            AUTHORIZATION_REQUEST_ERROR_URI,
        ));
    }
    if !scopes.is_subset(&client.scopes) {
        return Err(fail(OAuth2Error::parameter(
            error_codes::INVALID_SCOPE,
            parameter_names::SCOPE,
            Some(AUTHORIZATION_REQUEST_ERROR_URI),
        )));
    }
    validate_pkce_authorization_request(&client, &additional_parameters).map_err(fail)?;
    let max_age = parse_max_age(params).map_err(|error| AuthorizeFailure {
        error,
        redirect_uri: None,
        state: None,
    })?;
    let prompt_values: BTreeSet<&str> = prompt
        .as_deref()
        .unwrap_or_default()
        .split_whitespace()
        .collect();
    if scopes.contains(scopes::OPENID)
        && prompt_values.contains("none")
        && (prompt_values.contains("login")
            || prompt_values.contains("consent")
            || prompt_values.contains("select_account"))
    {
        return Err(fail(OAuth2Error::parameter(
            error_codes::INVALID_REQUEST,
            "prompt",
            Some(AUTHORIZATION_REQUEST_ERROR_URI),
        )));
    }
    let final_redirect_uri = redirect_uri
        .filter(|uri| has_text(uri))
        .or_else(|| client.redirect_uris.iter().next().cloned())
        .ok_or_else(|| {
            converter_failure(
                error_codes::INVALID_REQUEST,
                parameter_names::REDIRECT_URI,
                AUTHORIZATION_REQUEST_ERROR_URI,
            )
        })?;
    Ok(AuthorizeRequest {
        client,
        redirect_uri: final_redirect_uri,
        scopes,
        state: original_state,
        authorization_uri: authorization_uri.to_string(),
        additional_parameters,
        prompt_none: prompt_values.contains("none"),
        prompt_consent: prompt_values.contains("consent"),
        prompt_login: prompt_values.contains("login"),
        prompt_select_account: prompt_values.contains("select_account"),
        max_age,
    })
}

fn build_authorization_request(
    request: &AuthorizeRequest,
    scopes: &BTreeSet<String>,
) -> AuthorizationRequest {
    AuthorizationRequest {
        client_id: request.client.client_id.clone(),
        redirect_uri: Some(request.redirect_uri.clone()),
        scopes: scopes.clone(),
        state: request.state.clone(),
        authorization_uri: Some(request.authorization_uri.clone()),
        additional_parameters: request.additional_parameters.clone(),
    }
}

fn issue_code(
    state: &OidcState,
    request: &AuthorizeRequest,
    principal: &PrincipalAuthentication,
    scopes: &BTreeSet<String>,
    now: DateTime<Utc>,
) -> Result<String, FlowError> {
    let code_value = URL_SAFE_NO_PAD.encode(brainid_support::crypto::random_bytes(96));
    let expires_at = now
        + request
            .client
            .token_settings
            .authorization_code_time_to_live;
    let authorization_code =
        OAuth2AuthorizationCode::new(code_value.clone(), Some(now), Some(expires_at));
    let authorization_request = build_authorization_request(request, scopes);
    let authorization = OAuth2Authorization::new(
        &request.client.id,
        principal.name(),
        grant_types::AUTHORIZATION_CODE,
        scopes.clone(),
    )
    .with_authorization_request(&authorization_request)
    .map_err(|_| FlowError::Internal)?
    .with_principal_authentication(principal)
    .map_err(|_| FlowError::Internal)?
    .with_authorization_code(authorization_code);
    state
        .authorizations
        .save(&authorization)
        .map_err(|_| FlowError::Internal)?;
    Ok(code_value)
}

fn unified_consent_active(state: &OidcState) -> bool {
    state.app_scoped && state.unified_consent.is_some()
}

fn oidc_consent_app_ids(state: &OidcState, client: &RegisteredClient) -> (String, String) {
    match state.app_config.as_ref() {
        Some(config) => (config.app_id.clone(), config.app_code.clone()),
        None => (client.id.clone(), client.client_id.clone()),
    }
}

#[allow(clippy::too_many_arguments)]
async fn enforce_unified_consent(
    state: &OidcState,
    method: &Method,
    uri: &Uri,
    headers: &HeaderMap,
    body: &Bytes,
    app_id: &str,
    app_code: &str,
    scopes: &BTreeSet<String>,
    user_id: &str,
    redirect_uri: Option<&str>,
    oidc_state: Option<&str>,
    prompt_none: bool,
    force_consent: bool,
) -> Result<ConsentGateOutcome, Response> {
    let Some(service) = state.unified_consent.as_deref() else {
        return Ok(ConsentGateOutcome::Proceed);
    };
    let requested_scopes: Vec<String> = scopes.iter().cloned().collect();
    let content_type = headers
        .get(header::CONTENT_TYPE)
        .and_then(|value| value.to_str().ok());
    let resume = ResumeRequest::from_parts(method, uri.path(), uri.query(), content_type, body);
    enforce_consent_gate(
        service,
        ConsentGateRequest {
            app_id,
            app_code,
            protocol: ConsentProtocol::Oidc,
            scopes: &requested_scopes,
            user_id,
            resume,
            redirect_uri: redirect_uri.map(str::to_string),
            state: oidc_state.map(str::to_string),
            prompt_none,
            force_consent,
            auth_public_base_url: &state.auth_public_base_url,
        },
    )
    .await
    .map_err(|error| crate::error::exception_response(&error))
}

fn consent_required(
    client: &RegisteredClient,
    scopes: &BTreeSet<String>,
    consent: Option<&OAuth2AuthorizationConsent>,
) -> bool {
    if !client.client_settings.require_authorization_consent {
        return false;
    }
    if scopes.len() == 1 && scopes.contains(scopes::OPENID) {
        return false;
    }
    !consent.is_some_and(|consent| consent.scopes.is_superset(scopes))
}

fn issue_authorization(
    state: &OidcState,
    request: AuthorizeRequest,
    principal: PrincipalAuthentication,
    now: DateTime<Utc>,
) -> Result<AuthorizeOutcome, FlowError> {
    if !unified_consent_active(state) {
        let current_consent = state
            .consents
            .find_by_id(&request.client.id, principal.name())
            .map_err(|_| FlowError::Internal)?;
        if request.prompt_consent
            || consent_required(&request.client, &request.scopes, current_consent.as_ref())
        {
            if request.prompt_none {
                return Err(FlowError::Authorize(AuthorizeFailure {
                    error: OAuth2Error::parameter(
                        "consent_required",
                        "prompt",
                        Some(AUTHORIZATION_REQUEST_ERROR_URI),
                    ),
                    redirect_uri: Some(request.redirect_uri.clone()),
                    state: request.state.clone(),
                }));
            }
            let consent_state = URL_SAFE.encode(brainid_support::crypto::random_bytes(32));
            let authorization_request = build_authorization_request(&request, &request.scopes);
            let mut authorization = OAuth2Authorization::new(
                &request.client.id,
                principal.name(),
                grant_types::AUTHORIZATION_CODE,
                BTreeSet::new(),
            )
            .with_authorization_request(&authorization_request)
            .map_err(|_| FlowError::Internal)?
            .with_principal_authentication(&principal)
            .map_err(|_| FlowError::Internal)?;
            authorization.set_attribute(STATE_ATTRIBUTE, consent_state.clone());
            state
                .authorizations
                .save(&authorization)
                .map_err(|_| FlowError::Internal)?;
            let previously = if request.prompt_consent {
                None
            } else {
                current_consent.as_ref().map(|consent| &consent.scopes)
            };
            let html = render_consent_page(
                &request.client.client_id,
                principal.name(),
                &request.scopes,
                previously,
                &consent_state,
                &endpoint_path(&state.authorization_endpoint),
            );
            return Ok(AuthorizeOutcome::ConsentPage(html));
        }
    }
    let code = issue_code(state, &request, &principal, &request.scopes, now)?;
    let location = authorization_code_success_redirect(
        &request.redirect_uri,
        Some(&code),
        request.state.as_deref(),
    )
    .map_err(FlowError::OAuth)?;
    Ok(AuthorizeOutcome::Redirect(location))
}

pub(crate) fn escape_html(value: &str) -> String {
    value
        .replace('&', "&amp;")
        .replace('<', "&lt;")
        .replace('>', "&gt;")
        .replace('"', "&quot;")
        .replace('\'', "&#39;")
}

fn render_consent_page(
    client_id: &str,
    principal_name: &str,
    requested_scopes: &BTreeSet<String>,
    previously_authorized: Option<&BTreeSet<String>>,
    state: &str,
    action: &str,
) -> String {
    let client_id = escape_html(client_id);
    let principal_name = escape_html(principal_name);
    let state = escape_html(state);
    let action = escape_html(action);
    let previously = previously_authorized.cloned().unwrap_or_default();
    let mut checkboxes = String::new();
    for scope in requested_scopes {
        if scope == scopes::OPENID || previously.contains(scope) {
            continue;
        }
        let scope = escape_html(scope);
        checkboxes.push_str(&format!(
            "<div><input type=\"checkbox\" name=\"scope\" value=\"{scope}\" id=\"{scope}\"><label for=\"{scope}\">{scope}</label></div>"
        ));
    }
    let mut previous = String::new();
    for scope in requested_scopes
        .iter()
        .filter(|scope| previously.contains(*scope))
    {
        let scope = escape_html(scope);
        previous.push_str(&format!("<div>{scope} (granted)</div>"));
    }
    format!(
        concat!(
            "<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\">",
            "<title>Consent required</title></head><body>",
            "<h1>Consent required</h1>",
            "<p>{client_id} wants to access your account {principal_name}</p>",
            "{previous}",
            "<form method=\"post\" action=\"{action}\">",
            "<input type=\"hidden\" name=\"client_id\" value=\"{client_id}\">",
            "<input type=\"hidden\" name=\"state\" value=\"{state}\">",
            "{checkboxes}",
            "<button type=\"submit\">Submit Consent</button>",
            "</form></body></html>"
        ),
        client_id = client_id,
        principal_name = principal_name,
        previous = previous,
        state = state,
        action = action,
        checkboxes = checkboxes,
    )
}

fn endpoint_path(url: &str) -> String {
    url::Url::parse(url)
        .map(|parsed| parsed.path().to_string())
        .unwrap_or_else(|_| url.to_string())
}

pub(crate) fn authorize_parameters(
    method: &Method,
    query: Option<&str>,
    body: &Bytes,
) -> RequestParameters {
    let mut params = RequestParameters::new();
    if method == Method::POST {
        if let Ok(body) = std::str::from_utf8(body) {
            for (name, value) in url::form_urlencoded::parse(body.as_bytes()) {
                params.add(name.into_owned(), value.into_owned());
            }
        }
        if let Some(query) = query {
            for (name, value) in url::form_urlencoded::parse(query.as_bytes()) {
                params.add(name.into_owned(), value.into_owned());
            }
        }
    } else if let Some(query) = query {
        params = RequestParameters::from_query(query);
    }
    params
}

fn saved_request(state: &OidcState, method: &Method, params: &RequestParameters) -> SavedRedirect {
    let action = state.authorization_endpoint.clone();
    if method == Method::GET {
        let pairs: Vec<(String, String)> = params
            .iter()
            .flat_map(|(name, values)| {
                let name = name.clone();
                values
                    .iter()
                    .map(move |value| (name.clone(), value.clone()))
                    .collect::<Vec<_>>()
            })
            .collect();
        let query = url::form_urlencoded::Serializer::new(String::new())
            .extend_pairs(pairs)
            .finish();
        SavedRedirect {
            action: Some(action),
            raw_query: if query.is_empty() { None } else { Some(query) },
            method: "GET".to_string(),
            parameters: Vec::new(),
        }
    } else {
        let parameters = params
            .iter()
            .filter_map(|(name, values)| {
                values.first().map(|value| {
                    brainid_support::security::savedredirect::Parameter::new(
                        name.clone(),
                        value.clone(),
                    )
                })
            })
            .collect();
        SavedRedirect {
            action: Some(action),
            raw_query: None,
            method: method.as_str().to_string(),
            parameters,
        }
    }
}

fn ensure_session(existing: Option<String>) -> (String, bool) {
    match existing {
        Some(session_id) => (session_id, false),
        None => (uuid::Uuid::new_v4().to_string(), true),
    }
}

const OIDC_REAUTH_MARKER_ATTRIBUTE: &str = "brainid.oidc.reauth_requested_at";

async fn reauth_marker_get(state: &OidcState, session_id: &str) -> Result<Option<String>, ()> {
    let Some(redis) = state.redis.as_ref() else {
        return Err(());
    };
    let store = crate::infra::RedisSessionStore::new(redis.clone());
    let value =
        crate::ports::SessionAttributes::get(&store, session_id, OIDC_REAUTH_MARKER_ATTRIBUTE)
            .await
            .map_err(|_| ())?;
    match value {
        None => Ok(None),
        Some(value) => value.as_str().map(str::to_string).map(Some).ok_or(()),
    }
}

async fn reauth_marker_set(state: &OidcState, session_id: &str, value: &str) -> Result<(), ()> {
    let Some(redis) = state.redis.as_ref() else {
        return Err(());
    };
    let store = crate::infra::RedisSessionStore::new(redis.clone());
    crate::ports::SessionAttributes::set(
        &store,
        session_id,
        OIDC_REAUTH_MARKER_ATTRIBUTE,
        Value::String(value.to_string()),
    )
    .await
    .map_err(|_| ())
}

async fn reauth_marker_remove(state: &OidcState, session_id: &str) -> Result<(), ()> {
    let Some(redis) = state.redis.as_ref() else {
        return Err(());
    };
    let store = crate::infra::RedisSessionStore::new(redis.clone());
    crate::ports::SessionAttributes::remove(&store, session_id, OIDC_REAUTH_MARKER_ATTRIBUTE)
        .await
        .map_err(|_| ())
}

enum ForcedReauthOutcome {
    LoginRedirect(Response),
    LoginRequiredError,
}

struct ReauthConditions {
    requires_login_prompt: bool,
    max_age: Option<i64>,
    prompt_none: bool,
    authenticated_at: Option<DateTime<Utc>>,
}

async fn enforce_forced_reauthentication(
    state: &OidcState,
    existing_session: Option<String>,
    conditions: &ReauthConditions,
    saved: &SavedRedirect,
    now: DateTime<Utc>,
) -> Result<Option<ForcedReauthOutcome>, ()> {
    if !conditions.requires_login_prompt && conditions.max_age.is_none() {
        return Ok(None);
    }
    let (session_id, _) = ensure_session(existing_session);
    if let Some(marker) = reauth_marker_get(state, &session_id).await? {
        let prior = if marker.is_empty() {
            None
        } else {
            Some(
                DateTime::parse_from_rfc3339(&marker)
                    .map_err(|_| ())?
                    .with_timezone(&Utc),
            )
        };
        let reauthenticated = match (conditions.authenticated_at, prior) {
            (Some(current), Some(previous)) => current > previous,
            (Some(_), None) => true,
            (None, _) => false,
        };
        if reauthenticated {
            reauth_marker_remove(state, &session_id).await?;
            return Ok(None);
        }
    } else {
        let stale_max_age = match conditions.max_age {
            Some(max_age) => match conditions.authenticated_at {
                Some(authenticated_at) => chrono::Duration::try_seconds(max_age)
                    .map(|limit| now - authenticated_at > limit)
                    .unwrap_or(false),
                None => true,
            },
            None => false,
        };
        if !(conditions.requires_login_prompt || stale_max_age) {
            return Ok(None);
        }
    }
    if conditions.prompt_none {
        return Ok(Some(ForcedReauthOutcome::LoginRequiredError));
    }
    let marker_value = conditions
        .authenticated_at
        .map(|at| at.to_rfc3339())
        .unwrap_or_default();
    state
        .sessions
        .remove_session(&session_id)
        .await
        .map_err(|_| ())?;
    if state
        .sessions
        .save_saved_request(&session_id, saved)
        .await
        .is_err()
    {
        return Err(());
    }
    reauth_marker_set(state, &session_id, &marker_value).await?;
    let mut response = redirect(&state.auth_login_url);
    response
        .extensions_mut()
        .insert(web::SessionCookie(session_id));
    let clear_remember_me = crate::remember_me::clear_remember_me_cookie_header(
        web::options().cookie_domain.as_deref(),
    );
    web::append_cookie(response.headers_mut(), clear_remember_me);
    Ok(Some(ForcedReauthOutcome::LoginRedirect(response)))
}

pub(crate) async fn load_principal(
    state: &OidcState,
    session_id: Option<&str>,
) -> Result<Option<(SessionAuthentication, PrincipalAuthentication)>, ()> {
    let Some(session_id) = session_id else {
        return Ok(None);
    };
    let authentication = state
        .sessions
        .authentication(session_id)
        .await
        .map_err(|_| ())?;
    let Some(authentication) = authentication else {
        return Ok(None);
    };
    let Some(user) = state
        .users
        .find_user_principal(&authentication.user_id)
        .await
        .map_err(|_| ())?
    else {
        return Ok(None);
    };
    let issued_at = authentication.authenticated_at.unwrap_or_else(Utc::now);
    let mut principal = PrincipalAuthentication::authenticated(user)
        .with_authorities(authentication.factor_authorities(issued_at))
        .with_details(AuthenticationDetails {
            session_id: Some(session_id.to_string()),
            authentication_time: authentication.authenticated_at,
            ..Default::default()
        });
    if principal.provider_type.is_none() {
        principal.provider_type = authentication.provider_type.clone();
    }
    state
        .sessions
        .touch_last_access(session_id)
        .await
        .map_err(|_| ())?;
    Ok(Some((authentication, principal)))
}

fn zero_param_authorize_request(state: &OidcState) -> Result<AuthorizeRequest, AuthorizeFailure> {
    let server_error = || AuthorizeFailure {
        error: OAuth2Error::new(error_codes::SERVER_ERROR),
        redirect_uri: None,
        state: None,
    };
    let config = state.app_config.as_ref().ok_or_else(server_error)?;
    let client = state
        .clients
        .find_by_client_id(&config.client_id)
        .map_err(|_| server_error())?
        .ok_or_else(server_error)?;
    let Some(redirect_uri) = config.redirect_uris.first().cloned() else {
        let description = brainid_support::i18n::Messages::get(
            "error.protocol.oidc.oauth2_parameter",
            &[parameter_names::REDIRECT_URI.to_string()],
        );
        return Err(AuthorizeFailure {
            error: OAuth2Error::described(error_codes::INVALID_REQUEST, description),
            redirect_uri: None,
            state: None,
        });
    };
    const ALPHABET: &[u8] = b"abcdefghijklmnopqrstuvwxyz0123456789";
    let mut bytes = [0u8; 32];
    rand::Rng::fill_bytes(&mut rand::rng(), &mut bytes);
    let generated_state: String = bytes
        .iter()
        .map(|byte| ALPHABET[usize::from(*byte) % ALPHABET.len()] as char)
        .collect();
    if let Err(error) = validate_pkce_authorization_request(&client, &BTreeMap::new()) {
        return Err(AuthorizeFailure {
            error,
            redirect_uri: Some(redirect_uri),
            state: Some(generated_state),
        });
    }
    Ok(AuthorizeRequest {
        client,
        redirect_uri,
        scopes: config.grant_scopes.iter().cloned().collect(),
        state: Some(generated_state),
        authorization_uri: state.authorization_endpoint.clone(),
        additional_parameters: BTreeMap::new(),
        prompt_none: false,
        prompt_consent: false,
        prompt_login: false,
        prompt_select_account: false,
        max_age: None,
    })
}

fn oidc_application_id(state: &OidcState, client: &RegisteredClient) -> Option<String> {
    if !state.app_scoped {
        return None;
    }
    Some(
        state
            .app_config
            .as_ref()
            .map(|config| config.app_id.clone())
            .unwrap_or_else(|| client.id.clone()),
    )
}

fn oidc_audit_app_target(state: &OidcState, client: &RegisteredClient) -> Option<(String, String)> {
    let (app_id, app_name) = match state.app_config.as_ref() {
        Some(config) => {
            let app_name = if config.app_name.trim().is_empty() {
                client.client_name.clone()
            } else {
                config.app_name.clone()
            };
            (config.app_id.trim().to_string(), app_name)
        }
        None => (
            client.id.trim().to_string(),
            client.client_name.trim().to_string(),
        ),
    };
    if app_id.is_empty() || app_id.starts_with(FIRST_PARTY_APP_ID_PREFIX) {
        return None;
    }
    let app_name = if app_name.trim().is_empty() {
        client.client_id.clone()
    } else {
        app_name
    };
    Some((app_id, app_name))
}

fn publish_oidc_app_sso_audit(
    state: &OidcState,
    headers: &HeaderMap,
    session_id: Option<&str>,
    session_authentication: &SessionAuthentication,
    principal: &PrincipalAuthentication,
    client: &RegisteredClient,
) {
    let Some(audit_runtime) = state.audit.as_ref() else {
        return;
    };
    let Some((app_id, app_name)) = oidc_audit_app_target(state, client) else {
        return;
    };
    let user_id = if principal.principal.id.trim().is_empty() {
        session_authentication.user_id.as_str()
    } else {
        principal.principal.id.as_str()
    };
    let username = if principal.principal.username.trim().is_empty() {
        session_authentication.username.as_str()
    } else {
        principal.principal.username.as_str()
    };
    let user_type = principal
        .principal
        .user_type
        .as_deref()
        .map(UserType::get_user_type)
        .unwrap_or_else(UserType::user);
    let provider_type = principal
        .provider_type
        .as_deref()
        .or(session_authentication.provider_type.as_deref());
    let session_id = session_id.or_else(|| {
        principal
            .details
            .as_ref()
            .and_then(|details| details.session_id.as_deref())
    });
    publish_app_sso_success(
        audit_runtime.event_publish(),
        &AppSsoAudit {
            user_id,
            username,
            user_type,
            provider_type,
            app_id: &app_id,
            app_name: &app_name,
            session_id,
            headers,
        },
    );
}

async fn record_oidc_session_application(
    pool: &sqlx::PgPool,
    session_id: &str,
    app_id: &str,
    user_id: &str,
) {
    let session_hash = brainid_core::security::session_termination::hash_session_id(session_id);
    if let Err(error) = brainid_core::logout_notification::register_session_application(
        pool,
        &session_hash,
        app_id,
        user_id,
        "oidc",
    )
    .await
    {
        tracing::warn!(
            %error,
            app_id = %app_id,
            "{}",
            brainid_support::i18n::Messages::get0(
                "log.auth.logout_notification.register_failed"
            )
        );
    }
}

pub async fn authorize(
    State(state): State<OidcState>,
    method: Method,
    uri: Uri,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    let params = authorize_parameters(&method, uri.query(), &body);
    let zero_param = state.app_scoped && params.is_empty();
    let is_consent_submission = !zero_param
        && method == Method::POST
        && params.get_first(parameter_names::RESPONSE_TYPE).is_none()
        && params.get_first("request_uri").is_none()
        && params.get_first(parameter_names::REDIRECT_URI).is_none()
        && params.get_first(parameter_names::CODE_CHALLENGE).is_none()
        && params
            .get_first(parameter_names::CODE_CHALLENGE_METHOD)
            .is_none();
    if is_consent_submission {
        if unified_consent_active(&state) {
            return oauth_error(&OAuth2Error::new(error_codes::INVALID_REQUEST));
        }
        return submit_consent(state, headers, params).await;
    }
    let authorization_uri = state.authorization_endpoint.clone();
    let validated = if zero_param {
        match zero_param_authorize_request(&state) {
            Ok(request) => request,
            Err(failure) => return authorize_failure_response(failure),
        }
    } else {
        let response_type = match single_param(
            &params,
            parameter_names::RESPONSE_TYPE,
            AUTHORIZATION_REQUEST_ERROR_URI,
        ) {
            Ok(value) => value,
            Err(error) => {
                return authorize_failure_response(AuthorizeFailure {
                    error,
                    redirect_uri: None,
                    state: None,
                });
            }
        };
        let Some(response_type) = response_type else {
            return authorize_failure_response(converter_failure(
                error_codes::INVALID_REQUEST,
                parameter_names::RESPONSE_TYPE,
                AUTHORIZATION_REQUEST_ERROR_URI,
            ));
        };
        if response_type != "code" {
            return authorize_implicit(
                state,
                method,
                &uri,
                headers,
                &body,
                params,
                authorization_uri,
            )
            .await;
        }
        match validate_authorize_request(&state, &params, &authorization_uri) {
            Ok(request) => request,
            Err(failure) => return authorize_failure_response(failure),
        }
    };
    let existing_session = session_id_from_headers(&headers);
    let loaded = match load_principal(&state, existing_session.as_deref()).await {
        Ok(value) => value,
        Err(()) => return internal_error_response(),
    };
    if let Some((authentication, principal)) = loaded {
        if authentication.need_change_password {
            let saved = saved_request(&state, &method, &params);
            let (session_id, created) = ensure_session(existing_session);
            if state
                .sessions
                .save_saved_request(&session_id, &saved)
                .await
                .is_err()
            {
                return internal_error_response();
            }
            let mut response = redirect("/reset-password");
            if created {
                response
                    .extensions_mut()
                    .insert(web::SessionCookie(session_id));
            }
            return response;
        }
        if validated.prompt_login || validated.prompt_select_account || validated.max_age.is_some()
        {
            let saved = saved_request(&state, &method, &params);
            let conditions = ReauthConditions {
                requires_login_prompt: validated.prompt_login || validated.prompt_select_account,
                max_age: validated.max_age,
                prompt_none: validated.prompt_none,
                authenticated_at: authentication.authenticated_at,
            };
            match enforce_forced_reauthentication(
                &state,
                existing_session.clone(),
                &conditions,
                &saved,
                Utc::now(),
            )
            .await
            {
                Ok(None) => {}
                Ok(Some(ForcedReauthOutcome::LoginRedirect(response))) => return response,
                Ok(Some(ForcedReauthOutcome::LoginRequiredError)) => {
                    return authorize_failure_response(AuthorizeFailure {
                        error: OAuth2Error::parameter(
                            error_codes::LOGIN_REQUIRED,
                            "prompt",
                            Some(AUTHORIZATION_REQUEST_ERROR_URI),
                        ),
                        redirect_uri: Some(validated.redirect_uri.clone()),
                        state: validated.state.clone(),
                    });
                }
                Err(()) => return internal_error_response(),
            }
        }
        if unified_consent_active(&state) {
            let (app_id, app_code) = oidc_consent_app_ids(&state, &validated.client);
            match enforce_unified_consent(
                &state,
                &method,
                &uri,
                &headers,
                &body,
                &app_id,
                &app_code,
                &validated.scopes,
                &authentication.user_id,
                Some(&validated.redirect_uri),
                validated.state.as_deref(),
                validated.prompt_none,
                validated.prompt_consent,
            )
            .await
            {
                Ok(ConsentGateOutcome::Proceed) => {}
                Ok(ConsentGateOutcome::Redirect { url, .. }) => return redirect(&url),
                Ok(ConsentGateOutcome::ConsentRequired) => {
                    return authorize_failure_response(AuthorizeFailure {
                        error: OAuth2Error::parameter(
                            "consent_required",
                            "prompt",
                            Some(AUTHORIZATION_REQUEST_ERROR_URI),
                        ),
                        redirect_uri: Some(validated.redirect_uri.clone()),
                        state: validated.state.clone(),
                    });
                }
                Err(response) => return response,
            }
        }
        let state_for_issue = state.clone();
        let request_for_issue = validated.clone();
        let user_id = authentication.user_id.clone();
        let audit_principal = principal.clone();
        let result = tokio::task::spawn_blocking(move || {
            issue_authorization(&state_for_issue, request_for_issue, principal, Utc::now())
        })
        .await;
        return match result {
            Ok(Ok(AuthorizeOutcome::Redirect(location))) => {
                if let Some(pool) = state.pool.as_ref()
                    && let Some(app_id) = oidc_application_id(&state, &validated.client)
                    && let Some(session_id) = existing_session.as_deref()
                {
                    record_oidc_session_application(pool, session_id, &app_id, &user_id).await;
                }
                publish_oidc_app_sso_audit(
                    &state,
                    &headers,
                    existing_session.as_deref(),
                    &authentication,
                    &audit_principal,
                    &validated.client,
                );
                redirect(&location)
            }
            Ok(Ok(AuthorizeOutcome::ConsentPage(html))) => html_response(html),
            Ok(Err(FlowError::Authorize(failure))) => authorize_failure_response(failure),
            Ok(Err(FlowError::OAuth(error))) => oauth_error(&error),
            _ => internal_error_response(),
        };
    }
    if validated.prompt_none {
        return authorize_failure_response(AuthorizeFailure {
            error: OAuth2Error::parameter(
                error_codes::LOGIN_REQUIRED,
                "prompt",
                Some(AUTHORIZATION_REQUEST_ERROR_URI),
            ),
            redirect_uri: Some(validated.redirect_uri),
            state: validated.state,
        });
    }
    let saved = saved_request(&state, &method, &params);
    let (session_id, created) = ensure_session(existing_session);
    if state
        .sessions
        .save_saved_request(&session_id, &saved)
        .await
        .is_err()
    {
        return internal_error_response();
    }
    let mut response = redirect(&state.auth_login_url);
    if created {
        response
            .extensions_mut()
            .insert(web::SessionCookie(session_id));
    }
    response
}

fn implicit_failure_response(error: &ImplicitProviderError) -> Response {
    match error {
        ImplicitProviderError::Authorization(authorization) => {
            let redirect_uri = authorization
                .request
                .as_ref()
                .and_then(|request| request.redirect_uri.clone());
            let state = authorization
                .request
                .as_ref()
                .and_then(|request| request.state.clone());
            authorize_failure_response(AuthorizeFailure {
                error: authorization.error.clone(),
                redirect_uri,
                state,
            })
        }
        ImplicitProviderError::Internal(_) => internal_error_response(),
    }
}

fn implicit_converter_failure(error: &ImplicitAuthorizationError) -> Response {
    let redirect_uri = error
        .request
        .as_ref()
        .and_then(|request| request.redirect_uri.clone());
    let state = error
        .request
        .as_ref()
        .and_then(|request| request.state.clone());
    authorize_failure_response(AuthorizeFailure {
        error: error.error.clone(),
        redirect_uri,
        state,
    })
}

async fn authorize_implicit(
    state: OidcState,
    method: Method,
    uri: &Uri,
    headers: HeaderMap,
    body: &Bytes,
    params: RequestParameters,
    authorization_uri: String,
) -> Response {
    let existing_session = session_id_from_headers(&headers);
    let loaded = match load_principal(&state, existing_session.as_deref()).await {
        Ok(value) => value,
        Err(()) => return internal_error_response(),
    };
    let principal = loaded
        .as_ref()
        .map(|(_, principal)| principal.clone())
        .unwrap_or_else(PrincipalAuthentication::anonymous);
    let converted =
        ImplicitRequestConverter.convert(&method, &params, &authorization_uri, Some(principal));
    let implicit_request = match converted {
        Ok(Some(request)) => request,
        Ok(None) => {
            return authorize_failure_response(converter_failure(
                error_codes::UNSUPPORTED_RESPONSE_TYPE,
                parameter_names::RESPONSE_TYPE,
                AUTHORIZATION_REQUEST_ERROR_URI,
            ));
        }
        Err(error) => return implicit_converter_failure(&error),
    };
    let implicit_max_age = match parse_max_age(&params) {
        Ok(value) => value,
        Err(error) => {
            return authorize_failure_response(AuthorizeFailure {
                error,
                redirect_uri: None,
                state: None,
            });
        }
    };
    let prompt_set: BTreeSet<String> = implicit_request
        .additional_parameters
        .get("prompt")
        .and_then(Value::as_str)
        .unwrap_or_default()
        .split_whitespace()
        .map(str::to_string)
        .collect();
    let prompt_none = prompt_set.contains("none");
    let prompt_consent = prompt_set.contains("consent");
    let prompt_login = prompt_set.contains("login");
    let prompt_select_account = prompt_set.contains("select_account");
    if let Some((authentication, _)) = loaded.as_ref()
        && authentication.need_change_password
    {
        let saved = saved_request(&state, &method, &params);
        let (session_id, created) = ensure_session(existing_session);
        if state
            .sessions
            .save_saved_request(&session_id, &saved)
            .await
            .is_err()
        {
            return internal_error_response();
        }
        let mut response = redirect("/reset-password");
        if created {
            response
                .extensions_mut()
                .insert(web::SessionCookie(session_id));
        }
        return response;
    }
    if loaded.is_some() && (prompt_login || prompt_select_account || implicit_max_age.is_some()) {
        let authentication_time = loaded
            .as_ref()
            .and_then(|(authentication, _)| authentication.authenticated_at);
        let saved = saved_request(&state, &method, &params);
        let conditions = ReauthConditions {
            requires_login_prompt: prompt_login || prompt_select_account,
            max_age: implicit_max_age,
            prompt_none,
            authenticated_at: authentication_time,
        };
        match enforce_forced_reauthentication(
            &state,
            existing_session.clone(),
            &conditions,
            &saved,
            Utc::now(),
        )
        .await
        {
            Ok(None) => {}
            Ok(Some(ForcedReauthOutcome::LoginRedirect(response))) => return response,
            Ok(Some(ForcedReauthOutcome::LoginRequiredError)) => {
                return authorize_failure_response(AuthorizeFailure {
                    error: OAuth2Error::parameter(
                        error_codes::LOGIN_REQUIRED,
                        "prompt",
                        Some(AUTHORIZATION_REQUEST_ERROR_URI),
                    ),
                    redirect_uri: implicit_request.redirect_uri.clone(),
                    state: implicit_request.state.clone(),
                });
            }
            Err(()) => return internal_error_response(),
        }
    }
    if let Ok(Some(registered_client)) =
        state.clients.find_by_client_id(&implicit_request.client_id)
        && implicit_request.principal.authenticated
    {
        if let Err(error) = ImplicitRequestValidator.validate(&registered_client, &implicit_request)
        {
            return implicit_converter_failure(&error);
        }
        if unified_consent_active(&state) {
            let (app_id, app_code) = oidc_consent_app_ids(&state, &registered_client);
            match enforce_unified_consent(
                &state,
                &method,
                uri,
                &headers,
                body,
                &app_id,
                &app_code,
                &implicit_request.scopes,
                &implicit_request.principal.principal.id,
                implicit_request.redirect_uri.as_deref(),
                implicit_request.state.as_deref(),
                prompt_none,
                prompt_consent,
            )
            .await
            {
                Ok(ConsentGateOutcome::Proceed) => {}
                Ok(ConsentGateOutcome::Redirect { url, .. }) => return redirect(&url),
                Ok(ConsentGateOutcome::ConsentRequired) => {
                    return authorize_failure_response(AuthorizeFailure {
                        error: OAuth2Error::parameter(
                            "consent_required",
                            "prompt",
                            Some(AUTHORIZATION_REQUEST_ERROR_URI),
                        ),
                        redirect_uri: implicit_request.redirect_uri.clone(),
                        state: implicit_request.state.clone(),
                    });
                }
                Err(response) => return response,
            }
        } else {
            let current_consent = match state
                .consents
                .find_by_id(&registered_client.id, implicit_request.principal.name())
            {
                Ok(value) => value,
                Err(_) => return internal_error_response(),
            };
            if prompt_consent
                || consent_required(
                    &registered_client,
                    &implicit_request.scopes,
                    current_consent.as_ref(),
                )
            {
                if prompt_none {
                    return authorize_failure_response(AuthorizeFailure {
                        error: OAuth2Error::parameter(
                            "consent_required",
                            "prompt",
                            Some(AUTHORIZATION_REQUEST_ERROR_URI),
                        ),
                        redirect_uri: implicit_request.redirect_uri.clone(),
                        state: implicit_request.state.clone(),
                    });
                }
                let consent_state = URL_SAFE.encode(brainid_support::crypto::random_bytes(32));
                let authorization_request = AuthorizationRequest {
                    client_id: implicit_request.client_id.clone(),
                    redirect_uri: implicit_request.redirect_uri.clone(),
                    scopes: implicit_request.scopes.clone(),
                    state: implicit_request.state.clone(),
                    authorization_uri: Some(implicit_request.authorization_uri.clone()),
                    additional_parameters: implicit_request.additional_parameters.clone(),
                };
                let authorization = OAuth2Authorization::new(
                    &registered_client.id,
                    implicit_request.principal.name(),
                    grant_types::IMPLICIT,
                    BTreeSet::new(),
                )
                .with_authorization_request(&authorization_request);
                let Ok(mut authorization) = authorization else {
                    return internal_error_response();
                };
                if authorization
                    .set_principal_authentication(&implicit_request.principal)
                    .is_err()
                    || authorization
                        .set_serialized_attribute(IMPLICIT_REQUEST_ATTRIBUTE, &implicit_request)
                        .is_err()
                {
                    return internal_error_response();
                }
                authorization.set_attribute(STATE_ATTRIBUTE, consent_state.clone());
                if state.authorizations.save(&authorization).is_err() {
                    return internal_error_response();
                }
                let previously = if prompt_consent {
                    None
                } else {
                    current_consent.as_ref().map(|consent| &consent.scopes)
                };
                let html = render_consent_page(
                    &registered_client.client_id,
                    implicit_request.principal.name(),
                    &implicit_request.scopes,
                    previously,
                    &consent_state,
                    &endpoint_path(&state.authorization_endpoint),
                );
                return html_response(html);
            }
        }
    }
    let material = match state.jwk_source.signing_material().await {
        Ok(material) => material,
        Err(_) => return internal_error_response(),
    };
    let generator: Arc<dyn TokenGenerator> = Arc::new(
        JwtTokenGenerator::new_with_material(material, state.issuer.clone())
            .with_id_token_time_to_live(state.id_token_time_to_live),
    );
    let provider = ImplicitRequestAuthenticationProvider::new(
        state.clients.clone(),
        state.authorizations.clone(),
        generator,
    )
    .with_session_registry(state.session_registry.clone());
    let implicit_user_id = implicit_request.principal.principal.id.clone();
    let result =
        tokio::task::spawn_blocking(move || provider.authenticate(&implicit_request)).await;
    match result {
        Ok(Ok(ImplicitAuthenticationResult::Authorized(authentication))) => {
            match implicit_success_redirect(&authentication) {
                Ok(location) => {
                    if let Some(pool) = state.pool.as_ref()
                        && let Some(app_id) =
                            oidc_application_id(&state, &authentication.registered_client)
                        && let Some(session_id) = existing_session.as_deref()
                    {
                        record_oidc_session_application(
                            pool,
                            session_id,
                            &app_id,
                            &implicit_user_id,
                        )
                        .await;
                    }
                    if let Some((session_authentication, principal)) = loaded.as_ref() {
                        publish_oidc_app_sso_audit(
                            &state,
                            &headers,
                            existing_session.as_deref(),
                            session_authentication,
                            principal,
                            &authentication.registered_client,
                        );
                    }
                    redirect(&location)
                }
                Err(error) => oauth_error(&error),
            }
        }
        Ok(Ok(ImplicitAuthenticationResult::AuthorizationRequired(token))) => {
            if prompt_none {
                return authorize_failure_response(AuthorizeFailure {
                    error: OAuth2Error::parameter(
                        error_codes::LOGIN_REQUIRED,
                        "prompt",
                        Some(AUTHORIZATION_REQUEST_ERROR_URI),
                    ),
                    redirect_uri: token.redirect_uri.clone(),
                    state: token.state.clone(),
                });
            }
            let saved = saved_request(&state, &method, &params);
            let (session_id, created) = ensure_session(existing_session);
            if state
                .sessions
                .save_saved_request(&session_id, &saved)
                .await
                .is_err()
            {
                return internal_error_response();
            }
            let mut response = redirect(&state.auth_login_url);
            if created {
                response
                    .extensions_mut()
                    .insert(web::SessionCookie(session_id));
            }
            response
        }
        Ok(Err(error)) => implicit_failure_response(&error),
        Err(_) => internal_error_response(),
    }
}

async fn submit_consent(
    state: OidcState,
    headers: HeaderMap,
    params: RequestParameters,
) -> Response {
    let client_id = match required_param(
        &params,
        parameter_names::CLIENT_ID,
        AUTHORIZATION_REQUEST_ERROR_URI,
    ) {
        Ok(value) => value,
        Err(error) => return oauth_error(&error),
    };
    let consent_state = match required_param(
        &params,
        parameter_names::STATE,
        AUTHORIZATION_REQUEST_ERROR_URI,
    ) {
        Ok(value) => value,
        Err(error) => return oauth_error(&error),
    };
    let selected_scopes: BTreeSet<String> = params
        .iter()
        .filter(|(name, _)| name.as_str() == parameter_names::SCOPE)
        .flat_map(|(_, values)| values.iter().cloned())
        .collect();
    let existing_session = session_id_from_headers(&headers);
    let loaded = match load_principal(&state, existing_session.as_deref()).await {
        Ok(value) => value,
        Err(()) => return internal_error_response(),
    };
    let Some((authentication, principal)) = loaded else {
        let saved = SavedRedirect {
            action: Some(state.authorization_endpoint.clone()),
            raw_query: None,
            method: "POST".to_string(),
            parameters: params
                .iter()
                .filter_map(|(name, values)| {
                    values.first().map(|value| {
                        brainid_support::security::savedredirect::Parameter::new(
                            name.clone(),
                            value.clone(),
                        )
                    })
                })
                .collect(),
        };
        let (session_id, created) = ensure_session(existing_session);
        if state
            .sessions
            .save_saved_request(&session_id, &saved)
            .await
            .is_err()
        {
            return internal_error_response();
        }
        let mut response = redirect(&state.auth_login_url);
        if created {
            response
                .extensions_mut()
                .insert(web::SessionCookie(session_id));
        }
        return response;
    };
    let user_id = authentication.user_id.clone();
    let audit_principal = principal.clone();
    let audit_client = state.clients.find_by_client_id(&client_id).ok().flatten();
    let application = audit_client
        .as_ref()
        .and_then(|client| oidc_application_id(&state, client))
        .zip(state.pool.clone());
    let state_for_audit = state.clone();
    let result = tokio::task::spawn_blocking(move || {
        submit_consent_core(
            &state,
            &client_id,
            &consent_state,
            selected_scopes,
            &principal,
            Utc::now(),
        )
    })
    .await;
    match result {
        Ok(Ok(AuthorizeOutcome::Redirect(location))) => {
            if let Some((app_id, pool)) = application.as_ref()
                && let Some(session_id) = existing_session.as_deref()
            {
                record_oidc_session_application(pool, session_id, app_id, &user_id).await;
            }
            if let Some(client) = audit_client.as_ref() {
                publish_oidc_app_sso_audit(
                    &state_for_audit,
                    &headers,
                    existing_session.as_deref(),
                    &authentication,
                    &audit_principal,
                    client,
                );
            }
            redirect(&location)
        }
        Ok(Ok(AuthorizeOutcome::ImplicitConsentRedirect(location))) => {
            if let Some((app_id, pool)) = application.as_ref()
                && let Some(session_id) = existing_session.as_deref()
            {
                record_oidc_session_application(pool, session_id, app_id, &user_id).await;
            }
            redirect(&location)
        }
        Ok(Ok(AuthorizeOutcome::ConsentPage(html))) => html_response(html),
        Ok(Err(FlowError::Authorize(failure))) => authorize_failure_response(failure),
        Ok(Err(FlowError::OAuth(error))) => oauth_error(&error),
        _ => internal_error_response(),
    }
}

fn submit_consent_core(
    state: &OidcState,
    client_id: &str,
    consent_state: &str,
    selected_scopes: BTreeSet<String>,
    principal: &PrincipalAuthentication,
    now: DateTime<Utc>,
) -> Result<AuthorizeOutcome, FlowError> {
    let invalid_state = || {
        FlowError::OAuth(OAuth2Error::parameter(
            error_codes::INVALID_REQUEST,
            parameter_names::STATE,
            Some(AUTHORIZATION_REQUEST_ERROR_URI),
        ))
    };
    let authorization = state
        .authorizations
        .find_by_token(consent_state, Some(TokenType::State))
        .map_err(|_| FlowError::Internal)?
        .ok_or_else(invalid_state)?;
    if principal.name() != authorization.principal_name {
        return Err(invalid_state());
    }
    let client = state
        .clients
        .find_by_client_id(client_id)
        .map_err(|_| FlowError::Internal)?
        .ok_or_else(|| {
            FlowError::OAuth(OAuth2Error::parameter(
                error_codes::INVALID_REQUEST,
                parameter_names::CLIENT_ID,
                Some(AUTHORIZATION_REQUEST_ERROR_URI),
            ))
        })?;
    if client.id != authorization.registered_client_id {
        return Err(FlowError::OAuth(OAuth2Error::parameter(
            error_codes::INVALID_REQUEST,
            parameter_names::CLIENT_ID,
            Some(AUTHORIZATION_REQUEST_ERROR_URI),
        )));
    }
    let request = authorization
        .authorization_request()
        .map_err(|_| FlowError::Internal)?
        .ok_or(FlowError::Internal)?;
    let redirect_uri = request
        .redirect_uri
        .clone()
        .filter(|uri| has_text(uri))
        .or_else(|| client.redirect_uris.iter().next().cloned())
        .ok_or(FlowError::Internal)?;
    let fail = |error: OAuth2Error| {
        FlowError::Authorize(AuthorizeFailure {
            error,
            redirect_uri: Some(redirect_uri.clone()),
            state: request.state.clone(),
        })
    };
    if !selected_scopes.is_subset(&request.scopes) {
        return Err(fail(OAuth2Error::parameter(
            error_codes::INVALID_SCOPE,
            parameter_names::SCOPE,
            Some(AUTHORIZATION_REQUEST_ERROR_URI),
        )));
    }
    let current_consent = state
        .consents
        .find_by_id(
            &authorization.registered_client_id,
            &authorization.principal_name,
        )
        .map_err(|_| FlowError::Internal)?;
    let mut authorized_scopes = selected_scopes;
    if let Some(current) = &current_consent {
        for scope in &request.scopes {
            if current.scopes.contains(scope) {
                authorized_scopes.insert(scope.clone());
            }
        }
    }
    if !authorized_scopes.is_empty() && request.scopes.contains(scopes::OPENID) {
        authorized_scopes.insert(scopes::OPENID.to_string());
    }
    if authorized_scopes.is_empty() {
        if let Some(current) = current_consent {
            state
                .consents
                .remove(&current)
                .map_err(|_| FlowError::Internal)?;
        }
        state
            .authorizations
            .remove(&authorization)
            .map_err(|_| FlowError::Internal)?;
        return Err(fail(OAuth2Error::parameter(
            error_codes::ACCESS_DENIED,
            parameter_names::CLIENT_ID,
            Some(AUTHORIZATION_REQUEST_ERROR_URI),
        )));
    }
    let mut consent = current_consent.unwrap_or_else(|| {
        OAuth2AuthorizationConsent::new(
            authorization.registered_client_id.clone(),
            authorization.principal_name.clone(),
        )
    });
    for scope in &authorized_scopes {
        consent.add_scope(scope.clone());
    }
    state
        .consents
        .save(&consent)
        .map_err(|_| FlowError::Internal)?;
    if let Some(implicit_request) = authorization
        .serialized_attribute::<ImplicitRequestToken>(IMPLICIT_REQUEST_ATTRIBUTE)
        .map_err(|_| FlowError::Internal)?
    {
        state
            .authorizations
            .remove(&authorization)
            .map_err(|_| FlowError::Internal)?;
        let location = implicit_consent_redirect(state, &implicit_request, &authorized_scopes);
        return Ok(AuthorizeOutcome::ImplicitConsentRedirect(location));
    }
    let code_value = URL_SAFE_NO_PAD.encode(brainid_support::crypto::random_bytes(96));
    let expires_at = now + client.token_settings.authorization_code_time_to_live;
    let mut updated = authorization;
    updated.authorized_scopes = authorized_scopes.clone();
    updated.attributes.remove(STATE_ATTRIBUTE);
    updated.tokens.authorization_code =
        Some(brainid_protocol_oidc::token::AuthorizationToken::new(
            OAuth2AuthorizationCode::new(code_value.clone(), Some(now), Some(expires_at)),
        ));
    state
        .authorizations
        .save(&updated)
        .map_err(|_| FlowError::Internal)?;
    let location = authorization_code_success_redirect(
        &redirect_uri,
        Some(&code_value),
        request.state.as_deref(),
    )
    .map_err(FlowError::OAuth)?;
    Ok(AuthorizeOutcome::Redirect(location))
}

fn implicit_consent_redirect(
    state: &OidcState,
    request: &ImplicitRequestToken,
    scopes: &BTreeSet<String>,
) -> String {
    let mut pairs: Vec<(String, String)> = vec![
        (
            parameter_names::RESPONSE_TYPE.to_string(),
            request
                .response_types
                .iter()
                .cloned()
                .collect::<Vec<_>>()
                .join(" "),
        ),
        (
            parameter_names::CLIENT_ID.to_string(),
            request.client_id.clone(),
        ),
        (
            parameter_names::SCOPE.to_string(),
            scopes.iter().cloned().collect::<Vec<_>>().join(" "),
        ),
    ];
    if let Some(redirect_uri) = &request.redirect_uri {
        pairs.push((
            parameter_names::REDIRECT_URI.to_string(),
            redirect_uri.clone(),
        ));
    }
    if let Some(state_value) = &request.state {
        pairs.push((parameter_names::STATE.to_string(), state_value.clone()));
    }
    if let Some(response_mode) = &request.response_mode {
        pairs.push((
            parameter_names::RESPONSE_MODE.to_string(),
            response_mode.clone(),
        ));
    }
    for (name, value) in &request.additional_parameters {
        if name == "prompt" {
            let stripped = value
                .as_str()
                .map(|prompt| {
                    prompt
                        .split_whitespace()
                        .filter(|token| *token != "consent")
                        .collect::<Vec<_>>()
                        .join(" ")
                })
                .unwrap_or_default();
            if !stripped.is_empty() {
                pairs.push((name.clone(), stripped));
            }
            continue;
        }
        match value {
            Value::String(value) => pairs.push((name.clone(), value.clone())),
            Value::Array(values) => {
                for value in values.iter().filter_map(Value::as_str) {
                    pairs.push((name.clone(), value.to_string()));
                }
            }
            _ => {}
        }
    }
    let query = url::form_urlencoded::Serializer::new(String::new())
        .extend_pairs(pairs)
        .finish();
    format!("{}?{query}", state.authorization_endpoint)
}

pub(crate) fn token_success(authentication: &AccessTokenAuthentication) -> Response {
    let body = TokenEndpointResponse::from_authentication(authentication);
    let mut response = Json(body).into_response();
    no_store(&mut response);
    response
}

fn token_core(
    state: &OidcState,
    params: &RequestParameters,
    material: &Arc<SigningMaterial>,
    client: ClientPrincipal,
    password_authentication: Option<Result<PrincipalAuthentication, PasswordAuthenticationError>>,
) -> Response {
    let grant_type =
        match required_param(params, parameter_names::GRANT_TYPE, TOKEN_REQUEST_ERROR_URI) {
            Ok(value) => value,
            Err(error) => return oauth_error(&error),
        };
    let generator: Arc<dyn TokenGenerator> = Arc::new(
        JwtTokenGenerator::new_with_material(material.clone(), state.issuer.clone())
            .with_id_token_time_to_live(state.id_token_time_to_live),
    );
    match grant_type.as_str() {
        grant_types::AUTHORIZATION_CODE => {
            let code = match required_param(params, parameter_names::CODE, TOKEN_REQUEST_ERROR_URI)
            {
                Ok(value) => value,
                Err(error) => return oauth_error(&error),
            };
            let redirect_uri = match single_param(
                params,
                parameter_names::REDIRECT_URI,
                TOKEN_REQUEST_ERROR_URI,
            ) {
                Ok(value) => value,
                Err(error) => return oauth_error(&error),
            };
            let code_verifier = match single_param(
                params,
                parameter_names::CODE_VERIFIER,
                TOKEN_REQUEST_ERROR_URI,
            ) {
                Ok(value) => value,
                Err(error) => return oauth_error(&error),
            };
            match state
                .authorizations
                .find_by_token(&code, Some(TokenType::Code))
            {
                Ok(Some(existing)) => {
                    let authorization_request = match existing.authorization_request() {
                        Ok(value) => value.unwrap_or_default(),
                        Err(_) => return internal_error_response(),
                    };
                    if let Err(error) = validate_pkce_token_request(
                        &client.registered_client,
                        &authorization_request,
                        code_verifier.as_deref(),
                    ) {
                        return oauth_error(&error);
                    }
                }
                Ok(None) => {}
                Err(_) => return internal_error_response(),
            }
            let request = AuthorizationCodeGrantRequest::new(code, Some(client), redirect_uri);
            let provider = AuthorizationCodeAuthenticationProvider::new(
                state.authorizations.clone(),
                generator,
                state.exchange_lock.clone(),
            )
            .with_session_registry(state.session_registry.clone());
            match provider.authenticate(&request) {
                Ok(authentication) => token_success(&authentication),
                Err(error) => oidc_error_response(error),
            }
        }
        grant_types::REFRESH_TOKEN => {
            let refresh_token = match required_param(
                params,
                parameter_names::REFRESH_TOKEN,
                TOKEN_REQUEST_ERROR_URI,
            ) {
                Ok(value) => value,
                Err(error) => return oauth_error(&error),
            };
            let scope = match single_param(params, parameter_names::SCOPE, TOKEN_REQUEST_ERROR_URI)
            {
                Ok(value) => value,
                Err(error) => return oauth_error(&error),
            };
            let scopes: BTreeSet<String> = scope
                .unwrap_or_default()
                .split_whitespace()
                .map(str::to_string)
                .collect();
            let request = RefreshTokenGrantRequest::new(refresh_token, Some(client), scopes);
            let provider = RefreshTokenAuthenticationProvider::new(
                state.authorizations.clone(),
                generator,
                state.exchange_lock.clone(),
            );
            match provider.authenticate(&request) {
                Ok(authentication) => token_success(&authentication),
                Err(error) => oidc_error_response(error),
            }
        }
        grant_types::PASSWORD => {
            let request = match PasswordGrantConverter.convert(params, Some(client)) {
                Ok(Some(request)) => request,
                Ok(None) => {
                    return oauth_error(&OAuth2Error::parameter(
                        error_codes::UNSUPPORTED_GRANT_TYPE,
                        parameter_names::GRANT_TYPE,
                        Some(TOKEN_REQUEST_ERROR_URI),
                    ));
                }
                Err(error) => return oauth_error(&error),
            };
            let result = password_authentication.unwrap_or_else(|| {
                Err(PasswordAuthenticationError::BadCredentials {
                    description: brainid_support::i18n::Messages::get0(
                        "error.uc.userdetail.invalid_credentials",
                    ),
                })
            });
            let provider = ResourceOwnerPasswordAuthenticationProvider::new(
                state.authorizations.clone(),
                generator,
                Arc::new(PreauthenticatedPasswordAuthenticator { result }),
            )
            .with_session_registry(state.session_registry.clone());
            match provider.authenticate(&request) {
                Ok(authentication) => token_success(&authentication),
                Err(error) => oidc_error_response(error),
            }
        }
        crate::oidc_device::DEVICE_CODE_GRANT_TYPE => {
            crate::oidc_device::device_code_token(state, &client, params, generator)
        }
        _ => oauth_error(&OAuth2Error::parameter(
            error_codes::UNSUPPORTED_GRANT_TYPE,
            parameter_names::GRANT_TYPE,
            Some(TOKEN_REQUEST_ERROR_URI),
        )),
    }
}

struct PreauthenticatedPasswordAuthenticator {
    result: Result<PrincipalAuthentication, PasswordAuthenticationError>,
}

impl PasswordAuthenticator for PreauthenticatedPasswordAuthenticator {
    fn authenticate(
        &self,
        _username: &str,
        _password: &str,
    ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
        self.result.clone()
    }
}

fn authorization_user_id(authorization: &OAuth2Authorization) -> String {
    let principal_id = authorization
        .principal_authentication()
        .ok()
        .flatten()
        .map(|principal| principal.principal.id)
        .filter(|id| !id.trim().is_empty());
    principal_id.unwrap_or_else(|| authorization.principal_name.clone())
}

async fn grant_user_id_for_token(
    state: &OidcState,
    token: &str,
    token_type: TokenType,
) -> Result<Option<String>, Response> {
    let authorizations = state.authorizations.clone();
    let token = token.to_string();
    tokio::task::spawn_blocking(move || {
        authorizations
            .find_by_token(&token, Some(token_type))
            .map(|found| found.as_ref().map(authorization_user_id))
    })
    .await
    .map_err(|_| internal_error_response())?
    .map_err(|_| internal_error_response())
}

/// Refresh tokens must not extend access for accounts that are no longer enabled (disabled,
/// locked, expired or deleted). `PgOidcUserLookup` enforces the AUTH login status predicate.
pub(crate) async fn enforce_enabled_user(state: &OidcState, user_id: &str) -> Result<(), Response> {
    match state.users.find_user_principal(user_id).await {
        Ok(Some(_)) => Ok(()),
        Ok(None) => Err(oauth_error(&OAuth2Error::new(error_codes::INVALID_GRANT))),
        Err(_) => Err(internal_error_response()),
    }
}

pub(crate) async fn enforce_grant_app_access(
    state: &OidcState,
    user_id: &str,
) -> Result<(), Response> {
    let (Some(checker), Some(config)) = (&state.app_access, &state.app_config) else {
        return Ok(());
    };
    match checker.can_access(&config.app_code, user_id).await {
        Ok(true) => Ok(()),
        Ok(false) => Err(oauth_error(&OAuth2Error::new(error_codes::INVALID_GRANT))),
        Err(_) => Err(internal_error_response()),
    }
}

pub async fn token(State(state): State<OidcState>, headers: HeaderMap, body: Bytes) -> Response {
    let params = RequestParameters::from_query(std::str::from_utf8(&body).unwrap_or(""));
    let authorization = authorization_header(&headers);
    let client_state = state.clone();
    let client_params = params.clone();
    let client_authorization = authorization.clone();
    let client = match tokio::task::spawn_blocking(move || {
        authenticate_client_for_state(
            &client_state,
            client_authorization.as_deref(),
            &client_params,
        )
    })
    .await
    {
        Ok(Ok(client)) => client,
        Ok(Err(error)) => return client_auth_failure(&error),
        Err(_) => return internal_error_response(),
    };
    let material = match state.jwk_source.signing_material().await {
        Ok(material) => material,
        Err(_) => return internal_error_response(),
    };
    let grant_type = params.get_first(parameter_names::GRANT_TYPE);
    let password_client_ip = headers
        .get(CLIENT_IP_HEADER)
        .and_then(|value| value.to_str().ok())
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string);
    let password_authentication = if grant_type == Some(grant_types::PASSWORD) {
        let username = params
            .get_first(parameter_names::USERNAME)
            .unwrap_or_default();
        let password = params
            .get_first(parameter_names::PASSWORD)
            .unwrap_or_default();
        Some(match state.password_authenticator.as_ref() {
            Some(authenticator) => {
                authenticator
                    .authenticate_password_from(username, password, password_client_ip.as_deref())
                    .await
            }
            None => Err(PasswordAuthenticationError::BadCredentials {
                description: brainid_support::i18n::Messages::get0(
                    "error.uc.userdetail.invalid_credentials",
                ),
            }),
        })
    } else {
        None
    };
    match grant_type {
        Some(grant_types::PASSWORD) => {
            if let Some(Ok(principal)) = password_authentication.as_ref()
                && let Err(response) =
                    enforce_grant_app_access(&state, &principal.principal.id).await
            {
                return response;
            }
        }
        Some(grant_types::REFRESH_TOKEN) => {
            if let Some(refresh_token) = params.get_first(parameter_names::REFRESH_TOKEN)
                && let Ok(Some(user_id)) =
                    grant_user_id_for_token(&state, refresh_token, TokenType::RefreshToken).await
            {
                if let Err(response) = enforce_enabled_user(&state, &user_id).await {
                    return response;
                }
                if let Err(response) = enforce_grant_app_access(&state, &user_id).await {
                    return response;
                }
            }
        }
        Some(grant_types::AUTHORIZATION_CODE) => {
            if let Some(code) = params.get_first(parameter_names::CODE)
                && let Ok(Some(user_id)) =
                    grant_user_id_for_token(&state, code, TokenType::Code).await
                && let Err(response) = enforce_grant_app_access(&state, &user_id).await
            {
                return response;
            }
        }
        _ => {}
    }
    let state_for_token = state.clone();
    let result = tokio::task::spawn_blocking(move || {
        token_core(
            &state_for_token,
            &params,
            &material,
            client,
            password_authentication,
        )
    })
    .await;
    result.unwrap_or_else(|_| internal_error_response())
}

fn introspect_core(
    state: &OidcState,
    params: &RequestParameters,
    authorization: Option<&str>,
) -> Response {
    let client = match authenticate_client_for_state(state, authorization, params) {
        Ok(client) => client,
        Err(error) => return client_auth_failure(&error),
    };
    let _ = client;
    let token = match required_param(params, parameter_names::TOKEN, TOKEN_REQUEST_ERROR_URI) {
        Ok(value) => value,
        Err(error) => return oauth_error(&error),
    };
    match single_param(
        params,
        parameter_names::TOKEN_TYPE_HINT,
        TOKEN_REQUEST_ERROR_URI,
    ) {
        Ok(_) => {}
        Err(error) => return oauth_error(&error),
    }
    match introspect_token(
        state.authorizations.as_ref(),
        state.clients.as_ref(),
        &token,
        Utc::now(),
    ) {
        Ok(introspection) => {
            let mut response = Json(introspection).into_response();
            no_store(&mut response);
            response
        }
        Err(error) => oidc_error_response(error),
    }
}

pub async fn introspect(
    State(state): State<OidcState>,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    let params = RequestParameters::from_query(std::str::from_utf8(&body).unwrap_or(""));
    let authorization = authorization_header(&headers);
    let state_for_introspect = state.clone();
    let result = tokio::task::spawn_blocking(move || {
        introspect_core(&state_for_introspect, &params, authorization.as_deref())
    })
    .await;
    result.unwrap_or_else(|_| internal_error_response())
}

fn revoke_core(
    state: &OidcState,
    params: &RequestParameters,
    authorization: Option<&str>,
) -> Response {
    let client = match authenticate_client_for_state(state, authorization, params) {
        Ok(client) => client,
        Err(error) => return client_auth_failure(&error),
    };
    let token = match required_param(params, parameter_names::TOKEN, TOKEN_REQUEST_ERROR_URI) {
        Ok(value) => value,
        Err(error) => return oauth_error(&error),
    };
    let token_type_hint = match single_param(
        params,
        parameter_names::TOKEN_TYPE_HINT,
        TOKEN_REQUEST_ERROR_URI,
    ) {
        Ok(value) => value,
        Err(error) => return oauth_error(&error),
    };
    let request = TokenRevocationRequest::new(token, token_type_hint, Some(client));
    match TokenRevocationProvider::new(state.authorizations.clone()).authenticate(&request) {
        Ok(_) => {
            let mut response = StatusCode::OK.into_response();
            no_store(&mut response);
            response
        }
        Err(error) => oidc_error_response(error),
    }
}

pub async fn revoke(State(state): State<OidcState>, headers: HeaderMap, body: Bytes) -> Response {
    let params = RequestParameters::from_query(std::str::from_utf8(&body).unwrap_or(""));
    let authorization = authorization_header(&headers);
    let state_for_revoke = state.clone();
    let result = tokio::task::spawn_blocking(move || {
        revoke_core(&state_for_revoke, &params, authorization.as_deref())
    })
    .await;
    result.unwrap_or_else(|_| internal_error_response())
}

fn userinfo_error(code: &str, app_scoped: bool) -> Response {
    let status = match code {
        error_codes::INVALID_TOKEN => StatusCode::UNAUTHORIZED,
        error_codes::INSUFFICIENT_SCOPE => StatusCode::FORBIDDEN,
        _ => StatusCode::BAD_REQUEST,
    };
    let error = OAuth2Error {
        error_code: code.to_string(),
        description: None,
        uri: app_scoped.then(|| OIDC_ERROR_URI.to_string()),
    };
    let body = OAuth2ErrorResponse::from_error(&error);
    let mut response = (status, Json(body)).into_response();
    if status == StatusCode::UNAUTHORIZED {
        response
            .headers_mut()
            .insert(header::WWW_AUTHENTICATE, HeaderValue::from_static("Bearer"));
    }
    response
}

fn userinfo_core(state: &OidcState, token: &str) -> Response {
    let authorization = match state
        .authorizations
        .find_by_token(token, Some(TokenType::AccessToken))
    {
        Ok(Some(authorization)) => authorization,
        Ok(None) => return userinfo_error(error_codes::INVALID_TOKEN, state.app_scoped),
        Err(_) => return internal_error_response(),
    };
    let now = Utc::now();
    let Some(access_token) = authorization.access_token() else {
        return userinfo_error(error_codes::INVALID_TOKEN, state.app_scoped);
    };
    if !access_token.is_active(now) {
        return userinfo_error(error_codes::INVALID_TOKEN, state.app_scoped);
    }
    if !access_token.token.scopes.contains(scopes::OPENID) {
        return userinfo_error(error_codes::INSUFFICIENT_SCOPE, state.app_scoped);
    }
    let Some(id_token) = authorization.id_token() else {
        return userinfo_error(error_codes::INVALID_TOKEN, state.app_scoped);
    };
    let mut claims = serde_json::Map::new();
    let source = &id_token.token.claims;
    let include = |name: &str, claims: &mut serde_json::Map<String, Value>| {
        if let Some(value) = source.get(name) {
            claims.insert(name.to_string(), value.clone());
        }
    };
    include("sub", &mut claims);
    if access_token.token.scopes.contains(scopes::EMAIL) {
        include("email", &mut claims);
        include("email_verified", &mut claims);
    }
    if access_token.token.scopes.contains(scopes::PHONE) {
        include("phone_number", &mut claims);
        include("phone_number_verified", &mut claims);
    }
    if access_token.token.scopes.contains(scopes::PROFILE) {
        for name in [
            "name",
            "family_name",
            "given_name",
            "middle_name",
            "nickname",
            "preferred_username",
            "profile",
            "picture",
            "website",
            "gender",
            "birthdate",
            "zoneinfo",
            "locale",
            "updated_at",
        ] {
            include(name, &mut claims);
        }
        if !claims.contains_key("picture") {
            claims.insert("picture".to_string(), Value::Null);
        }
    }
    if access_token.token.scopes.contains("address") {
        include("address", &mut claims);
    }
    Json(Value::Object(claims)).into_response()
}

pub async fn userinfo(State(state): State<OidcState>, headers: HeaderMap) -> Response {
    let Some(token) = bearer_token(&headers) else {
        return userinfo_error(error_codes::INVALID_TOKEN, state.app_scoped);
    };
    let state_for_userinfo = state.clone();
    let result =
        tokio::task::spawn_blocking(move || userinfo_core(&state_for_userinfo, &token)).await;
    result.unwrap_or_else(|_| internal_error_response())
}

fn logout_parameters(method: &Method, query: Option<&str>, body: &Bytes) -> RequestParameters {
    if method == Method::GET {
        RequestParameters::from_query(query.unwrap_or(""))
    } else {
        RequestParameters::from_query(std::str::from_utf8(body).unwrap_or(""))
    }
}

fn logout_core(state: &OidcState, request: LogoutRequest) -> Result<LogoutSuccess, OidcError> {
    let provider = LogoutProvider::new(state.clients.clone(), state.authorizations.clone());
    let authentication = provider.authenticate(&request)?;
    let redirect = if authentication.should_redirect() {
        authentication
            .redirect_uri()?
            .unwrap_or_else(|| "/".to_string())
    } else {
        "/".to_string()
    };
    Ok(LogoutSuccess {
        redirect,
        should_logout_session: authentication.should_logout_session(),
        session_id: authentication.session_id.clone(),
    })
}

pub async fn logout(
    State(state): State<OidcState>,
    method: Method,
    uri: Uri,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    let mut response = logout_inner(State(state), method, uri, headers, body).await;
    let header = crate::remember_me::clear_remember_me_cookie_header(
        web::options().cookie_domain.as_deref(),
    );
    web::append_cookie(response.headers_mut(), header);
    response
}

async fn logout_inner(
    State(state): State<OidcState>,
    method: Method,
    uri: Uri,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    let params = logout_parameters(&method, uri.query(), &body);
    let logout_uri = LOGOUT_VALIDATION_ERROR_URI;
    let id_token_hint = match required_param(&params, parameter_names::ID_TOKEN_HINT, logout_uri) {
        Ok(value) => value,
        Err(error) => return oauth_error(&error),
    };
    let client_id = match single_param(&params, parameter_names::CLIENT_ID, logout_uri) {
        Ok(value) => value,
        Err(error) => return oauth_error(&error),
    };
    let post_logout_redirect_uri = match single_param(
        &params,
        parameter_names::POST_LOGOUT_REDIRECT_URI,
        logout_uri,
    ) {
        Ok(value) => value,
        Err(error) => return oauth_error(&error),
    };
    let state_value = match single_param(&params, parameter_names::STATE, logout_uri) {
        Ok(value) => value,
        Err(error) => return oauth_error(&error),
    };
    let session_id = session_id_from_headers(&headers);
    let loaded = match load_principal(&state, session_id.as_deref()).await {
        Ok(value) => value,
        Err(()) => return internal_error_response(),
    };
    let username = loaded
        .as_ref()
        .map(|(authentication, _)| authentication.username.clone());
    let principal = loaded.map(|(_, principal)| principal);
    let request = LogoutRequest {
        id_token_hint: Some(id_token_hint),
        client_id,
        post_logout_redirect_uri,
        state: state_value,
        session_id: session_id.clone(),
        principal,
    };
    let state_for_logout = state.clone();
    let result = tokio::task::spawn_blocking(move || logout_core(&state_for_logout, request)).await;
    let success = match result {
        Ok(Ok(success)) => success,
        Ok(Err(OidcError::OAuth(error))) => return oauth_error(&error),
        _ => return internal_error_response(),
    };
    let mut response = redirect(&success.redirect);
    if success.should_logout_session
        && let Some(session_id) = success.session_id.as_deref()
    {
        if state.sessions.remove_session(session_id).await.is_err() {
            return internal_error_response();
        }
        if let Some(pool) = state.pool.as_ref() {
            crate::logout_notification::enqueue_logout_notifications_for_session(pool, session_id)
                .await;
        }
        if let Some(dispatcher) = state.back_channel_logout.as_ref()
            && dispatcher.dispatch(session_id, Utc::now()).await.is_err()
        {
            return internal_error_response();
        }
        brainid_core::security::session_termination::notify_session_revoked(
            state.session_revoked.as_deref(),
            session_id,
        );
        response
            .extensions_mut()
            .insert(web::SessionCookie(String::new()));
        if let Some(username) = username.as_deref()
            && let (Some(pool), Some(redis)) = (state.pool.as_ref(), state.redis.as_ref())
        {
            let revocation = crate::session_termination::PgSessionRevocation::new(
                redis.clone(),
                state.back_channel_logout.clone(),
                state.session_revoked.clone(),
                pool.clone(),
            );
            if revocation
                .revoke_and_expire_sessions(username, None)
                .await
                .is_err()
            {
                return internal_error_response();
            }
        }
    }
    response
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::HashMap;
    use std::sync::{Mutex, OnceLock};

    use axum::Router;
    use axum::body::Body;
    use axum::http::Request as HttpRequest;
    use axum::routing::{get, post};
    use brainid_protocol_hosting::consent::ConsentService as UnifiedConsentService;
    use brainid_protocol_oidc::client::{
        ClientSettings, InMemoryRegisteredClientRepository, OidcClientConfig, TokenSettings,
        registered_client_from_config,
    };
    use brainid_protocol_oidc::constants::client_authentication_methods;
    use brainid_protocol_oidc::error::OidcError;
    use brainid_protocol_oidc::principal::SessionInformation;
    use brainid_protocol_oidc::services::{
        InMemoryAuthorizationConsentService, InMemoryAuthorizationService,
    };
    use brainid_protocol_oidc::token_generation::ExchangeLock;
    use brainid_protocol_oidc::validation::code_challenge_s256;
    use chrono::Duration;
    use http_body_util::BodyExt;
    use tower::ServiceExt;

    use crate::oidc::RedisStringStore;

    #[derive(Default)]
    struct MemoryStringStore {
        value: Mutex<Option<String>>,
    }

    #[async_trait]
    impl RedisStringStore for MemoryStringStore {
        async fn get(&self, _key: &str) -> Result<Option<String>, BrainIdException> {
            Ok(self.value.lock().unwrap().clone())
        }

        async fn set(&self, _key: &str, value: &str) -> Result<(), BrainIdException> {
            *self.value.lock().unwrap() = Some(value.to_string());
            Ok(())
        }
    }

    fn shared_jwk() -> brainid_application_oidc::RsaJwk {
        static JWK: OnceLock<brainid_application_oidc::RsaJwk> = OnceLock::new();
        JWK.get_or_init(|| {
            let (private, public) = brainid_support::crypto::generate_rsa_key_pair(2048).unwrap();
            brainid_application_oidc::RsaJwk::from_rsa_keys("test-kid", &private, &public).unwrap()
        })
        .clone()
    }

    async fn test_jwk_source() -> Arc<InternalJwkSource> {
        let stored = serde_json::to_string(&shared_jwk()).unwrap();
        let store = Arc::new(MemoryStringStore {
            value: Mutex::new(Some(stored)),
        });
        Arc::new(
            InternalJwkSource::new(store, "brainid")
                .with_master_key(brainid_support::crypto::generate_aes_key()),
        )
    }

    fn secret_hash() -> String {
        static HASH: OnceLock<String> = OnceLock::new();
        HASH.get_or_init(|| Argon2PasswordEncoder.encode("secret").unwrap())
            .clone()
    }

    #[test]
    fn verify_client_secret_prefers_argon2_hashes_and_compares_legacy_secrets_in_constant_time() {
        let hashed = RegisteredClient::builder()
            .id("hashed")
            .client_id("hashed")
            .client_secret(secret_hash())
            .client_authentication_method(client_authentication_methods::CLIENT_SECRET_BASIC)
            .authorization_grant_type(grant_types::AUTHORIZATION_CODE)
            .redirect_uri("https://app.example.com/callback")
            .build();
        assert!(
            verify_client_secret(
                &hashed,
                client_authentication_methods::CLIENT_SECRET_BASIC,
                "secret",
                true,
            )
            .is_ok()
        );
        assert!(
            verify_client_secret(
                &hashed,
                client_authentication_methods::CLIENT_SECRET_BASIC,
                "wrong",
                true,
            )
            .is_err()
        );
        let envelope = brainid_support::crypto::encode_client_secret_envelope(
            &Argon2PasswordEncoder.encode("secret").unwrap(),
            "v1:unused-encrypted-copy",
        );
        let wrapped = RegisteredClient::builder()
            .id("wrapped")
            .client_id("wrapped")
            .client_secret(envelope)
            .client_authentication_method(client_authentication_methods::CLIENT_SECRET_BASIC)
            .authorization_grant_type(grant_types::AUTHORIZATION_CODE)
            .redirect_uri("https://app.example.com/callback")
            .build();
        assert!(
            verify_client_secret(
                &wrapped,
                client_authentication_methods::CLIENT_SECRET_BASIC,
                "secret",
                true,
            )
            .is_ok()
        );
        assert!(
            verify_client_secret(
                &wrapped,
                client_authentication_methods::CLIENT_SECRET_BASIC,
                "secret-extra",
                true,
            )
            .is_err()
        );
        let legacy = RegisteredClient::builder()
            .id("legacy")
            .client_id("legacy")
            .client_secret("plain-secret")
            .client_authentication_method(client_authentication_methods::CLIENT_SECRET_POST)
            .authorization_grant_type(grant_types::AUTHORIZATION_CODE)
            .redirect_uri("https://app.example.com/callback")
            .build();
        for presented in [
            "plain-secret",
            "plain-secret",
            "plain-secret-extra",
            "short",
        ] {
            let expected_ok = presented == "plain-secret";
            assert_eq!(
                verify_client_secret(
                    &legacy,
                    client_authentication_methods::CLIENT_SECRET_POST,
                    presented,
                    true,
                )
                .is_ok(),
                expected_ok,
                "{presented}"
            );
        }
        let noop = RegisteredClient::builder()
            .id("noop")
            .client_id("noop")
            .client_secret("{noop}plain")
            .client_authentication_method(client_authentication_methods::CLIENT_SECRET_POST)
            .authorization_grant_type(grant_types::AUTHORIZATION_CODE)
            .redirect_uri("https://app.example.com/callback")
            .build();
        assert!(
            verify_client_secret(
                &noop,
                client_authentication_methods::CLIENT_SECRET_POST,
                "plain",
                true,
            )
            .is_err()
        );
    }

    fn test_user() -> UserPrincipal {
        UserPrincipal {
            id: "user-1".into(),
            username: "alice".into(),
            email: Some("alice@example.com".into()),
            email_verified: Some(true),
            phone: Some("13800000000".into()),
            phone_verified: Some(true),
            nick_name: Some("Alice".into()),
            avatar: None,
            update_time: Some(
                DateTime::parse_from_rfc3339("2026-01-01T12:34:56Z")
                    .unwrap()
                    .with_timezone(&Utc),
            ),
            user_type: Some("user".into()),
        }
    }

    fn test_client(
        require_consent: bool,
        require_proof_key: bool,
        client_secret_post: bool,
    ) -> RegisteredClient {
        let mut builder = RegisteredClient::builder()
            .id("internal-uc")
            .client_id("uc")
            .client_name("BrainID uc")
            .client_secret(secret_hash())
            .client_authentication_method(client_authentication_methods::CLIENT_SECRET_BASIC)
            .authorization_grant_type(grant_types::AUTHORIZATION_CODE)
            .authorization_grant_type(grant_types::REFRESH_TOKEN)
            .redirect_uri("https://client.example.com/callback")
            .post_logout_redirect_uri("https://client.example.com/logged-out")
            .scope(scopes::OPENID)
            .scope(scopes::PROFILE)
            .scope(scopes::EMAIL)
            .scope(scopes::PHONE)
            .client_settings(ClientSettings {
                require_authorization_consent: require_consent,
                require_proof_key,
                token_endpoint_authentication_signing_algorithm: None,
                back_channel_logout_uri: None,
            })
            .token_settings(TokenSettings {
                access_token_time_to_live: Duration::minutes(10),
                refresh_token_time_to_live: Duration::hours(8),
                reuse_refresh_tokens: false,
                ..TokenSettings::default()
            });
        if client_secret_post {
            builder = builder
                .client_authentication_method(client_authentication_methods::CLIENT_SECRET_POST);
        }
        builder.build()
    }

    struct TestSessions {
        sessions: Mutex<HashMap<String, SessionAuthentication>>,
        saved: Mutex<HashMap<String, SavedRedirect>>,
        removed: Mutex<Vec<String>>,
        touched: Mutex<Vec<String>>,
    }

    impl TestSessions {
        fn new() -> Self {
            Self {
                sessions: Mutex::new(HashMap::new()),
                saved: Mutex::new(HashMap::new()),
                removed: Mutex::new(Vec::new()),
                touched: Mutex::new(Vec::new()),
            }
        }

        fn authenticate(&self, session_id: &str) {
            self.sessions.lock().unwrap().insert(
                session_id.to_string(),
                SessionAuthentication {
                    user_id: "user-1".into(),
                    username: "alice".into(),
                    need_change_password: false,
                    authenticated_at: Some(Utc::now() - Duration::seconds(60)),
                    applications: Vec::new(),
                    authorities: Vec::new(),
                    provider_type: Some("username_password".into()),
                },
            );
        }
    }

    #[async_trait]
    impl OidcSessions for TestSessions {
        async fn authentication(
            &self,
            session_id: &str,
        ) -> Result<Option<SessionAuthentication>, BrainIdException> {
            Ok(self.sessions.lock().unwrap().get(session_id).cloned())
        }

        async fn save_saved_request(
            &self,
            session_id: &str,
            saved: &SavedRedirect,
        ) -> Result<(), BrainIdException> {
            self.saved
                .lock()
                .unwrap()
                .insert(session_id.to_string(), saved.clone());
            Ok(())
        }

        async fn remove_saved_request(&self, session_id: &str) -> Result<(), BrainIdException> {
            self.saved.lock().unwrap().remove(session_id);
            Ok(())
        }

        async fn remove_session(&self, session_id: &str) -> Result<(), BrainIdException> {
            self.removed.lock().unwrap().push(session_id.to_string());
            self.sessions.lock().unwrap().remove(session_id);
            Ok(())
        }

        async fn touch_last_access(&self, session_id: &str) -> Result<(), BrainIdException> {
            self.touched.lock().unwrap().push(session_id.to_string());
            Ok(())
        }
    }

    struct TestUsers {
        users: Mutex<HashMap<String, UserPrincipal>>,
    }

    #[async_trait]
    impl OidcUserLookup for TestUsers {
        async fn find_user_principal(
            &self,
            user_id: &str,
        ) -> Result<Option<UserPrincipal>, BrainIdException> {
            Ok(self.users.lock().unwrap().get(user_id).cloned())
        }
    }

    struct TestPasswordAuthenticator;

    #[async_trait]
    impl OidcPasswordAuthenticator for TestPasswordAuthenticator {
        async fn authenticate_password(
            &self,
            username: &str,
            password: &str,
        ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
            let mut user = test_user();
            if matches!(username, "alice" | "alice@example.com" | "13800000000") {
                user.username = "alice".into();
            } else if username == "alice-email" {
                user.username = "alice".into();
                user.username = "alice".into();
            } else {
                return Err(PasswordAuthenticationError::UsernameNotFound);
            }
            if password != "secret" {
                return Err(PasswordAuthenticationError::BadCredentials {
                    description: "bad credentials".into(),
                });
            }
            Ok(PrincipalAuthentication::authenticated(user)
                .with_authorities(vec![FactorAuthority::password(Some(Utc::now()))]))
        }
    }

    struct TestRegistry {
        sessions: Mutex<Vec<SessionInformation>>,
    }

    impl SessionRegistry for TestRegistry {
        fn get_all_sessions(
            &self,
            principal: &str,
            _include_expired: bool,
        ) -> Result<Vec<SessionInformation>, OidcError> {
            Ok(self
                .sessions
                .lock()
                .unwrap()
                .iter()
                .filter(|session| session.principal == principal)
                .cloned()
                .collect())
        }
    }

    #[derive(Default)]
    struct MemoryExchangeLock {
        held: Mutex<HashMap<String, String>>,
    }

    impl ExchangeLock for MemoryExchangeLock {
        fn try_lock(&self, key: &str, _ttl: Duration) -> Result<Option<String>, OidcError> {
            let mut held = self.held.lock().unwrap();
            if held.contains_key(key) {
                return Ok(None);
            }
            let token = uuid::Uuid::new_v4().to_string();
            held.insert(key.to_string(), token.clone());
            Ok(Some(token))
        }

        fn unlock(&self, key: &str, lease_token: &str) -> Result<(), OidcError> {
            let mut held = self.held.lock().unwrap();
            if held.get(key).map(String::as_str) == Some(lease_token) {
                held.remove(key);
            }
            Ok(())
        }
    }

    #[derive(Default)]
    struct RecordingDispatcher {
        dispatched_sessions: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl LogoutTokenDispatch for RecordingDispatcher {
        async fn dispatch(
            &self,
            session_id: &str,
            _now: DateTime<Utc>,
        ) -> Result<(), BrainIdException> {
            self.dispatched_sessions
                .lock()
                .unwrap()
                .push(session_id.to_string());
            Ok(())
        }
    }

    struct Fixture {
        authorizations: Arc<InMemoryAuthorizationService>,
        consents: Arc<InMemoryAuthorizationConsentService>,
        consent_service: Arc<brainid_protocol_hosting::consent::MemoryConsentService>,
        sessions: Arc<TestSessions>,
        users: Arc<TestUsers>,
        dispatched: Arc<RecordingDispatcher>,
        app: Router,
        state: OidcState,
    }

    fn app_for(state: OidcState) -> Router {
        Router::new()
            .route("/oauth2/authorize", get(authorize).post(authorize))
            .route("/oauth2/token", post(token))
            .route("/oauth2/introspect", post(introspect))
            .route("/oauth2/revoke", post(revoke))
            .route("/userinfo", get(userinfo).post(userinfo))
            .route("/oauth2/userinfo", get(userinfo).post(userinfo))
            .route("/connect/logout", get(logout).post(logout))
            .route(
                "/oauth2/device_authorization",
                post(crate::oidc_device::device_authorization),
            )
            .route(
                "/oauth2/device_verification",
                get(crate::oidc_device::device_verification)
                    .post(crate::oidc_device::device_verification),
            )
            .with_state(state)
    }

    async fn fixture_with(
        client: RegisteredClient,
        authenticated: bool,
        registry_sessions: Vec<SessionInformation>,
    ) -> Fixture {
        fixture_with_authenticator(
            client,
            authenticated,
            registry_sessions,
            Arc::new(TestPasswordAuthenticator),
        )
        .await
    }

    async fn fixture_with_authenticator(
        client: RegisteredClient,
        authenticated: bool,
        registry_sessions: Vec<SessionInformation>,
        password_authenticator: Arc<dyn OidcPasswordAuthenticator>,
    ) -> Fixture {
        fixture_with_state_options(
            client,
            authenticated,
            registry_sessions,
            password_authenticator,
            None,
            false,
            None,
        )
        .await
    }

    async fn fixture_with_state_options(
        client: RegisteredClient,
        authenticated: bool,
        registry_sessions: Vec<SessionInformation>,
        password_authenticator: Arc<dyn OidcPasswordAuthenticator>,
        pool: Option<sqlx::PgPool>,
        app_scoped: bool,
        app_config: Option<OidcClientConfig>,
    ) -> Fixture {
        let clients = Arc::new(InMemoryRegisteredClientRepository::with_clients([client]));
        let authorizations = Arc::new(InMemoryAuthorizationService::new());
        let consents = Arc::new(InMemoryAuthorizationConsentService::new());
        let sessions = Arc::new(TestSessions::new());
        if authenticated {
            sessions.authenticate("session-1");
        }
        let users = Arc::new(TestUsers {
            users: Mutex::new(HashMap::from([("user-1".to_string(), test_user())])),
        });
        let lookup_users = users.clone();
        let registry = Arc::new(TestRegistry {
            sessions: Mutex::new(registry_sessions),
        });
        let dispatched = Arc::new(RecordingDispatcher::default());
        let consent_service =
            Arc::new(brainid_protocol_hosting::consent::MemoryConsentService::new());
        if let Some(config) = app_config.as_ref() {
            consent_service.insert_app(brainid_protocol_hosting::consent::ConsentAppInfo {
                app_id: config.app_id.clone(),
                app_code: config.app_code.clone(),
                app_name: config.app_name.clone(),
                app_icon: None,
                enabled: true,
                require_auth_consent: config.require_auth_consent.unwrap_or(false),
            });
        }
        let state = OidcState {
            issuer: "https://auth.example.com".into(),
            auth_login_url: "https://auth.example.com/login".into(),
            jwk_source: test_jwk_source().await,
            clients,
            authorizations: authorizations.clone(),
            consents: consents.clone(),
            exchange_lock: Arc::new(MemoryExchangeLock::default()),
            session_registry: registry,
            sessions: sessions.clone(),
            users: lookup_users,
            back_channel_logout: Some(dispatched.clone()),
            session_revoked: None,
            authorization_endpoint: "https://auth.example.com/oauth2/authorize".into(),
            password_authenticator: Some(password_authenticator),
            app_access: None,
            device_authorizations: Some(Arc::new(
                crate::oidc_device::MemoryDeviceAuthorizationStore::default(),
            )),
            device_verification_uri: "https://auth.example.com/oauth2/device_verification".into(),
            app_scoped,
            id_token_time_to_live: None,
            app_config,
            pool,
            redis: None,
            auth_public_base_url: "https://auth.example.com".into(),
            unified_consent: app_scoped.then(|| {
                consent_service.clone()
                    as Arc<dyn brainid_protocol_hosting::consent::ConsentService>
            }),
            audit: None,
        };
        let app = app_for(state.clone());
        Fixture {
            authorizations,
            consents,
            consent_service,
            sessions,
            users,
            dispatched,
            app,
            state,
        }
    }

    async fn fixture(authenticated: bool) -> Fixture {
        fixture_with(
            test_client(false, true, false),
            authenticated,
            vec![SessionInformation::new("alice", "session-1", Utc::now())],
        )
        .await
    }

    const VERIFIER: &str = "abcdefghijklmnopqrstuvwxyz0123456789ABCDEFGHIJKLMNOPQRSTUV";

    fn session_cookie() -> String {
        session_cookie_for("session-1")
    }

    fn session_cookie_for(session_id: &str) -> String {
        format!(
            "{}={}",
            web::SESSION_COOKIE_NAME,
            web::session_cookie_value(session_id)
        )
    }

    const CSRF_VALUE: &str = "csrf-token";

    fn csrf_cookie_header() -> String {
        format!("{}={}", web::CSRF_COOKIE_NAME, CSRF_VALUE)
    }

    fn cookie_with_csrf() -> String {
        format!("{}; {}", session_cookie(), csrf_cookie_header())
    }

    fn html_input_value(html: &str, name: &str) -> String {
        let marker = format!("name=\"{name}\" value=\"");
        let start = html.find(&marker).unwrap() + marker.len();
        let end = html[start..].find('"').unwrap();
        html[start..start + end].to_string()
    }

    fn authorize_uri(scope: &str, extra: &str) -> String {
        let challenge = code_challenge_s256(VERIFIER);
        format!(
            "/oauth2/authorize?response_type=code&client_id=uc&redirect_uri={}&scope={}&state=state-value&nonce=nonce-value&code_challenge={}&code_challenge_method=S256{}",
            urlencoding::encode("https://client.example.com/callback"),
            urlencoding::encode(scope),
            challenge,
            extra,
        )
    }

    async fn send(app: &Router, request: HttpRequest<Body>) -> Response {
        app.clone().oneshot(request).await.unwrap()
    }

    async fn body_json(response: Response) -> Value {
        let bytes = response.into_body().collect().await.unwrap().to_bytes();
        serde_json::from_slice(&bytes).unwrap_or(Value::Null)
    }

    fn basic(client_id: &str, secret: &str) -> String {
        format!("Basic {}", STANDARD.encode(format!("{client_id}:{secret}")))
    }

    fn form(pairs: &[(&str, &str)]) -> String {
        url::form_urlencoded::Serializer::new(String::new())
            .extend_pairs(pairs.iter().copied())
            .finish()
    }

    async fn post_form(
        app: &Router,
        uri: &str,
        authorization: Option<&str>,
        body: String,
    ) -> Response {
        let mut builder = HttpRequest::builder()
            .method("POST")
            .uri(uri)
            .header("content-type", "application/x-www-form-urlencoded");
        if let Some(authorization) = authorization {
            builder = builder.header("authorization", authorization);
        }
        send(app, builder.body(Body::from(body)).unwrap()).await
    }

    fn decode_jwt(token: &str) -> Value {
        let payload = token.split('.').nth(1).unwrap();
        let bytes = base64::engine::general_purpose::URL_SAFE_NO_PAD
            .decode(payload)
            .unwrap();
        serde_json::from_slice(&bytes).unwrap()
    }

    fn code_from_redirect(response: &Response) -> String {
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap();
        let url = url::Url::parse(location).unwrap();
        url.query_pairs()
            .find(|(key, _)| key == "code")
            .map(|(_, value)| value.into_owned())
            .unwrap()
    }

    async fn obtain_tokens(fixture: &Fixture, scope: &str) -> Value {
        let request = HttpRequest::builder()
            .uri(authorize_uri(scope, ""))
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        let code = code_from_redirect(&response);
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", "https://client.example.com/callback"),
                ("code_verifier", VERIFIER),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        body_json(response).await
    }

    #[tokio::test]
    async fn unauthenticated_authorize_redirects_to_login_and_saves_request() {
        let fixture = fixture(false).await;
        let request = HttpRequest::builder()
            .uri(authorize_uri("openid profile", ""))
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            response.headers().get(header::LOCATION).unwrap(),
            "https://auth.example.com/login"
        );
        let session_id = response
            .extensions()
            .get::<web::SessionCookie>()
            .expect("new session cookie")
            .0
            .clone();
        let saved = fixture.sessions.saved.lock().unwrap();
        let saved = saved.get(&session_id).expect("saved request");
        assert_eq!(
            saved.action.as_deref(),
            Some("https://auth.example.com/oauth2/authorize")
        );
        assert!(
            saved
                .raw_query
                .as_deref()
                .unwrap()
                .contains("response_type=code")
        );
        assert!(
            saved
                .raw_query
                .as_deref()
                .unwrap()
                .contains("code_challenge=")
        );
    }

    #[tokio::test]
    async fn authenticated_authorize_issues_code_with_authorization_request() {
        let fixture = fixture(true).await;
        let request = HttpRequest::builder()
            .uri(authorize_uri("openid profile", ""))
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        let code = code_from_redirect(&response);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap();
        let url = url::Url::parse(location).unwrap();
        assert_eq!(
            url.query_pairs()
                .find(|(key, _)| key == "state")
                .map(|(_, value)| value.into_owned()),
            Some("state-value".to_string())
        );
        let authorization = fixture
            .authorizations
            .find_by_token(&code, Some(TokenType::Code))
            .unwrap()
            .expect("stored authorization");
        assert_eq!(authorization.registered_client_id, "internal-uc");
        assert_eq!(authorization.principal_name, "alice");
        assert!(authorization.authorized_scopes.contains("profile"));
        let stored = authorization.authorization_request().unwrap().unwrap();
        assert_eq!(stored.client_id, "uc");
        assert_eq!(stored.state.as_deref(), Some("state-value"));
        assert_eq!(
            stored
                .additional_parameters
                .get("nonce")
                .and_then(Value::as_str),
            Some("nonce-value")
        );
        assert!(authorization.principal_authentication().unwrap().is_some());
    }

    #[tokio::test]
    async fn authorize_rejects_invalid_redirect_uri_without_redirecting() {
        let fixture = fixture(true).await;
        let uri = "/oauth2/authorize?response_type=code&client_id=uc&redirect_uri=https%3A%2F%2Fevil.example.com%2Fcallback&scope=openid+profile&state=state-value&code_challenge=abc&code_challenge_method=S256";
        let request = HttpRequest::builder()
            .uri(uri)
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert!(response.headers().get(header::LOCATION).is_none());
        let body = body_json(response).await;
        assert_eq!(body["error"], "invalid_request");
    }

    #[tokio::test]
    async fn authorize_redirects_pkce_missing_error_to_client() {
        let fixture = fixture(true).await;
        let uri = "/oauth2/authorize?response_type=code&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid&state=state-value";
        let request = HttpRequest::builder()
            .uri(uri)
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap();
        assert!(location.starts_with("https://client.example.com/callback?"));
        assert!(location.contains("error=invalid_request"));
        assert!(location.contains("state=state-value"));
    }

    #[tokio::test]
    async fn authorization_code_exchange_issues_jwt_access_refresh_and_id_token() {
        let fixture = fixture(true).await;
        let tokens = obtain_tokens(&fixture, "openid profile email phone").await;
        assert_eq!(tokens["token_type"], "Bearer");
        assert!(tokens["expires_in"].as_i64().unwrap() > 0);
        let access_token = tokens["access_token"].as_str().unwrap();
        assert_eq!(access_token.split('.').count(), 3);
        let access = decode_jwt(access_token);
        assert_eq!(access["iss"], "https://auth.example.com");
        assert_eq!(access["sub"], "user-1");
        assert_eq!(access["aud"], "uc");
        assert_eq!(access["user_type"], "user");
        assert!(
            access["scope"]
                .as_array()
                .unwrap()
                .contains(&Value::String("profile".into()))
        );
        assert_eq!(access["nbf"], access["iat"]);
        let id_token = tokens["id_token"].as_str().unwrap();
        assert_eq!(decode_jwt(id_token)["sub"], "user-1");
        let id_claims = decode_jwt(id_token);
        assert_eq!(id_claims["aud"], "uc");
        assert_eq!(id_claims["azp"], "uc");
        assert_eq!(id_claims["nonce"], "nonce-value");
        assert_eq!(id_claims["email"], "alice@example.com");
        assert_eq!(id_claims["email_verified"], true);
        assert_eq!(id_claims["preferred_username"], "alice");
        assert_eq!(id_claims["nickname"], "Alice");
        assert_eq!(
            id_claims["sid"],
            brainid_protocol_oidc::principal::hash_session_id("session-1")
        );
        assert!(id_claims["auth_time"].as_i64().is_some());
        assert_eq!(
            id_claims["exp"].as_i64().unwrap() - id_claims["iat"].as_i64().unwrap(),
            1800
        );
        assert!(tokens["refresh_token"].as_str().is_some());
    }

    #[tokio::test]
    async fn authorization_binds_sid_to_the_session_that_authorized() {
        let fixture = fixture_with(
            test_client(false, true, false),
            true,
            vec![
                SessionInformation::new("alice", "session-1", Utc::now()),
                SessionInformation::new("alice", "session-2", Utc::now() + Duration::seconds(60)),
            ],
        )
        .await;
        let tokens = obtain_tokens(&fixture, "openid profile").await;
        let id_token = tokens["id_token"].as_str().unwrap().to_string();
        let claims = decode_jwt(&id_token);
        assert_eq!(
            claims["sid"],
            brainid_protocol_oidc::principal::hash_session_id("session-1")
        );
        let uri = format!(
            "/connect/logout?id_token_hint={}&post_logout_redirect_uri={}&state=logout-state",
            urlencoding::encode(&id_token),
            urlencoding::encode("https://client.example.com/logged-out")
        );
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            fixture.sessions.removed.lock().unwrap().as_slice(),
            &["session-1".to_string()]
        );
        assert_eq!(
            fixture
                .dispatched
                .dispatched_sessions
                .lock()
                .unwrap()
                .as_slice(),
            &["session-1".to_string()]
        );
    }

    #[tokio::test]
    async fn authorization_code_requires_matching_pkce_verifier_and_single_use() {
        let fixture = fixture(true).await;
        let request = HttpRequest::builder()
            .uri(authorize_uri("openid", ""))
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        let code = code_from_redirect(&response);
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", "https://client.example.com/callback"),
                ("code_verifier", "wrong-verifier"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let body = body_json(response).await;
        assert_eq!(body["error"], "invalid_grant");
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", "https://client.example.com/callback"),
                ("code_verifier", VERIFIER),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", "https://client.example.com/callback"),
                ("code_verifier", VERIFIER),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let body = body_json(response).await;
        assert_eq!(body["error"], "invalid_grant");
        assert!(body.get("error_description").is_none());
        assert!(body.get("error_uri").is_none());
    }

    #[tokio::test]
    async fn token_client_auth_rejects_bad_secret_and_accepts_post_and_public_client() {
        let fixture = fixture(true).await;
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "wrong")),
            form(&[("grant_type", "authorization_code"), ("code", "missing")]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        assert_eq!(body_json(response).await["error"], "invalid_client");
        let post_fixture = fixture_with(test_client(false, true, true), true, vec![]).await;
        let response = post_form(
            &post_fixture.app,
            "/oauth2/token",
            None,
            form(&[
                ("grant_type", "refresh_token"),
                ("refresh_token", "missing"),
                ("client_id", "uc"),
                ("client_secret", "secret"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let body = body_json(response).await;
        assert_eq!(body["error"], "invalid_grant");
        assert!(body.get("error_description").is_none());
        assert!(body.get("error_uri").is_none());
    }

    #[tokio::test]
    async fn refresh_grant_rotates_refresh_token_and_keeps_id_token_session_claims() {
        let fixture = fixture(true).await;
        let tokens = obtain_tokens(&fixture, "openid profile").await;
        let refresh = tokens["refresh_token"].as_str().unwrap().to_string();
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[("grant_type", "refresh_token"), ("refresh_token", &refresh)]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let refreshed = body_json(response).await;
        let new_refresh = refreshed["refresh_token"].as_str().unwrap();
        assert_ne!(new_refresh, refresh);
        let id_claims = decode_jwt(refreshed["id_token"].as_str().unwrap());
        assert_eq!(
            id_claims["sid"],
            brainid_protocol_oidc::principal::hash_session_id("session-1")
        );
        assert!(id_claims["auth_time"].as_i64().is_some());
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[("grant_type", "refresh_token"), ("refresh_token", &refresh)]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_grant");
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "refresh_token"),
                ("refresh_token", new_refresh),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_grant");
    }

    #[tokio::test]
    async fn refresh_grant_rejects_accounts_that_are_no_longer_enabled() {
        let fixture = fixture(true).await;
        let tokens = obtain_tokens(&fixture, "openid profile").await;
        let refresh = tokens["refresh_token"].as_str().unwrap().to_string();
        fixture.users.users.lock().unwrap().clear();
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[("grant_type", "refresh_token"), ("refresh_token", &refresh)]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_grant");
    }

    #[tokio::test]
    async fn introspect_and_revoke_require_client_auth_and_update_token_state() {
        let fixture = fixture(true).await;
        let tokens = obtain_tokens(&fixture, "openid profile").await;
        let access = tokens["access_token"].as_str().unwrap();
        let response = post_form(
            &fixture.app,
            "/oauth2/introspect",
            Some(&basic("uc", "secret")),
            form(&[("token", access)]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let body = body_json(response).await;
        assert_eq!(body["active"], true);
        assert_eq!(body["client_id"], "uc");
        assert_eq!(body["token_type"], "Bearer");
        assert!(body["scope"].as_str().unwrap().contains("profile"));
        let response = post_form(
            &fixture.app,
            "/oauth2/introspect",
            None,
            form(&[("token", access)]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        let response = post_form(
            &fixture.app,
            "/oauth2/revoke",
            Some(&basic("uc", "secret")),
            form(&[("token", access), ("token_type_hint", "access_token")]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let response = post_form(
            &fixture.app,
            "/oauth2/introspect",
            Some(&basic("uc", "secret")),
            form(&[("token", access)]),
        )
        .await;
        assert_eq!(body_json(response).await["active"], false);
        let response = post_form(
            &fixture.app,
            "/oauth2/revoke",
            Some(&basic("uc", "secret")),
            form(&[("token", "unknown-token")]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
    }

    #[tokio::test]
    async fn userinfo_returns_scoped_claims_for_bearer_and_rejects_missing_openid() {
        let scoped = fixture(true).await;
        let tokens = obtain_tokens(&scoped, "openid profile email phone").await;
        let access = tokens["access_token"].as_str().unwrap();
        let request = HttpRequest::builder()
            .uri("/userinfo")
            .header("authorization", format!("Bearer {access}"))
            .body(Body::empty())
            .unwrap();
        let response = send(&scoped.app, request).await;
        assert_eq!(response.status(), StatusCode::OK);
        let body = body_json(response).await;
        assert_eq!(body["sub"], "user-1");
        assert_eq!(body["email"], "alice@example.com");
        assert_eq!(body["phone_number"], "13800000000");
        assert_eq!(body["preferred_username"], "alice");
        assert!(body.as_object().unwrap().contains_key("picture"));
        assert!(body["picture"].is_null());
        let request = HttpRequest::builder()
            .uri("/oauth2/userinfo")
            .body(Body::empty())
            .unwrap();
        let response = send(&scoped.app, request).await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        let body = body_json(response).await;
        assert_eq!(body["error"], "invalid_token");
        assert!(body.get("error_uri").is_none());
        let no_openid = fixture(true).await;
        let tokens = obtain_tokens(&no_openid, "profile").await;
        let access = tokens["access_token"].as_str().unwrap();
        let request = HttpRequest::builder()
            .uri("/userinfo")
            .header("authorization", format!("Bearer {access}"))
            .body(Body::empty())
            .unwrap();
        let response = send(&no_openid.app, request).await;
        assert_eq!(response.status(), StatusCode::FORBIDDEN);
        assert_eq!(body_json(response).await["error"], "insufficient_scope");
    }

    #[tokio::test]
    async fn logout_validates_id_token_hint_deletes_session_and_dispatches_back_channel() {
        let fixture = fixture(true).await;
        let tokens = obtain_tokens(&fixture, "openid").await;
        let id_token = tokens["id_token"].as_str().unwrap();
        let uri = format!(
            "/connect/logout?id_token_hint={}&post_logout_redirect_uri={}&state=logout-state",
            urlencoding::encode(id_token),
            urlencoding::encode("https://client.example.com/logged-out")
        );
        let request = HttpRequest::builder()
            .uri(&uri)
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            response.headers().get(header::LOCATION).unwrap(),
            "https://client.example.com/logged-out?state=logout-state"
        );
        assert_eq!(
            fixture.sessions.removed.lock().unwrap().as_slice(),
            &["session-1".to_string()]
        );
        assert_eq!(
            response
                .extensions()
                .get::<web::SessionCookie>()
                .map(|cookie| cookie.0.as_str()),
            Some("")
        );
        assert_eq!(
            fixture
                .dispatched
                .dispatched_sessions
                .lock()
                .unwrap()
                .as_slice(),
            &["session-1".to_string()]
        );
        let request = HttpRequest::builder()
            .uri("/connect/logout")
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_request");
    }

    #[tokio::test]
    async fn logout_accepts_a_previous_session_hint_after_relogin() {
        let fixture = fixture_with(
            test_client(false, true, false),
            true,
            vec![
                SessionInformation::new("alice", "session-1", Utc::now()),
                SessionInformation::new("alice", "session-2", Utc::now() + Duration::seconds(1)),
            ],
        )
        .await;
        let tokens = obtain_tokens(&fixture, "openid").await;
        let id_token = tokens["id_token"].as_str().unwrap();
        fixture.sessions.authenticate("session-2");
        let uri = format!(
            "/connect/logout?id_token_hint={}&post_logout_redirect_uri={}",
            urlencoding::encode(id_token),
            urlencoding::encode("https://client.example.com/logged-out")
        );
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie_for("session-2"))
                .body(Body::empty())
                .unwrap(),
        )
        .await;

        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            response.headers().get(header::LOCATION).unwrap(),
            "https://client.example.com/logged-out"
        );
        assert_eq!(
            fixture.sessions.removed.lock().unwrap().as_slice(),
            &["session-2".to_string()]
        );
        assert_eq!(
            fixture
                .dispatched
                .dispatched_sessions
                .lock()
                .unwrap()
                .as_slice(),
            &["session-2".to_string()]
        );
    }

    #[tokio::test]
    async fn consent_required_renders_form_and_post_approves_request() {
        let fixture = fixture_with(test_client(true, true, false), true, vec![]).await;
        let request = HttpRequest::builder()
            .uri(authorize_uri("openid profile", ""))
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::OK);
        assert!(
            response
                .headers()
                .get(header::CONTENT_TYPE)
                .unwrap()
                .to_str()
                .unwrap()
                .starts_with("text/html")
        );
        let html = String::from_utf8(
            response
                .into_body()
                .collect()
                .await
                .unwrap()
                .to_bytes()
                .to_vec(),
        )
        .unwrap();
        assert!(html.contains("name=\"state\""));
        assert!(html.contains("value=\"profile\""));
        let marker = "name=\"state\" value=\"";
        let start = html.find(marker).unwrap() + marker.len();
        let end = html[start..].find('"').unwrap();
        let consent_state = &html[start..start + end];
        let request = HttpRequest::builder()
            .method("POST")
            .uri("/oauth2/authorize")
            .header("content-type", "application/x-www-form-urlencoded")
            .header("cookie", session_cookie())
            .body(Body::from(form(&[
                ("client_id", "uc"),
                ("state", consent_state),
                ("scope", "profile"),
            ])))
            .unwrap();
        let response = send(&fixture.app, request).await;
        let code = code_from_redirect(&response);
        let stored = fixture
            .authorizations
            .find_by_token(&code, Some(TokenType::Code))
            .unwrap()
            .unwrap();
        assert!(stored.authorized_scopes.contains("openid"));
        assert!(stored.authorized_scopes.contains("profile"));
        let consent = fixture
            .consents
            .find_by_id("internal-uc", "alice")
            .unwrap()
            .unwrap();
        assert!(consent.scopes.contains("profile"));
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", "https://client.example.com/callback"),
                ("code_verifier", VERIFIER),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        assert!(body_json(response).await["id_token"].as_str().is_some());
    }

    #[tokio::test]
    async fn internal_client_registrations_authenticate_with_basic_and_reject_wrong_secret() {
        let registrations = crate::oidc::InternalClientRegistrations::new(
            &crate::oidc::InternalClientsConfig {
                uc_base_url: "https://uc.example.com".into(),
                mgt_base_url: "https://mgt.example.com".into(),
                uc_secret: "uc-secret".into(),
                mgt_secret: "mgt-secret".into(),
            },
            &Argon2PasswordEncoder,
        )
        .unwrap();
        let repo: Arc<dyn RegisteredClientRepository> = Arc::new(
            InMemoryRegisteredClientRepository::with_clients(registrations.into_clients()),
        );
        let client = authenticate_client(
            &repo,
            Some(&basic("uc", "uc-secret")),
            &RequestParameters::new(),
            false,
        )
        .unwrap();
        assert_eq!(client.registered_client.client_id, "uc");
        assert_eq!(
            client.authentication_method,
            client_authentication_methods::CLIENT_SECRET_BASIC
        );
        assert!(client.registered_client.client_settings.require_proof_key);
        assert!(
            authenticate_client(
                &repo,
                Some(&basic("uc", "wrong")),
                &RequestParameters::new(),
                false
            )
            .is_err()
        );
    }

    #[test]
    fn pkce_does_not_allow_secret_bearing_clients_to_skip_client_authentication() {
        let config = OidcClientConfig {
            app_id: "app-id".into(),
            app_name: "App".into(),
            client_id: "app-client".into(),
            client_secret: "plain-secret".into(),
            client_auth_methods: vec![
                client_authentication_methods::CLIENT_SECRET_BASIC.into(),
                client_authentication_methods::NONE.into(),
            ],
            auth_grant_types: vec![grant_types::AUTHORIZATION_CODE.into()],
            redirect_uris: vec!["https://app.example.com/callback".into()],
            require_proof_key: Some(true),
            ..Default::default()
        };
        let client = registered_client_from_config(&config);
        assert!(!client.has_authentication_method(client_authentication_methods::NONE));
        let repo: Arc<dyn RegisteredClientRepository> =
            Arc::new(InMemoryRegisteredClientRepository::with_clients([client]));
        let error = authenticate_client(
            &repo,
            None,
            &RequestParameters::from_query("client_id=app-client"),
            true,
        )
        .unwrap_err();
        assert_eq!(error.error_code, "invalid_client");
        let authenticated = authenticate_client(
            &repo,
            Some(&basic("app-client", "plain-secret")),
            &RequestParameters::new(),
            true,
        )
        .unwrap();
        assert_eq!(
            authenticated.authentication_method,
            client_authentication_methods::CLIENT_SECRET_BASIC
        );
    }

    fn password_client() -> RegisteredClient {
        RegisteredClient::builder()
            .id("internal-uc")
            .client_id("uc")
            .client_name("BrainID uc")
            .client_secret(secret_hash())
            .client_authentication_method(client_authentication_methods::CLIENT_SECRET_BASIC)
            .authorization_grant_type(grant_types::PASSWORD)
            .authorization_grant_type(grant_types::REFRESH_TOKEN)
            .scope(scopes::OPENID)
            .scope(scopes::PROFILE)
            .scope(scopes::EMAIL)
            .scope(scopes::PHONE)
            .client_settings(ClientSettings {
                require_authorization_consent: false,
                require_proof_key: false,
                token_endpoint_authentication_signing_algorithm: None,
                back_channel_logout_uri: None,
            })
            .token_settings(TokenSettings {
                access_token_time_to_live: Duration::minutes(10),
                refresh_token_time_to_live: Duration::hours(8),
                reuse_refresh_tokens: false,
                ..TokenSettings::default()
            })
            .build()
    }

    fn implicit_client() -> RegisteredClient {
        RegisteredClient::builder()
            .id("internal-uc")
            .client_id("uc")
            .client_name("BrainID uc")
            .client_secret(secret_hash())
            .client_authentication_method(client_authentication_methods::NONE)
            .authorization_grant_type(grant_types::IMPLICIT)
            .redirect_uri("https://client.example.com/callback")
            .scope(scopes::OPENID)
            .scope(scopes::PROFILE)
            .scope(scopes::EMAIL)
            .client_settings(ClientSettings {
                require_authorization_consent: false,
                require_proof_key: false,
                token_endpoint_authentication_signing_algorithm: None,
                back_channel_logout_uri: None,
            })
            .build()
    }

    #[tokio::test]
    async fn password_grant_issues_tokens_and_rejects_bad_credentials() {
        let fixture = fixture_with(password_client(), false, vec![]).await;
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "password"),
                ("username", "alice"),
                ("password", "secret"),
                ("scope", "openid profile email"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let tokens = body_json(response).await;
        let access = decode_jwt(tokens["access_token"].as_str().unwrap());
        assert_eq!(access["iss"], "https://auth.example.com");
        assert_eq!(access["sub"], "user-1");
        assert_eq!(access["aud"], "uc");
        let id_token = tokens["id_token"].as_str().unwrap();
        let id_claims = decode_jwt(id_token);
        assert_eq!(id_claims["sub"], "user-1");
        assert_eq!(id_claims["email"], "alice@example.com");
        assert_eq!(id_claims["user_type"], "user");
        assert!(tokens["refresh_token"].as_str().is_some());
        let stored = fixture
            .authorizations
            .find_by_token(
                tokens["refresh_token"].as_str().unwrap(),
                Some(TokenType::RefreshToken),
            )
            .unwrap()
            .unwrap();
        assert_eq!(stored.authorization_grant_type, "password");
        assert_eq!(stored.principal_name, "alice");

        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "password"),
                ("username", "alice"),
                ("password", "wrong"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_grant");

        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "password"),
                ("username", "nobody"),
                ("password", "secret"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let body = body_json(response).await;
        assert_eq!(body["error"], "invalid_grant");
        assert!(body.get("error_description").is_none());
    }

    struct CountingPasswordAuthenticator {
        calls: Arc<std::sync::atomic::AtomicUsize>,
    }

    #[async_trait]
    impl OidcPasswordAuthenticator for CountingPasswordAuthenticator {
        async fn authenticate_password(
            &self,
            _username: &str,
            _password: &str,
        ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
            self.calls.fetch_add(1, std::sync::atomic::Ordering::SeqCst);
            Err(PasswordAuthenticationError::BadCredentials {
                description: "not expected".into(),
            })
        }
    }

    #[tokio::test]
    async fn password_grant_authenticates_the_client_before_verifying_credentials() {
        let calls = Arc::new(std::sync::atomic::AtomicUsize::new(0));
        let fixture = fixture_with_authenticator(
            password_client(),
            false,
            vec![],
            Arc::new(CountingPasswordAuthenticator {
                calls: calls.clone(),
            }),
        )
        .await;
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "wrong")),
            form(&[
                ("grant_type", "password"),
                ("username", "alice"),
                ("password", "secret"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        assert_eq!(body_json(response).await["error"], "invalid_client");
        assert_eq!(calls.load(std::sync::atomic::Ordering::SeqCst), 0);
    }

    #[tokio::test]
    async fn password_grant_requires_username_and_password_parameters() {
        let fixture = fixture_with(password_client(), false, vec![]).await;
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[("grant_type", "password"), ("username", "alice")]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let body = body_json(response).await;
        assert_eq!(body["error"], "invalid_request");
        assert_eq!(
            body["error_description"],
            brainid_support::i18n::Messages::get(
                "error.protocol.oidc.oauth2_parameter",
                &["password".to_string()]
            )
        );
    }

    struct RecordingIpPasswordAuthenticator {
        seen: Arc<std::sync::Mutex<Vec<Option<String>>>>,
        reject: bool,
    }

    #[async_trait]
    impl OidcPasswordAuthenticator for RecordingIpPasswordAuthenticator {
        async fn authenticate_password(
            &self,
            _username: &str,
            _password: &str,
        ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
            Err(PasswordAuthenticationError::BadCredentials {
                description: "not expected".into(),
            })
        }

        async fn authenticate_password_from(
            &self,
            _username: &str,
            _password: &str,
            client_ip: Option<&str>,
        ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
            self.seen
                .lock()
                .unwrap()
                .push(client_ip.map(str::to_string));
            if self.reject {
                return Err(PasswordAuthenticationError::AccountStatus {
                    description: "policy denied".into(),
                });
            }
            Ok(PrincipalAuthentication::authenticated(test_user()))
        }
    }

    #[tokio::test]
    async fn password_grant_forwards_the_resolved_client_ip_to_policy_aware_authenticators() {
        let seen = Arc::new(std::sync::Mutex::new(Vec::new()));
        let fixture = fixture_with_authenticator(
            password_client(),
            false,
            vec![],
            Arc::new(RecordingIpPasswordAuthenticator {
                seen: seen.clone(),
                reject: true,
            }),
        )
        .await;
        let request = HttpRequest::builder()
            .method("POST")
            .uri("/oauth2/token")
            .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
            .header(header::AUTHORIZATION, basic("uc", "secret"))
            .header(CLIENT_IP_HEADER, "203.0.113.10")
            .body(Body::from(form(&[
                ("grant_type", "password"),
                ("username", "alice"),
                ("password", "secret"),
            ])))
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let body = body_json(response).await;
        assert_eq!(body["error"], "invalid_grant");
        assert!(body.get("error_description").is_none());
        assert_eq!(
            seen.lock().unwrap().as_slice(),
            [Some("203.0.113.10".to_string())]
        );
    }

    #[tokio::test]
    async fn implicit_authorize_redirects_fragment_with_access_and_id_token() {
        let fixture = fixture_with(implicit_client(), true, vec![]).await;
        let uri = "/oauth2/authorize?response_type=token&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid%20profile&state=state-value&nonce=nonce-value";
        let request = HttpRequest::builder()
            .uri(uri)
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(location.starts_with("https://client.example.com/callback#"));
        let fragment = location.split_once('#').unwrap().1;
        let pairs: HashMap<String, String> = url::form_urlencoded::parse(fragment.as_bytes())
            .into_owned()
            .collect();
        assert_eq!(pairs.get("token_type").map(String::as_str), Some("Bearer"));
        assert_eq!(pairs.get("state").map(String::as_str), Some("state-value"));
        let access = decode_jwt(pairs.get("access_token").unwrap());
        assert_eq!(access["sub"], "user-1");
        assert_eq!(access["iss"], "https://auth.example.com");

        let uri = "/oauth2/authorize?response_type=id_token&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid&state=state-value&nonce=nonce-value";
        let request = HttpRequest::builder()
            .uri(uri)
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        let fragment = location.split_once('#').unwrap().1;
        let pairs: HashMap<String, String> = url::form_urlencoded::parse(fragment.as_bytes())
            .into_owned()
            .collect();
        let id_claims = decode_jwt(pairs.get("id_token").unwrap());
        assert_eq!(id_claims["sub"], "user-1");
        assert_eq!(
            id_claims["sid"],
            brainid_protocol_oidc::principal::hash_session_id("session-1")
        );
        assert_eq!(id_claims["nonce"], "nonce-value");
        assert_eq!(pairs.get("state").map(String::as_str), Some("state-value"));
        assert!(!pairs.contains_key("access_token"));
    }

    #[tokio::test]
    async fn implicit_authorize_requires_consent_and_continues_after_approval() {
        let mut client = implicit_client();
        client.client_settings.require_authorization_consent = true;
        let fixture = fixture_with(
            client,
            true,
            vec![SessionInformation::new("alice", "session-1", Utc::now())],
        )
        .await;
        let uri = "/oauth2/authorize?response_type=token&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid%20profile&state=state-value";
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        assert!(response.headers().get(header::LOCATION).is_none());
        let html = String::from_utf8(
            response
                .into_body()
                .collect()
                .await
                .unwrap()
                .to_bytes()
                .to_vec(),
        )
        .unwrap();
        assert!(html.contains("value=\"profile\""));
        let consent_state = html_input_value(&html, "state");
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .method("POST")
                .uri("/oauth2/authorize")
                .header("content-type", "application/x-www-form-urlencoded")
                .header("cookie", session_cookie())
                .body(Body::from(form(&[
                    ("client_id", "uc"),
                    ("state", &consent_state),
                    ("scope", "profile"),
                ])))
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(location.starts_with("https://auth.example.com/oauth2/authorize?"));
        let parsed = url::Url::parse(&location).unwrap();
        let request_uri = format!("{}?{}", parsed.path(), parsed.query().unwrap_or(""));
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&request_uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let callback = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(callback.starts_with("https://client.example.com/callback#"));
        let fragment = callback.split_once('#').unwrap().1;
        let pairs: HashMap<String, String> = url::form_urlencoded::parse(fragment.as_bytes())
            .into_owned()
            .collect();
        let access = decode_jwt(pairs.get("access_token").unwrap());
        assert_eq!(access["sub"], "user-1");
        assert_eq!(pairs.get("state").map(String::as_str), Some("state-value"));
        let consent = fixture
            .consents
            .find_by_id("internal-uc", "alice")
            .unwrap()
            .unwrap();
        assert!(consent.scopes.contains("profile"));
    }

    #[tokio::test]
    async fn implicit_authorize_without_session_redirects_to_login_and_saves_request() {
        let fixture = fixture_with(implicit_client(), false, vec![]).await;
        let uri = "/oauth2/authorize?response_type=token&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid%20profile&state=state-value";
        let request = HttpRequest::builder().uri(uri).body(Body::empty()).unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            response.headers().get(header::LOCATION).unwrap(),
            "https://auth.example.com/login"
        );
        let session_id = response
            .extensions()
            .get::<web::SessionCookie>()
            .expect("new session cookie")
            .0
            .clone();
        let saved = fixture.sessions.saved.lock().unwrap();
        let saved = saved.get(&session_id).expect("saved request");
        assert_eq!(
            saved.action.as_deref(),
            Some("https://auth.example.com/oauth2/authorize")
        );
        assert!(
            saved
                .raw_query
                .as_deref()
                .unwrap()
                .contains("response_type=token")
        );
    }

    #[tokio::test]
    async fn implicit_authorize_requires_implicit_grant_type() {
        let fixture = fixture(false).await;
        let uri = "/oauth2/authorize?response_type=token&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid&state=state-value";
        let request = HttpRequest::builder()
            .uri(uri)
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(location.starts_with("https://client.example.com/callback?"));
        assert!(location.contains("error=unauthorized_client"));
        assert!(location.contains("state=state-value"));
    }

    fn device_client() -> RegisteredClient {
        RegisteredClient::builder()
            .id("internal-uc")
            .client_id("uc")
            .client_name("BrainID uc")
            .client_secret(secret_hash())
            .client_authentication_method(client_authentication_methods::CLIENT_SECRET_BASIC)
            .authorization_grant_type(crate::oidc_device::DEVICE_CODE_GRANT_TYPE)
            .authorization_grant_type(grant_types::REFRESH_TOKEN)
            .scope(scopes::PROFILE)
            .scope(scopes::EMAIL)
            .client_settings(ClientSettings {
                require_authorization_consent: false,
                require_proof_key: false,
                token_endpoint_authentication_signing_algorithm: None,
                back_channel_logout_uri: None,
            })
            .token_settings(TokenSettings {
                access_token_time_to_live: Duration::minutes(10),
                refresh_token_time_to_live: Duration::hours(8),
                device_code_time_to_live: Duration::minutes(5),
                reuse_refresh_tokens: false,
                ..TokenSettings::default()
            })
            .build()
    }

    #[tokio::test]
    async fn device_authorization_verification_and_token_exchange_flow() {
        let fixture = fixture_with(device_client(), true, vec![]).await;
        let response = post_form(
            &fixture.app,
            "/oauth2/device_authorization",
            Some(&basic("uc", "secret")),
            form(&[("scope", "profile")]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let body = body_json(response).await;
        let device_code = body["device_code"].as_str().unwrap().to_string();
        let user_code = body["user_code"].as_str().unwrap().to_string();
        assert_eq!(
            body["verification_uri"],
            "https://auth.example.com/oauth2/device_verification"
        );
        assert!(
            body["verification_uri_complete"]
                .as_str()
                .unwrap()
                .contains(&urlencoding::encode(&user_code).to_string())
        );
        assert!(body["expires_in"].as_i64().unwrap() > 0);

        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "urn:ietf:params:oauth:grant-type:device_code"),
                ("device_code", &device_code),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "authorization_pending");

        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(format!(
                    "/oauth2/device_verification?user_code={}",
                    urlencoding::encode(&user_code)
                ))
                .header("cookie", cookie_with_csrf())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let html = String::from_utf8(
            response
                .into_body()
                .collect()
                .await
                .unwrap()
                .to_bytes()
                .to_vec(),
        )
        .unwrap();
        assert!(html.contains("name=\"user_code\""));
        assert!(html.contains("value=\"profile\""));
        let consent_state = html_input_value(&html, "state");
        let csrf_token = html_input_value(&html, "_csrf");
        assert!(!csrf_token.is_empty());
        let request = HttpRequest::builder()
            .method("POST")
            .uri("/oauth2/device_verification")
            .header("content-type", "application/x-www-form-urlencoded")
            .header("cookie", cookie_with_csrf())
            .body(Body::from(form(&[
                ("_csrf", &csrf_token),
                ("client_id", "uc"),
                ("state", &consent_state),
                ("user_code", &user_code),
                ("scope", "profile"),
            ])))
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            response.headers().get(header::LOCATION).unwrap(),
            "/?success"
        );

        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "urn:ietf:params:oauth:grant-type:device_code"),
                ("device_code", &device_code),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let tokens = body_json(response).await;
        let access = tokens["access_token"].as_str().unwrap();
        assert_eq!(decode_jwt(access)["sub"], "user-1");
        assert!(tokens["id_token"].is_null());
        let refresh = tokens["refresh_token"].as_str().unwrap().to_string();
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "urn:ietf:params:oauth:grant-type:device_code"),
                ("device_code", &device_code),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "access_denied");
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[("grant_type", "refresh_token"), ("refresh_token", &refresh)]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
    }

    #[tokio::test]
    async fn device_verification_requires_confirmation_and_csrf_when_consent_exists() {
        let fixture = fixture_with(device_client(), true, vec![]).await;
        fixture
            .consents
            .save(&OAuth2AuthorizationConsent::new("internal-uc", "alice").with_scopes(["profile"]))
            .unwrap();
        let response = post_form(
            &fixture.app,
            "/oauth2/device_authorization",
            Some(&basic("uc", "secret")),
            form(&[("scope", "profile")]),
        )
        .await;
        let body = body_json(response).await;
        let device_code = body["device_code"].as_str().unwrap().to_string();
        let user_code = body["user_code"].as_str().unwrap().to_string();
        let verification_uri = format!(
            "/oauth2/device_verification?user_code={}",
            urlencoding::encode(&user_code)
        );
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&verification_uri)
                .header("cookie", cookie_with_csrf())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        assert!(response.headers().get(header::LOCATION).is_none());
        let html = String::from_utf8(
            response
                .into_body()
                .collect()
                .await
                .unwrap()
                .to_bytes()
                .to_vec(),
        )
        .unwrap();
        let consent_state = html_input_value(&html, "state");
        let csrf_token = html_input_value(&html, "_csrf");
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .method("POST")
                .uri("/oauth2/device_verification")
                .header("content-type", "application/x-www-form-urlencoded")
                .header("cookie", cookie_with_csrf())
                .body(Body::from(form(&[
                    ("client_id", "uc"),
                    ("state", &consent_state),
                    ("user_code", &user_code),
                ])))
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FORBIDDEN);
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .method("POST")
                .uri("/oauth2/device_verification")
                .header("content-type", "application/x-www-form-urlencoded")
                .header("cookie", cookie_with_csrf())
                .body(Body::from(form(&[
                    ("_csrf", &csrf_token),
                    ("client_id", "uc"),
                    ("state", &consent_state),
                    ("user_code", &user_code),
                ])))
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            response.headers().get(header::LOCATION).unwrap(),
            "/?success"
        );
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "urn:ietf:params:oauth:grant-type:device_code"),
                ("device_code", &device_code),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let tokens = body_json(response).await;
        assert!(tokens["access_token"].is_string());
    }

    #[tokio::test]
    async fn device_authorization_validates_client_grant_and_scope() {
        let no_device = fixture(false).await;
        let response = post_form(
            &no_device.app,
            "/oauth2/device_authorization",
            Some(&basic("uc", "secret")),
            form(&[("scope", "profile")]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "unauthorized_client");

        let fixture = fixture_with(device_client(), true, vec![]).await;
        let response = post_form(
            &fixture.app,
            "/oauth2/device_authorization",
            Some(&basic("uc", "secret")),
            form(&[("scope", "openid profile")]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_scope");

        let response = post_form(
            &fixture.app,
            "/oauth2/device_authorization",
            Some(&basic("uc", "wrong")),
            form(&[("scope", "profile")]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        assert_eq!(body_json(response).await["error"], "invalid_client");
    }

    #[tokio::test]
    async fn device_verification_rejects_unknown_code_and_unauthenticated_user() {
        let fixture = fixture_with(device_client(), true, vec![]).await;
        let response = post_form(
            &fixture.app,
            "/oauth2/device_authorization",
            Some(&basic("uc", "secret")),
            form(&[("scope", "profile")]),
        )
        .await;
        let body = body_json(response).await;
        let user_code = body["user_code"].as_str().unwrap().to_string();

        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri("/oauth2/device_verification?user_code=BCDF-GHJK")
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_grant");

        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(format!(
                    "/oauth2/device_verification?user_code={}",
                    urlencoding::encode(&user_code)
                ))
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_request");
    }

    #[test]
    fn client_auth_verifies_hashed_and_legacy_plaintext_secrets_consistently() {
        let client = RegisteredClient::builder()
            .id("app-id")
            .client_id("app-client")
            .client_secret("plain-secret")
            .client_authentication_method(client_authentication_methods::CLIENT_SECRET_BASIC)
            .authorization_grant_type(grant_types::AUTHORIZATION_CODE)
            .redirect_uri("https://app.example.com/callback")
            .build();
        let repo: Arc<dyn RegisteredClientRepository> =
            Arc::new(InMemoryRegisteredClientRepository::with_clients(vec![
                client,
            ]));
        for app_scoped in [true, false] {
            let authenticated = authenticate_client(
                &repo,
                Some(&basic("app-client", "plain-secret")),
                &RequestParameters::new(),
                app_scoped,
            )
            .unwrap();
            assert_eq!(authenticated.registered_client.client_id, "app-client");
            assert!(
                authenticate_client(
                    &repo,
                    Some(&basic("app-client", "wrong")),
                    &RequestParameters::new(),
                    app_scoped,
                )
                .is_err()
            );
            assert!(
                authenticate_client(
                    &repo,
                    Some(&basic("app-client", "plain-secret-extended")),
                    &RequestParameters::new(),
                    app_scoped,
                )
                .is_err()
            );
        }
        let hashed = RegisteredClient::builder()
            .id("hashed-id")
            .client_id("hashed-client")
            .client_secret(secret_hash())
            .client_authentication_method(client_authentication_methods::CLIENT_SECRET_BASIC)
            .authorization_grant_type(grant_types::AUTHORIZATION_CODE)
            .redirect_uri("https://app.example.com/callback")
            .build();
        let hashed_repo: Arc<dyn RegisteredClientRepository> =
            Arc::new(InMemoryRegisteredClientRepository::with_clients(vec![
                hashed,
            ]));
        for app_scoped in [true, false] {
            assert!(
                authenticate_client(
                    &hashed_repo,
                    Some(&basic("hashed-client", "secret")),
                    &RequestParameters::new(),
                    app_scoped,
                )
                .is_ok()
            );
        }
    }

    fn jwt_client(algorithm: &str, method: &str) -> RegisteredClient {
        RegisteredClient::builder()
            .id("app-id")
            .client_id("app-client")
            .client_secret("jwt-secret")
            .client_authentication_method(method)
            .authorization_grant_type(grant_types::AUTHORIZATION_CODE)
            .redirect_uri("https://app.example.com/callback")
            .scope(scopes::OPENID)
            .client_settings(ClientSettings {
                require_authorization_consent: false,
                require_proof_key: false,
                token_endpoint_authentication_signing_algorithm: Some(algorithm.into()),
                back_channel_logout_uri: None,
            })
            .build()
    }

    fn hmac_assertion(secret: &str, algorithm: &str, claims: &Value) -> String {
        let header = URL_SAFE_NO_PAD.encode(
            serde_json::to_vec(&serde_json::json!({"alg": algorithm, "typ": "JWT"})).unwrap(),
        );
        let payload = URL_SAFE_NO_PAD.encode(serde_json::to_vec(claims).unwrap());
        let signing_input = format!("{header}.{payload}");
        let signature = match algorithm {
            "HS384" => {
                brainid_support::crypto::hmac_sha384(secret.as_bytes(), signing_input.as_bytes())
            }
            "HS512" => {
                brainid_support::crypto::hmac_sha512(secret.as_bytes(), signing_input.as_bytes())
            }
            _ => brainid_support::crypto::hmac_sha256(secret.as_bytes(), signing_input.as_bytes()),
        }
        .unwrap();
        format!("{signing_input}.{}", URL_SAFE_NO_PAD.encode(signature))
    }

    #[tokio::test]
    async fn client_secret_jwt_authenticates_valid_assertions_and_rejects_bad_claims() {
        for algorithm in ["HS256", "HS384", "HS512"] {
            let fixture = fixture_with(
                jwt_client(algorithm, client_authentication_methods::CLIENT_SECRET_JWT),
                true,
                vec![],
            )
            .await;
            let claims = serde_json::json!({
                "iss": "app-client",
                "sub": "app-client",
                "aud": "https://auth.example.com/oauth2/token",
                "iat": Utc::now().timestamp(),
                "exp": Utc::now().timestamp() + 300,
                "jti": format!("jti-{algorithm}"),
            });
            let assertion = hmac_assertion("jwt-secret", algorithm, &claims);
            let response = post_form(
                &fixture.app,
                "/oauth2/token",
                None,
                form(&[
                    ("grant_type", "refresh_token"),
                    ("refresh_token", "missing"),
                    ("client_id", "app-client"),
                    ("client_assertion_type", JWT_CLIENT_ASSERTION_TYPE),
                    ("client_assertion", &assertion),
                ]),
            )
            .await;
            assert_eq!(response.status(), StatusCode::BAD_REQUEST);
            assert_eq!(body_json(response).await["error"], "invalid_grant");

            let tampered = format!("{assertion}x");
            let response = post_form(
                &fixture.app,
                "/oauth2/token",
                None,
                form(&[
                    ("grant_type", "refresh_token"),
                    ("refresh_token", "missing"),
                    ("client_id", "app-client"),
                    ("client_assertion_type", JWT_CLIENT_ASSERTION_TYPE),
                    ("client_assertion", &tampered),
                ]),
            )
            .await;
            assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
            let body = body_json(response).await;
            assert_eq!(body["error"], "invalid_client");
            assert!(body.get("error_description").is_none());
            assert!(body.get("error_uri").is_none());
        }
    }

    #[tokio::test]
    async fn client_secret_jwt_rejects_wrong_issuer_audience_and_expiry() {
        let fixture = fixture_with(
            jwt_client("HS256", client_authentication_methods::CLIENT_SECRET_JWT),
            true,
            vec![],
        )
        .await;
        let now = Utc::now().timestamp();
        let invalid_claims = [
            serde_json::json!({"iss": "other", "sub": "app-client", "aud": "https://auth.example.com", "iat": now, "exp": now + 300, "jti": "wrong-issuer"}),
            serde_json::json!({"iss": "app-client", "sub": "other", "aud": "https://auth.example.com", "iat": now, "exp": now + 300, "jti": "wrong-subject"}),
            serde_json::json!({"iss": "app-client", "sub": "app-client", "aud": "https://other.example.com", "iat": now, "exp": now + 300, "jti": "wrong-audience"}),
            serde_json::json!({"iss": "app-client", "sub": "app-client", "aud": "https://auth.example.com", "iat": now - 300, "exp": now - 120, "jti": "expired"}),
            serde_json::json!({"iss": "app-client", "sub": "app-client", "aud": "https://auth.example.com", "iat": now, "jti": "missing-exp"}),
        ];
        for claims in invalid_claims {
            let assertion = hmac_assertion("jwt-secret", "HS256", &claims);
            let response = post_form(
                &fixture.app,
                "/oauth2/token",
                None,
                form(&[
                    ("grant_type", "refresh_token"),
                    ("refresh_token", "missing"),
                    ("client_id", "app-client"),
                    ("client_assertion_type", JWT_CLIENT_ASSERTION_TYPE),
                    ("client_assertion", &assertion),
                ]),
            )
            .await;
            assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
            assert_eq!(body_json(response).await["error"], "invalid_client");
        }
    }

    #[tokio::test]
    async fn jwt_client_assertion_rejects_duplicate_parameters_and_missing_client_id() {
        let fixture = fixture_with(
            jwt_client("HS256", client_authentication_methods::CLIENT_SECRET_JWT),
            true,
            vec![],
        )
        .await;
        let claims = serde_json::json!({
            "iss": "app-client",
            "sub": "app-client",
            "aud": "https://auth.example.com",
            "iat": Utc::now().timestamp(),
            "exp": Utc::now().timestamp() + 300,
            "jti": "duplicate-parameters",
        });
        let assertion = hmac_assertion("jwt-secret", "HS256", &claims);
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            None,
            form(&[
                ("grant_type", "refresh_token"),
                ("refresh_token", "missing"),
                ("client_id", "app-client"),
                ("client_assertion_type", JWT_CLIENT_ASSERTION_TYPE),
                ("client_assertion", &assertion),
                ("client_assertion", &assertion),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_request");
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            None,
            form(&[
                ("grant_type", "refresh_token"),
                ("refresh_token", "missing"),
                ("client_assertion_type", JWT_CLIENT_ASSERTION_TYPE),
                ("client_assertion", &assertion),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_request");
    }

    #[tokio::test]
    async fn client_secret_jwt_requires_jti_bounds_lifetime_and_rejects_replay() {
        let fixture = fixture_with(
            jwt_client("HS256", client_authentication_methods::CLIENT_SECRET_JWT),
            true,
            vec![],
        )
        .await;
        let now = Utc::now().timestamp();
        for claims in [
            serde_json::json!({"iss": "app-client", "sub": "app-client", "aud": "https://auth.example.com", "iat": now, "exp": now + 300}),
            serde_json::json!({"iss": "app-client", "sub": "app-client", "aud": "https://auth.example.com", "exp": now + 300, "jti": "missing-iat"}),
            serde_json::json!({"iss": "app-client", "sub": "app-client", "aud": "https://auth.example.com", "iat": now, "exp": now + 3600, "jti": "too-long"}),
            serde_json::json!({"iss": "app-client", "sub": "app-client", "aud": "https://auth.example.com", "iat": now + 120, "exp": now + 420, "jti": "future-iat"}),
            serde_json::json!({"iss": "app-client", "sub": "app-client", "aud": "https://auth.example.com", "iat": now, "exp": now - 1, "jti": "expired-before-iat"}),
        ] {
            let assertion = hmac_assertion("jwt-secret", "HS256", &claims);
            let response = post_form(
                &fixture.app,
                "/oauth2/token",
                None,
                form(&[
                    ("grant_type", "refresh_token"),
                    ("refresh_token", "missing"),
                    ("client_id", "app-client"),
                    ("client_assertion_type", JWT_CLIENT_ASSERTION_TYPE),
                    ("client_assertion", &assertion),
                ]),
            )
            .await;
            assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
            assert_eq!(body_json(response).await["error"], "invalid_client");
        }

        let replay_claims = serde_json::json!({
            "iss": "app-client",
            "sub": "app-client",
            "aud": "https://auth.example.com",
            "iat": now,
            "exp": now + 300,
            "jti": "replayed-jti",
        });
        let assertion = hmac_assertion("jwt-secret", "HS256", &replay_claims);
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            None,
            form(&[
                ("grant_type", "refresh_token"),
                ("refresh_token", "missing"),
                ("client_id", "app-client"),
                ("client_assertion_type", JWT_CLIENT_ASSERTION_TYPE),
                ("client_assertion", &assertion),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_grant");
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            None,
            form(&[
                ("grant_type", "refresh_token"),
                ("refresh_token", "missing"),
                ("client_id", "app-client"),
                ("client_assertion_type", JWT_CLIENT_ASSERTION_TYPE),
                ("client_assertion", &assertion),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        assert_eq!(body_json(response).await["error"], "invalid_client");
    }

    #[tokio::test]
    async fn private_key_jwt_only_client_rejects_hmac_assertions() {
        let fixture = fixture_with(
            jwt_client("HS256", client_authentication_methods::PRIVATE_KEY_JWT),
            true,
            vec![],
        )
        .await;
        let now = Utc::now().timestamp();
        let claims = serde_json::json!({
            "iss": "app-client",
            "sub": "app-client",
            "aud": "https://auth.example.com",
            "iat": now,
            "exp": now + 300,
            "jti": "private-key-jwt-not-supported",
        });
        let assertion = hmac_assertion("jwt-secret", "HS256", &claims);
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            None,
            form(&[
                ("grant_type", "refresh_token"),
                ("refresh_token", "missing"),
                ("client_id", "app-client"),
                ("client_assertion_type", JWT_CLIENT_ASSERTION_TYPE),
                ("client_assertion", &assertion),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        assert_eq!(body_json(response).await["error"], "invalid_client");
    }

    #[tokio::test]
    async fn private_key_jwt_configuration_without_jwk_set_url_fails_like_legacy() {
        let fixture = fixture_with(
            jwt_client("RS256", client_authentication_methods::PRIVATE_KEY_JWT),
            true,
            vec![],
        )
        .await;
        let claims = serde_json::json!({
            "iss": "app-client",
            "sub": "app-client",
            "aud": "https://auth.example.com",
            "iat": Utc::now().timestamp(),
            "exp": Utc::now().timestamp() + 300,
            "jti": "rs256-unsupported",
        });
        let assertion = hmac_assertion("jwt-secret", "HS256", &claims);
        let response = post_form(
            &fixture.app,
            "/oauth2/token",
            None,
            form(&[
                ("grant_type", "refresh_token"),
                ("refresh_token", "missing"),
                ("client_id", "app-client"),
                ("client_assertion_type", JWT_CLIENT_ASSERTION_TYPE),
                ("client_assertion", &assertion),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        assert_eq!(body_json(response).await["error"], "invalid_client");
    }
    async fn logout_notification_test_pool() -> Option<(sqlx::PgPool, sqlx::PgPool, String)> {
        let url = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())?;
        let options: sqlx::postgres::PgConnectOptions =
            url.parse().expect("valid test database URL");
        let admin = sqlx::postgres::PgPoolOptions::new()
            .max_connections(1)
            .connect_with(options.clone())
            .await
            .expect("connect to test database");
        let schema = format!("brainid_oidc_logout_test_{}", uuid::Uuid::new_v4().simple());
        sqlx::query(&format!("CREATE SCHEMA \"{schema}\""))
            .execute(&admin)
            .await
            .expect("create test schema");
        let pool = sqlx::postgres::PgPoolOptions::new()
            .max_connections(2)
            .connect_with(options.options([("search_path", format!("{schema},public"))]))
            .await
            .expect("connect to test schema");
        brainid_core::migrations::migrate(&pool)
            .await
            .expect("apply migrations");
        Some((admin, pool, schema))
    }

    async fn drop_logout_notification_test_schema(pool: &sqlx::PgPool, schema: &str) {
        sqlx::query(&format!("DROP SCHEMA IF EXISTS \"{schema}\" CASCADE"))
            .execute(pool)
            .await
            .expect("drop test schema");
    }

    fn app_scoped_oidc_config(app_id: &str) -> OidcClientConfig {
        OidcClientConfig {
            app_id: app_id.into(),
            client_id: "uc".into(),
            ..Default::default()
        }
    }

    fn app_scoped_client_config(app_id: &str, require_auth_consent: bool) -> OidcClientConfig {
        OidcClientConfig {
            app_id: app_id.into(),
            app_name: "App".into(),
            app_code: "app-1".into(),
            client_id: "uc".into(),
            client_secret: "secret".into(),
            client_auth_methods: vec![client_authentication_methods::CLIENT_SECRET_BASIC.into()],
            auth_grant_types: vec![
                grant_types::AUTHORIZATION_CODE.into(),
                grant_types::REFRESH_TOKEN.into(),
                grant_types::IMPLICIT.into(),
            ],
            response_types: vec!["code".into(), "token".into(), "id_token".into()],
            redirect_uris: vec!["https://client.example.com/callback".into()],
            post_logout_redirect_uris: vec!["https://client.example.com/logged-out".into()],
            grant_scopes: vec![
                "openid".into(),
                "profile".into(),
                "email".into(),
                "phone".into(),
            ],
            require_auth_consent: Some(require_auth_consent),
            require_proof_key: Some(true),
            ..Default::default()
        }
    }

    #[tokio::test]
    async fn authorize_records_the_application_against_the_central_session_hash() {
        let Some((admin, pool, schema)) = logout_notification_test_pool().await else {
            return;
        };
        let fixture = fixture_with_state_options(
            test_client(false, true, false),
            true,
            vec![SessionInformation::new("alice", "session-1", Utc::now())],
            Arc::new(TestPasswordAuthenticator),
            Some(pool.clone()),
            true,
            Some(app_scoped_oidc_config("app-1")),
        )
        .await;
        let request = HttpRequest::builder()
            .uri(authorize_uri("openid profile", ""))
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        let _code = code_from_redirect(&response);
        let row: (String, String, String, String) = sqlx::query_as(
            "SELECT app_id, user_id, protocol, session_hash FROM brainid_session_application",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(row.0, "app-1");
        assert_eq!(row.1, "user-1");
        assert_eq!(row.2, "oidc");
        assert_eq!(
            row.3,
            brainid_core::security::session_termination::hash_session_id("session-1")
        );
        drop_logout_notification_test_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn implicit_authorize_records_the_application_against_the_central_session_hash() {
        let Some((admin, pool, schema)) = logout_notification_test_pool().await else {
            return;
        };
        let fixture = fixture_with_state_options(
            implicit_client(),
            true,
            vec![],
            Arc::new(TestPasswordAuthenticator),
            Some(pool.clone()),
            true,
            Some(app_scoped_oidc_config("app-1")),
        )
        .await;
        let uri = "/oauth2/authorize?response_type=token&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid%20profile&state=state-value&nonce=nonce-value";
        let request = HttpRequest::builder()
            .uri(uri)
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&fixture.app, request).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let row: (String, String, String, String) = sqlx::query_as(
            "SELECT app_id, user_id, protocol, session_hash FROM brainid_session_application",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(row.0, "app-1");
        assert_eq!(row.1, "user-1");
        assert_eq!(row.2, "oidc");
        assert_eq!(
            row.3,
            brainid_core::security::session_termination::hash_session_id("session-1")
        );
        drop_logout_notification_test_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn oidc_logout_enqueues_a_notification_for_the_recorded_application() {
        let Some((admin, pool, schema)) = logout_notification_test_pool().await else {
            return;
        };
        sqlx::query(
            "INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, is_enabled, create_by, update_by, is_deleted, logout_notification_url) VALUES ('app-1', 'App', 'app-1', 'uc', 'secret', TRUE, 'test', 'test', FALSE, 'https://app.example.com/logout')",
        )
        .execute(&pool)
        .await
        .unwrap();
        let config = app_scoped_client_config("app-1", false);
        let fixture = fixture_with_state_options(
            registered_client_from_config(&config),
            true,
            vec![SessionInformation::new("alice", "session-1", Utc::now())],
            Arc::new(TestPasswordAuthenticator),
            Some(pool.clone()),
            true,
            Some(config),
        )
        .await;
        let tokens = obtain_tokens(&fixture, "openid").await;
        let id_token = tokens["id_token"].as_str().unwrap();
        let session_hash =
            brainid_core::security::session_termination::hash_session_id("session-1");
        let registered: String = sqlx::query_scalar(
            "SELECT session_hash FROM brainid_session_application WHERE app_id = 'app-1'",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(registered, session_hash);
        let uri = format!(
            "/connect/logout?id_token_hint={}&post_logout_redirect_uri={}&state=logout-state",
            urlencoding::encode(id_token),
            urlencoding::encode("https://client.example.com/logged-out")
        );
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let row: (String, String, String, String) = sqlx::query_as(
            "SELECT app_id, session_hash, user_id, status FROM brainid_logout_notification",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(row.0, "app-1");
        assert_eq!(row.1, session_hash);
        assert_eq!(row.2, "user-1");
        assert_eq!(row.3, "pending");
        drop_logout_notification_test_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn consent_code_authorization_records_the_application_only_after_approval() {
        let Some((admin, pool, schema)) = logout_notification_test_pool().await else {
            return;
        };
        let config = app_scoped_client_config("app-1", true);
        let fixture = fixture_with_state_options(
            registered_client_from_config(&config),
            true,
            vec![SessionInformation::new("alice", "session-1", Utc::now())],
            Arc::new(TestPasswordAuthenticator),
            Some(pool.clone()),
            true,
            Some(config),
        )
        .await;
        let authorize_request = || {
            HttpRequest::builder()
                .uri(authorize_uri("openid profile", ""))
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap()
        };
        let response = send(&fixture.app, authorize_request()).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(location.starts_with("https://auth.example.com/authorize?token="));
        let token = url::Url::parse(&location)
            .unwrap()
            .query_pairs()
            .find(|(key, _)| key == "token")
            .map(|(_, value)| value.into_owned())
            .unwrap();
        let count: i64 = sqlx::query_scalar("SELECT COUNT(*) FROM brainid_session_application")
            .fetch_one(&pool)
            .await
            .unwrap();
        assert_eq!(count, 0);
        fixture
            .consent_service
            .record_consent(
                "app-1",
                "user-1",
                &["openid".to_string(), "profile".to_string()],
            )
            .await
            .unwrap();
        fixture
            .consent_service
            .delete_pending(&token)
            .await
            .unwrap();
        let response = send(&fixture.app, authorize_request()).await;
        let _code = code_from_redirect(&response);
        let row: (String, String) =
            sqlx::query_as("SELECT app_id, protocol FROM brainid_session_application")
                .fetch_one(&pool)
                .await
                .unwrap();
        assert_eq!(row, ("app-1".to_string(), "oidc".to_string()));
        drop_logout_notification_test_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn implicit_consent_authorization_records_the_application() {
        let Some((admin, pool, schema)) = logout_notification_test_pool().await else {
            return;
        };
        let config = app_scoped_client_config("app-1", true);
        let fixture = fixture_with_state_options(
            registered_client_from_config(&config),
            true,
            vec![SessionInformation::new("alice", "session-1", Utc::now())],
            Arc::new(TestPasswordAuthenticator),
            Some(pool.clone()),
            true,
            Some(config),
        )
        .await;
        let uri = "/oauth2/authorize?response_type=token&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid%20profile&state=state-value";
        let authorize_request = || {
            HttpRequest::builder()
                .uri(uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap()
        };
        let response = send(&fixture.app, authorize_request()).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(location.starts_with("https://auth.example.com/authorize?token="));
        let token = url::Url::parse(&location)
            .unwrap()
            .query_pairs()
            .find(|(key, _)| key == "token")
            .map(|(_, value)| value.into_owned())
            .unwrap();
        let count: i64 = sqlx::query_scalar("SELECT COUNT(*) FROM brainid_session_application")
            .fetch_one(&pool)
            .await
            .unwrap();
        assert_eq!(count, 0);
        fixture
            .consent_service
            .record_consent(
                "app-1",
                "user-1",
                &["openid".to_string(), "profile".to_string()],
            )
            .await
            .unwrap();
        fixture
            .consent_service
            .delete_pending(&token)
            .await
            .unwrap();
        let response = send(&fixture.app, authorize_request()).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let callback = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(callback.starts_with("https://client.example.com/callback#"));
        let row: (String, String, String, String) = sqlx::query_as(
            "SELECT app_id, user_id, protocol, session_hash FROM brainid_session_application",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(
            row,
            (
                "app-1".to_string(),
                "user-1".to_string(),
                "oidc".to_string(),
                brainid_core::security::session_termination::hash_session_id("session-1"),
            )
        );
        drop_logout_notification_test_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn app_scoped_authorize_redirects_to_spa_consent_and_resumes_after_approval() {
        let config = app_scoped_client_config("app-1", true);
        let fixture = fixture_with_state_options(
            registered_client_from_config(&config),
            true,
            vec![SessionInformation::new("alice", "session-1", Utc::now())],
            Arc::new(TestPasswordAuthenticator),
            None,
            true,
            Some(config),
        )
        .await;
        let authorize_request = || {
            HttpRequest::builder()
                .uri(authorize_uri("openid profile", ""))
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap()
        };
        let response = send(&fixture.app, authorize_request()).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(location.starts_with("https://auth.example.com/authorize?token="));
        let token = url::Url::parse(&location)
            .unwrap()
            .query_pairs()
            .find(|(key, _)| key == "token")
            .map(|(_, value)| value.into_owned())
            .unwrap();
        let pending = fixture
            .consent_service
            .find_pending(&token)
            .await
            .unwrap()
            .expect("pending consent");
        assert_eq!(
            pending.protocol,
            brainid_protocol_hosting::consent::ConsentProtocol::Oidc
        );
        assert_eq!(pending.app_id, "app-1");
        assert_eq!(pending.resume_method, "GET");
        assert_eq!(pending.resume_path, "/oauth2/authorize");
        assert_eq!(
            pending.redirect_uri.as_deref(),
            Some("https://client.example.com/callback")
        );
        assert_eq!(pending.state.as_deref(), Some("state-value"));
        assert_eq!(pending.scopes, vec!["openid", "profile"]);

        fixture
            .consent_service
            .record_consent(
                "app-1",
                "user-1",
                &["openid".to_string(), "profile".to_string()],
            )
            .await
            .unwrap();
        fixture
            .consent_service
            .delete_pending(&token)
            .await
            .unwrap();
        let response = send(&fixture.app, authorize_request()).await;
        let _code = code_from_redirect(&response);
    }

    #[tokio::test]
    async fn app_scoped_prompt_none_without_consent_returns_consent_required_redirect() {
        let config = app_scoped_client_config("app-1", true);
        let fixture = fixture_with_state_options(
            registered_client_from_config(&config),
            true,
            vec![SessionInformation::new("alice", "session-1", Utc::now())],
            Arc::new(TestPasswordAuthenticator),
            None,
            true,
            Some(config),
        )
        .await;
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(authorize_uri("openid profile", "&prompt=none"))
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        let parsed = url::Url::parse(&location).unwrap();
        assert_eq!(parsed.host_str(), Some("client.example.com"));
        let pairs: HashMap<String, String> = parsed.query_pairs().into_owned().collect();
        assert_eq!(
            pairs.get("error").map(String::as_str),
            Some("consent_required")
        );
        assert_eq!(pairs.get("state").map(String::as_str), Some("state-value"));
        assert_eq!(fixture.consent_service.pending_count(), 0);
    }

    #[tokio::test]
    async fn app_scoped_authorize_reconsents_when_requested_scopes_expand() {
        let config = app_scoped_client_config("app-1", true);
        let fixture = fixture_with_state_options(
            registered_client_from_config(&config),
            true,
            vec![SessionInformation::new("alice", "session-1", Utc::now())],
            Arc::new(TestPasswordAuthenticator),
            None,
            true,
            Some(config),
        )
        .await;
        fixture
            .consent_service
            .record_consent(
                "app-1",
                "user-1",
                &["openid".to_string(), "profile".to_string()],
            )
            .await
            .unwrap();
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(authorize_uri("openid profile", ""))
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        let _code = code_from_redirect(&response);
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(authorize_uri("openid profile email", ""))
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(location.starts_with("https://auth.example.com/authorize?token="));
        let token = url::Url::parse(&location)
            .unwrap()
            .query_pairs()
            .find(|(key, _)| key == "token")
            .map(|(_, value)| value.into_owned())
            .unwrap();
        let pending = fixture
            .consent_service
            .find_pending(&token)
            .await
            .unwrap()
            .unwrap();
        assert_eq!(pending.scopes, vec!["email", "openid", "profile"]);
    }

    fn seed_session_at(fixture: &Fixture, session_id: &str, authenticated_at: DateTime<Utc>) {
        fixture.sessions.sessions.lock().unwrap().insert(
            session_id.to_string(),
            SessionAuthentication {
                user_id: "user-1".into(),
                username: "alice".into(),
                need_change_password: false,
                authenticated_at: Some(authenticated_at),
                applications: Vec::new(),
                authorities: vec!["FACTOR_PASSWORD".to_string()],
                provider_type: Some("username_password".into()),
            },
        );
    }

    async fn reauth_redis() -> redis::aio::ConnectionManager {
        let url = std::env::var("BRAINID_TEST_REDIS_URL")
            .ok()
            .filter(|value| !value.is_empty())
            .unwrap_or_else(|| "redis://127.0.0.1:6379/15".to_string());
        redis::Client::open(url.as_str())
            .expect("redis client")
            .get_connection_manager()
            .await
            .expect("redis connection manager on test DB")
    }

    fn query_pairs_map(url_text: &str) -> HashMap<String, String> {
        let url = url::Url::parse(url_text).unwrap();
        url.query_pairs().into_owned().collect()
    }

    #[tokio::test]
    async fn load_principal_returns_none_when_user_lookup_filters_inactive_user() {
        struct FilteredUserLookup;

        #[async_trait]
        impl OidcUserLookup for FilteredUserLookup {
            async fn find_user_principal(
                &self,
                _user_id: &str,
            ) -> Result<Option<UserPrincipal>, BrainIdException> {
                Ok(None)
            }
        }

        let mut fixture = fixture(true).await;
        fixture.state.users = Arc::new(FilteredUserLookup);
        let loaded = load_principal(&fixture.state, Some("session-1")).await;
        assert!(loaded.unwrap().is_none());

        let app = app_for(fixture.state.clone());
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(authorize_uri("openid profile", ""))
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            response.headers().get(header::LOCATION).unwrap(),
            "https://auth.example.com/login"
        );
    }

    #[tokio::test]
    async fn max_age_rejects_non_integer_and_negative_values() {
        let fixture = fixture(true).await;
        for bad in [
            "-1",
            "-0",
            "abc",
            "",
            "1.5",
            "+5",
            "99999999999999999999999999",
        ] {
            let uri = authorize_uri("openid", &format!("&max_age={}", urlencoding::encode(bad)));
            let response = send(
                &fixture.app,
                HttpRequest::builder()
                    .uri(uri)
                    .header("cookie", session_cookie())
                    .body(Body::empty())
                    .unwrap(),
            )
            .await;
            assert_eq!(response.status(), StatusCode::BAD_REQUEST, "max_age={bad}");
            assert_eq!(body_json(response).await["error"], "invalid_request");
        }

        let duplicate = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(authorize_uri("openid", "&max_age=60&max_age=60"))
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(duplicate.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(duplicate).await["error"], "invalid_request");

        let implicit = fixture_with(implicit_client(), true, vec![]).await;
        let response = send(
            &implicit.app,
            HttpRequest::builder()
                .uri("/oauth2/authorize?response_type=token&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid&state=s1&max_age=bad")
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_request");
    }

    #[tokio::test]
    async fn prompt_none_implicit_without_session_redirects_login_required_to_rp() {
        let fixture = fixture_with(implicit_client(), false, vec![]).await;
        let uri = "/oauth2/authorize?response_type=id_token%20token&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid%20profile&state=implicit-state&nonce=nonce-1&prompt=none";
        let response = send(
            &fixture.app,
            HttpRequest::builder().uri(uri).body(Body::empty()).unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(
            !location.contains("/login"),
            "must not redirect to login: {location}"
        );
        let parsed = url::Url::parse(&location).unwrap();
        assert_eq!(parsed.host_str(), Some("client.example.com"));
        assert_eq!(parsed.path(), "/callback");
        assert!(parsed.fragment().is_none());
        let pairs: HashMap<String, String> = query_pairs_map(&location);
        assert_eq!(
            pairs.get("error").map(String::as_str),
            Some("login_required")
        );
        assert_eq!(
            pairs.get("state").map(String::as_str),
            Some("implicit-state")
        );
        assert!(
            !fixture
                .sessions
                .saved
                .lock()
                .unwrap()
                .contains_key("session-1")
        );
    }

    #[tokio::test]
    async fn prompt_login_forces_reauth_survives_session_rotation_and_resumes_without_loop() {
        let redis = reauth_redis().await;
        let mut fixture = fixture_with(test_client(false, true, false), false, vec![]).await;
        fixture.state.redis = Some(redis.clone());
        fixture.app = app_for(fixture.state.clone());

        let store = crate::infra::RedisSessionStore::new(redis.clone());
        let sid = format!("reauth-{}", uuid::Uuid::new_v4().simple());
        let prior_auth = Utc::now() - Duration::seconds(120);
        seed_session_at(&fixture, &sid, prior_auth);

        let uri = authorize_uri("openid profile", "&prompt=login");
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie_for(&sid))
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            response.headers().get(header::LOCATION).unwrap(),
            "https://auth.example.com/login"
        );
        assert!(
            fixture
                .sessions
                .authentication(&sid)
                .await
                .unwrap()
                .is_none(),
            "forced re-auth must clear session authentication so /login does not bounce"
        );
        assert!(
            response
                .headers()
                .get_all(header::SET_COOKIE)
                .iter()
                .filter_map(|value| value.to_str().ok())
                .any(|cookie| cookie.contains(&format!(
                    "{}=",
                    brainid_support::constant::REMEMBER_ME_COOKIE_NAME
                )) && cookie.contains("Max-Age=0")),
            "forced re-auth redirect must clear the remember-me cookie"
        );
        let saved_query = fixture
            .sessions
            .saved
            .lock()
            .unwrap()
            .get(&sid)
            .and_then(|saved| saved.raw_query.clone())
            .expect("saved request persisted for re-auth");

        let rotated_sid = store.rotate_session_id(&sid).await.unwrap();
        assert!(
            reauth_marker_get(&fixture.state, &rotated_sid)
                .await
                .unwrap()
                .is_some()
        );

        let fresh_auth = Utc::now();
        seed_session_at(&fixture, &rotated_sid, fresh_auth);
        let resume_uri = format!("/oauth2/authorize?{saved_query}");
        let resumed = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&resume_uri)
                .header("cookie", session_cookie_for(&rotated_sid))
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(resumed.status(), StatusCode::FOUND);
        let location = resumed
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(
            location.starts_with("https://client.example.com/callback?"),
            "expected RP callback after re-auth, got {location}"
        );
        assert!(!location.contains("reauth"));
        let pairs = query_pairs_map(&location);
        assert!(pairs.keys().all(|key| key == "code" || key == "state"));
        assert_eq!(pairs.get("state").map(String::as_str), Some("state-value"));
        assert_eq!(
            reauth_marker_get(&fixture.state, &rotated_sid)
                .await
                .unwrap(),
            None,
            "re-auth marker must be consumed on resume"
        );

        let code = pairs.get("code").unwrap().clone();
        let token_response = post_form(
            &fixture.app,
            "/oauth2/token",
            Some(&basic("uc", "secret")),
            form(&[
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", "https://client.example.com/callback"),
                ("code_verifier", VERIFIER),
            ]),
        )
        .await;
        assert_eq!(token_response.status(), StatusCode::OK);
        let tokens = body_json(token_response).await;
        let claims = decode_jwt(tokens["id_token"].as_str().unwrap());
        let auth_time = claims["auth_time"].as_i64().expect("auth_time claim");
        assert!(
            auth_time >= fresh_auth.timestamp() - 1,
            "auth_time must reflect re-auth"
        );
        assert!(auth_time > prior_auth.timestamp());

        let _ = store.delete_session(&rotated_sid).await;
        let _ = store.delete_session(&sid).await;
    }

    #[tokio::test]
    async fn prompt_select_account_forces_reauth_and_does_not_loop_without_new_login() {
        let redis = reauth_redis().await;
        let mut fixture = fixture_with(test_client(false, true, false), false, vec![]).await;
        fixture.state.redis = Some(redis.clone());
        fixture.app = app_for(fixture.state.clone());

        let store = crate::infra::RedisSessionStore::new(redis);
        let sid = format!("select-acct-{}", uuid::Uuid::new_v4().simple());
        let prior_auth = Utc::now() - Duration::seconds(90);
        seed_session_at(&fixture, &sid, prior_auth);
        let uri = authorize_uri("openid", "&prompt=select_account");

        for _ in 0..2 {
            let response = send(
                &fixture.app,
                HttpRequest::builder()
                    .uri(&uri)
                    .header("cookie", session_cookie_for(&sid))
                    .body(Body::empty())
                    .unwrap(),
            )
            .await;
            assert_eq!(response.status(), StatusCode::FOUND);
            assert_eq!(
                response.headers().get(header::LOCATION).unwrap(),
                "https://auth.example.com/login"
            );
        }

        seed_session_at(&fixture, &sid, Utc::now());
        let resumed = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie_for(&sid))
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(resumed.status(), StatusCode::FOUND);
        let location = resumed
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(location.starts_with("https://client.example.com/callback?"));
        assert_eq!(reauth_marker_get(&fixture.state, &sid).await.unwrap(), None);
        let _ = store.delete_session(&sid).await;
    }

    #[tokio::test]
    async fn max_age_reuses_fresh_session_and_reauthenticates_stale_or_zero_max_age_without_loop() {
        let redis = reauth_redis().await;
        let mut fixture = fixture_with(test_client(false, true, false), false, vec![]).await;
        fixture.state.redis = Some(redis.clone());
        fixture.app = app_for(fixture.state.clone());
        let store = crate::infra::RedisSessionStore::new(redis);

        let fresh_sid = format!("maxage-fresh-{}", uuid::Uuid::new_v4().simple());
        seed_session_at(&fixture, &fresh_sid, Utc::now() - Duration::seconds(5));
        let fresh = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(authorize_uri("openid", "&max_age=60"))
                .header("cookie", session_cookie_for(&fresh_sid))
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(fresh.status(), StatusCode::FOUND);
        let fresh_location = fresh
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap();
        assert!(fresh_location.starts_with("https://client.example.com/callback?"));

        for (label, max_age) in [("stale", "60"), ("zero", "0")] {
            let sid = format!("maxage-{label}-{}", uuid::Uuid::new_v4().simple());
            seed_session_at(&fixture, &sid, Utc::now() - Duration::seconds(120));
            let uri = authorize_uri("openid", &format!("&max_age={max_age}"));
            let first = send(
                &fixture.app,
                HttpRequest::builder()
                    .uri(&uri)
                    .header("cookie", session_cookie_for(&sid))
                    .body(Body::empty())
                    .unwrap(),
            )
            .await;
            assert_eq!(first.status(), StatusCode::FOUND, "{label}");
            assert_eq!(
                first.headers().get(header::LOCATION).unwrap(),
                "https://auth.example.com/login",
                "{label} must force re-login"
            );

            seed_session_at(&fixture, &sid, Utc::now());
            let resumed = send(
                &fixture.app,
                HttpRequest::builder()
                    .uri(&uri)
                    .header("cookie", session_cookie_for(&sid))
                    .body(Body::empty())
                    .unwrap(),
            )
            .await;
            assert_eq!(resumed.status(), StatusCode::FOUND, "{label} resume");
            let location = resumed
                .headers()
                .get(header::LOCATION)
                .unwrap()
                .to_str()
                .unwrap();
            assert!(
                location.starts_with("https://client.example.com/callback?"),
                "{label} resume must not loop back to login: {location}"
            );
            assert_eq!(reauth_marker_get(&fixture.state, &sid).await.unwrap(), None);
            let _ = store.delete_session(&sid).await;
        }
        let _ = store.delete_session(&fresh_sid).await;
    }

    #[tokio::test]
    async fn implicit_prompt_login_forces_reauth_and_issues_clean_fragment_after_login() {
        let redis = reauth_redis().await;
        let mut fixture = fixture_with(implicit_client(), false, vec![]).await;
        fixture.state.redis = Some(redis.clone());
        fixture.app = app_for(fixture.state.clone());
        let store = crate::infra::RedisSessionStore::new(redis);

        let sid = format!("imp-reauth-{}", uuid::Uuid::new_v4().simple());
        seed_session_at(&fixture, &sid, Utc::now() - Duration::seconds(120));
        let uri = "/oauth2/authorize?response_type=token&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid%20profile&state=imp-state&prompt=login";
        let first = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(uri)
                .header("cookie", session_cookie_for(&sid))
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(first.status(), StatusCode::FOUND);
        assert_eq!(
            first.headers().get(header::LOCATION).unwrap(),
            "https://auth.example.com/login"
        );

        seed_session_at(&fixture, &sid, Utc::now());
        let resumed = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(uri)
                .header("cookie", session_cookie_for(&sid))
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(resumed.status(), StatusCode::FOUND);
        let location = resumed
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap();
        assert!(
            location.starts_with("https://client.example.com/callback#"),
            "{location}"
        );
        let fragment = location.split_once('#').unwrap().1;
        let pairs: HashMap<String, String> = url::form_urlencoded::parse(fragment.as_bytes())
            .into_owned()
            .collect();
        assert!(pairs.contains_key("access_token"));
        assert_eq!(pairs.get("state").map(String::as_str), Some("imp-state"));
        assert!(pairs.keys().all(|key| !key.contains("reauth")));
        assert_eq!(reauth_marker_get(&fixture.state, &sid).await.unwrap(), None);
        let _ = store.delete_session(&sid).await;
    }

    #[tokio::test]
    async fn prompt_none_with_expired_max_age_returns_login_required_without_redirecting_to_login()
    {
        let redis = reauth_redis().await;
        let mut fixture = fixture_with(test_client(false, true, false), false, vec![]).await;
        fixture.state.redis = Some(redis.clone());
        fixture.app = app_for(fixture.state.clone());
        let store = crate::infra::RedisSessionStore::new(redis);

        let sid = format!("none-maxage-{}", uuid::Uuid::new_v4().simple());
        seed_session_at(&fixture, &sid, Utc::now() - Duration::seconds(300));
        let uri = authorize_uri("openid", "&prompt=none&max_age=10");
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie_for(&sid))
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(
            location.starts_with("https://client.example.com/callback?"),
            "{location}"
        );
        let pairs = query_pairs_map(&location);
        assert_eq!(
            pairs.get("error").map(String::as_str),
            Some("login_required")
        );
        assert_eq!(pairs.get("state").map(String::as_str), Some("state-value"));
        assert_eq!(reauth_marker_get(&fixture.state, &sid).await.unwrap(), None);

        for other_prompt in ["login", "consent", "select_account"] {
            let conflict = send(
                &fixture.app,
                HttpRequest::builder()
                    .uri(authorize_uri(
                        "openid",
                        &format!("&prompt=none%20{other_prompt}"),
                    ))
                    .header("cookie", session_cookie_for(&sid))
                    .body(Body::empty())
                    .unwrap(),
            )
            .await;
            assert_eq!(conflict.status(), StatusCode::FOUND);
            let conflict_location = conflict
                .headers()
                .get(header::LOCATION)
                .unwrap()
                .to_str()
                .unwrap();
            assert_eq!(
                query_pairs_map(conflict_location)
                    .get("error")
                    .map(String::as_str),
                Some("invalid_request")
            );
        }
        let _ = store.delete_session(&sid).await;
    }

    #[tokio::test]
    async fn prompt_consent_legacy_code_reprompts_despite_existing_consent() {
        let mut client = test_client(true, true, false);
        client.client_settings.require_authorization_consent = true;
        let fixture = fixture_with(client, true, vec![]).await;
        let mut consent = OAuth2AuthorizationConsent::new("internal-uc", "alice");
        consent.add_scope("openid".to_string());
        consent.add_scope("profile".to_string());
        fixture.consents.save(&consent).unwrap();

        let baseline = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(authorize_uri("openid profile", ""))
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(baseline.status(), StatusCode::FOUND);
        let _ = code_from_redirect(&baseline);

        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(authorize_uri("openid profile", "&prompt=consent"))
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let bytes = response.into_body().collect().await.unwrap().to_bytes();
        let html = String::from_utf8(bytes.to_vec()).unwrap();
        assert!(html.contains("Consent required"));
        assert!(
            html.contains("value=\"profile\""),
            "consent checkbox rendered: {html}"
        );
        let consent_state = html_input_value(&html, "state");

        let approved = send(
            &fixture.app,
            HttpRequest::builder()
                .method("POST")
                .uri("/oauth2/authorize")
                .header("content-type", "application/x-www-form-urlencoded")
                .header("cookie", session_cookie())
                .body(Body::from(form(&[
                    ("client_id", "uc"),
                    ("state", &consent_state),
                    ("scope", "profile"),
                ])))
                .unwrap(),
        )
        .await;
        let _code = code_from_redirect(&approved);
    }

    #[tokio::test]
    async fn prompt_consent_legacy_implicit_reprompts_and_resumes_without_loop() {
        let fixture = fixture_with(implicit_client(), true, vec![]).await;
        let mut consent = OAuth2AuthorizationConsent::new("internal-uc", "alice");
        consent.add_scope("openid".to_string());
        consent.add_scope("profile".to_string());
        fixture.consents.save(&consent).unwrap();

        let base_uri = "/oauth2/authorize?response_type=token&client_id=uc&redirect_uri=https%3A%2F%2Fclient.example.com%2Fcallback&scope=openid%20profile&state=state-value";
        let baseline = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(base_uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(baseline.status(), StatusCode::FOUND);

        let consent_uri = format!("{base_uri}&prompt=consent");
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&consent_uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let bytes = response.into_body().collect().await.unwrap().to_bytes();
        let html = String::from_utf8(bytes.to_vec()).unwrap();
        assert!(html.contains("value=\"profile\""));
        let consent_state = html_input_value(&html, "state");

        let approved = send(
            &fixture.app,
            HttpRequest::builder()
                .method("POST")
                .uri("/oauth2/authorize")
                .header("content-type", "application/x-www-form-urlencoded")
                .header("cookie", session_cookie())
                .body(Body::from(form(&[
                    ("client_id", "uc"),
                    ("state", &consent_state),
                    ("scope", "profile"),
                ])))
                .unwrap(),
        )
        .await;
        assert_eq!(approved.status(), StatusCode::FOUND);
        let location = approved
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        let parsed = url::Url::parse(&location).unwrap();
        let resume_path = format!("{}?{}", parsed.path(), parsed.query().unwrap_or(""));
        assert!(
            url::form_urlencoded::parse(parsed.query().unwrap_or("").as_bytes())
                .all(|(key, value)| key != "prompt" || !value.contains("consent")),
            "post-consent resume URL must not re-trigger prompt=consent: {location}"
        );
        let final_response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(resume_path)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(final_response.status(), StatusCode::FOUND);
        let callback = final_response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap();
        assert!(
            callback.starts_with("https://client.example.com/callback#"),
            "{callback}"
        );
        assert!(callback.contains("access_token="));
    }

    #[tokio::test]
    async fn prompt_consent_unified_reprompts_and_approves_without_loop() {
        let config = app_scoped_client_config("app-1", true);
        let fixture = fixture_with_state_options(
            registered_client_from_config(&config),
            true,
            vec![SessionInformation::new("alice", "session-1", Utc::now())],
            Arc::new(TestPasswordAuthenticator),
            None,
            true,
            Some(config),
        )
        .await;
        fixture
            .consent_service
            .record_consent(
                "app-1",
                "user-1",
                &["openid".to_string(), "profile".to_string()],
            )
            .await
            .unwrap();

        let base_uri = authorize_uri("openid profile", "");
        let baseline = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&base_uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(baseline.status(), StatusCode::FOUND);
        assert!(
            baseline
                .headers()
                .get(header::LOCATION)
                .unwrap()
                .to_str()
                .unwrap()
                .starts_with("https://client.example.com/callback?")
        );

        let consent_uri = authorize_uri("openid profile", "&prompt=consent");
        let response = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&consent_uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(
            location.starts_with("https://auth.example.com/authorize?token="),
            "expected unified consent confirmation redirect, got {location}"
        );
        let token = url::Url::parse(&location)
            .unwrap()
            .query_pairs()
            .find(|(key, _)| key == "token")
            .map(|(_, value)| value.into_owned())
            .unwrap();
        let pending = fixture
            .consent_service
            .find_pending(&token)
            .await
            .unwrap()
            .expect("pending unified consent stored");

        fixture
            .consent_service
            .record_consent(
                "app-1",
                "user-1",
                &["openid".to_string(), "profile".to_string()],
            )
            .await
            .unwrap();
        fixture
            .consent_service
            .delete_pending(&token)
            .await
            .unwrap();

        let resume_url = pending.resume_url().unwrap();
        let resumed = send(
            &fixture.app,
            HttpRequest::builder()
                .uri(&resume_url)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(resumed.status(), StatusCode::FOUND);
        let final_location = resumed
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(
            final_location.starts_with("https://client.example.com/callback?"),
            "unified prompt=consent must not loop after approval: {final_location}"
        );
        let _ = code_from_redirect(&resumed);
    }
}

#[cfg(test)]
mod session_authority_tests {
    use chrono::{TimeZone, Utc};

    use super::SessionAuthentication;

    fn session(authorities: &[&str]) -> SessionAuthentication {
        SessionAuthentication {
            user_id: "user-1".into(),
            username: "alice".into(),
            need_change_password: false,
            authenticated_at: None,
            applications: Vec::new(),
            authorities: authorities.iter().map(|value| value.to_string()).collect(),
            provider_type: None,
        }
    }

    #[test]
    fn session_factor_authorities_keep_remember_me_and_other_stored_factors() {
        let issued_at = Utc.with_ymd_and_hms(2026, 12, 22, 10, 0, 0).unwrap();
        let remember = session(&["FACTOR_remember_me"]);
        let factors = remember.factor_authorities(issued_at);
        assert_eq!(factors.len(), 1);
        assert_eq!(factors[0].authority, "FACTOR_remember_me");
        assert_eq!(factors[0].issued_at, Some(issued_at));

        let otp = session(&["ROLE_USER", "FACTOR_MAIL"]);
        let factors = otp.factor_authorities(issued_at);
        assert_eq!(factors.len(), 1);
        assert_eq!(factors[0].authority, "FACTOR_MAIL");
    }

    #[test]
    fn sessions_without_authorities_fall_back_to_the_password_factor() {
        let issued_at = Utc.with_ymd_and_hms(2026, 12, 22, 10, 0, 0).unwrap();
        let factors = session(&[]).factor_authorities(issued_at);
        assert_eq!(factors.len(), 1);
        assert_eq!(factors[0].authority, "FACTOR_PASSWORD");
        assert_eq!(factors[0].issued_at, Some(issued_at));
    }
}
