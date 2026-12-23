use async_trait::async_trait;
use brainid_support::i18n::Messages;

use crate::storage::abstract_storage::Storage;
use crate::storage::exception::StorageProviderException;

#[derive(Debug, Clone, Copy, Default)]
pub struct NoneStorage;

impl NoneStorage {
    pub fn new() -> Self {
        Self
    }
}

#[async_trait]
impl Storage for NoneStorage {
    async fn upload(
        &self,
        _file_name: &str,
        _data: &[u8],
    ) -> Result<String, StorageProviderException> {
        Err(StorageProviderException::new(Messages::get0(
            "error.communal.storage.not_configured",
        )))
    }

    async fn download(&self, _path: &str) -> Result<String, StorageProviderException> {
        Err(StorageProviderException::new(Messages::get0(
            "error.communal.storage.not_configured",
        )))
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::i18n::Messages;

    use super::*;

    #[tokio::test]
    async fn reports_not_configured_for_upload_and_download() {
        let storage = NoneStorage::new();
        let upload = storage.upload("logo.png", b"data").await.unwrap_err();
        let download = storage.download("BrainID/logo.png").await.unwrap_err();
        for error in [upload, download] {
            assert_eq!(error.http_status(), 500);
            assert_eq!(
                error.description(),
                Messages::get0("error.communal.storage.not_configured")
            );
        }
    }
}
