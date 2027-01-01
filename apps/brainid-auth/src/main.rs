use std::collections::HashMap;
use std::net::SocketAddr;
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

use async_trait::async_trait;
use axum::Json;
use axum::Router;
use axum::body::{Body, Bytes};
use axum::extract::{ConnectInfo, Extension, FromRef, Query, RawQuery, Request, State};
use axum::http::{HeaderMap, HeaderValue, Method, StatusCode, Uri, header};
use axum::middleware::{self, Next};
use axum::response::{IntoResponse, Response};
use axum::routing::{get, post, put};
use base64::Engine;
use brainid_audit::runtime::AuditRuntime;
use brainid_auth::auth_flow::{
    BIND_REDIRECT_ATTRIBUTE, REQUIRE_MFA, continue_redirect, remember_me_requested,
};
use brainid_auth::error::{bad_request, exception_response, unauthorized};
use brainid_auth::identity::{PasswordGrantAuthenticator, PgPasswordGrantPolicy, SsoUserLookup};
use brainid_auth::idp_login::{
    IDP_NOT_BIND_ATTRIBUTE, IdpLoginState, ReqwestIdpOAuthClient, bind_handler, callback_handler,
    redirect_handler,
};
use brainid_auth::infra::{
    CoreOtpPort, PgAesCipher, PgIdentityProviderConfigSource, PgIdentityProviderStore,
    PgMfaConfiguration, PgMfaCredentialRepository, PgOidcUserLookup, PgPasswordPolicy,
    PgUserRepository, RedisAttemptCounter, RedisKvStore, RedisOidcSessions, RedisSessionIndex,
    RedisSessionStore, ReqwestLogoutClient, SnapshotSettings, load_all_settings_map,
    load_snapshot_settings,
};
use brainid_auth::login::{PasswordLoginService, decrypt_submitted_password};
use brainid_auth::login_failure::{
    LoginFailureContext, LoginFailureRecorder, LoginFailureUserStore, record_login_failure,
};
use brainid_auth::login_flow::{
    LoginClientIp, LoginCompleter, LoginCompletionRequest, append_csrf_rotation,
    bind_redirect_ok_html, bind_redirect_response, csrf_clear_cookie_header, filter_json_response,
    is_html_request,
};
use brainid_auth::mfa::MfaAuthenticationSnapshot;
use brainid_auth::mfa::{MfaChallengeService, MfaCompletion};
use brainid_auth::models::{
    CurrentStatusResult, ForgetPasswordRequest, MfaChallengeResult, MfaTotpSetupResult,
    PrepareForgetPasswordRequest, ResetPasswordRequest, SessionStatus,
};
use brainid_auth::oidc::{
    BackChannelLogoutSender, DEFAULT_CACHE_PREFIX, InternalJwkSource, SessionAuthorizationIndex,
    SessionLogoutListener, to_login_config,
};
use brainid_auth::oidc_app::{
    AppOidcShared, AppOidcState, PgAppAccessChecker, PgAppOidcConfigStore,
    PgRegisteredClientRepository,
};
use brainid_auth::oidc_device::RedisDeviceAuthorizationStore;
use brainid_auth::oidc_http::{self, OidcState};
use brainid_auth::oidc_http::{OidcPasswordAuthenticator, OidcSessions, OidcUserLookup};
use brainid_auth::oidc_redis::{
    IndexedAuthorizationService, PrefixedKeyValueStore, RedisExchangeLock, RedisKeyValueStore,
    RedisLogoutAuthorizationStore, RedisOidcSessionRegistry,
};
use brainid_auth::otp_login::{
    OtpLoginState, OtpRecipientLookup, mail_otp_login_handler, send_mail_handler, send_sms_handler,
    sms_otp_login_handler,
};
use brainid_auth::password::Argon2PasswordEncoder;
use brainid_auth::password_reset::PasswordResetService;
use brainid_auth::policy::AuthenticationPolicyEvaluator;
use brainid_auth::ports::{OtpPort, SessionRevocation};
use brainid_auth::rate_limit::{
    RateLimitBucket, RateLimitSettings, classify_rate_limit, counter_key, is_token_endpoint,
};
use brainid_auth::remember_me::{
    DEFAULT_REMEMBER_ME_VALIDITY_SECONDS, clear_remember_me_cookie_header,
    issue_remember_me_cookie, unverified_username_from_cookie, verify_cookie_value,
};
use brainid_auth::session_termination::PgSessionRevocation;
use brainid_communal::entity::authn::IdentityProviderEntity;
use brainid_communal::enums::authn::MfaMethod;
use brainid_core::config::{self, DataSourceConfig};
use brainid_core::context::ServerProperties;
use brainid_core::security::configurer::resolve_session_valid_time;
use brainid_core::setting::security_setting_constants::{
    SECURITY_BASIC_SESSION_VALID_TIME, default_value as default_security_setting_value,
};
use brainid_core::web::{self, SessionCookie};
use brainid_protocol_oidc::client::{
    InMemoryRegisteredClientRepository, RegisteredClientRepository,
};
use brainid_protocol_oidc::principal::SessionRegistry;
use brainid_protocol_oidc::services::{
    AuthorizationConsentService, AuthorizationService, KeyValueStore,
    RedisAuthorizationConsentService, RedisAuthorizationService,
};
use brainid_protocol_oidc::token_generation::ExchangeLock;
use brainid_support::constant::{
    API_PATH, LAST_LOGIN_IDENTITY_COOKIE_NAME, REMEMBER_ME_COOKIE_NAME,
};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use brainid_support::security::savedredirect::SavedRedirect;
use brainid_support::security::userdetails::UserType;
use brainid_support::security::web::ClientIpResolver;
use chrono::{Local, Utc};
use futures::StreamExt;
use rand::Rng;
use serde::Deserialize;
use serde_json::{Value, json};
use sqlx::PgPool;
use sqlx::postgres::PgPoolOptions;

mod unified_login;

const SESSION_AUTHENTICATION_ATTRIBUTE: &str = "brainid.auth.authentication";
const BRAINID_SAVED_REQUEST_ATTRIBUTE: &str = "BRAINID_SECURITY_SAVED_REQUEST";
const SAVED_REDIRECT_ATTRIBUTE: &str = "BRAINID_SECURITY_SAVED_REDIRECT";
const LOGIN_SECRET_ATTRIBUTE: &str = "BRAINID_LOGIN_SECRET";
const LOGIN_SECRET_ALIAS_ATTRIBUTE: &str = "login";
const PUBLIC_SECRET_PATH: &str = "/apis/brainid.tolim.cn/v1/public_secret";
const CLIENT_IP_HEADER: &str = "x-brainid-client-ip";
const CACHE_PREFIX: &str = "brainid";
const RATE_LIMIT_WINDOW_SECONDS: u64 = 60;
const RATE_LIMIT_FALLBACK_MAX_ENTRIES: usize = 10_000;
const TOKEN_GRANT_PREFIX_LIMIT: usize = 4 * 1024;
const LOGOUT_CSRF_BODY_LIMIT: usize = 128 * 1024;

#[derive(Clone)]
struct AppState {
    pool: PgPool,
    audit: AuditRuntime,
    redis: redis::aio::ConnectionManager,
    server: ServerProperties,
    settings: Arc<SnapshotSettings>,
    otp: Arc<dyn OtpPort>,
    rate_limits: RateLimitSettings,
    rate_limit_fallback: Arc<InProcessRateLimiter>,
    client_ip: ClientIpResolver,
    oidc: OidcState,
    app_oidc: AppOidcState,
    remember_me_key: Option<String>,
    rabbitmq: Option<brainid_core::message::rabbitmq::RabbitMqPublisherFactory>,
    protocol: brainid_protocol_hosting::AppState,
}

impl FromRef<AppState> for OidcState {
    fn from_ref(state: &AppState) -> Self {
        state.oidc.clone()
    }
}

impl FromRef<AppState> for AppOidcState {
    fn from_ref(state: &AppState) -> Self {
        state.app_oidc.clone()
    }
}

impl FromRef<AppState> for brainid_auth::storage_file::StorageHttpState {
    fn from_ref(state: &AppState) -> Self {
        Self::new(state.pool.clone(), state.redis.clone())
    }
}

impl FromRef<AppState> for brainid_protocol_hosting::AppState {
    fn from_ref(state: &AppState) -> Self {
        state.protocol.clone()
    }
}

impl FromRef<AppState> for brainid_auth::consent::ConsentHttpState {
    fn from_ref(state: &AppState) -> Self {
        Self {
            consent: state.protocol.consent.clone(),
            users: Arc::new(brainid_auth::consent::PgConsentUserLookup::new(
                state.pool.clone(),
            )),
            sessions: Arc::new(brainid_auth::consent::RedisConsentSessionManager::new(
                state.redis.clone(),
                state.pool.clone(),
                state.oidc.back_channel_logout.clone(),
                state.rabbitmq.clone(),
            )),
            app_access: state.app_oidc.app_access.clone(),
        }
    }
}

#[derive(Debug, Deserialize)]
struct PublicSecretQuery {
    #[serde(rename = "type")]
    secret_type: Option<String>,
}

#[derive(Debug, Deserialize)]
struct ForgetPasswordCodeQuery {
    recipient: Option<String>,
}

#[derive(Debug, Default, Deserialize)]
struct PasswordLoginForm {
    username: Option<String>,
    password: Option<String>,
    #[serde(rename = "remember-me")]
    remember_me: Option<String>,
}

fn session_id_from_headers(headers: &HeaderMap) -> Option<String> {
    let cookie = headers.get(axum::http::header::COOKIE)?.to_str().ok()?;
    let value = web::cookie_value(cookie, web::SESSION_COOKIE_NAME)?;
    web::parse_session_cookie(&value)
}

fn resolve_or_create_session(headers: &HeaderMap) -> (String, bool) {
    match session_id_from_headers(headers) {
        Some(session_id) => (session_id, false),
        None => (uuid::Uuid::new_v4().to_string(), true),
    }
}

fn attach_session_cookie(mut response: Response, session_id: &str, created: bool) -> Response {
    if created {
        response
            .extensions_mut()
            .insert(SessionCookie(session_id.to_string()));
    }
    response
}

fn redirect_response(location: impl Into<String>) -> Response {
    let location = location.into();
    match HeaderValue::from_str(&location) {
        Ok(value) => {
            let mut response = Response::new(axum::body::Body::empty());
            *response.status_mut() = StatusCode::FOUND;
            response
                .headers_mut()
                .insert(axum::http::header::LOCATION, value);
            response
        }
        Err(_) => exception_response(&BrainIdException::with_status(
            Messages::get0("error.auth.login.no_pending_authorization"),
            400,
        )),
    }
}

fn remember_me_key_from_env() -> Option<String> {
    let configured = brainid_support::config::var("brainid.auth.remember-me-key")
        .or_else(|_| brainid_support::config::var("BRAINID_AUTH_REMEMBER_ME_KEY"))
        .or_else(|_| brainid_support::config::var("BRAINID_AUTH_REMEMBERMEKEY"))
        .unwrap_or_default();
    let configured = configured.trim();
    (!configured.is_empty()).then(|| configured.to_string())
}

fn geo_location_with_setting(
    ip: Option<&str>,
    setting: Option<&str>,
) -> Option<brainid_audit::entity::GeoLocation> {
    let ip = ip?;
    serde_json::from_value(brainid_communal::geo::geo_location_for_setting(ip, setting)).ok()
}

async fn remember_me_validity_seconds(state: &AppState) -> i64 {
    match load_snapshot_settings(&state.pool).await {
        Ok(settings) => {
            brainid_core::security::configurer::resolve_remember_me_valid_seconds(&settings)
                .unwrap_or(DEFAULT_REMEMBER_ME_VALIDITY_SECONDS)
        }
        Err(error) => {
            tracing::warn!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.setting.remember_me_validity_load_failed"));
            DEFAULT_REMEMBER_ME_VALIDITY_SECONDS
        }
    }
}

fn session_validity_seconds(settings: &SnapshotSettings) -> i64 {
    let fallback = default_security_setting_value(SECURITY_BASIC_SESSION_VALID_TIME)
        .and_then(|value| value.parse::<i64>().ok())
        .unwrap_or(brainid_bd_token::session::SESSION_TIMEOUT_SECONDS);
    match resolve_session_valid_time(settings) {
        Ok(seconds) => seconds,
        Err(error) => {
            tracing::warn!(
                %error,
                "{}",
                Messages::get0("log.auth.setting.session_validity_resolve_failed")
            );
            fallback
        }
    }
}

fn configure_session_validity(settings: &SnapshotSettings) -> i64 {
    let seconds = session_validity_seconds(settings);
    brainid_bd_token::session::configure_session_timeout(seconds);
    seconds
}

async fn login_geo_location(
    state: &AppState,
    client_ip: Option<&str>,
) -> Option<brainid_audit::entity::GeoLocation> {
    let geo_settings = load_all_settings_map(&state.pool).await.unwrap_or_default();
    geo_location_with_setting(
        client_ip,
        geo_settings
            .get(brainid_communal::geo::GEOIP_SETTING_NAME)
            .map(String::as_str),
    )
}

async fn enforce_session_maximum(state: &AppState, current_session_id: &str, login_id: &str) {
    let settings = match load_snapshot_settings(&state.pool).await {
        Ok(settings) => settings,
        Err(error) => {
            tracing::warn!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.setting.session_maximum_load_failed"));
            return;
        }
    };
    let maximum = match brainid_core::security::configurer::resolve_session_maximum(&settings) {
        Ok(maximum) => maximum,
        Err(error) => {
            tracing::warn!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.setting.session_maximum_resolve_failed"));
            return;
        }
    };
    if maximum <= 0 {
        return;
    }
    let store = RedisSessionStore::new(state.redis.clone());
    match store
        .enforce_session_limit(login_id, current_session_id, maximum)
        .await
    {
        Ok(expired) if !expired.is_empty() => {
            tracing::info!(
                expired = expired.len(),
                "{}",
                brainid_support::i18n::Messages::get0("log.auth.session_limit.expired")
            );
            for session_id in expired {
                notify_auth_session_destroyed(state, &session_id).await;
                brainid_auth::logout_notification::enqueue_logout_notifications_for_session(
                    &state.pool,
                    &session_id,
                )
                .await;
            }
        }
        Ok(_) => {}
        Err(error) => {
            tracing::warn!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.session_limit.enforce_failed"))
        }
    }
}

fn session_expired_response() -> Response {
    let mut response = filter_json_response(&ApiRestResult::<String>::err_message(
        Messages::get0("error.status.ex000203"),
        "EX000203",
    ));
    *response.status_mut() = StatusCode::UNAUTHORIZED;
    response
}

async fn expired_session_middleware(
    State(state): State<AppState>,
    request: Request,
    next: Next,
) -> Response {
    if !request.uri().path().starts_with(API_PATH) {
        return next.run(request).await;
    }
    let Some(session_id) = session_id_from_headers(request.headers()) else {
        return next.run(request).await;
    };
    let store = RedisSessionStore::new(state.redis.clone());
    match brainid_auth::ports::SessionAttributes::get(
        &store,
        &session_id,
        brainid_auth::session_limit::EXPIRED_SESSION_ATTRIBUTE,
    )
    .await
    {
        Ok(Some(value)) if brainid_auth::session_limit::is_expired_marker(&value) => {
            if let Err(exception) = store.delete_session(&session_id).await {
                return exception_response(&exception);
            }
            notify_auth_session_destroyed(&state, &session_id).await;
            brainid_auth::logout_notification::enqueue_logout_notifications_for_session(
                &state.pool,
                &session_id,
            )
            .await;
            session_expired_response()
        }
        Ok(_) => next.run(request).await,
        Err(exception) => exception_response(&exception),
    }
}

async fn append_remember_me_if_requested(
    state: &AppState,
    response: &mut Response,
    remember_me: bool,
    session_id: &str,
) {
    if !remember_me || session_id.trim().is_empty() {
        return;
    };
    let validity = remember_me_validity_seconds(state).await;
    if let Some(header) = issue_remember_me_cookie(
        session_id,
        validity,
        web::options().cookie_domain.as_deref(),
    ) {
        web::append_cookie(response.headers_mut(), header);
    }
}

fn append_clear_remember_me(response: &mut Response) {
    let header = clear_remember_me_cookie_header(web::options().cookie_domain.as_deref());
    web::append_cookie(response.headers_mut(), header);
}

async fn record_login_failure_for(state: &AppState, keyword: &str, context: LoginFailureContext) {
    PgLoginFailureRecorder::new(state.pool.clone(), state.redis.clone(), state.audit.clone())
        .record(keyword, context)
        .await;
}

struct PgLoginFailureRecorder {
    pool: PgPool,
    redis: redis::aio::ConnectionManager,
    audit: AuditRuntime,
}

impl PgLoginFailureRecorder {
    fn new(pool: PgPool, redis: redis::aio::ConnectionManager, audit: AuditRuntime) -> Self {
        Self { pool, redis, audit }
    }
}

#[async_trait]
impl LoginFailureRecorder for PgLoginFailureRecorder {
    async fn record(&self, keyword: &str, context: LoginFailureContext) {
        let user = match PgUserRepository::new(self.pool.clone())
            .find_for_login(keyword)
            .await
        {
            Ok(user) => user,
            Err(error) => {
                tracing::warn!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.login_failure.audit_user_load_failed"));
                None
            }
        };
        if let Some(user) = user.as_ref()
            && let Some(user_id) = user.base.id.as_deref()
            && let Some(username) = user
                .username
                .as_deref()
                .or_else(|| (!keyword.trim().is_empty()).then_some(keyword))
        {
            let geo_settings = load_all_settings_map(&self.pool).await.unwrap_or_default();
            let geo = geo_location_with_setting(
                context.client_ip.as_deref(),
                geo_settings
                    .get(brainid_communal::geo::GEOIP_SETTING_NAME)
                    .map(String::as_str),
            );
            brainid_auth::audit::publish_login_failure(
                self.audit.event_publish(),
                user_id,
                username,
                brainid_auth::login_failure::failure_message_key(user),
                context.session_id.as_deref(),
                context.user_agent.as_deref(),
                geo.as_ref(),
            );
        }
        let users: Arc<dyn LoginFailureUserStore> =
            Arc::new(PgUserRepository::new(self.pool.clone()));
        let counter: Arc<dyn brainid_auth::ports::AttemptCounter> =
            Arc::new(RedisAttemptCounter::new(self.redis.clone()));
        let settings = match load_snapshot_settings(&self.pool).await {
            Ok(settings) => settings,
            Err(error) => {
                tracing::warn!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.login_failure.settings_load_failed"));
                return;
            }
        };
        if let Err(error) = record_login_failure(
            &users,
            &counter,
            keyword,
            &settings,
            Local::now().naive_local(),
        )
        .await
        {
            tracing::warn!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.login_failure.record_failed"));
        }
    }
}

