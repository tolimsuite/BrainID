use std::collections::HashSet;

use brainid_bd_token::session::{
    AUTH_LOGIN_TYPE, BdTokenSession, CLIENT_LOGIN_TYPE, SessionFilter, SessionStore,
};
use brainid_core::error::CoreError;
use brainid_core::security::session_termination::{
    RedisSessionNamespaceStore, SessionNamespaceStore, SessionRevokedNotifier,
    expire_all_sessions_except, expire_session, expire_session_with_notifier,
    find_sessions_for_username, hash_session_id, notify_session_revoked,
    terminate_indexed_sessions_for_username,
};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use chrono::{DateTime, Utc};

use crate::handlers::session::{AUTH_SESSION_NAMESPACE, MGT_SESSION_NAMESPACE};
use crate::handlers::{ApiError, ApiResult};
use crate::state::AppState;

pub async fn terminate_mgt_sessions(state: &AppState, username: &str) -> ApiResult<()> {
    if username.trim().is_empty() {
        return Ok(());
    }
    let store = RedisSessionNamespaceStore::new(state.redis.clone());
    terminate_indexed_sessions_for_username(&store, MGT_SESSION_NAMESPACE, username, Utc::now())
        .await?;
    revoke_mgt_token_sessions(&state.redis, username).await?;
    Ok(())
}

pub(crate) async fn revoke_mgt_token_sessions(
    redis: &redis::aio::ConnectionManager,
    username: &str,
) -> ApiResult<Vec<String>> {
    if username.trim().is_empty() {
        return Ok(Vec::new());
    }
    let mut connection = redis.clone();
    Ok(
        brainid_core::security::client_session::delete_service_sessions_for_username(
            &mut connection,
            username,
            "mgt",
        )
        .await?,
    )
}

pub(crate) async fn revoke_uc_token_sessions(
    redis: &redis::aio::ConnectionManager,
    username: &str,
) -> ApiResult<Vec<String>> {
    if username.trim().is_empty() {
        return Ok(Vec::new());
    }
    let mut connection = redis.clone();
    Ok(
        brainid_core::security::client_session::delete_service_sessions_for_username(
            &mut connection,
            username,
            "uc",
        )
        .await?,
    )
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
    let already_notified: HashSet<String> = auth_session_ids.iter().cloned().collect();
    let token_session_ids = revoke_auth_token_sessions(
        &state.pool,
        &state.redis,
        username,
        notifier.as_deref(),
        &already_notified,
        &HashSet::new(),
    )
    .await?;
    revoke_mgt_token_sessions(&state.redis, username).await?;
    revoke_uc_token_sessions(&state.redis, username).await?;
    let mut all_sessions: HashSet<String> = auth_session_ids.into_iter().collect();
    all_sessions.extend(token_session_ids);
    let all_sessions: Vec<String> = all_sessions.into_iter().collect();
    enqueue_logout_notifications(&state.pool, &all_sessions).await;
    Ok(())
}

pub(crate) async fn revoke_auth_token_sessions(
    pool: &sqlx::PgPool,
    redis: &redis::aio::ConnectionManager,
    username: &str,
    notifier: Option<&dyn SessionRevokedNotifier>,
    already_notified: &HashSet<String>,
    excluded_session_ids: &HashSet<String>,
) -> ApiResult<Vec<String>> {
    if username.trim().is_empty() {
        return Ok(Vec::new());
    }
    let login_id: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_user WHERE username_ = $1 AND COALESCE(is_deleted, false) = false LIMIT 1",
    )
    .bind(username)
    .fetch_optional(pool)
    .await?;
    let Some(login_id) = login_id else {
        return Ok(Vec::new());
    };
    let tokens = brainid_bd_token::session::SessionStore::from_redis(redis.clone());
    let session_ids = tokens
        .active_session_ids(&login_id)
        .await
        .map_err(|error| BrainIdException::new(error.to_string()))?;
    let mut revoked = Vec::new();
    for session_id in &session_ids {
        if excluded_session_ids.contains(session_id) {
            continue;
        }
        tokens
            .delete_session(session_id)
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        if !already_notified.contains(session_id) {
            notify_session_revoked(notifier, session_id);
        }
        revoked.push(session_id.clone());
    }
    Ok(revoked)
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
    let mut connection = state.redis.clone();
    let session_ids =
        brainid_core::security::client_session::scan_service_session_ids(&mut connection, "mgt")
            .await?;
    for session_id in session_ids {
        if session_id == current_session_id {
            continue;
        }
        brainid_core::security::client_session::delete_session(&mut connection, &session_id, "")
            .await?;
    }
    Ok(())
}

