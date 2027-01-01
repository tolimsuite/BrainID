use brainid_support::crypto::CryptoError;
use brainid_support::exception::CONSTRAINT_VIOLATION_EXCEPTION;
use brainid_support::i18n::Messages;
use serde::{Deserialize, Serialize};

use crate::storage::enums::StorageProvider;
use crate::storage::exception::StorageProviderException;

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct StorageConfigDetail {
    pub domain: Option<String>,
    pub location: Option<String>,
    pub access_key_id: Option<String>,
    pub access_key_secret: Option<String>,
    pub endpoint: Option<String>,
    pub bucket: Option<String>,
    pub app_id: Option<String>,
    pub secret_id: Option<String>,
    pub secret_key: Option<String>,
    pub region: Option<String>,
    pub access_key: Option<String>,
    pub secret_access_key: Option<String>,
}

impl std::fmt::Debug for StorageConfigDetail {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("StorageConfigDetail")
            .field("domain", &self.domain)
            .field("location", &self.location)
            .field("access_key_id", &self.access_key_id)
            .field(
                "access_key_secret",
                &self.access_key_secret.as_ref().map(|_| "[redacted]"),
            )
            .field("endpoint", &self.endpoint)
            .field("bucket", &self.bucket)
            .field("app_id", &self.app_id)
            .field("secret_id", &self.secret_id)
            .field(
                "secret_key",
                &self.secret_key.as_ref().map(|_| "[redacted]"),
            )
            .field("region", &self.region)
            .field("access_key", &self.access_key)
            .field(
                "secret_access_key",
                &self.secret_access_key.as_ref().map(|_| "[redacted]"),
            )
            .finish()
    }
}

impl Default for StorageConfigDetail {
    fn default() -> Self {
        Self {
            domain: None,
            location: Some("BrainID".to_string()),
            access_key_id: None,
            access_key_secret: None,
            endpoint: None,
            bucket: None,
            app_id: None,
            secret_id: None,
            secret_key: None,
            region: None,
            access_key: None,
            secret_access_key: None,
        }
    }
}

impl StorageConfigDetail {
    pub fn decrypt_secrets(&mut self, aes_secret: &str) -> Result<(), CryptoError> {
        self.access_key_secret = decrypt_secret(self.access_key_secret.take(), aes_secret)?;
        self.secret_key = decrypt_secret(self.secret_key.take(), aes_secret)?;
        self.secret_access_key = decrypt_secret(self.secret_access_key.take(), aes_secret)?;
        Ok(())
    }
}

fn decrypt_secret(value: Option<String>, aes_secret: &str) -> Result<Option<String>, CryptoError> {
    match value {
        Some(cipher) if !cipher.trim().is_empty() => {
            brainid_support::util::aes::decrypt(&cipher, aes_secret)
        }
        value => Ok(value),
    }
}

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct StorageConfig {
    pub provider: Option<StorageProvider>,
    pub config: Option<StorageConfigDetail>,
}

impl std::fmt::Debug for StorageConfig {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("StorageConfig")
            .field("provider", &self.provider)
            .field("config", &self.config)
            .finish()
    }
}

impl StorageConfig {
    pub fn new(provider: StorageProvider) -> Self {
        Self {
            provider: Some(provider),
            config: None,
        }
    }

    pub fn with_config(provider: StorageProvider, config: StorageConfigDetail) -> Self {
        Self {
            provider: Some(provider),
            config: Some(config),
        }
    }

    pub fn decrypt_secrets(&mut self, aes_secret: &str) -> Result<(), CryptoError> {
        match self.config.as_mut() {
            Some(detail) => detail.decrypt_secrets(aes_secret),
            None => Ok(()),
        }
    }