async fn current_status(State(state): State<AppState>, headers: HeaderMap) -> Response {
    let mut result = CurrentStatusResult {
        authenticated: false,
        status: None,
    };
    if let Some(session_id) = session_id_from_headers(&headers) {
        let store = RedisSessionStore::new(state.redis.clone());
        let authenticated = brainid_auth::ports::SessionAttributes::get(
            &store,
            &session_id,
            SESSION_AUTHENTICATION_ATTRIBUTE,
        )
        .await
        .ok()
        .flatten();
        if let Some(value) = authenticated
            && value.get("authenticated").and_then(Value::as_bool) == Some(true)
        {
            result.authenticated = true;
            if value.get("needChangePassword").and_then(Value::as_bool) == Some(true) {
                result.status = Some(SessionStatus::RequireResetPassword);
            }
            if value.get("status").and_then(Value::as_str) == Some("require_bind_idp") {
                result.status = Some(SessionStatus::RequireBindIdp);
            }
        } else if matches!(
            brainid_auth::ports::SessionAttributes::get(
                &store,
                &session_id,
                IDP_NOT_BIND_ATTRIBUTE,
            )
            .await,
            Ok(Some(_))
        ) {
            result.status = Some(SessionStatus::RequireBindIdp);
        }
    }
    let mut clear_remember_me = false;
    if !result.authenticated {
        match resolve_remember_me(&state, &headers).await {
            RememberMeOutcome::Valid { user, .. } => {
                result.authenticated = true;
                if user.need_change_password.unwrap_or(false) {
                    result.status = Some(SessionStatus::RequireResetPassword);
                }
            }
            RememberMeOutcome::Invalid => {
                clear_remember_me = true;
            }
            RememberMeOutcome::Absent => {}
        }
    }
    let mut response = web::json_response(&ApiRestResult::ok(result));
    if clear_remember_me {
        append_clear_remember_me(&mut response);
    }
    response
}

enum RememberMeOutcome {
    Absent,
    Valid {
        user: Box<brainid_communal::entity::account::UserEntity>,
        username: String,
        session_id: Option<String>,
    },
    Invalid,
}

#[async_trait]
trait RememberMeUserLookup: Send + Sync {
    async fn find_for_login(
        &self,
        keyword: &str,
    ) -> Result<Option<brainid_communal::entity::account::UserEntity>, BrainIdException>;
}

#[async_trait]
impl RememberMeUserLookup for PgUserRepository {
    async fn find_for_login(
        &self,
        keyword: &str,
    ) -> Result<Option<brainid_communal::entity::account::UserEntity>, BrainIdException> {
        PgUserRepository::find_for_login(self, keyword).await
    }
}

fn has_remember_me_cookie(headers: &HeaderMap) -> bool {
    headers
        .get(header::COOKIE)
        .and_then(|value| value.to_str().ok())
        .is_some_and(|cookie| web::cookie_value(cookie, REMEMBER_ME_COOKIE_NAME).is_some())
}

async fn resolve_remember_me(state: &AppState, headers: &HeaderMap) -> RememberMeOutcome {
    let store = RedisSessionStore::new(state.redis.clone());
    let users = PgUserRepository::new(state.pool.clone());
    if let Some(outcome) = resolve_remember_me_token(&store, &users, headers).await {
        return outcome;
    }
    let Some(key) = state
        .remember_me_key
        .as_deref()
        .filter(|key| !key.trim().is_empty())
    else {
        return if has_remember_me_cookie(headers) {
            RememberMeOutcome::Invalid
        } else {
            RememberMeOutcome::Absent
        };
    };
    resolve_remember_me_with(&users, key, headers, Utc::now().timestamp_millis()).await
}

async fn resolve_remember_me_token(
    store: &RedisSessionStore,
    users: &dyn RememberMeUserLookup,
    headers: &HeaderMap,
) -> Option<RememberMeOutcome> {
    let cookie_header = headers
        .get(header::COOKIE)
        .and_then(|value| value.to_str().ok())?;
    let raw = web::cookie_value(cookie_header, REMEMBER_ME_COOKIE_NAME)?;
    let session_id = raw.trim();
    if session_id.is_empty() || !store.is_logged_in(session_id).await {
        return None;
    }
    let Ok(Some(authentication)) = brainid_auth::ports::SessionAttributes::get(
        store,
        session_id,
        SESSION_AUTHENTICATION_ATTRIBUTE,
    )
    .await
    else {
        return None;
    };
    if authentication.get("authenticated").and_then(Value::as_bool) != Some(true)
        || authentication.get("rememberMe").and_then(Value::as_bool) != Some(true)
    {
        return Some(RememberMeOutcome::Invalid);
    }
    let Some(user_id) = authentication.get("userId").and_then(Value::as_str) else {
        return Some(RememberMeOutcome::Invalid);
    };
    let Some(username) = authentication.get("username").and_then(Value::as_str) else {
        return Some(RememberMeOutcome::Invalid);
    };
    match users.find_for_login(username).await {
        Ok(Some(user)) => {
            if user.base.id.as_deref() != Some(user_id) || user.is_disabled() || user.is_locked() {
                return Some(RememberMeOutcome::Invalid);
            }
            Some(RememberMeOutcome::Valid {
                user: Box::new(user),
                username: username.to_string(),
                session_id: Some(session_id.to_string()),
            })
        }
        Ok(None) => Some(RememberMeOutcome::Invalid),
        Err(error) => {
            tracing::warn!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.remember_me.user_lookup_failed"));
            Some(RememberMeOutcome::Invalid)
        }
    }
}

async fn resolve_remember_me_with(
    users: &dyn RememberMeUserLookup,
    remember_me_key: &str,
    headers: &HeaderMap,
    now_millis: i64,
) -> RememberMeOutcome {
    let Some(cookie_header) = headers
        .get(header::COOKIE)
        .and_then(|value| value.to_str().ok())
    else {
        return RememberMeOutcome::Absent;
    };
    let Some(raw) = web::cookie_value(cookie_header, REMEMBER_ME_COOKIE_NAME) else {
        return RememberMeOutcome::Absent;
    };
    let Some(username) = unverified_username_from_cookie(&raw) else {
        return RememberMeOutcome::Invalid;
    };
    match users.find_for_login(&username).await {
        Ok(Some(user)) => {
            let valid = user.password.as_deref().is_some_and(|password| {
                verify_cookie_value(&raw, password, remember_me_key, now_millis).is_ok()
            }) && !user.is_disabled()
                && !user.is_locked();
            if valid {
                RememberMeOutcome::Valid {
                    user: Box::new(user),
                    username,
                    session_id: None,
                }
            } else {
                RememberMeOutcome::Invalid
            }
        }
        Ok(None) => RememberMeOutcome::Invalid,
        Err(error) => {
            tracing::warn!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.remember_me.user_lookup_failed"));
            RememberMeOutcome::Invalid
        }
    }
}

async fn session_logout(
    State(state): State<AppState>,
    headers: HeaderMap,
    client_ip: Option<Extension<LoginClientIp>>,
) -> Response {
    let store = RedisSessionStore::new(state.redis.clone());
    let session_id = session_id_from_headers(&headers);
    let identity = match session_id.as_deref() {
        Some(session_id) => brainid_auth::ports::SessionAttributes::get(
            &store,
            session_id,
            SESSION_AUTHENTICATION_ATTRIBUTE,
        )
        .await
        .ok()
        .flatten()
        .as_ref()
        .and_then(brainid_auth::audit::session_auth_identity),
        None => None,
    };
    let authenticated = identity.is_some();
    if let Some(session_id) = session_id.as_deref()
        && let Err(exception) = store.delete_session(session_id).await
    {
        return exception_response(&exception);
    }
    if let Some(session_id) = session_id.as_deref() {
        notify_auth_session_destroyed(&state, session_id).await;
        brainid_auth::logout_notification::enqueue_logout_notifications_for_session(
            &state.pool,
            session_id,
        )
        .await;
    }
    if let Some(identity) = identity.as_ref() {
        let revocation = PgSessionRevocation::new(
            state.redis.clone(),
            state.oidc.back_channel_logout.clone(),
            state
                .rabbitmq
                .as_ref()
                .map(|factory| factory.session_revoked_notifier()),
            state.pool.clone(),
        );
        if let Err(exception) = revocation
            .revoke_and_expire_sessions(&identity.username, None)
            .await
        {
            return exception_response(&exception);
        }
    }
    if let (Some(identity), Some(session_id)) = (identity.as_ref(), session_id.as_deref()) {
        let client_ip = client_ip.map(|Extension(LoginClientIp(ip))| ip);
        let geo = login_geo_location(&state, client_ip.as_deref()).await;
        brainid_auth::audit::publish_logout_success(
            state.audit.event_publish(),
            &identity.user_id,
            &identity.username,
            identity.user_type.clone(),
            identity.provider_type.as_deref(),
            session_id,
            brainid_auth::audit::user_agent_header(&headers).as_deref(),
            geo.as_ref(),
        );
    }
    let mut response = if is_html_request(&headers) {
        redirect_response(format!(
            "{}/login",
            resolve_auth_public_base_url(&state.server)
        ))
    } else {
        filter_json_response(&ApiRestResult::<()>::ok_empty())
    };
    append_clear_remember_me(&mut response);
    web::append_cookie(response.headers_mut(), csrf_clear_cookie_header());
    apply_logout_session_cookie(&mut response, session_id.as_deref(), authenticated);
    response
}

