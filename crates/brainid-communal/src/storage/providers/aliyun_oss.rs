use std::net::IpAddr;

use async_trait::async_trait;
use base64::Engine as _;
use brainid_support::i18n::Messages;
use chrono::Utc;
use hmac::{Hmac, Mac};
use sha1::Sha1;
use url::Url;

use crate::storage::config::StorageConfig;
use crate::storage::exception::StorageProviderException;
use crate::storage::providers::transport::{encode_path, http_client, percent_encode};
use crate::storage::storage_base::{EXPIRY_SECONDS, Storage, StorageBase};

#[derive(Debug, Clone)]
pub struct AliYunOssStorage {
    base: StorageBase,
    client: reqwest::Client,
}

impl AliYunOssStorage {
    pub fn new(config: StorageConfig) -> Result<Self, StorageProviderException> {
        config.validate()?;
        Ok(Self {
            base: StorageBase::new(config),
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
                "log.communal.storage.aliyun.upload_error",
                std::slice::from_ref(&error.to_string())
            )
        );
        StorageProviderException::new(Messages::get0(
            "error.communal.storage.aliyun.upload_failed",
        ))
    }

    fn hmac_sha1_base64(secret: &str, data: &str) -> String {
        let mut mac = Hmac::<Sha1>::new_from_slice(secret.as_bytes())
            .expect("HMAC accepts keys of any length");
        mac.update(data.as_bytes());
        base64::engine::general_purpose::STANDARD.encode(mac.finalize().into_bytes())
    }

    fn object_url(endpoint: &str, bucket: &str, encoded_key: &str) -> Result<Url, String> {
        let endpoint_url = Url::parse(endpoint).map_err(|error| error.to_string())?;
        let host = endpoint_url
            .host_str()
            .ok_or_else(|| "storage endpoint has no host".to_string())?;
        let port = endpoint_url
            .port()
            .map(|port| format!(":{port}"))
            .unwrap_or_default();
        let path_style = host.parse::<IpAddr>().is_ok() || host.eq_ignore_ascii_case("localhost");
        let url_text = if path_style {
            format!(
                "{}://{host}{port}/{bucket}/{encoded_key}",
                endpoint_url.scheme()
            )
        } else {
            format!(
                "{}://{bucket}.{host}{port}/{encoded_key}",
                endpoint_url.scheme()
            )
        };
        Url::parse(&url_text).map_err(|error| error.to_string())
    }

    fn canonical_resource(bucket: &str, key: &str) -> String {
        format!("/{bucket}/{key}")
    }
}

