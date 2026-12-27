use std::collections::BTreeMap;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_bd_token::session::SessionStore;
use brainid_core::security::session::StoredSession;
use chrono::{DateTime, Utc};
use redis::aio::ConnectionManager;
use serde_json::Value;

use crate::error::ApiError;

pub const DEFAULT_SESSION_MAX_INACTIVE_SECONDS: i64 = 18000;

pub const SESSION_AUTHENTICATION_ATTRIBUTE: &str = "brainid.auth.authentication";
const SAVED_REDIRECT_ATTRIBUTE: &str = "BRAINID_SECURITY_SAVED_REDIRECT";
const EXPIRED_SESSION_ATTRIBUTE: &str = "brainid.session.expired";

pub struct SessionToSave<'a> {
    pub creation_time: DateTime<Utc>,
    pub last_accessed_time: DateTime<Utc>,
    pub max_inactive_interval_seconds: i64,
    pub attributes: &'a BTreeMap<String, Value>,
    pub principal_username: Option<&'a str>,
}

#[async_trait]
pub trait OidcClientStore: Send + Sync {
    async fn load_session(&self, session_id: &str) -> Result<Option<StoredSession>, ApiError>;
    async fn save_session(
        &self,
        session_id: &str,
        session: &SessionToSave<'_>,
    ) -> Result<(), ApiError>;
    async fn delete_session(&self, session_id: &str) -> Result<(), ApiError>;
    async fn touch_session(&self, session_id: &str, username: &str) -> Result<(), ApiError>;
}

#[derive(Clone)]
pub struct OidcClientState {
    pub store: Arc<dyn OidcClientStore>,
}

impl OidcClientState {
    pub fn new(store: Arc<dyn OidcClientStore>) -> Self {
        Self { store }
    }
}

fn is_expired_marker(value: &Value) -> bool {
    match value {
        Value::Bool(flag) => *flag,
        Value::String(text) => text == "true" || text == "\"true\"",
        _ => false,
    }
}

fn timestamp(value: Option<&Value>) -> Option<DateTime<Utc>> {
    value
        .and_then(Value::as_str)
        .and_then(|text| DateTime::parse_from_rfc3339(text).ok())
        .map(|parsed| parsed.with_timezone(&Utc))
}

#[derive(Clone)]
pub struct RedisOidcClientStore {
    redis: ConnectionManager,
}

impl RedisOidcClientStore {
    pub fn new(redis: ConnectionManager) -> Self {
        Self { redis }
    }

    fn store(&self) -> SessionStore {
        SessionStore::from_redis(self.redis.clone())
    }
}

#[async_trait]
impl OidcClientStore for RedisOidcClientStore {
    async fn load_session(&self, session_id: &str) -> Result<Option<StoredSession>, ApiError> {
        let store = self.store();
        let expired = store
            .get_attribute(session_id, EXPIRED_SESSION_ATTRIBUTE)
            .await?;
        if expired.as_ref().is_some_and(is_expired_marker) {
            return Ok(None);
        }
        let authentication = store
            .get_attribute(session_id, SESSION_AUTHENTICATION_ATTRIBUTE)
            .await?;
        if authentication
            .as_ref()
            .and_then(|value| value.get("authenticated"))
            .and_then(Value::as_bool)
            == Some(true)
            && !store.is_logged_in(session_id).await
        {
            return Ok(None);
        }
        let saved_redirect = store
            .get_attribute(session_id, SAVED_REDIRECT_ATTRIBUTE)
            .await?;
        let mut attributes = BTreeMap::new();
        if let Some(value) = authentication {
            attributes.insert(SESSION_AUTHENTICATION_ATTRIBUTE.to_string(), value);
        }
        if let Some(value) = saved_redirect {
            attributes.insert(SAVED_REDIRECT_ATTRIBUTE.to_string(), value);
        }
        if attributes.is_empty() {
            return Ok(None);
        }
        let authentication = attributes.get(SESSION_AUTHENTICATION_ATTRIBUTE);
        let now = Utc::now();
        let creation_time =
            timestamp(authentication.and_then(|value| value.get("authenticationTime")))
                .unwrap_or(now);
        let last_accessed_time =
            timestamp(authentication.and_then(|value| value.get("lastAccessTime"))).unwrap_or(now);
        Ok(Some(StoredSession {
            id: session_id.to_string(),
            creation_time,
            last_accessed_time,
            max_inactive_interval_seconds: store.timeout_seconds(),
            attributes,
        }))
    }

    async fn save_session(
        &self,
        session_id: &str,
        session: &SessionToSave<'_>,
    ) -> Result<(), ApiError> {
        let store = self.store();
        for (name, value) in session.attributes {
            store.set_attribute(session_id, name, value.clone()).await?;
        }
        Ok(())
    }

    async fn delete_session(&self, session_id: &str) -> Result<(), ApiError> {
        self.store().delete_session(session_id).await?;
        Ok(())
    }

    async fn touch_session(&self, session_id: &str, _username: &str) -> Result<(), ApiError> {
        self.store().touch_last_access(session_id).await?;
        Ok(())
    }
}

#[cfg(test)]
pub struct MemoryOidcClientStore {
    sessions: std::sync::Mutex<std::collections::HashMap<String, StoredSession>>,
}

#[cfg(test)]
impl MemoryOidcClientStore {
    pub fn new() -> Self {
        Self {
            sessions: std::sync::Mutex::new(std::collections::HashMap::new()),
        }
    }

    pub fn session_count(&self) -> usize {
        self.sessions.lock().unwrap().len()
    }

    pub fn insert_session(&self, session: StoredSession) {
        self.sessions
            .lock()
            .unwrap()
            .insert(session.id.clone(), session);
    }
}

#[cfg(test)]
impl Default for MemoryOidcClientStore {
    fn default() -> Self {
        Self::new()
    }
}

#[cfg(test)]
#[async_trait]
impl OidcClientStore for MemoryOidcClientStore {
    async fn load_session(&self, session_id: &str) -> Result<Option<StoredSession>, ApiError> {
        let state = self.sessions.lock().unwrap();
        let Some(session) = state.get(session_id) else {
            return Ok(None);
        };
        if session.is_expired_at(Utc::now()) {
            return Ok(None);
        }
        Ok(Some(session.clone()))
    }

    async fn save_session(
        &self,
        session_id: &str,
        session: &SessionToSave<'_>,
    ) -> Result<(), ApiError> {
        self.sessions.lock().unwrap().insert(
            session_id.to_string(),
            StoredSession {
                id: session_id.to_string(),
                creation_time: session.creation_time,
                last_accessed_time: session.last_accessed_time,
                max_inactive_interval_seconds: session.max_inactive_interval_seconds,
                attributes: session.attributes.clone(),
            },
        );
        Ok(())
    }

    async fn delete_session(&self, session_id: &str) -> Result<(), ApiError> {
        self.sessions.lock().unwrap().remove(session_id);
        Ok(())
    }

    async fn touch_session(&self, session_id: &str, _username: &str) -> Result<(), ApiError> {
        if let Some(session) = self.sessions.lock().unwrap().get_mut(session_id) {
            session.last_accessed_time = Utc::now();
        }
        Ok(())
    }
}
