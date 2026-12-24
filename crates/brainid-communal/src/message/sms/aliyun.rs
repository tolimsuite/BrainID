use std::collections::BTreeMap;

use async_trait::async_trait;
use base64::Engine as _;
use brainid_support::i18n::Messages;
use chrono::Utc;
use hmac::{Hmac, Mac};
use serde::{Deserialize, Serialize};
use sha1::Sha1;

use crate::message::enums::SmsProvider;
use crate::message::sms::{
    SMS_REQUEST_TIMEOUT, SendSmsRequest, SmsProviderSend, SmsResponse, sms_http_client,
    sms_request_error_message,
};
use crate::validation::{ValidationViolation, finish, require_not_empty};

pub const ALIYUN_SMS_ENDPOINT: &str = "https://dysmsapi.aliyuncs.com";
const ACCESS_KEY_ID_REQUIRED: &str = "validation.communal.aliyun_sms.access_key_id.required";
const ACCESS_KEY_SECRET_REQUIRED: &str =
    "validation.communal.aliyun_sms.access_key_secret.required";
const SIGN_NAME_REQUIRED: &str = "validation.communal.aliyun_sms.sign_name.required";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AliyunSmsProviderConfig {
    pub access_key_id: Option<String>,
    pub access_key_secret: Option<String>,
    pub sign_name: Option<String>,
}

impl AliyunSmsProviderConfig {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "accessKeyId",
            ACCESS_KEY_ID_REQUIRED,
            self.access_key_id.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "accessKeySecret",
            ACCESS_KEY_SECRET_REQUIRED,
            self.access_key_secret.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "signName",
            SIGN_NAME_REQUIRED,
            self.sign_name.as_deref(),
        );
        finish(violations)
    }
}

pub struct AliyunSmsProviderSend {
    config: AliyunSmsProviderConfig,
    endpoint: String,
    client: reqwest::Client,
}

impl AliyunSmsProviderSend {
    pub fn new(config: AliyunSmsProviderConfig) -> Self {
        Self::with_endpoint(config, ALIYUN_SMS_ENDPOINT)
    }

    pub fn with_endpoint(config: AliyunSmsProviderConfig, endpoint: impl Into<String>) -> Self {
        Self {
            config,
            endpoint: endpoint.into(),
            client: sms_http_client(SMS_REQUEST_TIMEOUT),
        }
    }

    fn failure(&self, message: String) -> SmsResponse {
        tracing::error!(
            "{}",
            Messages::get(
                "log.communal.sms.aliyun.send_failed",
                std::slice::from_ref(&message)
            )
        );
        SmsResponse::new(Some(message), Some(false), Some(SmsProvider::Aliyun))
    }

    fn rpc_signature(params: &BTreeMap<String, String>, method: &str, secret: &str) -> String {
        let canonical = params
            .iter()
            .filter(|(_, value)| !value.is_empty())
            .map(|(key, value)| {
                format!(
                    "{}={}",
                    urlencoding::encode(key),
                    urlencoding::encode(value)
                )
            })
            .collect::<Vec<_>>()
            .join("&");
        let string_to_sign = format!(
            "{method}&{}&{}",
            urlencoding::encode("/"),
            urlencoding::encode(&canonical)
        );
        let mut mac = Hmac::<Sha1>::new_from_slice(format!("{secret}&").as_bytes())
            .expect("HMAC accepts keys of any length");
        mac.update(string_to_sign.as_bytes());
        base64::engine::general_purpose::STANDARD.encode(mac.finalize().into_bytes())
    }
}

#[derive(Debug, Deserialize)]
struct AliyunSendSmsResponseBody {
    #[serde(rename = "Code")]
    code: Option<String>,
    #[serde(rename = "Message")]
    message: Option<String>,
    #[serde(rename = "RequestId")]
    request_id: Option<String>,
}

