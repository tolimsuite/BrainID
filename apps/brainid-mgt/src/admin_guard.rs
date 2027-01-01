use std::collections::HashMap;

use axum::extract::{Request, State};
use axum::http::{StatusCode, header};
use axum::middleware::Next;
use axum::response::Response;
use brainid_core::security::admin_rbac::{self, AdminAuthorization, AdminRoleGrant};
use brainid_core::web;
use brainid_support::i18n::Messages;
use brainid_support::security::userdetails::UserType;
use serde_json::Value;

use crate::state::AppState;

pub const SESSION_NAMESPACE: &str = "brainid:mgt:session:sessions:";
pub const BRAINID_SECURITY_CONTEXT: &str = "BRAINID_SECURITY_CONTEXT";

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct AdminIdentity {
    pub user_id: Option<String>,
    pub username: Option<String>,
    pub session_id: String,
    pub user_type: String,
    pub auth_type: Option<String>,
    pub roles: Vec<AdminRoleGrant>,
    pub permissions: Vec<String>,
    /// Scopes granted to the calling application when the request arrives through Open-API.
    pub open_api_scopes: Vec<String>,
    /// Organization restrictions of the calling application when the request arrives through Open-API.
    pub open_api_organization_ids: Vec<String>,
}

impl AdminIdentity {
    pub fn has_permission(&self, permission: &str) -> bool {
        self.permissions.iter().any(|granted| {
            granted == admin_rbac::ADMIN_PERMISSION_WILDCARD || granted == permission
        })
    }

    pub fn is_super_admin(&self) -> bool {
        self.has_permission(admin_rbac::ADMIN_PERMISSION_WILDCARD)
    }

    /// Returns whether this caller is an Open-API application identity rather than an MGT session.
    pub fn is_open_api(&self) -> bool {
        self.auth_type.as_deref() == Some("open_api")
    }

    /// A super administrator covers every permission; other callers only cover permissions
    /// they already hold themselves.
    pub fn covers_permissions(&self, required: &[String]) -> bool {
        self.is_super_admin()
            || required
                .iter()
                .all(|permission| self.has_permission(permission))
    }

