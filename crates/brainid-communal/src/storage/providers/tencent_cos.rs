use async_trait::async_trait;
use brainid_support::crypto;
use brainid_support::i18n::Messages;
use chrono::{DateTime, Utc};
use url::Url;

use crate::storage::config::StorageConfig;
use crate::storage::exception::StorageProviderException;
use crate::storage::providers::transport::{encode_path, host_header, http_client, percent_encode};
use crate::storage::storage_base::{EXPIRY_SECONDS, Storage, StorageBase};

#[derive(Debug, Clone)]
pub struct TencentCosStorage {
    base: StorageBase,
    endpoint: String,
    client: reqwest::Client,
}

impl TencentCosStorage {
    pub fn new(config: StorageConfig) -> Result<Self, StorageProviderException> {
        config.validate()?;
        let detail = config
            .config
            .as_ref()
            .expect("validated storage configuration has detail");
        let bucket = detail
            .bucket
            .as_deref()
            .expect("validated storage configuration has a bucket");
        let region = detail
            .region
            .as_deref()
            .expect("validated storage configuration has a region");
        let endpoint = format!("https://{bucket}.cos.{region}.myqcloud.com");
        Ok(Self::with_endpoint(config, endpoint))
    }

    fn with_endpoint(config: StorageConfig, endpoint: String) -> Self {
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
                "log.communal.storage.tencent.upload_error",
                std::slice::from_ref(&error.to_string())
            )
        );
        StorageProviderException::new(Messages::get0(
            "error.communal.storage.tencent.upload_failed",
        ))
    }

    fn download_failure(&self, error: impl std::fmt::Display) -> StorageProviderException {
        tracing::error!(
            "{}",
            Messages::get(
                "log.communal.storage.tencent.download_error",
                std::slice::from_ref(&error.to_string())
            )
        );
        StorageProviderException::new(Messages::get0(
            "error.communal.storage.tencent.download_failed",
        ))
    }

    fn hmac_sha1_hex(key: &[u8], data: &[u8]) -> String {
        match crypto::hmac_sha1(key, data) {
            Ok(digest) => crypto::encode_hex(&digest),
            Err(_) => String::new(),
        }
    }

    fn sha1_hex(data: &[u8]) -> String {
        crypto::sha1_hex(data)
    }

    fn key_time(now: DateTime<Utc>) -> String {
        format!(
            "{};{}",
            now.timestamp() - 60,
            now.timestamp() + EXPIRY_SECONDS as i64
        )
    }

    // Vendor protocol exception (audited as crypto-8): Tencent COS prescribes the
    // `q-sign-algorithm=sha1` HMAC-SHA1 signing scheme; it is isolated here and routed through the
    // approved crypto facade, and must not be replaced with another algorithm without a COS
    // protocol revision.
    fn signature(secret_key: &str, key_time: &str, http_string: &str) -> String {
        let sign_key = Self::hmac_sha1_hex(secret_key.as_bytes(), key_time.as_bytes());
        let string_to_sign = format!(
            "sha1\n{key_time}\n{}\n",
            Self::sha1_hex(http_string.as_bytes())
        );
        Self::hmac_sha1_hex(sign_key.as_bytes(), string_to_sign.as_bytes())
    }

    fn upload_authorization(
        detail: &crate::storage::config::StorageConfigDetail,
        host: &str,
        path: &str,
        now: DateTime<Utc>,
    ) -> String {
        let secret_id = detail
            .secret_id
            .as_deref()
            .expect("validated storage configuration has a secret id");
        let secret_key = detail
            .secret_key
            .as_deref()
            .expect("validated storage configuration has a secret key");
        let key_time = Self::key_time(now);
        let http_string = format!("put\n{path}\n\nhost={}\n", percent_encode(host));
        let signature = Self::signature(secret_key, &key_time, &http_string);
        format!(
            "q-sign-algorithm=sha1&q-ak={secret_id}&q-sign-time={key_time}&q-key-time={key_time}&q-header-list=host&q-url-param-list=&q-signature={signature}"
        )
    }

    fn presigned_download_url(
        &self,
        detail: &crate::storage::config::StorageConfigDetail,
        path: &str,
        now: DateTime<Utc>,
    ) -> Result<String, String> {
        let secret_id = detail
            .secret_id
            .as_deref()
            .expect("validated storage configuration has a secret id");
        let secret_key = detail
            .secret_key
            .as_deref()
            .expect("validated storage configuration has a secret key");
        let url_text = format!("{}/{}", self.endpoint, encode_path(path));
        let url = Url::parse(&url_text).map_err(|error| error.to_string())?;
        let key_time = Self::key_time(now);
        let http_string = format!("get\n{}\n\n\n", url.path());
        let signature = Self::signature(secret_key, &key_time, &http_string);
        Ok(format!(
            "{url}?q-sign-algorithm=sha1&q-ak={secret_id}&q-sign-time={key_time}&q-key-time={key_time}&q-header-list=&q-url-param-list=&q-signature={signature}"
        ))
    }
}

