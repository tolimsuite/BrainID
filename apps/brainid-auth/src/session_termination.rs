use std::collections::{BTreeSet, HashSet};
use std::sync::Arc;

use async_trait::async_trait;
use brainid_core::security::session_termination::{
    RedisSessionNamespaceStore, SessionNamespaceStore, SessionRevokedNotifier,
    expire_session_with_notifier, find_sessions_for_username, notify_session_revoked,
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
    pool: Option<&sqlx::PgPool>,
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
            if let Some(pool) = pool {
                crate::logout_notification::enqueue_logout_notifications_for_session(
                    pool,
                    &session_id,
                )
                .await;
            }
        }
    }
    Ok(())
}

#[allow(clippy::too_many_arguments)]
pub async fn revoke_and_expire_bd_tokens<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    tokens: &brainid_bd_token::session::SessionStore,
    logout: Option<&dyn LogoutTokenDispatch>,
    username: &str,
    login_id: &str,
    retained_session_id: Option<&str>,
    now: DateTime<Utc>,
    notifier: Option<&dyn SessionRevokedNotifier>,
    pool: Option<&sqlx::PgPool>,
) -> Result<(), BrainIdException> {
    let legacy_sessions = find_sessions_for_username(store, SESSION_NAMESPACE, username, now)
        .await
        .map_err(|error| error.into_brain_id_exception())?;
    let token_sessions = tokens
        .active_session_ids(login_id)
        .await
        .map_err(|error| BrainIdException::new(error.to_string()))?;
    let legacy_sessions: HashSet<String> = legacy_sessions.into_iter().collect();
    let token_sessions: HashSet<String> = token_sessions.into_iter().collect();
    let sessions: BTreeSet<String> = legacy_sessions.union(&token_sessions).cloned().collect();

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
        if retained_session_id == Some(session_id.as_str()) {
            continue;
        }
        if token_sessions.contains(&session_id) {
            tokens
                .delete_session(&session_id)
                .await
                .map_err(|error| BrainIdException::new(error.to_string()))?;
        }
        if legacy_sessions.contains(&session_id) {
            expire_session_with_notifier(store, SESSION_NAMESPACE, username, &session_id, notifier)
                .await
                .map_err(|error| error.into_brain_id_exception())?;
        } else if token_sessions.contains(&session_id) {
            notify_session_revoked(notifier, &session_id);
        }
        if let Some(pool) = pool {
            crate::logout_notification::enqueue_logout_notifications_for_session(pool, &session_id)
                .await;
        }
    }
    Ok(())
}

pub struct PgSessionRevocation {
    redis: redis::aio::ConnectionManager,
    logout: Option<Arc<dyn LogoutTokenDispatch>>,
    notifier: Option<Arc<dyn SessionRevokedNotifier>>,
    pool: sqlx::PgPool,
}