fn session_operation_error(error: impl std::fmt::Display) -> ApiError {
    tracing::error!(
        %error,
        "{}",
        Messages::get("log.mgt.session.terminate_failed", &[error.to_string()])
    );
    ApiError(BrainIdException::new(Messages::get0(
        "error.mgt.common.operation_failed",
    )))
}

async fn related_bd_token_sessions(
    state: &AppState,
    store: &SessionStore,
    target: &BdTokenSession,
) -> Result<Vec<String>, brainid_bd_token::core::BdTokenError> {
    let owned = store
        .list_active_sessions(&SessionFilter {
            user_id: Some(target.user_id.clone()),
            ..SessionFilter::default()
        })
        .await?;
    let target_hash = hash_session_id(&target.session_id);
    let provider_hash = state
        .oidc_client
        .store
        .get_registry_entry(&target.session_id)
        .await
        .ok()
        .flatten()
        .and_then(|entry| entry.provider_session_id)
        .filter(|value| !value.trim().is_empty());
    let mut related = Vec::new();
    for session in &owned {
        let session_hash = hash_session_id(&session.session_id);
        let same_device = target.device_id.is_some()
            && session.device_id.as_deref() == target.device_id.as_deref();
        let auth_to_client = target.login_type == AUTH_LOGIN_TYPE
            && session.login_type == CLIENT_LOGIN_TYPE
            && (session.device_id.as_deref() == Some(target_hash.as_str())
                || (target.device_id.is_some()
                    && session.device_id.as_deref() == target.device_id.as_deref()));
        let client_to_auth = target.login_type == CLIENT_LOGIN_TYPE
            && session.login_type == AUTH_LOGIN_TYPE
            && (target.device_id.as_deref() == Some(session_hash.as_str())
                || provider_hash.as_deref() == Some(session_hash.as_str())
                || (target.device_id.is_some()
                    && session.device_id.as_deref() == target.device_id.as_deref()));
        let provider_match = provider_hash.as_deref() == Some(session_hash.as_str());
        if session.session_id == target.session_id
            || same_device
            || auth_to_client
            || client_to_auth
            || provider_match
        {
            related.push(session.session_id.clone());
        }
    }
    if target.login_type == AUTH_LOGIN_TYPE
        && let Ok(entries) = state
            .oidc_client
            .store
            .registry_entries_by_sid(&target_hash)
            .await
    {
        for entry in entries {
            related.push(entry.session_id);
        }
    }
    related.push(target.session_id.clone());
    related.sort();
    related.dedup();
    Ok(related)
}

pub(crate) fn current_session_protection_ids(
    current_session_id: Option<&str>,
    provider_sid: Option<&str>,
    candidate_session_ids: impl IntoIterator<Item = String>,
) -> HashSet<String> {
    let mut protected = HashSet::new();
    if let Some(current) = current_session_id.filter(|value| !value.trim().is_empty()) {
        protected.insert(current.to_string());
    }
    for session_id in candidate_session_ids {
        if provider_sid.is_some_and(|sid| {
            !sid.trim().is_empty() && (session_id == sid || hash_session_id(&session_id) == sid)
        }) {
            protected.insert(session_id);
        }
    }
    protected
}

