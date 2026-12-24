use async_trait::async_trait;
use brainid_support::i18n::Messages;
use chrono::Utc;
use hmac::{Hmac, Mac};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};

use crate::message::enums::SmsProvider;
use crate::message::sms::{
    SMS_REQUEST_TIMEOUT, SendSmsRequest, SmsProviderSend, SmsResponse, sms_http_client,
    sms_request_error_message,
};
use crate::validation::{ValidationViolation, finish, require_not_empty};

pub const TENCENT_SMS_ENDPOINT: &str = "https://sms.tencentcloudapi.com";
const SECRET_ID_REQUIRED: &str = "validation.communal.tencent_sms.secret_id.required";
const SECRET_KEY_REQUIRED: &str = "validation.communal.tencent_sms.secret_key.required";
const APP_ID_REQUIRED: &str = "validation.communal.tencent_sms.app_id.required";
const SIGN_REQUIRED: &str = "validation.communal.tencent_sms.sign.required";
const REGION_REQUIRED: &str = "validation.communal.tencent_sms.region.required";
const REQUEST_CLIENT: &str = "brainid-rust";
const API_VERSION: &str = "2021-01-11";
const SERVICE: &str = "sms";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct TencentSmsProviderConfig {
    pub secret_id: Option<String>,
    pub secret_key: Option<String>,
    pub sdk_app_id: Option<String>,
    pub sign_name: Option<String>,
    pub region: Option<String>,
}

impl TencentSmsProviderConfig {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "secretId",
            SECRET_ID_REQUIRED,
            self.secret_id.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "secretKey",
            SECRET_KEY_REQUIRED,
            self.secret_key.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "sdkAppId",
            APP_ID_REQUIRED,
            self.sdk_app_id.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "signName",
            SIGN_REQUIRED,
            self.sign_name.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "region",
            REGION_REQUIRED,
            self.region.as_deref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Serialize)]
struct TencentSendSmsBody<'a> {
    #[serde(rename = "PhoneNumberSet")]
    phone_number_set: Vec<String>,
    #[serde(rename = "SmsSdkAppId")]
    sms_sdk_app_id: &'a str,
    #[serde(rename = "TemplateId")]
    template_id: Option<&'a str>,
    #[serde(rename = "SignName")]
    sign_name: &'a str,
    #[serde(rename = "TemplateParamSet")]
    template_param_set: Vec<&'a str>,
    #[serde(rename = "ExtendCode")]
    extend_code: &'static str,
    #[serde(rename = "SessionContext")]
    session_context: &'static str,
    #[serde(rename = "SenderId")]
    sender_id: &'static str,
}

#[derive(Debug, Deserialize)]
struct TencentResponseEnvelope {
    #[serde(rename = "Response")]
    response: TencentResponse,
}

#[derive(Debug, Deserialize)]
struct TencentResponse {
    #[serde(rename = "SendStatusSet")]
    send_status_set: Option<Vec<TencentSendStatus>>,
    #[serde(rename = "Error")]
    error: Option<TencentApiError>,
}

#[derive(Debug, Deserialize)]
struct TencentSendStatus {
    #[serde(rename = "Code")]
    code: Option<String>,
    #[serde(rename = "Message")]
    message: Option<String>,
}

#[derive(Debug, Deserialize)]
struct TencentApiError {
    #[serde(rename = "Code")]
    code: Option<String>,
    #[serde(rename = "Message")]
    message: Option<String>,
}

pub struct TencentSmsProviderSend {
    config: TencentSmsProviderConfig,
    endpoint: String,
    client: reqwest::Client,
}

impl TencentSmsProviderSend {
    pub fn new(config: TencentSmsProviderConfig) -> Self {
        Self::with_endpoint(config, TENCENT_SMS_ENDPOINT)
    }

    pub fn with_endpoint(config: TencentSmsProviderConfig, endpoint: impl Into<String>) -> Self {
        Self {
            config,
            endpoint: endpoint.into(),
            client: sms_http_client(SMS_REQUEST_TIMEOUT),
        }
    }

