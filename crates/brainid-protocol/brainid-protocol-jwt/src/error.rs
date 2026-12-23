use std::collections::BTreeMap;
use std::fmt;

use brainid_support::i18n::Messages;
use serde_json::Value;

use crate::constant::{ERROR_DESCRIPTION_PARAMETER, ERROR_PARAMETER, ERROR_URI_PARAMETER};

pub const INVALID_REQUEST: &str = "invalid_request";
pub const SERVER_ERROR: &str = "server_error";
pub const GENERATE_ID_TOKEN_ERROR: &str = "generate_id_token_error";
pub const CONFIG_ERROR: &str = "config_error";
pub const APP_ACCOUNT_NOT_EXIST: &str = "app_account_not_exist";

pub struct JwtErrorCodes;

impl JwtErrorCodes {
    pub const INVALID_REQUEST: &'static str = INVALID_REQUEST;
    pub const SERVER_ERROR: &'static str = SERVER_ERROR;
    pub const GENERATE_ID_TOKEN_ERROR: &'static str = GENERATE_ID_TOKEN_ERROR;
    pub const CONFIG_ERROR: &'static str = CONFIG_ERROR;
    pub const APP_ACCOUNT_NOT_EXIST: &'static str = APP_ACCOUNT_NOT_EXIST;
}

fn has_text(value: &str) -> bool {
    !value.trim().is_empty()
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JwtError {
    error_code: String,
    description: Option<String>,
    uri: Option<String>,
}

impl JwtError {
    pub fn new(
        error_code: impl Into<String>,
        description: Option<String>,
        uri: Option<String>,
    ) -> Self {
        Self {
            error_code: error_code.into(),
            description,
            uri,
        }
    }

    pub fn with_code(error_code: impl Into<String>) -> Self {
        Self::new(error_code, None, None)
    }

    pub fn error_code(&self) -> &str {
        &self.error_code
    }

    pub fn description(&self) -> Option<&str> {
        self.description.as_deref()
    }

    pub fn uri(&self) -> Option<&str> {
        self.uri.as_deref()
    }

    pub fn parameters(&self) -> BTreeMap<String, String> {
        let mut parameters = BTreeMap::new();
        parameters.insert(ERROR_PARAMETER.to_string(), self.error_code.clone());
        if let Some(description) = &self.description
            && has_text(description)
        {
            parameters.insert(ERROR_DESCRIPTION_PARAMETER.to_string(), description.clone());
        }
        if let Some(uri) = &self.uri
            && has_text(uri)
        {
            parameters.insert(ERROR_URI_PARAMETER.to_string(), uri.clone());
        }
        parameters
    }

    pub fn from_parameters(
        parameters: &BTreeMap<String, String>,
    ) -> Result<Self, JwtErrorParseError> {
        let error_code = parameters
            .get(ERROR_PARAMETER)
            .filter(|value| has_text(value))
            .cloned()
            .ok_or_else(|| JwtErrorParseError::new("errorCode cannot be empty"))?;
        Ok(Self {
            error_code,
            description: parameters.get(ERROR_DESCRIPTION_PARAMETER).cloned(),
            uri: parameters.get(ERROR_URI_PARAMETER).cloned(),
        })
    }

    pub fn to_json(&self) -> Result<String, JwtErrorParseError> {
        serde_json::to_string(&self.parameters())
            .map_err(|error| JwtErrorParseError::new(error.to_string()))
    }

    pub fn from_json(json: &str) -> Result<Self, JwtErrorParseError> {
        let value: Value = serde_json::from_str(json)
            .map_err(|error| JwtErrorParseError::new(error.to_string()))?;
        let Value::Object(map) = value else {
            return Err(JwtErrorParseError::new("JWT error must be a JSON object"));
        };
        let mut parameters = BTreeMap::new();
        for (key, value) in map {
            let text = match value {
                Value::String(text) => text,
                other => other.to_string(),
            };
            parameters.insert(key, text);
        }
        Self::from_parameters(&parameters)
    }
}

impl fmt::Display for JwtError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(
            formatter,
            "[{}] {}",
            self.error_code,
            self.description.as_deref().unwrap_or("")
        )
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JwtErrorParseError {
    message: String,
}

impl JwtErrorParseError {
    pub fn new(message: impl Into<String>) -> Self {
        Self {
            message: message.into(),
        }
    }

    pub fn message(&self) -> &str {
        &self.message
    }
}

impl fmt::Display for JwtErrorParseError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(&self.message)
    }
}

impl std::error::Error for JwtErrorParseError {}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JwtAuthenticationException {
    error: JwtError,
}

impl JwtAuthenticationException {
    pub fn new(error: JwtError) -> Self {
        Self { error }
    }

    pub fn error(&self) -> &JwtError {
        &self.error
    }

    pub fn into_error(self) -> JwtError {
        self.error
    }

    pub fn generate_id_token() -> Self {
        Self::new(JwtError::new(
            GENERATE_ID_TOKEN_ERROR,
            None,
            Some(crate::constant::JWT_ERROR_URI.to_string()),
        ))
    }

    pub fn server_error() -> Self {
        Self::new(JwtError::new(
            SERVER_ERROR,
            Some(Messages::get0("error.protocol.jwt.authentication_failed")),
            Some(crate::constant::JWT_ERROR_URI.to_string()),
        ))
    }

    pub fn app_account_not_exist() -> Self {
        Self::new(JwtError::new(
            APP_ACCOUNT_NOT_EXIST,
            Some(Messages::get0("error.protocol.app_account_not_exist")),
            Some(crate::constant::JWT_ERROR_URI.to_string()),
        ))
    }

    pub fn config_error() -> Self {
        Self::new(JwtError::new(
            CONFIG_ERROR,
            None,
            Some(crate::constant::JWT_ERROR_URI.to_string()),
        ))
    }

    pub fn invalid_request(description: impl Into<String>) -> Self {
        Self::new(JwtError::new(
            INVALID_REQUEST,
            Some(description.into()),
            None,
        ))
    }
}

impl fmt::Display for JwtAuthenticationException {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self.error.description() {
            Some(description) => formatter.write_str(description),
            None => formatter.write_str(self.error.error_code()),
        }
    }
}

impl std::error::Error for JwtAuthenticationException {}
