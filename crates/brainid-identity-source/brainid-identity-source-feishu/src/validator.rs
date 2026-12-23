use async_trait::async_trait;
use brainid_identity_source_core::IdentitySourceConfigValidator;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::config::FeiShuConfig;
use crate::constants::APP_ACCESS_TOKEN_URL;
use crate::domain::request::GetAccessTokenRequest;
use crate::domain::response::GetAccessTokenResponse;

pub struct FeiShuConfigValidator {
    http: reqwest::Client,
}

impl Default for FeiShuConfigValidator {
    fn default() -> Self {
        Self {
            http: reqwest::Client::new(),
        }
    }
}

impl FeiShuConfigValidator {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn with_http_client(http: reqwest::Client) -> Self {
        Self { http }
    }

    pub fn validate_required(config: &FeiShuConfig) -> Result<(), BrainIdException> {
        if config.app_id.as_deref().is_none_or(str::is_empty) {
            return Err(BrainIdException::new(Messages::get0(
                "validation.identity_source.feishu_config.app_id.required",
            )));
        }
        if config.app_secret.as_deref().is_none_or(str::is_empty) {
            return Err(BrainIdException::new(Messages::get0(
                "validation.identity_source.config.app_secret.required",
            )));
        }
        Ok(())
    }
}

#[async_trait]
impl IdentitySourceConfigValidator<FeiShuConfig> for FeiShuConfigValidator {
    async fn validate(&self, config: &FeiShuConfig) -> Result<bool, BrainIdException> {
        Self::validate_required(config)?;
        let request = GetAccessTokenRequest::new(
            config.app_id.clone().unwrap_or_default(),
            config.app_secret.clone().unwrap_or_default(),
        );
        let response = self
            .http
            .post(APP_ACCESS_TOKEN_URL)
            .json(&request)
            .send()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let status = response.status();
        let text = response
            .text()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        if !status.is_success() {
            return Err(BrainIdException::new(status.to_string()));
        }
        let parsed: GetAccessTokenResponse = serde_json::from_str(&text)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        if !parsed.base.is_success() {
            return Err(BrainIdException::new(parsed.base.msg.unwrap_or_default()));
        }
        Ok(true)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn requires_app_id_and_app_secret() {
        let missing_id = FeiShuConfig {
            app_secret: Some("secret".to_string()),
            ..Default::default()
        };
        let error = FeiShuConfigValidator::validate_required(&missing_id).unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("validation.identity_source.feishu_config.app_id.required")
        );
        let missing_secret = FeiShuConfig {
            app_id: Some("app-id".to_string()),
            ..Default::default()
        };
        let error = FeiShuConfigValidator::validate_required(&missing_secret).unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("validation.identity_source.config.app_secret.required")
        );
        let empty_secret = FeiShuConfig {
            app_id: Some("app-id".to_string()),
            app_secret: Some(String::new()),
            ..Default::default()
        };
        assert!(FeiShuConfigValidator::validate_required(&empty_secret).is_err());
        let complete = FeiShuConfig {
            app_id: Some("app-id".to_string()),
            app_secret: Some("secret".to_string()),
            ..Default::default()
        };
        assert!(FeiShuConfigValidator::validate_required(&complete).is_ok());
        let _ = FeiShuConfigValidator::new();
        let _ = FeiShuConfigValidator::with_http_client(reqwest::Client::new());
    }
}
