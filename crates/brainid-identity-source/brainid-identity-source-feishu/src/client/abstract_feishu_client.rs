use std::time::{Duration, Instant};

use brainid_identity_source_core::client::AbstractIdentitySourceClient;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use tokio::sync::Mutex;

use crate::config::FeiShuConfig;
use crate::constants::access_token_url;
use crate::domain::request::GetAccessTokenRequest;
use crate::domain::response::GetAccessTokenResponse;

struct CachedToken {
    value: String,
    expires_at: Instant,
}

pub struct AbstractFeiShuClient {
    base: AbstractIdentitySourceClient<FeiShuConfig>,
    http: reqwest::Client,
    access_token: Mutex<Option<CachedToken>>,
}

impl AbstractFeiShuClient {
    pub fn new(config: FeiShuConfig) -> Self {
        Self::with_http_client(config, reqwest::Client::new())
    }

    pub fn with_http_client(config: FeiShuConfig, http: reqwest::Client) -> Self {
        Self {
            base: AbstractIdentitySourceClient::new(config),
            http,
            access_token: Mutex::new(None),
        }
    }

    pub fn config(&self) -> &FeiShuConfig {
        self.base.config()
    }

    pub(crate) fn http(&self) -> &reqwest::Client {
        &self.http
    }

    pub(crate) async fn request_access_token(
        &self,
    ) -> Result<GetAccessTokenResponse, BrainIdException> {
        let request = GetAccessTokenRequest::new(
            self.config().app_id.clone().unwrap_or_default(),
            self.config().app_secret.clone().unwrap_or_default(),
        );
        let response = self
            .http
            .post(access_token_url())
            .json(&request)
            .send()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let status = response.status();
        let text = response
            .text()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        if !status.is_success() {
            return Err(BrainIdException::new(status.to_string()));
        }
        serde_json::from_str(&text).map_err(|error| BrainIdException::new(error.to_string()))
    }

    pub async fn get_access_token(&self) -> Result<String, BrainIdException> {
        let mut cached = self.access_token.lock().await;
        if let Some(token) = cached.as_ref()
            && token.expires_at > Instant::now()
        {
            return Ok(token.value.clone());
        }
        let response = self.request_access_token().await?;
        if !response.base.is_success() {
            return Err(BrainIdException::new(Messages::get0(
                "error.identity_source.feishu.access_token_failed",
            )));
        }
        let token = response.tenant_access_token.unwrap_or_default();
        if token.is_empty() {
            return Err(BrainIdException::new(Messages::get0(
                "error.identity_source.feishu.access_token_failed",
            )));
        }
        let expires_at =
            Instant::now() + Duration::from_secs(u64::try_from(response.expire).unwrap_or(0));
        *cached = Some(CachedToken {
            value: token.clone(),
            expires_at,
        });
        Ok(token)
    }
}
