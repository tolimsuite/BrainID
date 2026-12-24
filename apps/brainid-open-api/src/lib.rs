pub mod access_context;
pub mod access_token;
pub mod api_models;
pub mod audit;
pub mod authorization;
pub mod converters;
pub mod error;
pub mod http;
pub mod lock_middleware;
pub mod lock_specs;
pub mod password;
pub mod rate_limit;
pub mod repository;
pub mod response;
pub mod service;
pub mod status;
pub mod validation;

use brainid_audit::runtime::AuditRuntime;
use redis::aio::ConnectionManager;
use sqlx::PgPool;

pub use http::router;

#[derive(Clone)]
pub struct AppState {
    pub pool: PgPool,
    pub redis: ConnectionManager,
    pub audit: AuditRuntime,
}
