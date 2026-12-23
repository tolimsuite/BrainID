use axum::extract::{Request, State};
use axum::middleware::Next;
use axum::response::Response;

use crate::AppState;
use crate::error::ServiceError;
use crate::lock_specs::LOCK_SPECS;

/// legacy controller-level `@Lock` aspect for the Open API routes.
pub async fn lock_middleware(
    State(state): State<AppState>,
    request: Request,
    next: Next,
) -> Response {
    match brainid_core::lock::acquire_request_lock(&state.redis, LOCK_SPECS, request).await {
        Ok((request, lease)) => {
            let response = next.run(request).await;
            if let Some(lease) = lease
                && let Err(error) = lease.release().await
            {
                tracing::warn!(
                    error = %error,
                    "{}",
                    brainid_support::i18n::Messages::get0("log.support.lock.release_failed")
                );
            }
            response
        }
        Err(error) => {
            crate::http::service_error_response(ServiceError::Internal(error.to_string()))
        }
    }
}
