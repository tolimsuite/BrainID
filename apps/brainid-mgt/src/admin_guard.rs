use std::collections::HashMap;

use axum::extract::{Request, State};
use axum::http::header;
use axum::middleware::Next;
use axum::response::Response;
use brainid_core::web;
use brainid_support::security::userdetails::UserType;
use serde_json::Value;

use crate::state::AppState;

pub const SESSION_NAMESPACE: &str = "brainid:mgt:session:sessions:";
pub const BRAINID_SECURITY_CONTEXT: &str = "BRAINID_SECURITY_CONTEXT";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AdminIdentity {
    pub user_id: Option<String>,
    pub username: Option<String>,
    pub session_id: String,
    pub user_type: String,
    pub auth_type: Option<String>,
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
    Admin(AdminIdentity),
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
                brainid_support::i18n::Messages::get0("log.mgt.session.read_failed")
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
        Some(identity) => SessionState::Admin(identity),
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

pub async fn require_admin(
    State(state): State<AppState>,
    mut request: Request,
    next: Next,
) -> Response {
    match session_state(&state, request.headers()).await {
        SessionState::Admin(identity) => {
            request.extensions_mut().insert(identity);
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
}
