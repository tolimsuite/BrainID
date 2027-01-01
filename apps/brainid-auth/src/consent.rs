use std::sync::Arc;

use async_trait::async_trait;
use axum::extract::{FromRef, Query, State};
use axum::http::HeaderMap;
use axum::response::Response;
use axum::routing::{get, post};
use axum::{Json, Router};
use brainid_core::web;
use brainid_protocol_hosting::consent::{
    ConsentProtocol, ConsentService, FormField, PendingConsent,
};
use brainid_protocol_oidc::error::{OAuth2Error, error_codes};
use brainid_protocol_oidc::responses::authorization_error_redirect;
use brainid_support::constant::API_PATH;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use chrono::Utc;
use redis::aio::ConnectionManager;
use serde::{Deserialize, Serialize};
use sqlx::PgPool;

use crate::error::exception_response;
use crate::oidc::LogoutTokenDispatch;
use crate::oidc_app::AppAccessChecker;
use crate::ports::SessionRevocation;

#[derive(Debug, Clone)]
pub struct ConsentUser {
    pub id: String,
    pub username: String,
    pub full_name: Option<String>,
    pub nick_name: Option<String>,
    pub avatar: Option<String>,
}

#[async_trait]
pub trait ConsentUserLookup: Send + Sync {
    async fn find_active_user(
        &self,
        user_id: &str,
    ) -> Result<Option<ConsentUser>, BrainIdException>;
}

pub struct PgConsentUserLookup {
    pool: PgPool,
}

impl PgConsentUserLookup {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl ConsentUserLookup for PgConsentUserLookup {
    async fn find_active_user(
        &self,
        user_id: &str,
    ) -> Result<Option<ConsentUser>, BrainIdException> {
        let Some(user) = crate::infra::PgUserRepository::new(self.pool.clone())
            .find_by_id(user_id)
            .await?
        else {
            return Ok(None);
        };
        if user.is_disabled() || user.is_locked() {
            return Ok(None);
        }
        Ok(Some(ConsentUser {
            id: user.base.id.unwrap_or_default(),
            username: user.username.unwrap_or_default(),
            full_name: user.full_name,
            nick_name: user.nick_name,
            avatar: user.avatar,
        }))
    }
}

#[async_trait]
pub trait ConsentSessionManager: Send + Sync {
    async fn current_user_id(
        &self,
        headers: &HeaderMap,
    ) -> Result<Option<String>, BrainIdException>;

    async fn terminate_current_session(&self, headers: &HeaderMap) -> Result<(), BrainIdException>;
}

pub struct RedisConsentSessionManager {
    redis: ConnectionManager,
    pool: PgPool,
    back_channel_logout: Option<Arc<dyn LogoutTokenDispatch>>,
    rabbitmq: Option<brainid_core::message::rabbitmq::RabbitMqPublisherFactory>,
}

impl RedisConsentSessionManager {
    pub fn new(
        redis: ConnectionManager,
        pool: PgPool,
        back_channel_logout: Option<Arc<dyn LogoutTokenDispatch>>,
        rabbitmq: Option<brainid_core::message::rabbitmq::RabbitMqPublisherFactory>,
    ) -> Self {
        Self {
            redis,
            pool,
            back_channel_logout,
            rabbitmq,
        }
    }

