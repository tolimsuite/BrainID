use std::time::Duration;

use axum::extract::{Request, State};
use axum::http::{HeaderMap, Method, header};
use axum::middleware::Next;
use axum::response::Response;
use base64::Engine;
use brainid_communal::entity::app::AppEntity;
use brainid_communal::enums::app::OpenApiScope;
use brainid_core::web;
use brainid_mgt::admin_guard::{AdminIdentity, RouteAccess as MgtRouteAccess};
use brainid_mgt::state::AppState as MgtState;
use brainid_support::crypto::sha256_hex;
use brainid_support::i18n::Messages;
use serde::Deserialize;
use serde_json::Value;

use crate::AppState;
use crate::access_context::AuthenticatedApp;
use crate::access_token::AccessTokenStore;
use crate::access_token::RedisAccessTokenStore;
use crate::authorization::AppLookup;
use crate::http::openapi_unauthorized;
use crate::repository::app::SqlxAppRepository;
use crate::response::OpenApiResponse;
use crate::status::OpenApiStatus;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DelegatedUser {
    pub id: String,
    pub username: Option<String>,
}

#[derive(Debug, Clone)]
pub struct OpenApiPrincipal {
    pub app: AppEntity,
    pub user: Option<DelegatedUser>,
    pub token_hash: String,
}