    pub fn holds_open_api_scope(&self, scope: &str) -> bool {
        self.open_api_scopes.iter().any(|granted| granted == scope)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RouteAccess {
    Allow,
    Require(&'static str),
    Deny,
}

fn starts_with_segment(path: &str, prefix: &str) -> bool {
    path.strip_prefix(prefix)
        .is_some_and(|rest| rest.is_empty() || rest.starts_with('/'))
}

fn view_or_manage(read: bool, view: &'static str, manage: &'static str) -> RouteAccess {
    if read {
        RouteAccess::Require(view)
    } else {
        RouteAccess::Require(manage)
    }
}

pub fn required_route_access(method: &str, path: &str) -> RouteAccess {
    let Some(suffix) = path.strip_prefix(web::API_PREFIX) else {
        return RouteAccess::Deny;
    };
    let method = method.to_ascii_uppercase();
    let read = method == "GET";

    if suffix == "/logout" || suffix.starts_with("/logout/") {
        return RouteAccess::Allow;
    }
    if suffix == "/session/current_user" && read {
        return RouteAccess::Allow;
    }
    if starts_with_segment(suffix, "/user/profile") {
        return RouteAccess::Allow;
    }
    if suffix == "/setting/administrator/current" && read {
        return RouteAccess::Allow;
    }

    if starts_with_segment(suffix, "/analysis") {
        return if read {
            RouteAccess::Require("dashboard:view")
        } else {
            RouteAccess::Deny
        };
    }
    if starts_with_segment(suffix, "/session") {
        return view_or_manage(read, "session:view", "session:manage");
    }
    if starts_with_segment(suffix, "/user_group") {
        return view_or_manage(read, "account:user_group:view", "account:user_group:manage");
    }
    if starts_with_segment(suffix, "/position") {
        return view_or_manage(read, "account:position:view", "account:position:manage");
    }
    if starts_with_segment(suffix, "/custom_field") {
        return view_or_manage(
            read,
            "account:custom_field:view",
            "account:custom_field:manage",
        );
    }
    if starts_with_segment(suffix, "/user") || starts_with_segment(suffix, "/organization") {
        return view_or_manage(read, "account:user:view", "account:user:manage");
    }
    if starts_with_segment(suffix, "/identity_source") {
        return view_or_manage(
            read,
            "account:identity_source:view",
            "account:identity_source:manage",
        );
    }
    if starts_with_segment(suffix, "/app/access_request") {
        return view_or_manage(read, "app:access_request:view", "app:access_request:manage");
    }
    if starts_with_segment(suffix, "/app") {
        return view_or_manage(read, "app:view", "app:manage");
    }
    if starts_with_segment(suffix, "/audit") {
        return if read {
            RouteAccess::Require("audit:view")
        } else {
            RouteAccess::Deny
        };
    }
    if starts_with_segment(suffix, "/authn") {
        return view_or_manage(read, "authn:view", "authn:manage");
    }
    if starts_with_segment(suffix, "/setting/security/basic")
        || starts_with_segment(suffix, "/setting/security/defense_policy")
    {
        return view_or_manage(read, "security:setting:view", "security:setting:manage");
    }
    if starts_with_segment(suffix, "/setting/security/password_policy") {
        return view_or_manage(
            read,
            "security:password_policy:view",
            "security:password_policy:manage",
        );
    }
    if starts_with_segment(suffix, "/setting/administrator") {
        return view_or_manage(
            read,
            "security:administrator:view",
            "security:administrator:manage",
        );
    }
    if suffix == "/setting/message/mail_provider/test"
        || suffix == "/setting/message/sms_provider/test"
    {
        return RouteAccess::Require("setting:manage");
    }
    if starts_with_segment(suffix, "/setting/system")
        || starts_with_segment(suffix, "/setting/message")
        || starts_with_segment(suffix, "/setting/storage")
        || starts_with_segment(suffix, "/setting/geo_ip")
        || starts_with_segment(suffix, "/setting/mail_template")
        || starts_with_segment(suffix, "/setting/sms_template")
    {
        return view_or_manage(read, "setting:view", "setting:manage");
    }
    if suffix == "/storage/get" && read {
        return RouteAccess::Require("setting:view");
    }
    if suffix == "/storage/upload" && method == "POST" {
        return RouteAccess::Require("setting:manage");
    }
    RouteAccess::Deny
}

fn string_field(value: &Value, key: &str) -> Option<String> {
    value.get(key).and_then(Value::as_str).map(str::to_string)
}

pub fn admin_identity_from_context(context: &Value, session_id: &str) -> Option<AdminIdentity> {
    let principal = context.get("authentication")?.get("principal")?;
    let user_type = principal.get("userType");
    let is_admin = match user_type {
        Some(Value::String(value)) => value == "admin",
        Some(Value::Object(_)) => {
            user_type
                .and_then(|value| value.get("type"))
                .and_then(Value::as_str)
                == Some("admin")
        }
        _ => false,
    };
    let authority_admin = principal
        .get("authorities")
        .and_then(Value::as_array)
        .is_some_and(|values| {
            values.iter().any(|value| {
                value.as_str() == Some("admin")
                    || value.get("authority").and_then(Value::as_str) == Some("admin")
            })
        });
    if !is_admin && !authority_admin {
        return None;
    }
    let user_type = match principal.get("userType") {
        Some(Value::String(value)) => value.clone(),
        Some(Value::Object(_)) => principal
            .get("userType")
            .and_then(|value| value.get("type"))
            .and_then(Value::as_str)
            .unwrap_or(UserType::ADMIN_TYPE)
            .to_string(),
        _ => UserType::ADMIN_TYPE.to_string(),
    };
    let auth_type = context
        .get("authentication")
        .and_then(|authentication| authentication.get("details"))
        .and_then(|details| details.get("authenticationProvider"))
        .and_then(|provider| provider.get("type"))
        .and_then(Value::as_str)
        .map(str::to_string);
    Some(AdminIdentity {
        user_id: string_field(principal, "id"),
        username: string_field(principal, "username"),
        session_id: session_id.to_string(),
        user_type,
        auth_type,
        roles: Vec::new(),
        permissions: Vec::new(),
        open_api_scopes: Vec::new(),
        open_api_organization_ids: Vec::new(),
    })
}

pub fn parse_security_context(entries: &HashMap<String, String>) -> Option<Value> {
    let raw = entries
        .get(&format!("sessionAttr:{BRAINID_SECURITY_CONTEXT}"))
        .or_else(|| entries.get(BRAINID_SECURITY_CONTEXT))?;
    let mut value: Value = serde_json::from_str(raw).ok()?;
    if let Some(text) = value.as_str() {
        value = serde_json::from_str(text).ok()?;
    }
    Some(value)
}

pub fn session_expired(entries: &HashMap<String, String>, now_millis: i64) -> bool {
    let max_interval = entries
        .get("maxInactiveInterval")
        .and_then(|value| value.trim().trim_matches('"').parse::<i64>().ok());
    let last_accessed = entries
        .get("lastAccessedTime")
        .and_then(|value| value.trim().trim_matches('"').parse::<i64>().ok());
    match (max_interval, last_accessed) {
        (Some(interval), Some(last)) if interval >= 0 => {
            now_millis.saturating_sub(last) > interval.saturating_mul(1000)
        }
        _ => false,
    }
}

enum SessionState {
    Missing,
    Existing,
    Admin(Box<AdminIdentity>),
}

fn security_context_value(value: &Value) -> Option<Value> {
    let value = match value {
        Value::String(text) => serde_json::from_str::<Value>(text).ok()?,
        other => other.clone(),
    };
    match value {
        Value::String(text) => serde_json::from_str(&text).ok(),
        other => Some(other),
    }
}

async fn session_state(state: &AppState, headers: &header::HeaderMap) -> SessionState {
    let Some(session_id) = cookies_session_id(headers) else {
        return SessionState::Missing;
    };
    let session = match state.oidc_client.store.load_session(&session_id).await {
        Ok(Some(session)) => session,
        Ok(None) => return SessionState::Missing,
        Err(error) => {
            tracing::error!(
                %error,
                "{}",
                Messages::get0("log.mgt.session.read_failed")
            );
            return SessionState::Missing;
        }
    };
    let Some(context) = session.attributes.get(BRAINID_SECURITY_CONTEXT) else {
        return SessionState::Existing;
    };
    let Some(context) = security_context_value(context) else {
        return SessionState::Existing;
    };
    match admin_identity_from_context(&context, &session_id) {
        Some(identity) => SessionState::Admin(Box::new(identity)),
        None => SessionState::Existing,
    }
}

pub fn cookies_session_id(headers: &header::HeaderMap) -> Option<String> {
    let cookie = headers
        .get(header::COOKIE)
        .and_then(|value| value.to_str().ok())?;
    let value = web::cookie_value(cookie, web::SESSION_COOKIE_NAME)?;
    if value.starts_with("v1.") {
        web::parse_session_cookie(&value)
    } else if value.is_empty() {
        None
    } else {
        Some(value)
    }
}

fn existing_session_unauthorized_response() -> Response {
    let mut response = web::unauthorized_response();
    response.extensions_mut().remove::<web::SessionCookie>();
    response
}

fn forbidden_response() -> Response {
    let body = serde_json::json!({
        "message": Messages::get0("error.mgt.authorization.forbidden"),
        "requestId": brainid_support::trace::current(),
        "result": serde_json::Value::Null,
        "status": "403",
        "success": false,
    });
    let mut response = web::json_response(&body);
    *response.status_mut() = StatusCode::FORBIDDEN;
    response
}

fn log_authorization_denied(identity: &AdminIdentity, method: &str, path: &str, permission: &str) {
    let subject_id = identity.user_id.as_deref().unwrap_or("-");
    tracing::warn!(
        method,
        path,
        permission,
        subject_id,
        "{}",
        Messages::get0("log.mgt.authorization.permission_denied")
    );
}

pub async fn require_admin(
    State(state): State<AppState>,
    mut request: Request,
    next: Next,
) -> Response {
    match session_state(&state, request.headers()).await {
        SessionState::Admin(mut identity) => {
            let authorization = match identity.user_id.as_deref() {
                Some(user_id) => {
                    match admin_rbac::load_admin_authorization(&state.pool, user_id).await {
                        Ok(authorization) => authorization,
                        Err(error) => {
                            tracing::error!(
                                %error,
                                subject_id = user_id,
                                "{}",
                                Messages::get0("log.mgt.authorization.load_failed")
                            );
                            return forbidden_response();
                        }
                    }
                }
                None => AdminAuthorization::default(),
            };
            identity.roles = authorization.roles;
            identity.permissions = authorization.permissions;
            let method = request.method().as_str().to_ascii_uppercase();
            let path = request.uri().path().to_string();
            match required_route_access(&method, &path) {
                RouteAccess::Allow => {}
                RouteAccess::Require(permission) => {
                    if !identity.has_permission(permission) {
                        log_authorization_denied(&identity, &method, &path, permission);
                        return forbidden_response();
                    }
                }
                RouteAccess::Deny => {
                    log_authorization_denied(&identity, &method, &path, "unmapped");
                    return forbidden_response();
                }
            }
            request.extensions_mut().insert(*identity);
            next.run(request).await
        }
        SessionState::Existing => existing_session_unauthorized_response(),
        SessionState::Missing => web::unauthorized_response(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn reads_admin_identity_from_user_type_object() {
        let context = json!({
            "authentication": {
                "principal": {
                    "id": "u1",
                    "username": "parsonbyte",
                    "userType": {"type": "admin", "name": "Administrator"}
                }
            }
        });
        let identity = admin_identity_from_context(&context, "session-1").expect("admin");
        assert_eq!(identity.user_id.as_deref(), Some("u1"));
        assert_eq!(identity.username.as_deref(), Some("parsonbyte"));
        assert_eq!(identity.session_id, "session-1");
        assert!(identity.roles.is_empty());
        assert!(identity.permissions.is_empty());
    }

    #[test]
    fn session_management_routes_require_the_manage_permission() {
        assert_eq!(
            required_route_access(
                "DELETE",
                &format!("{}/session/remove_by_device", web::API_PREFIX)
            ),
            RouteAccess::Require("session:manage")
        );
        assert_eq!(
            required_route_access("DELETE", &format!("{}/session/remove_all", web::API_PREFIX)),
            RouteAccess::Require("session:manage")
        );
        assert_eq!(
            required_route_access("GET", &format!("{}/session/list", web::API_PREFIX)),
            RouteAccess::Require("session:view")
        );
    }

    #[test]
    fn rejects_non_admin_sessions() {
        let context = json!({
            "authentication": {
                "principal": {
                    "id": "u2",
                    "username": "alice",
                    "userType": {"type": "user", "name": "User"}
                }
            }
        });
        assert!(admin_identity_from_context(&context, "session-1").is_none());
    }

    #[test]
    fn accepts_admin_authority_fallback() {
        let context = json!({
            "authentication": {"principal": {"authorities": ["admin"]}}
        });
        assert!(admin_identity_from_context(&context, "session-1").is_some());
    }

    #[test]
    fn detects_expired_session_entries() {
        let mut entries = HashMap::new();
        entries.insert("maxInactiveInterval".to_string(), "1800".to_string());
        entries.insert("lastAccessedTime".to_string(), "1000000".to_string());
        assert!(session_expired(&entries, 1_000_000 + 1_800_001));
        assert!(!session_expired(&entries, 1_000_000 + 1_799_000));
    }

    #[test]
    fn parses_security_context_attribute() {
        let mut entries = HashMap::new();
        entries.insert(
            "sessionAttr:BRAINID_SECURITY_CONTEXT".to_string(),
            json!({"authentication": {"principal": {"userType": {"type": "admin"}}}}).to_string(),
        );
        let context = parse_security_context(&entries).unwrap();
        assert!(admin_identity_from_context(&context, "session-1").is_some());
    }

    #[test]
    fn unauthorized_for_an_existing_session_does_not_rotate_the_cookie() {
        let response = existing_session_unauthorized_response();
        assert_eq!(response.status(), axum::http::StatusCode::UNAUTHORIZED);
        assert!(response.extensions().get::<web::SessionCookie>().is_none());
        assert!(
            web::unauthorized_response()
                .extensions()
                .get::<web::SessionCookie>()
                .is_some()
        );
    }

    #[test]
    fn permission_checks_support_wildcard_and_explicit_permissions() {
        let mut identity = AdminIdentity {
            permissions: vec!["app:view".to_string()],
            ..Default::default()
        };
        assert!(identity.has_permission("app:view"));
        assert!(!identity.has_permission("app:manage"));
        assert!(!identity.is_super_admin());
        identity.permissions.push("*".to_string());
        assert!(identity.has_permission("app:manage"));
        assert!(identity.is_super_admin());
    }

    #[test]
    fn route_mapping_requires_the_module_permission() {
        let prefix = web::API_PREFIX;
        let cases: &[(&str, &str, RouteAccess)] = &[
            ("GET", "/session/current_user", RouteAccess::Allow),
            ("POST", "/logout", RouteAccess::Allow),
            ("PUT", "/user/profile/change_info", RouteAccess::Allow),
            ("GET", "/setting/administrator/current", RouteAccess::Allow),
            (
                "GET",
                "/analysis/overview",
                RouteAccess::Require("dashboard:view"),
            ),
            (
                "GET",
                "/user/list",
                RouteAccess::Require("account:user:view"),
            ),
            (
                "POST",
                "/user/create",
                RouteAccess::Require("account:user:manage"),
            ),
            (
                "GET",
                "/organization/get_root",
                RouteAccess::Require("account:user:view"),
            ),
            (
                "PUT",
                "/user_group/update",
                RouteAccess::Require("account:user_group:manage"),
            ),
            (
                "GET",
                "/user_group/list",
                RouteAccess::Require("account:user_group:view"),
            ),
            (
                "GET",
                "/position/list",
                RouteAccess::Require("account:position:view"),
            ),
            (
                "POST",
                "/position/create",
                RouteAccess::Require("account:position:manage"),
            ),
            (
                "GET",
                "/custom_field/list",
                RouteAccess::Require("account:custom_field:view"),
            ),
            (
                "POST",
                "/custom_field/create",
                RouteAccess::Require("account:custom_field:manage"),
            ),
            (
                "GET",
                "/identity_source/list",
                RouteAccess::Require("account:identity_source:view"),
            ),
            (
                "PUT",
                "/identity_source/update",
                RouteAccess::Require("account:identity_source:manage"),
            ),
            ("GET", "/app/list", RouteAccess::Require("app:view")),
            ("POST", "/app/create", RouteAccess::Require("app:manage")),
            (
                "GET",
                "/app/access_request/list",
                RouteAccess::Require("app:access_request:view"),
            ),
            (
                "PUT",
                "/app/access_request/approve",
                RouteAccess::Require("app:access_request:manage"),
            ),
            (
                "PUT",
                "/app/access_request/reject",
                RouteAccess::Require("app:access_request:manage"),
            ),
            ("GET", "/audit/list", RouteAccess::Require("audit:view")),
            ("DELETE", "/audit/list", RouteAccess::Deny),
            (
                "GET",
                "/authn/authentication_policy/list",
                RouteAccess::Require("authn:view"),
            ),
            (
                "PUT",
                "/authn/mfa/config",
                RouteAccess::Require("authn:manage"),
            ),
            ("GET", "/session/list", RouteAccess::Require("session:view")),
            (
                "DELETE",
                "/session/remove",
                RouteAccess::Require("session:manage"),
            ),
            (
                "GET",
                "/setting/security/basic/config",
                RouteAccess::Require("security:setting:view"),
            ),
            (
                "POST",
                "/setting/security/basic/save",
                RouteAccess::Require("security:setting:manage"),
            ),
            (
                "GET",
                "/setting/security/password_policy/config",
                RouteAccess::Require("security:password_policy:view"),
            ),
            (
                "POST",
                "/setting/security/password_policy/save",
                RouteAccess::Require("security:password_policy:manage"),
            ),
            (
                "GET",
                "/setting/administrator/list",
                RouteAccess::Require("security:administrator:view"),
            ),
            (
                "POST",
                "/setting/administrator/create",
                RouteAccess::Require("security:administrator:manage"),
            ),
            (
                "GET",
                "/setting/administrator/role/list",
                RouteAccess::Require("security:administrator:view"),
            ),
            (
                "POST",
                "/setting/administrator/assign_roles",
                RouteAccess::Require("security:administrator:manage"),
            ),
            (
                "GET",
                "/setting/system/config",
                RouteAccess::Require("setting:view"),
            ),
            (
                "POST",
                "/setting/system/save",
                RouteAccess::Require("setting:manage"),
            ),
            (
                "GET",
                "/setting/message/mail_provider/config",
                RouteAccess::Require("setting:view"),
            ),
            (
                "POST",
                "/setting/message/mail_provider/save",
                RouteAccess::Require("setting:manage"),
            ),
            (
                "GET",
                "/setting/message/mail_provider/test",
                RouteAccess::Require("setting:manage"),
            ),
            (
                "GET",
                "/setting/message/sms_provider/test",
                RouteAccess::Require("setting:manage"),
            ),
            ("GET", "/storage/get", RouteAccess::Require("setting:view")),
            (
                "POST",
                "/storage/upload",
                RouteAccess::Require("setting:manage"),
            ),
        ];
        for (method, suffix, expected) in cases {
            let path = format!("{prefix}{suffix}");
            assert_eq!(
                required_route_access(method, &path),
                *expected,
                "{method} {path}"
            );
        }
    }

    #[test]
    fn unmapped_routes_are_denied_by_default() {
        let prefix = web::API_PREFIX;
        for (method, suffix) in [
            ("GET", "/unknown/module"),
            ("POST", "/setting/unknown/save"),
            ("GET", "/user_group_extra/list"),
            ("POST", "/storage/get"),
            ("GET", "/system/config"),
            ("GET", "/public_secret"),
        ] {
            let path = format!("{prefix}{suffix}");
            assert_eq!(
                required_route_access(method, &path),
                RouteAccess::Deny,
                "{method} {path}"
            );
        }
        assert_eq!(
            required_route_access("GET", "/not/prefixed"),
            RouteAccess::Deny
        );
    }
}
