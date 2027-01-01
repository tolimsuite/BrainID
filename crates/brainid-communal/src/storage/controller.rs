use std::sync::{Arc, OnceLock};

use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;

use crate::enums::ViewContentType;
use crate::storage::exception::StorageProviderException;
use crate::storage::storage_base::Storage;

pub const ALLOWED_UPLOAD_CONTENT_TYPES: [&str; 4] = [
    "image/jpeg",
    "image/png",
    ViewContentType::Svg.content_type(),
    "image/vnd.microsoft.icon",
];
pub const MAX_UPLOAD_FILE_SIZE: usize = 50 * 1024 * 1024;
pub const MAX_UPLOAD_FILE_SIZE_MEGABYTES: u64 = 50;
pub const MAX_UPLOAD_BODY_LIMIT: usize = MAX_UPLOAD_FILE_SIZE + 1024 * 1024;
pub const DEFAULT_UPLOAD_CONCURRENCY: usize = 4;
pub const MAX_UPLOAD_CONCURRENCY: usize = 32;
const UPLOAD_CONCURRENCY_ENV: &str = "BRAINID_STORAGE_UPLOAD_CONCURRENCY";

static UPLOAD_SEMAPHORE: OnceLock<Arc<tokio::sync::Semaphore>> = OnceLock::new();

/// Parses the upload concurrency override, falling back to the default for zero,
/// negative, or non-numeric values and clamping to a bounded range.
pub fn parse_upload_concurrency(raw: Option<&str>) -> usize {
    raw.map(str::trim)
        .filter(|value| !value.is_empty())
        .and_then(|value| value.parse::<usize>().ok())
        .filter(|value| *value > 0)
        .map(|value| value.min(MAX_UPLOAD_CONCURRENCY))
        .unwrap_or(DEFAULT_UPLOAD_CONCURRENCY)
}

fn upload_semaphore() -> &'static Arc<tokio::sync::Semaphore> {
    UPLOAD_SEMAPHORE.get_or_init(|| {
        let raw = brainid_support::config::var(UPLOAD_CONCURRENCY_ENV).ok();
        let invalid = raw.as_deref().map(str::trim).is_some_and(|value| {
            !value.is_empty() && parse_upload_concurrency(Some(value)).to_string() != value
        });
        if invalid {
            tracing::warn!(
                setting = UPLOAD_CONCURRENCY_ENV,
                "{}",
                Messages::get(
                    "log.support.request.config_invalid",
                    &[
                        UPLOAD_CONCURRENCY_ENV.to_string(),
                        DEFAULT_UPLOAD_CONCURRENCY.to_string()
                    ]
                )
            );
        }
        Arc::new(tokio::sync::Semaphore::new(parse_upload_concurrency(
            raw.as_deref(),
        )))
    })
}

async fn acquire_upload_permit()
-> Result<tokio::sync::OwnedSemaphorePermit, StorageProviderException> {
    upload_semaphore()
        .clone()
        .acquire_owned()
        .await
        .map_err(|_| {
            StorageProviderException::new(Messages::get0("error.communal.storage.upload_failed"))
        })
}

pub struct StorageFileController {
    storage: Arc<dyn Storage>,
}

impl StorageFileController {
    pub fn new(storage: Arc<dyn Storage>) -> Self {
        Self { storage }
    }

    pub async fn upload_file(
        &self,
        original_filename: &str,
        content_type: Option<&str>,
        data: &[u8],
    ) -> Result<String, StorageProviderException> {
        validate_upload_content_type(content_type)?;
        let decoded = decode_original_filename(original_filename);
        let file_name = sanitize_upload_filename(&decoded);
        let _permit = acquire_upload_permit().await?;
        self.storage.upload(&file_name, data).await
    }

    /// Uploads an owned buffer through providers that support zero-copy bodies.
    pub async fn upload_file_owned(
        &self,
        original_filename: &str,
        content_type: Option<&str>,
        data: Vec<u8>,
    ) -> Result<String, StorageProviderException> {
        validate_upload_content_type(content_type)?;
        let decoded = decode_original_filename(original_filename);
        let file_name = sanitize_upload_filename(&decoded);
        let _permit = acquire_upload_permit().await?;
        self.storage.upload_owned(&file_name, data).await
    }

