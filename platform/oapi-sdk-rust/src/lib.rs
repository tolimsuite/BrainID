#![forbid(unsafe_code)]

//! BrainID OIDC / SAML / CAS / JWT / Form SDK for Rust.
//!
//! Core capabilities: unified login for five protocols (OIDC authorization
//! code + PKCE, SAML 2.0 HTTP-Redirect/POST with XML DSig and EncryptedAssertion,
//! CAS 3.0 serviceValidate, JWT id_token handoff, Form callback), local session
//! management with `sid`/`subject` indexes, back-channel logout validation and
//! L1 challenge response, L2 session check, local logout handoff, stateless
//! bearer validation with revocation and optional introspection, RabbitMQ
//! logout message processing, and the Open API client.
//!
//! Optional framework integrations are provided through Cargo features:
//! `axum` (default) and `rabbitmq` (default).

mod adapter;
mod auth;
mod config;
mod crypto;
mod error;
mod model;
mod openapi;
mod protocol;
mod store;

#[cfg(feature = "axum")]
pub use adapter::axum as axum_adapter;

#[cfg(feature = "rabbitmq")]
pub mod rabbitmq;

pub use auth::{
    bearer_token_from_header, compute_test_proof, extract_cookie_value,
    resolve_authenticated_session, sanitize_redirect_after, verify_test_proof, BrainIDAuth,
};
pub use config::{
    API_BASE_PATH, BrainIDConfig, DEFAULT_SAML_NAME_ID_FORMAT, DEFAULT_SCOPES,
};
pub use error::{BrainIDError, BrainIDResult, OpenApiError};
pub use model::{
    AccessToken, AuthResult, AuthVia, CallbackResult, LogoutOutcome, LogoutTokenOutcome,
    LoginStart, OpenApiAuth, PendingLogin, QueryParams, SdkRequest, SdkResponse, Session,
    MAX_LOGOUT_NOTIFICATION_BODY_BYTES,
};
pub use openapi::BrainIDOpenApiClient;
pub use protocol::oidc::pkce_s256_challenge;
pub use protocol::ProtocolKind;
pub use store::{
    ClockFn, InMemoryLogoutStore, InMemoryPendingLoginStore, InMemorySessionStore, LogoutStore,
    PendingLoginStore, SessionStore, system_now_seconds,
};

#[cfg(feature = "axum")]
pub use adapter::{
    AuthSession, BrainIDRouter, RequireAuth, attach_auth_layer, auth_middleware,
    authenticate_request_headers, router, sdk_response_to_axum,
};
