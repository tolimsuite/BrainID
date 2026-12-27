use std::sync::Arc;
use std::time::Duration;

use bd_token_adapter::serializer::SharedSerializer;
use bd_token_adapter::storage::{BdStorage, ScanPage};
use serde::{Serialize, de::DeserializeOwned};

use crate::codec::{decode_value, encode_value};
use crate::config::BdTokenConfig;
use crate::error::{BdTokenError, BdTokenResult};
use crate::keys::BdKeys;

#[derive(Clone)]
pub struct BdTokenDao {
    storage: Arc<dyn BdStorage>,

    config: Arc<BdTokenConfig>,

    keys: BdKeys,

    default_ttl: Option<Duration>,
}

impl std::fmt::Debug for BdTokenDao {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("BdTokenDao { .. }")
    }
}

impl BdTokenDao {
    pub fn new(storage: Arc<dyn BdStorage>, config: Arc<BdTokenConfig>) -> Self {
        let keys = BdKeys::from_config(&config);
        let default_ttl = config.timeout_duration();
        Self {
            storage,
            config,
            keys,
            default_ttl,
        }
    }

    pub fn storage(&self) -> &Arc<dyn BdStorage> {
        &self.storage
    }

    pub fn config(&self) -> &Arc<BdTokenConfig> {
        &self.config
    }

    pub fn serializer(&self) -> &SharedSerializer {
        &self.config.serializer
    }

    pub fn keys(&self) -> &BdKeys {
        &self.keys
    }

    pub fn default_ttl(&self) -> Option<Duration> {
        self.default_ttl
    }

    pub fn renew_secs(&self) -> i64 {
        if self.config.active_timeout > 0 {
            self.config.active_timeout
        } else {
            self.config.timeout
        }
    }

    pub fn renew_ttl(&self) -> Option<Duration> {
        let secs = self.renew_secs();
        if secs > 0 {
            Some(Duration::from_secs(secs as u64))
        } else {
            None
        }
    }

    pub fn encode<T: Serialize + ?Sized>(&self, value: &T) -> BdTokenResult<String> {
        encode_value(&self.config.serializer, value)
    }

    pub fn decode<T: DeserializeOwned>(&self, raw: &str) -> BdTokenResult<T> {
        decode_value(&self.config.serializer, raw)
    }

    pub async fn get_string(&self, key: &str) -> BdTokenResult<Option<String>> {
        self.storage
            .get(key)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn set_string(
        &self,
        key: &str,
        value: &str,
        ttl: Option<Duration>,
    ) -> BdTokenResult<()> {
        self.storage
            .set(key, value, ttl)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn delete(&self, key: &str) -> BdTokenResult<()> {
        self.storage
            .delete(key)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn ttl(&self, key: &str) -> BdTokenResult<Option<Duration>> {
        self.storage
            .ttl(key)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn take_string(&self, key: &str) -> BdTokenResult<Option<String>> {
        self.storage
            .get_del(key)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn set_if_absent(
        &self,
        key: &str,
        value: &str,
        ttl: Option<Duration>,
    ) -> BdTokenResult<bool> {
        self.storage
            .set_if_absent(key, value, ttl)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn cas(
        &self,
        key: &str,
        expected: Option<&str>,
        new_value: &str,
        ttl: Option<Duration>,
    ) -> BdTokenResult<bool> {
        self.storage
            .compare_and_swap(key, expected, new_value, ttl)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn cas_delete(&self, key: &str, expected: &str) -> BdTokenResult<bool> {
        self.storage
            .compare_and_delete(key, expected)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn get_object<T: DeserializeOwned>(&self, key: &str) -> BdTokenResult<Option<T>> {
        match self.get_string(key).await? {
            Some(raw) => Ok(Some(self.decode(&raw)?)),
            None => Ok(None),
        }
    }

    pub async fn set_object<T: Serialize>(
        &self,
        key: &str,
        value: &T,
        ttl: Option<Duration>,
    ) -> BdTokenResult<()> {
        let raw = self.encode(value)?;
        self.set_string(key, &raw, ttl).await
    }

    pub async fn get_string_list(&self, key: &str) -> BdTokenResult<Vec<String>> {
        match self.get_string(key).await? {
            Some(raw) => self.decode(&raw),
            None => Ok(Vec::new()),
        }
    }

    pub async fn set_string_list(
        &self,
        key: &str,
        list: &[String],
        ttl: Option<Duration>,
    ) -> BdTokenResult<()> {
        let raw = self.encode(list)?;
        self.set_string(key, &raw, ttl).await
    }

    pub async fn list_push_unique(
        &self,
        key: &str,
        member: &str,
        ttl: Option<Duration>,
    ) -> BdTokenResult<usize> {
        self.storage
            .list_push(key, member, true, ttl)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn list_remove(&self, key: &str, member: &str) -> BdTokenResult<bool> {
        self.storage
            .list_remove(key, member)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn list_range(
        &self,
        key: &str,
        start: usize,
        limit: Option<usize>,
    ) -> BdTokenResult<Vec<String>> {
        self.storage
            .list_range(key, start, limit)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn list_len(&self, key: &str) -> BdTokenResult<usize> {
        self.storage
            .list_len(key)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }

    pub async fn scan(&self, pattern: &str, cursor: u64, limit: usize) -> BdTokenResult<ScanPage> {
        self.storage
            .scan(pattern, cursor, limit)
            .await
            .map_err(|e| BdTokenError::StorageError(e.to_string()))
    }
}