    pub async fn get_url(&self, path: &str) -> Result<String, StorageProviderException> {
        validate_storage_path(path)?;
        self.storage.download(path).await
    }
}

pub fn validate_upload_content_type(
    content_type: Option<&str>,
) -> Result<(), StorageProviderException> {
    match content_type {
        Some(content_type) if ALLOWED_UPLOAD_CONTENT_TYPES.contains(&content_type) => Ok(()),
        _ => Err(StorageProviderException::with_status(
            Messages::get0("error.communal.storage.file.unsupported_type"),
            400,
        )),
    }
}

pub fn upload_size_exceeded_body() -> ApiRestResult<()> {
    upload_size_exceeded_body_for_megabytes(MAX_UPLOAD_FILE_SIZE_MEGABYTES)
}

pub fn upload_size_exceeded_body_for_megabytes(megabytes: u64) -> ApiRestResult<()> {
    ApiRestResult::<()>::err().message(Messages::get(
        "error.communal.storage.file.size_exceeded",
        &[megabytes.to_string()],
    ))
}

pub fn decode_original_filename(original_filename: &str) -> String {
    if original_filename
        .chars()
        .any(|character| (character as u32) > 0xFF)
    {
        return original_filename.to_string();
    }
    let bytes: Vec<u8> = original_filename
        .chars()
        .map(|character| character as u8)
        .collect();
    String::from_utf8_lossy(&bytes).into_owned()
}

pub fn sanitize_upload_filename(file_name: &str) -> String {
    let base = file_name.rsplit(['/', '\\']).next().unwrap_or(file_name);
    let cleaned: String = base
        .chars()
        .filter(|character| !character.is_control())
        .collect();
    if cleaned == "." || cleaned == ".." {
        String::new()
    } else {
        cleaned
    }
}

pub fn validate_storage_path(path: &str) -> Result<(), StorageProviderException> {
    let invalid = || {
        StorageProviderException::with_status(Messages::get0("error.support.params.invalid"), 400)
    };
    if path.is_empty() || path.contains('\\') || path.chars().any(char::is_control) {
        return Err(invalid());
    }
    for segment in path.split('/') {
        if segment_is_unsafe(segment) {
            return Err(invalid());
        }
        if let Some(decoded) = percent_decode(segment) {
            if segment_is_unsafe(&decoded) {
                return Err(invalid());
            }
            if let Some(decoded_again) = percent_decode(&decoded)
                && segment_is_unsafe(&decoded_again)
            {
                return Err(invalid());
            }
        }
    }
    Ok(())
}

fn segment_is_unsafe(segment: &str) -> bool {
    segment.is_empty()
        || segment == "."
        || segment == ".."
        || segment
            .chars()
            .any(|character| character.is_control() || character == '/' || character == '\\')
}

fn percent_decode(value: &str) -> Option<String> {
    let bytes = value.as_bytes();
    let mut decoded = Vec::with_capacity(bytes.len());
    let mut index = 0;
    while index < bytes.len() {
        if bytes[index] == b'%'
            && index + 2 < bytes.len()
            && let (Some(high), Some(low)) =
                (hex_digit(bytes[index + 1]), hex_digit(bytes[index + 2]))
        {
            decoded.push((high << 4) | low);
            index += 3;
            continue;
        }
        decoded.push(bytes[index]);
        index += 1;
    }
    String::from_utf8(decoded).ok()
}

