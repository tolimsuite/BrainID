use std::collections::BTreeMap;
use std::sync::Arc;
use std::time::Duration;

use async_trait::async_trait;
use axum::extract::{OriginalUri, Path, RawQuery, State};
use axum::http::{HeaderMap, HeaderValue, Method, StatusCode, header};
use axum::response::{IntoResponse, Response};
use brainid_application_cas::CasProtocolConfig;
use brainid_application_core::exception::{app_not_config_exception, app_not_exist_exception};
use brainid_audit::enums::EventStatus;
use brainid_audit::event::types::EventType;
use brainid_core::security::session_termination::hash_session_id;
use brainid_protocol_cas::{
    CasError, CasLoginOutcome, CasLogoutOutcome, CasProxyCallback, CasResponse, CasServiceRegistry,
    CasTicketStore, CasValidationRequest, RedisCasTicketService, build_proxy_callback_url,
    handle_login, handle_logout, handle_proxy, handle_service_validation,
};
use brainid_support::i18n::Messages;
use redis::aio::ConnectionManager;
use sqlx::{PgPool, Row};

use crate::AppState;
use crate::error::ApiError;
use crate::session::{
    ParsedAuthentication, authenticate, cookies_session_id, delete_session, session_view,
};
use crate::user::{PostgresUserStore, UserService};

pub fn parse_query_params(raw_query: Option<&str>) -> BTreeMap<String, String> {
    let mut params = BTreeMap::new();
    let Some(raw_query) = raw_query else {
        return params;
    };
    for (key, value) in url::form_urlencoded::parse(raw_query.as_bytes()) {
        params
            .entry(key.into_owned())
            .or_insert_with(|| value.into_owned());
    }
    params
}

pub async fn load_cas_config(
    pool: &PgPool,
    app_code: &str,
) -> Result<Option<CasProtocolConfig>, ApiError> {
    let row = sqlx::query(
        "SELECT a.id_, a.name_, a.code_, a.client_id, a.client_secret, a.template_, a.is_configured, a.logout_notification_url, cc.service_urls::text AS service_urls, cc.ticket_time_to_live, cc.pgt_time_to_live FROM brainid_app a JOIN brainid_app_cas_config cc ON cc.app_id = a.id_ AND (cc.is_deleted IS NULL OR cc.is_deleted = FALSE) WHERE a.code_ = $1 AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) LIMIT 1",
    )
    .bind(app_code)
    .fetch_optional(pool)
    .await?;
    let Some(row) = row else {
        return Ok(None);
    };
    let logout_notification_url: Option<String> = row.try_get("logout_notification_url")?;
    if !logout_notification_url.is_some_and(|value| !value.trim().is_empty()) {
        return Err(ApiError::from(app_not_config_exception()));
    }
    let service_urls_text: Option<String> = row.try_get("service_urls")?;
    let service_urls = service_urls_text
        .and_then(|text| serde_json::from_str::<Vec<String>>(&text).ok())
        .unwrap_or_default();
    let ticket_ttl: Option<i64> = row.try_get("ticket_time_to_live")?;
    let pgt_ttl: Option<i64> = row.try_get("pgt_time_to_live")?;
    let config = CasProtocolConfig {
        app_id: row.try_get::<String, _>("id_")?,
        app_name: row
            .try_get::<Option<String>, _>("name_")?
            .unwrap_or_default(),
        client_id: row
            .try_get::<Option<String>, _>("client_id")?
            .unwrap_or_default(),
        client_secret: row
            .try_get::<Option<String>, _>("client_secret")?
            .unwrap_or_default(),
        app_code: row
            .try_get::<Option<String>, _>("code_")?
            .unwrap_or_default(),
        app_template: row
            .try_get::<Option<String>, _>("template_")?
            .unwrap_or_default(),
        service_urls,
        ticket_time_to_live: cas_duration_from_db(ticket_ttl),
        pgt_time_to_live: cas_duration_from_db(pgt_ttl),
        configured: row.try_get::<Option<bool>, _>("is_configured")?,
    };
    Ok(Some(config))
}

fn cas_duration_from_db(value: Option<i64>) -> Option<chrono::Duration> {
    value.map(chrono::Duration::nanoseconds)
}

