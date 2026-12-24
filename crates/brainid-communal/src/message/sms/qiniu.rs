use async_trait::async_trait;
use base64::Engine as _;
use brainid_support::i18n::Messages;
use chrono::Utc;
use hmac::{Hmac, Mac};
use serde::{Deserialize, Serialize};
use sha1::Sha1;

use crate::message::enums::SmsProvider;
use crate::message::sms::{
    SMS_REQUEST_TIMEOUT, SendSmsRequest, SmsParameters, SmsProviderSend, SmsResponse,
    sms_http_client_builder, sms_request_error_message,
};
use crate::validation::{ValidationViolation, finish, require_not_empty};

pub const QINIU_SMS_ENDPOINT: &str = "https://sms.qiniuapi.com";
/// `com.qiniu.http.Client.userAgent()` prefix for the pinned qiniu-legacy-sdk 7.19.0.
pub const QINIU_SMS_USER_AGENT: &str = "Qiniulegacy/7.19.0";
const ACCESS_KEY_REQUIRED: &str = "validation.communal.qiniu_sms.access_key.required";
const SECRET_KEY_REQUIRED: &str = "validation.communal.qiniu_sms.secret_key.required";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct QiNiuSmsProviderConfig {
    pub access_key: Option<String>,
    pub secret_key: Option<String>,
}

impl QiNiuSmsProviderConfig {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "accessKey",
            ACCESS_KEY_REQUIRED,
            self.access_key.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "secretKey",
            SECRET_KEY_REQUIRED,
            self.secret_key.as_deref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Serialize)]
struct QiNiuSendSmsBody<'a> {
    #[serde(skip_serializing_if = "Option::is_none")]
    template_id: Option<&'a str>,
    #[serde(skip_serializing_if = "Option::is_none")]
    mobile: Option<&'a str>,
    parameters: &'a SmsParameters,
}

#[derive(Debug, Deserialize)]
struct QiNiuSendSmsResponse {
    message_id: Option<String>,
}

pub struct QiNiuSmsProviderSend {
    config: QiNiuSmsProviderConfig,
    endpoint: String,
    client: reqwest::Client,
}

impl QiNiuSmsProviderSend {
    pub fn new(config: QiNiuSmsProviderConfig) -> Self {
        Self::with_endpoint(config, QINIU_SMS_ENDPOINT)
    }

    pub fn with_endpoint(config: QiNiuSmsProviderConfig, endpoint: impl Into<String>) -> Self {
        let client = sms_http_client_builder(SMS_REQUEST_TIMEOUT)
            .user_agent(QINIU_SMS_USER_AGENT)
            .build()
            .expect("SMS HTTP client configuration is valid");
        Self {
            config,
            endpoint: endpoint.into(),
            client,
        }
    }

    fn failure(&self, message: String) -> SmsResponse {
        tracing::error!(
            "{}",
            Messages::get(
                "log.communal.sms.qiniu.send_failed",
                std::slice::from_ref(&message)
            )
        );
        SmsResponse::new(
            Some("failure".to_string()),
            Some(false),
            Some(SmsProvider::Qiniu),
        )
    }

    fn request_failure(&self, error: &reqwest::Error) -> SmsResponse {
        let message = sms_request_error_message(error);
        if error.is_timeout() {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.communal.sms.qiniu.send_failed",
                    std::slice::from_ref(&message)
                )
            );
            SmsResponse::new(Some(message), Some(false), Some(SmsProvider::Qiniu))
        } else {
            self.failure(message)
        }
    }

    fn signing_string(host: &str, date: &str, body: &str) -> String {
        format!(
            "POST /v1/message/single\nHost: {host}\nContent-Type: application/json\nX-Qiniu-Date: {date}\n\n{body}"
        )
    }
}

