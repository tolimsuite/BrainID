pub mod access_context;
pub mod access_token;
pub mod account_gateway;
pub mod api_models;
pub mod app_gateway;
pub mod audit;
pub mod authorization;
pub mod converters;
pub mod error;
pub mod http;
pub mod integration;
pub mod lock_middleware;
pub mod lock_specs;
pub mod password;
pub mod password_reset_gateway;
pub mod principal;
pub mod rate_limit;
pub mod repository;
pub mod response;
pub mod service;
pub mod session_gateway;
pub mod status;
pub mod validation;

use std::sync::Arc;

use brainid_audit::runtime::AuditRuntime;
use redis::aio::ConnectionManager;
use sqlx::PgPool;

pub use http::router;

#[derive(Clone)]
pub struct AppState {
    pub pool: PgPool,
    pub redis: ConnectionManager,
    pub audit: AuditRuntime,
    pub mgt: brainid_mgt::state::AppState,
    pub uc: brainid_uc::AppState,
    pub password_reset: Arc<brainid_auth::password_reset::PasswordResetService>,
    pub http: reqwest::Client,
    pub auth_base_url: String,
}
