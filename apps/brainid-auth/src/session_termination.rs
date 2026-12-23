use std::sync::Arc;

use async_trait::async_trait;
use brainid_core::security::session_termination::{
    RedisSessionNamespaceStore, SessionNamespaceStore, SessionRevokedNotifier,
    expire_session_with_notifier, find_sessions_for_username,
};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use chrono::{DateTime, Utc};

use crate::oidc::LogoutTokenDispatch;
use crate::ports::SessionRevocation;

pub const SESSION_NAMESPACE: &str = "brainid:auth:session";

pub async fn revoke_and_expire<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    logout: Option<&dyn LogoutTokenDispatch>,
    username: &str,
    retained_session_id: Option<&str>,
    now: DateTime<Utc>,
    notifier: Option<&dyn SessionRevokedNotifier>,
) -> Result<(), BrainIdException> {
    let sessions = find_sessions_for_username(store, SESSION_NAMESPACE, username, now)
        .await
        .map_err(|error| error.into_brain_id_exception())?;
    for session_id in sessions {
        if let Some(dispatcher) = logout
            && let Err(error) = dispatcher.dispatch(&session_id, now).await
        {
            tracing::error!(
                %error,
                "{}",
                Messages::get0("log.auth.oidc.back_channel_dispatch_failed")
            );
        }
        if retained_session_id != Some(session_id.as_str()) {
            expire_session_with_notifier(store, SESSION_NAMESPACE, username, &session_id, notifier)
                .await
                .map_err(|error| error.into_brain_id_exception())?;
        }
    }
    Ok(())
}

pub struct PgSessionRevocation {
    redis: redis::aio::ConnectionManager,
    logout: Option<Arc<dyn LogoutTokenDispatch>>,
    notifier: Option<Arc<dyn SessionRevokedNotifier>>,
}

impl PgSessionRevocation {
    pub fn new(
        redis: redis::aio::ConnectionManager,
        logout: Option<Arc<dyn LogoutTokenDispatch>>,
        notifier: Option<Arc<dyn SessionRevokedNotifier>>,
    ) -> Self {
        Self {
            redis,
            logout,
            notifier,
        }
    }
}

#[async_trait]
impl SessionRevocation for PgSessionRevocation {
    async fn revoke_and_expire_sessions(
        &self,
        username: &str,
        retained_session_id: Option<&str>,
    ) -> Result<(), BrainIdException> {
        let store = RedisSessionNamespaceStore::new(self.redis.clone());
        revoke_and_expire(
            &store,
            self.logout.as_deref(),
            username,
            retained_session_id,
            Utc::now(),
            self.notifier.as_deref(),
        )
        .await
    }
}

#[cfg(test)]
mod tests {
    use std::collections::{BTreeMap, HashMap};
    use std::sync::Mutex;

    use brainid_core::error::CoreError;
    use brainid_core::security::session_termination::{
        AUTHENTICATION_ATTRIBUTE, principal_index_key, principal_index_member, session_key,
    };
    use serde_json::json;

    use super::*;

    #[derive(Default)]
    struct MemoryStore {
        sets: Mutex<HashMap<String, Vec<String>>>,
        hashes: Mutex<HashMap<String, BTreeMap<String, String>>>,
        strings: Mutex<HashMap<String, String>>,
    }

    impl MemoryStore {
        fn insert_spring_session(&self, session_id: &str, username: &str) {
            let last_accessed = Utc::now().timestamp_millis();
            let entries = BTreeMap::from([
                (
                    "sessionAttr:BRAINID_SECURITY_CONTEXT".to_string(),
                    json!({
                        "authentication": {
                            "principal": {"username": username}
                        }
                    })
                    .to_string(),
                ),
                ("lastAccessedTime".to_string(), last_accessed.to_string()),
                (
                    "creationTime".to_string(),
                    (last_accessed - 1000).to_string(),
                ),
                ("maxInactiveInterval".to_string(), "3600".to_string()),
            ]);
            self.hashes
                .lock()
                .unwrap()
                .insert(session_key(SESSION_NAMESPACE, session_id), entries);
        }

        fn insert_document_session(&self, session_id: &str, username: &str) {
            let document = json!({
                "attributes": {
                    AUTHENTICATION_ATTRIBUTE: {
                        "authenticated": true,
                        "username": username
                    }
                }
            })
            .to_string();
            self.strings
                .lock()
                .unwrap()
                .insert(session_key(SESSION_NAMESPACE, session_id), document);
        }

        fn set_index(&self, username: &str, session_ids: &[&str]) {
            self.sets.lock().unwrap().insert(
                principal_index_key(SESSION_NAMESPACE, username),
                session_ids
                    .iter()
                    .map(|session_id| principal_index_member(session_id))
                    .collect(),
            );
        }

        fn session_exists(&self, session_id: &str) -> bool {
            let key = session_key(SESSION_NAMESPACE, session_id);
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
                .collect();
            ids.sort();
            ids.dedup();
            Ok(ids)
        }
    }

    #[derive(Default)]
    struct RecordingDispatcher {
        dispatched: Mutex<Vec<String>>,
        failing: Option<String>,
    }

