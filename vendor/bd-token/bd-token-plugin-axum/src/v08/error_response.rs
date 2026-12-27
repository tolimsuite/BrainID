use axum::{
    Json,
    http::{HeaderValue, StatusCode},
    response::{IntoResponse, Response},
};
use axum_08 as axum;
use bd_token_core::BdTokenError;
use bd_token_plugin_common::{WWW_AUTHENTICATE, http_rejection_for};

pub fn bd_token_error_response(err: &BdTokenError) -> Response {
    let (st, body, www) = http_rejection_for(err);
    let status = StatusCode::from_u16(st as u16).unwrap_or(StatusCode::INTERNAL_SERVER_ERROR);
    let mut res = (status, Json(body)).into_response();
    if let Some(v) = www {
        if let Ok(hv) = HeaderValue::from_str(&v) {
            res.headers_mut().insert(WWW_AUTHENTICATE, hv);
        }
    }
    res
}
