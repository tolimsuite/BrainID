use axum::Router;
use axum::body::Bytes;
use axum::extract::{ConnectInfo, Path, RawQuery, Request, State};
use axum::http::{HeaderMap, HeaderValue, StatusCode, header};
use axum::middleware::{self, Next};
use axum::response::Response;
use axum::routing::{delete, get, post, put};
use brainid_communal::entity::account::query::UserListQuery;
use brainid_communal::entity::app::AppEntity;
use brainid_communal::enums::UserStatus;
use brainid_communal::validation::ValidationViolation;
use brainid_core::web;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::PageModel;
use serde::de::DeserializeOwned;
use serde::{Deserialize, Serialize};
use std::net::SocketAddr;

use crate::AppState;
use crate::access_context::{AuthenticatedApp, SqlxAccessContext};
use crate::access_token::{ACCESS_TOKEN_EXPIRES_IN, AccessTokenStore, RedisAccessTokenStore};
use crate::api_models::access_token::{AccessToken, GetAccessTokenRequest, GetAccessTokenResponse};
use crate::api_models::app_account::{AppAccountCreateParam, OapiV1AppAccountQuery};
use crate::api_models::organization::{OrganizationCreateParam, OrganizationUpdateParam};
use crate::api_models::user::{UserCreateParam, UserListQueryParams, UserUpdateParam};
use crate::authorization::{AppLookup, AuthorizationService, generate_access_token};
use crate::error::{ServiceError, ServiceResult};
use crate::password::{Argon2PasswordEncoder, CorePasswordPolicy};
use crate::rate_limit::{
    AccessTokenRateLimitError, AccessTokenRateLimitSettings, RedisAccessTokenRateLimitStore,
    begin_access_token_attempt, clear_access_token_failures, record_access_token_failure,
};
use crate::repository::app::SqlxAppRepository;
use crate::repository::app_account::SqlxAppAccountStore;
use crate::repository::organization::SqlxOrganizationStore;
use crate::repository::user::SqlxUserStore;
use crate::response::OpenApiResponse;
use crate::service::app_account::AppAccountService;
use crate::service::organization::OrganizationService;
use crate::service::user::{MgtUserSessionTerminator, PgDynamicGroupRefresher, UserService};
use crate::status::OpenApiStatus;

pub fn api_path(path: &str) -> String {
    format!("{}{path}", web::API_PREFIX)
}

pub fn openapi_unauthorized() -> Response {
    let body = serde_json::json!({
        "code": OpenApiStatus::InvalidAccessToken.code(),
        "msg": OpenApiStatus::InvalidAccessToken.desc(),
    });
    let mut response = web::json_response(&body);
    *response.status_mut() = StatusCode::UNAUTHORIZED;
    response.headers_mut().insert(
        header::CONTENT_TYPE,
        HeaderValue::from_static("application/json;charset=UTF-8"),
    );
    response
}

fn invalid_parameter_response() -> Response {
    web::json_response(&OpenApiResponse::<()>::from_status(
        OpenApiStatus::InvalidParameter,
    ))
}

fn validation_messages_response(messages: &[String]) -> Response {
    web::json_response(&OpenApiResponse::<()>::error(
        OpenApiStatus::InvalidParameter.code(),
        messages.join("; "),
    ))
}

pub fn validation_violations_response(violations: &[ValidationViolation]) -> Response {
    let messages: Vec<String> = violations
        .iter()
        .map(ValidationViolation::message)
        .collect();
    validation_messages_response(&messages)
}

pub fn service_error_response(error: ServiceError) -> Response {
    let log_message = error.to_string();
    match error {
        ServiceError::OpenApi(exception) => {
            web::json_response(&OpenApiResponse::<()>::from_exception(&exception))
        }
        ServiceError::Validation(violations) => validation_violations_response(&violations),
        ServiceError::AppAccountExist
        | ServiceError::AppAccountNotExist
        | ServiceError::AppDefaultAccountExist
        | ServiceError::PasswordPolicy => {
            tracing::error!(error = %log_message, "{}", brainid_support::i18n::Messages::get0("log.open_api.service_error"));
            web::json_response(&OpenApiResponse::<()>::from_status(
                OpenApiStatus::InternalServerError,
            ))
        }
        ServiceError::Internal(_) => {
            tracing::error!(error = %log_message, "{}", brainid_support::i18n::Messages::get0("log.open_api.internal_error"));
            web::json_response(&OpenApiResponse::<()>::from_status(
                OpenApiStatus::InternalServerError,
            ))
        }
    }
}

fn parse_json<T: DeserializeOwned>(body: &Bytes) -> Result<T, Response> {
    serde_json::from_slice(body).map_err(|_| invalid_parameter_response())
}

fn parse_query<T: DeserializeOwned>(raw: Option<&str>) -> Result<T, Response> {
    serde_urlencoded::from_str(raw.unwrap_or_default()).map_err(|_| invalid_parameter_response())
}

fn parse_page(raw: Option<&str>) -> Result<PageModel, Response> {
    let mut page = PageModel::default();
    for (key, value) in url::form_urlencoded::parse(raw.unwrap_or_default().as_bytes()) {
        match key.as_ref() {
            "current" => {
                page.current = value
                    .parse::<i32>()
                    .map_err(|_| invalid_parameter_response())?;
            }
            "pageSize" => {
                page.page_size = value
                    .parse::<i32>()
                    .map_err(|_| invalid_parameter_response())?;
            }
            _ => {}
        }
    }
    if let Err(violations) = page.validate() {
        let messages: Vec<String> = violations
            .iter()
            .map(|violation| violation.message())
            .collect();
        return Err(validation_messages_response(&messages));
    }
    Ok(page)
}

