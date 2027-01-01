use std::sync::{Arc, Mutex, OnceLock};

use brainid_support::i18n::Messages;

use crate::storage::config::StorageConfig;
use crate::storage::enums::StorageProvider;
use crate::storage::exception::StorageProviderException;
use crate::storage::providers::{
    AliYunOssStorage, MinIoStorage, NoneStorage, QiNiuKodoStorage, S3Storage, TencentCosStorage,
};
use crate::storage::storage_base::Storage;

pub struct StorageFactory;

impl StorageFactory {
    pub fn get_storage(
        config: &StorageConfig,
    ) -> Result<Arc<dyn Storage>, StorageProviderException> {
        config.validate()?;
        let provider = config.provider.ok_or_else(|| {
            StorageProviderException::new(Messages::get0(
                "validation.communal.storage.platform.required",
            ))
        })?;
        let storage: Arc<dyn Storage> = match provider {
            StorageProvider::AliyunOss => Arc::new(AliYunOssStorage::new(config.clone())?),
            StorageProvider::TencentCos => Arc::new(TencentCosStorage::new(config.clone())?),
            StorageProvider::QiniuKodo => Arc::new(QiNiuKodoStorage::new(config.clone())?),
            StorageProvider::Minio => Arc::new(MinIoStorage::new(config.clone())?),
            StorageProvider::S3 => Arc::new(S3Storage::new(config.clone())?),
        };
        Ok(storage)
    }
}

const MAX_CACHED_STORAGES: usize = 4;
type CachedStorage = (String, Arc<dyn Storage>);
static STORAGE_CACHE: OnceLock<Mutex<Vec<CachedStorage>>> = OnceLock::new();

fn storage_cache() -> &'static Mutex<Vec<CachedStorage>> {
    STORAGE_CACHE.get_or_init(|| Mutex::new(Vec::new()))
}

/// Hashes the settings pair so the cache never retains raw storage secrets.
pub fn storage_cache_key(value: Option<&str>, aes_secret: Option<&str>) -> String {
    brainid_support::crypto::sha256_hex(format!(
        "{}\u{0}{}",
        value.unwrap_or_default(),
        aes_secret.unwrap_or_default()
    ))
}

/// Returns a cached provider (and its `reqwest::Client`) while the storage settings
/// pair is unchanged. Changing either setting yields a new key and rebuilds.
pub fn cached_storage_from_setting_value(
    value: Option<&str>,
    aes_secret: Option<&str>,
) -> Arc<dyn Storage> {
    let key = storage_cache_key(value, aes_secret);
    {
        let cache = storage_cache()
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner());
        if let Some((_, storage)) = cache.iter().find(|(cached_key, _)| *cached_key == key) {
            return storage.clone();
        }
    }
    let storage = storage_from_setting_value(value, aes_secret);
    let mut cache = storage_cache()
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    if let Some(existing) = cache.iter().find(|(cached_key, _)| *cached_key == key) {
        return existing.1.clone();
    }
    if cache.len() >= MAX_CACHED_STORAGES {
        cache.remove(0);
    }
    cache.push((key, storage.clone()));
    storage
}

pub fn storage_from_setting_value(
    value: Option<&str>,
    aes_secret: Option<&str>,
) -> Arc<dyn Storage> {
    let Some(value) = value.filter(|value| !value.is_empty()) else {
        return Arc::new(NoneStorage::new());
    };
    let mut config = match serde_json::from_str::<StorageConfig>(value) {
        Ok(config) => config,
        Err(error) => {
            log_storage_create_failed(&error.to_string());
            return Arc::new(NoneStorage::new());
        }
    };
    if let Some(secret) = aes_secret
        && let Err(error) = config.decrypt_secrets(secret)
    {
        log_storage_create_failed(&error.to_string());
        return Arc::new(NoneStorage::new());
    }
    match StorageFactory::get_storage(&config) {
        Ok(storage) => storage,
        Err(error) => {
            log_storage_create_failed(&error.to_string());
            Arc::new(NoneStorage::new())
        }
    }
}

fn log_storage_create_failed(error: &str) {
    tracing::error!(
        error = %error,
        "{}",
        Messages::get("log.core.storage.create_failed", &[error.to_string()])
    );
}

#[cfg(test)]
mod tests {
    use brainid_support::i18n::Messages;

    use super::*;
    use crate::storage::config::test_support::valid_config;

