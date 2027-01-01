mod jwt;
mod store;

use std::collections::BTreeMap;
use std::net::SocketAddr;
use std::sync::Arc;
use std::time::Duration as StdDuration;

use async_trait::async_trait;
use axum::extract::{ConnectInfo, Request, State};
use axum::http::{HeaderMap, HeaderValue, StatusCode, header};
use axum::response::{IntoResponse, Response};
use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use brainid_audit::entity::Target;
use brainid_audit::enums::{EventStatus, TargetType};
use brainid_audit::event::types::EventType;
use brainid_core::context::ServerProperties;
use brainid_core::security::session::StoredSession;
use brainid_core::security::session_termination::hash_session_id;
use brainid_core::web;
use brainid_protocol_oidc::constants::{parameter_names, pkce, scopes};
use brainid_protocol_oidc::validation::{code_challenge_s256, generate_code_verifier};
use brainid_support::crypto::constant_time_equals;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use brainid_support::security::savedredirect::{BRAINID_SECURITY_SAVED_REDIRECT, SavedRedirect};
use brainid_support::security::web::ClientIpResolver;
use chrono::{Local, NaiveDateTime, Utc};
use redis::aio::ConnectionManager;
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};
use sqlx::PgPool;

pub use self::jwt::{JsonWebKey, JwtVerificationError};
use self::jwt::{JsonWebKeySet, validate_id_token, validate_logout_token};
pub use self::store::{
    DEFAULT_SESSION_MAX_INACTIVE_SECONDS, MemoryOidcClientStore, OidcClientStore, OidcSessionEntry,
    RedisOidcClientStore, SessionToSave,
};
use crate::AppState;
use crate::authentication::{
    ForbiddenOutcome, LoginResume, failure_reason, forbidden_logout_redirect, is_html_request,
    resume_after_login,
};
use crate::error::{ApiError, send_error_response};
use crate::session::{self, ParsedAuthentication};
use crate::user::{PostgresUserStore, UserDetails, UserService};

pub const UC_CLIENT_ID: &str = "uc";
pub const OIDC_AUTHORIZATION_REQUEST_ATTRIBUTE: &str = "brainid.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository.AUTHORIZATION_REQUEST";
const OIDC_AUTHORIZATION_REQUESTS_ATTRIBUTE: &str = "brainid.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository.AUTHORIZATION_REQUESTS";
const MAX_PENDING_AUTHORIZATION_REQUESTS: usize = 8;
const LEGACY_AUTHORIZATION_REQUEST_ATTRIBUTE: &str =
    "brainid.security.oauth2.core.endpoint.OAuth2AuthorizationRequest";
const UC_AUTHORIZATION_PATH: &str = "/oauth2/authorization/uc";
pub const SSO_TICKET_LOGIN_ATTRIBUTE: &str = "brainid.bdtoken.sso.ticket_login";
pub const OIDC_ID_TOKEN_ATTRIBUTE: &str = "brainid_oidc_id_token";
const BRAINID_SECURITY_CONTEXT_ATTRIBUTE: &str = "BRAINID_SECURITY_CONTEXT";
const BRAINID_SAVED_REQUEST_ATTRIBUTE: &str = "BRAINID_SECURITY_SAVED_REQUEST";
const AUTHORIZATION_SCOPES: [&str; 4] = [
    scopes::OPENID,
    scopes::PROFILE,
    scopes::EMAIL,
    scopes::PHONE,
];

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct OidcClientSettings {
    pub auth_base_url: String,
    pub auth_internal_base_url: String,
    pub uc_base_url: String,
    pub client_secret: String,
}

pub fn validate_client_secret(settings: &OidcClientSettings) -> Result<(), String> {
    if settings.client_secret.trim().is_empty() {
        return Err(Messages::get(
            "error.auth.client.secret_missing",
            &[UC_CLIENT_ID.to_string()],
        ));
    }
    Ok(())
}

impl OidcClientSettings {
    pub fn new(
        auth_base_url: impl Into<String>,
        uc_base_url: impl Into<String>,
        client_secret: impl Into<String>,
    ) -> Self {
        let auth_base_url = auth_base_url
            .into()
            .trim()
            .trim_end_matches('/')
            .to_string();
        Self {
            auth_internal_base_url: auth_base_url.clone(),
            auth_base_url,
            uc_base_url: uc_base_url.into().trim().trim_end_matches('/').to_string(),
            client_secret: client_secret.into(),
        }
    }

    pub fn with_internal_auth_base_url(
        mut self,
        auth_internal_base_url: impl Into<String>,
    ) -> Self {
        self.auth_internal_base_url = auth_internal_base_url
            .into()
            .trim()
            .trim_end_matches('/')
            .to_string();
        self
    }

    pub fn from_env() -> Self {
        let server = ServerProperties::from_env();
        let auth_base_url = if server.auth_public_base_url.trim().is_empty() {
            "http://localhost:1990".to_string()
        } else {
            server
                .auth_public_base_url
                .trim()
                .trim_end_matches('/')
                .to_string()
        };
        let auth_internal_base_url = if server.auth_internal_base_url.trim().is_empty() {
            auth_base_url.clone()
        } else {
            server
                .auth_internal_base_url
                .trim()
                .trim_end_matches('/')
                .to_string()
        };
        let uc_base_url = if server.uc_public_base_url.trim().is_empty() {
            crate::uc_public_base_url()
        } else {
            server
                .uc_public_base_url
                .trim()
                .trim_end_matches('/')
                .to_string()
        };
        let client_secret = brainid_support::config::var("BRAINID_AUTH_UC_CLIENT_SECRET")
            .ok()
            .filter(|value| !value.trim().is_empty())
            .or_else(|| {
                brainid_support::config::var("brainid.auth.client-secret")
                    .ok()
                    .filter(|value| !value.trim().is_empty())
            })
            .unwrap_or_default();
        Self {
            auth_base_url,
            auth_internal_base_url,
            uc_base_url,
            client_secret,
        }
    }

    pub fn authorization_endpoint(&self) -> String {
        format!("{}/connect/uc/authorize", self.auth_base_url)
    }

    pub fn token_endpoint(&self) -> String {
        format!("{}/connect/uc/token", self.auth_internal_base_url)
    }

    pub fn jwks_uri(&self) -> String {
        format!("{}/connect/uc/jwks", self.auth_internal_base_url)
    }

    pub fn issuer(&self) -> String {
        format!("{}/connect/uc", self.auth_base_url.trim_end_matches('/'))
    }

    pub fn logout_jwks_uri(&self) -> String {
        format!("{}/connect/jwks", self.auth_internal_base_url)
    }

    pub fn logout_endpoint(&self) -> String {
        format!("{}/connect/logout", self.auth_base_url)
    }

    pub fn redirect_uri(&self) -> String {
        format!("{}/login/oauth2/code/{UC_CLIENT_ID}", self.uc_base_url)
    }

    pub fn post_logout_redirect_uri(&self) -> String {
        format!("{}/", self.uc_base_url)
    }

    pub fn forbidden_redirect_uri(&self) -> String {
        format!("{}/403", self.uc_base_url)
    }
}

#[derive(Debug, Clone, Deserialize)]
pub struct TokenResponse {
    #[serde(default)]
    pub access_token: Option<String>,
    #[serde(default)]
    pub token_type: Option<String>,
    #[serde(default)]
    pub expires_in: Option<i64>,
    #[serde(default)]
    pub refresh_token: Option<String>,
    #[serde(default)]
    pub id_token: Option<String>,
    #[serde(default)]
    pub scope: Option<String>,
}

#[derive(Debug)]
pub enum TokenExchangeError {
    OAuth {
        error: String,
        description: Option<String>,
    },
    Internal(String),
}

const JWKS_CACHE_LIFETIME: StdDuration = StdDuration::from_secs(300);
const LOGOUT_JWKS_REFRESH_COOLDOWN: StdDuration = StdDuration::from_secs(30);

