use std::collections::{BTreeMap, HashSet};

use async_trait::async_trait;
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_support::i18n::Messages;
use chrono::{DateTime, Utc};
use serde_json::Value;
use tracing::error;

use crate::error::CoreError;
use crate::security::session::{ATTRIBUTE_PREFIX, PRINCIPAL_NAME_INDEX_NAME, StoredSession};

pub const AUTHENTICATION_ATTRIBUTE: &str = "brainid.auth.authentication";
const BRAINID_SECURITY_CONTEXT_ATTRIBUTE: &str = "BRAINID_SECURITY_CONTEXT";

pub trait SessionRevokedNotifier: Send + Sync {
    fn publish_session_revoked(&self, session_id: &str) -> Result<(), CoreError>;
}

pub fn hash_session_id(session_id: &str) -> String {
    let bytes: Vec<u8> = session_id
        .chars()
        .map(|character| {
            if character.is_ascii() {
                character as u8
            } else {
                b'?'
            }
        })
        .collect();
    URL_SAFE_NO_PAD.encode(brainid_support::crypto::sha256(&bytes))
}

pub fn notify_session_revoked(notifier: Option<&dyn SessionRevokedNotifier>, session_id: &str) {
    let Some(notifier) = notifier else {
        return;
    };
    if let Err(error) = notifier.publish_session_revoked(session_id) {
        error!(
            error = %error,
            "{}",
            Messages::get0("log.auth.oidc.session_revoked_publish_failed")
        );
    }
}

fn redis_error(error: redis::RedisError) -> CoreError {
    CoreError::dependency(error)
}

pub fn session_key(namespace: &str, session_id: &str) -> String {
    format!("{namespace}:sessions:{session_id}")
}

pub fn session_expires_key(namespace: &str, session_id: &str) -> String {
    format!("{namespace}:sessions:expires:{session_id}")
}

pub fn principal_index_key(namespace: &str, username: &str) -> String {
    format!("{namespace}:index:{PRINCIPAL_NAME_INDEX_NAME}:{username}")
}

pub fn principal_index_member(session_id: &str) -> String {
    Value::String(session_id.to_string()).to_string()
}

pub fn decode_principal_index_member(member: &str) -> String {
    serde_json::from_str::<String>(member).unwrap_or_else(|_| member.to_string())
}

#[async_trait]
pub trait SessionNamespaceStore: Send + Sync {
    async fn set_members(&self, key: &str) -> Result<Vec<String>, CoreError>;
    async fn key_type(&self, key: &str) -> Result<Option<String>, CoreError>;
    async fn hash_get_all(&self, key: &str) -> Result<BTreeMap<String, String>, CoreError>;
    async fn string_get(&self, key: &str) -> Result<Option<String>, CoreError>;
    async fn delete_key(&self, key: &str) -> Result<(), CoreError>;
    async fn set_remove(&self, key: &str, member: &str) -> Result<(), CoreError>;
    async fn session_ids(&self, namespace: &str) -> Result<Vec<String>, CoreError>;
}

#[derive(Clone)]
pub struct RedisSessionNamespaceStore {
    redis: redis::aio::ConnectionManager,
}

impl RedisSessionNamespaceStore {
    pub fn new(redis: redis::aio::ConnectionManager) -> Self {
        Self { redis }
    }
}

#[async_trait]
impl SessionNamespaceStore for RedisSessionNamespaceStore {
    async fn set_members(&self, key: &str) -> Result<Vec<String>, CoreError> {
        let mut redis = self.redis.clone();
        redis::cmd("SMEMBERS")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(redis_error)
    }

    async fn key_type(&self, key: &str) -> Result<Option<String>, CoreError> {
        let mut redis = self.redis.clone();
        let kind: String = redis::cmd("TYPE")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(redis_error)?;
        Ok((kind != "none").then_some(kind))
    }

    async fn hash_get_all(&self, key: &str) -> Result<BTreeMap<String, String>, CoreError> {
        let mut redis = self.redis.clone();
        redis::cmd("HGETALL")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(redis_error)
    }

    async fn string_get(&self, key: &str) -> Result<Option<String>, CoreError> {
        let mut redis = self.redis.clone();
        redis::cmd("GET")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(redis_error)
    }

