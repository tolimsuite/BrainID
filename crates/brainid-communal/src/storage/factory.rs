use std::sync::Arc;

use brainid_support::i18n::Messages;

use crate::storage::abstract_storage::Storage;
use crate::storage::config::StorageConfig;
use crate::storage::enums::StorageProvider;
use crate::storage::exception::StorageProviderException;
use crate::storage::providers::{
    AliYunOssStorage, MinIoStorage, NoneStorage, QiNiuKodoStorage, S3Storage, TencentCosStorage,
};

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

pub fn storage_from_setting_value(value: Option<&str>) -> Arc<dyn Storage> {
    let Some(value) = value.filter(|value| !value.is_empty()) else {
        return Arc::new(NoneStorage::new());
    };
    let config = match serde_json::from_str::<StorageConfig>(value) {
        Ok(config) => config,
        Err(error) => {
            log_storage_create_failed(&error.to_string());
            return Arc::new(NoneStorage::new());
        }
    };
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

    #[tokio::test]
    async fn factory_builds_each_provider() {
        let cases = [
            (
                StorageProvider::AliyunOss,
                "error.communal.storage.aliyun.upload_failed",
                "error.communal.storage.download_failed",
            ),
            (
                StorageProvider::TencentCos,
                "error.communal.storage.tencent.upload_failed",
                "error.communal.storage.tencent.download_failed",
            ),
            (
                StorageProvider::QiniuKodo,
                "error.communal.storage.qiniu.upload_failed",
                "error.communal.storage.qiniu.download_failed",
            ),
            (
                StorageProvider::Minio,
                "error.communal.storage.upload_fail",
                "error.communal.storage.minio.download_failed",
            ),
            (
                StorageProvider::S3,
                "error.communal.storage.upload_failed",
                "error.communal.storage.download_failed",
            ),
        ];
        for (provider, upload_key, download_key) in cases {
            let config = valid_config(provider);
            let storage = StorageFactory::get_storage(&config).expect("valid config builds");
            let upload = storage.upload("logo.png", b"data").await.unwrap_err();
            assert_eq!(upload.http_status(), 500);
            assert_eq!(
                upload.description(),
                Messages::get0(upload_key),
                "{provider}"
            );
            let download = storage.download("BrainID/logo.png").await.unwrap_err();
            assert_eq!(download.http_status(), 500);
            assert_eq!(
                download.description(),
                Messages::get0(download_key),
                "{provider}"
            );
        }
    }

    #[tokio::test]
    async fn empty_or_missing_setting_resolves_to_none_storage() {
        for value in [None, Some(""), Some("   ")] {
            let storage = storage_from_setting_value(value);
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
            let storage = storage_from_setting_value(Some(&value));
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
        let storage = storage_from_setting_value(Some(&value));
        let error = storage.upload("logo.png", b"data").await.unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.communal.storage.upload_fail")
        );
        let s3 = valid_config(StorageProvider::S3);
        let storage = storage_from_setting_value(Some(&serde_json::to_string(&s3).unwrap()));
        let error = storage.upload("logo.png", b"data").await.unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.communal.storage.upload_failed")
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