struct CachedJwks {
    jwks_uri: String,
    keys: JsonWebKeySet,
    fetched_at: std::time::Instant,
}

#[derive(Default)]
struct LogoutJwksState {
    cached: Option<CachedJwks>,
    last_refresh_attempt: Option<std::time::Instant>,
}

#[derive(Clone)]
pub struct OidcHttpClient {
    client: reqwest::Client,
    jwks_cache: Arc<tokio::sync::Mutex<Option<CachedJwks>>>,
    logout_jwks: Arc<tokio::sync::Mutex<LogoutJwksState>>,
}

impl Default for OidcHttpClient {
    fn default() -> Self {
        Self::new()
    }
}

impl OidcHttpClient {
    pub fn new() -> Self {
        Self {
            client: reqwest::Client::new(),
            jwks_cache: Arc::new(tokio::sync::Mutex::new(None)),
            logout_jwks: Arc::new(tokio::sync::Mutex::new(LogoutJwksState::default())),
        }
    }

    #[cfg(test)]
    pub fn clear_jwks_cache(&self) {
        if let Ok(mut cache) = self.jwks_cache.try_lock() {
            *cache = None;
        }
    }

    #[cfg(test)]
    pub fn expire_jwks_cache(&self) {
        if let Ok(mut cache) = self.jwks_cache.try_lock()
            && let Some(cached) = cache.as_mut()
        {
            cached.fetched_at =
                std::time::Instant::now() - JWKS_CACHE_LIFETIME - StdDuration::from_secs(1);
        }
    }

    pub async fn exchange_code(
        &self,
        settings: &OidcClientSettings,
        code: &str,
        redirect_uri: &str,
        code_verifier: &str,
    ) -> Result<TokenResponse, TokenExchangeError> {
        let encoded_client_id = form_encode(UC_CLIENT_ID);
        let encoded_secret = form_encode(&settings.client_secret);
        let basic = STANDARD.encode(format!("{encoded_client_id}:{encoded_secret}"));
        let response = self
            .client
            .post(settings.token_endpoint())
            .timeout(StdDuration::from_secs(10))
            .header(header::AUTHORIZATION, format!("Basic {basic}"))
            .header(header::ACCEPT, "application/json")
            .form(&[
                (parameter_names::GRANT_TYPE, "authorization_code"),
                (parameter_names::CODE, code),
                (parameter_names::REDIRECT_URI, redirect_uri),
                (parameter_names::CODE_VERIFIER, code_verifier),
            ])
            .send()
            .await
            .map_err(|error| {
                TokenExchangeError::Internal(format!("token endpoint request failed: {error}"))
            })?;
        let status = response.status();
        let bytes = response.bytes().await.map_err(|error| {
            TokenExchangeError::Internal(format!("token endpoint response failed: {error}"))
        })?;
        if !status.is_success() {
            let value: Value = serde_json::from_slice(&bytes).unwrap_or(Value::Null);
            let error = value
                .get(parameter_names::ERROR)
                .and_then(Value::as_str)
                .unwrap_or("token_exchange_failed")
                .to_string();
            let description = value
                .get(parameter_names::ERROR_DESCRIPTION)
                .and_then(Value::as_str)
                .map(str::to_string);
            return Err(TokenExchangeError::OAuth { error, description });
        }
        serde_json::from_slice::<TokenResponse>(&bytes).map_err(|error| {
            TokenExchangeError::Internal(format!("invalid token endpoint response: {error}"))
        })
    }

    pub async fn fetch_jwks(&self, settings: &OidcClientSettings) -> Result<JsonWebKeySet, String> {
        let jwks_uri = settings.jwks_uri();
        {
            let cache = self.jwks_cache.lock().await;
            if let Some(cached) = cache.as_ref()
                && cached.jwks_uri == jwks_uri
                && cached.fetched_at.elapsed() < JWKS_CACHE_LIFETIME
            {
                return Ok(cached.keys.clone());
            }
        }
        let keys = self.fetch_jwks_remote(&jwks_uri).await?;
        let mut cache = self.jwks_cache.lock().await;
        *cache = Some(CachedJwks {
            jwks_uri,
            keys: keys.clone(),
            fetched_at: std::time::Instant::now(),
        });
        Ok(keys)
    }

    pub async fn refresh_jwks(
        &self,
        settings: &OidcClientSettings,
    ) -> Result<Option<JsonWebKeySet>, String> {
        let jwks_uri = settings.jwks_uri();
        let Ok(mut state) = self.logout_jwks.try_lock() else {
            return Ok(None);
        };
        if state
            .last_refresh_attempt
            .is_some_and(|attempt| attempt.elapsed() < LOGOUT_JWKS_REFRESH_COOLDOWN)
        {
            return Ok(state
                .cached
                .as_ref()
                .filter(|cached| cached.jwks_uri == jwks_uri)
                .map(|cached| cached.keys.clone()));
        }
        state.last_refresh_attempt = Some(std::time::Instant::now());
        let keys = self.fetch_jwks_remote(&jwks_uri).await?;
        state.cached = Some(CachedJwks {
            jwks_uri,
            keys: keys.clone(),
            fetched_at: std::time::Instant::now(),
        });
        Ok(Some(keys))
    }

    pub async fn fetch_logout_jwks(
        &self,
        settings: &OidcClientSettings,
    ) -> Result<JsonWebKeySet, String> {
        let jwks_uri = settings.logout_jwks_uri();
        {
            let state = self.logout_jwks.lock().await;
            if let Some(cached) = state.cached.as_ref()
                && cached.jwks_uri == jwks_uri
                && cached.fetched_at.elapsed() < JWKS_CACHE_LIFETIME
            {
                return Ok(cached.keys.clone());
            }
        }
        let keys = self.fetch_jwks_remote(&jwks_uri).await?;
        let mut state = self.logout_jwks.lock().await;
        state.cached = Some(CachedJwks {
            jwks_uri,
            keys: keys.clone(),
            fetched_at: std::time::Instant::now(),
        });
        Ok(keys)
    }

    pub async fn refresh_logout_jwks(
        &self,
        settings: &OidcClientSettings,
    ) -> Result<Option<JsonWebKeySet>, String> {
        let jwks_uri = settings.logout_jwks_uri();
        let mut state = self.logout_jwks.lock().await;
        if state
            .last_refresh_attempt
            .is_some_and(|attempt| attempt.elapsed() < LOGOUT_JWKS_REFRESH_COOLDOWN)
        {
            return Ok(state
                .cached
                .as_ref()
                .filter(|cached| cached.jwks_uri == jwks_uri)
                .map(|cached| cached.keys.clone()));
        }
        state.last_refresh_attempt = Some(std::time::Instant::now());
        let keys = self.fetch_jwks_remote(&jwks_uri).await?;
        state.cached = Some(CachedJwks {
            jwks_uri,
            keys: keys.clone(),
            fetched_at: std::time::Instant::now(),
        });
        Ok(Some(keys))
    }

    async fn fetch_jwks_remote(&self, jwks_uri: &str) -> Result<JsonWebKeySet, String> {
        let response = self
            .client
            .get(jwks_uri)
            .timeout(StdDuration::from_secs(10))
            .header(header::ACCEPT, "application/json")
            .send()
            .await
            .map_err(|error| format!("jwks request failed: {error}"))?;
        let status = response.status();
        if !status.is_success() {
            return Err(format!("jwks endpoint returned {}", status.as_u16()));
        }
        let bytes = response
            .bytes()
            .await
            .map_err(|error| format!("jwks response failed: {error}"))?;
        serde_json::from_slice::<JsonWebKeySet>(&bytes)
            .map_err(|error| format!("invalid jwks response: {error}"))
    }
}

fn form_encode(value: &str) -> String {
    url::form_urlencoded::byte_serialize(value.as_bytes()).collect()
}