fn ok<T: Serialize>(result: ServiceResult<T>) -> Response {
    match result {
        Ok(value) => web::json_response(&OpenApiResponse::success(value)),
        Err(error) => service_error_response(error),
    }
}

fn ok_option<T: Serialize>(result: ServiceResult<Option<T>>) -> Response {
    match result {
        Ok(value) => web::json_response(&OpenApiResponse::success_option(value)),
        Err(error) => service_error_response(error),
    }
}

fn ok_empty(result: ServiceResult<()>) -> Response {
    match result {
        Ok(()) => web::json_response(&OpenApiResponse::<()>::success_empty()),
        Err(error) => service_error_response(error),
    }
}

async fn authenticate(state: &AppState, headers: &HeaderMap) -> Result<AppEntity, Response> {
    let token = headers
        .get("x-brainid-access-token")
        .and_then(|value| value.to_str().ok())
        .map(str::trim)
        .unwrap_or_default();
    if token.is_empty() {
        tracing::info!(
            "{}",
            Messages::get0("log.open_api.authorization.session_not_found")
        );
        return Err(openapi_unauthorized());
    }
    let tokens = RedisAccessTokenStore::new(state.redis.clone());
    let access_token = match crate::access_token::AccessTokenStore::find_by_token(&tokens, token)
        .await
    {
        Ok(Some(access_token)) => access_token,
        Ok(None) => {
            tracing::info!(
                "{}",
                Messages::get0("log.open_api.authorization.session_not_found")
            );
            return Err(openapi_unauthorized());
        }
        Err(error) => {
            tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.open_api.access_token_lookup_failed"));
            return Err(service_error_response(ServiceError::Internal(
                error.to_string(),
            )));
        }
    };
    let apps = SqlxAppRepository::new(state.pool.clone());
    let app = match apps.find_by_client_id(&access_token.client_id).await {
        Ok(Some(app)) => app,
        Ok(None) => {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.open_api.authorization.application_not_found",
                    std::slice::from_ref(&access_token.client_id)
                )
            );
            return Err(openapi_unauthorized());
        }
        Err(error) => {
            tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.open_api.application_lookup_failed"));
            return Err(service_error_response(ServiceError::Internal(
                error.to_string(),
            )));
        }
    };
    if app.enabled != Some(true) {
        tracing::info!(
            "{}",
            Messages::get(
                "log.open_api.authorization.application_disabled",
                std::slice::from_ref(&access_token.client_id)
            )
        );
        return Err(openapi_unauthorized());
    }
    tracing::info!(
        "{}",
        Messages::get(
            "log.open_api.authorization.session_found",
            std::slice::from_ref(&access_token.client_id)
        )
    );
    Ok(app)
}

async fn authenticate_request(
    State(state): State<AppState>,
    mut request: Request,
    next: Next,
) -> Response {
    match authenticate(&state, request.headers()).await {
        Ok(app) => {
            request.extensions_mut().insert(AuthenticatedApp(app));
            next.run(request).await
        }
        Err(response) => response,
    }
}

pub async fn access_token(State(state): State<AppState>, request: Request) -> Response {
    let remote_address = request
        .extensions()
        .get::<ConnectInfo<SocketAddr>>()
        .map(|connect| connect.0.ip().to_string());
    let headers = request.headers().clone();
    let body = match axum::body::to_bytes(request.into_body(), 64 * 1024).await {
        Ok(body) => body,
        Err(_) => return invalid_parameter_response(),
    };
    let request = if body.is_empty() {
        None
    } else {
        match serde_json::from_slice::<Option<GetAccessTokenRequest>>(&body) {
            Ok(request) => request,
            Err(_) => return invalid_parameter_response(),
        }
    };
    let client_id = request
        .as_ref()
        .and_then(|request| request.client_id.as_deref())
        .unwrap_or_default()
        .trim()
        .to_string();
    let forwarded: Vec<String> = headers
        .get_all("x-forwarded-for")
        .iter()
        .filter_map(|value| value.to_str().ok())
        .map(str::to_string)
        .collect();
    let forwarded_refs: Vec<&str> = forwarded.iter().map(String::as_str).collect();
    let ip = brainid_audit::request::resolve_client_ip(&forwarded_refs, remote_address.as_deref());
    let limiter = RedisAccessTokenRateLimitStore::new(state.redis.clone());
    let settings = AccessTokenRateLimitSettings::from_env();
    let attempt = match begin_access_token_attempt(&limiter, &settings, &ip, &client_id).await {
        Ok(attempt) => attempt,
        Err(AccessTokenRateLimitError::Limited {
            retry_after_seconds,
        }) => {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.open_api.rate_limit.exceeded",
                    std::slice::from_ref(&client_id),
                )
            );
            return too_many_access_token_requests(retry_after_seconds);
        }
        Err(AccessTokenRateLimitError::Unavailable(message)) => {
            tracing::error!(
                error = %message,
                "{}",
                Messages::get0("log.open_api.rate_limit.unavailable")
            );
            return service_error_response(ServiceError::Internal(message));
        }
    };
    let apps = SqlxAppRepository::new(state.pool.clone());
    let tokens = RedisAccessTokenStore::new(state.redis.clone());
    let service = AuthorizationService {
        apps: &apps,
        tokens: &tokens,
    };
    match service.get_access_token(request).await {
        Ok(response) => {
            if response.code == OpenApiStatus::Success.code() {
                if let Err(error) = clear_access_token_failures(&limiter, &attempt).await {
                    tracing::warn!(
                        error = %error,
                        "{}",
                        Messages::get(
                            "log.open_api.rate_limit.clear_failed",
                            std::slice::from_ref(&client_id)
                        )
                    );
                }
            } else if let Err(error) =
                record_access_token_failure(&limiter, &settings, &attempt).await
            {
                tracing::warn!(
                    error = %error,
                    "{}",
                    Messages::get(
                        "log.open_api.rate_limit.failure_record_failed",
                        std::slice::from_ref(&client_id)
                    )
                );
            }
            web::json_response(&response)
        }
        Err(error) => service_error_response(error),
    }
}

