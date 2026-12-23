use async_trait::async_trait;
use brainid_support::i18n::Messages;

use crate::storage::config::StorageConfig;
use crate::storage::exception::StorageProviderException;
use crate::storage::storage_base::{Storage, StorageBase};

#[derive(Debug, Clone)]
pub struct TencentCosStorage {
    base: StorageBase,
}

impl TencentCosStorage {
    pub fn new(config: StorageConfig) -> Result<Self, StorageProviderException> {
        config.validate()?;
        Ok(Self {
            base: StorageBase::new(config),
        })
    }

    pub fn base(&self) -> &StorageBase {
        &self.base
    }
}

#[async_trait]
impl Storage for TencentCosStorage {
    async fn upload(
        &self,
        file_name: &str,
        _data: &[u8],
    ) -> Result<String, StorageProviderException> {
        let _key = self.base.get_file_name(file_name);
        Err(StorageProviderException::new(Messages::get0(
            "error.communal.storage.tencent.upload_failed",
        )))
    }

    async fn download(&self, _path: &str) -> Result<String, StorageProviderException> {
        Err(StorageProviderException::new(Messages::get0(
            "error.communal.storage.tencent.download_failed",
        )))
    }
}