#[async_trait]
pub trait OidcUserDirectory: Send + Sync {
    async fn find_user_details(&self, subject: &str) -> Result<Option<UserDetails>, ApiError>;
    async fn update_auth_succeed_info(
        &self,
        user_id: &str,
        ip: &str,
        login_time: NaiveDateTime,
    ) -> Result<(), ApiError>;
}

pub struct PostgresOidcUserDirectory {
    pool: PgPool,
}

impl PostgresOidcUserDirectory {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl OidcUserDirectory for PostgresOidcUserDirectory {
    async fn find_user_details(&self, subject: &str) -> Result<Option<UserDetails>, ApiError> {
        let service = UserService::new(Arc::new(PostgresUserStore::new(self.pool.clone())));
        service.get_user_details(subject).await
    }

    async fn update_auth_succeed_info(
        &self,
        user_id: &str,
        ip: &str,
        login_time: NaiveDateTime,
    ) -> Result<(), ApiError> {
        sqlx::query(
            "UPDATE brainid_user SET auth_total = COALESCE(auth_total, 0) + 1, last_auth_ip = $2, last_auth_time = $3 WHERE id_ = $1",
        )
        .bind(user_id)
        .bind(ip)
        .bind(login_time)
        .execute(&self.pool)
        .await?;
        Ok(())
    }
}

#[derive(Clone)]
pub struct OidcClientState {
    pub settings: OidcClientSettings,
    pub store: Arc<dyn OidcClientStore>,
    pub users: Arc<dyn OidcUserDirectory>,
    pub http: OidcHttpClient,
}

impl OidcClientState {
    pub fn production(pool: PgPool, redis: ConnectionManager) -> Self {
        Self {
            settings: OidcClientSettings::from_env(),
            store: Arc::new(RedisOidcClientStore::new(redis)),
            users: Arc::new(PostgresOidcUserDirectory::new(pool)),
            http: OidcHttpClient::new(),
        }
    }