    fn failure(&self, message: String) -> SmsResponse {
        SmsResponse::new(Some(message), Some(false), Some(SmsProvider::Tencent))
    }

    fn log_failure(code: &str, message: &str) {
        tracing::error!(
            "{}",
            Messages::get(
                "log.communal.sms.tencent.send_failed",
                &[code.to_string(), message.to_string()]
            )
        );
    }

    fn hmac_sha256(key: &[u8], data: &[u8]) -> Vec<u8> {
        let mut mac = Hmac::<Sha256>::new_from_slice(key).expect("HMAC accepts keys of any length");
        mac.update(data);
        mac.finalize().into_bytes().to_vec()
    }

    fn authorization(
        secret_id: &str,
        secret_key: &str,
        host: &str,
        timestamp: i64,
        date: &str,
        body: &[u8],
    ) -> String {
        let content_type = "application/json; charset=utf-8";
        let hashed_payload = format!("{:x}", Sha256::digest(body));
        let canonical_headers = format!("content-type:{content_type}\nhost:{host}\n");
        let signed_headers = "content-type;host";
        let canonical_request =
            format!("POST\n/\n\n{canonical_headers}\n{signed_headers}\n{hashed_payload}");
        let credential_scope = format!("{date}/{SERVICE}/tc3_request");
        let string_to_sign = format!(
            "TC3-HMAC-SHA256\n{timestamp}\n{credential_scope}\n{:x}",
            Sha256::digest(canonical_request.as_bytes())
        );
        let secret_date = Self::hmac_sha256(format!("TC3{secret_key}").as_bytes(), date.as_bytes());
        let secret_service = Self::hmac_sha256(&secret_date, SERVICE.as_bytes());
        let secret_signing = Self::hmac_sha256(&secret_service, b"tc3_request");
        let signature_bytes = Self::hmac_sha256(&secret_signing, string_to_sign.as_bytes());
        let signature = signature_bytes
            .iter()
            .map(|byte| format!("{byte:02x}"))
            .collect::<String>();
        format!(
            "TC3-HMAC-SHA256 Credential={secret_id}/{credential_scope}, SignedHeaders={signed_headers}, Signature={signature}"
        )
    }
}