pub async fn load_all_cas_service_urls(pool: &PgPool) -> Result<Vec<String>, ApiError> {
    let rows: Vec<(Option<String>,)> = sqlx::query_as(
        "SELECT service_urls::text FROM brainid_app_cas_config WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .fetch_all(pool)
    .await?;
    let mut urls = Vec::new();
    for (text,) in rows {
        if let Some(parsed) = text.and_then(|text| serde_json::from_str::<Vec<String>>(&text).ok())
        {
            urls.extend(parsed);
        }
    }
    Ok(urls)
}

pub struct RedisCasTicketStore {
    redis: ConnectionManager,
}

const PROTOCOL_REDIS_KEY_PREFIX: &str = "brainid:";

impl RedisCasTicketStore {
    pub fn new(redis: ConnectionManager) -> Self {
        Self { redis }
    }

    fn redis_key(key: &str) -> String {
        format!("{PROTOCOL_REDIS_KEY_PREFIX}{key}")
    }
}

#[async_trait]
impl CasTicketStore for RedisCasTicketStore {
    async fn set(&self, key: &str, value: &str, ttl: Duration) -> Result<(), CasError> {
        let mut redis = self.redis.clone();
        let _: String = redis::cmd("SET")
            .arg(Self::redis_key(key))
            .arg(value)
            .arg("EX")
            .arg(ttl.as_secs().max(1))
            .query_async(&mut redis)
            .await
            .map_err(|error| CasError::Store(error.to_string()))?;
        Ok(())
    }

    async fn get(&self, key: &str) -> Result<Option<String>, CasError> {
        let mut redis = self.redis.clone();
        redis::cmd("GET")
            .arg(Self::redis_key(key))
            .query_async(&mut redis)
            .await
            .map_err(|error| CasError::Store(error.to_string()))
    }

    async fn get_and_delete(&self, key: &str) -> Result<Option<String>, CasError> {
        let key = Self::redis_key(key);
        let mut redis = self.redis.clone();
        match cas_ticket_take_command(&key)
            .query_async::<Option<String>>(&mut redis)
            .await
        {
            Ok(value) => Ok(value),
            Err(error) if is_unknown_getdel_command(&error) => cas_ticket_take_script()
                .key(&key)
                .invoke_async(&mut redis)
                .await
                .map_err(|error| CasError::Store(error.to_string())),
            Err(error) => Err(CasError::Store(error.to_string())),
        }
    }

    async fn delete(&self, key: &str) -> Result<(), CasError> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("DEL")
            .arg(Self::redis_key(key))
            .query_async(&mut redis)
            .await
            .map_err(|error| CasError::Store(error.to_string()))?;
        Ok(())
    }
}

fn cas_ticket_take_command(key: &str) -> redis::Cmd {
    let mut command = redis::cmd("GETDEL");
    command.arg(key);
    command
}

const CAS_TICKET_TAKE_LUA: &str = "local value = redis.call('GET', KEYS[1]) if value then redis.call('DEL', KEYS[1]) end return value";

fn cas_ticket_take_script() -> redis::Script {
    redis::Script::new(CAS_TICKET_TAKE_LUA)
}

fn is_unknown_getdel_command(error: &redis::RedisError) -> bool {
    error.detail().is_some_and(|detail| {
        let detail = detail.to_ascii_lowercase();
        detail.contains("unknown command") && detail.contains("getdel")
    })
}

pub struct HttpCasProxyCallback {
    client: reqwest::Client,
}

impl HttpCasProxyCallback {
    pub fn new() -> Self {
        let client = reqwest::Client::builder()
            .redirect(reqwest::redirect::Policy::none())
            .timeout(Duration::from_secs(5))
            .connect_timeout(Duration::from_secs(5))
            .build()
            .unwrap_or_else(|_| reqwest::Client::new());
        Self { client }
    }
}

impl Default for HttpCasProxyCallback {
    fn default() -> Self {
        Self::new()
    }
}

#[async_trait]
impl CasProxyCallback for HttpCasProxyCallback {
    async fn validate(&self, pgt_url: &str, pgt_id: &str, pgt_iou: &str) -> bool {
        let url = build_proxy_callback_url(pgt_url, pgt_id, pgt_iou);
        match self.client.get(url).send().await {
            Ok(response) => response.status().is_success(),
            Err(_) => {
                tracing::warn!(
                    "{}",
                    Messages::get(
                        "log.protocol.cas.proxy_callback_failed",
                        &[pgt_url.to_string()]
                    )
                );
                false
            }
        }
    }
}

fn cas_error(error: CasError) -> ApiError {
    ApiError::Internal(Box::new(error))
}

pub fn redirect_response(location: String) -> Response {
    let mut response = Response::new(axum::body::Body::empty());
    *response.status_mut() = StatusCode::FOUND;
    if let Ok(value) = HeaderValue::from_str(&location) {
        response.headers_mut().insert(header::LOCATION, value);
    }
    response
}

fn cas_logout_response(location: String, had_session: bool) -> Response {
    crate::protocol_support::logout_redirect_response(location, had_session)
}

pub fn cas_response_into_http(response: CasResponse) -> Response {
    let mut http_response = Response::new(axum::body::Body::from(response.body));
    *http_response.status_mut() = response.status;
    if let Some(content_type) = response.content_type {
        let value = format!("{content_type};charset=UTF-8");
        if let Ok(value) = HeaderValue::from_str(&value) {
            http_response
                .headers_mut()
                .insert(header::CONTENT_TYPE, value);
        }
    }
    http_response
}

pub(crate) struct ProtocolSessionUser {
    pub user: brainid_protocol_core::ProtocolUser,
    pub user_type: brainid_support::security::userdetails::UserType,
    pub session_id: String,
    pub username: String,
    pub authentication_provider: Option<String>,
    pub login_time: Option<chrono::NaiveDateTime>,
    pub need_change_password: bool,
}

