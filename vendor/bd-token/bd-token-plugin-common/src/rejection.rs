use bd_token_core::BdTokenError;
use bd_token_core::error::messages;
use serde_json::{Value, json};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum BdTokenHttpStatus {
    Unauthorized = 401,

    Forbidden = 403,

    PreconditionRequired = 428,

    ServiceUnavailable = 503,

    InternalServerError = 500,
}

pub fn unauthorized_json() -> Value {
    json!({
        "code": BdTokenHttpStatus::Unauthorized as u16,
        "message": messages::AUTH_ERROR,
    })
}

pub fn service_unavailable_json() -> Value {
    json!({
        "code": BdTokenHttpStatus::ServiceUnavailable as u16,
        "message": messages::SERVICE_UNAVAILABLE,
    })
}

pub fn forbidden_json(reason: Option<&str>) -> Value {
    json!({
        "code": BdTokenHttpStatus::Forbidden as u16,
        "message": reason.unwrap_or(messages::PERMISSION_REQUIRED),
    })
}

pub fn forbidden_role_json() -> Value {
    json!({
        "code": BdTokenHttpStatus::Forbidden as u16,
        "message": messages::ROLE_REQUIRED,
    })
}

pub fn safe_required_json(service: &str) -> Value {
    json!({
        "code": BdTokenHttpStatus::PreconditionRequired as u16,
        "message": format!("Safe authentication required for service: {service}"),
    })
}

pub const WWW_AUTHENTICATE: &str = "WWW-Authenticate";

pub fn www_authenticate_basic(realm: &str) -> String {
    format!("Basic realm=\"{realm}\"")
}

pub fn unauthorized_basic_json(realm: &str) -> (Value, String) {
    (
        json!({
            "code": BdTokenHttpStatus::Unauthorized as u16,
            "message": messages::BASIC_AUTH_FAILED,
        }),
        www_authenticate_basic(realm),
    )
}

pub fn http_rejection_for(err: &BdTokenError) -> (BdTokenHttpStatus, Value, Option<String>) {
    match err {
        BdTokenError::BasicAuthFailed { realm } => {
            let (body, www) = unauthorized_basic_json(realm);
            (BdTokenHttpStatus::Unauthorized, body, Some(www))
        }
        BdTokenError::NotLogin
        | BdTokenError::TokenExpired
        | BdTokenError::TokenNotFound
        | BdTokenError::TokenInactive
        | BdTokenError::SameTokenInvalid => {
            (BdTokenHttpStatus::Unauthorized, unauthorized_json(), None)
        }
        BdTokenError::RoleDenied(_) => (BdTokenHttpStatus::Forbidden, forbidden_role_json(), None),
        BdTokenError::PermissionDenied
        | BdTokenError::PermissionDeniedDetail(_)
        | BdTokenError::AccountBanned(_)
        | BdTokenError::DisableService { .. }
        | BdTokenError::TerminalDenied { .. } => (
            BdTokenHttpStatus::Forbidden,
            forbidden_json(Some(&err.to_string())),
            None,
        ),
        BdTokenError::NotSafe(service) => (
            BdTokenHttpStatus::PreconditionRequired,
            safe_required_json(service),
            None,
        ),
        BdTokenError::StorageError(_) => (
            BdTokenHttpStatus::ServiceUnavailable,
            service_unavailable_json(),
            None,
        ),
        _ => (
            BdTokenHttpStatus::InternalServerError,
            json!({"code": 500, "message": "internal error"}),
            None,
        ),
    }
}

pub const CONTENT_TYPE_JSON: &str = "application/json; charset=utf-8";

pub fn write_json_body(value: &Value) -> Vec<u8> {
    serde_json::to_vec(value)
        .unwrap_or_else(|_| br#"{"code":500,"message":"Internal error"}"#.to_vec())
}