    #[async_trait]
    impl LogoutTokenDispatch for RecordingDispatcher {
        async fn dispatch(
            &self,
            session_id: &str,
            _now: DateTime<Utc>,
        ) -> Result<(), BrainIdException> {
            self.dispatched.lock().unwrap().push(session_id.to_string());
            if self.failing.as_deref() == Some(session_id) {
                return Err(BrainIdException::new("dispatch failed"));
            }
            Ok(())
        }
    }

    #[tokio::test]
    async fn reset_keeps_current_session_and_dispatches_for_every_session() {
        let store = MemoryStore::default();
        store.insert_spring_session("current", "alice");
        store.insert_spring_session("other", "alice");
        store.set_index("alice", &["current", "other"]);
        let dispatcher = RecordingDispatcher::default();

        revoke_and_expire(
            &store,
            Some(&dispatcher),
            "alice",
            Some("current"),
            Utc::now(),
            None,
        )
        .await
        .unwrap();

        assert!(store.session_exists("current"));
        assert!(!store.session_exists("other"));
        let mut dispatched = dispatcher.dispatched.lock().unwrap().clone();
        dispatched.sort();
        assert_eq!(dispatched, vec!["current".to_string(), "other".to_string()]);
        let index = store
            .sets
            .lock()
            .unwrap()
            .get(&principal_index_key(SESSION_NAMESPACE, "alice"))
            .cloned()
            .unwrap_or_default();
        assert_eq!(index, vec![principal_index_member("current")]);
    }

    #[tokio::test]
    async fn forget_expires_every_session_including_document_sessions() {
        let store = MemoryStore::default();
        store.insert_spring_session("seeded", "alice");
        store.set_index("alice", &["seeded"]);
        store.insert_document_session("rust-login", "alice");
        let dispatcher = RecordingDispatcher::default();

        revoke_and_expire(&store, Some(&dispatcher), "alice", None, Utc::now(), None)
            .await
            .unwrap();

        assert!(!store.session_exists("seeded"));
        assert!(!store.session_exists("rust-login"));
        let mut dispatched = dispatcher.dispatched.lock().unwrap().clone();
        dispatched.sort();
        assert_eq!(
            dispatched,
            vec!["rust-login".to_string(), "seeded".to_string()]
        );
    }

    #[tokio::test]
    async fn dispatch_failure_still_expires_the_session() {
        let store = MemoryStore::default();
        store.insert_spring_session("s1", "alice");
        store.set_index("alice", &["s1"]);
        let dispatcher = RecordingDispatcher {
            failing: Some("s1".to_string()),
            ..RecordingDispatcher::default()
        };

        revoke_and_expire(&store, Some(&dispatcher), "alice", None, Utc::now(), None)
            .await
            .unwrap();

        assert!(!store.session_exists("s1"));
        assert_eq!(
            dispatcher.dispatched.lock().unwrap().as_slice(),
            ["s1".to_string()]
        );
    }

    #[tokio::test]
    async fn other_users_sessions_are_untouched() {
        let store = MemoryStore::default();
        store.insert_spring_session("alice-session", "alice");
        store.insert_spring_session("bob-session", "bob");
        store.set_index("alice", &["alice-session"]);
        store.set_index("bob", &["bob-session"]);
        let dispatcher = RecordingDispatcher::default();

        revoke_and_expire(&store, Some(&dispatcher), "alice", None, Utc::now(), None)
            .await
            .unwrap();

        assert!(!store.session_exists("alice-session"));
        assert!(store.session_exists("bob-session"));
        assert_eq!(
            dispatcher.dispatched.lock().unwrap().as_slice(),
            ["alice-session".to_string()]
        );
    }

    #[derive(Default)]
    struct RecordingNotifier {
        sessions: Mutex<Vec<String>>,
    }

    impl SessionRevokedNotifier for RecordingNotifier {
        fn publish_session_revoked(&self, session_id: &str) -> Result<(), CoreError> {
            self.sessions.lock().unwrap().push(session_id.to_string());
            Ok(())
        }
    }

    #[tokio::test]
    async fn reset_publishes_session_revoked_only_for_expired_sessions() {
        let store = MemoryStore::default();
        store.insert_spring_session("current", "alice");
        store.insert_spring_session("other", "alice");
        store.set_index("alice", &["current", "other"]);
        let dispatcher = RecordingDispatcher::default();
        let notifier = RecordingNotifier::default();

        revoke_and_expire(
            &store,
            Some(&dispatcher),
            "alice",
            Some("current"),
            Utc::now(),
            Some(&notifier),
        )
        .await
        .unwrap();

        assert_eq!(notifier.sessions.lock().unwrap().as_slice(), &["other"]);
        assert!(store.session_exists("current"));
        assert!(!store.session_exists("other"));
    }

    #[tokio::test]
    async fn forget_publishes_session_revoked_for_every_expired_session() {
        let store = MemoryStore::default();
        store.insert_spring_session("seeded", "alice");
        store.set_index("alice", &["seeded"]);
        let notifier = RecordingNotifier::default();

        revoke_and_expire(&store, None, "alice", None, Utc::now(), Some(&notifier))
            .await
            .unwrap();

        assert_eq!(notifier.sessions.lock().unwrap().as_slice(), &["seeded"]);
    }
}
