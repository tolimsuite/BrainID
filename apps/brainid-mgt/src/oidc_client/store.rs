use std::collections::{BTreeMap, HashMap, HashSet};
use std::sync::Mutex;

use async_trait::async_trait;
use brainid_core::security::session::StoredSession;
use brainid_core::security::session_termination::principal_index_key;
use chrono::{DateTime, Utc};
use redis::aio::ConnectionManager;
use serde::{Deserialize, Serialize};
use serde_json::Value;

use super::OidcClientError;

pub const MGT_SESSION_NAMESPACE: &str = "brainid:mgt:session";
pub const OIDC_SESSION_REGISTRY_PREFIX: &str = "brainid:oidc:client-session:mgt";
pub const OIDC_SESSION_TTL_SECONDS: i64 = 7 * 24 * 3600;
pub const DEFAULT_SESSION_MAX_INACTIVE_SECONDS: i64 = 18000;

const ENTRY_KEY_PREFIX: &str = "entry:";
const SID_INDEX_PREFIX: &str = "sid:";
const SUBJECT_INDEX_PREFIX: &str = "subject:";
const BRAINID_SECURITY_CONTEXT_ATTRIBUTE: &str = "BRAINID_SECURITY_CONTEXT";

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct OidcSessionEntry {
    pub session_id: String,
    #[serde(default)]
    pub authorities: BTreeMap<String, String>,
    #[serde(default)]
    pub subject: Option<String>,
    #[serde(default)]
    pub issuer: Option<String>,
    #[serde(default)]
    pub audience: Option<Vec<String>>,
    #[serde(default)]
    pub provider_session_id: Option<String>,
}

pub struct SessionToSave<'a> {
    pub creation_time: DateTime<Utc>,
    pub last_accessed_time: DateTime<Utc>,
    pub max_inactive_interval_seconds: i64,
    pub attributes: &'a BTreeMap<String, Value>,
    pub principal_username: Option<&'a str>,
}

#[async_trait]
pub trait OidcClientStore: Send + Sync {
    async fn load_session(
        &self,
        session_id: &str,
    ) -> Result<Option<StoredSession>, OidcClientError>;
    async fn save_session(
        &self,
        session_id: &str,
        session: &SessionToSave<'_>,
    ) -> Result<(), OidcClientError>;
    async fn save_session_with_device(
        &self,
        session_id: &str,
        session: &SessionToSave<'_>,
        _device_id: Option<&str>,
    ) -> Result<(), OidcClientError> {
        self.save_session(session_id, session).await
    }
    async fn delete_session(&self, session_id: &str) -> Result<(), OidcClientError>;
    async fn get_registry_entry(
        &self,
        session_id: &str,
    ) -> Result<Option<OidcSessionEntry>, OidcClientError>;
    async fn save_registry_entry(&self, entry: &OidcSessionEntry) -> Result<(), OidcClientError>;
    async fn remove_registry_entry(
        &self,
        session_id: &str,
    ) -> Result<Option<OidcSessionEntry>, OidcClientError>;
    async fn registry_entries_by_sid(
        &self,
        sid: &str,
    ) -> Result<Vec<OidcSessionEntry>, OidcClientError>;
    async fn registry_entries_by_subject(
        &self,
        subject: &str,
    ) -> Result<Vec<OidcSessionEntry>, OidcClientError>;
}

fn entry_key(session_id: &str) -> String {
    format!("{OIDC_SESSION_REGISTRY_PREFIX}:{ENTRY_KEY_PREFIX}{session_id}")
}

fn sid_index_key(sid: &str) -> String {
    format!("{OIDC_SESSION_REGISTRY_PREFIX}:{SID_INDEX_PREFIX}{sid}")
}

fn subject_index_key(subject: &str) -> String {
    format!("{OIDC_SESSION_REGISTRY_PREFIX}:{SUBJECT_INDEX_PREFIX}{subject}")
}

fn mgt_service_url() -> String {
    let server = brainid_core::context::ServerProperties::from_env();
    if server.mgt_public_base_url.trim().is_empty() {
        "http://localhost:1898".to_string()
    } else {
        server
            .mgt_public_base_url
            .trim()
            .trim_end_matches('/')
            .to_string()
    }
}