#[async_trait]
impl SmsProviderSend for QiNiuSmsProviderSend {
    async fn send(&self, request: SendSmsRequest) -> Option<SmsResponse> {
        let Some(access_key) = self
            .config
            .access_key
            .as_deref()
            .filter(|value| !value.is_empty())
        else {
            return Some(self.failure(Messages::get0(ACCESS_KEY_REQUIRED)));
        };
        let Some(secret_key) = self
            .config
            .secret_key
            .as_deref()
            .filter(|value| !value.is_empty())
        else {
            return Some(self.failure(Messages::get0(SECRET_KEY_REQUIRED)));
        };
        let body = QiNiuSendSmsBody {
            template_id: request.template.as_deref(),
            mobile: request.phone.as_deref(),
            parameters: &request.parameters,
        };
        let body = match serde_json::to_string(&body) {
            Ok(body) => body,
            Err(error) => return Some(self.failure(error.to_string())),
        };
        let url_text = format!("{}/v1/message/single", self.endpoint.trim_end_matches('/'));
        let url = match url::Url::parse(&url_text) {
            Ok(url) => url,
            Err(error) => return Some(self.failure(error.to_string())),
        };
        let host = match url.port() {
            Some(port) => format!("{}:{port}", url.host_str().unwrap_or_default()),
            None => url.host_str().unwrap_or_default().to_string(),
        };
        let date = Utc::now().format("%Y%m%dT%H%M%SZ").to_string();
        let signing = Self::signing_string(&host, &date, &body);
        let mut mac = Hmac::<Sha1>::new_from_slice(secret_key.as_bytes())
            .expect("HMAC accepts keys of any length");
        mac.update(signing.as_bytes());
        let digest =
            base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(mac.finalize().into_bytes());
        let authorization = format!("Qiniu {access_key}:{digest}");
        let response = match self
            .client
            .post(&url_text)
            .header("Content-Type", "application/json")
            .header("X-Qiniu-Date", &date)
            .header("Authorization", authorization)
            .body(body)
            .send()
            .await
        {
            Ok(response) => response,
            Err(error) => return Some(self.request_failure(&error)),
        };
        let status = response.status();
        let text = match response.text().await {
            Ok(text) => text,
            Err(error) => return Some(self.request_failure(&error)),
        };
        if !status.is_success() {
            // The Qiniu SDK throws QiniuException for any response with status >= 300;
            // the legacy provider catches it, logs it and returns a failed SmsResponse.
            return Some(self.failure(format!("code: {}, body: {text}", status.as_u16())));
        }
        let success = serde_json::from_str::<QiNiuSendSmsResponse>(&text)
            .ok()
            .and_then(|body| body.message_id)
            .is_some_and(|message_id| !message_id.trim().is_empty());
        if success {
            Some(SmsResponse::new(
                Some("success".to_string()),
                Some(true),
                Some(SmsProvider::Qiniu),
            ))
        } else {
            Some(SmsResponse::new(
                Some("failure".to_string()),
                Some(false),
                Some(SmsProvider::Qiniu),
            ))
        }
    }