fn has_oidc_logout_parameter(uri: &Uri, body: &[u8]) -> bool {
    let contains_hint = |raw: &str| {
        raw.split('&')
            .any(|pair| pair.split('=').next() == Some("id_token_hint"))
    };
    uri.query().is_some_and(contains_hint) || std::str::from_utf8(body).is_ok_and(contains_hint)
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum LogoutRequestKind {
    ProtocolOidc,
    Confirmation,
    SessionLogout,
}

fn logout_request_kind(method: &Method, has_id_token_hint: bool) -> LogoutRequestKind {
    if has_id_token_hint {
        LogoutRequestKind::ProtocolOidc
    } else if matches!(*method, Method::GET | Method::HEAD) {
        LogoutRequestKind::Confirmation
    } else {
        LogoutRequestKind::SessionLogout
    }
}

fn logout_confirmation_page(uri: &Uri, headers: &HeaderMap) -> Response {
    brainid_protocol_hosting::protocol_support::logout_confirmation_response(
        "/connect/logout",
        uri.query(),
        headers,
    )
}

async fn unified_logout(
    State(state): State<AppState>,
    method: Method,
    uri: Uri,
    headers: HeaderMap,
    client_ip: Option<Extension<LoginClientIp>>,
    body: Bytes,
) -> Response {
    match logout_request_kind(&method, has_oidc_logout_parameter(&uri, &body)) {
        LogoutRequestKind::ProtocolOidc => {
            oidc_http::logout(State(state.oidc.clone()), method, uri, headers, body).await
        }
        LogoutRequestKind::Confirmation => logout_confirmation_page(&uri, &headers),
        LogoutRequestKind::SessionLogout => session_logout(State(state), headers, client_ip).await,
    }
}

async fn notify_auth_session_destroyed(state: &AppState, session_id: &str) {
    let Some(factory) = state.rabbitmq.as_ref() else {
        return;
    };
    if let Some(sender) = state.oidc.back_channel_logout.clone() {
        SessionLogoutListener::new(sender, factory.message_publisher())
            .on_session_destroyed(session_id, Utc::now())
            .await;
    } else {
        let notifier = factory.session_revoked_notifier();
        brainid_core::security::session_termination::notify_session_revoked(
            Some(notifier.as_ref()),
            session_id,
        );
    }
}

fn apply_logout_session_cookie(
    response: &mut Response,
    session_id: Option<&str>,
    authenticated: bool,
) {
    match session_id {
        Some(_) if authenticated => {
            response
                .extensions_mut()
                .insert(SessionCookie(uuid::Uuid::new_v4().to_string()));
        }
        Some(_) => {
            response
                .extensions_mut()
                .insert(SessionCookie(String::new()));
        }
        None => {}
    }
}

async fn system_config(State(state): State<AppState>) -> Response {
    brainid_core::system_config::public_config_response(&state.pool).await
}

async fn system_icon(State(state): State<AppState>) -> Response {
    brainid_core::system_config::public_icon_response(&state.pool).await
}

async fn login_config(State(state): State<AppState>) -> Response {
    let rows = sqlx::query_as::<_, (String, String, String, String)>(
        "SELECT code_, name_, type_, category_ FROM brainid_identity_provider WHERE is_enabled = TRUE AND is_displayed = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY create_time, id_",
    )
    .fetch_all(&state.pool)
    .await;
    match rows {
        Ok(rows) => {
            let entities: Vec<IdentityProviderEntity> = rows
                .into_iter()
                .map(
                    |(code, name, provider_type, category)| IdentityProviderEntity {
                        code: Some(code),
                        name: Some(name),
                        r#type: Some(provider_type),
                        category: Some(category),
                        ..IdentityProviderEntity::default()
                    },
                )
                .collect();
            web::json_response(&ApiRestResult::ok(to_login_config(&entities)))
        }
        Err(error) => {
            tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.login_config.query_failed"));
            web::json_response(&ApiRestResult::<()>::err())
        }
    }
}

fn generate_aes_key() -> String {
    let mut bytes = [0u8; 32];
    rand::rng().fill_bytes(&mut bytes);
    base64::engine::general_purpose::STANDARD.encode(bytes)
}

async fn clear_login_secret_attributes(store: &RedisSessionStore, session_id: &str) {
    for attribute in [LOGIN_SECRET_ATTRIBUTE, LOGIN_SECRET_ALIAS_ATTRIBUTE] {
        let _ = brainid_auth::ports::SessionAttributes::remove(store, session_id, attribute).await;
    }
}

async fn store_session_value(
    redis: &mut redis::aio::ConnectionManager,
    session_id: &str,
    name: &str,
    value: &str,
) -> Result<(), BrainIdException> {
    let store = RedisSessionStore::new(redis.clone());
    let mapped = match name {
        "login" => "BRAINID_LOGIN_SECRET",
        "encrypt" => "BRAINID_ENCRYPT_SECRET",
        other => other,
    };
    for attribute in [name, mapped] {
        brainid_auth::ports::SessionAttributes::set(
            &store,
            session_id,
            attribute,
            Value::String(value.to_string()),
        )
        .await?;
    }
    Ok(())
}

async fn public_secret(
    State(mut state): State<AppState>,
    headers: HeaderMap,
    Query(query): Query<PublicSecretQuery>,
) -> Response {
    let Some(secret_type) = query.secret_type else {
        return exception_response(&BrainIdException::with_status(
            brainid_support::i18n::Messages::get0("validation.core.secret.type_required"),
            400,
        ));
    };
    if secret_type != "login" && secret_type != "encrypt" {
        return exception_response(&BrainIdException::with_status(
            brainid_support::i18n::Messages::get0("validation.core.secret.type_required"),
            400,
        ));
    }
    let key = generate_aes_key();
    let (session_id, created) = resolve_or_create_session(&headers);
    if let Err(error) = store_session_value(&mut state.redis, &session_id, &secret_type, &key).await
    {
        tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.public_secret.session_store_failed"));
        return web::json_response(&ApiRestResult::<()>::err());
    }
    let body = ApiRestResult::ok(serde_json::json!({ "secret": key }));
    let mut response = web::json_response(&body);
    if created {
        response.extensions_mut().insert(SessionCookie(session_id));
    }
    response
}

fn resolve_auth_public_base_url(server: &ServerProperties) -> String {
    let configured = brainid_support::config::var("brainid.server.auth-public-base-url")
        .or_else(|_| brainid_support::config::var("BRAINID_SERVER_AUTHPUBLICBASEURL"))
        .unwrap_or_else(|_| server.auth_public_base_url.clone());
    let configured = if configured.trim().is_empty() {
        "http://localhost:1990".to_string()
    } else {
        configured
    };
    configured.trim_end_matches('/').to_string()
}

async fn jwks(State(mut state): State<AppState>) -> Response {
    let stored: Result<Option<String>, _> = redis::cmd("GET")
        .arg("brainid:brainid:oidc:internal:jwk")
        .query_async(&mut state.redis)
        .await;
    let value = match stored {
        Ok(Some(value)) => value,
        Ok(None) => {
            return (StatusCode::INTERNAL_SERVER_ERROR, "oidc jwk missing").into_response();
        }
        Err(error) => {
            tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.jwks.redis_read_failed"));
            return (StatusCode::INTERNAL_SERVER_ERROR, "jwks unavailable").into_response();
        }
    };
    let jwk: serde_json::Value = match serde_json::from_str(&value) {
        Ok(jwk) => jwk,
        Err(error) => {
            tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.jwks.parse_failed"));
            return (StatusCode::INTERNAL_SERVER_ERROR, "invalid jwk").into_response();
        }
    };
    let public = serde_json::json!({
        "kty": jwk.get("kty"),
        "e": jwk.get("e"),
        "kid": jwk.get("kid"),
        "n": jwk.get("n"),
    });
    let document = serde_json::json!({ "keys": [public] });
    let mut response = web::json_response(&document);
    response.headers_mut().insert(
        axum::http::header::CONTENT_TYPE,
        axum::http::HeaderValue::from_static("application/json;charset=ISO-8859-1"),
    );
    response
}

async fn login_continue(State(state): State<AppState>, headers: HeaderMap) -> Response {
    let session_id = session_id_from_headers(&headers);
    let mut saved: Option<SavedRedirect> = None;
    if let Some(session_id) = session_id.as_deref() {
        let store = RedisSessionStore::new(state.redis.clone());
        for attribute in [BRAINID_SAVED_REQUEST_ATTRIBUTE, SAVED_REDIRECT_ATTRIBUTE] {
            if let Ok(Some(value)) =
                brainid_auth::ports::SessionAttributes::get(&store, session_id, attribute).await
                && let Ok(parsed) = serde_json::from_value::<SavedRedirect>(value)
            {
                saved = Some(parsed);
                let _ =
                    brainid_auth::ports::SessionAttributes::remove(&store, session_id, attribute)
                        .await;
                break;
            }
        }
    }
    let csrf_token = brainid_protocol_hosting::csrf_policy::csrf_token_from_headers(&headers)
        .unwrap_or_default();
    continue_login_response(
        saved.as_ref(),
        &csrf_token,
        &state.server.uc_public_base_url,
    )
}

fn continue_login_response(
    saved: Option<&SavedRedirect>,
    csrf_token: &str,
    uc_public_base_url: &str,
) -> Response {
    if saved.is_some_and(|value| value.method.eq_ignore_ascii_case("POST")) {
        return match brainid_protocol_hosting::authentication::resume_after_login(saved, csrf_token)
        {
            brainid_protocol_hosting::authentication::LoginResume::Html(html) => {
                brainid_auth::login_flow::html_response(html)
            }
            brainid_protocol_hosting::authentication::LoginResume::Redirect(url) => {
                redirect_response(url)
            }
        };
    }
    match continue_redirect(saved, uc_public_base_url) {
        Ok(url) => redirect_response(url),
        Err(exception) => exception_response(&exception),
    }
}

fn build_mfa_service(state: &AppState) -> MfaChallengeService {
    let users = Arc::new(PgUserRepository::new(state.pool.clone()));
    MfaChallengeService::new(
        Arc::new(PgMfaConfiguration::new(state.pool.clone())),
        state.otp.clone(),
        users,
        Arc::new(PgMfaCredentialRepository::new(state.pool.clone())),
        Arc::new(RedisSessionStore::new(state.redis.clone())),
        Arc::new(RedisAttemptCounter::new(state.redis.clone())),
        Arc::new(PgAesCipher::new(state.pool.clone())),
        CACHE_PREFIX,
    )
}

fn parse_mfa_method(value: Option<&str>) -> Result<MfaMethod, BrainIdException> {
    value
        .and_then(|value| MfaMethod::from_code(&value.trim().to_ascii_uppercase()))
        .ok_or_else(|| bad_request("error.auth.mfa.method_not_allowed"))
}

#[allow(clippy::too_many_arguments)]
async fn set_session_authentication(
    state: &AppState,
    session_id: &str,
    user_id: &str,
    username: &str,
    user_type: &UserType,
    need_change_password: bool,
    provider_type: Option<&str>,
    remember_me: bool,
    authorities: &[String],
) -> Result<(), BrainIdException> {
    let value = json!({
        "authenticated": true,
        "userId": user_id,
        "username": username,
        "userType": user_type,
        "needChangePassword": need_change_password,
        "providerType": provider_type,
        "rememberMe": remember_me,
        "authorities": authorities,
        "authenticationTime": Utc::now().to_rfc3339(),
        "lastAccessTime": Utc::now().to_rfc3339(),
        "applications": [],
    });
    let store = RedisSessionStore::new(state.redis.clone());
    brainid_auth::ports::SessionAttributes::set(
        &store,
        session_id,
        SESSION_AUTHENTICATION_ATTRIBUTE,
        value,
    )
    .await
    .map(|_| ())?;
    let device_id = brainid_core::security::session_termination::hash_session_id(session_id);
    store
        .establish_login_with_device(
            session_id,
            user_id,
            Some(json!({
                "service": "auth",
                "providerType": provider_type,
                "rememberMe": remember_me,
                "username": username,
                "deviceId": device_id,
            })),
            Some(&device_id),
        )
        .await?;
    let timeout_seconds = if remember_me {
        remember_me_validity_seconds(state).await
    } else {
        session_validity_seconds(&state.settings)
    };
    store
        .renew_session_timeout(session_id, timeout_seconds)
        .await?;
    Ok(())
}

async fn store_session_authentication(
    state: &AppState,
    session_id: &str,
    completion: &MfaCompletion,
) -> Result<(), BrainIdException> {
    let users = PgUserRepository::new(state.pool.clone());
    let user = users.find_by_id(&completion.authentication.user_id).await?;
    let need_change_password = user
        .as_ref()
        .and_then(|user| user.need_change_password)
        .unwrap_or(false);
    let user_type = user
        .as_ref()
        .and_then(|user| user.user_type.clone())
        .unwrap_or_else(UserType::user);
    let provider_type = completion.authentication.primary_factor_type.as_deref();
    let authorities = brainid_auth::login_flow::factor_authorities_for_provider(provider_type);
    set_session_authentication(
        state,
        session_id,
        &completion.authentication.user_id,
        &completion.authentication.username,
        &user_type,
        need_change_password,
        provider_type,
        completion.remember_me,
        &authorities,
    )
    .await
}

fn login_failure_response() -> Response {
    let mut response = filter_json_response(&ApiRestResult::<()>::err_message(
        Messages::get0("error.status.ex000101"),
        "EX000101",
    ));
    *response.status_mut() = StatusCode::BAD_REQUEST;
    response
}

fn login_error_response(error: &BrainIdException) -> Response {
    let mut response = filter_json_response(&ApiRestResult::<()>::err_message(
        error.description(),
        error.error_code(),
    ));
    *response.status_mut() =
        StatusCode::from_u16(error.http_status()).unwrap_or(StatusCode::BAD_REQUEST);
    response
}

fn ex_900005_response() -> Response {
    let mut response = filter_json_response(&ApiRestResult::<()>::err_message(
        Messages::get0("error.status.ex900005"),
        "EX900005",
    ));
    *response.status_mut() = StatusCode::BAD_REQUEST;
    response
}

fn append_last_login_identity_cookie(response: &mut Response, identity: &str) {
    let masked = brainid_core::security::cookie::mask_login_identity(identity);
    if masked.is_empty() {
        return;
    }
    let value = brainid_core::security::cookie::encode_cookie_value(&masked);
    let header = brainid_core::security::cookie::set_cookie_header(
        LAST_LOGIN_IDENTITY_COOKIE_NAME,
        &value,
        web::options().cookie_domain.as_deref(),
        Duration::from_secs(180 * 24 * 3600),
        false,
        "Lax",
    );
    web::append_cookie(response.headers_mut(), header);
}

async fn take_saved_redirect_url(state: &AppState, session_id: &str) -> Option<String> {
    let store = RedisSessionStore::new(state.redis.clone());
    for attribute in [BRAINID_SAVED_REQUEST_ATTRIBUTE, SAVED_REDIRECT_ATTRIBUTE] {
        if let Ok(Some(value)) =
            brainid_auth::ports::SessionAttributes::get(&store, session_id, attribute).await
            && let Ok(parsed) = serde_json::from_value::<SavedRedirect>(value)
        {
            let _ =
                brainid_auth::ports::SessionAttributes::remove(&store, session_id, attribute).await;
            if let Some(url) = brainid_auth::auth_flow::saved_redirect_url(&parsed) {
                return Some(url);
            }
        }
    }
    None
}

async fn finalize_login(state: &AppState, request: LoginCompletionRequest) -> Response {
    let geo = login_geo_location(state, request.client_ip.as_deref()).await;
    let store = RedisSessionStore::new(state.redis.clone());
    let session_id = match store.rotate_session_id(&request.session_id).await {
        Ok(session_id) => session_id,
        Err(exception) => return exception_response(&exception),
    };
    brainid_auth::logout_notification::migrate_session_applications_for_session_rotation(
        &state.pool,
        &request.session_id,
        &session_id,
    )
    .await;
    if let Err(exception) = set_session_authentication(
        state,
        &session_id,
        &request.details.id,
        &request.details.username,
        &request.details.user_type,
        request.details.need_change_password,
        Some(&request.provider_type),
        request.remember_me,
        &brainid_auth::login_flow::factor_authorities_for_provider(Some(&request.provider_type)),
    )
    .await
    {
        return exception_response(&exception);
    }
    let users = PgUserRepository::new(state.pool.clone());
    if let Err(exception) = users
        .update_auth_succeed_info(
            &request.details.id,
            request.client_ip.as_deref(),
            Some(Local::now().naive_local()),
        )
        .await
    {
        tracing::warn!(%exception, "{}", brainid_support::i18n::Messages::get0("log.auth.login.success_info_update_failed"));
    }
    enforce_session_maximum(state, &session_id, &request.details.id).await;
    brainid_auth::audit::publish_login_success(
        state.audit.event_publish(),
        &request.details.id,
        &request.details.username,
        request.details.user_type.clone(),
        Some(&request.provider_type),
        &session_id,
        request.user_agent.as_deref(),
        geo.as_ref(),
    );
    for attribute in [IDP_NOT_BIND_ATTRIBUTE, "bind_after_auth"] {
        let _ =
            brainid_auth::ports::SessionAttributes::remove(&store, &session_id, attribute).await;
    }
    clear_login_secret_attributes(&store, &session_id).await;
    let _ = brainid_auth::ports::SessionAttributes::remove(
        &store,
        &session_id,
        BIND_REDIRECT_ATTRIBUTE,
    )
    .await;
    let mut response = if request.is_html {
        if request.bind_redirect {
            bind_redirect_response(&bind_redirect_ok_html())
        } else if let Some(url) = take_saved_redirect_url(state, &session_id).await {
            redirect_response(url)
        } else {
            redirect_response("/")
        }
    } else {
        filter_json_response(&ApiRestResult::<()>::ok_empty())
    };
    append_csrf_rotation(&mut response);
    append_last_login_identity_cookie(&mut response, &request.details.username);
    append_remember_me_if_requested(state, &mut response, request.remember_me, &session_id).await;
    response.extensions_mut().insert(SessionCookie(session_id));
    response
}

async fn evaluate_authentication_policy(
    state: &AppState,
    user_id: &str,
    client_ip: Option<&str>,
) -> Result<
    (
        brainid_auth::policy::AuthenticationPolicyDecision,
        Option<brainid_audit::entity::GeoLocation>,
    ),
    BrainIdException,
> {
    let snapshot = brainid_auth::infra::load_policy_snapshot(&state.pool, user_id).await?;
    let geo = login_geo_location(state, client_ip).await;
    let evaluator = AuthenticationPolicyEvaluator::new(&snapshot);
    let decision = evaluator.evaluate(user_id, geo.as_ref(), Utc::now())?;
    Ok((decision, geo))
}

async fn clear_login_policy_attributes(state: &AppState, session_id: &str) {
    let store = RedisSessionStore::new(state.redis.clone());
    for attribute in [SESSION_AUTHENTICATION_ATTRIBUTE, BIND_REDIRECT_ATTRIBUTE] {
        let _ = brainid_auth::ports::SessionAttributes::remove(&store, session_id, attribute).await;
    }
    clear_login_secret_attributes(&store, session_id).await;
}

#[allow(clippy::too_many_arguments)]
async fn reject_login_by_policy(
    state: &AppState,
    session_id: &str,
    user_id: &str,
    username: &str,
    user_type: UserType,
    provider_type: Option<&str>,
    user_agent: Option<&str>,
    geo: Option<&brainid_audit::entity::GeoLocation>,
    popup: bool,
) -> Response {
    tracing::info!(
        "{}",
        Messages::get(
            "log.auth.mfa.policy_denied",
            std::slice::from_ref(&username.to_string())
        )
    );
    clear_login_policy_attributes(state, session_id).await;
    brainid_auth::audit::publish_login_denied(
        state.audit.event_publish(),
        user_id,
        username,
        user_type,
        provider_type,
        session_id,
        user_agent,
        geo,
    );
    let denied = ApiRestResult::<()>::err_message(
        Messages::get0("error.auth.mfa.policy_denied"),
        "login_denied",
    );
    let mut response = if popup {
        let json = serde_json::to_string(&denied).unwrap_or_default();
        bind_redirect_response(&json)
    } else {
        let mut response = filter_json_response(&denied);
        *response.status_mut() = StatusCode::FORBIDDEN;
        response
    };
    append_clear_remember_me(&mut response);
    response
}

async fn complete_login(state: &AppState, request: LoginCompletionRequest) -> Response {
    if request.bind_after_auth {
        return finalize_login(state, request).await;
    }
    let (decision, geo) = match evaluate_authentication_policy(
        state,
        &request.details.id,
        request.client_ip.as_deref(),
    )
    .await
    {
        Ok(result) => result,
        Err(exception) => {
            clear_login_policy_attributes(state, &request.session_id).await;
            return exception_response(&exception);
        }
    };
    if !decision.allowed() {
        return reject_login_by_policy(
            state,
            &request.session_id,
            &request.details.id,
            &request.details.username,
            request.details.user_type.clone(),
            Some(&request.provider_type),
            request.user_agent.as_deref(),
            geo.as_ref(),
            request.is_html && request.bind_redirect,
        )
        .await;
    }
    if decision.mfa_required() {
        let store = RedisSessionStore::new(state.redis.clone());
        let _ = brainid_auth::ports::SessionAttributes::remove(
            &store,
            &request.session_id,
            SESSION_AUTHENTICATION_ATTRIBUTE,
        )
        .await;
        clear_login_secret_attributes(&store, &request.session_id).await;
        let authentication = MfaAuthenticationSnapshot::new(
            request.details.id.clone(),
            request.details.username.clone(),
            Some(request.provider_type.as_str()),
        );
        return match build_mfa_service(state)
            .start_challenge_with_allowed_methods(
                &request.session_id,
                &authentication,
                request.remember_me,
                decision.mfa_methods(),
                Utc::now(),
            )
            .await
        {
            Ok(_) => {
                let mut response = if request.is_html {
                    redirect_response("/login")
                } else {
                    filter_json_response(&ApiRestResult::<()>::err_message(
                        REQUIRE_MFA,
                        REQUIRE_MFA,
                    ))
                };
                append_clear_remember_me(&mut response);
                response
            }
            Err(exception) => exception_response(&exception),
        };
    }
    finalize_login(state, request).await
}

struct AuthLoginCompleter {
    state: AppState,
}

#[async_trait]
impl LoginCompleter for AuthLoginCompleter {
    async fn complete(&self, request: LoginCompletionRequest) -> Response {
        complete_login(&self.state, request).await
    }
}

async fn password_login(
    State(state): State<AppState>,
    headers: HeaderMap,
    client_ip: Option<Extension<LoginClientIp>>,
    body: Bytes,
) -> Response {
    let Ok(form) = serde_urlencoded::from_bytes::<PasswordLoginForm>(&body) else {
        return login_failure_response();
    };
    let user_agent = brainid_auth::audit::user_agent_header(&headers);
    let client_ip_value = client_ip
        .as_ref()
        .map(|Extension(LoginClientIp(ip))| ip.clone());
    let failure_context = |session_id: Option<String>| LoginFailureContext {
        session_id,
        client_ip: client_ip_value.clone(),
        user_agent: user_agent.clone(),
    };
    let username_hint = form.username.as_deref().unwrap_or("").trim().to_string();
    let Some(submitted_password) = form.password.filter(|value| !value.is_empty()) else {
        record_login_failure_for(
            &state,
            &username_hint,
            failure_context(session_id_from_headers(&headers)),
        )
        .await;
        let mut response = login_failure_response();
        append_clear_remember_me(&mut response);
        return response;
    };
    let Some(session_id) = session_id_from_headers(&headers) else {
        return ex_900005_response();
    };
    let store = RedisSessionStore::new(state.redis.clone());
    let secret = match brainid_auth::ports::SessionAttributes::get(
        &store,
        &session_id,
        LOGIN_SECRET_ATTRIBUTE,
    )
    .await
    {
        Ok(Some(Value::String(secret))) => secret,
        _ => return ex_900005_response(),
    };
    let Some(password) = decrypt_submitted_password(&submitted_password, &secret) else {
        clear_login_secret_attributes(&store, &session_id).await;
        return ex_900005_response();
    };
    let Some(username) = form
        .username
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
    else {
        clear_login_secret_attributes(&store, &session_id).await;
        record_login_failure_for(
            &state,
            &username_hint,
            failure_context(Some(session_id.clone())),
        )
        .await;
        let mut response = login_failure_response();
        append_clear_remember_me(&mut response);
        return response;
    };
    let service = PasswordLoginService::new(
        Arc::new(PgUserRepository::new(state.pool.clone())),
        Arc::new(Argon2PasswordEncoder),
    );
    let details = match service.authenticate(username, &password).await {
        Ok(details) => details,
        Err(error) => {
            clear_login_secret_attributes(&store, &session_id).await;
            record_login_failure_for(&state, username, failure_context(Some(session_id.clone())))
                .await;
            let mut response = login_error_response(&error);
            append_clear_remember_me(&mut response);
            return response;
        }
    };
    let remember_me = remember_me_requested(form.remember_me.as_deref());
    let _ = &store;
    complete_login(
        &state,
        LoginCompletionRequest {
            session_id,
            details,
            provider_type: "username_password".to_string(),
            remember_me,
            is_html: is_html_request(&headers),
            bind_redirect: false,
            bind_after_auth: false,
            client_ip: client_ip_value,
            user_agent,
        },
    )
    .await
}

async fn mfa_get_challenge(State(state): State<AppState>, headers: HeaderMap) -> Response {
    let Some(session_id) = session_id_from_headers(&headers) else {
        return web::json_response(&ApiRestResult::<MfaChallengeResult>::ok_empty());
    };
    match build_mfa_service(&state)
        .get_challenge(&session_id, Utc::now())
        .await
    {
        Ok(Some(result)) => web::json_response(&ApiRestResult::ok(result)),
        Ok(None) => web::json_response(&ApiRestResult::<MfaChallengeResult>::ok_empty()),
        Err(exception) => exception_response(&exception),
    }
}

async fn mfa_send_code(
    State(state): State<AppState>,
    headers: HeaderMap,
    RawQuery(query): RawQuery,
    body: Bytes,
) -> Response {
    let Some(session_id) = session_id_from_headers(&headers) else {
        return exception_response(&unauthorized("error.auth.mfa.challenge_expired"));
    };
    let params = brainid_auth::login_flow::form_parameter_map(query.as_deref(), &body);
    let method = match parse_mfa_method(params.get("method").map(String::as_str)) {
        Ok(method) => method,
        Err(exception) => return exception_response(&exception),
    };
    match build_mfa_service(&state)
        .send_code(&session_id, method, Utc::now())
        .await
    {
        Ok(()) => web::json_response(&ApiRestResult::ok(true)),
        Err(exception) => exception_response(&exception),
    }
}

async fn mfa_setup_totp(State(state): State<AppState>, headers: HeaderMap) -> Response {
    let Some(session_id) = session_id_from_headers(&headers) else {
        return exception_response(&unauthorized("error.auth.mfa.challenge_expired"));
    };
    match build_mfa_service(&state)
        .setup_totp(&session_id, Utc::now())
        .await
    {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(exception) => exception_response(&exception),
    }
}

async fn mfa_verify(
    State(state): State<AppState>,
    headers: HeaderMap,
    client_ip: Option<Extension<LoginClientIp>>,
    RawQuery(query): RawQuery,
    body: Bytes,
) -> Response {
    let Some(session_id) = session_id_from_headers(&headers) else {
        return exception_response(&unauthorized("error.auth.mfa.challenge_expired"));
    };
    let params = brainid_auth::login_flow::form_parameter_map(query.as_deref(), &body);
    let method = match parse_mfa_method(params.get("method").map(String::as_str)) {
        Ok(method) => method,
        Err(exception) => return exception_response(&exception),
    };
    match build_mfa_service(&state)
        .verify(
            &session_id,
            method,
            params.get("code").map(String::as_str),
            Utc::now(),
        )
        .await
    {
        Ok(completion) => {
            let client_ip = client_ip.map(|Extension(LoginClientIp(ip))| ip);
            let user_agent = brainid_auth::audit::user_agent_header(&headers);
            let users = PgUserRepository::new(state.pool.clone());
            let user = match users.find_by_id(&completion.authentication.user_id).await {
                Ok(user) => user,
                Err(exception) => return exception_response(&exception),
            };
            let user_type = user
                .as_ref()
                .and_then(|user| user.user_type.clone())
                .unwrap_or_else(UserType::user);
            let (decision, geo) = match evaluate_authentication_policy(
                &state,
                &completion.authentication.user_id,
                client_ip.as_deref(),
            )
            .await
            {
                Ok(result) => result,
                Err(exception) => {
                    clear_login_policy_attributes(&state, &session_id).await;
                    return exception_response(&exception);
                }
            };
            // A completed factor only satisfies a remaining MFA requirement when the current policy accepts it.
            let mfa_factor_accepted = !decision.mfa_required()
                || decision.mfa_methods().is_empty()
                || decision.mfa_methods().contains(&method);
            if !decision.allowed() || !mfa_factor_accepted {
                return reject_login_by_policy(
                    &state,
                    &session_id,
                    &completion.authentication.user_id,
                    &completion.authentication.username,
                    user_type,
                    completion.authentication.primary_factor_type.as_deref(),
                    user_agent.as_deref(),
                    geo.as_ref(),
                    false,
                )
                .await;
            }
            let store = RedisSessionStore::new(state.redis.clone());
            let previous_session_id = session_id;
            let session_id = match store.rotate_session_id(&previous_session_id).await {
                Ok(session_id) => session_id,
                Err(exception) => return exception_response(&exception),
            };
            brainid_auth::logout_notification::migrate_session_applications_for_session_rotation(
                &state.pool,
                &previous_session_id,
                &session_id,
            )
            .await;
            clear_login_secret_attributes(&store, &session_id).await;
            if let Err(exception) =
                store_session_authentication(&state, &session_id, &completion).await
            {
                return exception_response(&exception);
            }
            enforce_session_maximum(&state, &session_id, &completion.authentication.user_id).await;
            brainid_auth::audit::publish_login_success(
                state.audit.event_publish(),
                &completion.authentication.user_id,
                &completion.authentication.username,
                user_type,
                completion.authentication.primary_factor_type.as_deref(),
                &session_id,
                user_agent.as_deref(),
                geo.as_ref(),
            );
            let mut response = web::json_response(&ApiRestResult::<MfaTotpSetupResult>::ok_empty());
            response
                .extensions_mut()
                .insert(SessionCookie(session_id.clone()));
            append_last_login_identity_cookie(&mut response, &completion.authentication.username);
            if user.is_some() {
                let _ = users
                    .update_auth_succeed_info(
                        &completion.authentication.user_id,
                        None,
                        Some(Local::now().naive_local()),
                    )
                    .await;
                append_remember_me_if_requested(
                    &state,
                    &mut response,
                    completion.remember_me,
                    &session_id,
                )
                .await;
            }
            response
        }
        Err(exception) => exception_response(&exception),
    }
}

fn build_password_reset_service(state: &AppState) -> PasswordResetService {
    PasswordResetService::new(
        Arc::new(PgUserRepository::new(state.pool.clone())),
        state.otp.clone(),
        Arc::new(RedisSessionStore::new(state.redis.clone())),
        Arc::new(Argon2PasswordEncoder),
        Arc::new(PgPasswordPolicy::new(state.pool.clone())),
        Arc::new(PgSessionRevocation::new(
            state.redis.clone(),
            state.oidc.back_channel_logout.clone(),
            state
                .rabbitmq
                .as_ref()
                .map(|factory| factory.session_revoked_notifier()),
            state.pool.clone(),
        )),
    )
}

async fn password_reset_code(
    State(state): State<AppState>,
    Query(query): Query<ForgetPasswordCodeQuery>,
) -> Response {
    let Some(recipient) = query.recipient.filter(|value| !value.is_empty()) else {
        return exception_response(&bad_request("validation.uc.recipient.required"));
    };
    match build_password_reset_service(&state)
        .forget_password_code(&recipient)
        .await
    {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(exception) => exception_response(&exception),
    }
}

async fn password_prepare_forget(
    State(state): State<AppState>,
    headers: HeaderMap,
    Json(request): Json<PrepareForgetPasswordRequest>,
) -> Response {
    if let Err(exception) = request.validate() {
        return exception_response(&exception);
    }
    let (session_id, created) = resolve_or_create_session(&headers);
    let response = match build_password_reset_service(&state)
        .prepare_forget_password(&request.recipient, &request.code, &session_id)
        .await
    {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(exception) => exception_response(&exception),
    };
    attach_session_cookie(response, &session_id, created)
}

async fn password_forget(
    State(state): State<AppState>,
    headers: HeaderMap,
    Json(request): Json<ForgetPasswordRequest>,
) -> Response {
    if let Err(exception) = request.validate() {
        return exception_response(&exception);
    }
    let (session_id, created) = resolve_or_create_session(&headers);
    let response = match build_password_reset_service(&state)
        .forget_password(&request.new_password, &session_id)
        .await
    {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(exception) => exception_response(&exception),
    };
    attach_session_cookie(response, &session_id, created)
}

async fn password_reset(
    State(state): State<AppState>,
    headers: HeaderMap,
    Json(request): Json<ResetPasswordRequest>,
) -> Response {
    if let Err(exception) = request.validate() {
        return exception_response(&exception);
    }
    let Some(session_id) = session_id_from_headers(&headers) else {
        return web::unauthorized_response();
    };
    let store = RedisSessionStore::new(state.redis.clone());
    let authentication = match brainid_auth::ports::SessionAttributes::get(
        &store,
        &session_id,
        SESSION_AUTHENTICATION_ATTRIBUTE,
    )
    .await
    {
        Ok(Some(value)) => value,
        _ => return web::unauthorized_response(),
    };
    let Some(user_id) = authentication
        .get("userId")
        .and_then(Value::as_str)
        .map(str::to_string)
    else {
        return web::unauthorized_response();
    };
    match build_password_reset_service(&state)
        .reset_password(
            &request.old_password,
            &request.new_password,
            &user_id,
            Some(&session_id),
        )
        .await
    {
        Ok(true) => {
            let mut updated = authentication;
            if let Some(object) = updated.as_object_mut() {
                object.insert("needChangePassword".into(), Value::Bool(false));
            }
            let _ = brainid_auth::ports::SessionAttributes::set(
                &store,
                &session_id,
                SESSION_AUTHENTICATION_ATTRIBUTE,
                updated,
            )
            .await;
            web::json_response(&ApiRestResult::ok(true))
        }
        Ok(false) => web::json_response(&ApiRestResult::ok(false)),
        Err(exception) => exception_response(&exception),
    }
}

fn actuator_json(body: serde_json::Value) -> Response {
    let bytes = serde_json::to_vec(&body).unwrap_or_default();
    let mut response = Response::new(axum::body::Body::from(bytes));
    response.headers_mut().insert(
        axum::http::header::CONTENT_TYPE,
        axum::http::HeaderValue::from_static("application/vnd.brainid.actuator.v3+json"),
    );
    response
}

async fn health() -> Response {
    actuator_json(serde_json::json!({ "groups": ["liveness", "readiness"], "status": "UP" }))
}

async fn readiness() -> Response {
    actuator_json(serde_json::json!({ "status": "UP" }))
}

async fn api_fallback(request: Request) -> Response {
    if request.uri().path().starts_with("/apis/") {
        return web::unauthorized_response();
    }
    let mut response = web::json_response(&serde_json::json!({ "status": 404 }));
    *response.status_mut() = StatusCode::NOT_FOUND;
    response
}

fn client_ip_for_request(state: &AppState, request: &Request) -> String {
    let remote = request
        .extensions()
        .get::<ConnectInfo<SocketAddr>>()
        .map(|info| info.0.ip().to_string())
        .unwrap_or_else(|| "unknown".to_string());
    let forwarded: Vec<String> = request
        .headers()
        .get_all("x-forwarded-for")
        .iter()
        .filter_map(|value| value.to_str().ok())
        .map(str::to_string)
        .collect();
    let references: Vec<&str> = forwarded.iter().map(String::as_str).collect();
    state.client_ip.resolve(&remote, &references)
}

fn apply_client_ip(request: &mut Request, ip: String) {
    request.headers_mut().remove(CLIENT_IP_HEADER);
    if let Ok(value) = HeaderValue::from_str(&ip) {
        request.headers_mut().insert(CLIENT_IP_HEADER, value);
    }
    request.extensions_mut().insert(LoginClientIp(ip));
}

async fn attach_client_ip(
    State(state): State<AppState>,
    mut request: Request,
    next: Next,
) -> Response {
    let ip = client_ip_for_request(&state, &request);
    apply_client_ip(&mut request, ip);
    next.run(request).await
}

fn inject_session_cookie_header(request: &mut Request, session_id: &str) {
    let cookie = format!(
        "{}={}",
        web::SESSION_COOKIE_NAME,
        web::session_cookie_value(session_id)
    );
    let value = match request
        .headers()
        .get(header::COOKIE)
        .and_then(|value| value.to_str().ok())
        .filter(|value| !value.is_empty())
    {
        Some(existing) => {
            let retained = existing
                .split(';')
                .map(str::trim)
                .filter(|part| {
                    !part.is_empty()
                        && part
                            .split_once('=')
                            .is_none_or(|(name, _)| name.trim() != web::SESSION_COOKIE_NAME)
                })
                .collect::<Vec<_>>()
                .join("; ");
            if retained.is_empty() {
                cookie
            } else {
                format!("{retained}; {cookie}")
            }
        }
        None => cookie,
    };
    if let Ok(value) = HeaderValue::from_str(&value) {
        request.headers_mut().insert(header::COOKIE, value);
    }
}

async fn remember_me_middleware(
    State(state): State<AppState>,
    mut request: Request,
    next: Next,
) -> Response {
    let path = request.uri().path().to_string();
    let auth_path_prefixes = [
        format!("{API_PATH}/login"),
        format!("{API_PATH}/logout"),
        format!("{API_PATH}/account"),
        format!("{API_PATH}/authn/"),
        format!("{API_PATH}/authorize/"),
    ];
    let eligible = path.starts_with(API_PATH)
        && !auth_path_prefixes
            .iter()
            .any(|prefix| path.starts_with(prefix));
    if !eligible {
        return next.run(request).await;
    }
    let headers = request.headers().clone();
    if let Some(session_id) = session_id_from_headers(&headers) {
        let store = RedisSessionStore::new(state.redis.clone());
        let authenticated = matches!(
            brainid_auth::ports::SessionAttributes::get(
                &store,
                &session_id,
                SESSION_AUTHENTICATION_ATTRIBUTE,
            )
            .await,
            Ok(Some(value))
                if value.get("authenticated").and_then(Value::as_bool) == Some(true)
        );
        if authenticated {
            let response = next.run(request).await;
            if (response.status().is_success() || response.status().is_redirection())
                && let Err(error) = store.touch_last_access(&session_id).await
            {
                tracing::warn!(
                    error = %error,
                    "{}",
                    Messages::get0("log.auth.session.last_access_refresh_failed")
                );
            }
            return response;
        }
    }
    match resolve_remember_me(&state, &headers).await {
        RememberMeOutcome::Absent => next.run(request).await,
        RememberMeOutcome::Invalid => {
            let mut response = next.run(request).await;
            append_clear_remember_me(&mut response);
            response
        }
        RememberMeOutcome::Valid {
            session_id: Some(session_id),
            ..
        } => {
            inject_session_cookie_header(&mut request, &session_id);
            let mut response = next.run(request).await;
            response.extensions_mut().insert(SessionCookie(session_id));
            response
        }
        RememberMeOutcome::Valid {
            user,
            username,
            session_id: None,
        } => {
            let existing = session_id_from_headers(&headers);
            let store = RedisSessionStore::new(state.redis.clone());
            let session_id = match store
                .rotate_session_id(existing.as_deref().unwrap_or_default())
                .await
            {
                Ok(session_id) => session_id,
                Err(exception) => return exception_response(&exception),
            };
            brainid_auth::logout_notification::migrate_session_applications_for_session_rotation(
                &state.pool,
                existing.as_deref().unwrap_or_default(),
                &session_id,
            )
            .await;
            let user_id = user.base.id.clone().unwrap_or_default();
            let need_change_password = user.need_change_password.unwrap_or(false);
            let user_type = user.user_type.clone().unwrap_or_else(UserType::user);
            let authorities =
                brainid_auth::login_flow::factor_authorities_for_provider(Some("remember_me"));
            if let Err(exception) = set_session_authentication(
                &state,
                &session_id,
                &user_id,
                &username,
                &user_type,
                need_change_password,
                Some("remember_me"),
                true,
                &authorities,
            )
            .await
            {
                return exception_response(&exception);
            }
            enforce_session_maximum(&state, &session_id, &user_id).await;
            inject_session_cookie_header(&mut request, &session_id);
            let mut response = next.run(request).await;
            response
                .extensions_mut()
                .insert(SessionCookie(session_id.clone()));
            append_remember_me_if_requested(&state, &mut response, true, &session_id).await;
            response
        }
    }
}

struct RateWindowEntry {
    started: Instant,
    count: i64,
}

struct InProcessRateLimiter {
    entries: Mutex<HashMap<String, RateWindowEntry>>,
    max_entries: usize,
}

impl InProcessRateLimiter {
    fn new(max_entries: usize) -> Self {
        Self {
            entries: Mutex::new(HashMap::new()),
            max_entries,
        }
    }

    fn increment(&self, key: &str, window: Duration, now: Instant) -> Option<i64> {
        let mut entries = self
            .entries
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner());
        entries.retain(|_, entry| now.saturating_duration_since(entry.started) < window);
        if let Some(entry) = entries.get_mut(key) {
            entry.count += 1;
            return Some(entry.count);
        }
        if entries.len() >= self.max_entries {
            return None;
        }
        entries.insert(
            key.to_string(),
            RateWindowEntry {
                started: now,
                count: 1,
            },
        );
        Some(1)
    }

    #[cfg(test)]
    fn len(&self) -> usize {
        self.entries
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .len()
    }
}

