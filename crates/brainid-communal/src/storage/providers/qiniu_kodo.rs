use async_trait::async_trait;
use base64::Engine as _;
use brainid_support::crypto;
use brainid_support::i18n::Messages;
use chrono::Utc;
use serde::Deserialize;
use uuid::Uuid;

use crate::storage::config::StorageConfig;
use crate::storage::exception::StorageProviderException;
use crate::storage::providers::transport::{http_client, percent_encode};
use crate::storage::storage_base::{EXPIRY_SECONDS, Storage, StorageBase};

pub const QINIU_UPLOAD_ENDPOINT: &str = "https://up.qiniup.com";

#[derive(Debug, Clone)]
pub struct QiNiuKodoStorage {
    base: StorageBase,
    endpoint: String,
    client: reqwest::Client,
}

#[derive(Debug, Deserialize)]
struct QiNiuUploadResponse {
    key: Option<String>,
}

impl QiNiuKodoStorage {
    pub fn new(config: StorageConfig) -> Result<Self, StorageProviderException> {
        config.validate()?;
        Ok(Self::with_endpoint(config, QINIU_UPLOAD_ENDPOINT))
    }

    fn with_endpoint(config: StorageConfig, endpoint: &str) -> Self {
        Self {
            base: StorageBase::new(config),
            endpoint: endpoint.trim_end_matches('/').to_string(),
            client: http_client(),
        }
    }

    pub fn base(&self) -> &StorageBase {
        &self.base
    }

    fn upload_failure(&self, error: impl std::fmt::Display) -> StorageProviderException {
        tracing::error!(
            "{}",
            Messages::get(
                "log.communal.storage.qiniu.upload_failed",
                std::slice::from_ref(&error.to_string())
            )
        );
        StorageProviderException::new(Messages::get0("error.communal.storage.qiniu.upload_failed"))
    }

    // Vendor protocol exception (audited as crypto-8): the Qiniu upload token specification
    // requires HMAC-SHA1 over the URL-safe base64 policy; the scheme is isolated here and routed
    // through the approved crypto facade.
    fn hmac_sha1(key: &[u8], data: &[u8]) -> Vec<u8> {
        // HMAC accepts keys of any length; an error is impossible and yields an invalid token.
        let Ok(digest) = crypto::hmac_sha1(key, data) else {
            return Vec::new();
        };
        digest
    }

    fn upload_token(access_key: &str, secret_key: &str, bucket: &str, deadline: i64) -> String {
        let policy = serde_json::json!({"scope": bucket, "deadline": deadline}).to_string();
        let encoded_policy = base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(policy);
        let signature = base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(Self::hmac_sha1(
            secret_key.as_bytes(),
            encoded_policy.as_bytes(),
        ));
        format!("{access_key}:{signature}:{encoded_policy}")
    }

    fn append_field(body: &mut Vec<u8>, boundary: &str, name: &str, value: &[u8]) {
        body.extend_from_slice(format!("--{boundary}\r\n").as_bytes());
        body.extend_from_slice(
            format!("Content-Disposition: form-data; name=\"{name}\"\r\n\r\n").as_bytes(),
        );
        body.extend_from_slice(value);
        body.extend_from_slice(b"\r\n");
    }

    fn escaped_filename(file_name: &str) -> String {
        file_name
            .replace('\\', "\\\\")
            .replace('"', "\\\"")
            .replace(['\r', '\n'], "")
    }

    fn append_file(body: &mut Vec<u8>, boundary: &str, file_name: &str, data: &[u8]) {
        body.extend_from_slice(format!("--{boundary}\r\n").as_bytes());
        body.extend_from_slice(
            format!(
                "Content-Disposition: form-data; name=\"file\"; filename=\"{}\"\r\nContent-Type: application/octet-stream\r\n\r\n",
                Self::escaped_filename(file_name)
            )
            .as_bytes(),
        );
        body.extend_from_slice(data);
        body.extend_from_slice(b"\r\n");
    }
}