fn hex_digit(byte: u8) -> Option<u8> {
    match byte {
        b'0'..=b'9' => Some(byte - b'0'),
        b'a'..=b'f' => Some(byte - b'a' + 10),
        b'A'..=b'F' => Some(byte - b'A' + 10),
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use async_trait::async_trait;
    use brainid_support::i18n::{Locale, Messages};

    use super::*;
    use crate::storage::exception::StorageProviderException;

    #[derive(Default)]
    struct RecordingStorage {
        uploads: std::sync::Mutex<Vec<(String, Vec<u8>)>>,
        owned_uploads: std::sync::Mutex<Vec<(String, Vec<u8>)>>,
        downloads: std::sync::Mutex<Vec<String>>,
    }

    #[async_trait]
    impl Storage for RecordingStorage {
        async fn upload(
            &self,
            file_name: &str,
            data: &[u8],
        ) -> Result<String, StorageProviderException> {
            self.uploads
                .lock()
                .unwrap()
                .push((file_name.to_string(), data.to_vec()));
            Ok("https://cdn.example.com/uploaded.png".to_string())
        }

        async fn upload_owned(
            &self,
            file_name: &str,
            data: Vec<u8>,
        ) -> Result<String, StorageProviderException> {
            self.owned_uploads
                .lock()
                .unwrap()
                .push((file_name.to_string(), data));
            Ok("https://cdn.example.com/uploaded.png".to_string())
        }

        async fn download(&self, path: &str) -> Result<String, StorageProviderException> {
            self.downloads.lock().unwrap().push(path.to_string());
            Ok("https://cdn.example.com/downloaded.png".to_string())
        }
    }

    fn setup() -> (Arc<RecordingStorage>, StorageFileController) {
        let storage = Arc::new(RecordingStorage::default());
        let controller = StorageFileController::new(storage.clone());
        (storage, controller)
    }

    #[tokio::test]
    async fn uploads_every_allowed_image_type() {
        for content_type in ALLOWED_UPLOAD_CONTENT_TYPES {
            let (storage, controller) = setup();
            let url = controller
                .upload_file("logo.png", Some(content_type), b"image-data")
                .await
                .unwrap();
            assert_eq!(url, "https://cdn.example.com/uploaded.png");
            let uploads = storage.uploads.lock().unwrap();
            assert_eq!(uploads.len(), 1);
            assert_eq!(uploads[0].0, "logo.png");
            assert_eq!(uploads[0].1, b"image-data");
        }
    }

    #[tokio::test]
    async fn owned_uploads_pass_the_buffer_through_without_the_borrowed_path() {
        let (storage, controller) = setup();
        let url = controller
            .upload_file_owned("logo.png", Some("image/png"), b"owned-data".to_vec())
            .await
            .unwrap();
        assert_eq!(url, "https://cdn.example.com/uploaded.png");
        assert!(storage.uploads.lock().unwrap().is_empty());
        let owned = storage.owned_uploads.lock().unwrap();
        assert_eq!(owned.len(), 1);
        assert_eq!(owned[0].0, "logo.png");
        assert_eq!(owned[0].1, b"owned-data");
    }

    #[tokio::test]
    async fn owned_uploads_validate_the_content_type_before_reading_the_provider() {
        let (storage, controller) = setup();
        let error = controller
            .upload_file_owned("notes.txt", Some("text/plain"), b"data".to_vec())
            .await
            .unwrap_err();
        assert_eq!(error.http_status(), 400);
        assert!(storage.owned_uploads.lock().unwrap().is_empty());
    }

    #[test]
    fn upload_concurrency_setting_is_bounded_and_rejects_invalid_values() {
        assert_eq!(parse_upload_concurrency(None), DEFAULT_UPLOAD_CONCURRENCY);
        assert_eq!(
            parse_upload_concurrency(Some("")),
            DEFAULT_UPLOAD_CONCURRENCY
        );
        assert_eq!(parse_upload_concurrency(Some(" 6 ")), 6);
        assert_eq!(
            parse_upload_concurrency(Some("0")),
            DEFAULT_UPLOAD_CONCURRENCY
        );
        assert_eq!(
            parse_upload_concurrency(Some("NaN")),
            DEFAULT_UPLOAD_CONCURRENCY
        );
        assert_eq!(
            parse_upload_concurrency(Some("999")),
            MAX_UPLOAD_CONCURRENCY
        );
    }

    #[tokio::test]
    async fn rejects_unsupported_or_missing_content_types_before_uploading() {
        for content_type in [Some("text/plain"), None, Some("IMAGE/PNG")] {
            let (storage, controller) = setup();
            let error = controller
                .upload_file("notes.txt", content_type, b"data")
                .await
                .unwrap_err();
            assert_eq!(error.http_status(), 400);
            assert_eq!(
                error.description(),
                Messages::get0("error.communal.storage.file.unsupported_type")
            );
            assert!(storage.uploads.lock().unwrap().is_empty());
        }
    }

    #[tokio::test]
    async fn decodes_multipart_file_names_and_strips_directory_components() {
        let (storage, controller) = setup();
        let mojibake: String = "中文.png"
            .as_bytes()
            .iter()
            .map(|byte| char::from(*byte))
            .collect();
        controller
            .upload_file(&mojibake, Some("image/png"), b"a")
            .await
            .unwrap();
        controller
            .upload_file("..\\..\\evil.png", Some("image/png"), b"b")
            .await
            .unwrap();
        controller
            .upload_file("..", Some("image/png"), b"c")
            .await
            .unwrap();
        let uploads = storage.uploads.lock().unwrap();
        assert_eq!(uploads[0].0, "中文.png");
        assert_eq!(uploads[1].0, "evil.png");
        assert_eq!(uploads[2].0, "");
    }

    #[test]
    fn decodes_latin1_encoded_file_names() {
        assert_eq!(decode_original_filename("logo.png"), "logo.png");
        let mojibake: String = "中文.png"
            .as_bytes()
            .iter()
            .map(|byte| char::from(*byte))
            .collect();
        assert_eq!(decode_original_filename(&mojibake), "中文.png");
        assert_eq!(decode_original_filename("中文.png"), "中文.png");
    }

    #[test]
    fn sanitizes_file_names_for_storage_keys() {
        assert_eq!(sanitize_upload_filename("dir/logo.png"), "logo.png");
        assert_eq!(sanitize_upload_filename("dir\\logo.png"), "logo.png");
        assert_eq!(sanitize_upload_filename("lo\u{0}go.png"), "logo.png");
        assert_eq!(sanitize_upload_filename("."), "");
        assert_eq!(sanitize_upload_filename(".."), "");
    }

    #[tokio::test]
    async fn downloads_valid_paths_through_storage() {
        let (storage, controller) = setup();
        let url = controller.get_url("BrainID/abc123-logo.png").await.unwrap();
        assert_eq!(url, "https://cdn.example.com/downloaded.png");
        assert_eq!(
            storage.downloads.lock().unwrap().as_slice(),
            ["BrainID/abc123-logo.png"]
        );
    }

    #[tokio::test]
    async fn rejects_unsafe_storage_paths_before_downloading() {
        for path in [
            "",
            "/etc/passwd",
            "../secret",
            "BrainID/../../secret",
            "BrainID/./file.png",
            "BrainID//file.png",
            "BrainID\\file.png",
            "BrainID/file\u{0}.png",
            "%2e%2e/secret",
            "BrainID/%2E%2E/secret",
            "%252e%252e/secret",
            "BrainID/%2fsecret",
        ] {
            let (storage, controller) = setup();
            let error = controller.get_url(path).await.unwrap_err();
            assert_eq!(error.http_status(), 400, "{path}");
            assert_eq!(
                error.description(),
                Messages::get0("error.support.params.invalid"),
                "{path}"
            );
            assert!(storage.downloads.lock().unwrap().is_empty(), "{path}");
        }
    }

    #[test]
    fn allows_encoded_non_traversal_path_segments() {
        assert!(validate_storage_path("BrainID/中文-logo.png").is_ok());
        assert!(validate_storage_path("BrainID/%E4%B8%AD%E6%96%87-logo.png").is_ok());
    }

    #[tokio::test]
    async fn size_exceeded_body_uses_the_localized_message_and_50_megabytes() {
        let body = upload_size_exceeded_body();
        let value = serde_json::to_value(&body).unwrap();
        assert_eq!(value["status"], "EX900001");
        assert_eq!(value["success"], false);
        assert!(value.get("result").is_none());
        assert_eq!(
            value["message"],
            Messages::get_locale(
                Locale::ZhCn,
                "error.communal.storage.file.size_exceeded",
                &["50".to_string()]
            )
        );
        let english = brainid_support::i18n::with_locale(Locale::EnUs, async {
            serde_json::to_value(upload_size_exceeded_body()).unwrap()
        })
        .await;
        assert_eq!(english["message"], "File size must not exceed: 50M");
        let one_megabyte = brainid_support::i18n::with_locale(Locale::EnUs, async {
            serde_json::to_value(upload_size_exceeded_body_for_megabytes(1)).unwrap()
        })
        .await;
        assert_eq!(one_megabyte["message"], "File size must not exceed: 1M");
    }
}