#[derive(Debug, Default, Deserialize)]
struct AccessTokenTargetRequest {
    token: Option<String>,
}

fn current_access_token(headers: &HeaderMap) -> Option<String> {
    headers
        .get("x-brainid-access-token")
        .and_then(|value| value.to_str().ok())
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
}

fn requested_access_token(headers: &HeaderMap, body: &Bytes) -> Result<Option<String>, Response> {
    let requested = if body.is_empty() {
        None
    } else {
        let request: AccessTokenTargetRequest =
            serde_json::from_slice(body).map_err(|_| invalid_parameter_response())?;
        request
            .token
            .map(|value| value.trim().to_string())
            .filter(|value| !value.is_empty())
    };
    Ok(requested.or_else(|| current_access_token(headers)))
}

fn owns_token(authenticated: &AuthenticatedApp, token: &AccessToken) -> bool {
    authenticated
        .0
        .client_id
        .as_deref()
        .is_some_and(|client_id| client_id.eq_ignore_ascii_case(&token.client_id))
}

fn access_token_store_error(error: crate::access_token::AccessTokenStoreError) -> Response {
    service_error_response(ServiceError::Internal(error.to_string()))
}

pub async fn access_token_introspect(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    let target = match requested_access_token(&headers, &body) {
        Ok(Some(target)) => target,
        Ok(None) => return invalid_parameter_response(),
        Err(response) => return response,
    };
    let tokens = RedisAccessTokenStore::new(state.redis.clone());
    let token = match AccessTokenStore::find_by_token(&tokens, &target).await {
        Ok(value) => value,
        Err(error) => return access_token_store_error(error),
    };
    let Some(token) = token.filter(|token| owns_token(&authenticated, token)) else {
        return web::json_response(&OpenApiResponse::success(serde_json::json!({
            "active": false
        })));
    };
    let remaining = match AccessTokenStore::find_remaining_expires_in(&tokens, &token.value).await {
        Ok(value) => value,
        Err(error) => return access_token_store_error(error),
    };
    if remaining <= 0 {
        return web::json_response(&OpenApiResponse::success(serde_json::json!({
            "active": false
        })));
    }
    let expires_at = (chrono::Utc::now() + chrono::Duration::seconds(remaining)).to_rfc3339();
    web::json_response(&OpenApiResponse::success(serde_json::json!({
        "active": true,
        "clientId": token.client_id,
        "expiresIn": remaining,
        "expiresAt": expires_at
    })))
}

pub async fn access_token_revoke(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    let target = match requested_access_token(&headers, &body) {
        Ok(Some(target)) => target,
        Ok(None) => return invalid_parameter_response(),
        Err(response) => return response,
    };
    let tokens = RedisAccessTokenStore::new(state.redis.clone());
    let token = match AccessTokenStore::find_by_token(&tokens, &target).await {
        Ok(value) => value,
        Err(error) => return access_token_store_error(error),
    };
    let Some(token) = token.filter(|token| owns_token(&authenticated, token)) else {
        return web::json_response(&OpenApiResponse::success(false));
    };
    match AccessTokenStore::delete_by_token(&tokens, &token.value).await {
        Ok(()) => web::json_response(&OpenApiResponse::success(true)),
        Err(error) => access_token_store_error(error),
    }
}

pub async fn access_token_renew(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
) -> Response {
    let Some(client_id) = authenticated.0.client_id.clone() else {
        return web::json_response(&OpenApiResponse::<()>::from_status(
            OpenApiStatus::InvalidAccessToken,
        ));
    };
    let tokens = RedisAccessTokenStore::new(state.redis.clone());
    let existing = match AccessTokenStore::find_by_client_id(&tokens, &client_id).await {
        Ok(value) => value,
        Err(error) => return access_token_store_error(error),
    };
    if let Some(existing) = existing
        && let Err(error) = AccessTokenStore::delete_by_token(&tokens, &existing.value).await
    {
        return access_token_store_error(error);
    }
    let value = generate_access_token();
    if let Err(error) = AccessTokenStore::save(
        &tokens,
        &AccessToken::new(client_id, value.clone(), ACCESS_TOKEN_EXPIRES_IN),
    )
    .await
    {
        return access_token_store_error(error);
    }
    web::json_response(&GetAccessTokenResponse {
        access_token: Some(value),
        expires_in: Some(ACCESS_TOKEN_EXPIRES_IN),
        code: OpenApiStatus::Success.code().to_string(),
        msg: OpenApiStatus::Success.desc(),
    })
}

