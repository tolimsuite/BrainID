use std::collections::HashMap;

use axum::extract::{Extension, Path, Query, State};
use axum::response::Response;
use axum::routing::{delete, get, post, put};
use axum::{Json, Router};
use brainid_communal::enums::{CheckValidityType, UserStatus};
use brainid_core::web::API_PREFIX;
use brainid_support::constant::DEFAULT_ADMIN_USERNAME;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel, Pagination};
use brainid_support::util::phone::{get_phone_area_code, get_phone_number};
use sqlx::{Postgres, QueryBuilder};

use crate::admin_guard::AdminIdentity;
use crate::handlers::db;
use crate::handlers::{ApiError, ApiResult};
use crate::models::setting::{
    AdministratorAssignRolesParam, AdministratorCreateParam, AdministratorResetPasswordParam,
    AdministratorUpdateParam,
};
use crate::services::admin_role as admin_role_svc;
use crate::services::setting as svc;
use crate::services::wire::{ok_response, page_response};
use crate::state::AppState;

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

async fn load_administrator(
    state: &AppState,
    id: &str,
) -> ApiResult<Option<brainid_communal::entity::account::UserEntity>> {
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_user WHERE id_ = $1 AND user_type = 'admin' AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::USER_COLUMNS
    ))
    .bind(id)
    .fetch_optional(&state.pool)
    .await?;
    Ok(match row {
        Some(row) => Some(db::user_from_row(&row)?),
        None => None,
    })
}

async fn administrator_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {} FROM brainid_user WHERE user_type = 'admin' AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::USER_COLUMNS
    ));
    if let Some(username) = query
        .get("username")
        .filter(|value| !value.trim().is_empty())
    {
        list_builder
            .push(" AND username_ LIKE ")
            .push_bind(format!("%{username}%"));
    }
    if let Some(full_name) = query
        .get("fullName")
        .filter(|value| !value.trim().is_empty())
    {
        list_builder
            .push(" AND full_name LIKE ")
            .push_bind(format!("%{full_name}%"));
    }
    if let Some(phone) = query.get("phone").filter(|value| !value.trim().is_empty()) {
        list_builder
            .push(" AND phone_ LIKE ")
            .push_bind(format!("%{phone}%"));
    }
    if let Some(email) = query.get("email").filter(|value| !value.trim().is_empty()) {
        list_builder
            .push(" AND email_ LIKE ")
            .push_bind(format!("%{email}%"));
    }
    list_builder.push(" ORDER BY update_time DESC NULLS LAST LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    let mut user_ids = Vec::new();
    for row in &rows {
        let user = db::user_from_row(row)?;
        if let Some(id) = user.base.id.clone() {
            user_ids.push(id);
        }
        items.push(svc::administrator_list_result(&user));
    }
    let roles_by_user =
        admin_role_svc::load_administrator_roles_map(&state.pool, &user_ids).await?;
    for item in &mut items {
        if let Some(roles) = item.id.as_deref().and_then(|id| roles_by_user.get(id)) {
            item.role_ids = roles.role_ids.clone();
            item.roles = roles.roles.clone();
        }
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_user WHERE user_type = 'admin' AND (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    if let Some(username) = query
        .get("username")
        .filter(|value| !value.trim().is_empty())
    {
        count_builder
            .push(" AND username_ LIKE ")
            .push_bind(format!("%{username}%"));
    }
    if let Some(full_name) = query
        .get("fullName")
        .filter(|value| !value.trim().is_empty())
    {
        count_builder
            .push(" AND full_name LIKE ")
            .push_bind(format!("%{full_name}%"));
    }
    if let Some(phone) = query.get("phone").filter(|value| !value.trim().is_empty()) {
        count_builder
            .push(" AND phone_ LIKE ")
            .push_bind(format!("%{phone}%"));
    }
    if let Some(email) = query.get("email").filter(|value| !value.trim().is_empty()) {
        count_builder
            .push(" AND email_ LIKE ")
            .push_bind(format!("%{email}%"));
    }
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    let total_pages = if page.page_size <= 0 {
        0
    } else {
        i32::try_from((total + i64::from(page.page_size) - 1) / i64::from(page.page_size))
            .unwrap_or(i32::MAX)
    };
    Ok(page_response(Page::new(
        items,
        Pagination::new(total, total_pages, page.current),
    )))
}

async fn administrator_get(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let Some(entity) = load_administrator(&state, &id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.administrator.not_found",
        ))));
    };
    let mut result = svc::administrator_result(&entity);
    let roles_by_user =
        admin_role_svc::load_administrator_roles_map(&state.pool, std::slice::from_ref(&id))
            .await?;
    if let Some(roles) = roles_by_user.get(&id) {
        result.role_ids = roles.role_ids.clone();
        result.roles = roles.roles.clone();
    }
    Ok(ok_response(result))
}