pub(crate) async fn optional_protocol_user(
    state: &AppState,
    headers: &HeaderMap,
) -> Result<Option<ProtocolSessionUser>, ApiError> {
    let Some(session_id) = cookies_session_id(headers) else {
        return Ok(None);
    };
    let Some(session) = state.oidc_client.store.load_session(&session_id).await? else {
        return Ok(None);
    };
    let Some(ParsedAuthentication::User(view)) = session_view(&session) else {
        return Ok(None);
    };
    let details = UserService::new(Arc::new(PostgresUserStore::new(state.pool.clone())))
        .get_active_user_details(&view.id)
        .await?;
    let Some(details) = details else {
        delete_session(state, &session_id, &view.username).await?;
        return Ok(None);
    };
    Ok(Some(ProtocolSessionUser {
        user_type: details.user_type.clone(),
        user: details.to_protocol_user(),
        session_id,
        username: view.username,
        authentication_provider: view.authentication_provider,
        login_time: view.login_time,
        need_change_password: view.need_change_password.unwrap_or(false),
    }))
}

pub(crate) async fn has_application_access(
    state: &AppState,
    user_id: &str,
    app_code: &str,
) -> Result<bool, ApiError> {
    brainid_core::security::authorization::has_app_access(
        &state.pool,
        &state.redis,
        brainid_bd_token::session::AUTH_LOGIN_TYPE,
        user_id,
        app_code,
    )
    .await
    .map_err(ApiError::from)
}

pub async fn cas_dispatch(
    State(state): State<AppState>,
    headers: HeaderMap,
    method: Method,
    Path((app_code, rest)): Path<(String, String)>,
    RawQuery(raw_query): RawQuery,
    OriginalUri(original_uri): OriginalUri,
    request: axum::extract::Request,
) -> Response {
    let client_key = crate::protocol_support::protocol_client_key(request.extensions(), &headers);
    let resume_fields = if method == Method::POST && rest.trim_start_matches('/') == "login" {
        let (parts, body) = request.into_parts();
        let content_type = parts
            .headers
            .get(header::CONTENT_TYPE)
            .and_then(|value| value.to_str().ok())
            .map(str::to_string);
        match axum::body::to_bytes(body, crate::protocol_support::MAX_PROTOCOL_BODY_BYTES).await {
            Ok(bytes) => crate::consent::form_fields_from_body(content_type.as_deref(), &bytes),
            Err(_) => {
                return ApiError::bad_request(Messages::get0("error.support.params.invalid"))
                    .into_response();
            }
        }
    } else {
        Vec::new()
    };
    cas_dispatch_inner(
        state,
        headers,
        method,
        app_code,
        rest,
        raw_query,
        original_uri.path().to_string(),
        client_key,
        resume_fields,
    )
    .await
    .unwrap_or_else(|response| response)
}

