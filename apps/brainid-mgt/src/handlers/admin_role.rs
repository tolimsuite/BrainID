use std::collections::HashMap;

use axum::extract::{Extension, Path, Query, State};
use axum::response::Response;
use axum::routing::{delete, get, post};
use axum::{Json, Router};
use brainid_core::web::API_PREFIX;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::PageModel;

use crate::admin_guard::AdminIdentity;
use crate::handlers::{ApiError, ApiResult};
use crate::models::admin_role::{AdminRoleCreateParam, AdminRoleUpdateParam};
use crate::services::admin_role::{self as svc, AdminRoleError};
use crate::services::wire::ok_response;
use crate::state::AppState;

impl From<AdminRoleError> for ApiError {
    fn from(value: AdminRoleError) -> Self {
        match value {
            AdminRoleError::Domain(exception) => ApiError(exception),
            AdminRoleError::Database(error) => ApiError::from(error),
        }
    }
}

fn actor(identity: &AdminIdentity) -> String {
    identity
        .username
        .clone()
        .or_else(|| identity.user_id.clone())
        .unwrap_or_else(|| "SYSTEM".to_string())
}

fn parse_page(query: &HashMap<String, String>) -> PageModel {
    let mut page = PageModel::default();
    if let Some(value) = query
        .get("current")
        .and_then(|value| value.parse::<i32>().ok())
    {
        page.current = value;
    }
    if let Some(value) = query
        .get("pageSize")
        .and_then(|value| value.parse::<i32>().ok())
    {
        page.page_size = value;
    }
    page
}

fn validate_page(page: &PageModel) -> ApiResult<()> {
    if let Err(violations) = page.validate() {
        let messages: Vec<String> = violations.iter().map(|v| v.message()).collect();
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    Ok(())
}

async fn role_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let result = svc::list_roles(&state.pool, &page, query.get("name").map(String::as_str)).await?;
    Ok(ok_response(result))
}

async fn role_get(State(state): State<AppState>, Path(id): Path<String>) -> ApiResult<Response> {
    Ok(ok_response(svc::get_role(&state.pool, &id).await?))
}

async fn role_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AdminRoleCreateParam>,
) -> ApiResult<Response> {
    let result = svc::create_role(
        &state.pool,
        &actor(&identity),
        &param,
        identity.is_super_admin(),
        &identity.permissions,
    )
    .await?;
    Ok(ok_response(result))
}

async fn role_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
    Json(param): Json<AdminRoleUpdateParam>,
) -> ApiResult<Response> {
    let result = svc::update_role(
        &state.pool,
        &actor(&identity),
        &id,
        &param,
        identity.is_super_admin(),
        &identity.permissions,
    )
    .await?;
    Ok(ok_response(result))
}

async fn role_delete(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    svc::delete_role(
        &state.pool,
        &id,
        identity.is_super_admin(),
        &identity.permissions,
    )
    .await?;
    Ok(ok_response(true))
}

async fn role_enable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    svc::set_role_enabled(
        &state.pool,
        &actor(&identity),
        &id,
        true,
        identity.is_super_admin(),
        &identity.permissions,
    )
    .await?;
    Ok(ok_response(true))
}

async fn role_disable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    svc::set_role_enabled(
        &state.pool,
        &actor(&identity),
        &id,
        false,
        identity.is_super_admin(),
        &identity.permissions,
    )
    .await?;
    Ok(ok_response(true))
}

async fn permission_list() -> ApiResult<Response> {
    Ok(ok_response(svc::permission_catalog()))
}

async fn current_admin(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
) -> ApiResult<Response> {
    let Some(user_id) = identity.user_id.as_deref() else {
        return Err(ApiError(BrainIdException::with_status(
            Messages::get0("error.mgt.user.not_found"),
            404,
        )));
    };
    Ok(ok_response(
        svc::current_admin_result(&state.pool, user_id).await?,
    ))
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/setting/administrator/role/list"),
            get(role_list),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/role/get/{{id}}"),
            get(role_get),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/role/create"),
            post(role_create),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/role/update/{{id}}"),
            post(role_update),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/role/delete/{{id}}"),
            delete(role_delete),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/role/enable/{{id}}"),
            post(role_enable),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/role/disable/{{id}}"),
            post(role_disable),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/permission/list"),
            get(permission_list),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/current"),
            get(current_admin),
        )
}