async fn administrator_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AdministratorCreateParam>,
) -> ApiResult<Response> {
    let Some(user_id) = param.user_id.clone().filter(|value| !value.is_empty()) else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.administrator.user_id.required"),
        ])));
    };
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::USER_COLUMNS
    ))
    .bind(&user_id)
    .fetch_optional(&state.pool)
    .await?;
    let Some(row) = row else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.administrator.user_not_found",
        ))));
    };
    let user = db::user_from_row(&row)?;
    if user.user_type.as_ref().is_some_and(|kind| kind.is_admin()) {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.administrator.user_not_found",
        ))));
    }
    let role_ids = admin_role_svc::resolve_initial_admin_role_ids(
        &state.pool,
        param.role_ids.as_deref(),
        identity.is_super_admin(),
        &identity.permissions,
    )
    .await?;
    let mut tx = state.pool.begin().await?;
    sqlx::query(
        "UPDATE brainid_user SET user_type = 'admin', update_by = $1, update_time = CURRENT_TIMESTAMP WHERE id_ = $2",
    )
    .bind(actor(&identity))
    .bind(&user_id)
    .execute(&mut *tx)
    .await?;
    admin_role_svc::replace_admin_roles_tx(&mut tx, &user_id, &role_ids).await?;
    tx.commit().await?;
    crate::session_termination::terminate_auth_and_mgt_sessions(
        &state,
        user.username.as_deref().unwrap_or_default(),
    )
    .await?;
    Ok(ok_response(true))
}

async fn administrator_assign_roles(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AdministratorAssignRolesParam>,
) -> ApiResult<Response> {
    admin_role_svc::assign_admin_roles(
        &state.pool,
        &param,
        identity.is_super_admin(),
        &identity.permissions,
    )
    .await?;
    Ok(ok_response(true))
}

async fn administrator_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AdministratorUpdateParam>,
) -> ApiResult<Response> {
    let Some(id) = param.id.clone().filter(|value| !value.trim().is_empty()) else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.id.required"),
        ])));
    };
    let Some(entity) = load_administrator(&state, &id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.administrator.not_found",
        ))));
    };
    admin_role_svc::ensure_target_administrator_manageable(
        &state.pool,
        &id,
        identity.is_super_admin(),
        &identity.permissions,
    )
    .await?;
    let updated = svc::apply_administrator_update(&entity, &param)?;
    let actor = actor(&identity);
    sqlx::query(
        "UPDATE brainid_user SET full_name = $1, email_ = $2, email_verified = $3, phone_ = $4, phone_area_code = $5, phone_verified = $6, avatar_ = $7, remark_ = $8, update_by = $9, update_time = CURRENT_TIMESTAMP WHERE id_ = $10",
    )
    .bind(updated.full_name.clone())
    .bind(updated.email.clone())
    .bind(updated.email_verified)
    .bind(updated.phone.clone())
    .bind(updated.phone_area_code.clone())
    .bind(updated.phone_verified)
    .bind(updated.avatar.clone())
    .bind(updated.base.remark.clone())
    .bind(&actor)
    .bind(&id)
    .execute(&state.pool)
    .await?;
    Ok(ok_response(true))
}

async fn administrator_delete(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let Some(entity) = load_administrator(&state, &id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        ))));
    };
    admin_role_svc::ensure_target_administrator_manageable(
        &state.pool,
        &id,
        identity.is_super_admin(),
        &identity.permissions,
    )
    .await?;
    if entity
        .username
        .as_deref()
        .is_some_and(|name| name.eq_ignore_ascii_case(DEFAULT_ADMIN_USERNAME))
    {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        ))));
    }
    let mut tx = state.pool.begin().await?;
    sqlx::query(
        "UPDATE brainid_user SET user_type = 'user', update_by = $1, update_time = CURRENT_TIMESTAMP WHERE id_ = $2",
    )
    .bind(actor(&identity))
    .bind(&id)
    .execute(&mut *tx)
    .await?;
    admin_role_svc::replace_admin_roles_tx(&mut tx, &id, &[]).await?;
    tx.commit().await?;
    crate::session_termination::terminate_auth_and_mgt_sessions(
        &state,
        entity.username.as_deref().unwrap_or_default(),
    )
    .await?;
    Ok(ok_response(true))
}

async fn administrator_set_status(
    state: &AppState,
    id: &str,
    status: UserStatus,
    identity: &AdminIdentity,
) -> ApiResult<Response> {
    let Some(entity) = load_administrator(state, id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        ))));
    };
    admin_role_svc::ensure_target_administrator_manageable(
        &state.pool,
        id,
        identity.is_super_admin(),
        &identity.permissions,
    )
    .await?;
    if entity
        .username
        .as_deref()
        .is_some_and(|name| name.eq_ignore_ascii_case(DEFAULT_ADMIN_USERNAME))
    {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        ))));
    }
    sqlx::query(
        "UPDATE brainid_user SET status_ = $1, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $3",
    )
    .bind(status.code_str())
    .bind(actor(identity))
    .bind(id)
    .execute(&state.pool)
    .await?;
    if status == UserStatus::Disabled {
        crate::session_termination::terminate_auth_and_mgt_sessions(
            state,
            entity.username.as_deref().unwrap_or_default(),
        )
        .await?;
    }
    Ok(ok_response(true))
}

