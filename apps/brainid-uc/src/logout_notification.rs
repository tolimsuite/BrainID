use brainid_support::i18n::Messages;

use crate::AppState;
use crate::error::ApiError;

async fn provider_session_hash(
    state: &AppState,
    session_id: &str,
) -> Result<Option<String>, ApiError> {
    let entry = state
        .oidc_client
        .store
        .get_registry_entry(session_id)
        .await?;
    Ok(entry
        .and_then(|entry| entry.provider_session_id)
        .filter(|value| !value.trim().is_empty()))
}

pub(crate) async fn register_session_application(
    state: &AppState,
    session_id: &str,
    app_id: &str,
    user_id: &str,
    protocol: &str,
) {
    let session_hash = match provider_session_hash(state, session_id).await {
        Ok(Some(session_hash)) => session_hash,
        Ok(None) => return,
        Err(error) => {
            tracing::warn!(
                error = ?error,
                "{}",
                Messages::get(
                    "log.uc.logout_notification.register_failed",
                    &[format!("{error:?}")]
                )
            );
            return;
        }
    };
    if let Err(error) = brainid_core::logout_notification::register_session_application(
        &state.pool,
        &session_hash,
        app_id,
        user_id,
        protocol,
    )
    .await
    {
        tracing::warn!(
            error = ?error,
            "{}",
            Messages::get(
                "log.uc.logout_notification.register_failed",
                &[error.to_string()]
            )
        );
    }
}

pub(crate) async fn terminate_central_session(state: &AppState, session_id: &str, username: &str) {
    let session_hash = match provider_session_hash(state, session_id).await {
        Ok(Some(session_hash)) => session_hash,
        Ok(None) => return,
        Err(error) => {
            tracing::warn!(
                error = ?error,
                "{}",
                Messages::get(
                    "log.uc.logout_notification.terminate_failed",
                    &[format!("{error:?}")]
                )
            );
            return;
        }
    };
    let notifier = state
        .rabbitmq
        .as_ref()
        .map(|factory| factory.session_revoked_notifier());
    if let Err(error) = brainid_core::logout_notification::terminate_central_session(
        &state.pool,
        &state.redis,
        username,
        &session_hash,
        notifier.as_deref(),
    )
    .await
    {
        tracing::warn!(
            %error,
            "{}",
            Messages::get(
                "log.uc.logout_notification.terminate_failed",
                &[error.to_string()]
            )
        );
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Arc;

    use super::*;
    use crate::oidc_client::{MemoryOidcClientStore, OidcClientStore, OidcSessionEntry};

    fn entry(session_id: &str, provider_session_id: Option<&str>) -> OidcSessionEntry {
        OidcSessionEntry {
            session_id: session_id.to_string(),
            authorities: Default::default(),
            subject: None,
            issuer: None,
            audience: None,
            provider_session_id: provider_session_id.map(str::to_string),
        }
    }

    #[tokio::test]
    async fn reads_provider_session_hash_from_the_client_registry() {
        let store = Arc::new(MemoryOidcClientStore::new());
        store
            .save_registry_entry(&entry("uc-session", Some("auth-session-hash")))
            .await
            .unwrap();
        let state = crate::test_state_with_store(store.clone());
        assert_eq!(
            provider_session_hash(&state, "uc-session").await.unwrap(),
            Some("auth-session-hash".to_string())
        );
        assert_eq!(
            provider_session_hash(&state, "missing").await.unwrap(),
            None
        );
        store
            .save_registry_entry(&entry("blank", Some("   ")))
            .await
            .unwrap();
        assert_eq!(provider_session_hash(&state, "blank").await.unwrap(), None);
    }
}
