use brainid_communal::validation::ValidationViolation;
use thiserror::Error;

use crate::access_token::AccessTokenStoreError;
use crate::status::{OpenApiException, OpenApiStatus};

/// Application error translated into an Open API response by the HTTP boundary.
#[derive(Debug, Error)]
pub enum ServiceError {
    #[error(transparent)]
    OpenApi(#[from] OpenApiException),
    #[error("request validation failed")]
    Validation(Vec<ValidationViolation>),
    #[error("application account already exists")]
    AppAccountExist,
    #[error("application account does not exist")]
    AppAccountNotExist,
    #[error("default application account already exists")]
    AppDefaultAccountExist,
    #[error("password policy rejected the password")]
    PasswordPolicy,
    #[error("internal error: {0}")]
    Internal(String),
}

impl From<OpenApiStatus> for ServiceError {
    fn from(status: OpenApiStatus) -> Self {
        Self::OpenApi(status.into())
    }
}

impl From<sqlx::Error> for ServiceError {
    fn from(error: sqlx::Error) -> Self {
        Self::Internal(error.to_string())
    }
}

impl From<AccessTokenStoreError> for ServiceError {
    fn from(error: AccessTokenStoreError) -> Self {
        Self::Internal(error.to_string())
    }
}

pub type ServiceResult<T> = Result<T, ServiceError>;
