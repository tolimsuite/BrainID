use thiserror::Error;

#[derive(Debug, Error)]
pub enum DynamicGroupError {
    #[error("database error: {0}")]
    Database(#[from] sqlx::Error),
    #[error("invalid rule: {0}")]
    InvalidRule(String),
    #[error("user group not found: {0}")]
    NotFound(String),
    #[error("user group is not dynamic: {0}")]
    NotDynamic(String),
    #[error("dynamic user group is disabled: {0}")]
    Disabled(String),
}