fn evaluate_fallback_rate_limit(
    limiter: &InProcessRateLimiter,
    settings: &RateLimitSettings,
    bucket: RateLimitBucket,
    key: &str,
    now: Instant,
) -> bool {
    match limiter.increment(key, Duration::from_secs(RATE_LIMIT_WINDOW_SECONDS), now) {
        Some(count) => settings.allows(bucket, count),
        None => false,
    }
}

fn classify_auth_rate_limit(
    method: &str,
    path: &str,
    grant_type: Option<&str>,
) -> Option<RateLimitBucket> {
    classify_rate_limit(method, path, grant_type).or_else(|| {
        (method.eq_ignore_ascii_case("GET") && path == PUBLIC_SECRET_PATH)
            .then_some(RateLimitBucket::Login)
    })
}

fn rate_limit_counter_key(bucket: RateLimitBucket, path: &str, ip: &str) -> String {
    if bucket == RateLimitBucket::Login && path == PUBLIC_SECRET_PATH {
        format!("{CACHE_PREFIX}:rate_limit:public_secret:{ip}")
    } else {
        counter_key(CACHE_PREFIX, bucket, ip)
    }
}

fn rate_limit_exceeded_response(bucket: RateLimitBucket, ip: &str) -> Response {
    tracing::info!(
        "{}",
        Messages::get(
            "log.auth.rate_limit.exceeded",
            &[bucket.name().to_ascii_uppercase(), ip.to_string()]
        )
    );
    let mut response = web::json_response(
        &ApiRestResult::<()>::err().message(Messages::get0("error.auth.rate_limit.exceeded")),
    );
    *response.status_mut() = StatusCode::TOO_MANY_REQUESTS;
    response
}

async fn read_bounded_token_grant_type(body: Body) -> (Option<String>, Body) {
    let mut stream = Box::pin(body.into_data_stream());
    let mut frames: Vec<Bytes> = Vec::new();
    let mut leftover: Option<Bytes> = None;
    let mut total = 0usize;
    let mut exhausted = false;
    while total < TOKEN_GRANT_PREFIX_LIMIT {
        match stream.next().await {
            Some(Ok(bytes)) => {
                if bytes.is_empty() {
                    continue;
                }
                let remaining = TOKEN_GRANT_PREFIX_LIMIT - total;
                if bytes.len() > remaining {
                    frames.push(bytes.slice(..remaining));
                    leftover = Some(bytes.slice(remaining..));
                    total = TOKEN_GRANT_PREFIX_LIMIT;
                    break;
                }
                total += bytes.len();
                frames.push(bytes);
            }
            Some(Err(_)) => {
                exhausted = true;
                break;
            }
            None => {
                exhausted = true;
                break;
            }
        }
    }
    if leftover.is_none() && total < TOKEN_GRANT_PREFIX_LIMIT {
        exhausted = true;
    }
    let mut buffer = Vec::with_capacity(total);
    for frame in &frames {
        buffer.extend_from_slice(frame);
    }
    let prefix = Bytes::from(buffer);
    let parse_slice: &[u8] = if exhausted {
        &prefix
    } else {
        match prefix.iter().rposition(|byte| *byte == b'&') {
            Some(index) => &prefix[..index],
            None => &[],
        }
    };
    let found = url::form_urlencoded::parse(parse_slice)
        .find(|(key, _)| key == "grant_type")
        .map(|(_, value)| value.into_owned());
    let grant_type = match found {
        Some(value) => Some(value),
        None if !exhausted => Some("password".to_string()),
        None => None,
    };
    let replay = if exhausted {
        Body::from(prefix)
    } else {
        let head = futures::stream::once(async move { Ok::<Bytes, std::io::Error>(prefix) });
        let leftover = futures::stream::iter(leftover.into_iter().map(Ok::<Bytes, std::io::Error>));
        let remaining = stream.map(|item| item.map_err(std::io::Error::other));
        Body::from_stream(head.chain(leftover).chain(remaining))
    };
    (grant_type, replay)
}

async fn rate_limit_middleware(
    State(state): State<AppState>,
    mut request: Request,
    next: Next,
) -> Response {
    let method = request.method().as_str().to_string();
    let path = request.uri().path().to_string();
    let grant_type = if method.eq_ignore_ascii_case("POST") && is_token_endpoint(&path) {
        let (parts, body) = request.into_parts();
        let (grant_type, replay) = read_bounded_token_grant_type(body).await;
        request = Request::from_parts(parts, replay);
        grant_type
    } else {
        None
    };
    let Some(bucket) = classify_auth_rate_limit(&method, &path, grant_type.as_deref()) else {
        return next.run(request).await;
    };
    let ip = client_ip_for_request(&state, &request);
    let key = rate_limit_counter_key(bucket, &path, &ip);
    let mut redis = state.redis.clone();
    let script = redis::Script::new(
        "local count = redis.call('INCR', KEYS[1]) if count == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end return count",
    );
    let count: Result<i64, redis::RedisError> = script
        .key(&key)
        .arg(RATE_LIMIT_WINDOW_SECONDS)
        .invoke_async(&mut redis)
        .await;
    match count {
        Ok(count) if !state.rate_limits.allows(bucket, count) => {
            rate_limit_exceeded_response(bucket, &ip)
        }
        Ok(_) => next.run(request).await,
        Err(error) => {
            tracing::warn!(%error, "{}", Messages::get0("log.auth.rate_limit.counter_unavailable"));
            if evaluate_fallback_rate_limit(
                &state.rate_limit_fallback,
                &state.rate_limits,
                bucket,
                &key,
                Instant::now(),
            ) {
                next.run(request).await
            } else {
                rate_limit_exceeded_response(bucket, &ip)
            }
        }
    }
}