fn too_many_access_token_requests(retry_after_seconds: u64) -> Response {
    let body = GetAccessTokenResponse {
        code: OpenApiStatus::TooManyRequests.code().to_string(),
        msg: Messages::get0("error.open_api.rate_limit_exceeded"),
        ..GetAccessTokenResponse::default()
    };
    let mut response = web::json_response(&body);
    if let Ok(value) = HeaderValue::from_str(&retry_after_seconds.to_string()) {
        response.headers_mut().insert(header::RETRY_AFTER, value);
    }
    response
}

async fn get_app_account_list(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    RawQuery(raw): RawQuery,
) -> Response {
    let page = match parse_page(raw.as_deref()) {
        Ok(page) => page,
        Err(response) => return response,
    };
    let query: OapiV1AppAccountQuery = match parse_query(raw.as_deref()) {
        Ok(query) => query,
        Err(response) => return response,
    };
    let store = SqlxAppAccountStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let service = AppAccountService {
        store: &store,
        access: &context,
    };
    ok(service.get_app_account_list(&page, query).await)
}

async fn create_app_account(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    body: Bytes,
) -> Response {
    let param: AppAccountCreateParam = match parse_json(&body) {
        Ok(param) => param,
        Err(response) => return response,
    };
    if let Err(violations) = param.validate() {
        return validation_violations_response(&violations);
    }
    let store = SqlxAppAccountStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let service = AppAccountService {
        store: &store,
        access: &context,
    };
    ok_empty(service.create_app_account(&param).await.map(|_| ()))
}

async fn delete_app_account(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    Path(id): Path<String>,
) -> Response {
    let store = SqlxAppAccountStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let service = AppAccountService {
        store: &store,
        access: &context,
    };
    ok_empty(service.delete_app_account(&id).await.map(|_| ()))
}

async fn create_organization(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    body: Bytes,
) -> Response {
    let param: OrganizationCreateParam = match parse_json(&body) {
        Ok(param) => param,
        Err(response) => return response,
    };
    if let Err(violations) = param.validate() {
        return validation_violations_response(&violations);
    }
    let store = SqlxOrganizationStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let service = OrganizationService {
        store: &store,
        access: &context,
    };
    ok_empty(service.create_org(&param).await)
}

async fn update_organization(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    body: Bytes,
) -> Response {
    let param: OrganizationUpdateParam = match parse_json(&body) {
        Ok(param) => param,
        Err(response) => return response,
    };
    if let Err(violations) = param.validate() {
        return validation_violations_response(&violations);
    }
    let store = SqlxOrganizationStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let service = OrganizationService {
        store: &store,
        access: &context,
    };
    ok_empty(service.update_org(&param).await)
}

async fn delete_organization(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    Path(id): Path<String>,
) -> Response {
    let store = SqlxOrganizationStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let service = OrganizationService {
        store: &store,
        access: &context,
    };
    ok_empty(service.delete_org(&id).await)
}

async fn update_organization_status(
    state: AppState,
    authenticated: AuthenticatedApp,
    id: String,
    enabled: bool,
) -> Response {
    let store = SqlxOrganizationStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let service = OrganizationService {
        store: &store,
        access: &context,
    };
    ok_empty(service.update_status(&id, enabled).await)
}

async fn enable_organization(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    Path(id): Path<String>,
) -> Response {
    update_organization_status(state, authenticated, id, true).await
}

async fn disable_organization(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    Path(id): Path<String>,
) -> Response {
    update_organization_status(state, authenticated, id, false).await
}

async fn get_child_organization(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    Path(parent_id): Path<String>,
    RawQuery(raw): RawQuery,
) -> Response {
    let page = match parse_page(raw.as_deref()) {
        Ok(page) => page,
        Err(response) => return response,
    };
    let store = SqlxOrganizationStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let service = OrganizationService {
        store: &store,
        access: &context,
    };
    ok(service.get_child_organization(&parent_id, &page).await)
}

async fn get_organization(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    Path(id): Path<String>,
) -> Response {
    let store = SqlxOrganizationStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let service = OrganizationService {
        store: &store,
        access: &context,
    };
    ok(service.get_organization_by_id(&id).await)
}

async fn get_organization_id_by_external_id(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    Path(external_id): Path<String>,
) -> Response {
    let store = SqlxOrganizationStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let service = OrganizationService {
        store: &store,
        access: &context,
    };
    ok(service
        .get_organization_id_by_external_id(&external_id)
        .await)
}

async fn get_user_list(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    RawQuery(raw): RawQuery,
) -> Response {
    let page = match parse_page(raw.as_deref()) {
        Ok(page) => page,
        Err(response) => return response,
    };
    let params: UserListQueryParams = match parse_query(raw.as_deref()) {
        Ok(params) => params,
        Err(response) => return response,
    };
    let query: UserListQuery = params.into_user_list_query();
    let store = SqlxUserStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let encoder = Argon2PasswordEncoder::new();
    let policy = CorePasswordPolicy { pool: &state.pool };
    let dynamic_groups = PgDynamicGroupRefresher::new(&state.pool);
    let session_terminator = MgtUserSessionTerminator { state: &state.mgt };
    let service = UserService {
        store: &store,
        access: &context,
        password_encoder: &encoder,
        password_policy: &policy,
        dynamic_groups: &dynamic_groups,
        session_terminator: &session_terminator,
    };
    ok(service.get_user_list(&page, query).await)
}

