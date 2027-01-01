use std::collections::HashMap;

use axum::Json;
use axum::extract::{Extension, Query, State};
use axum::http::HeaderMap;
use axum::response::Response;
use brainid_auth::error::{bad_request, exception_response, rate_limited};
use brainid_auth::models::{ForgetPasswordRequest, PrepareForgetPasswordRequest};
use brainid_core::web::{self, SessionCookie};
use brainid_mgt::rate_limit::{OtpSendRateLimitOutcome, ResolvedClientIp};
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use brainid_support::util::email::is_email_validate;
use brainid_support::util::phone::is_phone_validate;

use crate::AppState;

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

pub async fn forget_password_code(
    State(state): State<AppState>,
    client_ip: Option<Extension<ResolvedClientIp>>,
    Query(query): Query<HashMap<String, String>>,
) -> Response {
    let ip = client_ip
        .map(|Extension(client_ip)| client_ip.0)
        .unwrap_or_default();
    match brainid_mgt::rate_limit::check_otp_send_rate_limit(&state.redis, &ip).await {
        OtpSendRateLimitOutcome::Limited { .. } => {
            tracing::info!(
                "{}",
                Messages::get0("log.open_api.rate_limit.otp_send_exceeded")
            );
            return exception_response(&rate_limited(
                "error.open_api.rate_limit.otp_send_exceeded",
            ));
        }
        OtpSendRateLimitOutcome::Allowed | OtpSendRateLimitOutcome::Unavailable => {}
    }
    let recipient = query
        .get("recipient")
        .map(String::as_str)
        .map(str::trim)
        .filter(|value| !value.is_empty());
    let Some(recipient) = recipient else {
        return exception_response(&bad_request("validation.uc.recipient.required"));
    };
    if !is_email_validate(recipient) && !is_phone_validate(recipient) {
        return exception_response(&bad_request("error.uc.account.invalid_recipient"));
    }
    // Dispatch asynchronously so responses are timing-uniform for known and unknown accounts.
    let service = state.password_reset.clone();
    let recipient = recipient.to_string();
    tokio::spawn(async move {
        if let Err(exception) = service.forget_password_code(&recipient).await {
            tracing::info!(
                error = %exception.description(),
                "{}",
                Messages::get(
                    "log.open_api.password_reset.forget_password_code_failed",
                    &[exception.description().to_string()]
                )
            );
        }
    });
    web::json_response(&ApiRestResult::ok(true))
}

pub async fn prepare_forget_password(
    State(state): State<AppState>,
    headers: HeaderMap,
    Json(request): Json<PrepareForgetPasswordRequest>,
) -> Response {
    if let Err(exception) = request.validate() {
        return exception_response(&exception);
    }
    let (session_id, created) = resolve_or_create_session(&headers);
    let response = match state
        .password_reset
        .prepare_forget_password(&request.recipient, &request.code, &session_id)
        .await
    {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(exception) => exception_response(&exception),
    };
    attach_session_cookie(response, &session_id, created)
}

pub async fn forget_password(
    State(state): State<AppState>,
    headers: HeaderMap,
    Json(request): Json<ForgetPasswordRequest>,
) -> Response {
    if let Err(exception) = request.validate() {
        return exception_response(&exception);
    }
    let (session_id, created) = resolve_or_create_session(&headers);
    let response = match state
        .password_reset
        .forget_password(&request.new_password, &session_id)
        .await
    {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(exception) => exception_response(&exception),
    };
    attach_session_cookie(response, &session_id, created)
}