    pub fn validation_message_keys(&self) -> Vec<&'static str> {
        let mut messages = Vec::new();
        let Some(provider) = self.provider else {
            messages.push("validation.communal.storage.platform.required");
            return messages;
        };
        let detail = self.config.clone().unwrap_or_default();
        match detail.domain.as_deref() {
            None | Some("") => messages.push("validation.communal.storage.access_domain.required"),
            Some(value) if !is_valid_storage_url(value) => {
                messages.push("validation.communal.storage.access_domain.invalid")
            }
            Some(_) => {}
        }
        match provider {
            StorageProvider::AliyunOss => {
                required(
                    &mut messages,
                    detail.access_key_id.as_deref(),
                    "validation.communal.storage.access_key_id.required",
                );
                required(
                    &mut messages,
                    detail.access_key_secret.as_deref(),
                    "validation.communal.storage.access_key_secret.required",
                );
                validate_endpoint(&mut messages, detail.endpoint.as_deref());
                required(
                    &mut messages,
                    detail.bucket.as_deref(),
                    "validation.communal.storage.bucket.required",
                );
            }
            StorageProvider::TencentCos => {
                required(
                    &mut messages,
                    detail.app_id.as_deref(),
                    "validation.communal.storage.app_id.required",
                );
                required(
                    &mut messages,
                    detail.secret_id.as_deref(),
                    "validation.communal.storage.secret_id.required",
                );
                required(
                    &mut messages,
                    detail.secret_key.as_deref(),
                    "validation.communal.storage.secret_key.required",
                );
                required(
                    &mut messages,
                    detail.region.as_deref(),
                    "validation.communal.storage.region.required",
                );
                required(
                    &mut messages,
                    detail.bucket.as_deref(),
                    "validation.communal.storage.bucket.required",
                );
            }
            StorageProvider::QiniuKodo => {
                required(
                    &mut messages,
                    detail.access_key.as_deref(),
                    "validation.communal.storage.access_key.required",
                );
                required(
                    &mut messages,
                    detail.secret_key.as_deref(),
                    "validation.communal.storage.secret_key.required",
                );
                required(
                    &mut messages,
                    detail.bucket.as_deref(),
                    "validation.communal.storage.bucket.required",
                );
            }
            StorageProvider::Minio => {
                required(
                    &mut messages,
                    detail.access_key.as_deref(),
                    "validation.communal.storage.access_key.required",
                );
                required(
                    &mut messages,
                    detail.secret_key.as_deref(),
                    "validation.communal.storage.secret_key.required",
                );
                validate_endpoint(&mut messages, detail.endpoint.as_deref());
                required(
                    &mut messages,
                    detail.bucket.as_deref(),
                    "validation.communal.storage.bucket.required",
                );
            }
            StorageProvider::S3 => {
                required(
                    &mut messages,
                    detail.access_key_id.as_deref(),
                    "validation.communal.storage.access_key_id.required",
                );
                required(
                    &mut messages,
                    detail.secret_access_key.as_deref(),
                    "validation.communal.storage.secret_access_key.required",
                );
                validate_endpoint(&mut messages, detail.endpoint.as_deref());
                required(
                    &mut messages,
                    detail.bucket.as_deref(),
                    "validation.communal.storage.bucket.required",
                );
            }
        }
        messages
    }

    pub fn validate(&self) -> Result<(), StorageProviderException> {
        let keys = self.validation_message_keys();
        if keys.is_empty() {
            return Ok(());
        }
        let description = keys
            .iter()
            .map(|key| Messages::get0(key))
            .collect::<Vec<_>>()
            .join(",");
        Err(StorageProviderException::detailed(
            CONSTRAINT_VIOLATION_EXCEPTION,
            description,
            400,
        ))
    }
}

fn required(messages: &mut Vec<&'static str>, value: Option<&str>, key: &'static str) {
    if !value.is_some_and(|value| !value.is_empty()) {
        messages.push(key);
    }
}

fn validate_endpoint(messages: &mut Vec<&'static str>, endpoint: Option<&str>) {
    match endpoint {
        None | Some("") => messages.push("validation.communal.storage.endpoint.required"),
        Some(value) if !is_valid_storage_url(value) => {
            messages.push("validation.communal.storage.endpoint.invalid")
        }
        Some(_) => {}
    }
}

pub fn is_valid_storage_url(url: &str) -> bool {
    let Some(rest) = url
        .strip_prefix("https://")
        .or_else(|| url.strip_prefix("http://"))
    else {
        return false;
    };
    if rest.is_empty() {
        return false;
    }
    let (host, port) = match rest.split_once(':') {
        Some((host, port)) => (host, Some(port)),
        None => (rest, None),
    };
    if host.is_empty()
        || !host.chars().all(|character| {
            character.is_ascii_alphanumeric() || matches!(character, '_' | '.' | '-')
        })
    {
        return false;
    }
    if let Some(port) = port
        && (port.is_empty() || !port.chars().all(|character| character.is_ascii_digit()))
    {
        return false;
    }
    true
}