async fn get_user(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    Path(id): Path<String>,
) -> Response {
    let store = SqlxUserStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let encoder = Argon2PasswordEncoder::new();
    let policy = CorePasswordPolicy { pool: &state.pool };
    let dynamic_groups = PgDynamicGroupRefresher::new(&state.pool);
    let session_terminator = MgtUserSessionTerminator { state: &state.mgt };
    let service = UserService {
        store: &store,
        access: &context,
        password_encoder: &encoder,
        password_policy: &policy,
        dynamic_groups: &dynamic_groups,
        session_terminator: &session_terminator,
    };
    ok_option(service.get_user(&id).await)
}

#[derive(Debug, Default, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
struct UserIdQuery {
    external_id: Option<String>,
    phone_number: Option<String>,
    email: Option<String>,
    username: Option<String>,
}

async fn get_user_id_by_params(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    RawQuery(raw): RawQuery,
) -> Response {
    let query: UserIdQuery = match parse_query(raw.as_deref()) {
        Ok(query) => query,
        Err(response) => return response,
    };
    let store = SqlxUserStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let encoder = Argon2PasswordEncoder::new();
    let policy = CorePasswordPolicy { pool: &state.pool };
    let dynamic_groups = PgDynamicGroupRefresher::new(&state.pool);
    let session_terminator = MgtUserSessionTerminator { state: &state.mgt };
    let service = UserService {
        store: &store,
        access: &context,
        password_encoder: &encoder,
        password_policy: &policy,
        dynamic_groups: &dynamic_groups,
        session_terminator: &session_terminator,
    };
    ok(service
        .get_user_id_by_params(
            query.external_id.as_deref(),
            query.phone_number.as_deref(),
            query.email.as_deref(),
            query.username.as_deref(),
        )
        .await)
}

async fn create_user(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    body: Bytes,
) -> Response {
    let param: UserCreateParam = match parse_json(&body) {
        Ok(param) => param,
        Err(response) => return response,
    };
    if let Err(violations) = param.validate() {
        return validation_violations_response(&violations);
    }
    let store = SqlxUserStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let encoder = Argon2PasswordEncoder::new();
    let policy = CorePasswordPolicy { pool: &state.pool };
    let dynamic_groups = PgDynamicGroupRefresher::new(&state.pool);
    let session_terminator = MgtUserSessionTerminator { state: &state.mgt };
    let service = UserService {
        store: &store,
        access: &context,
        password_encoder: &encoder,
        password_policy: &policy,
        dynamic_groups: &dynamic_groups,
        session_terminator: &session_terminator,
    };
    ok_empty(service.create_user(&param).await)
}

async fn update_user(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    body: Bytes,
) -> Response {
    let param: UserUpdateParam = match parse_json(&body) {
        Ok(param) => param,
        Err(response) => return response,
    };
    if let Err(violations) = param.validate() {
        return validation_violations_response(&violations);
    }
    let store = SqlxUserStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let encoder = Argon2PasswordEncoder::new();
    let policy = CorePasswordPolicy { pool: &state.pool };
    let dynamic_groups = PgDynamicGroupRefresher::new(&state.pool);
    let session_terminator = MgtUserSessionTerminator { state: &state.mgt };
    let service = UserService {
        store: &store,
        access: &context,
        password_encoder: &encoder,
        password_policy: &policy,
        dynamic_groups: &dynamic_groups,
        session_terminator: &session_terminator,
    };
    ok_empty(service.update_user(&param).await)
}

async fn delete_user(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    Path(id): Path<String>,
) -> Response {
    let store = SqlxUserStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let encoder = Argon2PasswordEncoder::new();
    let policy = CorePasswordPolicy { pool: &state.pool };
    let dynamic_groups = PgDynamicGroupRefresher::new(&state.pool);
    let session_terminator = MgtUserSessionTerminator { state: &state.mgt };
    let service = UserService {
        store: &store,
        access: &context,
        password_encoder: &encoder,
        password_policy: &policy,
        dynamic_groups: &dynamic_groups,
        session_terminator: &session_terminator,
    };
    ok_empty(service.delete_user(&id).await)
}

async fn change_user_status_handler(
    state: AppState,
    authenticated: AuthenticatedApp,
    id: String,
    status: UserStatus,
) -> Response {
    let store = SqlxUserStore::new(state.pool.clone());
    let context = SqlxAccessContext::new(state.pool.clone(), authenticated.0);
    let encoder = Argon2PasswordEncoder::new();
    let policy = CorePasswordPolicy { pool: &state.pool };
    let dynamic_groups = PgDynamicGroupRefresher::new(&state.pool);
    let session_terminator = MgtUserSessionTerminator { state: &state.mgt };
    let service = UserService {
        store: &store,
        access: &context,
        password_encoder: &encoder,
        password_policy: &policy,
        dynamic_groups: &dynamic_groups,
        session_terminator: &session_terminator,
    };
    ok_empty(service.change_user_status(&id, status).await)
}

async fn enable_user(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    Path(id): Path<String>,
) -> Response {
    change_user_status_handler(state, authenticated, id, UserStatus::Enabled).await
}