impl PgSessionRevocation {
    pub fn new(
        redis: redis::aio::ConnectionManager,
        logout: Option<Arc<dyn LogoutTokenDispatch>>,
        notifier: Option<Arc<dyn SessionRevokedNotifier>>,
        pool: sqlx::PgPool,
    ) -> Self {
        Self {
            redis,
            logout,
            notifier,
            pool,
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
        let login_id = if username.trim().is_empty() {
            None
        } else {
            crate::infra::PgUserRepository::new(self.pool.clone())
                .find_by_username(username)
                .await?
                .and_then(|user| user.base.id)
        };
        let Some(login_id) = login_id else {
            return revoke_and_expire(
                &store,
                self.logout.as_deref(),
                username,
                retained_session_id,
                Utc::now(),
                self.notifier.as_deref(),
                Some(&self.pool),
            )
            .await;
        };
        let tokens = brainid_bd_token::session::SessionStore::from_redis(self.redis.clone());
        revoke_and_expire_bd_tokens(
            &store,
            &tokens,
            self.logout.as_deref(),
            username,
            &login_id,
            retained_session_id,
            Utc::now(),
            self.notifier.as_deref(),
            Some(&self.pool),
        )
        .await?;
        Ok(())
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
        fn insert_hash_session(&self, session_id: &str, username: &str) {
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
        store.insert_hash_session("current", "alice");
        store.insert_hash_session("other", "alice");
        store.set_index("alice", &["current", "other"]);
        let dispatcher = RecordingDispatcher::default();

        revoke_and_expire(
            &store,
            Some(&dispatcher),
            "alice",
            Some("current"),
            Utc::now(),
            None,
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
        store.insert_hash_session("seeded", "alice");
        store.set_index("alice", &["seeded"]);
        store.insert_document_session("rust-login", "alice");
        let dispatcher = RecordingDispatcher::default();

        revoke_and_expire(
            &store,
            Some(&dispatcher),
            "alice",
            None,
            Utc::now(),
            None,
            None,
        )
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
        store.insert_hash_session("s1", "alice");
        store.set_index("alice", &["s1"]);
        let dispatcher = RecordingDispatcher {
            failing: Some("s1".to_string()),
            ..RecordingDispatcher::default()
        };

        revoke_and_expire(
            &store,
            Some(&dispatcher),
            "alice",
            None,
            Utc::now(),
            None,
            None,
        )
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
        store.insert_hash_session("alice-session", "alice");
        store.insert_hash_session("bob-session", "bob");
        store.set_index("alice", &["alice-session"]);
        store.set_index("bob", &["bob-session"]);
        let dispatcher = RecordingDispatcher::default();

        revoke_and_expire(
            &store,
            Some(&dispatcher),
            "alice",
            None,
            Utc::now(),
            None,
            None,
        )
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
        store.insert_hash_session("current", "alice");
        store.insert_hash_session("other", "alice");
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
            None,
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
        store.insert_hash_session("seeded", "alice");
        store.set_index("alice", &["seeded"]);
        let notifier = RecordingNotifier::default();

        revoke_and_expire(
            &store,
            None,
            "alice",
            None,
            Utc::now(),
            Some(&notifier),
            None,
        )
        .await
        .unwrap();

        assert_eq!(notifier.sessions.lock().unwrap().as_slice(), &["seeded"]);
    }

    async fn logout_notification_test_environment() -> Option<(sqlx::PgPool, sqlx::PgPool, String)>
    {
        let url = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())?;
        let options: sqlx::postgres::PgConnectOptions =
            url.parse().expect("valid test database URL");
        let admin = sqlx::postgres::PgPoolOptions::new()
            .max_connections(1)
            .connect_with(options.clone())
            .await
            .expect("connect to test database");
        let schema = format!(
            "brainid_auth_revoke_logout_test_{}",
            uuid::Uuid::new_v4().simple()
        );
        sqlx::query(&format!("CREATE SCHEMA \"{schema}\""))
            .execute(&admin)
            .await
            .expect("create test schema");
        let pool = sqlx::postgres::PgPoolOptions::new()
            .max_connections(2)
            .connect_with(options.options([("search_path", format!("{schema},public"))]))
            .await
            .expect("connect to test schema");
        brainid_core::migrations::migrate(&pool)
            .await
            .expect("apply migrations");
        Some((admin, pool, schema))
    }

    #[tokio::test]
    async fn reset_enqueues_logout_notifications_only_for_expired_sessions() {
        let Some((admin, pool, schema)) = logout_notification_test_environment().await else {
            return;
        };
        sqlx::query(
            "INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, is_enabled, create_by, update_by, is_deleted, logout_notification_url) VALUES ('app-1', 'App', 'app-1', 'client-1', 'secret', TRUE, 'test', 'test', FALSE, 'https://app.example.com/logout')",
        )
        .execute(&pool)
        .await
        .unwrap();
        let store = MemoryStore::default();
        store.insert_hash_session("current", "alice");
        store.insert_hash_session("other", "alice");
        store.set_index("alice", &["current", "other"]);
        let current_hash = brainid_core::security::session_termination::hash_session_id("current");
        let other_hash = brainid_core::security::session_termination::hash_session_id("other");
        brainid_core::logout_notification::register_session_application(
            &pool,
            &current_hash,
            "app-1",
            "user-1",
            "oidc",
        )
        .await
        .unwrap();
        brainid_core::logout_notification::register_session_application(
            &pool,
            &other_hash,
            "app-1",
            "user-1",
            "oidc",
        )
        .await
        .unwrap();

        revoke_and_expire(
            &store,
            None,
            "alice",
            Some("current"),
            Utc::now(),
            None,
            Some(&pool),
        )
        .await
        .unwrap();

        let rows: Vec<(String, String)> =
            sqlx::query_as("SELECT session_hash, status FROM brainid_logout_notification")
                .fetch_all(&pool)
                .await
                .unwrap();
        assert_eq!(rows, vec![(other_hash, "pending".to_string())]);
        sqlx::query(&format!("DROP SCHEMA IF EXISTS \"{schema}\" CASCADE"))
            .execute(&admin)
            .await
            .unwrap();
    }

    fn memory_bd_token_sessions() -> brainid_bd_token::session::SessionStore {
        let manager = Arc::new(
            bd_token_core::BdTokenConfig::builder()
                .storage(Arc::new(bd_token_storage_memory::MemoryStorage::new()))
                .storage_key_prefix(brainid_bd_token::session::STORAGE_KEY_PREFIX)
                .timeout(brainid_bd_token::session::SESSION_TIMEOUT_SECONDS)
                .build(),
        );
        brainid_bd_token::session::SessionStore::from_manager(manager)
    }

    #[tokio::test]
    async fn bd_token_revocation_combines_legacy_and_token_sessions_without_duplicates() {
        let store = MemoryStore::default();
        let tokens = memory_bd_token_sessions();
        let current = "current-token-session".to_string();
        let other = "other-token-session".to_string();
        tokens
            .establish_login(&current, "user-1", None)
            .await
            .unwrap();
        tokens
            .establish_login(&other, "user-1", None)
            .await
            .unwrap();
        store.insert_document_session(&other, "alice");
        store.insert_document_session("legacy-only", "alice");
        let dispatcher = RecordingDispatcher::default();
        let notifier = RecordingNotifier::default();

        revoke_and_expire_bd_tokens(
            &store,
            &tokens,
            Some(&dispatcher),
            "alice",
            "user-1",
            Some(&current),
            Utc::now(),
            Some(&notifier),
            None,
        )
        .await
        .unwrap();

        assert!(tokens.is_logged_in(&current).await);
        assert!(!tokens.is_logged_in(&other).await);
        assert!(!store.session_exists(&other));
        assert!(!store.session_exists("legacy-only"));
        let mut dispatched = dispatcher.dispatched.lock().unwrap().clone();
        dispatched.sort();
        assert_eq!(
            dispatched,
            vec![
                "current-token-session".to_string(),
                "legacy-only".to_string(),
                "other-token-session".to_string(),
            ]
        );
        let mut notified = notifier.sessions.lock().unwrap().clone();
        notified.sort();
        assert_eq!(
            notified,
            vec!["legacy-only".to_string(), "other-token-session".to_string(),]
        );
    }
}