impl OpenApiPrincipal {
    pub fn user_id(&self) -> Option<&str> {
        self.user.as_ref().map(|user| user.id.as_str())
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RouteAccess {
    AppOnly,
    UserOnly,
    AppOrUser,
}

pub fn api_suffix(path: &str) -> &str {
    path.strip_prefix(web::API_PREFIX).unwrap_or(path)
}

pub fn route_access(method: &Method, suffix: &str) -> RouteAccess {
    if suffix == "/app/list" {
        return RouteAccess::AppOrUser;
    }
    if suffix == "/app/count" || suffix == "/app/group_list" {
        return RouteAccess::UserOnly;
    }
    if let Some(rest) = suffix.strip_prefix("/app/account/") {
        let static_app_route = rest == "list"
            || rest == "create"
            || rest.starts_with("delete/")
            || rest.starts_with("activate_default/")
            || rest.starts_with("deactivate_default/");
        if !static_app_route {
            return RouteAccess::UserOnly;
        }
        if rest == "list" && *method != Method::GET {
            return RouteAccess::AppOnly;
        }
        return RouteAccess::AppOnly;
    }
    if suffix.starts_with("/user/profile/")
        || matches!(
            suffix,
            "/session/current_user"
                | "/session/list"
                | "/session/remove"
                | "/session/device/remove"
                | "/app/access_request/create"
                | "/app/access_request/my_list"
        )
        || suffix.starts_with("/app/access_request/cancel/")
    {
        return RouteAccess::UserOnly;
    }
    if suffix.starts_with("/account/") {
        return RouteAccess::UserOnly;
    }
    RouteAccess::AppOnly
}

/// Maps an MGT RBAC permission code to the Open-API scope that grants it.
///
/// Security-sensitive MGT permissions (`security:*`, `setting:manage`, administrator and
/// application access-request management) require the stronger `system:read` / `system:write`
/// scopes instead of the coarse `setting` or `application` scopes.
fn scope_from_mgt_permission(permission: &str) -> Option<OpenApiScope> {
    let write = permission.ends_with(":manage") || permission.ends_with(":write");
    let (read_scope, write_scope) = match permission {
        "dashboard:view" => return Some(OpenApiScope::StatisticsRead),
        "audit:view" => return Some(OpenApiScope::AuditRead),
        "app:access_request:view" | "app:access_request:manage" => {
            (OpenApiScope::SystemRead, OpenApiScope::SystemWrite)
        }
        value if value.starts_with("session:") => {
            (OpenApiScope::SessionRead, OpenApiScope::SessionWrite)
        }
        value if value.starts_with("account:identity_source:") => (
            OpenApiScope::IdentitySourceRead,
            OpenApiScope::IdentitySourceWrite,
        ),
        value if value.starts_with("account:") => {
            (OpenApiScope::DirectoryRead, OpenApiScope::DirectoryWrite)
        }
        value if value.starts_with("identity_source:") => (
            OpenApiScope::IdentitySourceRead,
            OpenApiScope::IdentitySourceWrite,
        ),
        value if value.starts_with("app:") => (
            OpenApiScope::ApplicationRead,
            OpenApiScope::ApplicationWrite,
        ),
        value if value.starts_with("authn:") => (OpenApiScope::AuthnRead, OpenApiScope::AuthnWrite),
        value if value.starts_with("security:") => {
            (OpenApiScope::SystemRead, OpenApiScope::SystemWrite)
        }
        value if value.starts_with("setting:") => {
            (OpenApiScope::SettingRead, OpenApiScope::SettingWrite)
        }
        _ => return None,
    };
    Some(if write { write_scope } else { read_scope })
}

/// Resolves the Open-API scope for a management route by reusing the MGT RBAC route table so
/// Open-API authorization can never be coarser than the Admin Console route guards.
fn required_mgt_scope(method: &Method, suffix: &str) -> Option<OpenApiScope> {
    let path = format!("{}{}", web::API_PREFIX, suffix);
    match brainid_mgt::admin_guard::required_route_access(method.as_str(), &path) {
        MgtRouteAccess::Require(permission) => scope_from_mgt_permission(permission),
        MgtRouteAccess::Allow => {
            if suffix.starts_with("/setting/administrator/") {
                Some(OpenApiScope::SystemRead)
            } else if suffix == "/session/current_user" {
                Some(OpenApiScope::AccountRead)
            } else {
                None
            }
        }
        MgtRouteAccess::Deny => None,
    }
}

pub fn required_scope(method: &Method, suffix: &str, user_principal: bool) -> Option<OpenApiScope> {
    let write = !matches!(*method, Method::GET | Method::HEAD | Method::OPTIONS);
    if suffix == "/app/list" {
        return Some(if user_principal {
            OpenApiScope::AccountRead
        } else {
            OpenApiScope::ApplicationRead
        });
    }
    if suffix == "/app/count" || suffix == "/app/group_list" {
        return Some(OpenApiScope::AccountRead);
    }
    if suffix.starts_with("/app/account/") && user_principal {
        return Some(OpenApiScope::AccountRead);
    }
    if suffix.starts_with("/user/profile/") {
        return Some(OpenApiScope::AccountWrite);
    }
    if user_principal && suffix == "/session/list" {
        return Some(OpenApiScope::AccountRead);
    }
    if user_principal && matches!(suffix, "/session/remove" | "/session/device/remove") {
        return Some(OpenApiScope::AccountWrite);
    }
    if user_principal && suffix.starts_with("/app/access_request/") {
        return Some(if suffix == "/app/access_request/my_list" {
            OpenApiScope::AccountRead
        } else {
            OpenApiScope::AccountWrite
        });
    }
    if suffix == "/session/current_user" {
        return Some(OpenApiScope::AccountRead);
    }
    if suffix.starts_with("/account/") {
        return Some(if write {
            OpenApiScope::AccountWrite
        } else {
            OpenApiScope::AccountRead
        });
    }
    if suffix == "/app/account/list" {
        return Some(OpenApiScope::AppAccountRead);
    }
    if suffix.starts_with("/app/account/") {
        return Some(if write {
            OpenApiScope::AppAccountWrite
        } else {
            OpenApiScope::AppAccountRead
        });
    }
    if suffix.starts_with("/integration/") {
        return Some(if write {
            OpenApiScope::IntegrationWrite
        } else {
            OpenApiScope::IntegrationRead
        });
    }
    required_mgt_scope(method, suffix)
}

fn error_response(status: OpenApiStatus) -> Response {
    web::json_response(&OpenApiResponse::<()>::from_status(status))
}

fn token_from_headers(headers: &HeaderMap) -> Option<String> {
    let direct = headers
        .get("x-brainid-access-token")
        .and_then(|value| value.to_str().ok())
        .map(str::trim)
        .filter(|value| !value.is_empty());
    if let Some(token) = direct {
        return Some(token.to_string());
    }
    let authorization = headers
        .get(header::AUTHORIZATION)
        .and_then(|value| value.to_str().ok())
        .map(str::trim)?;
    let (scheme, value) = authorization.split_once(' ')?;
    if !scheme.eq_ignore_ascii_case("Bearer") {
        return None;
    }
    let value = value.trim();
    (!value.is_empty()).then(|| value.to_string())
}

fn is_jwt(token: &str) -> bool {
    token.split('.').count() == 3
}

fn jwt_client_id(token: &str) -> Option<String> {
    let mut parts = token.split('.');
    let _header = parts.next()?;
    let payload = parts.next()?;
    let _signature = parts.next()?;
    if parts.next().is_some() {
        return None;
    }
    let bytes = base64::engine::general_purpose::URL_SAFE_NO_PAD
        .decode(payload)
        .ok()?;
    let value: Value = serde_json::from_slice(&bytes).ok()?;
    let claim = value
        .get("client_id")
        .or_else(|| value.get("azp"))
        .and_then(Value::as_str)
        .or_else(|| {
            value
                .get("aud")
                .and_then(|aud| aud.as_str().or_else(|| aud.as_array()?.first()?.as_str()))
        })?;
    Some(claim.to_string())
}

async fn find_visible_app(
    state: &AppState,
    client_id: &str,
) -> Result<Option<AppEntity>, Response> {
    let apps = SqlxAppRepository::new(state.pool.clone());
    let app = apps.find_by_client_id(client_id).await.map_err(|error| {
        tracing::error!(%error, "{}", Messages::get0("log.open_api.application_lookup_failed"));
        error_response(OpenApiStatus::InternalServerError)
    })?;
    Ok(app.filter(|app| app.enabled == Some(true)))
}

async fn resolve_app_token(
    state: &AppState,
    token: &str,
) -> Result<Option<OpenApiPrincipal>, Response> {
    let tokens = RedisAccessTokenStore::new(state.redis.clone());
    let access_token = AccessTokenStore::find_by_token(&tokens, token)
        .await
        .map_err(|error| {
            tracing::error!(%error, "{}", Messages::get0("log.open_api.access_token_lookup_failed"));
            error_response(OpenApiStatus::InternalServerError)
        })?;
    let Some(access_token) = access_token else {
        return Ok(None);
    };
    let Some(app) = find_visible_app(state, &access_token.client_id).await? else {
        return Ok(None);
    };
    Ok(Some(OpenApiPrincipal {
        app,
        user: None,
        token_hash: sha256_hex(token),
    }))
}

#[derive(Debug, Deserialize)]
struct IntrospectionResponse {
    active: bool,
    #[serde(default)]
    client_id: Option<String>,
    #[serde(default)]
    sub: Option<String>,
    #[serde(default)]
    username: Option<String>,
    #[serde(default)]
    token_type: Option<String>,
}

fn basic_credentials(client_id: &str, client_secret: &str) -> String {
    let encode = |value: &str| -> String {
        url::form_urlencoded::byte_serialize(value.as_bytes()).collect()
    };
    let raw = format!("{}:{}", encode(client_id), encode(client_secret));
    base64::engine::general_purpose::STANDARD.encode(raw)
}

async fn introspect_user_token(
    state: &AppState,
    app: &AppEntity,
    token: &str,
) -> Result<Option<DelegatedUser>, Response> {
    let (Some(client_id), Some(client_secret), Some(app_code)) = (
        app.client_id.as_deref(),
        app.client_secret.as_deref(),
        app.code.as_deref(),
    ) else {
        return Ok(None);
    };
    let mut url = url::Url::parse(&state.auth_base_url).map_err(|error| {
        tracing::error!(%error, "{}", Messages::get0("log.open_api.user_introspection_failed"));
        error_response(OpenApiStatus::InternalServerError)
    })?;
    url.path_segments_mut()
        .map_err(|_| error_response(OpenApiStatus::InternalServerError))?
        .pop_if_empty()
        .push("connect")
        .push(app_code)
        .push("introspect");
    let body = format!(
        "token={}&token_type_hint=access_token",
        url::form_urlencoded::byte_serialize(token.as_bytes()).collect::<String>()
    );
    let response = state
        .http
        .post(url)
        .header(
            header::AUTHORIZATION,
            format!("Basic {}", basic_credentials(client_id, client_secret)),
        )
        .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
        .body(body)
        .timeout(Duration::from_secs(5))
        .send()
        .await
        .map_err(|error| {
            tracing::error!(%error, "{}", Messages::get0("log.open_api.user_introspection_failed"));
            error_response(OpenApiStatus::InternalServerError)
        })?;
    if !response.status().is_success() {
        tracing::warn!(status = %response.status(), "{}", Messages::get0("log.open_api.user_introspection_failed"));
        return Ok(None);
    }
    let introspection: IntrospectionResponse = response.json().await.map_err(|error| {
        tracing::error!(%error, "{}", Messages::get0("log.open_api.user_introspection_failed"));
        error_response(OpenApiStatus::InternalServerError)
    })?;
    if !introspection.active {
        return Ok(None);
    }
    if !introspection
        .token_type
        .as_deref()
        .is_some_and(|value| value.eq_ignore_ascii_case("Bearer"))
    {
        return Ok(None);
    }
    if !introspection
        .client_id
        .as_deref()
        .is_some_and(|value| value.eq_ignore_ascii_case(client_id))
    {
        return Ok(None);
    }
    let Some(user_id) = introspection.sub.filter(|value| !value.trim().is_empty()) else {
        return Ok(None);
    };
    let row: Option<(Option<String>, Option<String>)> = sqlx::query_as(
        "SELECT username_, status_ FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) AND (expire_date IS NULL OR expire_date > CURRENT_DATE) LIMIT 1",
    )
    .bind(&user_id)
    .fetch_optional(&state.pool)
    .await
    .map_err(|error| {
        tracing::error!(%error, "{}", Messages::get0("log.open_api.user_introspection_failed"));
        error_response(OpenApiStatus::InternalServerError)
    })?;
    let Some((username, status)) = row else {
        return Ok(None);
    };
    if !user_status_allows_access(status.as_deref()) {
        return Ok(None);
    }
    Ok(Some(DelegatedUser {
        id: user_id,
        username: username.or(introspection.username),
    }))
}

/// Mirrors AUTH login semantics: only enabled accounts may use delegated Open-API tokens.
/// Legacy rows with a NULL status are treated as enabled.
fn user_status_allows_access(status: Option<&str>) -> bool {
    status.is_none_or(|value| value.trim().eq_ignore_ascii_case("enabled"))
}

async fn resolve_user_token(
    state: &AppState,
    token: &str,
) -> Result<Option<OpenApiPrincipal>, Response> {
    let Some(client_id) = jwt_client_id(token) else {
        return Ok(None);
    };
    let Some(app) = find_visible_app(state, &client_id).await? else {
        return Ok(None);
    };
    let Some(user) = introspect_user_token(state, &app, token).await? else {
        return Ok(None);
    };
    Ok(Some(OpenApiPrincipal {
        app,
        user: Some(user),
        token_hash: sha256_hex(token),
    }))
}

async fn resolve_principal(
    state: &AppState,
    headers: &HeaderMap,
    access: RouteAccess,
) -> Result<OpenApiPrincipal, Response> {
    let Some(token) = token_from_headers(headers) else {
        return Err(openapi_unauthorized());
    };
    let jwt = is_jwt(&token);
    let allowed = match access {
        RouteAccess::AppOnly => !jwt,
        RouteAccess::UserOnly => jwt,
        RouteAccess::AppOrUser => true,
    };
    if !allowed {
        return Err(error_response(if jwt {
            OpenApiStatus::InsufficientScope
        } else {
            OpenApiStatus::UserNotAllowed
        }));
    }
    let principal = if jwt {
        resolve_user_token(state, &token).await?
    } else {
        resolve_app_token(state, &token).await?
    };
    principal.ok_or_else(openapi_unauthorized)
}

pub async fn authenticate_management(
    State(state): State<AppState>,
    mut request: Request,
    next: Next,
) -> Response {
    let suffix = api_suffix(request.uri().path()).to_string();
    let access = route_access(request.method(), &suffix);
    match resolve_principal(&state, request.headers(), access).await {
        Ok(principal) => {
            request
                .extensions_mut()
                .insert(AuthenticatedApp(principal.app.clone()));
            request.extensions_mut().insert(principal);
            next.run(request).await
        }
        Err(response) => response,
    }
}

pub async fn authorize_management(request: Request, next: Next) -> Response {
    let Some(principal) = request.extensions().get::<OpenApiPrincipal>().cloned() else {
        return openapi_unauthorized();
    };
    let suffix = api_suffix(request.uri().path()).to_string();
    let Some(scope) = required_scope(request.method(), &suffix, principal.user.is_some()) else {
        return error_response(OpenApiStatus::InsufficientScope);
    };
    if !principal
        .app
        .open_api_scopes
        .iter()
        .any(|value| value == scope.code_str())
    {
        return error_response(OpenApiStatus::InsufficientScope);
    }
    next.run(request).await
}

pub async fn inject_mgt_identity(mut request: Request, next: Next) -> Response {
    if let Some(principal) = request.extensions().get::<OpenApiPrincipal>().cloned() {
        let user_id = principal.user.as_ref().map(|user| user.id.clone());
        let username = principal
            .user
            .as_ref()
            .and_then(|user| user.username.clone())
            .or_else(|| {
                principal
                    .app
                    .code
                    .clone()
                    .or_else(|| principal.app.client_id.clone())
                    .map(|value| format!("openapi:{value}"))
            });
        let user_type = if user_id.is_some() { "user" } else { "admin" };
        request.extensions_mut().insert(AdminIdentity {
            user_id,
            username,
            session_id: format!("openapi:{}", principal.token_hash),
            user_type: user_type.to_string(),
            auth_type: Some("open_api".to_string()),
            roles: Vec::new(),
            permissions: Vec::new(),
            open_api_scopes: principal.app.open_api_scopes.to_vec(),
            open_api_organization_ids: principal.app.open_api_organization_ids.to_vec(),
        });
    }
    next.run(request).await
}

pub async fn mgt_dynamic_group_refresh(
    State(state): State<MgtState>,
    request: Request,
    next: Next,
) -> Response {
    let path = request.uri().path().to_string();
    let method = request.method().clone();
    let response = next.run(request).await;
    if !method.is_safe()
        && response.status().is_success()
        && affects_dynamic_group_members(&path)
        && let Err(error) = brainid_core::user_group::request_refresh_all(&state.pool).await
    {
        tracing::error!(%error, "{}", Messages::get0("log.mgt.dynamic_group.refresh_failed"));
    }
    response
}

fn affects_dynamic_group_members(path: &str) -> bool {
    let Some(suffix) = path.strip_prefix(web::API_PREFIX) else {
        return false;
    };
    if suffix == "/user_group/preview_rule" {
        return false;
    }
    [
        "/user",
        "/organization",
        "/user_group",
        "/position",
        "/identity_source",
        "/setting/administrator",
        "/synchronizer/event_receive",
    ]
    .iter()
    .any(|prefix| suffix == *prefix || suffix.starts_with(&format!("{prefix}/")))
}

pub async fn mgt_public_dynamic_group_refresh(
    State(state): State<MgtState>,
    request: Request,
    next: Next,
) -> Response {
    mgt_dynamic_group_refresh(State(state), request, next).await
}

pub async fn openapi_account_dynamic_group_refresh(
    State(state): State<AppState>,
    request: Request,
    next: Next,
) -> Response {
    let path = request.uri().path().to_string();
    let method = request.method().clone();
    let response = next.run(request).await;
    let account_change = path
        .strip_prefix(web::API_PREFIX)
        .is_some_and(|suffix| suffix.starts_with("/account/"));
    if account_change
        && !method.is_safe()
        && response.status().is_success()
        && let Err(error) = brainid_core::user_group::request_refresh_all(&state.pool).await
    {
        tracing::error!(
            %error,
            "{}",
            Messages::get0("log.mgt.dynamic_group.refresh_failed")
        );
    }
    response
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn separates_management_and_user_routes() {
        assert_eq!(
            route_access(&Method::GET, "/app/account/list"),
            RouteAccess::AppOnly
        );
        assert_eq!(
            route_access(&Method::GET, "/app/account/app-1"),
            RouteAccess::UserOnly
        );
        assert_eq!(
            route_access(&Method::GET, "/app/list"),
            RouteAccess::AppOrUser
        );
        assert_eq!(
            route_access(&Method::PUT, "/account/change_info"),
            RouteAccess::UserOnly
        );
        assert_eq!(
            route_access(&Method::GET, "/user/list"),
            RouteAccess::AppOnly
        );
        for (method, path) in [
            (Method::GET, "/session/list"),
            (Method::DELETE, "/session/remove"),
            (Method::DELETE, "/session/device/remove"),
            (Method::GET, "/account/login_records"),
            (Method::POST, "/app/access_request/create"),
            (Method::DELETE, "/app/access_request/cancel/req-1"),
            (Method::GET, "/app/access_request/my_list"),
        ] {
            assert_eq!(
                route_access(&method, path),
                RouteAccess::UserOnly,
                "{method} {path}"
            );
        }
        for (method, path) in [
            (Method::GET, "/app/access_request/list"),
            (Method::PUT, "/app/access_request/approve"),
            (Method::PUT, "/app/access_request/reject"),
            (Method::DELETE, "/session/remove_all"),
            (Method::DELETE, "/session/remove_by_device"),
        ] {
            assert_eq!(
                route_access(&method, path),
                RouteAccess::AppOnly,
                "{method} {path}"
            );
        }
    }

    #[test]
    fn maps_uc_session_and_access_request_self_service_to_account_scopes() {
        assert_eq!(
            required_scope(&Method::GET, "/session/list", true),
            Some(OpenApiScope::AccountRead)
        );
        assert_eq!(
            required_scope(&Method::DELETE, "/session/remove", true),
            Some(OpenApiScope::AccountWrite)
        );
        assert_eq!(
            required_scope(&Method::DELETE, "/session/device/remove", true),
            Some(OpenApiScope::AccountWrite)
        );
        assert_eq!(
            required_scope(&Method::GET, "/app/access_request/my_list", true),
            Some(OpenApiScope::AccountRead)
        );
        assert_eq!(
            required_scope(&Method::POST, "/app/access_request/create", true),
            Some(OpenApiScope::AccountWrite)
        );
        assert_eq!(
            required_scope(&Method::DELETE, "/app/access_request/cancel/req-1", true),
            Some(OpenApiScope::AccountWrite)
        );
    }

    #[test]
    fn maps_management_paths_to_explicit_scopes() {
        assert_eq!(
            required_scope(&Method::GET, "/user/list", false),
            Some(OpenApiScope::DirectoryRead)
        );
        assert_eq!(
            required_scope(&Method::POST, "/user/merge", false),
            Some(OpenApiScope::DirectoryWrite)
        );
        assert_eq!(
            required_scope(&Method::GET, "/app/list", false),
            Some(OpenApiScope::ApplicationRead)
        );
        assert_eq!(
            required_scope(&Method::GET, "/app/list", true),
            Some(OpenApiScope::AccountRead)
        );
        assert_eq!(
            required_scope(&Method::POST, "/app/account/create", false),
            Some(OpenApiScope::AppAccountWrite)
        );
        assert_eq!(
            required_scope(&Method::GET, "/app/account/app-1", true),
            Some(OpenApiScope::AccountRead)
        );
        assert_eq!(
            required_scope(&Method::PUT, "/account/change_info", true),
            Some(OpenApiScope::AccountWrite)
        );
        assert_eq!(
            required_scope(&Method::PUT, "/user/profile/change_info", true),
            Some(OpenApiScope::AccountWrite)
        );
        assert_eq!(
            required_scope(&Method::GET, "/audit/list", false),
            Some(OpenApiScope::AuditRead)
        );
        assert_eq!(
            required_scope(&Method::GET, "/setting/administrator/list", false),
            Some(OpenApiScope::SystemRead)
        );
        assert_eq!(
            required_scope(&Method::POST, "/storage/upload", false),
            Some(OpenApiScope::SettingWrite)
        );
        assert_eq!(
            required_scope(&Method::GET, "/storage/get", false),
            Some(OpenApiScope::SettingRead)
        );
        assert_eq!(required_scope(&Method::GET, "/unknown", false), None);
    }

    #[test]
    fn management_scopes_follow_mgt_rbac_route_granularity() {
        let cases: &[(Method, &str, OpenApiScope)] = &[
            // Security-sensitive settings require system scopes, never setting:write.
            (
                Method::GET,
                "/setting/security/basic/config",
                OpenApiScope::SystemRead,
            ),
            (
                Method::POST,
                "/setting/security/basic/save",
                OpenApiScope::SystemWrite,
            ),
            (
                Method::POST,
                "/setting/security/defense_policy/save",
                OpenApiScope::SystemWrite,
            ),
            (
                Method::POST,
                "/setting/security/password_policy/save",
                OpenApiScope::SystemWrite,
            ),
            (
                Method::GET,
                "/setting/security/password_policy/list",
                OpenApiScope::SystemRead,
            ),
            (
                Method::POST,
                "/setting/administrator/role/create",
                OpenApiScope::SystemWrite,
            ),
            (
                Method::POST,
                "/setting/administrator/assign_roles",
                OpenApiScope::SystemWrite,
            ),
            (
                Method::POST,
                "/setting/administrator/reset_password",
                OpenApiScope::SystemWrite,
            ),
            // Non-security settings stay on setting scopes.
            (
                Method::GET,
                "/setting/message/mail_provider/config",
                OpenApiScope::SettingRead,
            ),
            (
                Method::POST,
                "/setting/message/mail_provider/save",
                OpenApiScope::SettingWrite,
            ),
            (
                Method::GET,
                "/setting/message/mail_provider/test",
                OpenApiScope::SettingWrite,
            ),
            (
                Method::POST,
                "/setting/system/save",
                OpenApiScope::SettingWrite,
            ),
            // Admin access-request management requires system scopes, not application scopes.
            (
                Method::GET,
                "/app/access_request/list",
                OpenApiScope::SystemRead,
            ),
            (
                Method::PUT,
                "/app/access_request/approve",
                OpenApiScope::SystemWrite,
            ),
            (
                Method::PUT,
                "/app/access_request/reject",
                OpenApiScope::SystemWrite,
            ),
            (Method::GET, "/app/get/app-1", OpenApiScope::ApplicationRead),
            (Method::PUT, "/app/update", OpenApiScope::ApplicationWrite),
            (
                Method::PUT,
                "/app/save/config",
                OpenApiScope::ApplicationWrite,
            ),
            (
                Method::GET,
                "/identity_source/get/config/is-1",
                OpenApiScope::IdentitySourceRead,
            ),
            (
                Method::PUT,
                "/identity_source/save/config",
                OpenApiScope::IdentitySourceWrite,
            ),
            (Method::GET, "/authn/idp/list", OpenApiScope::AuthnRead),
            (Method::PUT, "/authn/idp/update", OpenApiScope::AuthnWrite),
            (
                Method::GET,
                "/analysis/overview",
                OpenApiScope::StatisticsRead,
            ),
            (Method::GET, "/audit/list", OpenApiScope::AuditRead),
            (Method::GET, "/session/list", OpenApiScope::SessionRead),
            (
                Method::DELETE,
                "/session/remove_all",
                OpenApiScope::SessionWrite,
            ),
            (
                Method::POST,
                "/integration/webhooks",
                OpenApiScope::IntegrationWrite,
            ),
            // Unknown management routes are denied by the MGT default-deny table.
            (Method::GET, "/unknown/module", OpenApiScope::SystemRead),
        ];
        for (method, suffix, expected) in cases {
            let actual = required_scope(method, suffix, false);
            if *suffix == "/unknown/module" {
                assert_eq!(actual, None, "{method} {suffix}");
                continue;
            }
            assert_eq!(actual, Some(*expected), "{method} {suffix}");
        }
    }

    #[test]
    fn security_settings_cannot_be_reached_with_setting_write_only() {
        let required = required_scope(&Method::POST, "/setting/security/basic/save", false);
        assert_eq!(required, Some(OpenApiScope::SystemWrite));
        assert_ne!(required, Some(OpenApiScope::SettingWrite));
        let access_request = required_scope(&Method::GET, "/app/access_request/list", false);
        assert_eq!(access_request, Some(OpenApiScope::SystemRead));
        assert_ne!(access_request, Some(OpenApiScope::ApplicationRead));
    }

    #[test]
    fn delegated_user_tokens_require_enabled_status() {
        assert!(user_status_allows_access(None));
        assert!(user_status_allows_access(Some("enabled")));
        assert!(user_status_allows_access(Some("ENABLED")));
        for blocked in [
            "disabled",
            "locked",
            "expired_locked",
            "password_expired_locked",
            "unknown",
        ] {
            assert!(
                !user_status_allows_access(Some(blocked)),
                "{blocked} must be rejected"
            );
        }
    }

    #[test]
    fn reads_client_identity_from_access_token_audience() {
        let payload =
            base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(r#"{"aud":"client-1"}"#);
        let token = format!("e30.{payload}.signature");
        assert_eq!(jwt_client_id(&token).as_deref(), Some("client-1"));
        let payload =
            base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(r#"{"aud":["client-2"]}"#);
        let token = format!("e30.{payload}.signature");
        assert_eq!(jwt_client_id(&token).as_deref(), Some("client-2"));
    }
}
