use std::fmt;

use brainid_identity_source_core::IdentitySourceConfig;
use serde::{Deserialize, Serialize};

#[derive(Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct FeiShuConfig {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_secret: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub encrypt_key: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub verification_token: Option<String>,
}

impl IdentitySourceConfig for FeiShuConfig {}

impl fmt::Debug for FeiShuConfig {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter
            .debug_struct("FeiShuConfig")
            .field("app_id", &self.app_id)
            .field("app_secret", &self.app_secret.as_ref().map(|_| "***"))
            .field("encrypt_key", &self.encrypt_key.as_ref().map(|_| "***"))
            .field(
                "verification_token",
                &self.verification_token.as_ref().map(|_| "***"),
            )
            .finish()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_camel_case_config_fields() {
        let config = FeiShuConfig {
            app_id: Some("app-id".to_string()),
            app_secret: Some("app-secret".to_string()),
            encrypt_key: Some("encrypt-key".to_string()),
            verification_token: Some("verification-token".to_string()),
        };
        let json = serde_json::to_value(&config).unwrap();
        assert_eq!(json["appId"], "app-id");
        assert_eq!(json["appSecret"], "app-secret");
        assert_eq!(json["encryptKey"], "encrypt-key");
        assert_eq!(json["verificationToken"], "verification-token");
        let decoded: FeiShuConfig = serde_json::from_value(json).unwrap();
        assert_eq!(decoded, config);
    }

    #[test]
    fn debug_output_redacts_secrets() {
        let config = FeiShuConfig {
            app_id: Some("app-id".to_string()),
            app_secret: Some("super-secret".to_string()),
            encrypt_key: Some("encrypt-secret".to_string()),
            verification_token: Some("verification-secret".to_string()),
        };
        let debug = format!("{config:?}");
        assert!(debug.contains("app-id"));
        assert!(!debug.contains("super-secret"));
        assert!(!debug.contains("encrypt-secret"));
        assert!(!debug.contains("verification-secret"));
    }
}