#[allow(clippy::too_many_arguments)]
async fn cas_dispatch_inner(
    state: AppState,
    headers: HeaderMap,
    method: Method,
    app_code: String,
    rest: String,
    raw_query: Option<String>,
    path: String,
    client_key: String,
    resume_fields: Vec<crate::consent::FormField>,
) -> Result<Response, Response> {
    let rest = rest.trim_start_matches('/').to_string();
    // Requests entering through the unified login entry keep the protocol-visible canonical path
    // so saved redirects preserve CAS parameters such as `service`.
    let path = if rest == "login" && !path.contains("/cas/") {
        format!("/connect/{app_code}/cas/login")
    } else {
        path
    };
    let mut params = parse_query_params(raw_query.as_deref());
    for field in &resume_fields {
        params
            .entry(field.name.clone())
            .or_insert_with(|| field.value.clone());
    }
    let mut parameter_map: BTreeMap<String, Vec<String>> = BTreeMap::new();
    for (key, value) in &params {
        parameter_map.insert(key.clone(), vec![value.clone()]);
    }
    let unauthorized_context = crate::protocol_support::ProtocolUnauthorizedContext {
        method: &method,
        path: &path,
        query: raw_query.as_deref(),
        parameters: &parameter_map,
        client_key: &client_key,
    };
    let config = load_cas_config(&state.pool, &app_code)
        .await
        .map_err(|error| error.into_response())?
        .ok_or_else(|| ApiError::from(app_not_exist_exception()).into_response())?;
    if config.configured != Some(true) {
        return Err(ApiError::from(app_not_config_exception()).into_response());
    }
    if method != Method::GET && method != Method::POST {
        return Err(StatusCode::METHOD_NOT_ALLOWED.into_response());
    }
    let ticket_store = Arc::new(RedisCasTicketStore::new(state.redis.clone()));
    let ticket_service = RedisCasTicketService::new(ticket_store);
    match rest.as_str() {
        "login" => {
            let auth = match authenticate(&state, &headers).await {
                Ok(auth) => auth,
                Err(response) if response.status() == StatusCode::UNAUTHORIZED => {
                    return Err(crate::protocol_support::protocol_unauthorized_response(
                        &state,
                        &headers,
                        &unauthorized_context,
                    )
                    .await);
                }
                Err(response) => return Err(response),
            };
            let details = UserService::new(Arc::new(PostgresUserStore::new(state.pool.clone())))
                .get_user_details(&auth.user.id)
                .await
                .map_err(|error| error.into_response())?
                .ok_or_else(|| ApiError::from(crate::user::user_not_found()).into_response())?;
            let user = details.to_protocol_user();
            if !has_application_access(&state, &details.id, &app_code)
                .await
                .map_err(ApiError::into_response)?
            {
                return Err(ApiError::forbidden(Messages::get0(
                    "error.communal.app.access_denied",
                ))
                .into_response());
            }
            if auth.user.need_change_password.unwrap_or(false) {
                return Err(
                    crate::protocol_support::protocol_password_reset_required_response(
                        &state,
                        &headers,
                        &unauthorized_context,
                    )
                    .await,
                );
            }
            let resume = crate::consent::ResumeRequest {
                method: method.as_str().to_string(),
                path: path.clone(),
                query: raw_query.clone().filter(|value| !value.is_empty()),
                fields: resume_fields,
            };
            let gate = crate::consent::enforce_consent_gate(
                state.consent.as_ref(),
                crate::consent::ConsentGateRequest {
                    app_id: &config.app_id,
                    app_code: &app_code,
                    protocol: crate::consent::ConsentProtocol::Cas,
                    scopes: &[],
                    user_id: &details.id,
                    resume,
                    redirect_uri: None,
                    state: None,
                    prompt_none: false,
                    force_consent: false,
                    auth_public_base_url: &crate::auth_public_base_url(),
                },
            )
            .await
            .map_err(ApiError::from)
            .map_err(ApiError::into_response)?;
            match gate {
                crate::consent::ConsentGateOutcome::Proceed => {}
                crate::consent::ConsentGateOutcome::Redirect { url, .. } => {
                    return Ok(redirect_response(url));
                }
                crate::consent::ConsentGateOutcome::ConsentRequired => {
                    return Err(StatusCode::INTERNAL_SERVER_ERROR.into_response());
                }
            }
            let audit_actor = crate::protocol_audit::ProtocolAuditActor {
                user_id: &auth.user.id,
                username: &auth.user.username,
                user_type: details.user_type.clone(),
                provider_type: auth.user.authentication_provider.as_deref(),
                session_id: Some(hash_session_id(&auth.session_id)),
            };
            let service = params.get("service").map(String::as_str);
            let outcome = handle_login(&config, &ticket_service, Some(&user), service)
                .await
                .map_err(cas_error)
                .map_err(|error| error.into_response())?;
            match outcome {
                CasLoginOutcome::BadRequest(message) => {
                    Err(ApiError::bad_request(message).into_response())
                }
                CasLoginOutcome::Continue => {
                    Err(crate::protocol_support::protocol_unauthorized_response(
                        &state,
                        &headers,
                        &unauthorized_context,
                    )
                    .await)
                }
                CasLoginOutcome::Redirect {
                    location, audit, ..
                } => {
                    if audit.is_some() {
                        crate::protocol_audit::publish_protocol_authentication(
                            &state,
                            &headers,
                            EventType::AppSso,
                            EventStatus::Success,
                            crate::protocol_audit::application_target(
                                &config.app_id,
                                &config.app_name,
                            ),
                            &audit_actor,
                        );
                        tracing::info!(
                            "{}",
                            Messages::get(
                                "log.protocol.cas.ticket_issued",
                                std::slice::from_ref(&config.app_name),
                            )
                        );
                    }
                    crate::logout_notification::register_session_application(
                        &state,
                        &auth.session_id,
                        &config.app_id,
                        &auth.user.id,
                        "cas",
                    )
                    .await;
                    Ok(redirect_response(location))
                }
            }
        }
        "logout" => {
            if method == Method::GET {
                return Ok(crate::protocol_support::logout_confirmation_response(
                    &path,
                    raw_query.as_deref(),
                    &headers,
                ));
            }
            let session_user = optional_protocol_user(&state, &headers)
                .await
                .map_err(|error| error.into_response())?;
            let had_session = session_user.is_some();
            if let Some(session_user) = session_user.as_ref()
                && !has_application_access(&state, &session_user.user.id, &app_code)
                    .await
                    .map_err(ApiError::into_response)?
            {
                return Err(ApiError::forbidden(Messages::get0(
                    "error.communal.app.access_denied",
                ))
                .into_response());
            }
            if let Some(session_user) = session_user.as_ref() {
                crate::protocol_audit::publish_protocol_authentication(
                    &state,
                    &headers,
                    EventType::AppSlo,
                    EventStatus::Success,
                    crate::protocol_audit::application_target(&config.app_id, &config.app_name),
                    &crate::protocol_audit::actor_from_session_user(session_user),
                );
                crate::logout_notification::terminate_central_session(
                    &state,
                    &session_user.session_id,
                    &session_user.username,
                )
                .await;
                delete_session(&state, &session_user.session_id, &session_user.username)
                    .await
                    .map_err(|error| error.into_response())?;
            }
            let service = params.get("service").map(String::as_str);
            let outcome = handle_logout(
                &config,
                service,
                session_user.as_ref().map(|session_user| &session_user.user),
                &crate::authentication::auth_login_url(&crate::auth_public_base_url()),
            );
            match outcome {
                CasLogoutOutcome::BadRequest(message) => {
                    Err(ApiError::bad_request(message).into_response())
                }
                CasLogoutOutcome::Redirect { location, .. } => {
                    Ok(cas_logout_response(location, had_session))
                }
            }
        }
        "serviceValidate" | "p3/serviceValidate" | "validate" | "proxyValidate"
        | "p3/proxyValidate" => {
            let path = format!("/{rest}");
            let callback = HttpCasProxyCallback::new();
            let request = CasValidationRequest {
                path: &path,
                service: params.get("service").map(String::as_str),
                ticket: params.get("ticket").map(String::as_str),
                pgt_url: params.get("pgtUrl").map(String::as_str),
            };
            let response = handle_service_validation(&config, &ticket_service, &callback, request)
                .await
                .map_err(cas_error)
                .map_err(|error| error.into_response())?;
            Ok(cas_response_into_http(response))
        }
        "proxy" => {
            let urls = load_all_cas_service_urls(&state.pool)
                .await
                .map_err(|error| error.into_response())?;
            let registry = crate::protocol::cas_service_registry(
                urls.into_iter().collect::<std::collections::BTreeSet<_>>(),
            );
            let registry: &dyn CasServiceRegistry = &registry;
            let response = handle_proxy(
                &config,
                &ticket_service,
                registry,
                params.get("pgt").map(String::as_str),
                params.get("targetService").map(String::as_str),
            )
            .await
            .map_err(cas_error)
            .map_err(|error| error.into_response())?;
            Ok(cas_response_into_http(response))
        }
        _ => Err(
            ApiError::not_found(Messages::get0("error.protocol.cas.invalid_request"))
                .into_response(),
        ),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::consent::ConsentService;
    use crate::oidc_client::OidcClientStore;
    use brainid_core::web;

    #[test]
    fn parses_first_value_of_query_parameters() {
        let params = parse_query_params(Some(
            "service=https%3A%2F%2Fa.example.com&service=b&ticket=ST-1",
        ));
        assert_eq!(
            params.get("service").map(String::as_str),
            Some("https://a.example.com")
        );
        assert_eq!(params.get("ticket").map(String::as_str), Some("ST-1"));
        assert!(parse_query_params(None).is_empty());
    }

    #[test]
    fn converts_cas_responses_to_http_with_charset() {
        let response = cas_response_into_http(CasResponse {
            status: StatusCode::OK,
            content_type: Some("application/xml"),
            body: "<cas:serviceResponse/>".to_string(),
        });
        assert_eq!(response.status(), StatusCode::OK);
        assert_eq!(
            response
                .headers()
                .get(header::CONTENT_TYPE)
                .unwrap()
                .to_str()
                .unwrap(),
            "application/xml;charset=UTF-8"
        );
    }

    #[test]
    fn redirects_with_found_status_and_location() {
        let response = redirect_response("https://app.example.com?ticket=ST-1".to_string());
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            response
                .headers()
                .get(header::LOCATION)
                .unwrap()
                .to_str()
                .unwrap(),
            "https://app.example.com?ticket=ST-1"
        );
    }

    #[test]
    fn reads_cas_config_durations_as_hibernate_nanoseconds() {
        assert_eq!(
            cas_duration_from_db(Some(60_000_000_000)),
            Some(chrono::Duration::seconds(60))
        );
        assert_eq!(
            cas_duration_from_db(Some(28_800_000_000_000)),
            Some(chrono::Duration::hours(8))
        );
        assert_eq!(cas_duration_from_db(None), None);
    }

    #[test]
    fn cas_ticket_store_keys_use_the_legacy_cache_prefix() {
        assert_eq!(
            RedisCasTicketStore::redis_key("protocol:cas:ticket:abc"),
            "brainid:protocol:cas:ticket:abc"
        );
        assert_eq!(
            RedisCasTicketStore::redis_key("protocol:cas:pgt:abc"),
            "brainid:protocol:cas:pgt:abc"
        );
    }

    #[tokio::test]
    async fn unauthenticated_cas_login_uses_the_protocol_unauthorized_boundary() {
        let store = Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        let state = crate::test_state_with_store(store.clone());
        let mut html = HeaderMap::new();
        html.insert(header::ACCEPT, HeaderValue::from_static("text/html"));
        let path = "/connect/app/cas/login";
        let parameters = BTreeMap::new();
        let context = crate::protocol_support::ProtocolUnauthorizedContext {
            method: &Method::GET,
            path,
            query: None,
            parameters: &parameters,
            client_key: "test-client",
        };
        let redirect =
            crate::protocol_support::protocol_unauthorized_response(&state, &html, &context).await;
        assert_eq!(redirect.status(), StatusCode::FOUND);
        let session_id = redirect
            .extensions()
            .get::<web::SessionCookie>()
            .map(|cookie| cookie.0.clone())
            .expect("session cookie");
        let session = store.load_session(&session_id).await.unwrap().unwrap();
        let saved: brainid_support::security::savedredirect::SavedRedirect =
            serde_json::from_value(
                session
                    .attributes
                    .get(brainid_support::security::savedredirect::BRAINID_SECURITY_SAVED_REDIRECT)
                    .unwrap()
                    .clone(),
            )
            .unwrap();
        assert_eq!(saved.action.as_deref(), Some(path));
        assert_eq!(saved.method, "GET");
        let json = crate::protocol_support::protocol_unauthorized_response(
            &state,
            &HeaderMap::new(),
            &context,
        )
        .await;
        assert_eq!(json.status(), StatusCode::UNAUTHORIZED);
    }

    #[test]
    fn logout_removes_the_uc_session_slot_only_when_a_session_existed() {
        let with_session = cas_logout_response("https://app.example.com".to_string(), true);
        assert_eq!(with_session.status(), StatusCode::FOUND);
        assert!(matches!(
            with_session.extensions().get::<web::SessionCookie>(),
            Some(web::SessionCookie(session_id)) if session_id.is_empty()
        ));
        let anonymous = cas_logout_response("https://app.example.com".to_string(), false);
        assert!(anonymous.extensions().get::<web::SessionCookie>().is_none());
    }

    #[test]
    fn cas_ticket_get_and_delete_issues_a_single_atomic_getdel() {
        let command =
            cas_ticket_take_command(&RedisCasTicketStore::redis_key("protocol:cas:ticket:abc"));
        let args: Vec<String> = command
            .args_iter()
            .map(|arg| match arg {
                redis::Arg::Simple(bytes) => String::from_utf8_lossy(bytes).to_string(),
                redis::Arg::Cursor => "<cursor>".to_string(),
                _ => "<other>".to_string(),
            })
            .collect();
        assert_eq!(
            args,
            vec![
                "GETDEL".to_string(),
                "brainid:protocol:cas:ticket:abc".to_string()
            ]
        );
    }

    #[test]
    fn cas_ticket_get_and_delete_lua_fallback_gets_and_deletes_atomically() {
        assert!(CAS_TICKET_TAKE_LUA.contains("redis.call('GET', KEYS[1])"));
        assert!(CAS_TICKET_TAKE_LUA.contains("if value then redis.call('DEL', KEYS[1]) end"));
        assert!(CAS_TICKET_TAKE_LUA.ends_with("return value"));
    }

    #[test]
    fn only_an_unknown_getdel_command_triggers_the_fallback() {
        let unknown_command = redis::RedisError::from((
            redis::ErrorKind::Extension,
            "ERR",
            "unknown command 'GETDEL', with args beginning with: 'key'".to_string(),
        ));
        assert!(is_unknown_getdel_command(&unknown_command));
        let wrong_type = redis::RedisError::from((
            redis::ErrorKind::Extension,
            "WRONGTYPE",
            "Operation against a key holding the wrong kind of value".to_string(),
        ));
        assert!(!is_unknown_getdel_command(&wrong_type));
        let unknown_other_command = redis::RedisError::from((
            redis::ErrorKind::Extension,
            "ERR",
            "unknown command 'EVAL', with args beginning with: 'x'".to_string(),
        ));
        assert!(!is_unknown_getdel_command(&unknown_other_command));
    }

    async fn call_cas(
        state: AppState,
        headers: HeaderMap,
        method: Method,
        app_code: &str,
        rest: &str,
        query: Option<String>,
    ) -> Response {
        let path = format!("/connect/{app_code}/cas/{rest}");
        cas_dispatch_inner(
            state,
            headers,
            method,
            app_code.to_string(),
            rest.to_string(),
            query,
            path,
            "test-client".to_string(),
            Vec::new(),
        )
        .await
        .unwrap_or_else(|response| response)
    }

    fn extract_cas_ticket(location: &str) -> Option<String> {
        let (_, query) = location.split_once('?')?;
        url::form_urlencoded::parse(query.as_bytes())
            .find(|(key, _)| key == "ticket")
            .map(|(_, value)| value.into_owned())
    }

    #[tokio::test]
    async fn cas_login_redirects_need_change_password_before_consent_and_ticket() {
        use crate::authentication::{LoginResume, resume_after_login};
        use crate::test_support::{
            body_string, location, reset_password_location, session_headers, setup_env,
        };

        let Some(env) = setup_env().await else {
            return;
        };
        let app = env.seed_app("cas", true).await;
        for provider_type in ["username_password", "oidc"] {
            let user = env.seed_user(true).await;
            env.seed_session(
                &user.session_id,
                &user.user_id,
                &user.username,
                provider_type,
                true,
            )
            .await;
            let query = url::form_urlencoded::Serializer::new(String::new())
                .append_pair("service", &app.service_url)
                .finish();
            let response = call_cas(
                env.state.clone(),
                session_headers(&user.session_id),
                Method::GET,
                &app.app_code,
                "login",
                Some(query),
            )
            .await;
            assert_eq!(response.status(), StatusCode::FOUND, "{provider_type}");
            let target = location(&response).unwrap_or_default();
            assert_eq!(target, reset_password_location());
            assert!(!target.contains("ticket="));
            assert_eq!(env.consent.pending_count(), 0);

            let saved = env
                .saved_redirect(&user.session_id)
                .await
                .expect("saved redirect persisted");
            assert_eq!(
                saved.action.as_deref(),
                Some(format!("/connect/{}/cas/login", app.app_code).as_str())
            );
            let LoginResume::Redirect(resume_url) = resume_after_login(Some(&saved), "csrf") else {
                panic!("expected GET resume redirect");
            };
            let (resume_path, resume_query) = resume_url.split_once('?').expect("resume query");
            assert_eq!(resume_path, format!("/connect/{}/cas/login", app.app_code));
            let resumed_service = url::form_urlencoded::parse(resume_query.as_bytes())
                .find(|(key, _)| key == "service")
                .map(|(_, value)| value.into_owned());
            assert_eq!(resumed_service.as_deref(), Some(app.service_url.as_str()));

            env.set_session_need_change_password(&user.session_id, false)
                .await;
            env.consent
                .record_consent_for_protocol(
                    &app.app_id,
                    &user.user_id,
                    crate::consent::ConsentProtocol::Cas,
                    &[],
                )
                .await
                .unwrap();
            let after_reset = call_cas(
                env.state.clone(),
                session_headers(&user.session_id),
                Method::GET,
                &app.app_code,
                "login",
                Some(format!(
                    "service={}",
                    url::form_urlencoded::byte_serialize(app.service_url.as_bytes())
                        .collect::<String>()
                )),
            )
            .await;
            assert_eq!(after_reset.status(), StatusCode::FOUND);
            let after_location = location(&after_reset).unwrap_or_default();
            assert!(
                after_location.starts_with(&app.service_url),
                "expected CAS redirect to service after reset, got {after_location}"
            );
            let ticket = extract_cas_ticket(&after_location).expect("ticket issued after reset");
            assert!(ticket.starts_with("ST-"));
            env.track_cas_ticket(&ticket);
        }

        let fresh_app = env.seed_app("cas", false).await;
        let normal_user = env.seed_user(false).await;
        env.seed_session(
            &normal_user.session_id,
            &normal_user.user_id,
            &normal_user.username,
            "username_password",
            false,
        )
        .await;
        let query = url::form_urlencoded::Serializer::new(String::new())
            .append_pair("service", &fresh_app.service_url)
            .finish();
        let normal = call_cas(
            env.state.clone(),
            session_headers(&normal_user.session_id),
            Method::GET,
            &fresh_app.app_code,
            "login",
            Some(query),
        )
        .await;
        assert_eq!(normal.status(), StatusCode::FOUND);
        let normal_location = location(&normal).unwrap_or_default();
        let ticket = extract_cas_ticket(&normal_location).expect("normal CAS ticket");
        env.track_cas_ticket(&ticket);
        assert!(body_string(normal).await.is_empty());
        env.cleanup().await;
    }

    #[tokio::test]
    async fn cas_logout_is_not_blocked_by_need_change_password() {
        use crate::test_support::{location, session_headers, setup_env};

        let Some(env) = setup_env().await else {
            return;
        };
        let app = env.seed_app("cas", false).await;
        let user = env.seed_user(true).await;
        env.seed_session(
            &user.session_id,
            &user.user_id,
            &user.username,
            "username_password",
            true,
        )
        .await;
        let query = url::form_urlencoded::Serializer::new(String::new())
            .append_pair("service", &app.service_url)
            .finish();
        let response = call_cas(
            env.state.clone(),
            session_headers(&user.session_id),
            Method::POST,
            &app.app_code,
            "logout",
            Some(query),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            location(&response).as_deref(),
            Some(app.service_url.as_str())
        );
        assert!(
            env.store
                .load_session(&user.session_id)
                .await
                .unwrap()
                .is_none(),
            "CAS logout must still terminate the session"
        );
        env.cleanup().await;
    }

    async fn load_saved_redirect(
        store: &Arc<crate::oidc_client::MemoryOidcClientStore>,
        session_id: &str,
    ) -> brainid_support::security::savedredirect::SavedRedirect {
        let session = store.load_session(session_id).await.unwrap().unwrap();
        serde_json::from_value(
            session
                .attributes
                .get(brainid_support::security::savedredirect::BRAINID_SECURITY_SAVED_REDIRECT)
                .expect("saved redirect attribute")
                .clone(),
        )
        .unwrap()
    }

    #[allow(clippy::too_many_arguments)]
    async fn call_cas_path(
        state: AppState,
        headers: HeaderMap,
        method: Method,
        app_code: &str,
        rest: &str,
        query: Option<String>,
        path: &str,
        resume_fields: Vec<crate::consent::FormField>,
    ) -> Response {
        cas_dispatch_inner(
            state,
            headers,
            method,
            app_code.to_string(),
            rest.to_string(),
            query,
            path.to_string(),
            "test-client".to_string(),
            resume_fields,
        )
        .await
        .unwrap_or_else(|response| response)
    }

    #[tokio::test]
    async fn unified_login_cas_preserves_service_on_unauthenticated_and_reset_resume() {
        use crate::test_support::{location, reset_password_location, session_headers, setup_env};

        let Some(env) = setup_env().await else {
            return;
        };
        let app = env.seed_app("cas", true).await;
        let service_query = url::form_urlencoded::Serializer::new(String::new())
            .append_pair("service", &app.service_url)
            .finish();
        let unified_path = format!("/connect/{}/login", app.app_code);
        let canonical_path = format!("/connect/{}/cas/login", app.app_code);

        let mut html_headers = HeaderMap::new();
        html_headers.insert(header::ACCEPT, HeaderValue::from_static("text/html"));
        let anonymous = call_cas_path(
            env.state.clone(),
            html_headers,
            Method::GET,
            &app.app_code,
            "login",
            Some(service_query.clone()),
            &unified_path,
            Vec::new(),
        )
        .await;
        assert_eq!(anonymous.status(), StatusCode::FOUND);
        let anonymous_session = anonymous
            .extensions()
            .get::<web::SessionCookie>()
            .map(|cookie| cookie.0.clone())
            .expect("anonymous session cookie");
        let saved = load_saved_redirect(&env.store, &anonymous_session).await;
        assert_eq!(saved.action.as_deref(), Some(canonical_path.as_str()));
        assert_eq!(saved.method, "GET");
        assert_eq!(saved.raw_query.as_deref(), Some(service_query.as_str()));
        assert!(
            saved
                .parameters
                .iter()
                .any(|parameter| parameter.key == "service" && parameter.value == app.service_url)
        );

        let user = env.seed_user(true).await;
        env.seed_session(
            &user.session_id,
            &user.user_id,
            &user.username,
            "username_password",
            true,
        )
        .await;
        let reset = call_cas_path(
            env.state.clone(),
            session_headers(&user.session_id),
            Method::GET,
            &app.app_code,
            "login",
            Some(service_query.clone()),
            &unified_path,
            Vec::new(),
        )
        .await;
        assert_eq!(reset.status(), StatusCode::FOUND);
        assert_eq!(
            location(&reset).as_deref(),
            Some(reset_password_location().as_str())
        );
        let saved = load_saved_redirect(&env.store, &user.session_id).await;
        assert_eq!(saved.action.as_deref(), Some(canonical_path.as_str()));
        assert_eq!(saved.raw_query.as_deref(), Some(service_query.as_str()));

        env.set_session_need_change_password(&user.session_id, false)
            .await;
        env.consent
            .record_consent_for_protocol(
                &app.app_id,
                &user.user_id,
                crate::consent::ConsentProtocol::Cas,
                &[],
            )
            .await
            .unwrap();
        let resumed = call_cas_path(
            env.state.clone(),
            session_headers(&user.session_id),
            Method::GET,
            &app.app_code,
            "login",
            saved.raw_query.clone(),
            saved.action.as_deref().unwrap(),
            Vec::new(),
        )
        .await;
        assert_eq!(resumed.status(), StatusCode::FOUND);
        let resumed_location = location(&resumed).unwrap_or_default();
        assert!(
            resumed_location.starts_with(&app.service_url),
            "expected CAS ticket redirect after reset resume, got {resumed_location}"
        );
        let ticket = extract_cas_ticket(&resumed_location).expect("CAS ticket issued");
        env.track_cas_ticket(&ticket);

        let body_user = env.seed_user(false).await;
        env.seed_session(
            &body_user.session_id,
            &body_user.user_id,
            &body_user.username,
            "username_password",
            false,
        )
        .await;
        env.consent
            .record_consent_for_protocol(
                &app.app_id,
                &body_user.user_id,
                crate::consent::ConsentProtocol::Cas,
                &[],
            )
            .await
            .unwrap();
        let post = call_cas_path(
            env.state.clone(),
            session_headers(&body_user.session_id),
            Method::POST,
            &app.app_code,
            "login",
            None,
            &unified_path,
            vec![crate::consent::FormField::new("service", &app.service_url)],
        )
        .await;
        assert_eq!(post.status(), StatusCode::FOUND);
        let post_location = location(&post).unwrap_or_default();
        assert!(
            post_location.starts_with(&app.service_url),
            "expected CAS POST service body param to be preserved, got {post_location}"
        );
        let post_ticket = extract_cas_ticket(&post_location).expect("CAS ticket from POST");
        env.track_cas_ticket(&post_ticket);
        env.cleanup().await;
    }
}