pub(crate) async fn current_session_protection(
    state: &AppState,
    store: &SessionStore,
    current_session_id: Option<&str>,
) -> ApiResult<HashSet<String>> {
    let Some(current) = current_session_id else {
        return Ok(HashSet::new());
    };
    let provider_sid = state
        .oidc_client
        .store
        .get_registry_entry(current)
        .await
        .ok()
        .flatten()
        .and_then(|entry| entry.provider_session_id);
    let candidates = match store
        .active_session(current)
        .await
        .map_err(session_operation_error)?
    {
        Some(target) => store
            .list_active_sessions(&SessionFilter {
                user_id: Some(target.user_id),
                ..SessionFilter::default()
            })
            .await
            .map_err(session_operation_error)?
            .into_iter()
            .map(|session| session.session_id)
            .collect(),
        None => Vec::new(),
    };
    Ok(current_session_protection_ids(
        Some(current),
        provider_sid.as_deref(),
        candidates,
    ))
}

pub(crate) async fn terminate_bd_token_session(
    state: &AppState,
    store: &SessionStore,
    session_id: &str,
    protected: &HashSet<String>,
) -> ApiResult<Vec<String>> {
    if protected.contains(session_id) {
        return Ok(Vec::new());
    }
    let Some(target) = store
        .active_session(session_id)
        .await
        .map_err(session_operation_error)?
    else {
        return Ok(Vec::new());
    };
    let related = related_bd_token_sessions(state, store, &target)
        .await
        .map_err(session_operation_error)?;
    let mut revoked = Vec::new();
    for id in related {
        if protected.contains(id.as_str()) {
            continue;
        }
        if store
            .terminate_session(&id)
            .await
            .map_err(session_operation_error)?
            .is_some()
        {
            revoked.push(id);
        }
    }
    revoked.sort();
    revoked.dedup();
    Ok(revoked)
}

pub(crate) async fn terminate_bd_token_device_sessions(
    store: &SessionStore,
    user_id: &str,
    device_id: &str,
    protected: &HashSet<String>,
) -> ApiResult<Vec<String>> {
    let sessions = store
        .list_active_sessions(&SessionFilter {
            user_id: Some(user_id.trim().to_string()),
            device_id: Some(device_id.trim().to_string()),
            ..SessionFilter::default()
        })
        .await
        .map_err(session_operation_error)?;
    let mut revoked = Vec::new();
    for session in sessions {
        if protected.contains(session.session_id.as_str()) {
            continue;
        }
        if store
            .terminate_session(&session.session_id)
            .await
            .map_err(session_operation_error)?
            .is_some()
        {
            revoked.push(session.session_id);
        }
    }
    revoked.sort();
    revoked.dedup();
    Ok(revoked)
}

pub(crate) async fn terminate_bd_token_sessions_for_user(
    store: &SessionStore,
    user_id: &str,
    protected: &HashSet<String>,
) -> ApiResult<Vec<String>> {
    let sessions = store
        .list_active_sessions(&SessionFilter {
            user_id: Some(user_id.to_string()),
            ..SessionFilter::default()
        })
        .await
        .map_err(session_operation_error)?;
    let mut revoked = Vec::new();
    for session in sessions {
        if protected.contains(session.session_id.as_str()) {
            continue;
        }
        if store
            .terminate_session(&session.session_id)
            .await
            .map_err(session_operation_error)?
            .is_some()
        {
            revoked.push(session.session_id);
        }
    }
    revoked.sort();
    revoked.dedup();
    Ok(revoked)
}

async fn terminate_legacy_mgt_sessions_except_with_store<S: SessionNamespaceStore + ?Sized>(
    store: &S,
    username: &str,
    current_session_id: Option<&str>,
    now: DateTime<Utc>,
) -> Result<Vec<String>, CoreError> {
    let sessions = find_sessions_for_username(store, MGT_SESSION_NAMESPACE, username, now).await?;
    let mut revoked = Vec::new();
    for session_id in sessions {
        if current_session_id == Some(session_id.as_str()) {
            continue;
        }
        expire_session(store, MGT_SESSION_NAMESPACE, username, &session_id).await?;
        revoked.push(session_id);
    }
    revoked.sort();
    revoked.dedup();
    Ok(revoked)
}

pub(crate) async fn terminate_legacy_mgt_sessions_except(
    state: &AppState,
    username: &str,
    current_session_id: Option<&str>,
) -> ApiResult<Vec<String>> {
    if username.trim().is_empty() {
        return Ok(Vec::new());
    }
    let store = RedisSessionNamespaceStore::new(state.redis.clone());
    Ok(terminate_legacy_mgt_sessions_except_with_store(
        &store,
        username,
        current_session_id,
        Utc::now(),
    )
    .await?)
}

