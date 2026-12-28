#[cfg(feature = "axum")]
pub mod axum;

#[cfg(feature = "axum")]
pub use axum::{
    AuthSession, BrainIDRouter, RequireAuth, attach_auth_layer, auth_middleware,
    authenticate_request_headers, router, sdk_response_to_axum,
};