fn trusted_proxy_cidrs() -> Vec<String> {
    let raw = brainid_support::config::var("brainid.server.trusted-proxy-cidrs")
        .or_else(|_| brainid_support::config::var("BRAINID_SERVER_TRUSTEDPROXYCIDRS"))
        .unwrap_or_default();
    raw.split(',')
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
        .collect()
}

fn build_client_ip_resolver(
    cidrs: Vec<String>,
) -> Result<ClientIpResolver, brainid_support::security::web::ProxyAddressError> {
    ClientIpResolver::new(cidrs)
}

async fn build_state() -> AppState {
    let ds = DataSourceConfig::from_env();
    let pool = PgPoolOptions::new().max_connections(5).connect_lazy_with(
        ds.url
            .parse::<sqlx::postgres::PgConnectOptions>()
            .expect("valid datasource url")
            .username(&ds.username)
            .password(&ds.password),
    );
    if let Err(error) = brainid_core::migrations::migrate(&pool).await {
        tracing::error!(error = %error, "{}", brainid_support::i18n::Messages::get0("log.auth.database.migration_failed"));
        std::process::exit(1);
    }
    if let Err(error) = brainid_auth::first_party_apps::ensure_first_party_apps(&pool).await {
        tracing::error!(
            error = %error,
            "{}",
            brainid_support::i18n::Messages::get(
                "log.auth.first_party_apps.seed_failed",
                std::slice::from_ref(&error)
            )
        );
    }
    let _ =
        brainid_core::security::authorization::BrainIdStpInterface::install_global(pool.clone());
    let redis_url = config::redis_url();
    let client = redis::Client::open(redis_url.clone()).expect("valid redis url");
    let redis = redis::aio::ConnectionManager::new(client)
        .await
        .expect("redis connection manager");
    let otp_settings = load_all_settings_map(&pool).await.unwrap_or_else(|error| {
        tracing::warn!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.otp.settings_load_failed"));
        HashMap::new()
    });
    let rabbitmq =
        brainid_core::message::rabbitmq::RabbitMqPublisherFactory::from_env_if_configured()
            .expect("valid rabbitmq configuration");
    let otp_port = Arc::new(
        CoreOtpPort::new_with_rabbitmq(&redis_url, otp_settings, rabbitmq.clone())
            .expect("redis otp client"),
    );
    let otp_settings_store = otp_port.settings_store();
    configure_session_validity(&otp_settings_store);
    let otp: Arc<dyn OtpPort> = otp_port;
    let session_revoked = rabbitmq
        .as_ref()
        .map(|factory| factory.session_revoked_notifier());
    if let Some(factory) = rabbitmq.as_ref() {
        let registry = Arc::new(brainid_rabbitmq::listener::ConfigRefreshRegistry::new());
        let refresh_pool = pool.clone();
        let refresh_settings = otp_settings_store.clone();
        let refresh_handle = tokio::runtime::Handle::current();
        let reload: brainid_rabbitmq::listener::ConfigRefreshCallback = Arc::new(move || {
            let pool = refresh_pool.clone();
            let settings = refresh_settings.clone();
            let (sender, receiver) = std::sync::mpsc::sync_channel(1);
            refresh_handle.spawn(async move {
                match load_all_settings_map(&pool).await {
                    Ok(values) => {
                        settings.replace(values);
                        configure_session_validity(&settings);
                        let _ = sender.send(Ok(()));
                    }
                    Err(error) => {
                        let _ = sender.send(Err(
                            brainid_rabbitmq::error::RabbitMqError::Transport(error.to_string()),
                        ));
                    }
                }
            });
            receiver.recv().unwrap_or_else(|_| {
                Err(brainid_rabbitmq::error::RabbitMqError::Transport(
                    "config refresh task stopped".to_string(),
                ))
            })
        });
        registry.register_for_names(
            [
                brainid_communal::constant::config_bean_name_constants::DEFAULT_SECURITY_FILTER_CHAIN,
                brainid_communal::constant::config_bean_name_constants::IDP_SECURITY_FILTER_CHAIN,
                brainid_communal::constant::config_bean_name_constants::OIDC_PROTOCOL_SECURITY_FILTER_CHAIN,
                brainid_communal::constant::config_bean_name_constants::FORM_PROTOCOL_SECURITY_FILTER_CHAIN,
                brainid_communal::constant::config_bean_name_constants::JWT_PROTOCOL_SECURITY_FILTER_CHAIN,
                brainid_communal::constant::config_bean_name_constants::CAS_PROTOCOL_SECURITY_FILTER_CHAIN,
                brainid_communal::constant::config_bean_name_constants::SAML_PROTOCOL_SECURITY_FILTER_CHAIN,
                brainid_communal::constant::config_bean_name_constants::DEFAULT_PASSWORD_POLICY_MANAGER,
                brainid_communal::constant::config_bean_name_constants::GEO_LOCATION,
                brainid_communal::constant::config_bean_name_constants::SMS_PROVIDER_SEND,
                brainid_communal::constant::config_bean_name_constants::MAIL_PROVIDER_SEND,
                brainid_core::setting::storage_provider_setting_constants::STORAGE_BEAN_NAME,
            ],
            reload,
        );
        let system_config_refresh: brainid_rabbitmq::listener::ConfigRefreshCallback =
            Arc::new(|| {
                brainid_core::system_config::invalidate_system_config_cache();
                Ok(())
            });
        registry.register(
            brainid_core::system_config::SYSTEM_CONFIG_BEAN_NAME,
            system_config_refresh,
        );
        let handler = Arc::new(
            brainid_core::message::rabbitmq::RabbitMqConsumerHandler::new()
                .with_config_refresh(registry)
                .with_mail_delivery(Arc::new(
                    brainid_core::message::mail::DatabaseMailDelivery::new(pool.clone()),
                ))
                .with_sms_delivery(Arc::new(
                    brainid_core::message::sms::DatabaseSmsDelivery::new(pool.clone()),
                )),
        );
        factory
            .spawn_consumers(handler)
            .expect("rabbitmq consumers");
    }
    let trusted_proxies = trusted_proxy_cidrs();
    let client_ip = match build_client_ip_resolver(trusted_proxies.clone()) {
        Ok(resolver) => {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.auth.trusted_proxy.effective",
                    &[format!("127.0.0.1,::1,{}", trusted_proxies.join(","))]
                )
            );
            resolver
        }
        Err(error) => {
            tracing::error!(
                %error,
                "{}",
                Messages::get(
                    "log.auth.trusted_proxy.invalid",
                    &[error.to_string()]
                )
            );
            std::process::exit(1);
        }
    };
    let server = ServerProperties::from_env();
    let auth_base = resolve_auth_public_base_url(&server);
    let clients: Arc<dyn RegisteredClientRepository> =
        Arc::new(PgRegisteredClientRepository::new(pool.clone()));
    let blocking_store: Arc<dyn KeyValueStore> =
        Arc::new(RedisKeyValueStore::new(redis_url.clone()));
    let prefixed_store: Arc<dyn KeyValueStore> = Arc::new(PrefixedKeyValueStore::new(
        blocking_store,
        format!("{DEFAULT_CACHE_PREFIX}:"),
    ));
    let base_authorizations: Arc<dyn AuthorizationService> =
        brainid_auth::oidc_bdtoken::wrap_authorization_service(
            Arc::new(RedisAuthorizationService::new(
                prefixed_store.clone(),
                clients.clone(),
            )),
            clients.clone(),
        );
    let authorizations: Arc<dyn AuthorizationService> = Arc::new(IndexedAuthorizationService::new(
        base_authorizations.clone(),
        redis_url.clone(),
        DEFAULT_CACHE_PREFIX,
    ));
    let consents: Arc<dyn AuthorizationConsentService> =
        brainid_auth::oidc_bdtoken::wrap_consent_service(Arc::new(
            RedisAuthorizationConsentService::new(prefixed_store.clone()),
        ));
    let jwk_source = Arc::new(InternalJwkSource::new(
        Arc::new(RedisKvStore::new(redis.clone())),
        DEFAULT_CACHE_PREFIX,
    ));
    let session_index = Arc::new(SessionAuthorizationIndex::new(
        Arc::new(RedisSessionIndex::new(redis.clone())),
        DEFAULT_CACHE_PREFIX,
    ));
    let back_channel = Arc::new(BackChannelLogoutSender::new(
        auth_base.clone(),
        Arc::new(RedisLogoutAuthorizationStore::new(
            base_authorizations,
            Arc::new(InMemoryRegisteredClientRepository::new()),
        )),
        session_index,
        jwk_source.clone(),
        Arc::new(ReqwestLogoutClient::default()),
    ));
    let exchange_lock: Arc<dyn ExchangeLock> = Arc::new(
        RedisExchangeLock::new(redis_url.clone()).with_prefix(format!("{DEFAULT_CACHE_PREFIX}:")),
    );
    let session_registry: Arc<dyn SessionRegistry> =
        Arc::new(RedisOidcSessionRegistry::new(redis_url.clone()).with_bd_token_sessions());
    let sessions: Arc<dyn OidcSessions> = Arc::new(RedisOidcSessions::new(redis.clone()));
    let users: Arc<dyn OidcUserLookup> = Arc::new(PgOidcUserLookup::new(pool.clone()));
    let audit = AuditRuntime::from_env(pool.clone());
    let password_authenticator: Arc<dyn OidcPasswordAuthenticator> = Arc::new(
        PasswordGrantAuthenticator::new(
            Arc::new(PgUserRepository::new(pool.clone())),
            Arc::new(Argon2PasswordEncoder),
        )
        .with_failure_recorder(Arc::new(PgLoginFailureRecorder::new(
            pool.clone(),
            redis.clone(),
            audit.clone(),
        )))
        .with_policy(Arc::new(PgPasswordGrantPolicy::new(pool.clone()))),
    );
    let device_authorizations: Arc<dyn brainid_auth::oidc_device::DeviceAuthorizationStore> =
        brainid_auth::oidc_bdtoken::wrap_device_authorization_store(Arc::new(
            RedisDeviceAuthorizationStore::new(prefixed_store.clone()),
        ));
    let auth_login_url = format!("{}/login", auth_base.trim_end_matches('/'));
    let authorization_endpoint = format!("{}/oauth2/authorize", auth_base.trim_end_matches('/'));
    let device_verification_uri = format!(
        "{}/oauth2/device_verification",
        auth_base.trim_end_matches('/')
    );
    let consent: Arc<dyn brainid_protocol_hosting::consent::ConsentService> = Arc::new(
        brainid_protocol_hosting::consent::PostgresRedisConsentService::new(
            pool.clone(),
            redis.clone(),
        ),
    );
    let app_oidc: AppOidcState = Arc::new(AppOidcShared {
        public_base_url: auth_base.clone(),
        auth_login_url: auth_login_url.clone(),
        configs: Arc::new(PgAppOidcConfigStore::new(pool.clone())),
        app_access: Arc::new(PgAppAccessChecker::new(pool.clone(), redis.clone())),
        clients: clients.clone(),
        value_store: prefixed_store.clone(),
        consents: consents.clone(),
        consent: consent.clone(),
        sessions: sessions.clone(),
        users: users.clone(),
        session_registry: session_registry.clone(),
        exchange_lock: exchange_lock.clone(),
        password_authenticator: Some(password_authenticator.clone()),
        device_authorizations: Some(device_authorizations.clone()),
        back_channel_logout: Some(back_channel.clone()),
        session_revoked: session_revoked.clone(),
        redis: Some(redis.clone()),
        pool: Some(pool.clone()),
        audit: Some(audit.clone()),
    });
    let oidc = OidcState {
        auth_login_url,
        issuer: auth_base.clone(),
        jwk_source,
        clients,
        authorizations,
        consents,
        exchange_lock,
        session_registry,
        sessions,
        users,
        back_channel_logout: Some(back_channel),
        session_revoked,
        authorization_endpoint,
        password_authenticator: Some(password_authenticator),
        app_access: None,
        device_authorizations: Some(device_authorizations),
        device_verification_uri,
        app_scoped: false,
        id_token_time_to_live: None,
        app_config: None,
        redis: Some(redis.clone()),
        pool: Some(pool.clone()),
        auth_public_base_url: auth_base.clone(),
        unified_consent: None,
        audit: Some(audit.clone()),
    };
    let protocol = brainid_protocol_hosting::AppState {
        pool: pool.clone(),
        redis: redis.clone(),
        saml_replay: Arc::new(
            brainid_protocol_hosting::saml_hosting::RedisSamlReplayCache::new(redis_url.clone()),
        ),
        oidc_client: brainid_protocol_hosting::oidc_client::OidcClientState::new(Arc::new(
            brainid_protocol_hosting::oidc_client::RedisOidcClientStore::new(redis.clone()),
        )),
        rabbitmq: rabbitmq.clone(),
        audit: audit.clone(),
        protocol_session_limiter: Arc::new(
            brainid_protocol_hosting::protocol_support::AnonymousSessionLimiter::new(redis.clone()),
        ),
        consent,
    };
    let remember_me_key = remember_me_key_from_env();
    if remember_me_key.is_none() {
        tracing::warn!("{}", Messages::get0("log.auth.remember_me.legacy_disabled"));
    }
    AppState {
        audit,
        pool,
        redis,
        server,
        settings: otp_settings_store,
        otp,
        rate_limits: RateLimitSettings::from_env(),
        rate_limit_fallback: Arc::new(InProcessRateLimiter::new(RATE_LIMIT_FALLBACK_MAX_ENTRIES)),
        client_ip,
        oidc,
        app_oidc,
        remember_me_key,
        rabbitmq,
        protocol,
    }
}

fn csrf_ignored(method: &Method, path: &str) -> bool {
    brainid_auth::csrf_policy::ignored(method, path)
        || brainid_protocol_hosting::csrf_policy::ignored(method, path)
}

async fn csrf_middleware(
    State(state): State<AppState>,
    mut request: Request,
    next: Next,
) -> Response {
    if request.method() == Method::POST && request.uri().path() == "/connect/logout" {
        let (parts, body) = request.into_parts();
        let bytes = match axum::body::to_bytes(body, LOGOUT_CSRF_BODY_LIMIT).await {
            Ok(bytes) => bytes,
            Err(_) => return StatusCode::PAYLOAD_TOO_LARGE.into_response(),
        };
        let has_hint = has_oidc_logout_parameter(&parts.uri, &bytes);
        request = Request::from_parts(parts, Body::from(bytes));
        if has_hint {
            return next.run(request).await;
        }
    }
    if let Some(kind) = brainid_protocol_hosting::csrf_policy::protocol_sso_post_kind(
        request.method(),
        request.uri().path(),
    ) {
        return match brainid_protocol_hosting::protocol_support::protocol_sso_post_csrf_gate(
            &state.protocol,
            kind,
            request,
        )
        .await
        {
            Ok(request) => next.run(request).await,
            Err(response) => response,
        };
    }
    brainid_core::csrf::enforce_in_scope(
        request,
        next,
        csrf_ignored,
        brainid_core::csrf::CsrfFailureMode::Forbidden,
        |path| web::is_api_path(path) || path.starts_with("/connect/") || path == "/connect",
    )
    .await
}

async fn content_security_policy_middleware(
    State(settings): State<Arc<SnapshotSettings>>,
    mut request: Request,
    next: Next,
) -> Response {
    match brainid_core::security::configurer::resolve_content_security_policy(settings.as_ref()) {
        Ok(policy) => {
            request
                .extensions_mut()
                .insert(web::ContentSecurityPolicy(policy));
        }
        Err(error) => {
            tracing::warn!(
                "{}",
                Messages::get(
                    "log.auth.content_security_policy.resolve_failed",
                    &[error.to_string()]
                )
            );
        }
    }
    next.run(request).await
}

