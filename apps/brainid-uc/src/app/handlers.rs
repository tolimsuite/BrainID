use std::sync::Arc;

use axum::extract::rejection::QueryRejection;
use axum::extract::{Query, State};
use axum::http::HeaderMap;
use axum::response::{IntoResponse, Response};
use brainid_core::web;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{DEFAULT_CURRENT, DEFAULT_PAGE_SIZE, PageModel};
use brainid_support::result::ApiRestResult;
use serde::Deserialize;

use crate::AppState;
use crate::error::{ApiError, FieldViolation};
use crate::session::authenticate;
use crate::user::{PostgresUserStore, UserService};

use super::model::{AppLoginState, GetAppGroupListQuery, GetAppListQuery};
use super::service::AppService;
use super::store::PostgresAppStore;

fn build_app_service(state: &AppState) -> AppService {
    AppService::new(
        Arc::new(PostgresAppStore::new(state.pool.clone())),
        AppService::default_catalog(),
        crate::uc_public_base_url(),
    )
}

fn user_service(state: &AppState) -> UserService {
    UserService::new(Arc::new(PostgresUserStore::new(state.pool.clone())))
}

#[derive(Debug, Default, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppListQueryParams {
    pub name: Option<String>,
    pub group_id: Option<String>,
    pub protocol: Option<String>,
    pub current: Option<i32>,
    pub page_size: Option<i32>,
}

#[derive(Debug, Default, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UcAppListQueryParams {
    pub name: Option<String>,
    pub group_id: Option<String>,
    pub protocol: Option<String>,
    pub login_state: Option<String>,
    pub current: Option<i32>,
    pub page_size: Option<i32>,
}

#[derive(Debug, Default, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppCountQuery {
    pub group_id: Option<String>,
}

fn query_value<T>(query: Result<Query<T>, QueryRejection>) -> Result<T, Response> {
    query.map(|Query(value)| value).map_err(|rejection| {
        ApiError::rejection(rejection.status(), rejection.body_text()).into_response()
    })
}

pub async fn app_count(
    State(state): State<AppState>,
    headers: HeaderMap,
    query: Result<Query<AppCountQuery>, QueryRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let query = query_value(query)?;
    let subjects = user_service(&state)
        .subject_ids(&auth.user.id)
        .await
        .map_err(|error| error.into_response())?;
    let count = build_app_service(&state)
        .get_catalog_app_count(&auth.user.id, &subjects, query.group_id.as_deref())
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(count.to_string())))
}

pub async fn app_list(
    State(state): State<AppState>,
    headers: HeaderMap,
    query: Result<Query<UcAppListQueryParams>, QueryRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let query = query_value(query)?;
    let page_model = PageModel {
        current: query.current.unwrap_or(DEFAULT_CURRENT),
        page_size: query.page_size.unwrap_or(DEFAULT_PAGE_SIZE),
        ..PageModel::default()
    };
    if let Err(violations) = page_model.validate() {
        let fields: Vec<FieldViolation> = violations
            .iter()
            .map(|violation| FieldViolation::new(violation.field, violation.message_key))
            .collect();
        return Err(ApiError::Validation(fields).into_response());
    }
    let subjects = user_service(&state)
        .subject_ids(&auth.user.id)
        .await
        .map_err(|error| error.into_response())?;
    let protocol = match query.protocol.as_deref() {
        Some(value) => Some(
            brainid_communal::enums::app::AppProtocol::from_code(&value.to_ascii_uppercase())
                .ok_or_else(|| {
                    ApiError::bad_request(Messages::get0("error.communal.enum.type_not_found"))
                        .into_response()
                })?,
        ),
        None => None,
    };
    let login_state = match query.login_state.as_deref() {
        Some(value) => AppLoginState::from_code(value).ok_or_else(|| {
            ApiError::bad_request(Messages::get0("error.communal.enum.type_not_found"))
                .into_response()
        })?,
        None => AppLoginState::All,
    };
    let page = build_app_service(&state)
        .get_app_list_with_login_state(
            &auth.user.id,
            &subjects,
            GetAppListQuery {
                name: query.name,
                group_id: query.group_id,
                protocol,
            },
            login_state,
            page_model,
        )
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(page)))
}

pub async fn app_group_list(
    State(state): State<AppState>,
    headers: HeaderMap,
    query: Result<Query<GetAppGroupListQuery>, QueryRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let query = query_value(query)?;
    let subjects = user_service(&state)
        .subject_ids(&auth.user.id)
        .await
        .map_err(|error| error.into_response())?;
    let list = build_app_service(&state)
        .get_app_group_list(&subjects, query)
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(list)))
}
