use serde::{Deserialize, Serialize};

use crate::enums::{Language, SmsType};
use crate::message::enums::SmsProvider;
use crate::message::sms::SmsProviderConfig;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SmsConfig {
    pub provider: Option<SmsProvider>,
    pub language: Option<Language>,
    pub config: Option<SmsProviderConfig>,
    pub templates: Vec<TemplateConfig>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct TemplateConfig {
    pub r#type: Option<SmsType>,
    pub code: Option<String>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sms_config_serializes_provider_language_config_and_templates() {
        let config = SmsConfig {
            provider: Some(SmsProvider::Aliyun),
            language: Some(Language::Zh),
            config: Some(SmsProviderConfig::Aliyun(
                crate::message::sms::AliyunSmsProviderConfig {
                    access_key_id: Some("ak".to_string()),
                    access_key_secret: Some("secret".to_string()),
                    sign_name: Some("BrainID".to_string()),
                },
            )),
            templates: vec![TemplateConfig {
                r#type: Some(SmsType::Login),
                code: Some("SMS_123".to_string()),
            }],
        };
        let json = serde_json::to_value(&config).expect("sms config serializes");
        assert_eq!(json["provider"], "aliyun");
        assert_eq!(json["language"], "zh");
        assert_eq!(json["config"]["provider"], "aliyun");
        assert_eq!(json["config"]["accessKeyId"], "ak");
        assert_eq!(json["templates"][0]["type"], "login");
        assert_eq!(json["templates"][0]["code"], "SMS_123");
        let decoded: SmsConfig = serde_json::from_value(json).expect("sms config deserializes");
        assert_eq!(decoded, config);
    }

    #[test]
    fn java_stored_sms_config_with_type_metadata_deserializes() {
        let json = r#"{
            "@class":"cn.tolim.brainid.communal.entity.setting.config.SmsConfig",
            "provider":"aliyun",
            "language":"en",
            "config":{
                "@class":"cn.tolim.brainid.communal.message.sms.aliyun.AliyunSmsProviderConfig",
                "provider":"aliyun",
                "accessKeyId":"ak",
                "accessKeySecret":"cipher",
                "signName":"BrainID"
            },
            "templates":[{
                "@class":"cn.tolim.brainid.communal.entity.setting.config.SmsConfig$TemplateConfig",
                "type":"login",
                "code":"SMS_123"
            }]
        }"#;
        let config: SmsConfig = serde_json::from_str(json).expect("java config parses");
        assert_eq!(config.provider, Some(SmsProvider::Aliyun));
        assert_eq!(config.language, Some(Language::En));
        assert_eq!(config.templates[0].code.as_deref(), Some("SMS_123"));
        let SmsProviderConfig::Aliyun(detail) = config.config.expect("provider config present")
        else {
            panic!("expected aliyun config");
        };
        assert_eq!(detail.access_key_id.as_deref(), Some("ak"));
        assert_eq!(detail.access_key_secret.as_deref(), Some("cipher"));
        assert_eq!(detail.sign_name.as_deref(), Some("BrainID"));
    }
}
