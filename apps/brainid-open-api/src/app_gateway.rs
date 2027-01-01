use std::collections::HashMap;
use std::sync::Arc;

use axum::Json;
use axum::extract::rejection::{JsonRejection, QueryRejection};
use axum::extract::{Path, Query, RawQuery, State};
use axum::response::{IntoResponse, Response};
use brainid_communal::enums::app::AppProtocol;
use brainid_core::web;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{DEFAULT_CURRENT, DEFAULT_PAGE_SIZE, PageModel};
use brainid_support::result::ApiRestResult;
use brainid_uc::app::handlers::{AppCountQuery, AppListQueryParams};
use brainid_uc::app::model::{GetAppGroupListQuery, GetAppListQuery};
use brainid_uc::app::service::AppService;
use brainid_uc::app::store::PostgresAppStore;
use brainid_uc::app_access_request::model::{AppAccessRequestCreateParam, MyAccessRequestQuery};
use brainid_uc::app_access_request::service::parse_status_filter;
use brainid_uc::error::{ApiError as UcApiError, FieldViolation};
use brainid_uc::user::{PostgresUserStore, UserService};

use crate::AppState;
use crate::principal::OpenApiPrincipal;

fn user_id(principal: &OpenApiPrincipal) -> Result<String, Response> {
    principal.user_id().map(str::to_string).ok_or_else(|| {
        UcApiError::unauthorized(Messages::get0("error.uc.access_denied")).into_response()
    })
}

fn query_value<T>(query: Result<Query<T>, QueryRejection>) -> Result<T, Response> {
    query.map(|Query(value)| value).map_err(|rejection| {
        UcApiError::rejection(rejection.status(), rejection.body_text()).into_response()
    })
}

fn app_service(state: &AppState) -> AppService {
    AppService::new(
        Arc::new(PostgresAppStore::new(state.pool.clone())),
        AppService::default_catalog(),
        brainid_uc::uc_public_base_url(),
    )
}

async fn user_subjects(state: &AppState, user_id: &str) -> Result<Vec<String>, Response> {
    let service = UserService::new(Arc::new(PostgresUserStore::new(state.pool.clone())));
    service
        .subject_ids(user_id)
        .await
        .map_err(|error| error.into_response())
}

pub async fn app_count(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    query: Result<Query<AppCountQuery>, QueryRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let query = match query_value(query) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let subjects = match user_subjects(&state, &user_id).await {
        Ok(value) => value,
        Err(response) => return response,
    };
    match app_service(&state)
        .get_catalog_app_count(&user_id, &subjects, query.group_id.as_deref())
        .await
    {
        Ok(count) => web::json_response(&ApiRestResult::ok(count.to_string())),
        Err(error) => error.into_response(),
    }
}

fn app_list_query(query: &AppListQueryParams) -> Result<(PageModel, GetAppListQuery), Response> {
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
        return Err(UcApiError::Validation(fields).into_response());
    }
    let protocol = match query
        .protocol
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
    {
        Some(value) => {
            let protocol = AppProtocol::from_code(value).ok_or_else(|| {
                UcApiError::bad_request(Messages::get0("error.communal.enum.type_not_found"))
                    .into_response()
            })?;
            Some(protocol)
        }
        None => None,
    };
    Ok((
        page_model,
        GetAppListQuery {
            name: query.name.clone(),
            group_id: query.group_id.clone(),
            protocol,
        },
    ))
}

async fn uc_app_list(state: &AppState, user_id: &str, query: AppListQueryParams) -> Response {
    let subjects = match user_subjects(state, user_id).await {
        Ok(value) => value,
        Err(response) => return response,
    };
    let (page_model, query) = match app_list_query(&query) {
        Ok(value) => value,
        Err(response) => return response,
    };
    match app_service(state)
        .get_app_list(user_id, &subjects, query, page_model)
        .await
    {
        Ok(page) => web::json_response(&ApiRestResult::ok(page)),
        Err(error) => error.into_response(),
    }
}

fn map_to_uc_query(raw: &HashMap<String, String>) -> Result<AppListQueryParams, Response> {
    let parse_optional = |key: &str| -> Result<Option<i32>, Response> {
        match raw.get(key) {
            Some(value) if !value.trim().is_empty() => {
                value.trim().parse::<i32>().map(Some).map_err(|_| {
                    UcApiError::bad_request(Messages::get0("error.support.params.invalid"))
                        .into_response()
                })
            }
            _ => Ok(None),
        }
    };
    Ok(AppListQueryParams {
        name: raw.get("name").cloned(),
        group_id: raw.get("groupId").cloned(),
        protocol: raw.get("protocol").cloned(),
        current: parse_optional("current")?,
        page_size: parse_optional("pageSize")?,
    })
}

