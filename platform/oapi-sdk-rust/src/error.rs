use std::fmt;

use thiserror::Error;

/// Error returned by the BrainID Open API client.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct OpenApiError {
    /// HTTP status code when the failure came from an HTTP response.
    pub status: Option<u16>,
    /// Business error code returned by BrainID, when present.
    pub code: Option<String>,
    /// Business error message or transport description.
    pub msg: Option<String>,
    /// Raw response body, when available.
    pub body: Option<String>,
}

impl OpenApiError {
    pub fn new(
        status: Option<u16>,
        code: Option<String>,
        msg: Option<String>,
        body: Option<String>,
    ) -> Self {
        Self {
            status,
            code,
            msg,
            body,
        }
    }
}

impl fmt::Display for OpenApiError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        if let Some(status) = self.status {
            write!(f, "HTTP {status}")?;
        }
        if let Some(code) = &self.code {
            if self.status.is_some() {
                write!(f, ", ")?;
            }
            write!(f, "code={code}")?;
        }
        if let Some(msg) = &self.msg {
            if self.status.is_some() || self.code.is_some() {
                write!(f, ", ")?;
            }
            write!(f, "{msg}")?;
        }
        if self.status.is_none() && self.code.is_none() && self.msg.is_none() {
            write!(f, "Open API request failed")?;
        }
        Ok(())
    }
}

impl std::error::Error for OpenApiError {}

/// Unified error type for the BrainID SDK.
#[derive(Debug, Error, Clone, PartialEq, Eq)]
pub enum BrainIDError {
    #[error("config error: {0}")]
    ConfigError(String),
    #[error("invalid request: {0}")]
    InvalidRequest(String),
    #[error("invalid token: {0}")]
    InvalidToken(String),
    #[error("token exchange error: {0}")]
    TokenExchangeError(String),
    #[error("server error: {0}")]
    ServerError(String),
    #[error("open api error: {0}")]
    OpenApiError(#[from] OpenApiError),
    #[error("storage error: {0}")]
    StorageError(String),
    #[error("invalid message: {0}")]
    InvalidMessage(String),
}

impl BrainIDError {
    /// Short, non-sensitive description safe to include in an HTTP error body.
    pub fn public_reason(&self) -> String {
        match self {
            Self::ConfigError(_) => "server_error".to_string(),
            Self::InvalidRequest(message) => message.clone(),
            Self::InvalidToken(message) => message.clone(),
            Self::TokenExchangeError(message) => message.clone(),
            Self::ServerError(_) => "server_error".to_string(),
            Self::OpenApiError(_) => "server_error".to_string(),
            Self::StorageError(_) => "storage_error".to_string(),
            Self::InvalidMessage(message) => message.clone(),
        }
    }

    pub fn is_retryable(&self) -> bool {
        matches!(self, Self::ServerError(_) | Self::StorageError(_))
    }
}

pub type BrainIDResult<T> = Result<T, BrainIDError>;