    async fn delete_key(&self, key: &str) -> Result<(), CoreError> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("DEL")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(redis_error)?;
        Ok(())
    }

    async fn set_remove(&self, key: &str, member: &str) -> Result<(), CoreError> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("SREM")
            .arg(key)
            .arg(member)
            .query_async(&mut redis)
            .await
            .map_err(redis_error)?;
        Ok(())
    }

    async fn session_ids(&self, namespace: &str) -> Result<Vec<String>, CoreError> {
        let mut redis = self.redis.clone();
        let prefix = format!("{namespace}:sessions:");
        let mut cursor = "0".to_string();
        let mut ids = Vec::new();
        loop {
            let (next, keys): (String, Vec<String>) = redis::cmd("SCAN")
                .arg(&cursor)
                .arg("MATCH")
                .arg(format!("{prefix}*"))
                .arg("COUNT")
                .arg(200)
                .query_async(&mut redis)
                .await
                .map_err(redis_error)?;
            for key in keys {
                let Some(rest) = key.strip_prefix(&prefix) else {
                    continue;
                };
                if rest.is_empty() || rest.starts_with("expires:") {
                    continue;
                }
                ids.push(rest.to_string());
            }
            if next == "0" || next.is_empty() {
                break;
            }
            cursor = next;
        }
        Ok(ids)
    }
}

fn parse_security_context(raw: &str) -> Option<Value> {
    let value: Value = serde_json::from_str(raw).ok()?;
    match value {
        Value::String(inner) => serde_json::from_str(&inner).ok(),
        other => Some(other),
    }
}

fn context_username(raw: &str) -> Option<String> {
    parse_security_context(raw)?
        .get("authentication")?
        .get("principal")?
        .get("username")?
        .as_str()
        .map(str::to_string)
}

pub fn session_username(entries: &BTreeMap<String, String>) -> Option<String> {
    entries
        .get(&format!(
            "{ATTRIBUTE_PREFIX}{BRAINID_SECURITY_CONTEXT_ATTRIBUTE}"
        ))
        .and_then(|raw| context_username(raw))
}

fn document_username(document: &Value) -> Option<String> {
    let authentication = document.get("attributes")?.get(AUTHENTICATION_ATTRIBUTE)?;
    if authentication.get("authenticated").and_then(Value::as_bool) != Some(true) {
        return None;
    }
    authentication.get("username")?.as_str().map(str::to_string)
}

fn hash_entries(values: &BTreeMap<String, String>) -> BTreeMap<String, Value> {
    values
        .iter()
        .map(|(name, value)| (name.clone(), Value::String(value.clone())))
        .collect()
}

async fn session_is_active<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    namespace: &str,
    session_id: &str,
    now: DateTime<Utc>,
) -> Result<bool, CoreError> {
    let key = session_key(namespace, session_id);
    match store.key_type(&key).await?.as_deref() {
        Some("hash") => {
            let entries = store.hash_get_all(&key).await?;
            Ok(
                StoredSession::from_redis_hash(session_id, &hash_entries(&entries))
                    .is_some_and(|session| !session.is_expired_at(now)),
            )
        }
        Some("string") => Ok(store.string_get(&key).await?.is_some()),
        _ => Ok(false),
    }
}

async fn authenticated_session_username<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    namespace: &str,
    session_id: &str,
    now: DateTime<Utc>,
) -> Result<Option<String>, CoreError> {
    let key = session_key(namespace, session_id);
    match store.key_type(&key).await?.as_deref() {
        Some("hash") => {
            let entries = store.hash_get_all(&key).await?;
            let Some(session) = StoredSession::from_redis_hash(session_id, &hash_entries(&entries))
            else {
                return Ok(None);
            };
            if session.is_expired_at(now) {
                return Ok(None);
            }
            Ok(session_username(&entries))
        }
        Some("string") => {
            let Some(raw) = store.string_get(&key).await? else {
                return Ok(None);
            };
            let Ok(document) = serde_json::from_str::<Value>(&raw) else {
                return Ok(None);
            };
            Ok(document_username(&document))
        }
        _ => Ok(None),
    }
}

pub async fn find_indexed_sessions_for_username<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    namespace: &str,
    username: &str,
    now: DateTime<Utc>,
) -> Result<Vec<String>, CoreError> {
    if username.trim().is_empty() {
        return Ok(Vec::new());
    }
    let index_key = principal_index_key(namespace, username);
    let mut seen = HashSet::new();
    let mut sessions = Vec::new();
    for member in store.set_members(&index_key).await? {
        let session_id = decode_principal_index_member(&member);
        if session_id.is_empty() || !seen.insert(session_id.clone()) {
            continue;
        }
        if session_is_active(store, namespace, &session_id, now).await? {
            sessions.push(session_id);
        }
    }
    Ok(sessions)
}

