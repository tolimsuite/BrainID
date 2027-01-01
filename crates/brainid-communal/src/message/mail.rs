use serde::{Deserialize, Serialize};

use crate::enums::Language;
use crate::message::enums::{MailProvider, MailSafetyType};
use crate::validation::{ValidationViolation, finish, require_not_empty, require_present};

const PLATFORM_REQUIRED: &str = "validation.communal.mail_provider.platform.required";
const SMTP_HOST_REQUIRED: &str = "validation.communal.mail_provider.smtp_host.required";
const PORT_REQUIRED: &str = "validation.communal.mail_provider.port.required";
const SECURITY_MODE_REQUIRED: &str = "validation.communal.mail_provider.security_mode.required";
const USERNAME_REQUIRED: &str = "validation.communal.mail_provider.username.required";
const PASSWORD_REQUIRED: &str = "validation.communal.mail_provider.password.required";

#[derive(Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct MailProviderConfig {
    pub provider: Option<MailProvider>,
    pub smtp_url: Option<String>,
    pub port: Option<i32>,
    pub safety_type: Option<MailSafetyType>,
    pub username: Option<String>,
    pub secret: Option<String>,
    pub language: Option<Language>,
}

impl std::fmt::Debug for MailProviderConfig {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("MailProviderConfig")
            .field("provider", &self.provider)
            .field("smtp_url", &self.smtp_url)
            .field("port", &self.port)
            .field("safety_type", &self.safety_type)
            .field("username", &self.username)
            .field("secret", &self.secret.as_ref().map(|_| "[redacted]"))
            .field("language", &self.language)
            .finish()
    }
}

impl MailProviderConfig {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_present(
            &mut violations,
            "provider",
            PLATFORM_REQUIRED,
            self.provider.as_ref(),
        );
        require_not_empty(
            &mut violations,
            "smtpUrl",
            SMTP_HOST_REQUIRED,
            self.smtp_url.as_deref(),
        );
        require_present(&mut violations, "port", PORT_REQUIRED, self.port.as_ref());
        require_present(
            &mut violations,
            "safetyType",
            SECURITY_MODE_REQUIRED,
            self.safety_type.as_ref(),
        );
        require_not_empty(
            &mut violations,
            "username",
            USERNAME_REQUIRED,
            self.username.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "secret",
            PASSWORD_REQUIRED,
            self.secret.as_deref(),
        );
        finish(violations)
    }

    pub fn language_or_default(&self) -> Language {
        self.language.unwrap_or(Language::Zh)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn valid_config() -> MailProviderConfig {
        MailProviderConfig {
            provider: Some(MailProvider::Customize),
            smtp_url: Some("smtp.example.com".to_string()),
            port: Some(25),
            safety_type: Some(MailSafetyType::None),
            username: Some("noreply@example.com".to_string()),
            secret: Some("secret".to_string()),
            language: Some(Language::En),
        }
    }

    #[test]
    fn valid_config_passes_validation_and_round_trips() {
        let config = valid_config();
        assert!(config.validate().is_ok());
        let json = serde_json::to_value(&config).expect("config serializes");
        assert_eq!(json["provider"], "customize");
        assert_eq!(json["smtpUrl"], "smtp.example.com");
        assert_eq!(json["safetyType"], "none");
        let decoded: MailProviderConfig =
            serde_json::from_value(json).expect("config deserializes");
        assert_eq!(decoded, config);
    }

    #[test]
    fn missing_fields_are_reported_with_legacy_validation_keys() {
        let violations = MailProviderConfig::default()
            .validate()
            .expect_err("empty config is rejected");
        let keys: Vec<&str> = violations
            .iter()
            .map(ValidationViolation::message_key)
            .collect();
        assert_eq!(
            keys,
            vec![
                PLATFORM_REQUIRED,
                SMTP_HOST_REQUIRED,
                PORT_REQUIRED,
                SECURITY_MODE_REQUIRED,
                USERNAME_REQUIRED,
                PASSWORD_REQUIRED,
            ]
        );
        let fields: Vec<&str> = violations.iter().map(ValidationViolation::field).collect();
        assert_eq!(
            fields,
            vec![
                "provider",
                "smtpUrl",
                "port",
                "safetyType",
                "username",
                "secret"
            ]
        );
    }

    #[test]
    fn blank_credentials_are_rejected_but_whitespace_is_not_trimmed() {
        let mut config = valid_config();
        config.username = Some(String::new());
        config.secret = Some(String::new());
        let violations = config
            .validate()
            .expect_err("blank credentials are rejected");
        assert_eq!(violations.len(), 2);
        assert_eq!(violations[0].field(), "username");
        assert_eq!(violations[1].field(), "secret");

        config.username = Some(" ".to_string());
        config.secret = Some(" ".to_string());
        assert!(config.validate().is_ok());
    }

    #[test]
    fn language_defaults_to_chinese_when_absent() {
        let config = MailProviderConfig::default();
        assert_eq!(config.language_or_default(), Language::Zh);
        assert_eq!(valid_config().language_or_default(), Language::En);
    }
}

#[cfg(test)]
mod redaction_tests {
    use super::*;

    #[test]
    fn mail_provider_config_debug_output_redacts_secret() {
        let config = MailProviderConfig {
            provider: Some(MailProvider::Customize),
            smtp_url: Some("smtp.example.com".to_string()),
            secret: Some("smtp-password".to_string()),
            ..MailProviderConfig::default()
        };
        let debug = format!("{config:?}");
        assert!(debug.contains("smtp.example.com"));
        assert!(!debug.contains("smtp-password"));
        assert!(debug.contains("[redacted]"));
    }
}
