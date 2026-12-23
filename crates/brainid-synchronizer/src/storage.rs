use async_trait::async_trait;
use brainid_support::exception::BrainIdException;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DownloadedAvatar {
    pub content_type: String,
    pub content: Vec<u8>,
}

#[async_trait]
pub trait AvatarFetcher: Send + Sync {
    async fn fetch(&self, url: &str) -> Result<DownloadedAvatar, BrainIdException>;
}

#[async_trait]
pub trait Storage: Send + Sync {
    async fn upload(&self, file_name: &str, content: &[u8]) -> Result<String, BrainIdException>;
}

pub struct HttpAvatarFetcher {
    client: reqwest::Client,
}

impl Default for HttpAvatarFetcher {
    fn default() -> Self {
        Self::new()
    }
}

impl HttpAvatarFetcher {
    pub fn new() -> Self {
        Self {
            client: reqwest::Client::new(),
        }
    }

    pub fn with_client(client: reqwest::Client) -> Self {
        Self { client }
    }
}

#[async_trait]
impl AvatarFetcher for HttpAvatarFetcher {
    async fn fetch(&self, url: &str) -> Result<DownloadedAvatar, BrainIdException> {
        let response = self
            .client
            .get(url)
            .send()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let status = response.status();
        if !status.is_success() {
            return Err(BrainIdException::new(status.to_string()));
        }
        let content_type = response
            .headers()
            .get(reqwest::header::CONTENT_TYPE)
            .and_then(|value| value.to_str().ok())
            .unwrap_or_default()
            .to_string();
        let content = response
            .bytes()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?
            .to_vec();
        Ok(DownloadedAvatar {
            content_type,
            content,
        })
    }
}