fn parse_session_username(session: &StoredSession) -> Option<String> {
    let raw = session.attributes.get(BRAINID_SECURITY_CONTEXT_ATTRIBUTE)?;
    let context = match raw {
        Value::String(text) => serde_json::from_str::<Value>(text).ok()?,
        other => other.clone(),
    };
    let authentication = context.get("authentication")?;
    let authentication = match authentication {
        Value::String(text) => serde_json::from_str::<Value>(text).ok()?,
        other => other.clone(),
    };
    authentication
        .get("principal")
        .and_then(|principal| principal.get("username"))
        .and_then(Value::as_str)
        .filter(|username| !username.trim().is_empty())
        .map(str::to_string)
}

#[derive(Clone)]
pub struct RedisOidcClientStore {
    redis: ConnectionManager,
}

impl RedisOidcClientStore {
    pub fn new(redis: ConnectionManager) -> Self {
        Self { redis }
    }

    async fn read_registry_entry(
        &self,
        session_id: &str,
    ) -> Result<Option<OidcSessionEntry>, OidcClientError> {
        let mut redis = self.redis.clone();
        let raw: Option<String> = redis::cmd("GET")
            .arg(entry_key(session_id))
            .query_async(&mut redis)
            .await?;
        let Some(raw) = raw else {
            return Ok(None);
        };
        match serde_json::from_str::<OidcSessionEntry>(&raw) {
            Ok(entry) => Ok(Some(entry)),
            Err(_) => {
                let _: i64 = redis::cmd("DEL")
                    .arg(entry_key(session_id))
                    .query_async(&mut redis)
                    .await?;
                Ok(None)
            }
        }
    }

    async fn registry_entries(&self, key: &str) -> Result<Vec<OidcSessionEntry>, OidcClientError> {
        let mut redis = self.redis.clone();
        let session_ids: Vec<String> = redis::cmd("SMEMBERS")
            .arg(key)
            .query_async(&mut redis)
            .await?;
        let mut entries = Vec::with_capacity(session_ids.len());
        for session_id in session_ids {
            if let Some(entry) = self.read_registry_entry(&session_id).await? {
                entries.push(entry);
            }
        }
        Ok(entries)
    }

    async fn remove_indexes(&self, entry: &OidcSessionEntry) -> Result<(), OidcClientError> {
        let mut redis = self.redis.clone();
        if let Some(sid) = entry
            .provider_session_id
            .as_deref()
            .filter(|value| !value.is_empty())
        {
            let _: i64 = redis::cmd("SREM")
                .arg(sid_index_key(sid))
                .arg(&entry.session_id)
                .query_async(&mut redis)
                .await?;
        }
        if let Some(subject) = entry.subject.as_deref().filter(|value| !value.is_empty()) {
            let _: i64 = redis::cmd("SREM")
                .arg(subject_index_key(subject))
                .arg(&entry.session_id)
                .query_async(&mut redis)
                .await?;
        }
        Ok(())
    }

    async fn delete_entry(&self, entry: &OidcSessionEntry) -> Result<(), OidcClientError> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("DEL")
            .arg(entry_key(&entry.session_id))
            .query_async(&mut redis)
            .await?;
        self.remove_indexes(entry).await
    }
}

#[async_trait]
impl OidcClientStore for RedisOidcClientStore {
    async fn load_session(
        &self,
        session_id: &str,
    ) -> Result<Option<StoredSession>, OidcClientError> {
        let mut redis = self.redis.clone();
        brainid_core::security::client_session::load_session(&mut redis, session_id, "mgt")
            .await
            .map_err(|error| OidcClientError::Internal(Box::new(error)))
    }

    async fn save_session(
        &self,
        session_id: &str,
        session: &SessionToSave<'_>,
    ) -> Result<(), OidcClientError> {
        let mut redis = self.redis.clone();
        let stored = StoredSession {
            id: session_id.to_string(),
            creation_time: session.creation_time,
            last_accessed_time: session.last_accessed_time,
            max_inactive_interval_seconds: session.max_inactive_interval_seconds,
            attributes: session.attributes.clone(),
        };
        let service_url = mgt_service_url();
        brainid_core::security::client_session::save_session(
            &mut redis,
            &stored,
            session.principal_username,
            "mgt",
            &service_url,
        )
        .await
        .map_err(|error| OidcClientError::Internal(Box::new(error)))
    }