    async fn notify_session_destroyed(&self, session_id: &str) {
        let Some(factory) = self.rabbitmq.as_ref() else {
            return;
        };
        if let Some(sender) = self.back_channel_logout.clone() {
            crate::oidc::SessionLogoutListener::new(sender, factory.message_publisher())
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
}

#[async_trait]
impl ConsentSessionManager for RedisConsentSessionManager {
    async fn current_user_id(
        &self,
        headers: &HeaderMap,
    ) -> Result<Option<String>, BrainIdException> {
        let Some(session_id) = crate::oidc_http::session_id_from_headers(headers) else {
            return Ok(None);
        };
        let store = crate::infra::RedisSessionStore::new(self.redis.clone());
        let value = crate::ports::SessionAttributes::get(
            &store,
            &session_id,
            crate::oidc_http::SESSION_AUTHENTICATION_ATTRIBUTE,
        )
        .await?;
        Ok(value.and_then(|value| {
            if value
                .get("authenticated")
                .and_then(serde_json::Value::as_bool)
                != Some(true)
            {
                return None;
            }
            value
                .get("userId")
                .and_then(serde_json::Value::as_str)
                .map(str::to_string)
        }))
    }

    async fn terminate_current_session(&self, headers: &HeaderMap) -> Result<(), BrainIdException> {
        let Some(session_id) = crate::oidc_http::session_id_from_headers(headers) else {
            return Ok(());
        };
        let store = crate::infra::RedisSessionStore::new(self.redis.clone());
        let identity = crate::ports::SessionAttributes::get(
            &store,
            &session_id,
            crate::oidc_http::SESSION_AUTHENTICATION_ATTRIBUTE,
        )
        .await
        .ok()
        .flatten()
        .as_ref()
        .and_then(crate::audit::session_auth_identity);
        store.delete_session(&session_id).await?;
        self.notify_session_destroyed(&session_id).await;
        crate::logout_notification::enqueue_logout_notifications_for_session(
            &self.pool,
            &session_id,
        )
        .await;
        if let Some(identity) = identity.as_ref() {
            let revocation = crate::session_termination::PgSessionRevocation::new(
                self.redis.clone(),
                self.back_channel_logout.clone(),
                self.rabbitmq
                    .as_ref()
                    .map(|factory| factory.session_revoked_notifier()),
                self.pool.clone(),
            );
            revocation
                .revoke_and_expire_sessions(&identity.username, None)
                .await?;
        }
        Ok(())
    }
}

#[derive(Clone)]
pub struct ConsentHttpState {
    pub consent: Arc<dyn ConsentService>,
    pub users: Arc<dyn ConsentUserLookup>,
    pub sessions: Arc<dyn ConsentSessionManager>,
    pub app_access: Arc<dyn AppAccessChecker>,
}

#[derive(Debug, Deserialize)]
pub struct ConsentInfoQuery {
    #[serde(default)]
    pub token: Option<String>,
}

#[derive(Debug, Default, Deserialize)]
pub struct ConsentTokenRequest {
    #[serde(default)]
    pub token: Option<String>,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ConsentUserResult {
    pub id: String,
    pub username: String,
    pub full_name: String,
    pub nick_name: String,
    pub avatar: String,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ConsentInfoResult {
    pub token: String,
    pub app_code: String,
    pub app_name: String,
    pub app_icon: String,
    pub protocol: String,
    pub user: ConsentUserResult,
    pub scopes: Vec<String>,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ConsentResumeForm {
    pub action: String,
    pub method: String,
    pub fields: Vec<FormField>,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ConsentApproveResult {
    pub token: String,
    pub decision: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub redirect_url: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub form: Option<ConsentResumeForm>,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ConsentDenyResult {
    pub token: String,
    pub decision: String,
    pub error_redirect_url: Option<String>,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ConsentSwitchAccountResult {
    pub login_url: String,
}

fn consent_exception(code: &str, message_key: &str, status: u16) -> BrainIdException {
    BrainIdException::detailed(code, Messages::get0(message_key), status)
}

fn request_not_found_response() -> Response {
    exception_response(&consent_exception(
        "consent_request_not_found",
        "error.auth.consent.request_not_found",
        400,
    ))
}

fn app_not_found_response() -> Response {
    exception_response(&consent_exception(
        "consent_app_not_found",
        "error.auth.consent.app_not_found",
        400,
    ))
}

fn user_not_found_response() -> Response {
    exception_response(&consent_exception(
        "consent_user_not_found",
        "error.auth.consent.user_not_found",
        400,
    ))
}

fn save_failed_response() -> Response {
    exception_response(&consent_exception(
        "consent_save_failed",
        "error.auth.consent.save_failed",
        500,
    ))
}

fn access_denied_response() -> Response {
    exception_response(&consent_exception(
        "app_access_denied",
        "error.communal.app.access_denied",
        403,
    ))
}

fn normalized_token(token: Option<String>) -> Option<String> {
    token
        .map(|value| value.trim().to_string())
        .filter(|value| !value.is_empty())
}

async fn require_session(
    state: &ConsentHttpState,
    headers: &HeaderMap,
) -> Result<String, Response> {
    match state.sessions.current_user_id(headers).await {
        Ok(Some(user_id)) => Ok(user_id),
        Ok(None) => Err(web::unauthorized_response()),
        Err(error) => Err(exception_response(&error)),
    }
}

async fn load_pending(state: &ConsentHttpState, token: &str) -> Result<PendingConsent, Response> {
    match state.consent.find_pending(token).await {
        Ok(Some(pending)) => Ok(pending),
        Ok(None) => Err(request_not_found_response()),
        Err(error) => Err(exception_response(&error)),
    }
}

pub async fn info(
    State(state): State<ConsentHttpState>,
    Query(query): Query<ConsentInfoQuery>,
    headers: HeaderMap,
) -> Response {
    let user_id = match require_session(&state, &headers).await {
        Ok(user_id) => user_id,
        Err(response) => return response,
    };
    let Some(token) = normalized_token(query.token) else {
        return request_not_found_response();
    };
    let pending = match load_pending(&state, &token).await {
        Ok(pending) => pending,
        Err(response) => return response,
    };
    if !pending.belongs_to(&user_id) {
        return request_not_found_response();
    }
    let app = match state.consent.app_info_by_id(&pending.app_id).await {
        Ok(Some(app)) => app,
        Ok(None) => return app_not_found_response(),
        Err(error) => return exception_response(&error),
    };
    if !app.enabled {
        return app_not_found_response();
    }
    let user = match state.users.find_active_user(&user_id).await {
        Ok(Some(user)) => user,
        Ok(None) => return user_not_found_response(),
        Err(error) => return exception_response(&error),
    };
    let result = ConsentInfoResult {
        token,
        app_code: app.app_code,
        app_name: app.app_name,
        app_icon: app.app_icon.unwrap_or_default(),
        protocol: pending.protocol.as_str().to_string(),
        user: ConsentUserResult {
            id: user.id,
            username: user.username,
            full_name: user.full_name.unwrap_or_default(),
            nick_name: user.nick_name.unwrap_or_default(),
            avatar: user.avatar.unwrap_or_default(),
        },
        scopes: pending.scopes,
    };
    web::json_response(&ApiRestResult::ok(result))
}

pub async fn approve(
    State(state): State<ConsentHttpState>,
    headers: HeaderMap,
    Json(request): Json<ConsentTokenRequest>,
) -> Response {
    let user_id = match require_session(&state, &headers).await {
        Ok(user_id) => user_id,
        Err(response) => return response,
    };
    let Some(token) = normalized_token(request.token) else {
        return request_not_found_response();
    };
    let pending = match load_pending(&state, &token).await {
        Ok(pending) => pending,
        Err(response) => return response,
    };
    if !pending.belongs_to(&user_id) {
        return request_not_found_response();
    }
    let app = match state.consent.app_info_by_id(&pending.app_id).await {
        Ok(Some(app)) => app,
        Ok(None) => return app_not_found_response(),
        Err(error) => return exception_response(&error),
    };
    if !app.enabled {
        return app_not_found_response();
    }
    let user = match state.users.find_active_user(&user_id).await {
        Ok(Some(user)) => user,
        Ok(None) => return user_not_found_response(),
        Err(error) => return exception_response(&error),
    };
    match state.app_access.can_access(&app.app_code, &user.id).await {
        Ok(true) => {}
        Ok(false) => return access_denied_response(),
        Err(error) => return exception_response(&error),
    }
    let pending = match state.consent.take_pending(&token).await {
        Ok(Some(pending)) => pending,
        Ok(None) => return request_not_found_response(),
        Err(error) => return exception_response(&error),
    };
    if !pending.belongs_to(&user_id) {
        return request_not_found_response();
    }
    if let Err(error) = state
        .consent
        .record_consent_for_protocol(&pending.app_id, &user.id, pending.protocol, &pending.scopes)
        .await
    {
        tracing::error!(
            "{}",
            Messages::get("log.auth.consent.approve_failed", &[error.to_string()])
        );
        return save_failed_response();
    }
    if pending.is_post_resume() {
        let (csrf_token, created_cookie) =
            match brainid_protocol_hosting::csrf_policy::csrf_token_from_headers(&headers) {
                Some(token) => (token, false),
                None => (uuid::Uuid::new_v4().to_string(), true),
            };
        let encoded = brainid_protocol_hosting::csrf_policy::encode_form_token(&csrf_token);
        let (action, fields) = match pending.resume_form(&encoded) {
            Ok(form) => form,
            Err(error) => return exception_response(&error),
        };
        let result = ConsentApproveResult {
            token,
            decision: "approved".to_string(),
            redirect_url: None,
            form: Some(ConsentResumeForm {
                action,
                method: "POST".to_string(),
                fields,
            }),
        };
        let mut response = web::json_response(&ApiRestResult::ok(result));
        if created_cookie {
            web::append_cookie(
                response.headers_mut(),
                brainid_protocol_hosting::csrf_policy::csrf_cookie_header(&csrf_token),
            );
        }
        return response;
    }
    let redirect_url = match pending.resume_url() {
        Ok(url) => url,
        Err(error) => return exception_response(&error),
    };
    let result = ConsentApproveResult {
        token,
        decision: "approved".to_string(),
        redirect_url: Some(redirect_url),
        form: None,
    };
    web::json_response(&ApiRestResult::ok(result))
}

pub async fn deny(
    State(state): State<ConsentHttpState>,
    headers: HeaderMap,
    Json(request): Json<ConsentTokenRequest>,
) -> Response {
    let user_id = match require_session(&state, &headers).await {
        Ok(user_id) => user_id,
        Err(response) => return response,
    };
    let Some(token) = normalized_token(request.token) else {
        return request_not_found_response();
    };
    let pending = match load_pending(&state, &token).await {
        Ok(pending) => pending,
        Err(response) => return response,
    };
    if !pending.belongs_to(&user_id) {
        return request_not_found_response();
    }
    let pending = match state.consent.take_pending(&token).await {
        Ok(Some(pending)) => pending,
        Ok(None) => return request_not_found_response(),
        Err(error) => return exception_response(&error),
    };
    if !pending.belongs_to(&user_id) {
        return request_not_found_response();
    }
    let error_redirect_url = if pending.protocol == ConsentProtocol::Oidc {
        match pending.redirect_uri.as_deref() {
            Some(redirect_uri) => {
                let error = OAuth2Error::new(error_codes::ACCESS_DENIED);
                match authorization_error_redirect(redirect_uri, &error, pending.state.as_deref()) {
                    Ok(url) => Some(url),
                    Err(_) => return save_failed_response(),
                }
            }
            None => None,
        }
    } else {
        None
    };
    let result = ConsentDenyResult {
        token,
        decision: "denied".to_string(),
        error_redirect_url,
    };
    web::json_response(&ApiRestResult::ok(result))
}

pub async fn switch_account(
    State(state): State<ConsentHttpState>,
    headers: HeaderMap,
    Json(request): Json<ConsentTokenRequest>,
) -> Response {
    let user_id = match require_session(&state, &headers).await {
        Ok(user_id) => user_id,
        Err(response) => return response,
    };
    let Some(token) = normalized_token(request.token) else {
        return request_not_found_response();
    };
    match state.consent.find_pending(&token).await {
        Ok(Some(pending)) if pending.belongs_to(&user_id) => {}
        Ok(_) => return request_not_found_response(),
        Err(error) => return exception_response(&error),
    }
    if let Err(error) = state.sessions.terminate_current_session(&headers).await {
        tracing::error!(
            "{}",
            Messages::get("log.auth.consent.approve_failed", &[error.to_string()])
        );
        return exception_response(&error);
    }
    let target = format!("/authorize?token={token}");
    let login_url = format!("/login?redirect={}", urlencoding::encode(&target));
    let result = ConsentSwitchAccountResult { login_url };
    let mut response = web::json_response(&ApiRestResult::ok(result));
    let clear_remember_me = crate::remember_me::clear_remember_me_cookie_header(
        web::options().cookie_domain.as_deref(),
    );
    web::append_cookie(response.headers_mut(), clear_remember_me);
    response
        .extensions_mut()
        .insert(web::SessionCookie(String::new()));
    response
}

pub fn router<S>() -> Router<S>
where
    S: Clone + Send + Sync + 'static,
    ConsentHttpState: FromRef<S>,
{
    Router::new()
        .route(&format!("{API_PATH}/authorize/info"), get(info))
        .route(&format!("{API_PATH}/authorize/approve"), post(approve))
        .route(&format!("{API_PATH}/authorize/deny"), post(deny))
        .route(
            &format!("{API_PATH}/authorize/switch-account"),
            post(switch_account),
        )
}

#[cfg(test)]
mod tests {
    use std::collections::{HashMap, HashSet};
    use std::sync::Mutex;
    use std::sync::atomic::{AtomicUsize, Ordering};

    use axum::body::Body;
    use axum::http::{Method, Request, StatusCode, header};
    use axum::middleware;
    use base64::Engine;
    use base64::engine::general_purpose::URL_SAFE_NO_PAD;
    use brainid_protocol_hosting::consent::{ConsentAppInfo, MemoryConsentService, ResumeRequest};
    use http_body_util::BodyExt;
    use serde_json::{Value, json};
    use tower::ServiceExt;

    use super::*;

    struct MemoryUsers {
        users: Mutex<HashMap<String, ConsentUser>>,
    }

    impl MemoryUsers {
        fn new() -> Self {
            Self {
                users: Mutex::new(HashMap::new()),
            }
        }

        fn insert(&self, user: ConsentUser) {
            self.users.lock().unwrap().insert(user.id.clone(), user);
        }
    }

    #[async_trait]
    impl ConsentUserLookup for MemoryUsers {
        async fn find_active_user(
            &self,
            user_id: &str,
        ) -> Result<Option<ConsentUser>, BrainIdException> {
            Ok(self.users.lock().unwrap().get(user_id).cloned())
        }
    }

    struct MemorySessions {
        user_id: Mutex<Option<String>>,
        terminated: AtomicUsize,
    }

    impl MemorySessions {
        fn new(user_id: Option<&str>) -> Self {
            Self {
                user_id: Mutex::new(user_id.map(str::to_string)),
                terminated: AtomicUsize::new(0),
            }
        }
    }

    #[async_trait]
    impl ConsentSessionManager for MemorySessions {
        async fn current_user_id(
            &self,
            _headers: &HeaderMap,
        ) -> Result<Option<String>, BrainIdException> {
            Ok(self.user_id.lock().unwrap().clone())
        }

        async fn terminate_current_session(
            &self,
            _headers: &HeaderMap,
        ) -> Result<(), BrainIdException> {
            *self.user_id.lock().unwrap() = None;
            self.terminated.fetch_add(1, Ordering::SeqCst);
            Ok(())
        }
    }

    struct MemoryAccess {
        allowed: Mutex<HashSet<(String, String)>>,
    }

    impl MemoryAccess {
        fn new() -> Self {
            Self {
                allowed: Mutex::new(HashSet::new()),
            }
        }

        fn allow(&self, app_code: &str, user_id: &str) {
            self.allowed
                .lock()
                .unwrap()
                .insert((app_code.to_string(), user_id.to_string()));
        }

        fn deny_all(&self) {
            self.allowed.lock().unwrap().clear();
        }
    }

    #[async_trait]
    impl AppAccessChecker for MemoryAccess {
        async fn can_access(
            &self,
            app_code: &str,
            user_id: &str,
        ) -> Result<bool, BrainIdException> {
            Ok(self
                .allowed
                .lock()
                .unwrap()
                .contains(&(app_code.to_string(), user_id.to_string())))
        }
    }

    struct Harness {
        app: Router,
        consent: Arc<MemoryConsentService>,
        users: Arc<MemoryUsers>,
        sessions: Arc<MemorySessions>,
        access: Arc<MemoryAccess>,
    }

    fn app_info(require_auth_consent: bool, enabled: bool) -> ConsentAppInfo {
        ConsentAppInfo {
            app_id: "app-1".to_string(),
            app_code: "app-one".to_string(),
            app_name: "App One".to_string(),
            app_icon: Some(String::new()),
            enabled,
            require_auth_consent,
        }
    }

    fn build_harness(session_user: Option<&str>) -> Harness {
        let consent = Arc::new(MemoryConsentService::new());
        consent.insert_app(app_info(true, true));
        let users = Arc::new(MemoryUsers::new());
        users.insert(ConsentUser {
            id: "user-1".to_string(),
            username: "alice".to_string(),
            full_name: Some("Alice Example".to_string()),
            nick_name: Some("Alice".to_string()),
            avatar: Some("https://avatar.example.com/alice.png".to_string()),
        });
        let access = Arc::new(MemoryAccess::new());
        access.allow("app-one", "user-1");
        let sessions = Arc::new(MemorySessions::new(session_user));
        let state = ConsentHttpState {
            consent: consent.clone(),
            users: users.clone(),
            sessions: sessions.clone(),
            app_access: access.clone(),
        };
        let app = router::<ConsentHttpState>()
            .layer(middleware::from_fn(web::context_middleware))
            .with_state(state);
        Harness {
            app,
            consent,
            users,
            sessions,
            access,
        }
    }

    fn seed_pending(
        consent: &MemoryConsentService,
        protocol: ConsentProtocol,
        scopes: &[&str],
        resume: ResumeRequest,
        redirect_uri: Option<&str>,
        state: Option<&str>,
    ) -> String {
        seed_pending_for(
            "user-1",
            consent,
            protocol,
            scopes,
            resume,
            redirect_uri,
            state,
        )
    }

    #[allow(clippy::too_many_arguments)]
    fn seed_pending_for(
        user_id: &str,
        consent: &MemoryConsentService,
        protocol: ConsentProtocol,
        scopes: &[&str],
        resume: ResumeRequest,
        redirect_uri: Option<&str>,
        state: Option<&str>,
    ) -> String {
        let scopes: Vec<String> = scopes.iter().map(|scope| (*scope).to_string()).collect();
        let pending = PendingConsent::from_resume(
            "app-1",
            "app-one",
            user_id,
            protocol,
            &scopes,
            resume,
            redirect_uri.map(str::to_string),
            state.map(str::to_string),
        )
        .unwrap();
        futures::executor::block_on(consent.create_pending(&pending)).unwrap()
    }

    fn get_resume(path: &str, query: Option<&str>) -> ResumeRequest {
        ResumeRequest::from_parts(&Method::GET, path, query, None, &[])
    }

    fn post_resume(path: &str, query: Option<&str>, body: &str) -> ResumeRequest {
        ResumeRequest::from_parts(
            &Method::POST,
            path,
            query,
            Some("application/x-www-form-urlencoded"),
            body.as_bytes(),
        )
    }

    async fn send(app: &Router, request: Request<Body>) -> Response {
        app.clone().oneshot(request).await.unwrap()
    }

    async fn response_json(response: Response) -> (StatusCode, Value) {
        let status = response.status();
        let bytes = response.into_body().collect().await.unwrap().to_bytes();
        (status, serde_json::from_slice(&bytes).unwrap())
    }

    fn json_request(method: Method, uri: &str, body: &str) -> Request<Body> {
        Request::builder()
            .method(method)
            .uri(uri)
            .header(header::CONTENT_TYPE, "application/json")
            .body(Body::from(body.to_string()))
            .unwrap()
    }

    #[tokio::test]
    async fn info_requires_session_and_returns_consent_request_details() {
        let harness = build_harness(None);
        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Oidc,
            &["openid", "profile"],
            get_resume(
                "/connect/app-one/authorize",
                Some("response_type=code&scope=openid+profile"),
            ),
            Some("https://app.example.com/callback"),
            Some("state-value"),
        );
        let uri = format!("{API_PATH}/authorize/info?token={token}");
        let response = send(
            &harness.app,
            Request::builder().uri(&uri).body(Body::empty()).unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);

        let harness = build_harness(Some("user-1"));
        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Oidc,
            &["openid", "profile"],
            get_resume(
                "/connect/app-one/authorize",
                Some("response_type=code&scope=openid+profile"),
            ),
            Some("https://app.example.com/callback"),
            Some("state-value"),
        );
        let uri = format!("{API_PATH}/authorize/info?token={token}");
        let response = send(
            &harness.app,
            Request::builder().uri(&uri).body(Body::empty()).unwrap(),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(body["success"], true);
        let result = &body["result"];
        assert_eq!(result["token"], token);
        assert_eq!(result["appCode"], "app-one");
        assert_eq!(result["appName"], "App One");
        assert_eq!(result["appIcon"], "");
        assert_eq!(result["protocol"], "OIDC");
        assert_eq!(result["user"]["id"], "user-1");
        assert_eq!(result["user"]["username"], "alice");
        assert_eq!(result["user"]["fullName"], "Alice Example");
        assert_eq!(result["user"]["nickName"], "Alice");
        assert_eq!(
            result["user"]["avatar"],
            "https://avatar.example.com/alice.png"
        );
        assert_eq!(result["scopes"], json!(["openid", "profile"]));
    }

    #[tokio::test]
    async fn info_rejects_invalid_or_expired_tokens_and_missing_app_or_user() {
        let harness = build_harness(Some("user-1"));
        let missing = format!("{API_PATH}/authorize/info?token=missing");
        let response = send(
            &harness.app,
            Request::builder()
                .uri(&missing)
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.consent.request_not_found")
        );
        assert_eq!(body["success"], false);

        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Cas,
            &[],
            get_resume("/connect/app-one/cas/login", None),
            None,
            None,
        );
        harness.consent.expire_pending(&token);
        let uri = format!("{API_PATH}/authorize/info?token={token}");
        let response = send(
            &harness.app,
            Request::builder().uri(&uri).body(Body::empty()).unwrap(),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.consent.request_not_found")
        );

        let disabled = MemoryConsentService::new();
        disabled.insert_app(app_info(true, false));
        let token = seed_pending(
            &disabled,
            ConsentProtocol::Cas,
            &[],
            get_resume("/connect/app-one/cas/login", None),
            None,
            None,
        );
        let state = ConsentHttpState {
            consent: Arc::new(disabled),
            users: harness.users.clone(),
            sessions: harness.sessions.clone(),
            app_access: harness.access.clone(),
        };
        let app = router::<ConsentHttpState>().with_state(state);
        let uri = format!("{API_PATH}/authorize/info?token={token}");
        let response = send(
            &app,
            Request::builder().uri(&uri).body(Body::empty()).unwrap(),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.consent.app_not_found")
        );

        let harness = build_harness(Some("missing-user"));
        let token = seed_pending_for(
            "missing-user",
            &harness.consent,
            ConsentProtocol::Cas,
            &[],
            get_resume("/connect/app-one/cas/login", None),
            None,
            None,
        );
        let uri = format!("{API_PATH}/authorize/info?token={token}");
        let response = send(
            &harness.app,
            Request::builder().uri(&uri).body(Body::empty()).unwrap(),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.consent.user_not_found")
        );
    }

    #[tokio::test]
    async fn approve_get_resume_redirects_and_records_consent_and_consumes_token() {
        let harness = build_harness(Some("user-1"));
        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Cas,
            &[],
            get_resume(
                "/connect/app-one/cas/login",
                Some("service=https%3A%2F%2Fapp.example.com"),
            ),
            None,
            None,
        );
        let uri = format!("{API_PATH}/authorize/approve");
        let response = send(
            &harness.app,
            json_request(Method::POST, &uri, &json!({"token": token}).to_string()),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(body["result"]["token"], token);
        assert_eq!(body["result"]["decision"], "approved");
        assert_eq!(
            body["result"]["redirectUrl"],
            "/connect/app-one/cas/login?service=https%3A%2F%2Fapp.example.com"
        );
        assert!(body["result"].get("form").is_none());
        assert!(
            harness
                .consent
                .find_pending(&token)
                .await
                .unwrap()
                .is_none()
        );
        assert!(
            harness
                .consent
                .has_consent("app-1", "user-1", ConsentProtocol::Cas, &[])
                .await
                .unwrap()
        );

        let response = send(
            &harness.app,
            json_request(Method::POST, &uri, &json!({"token": token}).to_string()),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.consent.request_not_found")
        );
    }

    #[tokio::test]
    async fn approve_post_resume_returns_csrf_form_and_preserves_query() {
        let harness = build_harness(Some("user-1"));
        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Saml,
            &[],
            post_resume(
                "/connect/app-one/saml/sso",
                Some("RelayState=query"),
                "SAMLRequest=abc%2Bdef&RelayState=body&_csrf=old",
            ),
            None,
            None,
        );
        let uri = format!("{API_PATH}/authorize/approve");
        let request = Request::builder()
            .method(Method::POST)
            .uri(&uri)
            .header(header::CONTENT_TYPE, "application/json")
            .header(
                header::COOKIE,
                format!("{}={}", web::CSRF_COOKIE_NAME, "unit-token"),
            )
            .body(Body::from(json!({"token": token}).to_string()))
            .unwrap();
        let response = send(&harness.app, request).await;
        assert!(
            response
                .headers()
                .get_all(header::SET_COOKIE)
                .iter()
                .filter_map(|value| value.to_str().ok())
                .all(|value| !value.starts_with(&format!("{}=", web::CSRF_COOKIE_NAME)))
        );
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(body["result"]["decision"], "approved");
        assert!(body["result"].get("redirectUrl").is_none());
        let form = &body["result"]["form"];
        assert_eq!(form["action"], "/connect/app-one/saml/sso?RelayState=query");
        assert_eq!(form["method"], "POST");
        let fields = form["fields"].as_array().unwrap();
        assert_eq!(
            fields[0],
            json!({"name": "SAMLRequest", "value": "abc+def"})
        );
        assert_eq!(fields[1], json!({"name": "RelayState", "value": "body"}));
        assert_eq!(fields[2]["name"], "_csrf");
        let encoded = fields[2]["value"].as_str().unwrap();
        let bytes = URL_SAFE_NO_PAD.decode(encoded).unwrap();
        let (random, masked) = bytes.split_at("unit-token".len());
        let decoded: Vec<u8> = random
            .iter()
            .zip(masked)
            .map(|(left, right)| left ^ right)
            .collect();
        assert_eq!(decoded, b"unit-token");
        assert_eq!(fields.len(), 3);
    }

    #[tokio::test]
    async fn approve_post_resume_issues_csrf_cookie_when_missing() {
        let harness = build_harness(Some("user-1"));
        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Form,
            &[],
            post_resume("/connect/app-one/form/sso", None, "username=alice"),
            None,
            None,
        );
        let uri = format!("{API_PATH}/authorize/approve");
        let response = send(
            &harness.app,
            json_request(Method::POST, &uri, &json!({"token": token}).to_string()),
        )
        .await;
        let cookies: Vec<String> = response
            .headers()
            .get_all(header::SET_COOKIE)
            .iter()
            .filter_map(|value| value.to_str().ok())
            .map(str::to_string)
            .collect();
        let csrf_cookie = cookies
            .iter()
            .find(|value| value.starts_with(&format!("{}=", web::CSRF_COOKIE_NAME)))
            .expect("csrf cookie issued")
            .clone();
        let generated = csrf_cookie
            .split(';')
            .next()
            .unwrap()
            .split_once('=')
            .unwrap()
            .1
            .to_string();
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::OK);
        let fields = body["result"]["form"]["fields"].as_array().unwrap();
        let encoded = fields
            .iter()
            .find(|field| field["name"] == "_csrf")
            .unwrap()["value"]
            .as_str()
            .unwrap();
        let bytes = URL_SAFE_NO_PAD.decode(encoded).unwrap();
        let (random, masked) = bytes.split_at(generated.len());
        let decoded: Vec<u8> = random
            .iter()
            .zip(masked)
            .map(|(left, right)| left ^ right)
            .collect();
        assert_eq!(decoded, generated.as_bytes());
    }

    #[tokio::test]
    async fn approve_rejects_disabled_app_missing_user_and_denied_access() {
        let harness = build_harness(Some("user-1"));
        let uri = format!("{API_PATH}/authorize/approve");

        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Jwt,
            &[],
            get_resume("/connect/app-one/jwt/sso", None),
            None,
            None,
        );
        harness.consent.insert_app(app_info(true, false));
        let response = send(
            &harness.app,
            json_request(Method::POST, &uri, &json!({"token": token}).to_string()),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.consent.app_not_found")
        );
        harness.consent.insert_app(app_info(true, true));

        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Jwt,
            &[],
            get_resume("/connect/app-one/jwt/sso", None),
            None,
            None,
        );
        harness.access.deny_all();
        let response = send(
            &harness.app,
            json_request(Method::POST, &uri, &json!({"token": token}).to_string()),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::FORBIDDEN);
        assert_eq!(
            body["message"],
            Messages::get0("error.communal.app.access_denied")
        );
        harness.access.allow("app-one", "user-1");

        let state = ConsentHttpState {
            consent: harness.consent.clone(),
            users: Arc::new(MemoryUsers::new()),
            sessions: harness.sessions.clone(),
            app_access: harness.access.clone(),
        };
        let app = router::<ConsentHttpState>().with_state(state);
        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Jwt,
            &[],
            get_resume("/connect/app-one/jwt/sso", None),
            None,
            None,
        );
        let response = send(
            &app,
            json_request(Method::POST, &uri, &json!({"token": token}).to_string()),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.consent.user_not_found")
        );
    }

