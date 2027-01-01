use async_trait::async_trait;
use brainid_support::i18n::Messages;
use chrono::Utc;
use url::Url;

use crate::storage::config::StorageConfig;
use crate::storage::exception::StorageProviderException;
use crate::storage::providers::s3_signature;
use crate::storage::providers::transport::{encode_path, http_client, percent_encode};
use crate::storage::storage_base::{EXPIRY_SECONDS, Storage, StorageBase};

#[derive(Debug, Clone)]
pub struct S3Storage {
    base: StorageBase,
    endpoint: String,
    client: reqwest::Client,
}

impl S3Storage {
    pub fn new(config: StorageConfig) -> Result<Self, StorageProviderException> {
        config.validate()?;
        let endpoint = config
            .config
            .as_ref()
            .and_then(|detail| detail.endpoint.as_deref())
            .expect("validated storage configuration has an endpoint")
            .trim_end_matches('/')
            .to_string();
        Ok(Self {
            base: StorageBase::new(config),
            endpoint,
            client: http_client(),
        })
    }

    pub fn base(&self) -> &StorageBase {
        &self.base
    }

    fn upload_failure(&self, error: impl std::fmt::Display) -> StorageProviderException {
        tracing::error!(
            "{}",
            Messages::get(
                "log.communal.storage.s3.upload_failed",
                &["s3".to_string(), error.to_string()]
            )
        );
        StorageProviderException::new(Messages::get0("error.communal.storage.upload_failed"))
    }

    fn download_failure(&self, error: impl std::fmt::Display) -> StorageProviderException {
        tracing::error!(
            "{}",
            Messages::get(
                "log.communal.storage.s3.download_failed",
                &["s3".to_string(), error.to_string()]
            )
        );
        StorageProviderException::new(Messages::get0("error.communal.storage.download_failed"))
    }
}

#[async_trait]
impl Storage for S3Storage {
    async fn upload(
        &self,
        file_name: &str,
        data: &[u8],
    ) -> Result<String, StorageProviderException> {
        self.upload_owned(file_name, data.to_vec()).await
    }