#[async_trait]
impl Storage for TencentCosStorage {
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
        let location = detail.location.as_deref().unwrap_or("BrainID");
        let key = format!("{location}/{}", self.base.get_file_name(file_name));
        let url_text = format!("{}/{}", self.endpoint, encode_path(&key));
        let url = match Url::parse(&url_text) {
            Ok(url) => url,
            Err(error) => return Err(self.upload_failure(error)),
        };
        let host = host_header(&url);
        let authorization = Self::upload_authorization(detail, &host, url.path(), Utc::now());
        let response = match self
            .client
            .put(url)
            .header("Authorization", authorization)
            .body(data.to_vec())
            .send()
            .await
        {
            Ok(response) => response,
            Err(error) => return Err(self.upload_failure(error)),
        };
        if !response.status().is_success() {
            return Err(self.upload_failure(format!("HTTP {}", response.status())));
        }
        let domain = detail
            .domain
            .as_deref()
            .expect("validated storage configuration has a domain");
        Ok(format!("{domain}/{}", percent_encode(&key)))
    }

    async fn download(&self, path: &str) -> Result<String, StorageProviderException> {
        let detail = self
            .base
            .config()
            .config
            .as_ref()
            .expect("validated storage configuration has detail");
        self.presigned_download_url(detail, path, Utc::now())
            .map_err(|error| self.download_failure(error))
    }
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeMap;

    use hmac::{Hmac, Mac};
    use sha1::{Digest as _, Sha1};

    use super::*;
    use crate::message::sms::test_server::spawn_http_server;
    use crate::storage::config::test_support::valid_config;
    use crate::storage::enums::StorageProvider;

    fn config() -> StorageConfig {
        let mut config = valid_config(StorageProvider::TencentCos);
        config.config.as_mut().unwrap().domain = Some("https://cdn.example.com".to_string());
        config
    }

    fn hmac_sha1_hex(key: &[u8], data: &[u8]) -> String {
        let mut mac = Hmac::<Sha1>::new_from_slice(key).unwrap();
        mac.update(data);
        mac.finalize()
            .into_bytes()
            .iter()
            .map(|byte| format!("{byte:02x}"))
            .collect()
    }

    fn sha1_hex(data: &[u8]) -> String {
        Sha1::digest(data)
            .iter()
            .map(|byte| format!("{byte:02x}"))
            .collect()
    }

    fn expected_signature(secret_key: &str, key_time: &str, http_string: &str) -> String {
        let sign_key = hmac_sha1_hex(secret_key.as_bytes(), key_time.as_bytes());
        let string_to_sign = format!("sha1\n{key_time}\n{}\n", sha1_hex(http_string.as_bytes()));
        hmac_sha1_hex(sign_key.as_bytes(), string_to_sign.as_bytes())
    }

    #[test]
    fn default_endpoint_uses_the_bucket_virtual_host_and_region() {
        let storage = TencentCosStorage::new(config()).unwrap();
        assert_eq!(
            storage.endpoint,
            "https://brainid.cos.us-east-1.myqcloud.com"
        );
    }

    #[tokio::test]
    async fn upload_puts_the_file_with_a_cos_signature_and_returns_the_public_domain_url() {
        let server = spawn_http_server(200, "").await;
        let storage = TencentCosStorage::with_endpoint(config(), server.endpoint.clone());
        let url = storage.upload("logo.png", b"payload").await.unwrap();
        assert!(url.starts_with("https://cdn.example.com/BrainID%2F"));
        assert!(url.ends_with("-logo.png"));

        let captured = server.requests.lock().unwrap().clone();
        assert_eq!(captured.len(), 1);
        let request = &captured[0];
        assert_eq!(request.method, "PUT");
        assert!(request.path_only().starts_with("/BrainID/"));
        assert_eq!(request.body, b"payload");
        let authorization = request.header("authorization").unwrap();
        let params: BTreeMap<String, String> = authorization
            .split('&')
            .filter_map(|pair| pair.split_once('='))
            .map(|(key, value)| (key.to_string(), value.to_string()))
            .collect();
        assert_eq!(params["q-ak"], "secret-id");
        assert_eq!(params["q-header-list"], "host");
        let host = request.header("host").unwrap();
        let http_string = format!(
            "put\n{}\n\nhost={}\n",
            request.path_only(),
            percent_encode(host)
        );
        let expected = expected_signature("secret-key", &params["q-key-time"], &http_string);
        assert_eq!(params["q-signature"], expected);
    }

    #[tokio::test]
    async fn upload_maps_a_server_failure_to_the_tencent_failure_message() {
        let server = spawn_http_server(500, "failed").await;
        let storage = TencentCosStorage::with_endpoint(config(), server.endpoint.clone());
        let error = storage.upload("logo.png", b"payload").await.unwrap_err();
        assert_eq!(error.http_status(), 500);
        assert_eq!(
            error.description(),
            Messages::get0("error.communal.storage.tencent.upload_failed")
        );
    }

    #[tokio::test]
    async fn download_returns_a_cos_signed_url() {
        let server = spawn_http_server(200, "").await;
        let storage = TencentCosStorage::with_endpoint(config(), server.endpoint.clone());
        let url = storage.download("BrainID/logo 1.png").await.unwrap();
        let parsed = Url::parse(&url).unwrap();
        assert_eq!(parsed.path(), "/BrainID/logo%201.png");
        let query: BTreeMap<String, String> = parsed.query_pairs().into_owned().collect();
        assert_eq!(query["q-ak"], "secret-id");
        assert_eq!(query["q-header-list"], "");
        assert_eq!(query["q-url-param-list"], "");
        let http_string = format!("get\n{}\n\n\n", parsed.path());
        let expected = expected_signature("secret-key", &query["q-key-time"], &http_string);
        assert_eq!(query["q-signature"], expected);
    }
}