pub async fn find_sessions_for_username<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    namespace: &str,
    username: &str,
    now: DateTime<Utc>,
) -> Result<Vec<String>, CoreError> {
    let mut sessions = find_indexed_sessions_for_username(store, namespace, username, now).await?;
    if username.trim().is_empty() {
        return Ok(sessions);
    }
    let mut seen: HashSet<String> = sessions.iter().cloned().collect();
    for session_id in store.session_ids(namespace).await? {
        if session_id.is_empty() || !seen.insert(session_id.clone()) {
            continue;
        }
        if authenticated_session_username(store, namespace, &session_id, now)
            .await?
            .as_deref()
            == Some(username)
        {
            sessions.push(session_id);
        }
    }
    Ok(sessions)
}

pub async fn expire_session<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    namespace: &str,
    username: &str,
    session_id: &str,
) -> Result<(), CoreError> {
    expire_session_with_notifier(store, namespace, username, session_id, None).await
}

pub async fn expire_session_with_notifier<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    namespace: &str,
    username: &str,
    session_id: &str,
    notifier: Option<&dyn SessionRevokedNotifier>,
) -> Result<(), CoreError> {
    store
        .delete_key(&session_key(namespace, session_id))
        .await?;
    store
        .delete_key(&session_expires_key(namespace, session_id))
        .await?;
    let index_key = principal_index_key(namespace, username);
    store
        .set_remove(&index_key, &principal_index_member(session_id))
        .await?;
    store.set_remove(&index_key, session_id).await?;
    notify_session_revoked(notifier, session_id);
    Ok(())
}

pub async fn terminate_indexed_sessions_for_username<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    namespace: &str,
    username: &str,
    now: DateTime<Utc>,
) -> Result<usize, CoreError> {
    terminate_indexed_sessions_for_username_with_notifier(store, namespace, username, now, None)
        .await
}

pub async fn terminate_indexed_sessions_for_username_with_notifier<
    S: SessionNamespaceStore + ?Sized,
>(
    store: &S,
    namespace: &str,
    username: &str,
    now: DateTime<Utc>,
    notifier: Option<&dyn SessionRevokedNotifier>,
) -> Result<usize, CoreError> {
    let sessions = find_indexed_sessions_for_username(store, namespace, username, now).await?;
    for session_id in &sessions {
        expire_session_with_notifier(store, namespace, username, session_id, notifier).await?;
    }
    Ok(sessions.len())
}

pub async fn terminate_sessions_for_username<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    namespace: &str,
    username: &str,
    now: DateTime<Utc>,
) -> Result<usize, CoreError> {
    terminate_sessions_for_username_with_notifier(store, namespace, username, now, None).await
}

pub async fn terminate_sessions_for_username_with_notifier<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    namespace: &str,
    username: &str,
    now: DateTime<Utc>,
    notifier: Option<&dyn SessionRevokedNotifier>,
) -> Result<usize, CoreError> {
    let sessions = find_sessions_for_username(store, namespace, username, now).await?;
    for session_id in &sessions {
        expire_session_with_notifier(store, namespace, username, session_id, notifier).await?;
    }
    Ok(sessions.len())
}

pub async fn expire_all_sessions_except<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    namespace: &str,
    kept_session_id: &str,
    now: DateTime<Utc>,
) -> Result<usize, CoreError> {
    expire_all_sessions_except_with_notifier(store, namespace, kept_session_id, now, None).await
}

