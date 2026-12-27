use brainid_core::security::session_termination::hash_session_id;
use brainid_support::i18n::Messages;

use crate::AppState;

pub(crate) async fn register_session_application(
    state: &AppState,
    session_id: &str,
    app_id: &str,
    user_id: &str,
    protocol: &str,
) {
    let session_hash = hash_session_id(session_id);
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

pub(crate) async fn terminate_central_session(state: &AppState, _session_id: &str, username: &str) {
    let notifier = state
        .rabbitmq
        .as_ref()
        .map(|factory| factory.session_revoked_notifier());
    if let Err(error) = brainid_core::logout_notification::terminate_all_sessions_for_username(
        &state.pool,
        &state.redis,
        username,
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