    #[test]
    fn factory_builds_each_provider() {
        for provider in StorageProvider::VALUES {
            let config = valid_config(provider);
            assert!(
                StorageFactory::get_storage(&config).is_ok(),
                "valid {provider} configuration must build"
            );
        }
    }

    #[tokio::test]
    async fn empty_or_missing_setting_resolves_to_none_storage() {
        for value in [None, Some(""), Some("   ")] {
            let storage = storage_from_setting_value(value, None);
            let error = storage.upload("logo.png", b"data").await.unwrap_err();
            assert_eq!(
                error.description(),
                Messages::get0("error.communal.storage.not_configured")
            );
        }
    }

    #[tokio::test]
    async fn invalid_setting_json_or_config_resolves_to_none_storage() {
        for value in [
            "not json".to_string(),
            "{\"provider\":\"minio\",\"config\":{\"domain\":\"https://cdn.example.com\"}}"
                .to_string(),
        ] {
            let storage = storage_from_setting_value(Some(&value), None);
            let error = storage.download("BrainID/file.png").await.unwrap_err();
            assert_eq!(
                error.description(),
                Messages::get0("error.communal.storage.not_configured")
            );
        }
    }

    #[tokio::test]
    async fn configured_setting_selects_the_stored_provider() {
        let config = valid_config(StorageProvider::Minio);
        let value = serde_json::to_string(&config).unwrap();
        let storage = storage_from_setting_value(Some(&value), None);
        let minio_url = storage.download("BrainID/logo.png").await.unwrap();
        assert!(minio_url.starts_with("https://cdn.example.com/brainid/BrainID/logo.png?"));
        assert!(minio_url.contains("X-Amz-Signature="));
        let s3 = valid_config(StorageProvider::S3);
        let storage = storage_from_setting_value(Some(&serde_json::to_string(&s3).unwrap()), None);
        let s3_url = storage.download("BrainID/logo.png").await.unwrap();
        assert!(s3_url.starts_with("https://cdn.example.com/brainid/BrainID/logo.png?"));
        assert!(s3_url.contains("X-Amz-Signature="));
    }

    #[tokio::test]
    async fn undecryptable_setting_secret_resolves_to_none_storage() {
        let mut config = valid_config(StorageProvider::Minio);
        config.config.as_mut().unwrap().secret_key = Some("not-a-valid-cipher".to_string());
        let value = serde_json::to_string(&config).unwrap();
        let storage = storage_from_setting_value(Some(&value), Some("aes-secret"));
        let error = storage.download("BrainID/file.png").await.unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.communal.storage.not_configured")
        );
    }

    #[tokio::test]
    async fn cached_storage_reuses_the_provider_for_unchanged_settings() {
        let config = valid_config(StorageProvider::Minio);
        let value = serde_json::to_string(&config).unwrap();
        let first = cached_storage_from_setting_value(Some(&value), None);
        let second = cached_storage_from_setting_value(Some(&value), None);
        assert!(Arc::ptr_eq(&first, &second));
        let changed = valid_config(StorageProvider::S3);
        let third = cached_storage_from_setting_value(
            Some(&serde_json::to_string(&changed).unwrap()),
            None,
        );
        assert!(!Arc::ptr_eq(&first, &third));
        let rotated = cached_storage_from_setting_value(Some(&value), Some("rotated-secret"));
        assert!(!Arc::ptr_eq(&first, &rotated));
        let cache = storage_cache()
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner());
        assert!(cache.len() <= MAX_CACHED_STORAGES);
        assert!(
            cache
                .iter()
                .all(|(key, _)| key.len() == 64 && !key.contains("secret"))
        );
    }

    #[test]
    fn storage_cache_key_hashes_settings_and_secrets() {
        let key = storage_cache_key(Some("{\"provider\":\"s3\"}"), Some("aes-secret"));
        assert_eq!(key.len(), 64);
        assert!(!key.contains("aes-secret"));
        assert_ne!(
            key,
            storage_cache_key(Some("{\"provider\":\"s3\"}"), Some("other-secret"))
        );
        assert_ne!(
            key,
            storage_cache_key(Some("{\"provider\":\"minio\"}"), Some("aes-secret"))
        );
    }

    #[test]
    fn factory_rejects_missing_provider_and_incomplete_configuration() {
        let error = match StorageFactory::get_storage(&StorageConfig::default()) {
            Ok(_) => panic!("missing provider must fail"),
            Err(error) => error,
        };
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.description(),
            Messages::get0("validation.communal.storage.platform.required")
        );
    }
}