#[async_trait]
impl SmsProviderSend for AliyunSmsProviderSend {
    async fn send(&self, request: SendSmsRequest) -> Option<SmsResponse> {
        let Some(access_key_id) = self
            .config
            .access_key_id
            .as_deref()
            .filter(|value| !value.is_empty())
        else {
            return Some(self.failure(Messages::get0(ACCESS_KEY_ID_REQUIRED)));
        };
        let Some(access_key_secret) = self
            .config
            .access_key_secret
            .as_deref()
            .filter(|value| !value.is_empty())
        else {
            return Some(self.failure(Messages::get0(ACCESS_KEY_SECRET_REQUIRED)));
        };
        let Some(sign_name) = self
            .config
            .sign_name
            .as_deref()
            .filter(|value| !value.is_empty())
        else {
            return Some(self.failure(Messages::get0(SIGN_NAME_REQUIRED)));
        };
        let template_param = match serde_json::to_string(&request.parameters) {
            Ok(value) => value,
            Err(error) => return Some(self.failure(error.to_string())),
        };
        let mut query = BTreeMap::new();
        query.insert("Action".to_string(), "SendSms".to_string());
        query.insert("Format".to_string(), "json".to_string());
        query.insert("Version".to_string(), "2017-05-25".to_string());
        query.insert(
            "Timestamp".to_string(),
            Utc::now().format("%Y-%m-%dT%H:%M:%SZ").to_string(),
        );
        query.insert(
            "SignatureNonce".to_string(),
            uuid::Uuid::new_v4().to_string(),
        );
        query.insert("SignatureMethod".to_string(), "HMAC-SHA1".to_string());
        query.insert("SignatureVersion".to_string(), "1.0".to_string());
        query.insert("AccessKeyId".to_string(), access_key_id.to_string());
        if let Some(phone) = request.phone.as_deref() {
            query.insert("PhoneNumbers".to_string(), phone.to_string());
        }
        query.insert("SignName".to_string(), sign_name.to_string());
        if let Some(template) = request.template.as_deref() {
            query.insert("TemplateCode".to_string(), template.to_string());
        }
        query.insert("TemplateParam".to_string(), template_param);
        let signature = Self::rpc_signature(&query, "POST", access_key_secret);
        query.insert("Signature".to_string(), signature);
        let response = match self
            .client
            .post(&self.endpoint)
            .query(&query)
            .header("x-acs-version", "2017-05-25")
            .header("x-acs-action", "SendSms")
            .send()
            .await
        {
            Ok(response) => response,
            Err(error) => return Some(self.failure(sms_request_error_message(&error))),
        };
        let status = response.status();
        let text = match response.text().await {
            Ok(text) => text,
            Err(error) => return Some(self.failure(sms_request_error_message(&error))),
        };
        let parsed: Option<AliyunSendSmsResponseBody> = serde_json::from_str(&text).ok();
        if !status.is_success() {
            let message = parsed
                .as_ref()
                .and_then(|body| body.message.clone())
                .unwrap_or_else(|| text.clone());
            let request_id = parsed
                .as_ref()
                .and_then(|body| body.request_id.clone())
                .unwrap_or_default();
            return Some(self.failure(format!(
                "code: {}, {} request id: {}",
                status.as_u16(),
                message,
                request_id
            )));
        }
        let Some(body) = parsed else {
            return Some(self.failure(text));
        };
        let success = body.code.as_deref() == Some("OK");
        Some(SmsResponse::new(
            body.message,
            Some(success),
            Some(SmsProvider::Aliyun),
        ))
    }