    fn provider(&self) -> Option<SmsProvider> {
        Some(SmsProvider::Qiniu)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::message::sms::test_server::{spawn_http_server, spawn_stalled_http_server};
    use std::time::Duration;

    fn config() -> QiNiuSmsProviderConfig {
        QiNiuSmsProviderConfig {
            access_key: Some("test-ak".to_string()),
            secret_key: Some("test-skey".to_string()),
        }
    }

    fn request() -> SendSmsRequest {
        let mut parameters = SmsParameters::new();
        parameters.insert("verify_code", "123456");
        parameters.insert("expire_time", "5");
        SendSmsRequest {
            phone: Some("13800138000".to_string()),
            template: Some("tpl-123".to_string()),
            parameters,
        }
    }

    fn expected_digest(host: &str, date: &str, body: &str, secret_key: &str) -> String {
        let signing = format!(
            "POST /v1/message/single\nHost: {host}\nContent-Type: application/json\nX-Qiniu-Date: {date}\n\n{body}"
        );
        let mut mac = Hmac::<Sha1>::new_from_slice(secret_key.as_bytes()).unwrap();
        mac.update(signing.as_bytes());
        base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(mac.finalize().into_bytes())
    }

    #[tokio::test]
    async fn qiniu_provider_posts_a_signed_json_body_and_maps_success() {
        let server = spawn_http_server(200, r#"{"message_id":"message-1"}"#).await;
        let sender = QiNiuSmsProviderSend::with_endpoint(config(), &server.endpoint);
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(true));
        assert_eq!(response.message.as_deref(), Some("success"));
        assert_eq!(response.provider, Some(SmsProvider::Qiniu));

        let captured = server.requests.lock().unwrap().clone();
        assert_eq!(captured.len(), 1);
        let captured = &captured[0];
        assert_eq!(captured.method, "POST");
        assert_eq!(captured.path_only(), "/v1/message/single");
        assert_eq!(captured.header("Content-Type"), Some("application/json"));
        let date = captured
            .header("X-Qiniu-Date")
            .expect("X-Qiniu-Date header");
        assert_eq!(date.len(), "20261223T000000Z".len());
        assert!(date.ends_with('Z'));
        let host = captured.header("host").expect("host header");
        let body = captured.body_text();
        let authorization = captured
            .header("Authorization")
            .expect("Authorization header");
        assert_eq!(
            authorization,
            format!(
                "Qiniu test-ak:{}",
                expected_digest(host, date, &body, "test-skey")
            )
        );
        let json = captured.body_json();
        assert_eq!(json["template_id"], "tpl-123");
        assert_eq!(json["mobile"], "13800138000");
        assert_eq!(json["parameters"]["verify_code"], "123456");
        assert_eq!(json["parameters"]["expire_time"], "5");
    }

    #[tokio::test]
    async fn qiniu_provider_returns_failure_without_a_message_id() {
        let server = spawn_http_server(200, r#"{"message_id":""}"#).await;
        let sender = QiNiuSmsProviderSend::with_endpoint(config(), &server.endpoint);
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(false));
        assert_eq!(response.message.as_deref(), Some("failure"));
        assert_eq!(response.provider, Some(SmsProvider::Qiniu));
    }

    #[tokio::test]
    async fn qiniu_provider_without_credentials_fails_without_a_request() {
        let server = spawn_http_server(200, "{}").await;
        let sender = QiNiuSmsProviderSend::with_endpoint(
            QiNiuSmsProviderConfig::default(),
            &server.endpoint,
        );
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(false));
        assert_eq!(response.provider, Some(SmsProvider::Qiniu));
        assert!(server.requests.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn qiniu_provider_treats_non_success_status_as_failure_even_with_message_id() {
        let server = spawn_http_server(401, r#"{"message_id":"ignored"}"#).await;
        let sender = QiNiuSmsProviderSend::with_endpoint(config(), &server.endpoint);
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(false));
        assert_eq!(response.message.as_deref(), Some("failure"));
        assert_eq!(response.provider, Some(SmsProvider::Qiniu));
    }

    #[tokio::test]
    async fn qiniu_provider_sends_the_sdk_user_agent() {
        let server = spawn_http_server(200, r#"{"message_id":"message-1"}"#).await;
        let sender = QiNiuSmsProviderSend::with_endpoint(config(), &server.endpoint);
        sender.send(request()).await.expect("provider responds");
        let captured = server.requests.lock().unwrap().clone();
        assert_eq!(captured[0].header("User-Agent"), Some(QINIU_SMS_USER_AGENT));
    }

    #[tokio::test]
    async fn qiniu_provider_maps_a_timed_out_request_to_the_localized_timeout_message() {
        let endpoint = spawn_stalled_http_server().await;
        let sender = QiNiuSmsProviderSend {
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
        assert_eq!(response.provider, Some(SmsProvider::Qiniu));
    }
}