#[async_trait]
impl SmsProviderSend for TencentSmsProviderSend {
    async fn send(&self, request: SendSmsRequest) -> Option<SmsResponse> {
        let Some(secret_id) = self
            .config
            .secret_id
            .as_deref()
            .filter(|value| !value.is_empty())
        else {
            let message = Messages::get0(SECRET_ID_REQUIRED);
            Self::log_failure("", &message);
            return Some(self.failure(message));
        };
        let Some(secret_key) = self
            .config
            .secret_key
            .as_deref()
            .filter(|value| !value.is_empty())
        else {
            let message = Messages::get0(SECRET_KEY_REQUIRED);
            Self::log_failure("", &message);
            return Some(self.failure(message));
        };
        let Some(sdk_app_id) = self
            .config
            .sdk_app_id
            .as_deref()
            .filter(|value| !value.is_empty())
        else {
            let message = Messages::get0(APP_ID_REQUIRED);
            Self::log_failure("", &message);
            return Some(self.failure(message));
        };
        let Some(sign_name) = self
            .config
            .sign_name
            .as_deref()
            .filter(|value| !value.is_empty())
        else {
            let message = Messages::get0(SIGN_REQUIRED);
            Self::log_failure("", &message);
            return Some(self.failure(message));
        };
        let Some(region) = self
            .config
            .region
            .as_deref()
            .filter(|value| !value.is_empty())
        else {
            let message = Messages::get0(REGION_REQUIRED);
            Self::log_failure("", &message);
            return Some(self.failure(message));
        };
        let Some(phone) = request.phone.as_deref() else {
            let message = Messages::get0("error.communal.sms.send_failed");
            Self::log_failure("", &message);
            return Some(self.failure(message));
        };
        let phone_number = if phone.starts_with('+') {
            phone.to_string()
        } else {
            format!("+86{phone}")
        };
        let body = TencentSendSmsBody {
            phone_number_set: vec![phone_number],
            sms_sdk_app_id: sdk_app_id,
            template_id: request.template.as_deref(),
            sign_name,
            template_param_set: request.parameters.values().map(String::as_str).collect(),
            extend_code: "",
            session_context: "",
            sender_id: "",
        };
        let body_bytes = match serde_json::to_vec(&body) {
            Ok(bytes) => bytes,
            Err(error) => {
                Self::log_failure("", &error.to_string());
                return Some(self.failure(error.to_string()));
            }
        };
        let url_text = format!("{}/", self.endpoint.trim_end_matches('/'));
        let url = match url::Url::parse(&url_text) {
            Ok(url) => url,
            Err(error) => {
                Self::log_failure("", &error.to_string());
                return Some(self.failure(error.to_string()));
            }
        };
        let host = match url.port() {
            Some(port) => format!("{}:{port}", url.host_str().unwrap_or_default()),
            None => url.host_str().unwrap_or_default().to_string(),
        };
        let now = Utc::now();
        let timestamp = now.timestamp();
        let date = now.format("%Y-%m-%d").to_string();
        let authorization =
            Self::authorization(secret_id, secret_key, &host, timestamp, &date, &body_bytes);
        let response = match self
            .client
            .post(&url_text)
            .header("Content-Type", "application/json; charset=utf-8")
            .header("X-TC-Action", "SendSms")
            .header("X-TC-Timestamp", timestamp.to_string())
            .header("X-TC-Version", API_VERSION)
            .header("X-TC-Region", region)
            .header("X-TC-RequestClient", REQUEST_CLIENT)
            .header("Authorization", authorization)
            .body(body_bytes)
            .send()
            .await
        {
            Ok(response) => response,
            Err(error) => {
                let message = sms_request_error_message(&error);
                Self::log_failure("", &message);
                return Some(self.failure(message));
            }
        };
        let status = response.status();
        let text = match response.text().await {
            Ok(text) => text,
            Err(error) => {
                let message = sms_request_error_message(&error);
                Self::log_failure("", &message);
                return Some(self.failure(message));
            }
        };
        if !status.is_success() {
            let message = format!("response code is {}, not 200", status.as_u16());
            Self::log_failure("ServerSideError", &message);
            return Some(self.failure(message));
        }
        let envelope: TencentResponseEnvelope = match serde_json::from_str(&text) {
            Ok(envelope) => envelope,
            Err(error) => {
                Self::log_failure("", &error.to_string());
                return Some(self.failure(error.to_string()));
            }
        };
        if let Some(error) = envelope.response.error {
            let code = error.code.unwrap_or_default();
            let message = error.message.unwrap_or_default();
            Self::log_failure(&code, &message);
            return Some(self.failure(message));
        }
        let Some(status) = envelope
            .response
            .send_status_set
            .and_then(|statuses| statuses.into_iter().next())
        else {
            // legacy does `res.getSendStatusSet()[0]` without a null/empty check, so a
            // response without send statuses throws ArrayIndexOutOfBoundsException /
            // NullPointerException, which is not caught by `catch (TencentCloudSDKException)`
            // and aborts delivery (no SmsResponse, no send record).
            Self::log_failure("", &Messages::get0("error.communal.sms.send_failed"));
            return None;
        };
        let success = status.code.as_deref() == Some("Ok");
        Some(SmsResponse::new(
            status.message,
            Some(success),
            Some(SmsProvider::Tencent),
        ))
    }

