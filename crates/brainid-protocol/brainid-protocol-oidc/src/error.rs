use std::fmt;

use brainid_support::i18n::Messages;

use crate::request::ImplicitRequestToken;

pub mod error_codes {
    pub const INVALID_REQUEST: &str = "invalid_request";
    pub const INVALID_CLIENT: &str = "invalid_client";
    pub const INVALID_GRANT: &str = "invalid_grant";
    pub const UNAUTHORIZED_CLIENT: &str = "unauthorized_client";
    pub const UNSUPPORTED_GRANT_TYPE: &str = "unsupported_grant_type";
    pub const INVALID_SCOPE: &str = "invalid_scope";
    pub const UNSUPPORTED_RESPONSE_TYPE: &str = "unsupported_response_type";
    pub const SERVER_ERROR: &str = "server_error";
    pub const ACCESS_DENIED: &str = "access_denied";
    pub const INVALID_TOKEN: &str = "invalid_token";
    pub const INSUFFICIENT_SCOPE: &str = "insufficient_scope";
    pub const LOGIN_REQUIRED: &str = "login_required";
    pub const CONSENT_REQUIRED: &str = "consent_required";
    pub const INTERACTION_REQUIRED: &str = "interaction_required";
    pub const ACCOUNT_SELECTION_REQUIRED: &str = "account_selection_required";
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct OAuth2Error {
    pub error_code: String,
    pub description: Option<String>,
    pub uri: Option<String>,
}

impl OAuth2Error {
    pub fn new(error_code: impl Into<String>) -> Self {
        Self {
            error_code: error_code.into(),
            description: None,
            uri: None,
        }
    }

    pub fn described(error_code: impl Into<String>, description: impl Into<String>) -> Self {
        Self {
            error_code: error_code.into(),
            description: Some(description.into()),
            uri: None,
        }
    }

    pub fn with_uri(mut self, uri: impl Into<String>) -> Self {
        self.uri = Some(uri.into());
        self
    }

    pub fn parameter(error_code: &str, parameter_name: &str, uri: Option<&str>) -> Self {
        let description = Messages::get(
            "error.protocol.oidc.oauth2_parameter",
            &[parameter_name.to_string()],
        );
        Self {
            error_code: error_code.to_string(),
            description: Some(description),
            uri: uri.map(str::to_string),
        }
    }

    pub fn with_description(mut self, description: Option<String>) -> Self {
        self.description = description;
        self
    }
}

impl fmt::Display for OAuth2Error {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(formatter, "{}", self.error_code)?;
        if let Some(description) = &self.description {
            write!(formatter, ": {description}")?;
        }
        Ok(())
    }
}

impl std::error::Error for OAuth2Error {}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum OidcError {
    OAuth(OAuth2Error),
    Internal(String),
}

impl OidcError {
    pub fn error_code(&self) -> Option<&str> {
        match self {
            Self::OAuth(error) => Some(error.error_code.as_str()),
            Self::Internal(_) => None,
        }
    }

    pub fn oauth_error(&self) -> Option<&OAuth2Error> {
        match self {
            Self::OAuth(error) => Some(error),
            Self::Internal(_) => None,
        }
    }

    pub fn internal(message: impl Into<String>) -> Self {
        Self::Internal(message.into())
    }

    pub fn parameter(error_code: &str, parameter_name: &str, uri: Option<&str>) -> Self {
        Self::OAuth(OAuth2Error::parameter(error_code, parameter_name, uri))
    }
}

impl From<OAuth2Error> for OidcError {
    fn from(error: OAuth2Error) -> Self {
        Self::OAuth(error)
    }
}

impl fmt::Display for OidcError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Self::OAuth(error) => write!(formatter, "{error}"),
            Self::Internal(message) => formatter.write_str(message),
        }
    }
}

impl std::error::Error for OidcError {}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ImplicitAuthorizationError {
    pub error: OAuth2Error,
    pub request: Option<Box<ImplicitRequestToken>>,
}

impl ImplicitAuthorizationError {
    pub fn new(error: OAuth2Error) -> Self {
        Self {
            error,
            request: None,
        }
    }

    pub fn with_request(error: OAuth2Error, request: ImplicitRequestToken) -> Self {
        Self {
            error,
            request: Some(Box::new(request)),
        }
    }

    pub fn error_code(&self) -> &str {
        self.error.error_code.as_str()
    }
}

impl From<OAuth2Error> for ImplicitAuthorizationError {
    fn from(error: OAuth2Error) -> Self {
        Self::new(error)
    }
}

impl fmt::Display for ImplicitAuthorizationError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(formatter, "{}", self.error)
    }
}

impl std::error::Error for ImplicitAuthorizationError {}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ImplicitProviderError {
    Authorization(ImplicitAuthorizationError),
    Internal(String),
}

impl ImplicitProviderError {
    pub fn error_code(&self) -> Option<&str> {
        match self {
            Self::Authorization(error) => Some(error.error_code()),
            Self::Internal(_) => None,
        }
    }

    pub fn oauth_error(&self) -> Option<&OAuth2Error> {
        match self {
            Self::Authorization(error) => Some(&error.error),
            Self::Internal(_) => None,
        }
    }

    pub fn request(&self) -> Option<&ImplicitRequestToken> {
        match self {
            Self::Authorization(error) => error.request.as_deref(),
            Self::Internal(_) => None,
        }
    }
}

impl From<OAuth2Error> for ImplicitProviderError {
    fn from(error: OAuth2Error) -> Self {
        Self::Authorization(ImplicitAuthorizationError::new(error))
    }
}

impl From<ImplicitAuthorizationError> for ImplicitProviderError {
    fn from(error: ImplicitAuthorizationError) -> Self {
        Self::Authorization(error)
    }
}

impl From<OidcError> for ImplicitProviderError {
    fn from(error: OidcError) -> Self {
        match error {
            OidcError::OAuth(error) => Self::Authorization(ImplicitAuthorizationError::new(error)),
            OidcError::Internal(message) => Self::Internal(message),
        }
    }
}

impl fmt::Display for ImplicitProviderError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Self::Authorization(error) => write!(formatter, "{error}"),
            Self::Internal(message) => formatter.write_str(message),
        }
    }
}

impl std::error::Error for ImplicitProviderError {}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parameter_errors_localize_the_parameter_name() {
        let error = OAuth2Error::parameter(
            error_codes::INVALID_REQUEST,
            "client_id",
            Some(crate::constants::AUTHORIZATION_REQUEST_ERROR_URI),
        );
        assert_eq!(error.error_code, "invalid_request");
        assert_eq!(
            error.description.as_deref(),
            Some(
                Messages::get(
                    "error.protocol.oidc.oauth2_parameter",
                    &["client_id".into()]
                )
                .as_str()
            )
        );
        assert_eq!(
            error.uri.as_deref(),
            Some(crate::constants::AUTHORIZATION_REQUEST_ERROR_URI)
        );
    }

    #[test]
    fn oidc_error_exposes_protocol_and_internal_codes() {
        let protocol: OidcError = OAuth2Error::new(error_codes::INVALID_GRANT).into();
        assert_eq!(protocol.error_code(), Some("invalid_grant"));
        assert_eq!(
            protocol.oauth_error().map(|e| e.error_code.as_str()),
            Some("invalid_grant")
        );
        let internal = OidcError::internal("storage unavailable");
        assert_eq!(internal.error_code(), None);
        assert_eq!(internal.to_string(), "storage unavailable");
    }
}