pub async fn expire_all_sessions_except_with_notifier<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    namespace: &str,
    kept_session_id: &str,
    now: DateTime<Utc>,
    notifier: Option<&dyn SessionRevokedNotifier>,
) -> Result<usize, CoreError> {
    let mut expired = 0;
    for session_id in store.session_ids(namespace).await? {
        if session_id == kept_session_id {
            continue;
        }
        let Some(username) =
            authenticated_session_username(store, namespace, &session_id, now).await?
        else {
            continue;
        };
        expire_session_with_notifier(store, namespace, &username, &session_id, notifier).await?;
        expired += 1;
    }
    Ok(expired)
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use chrono::TimeDelta;
    use serde_json::json;

    use super::*;

    const NAMESPACE: &str = "brainid:auth:session";

    fn now() -> DateTime<Utc> {
        DateTime::from_timestamp_millis(1_800_000_000_000).unwrap()
    }

    #[derive(Default)]
    struct MemoryStore {
        sets: Mutex<HashMap<String, Vec<String>>>,
        hashes: Mutex<HashMap<String, BTreeMap<String, String>>>,
        strings: Mutex<HashMap<String, String>>,
        deleted: Mutex<Vec<String>>,
    }

    impl MemoryStore {
        fn insert_hash(&self, session_id: &str, entries: BTreeMap<String, String>) {
            self.hashes
                .lock()
                .unwrap()
                .insert(session_key(NAMESPACE, session_id), entries);
        }

        fn insert_string(&self, session_id: &str, document: String) {
            self.strings
                .lock()
                .unwrap()
                .insert(session_key(NAMESPACE, session_id), document);
        }

        fn set_index(&self, username: &str, members: &[&str]) {
            self.sets.lock().unwrap().insert(
                principal_index_key(NAMESPACE, username),
                members.iter().map(|member| member.to_string()).collect(),
            );
        }

        fn index_members(&self, username: &str) -> Vec<String> {
            self.sets
                .lock()
                .unwrap()
                .get(&principal_index_key(NAMESPACE, username))
                .cloned()
                .unwrap_or_default()
        }

        fn session_exists(&self, session_id: &str) -> bool {
            let key = session_key(NAMESPACE, session_id);
            self.hashes.lock().unwrap().contains_key(&key)
                || self.strings.lock().unwrap().contains_key(&key)
        }
    }

    #[async_trait]
    impl SessionNamespaceStore for MemoryStore {
        async fn set_members(&self, key: &str) -> Result<Vec<String>, CoreError> {
            Ok(self
                .sets
                .lock()
                .unwrap()
                .get(key)
                .cloned()
                .unwrap_or_default())
        }

        async fn key_type(&self, key: &str) -> Result<Option<String>, CoreError> {
            if self.hashes.lock().unwrap().contains_key(key) {
                return Ok(Some("hash".to_string()));
            }
            if self.strings.lock().unwrap().contains_key(key) {
                return Ok(Some("string".to_string()));
            }
            Ok(None)
        }

        async fn hash_get_all(&self, key: &str) -> Result<BTreeMap<String, String>, CoreError> {
            Ok(self
                .hashes
                .lock()
                .unwrap()
                .get(key)
                .cloned()
                .unwrap_or_default())
        }

        async fn string_get(&self, key: &str) -> Result<Option<String>, CoreError> {
            Ok(self.strings.lock().unwrap().get(key).cloned())
        }

        async fn delete_key(&self, key: &str) -> Result<(), CoreError> {
            self.deleted.lock().unwrap().push(key.to_string());
            self.hashes.lock().unwrap().remove(key);
            self.strings.lock().unwrap().remove(key);
            Ok(())
        }

        async fn set_remove(&self, key: &str, member: &str) -> Result<(), CoreError> {
            if let Some(members) = self.sets.lock().unwrap().get_mut(key) {
                members.retain(|value| value != member);
            }
            Ok(())
        }

        async fn session_ids(&self, namespace: &str) -> Result<Vec<String>, CoreError> {
            let prefix = format!("{namespace}:sessions:");
            let mut ids: Vec<String> = self
                .hashes
                .lock()
                .unwrap()
                .keys()
                .chain(self.strings.lock().unwrap().keys())
                .filter_map(|key| key.strip_prefix(&prefix).map(str::to_string))
                .filter(|rest| !rest.is_empty() && !rest.starts_with("expires:"))
                .collect();
            ids.sort();
            ids.dedup();
            Ok(ids)
        }
    }

    fn session_hash(
        username: &str,
        last_accessed_millis: i64,
        interval: i64,
    ) -> BTreeMap<String, String> {
        BTreeMap::from([
            (
                "sessionAttr:BRAINID_SECURITY_CONTEXT".to_string(),
                json!({
                    "authentication": {
                        "principal": {"username": username}
                    }
                })
                .to_string(),
            ),
            (
                "lastAccessedTime".to_string(),
                last_accessed_millis.to_string(),
            ),
            (
                "creationTime".to_string(),
                (last_accessed_millis - 1000).to_string(),
            ),
            ("maxInactiveInterval".to_string(), interval.to_string()),
        ])
    }

    fn rust_document(username: &str, authenticated: bool) -> String {
        json!({
            "attributes": {
                AUTHENTICATION_ATTRIBUTE: {
                    "authenticated": authenticated,
                    "username": username
                }
            }
        })
        .to_string()
    }

    #[test]
    fn decodes_json_encoded_principal_index_members() {
        assert_eq!(decode_principal_index_member("\"session-1\""), "session-1");
        assert_eq!(decode_principal_index_member("session-1"), "session-1");
        assert_eq!(principal_index_member("session-1"), "\"session-1\"");
    }

    #[tokio::test]
    async fn terminates_indexed_sessions_and_cleans_both_index_member_encodings() {
        let store = MemoryStore::default();
        let active = now().timestamp_millis() - 1000;
        store.insert_hash("s1", session_hash("alice", active, 3600));
        store.insert_hash("s2", session_hash("alice", active, 3600));
        store.insert_hash("other", session_hash("bob", active, 3600));
        store.set_index("alice", &["\"s1\"", "s2"]);
        store.set_index("bob", &["\"other\""]);

        let removed = terminate_indexed_sessions_for_username(&store, NAMESPACE, "alice", now())
            .await
            .unwrap();

        assert_eq!(removed, 2);
        assert!(!store.session_exists("s1"));
        assert!(!store.session_exists("s2"));
        assert!(store.session_exists("other"));
        assert!(store.index_members("alice").is_empty());
        assert_eq!(store.index_members("bob"), vec!["\"other\"".to_string()]);
        assert!(
            store
                .deleted
                .lock()
                .unwrap()
                .contains(&session_expires_key(NAMESPACE, "s1"))
        );
    }

    #[tokio::test]
    async fn finds_scanned_document_sessions_not_present_in_the_index() {
        let store = MemoryStore::default();
        store.insert_string("rust-session", rust_document("alice", true));
        store.insert_string("anonymous", rust_document("alice", false));
        store.insert_string("bob-session", rust_document("bob", true));

        let sessions = find_sessions_for_username(&store, NAMESPACE, "alice", now())
            .await
            .unwrap();
        assert_eq!(sessions, vec!["rust-session".to_string()]);

        expire_session(&store, NAMESPACE, "alice", "rust-session")
            .await
            .unwrap();
        assert!(!store.session_exists("rust-session"));
        assert!(store.session_exists("bob-session"));
        assert!(store.session_exists("anonymous"));
    }

    #[tokio::test]
    async fn skips_expired_hash_sessions_and_other_users() {
        let store = MemoryStore::default();
        let expired = (now() - TimeDelta::hours(2)).timestamp_millis();
        let active = (now() - TimeDelta::seconds(10)).timestamp_millis();
        store.insert_hash("expired", session_hash("alice", expired, 60));
        store.insert_hash("alice", session_hash("alice", active, 3600));
        store.insert_hash("bob", session_hash("bob", active, 3600));
        store.set_index("alice", &["\"expired\"", "\"alice\""]);
        store.set_index("bob", &["\"bob\""]);

        let sessions = find_sessions_for_username(&store, NAMESPACE, "alice", now())
            .await
            .unwrap();
        assert_eq!(sessions, vec!["alice".to_string()]);
    }

    #[tokio::test]
    async fn terminates_scanned_json_sessions_missing_from_the_principal_index() {
        let store = MemoryStore::default();
        store.insert_string("rust-session", rust_document("alice", true));
        store.insert_string("bob-session", rust_document("bob", true));
        let notifier = RecordingNotifier::default();
        let removed = terminate_sessions_for_username_with_notifier(
            &store,
            NAMESPACE,
            "alice",
            now(),
            Some(&notifier),
        )
        .await
        .unwrap();
        assert_eq!(removed, 1);
        assert!(!store.session_exists("rust-session"));
        assert!(store.session_exists("bob-session"));
        assert_eq!(
            notifier.sessions.lock().unwrap().as_slice(),
            &["rust-session"]
        );
    }

    #[tokio::test]
    async fn trusts_index_membership_for_hash_sessions_without_principal_context() {
        let store = MemoryStore::default();
        let active = now().timestamp_millis() - 1000;
        let mut entries = session_hash("ignored", active, 3600);
        entries.remove("sessionAttr:BRAINID_SECURITY_CONTEXT");
        store.insert_hash("indexed", entries);
        store.set_index("alice", &["\"indexed\""]);

        let sessions = find_sessions_for_username(&store, NAMESPACE, "alice", now())
            .await
            .unwrap();
        assert_eq!(sessions, vec!["indexed".to_string()]);
    }

    #[tokio::test]
    async fn ignores_blank_usernames() {
        let store = MemoryStore::default();
        assert!(
            find_sessions_for_username(&store, NAMESPACE, "  ", now())
                .await
                .unwrap()
                .is_empty()
        );
        assert!(
            find_indexed_sessions_for_username(&store, NAMESPACE, "  ", now())
                .await
                .unwrap()
                .is_empty()
        );
    }

    #[tokio::test]
    async fn expires_every_active_session_except_the_kept_one() {
        let store = MemoryStore::default();
        let active = now().timestamp_millis() - 1000;
        let expired_time = (now() - TimeDelta::hours(2)).timestamp_millis();
        store.insert_hash("caller", session_hash("alice", active, 3600));
        store.insert_hash("alice-other", session_hash("alice", active, 3600));
        store.insert_hash("bob", session_hash("bob", active, 3600));
        store.insert_hash("expired", session_hash("dave", expired_time, 60));
        store.insert_string("carol-doc", rust_document("carol", true));
        store.set_index("alice", &["\"caller\"", "\"alice-other\""]);
        store.set_index("bob", &["\"bob\""]);
        store.set_index("dave", &["\"expired\""]);

        let expired = expire_all_sessions_except(&store, NAMESPACE, "caller", now())
            .await
            .unwrap();

        assert_eq!(expired, 3);
        assert!(store.session_exists("caller"));
        assert!(!store.session_exists("alice-other"));
        assert!(!store.session_exists("bob"));
        assert!(!store.session_exists("carol-doc"));
        assert!(store.session_exists("expired"));
        assert_eq!(store.index_members("alice"), vec!["\"caller\"".to_string()]);
        assert!(store.index_members("bob").is_empty());
        assert!(
            store
                .deleted
                .lock()
                .unwrap()
                .contains(&session_expires_key(NAMESPACE, "alice-other"))
        );
    }

    #[derive(Default)]
    struct RecordingNotifier {
        sessions: Mutex<Vec<String>>,
        fail: bool,
    }

    impl SessionRevokedNotifier for RecordingNotifier {
        fn publish_session_revoked(&self, session_id: &str) -> Result<(), CoreError> {
            self.sessions.lock().unwrap().push(session_id.to_string());
            if self.fail {
                return Err(CoreError::Message("publish failed".to_string()));
            }
            Ok(())
        }
    }

    #[tokio::test]
    async fn terminating_sessions_notifies_every_removed_session_and_ignores_notify_failures() {
        let store = MemoryStore::default();
        let active = now().timestamp_millis() - 1000;
        store.insert_hash("s1", session_hash("alice", active, 3600));
        store.insert_hash("s2", session_hash("alice", active, 3600));
        store.set_index("alice", &["\"s1\"", "\"s2\""]);
        let notifier = RecordingNotifier {
            fail: true,
            ..RecordingNotifier::default()
        };
        let removed = terminate_indexed_sessions_for_username_with_notifier(
            &store,
            NAMESPACE,
            "alice",
            now(),
            Some(&notifier),
        )
        .await
        .unwrap();
        assert_eq!(removed, 2);
        assert!(!store.session_exists("s1"));
        assert!(!store.session_exists("s2"));
        let mut notified = notifier.sessions.lock().unwrap().clone();
        notified.sort();
        assert_eq!(notified, vec!["s1".to_string(), "s2".to_string()]);
    }

    #[tokio::test]
    async fn expire_all_does_not_notify_the_kept_session() {
        let store = MemoryStore::default();
        let active = now().timestamp_millis() - 1000;
        store.insert_hash("caller", session_hash("alice", active, 3600));
        store.insert_hash("other", session_hash("alice", active, 3600));
        store.set_index("alice", &["\"caller\"", "\"other\""]);
        let notifier = RecordingNotifier::default();
        let expired = expire_all_sessions_except_with_notifier(
            &store,
            NAMESPACE,
            "caller",
            now(),
            Some(&notifier),
        )
        .await
        .unwrap();
        assert_eq!(expired, 1);
        assert!(store.session_exists("caller"));
        assert_eq!(notifier.sessions.lock().unwrap().as_slice(), &["other"]);
    }
}
