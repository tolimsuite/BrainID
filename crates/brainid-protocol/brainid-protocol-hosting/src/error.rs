use axum::extract::Request;
use axum::http::{StatusCode, header};
use axum::middleware::Next;
use axum::response::{IntoResponse, Response};
use brainid_core::error::CoreError;
use brainid_core::web;
use brainid_support::exception::{BrainIdException, ExceptionStatus};
use brainid_support::i18n::{Messages, current_locale};
use brainid_support::trace;
use chrono::{Local, Utc};
use serde_json::{Value, json};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FieldViolation {
    pub field: &'static str,
    pub message_key: &'static str,
}

impl FieldViolation {
    pub const fn new(field: &'static str, message_key: &'static str) -> Self {
        Self { field, message_key }
    }

    pub fn message(&self) -> String {
        Messages::get0(self.message_key)
    }
}

#[derive(Debug)]
pub enum ApiError {
    BrainId(BrainIdException),
    Validation(Vec<FieldViolation>),
    Rejection { status: StatusCode, message: String },
    Internal(Box<dyn std::error::Error + Send + Sync>),
}

impl ApiError {
    pub fn rejection(status: StatusCode, message: impl Into<String>) -> Self {
        Self::Rejection {
            status,
            message: message.into(),
        }
    }

    pub fn validation(violations: Vec<FieldViolation>) -> Self {
        Self::Validation(violations)
    }

    pub fn bad_request(message: impl Into<String>) -> Self {
        Self::BrainId(BrainIdException::with_status(message, 400))
    }

    pub fn not_found(message: impl Into<String>) -> Self {
        Self::BrainId(BrainIdException::with_status(message, 404))
    }

    pub fn unauthorized(message: impl Into<String>) -> Self {
        Self::BrainId(BrainIdException::with_status(message, 401))
    }

    pub fn forbidden(message: impl Into<String>) -> Self {
        Self::BrainId(BrainIdException::with_status(message, 403))
    }
}

impl From<BrainIdException> for ApiError {
    fn from(exception: BrainIdException) -> Self {
        Self::BrainId(exception)
    }
}

impl From<CoreError> for ApiError {
    fn from(error: CoreError) -> Self {
        match error {
            CoreError::BrainId(exception) => Self::BrainId(exception),
            other => Self::Internal(Box::new(other)),
        }
    }
}

impl From<sqlx::Error> for ApiError {
    fn from(error: sqlx::Error) -> Self {
        Self::Internal(Box::new(error))
    }
}

impl From<redis::RedisError> for ApiError {
    fn from(error: redis::RedisError) -> Self {
        Self::Internal(Box::new(error))
    }
}

impl From<brainid_bd_token::core::BdTokenError> for ApiError {
    fn from(error: brainid_bd_token::core::BdTokenError) -> Self {
        Self::Internal(Box::new(error))
    }
}

tokio::task_local! {
    static REQUEST_PATH: String;
}

pub async fn path_middleware(request: Request, next: Next) -> Response {
    let path = request.uri().path().to_string();
    REQUEST_PATH.scope(path, next.run(request)).await
}

pub async fn with_request_path<F>(path: String, future: F) -> F::Output
where
    F: std::future::Future,
{
    REQUEST_PATH.scope(path, future).await
}

pub fn current_path() -> String {
    REQUEST_PATH.try_with(Clone::clone).unwrap_or_default()
}

fn internal_error_code_and_message() -> (String, String) {
    let locale = current_locale();
    (
        ExceptionStatus::Ex900009.code().to_string(),
        ExceptionStatus::Ex900009.message(locale),
    )
}