    #[tokio::test]
    async fn approve_merges_oidc_scopes_for_reconsent() {
        let harness = build_harness(Some("user-1"));
        harness
            .consent
            .record_consent("app-1", "user-1", &["openid".to_string()])
            .await
            .unwrap();
        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Oidc,
            &["openid", "profile", "email"],
            get_resume(
                "/connect/app-one/authorize",
                Some("response_type=code&scope=openid+profile+email"),
            ),
            Some("https://app.example.com/callback"),
            Some("state-value"),
        );
        let uri = format!("{API_PATH}/authorize/approve");
        let response = send(
            &harness.app,
            json_request(Method::POST, &uri, &json!({"token": token}).to_string()),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(
            body["result"]["redirectUrl"],
            "/connect/app-one/authorize?response_type=code&scope=openid+profile+email"
        );
        assert_eq!(
            harness.consent.stored_scopes("app-1", "user-1"),
            vec![
                "email".to_string(),
                "openid".to_string(),
                "profile".to_string()
            ]
        );
    }

    #[tokio::test]
    async fn deny_oidc_builds_access_denied_redirect_and_null_for_other_protocols() {
        let harness = build_harness(Some("user-1"));
        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Oidc,
            &["openid"],
            get_resume("/connect/app-one/authorize", None),
            Some("https://app.example.com/callback"),
            Some("state value"),
        );
        let uri = format!("{API_PATH}/authorize/deny");
        let response = send(
            &harness.app,
            json_request(Method::POST, &uri, &json!({"token": token}).to_string()),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(body["result"]["decision"], "denied");
        let redirect = body["result"]["errorRedirectUrl"].as_str().unwrap();
        let parsed = url::Url::parse(redirect).unwrap();
        assert_eq!(parsed.host_str(), Some("app.example.com"));
        let pairs: HashMap<String, String> = parsed.query_pairs().into_owned().collect();
        assert_eq!(
            pairs.get("error").map(String::as_str),
            Some("access_denied")
        );
        assert_eq!(pairs.get("state").map(String::as_str), Some("state value"));
        assert!(
            harness
                .consent
                .find_pending(&token)
                .await
                .unwrap()
                .is_none()
        );

        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Jwt,
            &[],
            get_resume("/connect/app-one/jwt/sso", None),
            None,
            None,
        );
        let response = send(
            &harness.app,
            json_request(Method::POST, &uri, &json!({"token": token}).to_string()),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(body["result"]["decision"], "denied");
        assert!(body["result"]["errorRedirectUrl"].is_null());
    }

