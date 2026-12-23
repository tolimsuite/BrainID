use std::fmt;

use brainid_identity_source_core::IdentitySourceConfig;
use serde::{Deserialize, Serialize};

#[derive(Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct DingTalkConfig {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub corp_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_key: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_secret: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub aes_key: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub token: Option<String>,
}

impl IdentitySourceConfig for DingTalkConfig {}

impl fmt::Debug for DingTalkConfig {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter
            .debug_struct("DingTalkConfig")
            .field("corp_id", &self.corp_id)
            .field("app_key", &self.app_key)
            .field("app_secret", &self.app_secret.as_ref().map(|_| "***"))
            .field("aes_key", &self.aes_key.as_ref().map(|_| "***"))
            .field("token", &self.token.as_ref().map(|_| "***"))
            .finish()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_camel_case_config_fields() {
        let config = DingTalkConfig {
            corp_id: Some("corp".to_string()),
            app_key: Some("key".to_string()),
            app_secret: Some("secret".to_string()),
            aes_key: Some("aes".to_string()),
            token: Some("token".to_string()),
        };
        let json = serde_json::to_value(&config).unwrap();
        assert_eq!(json["corpId"], "corp");
        assert_eq!(json["appKey"], "key");
        assert_eq!(json["appSecret"], "secret");
        assert_eq!(json["aesKey"], "aes");
        assert_eq!(json["token"], "token");
        let decoded: DingTalkConfig = serde_json::from_value(json).unwrap();
        assert_eq!(decoded, config);
    }

    #[test]
    fn omits_missing_fields_when_serializing() {
        let config = DingTalkConfig {
            app_key: Some("key".to_string()),
            ..Default::default()
        };
        let json = serde_json::to_value(&config).unwrap();
        assert!(json.get("corpId").is_none());
        assert_eq!(json["appKey"], "key");
    }

    #[test]
    fn debug_output_redacts_secrets() {
        let config = DingTalkConfig {
            app_key: Some("key".to_string()),
            app_secret: Some("super-secret".to_string()),
            aes_key: Some("aes-secret".to_string()),
            token: Some("callback-token".to_string()),
            corp_id: Some("corp".to_string()),
        };
        let debug = format!("{config:?}");
        assert!(debug.contains("key"));
        assert!(!debug.contains("super-secret"));
        assert!(!debug.contains("aes-secret"));
        assert!(!debug.contains("callback-token"));
    }
}