pub(crate) async fn notify_and_enqueue_revoked_sessions(state: &AppState, session_ids: &[String]) {
    let mut session_ids: Vec<String> = session_ids
        .iter()
        .map(|value| value.trim().to_string())
        .filter(|value| !value.is_empty())
        .collect();
    session_ids.sort();
    session_ids.dedup();
    if session_ids.is_empty() {
        return;
    }
    let notifier = state
        .rabbitmq
        .as_ref()
        .map(|factory| factory.session_revoked_notifier());
    for session_id in &session_ids {
        notify_session_revoked(notifier.as_deref(), session_id);
    }
    enqueue_logout_notifications(&state.pool, &session_ids).await;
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

    #[test]
    fn current_session_protection_covers_paired_auth_sso_session_not_other_devices() {
        let current_mgt = "mgt-client-session";
        let current_auth = "auth-sso-session";
        let other_device_auth = "other-device-auth";
        let provider_sid = hash_session_id(current_auth);
        let protected = current_session_protection_ids(
            Some(current_mgt),
            Some(&provider_sid),
            [
                current_mgt.to_string(),
                current_auth.to_string(),
                other_device_auth.to_string(),
            ],
        );
        assert!(protected.contains(current_mgt));
        assert!(protected.contains(current_auth));
        assert!(!protected.contains(other_device_auth));

        let raw_sid = current_session_protection_ids(
            Some(current_mgt),
            Some(current_auth),
            [current_auth.to_string(), other_device_auth.to_string()],
        );
        assert!(raw_sid.contains(current_auth));
        assert!(!raw_sid.contains(other_device_auth));
    }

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

    #[tokio::test]
    async fn terminates_legacy_mgt_sessions_except_the_current_session() {
        let store = MemoryStore::default();
        store.add_session(MGT_SESSION_NAMESPACE, "mgt-1", "alice");
        store.add_session(MGT_SESSION_NAMESPACE, "mgt-current", "alice");
        store.add_session(MGT_SESSION_NAMESPACE, "mgt-2", "bob");
        let revoked = terminate_legacy_mgt_sessions_except_with_store(
            &store,
            "alice",
            Some("mgt-current"),
            Utc::now(),
        )
        .await
        .unwrap();
        assert_eq!(revoked, vec!["mgt-1".to_string()]);
        assert!(!store.has_session(MGT_SESSION_NAMESPACE, "mgt-1"));
        assert!(store.has_session(MGT_SESSION_NAMESPACE, "mgt-current"));
        assert!(store.has_session(MGT_SESSION_NAMESPACE, "mgt-2"));
    }

    #[tokio::test]
    async fn revoke_uc_token_sessions_removes_target_username_uc_tokens_only() {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return;
        };
        let client = redis::Client::open(url).expect("redis url");
        let connection = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection");
        let username = format!("mgt-revoke-uc-{}", uuid::Uuid::new_v4());
        let other = format!("mgt-revoke-uc-other-{}", uuid::Uuid::new_v4());
        let session_id = uuid::Uuid::new_v4().to_string();
        let other_id = uuid::Uuid::new_v4().to_string();
        let store = brainid_bd_token::session::SessionStore::from_redis_for_login_type_with_timeout(
            connection.clone(),
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
            1800,
        );
        store
            .establish_login(
                &session_id,
                "user-1",
                Some(serde_json::json!({"username": username, "service": "uc"})),
            )
            .await
            .expect("login");
        store
            .establish_login(
                &other_id,
                "user-2",
                Some(serde_json::json!({"username": other, "service": "uc"})),
            )
            .await
            .expect("other login");
        let removed = revoke_uc_token_sessions(&connection, &username)
            .await
            .expect("revoke");
        assert_eq!(removed, vec![session_id.clone()]);
        assert!(!store.is_logged_in(&session_id).await);
        assert!(store.is_logged_in(&other_id).await);
        revoke_uc_token_sessions(&connection, &other)
            .await
            .expect("cleanup other");
    }
}
