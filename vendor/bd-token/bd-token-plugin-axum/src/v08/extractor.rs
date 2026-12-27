use axum::{
    Json,
    extract::FromRequestParts,
    http::{StatusCode, request::Parts},
    response::{IntoResponse, Response},
};
use axum_08 as axum;
use bd_token_core::token::TokenValue;
use bd_token_plugin_common::{BdLoginId, unauthorized_json};

pub struct BdTokenExtractor(pub TokenValue);

impl<S: Send + Sync> FromRequestParts<S> for BdTokenExtractor {
    type Rejection = Response;

    async fn from_request_parts(parts: &mut Parts, _state: &S) -> Result<Self, Self::Rejection> {
        match parts.extensions.get::<TokenValue>() {
            Some(token) => Ok(BdTokenExtractor(token.clone())),
            None => Err((StatusCode::UNAUTHORIZED, Json(unauthorized_json())).into_response()),
        }
    }
}

pub struct OptionalBdTokenExtractor(pub Option<TokenValue>);

impl<S: Send + Sync> FromRequestParts<S> for OptionalBdTokenExtractor {
    type Rejection = std::convert::Infallible;

    async fn from_request_parts(parts: &mut Parts, _state: &S) -> Result<Self, Self::Rejection> {
        let token = parts.extensions.get::<TokenValue>().cloned();
        Ok(OptionalBdTokenExtractor(token))
    }
}

pub struct LoginIdExtractor(pub String);

impl<S: Send + Sync> FromRequestParts<S> for LoginIdExtractor {
    type Rejection = Response;

    async fn from_request_parts(parts: &mut Parts, _state: &S) -> Result<Self, Self::Rejection> {
        match parts.extensions.get::<BdLoginId>() {
            Some(id) => Ok(LoginIdExtractor(id.0.clone())),
            None => Err((StatusCode::UNAUTHORIZED, Json(unauthorized_json())).into_response()),
        }
    }
}