#[cfg(test)]
pub(crate) mod test_support {
    use super::*;

    pub(crate) fn valid_detail() -> StorageConfigDetail {
        StorageConfigDetail {
            domain: Some("https://cdn.example.com".to_string()),
            location: Some("BrainID".to_string()),
            access_key_id: Some("access-key-id".to_string()),
            access_key_secret: Some("access-key-secret".to_string()),
            endpoint: Some("https://s3.example.com:9000".to_string()),
            bucket: Some("brainid".to_string()),
            app_id: Some("app-id".to_string()),
            secret_id: Some("secret-id".to_string()),
            secret_key: Some("secret-key".to_string()),
            region: Some("us-east-1".to_string()),
            access_key: Some("access-key".to_string()),
            secret_access_key: Some("secret-access-key".to_string()),
        }
    }

    pub(crate) fn valid_config(provider: StorageProvider) -> StorageConfig {
        StorageConfig::with_config(provider, valid_detail())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn stored_json_deserializes_and_defaults_the_location() {
        let stored = r#"{
            "provider": "minio",
            "config": {
                "domain": "https://cdn.example.com",
                "accessKey": "ak",
                "secretKey": "cipher",
                "endpoint": "https://minio.example.com:9000",
                "bucket": "brainid"
            }
        }"#;
        let config: StorageConfig = serde_json::from_str(stored).unwrap();
        assert_eq!(config.provider, Some(StorageProvider::Minio));
        let detail = config.config.as_ref().unwrap();
        assert_eq!(detail.domain.as_deref(), Some("https://cdn.example.com"));
        assert_eq!(detail.location.as_deref(), Some("BrainID"));
        assert_eq!(detail.access_key.as_deref(), Some("ak"));
        assert_eq!(detail.secret_key.as_deref(), Some("cipher"));
        assert_eq!(
            detail.endpoint.as_deref(),
            Some("https://minio.example.com:9000")
        );
        assert_eq!(detail.bucket.as_deref(), Some("brainid"));
    }

    #[test]
    fn serialized_config_round_trips_in_camel_case() {
        let config = test_support::valid_config(StorageProvider::AliyunOss);
        let json = serde_json::to_value(&config).unwrap();
        assert_eq!(json["provider"], "aliyun_oss");
        assert_eq!(json["config"]["accessKeyId"], "access-key-id");
        assert_eq!(json["config"]["accessKeySecret"], "access-key-secret");
        let decoded: StorageConfig = serde_json::from_value(json).unwrap();
        assert_eq!(decoded, config);
    }

    #[test]
    fn every_provider_accepts_a_complete_configuration() {
        for provider in StorageProvider::VALUES {
            let config = test_support::valid_config(provider);
            assert!(
                config.validation_message_keys().is_empty(),
                "unexpected validation errors for {provider}"
            );
            assert!(config.validate().is_ok());
        }
    }

    #[test]
    fn missing_platform_is_required() {
        let config = StorageConfig::default();
        assert_eq!(
            config.validation_message_keys(),
            vec!["validation.communal.storage.platform.required"]
        );
    }

    #[test]
    fn decrypt_secrets_decrypts_every_stored_provider_secret() {
        let key = brainid_support::util::aes::generate_key();
        let encrypt = |plain: &str| {
            brainid_support::util::aes::encrypt(plain, &key)
                .unwrap()
                .unwrap()
        };
        let mut config = test_support::valid_config(StorageProvider::AliyunOss);
        let detail = config.config.as_mut().unwrap();
        detail.access_key_secret = Some(encrypt("aliyun-secret"));
        detail.secret_key = Some(encrypt("shared-secret"));
        detail.secret_access_key = Some(encrypt("s3-secret"));
        config.decrypt_secrets(&key).unwrap();
        let detail = config.config.as_ref().unwrap();
        assert_eq!(detail.access_key_secret.as_deref(), Some("aliyun-secret"));
        assert_eq!(detail.secret_key.as_deref(), Some("shared-secret"));
        assert_eq!(detail.secret_access_key.as_deref(), Some("s3-secret"));
    }

