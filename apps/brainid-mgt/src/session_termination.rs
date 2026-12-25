use brainid_core::error::CoreError;
use brainid_core::security::session_termination::{
    RedisSessionNamespaceStore, SessionNamespaceStore, SessionRevokedNotifier,
    expire_all_sessions_except, expire_session_with_notifier, find_sessions_for_username,
    terminate_indexed_sessions_for_username,
};
use chrono::{DateTime, Utc};

use crate::handlers::ApiResult;
use crate::handlers::session::{AUTH_SESSION_NAMESPACE, MGT_SESSION_NAMESPACE};
use crate::state::AppState;

pub async fn terminate_mgt_sessions(state: &AppState, username: &str) -> ApiResult<()> {
    if username.trim().is_empty() {
        return Ok(());
    }
    let store = RedisSessionNamespaceStore::new(state.redis.clone());
    terminate_indexed_sessions_for_username(&store, MGT_SESSION_NAMESPACE, username, Utc::now())
        .await?;
    Ok(())
}

pub async fn terminate_auth_and_mgt_sessions(state: &AppState, username: &str) -> ApiResult<()> {
    if username.trim().is_empty() {
        return Ok(());
    }
    let store = RedisSessionNamespaceStore::new(state.redis.clone());
    let notifier = state
        .rabbitmq
        .as_ref()
        .map(|factory| factory.session_revoked_notifier());
    let auth_session_ids = terminate_auth_and_mgt_sessions_with_store(
        &store,
        username,
        Utc::now(),
        notifier.as_deref(),
    )
    .await?;
    enqueue_logout_notifications(&state.pool, &auth_session_ids).await;
    Ok(())
}

async fn terminate_auth_and_mgt_sessions_with_store<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    username: &str,
    now: DateTime<Utc>,
    notifier: Option<&dyn SessionRevokedNotifier>,
) -> Result<Vec<String>, CoreError> {
    let auth_session_ids =
        find_sessions_for_username(store, AUTH_SESSION_NAMESPACE, username, now).await?;
    for session_id in &auth_session_ids {
        expire_session_with_notifier(
            store,
            AUTH_SESSION_NAMESPACE,
            username,
            session_id,
            notifier,
        )
        .await?;
    }
    terminate_indexed_sessions_for_username(store, MGT_SESSION_NAMESPACE, username, now).await?;
    Ok(auth_session_ids)
}

pub(crate) async fn enqueue_logout_notifications(pool: &sqlx::PgPool, session_ids: &[String]) {
    for session_id in session_ids {
        if let Err(error) =
            brainid_core::logout_notification::enqueue_logout_notifications(pool, session_id).await
        {
            tracing::warn!(
                %error,
                "{}",
                brainid_support::i18n::Messages::get(
                    "log.mgt.logout_notification.enqueue_failed",
                    &[error.to_string()]
                )
            );
        }
    }
}

pub async fn terminate_all_mgt_sessions_except(
    state: &AppState,
    current_session_id: &str,
) -> ApiResult<()> {
    let store = RedisSessionNamespaceStore::new(state.redis.clone());
    expire_all_sessions_except(
        &store,
        MGT_SESSION_NAMESPACE,
        current_session_id,
        Utc::now(),
    )
    .await?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use std::collections::{BTreeMap, HashMap};
    use std::sync::Mutex;

    use async_trait::async_trait;
    use brainid_core::security::session_termination::{
        principal_index_key, principal_index_member, session_key,
    };

    use super::*;

    #[derive(Default)]
    struct MemoryStore {
        hashes: Mutex<HashMap<String, BTreeMap<String, String>>>,
        indexes: Mutex<HashMap<String, Vec<String>>>,
    }

    impl MemoryStore {
        fn add_session(&self, namespace: &str, session_id: &str, username: &str) {
            let now = Utc::now().timestamp_millis();
            let entries = BTreeMap::from([
                ("creationTime".to_string(), now.to_string()),
                ("lastAccessedTime".to_string(), now.to_string()),
                ("maxInactiveInterval".to_string(), "18000".to_string()),
                (
                    "sessionAttr:BRAINID_SECURITY_CONTEXT".to_string(),
                    serde_json::json!({
                        "authentication": {"principal": {"username": username}}
                    })
                    .to_string(),
                ),
            ]);
            self.hashes
                .lock()
                .unwrap()
                .insert(session_key(namespace, session_id), entries);
            self.indexes
                .lock()
                .unwrap()
                .entry(principal_index_key(namespace, username))
                .or_default()
                .push(principal_index_member(session_id));
        }

        fn has_session(&self, namespace: &str, session_id: &str) -> bool {
            self.hashes
                .lock()
                .unwrap()
                .contains_key(&session_key(namespace, session_id))
        }
    }

    #[async_trait]
    impl SessionNamespaceStore for MemoryStore {
        async fn set_members(&self, key: &str) -> Result<Vec<String>, CoreError> {
            Ok(self
                .indexes
                .lock()
                .unwrap()
                .get(key)
                .cloned()
                .unwrap_or_default())
        }

        async fn key_type(&self, key: &str) -> Result<Option<String>, CoreError> {
            Ok(self
                .hashes
                .lock()
                .unwrap()
                .contains_key(key)
                .then(|| "hash".to_string()))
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

        async fn string_get(&self, _key: &str) -> Result<Option<String>, CoreError> {
            Ok(None)
        }

        async fn delete_key(&self, key: &str) -> Result<(), CoreError> {
            self.hashes.lock().unwrap().remove(key);
            Ok(())
        }

        async fn set_remove(&self, key: &str, member: &str) -> Result<(), CoreError> {
            if let Some(members) = self.indexes.lock().unwrap().get_mut(key) {
                members.retain(|value| value != member);
            }
            Ok(())
        }

        async fn session_ids(&self, _namespace: &str) -> Result<Vec<String>, CoreError> {
            Ok(Vec::new())
        }
    }

    #[tokio::test]
    async fn terminates_both_auth_and_mgt_sessions_for_the_username() {
        let store = MemoryStore::default();
        store.add_session(AUTH_SESSION_NAMESPACE, "auth-1", "alice");
        store.add_session(MGT_SESSION_NAMESPACE, "mgt-1", "alice");
        store.add_session(MGT_SESSION_NAMESPACE, "mgt-2", "bob");
        let terminated_auth_sessions =
            terminate_auth_and_mgt_sessions_with_store(&store, "alice", Utc::now(), None)
                .await
                .unwrap();
        assert_eq!(terminated_auth_sessions, vec!["auth-1".to_string()]);
        assert!(!store.has_session(AUTH_SESSION_NAMESPACE, "auth-1"));
        assert!(!store.has_session(MGT_SESSION_NAMESPACE, "mgt-1"));
        assert!(store.has_session(MGT_SESSION_NAMESPACE, "mgt-2"));
    }
}
