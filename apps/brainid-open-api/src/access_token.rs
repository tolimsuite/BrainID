use async_trait::async_trait;
use redis::aio::ConnectionManager;
use thiserror::Error;

use crate::api_models::access_token::AccessToken;

pub const OPENAPI_TOKEN_KEY_PREFIX: &str = "brainid:openapi:access_token:";
pub const INDEX_KEY_PREFIX: &str = "brainid:openapi:index:";
pub const ACCESS_TOKEN_EXPIRES_IN: i32 = 7200;

pub fn access_token_key(token: &str) -> String {
    format!("{OPENAPI_TOKEN_KEY_PREFIX}{token}")
}

pub fn index_key(client_id: &str) -> String {
    format!("{INDEX_KEY_PREFIX}{client_id}")
}

#[derive(Debug, Error)]
pub enum AccessTokenStoreError {
    #[error("redis error: {0}")]
    Redis(#[from] redis::RedisError),
    #[error("serialize access token: {0}")]
    Serialization(String),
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

    async fn get_bytes(&self, key: &str) -> Result<Option<Vec<u8>>, AccessTokenStoreError> {
        let mut connection = self.connection.clone();
        let value: Option<Vec<u8>> = redis::cmd("GET")
            .arg(key)
            .query_async(&mut connection)
            .await?;
        Ok(value)
    }

    async fn get_string(&self, key: &str) -> Result<Option<String>, AccessTokenStoreError> {
        Ok(self
            .get_bytes(key)
            .await?
            .and_then(|bytes| String::from_utf8(bytes).ok()))
    }

    async fn get_token(&self, token: &str) -> Result<Option<AccessToken>, AccessTokenStoreError> {
        let Some(bytes) = self.get_bytes(&access_token_key(token)).await? else {
            return Ok(None);
        };
        Ok(serde_json::from_slice(&bytes).ok())
    }
}

#[async_trait]
impl AccessTokenStore for RedisAccessTokenStore {
    async fn save(&self, token: &AccessToken) -> Result<(), AccessTokenStoreError> {
        let lifetime = u64::try_from(token.expires_in)
            .ok()
            .filter(|value| *value > 0)
            .ok_or(AccessTokenStoreError::InvalidLifetime(token.expires_in))?;
        let payload = serde_json::to_string(token)
            .map_err(|error| AccessTokenStoreError::Serialization(error.to_string()))?;
        let mut connection = self.connection.clone();
        let _: String = redis::cmd("SET")
            .arg(index_key(&token.client_id))
            .arg(&token.value)
            .arg("EX")
            .arg(lifetime)
            .query_async(&mut connection)
            .await?;
        let _: String = redis::cmd("SET")
            .arg(access_token_key(&token.value))
            .arg(payload)
            .arg("EX")
            .arg(lifetime)
            .query_async(&mut connection)
            .await?;
        Ok(())
    }

    async fn delete_by_token(&self, token: &str) -> Result<(), AccessTokenStoreError> {
        let Some(access_token) = self.get_token(token).await? else {
            return Ok(());
        };
        let mut connection = self.connection.clone();
        let _: i64 = redis::cmd("DEL")
            .arg(index_key(&access_token.client_id))
            .arg(access_token_key(token))
            .query_async(&mut connection)
            .await?;
        Ok(())
    }

    async fn find_by_token(
        &self,
        token: &str,
    ) -> Result<Option<AccessToken>, AccessTokenStoreError> {
        self.get_token(token).await
    }

    async fn find_by_client_id(
        &self,
        client_id: &str,
    ) -> Result<Option<AccessToken>, AccessTokenStoreError> {
        let Some(token) = self.get_string(&index_key(client_id)).await? else {
            return Ok(None);
        };
        if token.is_empty() {
            return Ok(None);
        }
        self.get_token(&token).await
    }

    async fn find_remaining_expires_in(&self, token: &str) -> Result<i64, AccessTokenStoreError> {
        let mut connection = self.connection.clone();
        let remaining: i64 = redis::cmd("TTL")
            .arg(access_token_key(token))
            .query_async(&mut connection)
            .await?;
        Ok(remaining)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn token_keys_use_plain_redis_key_names() {
        assert_eq!(
            access_token_key("token-value"),
            "brainid:openapi:access_token:token-value"
        );
        assert_eq!(index_key("client-id"), "brainid:openapi:index:client-id");
        assert_eq!(ACCESS_TOKEN_EXPIRES_IN, 7200);
    }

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
}