    fn provider(&self) -> Option<SmsProvider> {
        Some(SmsProvider::Tencent)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::message::sms::SmsParameters;
    use crate::message::sms::test_server::{spawn_http_server, spawn_stalled_http_server};
    use std::time::Duration;

    fn config() -> TencentSmsProviderConfig {
        TencentSmsProviderConfig {
            secret_id: Some("test-sid".to_string()),
            secret_key: Some("test-skey".to_string()),
            sdk_app_id: Some("1400006666".to_string()),
            sign_name: Some("BrainID".to_string()),
            region: Some("ap-guangzhou".to_string()),
        }
    }

    fn request() -> SendSmsRequest {
        let mut parameters = SmsParameters::new();
        parameters.insert("verify_code", "123456");
        parameters.insert("expire_time", "5");
        SendSmsRequest {
            phone: Some("13800138000".to_string()),
            template: Some("123456".to_string()),
            parameters,
        }
    }

    fn expected_authorization(
        secret_id: &str,
        secret_key: &str,
        host: &str,
        timestamp: i64,
        date: &str,
        body: &[u8],
    ) -> String {
        let content_type = "application/json; charset=utf-8";
        let canonical_headers = format!("content-type:{content_type}\nhost:{host}\n");
        let canonical_request = format!(
            "POST\n/\n\n{canonical_headers}\ncontent-type;host\n{:x}",
            Sha256::digest(body)
        );
        let scope = format!("{date}/sms/tc3_request");
        let string_to_sign = format!(
            "TC3-HMAC-SHA256\n{timestamp}\n{scope}\n{:x}",
            Sha256::digest(canonical_request.as_bytes())
        );
        let mut mac =
            Hmac::<Sha256>::new_from_slice(format!("TC3{secret_key}").as_bytes()).unwrap();
        mac.update(date.as_bytes());
        let secret_date = mac.finalize().into_bytes();
        let mut mac = Hmac::<Sha256>::new_from_slice(&secret_date).unwrap();
        mac.update(b"sms");
        let secret_service = mac.finalize().into_bytes();
        let mut mac = Hmac::<Sha256>::new_from_slice(&secret_service).unwrap();
        mac.update(b"tc3_request");
        let secret_signing = mac.finalize().into_bytes();
        let mut mac = Hmac::<Sha256>::new_from_slice(&secret_signing).unwrap();
        mac.update(string_to_sign.as_bytes());
        let signature = mac
            .finalize()
            .into_bytes()
            .iter()
            .map(|byte| format!("{byte:02x}"))
            .collect::<String>();
        format!(
            "TC3-HMAC-SHA256 Credential={secret_id}/{scope}, SignedHeaders=content-type;host, Signature={signature}"
        )
    }

    #[tokio::test]
    async fn tencent_provider_posts_a_tc3_signed_json_request_and_maps_success() {
        let server = spawn_http_server(
            200,
            r#"{"Response":{"SendStatusSet":[{"SerialNo":"serial-1","PhoneNumber":"+8613800138000","Fee":1,"SessionContext":"","Code":"Ok","Message":"send success","IsoCode":"CN"}],"RequestId":"req-1"}}"#,
        )
        .await;
        let sender = TencentSmsProviderSend::with_endpoint(config(), &server.endpoint);
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(true));
        assert_eq!(response.message.as_deref(), Some("send success"));
        assert_eq!(response.provider, Some(SmsProvider::Tencent));

        let captured = server.requests.lock().unwrap().clone();
        assert_eq!(captured.len(), 1);
        let captured = &captured[0];
        assert_eq!(captured.method, "POST");
        assert_eq!(captured.path_only(), "/");
        assert_eq!(
            captured.header("content-type"),
            Some("application/json; charset=utf-8")
        );
        assert_eq!(captured.header("X-TC-Action"), Some("SendSms"));
        assert_eq!(captured.header("X-TC-Version"), Some("2021-01-11"));
        assert_eq!(captured.header("X-TC-Region"), Some("ap-guangzhou"));
        let timestamp: i64 = captured
            .header("X-TC-Timestamp")
            .expect("timestamp header")
            .parse()
            .unwrap();
        let host = captured.header("host").expect("host header");
        let authorization = captured
            .header("Authorization")
            .expect("authorization header");
        let date = chrono::DateTime::from_timestamp(timestamp, 0)
            .unwrap()
            .format("%Y-%m-%d")
            .to_string();
        assert_eq!(
            authorization,
            expected_authorization(
                "test-sid",
                "test-skey",
                host,
                timestamp,
                &date,
                &captured.body
            )
        );
        assert!(authorization.starts_with("TC3-HMAC-SHA256 Credential=test-sid/"));
        assert!(authorization.contains("/sms/tc3_request"));
        assert!(authorization.contains("SignedHeaders=content-type;host"));

        let body = captured.body_json();
        assert_eq!(
            body["PhoneNumberSet"],
            serde_json::json!(["+8613800138000"])
        );
        assert_eq!(body["SmsSdkAppId"], "1400006666");
        assert_eq!(body["SignName"], "BrainID");
        assert_eq!(body["TemplateId"], "123456");
        assert_eq!(body["TemplateParamSet"], serde_json::json!(["123456", "5"]));
        assert_eq!(body["ExtendCode"], "");
        assert_eq!(body["SessionContext"], "");
        assert_eq!(body["SenderId"], "");
    }