    #[tokio::test]
    async fn switch_account_validates_token_terminates_session_and_returns_login_url() {
        let harness = build_harness(Some("user-1"));
        let uri = format!("{API_PATH}/authorize/switch-account");

        let response = send(
            &harness.app,
            json_request(Method::POST, &uri, &json!({"token": "missing"}).to_string()),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.consent.request_not_found")
        );
        assert_eq!(harness.sessions.terminated.load(Ordering::SeqCst), 0);

        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Cas,
            &[],
            get_resume("/connect/app-one/cas/login", None),
            None,
            None,
        );
        let request = Request::builder()
            .method(Method::POST)
            .uri(&uri)
            .header(header::CONTENT_TYPE, "application/json")
            .header(
                header::COOKIE,
                format!(
                    "{}={}; {}={}",
                    web::SESSION_COOKIE_NAME,
                    web::session_cookie_value("session-1"),
                    brainid_support::constant::REMEMBER_ME_COOKIE_NAME,
                    "remember-token"
                ),
            )
            .body(Body::from(json!({"token": token}).to_string()))
            .unwrap();
        let response = send(&harness.app, request).await;
        let cookies: Vec<String> = response
            .headers()
            .get_all(header::SET_COOKIE)
            .iter()
            .filter_map(|value| value.to_str().ok())
            .map(str::to_string)
            .collect();
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::OK);
        assert_eq!(harness.sessions.terminated.load(Ordering::SeqCst), 1);
        assert!(
            harness
                .consent
                .find_pending(&token)
                .await
                .unwrap()
                .is_some()
        );
        let target = format!("/authorize?token={token}");
        assert_eq!(
            body["result"]["loginUrl"],
            format!("/login?redirect={}", urlencoding::encode(&target))
        );
        assert!(
            cookies
                .iter()
                .any(|value| value.starts_with(&format!("{}=", web::SESSION_COOKIE_NAME)))
        );
        assert!(cookies.iter().any(|value| value.starts_with(&format!(
            "{}=",
            brainid_support::constant::REMEMBER_ME_COOKIE_NAME
        ))));

