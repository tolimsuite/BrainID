use std::fmt;
use std::time::Duration as StdDuration;

use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use uuid::Uuid;

use brainid_support::crypto::sha256_hex;

use crate::client::JwtRegisteredClient;
use crate::constant::JWT_PROTOCOL_CACHE_PREFIX;
use crate::principal::JwtPrincipal;

const CID_TO_AUTHORIZATIONS: &str = "cid_to_authorizations:";
const UID_TO_AUTHORIZATIONS: &str = "uid_to_authorizations:";
const ID_TO_AUTHORIZATION: &str = "id_to_authorization:";
const ID_TO_CORRELATIONS: &str = "id_to_correlations:";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JwtStoreError {
    message: String,
}

impl JwtStoreError {
    pub fn new(message: impl Into<String>) -> Self {
        Self {
            message: message.into(),
        }
    }

    pub fn message(&self) -> &str {
        &self.message
    }
}

impl fmt::Display for JwtStoreError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(&self.message)
    }
}

impl std::error::Error for JwtStoreError {}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct JwtAuthentication {
    pub id: String,
    pub token: String,
    pub issuer: String,
    pub subject: String,
    pub audience: String,
    pub client_id: String,
    pub principal: JwtPrincipal,
    pub issued_at: DateTime<Utc>,
    pub expires_at: DateTime<Utc>,
}

fn truncate_to_microseconds(value: DateTime<Utc>) -> DateTime<Utc> {
    DateTime::from_timestamp_micros(value.timestamp_micros()).unwrap_or(value)
}

impl JwtAuthentication {
    #[allow(clippy::too_many_arguments)]
    pub fn new(
        token: impl Into<String>,
        issuer: impl Into<String>,
        subject: impl Into<String>,
        audience: impl Into<String>,
        client_id: impl Into<String>,
        principal: JwtPrincipal,
        issued_at: DateTime<Utc>,
        expires_at: DateTime<Utc>,
    ) -> Self {
        Self::with_id(
            String::new(),
            token,
            issuer,
            subject,
            audience,
            client_id,
            principal,
            issued_at,
            expires_at,
        )
    }

