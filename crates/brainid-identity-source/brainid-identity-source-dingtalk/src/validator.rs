use async_trait::async_trait;
use brainid_identity_source_core::IdentitySourceConfigValidator;
use brainid_support::exception::{BrainIdException, CONSTRAINT_VIOLATION_EXCEPTION};
use brainid_support::i18n::Messages;

use crate::client::AbstractDingTalkClient;
use crate::config::DingTalkConfig;

#[derive(Debug, Clone, Copy, Default)]
pub struct DingTalkConfigValidator;

impl DingTalkConfigValidator {
    pub fn new() -> Self {
        Self
    }

    pub fn validate_required(config: &DingTalkConfig) -> Result<(), BrainIdException> {
        if config.app_key.as_deref().is_none_or(str::is_empty) {
            return Err(constraint_violation(Messages::get0(
                "validation.identity_source.dingtalk_config.app_key.required",
            )));
        }
        if config.app_secret.as_deref().is_none_or(str::is_empty) {
            return Err(constraint_violation(Messages::get0(
                "validation.identity_source.config.app_secret.required",
            )));
        }
        Ok(())
    }
}

fn constraint_violation(message: String) -> BrainIdException {
    BrainIdException::detailed(CONSTRAINT_VIOLATION_EXCEPTION, message, 400)
}

#[async_trait]
impl IdentitySourceConfigValidator<DingTalkConfig> for DingTalkConfigValidator {
    async fn validate(&self, config: &DingTalkConfig) -> Result<bool, BrainIdException> {
        Self::validate_required(config)?;
        let client = AbstractDingTalkClient::new(config.clone());
        let token = client.request_access_token().await?;
        if let Some(corp_id) = config
            .corp_id
            .as_deref()
            .filter(|value| !value.trim().is_empty())
        {
            client
                .validate_org_auth(&token.access_token, corp_id)
                .await?;
        }
        Ok(true)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn requires_app_key_and_app_secret() {
        let missing_key = DingTalkConfig {
            app_secret: Some("secret".to_string()),
            ..Default::default()
        };
        let error = DingTalkConfigValidator::validate_required(&missing_key).unwrap_err();
        assert_eq!(error.error_code(), CONSTRAINT_VIOLATION_EXCEPTION);
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.description(),
            Messages::get0("validation.identity_source.dingtalk_config.app_key.required")
        );
        let missing_secret = DingTalkConfig {
            app_key: Some("key".to_string()),
            ..Default::default()
        };
        let error = DingTalkConfigValidator::validate_required(&missing_secret).unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("validation.identity_source.config.app_secret.required")
        );
        let empty_secret = DingTalkConfig {
            app_key: Some("key".to_string()),
            app_secret: Some(String::new()),
            ..Default::default()
        };
        assert!(DingTalkConfigValidator::validate_required(&empty_secret).is_err());
        let complete = DingTalkConfig {
            app_key: Some("key".to_string()),
            app_secret: Some("secret".to_string()),
            ..Default::default()
        };
        assert!(DingTalkConfigValidator::validate_required(&complete).is_ok());
        let _ = DingTalkConfigValidator::new();
    }
}