    #[tokio::test]
    async fn tencent_provider_maps_an_api_error_response_to_failure() {
        let server = spawn_http_server(
            200,
            r#"{"Response":{"Error":{"Code":"AuthFailure.SignatureFailure","Message":"signature error"},"RequestId":"req-2"}}"#,
        )
        .await;
        let sender = TencentSmsProviderSend::with_endpoint(config(), &server.endpoint);
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(false));
        assert_eq!(response.message.as_deref(), Some("signature error"));
        assert_eq!(response.provider, Some(SmsProvider::Tencent));
    }

    #[tokio::test]
    async fn tencent_provider_maps_a_non_200_response_to_the_sdk_message() {
        let server = spawn_http_server(500, "{}").await;
        let sender = TencentSmsProviderSend::with_endpoint(config(), &server.endpoint);
        let response = sender.send(request()).await.expect("provider responds");
        assert_eq!(response.success, Some(false));
        assert_eq!(
            response.message.as_deref(),
            Some("response code is 500, not 200")
        );
    }

    #[tokio::test]
    async fn tencent_provider_keeps_an_e164_phone_number() {
        let server = spawn_http_server(
            200,
            r#"{"Response":{"SendStatusSet":[{"Code":"Ok","Message":"ok"}]}}"#,
        )
        .await;
        let sender = TencentSmsProviderSend::with_endpoint(config(), &server.endpoint);
        let mut request = request();
        request.phone = Some("+447700900123".to_string());
        sender.send(request).await.expect("provider responds");
        let captured = server.requests.lock().unwrap().clone();
        assert_eq!(
            captured[0].body_json()["PhoneNumberSet"],
            serde_json::json!(["+447700900123"])
        );
    }

    #[tokio::test]
    async fn tencent_provider_without_send_status_set_returns_no_response() {
        for body in [
            r#"{"Response":{"RequestId":"req-3"}}"#,
            r#"{"Response":{"SendStatusSet":[],"RequestId":"req-4"}}"#,
        ] {
            let server = spawn_http_server(200, body).await;
            let sender = TencentSmsProviderSend::with_endpoint(config(), &server.endpoint);
            let response = sender.send(request()).await;
            assert!(
                response.is_none(),
                "legacy throws AIOOBE/NPE out of the provider instead of returning a failure response"
            );
        }
    }

    #[tokio::test]
    async fn tencent_provider_maps_a_timed_out_request_to_the_localized_timeout_message() {
        let endpoint = spawn_stalled_http_server().await;
        let sender = TencentSmsProviderSend {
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
        assert_eq!(response.provider, Some(SmsProvider::Tencent));
    }
}
