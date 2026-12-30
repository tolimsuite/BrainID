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
    let role_ids =
        admin_role_svc::resolve_initial_admin_role_ids(&state.pool, param.role_ids.as_deref())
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
    Json(param): Json<AdministratorAssignRolesParam>,
) -> ApiResult<Response> {
    admin_role_svc::assign_admin_roles(&state.pool, &param).await?;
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
    let stored = entity.password.as_deref().unwrap_or_default();
    if crate::password::Argon2PasswordEncoder.matches(&plain, stored) {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.new_password_must_differ",
        ))));
    }
    crate::password::validate_password_policy(&state.pool, &entity, &plain).await?;
    let encoded = crate::password::Argon2PasswordEncoder.encode(&plain)?;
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
}