#[tokio::main]
async fn main() {
    if let Err(error) = brainid_support::config::init() {
        eprintln!("brainid configuration error: {error}");
        std::process::exit(1);
    }
    tracing_subscriber::fmt()
        .with_env_filter(
            tracing_subscriber::EnvFilter::try_from_default_env().unwrap_or_else(|_| "info".into()),
        )
        .init();
    brainid_core::web::init(web::WebOptions::for_app("auth"));
    let state = build_state().await;
    let audit = state.audit.clone();
    let _logout_notification_worker =
        brainid_auth::logout_notification::spawn_logout_notification_worker(
            state.pool.clone(),
            state.oidc.issuer.clone(),
            state.oidc.jwk_source.clone(),
            state.rabbitmq.clone(),
        );
    let _scheduled_tasks = brainid_auth::scheduled_tasks::spawn_core_maintenance_tasks(
        state.pool.clone(),
        state.redis.clone(),
        state.rabbitmq.clone(),
    );
    let login_users: Arc<dyn SsoUserLookup> = Arc::new(PgUserRepository::new(state.pool.clone()));
    let completer: Arc<dyn LoginCompleter> = Arc::new(AuthLoginCompleter {
        state: state.clone(),
    });
    let otp_login_state = OtpLoginState {
        recipients: Arc::new(PgUserRepository::new(state.pool.clone()))
            as Arc<dyn OtpRecipientLookup>,
        otp: state.otp.clone(),
        completer: completer.clone(),
    };
    let idp_login_state = IdpLoginState {
        providers: Arc::new(PgIdentityProviderConfigSource::new(state.pool.clone())),
        store: Arc::new(PgIdentityProviderStore::new(state.pool.clone())),
        keyword_users: login_users,
        sessions: Arc::new(RedisSessionStore::new(state.redis.clone())),
        oauth: Arc::new(ReqwestIdpOAuthClient::new()),
        completer,
        password_encoder: Arc::new(Argon2PasswordEncoder),
        auth_public_base_url: state.oidc.issuer.clone(),
        failure_recorder: Some(Arc::new(PgLoginFailureRecorder::new(
            state.pool.clone(),
            state.redis.clone(),
            state.audit.clone(),
        ))),
    };
    let otp_router: Router<AppState> = Router::new()
        .route(
            &brainid_auth::otp_login::login_mail_send_path(),
            post(send_mail_handler),
        )
        .route(
            &brainid_auth::otp_login::login_sms_send_path(),
            post(send_sms_handler),
        )
        .route(
            &brainid_auth::otp_login::login_mail_otp_path(),
            post(mail_otp_login_handler),
        )
        .route(
            &brainid_auth::otp_login::login_sms_otp_path(),
            post(sms_otp_login_handler),
        )
        .with_state(otp_login_state);
    let idp_router: Router<AppState> = Router::new()
        .route(
            &format!("{API_PATH}/login/{{provider_type}}/{{provider_code}}"),
            get(callback_handler),
        )
        .route(
            &format!("{API_PATH}/authn/{{provider_type}}/{{provider_code}}"),
            get(redirect_handler),
        )
        .route(
            &format!("{API_PATH}/login/idp_bind_user"),
            post(bind_handler),
        )
        .with_state(idp_login_state);
    let app_oidc_router: Router<AppState> =
        brainid_auth::oidc_app::routes().with_state(state.app_oidc.clone());
    let app = Router::new()
        .route("/apis/brainid.tolim.cn/v1/login/config", get(login_config))
        .route(
            "/apis/brainid.tolim.cn/v1/system/config",
            get(system_config),
        )
        .route("/apis/brainid.tolim.cn/v1/system/icon", get(system_icon))
        .route("/apis/brainid.tolim.cn/v1/login", post(password_login))
        .route(
            "/apis/brainid.tolim.cn/v1/login/continue",
            get(login_continue),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/login/mfa/challenge",
            get(mfa_get_challenge),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/login/mfa/send",
            post(mfa_send_code),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/login/mfa/otp/setup",
            post(mfa_setup_totp),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/login/mfa/verify",
            post(mfa_verify),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/account/forget_password_code",
            get(password_reset_code),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/account/prepare_forget_password",
            post(password_prepare_forget),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/account/forget_password",
            put(password_forget),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/account/reset_password",
            put(password_reset),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/public_secret",
            get(public_secret),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/session/current_status",
            get(current_status),
        )
        .route("/connect/jwks", get(jwks))
        .route(
            "/connect/{appCode}/login",
            get(unified_login::unified_login).post(unified_login::unified_login),
        )
        .route("/connect/logout", get(unified_logout).post(unified_logout))
        .route("/actuator/health", get(health))
        .route("/actuator/health/readiness", get(readiness))
        .route("/actuator/health/liveness", get(readiness))
        .merge(otp_router)
        .merge(idp_router)
        .merge(app_oidc_router)
        .merge(brainid_auth::storage_file::router())
        .merge(brainid_auth::consent::router::<AppState>())
        .merge(brainid_protocol_hosting::router::<AppState>())
        .fallback(api_fallback)
        .layer(middleware::from_fn_with_state(
            state.clone(),
            attach_client_ip,
        ))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            remember_me_middleware,
        ))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            expired_session_middleware,
        ))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            rate_limit_middleware,
        ))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            csrf_middleware,
        ))
        .layer(middleware::from_fn(web::context_middleware))
        .layer(middleware::from_fn_with_state(
            state.settings.clone(),
            content_security_policy_middleware,
        ))
        .with_state(state);
    let port = config::listen_port(1990);
    let address = SocketAddr::from(([0, 0, 0, 0], port));
    let listener = tokio::net::TcpListener::bind(address)
        .await
        .expect("bind auth listener");
    tracing::info!(
        port,
        "{}",
        brainid_support::i18n::Messages::get0("log.auth.startup.listening")
    );
    axum::serve(
        listener,
        app.into_make_service_with_connect_info::<SocketAddr>(),
    )
    .with_graceful_shutdown(shutdown_signal())
    .await
    .expect("serve brainid-auth");
    audit.drain().await;
}