    fn provider(&self) -> Option<SmsProvider> {
        Some(SmsProvider::Aliyun)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::message::sms::SmsParameters;
    use crate::message::sms::test_server::{spawn_http_server, spawn_stalled_http_server};
    use std::time::Duration;

    fn config() -> AliyunSmsProviderConfig {
        AliyunSmsProviderConfig {
            access_key_id: Some("test-ak".to_string()),
            access_key_secret: Some("test-secret".to_string()),
            sign_name: Some("BrainID".to_string()),
        }
    }

    fn request() -> SendSmsRequest {
        let mut parameters = SmsParameters::new();
        parameters.insert("verify_code", "123456");
        parameters.insert("expire_time", "5");
        SendSmsRequest {
            phone: Some("13800138000".to_string()),
            template: Some("SMS_123".to_string()),
            parameters,
        }
    }

    fn expected_signature(params: &BTreeMap<String, String>, secret: &str) -> String {
        let canonical = params
            .iter()
            .filter(|(_, value)| !value.is_empty())
            .map(|(key, value)| {
                format!(
                    "{}={}",
                    urlencoding::encode(key),
                    urlencoding::encode(value)
                )
            })
            .collect::<Vec<_>>()
            .join("&");
        let string_to_sign = format!(
            "POST&{}&{}",
            urlencoding::encode("/"),
            urlencoding::encode(&canonical)
        );
        let mut mac = Hmac::<Sha1>::new_from_slice(format!("{secret}&").as_bytes()).unwrap();
        mac.update(string_to_sign.as_bytes());
        base64::engine::general_purpose::STANDARD.encode(mac.finalize().into_bytes())
    }

    #[tokio::test]
    async fn aliyun_provider_posts_the_signed_rpc_query_and_maps_success() {
        let server =
            spawn_http_server(200, r#"{"Code":"OK","Message":"OK","RequestId":"req-1"}"#).await;
        let sender = AliyunSmsProviderSend::with_endpoint(config(), &server.endpoint);
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(true));
        assert_eq!(response.message.as_deref(), Some("OK"));
        assert_eq!(response.provider, Some(SmsProvider::Aliyun));
        assert_eq!(sender.provider(), Some(SmsProvider::Aliyun));

        let captured = server.requests.lock().unwrap().clone();
        assert_eq!(captured.len(), 1);
        let captured = &captured[0];
        assert_eq!(captured.method, "POST");
        assert_eq!(captured.path_only(), "/");
        assert!(captured.body.is_empty());
        assert_eq!(captured.header("x-acs-action"), Some("SendSms"));
        assert_eq!(captured.header("x-acs-version"), Some("2017-05-25"));

        let query = captured
            .query()
            .into_iter()
            .collect::<BTreeMap<String, String>>();
        assert_eq!(query.get("Action").map(String::as_str), Some("SendSms"));
        assert_eq!(query.get("Format").map(String::as_str), Some("json"));
        assert_eq!(query.get("Version").map(String::as_str), Some("2017-05-25"));
        assert_eq!(
            query.get("PhoneNumbers").map(String::as_str),
            Some("13800138000")
        );
        assert_eq!(query.get("SignName").map(String::as_str), Some("BrainID"));
        assert_eq!(
            query.get("TemplateCode").map(String::as_str),
            Some("SMS_123")
        );
        let template_param: serde_json::Value =
            serde_json::from_str(&query["TemplateParam"]).unwrap();
        assert_eq!(template_param["verify_code"], "123456");
        assert_eq!(template_param["expire_time"], "5");
        assert_eq!(
            query.get("AccessKeyId").map(String::as_str),
            Some("test-ak")
        );
        assert_eq!(
            query.get("SignatureMethod").map(String::as_str),
            Some("HMAC-SHA1")
        );
        assert_eq!(
            query.get("SignatureVersion").map(String::as_str),
            Some("1.0")
        );
        let timestamp = query["Timestamp"].clone();
        assert_eq!(timestamp.len(), "2026-12-23T00:00:00Z".len());
        assert!(timestamp.ends_with('Z'));
        assert!(!query["SignatureNonce"].is_empty());
        let mut signed = query.clone();
        let signature = signed.remove("Signature").expect("signature present");
        assert_eq!(signature, expected_signature(&signed, "test-secret"));
        assert_eq!(
            query["SignatureNonce"].len(),
            uuid::Uuid::new_v4().to_string().len()
        );
    }

    #[tokio::test]
    async fn aliyun_provider_maps_a_non_ok_code_to_a_failure_response() {
        let server = spawn_http_server(
            200,
            r#"{"Code":"isv.BUSINESS_LIMIT_CONTROL","Message":"limit","RequestId":"req-2"}"#,
        )
        .await;
        let sender = AliyunSmsProviderSend::with_endpoint(config(), &server.endpoint);
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(false));
        assert_eq!(response.message.as_deref(), Some("limit"));
        assert_eq!(response.provider, Some(SmsProvider::Aliyun));
    }

    #[tokio::test]
    async fn aliyun_provider_maps_an_http_error_like_the_sdk_exception() {
        let server = spawn_http_server(
            400,
            r#"{"Code":"InvalidParameter","Message":"bad phone","RequestId":"req-3"}"#,
        )
        .await;
        let sender = AliyunSmsProviderSend::with_endpoint(config(), &server.endpoint);
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(false));
        assert_eq!(
            response.message.as_deref(),
            Some("code: 400, bad phone request id: req-3")
        );
    }

    #[tokio::test]
    async fn aliyun_provider_without_credentials_fails_without_a_request() {
        let server = spawn_http_server(200, "{}").await;
        let sender = AliyunSmsProviderSend::with_endpoint(
            AliyunSmsProviderConfig::default(),
            &server.endpoint,
        );
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(false));
        assert_eq!(response.provider, Some(SmsProvider::Aliyun));
        assert!(server.requests.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn aliyun_provider_maps_a_timed_out_request_to_the_localized_timeout_message() {
        let endpoint = spawn_stalled_http_server().await;
        let sender = AliyunSmsProviderSend {
            config: config(),
            endpoint,
            client: crate::message::sms::sms_http_client(Duration::from_millis(200)),
        };
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(false));
        assert_eq!(
            response.message.as_deref(),
            Some(Messages::get0("error.communal.sms.timeout").as_str())
        );
        assert_eq!(response.provider, Some(SmsProvider::Aliyun));
    }
}
