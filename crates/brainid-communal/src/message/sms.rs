use std::collections::BTreeMap;
use std::fmt;
use std::time::Duration;

use async_trait::async_trait;
use brainid_support::i18n::Messages;
use serde::de::{MapAccess, Visitor};
use serde::ser::SerializeMap;
use serde::{Deserialize, Deserializer, Serialize, Serializer};

use crate::message::enums::SmsProvider;
use crate::validation::ValidationViolation;

pub mod aliyun;
pub mod qiniu;
pub mod tencent;

#[cfg(test)]
pub(crate) mod test_server;

pub use aliyun::{AliyunSmsProviderConfig, AliyunSmsProviderSend};
pub use qiniu::{QiNiuSmsProviderConfig, QiNiuSmsProviderSend};
pub use tencent::{TencentSmsProviderConfig, TencentSmsProviderSend};

pub(crate) const SMS_CONNECT_TIMEOUT: Duration = Duration::from_secs(10);
pub(crate) const SMS_REQUEST_TIMEOUT: Duration = Duration::from_secs(30);

pub(crate) fn sms_http_client_builder(timeout: Duration) -> reqwest::ClientBuilder {
    reqwest::Client::builder()
        .connect_timeout(SMS_CONNECT_TIMEOUT.min(timeout))
        .read_timeout(timeout)
        .timeout(timeout)
}

pub(crate) fn sms_http_client(timeout: Duration) -> reqwest::Client {
    sms_http_client_builder(timeout)
        .build()
        .expect("SMS HTTP client configuration is valid")
}

pub(crate) fn sms_request_error_message(error: &reqwest::Error) -> String {
    if error.is_timeout() {
        Messages::get0("error.communal.sms.timeout")
    } else {
        error.to_string()
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct SmsParameters {
    entries: Vec<(String, String)>,
}

impl SmsParameters {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn insert(&mut self, key: impl Into<String>, value: impl Into<String>) {
        let key = key.into();
        let value = value.into();
        if let Some((_, existing)) = self
            .entries
            .iter_mut()
            .find(|(candidate, _)| *candidate == key)
        {
            *existing = value;
        } else {
            self.entries.push((key, value));
        }
    }

    pub fn get(&self, key: &str) -> Option<&String> {
        self.entries
            .iter()
            .find(|(candidate, _)| candidate == key)
            .map(|(_, value)| value)
    }

    pub fn remove(&mut self, key: &str) -> Option<String> {
        let index = self
            .entries
            .iter()
            .position(|(candidate, _)| candidate == key)?;
        Some(self.entries.remove(index).1)
    }

    pub fn len(&self) -> usize {
        self.entries.len()
    }

    pub fn is_empty(&self) -> bool {
        self.entries.is_empty()
    }

    pub fn iter(&self) -> impl Iterator<Item = (&String, &String)> {
        self.entries.iter().map(|(key, value)| (key, value))
    }

    pub fn values(&self) -> impl Iterator<Item = &String> {
        self.entries.iter().map(|(_, value)| value)
    }

    pub fn into_entries(self) -> Vec<(String, String)> {
        self.entries
    }
}

impl FromIterator<(String, String)> for SmsParameters {
    fn from_iter<T: IntoIterator<Item = (String, String)>>(iter: T) -> Self {
        let mut parameters = Self::new();
        for (key, value) in iter {
            parameters.insert(key, value);
        }
        parameters
    }
}

impl From<BTreeMap<String, String>> for SmsParameters {
    fn from(value: BTreeMap<String, String>) -> Self {
        value.into_iter().collect()
    }
}

impl Serialize for SmsParameters {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        let mut map = serializer.serialize_map(Some(self.entries.len()))?;
        for (key, value) in &self.entries {
            map.serialize_entry(key, value)?;
        }
        map.end()
    }
}

impl<'de> Deserialize<'de> for SmsParameters {
    fn deserialize<D: Deserializer<'de>>(deserializer: D) -> Result<Self, D::Error> {
        deserializer.deserialize_map(SmsParametersVisitor)
    }
}

