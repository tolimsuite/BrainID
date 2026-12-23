use std::sync::Arc;

use axum::Json;
use axum::extract::rejection::{JsonRejection, PathRejection};
use axum::extract::{Path, State};
use axum::http::{HeaderMap, StatusCode};
use axum::response::{IntoResponse, Response};
use brainid_core::web;
use brainid_support::result::ApiRestResult;

use crate::AppState;
use crate::error::ApiError;
use crate::session::authenticate;

use super::model::AppAccountRequest;
use super::service::AppAccountService;
use super::store::PostgresAppAccountStore;

pub fn build_app_account_service(state: &AppState) -> AppAccountService {
    AppAccountService::new(Arc::new(PostgresAppAccountStore::new(state.pool.clone())))
}

fn json_body<T: serde::de::DeserializeOwned>(
    body: Result<Json<T>, JsonRejection>,
) -> Result<T, Response> {
    match body {
        Ok(Json(value)) => Ok(value),
        Err(rejection) => {
            Err(ApiError::rejection(rejection.status(), rejection.body_text()).into_response())
        }
    }
}

fn path_value(path: Result<Path<String>, PathRejection>) -> Result<String, Response> {
    path.map(|Path(value)| value).map_err(|rejection| {
        ApiError::rejection(StatusCode::BAD_REQUEST, rejection.body_text()).into_response()
    })
}

pub async fn get_app_account_list(
    State(state): State<AppState>,
    headers: HeaderMap,
    app_id: Result<Path<String>, PathRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let app_id = path_value(app_id)?;
    let service = build_app_account_service(&state);
    let list = service
        .get_app_account_list(&auth.user.id, &app_id)
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(list)))
}

pub async fn create_app_account(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Result<Json<AppAccountRequest>, JsonRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let request = json_body(body)?;
    request.validate().map_err(|error| error.into_response())?;
    let service = build_app_account_service(&state);
    let result = service
        .create_app_account(&auth.user.id, request)
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn activate_default(
    State(state): State<AppState>,
    headers: HeaderMap,
    id: Result<Path<String>, PathRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let id = path_value(id)?;
    let service = build_app_account_service(&state);
    let result = service
        .update_app_account_default(&auth.user.id, &id, true)
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn deactivate_default(
    State(state): State<AppState>,
    headers: HeaderMap,
    id: Result<Path<String>, PathRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let id = path_value(id)?;
    let service = build_app_account_service(&state);
    let result = service
        .update_app_account_default(&auth.user.id, &id, false)
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn delete_app_account(
    State(state): State<AppState>,
    headers: HeaderMap,
    id: Result<Path<String>, PathRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let id = path_value(id)?;
    let service = build_app_account_service(&state);
    let result = service
        .delete_app_account(&auth.user.id, &id)
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}