fn raw_query_map(raw: Option<&str>) -> HashMap<String, String> {
    url::form_urlencoded::parse(raw.unwrap_or_default().as_bytes())
        .map(|(key, value)| (key.into_owned(), value.into_owned()))
        .collect()
}

pub async fn app_list_dispatch(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    RawQuery(raw): RawQuery,
) -> Response {
    let map = raw_query_map(raw.as_deref());
    if let Some(user_id) = principal.user_id() {
        let query = match map_to_uc_query(&map) {
            Ok(value) => value,
            Err(response) => return response,
        };
        return uc_app_list(&state, user_id, query).await;
    }
    match brainid_mgt::handlers::app::app_list(State(state.mgt.clone()), Query(map)).await {
        Ok(response) => response,
        Err(error) => error.into_response(),
    }
}

pub async fn app_group_list(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    query: Result<Query<GetAppGroupListQuery>, QueryRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let query = match query_value(query) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let user_service = UserService::new(Arc::new(PostgresUserStore::new(state.pool.clone())));
    let subjects = match user_service.subject_ids(&user_id).await {
        Ok(value) => value,
        Err(error) => return error.into_response(),
    };
    match app_service(&state)
        .get_app_group_list(&subjects, query)
        .await
    {
        Ok(list) => web::json_response(&ApiRestResult::ok(list)),
        Err(error) => error.into_response(),
    }
}

fn actor_name(principal: &OpenApiPrincipal, user_id: &str) -> String {
    principal
        .user
        .as_ref()
        .and_then(|user| user.username.as_deref())
        .map(str::trim)
        .filter(|name| !name.is_empty())
        .map(str::to_string)
        .unwrap_or_else(|| user_id.to_string())
}

pub async fn access_request_create(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    body: Result<Json<AppAccessRequestCreateParam>, JsonRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let Json(request) = match body {
        Ok(value) => value,
        Err(rejection) => {
            return UcApiError::rejection(rejection.status(), rejection.body_text())
                .into_response();
        }
    };
    let actor = actor_name(&principal, &user_id);
    let subjects = match user_subjects(&state, &user_id).await {
        Ok(value) => value,
        Err(response) => return response,
    };
    let service =
        brainid_uc::app_access_request::handlers::build_app_access_request_service(&state.uc);
    match service
        .create_request(&user_id, &actor, &subjects, &request)
        .await
    {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}

pub async fn access_request_cancel(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Path(id): Path<String>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let actor = actor_name(&principal, &user_id);
    let service =
        brainid_uc::app_access_request::handlers::build_app_access_request_service(&state.uc);
    match service.cancel_request(&user_id, &actor, &id).await {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}

pub async fn access_request_my_list(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    query: Result<Query<MyAccessRequestQuery>, QueryRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let query = match query_value(query) {
        Ok(value) => value,
        Err(response) => return response,
    };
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
        return UcApiError::Validation(fields).into_response();
    }
    let status = match parse_status_filter(query.status.as_deref()) {
        Ok(value) => value,
        Err(error) => return error.into_response(),
    };
    let service =
        brainid_uc::app_access_request::handlers::build_app_access_request_service(&state.uc);
    match service
        .list_my_requests(&user_id, status, &page_model)
        .await
    {
        Ok(page) => web::json_response(&ApiRestResult::ok(page)),
        Err(error) => error.into_response(),
    }
}

pub async fn app_accounts(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Path(app_id): Path<String>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let service = brainid_uc::app_account::handlers::build_app_account_service(&state.uc);
    match service.get_app_account_list(&user_id, &app_id).await {
        Ok(list) => web::json_response(&ApiRestResult::ok(list)),
        Err(error) => error.into_response(),
    }
}

pub async fn login_config(State(state): State<AppState>) -> Response {
    let rows = sqlx::query_as::<_, (String, String, String, String)>(
        "SELECT code_, name_, type_, category_ FROM brainid_identity_provider WHERE is_enabled = TRUE AND is_displayed = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY create_time, id_",
    )
    .fetch_all(&state.pool)
    .await;
    match rows {
        Ok(rows) => {
            let entities: Vec<brainid_communal::entity::authn::IdentityProviderEntity> = rows
                .into_iter()
                .map(|(code, name, provider_type, category)| {
                    brainid_communal::entity::authn::IdentityProviderEntity {
                        code: Some(code),
                        name: Some(name),
                        r#type: Some(provider_type),
                        category: Some(category),
                        ..brainid_communal::entity::authn::IdentityProviderEntity::default()
                    }
                })
                .collect();
            web::json_response(&ApiRestResult::ok(brainid_auth::oidc::to_login_config(
                &entities,
            )))
        }
        Err(error) => {
            tracing::error!(%error, "{}", Messages::get0("log.auth.login_config.query_failed"));
            web::json_response(&ApiRestResult::<()>::err())
        }
    }
}