#[async_trait]
impl Storage for QiNiuKodoStorage {
    async fn upload(
        &self,
        file_name: &str,
        data: &[u8],
    ) -> Result<String, StorageProviderException> {
        let detail = self
            .base
            .config()
            .config
            .as_ref()
            .expect("validated storage configuration has detail");
        let access_key = detail
            .access_key
            .as_deref()
            .expect("validated storage configuration has an access key");
        let secret_key = detail
            .secret_key
            .as_deref()
            .expect("validated storage configuration has a secret key");
        let bucket = detail
            .bucket
            .as_deref()
            .expect("validated storage configuration has a bucket");
        let location = detail.location.as_deref().unwrap_or("BrainID");
        let key = format!("{location}/{}", self.base.get_file_name(file_name));
        let deadline = Utc::now().timestamp() + EXPIRY_SECONDS as i64;
        let token = Self::upload_token(access_key, secret_key, bucket, deadline);
        let boundary = format!("----brainid{}", Uuid::new_v4().simple());
        let mut body = Vec::new();
        Self::append_field(&mut body, &boundary, "token", token.as_bytes());
        Self::append_field(&mut body, &boundary, "key", key.as_bytes());
        Self::append_file(&mut body, &boundary, file_name, data);
        body.extend_from_slice(format!("--{boundary}--\r\n").as_bytes());
        let response = match self
            .client
            .post(&self.endpoint)
            .header(
                "Content-Type",
                format!("multipart/form-data; boundary={boundary}"),
            )
            .body(body)
            .send()
            .await
        {
            Ok(response) => response,
            Err(error) => return Err(self.upload_failure(error)),
        };
        let status = response.status();
        let text = match response.text().await {
            Ok(text) => text,
            Err(error) => return Err(self.upload_failure(error)),
        };
        if !status.is_success() {
            return Err(self.upload_failure(format!("HTTP {status}")));
        }
        let uploaded: QiNiuUploadResponse = match serde_json::from_str(&text) {
            Ok(uploaded) => uploaded,
            Err(error) => return Err(self.upload_failure(error)),
        };
        let Some(uploaded_key) = uploaded.key.filter(|value| !value.trim().is_empty()) else {
            return Err(self.upload_failure("upload response has no key"));
        };
        let domain = detail
            .domain
            .as_deref()
            .expect("validated storage configuration has a domain");
        Ok(format!("{domain}/{}", percent_encode(&uploaded_key)))
    }

    async fn download(&self, path: &str) -> Result<String, StorageProviderException> {
        let detail = self
            .base
            .config()
            .config
            .as_ref()
            .expect("validated storage configuration has detail");
        let access_key = detail
            .access_key
            .as_deref()
            .expect("validated storage configuration has an access key");
        let secret_key = detail
            .secret_key
            .as_deref()
            .expect("validated storage configuration has a secret key");
        let domain = detail
            .domain
            .as_deref()
            .expect("validated storage configuration has a domain");
        let expires = Utc::now().timestamp() + EXPIRY_SECONDS as i64;
        let base_url = format!("{domain}/{}?e={expires}", percent_encode(path));
        let signature = base64::engine::general_purpose::URL_SAFE_NO_PAD
            .encode(Self::hmac_sha1(secret_key.as_bytes(), base_url.as_bytes()));
        Ok(format!("{base_url}&token={access_key}:{signature}"))
    }
}

#[cfg(test)]
mod tests {
    use hmac::{Hmac, Mac};
    use sha1::Sha1;

    use super::*;
    use crate::message::sms::test_server::spawn_http_server;
    use crate::storage::config::test_support::valid_config;
    use crate::storage::enums::StorageProvider;

    fn config() -> StorageConfig {
        let mut config = valid_config(StorageProvider::QiniuKodo);
        config.config.as_mut().unwrap().domain = Some("https://cdn.example.com".to_string());
        config
    }