struct SmsParametersVisitor;

impl<'de> Visitor<'de> for SmsParametersVisitor {
    type Value = SmsParameters;

    fn expecting(&self, formatter: &mut fmt::Formatter) -> fmt::Result {
        formatter.write_str("a map of SMS template parameters")
    }

    fn visit_map<A: MapAccess<'de>>(self, mut map: A) -> Result<Self::Value, A::Error> {
        let mut parameters = SmsParameters::new();
        while let Some((key, value)) = map.next_entry::<String, String>()? {
            parameters.insert(key, value);
        }
        Ok(parameters)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SendSmsRequest {
    pub phone: Option<String>,
    pub template: Option<String>,
    pub parameters: SmsParameters,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SmsResponse {
    pub message: Option<String>,
    pub success: Option<bool>,
    pub provider: Option<SmsProvider>,
}

impl SmsResponse {
    pub fn new(
        message: Option<String>,
        success: Option<bool>,
        provider: Option<SmsProvider>,
    ) -> Self {
        Self {
            message,
            success,
            provider,
        }
    }

    pub fn is_success(&self) -> bool {
        self.success == Some(true)
    }
}

#[async_trait]
pub trait SmsProviderSend: Send + Sync {
    async fn send(&self, request: SendSmsRequest) -> Option<SmsResponse>;

    fn provider(&self) -> Option<SmsProvider>;
}

#[derive(Debug, Clone, Copy, Default)]
pub struct SmsNoneProviderSend;

#[async_trait]
impl SmsProviderSend for SmsNoneProviderSend {
    async fn send(&self, _request: SendSmsRequest) -> Option<SmsResponse> {
        None
    }

    fn provider(&self) -> Option<SmsProvider> {
        None
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(tag = "provider", rename_all = "lowercase")]
pub enum SmsProviderConfig {
    Aliyun(AliyunSmsProviderConfig),
    Tencent(TencentSmsProviderConfig),
    Qiniu(QiNiuSmsProviderConfig),
}

impl Default for SmsProviderConfig {
    fn default() -> Self {
        Self::Aliyun(AliyunSmsProviderConfig::default())
    }
}

impl SmsProviderConfig {
    pub fn provider(&self) -> SmsProvider {
        match self {
            Self::Aliyun(_) => SmsProvider::Aliyun,
            Self::Tencent(_) => SmsProvider::Tencent,
            Self::Qiniu(_) => SmsProvider::Qiniu,
        }
    }

    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        match self {
            Self::Aliyun(config) => config.validate(),
            Self::Tencent(config) => config.validate(),
            Self::Qiniu(config) => config.validate(),
        }
    }
}

pub struct SmsSendProviderFactory;

impl SmsSendProviderFactory {
    pub fn new_instance(config: &SmsProviderConfig) -> Box<dyn SmsProviderSend> {
        match config {
            SmsProviderConfig::Aliyun(config) => {
                Box::new(AliyunSmsProviderSend::new(config.clone()))
            }
            SmsProviderConfig::Tencent(config) => {
                Box::new(TencentSmsProviderSend::new(config.clone()))
            }
            SmsProviderConfig::Qiniu(config) => Box::new(QiNiuSmsProviderSend::new(config.clone())),
        }
    }

    pub fn new_none_instance() -> Box<dyn SmsProviderSend> {
        Box::new(SmsNoneProviderSend)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parameters_keep_insertion_order_and_replace_in_place() {
        let mut parameters = SmsParameters::new();
        parameters.insert("verify_code", "123456");
        parameters.insert("expire_time", "5");
        parameters.insert("phone", "13800138000");
        parameters.insert("verify_code", "654321");
        let entries = parameters.into_entries();
        assert_eq!(
            entries,
            vec![
                ("verify_code".to_string(), "654321".to_string()),
                ("expire_time".to_string(), "5".to_string()),
                ("phone".to_string(), "13800138000".to_string()),
            ]
        );
    }

    #[test]
    fn parameters_round_trip_as_an_ordered_json_object() {
        let mut parameters = SmsParameters::new();
        parameters.insert("verify_code", "123456");
        parameters.insert("expire_time", "5");
        let json = serde_json::to_string(&parameters).expect("parameters serialize");
        assert_eq!(json, "{\"verify_code\":\"123456\",\"expire_time\":\"5\"}");
        let decoded: SmsParameters = serde_json::from_str(&json).expect("parameters deserialize");
        assert_eq!(decoded, parameters);
        assert_eq!(
            decoded.get("verify_code").map(String::as_str),
            Some("123456")
        );
    }

    #[test]
    fn parameters_remove_and_missing_lookup() {
        let mut parameters = SmsParameters::from(BTreeMap::from([
            ("phone".to_string(), "13800138000".to_string()),
            ("template_code".to_string(), "SMS_1".to_string()),
            ("verify_code".to_string(), "123456".to_string()),
        ]));
        assert_eq!(parameters.remove("phone").as_deref(), Some("13800138000"));
        assert_eq!(parameters.remove("phone"), None);
        assert_eq!(parameters.len(), 2);
        assert_eq!(parameters.iter().count(), 2);
        assert_eq!(parameters.values().count(), 2);
        assert!(!parameters.is_empty());
    }

    #[test]
    fn response_serializes_message_success_and_provider_code() {
        let response = SmsResponse::new(
            Some("OK".to_string()),
            Some(true),
            Some(SmsProvider::Aliyun),
        );
        let json = serde_json::to_string(&response).expect("response serializes");
        assert_eq!(
            json,
            "{\"message\":\"OK\",\"success\":true,\"provider\":\"aliyun\"}"
        );
        let decoded: SmsResponse = serde_json::from_str(&json).expect("response deserializes");
        assert_eq!(decoded, response);
        assert!(response.is_success());
        assert!(!SmsResponse::default().is_success());
    }

    #[test]
    fn send_request_round_trips() {
        let request = SendSmsRequest {
            phone: Some("13800138000".to_string()),
            template: Some("SMS_123".to_string()),
            parameters: SmsParameters::from(BTreeMap::from([(
                "verify_code".to_string(),
                "123456".to_string(),
            )])),
        };
        let json = serde_json::to_value(&request).expect("request serializes");
        assert_eq!(json["phone"], "13800138000");
        assert_eq!(json["template"], "SMS_123");
        assert_eq!(json["parameters"]["verify_code"], "123456");
        let decoded: SendSmsRequest = serde_json::from_value(json).expect("request deserializes");
        assert_eq!(decoded, request);
    }

    #[test]
    fn aliyun_config_round_trips_and_validates_required_fields() {
        let config = AliyunSmsProviderConfig {
            access_key_id: Some("ak".to_string()),
            access_key_secret: Some("secret".to_string()),
            sign_name: Some("BrainID".to_string()),
        };
        assert!(config.validate().is_ok());
        let config = SmsProviderConfig::Aliyun(config);
        let json = serde_json::to_value(&config).expect("config serializes");
        assert_eq!(json["provider"], "aliyun");
        assert_eq!(json["accessKeyId"], "ak");
        assert_eq!(json["signName"], "BrainID");
        let decoded: SmsProviderConfig = serde_json::from_value(json).expect("config deserializes");
        assert_eq!(decoded, config);
        assert_eq!(decoded.provider(), SmsProvider::Aliyun);

        let violations = AliyunSmsProviderConfig::default()
            .validate()
            .expect_err("empty aliyun config is rejected");
        let keys: Vec<&str> = violations
            .iter()
            .map(ValidationViolation::message_key)
            .collect();
        assert_eq!(
            keys,
            vec![
                "validation.communal.aliyun_sms.access_key_id.required",
                "validation.communal.aliyun_sms.access_key_secret.required",
                "validation.communal.aliyun_sms.sign_name.required",
            ]
        );
    }

    #[test]
    fn qiniu_config_round_trips_and_validates_required_fields() {
        let config = QiNiuSmsProviderConfig {
            access_key: Some("ak".to_string()),
            secret_key: Some("secret".to_string()),
        };
        assert!(config.validate().is_ok());
        let config = SmsProviderConfig::Qiniu(config);
        let json = serde_json::to_value(&config).expect("config serializes");
        assert_eq!(json["provider"], "qiniu");
        assert_eq!(json["accessKey"], "ak");
        assert_eq!(json["secretKey"], "secret");
        let decoded: SmsProviderConfig = serde_json::from_value(json).expect("config deserializes");
        assert_eq!(decoded, config);
        assert_eq!(decoded.provider(), SmsProvider::Qiniu);

        let violations = QiNiuSmsProviderConfig::default()
            .validate()
            .expect_err("empty qiniu config is rejected");
        let keys: Vec<&str> = violations
            .iter()
            .map(ValidationViolation::message_key)
            .collect();
        assert_eq!(
            keys,
            vec![
                "validation.communal.qiniu_sms.access_key.required",
                "validation.communal.qiniu_sms.secret_key.required",
            ]
        );
    }

    #[test]
    fn tencent_config_round_trips_and_validates_required_fields() {
        let config = TencentSmsProviderConfig {
            secret_id: Some("sid".to_string()),
            secret_key: Some("skey".to_string()),
            sdk_app_id: Some("1400006666".to_string()),
            sign_name: Some("BrainID".to_string()),
            region: Some("ap-guangzhou".to_string()),
        };
        assert!(config.validate().is_ok());
        let config = SmsProviderConfig::Tencent(config);
        let json = serde_json::to_value(&config).expect("config serializes");
        assert_eq!(json["provider"], "tencent");
        assert_eq!(json["secretId"], "sid");
        assert_eq!(json["sdkAppId"], "1400006666");
        let decoded: SmsProviderConfig = serde_json::from_value(json).expect("config deserializes");
        assert_eq!(decoded, config);
        assert_eq!(decoded.provider(), SmsProvider::Tencent);

        let violations = TencentSmsProviderConfig::default()
            .validate()
            .expect_err("empty tencent config is rejected");
        let keys: Vec<&str> = violations
            .iter()
            .map(ValidationViolation::message_key)
            .collect();
        assert_eq!(
            keys,
            vec![
                "validation.communal.tencent_sms.secret_id.required",
                "validation.communal.tencent_sms.secret_key.required",
                "validation.communal.tencent_sms.app_id.required",
                "validation.communal.tencent_sms.sign.required",
                "validation.communal.tencent_sms.region.required",
            ]
        );
    }

    #[test]
    fn default_provider_config_is_an_empty_aliyun_config() {
        let config = SmsProviderConfig::default();
        assert_eq!(config.provider(), SmsProvider::Aliyun);
        let violations = config.validate().expect_err("default config is incomplete");
        assert_eq!(violations.len(), 3);
    }

    #[test]
    fn factory_returns_the_provider_matching_the_config_variant() {
        let config = SmsProviderConfig::Qiniu(QiNiuSmsProviderConfig::default());
        let sender = SmsSendProviderFactory::new_instance(&config);
        assert_eq!(sender.provider(), Some(SmsProvider::Qiniu));
        let none = SmsSendProviderFactory::new_none_instance();
        assert_eq!(none.provider(), None);
    }

    #[tokio::test]
    async fn none_provider_returns_no_response() {
        let sender = SmsNoneProviderSend;
        assert!(sender.send(SendSmsRequest::default()).await.is_none());
        assert_eq!(sender.provider(), None);
    }
}
