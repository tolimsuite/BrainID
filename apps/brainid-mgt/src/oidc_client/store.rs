use std::collections::{BTreeMap, HashMap, HashSet};
use std::sync::Mutex;

use async_trait::async_trait;
use brainid_core::security::session::StoredSession;
use brainid_core::security::session_termination::{
    principal_index_key, principal_index_member, session_key,
};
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
        let raw: BTreeMap<String, String> = redis::cmd("HGETALL")
            .arg(session_key(MGT_SESSION_NAMESPACE, session_id))
            .query_async(&mut redis)
            .await?;
        if raw.is_empty() {
            return Ok(None);
        }
        let entries: BTreeMap<String, Value> = raw
            .into_iter()
            .map(|(key, value)| {
                let parsed = serde_json::from_str(&value).unwrap_or(Value::String(value));
                (key, parsed)
            })
            .collect();
        let Some(session) = StoredSession::from_redis_hash(session_id, &entries) else {
            return Ok(None);
        };
        if session.is_expired_at(Utc::now()) {
            return Ok(None);
        }
        Ok(Some(session))
    }

    async fn save_session(
        &self,
        session_id: &str,
        session: &SessionToSave<'_>,
    ) -> Result<(), OidcClientError> {
        let mut redis = self.redis.clone();
        let key = session_key(MGT_SESSION_NAMESPACE, session_id);
        let _: i64 = redis::cmd("DEL").arg(&key).query_async(&mut redis).await?;
        let mut write = redis::cmd("HSET");
        write.arg(&key);
        write
            .arg("creationTime")
            .arg(session.creation_time.timestamp_millis());
        write
            .arg("lastAccessedTime")
            .arg(session.last_accessed_time.timestamp_millis());
        write
            .arg("maxInactiveInterval")
            .arg(session.max_inactive_interval_seconds);
        for (name, value) in session.attributes {
            write
                .arg(format!("sessionAttr:{name}"))
                .arg(value.to_string());
        }
        let _: i64 = write.query_async(&mut redis).await?;
        let ttl = session.max_inactive_interval_seconds.max(1);
        let _: i64 = redis::cmd("EXPIRE")
            .arg(&key)
            .arg(ttl)
            .query_async(&mut redis)
            .await?;
        if let Some(username) = session
            .principal_username
            .filter(|value| !value.trim().is_empty())
        {
            let index_key = principal_index_key(MGT_SESSION_NAMESPACE, username);
            let _: i64 = redis::cmd("SADD")
                .arg(&index_key)
                .arg(principal_index_member(session_id))
                .query_async(&mut redis)
                .await?;
            let _: i64 = redis::cmd("EXPIRE")
                .arg(&index_key)
                .arg(ttl)
                .query_async(&mut redis)
                .await?;
        }
        Ok(())
    }

    async fn delete_session(&self, session_id: &str) -> Result<(), OidcClientError> {
        let mut redis = self.redis.clone();
        if let Some(session) = self.load_session(session_id).await?
            && let Some(username) = parse_session_username(&session)
        {
            let _: i64 = redis::cmd("SREM")
                .arg(principal_index_key(MGT_SESSION_NAMESPACE, &username))
                .arg(principal_index_member(session_id))
                .query_async(&mut redis)
                .await?;
        }
        let _: i64 = redis::cmd("DEL")
            .arg(session_key(MGT_SESSION_NAMESPACE, session_id))
            .query_async(&mut redis)
            .await?;
        Ok(())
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