impl IntoResponse for ApiError {
    fn into_response(self) -> Response {
        let (http_status, status_value, message, failure) = match self {
            Self::BrainId(exception) => {
                let status = StatusCode::from_u16(exception.http_status())
                    .unwrap_or(StatusCode::INTERNAL_SERVER_ERROR);
                let failure = if status.is_server_error() {
                    Some(exception.to_string())
                } else {
                    None
                };
                (
                    status,
                    Value::String(exception.error_code().to_string()),
                    exception.description().to_string(),
                    failure,
                )
            }
            Self::Validation(violations) => {
                let message = violations
                    .iter()
                    .map(FieldViolation::message)
                    .collect::<Vec<_>>()
                    .join(",");
                (
                    StatusCode::BAD_REQUEST,
                    Value::String("bind_exception".to_string()),
                    message,
                    None,
                )
            }
            Self::Rejection { status, message } => {
                (status, Value::from(status.as_u16()), message, None)
            }
            Self::Internal(source) => {
                let (code, message) = internal_error_code_and_message();
                (
                    StatusCode::INTERNAL_SERVER_ERROR,
                    Value::String(code),
                    message,
                    Some(source.to_string()),
                )
            }
        };
        let path = current_path();
        let trace_id = trace::current();
        if http_status.is_server_error() {
            tracing::error!(
                status = %status_value,
                path = %path,
                error = failure.as_deref().unwrap_or_default(),
                "{}",
                Messages::get0("log.communal.handler.request_failed")
            );
        } else if let Some(reason) = failure {
            tracing::info!(
                status = %status_value,
                path = %path,
                error = %reason,
                "{}",
                Messages::get0("log.communal.handler.request_rejected")
            );
        } else {
            tracing::info!(
                status = %status_value,
                path = %path,
                "{}",
                Messages::get0("log.communal.handler.request_rejected")
            );
        }
        let mut body = json!({
            "timestamp": Local::now().format("%Y-%m-%d %H:%M:%S").to_string(),
            "status": status_value,
            "error": http_status.canonical_reason().unwrap_or("Unknown Error"),
            "path": path,
            "message": message,
            "success": false,
        });
        if let Some(trace_id) = trace_id
            && let Some(object) = body.as_object_mut()
        {
            object.insert("requestId".to_string(), Value::String(trace_id));
        }
        let mut response = web::json_response(&body);
        *response.status_mut() = http_status;
        response.headers_mut().insert(
            header::CONTENT_TYPE,
            header::HeaderValue::from_static("application/json"),
        );
        response
    }
}

fn escape_html(value: &str) -> String {
    let mut escaped = String::with_capacity(value.len());
    for character in value.chars() {
        match character {
            '&' => escaped.push_str("&amp;"),
            '<' => escaped.push_str("&lt;"),
            '>' => escaped.push_str("&gt;"),
            '"' => escaped.push_str("&quot;"),
            '\'' => escaped.push_str("&#39;"),
            _ => escaped.push(character),
        }
    }
    escaped
}

pub fn send_error_response(status: StatusCode, path: &str, is_html: bool) -> Response {
    if is_html {
        let timestamp = Local::now().format("%a %b %d %H:%M:%S %Z %Y").to_string();
        let reason = status.canonical_reason().unwrap_or("Unknown Error");
        let body = format!(
            "<html><body><h1>Whitelabel Error Page</h1><p>This application has no explicit mapping for /error, so you are seeing this as a fallback.</p><div id='created'>{}</div><div>There was an unexpected error (type={}, status={}).</div></body></html>",
            escape_html(&timestamp),
            escape_html(reason),
            status.as_u16()
        );
        let mut response = Response::new(axum::body::Body::from(body));
        *response.status_mut() = status;
        response.headers_mut().insert(
            header::CONTENT_TYPE,
            header::HeaderValue::from_static("text/html;charset=UTF-8"),
        );
        return response;
    }
    let body = json!({
        "timestamp": Utc::now().format("%Y-%m-%d %H:%M:%S").to_string(),
        "status": status.as_u16(),
        "error": status.canonical_reason().unwrap_or("Unknown Error"),
        "path": path,
    });
    let mut response = web::json_response(&body);
    *response.status_mut() = status;
    response.headers_mut().insert(
        header::CONTENT_TYPE,
        header::HeaderValue::from_static("application/json"),
    );
    response
}

pub fn require_not_empty(
    violations: &mut Vec<FieldViolation>,
    field: &'static str,
    message_key: &'static str,
    value: Option<&str>,
) {
    if value.is_none_or(str::is_empty) {
        violations.push(FieldViolation::new(field, message_key));
    }
}

