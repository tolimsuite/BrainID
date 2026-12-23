pub mod abstract_storage;
pub mod config;
pub mod controller;
pub mod enums;
pub mod exception;
pub mod factory;
pub mod providers;

pub use abstract_storage::{
    AbstractStorage, EXPIRY_SECONDS, JOINER, SEPARATOR, Storage, URL_REGEXP,
};
pub use config::{StorageConfig, StorageConfigDetail};
pub use controller::{
    ALLOWED_UPLOAD_CONTENT_TYPES, MAX_UPLOAD_BODY_LIMIT, MAX_UPLOAD_FILE_SIZE,
    MAX_UPLOAD_FILE_SIZE_MEGABYTES, StorageFileController, decode_original_filename,
    sanitize_upload_filename, upload_size_exceeded_body, upload_size_exceeded_body_for_megabytes,
    validate_storage_path, validate_upload_content_type,
};
pub use enums::{StorageProvider, StorageProviderConverter};
pub use exception::{StorageProviderException, UploadException};
pub use factory::{StorageFactory, storage_from_setting_value};

#[cfg(test)]
mod tests {
    use brainid_support::i18n::{Locale, Messages};

    const KEYS: &[&str] = &[
        "error.communal.storage.file.size_exceeded",
        "error.communal.storage.file.unsupported_type",
        "error.communal.storage.not_configured",
        "error.communal.storage.upload_fail",
        "error.communal.storage.upload_failed",
        "error.communal.storage.download_failed",
        "error.communal.storage.aliyun.upload_failed",
        "error.communal.storage.tencent.upload_failed",
        "error.communal.storage.tencent.download_failed",
        "error.communal.storage.qiniu.upload_failed",
        "error.communal.storage.qiniu.download_failed",
        "error.communal.storage.minio.download_failed",
        "error.communal.enum.provider_not_found",
        "error.support.params.invalid",
        "validation.communal.storage.platform.required",
        "validation.communal.storage.access_domain.required",
        "validation.communal.storage.access_domain.invalid",
        "validation.communal.storage.access_key.required",
        "validation.communal.storage.access_key_id.required",
        "validation.communal.storage.access_key_secret.required",
        "validation.communal.storage.app_id.required",
        "validation.communal.storage.bucket.required",
        "validation.communal.storage.endpoint.invalid",
        "validation.communal.storage.endpoint.required",
        "validation.communal.storage.region.required",
        "validation.communal.storage.secret_access_key.required",
        "validation.communal.storage.secret_id.required",
        "validation.communal.storage.secret_key.required",
        "display.storage_provider.aliyun_oss",
        "display.storage_provider.tencent_cos",
        "display.storage_provider.qiniu_kodo",
        "display.storage_provider.minio",
        "display.storage_provider.s3",
        "log.core.storage.create_failed",
    ];

    #[test]
    fn storage_message_keys_exist_in_both_bundles() {
        for key in KEYS {
            for locale in [Locale::ZhCn, Locale::EnUs] {
                assert!(
                    Messages::find(locale, key).is_some(),
                    "missing storage message key {key} for {locale:?}"
                );
            }
        }
    }
}
