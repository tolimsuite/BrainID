use std::time::{Duration, Instant};

use brainid_identity_source_core::client::AbstractIdentitySourceClient;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde::Deserialize;
use tokio::sync::Mutex;

use crate::config::DingTalkConfig;
use crate::constants::{access_token_url, org_auth_info_url};

#[derive(Debug, Clone)]
pub(crate) struct AccessToken {
    pub access_token: String,
    pub expire_in: i64,
}

#[derive(Debug, Deserialize)]
struct OAuthAccessTokenResponse {
    #[serde(rename = "accessToken", default)]
    access_token: Option<String>,
    #[serde(rename = "expireIn", default)]
    expire_in: Option<i64>,
}

#[derive(Debug, Deserialize)]
struct ApiError {
    #[serde(default)]
    message: Option<String>,
    #[serde(default)]
    errmsg: Option<String>,
}

struct CachedToken {
    value: String,
    expires_at: Instant,
}

pub struct AbstractDingTalkClient {
    base: AbstractIdentitySourceClient<DingTalkConfig>,
    http: reqwest::Client,
    access_token: Mutex<Option<CachedToken>>,
}

impl AbstractDingTalkClient {
    pub fn new(config: DingTalkConfig) -> Self {
        Self::with_http_client(config, reqwest::Client::new())
    }

    pub fn with_http_client(config: DingTalkConfig, http: reqwest::Client) -> Self {
        Self {
            base: AbstractIdentitySourceClient::new(config),
            http,
            access_token: Mutex::new(None),
        }
    }

    pub fn config(&self) -> &DingTalkConfig {
        self.base.config()
    }

    pub(crate) fn http(&self) -> &reqwest::Client {
        &self.http
    }

    pub async fn get_access_token(&self) -> Result<String, BrainIdException> {
        let mut cached = self.access_token.lock().await;
        if let Some(token) = cached.as_ref()
            && token.expires_at > Instant::now()
        {
            return Ok(token.value.clone());
        }
        match self.request_access_token().await {
            Ok(token) => {
                let expires_at = Instant::now()
                    + Duration::from_secs(u64::try_from(token.expire_in).unwrap_or(0));
                *cached = Some(CachedToken {
                    value: token.access_token.clone(),
                    expires_at,
                });
                Ok(token.access_token)
            }
            Err(_) => Err(BrainIdException::new(Messages::get0(
                "error.identity_source.dingtalk.access_token_failed",
            ))),
        }
    }

    pub(crate) async fn request_access_token(&self) -> Result<AccessToken, BrainIdException> {
        let payload = serde_json::json!({
            "appKey": self.config().app_key.clone().unwrap_or_default(),
            "appSecret": self.config().app_secret.clone().unwrap_or_default(),
        });
        let response = self
            .http
            .post(access_token_url())
            .json(&payload)
            .send()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let status = response.status();
        let text = response
            .text()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        if !status.is_success() {
            return Err(api_error(&text, status.to_string()));
        }
        let parsed: OAuthAccessTokenResponse = serde_json::from_str(&text)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let access_token = parsed
            .access_token
            .filter(|value| !value.is_empty())
            .ok_or_else(|| {
                BrainIdException::new(Messages::get0(
                    "error.identity_source.dingtalk.access_token_failed",
                ))
            })?;
        Ok(AccessToken {
            access_token,
            expire_in: parsed.expire_in.unwrap_or(0),
        })
    }

    pub(crate) async fn validate_org_auth(
        &self,
        access_token: &str,
        corp_id: &str,
    ) -> Result<(), BrainIdException> {
        let response = self
            .http
            .get(org_auth_info_url())
            .query(&[("targetCorpId", corp_id)])
            .header("x-acs-dingtalk-access-token", access_token)
            .send()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let status = response.status();
        if status.is_success() {
            return Ok(());
        }
        let text = response
            .text()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        Err(api_error(&text, status.to_string()))
    }
}

fn api_error(text: &str, fallback: String) -> BrainIdException {
    if let Ok(body) = serde_json::from_str::<ApiError>(text)
        && let Some(message) = body.message.or(body.errmsg)
        && !message.is_empty()
    {
        return BrainIdException::new(message);
    }
    BrainIdException::new(fallback)
}