    fn hmac_sha1(key: &[u8], data: &[u8]) -> Vec<u8> {
        let mut mac = Hmac::<Sha1>::new_from_slice(key).unwrap();
        mac.update(data);
        mac.finalize().into_bytes().to_vec()
    }

    fn multipart_field<'a>(body: &'a str, name: &str) -> Option<&'a str> {
        let marker = format!("name=\"{name}\"\r\n\r\n");
        let start = body.find(&marker)? + marker.len();
        let rest = &body[start..];
        let end = rest.find("\r\n--")?;
        Some(&rest[..end])
    }

    #[tokio::test]
    async fn upload_posts_a_signed_multipart_form_and_returns_the_response_key_url() {
        let server = spawn_http_server(200, r#"{"key":"BrainID/server-key.png","hash":"h"}"#).await;
        let storage = QiNiuKodoStorage::with_endpoint(config(), &server.endpoint);
        let url = storage.upload("logo.png", b"payload").await.unwrap();
        assert_eq!(url, "https://cdn.example.com/BrainID%2Fserver-key.png");

        let captured = server.requests.lock().unwrap().clone();
        assert_eq!(captured.len(), 1);
        let request = &captured[0];
        assert_eq!(request.method, "POST");
        let content_type = request.header("content-type").unwrap();
        assert!(content_type.starts_with("multipart/form-data; boundary="));
        let boundary = content_type.split_once("boundary=").unwrap().1.to_string();
        let body = String::from_utf8_lossy(&request.body);
        let key = multipart_field(&body, "key").unwrap();
        assert!(key.starts_with("BrainID/") && key.ends_with("-logo.png"));
        assert!(
            body.contains("Content-Disposition: form-data; name=\"file\"; filename=\"logo.png\"")
        );
        assert!(body.contains("payload"));
        assert!(body.ends_with(&format!("--{boundary}--\r\n")));
        let token = multipart_field(&body, "token").unwrap();
        let mut parts = token.split(':');
        assert_eq!(parts.next(), Some("access-key"));
        let signature = parts.next().unwrap();
        let encoded_policy = parts.next().unwrap();
        assert!(parts.next().is_none());
        let policy: serde_json::Value = serde_json::from_slice(
            &base64::engine::general_purpose::URL_SAFE_NO_PAD
                .decode(encoded_policy)
                .unwrap(),
        )
        .unwrap();
        assert_eq!(policy["scope"], "brainid");
        assert!(policy["deadline"].as_i64().unwrap() > Utc::now().timestamp());
        let expected = base64::engine::general_purpose::URL_SAFE_NO_PAD
            .encode(hmac_sha1(b"secret-key", encoded_policy.as_bytes()));
        assert_eq!(signature, expected);
    }

    #[tokio::test]
    async fn upload_maps_a_server_failure_to_the_qiniu_failure_message() {
        let server = spawn_http_server(500, "failed").await;
        let storage = QiNiuKodoStorage::with_endpoint(config(), &server.endpoint);
        let error = storage.upload("logo.png", b"payload").await.unwrap_err();
        assert_eq!(error.http_status(), 500);
        assert_eq!(
            error.description(),
            Messages::get0("error.communal.storage.qiniu.upload_failed")
        );
    }

    #[tokio::test]
    async fn download_returns_a_private_signed_url_on_the_domain() {
        let storage = QiNiuKodoStorage::with_endpoint(config(), QINIU_UPLOAD_ENDPOINT);
        let url = storage.download("BrainID/logo 1.png").await.unwrap();
        let (base, token) = url.split_once("&token=").unwrap();
        assert!(base.starts_with("https://cdn.example.com/BrainID%2Flogo%201.png?e="));
        let expires = base.split_once("?e=").unwrap().1.parse::<i64>().unwrap();
        assert!(expires > Utc::now().timestamp());
        let expected = base64::engine::general_purpose::URL_SAFE_NO_PAD
            .encode(hmac_sha1(b"secret-key", base.as_bytes()));
        assert_eq!(token, format!("access-key:{expected}"));
    }
}