    #[allow(clippy::too_many_arguments)]
    pub fn with_id(
        id: impl Into<String>,
        token: impl Into<String>,
        issuer: impl Into<String>,
        subject: impl Into<String>,
        audience: impl Into<String>,
        client_id: impl Into<String>,
        principal: JwtPrincipal,
        issued_at: DateTime<Utc>,
        expires_at: DateTime<Utc>,
    ) -> Self {
        let id = id.into();
        let id = if id.trim().is_empty() {
            Uuid::new_v4().to_string()
        } else {
            id
        };
        Self {
            id,
            token: token.into(),
            issuer: issuer.into(),
            subject: subject.into(),
            audience: audience.into(),
            client_id: client_id.into(),
            principal,
            issued_at: truncate_to_microseconds(issued_at),
            expires_at: truncate_to_microseconds(expires_at),
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JwtLoginAccount {
    pub app_id: String,
    pub user_id: String,
    pub username: String,
    pub password: String,
    pub is_default: bool,
}

pub trait JwtAuthorizationService: Send + Sync {
    fn save(&self, token: &JwtAuthentication) -> Result<(), JwtStoreError>;

    fn remove(&self, authorization: &JwtAuthentication) -> Result<(), JwtStoreError>;

    fn find_by_id(&self, id: &str) -> Result<Option<JwtAuthentication>, JwtStoreError>;

    fn find_by_token(&self, token: &str) -> Result<Option<JwtAuthentication>, JwtStoreError>;

    fn has_login_permission(
        &self,
        _client: &JwtRegisteredClient,
        _user: &JwtPrincipal,
    ) -> Option<bool> {
        None
    }

    fn get_default_login_account(
        &self,
        _client: &JwtRegisteredClient,
        _user: &JwtPrincipal,
    ) -> Option<JwtLoginAccount> {
        None
    }
}

#[derive(Debug, Default, Clone, Copy)]
pub struct InMemoryJwtAuthorizationService;

impl JwtAuthorizationService for InMemoryJwtAuthorizationService {
    fn save(&self, _token: &JwtAuthentication) -> Result<(), JwtStoreError> {
        Ok(())
    }

    fn remove(&self, _authorization: &JwtAuthentication) -> Result<(), JwtStoreError> {
        Ok(())
    }

    fn find_by_id(&self, _id: &str) -> Result<Option<JwtAuthentication>, JwtStoreError> {
        Ok(None)
    }

    fn find_by_token(&self, _token: &str) -> Result<Option<JwtAuthentication>, JwtStoreError> {
        Ok(None)
    }
}

pub trait JwtRedisStore: Send + Sync {
    fn set(&self, key: &str, value: &str, ttl: StdDuration) -> Result<(), String>;
    fn get(&self, key: &str) -> Result<Option<String>, String>;
    fn delete(&self, key: &str) -> Result<(), String>;
    fn set_add(&self, key: &str, member: &str, ttl: StdDuration) -> Result<(), String>;
    fn set_remove(&self, key: &str, member: &str) -> Result<(), String>;
}

pub struct RedisJwtAuthorizationService<S> {
    store: S,
    prefix: String,
}

impl<S: JwtRedisStore> RedisJwtAuthorizationService<S> {
    pub fn new(store: S) -> Self {
        Self {
            store,
            prefix: JWT_PROTOCOL_CACHE_PREFIX.to_string(),
        }
    }

    pub fn with_prefix(store: S, prefix: impl Into<String>) -> Self {
        Self {
            store,
            prefix: prefix.into(),
        }
    }

    pub fn cid_to_authorizations(&self, client_id: &str) -> String {
        format!("{}{CID_TO_AUTHORIZATIONS}{client_id}", self.prefix)
    }

    fn id_to_authorization(&self, authorization_id: &str) -> String {
        format!("{}{ID_TO_AUTHORIZATION}{authorization_id}", self.prefix)
    }

    fn id_to_correlations(&self, authorization_id: &str) -> String {
        format!("{}{ID_TO_CORRELATIONS}{authorization_id}", self.prefix)
    }

    fn token_to_authorization(&self, token: &str) -> String {
        format!(
            "{}{UID_TO_AUTHORIZATIONS}{}",
            self.prefix,
            sha256_hex(token)
        )
    }

    fn parse(&self, data: &str) -> Result<JwtAuthentication, JwtStoreError> {
        serde_json::from_str(data).map_err(|error| JwtStoreError::new(error.to_string()))
    }

    fn store_error(error: String) -> JwtStoreError {
        JwtStoreError::new(error)
    }
}

impl<S: JwtRedisStore> JwtAuthorizationService for RedisJwtAuthorizationService<S> {
    fn save(&self, token: &JwtAuthentication) -> Result<(), JwtStoreError> {
        let id = &token.id;
        let cid_key = self.cid_to_authorizations(&token.client_id);
        let id_key = self.id_to_authorization(id);
        let token_key = self.token_to_authorization(&token.token);
        let correlations_key = self.id_to_correlations(id);
        let ttl = token
            .expires_at
            .signed_duration_since(token.issued_at)
            .to_std()
            .unwrap_or(StdDuration::ZERO);
        self.store
            .set_add(&cid_key, id, ttl)
            .map_err(Self::store_error)?;
        let payload =
            serde_json::to_string(token).map_err(|error| JwtStoreError::new(error.to_string()))?;
        self.store
            .set(&id_key, &payload, ttl)
            .map_err(Self::store_error)?;
        self.store
            .set(&token_key, &payload, ttl)
            .map_err(Self::store_error)?;
        for correlation in [&cid_key, &id_key, &token_key, &correlations_key] {
            self.store
                .set_add(&correlations_key, correlation, ttl)
                .map_err(Self::store_error)?;
        }
        Ok(())
    }

    fn remove(&self, authorization: &JwtAuthentication) -> Result<(), JwtStoreError> {
        let id = &authorization.id;
        let id_key = self.id_to_authorization(id);
        let token_key = self.token_to_authorization(&authorization.token);
        let correlations_key = self.id_to_correlations(id);
        let cid_key = self.cid_to_authorizations(&authorization.client_id);
        self.store.delete(&id_key).map_err(Self::store_error)?;
        self.store
            .delete(&correlations_key)
            .map_err(Self::store_error)?;
        self.store.delete(&token_key).map_err(Self::store_error)?;
        self.store
            .set_remove(&cid_key, id)
            .map_err(Self::store_error)?;
        Ok(())
    }

    fn find_by_id(&self, id: &str) -> Result<Option<JwtAuthentication>, JwtStoreError> {
        let data = self
            .store
            .get(&self.id_to_authorization(id))
            .map_err(Self::store_error)?;
        data.as_deref().map(|value| self.parse(value)).transpose()
    }

    fn find_by_token(&self, token: &str) -> Result<Option<JwtAuthentication>, JwtStoreError> {
        let data = self
            .store
            .get(&self.token_to_authorization(token))
            .map_err(Self::store_error)?;
        data.as_deref().map(|value| self.parse(value)).transpose()
    }
}
