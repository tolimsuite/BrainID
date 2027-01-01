pub mod account;
pub mod admin_role;
pub mod administrator;
pub mod analysis;
pub mod app;
pub mod app_access_request;
pub mod audit;
pub mod authn;
pub mod custom_field;
pub mod db;
pub mod identity_source;
pub mod organization;
pub mod password_policy;
pub mod position;
pub mod profile;
pub mod session;
pub mod setting;
pub mod storage_file;
pub mod system_config;

use axum::Router;
use axum::response::{IntoResponse, Response};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::services::wire::error_response;
use crate::state::AppState;

#[derive(Debug)]
pub struct ApiError(pub BrainIdException);

impl From<BrainIdException> for ApiError {
    fn from(value: BrainIdException) -> Self {
        Self(value)
    }
}

impl From<brainid_core::error::CoreError> for ApiError {
    fn from(error: brainid_core::error::CoreError) -> Self {
        Self(error.into_brain_id_exception())
    }
}

impl From<sqlx::Error> for ApiError {
    fn from(error: sqlx::Error) -> Self {
        tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.mgt.database.operation_failed"));
        Self(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        )))
    }
}

impl IntoResponse for ApiError {
    fn into_response(self) -> Response {
        let status = self.0.http_status();
        if status >= 500 {
            tracing::error!(
                status,
                request_id = %brainid_support::trace::current().unwrap_or_default(),
                error = %self.0.description(),
                "{}",
                Messages::get0("log.mgt.request.failed")
            );
        }
        error_response(&self.0)
    }
}

pub type ApiResult<T> = Result<T, ApiError>;

pub fn router() -> Router<AppState> {
    Router::new()
        .merge(setting::router())
        .merge(password_policy::router())
        .merge(storage_file::router())
        .merge(system_config::admin_router())
        .merge(account::router())
        .merge(custom_field::router())
        .merge(position::router())
        .merge(administrator::router())
        .merge(admin_role::router())
        .merge(organization::router())
        .merge(authn::router())
        .merge(app::router())
        .merge(app_access_request::router())
        .merge(audit::router())
        .merge(analysis::router())
        .merge(profile::router())
        .merge(session::router())
        .merge(identity_source::router())
}

pub fn router_without_app_list() -> Router<AppState> {
    Router::new()
        .merge(setting::router())
        .merge(password_policy::router())
        .merge(storage_file::router())
        .merge(system_config::admin_router())
        .merge(account::router())
        .merge(custom_field::router())
        .merge(position::router())
        .merge(administrator::router())
        .merge(admin_role::router())
        .merge(organization::router())
        .merge(authn::router())
        .merge(app::router_without_app_list())
        .merge(app_access_request::router())
        .merge(audit::router())
        .merge(analysis::router())
        .merge(profile::router())
        .merge(session::open_api_router())
        .merge(identity_source::router())
}
