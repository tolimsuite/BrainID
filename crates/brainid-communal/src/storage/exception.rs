use std::fmt;

use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct StorageProviderException {
    exception: BrainIdException,
}

impl StorageProviderException {
    pub fn new(message: impl Into<String>) -> Self {
        Self {
            exception: BrainIdException::new(message),
        }
    }

    pub fn with_status(message: impl Into<String>, status: u16) -> Self {
        Self {
            exception: BrainIdException::with_status(message, status),
        }
    }

    pub fn detailed(error: impl Into<String>, description: impl Into<String>, status: u16) -> Self {
        Self {
            exception: BrainIdException::detailed(error, description, status),
        }
    }

    pub fn http_status(&self) -> u16 {
        self.exception.http_status()
    }

    pub fn error_code(&self) -> &str {
        self.exception.error_code()
    }

    pub fn description(&self) -> &str {
        self.exception.description()
    }

    pub fn as_brain_id_exception(&self) -> &BrainIdException {
        &self.exception
    }

    pub fn into_brain_id_exception(self) -> BrainIdException {
        self.exception
    }
}

impl From<StorageProviderException> for BrainIdException {
    fn from(value: StorageProviderException) -> Self {
        value.exception
    }
}

impl fmt::Display for StorageProviderException {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        fmt::Display::fmt(&self.exception, formatter)
    }
}

impl std::error::Error for StorageProviderException {}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct UploadException {
    exception: StorageProviderException,
}

impl UploadException {
    pub fn new(_cause: impl fmt::Display) -> Self {
        Self {
            exception: StorageProviderException::detailed(
                "Upload fail",
                Messages::get0("error.communal.storage.upload_fail"),
                500,
            ),
        }
    }

    pub fn as_storage_provider_exception(&self) -> &StorageProviderException {
        &self.exception
    }

    pub fn into_storage_provider_exception(self) -> StorageProviderException {
        self.exception
    }

    pub fn http_status(&self) -> u16 {
        self.exception.http_status()
    }

    pub fn description(&self) -> &str {
        self.exception.description()
    }
}

impl From<UploadException> for StorageProviderException {
    fn from(value: UploadException) -> Self {
        value.exception
    }
}

impl fmt::Display for UploadException {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        fmt::Display::fmt(&self.exception, formatter)
    }
}

impl std::error::Error for UploadException {}

#[cfg(test)]
mod tests {
    use brainid_support::i18n::Locale;

    use super::*;

    #[test]
    fn storage_exception_exposes_its_brain_id_fields() {
        let exception = StorageProviderException::with_status("bad upload", 400);
        assert_eq!(exception.http_status(), 400);
        assert_eq!(exception.error_code(), "unknown_exception");
        assert_eq!(exception.description(), "bad upload");

        let detailed = StorageProviderException::detailed("upload_error", "details", 422);
        assert_eq!(detailed.error_code(), "upload_error");
        assert_eq!(detailed.description(), "details");
        assert_eq!(detailed.http_status(), 422);
    }

    #[test]
    fn storage_exception_converts_to_brain_id_exception() {
        let conversion: BrainIdException = StorageProviderException::with_status("bad", 400).into();
        assert_eq!(conversion.http_status(), 400);
        assert_eq!(conversion.description(), "bad");
    }

    #[tokio::test]
    async fn upload_exception_uses_the_localized_upload_fail_message() {
        let exception = UploadException::new("io failure");
        assert_eq!(exception.http_status(), 500);
        assert_eq!(exception.description(), "上传失败");
        assert_eq!(
            exception.as_storage_provider_exception().error_code(),
            "Upload fail"
        );

        let english = brainid_support::i18n::with_locale(Locale::EnUs, async {
            UploadException::new("io failure").description().to_string()
        })
        .await;
        assert_eq!(english, "Upload failed.");
    }
}
