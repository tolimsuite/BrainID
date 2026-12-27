use std::sync::Arc;

use axum::Json;
use axum::extract::rejection::{JsonRejection, PathRejection};
use axum::extract::{Path, State};
use axum::http::{HeaderMap, StatusCode};
use axum::response::{IntoResponse, Response};
use brainid_core::context::ServerProperties;
use brainid_core::web;
use brainid_support::result::ApiRestResult;
use serde::de::DeserializeOwned;

use crate::AppState;
use crate::error::ApiError;
use crate::password::DefaultPasswordEncoder;
use crate::runtime::{RedisMessageGateway, RedisSessionTerminator};
use crate::session::authenticate;

use super::model::{
    ChangeEmailRequest, ChangePasswordRequest, ChangePhoneRequest, PrepareChangeEmailRequest,
    PrepareChangePasswordRequest, PrepareChangePhoneRequest, ResetPasswordRequest,
    UpdateUserInfoRequest,
};
use super::service::AccountService;
use super::store::{PostgresAccountStore, PostgresPasswordPolicy};

pub fn auth_public_base_url() -> String {
    let value = ServerProperties::from_env().auth_public_base_url;
    if value.trim().is_empty() {
        "http://localhost:1990".to_string()
    } else {
        value.trim_end_matches('/').to_string()
    }
}

pub fn build_account_service(state: &AppState) -> AccountService {
    AccountService::new(
        Arc::new(PostgresAccountStore::new(state.pool.clone())),
        Arc::new(DefaultPasswordEncoder),
        Arc::new(PostgresPasswordPolicy::new(state.pool.clone())),
        Arc::new(RedisMessageGateway::new(
            state.pool.clone(),
            state.rabbitmq.clone(),
        )),
        Arc::new(RedisSessionTerminator::new(
            state.redis.clone(),
            state
                .rabbitmq
                .as_ref()
                .map(|factory| factory.session_revoked_notifier()),
            state.pool.clone(),
        )),
        auth_public_base_url(),
    )
}

fn json_body<T: DeserializeOwned>(body: Result<Json<T>, JsonRejection>) -> Result<T, Response> {
    match body {
        Ok(Json(value)) => Ok(value),
        Err(rejection) => {
            Err(ApiError::rejection(rejection.status(), rejection.body_text()).into_response())
        }
    }
}

fn error_response(error: ApiError) -> Response {
    error.into_response()
}

pub async fn change_info(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Result<Json<UpdateUserInfoRequest>, JsonRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let request = json_body(body)?;
    let service = build_account_service(&state);
    let result = service
        .change_info(&auth.user.id, request)
        .await
        .map_err(error_response)?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn prepare_change_password(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Result<Json<PrepareChangePasswordRequest>, JsonRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let request = json_body(body)?;
    request.validate().map_err(error_response)?;
    let service = build_account_service(&state);
    let result = service
        .prepare_change_password(&auth.user.id, request)
        .await
        .map_err(error_response)?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn change_password(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Result<Json<ChangePasswordRequest>, JsonRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let request = json_body(body)?;
    request.validate().map_err(error_response)?;
    let service = build_account_service(&state);
    let result = service
        .change_password(&auth.user.id, request)
        .await
        .map_err(error_response)?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn reset_password(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Result<Json<ResetPasswordRequest>, JsonRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let request = json_body(body)?;
    request.validate().map_err(error_response)?;
    let service = build_account_service(&state);
    let result = service
        .reset_password(&auth.user.id, request)
        .await
        .map_err(error_response)?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn prepare_change_phone(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Result<Json<PrepareChangePhoneRequest>, JsonRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let request = json_body(body)?;
    request.validate().map_err(error_response)?;
    let service = build_account_service(&state);
    let result = service
        .prepare_change_phone(&auth.user.id, request)
        .await
        .map_err(error_response)?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn change_phone(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Result<Json<ChangePhoneRequest>, JsonRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let request = json_body(body)?;
    request.validate().map_err(error_response)?;
    let service = build_account_service(&state);
    let result = service
        .change_phone(&auth.user.id, request)
        .await
        .map_err(error_response)?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn prepare_change_email(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Result<Json<PrepareChangeEmailRequest>, JsonRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let request = json_body(body)?;
    request.validate().map_err(error_response)?;
    let service = build_account_service(&state);
    let result = service
        .prepare_change_email(&auth.user.id, request)
        .await
        .map_err(error_response)?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn change_email(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Result<Json<ChangeEmailRequest>, JsonRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let request = json_body(body)?;
    request.validate().map_err(error_response)?;
    let service = build_account_service(&state);
    let result = service
        .change_email(&auth.user.id, request)
        .await
        .map_err(error_response)?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn bound_idp(
    State(state): State<AppState>,
    headers: HeaderMap,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let service = build_account_service(&state);
    let result = service
        .get_bound_idp_list(&auth.user.id)
        .await
        .map_err(error_response)?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn unbind_idp(
    State(state): State<AppState>,
    headers: HeaderMap,
    id: Result<Path<String>, PathRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let Path(id) = id.map_err(|rejection| {
        ApiError::rejection(StatusCode::BAD_REQUEST, rejection.body_text()).into_response()
    })?;
    let service = build_account_service(&state);
    let result = service
        .unbind_idp(&auth.user.id, &id)
        .await
        .map_err(error_response)?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}