    async fn save_session_with_device(
        &self,
        session_id: &str,
        session: &SessionToSave<'_>,
        device_id: Option<&str>,
    ) -> Result<(), OidcClientError> {
        let mut redis = self.redis.clone();
        let stored = StoredSession {
            id: session_id.to_string(),
            creation_time: session.creation_time,
            last_accessed_time: session.last_accessed_time,
            max_inactive_interval_seconds: session.max_inactive_interval_seconds,
            attributes: session.attributes.clone(),
        };
        let service_url = mgt_service_url();
        brainid_core::security::client_session::save_session_with_device(
            &mut redis,
            &stored,
            session.principal_username,
            "mgt",
            &service_url,
            device_id,
        )
        .await
        .map_err(|error| OidcClientError::Internal(Box::new(error)))
    }

    async fn delete_session(&self, session_id: &str) -> Result<(), OidcClientError> {
        let mut redis = self.redis.clone();
        let username =
            brainid_core::security::client_session::load_session(&mut redis, session_id, "mgt")
                .await
                .ok()
                .flatten()
                .and_then(|session| parse_session_username(&session))
                .unwrap_or_default();
        brainid_core::security::client_session::delete_session(&mut redis, session_id, &username)
            .await
            .map_err(|error| OidcClientError::Internal(Box::new(error)))
    }

    async fn get_registry_entry(
        &self,
        session_id: &str,
    ) -> Result<Option<OidcSessionEntry>, OidcClientError> {
        self.read_registry_entry(session_id).await
    }

    async fn save_registry_entry(&self, entry: &OidcSessionEntry) -> Result<(), OidcClientError> {
        let mut redis = self.redis.clone();
        if let Some(previous) = self.read_registry_entry(&entry.session_id).await? {
            self.remove_indexes(&previous).await?;
        }
        let payload = serde_json::to_string(entry)?;
        let _: String = redis::cmd("SET")
            .arg(entry_key(&entry.session_id))
            .arg(&payload)
            .arg("EX")
            .arg(OIDC_SESSION_TTL_SECONDS)
            .query_async(&mut redis)
            .await?;
        if let Some(sid) = entry
            .provider_session_id
            .as_deref()
            .filter(|value| !value.is_empty())
        {
            let key = sid_index_key(sid);
            let _: i64 = redis::cmd("SADD")
                .arg(&key)
                .arg(&entry.session_id)
                .query_async(&mut redis)
                .await?;
            let _: i64 = redis::cmd("EXPIRE")
                .arg(&key)
                .arg(OIDC_SESSION_TTL_SECONDS)
                .query_async(&mut redis)
                .await?;
        }
        if let Some(subject) = entry.subject.as_deref().filter(|value| !value.is_empty()) {
            let key = subject_index_key(subject);
            let _: i64 = redis::cmd("SADD")
                .arg(&key)
                .arg(&entry.session_id)
                .query_async(&mut redis)
                .await?;
            let _: i64 = redis::cmd("EXPIRE")
                .arg(&key)
                .arg(OIDC_SESSION_TTL_SECONDS)
                .query_async(&mut redis)
                .await?;
        }
        Ok(())
    }

    async fn remove_registry_entry(
        &self,
        session_id: &str,
    ) -> Result<Option<OidcSessionEntry>, OidcClientError> {
        let Some(entry) = self.read_registry_entry(session_id).await? else {
            return Ok(None);
        };
        self.delete_entry(&entry).await?;
        Ok(Some(entry))
    }

    async fn registry_entries_by_sid(
        &self,
        sid: &str,
    ) -> Result<Vec<OidcSessionEntry>, OidcClientError> {
        self.registry_entries(&sid_index_key(sid)).await
    }

    async fn registry_entries_by_subject(
        &self,
        subject: &str,
    ) -> Result<Vec<OidcSessionEntry>, OidcClientError> {
        self.registry_entries(&subject_index_key(subject)).await
    }
}

#[derive(Default)]
struct MemoryState {
    sessions: HashMap<String, StoredSession>,
    session_indexes: HashMap<String, HashSet<String>>,
    registry: HashMap<String, OidcSessionEntry>,
    sid_indexes: HashMap<String, HashSet<String>>,
    subject_indexes: HashMap<String, HashSet<String>>,
}

#[derive(Default)]
pub struct MemoryOidcClientStore {
    state: Mutex<MemoryState>,
}

