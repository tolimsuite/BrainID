use std::sync::Arc;

use axum::Json;
use axum::extract::rejection::{JsonRejection, PathRejection, QueryRejection};
use axum::extract::{Path, Query, State};
use axum::http::{HeaderMap, StatusCode};
use axum::response::{IntoResponse, Response};
use brainid_core::web;
use brainid_support::repository::page::{DEFAULT_CURRENT, DEFAULT_PAGE_SIZE, PageModel};
use brainid_support::result::ApiRestResult;

use crate::AppState;
use crate::error::{ApiError, FieldViolation};
use crate::session::authenticate;
use crate::user::{PostgresUserStore, UserService};

use super::model::{AppAccessRequestCreateParam, MyAccessRequestQuery};
use super::service::{AppAccessRequestService, parse_status_filter};
use super::store::PostgresAppAccessRequestStore;

pub fn build_app_access_request_service(state: &AppState) -> AppAccessRequestService {
    AppAccessRequestService::new(Arc::new(PostgresAppAccessRequestStore::new(
        state.pool.clone(),
    )))
}

fn user_service(state: &AppState) -> UserService {
    UserService::new(Arc::new(PostgresUserStore::new(state.pool.clone())))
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

fn query_value<T>(query: Result<Query<T>, QueryRejection>) -> Result<T, Response> {
    query.map(|Query(value)| value).map_err(|rejection| {
        ApiError::rejection(rejection.status(), rejection.body_text()).into_response()
    })
}

fn page_model(query: &MyAccessRequestQuery) -> Result<PageModel, Response> {
    let page = PageModel {
        current: query.current.unwrap_or(DEFAULT_CURRENT),
        page_size: query.page_size.unwrap_or(DEFAULT_PAGE_SIZE),
        ..PageModel::default()
    };
    if let Err(violations) = page.validate() {
        let fields: Vec<FieldViolation> = violations
            .iter()
            .map(|violation| FieldViolation::new(violation.field, violation.message_key))
            .collect();
        return Err(ApiError::Validation(fields).into_response());
    }
    Ok(page)
}

async fn actor(state: &AppState, headers: &HeaderMap) -> Result<(String, String), Response> {
    let auth = authenticate(state, headers).await?;
    let actor = if auth.user.username.trim().is_empty() {
        auth.user.id.clone()
    } else {
        auth.user.username.clone()
    };
    Ok((auth.user.id, actor))
}

pub async fn create(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Result<Json<AppAccessRequestCreateParam>, JsonRejection>,
) -> Result<Response, Response> {
    let (user_id, actor) = actor(&state, &headers).await?;
    let request = json_body(body)?;
    request.validate().map_err(|error| error.into_response())?;
    let subjects = user_service(&state)
        .subject_ids(&user_id)
        .await
        .map_err(|error| error.into_response())?;
    let result = build_app_access_request_service(&state)
        .create_request(&user_id, &actor, &subjects, &request)
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn cancel(
    State(state): State<AppState>,
    headers: HeaderMap,
    id: Result<Path<String>, PathRejection>,
) -> Result<Response, Response> {
    let (user_id, actor) = actor(&state, &headers).await?;
    let id = path_value(id)?;
    let result = build_app_access_request_service(&state)
        .cancel_request(&user_id, &actor, &id)
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(result)))
}

pub async fn my_list(
    State(state): State<AppState>,
    headers: HeaderMap,
    query: Result<Query<MyAccessRequestQuery>, QueryRejection>,
) -> Result<Response, Response> {
    let (user_id, _) = actor(&state, &headers).await?;
    let query = query_value(query)?;
    let page = page_model(&query)?;
    let status =
        parse_status_filter(query.status.as_deref()).map_err(|error| error.into_response())?;
    let page = build_app_access_request_service(&state)
        .list_my_requests(&user_id, status, &page)
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(page)))
}
