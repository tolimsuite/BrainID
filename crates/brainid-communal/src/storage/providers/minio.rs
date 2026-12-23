use async_trait::async_trait;
use brainid_support::i18n::Messages;

use crate::storage::abstract_storage::{AbstractStorage, Storage};
use crate::storage::config::StorageConfig;
use crate::storage::exception::{StorageProviderException, UploadException};

#[derive(Debug, Clone)]
pub struct MinIoStorage {
    base: AbstractStorage,
}

impl MinIoStorage {
    pub fn new(config: StorageConfig) -> Result<Self, StorageProviderException> {
        config.validate()?;
        Ok(Self {
            base: AbstractStorage::new(config),
        })
    }

    pub fn base(&self) -> &AbstractStorage {
        &self.base
    }
}

#[async_trait]
impl Storage for MinIoStorage {
    async fn upload(
        &self,
        file_name: &str,
        _data: &[u8],
    ) -> Result<String, StorageProviderException> {
        let _key = self.base.get_file_name(file_name);
        Err(UploadException::new("minio upload adapter").into())
    }

    async fn download(&self, _path: &str) -> Result<String, StorageProviderException> {
        Err(StorageProviderException::new(Messages::get0(
            "error.communal.storage.minio.download_failed",
        )))
    }
}