#[async_trait]
impl Storage for AliYunOssStorage {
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
        let endpoint = detail
            .endpoint
            .as_deref()
            .expect("validated storage configuration has an endpoint");
        let bucket = detail
            .bucket
            .as_deref()
            .expect("validated storage configuration has a bucket");
        let location = detail.location.as_deref().unwrap_or("BrainID");
        let key = format!("{location}/{}", self.base.get_file_name(file_name));
        let url = match Self::object_url(endpoint, bucket, &encode_path(&key)) {
            Ok(url) => url,
            Err(error) => return Err(self.upload_failure(error)),
        };
        let now = Utc::now();
        let date = now.format("%a, %d %b %Y %H:%M:%S GMT").to_string();
        let string_to_sign = format!(
            "PUT\n\n\n{date}\n{}",
            Self::canonical_resource(bucket, &key)
        );
        let signature = Self::hmac_sha1_base64(
            detail
                .access_key_secret
                .as_deref()
                .expect("validated storage configuration has an access key secret"),
            &string_to_sign,
        );
        let authorization = format!(
            "OSS {}:{signature}",
            detail
                .access_key_id
                .as_deref()
                .expect("validated storage configuration has an access key id")
        );
        let response = match self
            .client
            .put(url)
            .header("Date", &date)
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
        Ok(format!("{domain}/{bucket}/{}", percent_encode(&key)))
    }

    async fn download(&self, path: &str) -> Result<String, StorageProviderException> {
        let detail = self
            .base
            .config()
            .config
            .as_ref()
            .expect("validated storage configuration has detail");
        let endpoint = detail
            .endpoint
            .as_deref()
            .expect("validated storage configuration has an endpoint");
        let bucket = detail
            .bucket
            .as_deref()
            .expect("validated storage configuration has a bucket");
        let url = Self::object_url(endpoint, bucket, &encode_path(path)).map_err(|_| {
            StorageProviderException::new(Messages::get0("error.communal.storage.download_failed"))
        })?;
        let access_key_id = detail
            .access_key_id
            .as_deref()
            .expect("validated storage configuration has an access key id");
        let secret = detail
            .access_key_secret
            .as_deref()
            .expect("validated storage configuration has an access key secret");
        let expires = Utc::now().timestamp() + EXPIRY_SECONDS as i64;
        let string_to_sign = format!(
            "GET\n\n\n{expires}\n{}",
            Self::canonical_resource(bucket, path)
        );
        let signature = Self::hmac_sha1_base64(secret, &string_to_sign);
        Ok(format!(
            "{url}?OSSAccessKeyId={}&Expires={expires}&Signature={}",
            percent_encode(access_key_id),
            percent_encode(&signature)
        ))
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

    fn config(endpoint: &str) -> StorageConfig {
        let mut config = valid_config(StorageProvider::AliyunOss);
        let detail = config.config.as_mut().unwrap();
        detail.endpoint = Some(endpoint.to_string());
        detail.domain = Some("https://cdn.example.com".to_string());
        config
    }

    fn hmac_sha1_base64(secret: &str, data: &str) -> String {
        let mut mac = Hmac::<Sha1>::new_from_slice(secret.as_bytes()).unwrap();
        mac.update(data.as_bytes());
        base64::engine::general_purpose::STANDARD.encode(mac.finalize().into_bytes())
    }

    #[test]
    fn object_urls_use_the_bucket_virtual_host_for_domain_endpoints() {
        let url = AliYunOssStorage::object_url(
            "https://oss-cn-hangzhou.aliyuncs.com",
            "brainid",
            "BrainID/file.png",
        )
        .unwrap();
        assert_eq!(
            url.as_str(),
            "https://brainid.oss-cn-hangzhou.aliyuncs.com/BrainID/file.png"
        );
    }

    #[tokio::test]
    async fn upload_puts_the_file_to_the_bucket_and_returns_the_public_domain_url() {
        let server = spawn_http_server(200, "").await;
        let storage = AliYunOssStorage::new(config(&server.endpoint)).unwrap();
        let url = storage.upload("logo.png", b"payload").await.unwrap();
        assert!(url.starts_with("https://cdn.example.com/brainid/BrainID%2F"));
        assert!(url.ends_with("-logo.png"));

        let captured = server.requests.lock().unwrap().clone();
        assert_eq!(captured.len(), 1);
        let request = &captured[0];
        assert_eq!(request.method, "PUT");
        assert!(request.path_only().starts_with("/brainid/BrainID/"));
        assert_eq!(request.body, b"payload");
        let date = request.header("date").unwrap();
        let expected = format!(
            "OSS access-key-id:{}",
            hmac_sha1_base64(
                "access-key-secret",
                &format!("PUT\n\n\n{date}\n{}", request.path_only())
            )
        );
        assert_eq!(request.header("authorization"), Some(expected.as_str()));
    }

    #[tokio::test]
    async fn upload_maps_a_server_failure_to_the_aliyun_failure_message() {
        let server = spawn_http_server(500, "failed").await;
        let storage = AliYunOssStorage::new(config(&server.endpoint)).unwrap();
        let error = storage.upload("logo.png", b"payload").await.unwrap_err();
        assert_eq!(error.http_status(), 500);
        assert_eq!(
            error.description(),
            Messages::get0("error.communal.storage.aliyun.upload_failed")
        );
    }

    #[tokio::test]
    async fn download_returns_a_signed_url_without_talking_to_the_endpoint() {
        let server = spawn_http_server(200, "").await;
        let storage = AliYunOssStorage::new(config(&server.endpoint)).unwrap();
        let url = storage.download("BrainID/logo 1.png").await.unwrap();
        let parsed = Url::parse(&url).unwrap();
        assert_eq!(parsed.path(), "/brainid/BrainID/logo%201.png");
        let query: std::collections::BTreeMap<String, String> =
            parsed.query_pairs().into_owned().collect();
        assert_eq!(query["OSSAccessKeyId"], "access-key-id");
        let expires: i64 = query["Expires"].parse().unwrap();
        assert!(expires > Utc::now().timestamp());
        let expected = hmac_sha1_base64(
            "access-key-secret",
            &format!("GET\n\n\n{expires}\n/brainid/BrainID/logo 1.png"),
        );
        assert_eq!(query["Signature"], expected);
    }
}