async fn shutdown_signal() {
    let ctrl_c = async {
        let _ = tokio::signal::ctrl_c().await;
    };
    #[cfg(unix)]
    let terminate = async {
        if let Ok(mut signal) =
            tokio::signal::unix::signal(tokio::signal::unix::SignalKind::terminate())
        {
            signal.recv().await;
        } else {
            std::future::pending::<()>().await;
        }
    };
    #[cfg(not(unix))]
    let terminate = std::future::pending::<()>();
    tokio::select! {
        _ = ctrl_c => {}
        _ = terminate => {}
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use super::*;

    #[test]
    fn session_resolution_reuses_an_existing_session_cookie() {
        let id = "0e4e4a7a-66e1-4aab-8b4d-05a2c7a8e1b4";
        let mut headers = HeaderMap::new();
        headers.insert(
            axum::http::header::COOKIE,
            HeaderValue::from_str(&format!(
                "{}={}",
                web::SESSION_COOKIE_NAME,
                web::session_cookie_value(id)
            ))
            .unwrap(),
        );
        assert_eq!(resolve_or_create_session(&headers), (id.to_string(), false));
    }

    #[test]
    fn unified_logout_detects_oidc_parameters_in_query_or_form_body() {
        let get_uri: Uri = "/connect/logout?id_token_hint=token&client_id=mgt"
            .parse()
            .unwrap();
        assert!(has_oidc_logout_parameter(&get_uri, b""));
        let post_uri: Uri = "/connect/logout".parse().unwrap();
        assert!(has_oidc_logout_parameter(
            &post_uri,
            b"id_token_hint=token&post_logout_redirect_uri=https%3A%2F%2Fapp.example.com"
        ));
        assert!(!has_oidc_logout_parameter(&post_uri, b"{}"));
        let plain_logout: Uri = "/connect/logout?state_value=1".parse().unwrap();
        assert!(!has_oidc_logout_parameter(&plain_logout, b""));
    }

    #[test]
    fn session_resolution_creates_a_session_without_a_cookie() {
        let (id, created) = resolve_or_create_session(&HeaderMap::new());
        assert!(created);
        assert!(uuid::Uuid::parse_str(&id).is_ok());
    }

    #[test]
    fn logout_session_cookie_uses_shared_envelope_markers() {
        let mut response = Response::new(axum::body::Body::empty());
        apply_logout_session_cookie(&mut response, Some("session-1"), true);
        let replacement = response
            .extensions()
            .get::<SessionCookie>()
            .map(|cookie| cookie.0.clone())
            .unwrap();
        assert!(uuid::Uuid::parse_str(&replacement).is_ok());
        assert_ne!(replacement, "session-1");

        let mut response = Response::new(axum::body::Body::empty());
        apply_logout_session_cookie(&mut response, Some("session-1"), false);
        assert_eq!(
            response
                .extensions()
                .get::<SessionCookie>()
                .map(|cookie| cookie.0.as_str()),
            Some("")
        );

        let mut response = Response::new(axum::body::Body::empty());
        apply_logout_session_cookie(&mut response, None, false);
        assert!(response.extensions().get::<SessionCookie>().is_none());
    }

    #[test]
    fn geo_location_lookup_uses_ip2region_and_honours_none_provider_config() {
        let location = geo_location_with_setting(Some("110.242.68.66"), None).unwrap();
        assert_eq!(location.ip.as_deref(), Some("110.242.68.66"));
        assert!(location.province_code.is_some());
        let provider = location.provider.unwrap();
        assert_eq!(provider.provider.as_deref(), Some("default"));
        assert_eq!(provider.name.as_deref(), Some("ip2region"));
        let none = geo_location_with_setting(
            Some("110.242.68.66"),
            Some("{\"provider\":{\"provider\":\"none\",\"name\":\"None\"}}"),
        )
        .unwrap();
        assert_eq!(none.provider.unwrap().provider.as_deref(), Some("none"));
        assert!(none.province_code.is_none());
        assert!(geo_location_with_setting(None, None).is_none());
    }

    struct FakeRememberMeUsers {
        user: Option<brainid_communal::entity::account::UserEntity>,
        lookups: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl RememberMeUserLookup for FakeRememberMeUsers {
        async fn find_for_login(
            &self,
            keyword: &str,
        ) -> Result<Option<brainid_communal::entity::account::UserEntity>, BrainIdException>
        {
            self.lookups.lock().unwrap().push(keyword.to_string());
            Ok(self.user.clone())
        }
    }

    fn remember_me_headers(cookie: &str) -> HeaderMap {
        let mut headers = HeaderMap::new();
        headers.insert(
            header::COOKIE,
            HeaderValue::from_str(&format!("{REMEMBER_ME_COOKIE_NAME}={cookie}")).unwrap(),
        );
        headers
    }

    #[tokio::test]
    async fn forged_remember_me_cookie_is_invalid_without_an_account_keyword() {
        let password = "$argon2id$hash";
        let users = FakeRememberMeUsers {
            user: Some(brainid_communal::entity::account::UserEntity {
                base: brainid_support::repository::base::BaseEntity {
                    id: Some("user-1".into()),
                    ..Default::default()
                },
                username: Some("alice".into()),
                password: Some(password.into()),
                ..Default::default()
            }),
            lookups: Mutex::new(Vec::new()),
        };
        let (valid, _) = brainid_auth::remember_me::create_token_cookie_value(
            "alice",
            password,
            "remember-key",
            1_000,
            3_600,
        );
        let valid_outcome =
            resolve_remember_me_with(&users, "remember-key", &remember_me_headers(&valid), 1_001)
                .await;
        assert!(matches!(valid_outcome, RememberMeOutcome::Valid { .. }));

        let (forged, _) = brainid_auth::remember_me::create_token_cookie_value(
            "alice",
            password,
            "other-key",
            1_000,
            3_600,
        );
        let forged_outcome =
            resolve_remember_me_with(&users, "remember-key", &remember_me_headers(&forged), 1_001)
                .await;
        assert!(matches!(forged_outcome, RememberMeOutcome::Invalid));
        assert_eq!(users.lookups.lock().unwrap().as_slice(), ["alice", "alice"]);
    }

    #[test]
    fn remember_me_session_injection_replaces_the_previous_session_cookie() {
        let existing = format!(
            "theme=dark; {}={}; locale=zh-CN",
            web::SESSION_COOKIE_NAME,
            web::session_cookie_value("old-session")
        );
        let mut request = Request::builder()
            .header(header::COOKIE, existing)
            .body(axum::body::Body::empty())
            .unwrap();
        inject_session_cookie_header(&mut request, "rotated-session");
        let cookie = request
            .headers()
            .get(header::COOKIE)
            .unwrap()
            .to_str()
            .unwrap();
        assert_eq!(
            web::cookie_value(cookie, web::SESSION_COOKIE_NAME),
            Some(web::session_cookie_value("rotated-session"))
        );
        assert_eq!(web::cookie_value(cookie, "theme"), Some("dark".into()));
        assert_eq!(web::cookie_value(cookie, "locale"), Some("zh-CN".into()));
        assert!(!cookie.contains("old-session"));

        let mut fresh = Request::builder().body(axum::body::Body::empty()).unwrap();
        inject_session_cookie_header(&mut fresh, "first-session");
        let cookie = fresh
            .headers()
            .get(header::COOKIE)
            .unwrap()
            .to_str()
            .unwrap();
        assert_eq!(
            web::cookie_value(cookie, web::SESSION_COOKIE_NAME),
            Some(web::session_cookie_value("first-session"))
        );
    }

    #[tokio::test]
    async fn content_security_policy_setting_is_written_to_response_headers() {
        use axum::Router;
        use axum::body::Body;
        use axum::http::Request as HttpRequest;
        use axum::routing::get;
        use brainid_core::setting::security_setting_constants::SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY;
        use brainid_core::setting::storage_provider_setting_constants::STORAGE_PROVIDER_KEY;
        use tower::ServiceExt;

        let settings = Arc::new(SnapshotSettings::new(HashMap::from([
            (
                SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY.to_string(),
                "default-src 'self'; img-src 'self';".to_string(),
            ),
            (
                STORAGE_PROVIDER_KEY.to_string(),
                r#"{"config":{"domain":"https://cdn.example.com"}}"#.to_string(),
            ),
        ])));
        let app = Router::new()
            .route("/", get(|| async { "ok" }))
            .layer(middleware::from_fn(web::context_middleware))
            .layer(middleware::from_fn_with_state(
                settings,
                content_security_policy_middleware,
            ));
        let response = app
            .oneshot(HttpRequest::builder().uri("/").body(Body::empty()).unwrap())
            .await
            .unwrap();
        assert_eq!(
            response.headers().get("content-security-policy").unwrap(),
            "default-src 'self'; img-src 'self' https://cdn.example.com;"
        );
        assert_eq!(
            response.headers().get("x-content-type-options").unwrap(),
            "nosniff"
        );
    }

    #[test]
    fn in_process_rate_limiter_counts_within_the_window_and_resets_afterwards() {
        let limiter = InProcessRateLimiter::new(8);
        let start = Instant::now();
        let window = Duration::from_secs(60);
        assert_eq!(limiter.increment("k", window, start), Some(1));
        assert_eq!(limiter.increment("k", window, start), Some(2));
        assert_eq!(
            limiter.increment("k", window, start + Duration::from_secs(30)),
            Some(3)
        );
        assert_eq!(
            limiter.increment("k", window, start + Duration::from_secs(61)),
            Some(1)
        );
        assert_eq!(limiter.len(), 1);
    }

    #[test]
    fn in_process_rate_limiter_is_bounded_and_fails_closed_when_full() {
        let limiter = InProcessRateLimiter::new(2);
        let start = Instant::now();
        let window = Duration::from_secs(60);
        assert_eq!(limiter.increment("k1", window, start), Some(1));
        assert_eq!(limiter.increment("k2", window, start), Some(1));
        assert_eq!(limiter.increment("k3", window, start), None);
        assert_eq!(limiter.len(), 2);
        assert_eq!(
            limiter.increment("k3", window, start + Duration::from_secs(60)),
            Some(1)
        );
        assert_eq!(limiter.len(), 1);
    }

    #[test]
    fn fallback_rate_limit_honours_the_configured_limit() {
        let limiter = InProcessRateLimiter::new(8);
        let settings = RateLimitSettings {
            login: 2,
            otp_send: 5,
            otp_verify: 30,
            saml: RateLimitSettings::default().saml,
        };
        let now = Instant::now();
        let key =
            rate_limit_counter_key(RateLimitBucket::Login, PUBLIC_SECRET_PATH, "203.0.113.10");
        assert!(evaluate_fallback_rate_limit(
            &limiter,
            &settings,
            RateLimitBucket::Login,
            &key,
            now
        ));
        assert!(evaluate_fallback_rate_limit(
            &limiter,
            &settings,
            RateLimitBucket::Login,
            &key,
            now
        ));
        assert!(!evaluate_fallback_rate_limit(
            &limiter,
            &settings,
            RateLimitBucket::Login,
            &key,
            now
        ));
    }

    #[test]
    fn classifies_public_secret_requests_under_the_login_bucket_with_a_distinct_key() {
        assert_eq!(
            classify_auth_rate_limit("GET", PUBLIC_SECRET_PATH, None),
            Some(RateLimitBucket::Login)
        );
        assert_eq!(
            classify_auth_rate_limit("POST", PUBLIC_SECRET_PATH, None),
            None
        );
        assert_eq!(
            rate_limit_counter_key(RateLimitBucket::Login, PUBLIC_SECRET_PATH, "10.0.0.1"),
            "brainid:rate_limit:public_secret:10.0.0.1"
        );
        assert_eq!(
            rate_limit_counter_key(
                RateLimitBucket::Login,
                "/apis/brainid.tolim.cn/v1/login",
                "10.0.0.1"
            ),
            "brainid:rate_limit:login:10.0.0.1"
        );
    }

    #[tokio::test]
    async fn token_grant_type_is_read_from_a_bounded_prefix_and_the_body_is_replayed() {
        let mut body_bytes = b"padding=".to_vec();
        body_bytes.extend(vec![b'a'; 8 * 1024]);
        body_bytes.extend_from_slice(b"&grant_type=password");
        let original = Bytes::from(body_bytes);
        let (grant_type, replay) =
            read_bounded_token_grant_type(Body::from(original.clone())).await;
        assert_eq!(grant_type.as_deref(), Some("password"));
        let replayed = axum::body::to_bytes(replay, 64 * 1024).await.unwrap();
        assert_eq!(replayed, original);

        let mut padded_after = b"grant_type=refresh_token&pad=".to_vec();
        padded_after.extend(vec![b'b'; 8 * 1024]);
        let original = Bytes::from(padded_after);
        let (grant_type, replay) =
            read_bounded_token_grant_type(Body::from(original.clone())).await;
        assert_eq!(grant_type.as_deref(), Some("refresh_token"));
        let replayed = axum::body::to_bytes(replay, 64 * 1024).await.unwrap();
        assert_eq!(replayed, original);

        let mut hidden = b"pad=".to_vec();
        hidden.extend(vec![b'c'; 8 * 1024]);
        hidden.extend_from_slice(b"&grant_type=refresh_token");
        let (grant_type, replay) =
            read_bounded_token_grant_type(Body::from(Bytes::from(hidden))).await;
        assert_eq!(grant_type.as_deref(), Some("password"));
        let replayed = axum::body::to_bytes(replay, 64 * 1024).await.unwrap();
        assert!(replayed.len() > 8 * 1024);

        let (grant_type, replay) =
            read_bounded_token_grant_type(Body::from("grant_type=authorization_code")).await;
        assert_eq!(grant_type.as_deref(), Some("authorization_code"));
        let replayed = axum::body::to_bytes(replay, 1024).await.unwrap();
        assert_eq!(replayed.as_ref(), b"grant_type=authorization_code");

        let (grant_type, _) = read_bounded_token_grant_type(Body::from("client_id=uc")).await;
        assert_eq!(grant_type, None);
    }

    #[test]
    fn logout_request_kind_confirms_plain_get_and_keeps_protocol_logout() {
        assert_eq!(
            logout_request_kind(&Method::GET, false),
            LogoutRequestKind::Confirmation
        );
        assert_eq!(
            logout_request_kind(&Method::POST, false),
            LogoutRequestKind::SessionLogout
        );
        assert_eq!(
            logout_request_kind(&Method::GET, true),
            LogoutRequestKind::ProtocolOidc
        );
        assert_eq!(
            logout_request_kind(&Method::POST, true),
            LogoutRequestKind::ProtocolOidc
        );
    }

    #[test]
    fn logout_confirmation_page_requires_a_csrf_cookie_and_renders_a_post_form() {
        let uri: Uri = "/connect/logout?lc=1".parse().unwrap();
        let mut headers = HeaderMap::new();
        let redirect = logout_confirmation_page(&uri, &headers);
        assert_eq!(redirect.status(), StatusCode::FOUND);
        assert_eq!(
            redirect.headers().get(header::LOCATION).unwrap(),
            "/connect/logout?lc=1"
        );
        headers.insert(
            header::COOKIE,
            HeaderValue::from_str(&format!("{}=csrf-token", web::CSRF_COOKIE_NAME)).unwrap(),
        );
        let page = logout_confirmation_page(&uri, &headers);
        assert_eq!(page.status(), StatusCode::OK);
    }

    #[test]
    fn attach_client_ip_replaces_any_client_supplied_header() {
        let mut request = Request::builder()
            .header(CLIENT_IP_HEADER, "192.0.2.1")
            .body(Body::empty())
            .unwrap();
        apply_client_ip(&mut request, "203.0.113.10".to_string());
        assert_eq!(
            request.headers().get(CLIENT_IP_HEADER).unwrap(),
            "203.0.113.10"
        );
        assert_eq!(
            request
                .extensions()
                .get::<LoginClientIp>()
                .map(|ip| ip.0.as_str()),
            Some("203.0.113.10")
        );
    }

    #[test]
    fn builds_the_client_ip_resolver_and_rejects_invalid_trusted_proxy_cidrs() {
        let resolver = build_client_ip_resolver(vec!["10.0.0.0/8".to_string()]).unwrap();
        assert_eq!(
            resolver.resolve("127.0.0.1", &["203.0.113.10, 10.2.3.4"]),
            "203.0.113.10"
        );
        let error = build_client_ip_resolver(vec!["not-a-cidr".to_string()]).unwrap_err();
        assert!(error.to_string().contains("not-a-cidr"));
    }

    #[test]
    fn has_remember_me_cookie_detects_only_the_remember_me_cookie() {
        let mut headers = HeaderMap::new();
        assert!(!has_remember_me_cookie(&headers));
        headers.insert(
            header::COOKIE,
            HeaderValue::from_str(&format!("{REMEMBER_ME_COOKIE_NAME}=value")).unwrap(),
        );
        assert!(has_remember_me_cookie(&headers));
    }

    #[tokio::test]
    async fn logout_post_requires_csrf_unless_it_carries_an_id_token_hint() {
        use axum::Router;
        use axum::http::Request as HttpRequest;
        use tower::ServiceExt;

        async fn logout_endpoint() -> StatusCode {
            StatusCode::OK
        }
        async fn protect(request: Request, next: Next) -> Response {
            brainid_core::csrf::enforce_in_scope(
                request,
                next,
                csrf_ignored,
                brainid_core::csrf::CsrfFailureMode::Forbidden,
                |path| {
                    web::is_api_path(path) || path.starts_with("/connect/") || path == "/connect"
                },
            )
            .await
        }
        let app = Router::new()
            .route("/connect/logout", post(logout_endpoint))
            .layer(middleware::from_fn(protect));
        let denied = app
            .clone()
            .oneshot(
                HttpRequest::builder()
                    .method("POST")
                    .uri("/connect/logout")
                    .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                    .body(Body::from(""))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(denied.status(), StatusCode::FORBIDDEN);
        let allowed = app
            .oneshot(
                HttpRequest::builder()
                    .method("POST")
                    .uri("/connect/logout")
                    .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                    .header(
                        header::COOKIE,
                        format!("{}=csrf-token", web::CSRF_COOKIE_NAME),
                    )
                    .header(brainid_core::csrf::CSRF_HEADER_NAME, "csrf-token")
                    .body(Body::from(""))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(allowed.status(), StatusCode::OK);
    }

    #[test]
    fn session_validity_reads_the_snapshot_and_defaults_for_invalid_values() {
        let configured = SnapshotSettings::new(HashMap::from([(
            SECURITY_BASIC_SESSION_VALID_TIME.to_string(),
            "600".to_string(),
        )]));
        assert_eq!(session_validity_seconds(&configured), 600);
        let invalid = SnapshotSettings::new(HashMap::from([(
            SECURITY_BASIC_SESSION_VALID_TIME.to_string(),
            "10".to_string(),
        )]));
        let default_seconds = default_security_setting_value(SECURITY_BASIC_SESSION_VALID_TIME)
            .and_then(|value| value.parse::<i64>().ok())
            .unwrap();
        assert_eq!(session_validity_seconds(&invalid), default_seconds);
        assert_eq!(
            session_validity_seconds(&SnapshotSettings::new(HashMap::new())),
            default_seconds
        );
    }

    #[tokio::test]
    async fn login_continue_replays_post_saved_redirect_via_form_and_get_via_302() {
        let post_saved = SavedRedirect {
            action: Some("/connect/demo/saml/sso".to_string()),
            raw_query: None,
            method: "POST".to_string(),
            parameters: vec![
                brainid_support::security::savedredirect::Parameter::new(
                    "SAMLRequest",
                    "PHNhbWw6QXV0aG5SZXF1ZXN0Lz4=",
                ),
                brainid_support::security::savedredirect::Parameter::new("RelayState", "relay-1"),
            ],
        };
        let post_response =
            continue_login_response(Some(&post_saved), "csrf-raw", "https://uc.example.com");
        assert_eq!(post_response.status(), StatusCode::OK);
        let bytes = axum::body::to_bytes(post_response.into_body(), 64 * 1024)
            .await
            .unwrap();
        let html = String::from_utf8(bytes.to_vec()).unwrap();
        assert!(html.contains("<form"), "{html}");
        assert!(html.contains("method=\"post\""), "{html}");
        assert!(html.contains("action=\"/connect/demo/saml/sso\""), "{html}");
        assert!(html.contains("name=\"SAMLRequest\""), "{html}");
        assert!(html.contains("PHNhbWw6QXV0aG5SZXF1ZXN0Lz4="), "{html}");

        let get_saved = SavedRedirect {
            action: Some("/connect/demo/cas/login".to_string()),
            raw_query: Some("service=https%3A%2F%2Fapp.example.com%2Flogin".to_string()),
            method: "GET".to_string(),
            parameters: Vec::new(),
        };
        let get_response =
            continue_login_response(Some(&get_saved), "csrf-raw", "https://uc.example.com");
        assert_eq!(get_response.status(), StatusCode::FOUND);
    }

    #[tokio::test]
    async fn remember_me_cookie_restores_a_live_bd_token_remember_session() {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return;
        };
        let client = redis::Client::open(url).expect("redis url");
        let connection = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection");
        let store = RedisSessionStore::new(connection);
        let session_id = uuid::Uuid::new_v4().to_string();
        let authentication = json!({
            "authenticated": true,
            "userId": "user-1",
            "username": "alice",
            "rememberMe": true,
        });
        brainid_auth::ports::SessionAttributes::set(
            &store,
            &session_id,
            SESSION_AUTHENTICATION_ATTRIBUTE,
            authentication,
        )
        .await
        .expect("set auth attribute");
        store
            .establish_login(
                &session_id,
                "user-1",
                Some(json!({"username": "alice", "rememberMe": true})),
            )
            .await
            .expect("establish login");
        store
            .renew_session_timeout(&session_id, 3600)
            .await
            .expect("renew");
        let users = FakeRememberMeUsers {
            user: Some(brainid_communal::entity::account::UserEntity {
                base: brainid_support::repository::base::BaseEntity {
                    id: Some("user-1".into()),
                    ..Default::default()
                },
                username: Some("alice".into()),
                ..Default::default()
            }),
            lookups: Mutex::new(Vec::new()),
        };
        let outcome = resolve_remember_me_token(&store, &users, &remember_me_headers(&session_id))
            .await
            .expect("token outcome");
        match outcome {
            RememberMeOutcome::Valid {
                session_id: Some(restored),
                username,
                ..
            } => {
                assert_eq!(restored, session_id);
                assert_eq!(username, "alice");
            }
            _ => panic!("expected token-based remember-me session"),
        }
        assert_eq!(users.lookups.lock().unwrap().as_slice(), ["alice"]);

        let non_remember = uuid::Uuid::new_v4().to_string();
        brainid_auth::ports::SessionAttributes::set(
            &store,
            &non_remember,
            SESSION_AUTHENTICATION_ATTRIBUTE,
            json!({"authenticated": true, "userId": "user-1", "username": "alice", "rememberMe": false}),
        )
        .await
        .expect("set non remember auth");
        store
            .establish_login(&non_remember, "user-1", Some(json!({"username": "alice"})))
            .await
            .expect("non remember login");
        let outcome =
            resolve_remember_me_token(&store, &users, &remember_me_headers(&non_remember)).await;
        assert!(matches!(outcome, Some(RememberMeOutcome::Invalid)));

        let outcome =
            resolve_remember_me_token(&store, &users, &remember_me_headers("not-a-session-token"))
                .await;
        assert!(outcome.is_none());

        store
            .delete_session(&session_id)
            .await
            .expect("cleanup session");
        store
            .delete_session(&non_remember)
            .await
            .expect("cleanup non-remember session");
    }

    #[tokio::test]
    async fn clearing_login_secrets_removes_both_session_attributes() {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return;
        };
        let client = redis::Client::open(url).expect("redis url");
        let connection = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection");
        let store = RedisSessionStore::new(connection);
        let session_id = uuid::Uuid::new_v4().to_string();
        for attribute in [LOGIN_SECRET_ATTRIBUTE, LOGIN_SECRET_ALIAS_ATTRIBUTE] {
            brainid_auth::ports::SessionAttributes::set(
                &store,
                &session_id,
                attribute,
                Value::String("secret".to_string()),
            )
            .await
            .expect("set login secret attribute");
        }
        clear_login_secret_attributes(&store, &session_id).await;
        for attribute in [LOGIN_SECRET_ATTRIBUTE, LOGIN_SECRET_ALIAS_ATTRIBUTE] {
            assert!(
                brainid_auth::ports::SessionAttributes::get(&store, &session_id, attribute)
                    .await
                    .expect("read login secret attribute")
                    .is_none()
            );
        }
        store
            .delete_session(&session_id)
            .await
            .expect("cleanup session");
    }
}

#[cfg(test)]
mod session_expired_tests {
    use super::*;

    #[tokio::test]
    async fn session_expired_response_uses_the_legacy_ex000203_envelope_and_401() {
        let response = session_expired_response();
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        let bytes = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let body: Value = serde_json::from_slice(&bytes).unwrap();
        assert_eq!(body["status"], "EX000203");
        assert_eq!(body["success"], false);
        assert!(body.as_object().unwrap().contains_key("result"));
        assert!(body["result"].is_null());
        assert_eq!(body["message"], Messages::get0("error.status.ex000203"));
    }
}

#[cfg(test)]
mod mfa_regression_tests {
    use std::sync::Mutex;

    use axum::body::Body;
    use axum::http::Request as HttpRequest;
    use brainid_audit::elasticsearch::ElasticsearchAuditClient;
    use brainid_communal::enums::MessageNoticeChannel;
    use brainid_communal::enums::authn::{
        AuthenticationPolicyEffect, AuthenticationPolicyRegionScope, AuthenticationPolicyTimeScope,
        AuthenticationPolicyUserScope,
    };
    use brainid_core::setting::security_setting_constants::SECURITY_MFA_CONFIG;
    use brainid_protocol_oidc::client::{InMemoryRegisteredClientRepository, OidcClientConfig};
    use brainid_protocol_oidc::error::OidcError;
    use brainid_protocol_oidc::principal::{SessionInformation, SessionRegistry, UserPrincipal};
    use brainid_protocol_oidc::services::{
        InMemoryAuthorizationConsentService, InMemoryAuthorizationService, MemoryKeyValueStore,
    };
    use sqlx::postgres::PgPoolOptions;
    use tower::ServiceExt;

    use brainid_auth::oidc_app::{AppAccessChecker, AppOidcConfigStore};
    use brainid_auth::oidc_http::SessionAuthentication;
    use brainid_auth::ports::SessionAttributes;

    use super::*;

    const TEST_OTP_CODE: &str = "246810";
    const TEST_REDIS_URL: &str = "redis://127.0.0.1:6379/15";

    #[derive(Default)]
    struct RecordingOtp {
        sends: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl OtpPort for RecordingOtp {
        async fn send_otp(
            &self,
            recipient: &str,
            _otp_type: &str,
            _channel: MessageNoticeChannel,
        ) -> Result<(), BrainIdException> {
            self.sends.lock().unwrap().push(recipient.to_string());
            Ok(())
        }

        async fn check_otp(
            &self,
            _otp_type: &str,
            _channel: MessageNoticeChannel,
            _recipient: &str,
            code: &str,
        ) -> Result<bool, BrainIdException> {
            Ok(code == TEST_OTP_CODE)
        }
    }

    struct StubSessions;

    #[async_trait]
    impl OidcSessions for StubSessions {
        async fn authentication(
            &self,
            _session_id: &str,
        ) -> Result<Option<SessionAuthentication>, BrainIdException> {
            Ok(None)
        }

        async fn save_saved_request(
            &self,
            _session_id: &str,
            _saved: &SavedRedirect,
        ) -> Result<(), BrainIdException> {
            Ok(())
        }

        async fn remove_saved_request(&self, _session_id: &str) -> Result<(), BrainIdException> {
            Ok(())
        }

        async fn remove_session(&self, _session_id: &str) -> Result<(), BrainIdException> {
            Ok(())
        }

        async fn touch_last_access(&self, _session_id: &str) -> Result<(), BrainIdException> {
            Ok(())
        }
    }

    struct StubUsers;

    #[async_trait]
    impl OidcUserLookup for StubUsers {
        async fn find_user_principal(
            &self,
            _user_id: &str,
        ) -> Result<Option<UserPrincipal>, BrainIdException> {
            Ok(None)
        }
    }

    struct StubRegistry;

    impl SessionRegistry for StubRegistry {
        fn get_all_sessions(
            &self,
            _principal: &str,
            _include_expired: bool,
        ) -> Result<Vec<SessionInformation>, OidcError> {
            Ok(Vec::new())
        }
    }

    struct StubExchangeLock;

    impl ExchangeLock for StubExchangeLock {
        fn try_lock(
            &self,
            _key: &str,
            _ttl: chrono::Duration,
        ) -> Result<Option<String>, OidcError> {
            Ok(None)
        }

        fn unlock(&self, _key: &str, _lease_token: &str) -> Result<(), OidcError> {
            Ok(())
        }
    }

    struct StubConfigStore;

    #[async_trait]
    impl AppOidcConfigStore for StubConfigStore {
        async fn find_by_app_code(
            &self,
            _app_code: &str,
        ) -> Result<Option<OidcClientConfig>, BrainIdException> {
            Ok(None)
        }

        async fn is_enabled(&self, _app_code: &str) -> Result<bool, BrainIdException> {
            Ok(false)
        }
    }

    struct StubAppAccess;

    #[async_trait]
    impl AppAccessChecker for StubAppAccess {
        async fn can_access(
            &self,
            _app_code: &str,
            _user_id: &str,
        ) -> Result<bool, BrainIdException> {
            Ok(true)
        }
    }

    fn build_test_app_state(
        pool: PgPool,
        redis: redis::aio::ConnectionManager,
        otp: Arc<RecordingOtp>,
        audit: AuditRuntime,
    ) -> AppState {
        let oidc = OidcState {
            auth_login_url: "https://auth.example.com/login".into(),
            issuer: "https://auth.example.com".into(),
            jwk_source: Arc::new(InternalJwkSource::new(
                Arc::new(RedisKvStore::new(redis.clone())),
                CACHE_PREFIX,
            )),
            clients: Arc::new(InMemoryRegisteredClientRepository::new()),
            authorizations: Arc::new(InMemoryAuthorizationService::new()),
            consents: Arc::new(InMemoryAuthorizationConsentService::new()),
            exchange_lock: Arc::new(StubExchangeLock),
            session_registry: Arc::new(StubRegistry),
            sessions: Arc::new(StubSessions),
            users: Arc::new(StubUsers),
            back_channel_logout: None,
            session_revoked: None,
            authorization_endpoint: "https://auth.example.com/oauth2/authorize".into(),
            password_authenticator: None,
            app_access: None,
            device_authorizations: None,
            device_verification_uri: "https://auth.example.com/oauth2/device_verification".into(),
            app_scoped: false,
            id_token_time_to_live: None,
            app_config: None,
            pool: Some(pool.clone()),
            redis: Some(redis.clone()),
            auth_public_base_url: "https://auth.example.com".into(),
            unified_consent: None,
            audit: Some(audit.clone()),
        };
        let app_oidc: AppOidcState = Arc::new(AppOidcShared {
            public_base_url: "https://auth.example.com".into(),
            auth_login_url: "https://auth.example.com/login".into(),
            configs: Arc::new(StubConfigStore),
            app_access: Arc::new(StubAppAccess),
            clients: Arc::new(InMemoryRegisteredClientRepository::new()),
            value_store: Arc::new(MemoryKeyValueStore::new()),
            consents: Arc::new(InMemoryAuthorizationConsentService::new()),
            consent: Arc::new(brainid_protocol_hosting::consent::MemoryConsentService::new()),
            sessions: Arc::new(StubSessions),
            users: Arc::new(StubUsers),
            session_registry: Arc::new(StubRegistry),
            exchange_lock: Arc::new(StubExchangeLock),
            password_authenticator: None,
            device_authorizations: None,
            back_channel_logout: None,
            session_revoked: None,
            redis: Some(redis.clone()),
            pool: Some(pool.clone()),
            audit: Some(audit.clone()),
        });
        let protocol = brainid_protocol_hosting::AppState {
            pool: pool.clone(),
            redis: redis.clone(),
            saml_replay: Arc::new(
                brainid_protocol_hosting::saml_hosting::RedisSamlReplayCache::new(
                    TEST_REDIS_URL.to_string(),
                ),
            ),
            oidc_client: brainid_protocol_hosting::oidc_client::OidcClientState::new(Arc::new(
                brainid_protocol_hosting::oidc_client::RedisOidcClientStore::new(redis.clone()),
            )),
            rabbitmq: None,
            audit: audit.clone(),
            protocol_session_limiter: Arc::new(
                brainid_protocol_hosting::protocol_support::AnonymousSessionLimiter::new(
                    redis.clone(),
                ),
            ),
            consent: Arc::new(brainid_protocol_hosting::consent::MemoryConsentService::new()),
        };
        AppState {
            pool,
            audit,
            redis,
            server: ServerProperties::default(),
            settings: Arc::new(SnapshotSettings::new(HashMap::new())),
            otp,
            rate_limits: RateLimitSettings::default(),
            rate_limit_fallback: Arc::new(InProcessRateLimiter::new(
                RATE_LIMIT_FALLBACK_MAX_ENTRIES,
            )),
            client_ip: ClientIpResolver::without_configured_proxies(),
            oidc,
            app_oidc,
            remember_me_key: Some("test-remember-me-key".to_string()),
            rabbitmq: None,
            protocol,
        }
    }

    struct MfaFixture {
        state: AppState,
        admin_pool: PgPool,
        schema: String,
        user_id: String,
        username: String,
        email: String,
        phone: String,
        otp: Arc<RecordingOtp>,
        session_ids: Mutex<Vec<String>>,
    }

    impl MfaFixture {
        fn router(&self, path: &str, endpoint: axum::routing::MethodRouter<AppState>) -> Router {
            Router::new()
                .route(path, endpoint)
                .layer(middleware::from_fn_with_state(
                    self.state.clone(),
                    attach_client_ip,
                ))
                .with_state(self.state.clone())
        }

        async fn start_challenge(
            &self,
            session_id: &str,
            allowed: &[MfaMethod],
        ) -> brainid_auth::mfa::MfaChallengeState {
            self.track_session(session_id);
            build_mfa_service(&self.state)
                .start_challenge_with_allowed_methods(
                    session_id,
                    &MfaAuthenticationSnapshot::new(
                        &self.user_id,
                        &self.username,
                        Some("username_password"),
                    ),
                    false,
                    allowed,
                    Utc::now(),
                )
                .await
                .expect("start mfa challenge")
        }

        fn track_session(&self, session_id: &str) {
            let mut ids = self.session_ids.lock().unwrap();
            if !ids.iter().any(|id| id == session_id) {
                ids.push(session_id.to_string());
            }
        }

        async fn session_auth_attribute(&self, session_id: &str) -> Option<Value> {
            let store = RedisSessionStore::new(self.state.redis.clone());
            SessionAttributes::get(&store, session_id, SESSION_AUTHENTICATION_ATTRIBUTE)
                .await
                .expect("read session auth attribute")
        }

        async fn audit_statuses(&self) -> Vec<String> {
            self.state.audit.drain().await;
            sqlx::query_as::<_, (String,)>("SELECT event_status FROM brainid_audit")
                .fetch_all(&self.state.pool)
                .await
                .expect("query isolated audit rows")
                .into_iter()
                .map(|(status,)| status)
                .collect()
        }

        async fn cleanup(self) {
            self.state.audit.drain().await;
            sqlx::query(&format!(
                "DROP SCHEMA IF EXISTS \"{}\" CASCADE",
                self.schema
            ))
            .execute(&self.admin_pool)
            .await
            .expect("drop isolated test schema");
            self.admin_pool.close().await;
            self.state.pool.close().await;

            let mut redis = self.state.redis.clone();
            let mut markers = vec![self.user_id, self.username];
            markers.extend(self.session_ids.lock().unwrap().iter().cloned());
            for marker in markers {
                loop {
                    let mut cursor: u64 = 0;
                    let mut matched = Vec::new();
                    loop {
                        let (next, keys): (u64, Vec<String>) = redis::cmd("SCAN")
                            .arg(cursor)
                            .arg("MATCH")
                            .arg(format!("*{marker}*"))
                            .arg("COUNT")
                            .arg(200)
                            .query_async(&mut redis)
                            .await
                            .expect("scan test redis db");
                        matched.extend(keys);
                        cursor = next;
                        if cursor == 0 {
                            break;
                        }
                    }
                    if matched.is_empty() {
                        break;
                    }
                    matched.sort();
                    matched.dedup();
                    for chunk in matched.chunks(100) {
                        redis::cmd("DEL")
                            .arg(chunk)
                            .query_async::<i64>(&mut redis)
                            .await
                            .expect("delete test redis keys");
                    }
                }
            }
        }
    }

    async fn fixture() -> Option<MfaFixture> {
        let url = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())?;
        let admin_pool = PgPoolOptions::new()
            .max_connections(1)
            .connect(&url)
            .await
            .expect("connect to postgres for mfa tests");
        let schema = format!("brainid_mfa_test_{}", uuid::Uuid::new_v4().simple());
        sqlx::query(&format!("CREATE SCHEMA \"{schema}\""))
            .execute(&admin_pool)
            .await
            .expect("create isolated test schema");

        let pg_options: sqlx::postgres::PgConnectOptions = url.parse().expect("valid postgres url");
        let pool = PgPoolOptions::new()
            .max_connections(4)
            .connect_with(pg_options.options([("search_path", format!("{schema},public"))]))
            .await
            .expect("connect to isolated schema pool");

        for table in [
            "brainid_user",
            "brainid_setting",
            "brainid_authentication_policies",
            "brainid_authentication_policy_subjects",
            "brainid_authentication_policy_regions",
            "brainid_user_mfa_credentials",
            "brainid_audit",
        ] {
            sqlx::query(&format!(
                "CREATE TABLE \"{schema}\".{table} (LIKE public.{table} INCLUDING DEFAULTS)"
            ))
            .execute(&pool)
            .await
            .expect("clone table structure into isolated schema");
        }

        sqlx::query(
            "INSERT INTO brainid_setting (id_, name_, value_, create_by, update_by) VALUES ($1, $2, 'SMS,EMAIL,OTP', 'test', 'test')",
        )
        .bind(format!("ms-{}", uuid::Uuid::new_v4().simple()))
        .bind(SECURITY_MFA_CONFIG)
        .execute(&pool)
        .await
        .expect("seed isolated mfa setting");

        let user_id = format!("mu-{}", uuid::Uuid::new_v4().simple());
        let username = format!("mfa-{}", uuid::Uuid::new_v4().simple());
        let suffix = uuid::Uuid::new_v4().simple().to_string();
        let email = format!("m{}@example.com", &suffix[..16]);
        let phone = format!(
            "138{:08}",
            u32::from_str_radix(&suffix[..7], 16).unwrap() % 100_000_000
        );
        sqlx::query(
            "INSERT INTO brainid_user (id_, username_, password_, email_, phone_, phone_area_code, data_origin, status_, need_change_password, create_by, update_by, user_type) VALUES ($1, $2, 'hash', $3, $4, '86', 'manual', 'enabled', false, 'test', 'test', 'user')",
        )
        .bind(&user_id)
        .bind(&username)
        .bind(&email)
        .bind(&phone)
        .execute(&pool)
        .await
        .expect("insert isolated test user");

        let client = redis::Client::open(TEST_REDIS_URL).expect("valid redis url");
        let redis = redis::aio::ConnectionManager::new(client)
            .await
            .expect("connect to redis db 15");
        let otp = Arc::new(RecordingOtp::default());
        let audit = AuditRuntime::new(
            pool.clone(),
            ElasticsearchAuditClient::new("http://127.0.0.1:1"),
        );
        let state = build_test_app_state(pool, redis, otp.clone(), audit);

        Some(MfaFixture {
            state,
            admin_pool,
            schema,
            user_id,
            username,
            email,
            phone,
            otp,
            session_ids: Mutex::new(Vec::new()),
        })
    }

    async fn insert_policy(
        pool: &PgPool,
        policy_id: &str,
        effect: AuthenticationPolicyEffect,
        require_mfa: bool,
        mfa_methods: &str,
        priority: i32,
    ) {
        sqlx::query(
            "INSERT INTO brainid_authentication_policies (id_, name_, priority_, effect_, user_scope, time_scope, region_scope, require_mfa, mfa_methods, is_enabled, create_by, update_by) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, TRUE, 'test', 'test')",
        )
        .bind(policy_id)
        .bind(policy_id)
        .bind(priority)
        .bind(effect.code_str())
        .bind(AuthenticationPolicyUserScope::AllUsers.code_str())
        .bind(AuthenticationPolicyTimeScope::Unlimited.code_str())
        .bind(AuthenticationPolicyRegionScope::Unlimited.code_str())
        .bind(require_mfa)
        .bind(mfa_methods)
        .execute(pool)
        .await
        .expect("insert isolated policy");
    }

    fn session_cookie_header(session_id: &str) -> String {
        format!(
            "{}={}",
            web::SESSION_COOKIE_NAME,
            web::session_cookie_value(session_id)
        )
    }

    async fn post_form(app: &Router, uri: &str, session_id: &str, form_body: &str) -> Response {
        let mut request = HttpRequest::builder()
            .method("POST")
            .uri(uri)
            .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
            .header(header::COOKIE, session_cookie_header(session_id))
            .header(header::USER_AGENT, "mfa-regression-agent")
            .body(Body::from(form_body.to_string()))
            .unwrap();
        request
            .extensions_mut()
            .insert(ConnectInfo(SocketAddr::from(([127, 0, 0, 1], 43123))));
        app.clone().oneshot(request).await.unwrap()
    }

    async fn response_json(response: Response) -> (StatusCode, Value, Option<String>) {
        let status = response.status();
        let rotated = response
            .extensions()
            .get::<SessionCookie>()
            .map(|cookie| cookie.0.clone());
        let bytes = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let body: Value = serde_json::from_slice(&bytes).unwrap_or(Value::Null);
        (status, body, rotated)
    }

    #[tokio::test]
    async fn mfa_send_code_accepts_form_body_and_query_method() {
        let Some(fixture) = fixture().await else {
            return;
        };
        let session_id = uuid::Uuid::new_v4().to_string();
        fixture
            .start_challenge(&session_id, &[MfaMethod::Sms, MfaMethod::Email])
            .await;
        let app = fixture.router("/login/mfa/send", post(mfa_send_code));

        let (status, body, _) =
            response_json(post_form(&app, "/login/mfa/send", &session_id, "method=EMAIL").await)
                .await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(body["success"], true);
        assert_eq!(
            fixture.otp.sends.lock().unwrap().as_slice(),
            std::slice::from_ref(&fixture.email)
        );

        let (status, body, _) =
            response_json(post_form(&app, "/login/mfa/send?method=SMS", &session_id, "").await)
                .await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(body["success"], true);
        assert_eq!(
            fixture.otp.sends.lock().unwrap().last().map(String::as_str),
            Some(format!("+86{}", fixture.phone).as_str())
        );

        let (status, body, _) =
            response_json(post_form(&app, "/login/mfa/send", &session_id, "").await).await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.mfa.method_not_allowed")
        );

        let (status, _, _) = response_json(
            post_form(
                &app,
                "/login/mfa/send?method=EMAIL",
                &session_id,
                "method=SMS",
            )
            .await,
        )
        .await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(
            fixture.otp.sends.lock().unwrap().last().map(String::as_str),
            Some(fixture.email.as_str())
        );

        fixture.cleanup().await;
    }

    #[tokio::test]
    async fn mfa_verify_accepts_form_body_and_query_and_establishes_session() {
        let Some(fixture) = fixture().await else {
            return;
        };
        let app = fixture.router("/login/mfa/verify", post(mfa_verify));

        let form_session = uuid::Uuid::new_v4().to_string();
        fixture
            .start_challenge(&form_session, &[MfaMethod::Email, MfaMethod::Otp])
            .await;
        let (status, body, _) = response_json(
            post_form(&app, "/login/mfa/verify", &form_session, "method=EMAIL").await,
        )
        .await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.mfa.code_invalid")
        );

        let otp_session = uuid::Uuid::new_v4().to_string();
        fixture
            .start_challenge(&otp_session, &[MfaMethod::Otp])
            .await;
        let (status, body, _) = response_json(
            post_form(
                &app,
                "/login/mfa/verify",
                &otp_session,
                "method=OTP&code=000000",
            )
            .await,
        )
        .await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.mfa.code_invalid")
        );

        let (status, body, rotated) = response_json(
            post_form(
                &app,
                "/login/mfa/verify",
                &form_session,
                &format!("method=EMAIL&code={TEST_OTP_CODE}"),
            )
            .await,
        )
        .await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(body["success"], true);
        let rotated = rotated.expect("successful mfa rotates session cookie");
        assert_ne!(rotated, form_session);
        fixture.track_session(&rotated);
        let authentication = fixture
            .session_auth_attribute(&rotated)
            .await
            .expect("rotated session holds authentication");
        assert_eq!(authentication["authenticated"], true);
        assert_eq!(authentication["userId"], fixture.user_id);

        let query_session = uuid::Uuid::new_v4().to_string();
        fixture
            .start_challenge(&query_session, &[MfaMethod::Email])
            .await;
        let (status, body, rotated) = response_json(
            post_form(
                &app,
                &format!("/login/mfa/verify?method=EMAIL&code={TEST_OTP_CODE}"),
                &query_session,
                "",
            )
            .await,
        )
        .await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(body["success"], true);
        if let Some(rotated) = rotated {
            fixture.track_session(&rotated);
        }

        fixture.cleanup().await;
    }

    #[tokio::test]
    async fn mfa_verify_denies_when_policy_changes_to_deny_during_mfa_window() {
        let Some(fixture) = fixture().await else {
            return;
        };
        let policy_id = format!("pol-{}", uuid::Uuid::new_v4().simple());
        insert_policy(
            &fixture.state.pool,
            &policy_id,
            AuthenticationPolicyEffect::Allow,
            true,
            "EMAIL",
            10,
        )
        .await;

        let snapshot =
            brainid_auth::infra::load_policy_snapshot(&fixture.state.pool, &fixture.user_id)
                .await
                .expect("load initial policy snapshot");
        let initial_decision = AuthenticationPolicyEvaluator::new(&snapshot)
            .evaluate(&fixture.user_id, None, Utc::now())
            .expect("evaluate initial policy");
        assert!(initial_decision.allowed());
        assert!(initial_decision.mfa_required());

        let session_id = uuid::Uuid::new_v4().to_string();
        fixture
            .start_challenge(&session_id, initial_decision.mfa_methods())
            .await;

        sqlx::query(
            "UPDATE brainid_authentication_policies SET effect_ = 'DENY', require_mfa = false WHERE id_ = $1",
        )
        .bind(&policy_id)
        .execute(&fixture.state.pool)
        .await
        .expect("switch policy to deny");

        let app = fixture.router("/login/mfa/verify", post(mfa_verify));
        let (status, body, rotated) = response_json(
            post_form(
                &app,
                "/login/mfa/verify",
                &session_id,
                &format!("method=EMAIL&code={TEST_OTP_CODE}"),
            )
            .await,
        )
        .await;
        assert_eq!(status, StatusCode::FORBIDDEN);
        assert_eq!(body["status"], "login_denied");
        assert_eq!(body["success"], false);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.mfa.policy_denied")
        );
        assert!(rotated.is_none());
        assert!(fixture.session_auth_attribute(&session_id).await.is_none());
        let statuses = fixture.audit_statuses().await;
        assert!(!statuses.is_empty());
        assert!(statuses.iter().all(|status| status == "fail"));

        fixture.cleanup().await;
    }

    #[tokio::test]
    async fn mfa_verify_enforces_policy_mfa_method_set_and_fails_closed_on_snapshot_error() {
        let Some(fixture) = fixture().await else {
            return;
        };
        let policy_id = format!("pol-{}", uuid::Uuid::new_v4().simple());
        insert_policy(
            &fixture.state.pool,
            &policy_id,
            AuthenticationPolicyEffect::Allow,
            true,
            "SMS,EMAIL",
            10,
        )
        .await;

        sqlx::query(
            "UPDATE brainid_authentication_policies SET mfa_methods = 'SMS' WHERE id_ = $1",
        )
        .bind(&policy_id)
        .execute(&fixture.state.pool)
        .await
        .expect("narrow policy mfa methods to SMS");

        let app = fixture.router("/login/mfa/verify", post(mfa_verify));
        let email_session = uuid::Uuid::new_v4().to_string();
        fixture
            .start_challenge(&email_session, &[MfaMethod::Sms, MfaMethod::Email])
            .await;
        let (status, body, rotated) = response_json(
            post_form(
                &app,
                "/login/mfa/verify",
                &email_session,
                &format!("method=EMAIL&code={TEST_OTP_CODE}"),
            )
            .await,
        )
        .await;
        assert_eq!(status, StatusCode::FORBIDDEN);
        assert_eq!(body["status"], "login_denied");
        assert!(rotated.is_none());
        assert!(
            fixture
                .session_auth_attribute(&email_session)
                .await
                .is_none()
        );

        let sms_session = uuid::Uuid::new_v4().to_string();
        fixture
            .start_challenge(&sms_session, &[MfaMethod::Sms, MfaMethod::Email])
            .await;
        let (status, body, rotated) = response_json(
            post_form(
                &app,
                "/login/mfa/verify",
                &sms_session,
                &format!("method=SMS&code={TEST_OTP_CODE}"),
            )
            .await,
        )
        .await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(body["success"], true);
        assert!(rotated.is_some());
        if let Some(rotated) = rotated {
            fixture.track_session(&rotated);
        }

        let broken_pool = PgPoolOptions::new()
            .max_connections(1)
            .acquire_timeout(Duration::from_millis(300))
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .expect("lazy pool to closed port");
        let broken_state = AppState {
            pool: broken_pool,
            ..fixture.state.clone()
        };
        let error =
            evaluate_authentication_policy(&broken_state, &fixture.user_id, Some("127.0.0.1"))
                .await
                .expect_err("policy snapshot load error must fail closed");
        assert_eq!(error.http_status(), 500);
        assert_eq!(
            exception_response(&error).status(),
            StatusCode::INTERNAL_SERVER_ERROR
        );

        fixture.cleanup().await;
    }

    #[tokio::test]
    async fn mfa_challenge_clears_login_secret_session_attributes() {
        let Some(fixture) = fixture().await else {
            return;
        };
        let policy_id = format!("mfa-secret-policy-{}", uuid::Uuid::new_v4().simple());
        insert_policy(
            &fixture.state.pool,
            &policy_id,
            AuthenticationPolicyEffect::Allow,
            true,
            "EMAIL",
            1,
        )
        .await;
        let session_id = uuid::Uuid::new_v4().to_string();
        fixture.track_session(&session_id);
        let store = RedisSessionStore::new(fixture.state.redis.clone());
        for attribute in [LOGIN_SECRET_ATTRIBUTE, LOGIN_SECRET_ALIAS_ATTRIBUTE] {
            SessionAttributes::set(
                &store,
                &session_id,
                attribute,
                Value::String("plaintext-login-key".to_string()),
            )
            .await
            .expect("store login secret attribute");
        }
        let user = PgUserRepository::new(fixture.state.pool.clone())
            .find_by_id(&fixture.user_id)
            .await
            .expect("load user")
            .expect("fixture user");
        let details = brainid_auth::identity::SsoUserDetails::from_user(&user, Vec::new());
        let response = complete_login(
            &fixture.state,
            LoginCompletionRequest {
                session_id: session_id.clone(),
                details,
                provider_type: "username_password".to_string(),
                remember_me: false,
                is_html: false,
                bind_redirect: false,
                bind_after_auth: false,
                client_ip: None,
                user_agent: None,
            },
        )
        .await;
        assert_ne!(response.status(), StatusCode::INTERNAL_SERVER_ERROR);
        for attribute in [LOGIN_SECRET_ATTRIBUTE, LOGIN_SECRET_ALIAS_ATTRIBUTE] {
            assert!(
                SessionAttributes::get(&store, &session_id, attribute)
                    .await
                    .expect("read login secret attribute")
                    .is_none()
            );
        }
        assert!(
            SessionAttributes::get(
                &store,
                &session_id,
                brainid_auth::mfa::CHALLENGE_SESSION_ATTRIBUTE
            )
            .await
            .expect("read challenge attribute")
            .is_some()
        );
        fixture.cleanup().await;
    }
}