async fn disable_user(
    State(state): State<AppState>,
    axum::Extension(authenticated): axum::Extension<AuthenticatedApp>,
    Path(id): Path<String>,
) -> Response {
    change_user_status_handler(state, authenticated, id, UserStatus::Disabled).await
}

fn actuator_json(body: serde_json::Value) -> Response {
    let bytes = serde_json::to_vec(&body).unwrap_or_default();
    let mut response = Response::new(axum::body::Body::from(bytes));
    response.headers_mut().insert(
        header::CONTENT_TYPE,
        HeaderValue::from_static("application/vnd.brainid.actuator.v3+json"),
    );
    response
}

async fn health() -> Response {
    actuator_json(serde_json::json!({ "groups": ["liveness", "readiness"], "status": "UP" }))
}

async fn readiness() -> Response {
    actuator_json(serde_json::json!({ "status": "UP" }))
}

async fn api_fallback(State(state): State<AppState>, request: Request) -> Response {
    if request.uri().path().starts_with("/apis/") {
        match authenticate(&state, request.headers()).await {
            Ok(_) => {
                let mut response = web::json_response(&serde_json::json!({ "status": 404 }));
                *response.status_mut() = StatusCode::NOT_FOUND;
                response
            }
            Err(response) => response,
        }
    } else {
        let mut response = web::json_response(&serde_json::json!({ "status": 404 }));
        *response.status_mut() = StatusCode::NOT_FOUND;
        response
    }
}

