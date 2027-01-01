use axum::extract::rejection::QueryRejection;
use axum::extract::{Query, State};
use axum::response::{IntoResponse, Response};
use brainid_core::web;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use brainid_uc::error::ApiError;
use brainid_uc::session::SessionRemoveQuery;

use crate::AppState;
use crate::principal::OpenApiPrincipal;

fn delegated_identity(principal: &OpenApiPrincipal) -> Result<(String, String), Response> {
    let user_id = principal.user_id().map(str::to_string).ok_or_else(|| {
        ApiError::unauthorized(Messages::get0("error.uc.access_denied")).into_response()
    })?;
    let username = principal
        .user
        .as_ref()
        .and_then(|user| user.username.as_deref())
        .map(str::trim)
        .filter(|name| !name.is_empty())
        .map(str::to_string)
        .unwrap_or_else(|| user_id.clone());
    Ok((user_id, username))
}

pub async fn session_list(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
) -> Response {
    let (user_id, _) = match delegated_identity(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    match brainid_uc::session::session_list_for_user(&state.uc, &user_id, "").await {
        Ok(list) => web::json_response(&ApiRestResult::ok(list)),
        Err(error) => error.into_response(),
    }
}

pub async fn session_remove(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    query: Result<Query<SessionRemoveQuery>, QueryRejection>,
) -> Response {
    remove_sessions(state, principal, query, false).await
}

pub async fn session_device_remove(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    query: Result<Query<SessionRemoveQuery>, QueryRejection>,
) -> Response {
    remove_sessions(state, principal, query, true).await
}

async fn remove_sessions(
    state: AppState,
    principal: OpenApiPrincipal,
    query: Result<Query<SessionRemoveQuery>, QueryRejection>,
    device_only: bool,
) -> Response {
    let (user_id, username) = match delegated_identity(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let query = match query {
        Ok(Query(value)) => value,
        Err(rejection) => {
            return ApiError::rejection(rejection.status(), rejection.body_text()).into_response();
        }
    };
    match brainid_uc::session::remove_owned_sessions_for_user(
        &state.uc,
        &user_id,
        &username,
        None,
        &query,
        device_only,
    )
    .await
    {
        Ok(()) => web::json_response(&ApiRestResult::<()>::ok_empty()),
        Err(error) => error.into_response(),
    }
}