    async fn upload_owned(
        &self,
        file_name: &str,
        data: Vec<u8>,
    ) -> Result<String, StorageProviderException> {
        let detail = self
            .base
            .config()
            .config
            .as_ref()
            .expect("validated storage configuration has detail");
        let bucket = detail
            .bucket
            .as_deref()
            .expect("validated storage configuration has a bucket");
        let location = detail.location.as_deref().unwrap_or("BrainID");
        let key = format!("{location}/{}", self.base.get_file_name(file_name));
        let url_text = format!(
            "{}/{}/{}",
            self.endpoint,
            percent_encode(bucket),
            encode_path(&key)
        );
        let url = match Url::parse(&url_text) {
            Ok(url) => url,
            Err(error) => return Err(self.upload_failure(error)),
        };
        let headers = s3_signature::put_headers(
            &url,
            detail
                .region
                .as_deref()
                .filter(|value| !value.is_empty())
                .unwrap_or("us-east-1"),
            detail
                .access_key_id
                .as_deref()
                .expect("validated storage configuration has an access key id"),
            detail
                .secret_access_key
                .as_deref()
                .expect("validated storage configuration has a secret access key"),
            &data,
            Utc::now(),
        );
        // `Body::from(Vec<u8>)` takes ownership of the buffer without copying.
        let mut request = self.client.put(url).body(data);
        for (name, value) in headers {
            request = request.header(name, value);
        }
        match request.send().await {
            Ok(response) if response.status().is_success() => {}
            Ok(response) => return Err(self.upload_failure(format!("HTTP {}", response.status()))),
            Err(error) => return Err(self.upload_failure(error)),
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
        let bucket = detail
            .bucket
            .as_deref()
            .expect("validated storage configuration has a bucket");
        let url_text = format!(
            "{}/{}/{}",
            self.endpoint,
            percent_encode(bucket),
            encode_path(path)
        );
        let url = match Url::parse(&url_text) {
            Ok(url) => url,
            Err(error) => return Err(self.download_failure(error)),
        };
        let signed = s3_signature::presigned_get_url(
            &url,
            detail
                .region
                .as_deref()
                .filter(|value| !value.is_empty())
                .unwrap_or("us-east-1"),
            detail
                .access_key_id
                .as_deref()
                .expect("validated storage configuration has an access key id"),
            detail
                .secret_access_key
                .as_deref()
                .expect("validated storage configuration has a secret access key"),
            EXPIRY_SECONDS,
            Utc::now(),
        );
        let domain = detail
            .domain
            .as_deref()
            .expect("validated storage configuration has a domain");
        Ok(signed.replace(&self.endpoint, domain))
    }
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeMap;

    use hmac::{Hmac, Mac};
    use sha2::{Digest, Sha256};

    use super::*;
    use crate::message::sms::test_server::spawn_http_server;
    use crate::storage::config::test_support::valid_config;
    use crate::storage::enums::StorageProvider;

    fn config(endpoint: &str) -> StorageConfig {
        let mut config = valid_config(StorageProvider::S3);
        let detail = config.config.as_mut().unwrap();
        detail.endpoint = Some(endpoint.to_string());
        detail.domain = Some("https://cdn.example.com".to_string());
        config
    }

    fn sha256_hex(data: &[u8]) -> String {
        Sha256::digest(data)
            .iter()
            .map(|byte| format!("{byte:02x}"))
            .collect()
    }

    fn hmac_sha256(key: &[u8], data: &[u8]) -> Vec<u8> {
        let mut mac = Hmac::<Sha256>::new_from_slice(key).unwrap();
        mac.update(data);
        mac.finalize().into_bytes().to_vec()
    }

    fn expected_signature(
        method: &str,
        path: &str,
        amz_date: &str,
        payload_hash: &str,
        canonical_query: &str,
        signed_headers: &str,
        canonical_headers: &str,
    ) -> String {
        let date = &amz_date[..8];
        let canonical_request = format!(
            "{method}\n{path}\n{canonical_query}\n{canonical_headers}\n{signed_headers}\n{payload_hash}"
        );
        let scope = format!("{date}/us-east-1/s3/aws4_request");
        let string_to_sign = format!(
            "AWS4-HMAC-SHA256\n{amz_date}\n{scope}\n{}",
            sha256_hex(canonical_request.as_bytes())
        );
        let date_key = hmac_sha256(b"AWS4secret-access-key", date.as_bytes());
        let region_key = hmac_sha256(&date_key, b"us-east-1");
        let service_key = hmac_sha256(&region_key, b"s3");
        let signing_key = hmac_sha256(&service_key, b"aws4_request");
        hmac_sha256(&signing_key, string_to_sign.as_bytes())
            .iter()
            .map(|byte| format!("{byte:02x}"))
            .collect()
    }

    #[tokio::test]
    async fn upload_puts_the_file_to_the_bucket_and_returns_the_public_domain_url() {
        let server = spawn_http_server(200, "").await;
        let storage = S3Storage::new(config(&server.endpoint)).unwrap();
        let url = storage.upload("logo.png", b"payload").await.unwrap();
        assert!(url.starts_with("https://cdn.example.com/BrainID%2F"));
        assert!(url.ends_with("-logo.png"));

        let captured = server.requests.lock().unwrap().clone();
        assert_eq!(captured.len(), 1);
        let request = &captured[0];
        assert_eq!(request.method, "PUT");
        assert!(request.path_only().starts_with("/brainid/BrainID/"));
        assert_eq!(request.body, b"payload");
        let payload_hash = sha256_hex(b"payload");
        let amz_date = request.header("x-amz-date").unwrap();
        let host = request.header("host").unwrap();
        let canonical_headers =
            format!("host:{host}\nx-amz-content-sha256:{payload_hash}\nx-amz-date:{amz_date}\n");
        let signature = expected_signature(
            "PUT",
            request.path_only(),
            amz_date,
            &payload_hash,
            "",
            "host;x-amz-content-sha256;x-amz-date",
            &canonical_headers,
        );
        assert_eq!(
            request.header("authorization"),
            Some(
                format!(
                    "AWS4-HMAC-SHA256 Credential=access-key-id/{}/us-east-1/s3/aws4_request, SignedHeaders=host;x-amz-content-sha256;x-amz-date, Signature={signature}",
                    &amz_date[..8]
                )
                .as_str()
            )
        );
    }

    #[tokio::test]
    async fn upload_maps_a_server_failure_to_the_upload_failure_message() {
        let server = spawn_http_server(500, "failed").await;
        let storage = S3Storage::new(config(&server.endpoint)).unwrap();
        let error = storage.upload("logo.png", b"payload").await.unwrap_err();
        assert_eq!(error.http_status(), 500);
        assert_eq!(
            error.description(),
            Messages::get0("error.communal.storage.upload_failed")
        );
    }

    #[tokio::test]
    async fn download_returns_a_presigned_url_on_the_public_domain() {
        let server = spawn_http_server(200, "").await;
        let endpoint = server.endpoint.clone();
        let storage = S3Storage::new(config(&endpoint)).unwrap();
        let url = storage.download("BrainID/logo 1.png").await.unwrap();
        assert!(url.starts_with("https://cdn.example.com/brainid/BrainID/logo%201.png?"));
        let parsed = Url::parse(&url).unwrap();
        let query: BTreeMap<String, String> = parsed.query_pairs().into_owned().collect();
        assert_eq!(query["X-Amz-Algorithm"], "AWS4-HMAC-SHA256");
        assert_eq!(query["X-Amz-Expires"], "3600");
        assert_eq!(query["X-Amz-SignedHeaders"], "host");
        assert!(query["X-Amz-Credential"].starts_with("access-key-id/"));
        let endpoint_url = Url::parse(&endpoint).unwrap();
        let host = format!(
            "{}:{}",
            endpoint_url.host_str().unwrap(),
            endpoint_url.port().unwrap()
        );
        let canonical_query = [
            ("X-Amz-Algorithm", "AWS4-HMAC-SHA256".to_string()),
            ("X-Amz-Credential", query["X-Amz-Credential"].clone()),
            ("X-Amz-Date", query["X-Amz-Date"].clone()),
            ("X-Amz-Expires", "3600".to_string()),
            ("X-Amz-SignedHeaders", "host".to_string()),
        ]
        .into_iter()
        .map(|(key, value)| format!("{key}={}", percent_encode(&value)))
        .collect::<Vec<_>>()
        .join("&");
        let expected = expected_signature(
            "GET",
            parsed.path(),
            &query["X-Amz-Date"],
            "UNSIGNED-PAYLOAD",
            &canonical_query,
            "host",
            &format!("host:{host}\n"),
        );
        assert_eq!(query["X-Amz-Signature"], expected);
    }
}