pub fn require_non_empty_value(
    violations: &mut Vec<FieldViolation>,
    field: &'static str,
    message_key: &'static str,
    value: Option<&str>,
) {
    if value.is_none_or(str::is_empty) {
        violations.push(FieldViolation::new(field, message_key));
    }
}

pub fn require_not_blank(
    violations: &mut Vec<FieldViolation>,
    field: &'static str,
    message_key: &'static str,
    value: Option<&str>,
) {
    if value.is_none_or(|text| text.trim().is_empty()) {
        violations.push(FieldViolation::new(field, message_key));
    }
}

pub fn require_present<T>(
    violations: &mut Vec<FieldViolation>,
    field: &'static str,
    message_key: &'static str,
    value: Option<&T>,
) {
    if value.is_none() {
        violations.push(FieldViolation::new(field, message_key));
    }
}

pub fn finish(violations: Vec<FieldViolation>) -> Result<(), ApiError> {
    if violations.is_empty() {
        Ok(())
    } else {
        Err(ApiError::Validation(violations))
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_support::i18n::Locale;

    #[test]
    fn validation_collects_internationalized_violations() {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "newPassword",
            "validation.uc.new_password.required",
            None,
        );
        require_not_blank(
            &mut violations,
            "account",
            "validation.uc.app_account_name.required",
            Some("   "),
        );
        assert_eq!(violations.len(), 2);
        assert_eq!(violations[0].field, "newPassword");
        assert_eq!(
            violations[0].message(),
            Messages::get_locale(Locale::ZhCn, violations[0].message_key, &[])
        );
        assert_eq!(
            violations[0].message(),
            Messages::get_locale(Locale::ZhCn, "validation.uc.new_password.required", &[])
        );
    }

    #[test]
    fn not_empty_accepts_whitespace_like_bean_validation() {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "newPassword",
            "validation.uc.new_password.required",
            Some(" "),
        );
        require_not_empty(
            &mut violations,
            "newPassword",
            "validation.uc.new_password.required",
            Some(""),
        );
        assert_eq!(violations.len(), 1);
    }

    #[test]
    fn brain_id_error_keeps_code_and_status() {
        let error = ApiError::from(BrainIdException::detailed("password_invalid", "bad", 400));
        let response = error.into_response();
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    }

    #[test]
    fn internal_errors_map_to_ex900009() {
        let error = ApiError::Internal(Box::new(std::io::Error::other("boom")));
        let response = error.into_response();
        assert_eq!(response.status(), StatusCode::INTERNAL_SERVER_ERROR);
    }

    #[tokio::test]
    async fn send_error_response_matches_the_legacy_boot_error_body() {
        let response = send_error_response(StatusCode::BAD_REQUEST, "/connect/app/saml/sso", false);
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(
            response.headers().get(header::CONTENT_TYPE).unwrap(),
            "application/json"
        );
        let body = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let value: Value = serde_json::from_slice(&body).unwrap();
        assert_eq!(value["status"], 400);
        assert_eq!(value["error"], "Bad Request");
        assert_eq!(value["path"], "/connect/app/saml/sso");
        assert!(value["timestamp"].is_string());
        assert!(
            chrono::NaiveDateTime::parse_from_str(
                value["timestamp"].as_str().unwrap(),
                "%Y-%m-%d %H:%M:%S"
            )
            .is_ok()
        );
        assert!(value.get("message").is_none());
        assert!(value.get("success").is_none());
        assert!(value.get("requestId").is_none());
        assert!(value.get("exception").is_none());
    }

    #[tokio::test]
    async fn send_error_response_renders_the_boot_whitelabel_page_for_html_requests() {
        let response = send_error_response(StatusCode::UNAUTHORIZED, "/login/oauth2/code/uc", true);
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        assert_eq!(
            response.headers().get(header::CONTENT_TYPE).unwrap(),
            "text/html;charset=UTF-8"
        );
        let body = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let html = String::from_utf8(body.to_vec()).unwrap();
        assert!(html.contains("Whitelabel Error Page"));
        assert!(html.contains("type=Unauthorized, status=401"));
        assert!(!html.contains("Invalid username or password"));
    }
}
