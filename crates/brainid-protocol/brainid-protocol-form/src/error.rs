use std::collections::BTreeMap;
use std::fmt;

use brainid_support::i18n::Messages;
use serde_json::Value;

use crate::parameter_names::{ERROR, ERROR_DESCRIPTION, ERROR_URI};

pub struct FormErrorCodes;

impl FormErrorCodes {
    pub const INVALID_REQUEST: &'static str = "invalid_request";
    pub const APP_ACCOUNT_NOT_EXIST: &'static str = "app_account_not_exist";
    pub const INVALID_GRANT: &'static str = "invalid_grant";
    pub const SERVER_ERROR: &'static str = "server_error";
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FormError {
    pub error_code: String,
    pub description: Option<String>,
    pub uri: Option<String>,
}

impl FormError {
    pub fn new(error_code: impl Into<String>) -> Self {
        Self {
            error_code: error_code.into(),
            description: None,
            uri: None,
        }
    }

    pub fn with_details(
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

    pub fn to_parameters(&self) -> BTreeMap<String, String> {
        let mut parameters = BTreeMap::new();
        parameters.insert(ERROR.to_string(), self.error_code.clone());
        if let Some(description) = self.description.as_deref().filter(|value| has_text(value)) {
            parameters.insert(ERROR_DESCRIPTION.to_string(), description.to_string());
        }
        if let Some(uri) = self.uri.as_deref().filter(|value| has_text(value)) {
            parameters.insert(ERROR_URI.to_string(), uri.to_string());
        }
        parameters
    }
}

impl fmt::Display for FormError {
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
pub struct FormAuthenticationException {
    pub error: FormError,
}

impl FormAuthenticationException {
    pub fn new(error: FormError) -> Self {
        Self { error }
    }
}

impl fmt::Display for FormAuthenticationException {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self.error.description.as_deref() {
            Some(description) => formatter.write_str(description),
            None => Ok(()),
        }
    }
}

impl std::error::Error for FormAuthenticationException {}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FormErrorReadError {
    pub message: String,
}

impl fmt::Display for FormErrorReadError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(&self.message)
    }
}

impl std::error::Error for FormErrorReadError {}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FormErrorWriteError {
    pub message: String,
}

impl fmt::Display for FormErrorWriteError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(&self.message)
    }
}

impl std::error::Error for FormErrorWriteError {}

pub fn read_form_error(body: &[u8]) -> Result<FormError, FormErrorReadError> {
    parse_form_error(body).map_err(|detail| FormErrorReadError {
        message: Messages::get("error.protocol.form.error_read_failed", &[detail]),
    })
}

fn parse_form_error(body: &[u8]) -> Result<FormError, String> {
    let value: Value = serde_json::from_slice(body).map_err(|error| error.to_string())?;
    let object = value
        .as_object()
        .ok_or_else(|| "expected a JSON object".to_string())?;
    let mut parameters = BTreeMap::new();
    for (key, value) in object {
        parameters.insert(key.clone(), value_to_string(value));
    }
    let error_code = parameters.get(ERROR).cloned().unwrap_or_default();
    if !has_text(&error_code) {
        return Err("errorCode cannot be empty".to_string());
    }
    Ok(FormError::with_details(
        error_code,
        parameters.get(ERROR_DESCRIPTION).cloned(),
        parameters.get(ERROR_URI).cloned(),
    ))
}

fn value_to_string(value: &Value) -> String {
    match value {
        Value::Null => "null".to_string(),
        Value::String(value) => value.clone(),
        Value::Bool(value) => value.to_string(),
        Value::Number(value) => value.to_string(),
        other => other.to_string(),
    }
}

pub fn write_form_error(error: &FormError) -> Result<Vec<u8>, FormErrorWriteError> {
    serde_json::to_vec(&error.to_parameters()).map_err(|failure| FormErrorWriteError {
        message: Messages::get(
            "error.protocol.form.error_write_failed",
            &[failure.to_string()],
        ),
    })
}

fn has_text(value: &str) -> bool {
    value.chars().any(|character| !character.is_whitespace())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn writes_and_reads_form_error() {
        let error = FormError::with_details(
            "invalid_request",
            Some("Invalid request".to_string()),
            Some("https://brainid.tolim.cn".to_string()),
        );
        let body = write_form_error(&error).unwrap();
        let text = String::from_utf8(body.clone()).unwrap();
        assert!(text.contains("\"error\":\"invalid_request\""));
        assert!(text.contains("\"error_description\":\"Invalid request\""));
        assert!(text.contains("\"error_uri\":\"https://brainid.tolim.cn\""));
        let decoded = read_form_error(&body).unwrap();
        assert_eq!(decoded, error);
    }

    #[test]
    fn omits_blank_description_and_uri() {
        let error =
            FormError::with_details("server_error", Some("   ".to_string()), Some(String::new()));
        let value: Value = serde_json::from_slice(&write_form_error(&error).unwrap()).unwrap();
        assert_eq!(value["error"], "server_error");
        assert!(value.get("error_description").is_none());
        assert!(value.get("error_uri").is_none());
    }

    #[test]
    fn rejects_unreadable_errors_with_localized_context() {
        let error = read_form_error(b"not-json").unwrap_err();
        assert!(
            error.message.contains(
                &Messages::get0("error.protocol.form.error_read_failed").replace("{0}", "")
            )
        );
        let error = read_form_error(br#"{"error":"  "}"#).unwrap_err();
        assert!(error.message.contains("errorCode cannot be empty"));
        assert!(read_form_error(br#"[]"#).is_err());
    }

    #[test]
    fn error_codes_match_legacy_values() {
        assert_eq!(FormErrorCodes::INVALID_REQUEST, "invalid_request");
        assert_eq!(
            FormErrorCodes::APP_ACCOUNT_NOT_EXIST,
            "app_account_not_exist"
        );
        assert_eq!(FormErrorCodes::INVALID_GRANT, "invalid_grant");
        assert_eq!(FormErrorCodes::SERVER_ERROR, "server_error");
    }

    #[test]
    fn formats_error_like_legacy_to_string() {
        assert_eq!(
            FormError::new("invalid_request").to_string(),
            "[invalid_request] "
        );
        let error = FormError::with_details("invalid_request", Some("Bad".to_string()), None);
        assert_eq!(error.to_string(), "[invalid_request] Bad");
    }
}