async fn administrator_enable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    administrator_set_status(&state, &id, UserStatus::Enabled, &identity).await
}

async fn administrator_disable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    administrator_set_status(&state, &id, UserStatus::Disabled, &identity).await
}

async fn administrator_param_check(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let Some(validity_type) = query
        .get("type")
        .and_then(|value| CheckValidityType::from_code(value))
    else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.validation_type.required"),
        ])));
    };
    let Some(value) = query.get("value").filter(|value| !value.is_empty()) else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.verification_value.required"),
        ])));
    };
    let existing = match query.get("id").filter(|value| !value.is_empty()) {
        Some(id) => {
            let row = sqlx::query(&format!(
                "SELECT {} FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
                db::USER_COLUMNS
            ))
            .bind(id)
            .fetch_optional(&state.pool)
            .await?;
            match row {
                Some(row) => db::user_from_row(&row)?,
                None => Default::default(),
            }
        }
        None => Default::default(),
    };
    let exclude = query.get("id").map(String::as_str);
    let result = match validity_type {
        CheckValidityType::Email => {
            existing.email.as_deref() == Some(value.as_str())
                || sqlx::query_scalar::<_, i64>(
                    "SELECT COUNT(*) FROM brainid_user WHERE email_ = $1 AND ($2::text IS NULL OR id_ <> $2) AND (is_deleted IS NULL OR is_deleted = FALSE)",
                )
                .bind(value)
                .bind(exclude)
                .fetch_one(&state.pool)
                .await?
                    == 0
        }
        CheckValidityType::Username => {
            existing.username.as_deref() == Some(value.as_str())
                || sqlx::query_scalar::<_, i64>(
                    "SELECT COUNT(*) FROM brainid_user WHERE username_ = $1 AND ($2::text IS NULL OR id_ <> $2) AND (is_deleted IS NULL OR is_deleted = FALSE)",
                )
                .bind(value)
                .bind(exclude)
                .fetch_one(&state.pool)
                .await?
                    == 0
        }
        CheckValidityType::Phone => {
            if value.replace('+', "")
                == format!(
                    "{}{}",
                    existing.phone_area_code.clone().unwrap_or_default(),
                    existing.phone.clone().unwrap_or_default()
                )
            {
                true
            } else {
                let area = get_phone_area_code(value).map_err(|_| {
                    ApiError(BrainIdException::new(Messages::get0(
                        "error.mgt.account.phone_validation_failed",
                    )))
                })?;
                let national = get_phone_number(value).map_err(|_| {
                    ApiError(BrainIdException::new(Messages::get0(
                        "error.mgt.account.phone_validation_failed",
                    )))
                })?;
                sqlx::query_scalar::<_, i64>(
                    "SELECT COUNT(*) FROM brainid_user WHERE phone_ = $1 AND phone_area_code = $2 AND ($3::text IS NULL OR id_ <> $3) AND (is_deleted IS NULL OR is_deleted = FALSE)",
                )
                .bind(&national)
                .bind(&area)
                .bind(exclude)
                .fetch_one(&state.pool)
                .await?
                    == 0
            }
        }
        CheckValidityType::Name | CheckValidityType::Code => false,
    };
    Ok(ok_response(result))
}

fn validate_reset_password_param(param: &AdministratorResetPasswordParam) -> ApiResult<()> {
    let mut messages = Vec::new();
    if param
        .id
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.id.required"));
    }
    if param
        .password
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.password.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    Ok(())
}