pub fn router(state: AppState) -> Router {
    let mgt_state = state.mgt.clone();
    let protected = Router::new()
        .route(
            &api_path("/account/app/account/list"),
            get(get_app_account_list),
        )
        .route(
            &api_path("/account/app/account/create"),
            post(create_app_account),
        )
        .route(
            &api_path("/account/app/account/delete/{id}"),
            delete(delete_app_account),
        )
        .route(
            &api_path("/account/organization/create"),
            post(create_organization),
        )
        .route(
            &api_path("/account/organization/update"),
            put(update_organization),
        )
        .route(
            &api_path("/account/organization/delete/{id}"),
            delete(delete_organization),
        )
        .route(
            &api_path("/account/organization/enable/{id}"),
            put(enable_organization),
        )
        .route(
            &api_path("/account/organization/disable/{id}"),
            put(disable_organization),
        )
        .route(
            &api_path("/account/organization/{parentId}/lst"),
            get(get_child_organization),
        )
        .route(
            &api_path("/account/organization/{id}"),
            get(get_organization),
        )
        .route(
            &api_path("/account/organization/{externalId}/id"),
            get(get_organization_id_by_external_id),
        )
        .route(&api_path("/account/user/list"), get(get_user_list))
        .route(
            &api_path("/account/user/user_id"),
            get(get_user_id_by_params),
        )
        .route(&api_path("/account/user/{id}"), get(get_user))
        .route(&api_path("/account/user/create"), post(create_user))
        .route(&api_path("/account/user/update"), put(update_user))
        .route(&api_path("/account/user/delete/{id}"), delete(delete_user))
        .route(&api_path("/account/user/enable/{id}"), put(enable_user))
        .route(&api_path("/account/user/disable/{id}"), put(disable_user))
        .route(
            &api_path("/auth/access_token/introspect"),
            post(access_token_introspect),
        )
        .route(
            &api_path("/auth/access_token/revoke"),
            post(access_token_revoke),
        )
        .route(
            &api_path("/auth/access_token/renew"),
            post(access_token_renew),
        )
        .layer(middleware::from_fn_with_state(
            state.clone(),
            crate::audit::audit_middleware,
        ))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            crate::lock_middleware::lock_middleware,
        ))
        .route_layer(middleware::from_fn_with_state(
            state.clone(),
            authenticate_request,
        ))
        .with_state(state.clone());

    let mgt_protected = brainid_mgt::handlers::router_without_app_list()
        .layer(middleware::from_fn_with_state(
            mgt_state.clone(),
            brainid_mgt::audit::audit_middleware,
        ))
        .layer(middleware::from_fn_with_state(
            mgt_state.clone(),
            brainid_mgt::lock_middleware::lock_middleware,
        ))
        .layer(middleware::from_fn_with_state(
            mgt_state.clone(),
            crate::principal::mgt_dynamic_group_refresh,
        ))
        .with_state(mgt_state.clone());

    let user_routes = Router::new()
        .route(
            &api_path("/account/change_info"),
            put(crate::account_gateway::change_info),
        )
        .route(
            &api_path("/account/prepare_change_password"),
            post(crate::account_gateway::prepare_change_password),
        )
        .route(
            &api_path("/account/change_password"),
            put(crate::account_gateway::change_password),
        )
        .route(
            &api_path("/account/reset_password"),
            put(crate::account_gateway::reset_password),
        )
        .route(
            &api_path("/account/prepare_change_phone"),
            post(crate::account_gateway::prepare_change_phone),
        )
        .route(
            &api_path("/account/change_phone"),
            put(crate::account_gateway::change_phone),
        )
        .route(
            &api_path("/account/prepare_change_email"),
            post(crate::account_gateway::prepare_change_email),
        )
        .route(
            &api_path("/account/change_email"),
            put(crate::account_gateway::change_email),
        )
        .route(
            &api_path("/account/bound_idp"),
            get(crate::account_gateway::bound_idp),
        )
        .route(
            &api_path("/account/unbind_idp/{id}"),
            delete(crate::account_gateway::unbind_idp),
        )
        .route(
            &api_path("/app/list"),
            get(crate::app_gateway::app_list_dispatch),
        )
        .route(&api_path("/app/count"), get(crate::app_gateway::app_count))
        .route(
            &api_path("/app/group_list"),
            get(crate::app_gateway::app_group_list),
        )
        .route(
            &api_path("/app/account/{appId}"),
            get(crate::app_gateway::app_accounts),
        )
        .route(
            &api_path("/account/login_records"),
            get(crate::account_gateway::login_records),
        )
        .route(
            &api_path("/app/access_request/create"),
            post(crate::app_gateway::access_request_create),
        )
        .route(
            &api_path("/app/access_request/cancel/{id}"),
            delete(crate::app_gateway::access_request_cancel),
        )
        .route(
            &api_path("/app/access_request/my_list"),
            get(crate::app_gateway::access_request_my_list),
        )
        .route(
            &api_path("/session/list"),
            get(crate::session_gateway::session_list),
        )
        .route(
            &api_path("/session/remove"),
            delete(crate::session_gateway::session_remove),
        )
        .route(
            &api_path("/session/device/remove"),
            delete(crate::session_gateway::session_device_remove),
        )
        .with_state(state.clone())
        .layer(middleware::from_fn_with_state(
            state.clone(),
            crate::principal::openapi_account_dynamic_group_refresh,
        ));

    let management = Router::new()
        .merge(mgt_protected)
        .merge(user_routes)
        .merge(brainid_mgt::handlers::profile::public_router().with_state(mgt_state.clone()))
        .merge(
            Router::new()
                .route(
                    &api_path("/integration/config"),
                    get(crate::integration::config_get).put(crate::integration::config_update),
                )
                .route(
                    &api_path("/integration/webhooks"),
                    get(crate::integration::webhook_list).post(crate::integration::webhook_create),
                )
                .route(
                    &api_path("/integration/webhooks/event_types"),
                    get(crate::integration::webhook_event_types),
                )
                .route(
                    &api_path("/integration/webhooks/{id}"),
                    put(crate::integration::webhook_update)
                        .delete(crate::integration::webhook_delete),
                )
                .route(
                    &api_path("/integration/webhooks/{id}/test"),
                    post(crate::integration::webhook_test),
                )
                .route(
                    &api_path("/integration/webhooks/{id}/deliveries"),
                    get(crate::integration::webhook_deliveries),
                )
                .route(
                    &api_path("/integration/scim/v2/ServiceProviderConfig"),
                    get(crate::integration::scim_service_provider_config),
                )
                .route(
                    &api_path("/integration/scim/v2/Users"),
                    get(crate::integration::scim_users),
                )
                .route(
                    &api_path("/integration/scim/v2/Users/{id}"),
                    get(crate::integration::scim_user),
                )
                .route(
                    &api_path("/integration/scim/v2/Groups"),
                    get(crate::integration::scim_groups),
                )
                .route(
                    &api_path("/integration/scim/v2/Groups/{id}"),
                    get(crate::integration::scim_group),
                )
                .route(
                    &api_path("/integration/export/{resource}"),
                    get(crate::integration::export_resource),
                )
                .with_state(state.clone()),
        )
        .layer(middleware::from_fn(crate::principal::inject_mgt_identity))
        .layer(middleware::from_fn(crate::principal::authorize_management))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            crate::principal::authenticate_management,
        ));

    let public_routes = Router::new()
        .route(
            &api_path("/login/config"),
            get(crate::app_gateway::login_config),
        )
        .route(
            &api_path("/account/forget_password_code"),
            get(crate::password_reset_gateway::forget_password_code),
        )
        .route(
            &api_path("/account/prepare_forget_password"),
            post(crate::password_reset_gateway::prepare_forget_password),
        )
        .route(
            &api_path("/account/forget_password"),
            put(crate::password_reset_gateway::forget_password),
        )
        .layer(middleware::from_fn(
            brainid_mgt::rate_limit::resolve_client_ip_middleware,
        ))
        .with_state(state.clone());

    let mgt_public = Router::new()
        .route(
            &api_path("/public_secret"),
            get(brainid_mgt::public_secret::public_secret),
        )
        .route(
            &api_path("/session/current_status"),
            get(brainid_mgt::handlers::session::current_status),
        )
        .merge(brainid_mgt::handlers::identity_source::public_router())
        .layer(middleware::from_fn_with_state(
            mgt_state.clone(),
            crate::principal::mgt_public_dynamic_group_refresh,
        ))
        .with_state(mgt_state);

    let auth_routes = Router::new()
        .route(&api_path("/auth/access_token"), post(access_token))
        .with_state(state.clone());
    let fallback = Router::new()
        .fallback(api_fallback)
        .with_state(state.clone());

    Router::new()
        .merge(auth_routes)
        .merge(protected)
        .merge(management)
        .merge(public_routes)
        .merge(mgt_public)
        .route("/actuator/health", get(health))
        .route("/actuator/health/readiness", get(readiness))
        .route("/actuator/health/liveness", get(readiness))
        .fallback_service(fallback)
        .layer(middleware::from_fn(web::context_middleware))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn test_router_state() -> AppState {
        let pool = sqlx::postgres::PgPoolOptions::new()
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .unwrap();
        let redis = redis::Client::open("redis://127.0.0.1:1")
            .unwrap()
            .get_connection_manager_lazy(redis::aio::ConnectionManagerConfig::new())
            .unwrap();
        let audit = brainid_audit::runtime::AuditRuntime::from_env(pool.clone());
        let mgt = brainid_mgt::state::AppState {
            pool: pool.clone(),
            redis: redis.clone(),
            rabbitmq: None,
            audit: audit.clone(),
            identity_sources: std::sync::Arc::new(std::sync::OnceLock::new()),
            oidc_client: brainid_mgt::oidc_client::OidcClientState::production(
                pool.clone(),
                redis.clone(),
            ),
        };
        let uc = brainid_uc::AppState {
            pool: pool.clone(),
            redis: redis.clone(),
            oidc_client: brainid_uc::oidc_client::OidcClientState::production(
                pool.clone(),
                redis.clone(),
            ),
            rabbitmq: None,
            audit: audit.clone(),
        };
        let otp = std::sync::Arc::new(
            brainid_auth::infra::CoreOtpPort::new_with_rabbitmq(
                "redis://127.0.0.1:1",
                std::collections::HashMap::new(),
                None,
            )
            .unwrap(),
        );
        let password_reset =
            std::sync::Arc::new(brainid_auth::password_reset::PasswordResetService::new(
                std::sync::Arc::new(brainid_auth::infra::PgUserRepository::new(pool.clone())),
                otp,
                std::sync::Arc::new(brainid_auth::infra::RedisSessionStore::new(redis.clone())),
                std::sync::Arc::new(brainid_auth::password::Argon2PasswordEncoder),
                std::sync::Arc::new(brainid_auth::infra::PgPasswordPolicy::new(pool.clone())),
                std::sync::Arc::new(brainid_auth::session_termination::PgSessionRevocation::new(
                    redis.clone(),
                    None,
                    None,
                    pool.clone(),
                )),
            ));
        AppState {
            pool,
            redis,
            audit,
            mgt,
            uc,
            password_reset,
            http: reqwest::Client::new(),
            auth_base_url: "http://127.0.0.1:1".to_string(),
        }
    }

    #[tokio::test]
    async fn router_builds_with_management_and_user_routes() {
        let _ = router(test_router_state());
    }

    #[tokio::test]
    async fn uc_self_service_and_profile_password_reset_routes_reach_registered_handlers() {
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let address = listener.local_addr().unwrap();
        let server = tokio::spawn(async move {
            axum::serve(listener, router(test_router_state()))
                .await
                .unwrap();
        });
        let client = reqwest::Client::builder()
            .timeout(std::time::Duration::from_secs(10))
            .build()
            .unwrap();

        for (method, suffix) in [
            ("GET", "/session/list"),
            ("DELETE", "/session/remove"),
            ("DELETE", "/session/device/remove"),
            ("GET", "/account/login_records"),
            ("POST", "/app/access_request/create"),
            ("DELETE", "/app/access_request/cancel/req-1"),
            ("GET", "/app/access_request/my_list"),
        ] {
            let response = client
                .request(
                    method.parse().unwrap(),
                    format!("http://{address}{}{suffix}", web::API_PREFIX),
                )
                .header("authorization", "Bearer opaque-token")
                .header("content-type", "application/json")
                .body("{}")
                .send()
                .await
                .unwrap();
            let status = response.status();
            let body = response
                .json::<serde_json::Value>()
                .await
                .unwrap_or_default();
            assert_eq!(status, StatusCode::OK, "{method} {suffix}: {body}");
            assert_eq!(
                body.get("code").and_then(serde_json::Value::as_str),
                Some(crate::status::OpenApiStatus::UserNotAllowed.code()),
                "{method} {suffix} did not reach UserOnly route middleware: {body}"
            );
        }

        for (method, url_suffix) in [
            (
                "GET",
                "/user/profile/forget_password_code?recipient=invalid",
            ),
            ("POST", "/user/profile/prepare_forget_password"),
            ("PUT", "/user/profile/forget_password"),
        ] {
            let response = client
                .request(
                    method.parse().unwrap(),
                    format!("http://{address}{}{url_suffix}", web::API_PREFIX),
                )
                .header("authorization", "Bearer opaque-non-jwt-token")
                .header("content-type", "application/json")
                .body("{}")
                .send()
                .await
                .unwrap();
            let status = response.status();
            let body = response
                .json::<serde_json::Value>()
                .await
                .unwrap_or_default();
            assert_eq!(
                body.get("code").and_then(serde_json::Value::as_str),
                Some(crate::status::OpenApiStatus::UserNotAllowed.code()),
                "{method} {url_suffix} should be routed under UserOnly (status {status}, body {body})"
            );
        }

        server.abort();
    }

    #[tokio::test]
    async fn throttled_access_token_keeps_http_200_and_legacy_envelope() {
        let response = too_many_access_token_requests(30);
        assert_eq!(response.status(), StatusCode::OK);
        assert_eq!(
            response
                .headers()
                .get(header::RETRY_AFTER)
                .and_then(|value| value.to_str().ok()),
            Some("30")
        );
        let body = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let value: serde_json::Value = serde_json::from_slice(&body).unwrap();
        assert_eq!(value["code"], "10009");
        assert_eq!(
            value["msg"],
            Messages::get0("error.open_api.rate_limit_exceeded")
        );
        assert!(value.get("access_token").is_none());
    }
}
