use async_trait::async_trait;
use uuid::Uuid;

use crate::storage::config::StorageConfig;
use crate::storage::exception::StorageProviderException;

pub const SEPARATOR: &str = "/";
pub const JOINER: &str = "-";
pub const EXPIRY_SECONDS: u64 = 3600;
pub const URL_REGEXP: &str = r"^https?://[\w.-]+(:\d+)?$";

#[async_trait]
pub trait Storage: Send + Sync {
    async fn upload(
        &self,
        file_name: &str,
        data: &[u8],
    ) -> Result<String, StorageProviderException>;

    /// Owned upload entry point used by upload handlers so providers that can
    /// stream/attach the buffer directly (for example `reqwest::Body::from(Vec)`)
    /// avoid a second `to_vec()` copy. Providers without an override keep the
    /// borrowed fallback and copy once.
    async fn upload_owned(
        &self,
        file_name: &str,
        data: Vec<u8>,
    ) -> Result<String, StorageProviderException> {
        self.upload(file_name, &data).await
    }

    async fn download(&self, path: &str) -> Result<String, StorageProviderException>;
}

#[derive(Debug, Clone)]
pub struct StorageBase {
    config: StorageConfig,
}

impl StorageBase {
    pub fn new(config: StorageConfig) -> Self {
        Self { config }
    }

    pub fn config(&self) -> &StorageConfig {
        &self.config
    }

    pub fn get_url_secure(&self, url: &str) -> bool {
        url.split("//").next() == Some("https:")
    }

    pub fn get_file_name(&self, file_name: &str) -> String {
        let file_name = if file_name.trim().is_empty() {
            ""
        } else {
            file_name
        };
        format!(
            "{}{JOINER}{file_name}",
            Uuid::new_v4().simple().to_string().to_lowercase()
        )
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn storage() -> StorageBase {
        StorageBase::new(StorageConfig::default())
    }

    #[test]
    fn secure_urls_are_detected_from_the_scheme_prefix() {
        let storage = storage();
        assert!(storage.get_url_secure("https://cdn.example.com/file.png"));
        assert!(storage.get_url_secure("https://cdn.example.com//file.png"));
        assert!(!storage.get_url_secure("http://cdn.example.com/file.png"));
        assert!(storage.get_url_secure("https://"));
        assert!(!storage.get_url_secure("cdn.example.com"));
    }

    #[test]
    fn generated_file_names_use_a_uuid_prefix_and_keep_the_original_name() {
        let storage = storage();
        let name = storage.get_file_name("logo.png");
        let (prefix, original) = name.split_once('-').expect("prefix separator");
        assert_eq!(prefix.len(), 32);
        assert!(
            prefix
                .chars()
                .all(|character| character.is_ascii_hexdigit())
        );
        assert_eq!(prefix, prefix.to_lowercase());
        assert_eq!(original, "logo.png");
        assert_ne!(storage.get_file_name("logo.png"), name);
    }

    #[test]
    fn blank_file_names_still_get_a_uuid_prefix() {
        let storage = storage();
        let empty = storage.get_file_name("");
        let blank = storage.get_file_name("   ");
        for name in [empty, blank] {
            assert_eq!(name.len(), 33);
            assert!(name.ends_with('-'));
        }
    }
}