impl MemoryOidcClientStore {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn saved_session(&self, session_id: &str) -> Option<StoredSession> {
        self.state.lock().unwrap().sessions.get(session_id).cloned()
    }

    pub fn registry_entry(&self, session_id: &str) -> Option<OidcSessionEntry> {
        self.state.lock().unwrap().registry.get(session_id).cloned()
    }

    pub fn index_members(&self, username: &str) -> Vec<String> {
        self.state
            .lock()
            .unwrap()
            .session_indexes
            .get(&principal_index_key(MGT_SESSION_NAMESPACE, username))
            .map(|members| members.iter().cloned().collect())
            .unwrap_or_default()
    }

    pub fn session_count(&self) -> usize {
        self.state.lock().unwrap().sessions.len()
    }
}

impl MemoryState {
    fn remove_session_indexes(&mut self, session_id: &str) {
        for members in self.session_indexes.values_mut() {
            members.remove(session_id);
        }
    }

    fn remove_registry_indexes(&mut self, entry: &OidcSessionEntry) {
        if let Some(sid) = entry.provider_session_id.as_deref()
            && let Some(members) = self.sid_indexes.get_mut(sid)
        {
            members.remove(&entry.session_id);
        }
        if let Some(subject) = entry.subject.as_deref()
            && let Some(members) = self.subject_indexes.get_mut(subject)
        {
            members.remove(&entry.session_id);
        }
    }

    fn remove_registry(&mut self, session_id: &str) -> Option<OidcSessionEntry> {
        let entry = self.registry.remove(session_id)?;
        self.remove_registry_indexes(&entry);
        Some(entry)
    }
}

