use axum::http::StatusCode;
use axum::response::Response;
use brainid_core::web;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;

/// Turns a typed domain failure into the application's JSON error boundary.
pub fn exception_response(exception: &BrainIdException) -> Response {
    let status =
        StatusCode::from_u16(exception.http_status()).unwrap_or(StatusCode::INTERNAL_SERVER_ERROR);
    let body = ApiRestResult::<()>::from_exception(exception);
    let mut response = web::json_response(&body);
    *response.status_mut() = status;
    response
}

pub fn validation_exception(message_key: &str) -> BrainIdException {
    BrainIdException::detailed("bind_exception", Messages::get0(message_key), 400)
}

pub fn bad_request(message_key: &str) -> BrainIdException {
    BrainIdException::with_status(Messages::get0(message_key), 400)
}

pub fn unauthorized(message_key: &str) -> BrainIdException {
    BrainIdException::with_status(Messages::get0(message_key), 401)
}

pub fn rate_limited(message_key: &str) -> BrainIdException {
    BrainIdException::with_status(Messages::get0(message_key), 429)
}

pub fn internal(message_key: &str) -> BrainIdException {
    BrainIdException::new(Messages::get0(message_key))
}