    #[test]
    fn domain_and_endpoint_urls_follow_the_storage_url_regexp() {
        let mut config = test_support::valid_config(StorageProvider::S3);
        config.config.as_mut().unwrap().domain = Some("ftp://cdn.example.com".to_string());
        config.config.as_mut().unwrap().endpoint = Some("https://host/path".to_string());
        assert_eq!(
            config.validation_message_keys(),
            vec![
                "validation.communal.storage.access_domain.invalid",
                "validation.communal.storage.endpoint.invalid"
            ]
        );
        let error = config.validate().unwrap_err();
        assert_eq!(error.http_status(), 400);
        assert_eq!(error.error_code(), CONSTRAINT_VIOLATION_EXCEPTION);
        assert_eq!(
            error.description(),
            format!(
                "{},{}",
                Messages::get0("validation.communal.storage.access_domain.invalid"),
                Messages::get0("validation.communal.storage.endpoint.invalid")
            )
        );
    }

    #[test]
    fn provider_specific_required_fields_are_reported() {
        let cases: &[(StorageProvider, &[&str])] = &[
            (
                StorageProvider::AliyunOss,
                &[
                    "validation.communal.storage.access_key_id.required",
                    "validation.communal.storage.access_key_secret.required",
                    "validation.communal.storage.endpoint.required",
                    "validation.communal.storage.bucket.required",
                ],
            ),
            (
                StorageProvider::TencentCos,
                &[
                    "validation.communal.storage.app_id.required",
                    "validation.communal.storage.secret_id.required",
                    "validation.communal.storage.secret_key.required",
                    "validation.communal.storage.region.required",
                    "validation.communal.storage.bucket.required",
                ],
            ),
            (
                StorageProvider::QiniuKodo,
                &[
                    "validation.communal.storage.access_key.required",
                    "validation.communal.storage.secret_key.required",
                    "validation.communal.storage.bucket.required",
                ],
            ),
            (
                StorageProvider::Minio,
                &[
                    "validation.communal.storage.access_key.required",
                    "validation.communal.storage.secret_key.required",
                    "validation.communal.storage.endpoint.required",
                    "validation.communal.storage.bucket.required",
                ],
            ),
            (
                StorageProvider::S3,
                &[
                    "validation.communal.storage.access_key_id.required",
                    "validation.communal.storage.secret_access_key.required",
                    "validation.communal.storage.endpoint.required",
                    "validation.communal.storage.bucket.required",
                ],
            ),
        ];
        for (provider, expected) in cases {
            let mut detail = test_support::valid_detail();
            detail.domain = None;
            detail.access_key_id = None;
            detail.access_key_secret = None;
            detail.endpoint = None;
            detail.bucket = None;
            detail.app_id = None;
            detail.secret_id = None;
            detail.secret_key = None;
            detail.region = None;
            detail.access_key = None;
            detail.secret_access_key = None;
            let config = StorageConfig::with_config(*provider, detail);
            let mut all_expected = vec!["validation.communal.storage.access_domain.required"];
            all_expected.extend_from_slice(expected);
            assert_eq!(config.validation_message_keys(), all_expected, "{provider}");
        }
    }

    #[test]
    fn storage_urls_match_the_supported_http_forms() {
        for url in [
            "https://cdn.example.com",
            "http://cdn.example.com",
            "https://s3.local:9000",
            "https://bucket_1.oss-cn-hangzhou.aliyuncs.com:443",
        ] {
            assert!(is_valid_storage_url(url), "{url}");
        }
        for url in [
            "ftp://cdn.example.com",
            "https://",
            "https://cdn.example.com/",
            "https://cdn.example.com/path",
            "https://cdn.example.com:abc",
            "https://cdn.example.com:",
            " https://cdn.example.com",
            "https://bad host",
        ] {
            assert!(!is_valid_storage_url(url), "{url}");
        }
    }

    #[test]
    fn storage_config_debug_output_redacts_secret_fields() {
        let config = StorageConfig {
            provider: None,
            config: Some(StorageConfigDetail {
                access_key_id: Some("key-id".to_string()),
                access_key_secret: Some("access-secret".to_string()),
                secret_key: Some("secret-key".to_string()),
                secret_access_key: Some("secret-access-key".to_string()),
                ..StorageConfigDetail::default()
            }),
        };
        let debug = format!("{config:?}");
        assert!(debug.contains("key-id"));
        assert!(!debug.contains("access-secret"));
        assert!(!debug.contains("secret-key"));
        assert!(!debug.contains("secret-access-key"));
        assert!(debug.contains("[redacted]"));
    }
}
