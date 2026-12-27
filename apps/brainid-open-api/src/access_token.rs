use async_trait::async_trait;
use brainid_bd_token::core::BdTokenError;
use brainid_bd_token::core::oauth2::{ClientTokenInfo, OAuth2Manager};
use brainid_bd_token::session::{CLIENT_LOGIN_TYPE, SessionStore};
use chrono::Utc;
use redis::aio::ConnectionManager;
use thiserror::Error;

use crate::api_models::access_token::AccessToken;

pub const ACCESS_TOKEN_EXPIRES_IN: i32 = 7200;

#[derive(Debug, Error)]
pub enum AccessTokenStoreError {
    #[error("redis error: {0}")]
    Redis(#[from] redis::RedisError),
    #[error("serialize access token: {0}")]
    Serialization(String),
    #[error("bd-token storage error: {0}")]
    TokenStorage(String),
    #[error("invalid access token lifetime: {0}")]
    InvalidLifetime(i32),
}

#[async_trait]
pub trait AccessTokenStore: Send + Sync {
    async fn save(&self, token: &AccessToken) -> Result<(), AccessTokenStoreError>;
    async fn delete_by_token(&self, token: &str) -> Result<(), AccessTokenStoreError>;
    async fn find_by_token(
        &self,
        token: &str,
    ) -> Result<Option<AccessToken>, AccessTokenStoreError>;
    async fn find_by_client_id(
        &self,
        client_id: &str,
    ) -> Result<Option<AccessToken>, AccessTokenStoreError>;
    async fn find_remaining_expires_in(&self, token: &str) -> Result<i64, AccessTokenStoreError>;
}

pub struct RedisAccessTokenStore {
    connection: ConnectionManager,
}

impl RedisAccessTokenStore {
    pub fn new(connection: ConnectionManager) -> Self {
        Self { connection }
    }

    fn oauth2_manager(&self) -> OAuth2Manager {
        let session_store = SessionStore::from_redis_for_login_type_with_timeout(
            self.connection.clone(),
            CLIENT_LOGIN_TYPE,
            i64::from(ACCESS_TOKEN_EXPIRES_IN),
        );
        OAuth2Manager::from_manager(session_store.manager().as_ref()).with_ttl(
            i64::from(ACCESS_TOKEN_EXPIRES_IN),
            i64::from(ACCESS_TOKEN_EXPIRES_IN),
            i64::from(ACCESS_TOKEN_EXPIRES_IN),
        )
    }

    fn access_token_from_client_token(info: &ClientTokenInfo) -> AccessToken {
        let expires_in = (info.expires_at - info.created_at)
            .num_seconds()
            .clamp(1, i64::from(i32::MAX)) as i32;
        AccessToken::new(
            info.client_id.clone(),
            info.client_token.clone(),
            expires_in,
        )
    }
}

fn token_error(error: BdTokenError) -> AccessTokenStoreError {
    AccessTokenStoreError::TokenStorage(error.to_string())
}

#[async_trait]
impl AccessTokenStore for RedisAccessTokenStore {
    async fn save(&self, token: &AccessToken) -> Result<(), AccessTokenStoreError> {
        let lifetime = i64::from(token.expires_in);
        if lifetime <= 0 {
            return Err(AccessTokenStoreError::InvalidLifetime(token.expires_in));
        }
        self.oauth2_manager()
            .store_client_token(&token.value, &token.client_id, Vec::new(), lifetime)
            .await
            .map_err(token_error)?;
        Ok(())
    }

    async fn delete_by_token(&self, token: &str) -> Result<(), AccessTokenStoreError> {
        self.oauth2_manager()
            .revoke_client_token(token)
            .await
            .map_err(token_error)
    }

    async fn find_by_token(
        &self,
        token: &str,
    ) -> Result<Option<AccessToken>, AccessTokenStoreError> {
        match self.oauth2_manager().verify_client_token(token).await {
            Ok(info) => Ok(Some(Self::access_token_from_client_token(&info))),
            Err(BdTokenError::OAuth2ClientTokenNotFound | BdTokenError::TokenExpired) => Ok(None),
            Err(error) => Err(token_error(error)),
        }
    }

    async fn find_by_client_id(
        &self,
        client_id: &str,
    ) -> Result<Option<AccessToken>, AccessTokenStoreError> {
        match self
            .oauth2_manager()
            .get_client_token_by_client_id(client_id)
            .await
        {
            Ok(Some(info)) => Ok(Some(Self::access_token_from_client_token(&info))),
            Ok(None) => Ok(None),
            Err(error) => Err(token_error(error)),
        }
    }

    async fn find_remaining_expires_in(&self, token: &str) -> Result<i64, AccessTokenStoreError> {
        match self.oauth2_manager().verify_client_token(token).await {
            Ok(info) => {
                let remaining = (info.expires_at - Utc::now()).num_seconds();
                Ok(remaining.max(0))
            }
            Err(BdTokenError::OAuth2ClientTokenNotFound | BdTokenError::TokenExpired) => Ok(0),
            Err(error) => Err(token_error(error)),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn token_payload_is_rust_native_json() {
        let token = AccessToken::new("client-id", "token-value", 7200);
        let payload = serde_json::to_vec(&token).unwrap();
        assert_eq!(
            serde_json::from_slice::<AccessToken>(&payload).unwrap(),
            token
        );
        let text = String::from_utf8(payload).unwrap();
        assert_eq!(
            serde_json::from_str::<serde_json::Value>(&text).unwrap(),
            serde_json::json!({
                "client_id": "client-id",
                "value": "token-value",
                "expires_in": 7200
            })
        );
        assert!(serde_json::from_slice::<AccessToken>(b"not-json").is_err());
    }

    #[tokio::test]
    async fn redis_store_uses_bd_token_oauth2_client_tokens() {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return;
        };
        let client = redis::Client::open(url).expect("redis url");
        let connection = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection");
        let store = RedisAccessTokenStore::new(connection.clone());
        let client_id = format!("openapi-client-{}", uuid::Uuid::new_v4());
        let value = format!("openapi-token-{}", uuid::Uuid::new_v4());
        let token = AccessToken::new(&client_id, &value, ACCESS_TOKEN_EXPIRES_IN);
        store.save(&token).await.expect("save client token");
        assert_eq!(
            store.find_by_token(&value).await.unwrap(),
            Some(token.clone())
        );
        assert_eq!(
            store.find_by_client_id(&client_id).await.unwrap(),
            Some(token.clone())
        );
        let remaining = store.find_remaining_expires_in(&value).await.unwrap();
        assert!(
            remaining > 7000 && remaining <= 7200,
            "remaining {remaining}"
        );
        let mut redis = connection.clone();
        let old_exists: bool = redis::cmd("EXISTS")
            .arg(format!("brainid:openapi:access_token:{value}"))
            .query_async(&mut redis)
            .await
            .unwrap();
        assert!(
            !old_exists,
            "new tokens must not be written to the legacy key"
        );
        let new_key = format!(
            "{}oauth2:client-token:{value}",
            brainid_bd_token::session::STORAGE_KEY_PREFIX
        );
        let new_exists: bool = redis::cmd("EXISTS")
            .arg(&new_key)
            .query_async(&mut redis)
            .await
            .unwrap();
        assert!(
            new_exists,
            "client token must live in bd-token oauth2 storage"
        );
        store
            .delete_by_token(&value)
            .await
            .expect("delete client token");
        assert!(store.find_by_token(&value).await.unwrap().is_none());
        assert!(store.find_by_client_id(&client_id).await.unwrap().is_none());
        assert!(store.find_remaining_expires_in(&value).await.unwrap() <= 0);
    }
}