    pub fn new(
        settings: OidcClientSettings,
        store: Arc<dyn OidcClientStore>,
        users: Arc<dyn OidcUserDirectory>,
    ) -> Self {
        Self {
            settings,
            store,
            users,
            http: OidcHttpClient::new(),
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct StoredAuthorizationRequest {
    pub state: String,
    pub nonce: String,
    pub code_verifier: String,
    pub redirect_uri: String,
    pub client_id: String,
}

impl StoredAuthorizationRequest {
    pub fn to_session_value(&self, settings: &OidcClientSettings) -> Value {
        let nonce_hash = code_challenge_s256(&self.nonce);
        let code_challenge = code_challenge_s256(&self.code_verifier);
        let authorization_request_uri = build_authorization_redirect(settings, self)
            .unwrap_or_else(|_| settings.authorization_endpoint());
        json!({
            "additionalParameters": {
                "nonce": nonce_hash,
                "code_challenge": code_challenge,
                "code_challenge_method": pkce::S256,
            },
            "attributes": {
                "registrationId": UC_CLIENT_ID,
                "nonce": self.nonce,
                "code_verifier": self.code_verifier,
            },
            "authorizationGrantType": { "value": "authorization_code" },
            "authorizationRequestUri": authorization_request_uri,
            "authorizationUri": settings.authorization_endpoint(),
            "clientId": self.client_id,
            "redirectUri": self.redirect_uri,
            "responseType": { "value": "code" },
            "scopes": AUTHORIZATION_SCOPES,
            "state": self.state,
        })
    }

    pub fn from_session_value(value: &Value) -> Option<Self> {
        let object = value.as_object()?;
        if let Some(attributes) = object.get("attributes").and_then(Value::as_object) {
            let state = object.get("state")?.as_str()?.to_string();
            let nonce = attributes.get("nonce")?.as_str()?.to_string();
            let code_verifier = attributes.get("code_verifier")?.as_str()?.to_string();
            let redirect_uri = object.get("redirectUri")?.as_str()?.to_string();
            let client_id = object
                .get("clientId")
                .and_then(Value::as_str)
                .unwrap_or(UC_CLIENT_ID)
                .to_string();
            return Some(Self {
                state,
                nonce,
                code_verifier,
                redirect_uri,
                client_id,
            });
        }
        let state = object.get("state")?.as_str()?.to_string();
        let nonce = object.get("nonce")?.as_str()?.to_string();
        let code_verifier = object.get("codeVerifier")?.as_str()?.to_string();
        let redirect_uri = object.get("redirectUri")?.as_str()?.to_string();
        let client_id = object
            .get("clientId")
            .and_then(Value::as_str)
            .unwrap_or(UC_CLIENT_ID)
            .to_string();
        Some(Self {
            state,
            nonce,
            code_verifier,
            redirect_uri,
            client_id,
        })
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct StoredSsoTicketLogin {
    pub state: String,
    pub redirect_uri: String,
}

fn pending_authorization_requests(
    attributes: &BTreeMap<String, Value>,
) -> Vec<StoredAuthorizationRequest> {
    let mut requests = Vec::new();
    if let Some(values) = attributes
        .get(OIDC_AUTHORIZATION_REQUESTS_ATTRIBUTE)
        .and_then(Value::as_array)
    {
        for value in values {
            let Some(request) = StoredAuthorizationRequest::from_session_value(value) else {
                continue;
            };
            if !requests
                .iter()
                .any(|existing: &StoredAuthorizationRequest| existing.state == request.state)
            {
                requests.push(request);
            }
        }
    }
    for attribute in [
        OIDC_AUTHORIZATION_REQUEST_ATTRIBUTE,
        LEGACY_AUTHORIZATION_REQUEST_ATTRIBUTE,
    ] {
        let Some(request) = attributes
            .get(attribute)
            .and_then(StoredAuthorizationRequest::from_session_value)
        else {
            continue;
        };
        if !requests
            .iter()
            .any(|existing: &StoredAuthorizationRequest| existing.state == request.state)
        {
            requests.push(request);
        }
    }
    requests
}

fn store_authorization_request(
    attributes: &mut BTreeMap<String, Value>,
    settings: &OidcClientSettings,
    request: &StoredAuthorizationRequest,
) {
    let mut requests = pending_authorization_requests(attributes);
    requests.push(request.clone());
    let excess = requests
        .len()
        .saturating_sub(MAX_PENDING_AUTHORIZATION_REQUESTS);
    if excess > 0 {
        requests.drain(..excess);
    }
    let values = requests
        .iter()
        .map(|request| request.to_session_value(settings))
        .collect();
    attributes.insert(
        OIDC_AUTHORIZATION_REQUESTS_ATTRIBUTE.to_string(),
        Value::Array(values),
    );
    attributes.insert(
        OIDC_AUTHORIZATION_REQUEST_ATTRIBUTE.to_string(),
        request.to_session_value(settings),
    );
    attributes.remove(LEGACY_AUTHORIZATION_REQUEST_ATTRIBUTE);
}

fn remove_authorization_request(
    attributes: &mut BTreeMap<String, Value>,
    settings: &OidcClientSettings,
    state: &str,
) {
    let remaining: Vec<StoredAuthorizationRequest> = pending_authorization_requests(attributes)
        .into_iter()
        .filter(|request| request.state != state)
        .collect();
    attributes.remove(OIDC_AUTHORIZATION_REQUEST_ATTRIBUTE);
    attributes.remove(LEGACY_AUTHORIZATION_REQUEST_ATTRIBUTE);
    if remaining.is_empty() {
        attributes.remove(OIDC_AUTHORIZATION_REQUESTS_ATTRIBUTE);
    } else {
        let values = remaining
            .iter()
            .map(|request| request.to_session_value(settings))
            .collect();
        attributes.insert(
            OIDC_AUTHORIZATION_REQUESTS_ATTRIBUTE.to_string(),
            Value::Array(values),
        );
    }
}

fn clear_authorization_requests(attributes: &mut BTreeMap<String, Value>) {
    attributes.remove(OIDC_AUTHORIZATION_REQUEST_ATTRIBUTE);
    attributes.remove(LEGACY_AUTHORIZATION_REQUEST_ATTRIBUTE);
    attributes.remove(OIDC_AUTHORIZATION_REQUESTS_ATTRIBUTE);
}

impl StoredSsoTicketLogin {
    pub fn to_session_value(&self) -> Value {
        json!({ "state": self.state, "redirectUri": self.redirect_uri })
    }

    pub fn from_session_value(value: &Value) -> Option<Self> {
        Some(Self {
            state: value.get("state")?.as_str()?.to_string(),
            redirect_uri: value.get("redirectUri")?.as_str()?.to_string(),
        })
    }
}

pub fn build_sso_ticket_login_redirect(
    settings: &OidcClientSettings,
    state: &str,
) -> Result<String, String> {
    let base = settings.auth_base_url.trim_end_matches('/');
    if base.is_empty() {
        return Err("OIDC client public base URL is missing".to_string());
    }
    let mut url = url::Url::parse(&format!("{base}/sso/login"))
        .map_err(|error| format!("invalid SSO login endpoint: {error}"))?;
    url.query_pairs_mut()
        .append_pair("service", &settings.redirect_uri())
        .append_pair("state", state);
    Ok(url.to_string())
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
struct LogoutResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    logout_url: Option<String>,
}

enum CallbackError {
    Login(String),
    Forbidden(Option<String>),
    Api(ApiError),
    Internal(String),
}

impl From<ApiError> for CallbackError {
    fn from(error: ApiError) -> Self {
        Self::Api(error)
    }
}

fn query_pairs(query: Option<&str>) -> Vec<(String, String)> {
    query
        .map(|value| {
            url::form_urlencoded::parse(value.as_bytes())
                .map(|(key, value)| (key.into_owned(), value.into_owned()))
                .collect()
        })
        .unwrap_or_default()
}

fn query_value(pairs: &[(String, String)], name: &str) -> Option<String> {
    pairs
        .iter()
        .rev()
        .find(|(key, _)| key == name)
        .map(|(_, value)| value.clone())
}

fn redirect_response(location: &str) -> Response {
    match HeaderValue::from_str(location) {
        Ok(value) => {
            let mut response = Response::new(axum::body::Body::empty());
            *response.status_mut() = StatusCode::FOUND;
            response.headers_mut().insert(header::LOCATION, value);
            response
        }
        Err(_) => internal_error("invalid redirect location"),
    }
}

fn html_response(body: String) -> Response {
    let mut response = Response::new(axum::body::Body::from(body));
    response.headers_mut().insert(
        header::CONTENT_TYPE,
        HeaderValue::from_static("text/html;charset=UTF-8"),
    );
    response
}

fn internal_error(message: impl Into<String>) -> Response {
    ApiError::Internal(Box::new(std::io::Error::other(message.into()))).into_response()
}

pub const OIDC_CALLBACK_PATH: &str = "/login/oauth2/code/uc";

fn request_is_html(headers: &HeaderMap) -> bool {
    is_html_request(
        headers
            .get(header::ACCEPT)
            .and_then(|value| value.to_str().ok()),
    )
}

fn retry_login_page() -> Response {
    let message = crate::error::escape_html(&Messages::get0(
        "error.uc.oidc.authorization_request_expired",
    ));
    let action = crate::error::escape_html(&Messages::get0("error.uc.oidc.retry_login"));
    let body = format!(
        "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>{message}</title></head><body style=\"margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;font-family:system-ui,sans-serif;background:#f7f5f2;color:#2b2620\"><main style=\"max-width:420px;padding:32px;text-align:center;background:#fff;border-radius:16px;box-shadow:0 12px 40px rgba(0,0,0,.08)\"><h1 style=\"margin:0 0 24px;font-size:20px;font-weight:600\">{message}</h1><a href=\"{UC_AUTHORIZATION_PATH}\" style=\"display:inline-block;padding:10px 20px;border-radius:8px;background:#f97316;color:#fff;text-decoration:none\">{action}</a></main></body></html>"
    );
    let mut response = html_response(body);
    *response.status_mut() = StatusCode::UNAUTHORIZED;
    response
}

async fn recover_callback_login_failure(
    state: &AppState,
    headers: &HeaderMap,
    reason: &str,
    allow_recovery: bool,
) -> Result<Option<Response>, ApiError> {
    if !allow_recovery
        || !request_is_html(headers)
        || !matches!(
            reason,
            "authorization_request_not_found" | "invalid_state_parameter"
        )
    {
        return Ok(None);
    }
    let Some(session_id) = session::cookies_session_id(headers) else {
        return Ok(Some(retry_login_page()));
    };
    let Some(session) = state.oidc_client.store.load_session(&session_id).await? else {
        return Ok(Some(retry_login_page()));
    };
    let authenticated = matches!(
        session::session_view(&session),
        Some(ParsedAuthentication::User(_))
    );
    Ok(Some(redirect_response(if authenticated {
        "/"
    } else {
        UC_AUTHORIZATION_PATH
    })))
}

pub fn build_authorization_redirect(
    settings: &OidcClientSettings,
    request: &StoredAuthorizationRequest,
) -> Result<String, String> {
    url::Url::parse(&settings.authorization_endpoint())
        .map_err(|error| format!("invalid authorization endpoint: {error}"))?;
    let challenge = code_challenge_s256(&request.code_verifier);
    let scope = AUTHORIZATION_SCOPES.join(" ");
    Ok(format!(
        "{}?{}={}&{}={}&{}={}&{}={}&{}={}&{}={}&{}={}&{}={}",
        settings.authorization_endpoint(),
        parameter_names::RESPONSE_TYPE,
        encode_query_value("code"),
        parameter_names::CLIENT_ID,
        encode_query_value(&request.client_id),
        parameter_names::SCOPE,
        encode_query_value(&scope),
        parameter_names::STATE,
        encode_query_value(&request.state),
        parameter_names::REDIRECT_URI,
        encode_query_value(&request.redirect_uri),
        parameter_names::NONCE,
        encode_query_value(&code_challenge_s256(&request.nonce)),
        parameter_names::CODE_CHALLENGE,
        encode_query_value(&challenge),
        parameter_names::CODE_CHALLENGE_METHOD,
        encode_query_value(pkce::S256),
    ))
}

fn encode_query_value(value: &str) -> String {
    let mut encoded = String::with_capacity(value.len());
    for byte in value.bytes() {
        match byte {
            b'A'..=b'Z'
            | b'a'..=b'z'
            | b'0'..=b'9'
            | b'-'
            | b'.'
            | b'_'
            | b'~'
            | b':'
            | b'/'
            | b'@' => encoded.push(byte as char),
            _ => encoded.push_str(&format!("%{byte:02X}")),
        }
    }
    encoded
}

fn random_state_value() -> String {
    use base64::engine::general_purpose::URL_SAFE;
    URL_SAFE.encode(brainid_support::crypto::random_bytes(32))
}

fn random_nonce_value() -> String {
    use base64::engine::general_purpose::URL_SAFE_NO_PAD;
    URL_SAFE_NO_PAD.encode(brainid_support::crypto::random_bytes(32))
}

pub async fn authorize(State(state): State<AppState>, request: Request) -> Response {
    let settings = &state.oidc_client.settings;
    if settings.auth_base_url.is_empty() || settings.uc_base_url.is_empty() {
        return internal_error("OIDC client public base URL is missing");
    }
    let headers = request.headers();
    let cookie_session_id = session::cookies_session_id(headers);
    let existing_session = match cookie_session_id.as_deref() {
        Some(session_id) => match state.oidc_client.store.load_session(session_id).await {
            Ok(session) => session,
            Err(error) => return error.into_response(),
        },
        None => None,
    };
    let (session_id, existing_session, created) = match (cookie_session_id, existing_session) {
        (Some(session_id), Some(session)) => (session_id, Some(session), false),
        _ => (uuid::Uuid::new_v4().to_string(), None, true),
    };
    let now = Utc::now();
    let stored = StoredAuthorizationRequest {
        state: random_state_value(),
        nonce: random_nonce_value(),
        code_verifier: generate_code_verifier(),
        redirect_uri: settings.redirect_uri(),
        client_id: UC_CLIENT_ID.to_string(),
    };
    let location = match build_authorization_redirect(settings, &stored) {
        Ok(value) => value,
        Err(error) => return internal_error(error),
    };
    let mut attributes = existing_session
        .as_ref()
        .map(|session| session.attributes.clone())
        .unwrap_or_default();
    store_authorization_request(&mut attributes, settings, &stored);
    attributes.remove(SSO_TICKET_LOGIN_ATTRIBUTE);
    let principal_username =
        existing_session
            .as_ref()
            .and_then(|session| match session::session_view(session) {
                Some(ParsedAuthentication::User(view)) => Some(view.username),
                _ => None,
            });
    let creation_time = existing_session
        .as_ref()
        .map(|session| session.creation_time)
        .unwrap_or(now);
    let max_inactive_interval_seconds = existing_session
        .as_ref()
        .map(|session| session.max_inactive_interval_seconds)
        .filter(|value| *value > 0)
        .unwrap_or(DEFAULT_SESSION_MAX_INACTIVE_SECONDS);
    let session_to_save = SessionToSave {
        creation_time,
        last_accessed_time: now,
        max_inactive_interval_seconds,
        attributes: &attributes,
        principal_username: principal_username.as_deref(),
    };
    if let Err(error) = state
        .oidc_client
        .store
        .save_session(&session_id, &session_to_save)
        .await
    {
        return error.into_response();
    }
    let mut response = redirect_response(&location);
    if created {
        response
            .extensions_mut()
            .insert(web::SessionCookie(session_id));
    }
    response
}

pub async fn callback(State(state): State<AppState>, request: Request) -> Response {
    let remote_address = request
        .extensions()
        .get::<ConnectInfo<SocketAddr>>()
        .map(|connect| connect.0.ip().to_string())
        .unwrap_or_else(|| "unknown".to_string());
    let headers = request.headers().clone();
    let pairs = query_pairs(request.uri().query());
    match handle_callback(&state, &headers, &remote_address, &pairs).await {
        Ok(response) => response,
        Err(CallbackError::Login(reason)) => {
            tracing::info!(
                "{}",
                Messages::get("log.uc.oidc.login_failed", std::slice::from_ref(&reason))
            );
            let is_ticket =
                query_value(&pairs, "ticket").is_some_and(|value| !value.trim().is_empty());
            match recover_callback_login_failure(&state, &headers, &reason, !is_ticket).await {
                Ok(Some(response)) => response,
                Ok(None) => send_error_response(
                    StatusCode::UNAUTHORIZED,
                    OIDC_CALLBACK_PATH,
                    request_is_html(&headers),
                ),
                Err(error) => {
                    internal_callback_failure(&format!("{error:?}"));
                    send_error_response(
                        StatusCode::INTERNAL_SERVER_ERROR,
                        OIDC_CALLBACK_PATH,
                        request_is_html(&headers),
                    )
                }
            }
        }
        Err(CallbackError::Forbidden(id_token)) => {
            forbidden_response(&state.oidc_client.settings, id_token.as_deref(), &headers)
        }
        Err(CallbackError::Api(error)) => {
            internal_callback_failure(&format!("{error:?}"));
            send_error_response(
                StatusCode::INTERNAL_SERVER_ERROR,
                OIDC_CALLBACK_PATH,
                request_is_html(&headers),
            )
        }
        Err(CallbackError::Internal(message)) => {
            internal_callback_failure(&message);
            send_error_response(
                StatusCode::INTERNAL_SERVER_ERROR,
                OIDC_CALLBACK_PATH,
                request_is_html(&headers),
            )
        }
    }
}

fn internal_callback_failure(detail: &str) {
    tracing::error!(
        error = %detail,
        path = OIDC_CALLBACK_PATH,
        "{}",
        Messages::get0("log.communal.handler.request_failed")
    );
}

async fn handle_callback(
    state: &AppState,
    headers: &HeaderMap,
    remote_address: &str,
    params: &[(String, String)],
) -> Result<Response, CallbackError> {
    let client = &state.oidc_client;
    let Some(cookie_session_id) = session::cookies_session_id(headers) else {
        return Err(CallbackError::Login(
            "authorization_request_not_found".to_string(),
        ));
    };
    let Some(session) = client.store.load_session(&cookie_session_id).await? else {
        return Err(CallbackError::Login(
            "authorization_request_not_found".to_string(),
        ));
    };
    if let Some(ticket) = query_value(params, "ticket").filter(|value| !value.trim().is_empty()) {
        return handle_ticket_callback(
            state,
            headers,
            remote_address,
            &cookie_session_id,
            &session,
            params,
            &ticket,
        )
        .await;
    }
    let pending = pending_authorization_requests(&session.attributes);
    if pending.is_empty() {
        return Err(CallbackError::Login(
            "authorization_request_not_found".to_string(),
        ));
    }
    let Some(state_value) = query_value(params, parameter_names::STATE) else {
        return Err(CallbackError::Login("invalid_state_parameter".to_string()));
    };
    let Some(stored) = pending
        .into_iter()
        .find(|request| constant_time_equals(state_value.as_bytes(), request.state.as_bytes()))
    else {
        return Err(CallbackError::Login("invalid_state_parameter".to_string()));
    };
    if let Some(error) = query_value(params, parameter_names::ERROR) {
        let description = query_value(params, parameter_names::ERROR_DESCRIPTION);
        return Err(CallbackError::Login(failure_reason(
            &error,
            description.as_deref(),
        )));
    }
    let Some(code) =
        query_value(params, parameter_names::CODE).filter(|value| !value.trim().is_empty())
    else {
        return Err(CallbackError::Login(
            "missing_authorization_code".to_string(),
        ));
    };
    if client.settings.client_secret.trim().is_empty() {
        return Err(CallbackError::Internal(Messages::get(
            "error.auth.client.secret_missing",
            &[UC_CLIENT_ID.to_string()],
        )));
    }
    let token = match client
        .http
        .exchange_code(
            &client.settings,
            &code,
            &stored.redirect_uri,
            &stored.code_verifier,
        )
        .await
    {
        Ok(token) => token,
        Err(TokenExchangeError::OAuth { error, description }) => {
            return Err(CallbackError::Login(failure_reason(
                &error,
                description.as_deref(),
            )));
        }
        Err(TokenExchangeError::Internal(message)) => {
            return Err(CallbackError::Login(format!(
                "invalid_token_response: {message}"
            )));
        }
    };
    let Some(id_token) = token.id_token.filter(|value| !value.trim().is_empty()) else {
        return Err(CallbackError::Login("missing_id_token".to_string()));
    };
    let jwks = client
        .http
        .fetch_jwks(&client.settings)
        .await
        .map_err(|message| CallbackError::Login(format!("invalid_id_token: {message}")))?;
    let expected_nonce = code_challenge_s256(&stored.nonce);
    let claims = validate_id_token(
        &id_token,
        &jwks,
        &client.settings.issuer(),
        UC_CLIENT_ID,
        &expected_nonce,
        Utc::now(),
    )
    .map_err(|error| CallbackError::Login(error.code().to_string()))?;
    let user = match client.users.find_user_details(&claims.subject).await? {
        Some(user) if user.is_active() => user,
        _ => {
            client.store.delete_session(&cookie_session_id).await?;
            client
                .store
                .remove_registry_entry(&cookie_session_id)
                .await?;
            return Err(CallbackError::Forbidden(Some(id_token)));
        }
    };
    let saved_redirect = session
        .attributes
        .get(BRAINID_SECURITY_SAVED_REDIRECT)
        .and_then(|value| serde_json::from_value::<SavedRedirect>(value.clone()).ok());
    let csrf_token = uuid::Uuid::new_v4().to_string();
    let resume = resume_after_login(saved_redirect.as_ref(), &csrf_token);
    let new_session_id = uuid::Uuid::new_v4().to_string();
    let authentication_time = Local::now().naive_local();
    let ip = client_ip_for_request(headers, remote_address);
    let user_agent_header = headers
        .get(header::USER_AGENT)
        .and_then(|value| value.to_str().ok());
    let security_context = build_security_context(
        &user,
        &new_session_id,
        remote_address,
        &ip,
        user_agent_header,
        authentication_time,
    );
    let mut attributes = session.attributes.clone();
    remove_authorization_request(&mut attributes, &client.settings, &stored.state);
    attributes.remove(BRAINID_SECURITY_SAVED_REDIRECT);
    attributes.remove(BRAINID_SAVED_REQUEST_ATTRIBUTE);
    attributes.insert(
        BRAINID_SECURITY_CONTEXT_ATTRIBUTE.to_string(),
        security_context,
    );
    attributes.insert(OIDC_ID_TOKEN_ATTRIBUTE.to_string(), Value::String(id_token));
    let max_inactive_interval_seconds = if session.max_inactive_interval_seconds > 0 {
        session.max_inactive_interval_seconds
    } else {
        DEFAULT_SESSION_MAX_INACTIVE_SECONDS
    };
    client
        .store
        .remove_registry_entry(&cookie_session_id)
        .await?;
    client.store.delete_session(&cookie_session_id).await?;
    let session_to_save = SessionToSave {
        creation_time: session.creation_time,
        last_accessed_time: Utc::now(),
        max_inactive_interval_seconds,
        attributes: &attributes,
        principal_username: Some(&user.username),
    };
    client
        .store
        .save_session_with_device(
            &new_session_id,
            &session_to_save,
            claims.session_id.as_deref(),
        )
        .await?;
    client
        .store
        .save_registry_entry(&OidcSessionEntry {
            session_id: new_session_id.clone(),
            authorities: BTreeMap::new(),
            subject: Some(claims.subject.clone()),
            issuer: Some(claims.issuer.clone()),
            audience: Some(claims.audiences.clone()),
            provider_session_id: claims.session_id.clone(),
        })
        .await?;
    client
        .users
        .update_auth_succeed_info(&user.id, &ip, authentication_time)
        .await?;
    let audit_actor = crate::protocol_audit::ProtocolAuditActor {
        user_id: &user.id,
        username: &user.username,
        user_type: user.user_type.clone(),
        provider_type: Some("oidc"),
        session_id: Some(hash_session_id(&new_session_id)),
    };
    crate::protocol_audit::publish_protocol_authentication_remote(
        state,
        headers,
        Some(remote_address),
        EventType::LoginUc,
        EventStatus::Success,
        Target::new(&user.id, &user.username, TargetType::Uc),
        &audit_actor,
    );
    let mut response = match resume {
        LoginResume::Redirect(location) => redirect_response(&location),
        LoginResume::Html(html) => html_response(html),
    };
    web::append_cookie(response.headers_mut(), clear_csrf_cookie_header());
    web::append_cookie(
        response.headers_mut(),
        crate::csrf_policy::csrf_cookie_header(&csrf_token),
    );
    response
        .extensions_mut()
        .insert(web::SessionCookie(new_session_id));
    Ok(response)
}

async fn handle_ticket_callback(
    state: &AppState,
    headers: &HeaderMap,
    remote_address: &str,
    cookie_session_id: &str,
    session: &StoredSession,
    params: &[(String, String)],
    ticket: &str,
) -> Result<Response, CallbackError> {
    let client = &state.oidc_client;
    let Some(stored_value) = session.attributes.get(SSO_TICKET_LOGIN_ATTRIBUTE) else {
        return Err(CallbackError::Login(
            "authorization_request_not_found".to_string(),
        ));
    };
    let Some(stored) = StoredSsoTicketLogin::from_session_value(stored_value) else {
        return Err(CallbackError::Login(
            "authorization_request_not_found".to_string(),
        ));
    };
    let Some(state_value) = query_value(params, parameter_names::STATE) else {
        return Err(CallbackError::Login("invalid_state_parameter".to_string()));
    };
    if !constant_time_equals(state_value.as_bytes(), stored.state.as_bytes()) {
        return Err(CallbackError::Login("invalid_state_parameter".to_string()));
    }
    if let Some(error) = query_value(params, parameter_names::ERROR) {
        let description = query_value(params, parameter_names::ERROR_DESCRIPTION);
        return Err(CallbackError::Login(failure_reason(
            &error,
            description.as_deref(),
        )));
    }
    let provider_session_id = query_value(params, "provider_session_hash").filter(|value| {
        value.len() == 43
            && value
                .bytes()
                .all(|byte| byte.is_ascii_alphanumeric() || byte == b'-' || byte == b'_')
    });
    let service = client.settings.redirect_uri();
    if stored.redirect_uri != service {
        return Err(CallbackError::Login("invalid_ticket".to_string()));
    }

    let manager = brainid_bd_token::session::SessionStore::from_redis(state.redis.clone())
        .manager()
        .clone();
    let server = brainid_bd_token::core::sso::SsoServer::new(manager);
    let (login_id, ticket_device_id) =
        match server.validate_ticket_with_device(ticket, &service).await {
            Ok((login_id, device_id)) => (login_id, device_id),
            Err(_) => return Err(CallbackError::Login("invalid_ticket".to_string())),
        };
    let provider_session_id = ticket_device_id.clone().or(provider_session_id);
    let user = match client.users.find_user_details(&login_id).await? {
        Some(user) if user.is_active() => user,
        _ => {
            client.store.delete_session(cookie_session_id).await?;
            client
                .store
                .remove_registry_entry(cookie_session_id)
                .await?;
            return Err(CallbackError::Login("user_not_found".to_string()));
        }
    };
    let saved_redirect = session
        .attributes
        .get(BRAINID_SECURITY_SAVED_REDIRECT)
        .and_then(|value| serde_json::from_value::<SavedRedirect>(value.clone()).ok());
    let csrf_token = uuid::Uuid::new_v4().to_string();
    let resume = resume_after_login(saved_redirect.as_ref(), &csrf_token);
    let new_session_id = uuid::Uuid::new_v4().to_string();
    let authentication_time = Local::now().naive_local();
    let ip = client_ip_for_request(headers, remote_address);
    let user_agent_header = headers
        .get(header::USER_AGENT)
        .and_then(|value| value.to_str().ok());
    let security_context = build_security_context(
        &user,
        &new_session_id,
        remote_address,
        &ip,
        user_agent_header,
        authentication_time,
    );
    let mut attributes = session.attributes.clone();
    attributes.remove(SSO_TICKET_LOGIN_ATTRIBUTE);
    clear_authorization_requests(&mut attributes);
    attributes.remove(BRAINID_SECURITY_SAVED_REDIRECT);
    attributes.remove(BRAINID_SAVED_REQUEST_ATTRIBUTE);
    attributes.remove(OIDC_ID_TOKEN_ATTRIBUTE);
    attributes.insert(
        BRAINID_SECURITY_CONTEXT_ATTRIBUTE.to_string(),
        security_context,
    );
    let max_inactive_interval_seconds = if session.max_inactive_interval_seconds > 0 {
        session.max_inactive_interval_seconds
    } else {
        DEFAULT_SESSION_MAX_INACTIVE_SECONDS
    };
    client
        .store
        .remove_registry_entry(cookie_session_id)
        .await?;
    client.store.delete_session(cookie_session_id).await?;
    let session_to_save = SessionToSave {
        creation_time: session.creation_time,
        last_accessed_time: Utc::now(),
        max_inactive_interval_seconds,
        attributes: &attributes,
        principal_username: Some(&user.username),
    };
    client
        .store
        .save_session_with_device(
            &new_session_id,
            &session_to_save,
            ticket_device_id.as_deref(),
        )
        .await?;
    client
        .store
        .save_registry_entry(&OidcSessionEntry {
            session_id: new_session_id.clone(),
            authorities: BTreeMap::new(),
            subject: Some(login_id),
            issuer: Some(client.settings.issuer()),
            audience: Some(vec![UC_CLIENT_ID.to_string()]),
            provider_session_id,
        })
        .await?;
    client
        .users
        .update_auth_succeed_info(&user.id, &ip, authentication_time)
        .await?;
    let audit_actor = crate::protocol_audit::ProtocolAuditActor {
        user_id: &user.id,
        username: &user.username,
        user_type: user.user_type.clone(),
        provider_type: Some("sso"),
        session_id: Some(hash_session_id(&new_session_id)),
    };
    crate::protocol_audit::publish_protocol_authentication_remote(
        state,
        headers,
        Some(remote_address),
        EventType::LoginUc,
        EventStatus::Success,
        Target::new(&user.id, &user.username, TargetType::Uc),
        &audit_actor,
    );
    let mut response = match resume {
        LoginResume::Redirect(location) => redirect_response(&location),
        LoginResume::Html(html) => html_response(html),
    };
    web::append_cookie(response.headers_mut(), clear_csrf_cookie_header());
    web::append_cookie(
        response.headers_mut(),
        crate::csrf_policy::csrf_cookie_header(&csrf_token),
    );
    response
        .extensions_mut()
        .insert(web::SessionCookie(new_session_id));
    Ok(response)
}

fn forbidden_response(
    settings: &OidcClientSettings,
    id_token: Option<&str>,
    headers: &HeaderMap,
) -> Response {
    match forbidden_logout_redirect(
        &settings.auth_base_url,
        &settings.forbidden_redirect_uri(),
        id_token,
    ) {
        ForbiddenOutcome::Redirect(location) => redirect_response(&location),
        ForbiddenOutcome::Forbidden => crate::error::send_error_response(
            StatusCode::FORBIDDEN,
            OIDC_CALLBACK_PATH,
            request_is_html(headers),
        ),
    }
}

fn client_ip_for_request(headers: &HeaderMap, remote_address: &str) -> String {
    client_ip_for_request_with(
        headers,
        remote_address,
        brainid_audit::request::configured_client_ip_resolver(),
    )
}

fn client_ip_for_request_with(
    headers: &HeaderMap,
    remote_address: &str,
    resolver: &ClientIpResolver,
) -> String {
    let forwarded: Vec<String> = headers
        .get_all("x-forwarded-for")
        .iter()
        .filter_map(|value| value.to_str().ok())
        .map(str::to_string)
        .collect();
    let references: Vec<&str> = forwarded.iter().map(String::as_str).collect();
    resolver.resolve(remote_address, &references)
}

fn build_geo_location_json(ip: &str) -> Value {
    let location = brainid_audit::geo::get_geo_location(ip);
    let object = location.as_object();
    let text = |key: &str| {
        object
            .and_then(|object| object.get(key))
            .and_then(Value::as_str)
    };
    let provider = object
        .and_then(|object| object.get("provider"))
        .and_then(Value::as_object);
    let provider_type = provider
        .and_then(|provider| provider.get("provider"))
        .and_then(Value::as_str)
        .unwrap_or("default");
    let provider_name = provider
        .and_then(|provider| provider.get("name"))
        .and_then(Value::as_str)
        .unwrap_or("ip2region");
    json!({
        "ip": ip,
        "continentCode": null,
        "continentName": null,
        "countryCode": null,
        "countryName": text("countryName"),
        "provinceCode": text("provinceCode"),
        "provinceName": text("provinceName"),
        "cityCode": text("cityCode"),
        "cityName": text("cityName"),
        "longitude": null,
        "latitude": null,
        "provider": {
            "provider": provider_type,
            "name": provider_name,
        },
    })
}

fn build_user_agent_json(header: Option<&str>) -> Value {
    let parsed = brainid_audit::user_agent::parse(header);
    let text = |value: Option<String>| value.unwrap_or_else(|| "Unknown".to_string());
    json!({
        "browser": text(parsed.browser),
        "browserType": text(parsed.browser_type),
        "browserMajorVersion": text(parsed.browser_major_version),
        "deviceType": text(parsed.device_type),
        "platform": text(parsed.platform),
        "platformVersion": text(parsed.platform_version),
        "renderingEngineMaker": null,
    })
}

fn build_user_details_json(user: &UserDetails) -> Value {
    serde_json::to_value(user).expect("user details serialize")
}

fn build_security_context(
    user: &UserDetails,
    session_id: &str,
    remote_address: &str,
    client_ip: &str,
    user_agent_header: Option<&str>,
    authentication_time: NaiveDateTime,
) -> Value {
    let principal = build_user_details_json(user);
    json!({
        "authentication": {
            "authorities": [],
            "credentials": null,
            "details": {
                "remoteAddress": remote_address,
                "sessionId": session_id,
                "userAgent": build_user_agent_json(user_agent_header),
                "geoLocation": build_geo_location_json(client_ip),
                "authenticationProvider": {
                    "type": "oidc",
                    "name": "OIDC",
                },
                "authenticationTime": authentication_time.format("%Y-%m-%d %H:%M:%S").to_string(),
            },
            "authenticated": true,
            "principal": principal,
        },
    })
}

fn build_logout_url(settings: &OidcClientSettings, id_token: Option<&str>) -> Option<String> {
    let id_token = id_token.filter(|value| !value.trim().is_empty())?;
    if settings.auth_base_url.is_empty() {
        return None;
    }
    let mut url = url::Url::parse(&settings.logout_endpoint()).ok()?;
    {
        let mut query = url.query_pairs_mut();
        query
            .append_pair(parameter_names::ID_TOKEN_HINT, id_token)
            .append_pair(parameter_names::CLIENT_ID, UC_CLIENT_ID);
        if !settings.uc_base_url.is_empty() {
            query.append_pair(
                parameter_names::POST_LOGOUT_REDIRECT_URI,
                &settings.post_logout_redirect_uri(),
            );
        }
    }
    Some(url.to_string())
}

fn clear_csrf_cookie_header() -> String {
    format!(
        "{}=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Secure; SameSite=Lax",
        web::CSRF_COOKIE_NAME
    )
}

pub async fn logout(State(state): State<AppState>, request: Request) -> Response {
    let is_html = is_html_request(
        request
            .headers()
            .get(header::ACCEPT)
            .and_then(|value| value.to_str().ok()),
    );
    let session_id = session::cookies_session_id(request.headers());
    let mut id_token = None;
    let mut logout_username = None;
    if let Some(existing_session_id) = session_id.as_deref() {
        match state
            .oidc_client
            .store
            .load_session(existing_session_id)
            .await
        {
            Ok(Some(session)) => {
                id_token = session
                    .attributes
                    .get(OIDC_ID_TOKEN_ATTRIBUTE)
                    .and_then(Value::as_str)
                    .map(str::to_string);
                if let Err(error) = state
                    .oidc_client
                    .store
                    .remove_registry_entry(existing_session_id)
                    .await
                {
                    return error.into_response();
                }
                if let Err(error) = state
                    .oidc_client
                    .store
                    .delete_session(existing_session_id)
                    .await
                {
                    return error.into_response();
                }
                if let Some(ParsedAuthentication::User(view)) = session::session_view(&session) {
                    logout_username = Some(view.username.clone());
                    let actor = crate::protocol_audit::ProtocolAuditActor {
                        user_id: &view.id,
                        username: &view.username,
                        user_type: crate::protocol_audit::user_type_from_session_attributes(
                            &session.attributes,
                        ),
                        provider_type: view.authentication_provider.as_deref(),
                        session_id: Some(hash_session_id(existing_session_id)),
                    };
                    crate::protocol_audit::publish_protocol_authentication(
                        &state,
                        request.headers(),
                        EventType::LogoutUcUc,
                        EventStatus::Success,
                        Target::new(&view.id, &view.username, TargetType::Uc),
                        &actor,
                    );
                }
            }
            Ok(None) => {}
            Err(error) => return error.into_response(),
        }
    }
    if id_token.is_none()
        && let Some(username) = logout_username.as_deref()
    {
        let notifier = state
            .rabbitmq
            .as_ref()
            .map(|factory| factory.session_revoked_notifier());
        if let Err(error) = brainid_core::logout_notification::terminate_all_sessions_for_username(
            &state.pool,
            &state.redis,
            username,
            notifier.as_deref(),
        )
        .await
        {
            tracing::warn!(
                %error,
                "{}",
                Messages::get(
                    "log.uc.logout_notification.terminate_failed",
                    &[error.to_string()]
                )
            );
        }
    }
    let logout_url = build_logout_url(&state.oidc_client.settings, id_token.as_deref());
    let mut response = if is_html {
        redirect_response(logout_url.as_deref().unwrap_or("/"))
    } else {
        web::json_response(&ApiRestResult::ok(LogoutResult { logout_url }))
    };
    web::append_cookie(response.headers_mut(), clear_csrf_cookie_header());
    if session_id.is_some() {
        let new_session_id = uuid::Uuid::new_v4().to_string();
        let now = Utc::now();
        let anonymous = SessionToSave {
            creation_time: now,
            last_accessed_time: now,
            max_inactive_interval_seconds: DEFAULT_SESSION_MAX_INACTIVE_SECONDS,
            attributes: &BTreeMap::new(),
            principal_username: None,
        };
        if let Err(error) = state
            .oidc_client
            .store
            .save_session(&new_session_id, &anonymous)
            .await
        {
            return error.into_response();
        }
        response
            .extensions_mut()
            .insert(web::SessionCookie(new_session_id));
    }
    response
}

const BACKCHANNEL_LOGOUT_VALIDATION_URI: &str =
    "https://openid.net/specs/openid-connect-backchannel-1_0.html#Validation";

fn backchannel_oauth2_error(description: Option<&str>) -> Response {
    let mut body = serde_json::Map::new();
    body.insert(
        "error".to_string(),
        Value::String("invalid_request".to_string()),
    );
    if let Some(description) = description.filter(|value| !value.trim().is_empty()) {
        body.insert(
            "error_description".to_string(),
            Value::String(description.to_string()),
        );
        body.insert(
            "error_uri".to_string(),
            Value::String(BACKCHANNEL_LOGOUT_VALIDATION_URI.to_string()),
        );
    }
    let mut response = web::json_response(&Value::Object(body));
    *response.status_mut() = StatusCode::BAD_REQUEST;
    response.headers_mut().insert(
        header::CONTENT_TYPE,
        HeaderValue::from_static("application/json;charset=UTF-8"),
    );
    response
}

pub async fn back_channel_logout(State(state): State<AppState>, request: Request) -> Response {
    let (parts, body) = request.into_parts();
    let bytes = match axum::body::to_bytes(body, 128 * 1024).await {
        Ok(bytes) => bytes,
        Err(_) => return backchannel_oauth2_error(None),
    };
    let content_type = parts
        .headers
        .get(header::CONTENT_TYPE)
        .and_then(|value| value.to_str().ok())
        .unwrap_or_default();
    let raw_jwt = content_type
        .split(';')
        .next()
        .unwrap_or_default()
        .trim()
        .eq_ignore_ascii_case("application/jwt")
        .then(|| std::str::from_utf8(&bytes).ok())
        .flatten()
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string);
    let token = raw_jwt.or_else(|| {
        url::form_urlencoded::parse(&bytes)
            .find(|(key, _)| key == "logout_token")
            .map(|(_, value)| value.into_owned())
            .or_else(|| query_value(&query_pairs(parts.uri.query()), "logout_token"))
            .filter(|value| !value.trim().is_empty())
    });
    let Some(token) = token else {
        return backchannel_oauth2_error(None);
    };
    let client = &state.oidc_client;
    let jwks = match client.http.fetch_logout_jwks(&client.settings).await {
        Ok(jwks) => jwks,
        Err(message) => return internal_error(message),
    };
    let claims = match validate_logout_token(
        &token,
        &jwks,
        &client.settings.issuer(),
        UC_CLIENT_ID,
        Utc::now(),
    ) {
        Ok(claims) => claims,
        Err(error @ (JwtVerificationError::Key | JwtVerificationError::Signature)) => {
            let refreshed = match client.http.refresh_logout_jwks(&client.settings).await {
                Ok(Some(jwks)) => jwks,
                Ok(None) => return backchannel_oauth2_error(Some(&error.to_string())),
                Err(message) => return internal_error(message),
            };
            match validate_logout_token(
                &token,
                &refreshed,
                &client.settings.issuer(),
                UC_CLIENT_ID,
                Utc::now(),
            ) {
                Ok(claims) => claims,
                Err(error) => return backchannel_oauth2_error(Some(&error.to_string())),
            }
        }
        Err(error) => return backchannel_oauth2_error(Some(&error.to_string())),
    };
    let entries = if let Some(sid) = claims.session_id.as_deref() {
        match client.store.registry_entries_by_sid(sid).await {
            Ok(entries) => entries,
            Err(error) => return error.into_response(),
        }
    } else if let Some(subject) = claims.subject.as_deref() {
        match client.store.registry_entries_by_subject(subject).await {
            Ok(entries) => entries,
            Err(error) => return error.into_response(),
        }
    } else {
        return backchannel_oauth2_error(None);
    };
    let entry_matches = |entry: &OidcSessionEntry| -> bool {
        let issuer_matches = entry.issuer.as_deref().is_some_and(|issuer| {
            issuer.trim_end_matches('/') == claims.issuer.trim_end_matches('/')
        });
        if !issuer_matches {
            return false;
        }
        let audience_matches = entry.audience.as_ref().is_some_and(|audience| {
            claims
                .audiences
                .iter()
                .any(|audience_claim| audience.contains(audience_claim))
        });
        if !audience_matches {
            return false;
        }
        if let Some(sid) = claims.session_id.as_deref() {
            return entry.provider_session_id.as_deref() == Some(sid);
        }
        claims
            .subject
            .as_deref()
            .is_some_and(|subject| entry.subject.as_deref() == Some(subject))
    };
    for entry in entries.into_iter().filter(entry_matches) {
        if let Err(error) = client.store.remove_registry_entry(&entry.session_id).await {
            return error.into_response();
        }
        if let Err(error) = client.store.delete_session(&entry.session_id).await {
            return error.into_response();
        }
    }
    StatusCode::OK.into_response()
}

pub async fn oauth_profile_middleware(request: Request, next: axum::middleware::Next) -> Response {
    let path = request.uri().path().to_string();
    let is_oauth_chain = path.starts_with("/oauth2/")
        || path.starts_with("/login/oauth2/")
        || path.starts_with("/logout/connect/back-channel/");
    let mut response = next.run(request).await;
    if is_oauth_chain {
        let headers = response.headers_mut();
        headers.remove("content-security-policy");
        headers.remove("permissions-policy");
        headers.remove("referrer-policy");
        headers.remove(header::VARY);
        headers.insert("x-xss-protection", HeaderValue::from_static("0"));
    }
    response
}

#[cfg(test)]
mod tests;
