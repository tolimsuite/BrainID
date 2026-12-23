use brainid_core::security::session_termination::{
    RedisSessionNamespaceStore, expire_all_sessions_except,
    terminate_indexed_sessions_for_username, terminate_indexed_sessions_for_username_with_notifier,
};
use chrono::Utc;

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
    let now = Utc::now();
    let notifier = state
        .rabbitmq
        .as_ref()
        .map(|factory| factory.session_revoked_notifier());
    terminate_indexed_sessions_for_username_with_notifier(
        &store,
        AUTH_SESSION_NAMESPACE,
        username,
        now,
        notifier.as_deref(),
    )
    .await?;
    terminate_indexed_sessions_for_username(&store, MGT_SESSION_NAMESPACE, username, now).await?;
    Ok(())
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