async fn administrator_reset_password(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AdministratorResetPasswordParam>,
) -> ApiResult<Response> {
    validate_reset_password_param(&param)?;
    let id = param.id.clone().unwrap_or_default();
    let plain = param.password.clone().unwrap_or_default();
    let Some(entity) = load_administrator(&state, &id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.administrator.reset_password_failed_not_found",
        ))));
    };
    admin_role_svc::ensure_target_administrator_manageable(
        &state.pool,
        &id,
        identity.is_super_admin(),
        &identity.permissions,
    )
    .await?;
    let stored = entity.password.clone().unwrap_or_default();
    if crate::services::account::matches_password_blocking(plain.clone(), stored).await {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.new_password_must_differ",
        ))));
    }
    crate::password::validate_password_policy(&state.pool, &entity, &plain).await?;
    let encoded = crate::services::account::encode_password_blocking(plain).await?;
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    sqlx::query("UPDATE brainid_user SET password_ = $2, last_update_password_time = CURRENT_TIMESTAMP, need_change_password = FALSE, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(&id)
        .bind(&encoded)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    sqlx::query("INSERT INTO brainid_user_history_password (id_, user_id, password_, change_time, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, $4, $4, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(&id)
        .bind(&encoded)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    tx.commit().await?;
    crate::session_termination::terminate_auth_and_mgt_sessions(
        &state,
        entity.username.as_deref().unwrap_or_default(),
    )
    .await?;
    Ok(ok_response(true))
}
pub fn router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/setting/administrator/list"),
            get(administrator_list),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/get/{{id}}"),
            get(administrator_get),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/create"),
            post(administrator_create),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/update"),
            put(administrator_update),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/delete/{{id}}"),
            delete(administrator_delete),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/enable/{{id}}"),
            put(administrator_enable),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/disable/{{id}}"),
            put(administrator_disable),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/param_check"),
            get(administrator_param_check),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/reset_password"),
            put(administrator_reset_password),
        )
        .route(
            &format!("{API_PREFIX}/setting/administrator/assign_roles"),
            post(administrator_assign_roles),
        )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn assign_roles_param_comes_from_the_json_body() {
        let param: AdministratorAssignRolesParam =
            serde_json::from_str(r#"{"userId":"u1","roleIds":["r1","r2"]}"#).unwrap();
        assert_eq!(param.user_id.as_deref(), Some("u1"));
        assert_eq!(
            param.role_ids,
            Some(vec!["r1".to_string(), "r2".to_string()])
        );
    }

    #[test]
    fn create_param_keeps_role_ids_optional() {
        let omitted: AdministratorCreateParam = serde_json::from_str(r#"{"userId":"u1"}"#).unwrap();
        assert_eq!(omitted.role_ids, None);
        let provided: AdministratorCreateParam =
            serde_json::from_str(r#"{"userId":"u1","roleIds":["r1"]}"#).unwrap();
        assert_eq!(provided.role_ids, Some(vec!["r1".to_string()]));
    }

    #[test]
    fn reset_password_param_comes_from_the_json_body() {
        let param: AdministratorResetPasswordParam =
            serde_json::from_str(r#"{"id":"u1","password":"new secret"}"#).unwrap();
        assert!(validate_reset_password_param(&param).is_ok());
        assert_eq!(param.id.as_deref(), Some("u1"));
        assert_eq!(param.password.as_deref(), Some("new secret"));
    }

    #[test]
    fn reset_password_param_requires_id_and_password() {
        let param: AdministratorResetPasswordParam = serde_json::from_str("{}").unwrap();
        let error = validate_reset_password_param(&param).unwrap_err();
        assert!(
            error
                .0
                .description()
                .contains(&Messages::get0("validation.mgt.id.required"))
        );
        assert!(
            error
                .0
                .description()
                .contains(&Messages::get0("validation.mgt.password.required"))
        );
    }

    async fn rbac_test_pool() -> Option<sqlx::PgPool> {
        let url = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())?;
        Some(
            sqlx::postgres::PgPoolOptions::new()
                .max_connections(6)
                .connect(&url)
                .await
                .expect("connect to test postgres"),
        )
    }

    async fn rbac_test_state(pool: &sqlx::PgPool) -> AppState {
        let client = redis::Client::open("redis://127.0.0.1:6379/15").expect("redis url");
        let redis = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis db15 connection manager");
        let oidc_client =
            crate::oidc_client::OidcClientState::production(pool.clone(), redis.clone());
        AppState {
            pool: pool.clone(),
            redis,
            rabbitmq: None,
            audit: brainid_audit::runtime::AuditRuntime::from_env(pool.clone()),
            identity_sources: std::sync::Arc::new(std::sync::OnceLock::new()),
            oidc_client,
        }
    }

    fn admin_caller(permissions: &[&str]) -> AdminIdentity {
        AdminIdentity {
            username: Some("mgt_rbac_test_actor".to_string()),
            permissions: permissions
                .iter()
                .map(|value| (*value).to_string())
                .collect(),
            ..Default::default()
        }
    }

    async fn insert_rbac_user(
        pool: &sqlx::PgPool,
        id: &str,
        username: &str,
        user_type: &str,
    ) -> Result<(), String> {
        sqlx::query("INSERT INTO brainid_user (id_, username_, user_type, password_, data_origin, create_by, update_by, is_deleted) VALUES ($1, $2, $3, 'test-hash', 'input', 'test', 'test', FALSE)")
            .bind(id)
            .bind(username)
            .bind(user_type)
            .execute(pool)
            .await
            .map_err(|error| format!("insert user: {error}"))?;
        Ok(())
    }

    async fn insert_rbac_role(
        pool: &sqlx::PgPool,
        id: &str,
        code: &str,
        name: &str,
    ) -> Result<(), String> {
        sqlx::query("INSERT INTO brainid_admin_roles (id_, name_, code_, is_builtin, is_enabled, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, FALSE, TRUE, 'test', CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, FALSE)")
            .bind(id)
            .bind(name)
            .bind(code)
            .execute(pool)
            .await
            .map_err(|error| format!("insert role: {error}"))?;
        Ok(())
    }

    async fn grant_rbac_role(
        pool: &sqlx::PgPool,
        user_id: &str,
        role_id: &str,
    ) -> Result<(), String> {
        sqlx::query("INSERT INTO brainid_admin_user_roles (id_, user_id, role_id, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
            .bind(uuid::Uuid::new_v4().to_string())
            .bind(user_id)
            .bind(role_id)
            .execute(pool)
            .await
            .map_err(|error| format!("grant role: {error}"))?;
        Ok(())
    }

    async fn user_role_ids(pool: &sqlx::PgPool, user_id: &str) -> Result<Vec<String>, String> {
        sqlx::query_scalar(
            "SELECT role_id FROM brainid_admin_user_roles WHERE user_id = $1 ORDER BY role_id",
        )
        .bind(user_id)
        .fetch_all(pool)
        .await
        .map_err(|error| format!("load user roles: {error}"))
    }

    async fn user_type_of(pool: &sqlx::PgPool, user_id: &str) -> Result<String, String> {
        sqlx::query_scalar("SELECT user_type FROM brainid_user WHERE id_ = $1")
            .bind(user_id)
            .fetch_one(pool)
            .await
            .map_err(|error| format!("load user_type: {error}"))
    }

    fn check(condition: bool, message: impl Into<String>) -> Result<(), String> {
        if condition {
            Ok(())
        } else {
            Err(message.into())
        }
    }

    #[tokio::test]
    async fn non_super_admin_cannot_assign_or_create_super_admin_role() {
        use brainid_core::security::admin_rbac::SUPER_ADMIN_ROLE_ID;

        let Some(pool) = rbac_test_pool().await else {
            return;
        };
        let state = rbac_test_state(&pool).await;
        let non_super = admin_caller(&["security:administrator:manage"]);
        let super_admin = admin_caller(&["*"]);
        assert!(!non_super.is_super_admin());
        assert!(super_admin.is_super_admin());

        let unique = uuid::Uuid::new_v4().simple().to_string();
        let role_normal_1 = format!("role_{}", uuid::Uuid::new_v4().simple());
        let role_normal_2 = format!("role_{}", uuid::Uuid::new_v4().simple());
        let role_ids_cleanup = vec![role_normal_1.clone(), role_normal_2.clone()];

        let user_ids: Vec<String> = (0..6)
            .map(|_| format!("user_{}", uuid::Uuid::new_v4().simple()))
            .collect();
        let usernames: Vec<String> = (0..6)
            .map(|index| format!("mgt_t_{}_{}", index, &unique[..12]))
            .collect();

        let outcome: Result<(), String> = async {
            insert_rbac_role(
                &pool,
                &role_normal_1,
                &format!("mgt_tr_a_{unique}"),
                &format!("Role A {unique}"),
            )
            .await?;
            insert_rbac_role(
                &pool,
                &role_normal_2,
                &format!("mgt_tr_b_{unique}"),
                &format!("Role B {unique}"),
            )
            .await?;

            insert_rbac_user(&pool, &user_ids[0], &usernames[0], "admin").await?;
            grant_rbac_role(&pool, &user_ids[0], &role_normal_2).await?;
            insert_rbac_user(&pool, &user_ids[1], &usernames[1], "admin").await?;
            grant_rbac_role(&pool, &user_ids[1], &role_normal_2).await?;
            insert_rbac_user(&pool, &user_ids[2], &usernames[2], "user").await?;
            insert_rbac_user(&pool, &user_ids[3], &usernames[3], "user").await?;
            insert_rbac_user(&pool, &user_ids[4], &usernames[4], "user").await?;
            insert_rbac_user(&pool, &user_ids[5], &usernames[5], "user").await?;

            let self_assign_err = administrator_assign_roles(
                State(state.clone()),
                Extension(non_super.clone()),
                Json(AdministratorAssignRolesParam {
                    user_id: Some(user_ids[0].clone()),
                    role_ids: Some(vec![SUPER_ADMIN_ROLE_ID.to_string()]),
                }),
            )
            .await
            .map(|_| ())
            .expect_err("non-super-admin self super-admin assignment must fail");
            check(
                self_assign_err.0.http_status() == 403,
                format!(
                    "expected 403, got {} ({})",
                    self_assign_err.0.http_status(),
                    self_assign_err.0.description()
                ),
            )?;
            check(
                user_role_ids(&pool, &user_ids[0]).await? == vec![role_normal_2.clone()],
                "self roles must stay unchanged after denied assignment",
            )?;

            let other_assign = administrator_assign_roles(
                State(state.clone()),
                Extension(non_super.clone()),
                Json(AdministratorAssignRolesParam {
                    user_id: Some(user_ids[1].clone()),
                    role_ids: Some(vec![role_normal_1.clone(), SUPER_ADMIN_ROLE_ID.to_string()]),
                }),
            )
            .await
            .map(|_| ())
            .expect_err("non-super-admin mixed super-admin assignment must fail");
            check(
                other_assign.0.http_status() == 403,
                "mixed super-admin assignment must return 403",
            )?;
            check(
                user_role_ids(&pool, &user_ids[1]).await? == vec![role_normal_2.clone()],
                "mixed denied assignment must not replace existing roles",
            )?;

            let direct_service_err = admin_role_svc::assign_admin_roles(
                &pool,
                &AdministratorAssignRolesParam {
                    user_id: Some(user_ids[1].clone()),
                    role_ids: Some(vec![SUPER_ADMIN_ROLE_ID.to_string()]),
                },
                false,
                &["security:administrator:manage".to_string()],
            )
            .await
            .expect_err("service-level non-super-admin super-admin assignment must fail");
            let admin_role_svc::AdminRoleError::Domain(direct_service_err) = direct_service_err
            else {
                return Err("expected domain error from assign_admin_roles".to_string());
            };
            check(
                direct_service_err.http_status() == 403,
                "service denial must be 403",
            )?;

            administrator_assign_roles(
                State(state.clone()),
                Extension(non_super.clone()),
                Json(AdministratorAssignRolesParam {
                    user_id: Some(user_ids[0].clone()),
                    role_ids: Some(vec![role_normal_1.clone()]),
                }),
            )
            .await
            .map_err(|error| format!("non-super-admin normal assignment failed: {:?}", error.0))?;
            check(
                user_role_ids(&pool, &user_ids[0]).await? == vec![role_normal_1.clone()],
                "non-super-admin must be able to assign a normal role",
            )?;

            let omit_err = administrator_create(
                State(state.clone()),
                Extension(non_super.clone()),
                Json(AdministratorCreateParam {
                    user_id: Some(user_ids[2].clone()),
                    role_ids: None,
                }),
            )
            .await
            .map(|_| ())
            .expect_err("non-super-admin create without roleIds must fail");
            check(
                omit_err.0.error_code()
                    == brainid_support::exception::CONSTRAINT_VIOLATION_EXCEPTION,
                format!(
                    "expected constraint_violation, got {}",
                    omit_err.0.error_code()
                ),
            )?;
            check(
                omit_err.0.description()
                    == Messages::get0("validation.mgt.administrator.role_ids.required"),
                format!(
                    "unexpected omitted roleIds message: {}",
                    omit_err.0.description()
                ),
            )?;
            check(
                user_type_of(&pool, &user_ids[2]).await? == "user",
                "omitted roleIds must not create admin",
            )?;
            check(
                user_role_ids(&pool, &user_ids[2]).await?.is_empty(),
                "omitted roleIds must not assign roles",
            )?;

            let create_super_err = administrator_create(
                State(state.clone()),
                Extension(non_super.clone()),
                Json(AdministratorCreateParam {
                    user_id: Some(user_ids[3].clone()),
                    role_ids: Some(vec![SUPER_ADMIN_ROLE_ID.to_string()]),
                }),
            )
            .await
            .map(|_| ())
            .expect_err("non-super-admin create with super-admin role must fail");
            check(
                create_super_err.0.http_status() == 403,
                "explicit super-admin create must return 403",
            )?;
            check(
                user_type_of(&pool, &user_ids[3]).await? == "user",
                "denied create must not promote user to admin",
            )?;
            check(
                user_role_ids(&pool, &user_ids[3]).await?.is_empty(),
                "denied create must not grant roles",
            )?;

            administrator_create(
                State(state.clone()),
                Extension(non_super.clone()),
                Json(AdministratorCreateParam {
                    user_id: Some(user_ids[4].clone()),
                    role_ids: Some(vec![role_normal_1.clone()]),
                }),
            )
            .await
            .map_err(|error| format!("non-super-admin normal create failed: {:?}", error.0))?;
            check(
                user_type_of(&pool, &user_ids[4]).await? == "admin",
                "normal create must promote user to admin",
            )?;
            check(
                user_role_ids(&pool, &user_ids[4]).await? == vec![role_normal_1.clone()],
                "normal create must assign only the requested role",
            )?;

            administrator_create(
                State(state.clone()),
                Extension(super_admin.clone()),
                Json(AdministratorCreateParam {
                    user_id: Some(user_ids[5].clone()),
                    role_ids: None,
                }),
            )
            .await
            .map_err(|error| format!("super-admin default create failed: {:?}", error.0))?;
            check(
                user_type_of(&pool, &user_ids[5]).await? == "admin",
                "super-admin default create must create admin",
            )?;
            check(
                user_role_ids(&pool, &user_ids[5]).await? == vec![SUPER_ADMIN_ROLE_ID.to_string()],
                "super-admin omitted roleIds keeps super-admin default",
            )?;

            administrator_assign_roles(
                State(state.clone()),
                Extension(super_admin.clone()),
                Json(AdministratorAssignRolesParam {
                    user_id: Some(user_ids[0].clone()),
                    role_ids: Some(vec![SUPER_ADMIN_ROLE_ID.to_string()]),
                }),
            )
            .await
            .map_err(|error| format!("super-admin assign super-admin failed: {:?}", error.0))?;
            check(
                user_role_ids(&pool, &user_ids[0]).await? == vec![SUPER_ADMIN_ROLE_ID.to_string()],
                "super-admin must still assign super-admin role",
            )?;

            Ok(())
        }
        .await;

        sqlx::query("DELETE FROM brainid_admin_user_roles WHERE user_id = ANY($1)")
            .bind(&user_ids)
            .execute(&pool)
            .await
            .expect("cleanup admin user roles");
        sqlx::query("DELETE FROM brainid_user WHERE id_ = ANY($1)")
            .bind(&user_ids)
            .execute(&pool)
            .await
            .expect("cleanup rbac test users");
        sqlx::query("DELETE FROM brainid_admin_roles WHERE id_ = ANY($1)")
            .bind(&role_ids_cleanup)
            .execute(&pool)
            .await
            .expect("cleanup rbac test roles");

        outcome.expect("non-super-admin super-admin RBAC regression assertions failed");
    }

    async fn insert_role_permission(
        pool: &sqlx::PgPool,
        role_id: &str,
        permission: &str,
    ) -> Result<(), String> {
        sqlx::query("INSERT INTO brainid_admin_role_permissions (id_, role_id, permission_code, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) ON CONFLICT (role_id, permission_code) DO NOTHING")
            .bind(uuid::Uuid::new_v4().to_string())
            .bind(role_id)
            .bind(permission)
            .execute(pool)
            .await
            .map_err(|error| format!("insert role permission: {error}"))?;
        Ok(())
    }

    #[tokio::test]
    async fn non_super_admin_cannot_manage_super_admin_or_grant_unheld_permissions() {
        use brainid_core::security::admin_rbac::SUPER_ADMIN_ROLE_ID;

        let Some(pool) = rbac_test_pool().await else {
            return;
        };
        let state = rbac_test_state(&pool).await;
        let non_super = admin_caller(&["security:administrator:manage"]);
        let open_api_caller = AdminIdentity {
            auth_type: Some("open_api".to_string()),
            ..Default::default()
        };
        let unique = uuid::Uuid::new_v4().simple().to_string();
        let role_limited = format!("role_lim_{}", uuid::Uuid::new_v4().simple());
        let role_broad = format!("role_brd_{}", uuid::Uuid::new_v4().simple());
        let role_ids = vec![role_limited.clone(), role_broad.clone()];
        let user_ids: Vec<String> = (0..5)
            .map(|_| format!("user_{}", uuid::Uuid::new_v4().simple()))
            .collect();
        let usernames: Vec<String> = (0..5)
            .map(|index| format!("mgt_guard_{}_{}", index, &unique[..12]))
            .collect();

        let outcome: Result<(), String> = async {
            insert_rbac_role(
                &pool,
                &role_limited,
                &format!("mgt_lim_{unique}"),
                &format!("Limited {unique}"),
            )
            .await?;
            insert_rbac_role(
                &pool,
                &role_broad,
                &format!("mgt_brd_{unique}"),
                &format!("Broad {unique}"),
            )
            .await?;
            insert_role_permission(&pool, &role_limited, "security:administrator:manage").await?;
            insert_role_permission(&pool, &role_broad, "app:manage").await?;

            // target_super holds the built-in super admin role.
            insert_rbac_user(&pool, &user_ids[0], &usernames[0], "admin").await?;
            grant_rbac_role(&pool, &user_ids[0], SUPER_ADMIN_ROLE_ID).await?;
            // target_delegated holds a broader role than the caller.
            insert_rbac_user(&pool, &user_ids[1], &usernames[1], "admin").await?;
            grant_rbac_role(&pool, &user_ids[1], &role_broad).await?;
            // target_normal holds only the caller's own permission set.
            insert_rbac_user(&pool, &user_ids[2], &usernames[2], "admin").await?;
            grant_rbac_role(&pool, &user_ids[2], &role_limited).await?;
            // directory users for promotion attempts.
            insert_rbac_user(&pool, &user_ids[3], &usernames[3], "user").await?;
            insert_rbac_user(&pool, &user_ids[4], &usernames[4], "user").await?;

            // 1. Reset password of built-in super admin is rejected for delegated admins.
            let super_reset = administrator_reset_password(
                State(state.clone()),
                Extension(non_super.clone()),
                Json(AdministratorResetPasswordParam {
                    id: Some(user_ids[0].clone()),
                    password: Some("TakenOver#123".to_string()),
                }),
            )
            .await
            .map(|_| ())
            .expect_err("non-super admin must not reset the built-in super admin");
            check(
                super_reset.0.http_status() == 403,
                format!(
                    "expected 403 resetting super admin, got {}",
                    super_reset.0.http_status()
                ),
            )?;

            // 2. Updating the built-in super admin profile is rejected too.
            let super_update = administrator_update(
                State(state.clone()),
                Extension(non_super.clone()),
                Json(AdministratorUpdateParam {
                    id: Some(user_ids[0].clone()),
                    full_name: Some("Hijacked".to_string()),
                    ..Default::default()
                }),
            )
            .await
            .map(|_| ())
            .expect_err("non-super admin must not update the built-in super admin");
            check(super_update.0.http_status() == 403, "update super admin must be 403")?;

            // 3. Real built-in account (DEFAULT_ADMIN_USERNAME), when present, is protected.
            let default_admin_id: Option<String> = sqlx::query_scalar(
                "SELECT id_ FROM brainid_user WHERE username_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
            )
            .bind(brainid_support::constant::DEFAULT_ADMIN_USERNAME)
            .fetch_optional(&pool)
            .await
            .map_err(|error| error.to_string())?;
            if let Some(default_id) = default_admin_id {
                let default_reset = administrator_reset_password(
                    State(state.clone()),
                    Extension(non_super.clone()),
                    Json(AdministratorResetPasswordParam {
                        id: Some(default_id),
                        password: Some("TakenOver#123".to_string()),
                    }),
                )
                .await
                .map(|_| ())
                .expect_err("non-super admin must not reset the built-in root account");
                check(default_reset.0.http_status() == 403, "built-in root reset must be 403")?;
            }

            // 4. A broader admin cannot be managed by a narrower caller.
            let broader_reset = administrator_reset_password(
                State(state.clone()),
                Extension(non_super.clone()),
                Json(AdministratorResetPasswordParam {
                    id: Some(user_ids[1].clone()),
                    password: Some("TakenOver#123".to_string()),
                }),
            )
            .await
            .map(|_| ())
            .expect_err("non-super admin must not reset a broader admin");
            check(broader_reset.0.http_status() == 403, "broader admin reset must be 403")?;

            // 5. Open-API identities hold no RBAC permissions, so they cannot reset admins.
            let open_api_reset = administrator_reset_password(
                State(state.clone()),
                Extension(open_api_caller.clone()),
                Json(AdministratorResetPasswordParam {
                    id: Some(user_ids[2].clone()),
                    password: Some("TakenOver#123".to_string()),
                }),
            )
            .await
            .map(|_| ())
            .expect_err("open-api identity must not reset admins");
            check(open_api_reset.0.http_status() == 403, "open-api admin reset must be 403")?;

            // 6. Creating a custom role with permissions the caller does not hold is rejected.
            let escalation_role = admin_role_svc::create_role(
                &pool,
                "test",
                &crate::models::admin_role::AdminRoleCreateParam {
                    name: Some("Escalated".to_string()),
                    code: Some(format!("mgt_esc_{unique}")),
                    description: None,
                    permission_codes: Some(vec!["app:manage".to_string()]),
                },
                false,
                &non_super.permissions,
            )
            .await
            .map(|_| ())
            .expect_err("non-super admin must not create a role with unheld permissions");
            let admin_role_svc::AdminRoleError::Domain(escalation_role) = escalation_role else {
                return Err("expected domain error for escalated role creation".to_string());
            };
            check(escalation_role.http_status() == 403, "escalated role creation must be 403")?;

            // 7. Promoting a user with a role that exceeds the caller's permissions is rejected.
            let promote_error = administrator_create(
                State(state.clone()),
                Extension(non_super.clone()),
                Json(AdministratorCreateParam {
                    user_id: Some(user_ids[3].clone()),
                    role_ids: Some(vec![role_broad.clone()]),
                }),
            )
            .await
            .map(|_| ())
            .expect_err("non-super admin must not grant a role with unheld permissions");
            check(promote_error.0.http_status() == 403, "broad role promotion must be 403")?;
            check(
                user_type_of(&pool, &user_ids[3]).await? == "user",
                "denied promotion must not promote the user",
            )?;

            // 8. A matching-permission role works for both role creation and promotion.
            admin_role_svc::create_role(
                &pool,
                "test",
                &crate::models::admin_role::AdminRoleCreateParam {
                    name: Some("Scoped".to_string()),
                    code: Some(format!("mgt_scp_{unique}")),
                    description: None,
                    permission_codes: Some(vec!["security:administrator:manage".to_string()]),
                },
                false,
                &non_super.permissions,
            )
            .await
            .map_err(|error| format!("scoped role creation failed: {error:?}"))?;
            administrator_create(
                State(state.clone()),
                Extension(non_super.clone()),
                Json(AdministratorCreateParam {
                    user_id: Some(user_ids[4].clone()),
                    role_ids: Some(vec![role_limited.clone()]),
                }),
            )
            .await
            .map_err(|error| format!("scoped promotion failed: {:?}", error.0))?;
            check(
                user_type_of(&pool, &user_ids[4]).await? == "admin",
                "scoped promotion must succeed",
            )?;
            Ok(())
        }
        .await;

        sqlx::query("DELETE FROM brainid_admin_user_roles WHERE user_id = ANY($1)")
            .bind(&user_ids)
            .execute(&pool)
            .await
            .expect("cleanup admin user roles");
        sqlx::query("DELETE FROM brainid_user WHERE id_ = ANY($1)")
            .bind(&user_ids)
            .execute(&pool)
            .await
            .expect("cleanup guard test users");
        sqlx::query("DELETE FROM brainid_admin_role_permissions WHERE role_id = ANY($1)")
            .bind(&role_ids)
            .execute(&pool)
            .await
            .expect("cleanup role permissions");
        sqlx::query("DELETE FROM brainid_admin_roles WHERE id_ = ANY($1)")
            .bind(&role_ids)
            .execute(&pool)
            .await
            .expect("cleanup guard test roles");
        sqlx::query("DELETE FROM brainid_admin_roles WHERE code_ = $1")
            .bind(format!("mgt_esc_{unique}"))
            .execute(&pool)
            .await
            .expect("cleanup escalated role");
        sqlx::query("DELETE FROM brainid_admin_roles WHERE code_ = $1")
            .bind(format!("mgt_scp_{unique}"))
            .execute(&pool)
            .await
            .expect("cleanup scoped role");

        outcome.expect("administrator privilege-escalation guard assertions failed");
    }
}