#[async_trait]
impl OidcClientStore for MemoryOidcClientStore {
    async fn load_session(
        &self,
        session_id: &str,
    ) -> Result<Option<StoredSession>, OidcClientError> {
        let state = self.state.lock().unwrap();
        let Some(session) = state.sessions.get(session_id) else {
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
    ) -> Result<(), OidcClientError> {
        let mut state = self.state.lock().unwrap();
        state.remove_session_indexes(session_id);
        let stored = StoredSession {
            id: session_id.to_string(),
            creation_time: session.creation_time,
            last_accessed_time: session.last_accessed_time,
            max_inactive_interval_seconds: session.max_inactive_interval_seconds,
            attributes: session.attributes.clone(),
        };
        state.sessions.insert(session_id.to_string(), stored);
        if let Some(username) = session
            .principal_username
            .filter(|value| !value.trim().is_empty())
        {
            state
                .session_indexes
                .entry(principal_index_key(MGT_SESSION_NAMESPACE, username))
                .or_default()
                .insert(session_id.to_string());
        }
        Ok(())
    }

    async fn delete_session(&self, session_id: &str) -> Result<(), OidcClientError> {
        let mut state = self.state.lock().unwrap();
        state.sessions.remove(session_id);
        state.remove_session_indexes(session_id);
        Ok(())
    }

    async fn get_registry_entry(
        &self,
        session_id: &str,
    ) -> Result<Option<OidcSessionEntry>, OidcClientError> {
        Ok(self.state.lock().unwrap().registry.get(session_id).cloned())
    }

    async fn save_registry_entry(&self, entry: &OidcSessionEntry) -> Result<(), OidcClientError> {
        let mut state = self.state.lock().unwrap();
        if let Some(previous) = state.registry.get(&entry.session_id).cloned() {
            state.remove_registry_indexes(&previous);
        }
        state
            .registry
            .insert(entry.session_id.clone(), entry.clone());
        if let Some(sid) = entry.provider_session_id.as_deref()
            && !sid.is_empty()
        {
            state
                .sid_indexes
                .entry(sid.to_string())
                .or_default()
                .insert(entry.session_id.clone());
        }
        if let Some(subject) = entry.subject.as_deref()
            && !subject.is_empty()
        {
            state
                .subject_indexes
                .entry(subject.to_string())
                .or_default()
                .insert(entry.session_id.clone());
        }
        Ok(())
    }

    async fn remove_registry_entry(
        &self,
        session_id: &str,
    ) -> Result<Option<OidcSessionEntry>, OidcClientError> {
        Ok(self.state.lock().unwrap().remove_registry(session_id))
    }

    async fn registry_entries_by_sid(
        &self,
        sid: &str,
    ) -> Result<Vec<OidcSessionEntry>, OidcClientError> {
        let state = self.state.lock().unwrap();
        Ok(state
            .sid_indexes
            .get(sid)
            .into_iter()
            .flat_map(|members| members.iter())
            .filter_map(|session_id| state.registry.get(session_id).cloned())
            .collect())
    }

    async fn registry_entries_by_subject(
        &self,
        subject: &str,
    ) -> Result<Vec<OidcSessionEntry>, OidcClientError> {
        let state = self.state.lock().unwrap();
        Ok(state
            .subject_indexes
            .get(subject)
            .into_iter()
            .flat_map(|members| members.iter())
            .filter_map(|session_id| state.registry.get(session_id).cloned())
            .collect())
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_bd_token::session::SessionStore;

    #[tokio::test]
    async fn redis_store_persists_mgt_sso_client_sessions_and_rejects_other_services() {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return;
        };
        let client = redis::Client::open(url).expect("redis url");
        let connection = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection");
        let store = RedisOidcClientStore::new(connection.clone());
        let session_id = uuid::Uuid::new_v4().to_string();
        let login_id = format!("mgt-login-{}", uuid::Uuid::new_v4());
        let username = format!("mgt-user-{}", uuid::Uuid::new_v4());
        let now = Utc::now();
        let context = serde_json::json!({
            "authentication": {
                "authenticated": true,
                "principal": {
                    "id": login_id,
                    "username": username,
                    "userType": "admin"
                },
                "details": {
                    "authenticationTime": "2026-12-25 12:00:00"
                }
            }
        });
        let attributes =
            BTreeMap::from([(BRAINID_SECURITY_CONTEXT_ATTRIBUTE.to_string(), context)]);
        let session = SessionToSave {
            creation_time: now,
            last_accessed_time: now,
            max_inactive_interval_seconds: 3600,
            attributes: &attributes,
            principal_username: Some(&username),
        };
        store
            .save_session(&session_id, &session)
            .await
            .expect("save session");
        let loaded = store
            .load_session(&session_id)
            .await
            .expect("load session")
            .expect("stored session");
        assert_eq!(loaded.id, session_id);
        assert!(
            loaded
                .attributes
                .contains_key(BRAINID_SECURITY_CONTEXT_ATTRIBUTE)
        );
        let mut redis = connection.clone();
        let ids = brainid_core::security::client_session::load_session_ids_for_username(
            &mut redis, &username, "mgt",
        )
        .await
        .expect("mgt session ids");
        assert!(ids.contains(&session_id));
        let scanned =
            brainid_core::security::client_session::scan_service_session_ids(&mut redis, "mgt")
                .await
                .expect("scan mgt sessions");
        assert!(scanned.contains(&session_id));
        let scanned_uc =
            brainid_core::security::client_session::scan_service_session_ids(&mut redis, "uc")
                .await
                .expect("scan uc sessions");
        assert!(!scanned_uc.contains(&session_id));
        assert!(
            brainid_core::security::client_session::load_session(&mut redis, &session_id, "uc")
                .await
                .expect("cross-service load")
                .is_none()
        );
        let client_store = SessionStore::from_redis_for_login_type_with_timeout(
            connection.clone(),
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
            3600,
        );
        let info = client_store
            .manager()
            .get_token_info(&brainid_bd_token::core::TokenValue::new(&session_id))
            .await
            .expect("token info");
        assert_eq!(info.login_id.as_ref(), login_id.as_str());
        assert_eq!(info.login_type.as_ref(), "sso_client");
        let extra = info.extra_data.as_ref().expect("extra data");
        assert_eq!(extra.get("service").and_then(Value::as_str), Some("mgt"));
        assert!(extra.get("service_url").and_then(Value::as_str).is_some());
        store
            .delete_session(&session_id)
            .await
            .expect("delete session");
        assert!(
            store
                .load_session(&session_id)
                .await
                .expect("load after delete")
                .is_none()
        );
        assert!(!client_store.is_logged_in(&session_id).await);
        let ids = brainid_core::security::client_session::load_session_ids_for_username(
            &mut redis, &username, "mgt",
        )
        .await
        .expect("mgt session ids after delete");
        assert!(ids.is_empty());
    }
}