        let info_uri = format!("{API_PATH}/authorize/info?token={token}");
        let response = send(
            &harness.app,
            Request::builder()
                .uri(&info_uri)
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    }

    #[tokio::test]
    async fn switch_account_and_mutating_endpoints_require_a_session() {
        let harness = build_harness(None);
        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Cas,
            &[],
            get_resume("/connect/app-one/cas/login", None),
            None,
            None,
        );
        for path in ["approve", "deny", "switch-account"] {
            let uri = format!("{API_PATH}/authorize/{path}");
            let response = send(
                &harness.app,
                json_request(Method::POST, &uri, &json!({"token": token}).to_string()),
            )
            .await;
            assert_eq!(response.status(), StatusCode::UNAUTHORIZED, "{path}");
        }
        assert!(
            harness
                .consent
                .find_pending(&token)
                .await
                .unwrap()
                .is_some()
        );
    }

    #[tokio::test]
    async fn pending_consent_is_bound_to_the_initiating_user() {
        let harness = build_harness(Some("user-2"));
        let token = seed_pending_for(
            "user-1",
            &harness.consent,
            ConsentProtocol::Cas,
            &[],
            get_resume(
                "/connect/app-one/cas/login",
                Some("service=https%3A%2F%2Fapp.example.com"),
            ),
            None,
            None,
        );
        let info_uri = format!("{API_PATH}/authorize/info?token={token}");
        let response = send(
            &harness.app,
            Request::builder()
                .uri(&info_uri)
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        let (status, body) = response_json(response).await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        assert_eq!(
            body["message"],
            Messages::get0("error.auth.consent.request_not_found")
        );
        for path in ["approve", "deny", "switch-account"] {
            let uri = format!("{API_PATH}/authorize/{path}");
            let response = send(
                &harness.app,
                json_request(Method::POST, &uri, &json!({"token": token}).to_string()),
            )
            .await;
            let (status, body) = response_json(response).await;
            assert_eq!(status, StatusCode::BAD_REQUEST, "{path}");
            assert_eq!(
                body["message"],
                Messages::get0("error.auth.consent.request_not_found"),
                "{path}"
            );
        }
        assert_eq!(harness.sessions.terminated.load(Ordering::SeqCst), 0);
        assert!(
            harness
                .consent
                .find_pending(&token)
                .await
                .unwrap()
                .is_some(),
            "mismatched callers must not consume the pending request"
        );
        assert!(
            !harness
                .consent
                .has_consent("app-1", "user-2", ConsentProtocol::Cas, &[])
                .await
                .unwrap()
        );
    }

    #[tokio::test]
    async fn concurrent_approvals_consume_the_pending_token_atomically() {
        let harness = build_harness(Some("user-1"));
        let token = seed_pending(
            &harness.consent,
            ConsentProtocol::Cas,
            &[],
            get_resume(
                "/connect/app-one/cas/login",
                Some("service=https%3A%2F%2Fapp.example.com"),
            ),
            None,
            None,
        );
        let uri = format!("{API_PATH}/authorize/approve");
        let body = json!({"token": token}).to_string();
        let (first, second) = tokio::join!(
            send(&harness.app, json_request(Method::POST, &uri, &body),),
            send(&harness.app, json_request(Method::POST, &uri, &body),)
        );
        let mut statuses = [response_json(first).await.0, response_json(second).await.0];
        statuses.sort_by_key(|status| status.as_u16());
        assert_eq!(
            statuses,
            [StatusCode::OK, StatusCode::BAD_REQUEST],
            "exactly one concurrent approval may consume the token"
        );
        assert!(
            harness
                .consent
                .find_pending(&token)
                .await
                .unwrap()
                .is_none()
        );
        assert!(
            harness
                .consent
                .has_consent("app-1", "user-1", ConsentProtocol::Cas, &[])
                .await
                .unwrap()
        );
        assert!(
            !harness
                .consent
                .has_consent("app-1", "user-1", ConsentProtocol::Saml, &[])
                .await
                .unwrap(),
            "CAS approval must not grant consent to other protocols"
        );
    }
}
