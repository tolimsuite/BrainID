use std::collections::{HashMap, HashSet};

use axum::extract::{Extension, Path, Query, RawQuery, State};
use axum::response::Response;
use axum::routing::{delete, get, post, put};
use axum::{Json, Router};
use brainid_communal::entity::account::row::UserRow;
use brainid_communal::entity::account::{UserDetailEntity, UserEntity};
use brainid_communal::enums::account::CustomFieldScope;
use brainid_communal::enums::{CheckValidityType, UserStatus};
use brainid_core::custom_field::{
    CustomFieldValueError, load_custom_field_definitions, serialize_custom_fields,
    validate_and_merge_custom_fields,
};
use brainid_core::user_group::{DynamicGroupError, GROUP_TYPE_DYNAMIC, GROUP_TYPE_STATIC};
use brainid_core::web::API_PREFIX;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel, Pagination, Sort};
use brainid_support::util::email::is_email_validate;
use brainid_support::util::phone::{get_phone_area_code, get_phone_number, is_phone_validate};
use sqlx::{PgPool, Postgres, QueryBuilder, Row};

use crate::admin_guard::AdminIdentity;
use crate::handlers::db;
use crate::handlers::{ApiError, ApiResult};
use crate::models::account::{
    ResetPasswordParam, UserCreateParam, UserGroupCreateParam, UserGroupExceptionAddParam,
    UserGroupListResult, UserGroupMemberListResult, UserGroupRefreshResult,
    UserGroupRuleHistoryResult, UserGroupRulePreviewParam, UserGroupRulePreviewResult,
    UserGroupRuleUpdateParam, UserGroupUpdateParam, UserLoginAuditListResult, UserMergeParam,
    UserUpdateParam,
};
use crate::models::app::UserIdpBindListResult;
use crate::services::account as svc;
use crate::services::wire::{ok_response, page_response};
use crate::state::AppState;

fn actor(identity: &AdminIdentity) -> String {
    identity
        .username
        .clone()
        .or_else(|| identity.user_id.clone())
        .unwrap_or_else(|| "SYSTEM".to_string())
}

fn custom_field_value_error(error: CustomFieldValueError) -> ApiError {
    ApiError(crate::services::setting::constraint_violation(&[
        Messages::get(error.message_key(), &[error.key().to_string()]),
    ]))
}

fn parse_ids(raw: Option<String>, key: &str) -> Vec<String> {
    let raw = raw.unwrap_or_default();
    let mut ids = Vec::new();
    for (name, value) in url::form_urlencoded::parse(raw.as_bytes()) {
        if name == key {
            for part in value.split(',') {
                if !part.trim().is_empty() {
                    ids.push(part.trim().to_string());
                }
            }
        }
    }
    ids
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

fn parse_login_audit_sorts(query: &HashMap<String, String>) -> Vec<Sort> {
    let Some(sorter) = query
        .get("sorts.sorter")
        .map(String::as_str)
        .map(str::trim)
        .filter(|value| !value.is_empty())
    else {
        return Vec::new();
    };
    let mut sort = Sort {
        sorter: Some(sorter.to_string()),
        ..Sort::default()
    };
    if let Some(asc) = query.get("sorts.asc") {
        sort.asc = matches!(asc.trim().to_ascii_lowercase().as_str(), "true" | "1");
    }
    vec![sort]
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

fn required(value: Option<&str>, key: &str) -> ApiResult<()> {
    if value.is_none_or(|text| text.trim().is_empty()) {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0(key),
        ])));
    }
    Ok(())
}

async fn load_user_group(
    pool: &PgPool,
    id: &str,
) -> Result<Option<brainid_communal::entity::account::UserGroupEntity>, sqlx::Error> {
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_user_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::USER_GROUP_COLUMNS
    ))
    .bind(id)
    .fetch_optional(pool)
    .await?;
    row.as_ref().map(db::user_group_from_row).transpose()
}

fn user_group_result_from_row(
    row: &sqlx::postgres::PgRow,
) -> Result<UserGroupListResult, sqlx::Error> {
    let entity = db::user_group_from_row(row)?;
    let refresh_status: String = row.try_get("refresh_status")?;
    let refresh_error: Option<String> = row.try_get("refresh_error")?;
    Ok(svc::user_group_list_result(
        &entity,
        &refresh_status,
        refresh_error.as_deref(),
    ))
}

fn dynamic_group_error(error: DynamicGroupError) -> ApiError {
    match error {
        DynamicGroupError::InvalidRule(detail) => {
            ApiError(crate::services::setting::constraint_violation(&[
                Messages::get("validation.mgt.user_group.filter_rule.invalid", &[detail]),
            ]))
        }
        DynamicGroupError::NotFound(_) => ApiError(BrainIdException::detailed(
            "user_group_not_exist",
            Messages::get0("error.mgt.user_group.operation_failed_not_found"),
            400,
        )),
        DynamicGroupError::NotDynamic(_) => {
            ApiError(crate::services::setting::constraint_violation(&[
                Messages::get0("validation.mgt.user_group.dynamic_group_only"),
            ]))
        }
        DynamicGroupError::Disabled(_) => {
            ApiError(crate::services::setting::constraint_violation(&[
                Messages::get0("validation.mgt.user_group.dynamic_group_disabled"),
            ]))
        }
        DynamicGroupError::Database(error) => ApiError::from(error),
    }
}

fn parse_user_group_rule(
    filter_rule: &serde_json::Value,
) -> ApiResult<brainid_core::user_group::GroupRule> {
    let rule = brainid_core::user_group::parse_rule(&filter_rule.to_string())
        .map_err(dynamic_group_error)?;
    brainid_core::user_group::validate_rule(&rule).map_err(dynamic_group_error)?;
    Ok(rule)
}

const EXCEPTION_TYPE_INCLUDE: &str = "include";
const EXCEPTION_TYPE_EXCLUDE: &str = "exclude";

fn validate_exception_type(value: Option<&str>) -> ApiResult<String> {
    match value.map(str::trim) {
        Some(value) if value == EXCEPTION_TYPE_INCLUDE || value == EXCEPTION_TYPE_EXCLUDE => {
            Ok(value.to_string())
        }
        _ => Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_group.exception_type.invalid"),
        ]))),
    }
}

fn normalize_exception_user_ids(user_ids: &[String]) -> Vec<String> {
    let mut normalized = Vec::new();
    let mut seen = HashSet::new();
    for value in user_ids {
        let value = value.trim();
        if !value.is_empty() && seen.insert(value.to_string()) {
            normalized.push(value.to_string());
        }
    }
    normalized
}

async fn ensure_exception_users_exist(pool: &PgPool, user_ids: &[String]) -> ApiResult<()> {
    let existing: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_user WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(user_ids)
    .fetch_one(pool)
    .await?;
    if existing != i64::try_from(user_ids.len()).unwrap_or(i64::MAX) {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_group.exception_users.not_found"),
        ])));
    }
    Ok(())
}

async fn ensure_dynamic_user_group(pool: &PgPool, id: &str) -> ApiResult<()> {
    let Some(group) = load_user_group(pool, id).await? else {
        return Err(dynamic_group_error(DynamicGroupError::NotFound(
            id.to_string(),
        )));
    };
    if group.group_type != GROUP_TYPE_DYNAMIC {
        return Err(dynamic_group_error(DynamicGroupError::NotDynamic(
            id.to_string(),
        )));
    }
    Ok(())
}

fn preview_user_result(user: &brainid_core::user_group::PreviewUser) -> UserGroupMemberListResult {
    UserGroupMemberListResult {
        id: Some(user.id.clone()),
        username: user.username.clone(),
        full_name: user.full_name.clone(),
        email: user.email.clone(),
        phone: user.phone.clone(),
        avatar: user.avatar.clone(),
        org_display_path: user.org_display_path.clone(),
    }
}

async fn load_user(pool: &PgPool, id: &str) -> Result<Option<UserEntity>, sqlx::Error> {
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::USER_COLUMNS
    ))
    .bind(id)
    .fetch_optional(pool)
    .await?;
    row.as_ref().map(db::user_from_row).transpose()
}

async fn load_user_detail(
    pool: &PgPool,
    user_id: &str,
) -> Result<Option<UserDetailEntity>, sqlx::Error> {
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_user_detail WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY create_time LIMIT 1",
        db::USER_DETAIL_COLUMNS
    ))
    .bind(user_id)
    .fetch_optional(pool)
    .await?;
    row.as_ref().map(db::user_detail_from_row).transpose()
}

async fn user_exists(
    pool: &PgPool,
    column: &str,
    value: &str,
    exclude_id: Option<&str>,
) -> Result<bool, sqlx::Error> {
    let sql = if exclude_id.is_some() {
        format!(
            "SELECT COUNT(*) FROM brainid_user WHERE {column} = $1 AND id_ <> $2 AND (is_deleted IS NULL OR is_deleted = FALSE)"
        )
    } else {
        format!(
            "SELECT COUNT(*) FROM brainid_user WHERE {column} = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)"
        )
    };
    let mut query = sqlx::query_scalar::<_, i64>(&sql).bind(value);
    if let Some(exclude_id) = exclude_id {
        query = query.bind(exclude_id);
    }
    Ok(query.fetch_one(pool).await? > 0)
}

async fn phone_exists(
    pool: &PgPool,
    area: &str,
    phone: &str,
    exclude_id: Option<&str>,
) -> Result<bool, sqlx::Error> {
    let sql = if exclude_id.is_some() {
        "SELECT COUNT(*) FROM brainid_user WHERE phone_ = $1 AND phone_area_code = $2 AND id_ <> $3 AND (is_deleted IS NULL OR is_deleted = FALSE)"
    } else {
        "SELECT COUNT(*) FROM brainid_user WHERE phone_ = $1 AND phone_area_code = $2 AND (is_deleted IS NULL OR is_deleted = FALSE)"
    };
    let mut query = sqlx::query_scalar::<_, i64>(sql).bind(phone).bind(area);
    if let Some(exclude_id) = exclude_id {
        query = query.bind(exclude_id);
    }
    Ok(query.fetch_one(pool).await? > 0)
}

fn apply_user_filters(
    builder: &mut QueryBuilder<'_, Postgres>,
    query: &HashMap<String, String>,
    allow_include_administrator: bool,
) {
    builder.push(" AND (u.is_deleted IS NULL OR u.is_deleted = FALSE)");
    if let Some(organization_id) = query
        .get("organizationId")
        .filter(|value| !value.trim().is_empty())
    {
        if query
            .get("inclSubOrganization")
            .is_some_and(|value| value == "true")
        {
            builder
                .push(" AND STRPOS(o.path_, ")
                .push_bind(organization_id.clone())
                .push(") > 0");
        } else {
            builder
                .push(" AND o.id_ = ")
                .push_bind(organization_id.clone());
        }
    }
    if let Some(value) = query
        .get("username")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND u.username_ LIKE ")
            .push_bind(format!("%{value}%"));
    }
    if let Some(value) = query
        .get("fullName")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND u.full_name LIKE ")
            .push_bind(format!("%{value}%"));
    }
    if let Some(value) = query
        .get("keyword")
        .filter(|value| !value.trim().is_empty())
    {
        let pattern = format!("%{value}%");
        builder
            .push(" AND (u.username_ LIKE ")
            .push_bind(pattern.clone());
        builder
            .push(" OR u.full_name LIKE ")
            .push_bind(pattern.clone());
        builder
            .push(" OR u.phone_ LIKE ")
            .push_bind(pattern.clone());
        builder
            .push(" OR u.email_ LIKE ")
            .push_bind(pattern)
            .push(")");
    }
    if let Some(value) = query.get("phone").filter(|value| !value.trim().is_empty()) {
        builder.push(" AND u.phone_ = ").push_bind(value.clone());
    }
    if let Some(value) = query.get("email").filter(|value| !value.trim().is_empty()) {
        builder
            .push(" AND u.email_ LIKE ")
            .push_bind(format!("%{value}%"));
    }
    if let Some(value) = query.get("status").filter(|value| !value.trim().is_empty()) {
        builder.push(" AND u.status_ = ").push_bind(value.clone());
    }
    if let Some(value) = query
        .get("dataOrigin")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND u.data_origin = ")
            .push_bind(value.clone());
    }
    if !allow_include_administrator
        || query
            .get("includeAdministrator")
            .is_none_or(|value| value != "true")
    {
        builder.push(" AND u.user_type <> 'admin'");
    }
}

fn can_include_administrators(identity: &AdminIdentity) -> bool {
    // Open-API delegated identities never hold MGT RBAC permissions and must not list
    // administrator accounts through the merged user-management routes.
    !identity.is_open_api()
}

const USER_FROM: &str = "FROM brainid_user u LEFT JOIN brainid_organization_member om ON om.user_id = u.id_ AND (om.is_deleted IS NULL OR om.is_deleted = FALSE) LEFT JOIN brainid_organization o ON o.id_ = om.org_id AND (o.is_deleted IS NULL OR o.is_deleted = FALSE)";

async fn user_list(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let allow_include_administrator = can_include_administrators(&identity);
    if !allow_include_administrator
        && query
            .get("includeAdministrator")
            .is_some_and(|value| value == "true")
    {
        return Err(ApiError(BrainIdException::with_status(
            Messages::get0("error.mgt.authorization.forbidden"),
            403,
        )));
    }
    let mut list_builder = QueryBuilder::<Postgres>::new(
        "SELECT u.id_, u.username_, u.password_, u.email_, u.phone_, u.phone_area_code, u.full_name, u.nick_name, u.avatar_, u.data_origin, u.identity_source_id, u.email_verified, u.phone_verified, u.external_id, u.expire_date, u.lock_expired_time, u.need_change_password, u.status_, u.auth_total, u.last_auth_ip, u.last_auth_time, u.expand_, u.last_update_password_time, u.create_by, u.update_by, u.remark_, u.user_type, u.create_time, u.update_time, STRING_AGG(o.display_path, ',') AS org_display_path ",
    );
    list_builder.push(USER_FROM).push(" WHERE 1 = 1");
    apply_user_filters(&mut list_builder, &query, allow_include_administrator);
    list_builder.push(" GROUP BY u.id_ ORDER BY u.create_time DESC NULLS LAST LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        let entity = db::user_from_row(row)?;
        let org_display_path: Option<String> = row.try_get("org_display_path")?;
        items.push(svc::user_list_result(&UserRow {
            entity,
            org_display_path,
        }));
    }
    let mut count_builder = QueryBuilder::<Postgres>::new("SELECT COUNT(DISTINCT u.id_) ");
    count_builder.push(USER_FROM).push(" WHERE 1 = 1");
    apply_user_filters(&mut count_builder, &query, allow_include_administrator);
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

async fn user_not_in_group_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let Some(group_id) = query.get("id").filter(|value| !value.is_empty()) else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.communal.user_group.group_id.required"),
        ])));
    };
    let keyword = query
        .get("keyword")
        .filter(|value| !value.trim().is_empty());
    let keyword_pattern = keyword.map(|value| format!("%{value}%"));
    let mut list_builder = QueryBuilder::<Postgres>::new(
        "SELECT u.id_, u.username_, u.password_, u.email_, u.phone_, u.phone_area_code, u.full_name, u.nick_name, u.avatar_, u.data_origin, u.identity_source_id, u.email_verified, u.phone_verified, u.external_id, u.expire_date, u.lock_expired_time, u.need_change_password, u.status_, u.auth_total, u.last_auth_ip, u.last_auth_time, u.expand_, u.last_update_password_time, u.create_by, u.update_by, u.remark_, u.user_type, u.create_time, u.update_time, STRING_AGG(o.display_path, ',') AS org_display_path ",
    );
    list_builder.push(USER_FROM);
    list_builder.push(" WHERE (u.is_deleted IS NULL OR u.is_deleted = FALSE) AND NOT EXISTS (SELECT 1 FROM brainid_user_group_member ugm WHERE ugm.user_id = u.id_ AND ugm.group_id = ");
    list_builder.push_bind(group_id.clone());
    list_builder.push(" AND (ugm.is_deleted IS NULL OR ugm.is_deleted = FALSE))");
    if let Some(pattern) = &keyword_pattern {
        list_builder
            .push(" AND (u.username_ LIKE ")
            .push_bind(pattern.clone());
        list_builder
            .push(" OR u.full_name LIKE ")
            .push_bind(pattern.clone());
        list_builder
            .push(" OR u.phone_ LIKE ")
            .push_bind(pattern.clone());
        list_builder
            .push(" OR u.email_ LIKE ")
            .push_bind(pattern.clone())
            .push(")");
    }
    list_builder.push(" GROUP BY u.id_ ORDER BY u.create_time DESC NULLS LAST LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        let entity = db::user_from_row(row)?;
        let org_display_path: Option<String> = row.try_get("org_display_path")?;
        items.push(svc::user_list_result(&UserRow {
            entity,
            org_display_path,
        }));
    }
    let mut count_builder = QueryBuilder::<Postgres>::new("SELECT COUNT(DISTINCT u.id_) ");
    count_builder.push(USER_FROM);
    count_builder.push(" WHERE (u.is_deleted IS NULL OR u.is_deleted = FALSE) AND NOT EXISTS (SELECT 1 FROM brainid_user_group_member ugm WHERE ugm.user_id = u.id_ AND ugm.group_id = ");
    count_builder.push_bind(group_id.clone());
    count_builder.push(" AND (ugm.is_deleted IS NULL OR ugm.is_deleted = FALSE))");
    if let Some(pattern) = &keyword_pattern {
        count_builder
            .push(" AND (u.username_ LIKE ")
            .push_bind(pattern.clone());
        count_builder
            .push(" OR u.full_name LIKE ")
            .push_bind(pattern.clone());
        count_builder
            .push(" OR u.phone_ LIKE ")
            .push_bind(pattern.clone());
        count_builder
            .push(" OR u.email_ LIKE ")
            .push_bind(pattern.clone())
            .push(")");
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

async fn user_get(State(state): State<AppState>, Path(id): Path<String>) -> ApiResult<Response> {
    let user = load_user(&state.pool, &id).await?;
    let detail = load_user_detail(&state.pool, &id).await?;
    let mut result = user
        .as_ref()
        .map(|user| svc::get_user_result(user, detail.as_ref()));
    if let Some(result) = result.as_mut() {
        result.positions =
            Some(crate::handlers::position::position_list_for_user(&state.pool, &id).await?);
    }
    Ok(ok_response(result))
}

async fn user_batch_get(
    State(state): State<AppState>,
    RawQuery(raw): RawQuery,
) -> ApiResult<Response> {
    let ids = parse_ids(raw, "ids");
    if ids.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_id.required"),
        ])));
    }
    let rows = sqlx::query(&format!(
        "SELECT {} FROM brainid_user WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::USER_COLUMNS
    ))
    .bind(ids)
    .fetch_all(&state.pool)
    .await?;
    let mut results = Vec::new();
    for row in &rows {
        results.push(svc::batch_user_result(&db::user_from_row(row)?));
    }
    Ok(ok_response(results))
}

async fn user_param_check(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let validity_type = query
        .get("type")
        .and_then(|value| CheckValidityType::from_code(value));
    let Some(validity_type) = validity_type else {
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
        Some(id) => load_user(&state.pool, id).await?.unwrap_or_default(),
        None => UserEntity::default(),
    };
    let result = match validity_type {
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
                !phone_exists(
                    &state.pool,
                    &area,
                    &national,
                    query.get("id").map(String::as_str),
                )
                .await?
            }
        }
        CheckValidityType::Email => {
            existing.email.as_deref() == Some(value.as_str())
                || !user_exists(
                    &state.pool,
                    "email_",
                    value,
                    query.get("id").map(String::as_str),
                )
                .await?
        }
        CheckValidityType::Username => {
            existing.username.as_deref() == Some(value.as_str())
                || !user_exists(
                    &state.pool,
                    "username_",
                    value,
                    query.get("id").map(String::as_str),
                )
                .await?
        }
        CheckValidityType::Name | CheckValidityType::Code => false,
    };
    Ok(ok_response(result))
}

async fn change_user_status(
    state: &AppState,
    id: &str,
    status: UserStatus,
    identity: &AdminIdentity,
) -> ApiResult<Response> {
    let Some(user) = load_user(&state.pool, id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.operation_failed_not_found",
        ))));
    };
    if svc::is_administrator(&user) {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        ))));
    }
    let _ = identity;

    let updated = sqlx::query(
        "UPDATE brainid_user SET status_ = $1 WHERE id_ = $2 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(status.code_str())
    .bind(id)
    .execute(&state.pool)
    .await?
    .rows_affected();
    if updated > 0 && status == UserStatus::Disabled {
        crate::session_termination::terminate_auth_and_mgt_sessions(
            state,
            user.username.as_deref().unwrap_or_default(),
        )
        .await?;
    }
    Ok(ok_response(updated > 0))
}

async fn user_enable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    change_user_status(&state, &id, UserStatus::Enabled, &identity).await
}

async fn user_disable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    change_user_status(&state, &id, UserStatus::Disabled, &identity).await
}

async fn user_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<UserUpdateParam>,
) -> ApiResult<Response> {
    let Some(id) = param.id.clone().filter(|value| !value.trim().is_empty()) else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.id.required"),
        ])));
    };
    required(
        param.full_name.as_deref(),
        "validation.mgt.full_name.required",
    )?;
    let Some(user) = load_user(&state.pool, &id).await? else {
        return Err(ApiError(BrainIdException::with_status(
            Messages::get0("error.mgt.user.not_found"),
            400,
        )));
    };
    if let Some(phone) = param
        .phone
        .as_deref()
        .filter(|value| !value.trim().is_empty())
    {
        let area = get_phone_area_code(phone).map_err(|_| {
            ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.account.phone_validation_failed",
            )))
        })?;
        let national = get_phone_number(phone).map_err(|_| {
            ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.account.phone_validation_failed",
            )))
        })?;
        if phone_exists(&state.pool, &area, &national, Some(&id)).await? {
            return Err(ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.account.phone_exists",
            ))));
        }
    }
    if let Some(email) = param
        .email
        .as_deref()
        .filter(|value| !value.trim().is_empty())
        && user_exists(&state.pool, "email_", email, Some(&id)).await?
    {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.account.email_exists",
        ))));
    }
    let today = chrono::Utc::now().date_naive();
    let disabling =
        param.status == Some(UserStatus::Disabled) && user.status != Some(UserStatus::Disabled);
    let mut merged = svc::merge_user_update(&user, &param, today)?;
    if param.custom_fields.is_some() {
        let definitions =
            load_custom_field_definitions(&state.pool, CustomFieldScope::User).await?;
        let merged_fields = validate_and_merge_custom_fields(
            user.expand.as_deref(),
            param.custom_fields.as_ref(),
            &definitions,
            true,
        )
        .map_err(custom_field_value_error)?;
        merged.expand = if merged_fields.is_empty() {
            None
        } else {
            Some(serialize_custom_fields(&merged_fields))
        };
    }
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    sqlx::query(
        "UPDATE brainid_user SET email_ = $1, phone_ = $2, phone_area_code = $3, full_name = $4, nick_name = $5, avatar_ = $6, status_ = $7, expire_date = $8, remark_ = $9, email_verified = $10, phone_verified = $11, expand_ = $12, update_by = $13, update_time = CURRENT_TIMESTAMP WHERE id_ = $14",
    )
    .bind(merged.email.clone())
    .bind(merged.phone.clone())
    .bind(merged.phone_area_code.clone())
    .bind(merged.full_name.clone())
    .bind(merged.nick_name.clone())
    .bind(merged.avatar.clone())
    .bind(merged.status.map(|status| status.code_str()))
    .bind(merged.expire_date)
    .bind(merged.base.remark.clone())
    .bind(merged.email_verified)
    .bind(merged.phone_verified)
    .bind(merged.expand.as_deref())
    .bind(&actor)
    .bind(&id)
    .execute(&mut *tx)
    .await?;
    let existing_detail = load_user_detail(&state.pool, &id).await?;
    let detail = match existing_detail {
        Some(detail) => svc::merge_user_detail(&detail, &param),
        None => UserDetailEntity {
            user_id: Some(id.clone()),
            id_card: param.id_card.clone(),
            address: param.address.clone(),
            ..Default::default()
        },
    };
    if detail.base.id.is_some() {
        sqlx::query(
            "UPDATE brainid_user_detail SET id_card = $1, address_ = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $4",
        )
        .bind(detail.id_card.clone())
        .bind(detail.address.clone())
        .bind(&actor)
        .bind(detail.base.id.clone())
        .execute(&mut *tx)
        .await?;
    } else {
        sqlx::query(
            "INSERT INTO brainid_user_detail (id_, user_id, id_card, address_, create_by, update_by, remark_, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $5, '', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(&id)
        .bind(detail.id_card.clone())
        .bind(detail.address.clone())
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    }
    tx.commit().await?;
    if disabling {
        crate::session_termination::terminate_auth_and_mgt_sessions(
            &state,
            user.username.as_deref().unwrap_or_default(),
        )
        .await?;
    }
    Ok(ok_response(true))
}

async fn delete_user_rows(
    tx: &mut sqlx::Transaction<'_, Postgres>,
    ids: &[String],
) -> Result<(), sqlx::Error> {
    sqlx::query("DELETE FROM brainid_user WHERE id_ = ANY($1)")
        .bind(ids.to_vec())
        .execute(&mut **tx)
        .await?;
    sqlx::query("DELETE FROM brainid_user_detail WHERE user_id = ANY($1)")
        .bind(ids.to_vec())
        .execute(&mut **tx)
        .await?;
    sqlx::query("DELETE FROM brainid_organization_member WHERE user_id = ANY($1)")
        .bind(ids.to_vec())
        .execute(&mut **tx)
        .await?;
    sqlx::query("DELETE FROM brainid_user_group_member WHERE user_id = ANY($1)")
        .bind(ids.to_vec())
        .execute(&mut **tx)
        .await?;
    sqlx::query("DELETE FROM brainid_user_idp_bind WHERE user_id = ANY($1)")
        .bind(ids.to_vec())
        .execute(&mut **tx)
        .await?;
    sqlx::query("DELETE FROM brainid_app_access_policy WHERE subject_id = ANY($1)")
        .bind(ids.to_vec())
        .execute(&mut **tx)
        .await?;
    Ok(())
}

async fn user_delete(State(state): State<AppState>, Path(id): Path<String>) -> ApiResult<Response> {
    let Some(user) = load_user(&state.pool, &id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.delete_failed_not_found",
        ))));
    };
    if svc::is_administrator(&user) {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        ))));
    }
    let mut tx = state.pool.begin().await?;
    delete_user_rows(&mut tx, &[id]).await?;
    tx.commit().await?;
    crate::session_termination::terminate_auth_and_mgt_sessions(
        &state,
        user.username.as_deref().unwrap_or_default(),
    )
    .await?;
    Ok(ok_response(true))
}

async fn user_batch_delete(
    State(state): State<AppState>,
    RawQuery(raw): RawQuery,
) -> ApiResult<Response> {
    let ids = parse_ids(raw, "ids");
    if ids.is_empty() {
        return Ok(ok_response(false));
    }
    let rows = sqlx::query(&format!(
        "SELECT {} FROM brainid_user WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::USER_COLUMNS
    ))
    .bind(ids.clone())
    .fetch_all(&state.pool)
    .await?;
    let mut usernames = Vec::new();
    for row in &rows {
        let user = db::user_from_row(row)?;
        if svc::is_administrator(&user) {
            return Err(ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.common.operation_failed",
            ))));
        }
        usernames.push(user.username.unwrap_or_default());
    }
    let mut tx = state.pool.begin().await?;
    delete_user_rows(&mut tx, &ids).await?;
    tx.commit().await?;
    for username in &usernames {
        crate::session_termination::terminate_auth_and_mgt_sessions(&state, username).await?;
    }
    Ok(ok_response(true))
}

async fn user_groups(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let group_type = query
        .get("groupType")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty());
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {} FROM brainid_user_group WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
        db::USER_GROUP_COLUMNS
    ));
    if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
        list_builder
            .push(" AND name_ LIKE ")
            .push_bind(format!("%{name}%"));
    }
    if let Some(code) = query.get("code").filter(|value| !value.trim().is_empty()) {
        list_builder
            .push(" AND code_ LIKE ")
            .push_bind(format!("%{code}%"));
    }
    if let Some(group_type) = group_type {
        list_builder
            .push(" AND group_type = ")
            .push_bind(group_type.to_string());
    }
    list_builder.push(" ORDER BY update_time DESC NULLS LAST LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        items.push(user_group_result_from_row(row)?);
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_user_group WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
        count_builder
            .push(" AND name_ LIKE ")
            .push_bind(format!("%{name}%"));
    }
    if let Some(code) = query.get("code").filter(|value| !value.trim().is_empty()) {
        count_builder
            .push(" AND code_ LIKE ")
            .push_bind(format!("%{code}%"));
    }
    if let Some(group_type) = group_type {
        count_builder
            .push(" AND group_type = ")
            .push_bind(group_type.to_string());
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

async fn user_group_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<UserGroupCreateParam>,
) -> ApiResult<Response> {
    required(
        param.name.as_deref(),
        "validation.mgt.user_group_name.required",
    )?;
    required(
        param.code.as_deref(),
        "validation.mgt.user_group_code.required",
    )?;
    let group_type = param
        .group_type
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .unwrap_or(GROUP_TYPE_STATIC);
    if group_type != GROUP_TYPE_STATIC && group_type != GROUP_TYPE_DYNAMIC {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_group.group_type.invalid"),
        ])));
    }
    let dynamic_rule = if group_type == GROUP_TYPE_DYNAMIC {
        let Some(filter_rule) = param.filter_rule.as_ref() else {
            return Err(ApiError(crate::services::setting::constraint_violation(&[
                Messages::get0("validation.mgt.user_group.filter_rule.required"),
            ])));
        };
        let rule = parse_user_group_rule(filter_rule)?;
        Some((rule, filter_rule.to_string()))
    } else {
        None
    };
    let actor = actor(&identity);
    let id = uuid::Uuid::new_v4().to_string();
    let mut tx = state.pool.begin().await?;
    if let Some((rule, _)) = &dynamic_rule {
        brainid_core::user_group::validate_rule_references(&mut tx, Some(&id), rule)
            .await
            .map_err(dynamic_group_error)?;
    }
    sqlx::query(
        "INSERT INTO brainid_user_group (id_, name_, code_, remark_, group_type, filter_rule, is_enabled, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, TRUE, $7, $7, FALSE, (CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Shanghai'), (CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Shanghai'))",
    )
    .bind(&id)
    .bind(param.name.clone())
    .bind(param.code.clone())
    .bind(param.remark.clone())
    .bind(group_type)
    .bind(dynamic_rule.as_ref().map(|(_, filter_rule)| filter_rule.as_str()))
    .bind(&actor)
    .execute(&mut *tx)
    .await?;
    if let Some((_, filter_rule)) = &dynamic_rule {
        sqlx::query(
            "INSERT INTO brainid_user_group_rule_history (id_, group_id, version_, filter_rule, create_by, create_time) VALUES ($1, $2, 1, $3, $4, CURRENT_TIMESTAMP)",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(&id)
        .bind(filter_rule)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
        brainid_core::user_group::request_group_refresh_in_transaction(&mut tx, &id)
            .await
            .map_err(dynamic_group_error)?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn user_group_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<UserGroupUpdateParam>,
) -> ApiResult<Response> {
    let Some(id) = param.id.clone() else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_group_id.required"),
        ])));
    };
    let actor = actor(&identity);
    sqlx::query(
        "UPDATE brainid_user_group SET name_ = COALESCE($1, name_), code_ = COALESCE($2, code_), remark_ = COALESCE($3, remark_), update_by = $4, update_time = CURRENT_TIMESTAMP WHERE id_ = $5",
    )
    .bind(param.name.clone())
    .bind(param.code.clone())
    .bind(param.remark.clone())
    .bind(&actor)
    .bind(&id)
    .execute(&state.pool)
    .await?;
    Ok(ok_response(true))
}

async fn user_group_get(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_user_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::USER_GROUP_COLUMNS
    ))
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    let result = match row {
        Some(row) => Some(user_group_result_from_row(&row)?),
        None => None,
    };
    Ok(ok_response(result))
}

async fn user_group_delete(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let Some(group) = load_user_group(&state.pool, &id).await? else {
        return Err(ApiError(BrainIdException::detailed(
            "user_group_not_exist",
            Messages::get0("error.mgt.user_group.delete_failed_not_found"),
            400,
        )));
    };
    if group.group_type == GROUP_TYPE_DYNAMIC {
        let mut tx = state.pool.begin().await?;
        let locked = sqlx::query_scalar::<_, String>(
            "SELECT id_ FROM brainid_user_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) FOR UPDATE",
        )
        .bind(&id)
        .fetch_optional(&mut *tx)
        .await?;
        if locked.is_none() {
            return Err(ApiError(BrainIdException::detailed(
                "user_group_not_exist",
                Messages::get0("error.mgt.user_group.delete_failed_not_found"),
                400,
            )));
        }
        sqlx::query("DELETE FROM brainid_user_group_member WHERE group_id = $1")
            .bind(&id)
            .execute(&mut *tx)
            .await?;
        sqlx::query("DELETE FROM brainid_user_group_exception WHERE group_id = $1")
            .bind(&id)
            .execute(&mut *tx)
            .await?;
        sqlx::query("DELETE FROM brainid_user_group_rule_history WHERE group_id = $1")
            .bind(&id)
            .execute(&mut *tx)
            .await?;
        sqlx::query("DELETE FROM brainid_user_group WHERE id_ = $1")
            .bind(&id)
            .execute(&mut *tx)
            .await?;
        tx.commit().await?;
        return Ok(ok_response(true));
    }
    let members: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_user_group_member WHERE group_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_one(&state.pool)
    .await?;
    if members > 0 {
        return Err(ApiError(BrainIdException::detailed(
            "user_group_exist_user",
            Messages::get0("error.mgt.user_group.delete_contains_users"),
            400,
        )));
    }
    sqlx::query("DELETE FROM brainid_user_group WHERE id_ = $1")
        .bind(&id)
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

async fn user_group_members(
    State(state): State<AppState>,
    Path(id): Path<String>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let full_name = query
        .get("fullName")
        .filter(|value| !value.trim().is_empty());
    let pattern = full_name.map(|value| format!("%{value}%"));
    let mut list_builder = QueryBuilder::<Postgres>::new(
        "SELECT u.id_, u.username_, u.password_, u.email_, u.phone_, u.phone_area_code, u.full_name, u.nick_name, u.avatar_, u.data_origin, u.identity_source_id, u.email_verified, u.phone_verified, u.external_id, u.expire_date, u.lock_expired_time, u.need_change_password, u.status_, u.auth_total, u.last_auth_ip, u.last_auth_time, u.expand_, u.last_update_password_time, u.create_by, u.update_by, u.remark_, u.user_type, u.create_time, u.update_time, STRING_AGG(o.display_path, ',') AS org_display_path FROM brainid_user u JOIN brainid_user_group_member gm ON gm.user_id = u.id_ AND gm.group_id = ",
    );
    list_builder.push_bind(id.clone());
    list_builder.push(" AND (gm.is_deleted IS NULL OR gm.is_deleted = FALSE) LEFT JOIN brainid_organization_member om ON om.user_id = u.id_ AND (om.is_deleted IS NULL OR om.is_deleted = FALSE) LEFT JOIN brainid_organization o ON o.id_ = om.org_id AND (o.is_deleted IS NULL OR o.is_deleted = FALSE) WHERE (u.is_deleted IS NULL OR u.is_deleted = FALSE)");
    if let Some(pattern) = &pattern {
        list_builder
            .push(" AND u.full_name LIKE ")
            .push_bind(pattern.clone());
    }
    list_builder.push(" GROUP BY u.id_ ORDER BY u.create_time DESC NULLS LAST LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        let entity = db::user_from_row(row)?;
        let org_display_path: Option<String> = row.try_get("org_display_path")?;
        items.push(svc::group_member_result(&UserRow {
            entity,
            org_display_path,
        }));
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(DISTINCT u.id_) FROM brainid_user u JOIN brainid_user_group_member gm ON gm.user_id = u.id_ AND gm.group_id = ",
    );
    count_builder.push_bind(id.clone());
    count_builder.push(" AND (gm.is_deleted IS NULL OR gm.is_deleted = FALSE) WHERE (u.is_deleted IS NULL OR u.is_deleted = FALSE)");
    if let Some(pattern) = &pattern {
        count_builder
            .push(" AND u.full_name LIKE ")
            .push_bind(pattern.clone());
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
    Ok(ok_response(Page::new(
        items,
        Pagination::new(total, total_pages, page.current),
    )))
}

async fn user_group_add_members(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
    RawQuery(raw): RawQuery,
) -> ApiResult<Response> {
    let mut seen = HashSet::new();
    let user_ids: Vec<String> = parse_ids(raw, "userIds")
        .into_iter()
        .filter(|user_id| seen.insert(user_id.clone()))
        .collect();
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    let group_type = sqlx::query_scalar::<_, String>(
        "SELECT group_type FROM brainid_user_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) FOR UPDATE",
    )
    .bind(&id)
    .fetch_optional(&mut *tx)
    .await?;
    let Some(group_type) = group_type else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user_group.operation_failed_not_found",
        ))));
    };
    if group_type == GROUP_TYPE_DYNAMIC {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_group.dynamic_member_readonly"),
        ])));
    }
    if user_ids.is_empty() {
        tx.commit().await?;
        return Ok(ok_response(true));
    }
    let existing_users: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_user WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&user_ids)
    .fetch_one(&mut *tx)
    .await?;
    if existing_users != i64::try_from(user_ids.len()).unwrap_or(i64::MAX) {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("error.mgt.position.member_not_found"),
        ])));
    }
    let active_member_ids: Vec<String> = sqlx::query_scalar(
        "SELECT user_id FROM brainid_user_group_member WHERE group_id = $1 AND user_id = ANY($2) AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .bind(&user_ids)
    .fetch_all(&mut *tx)
    .await?;
    let active_members: HashSet<String> = active_member_ids.into_iter().collect();
    for user_id in &user_ids {
        if active_members.contains(user_id) {
            continue;
        }
        sqlx::query(
            "INSERT INTO brainid_user_group_member (id_, group_id, user_id, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $4, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(&id)
        .bind(user_id)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn user_group_remove_members(
    State(state): State<AppState>,
    Path(id): Path<String>,
    RawQuery(raw): RawQuery,
) -> ApiResult<Response> {
    let user_ids = parse_ids(raw, "userIds");
    let group_type = sqlx::query_scalar::<_, String>(
        "SELECT group_type FROM brainid_user_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    let Some(group_type) = group_type else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user_group.operation_failed_not_found",
        ))));
    };
    if group_type == GROUP_TYPE_DYNAMIC {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_group.dynamic_member_readonly"),
        ])));
    }
    sqlx::query("DELETE FROM brainid_user_group_member WHERE group_id = $1 AND user_id = ANY($2)")
        .bind(&id)
        .bind(user_ids)
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

async fn user_group_update_rule(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<UserGroupRuleUpdateParam>,
) -> ApiResult<Response> {
    let Some(id) = param
        .id
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
    else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_group_id.required"),
        ])));
    };
    let mut tx = state.pool.begin().await?;
    let group = sqlx::query(
        "SELECT group_type, is_enabled FROM brainid_user_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) FOR UPDATE",
    )
    .bind(&id)
    .fetch_optional(&mut *tx)
    .await?;
    let Some(group) = group else {
        return Err(dynamic_group_error(DynamicGroupError::NotFound(id.clone())));
    };
    let group_type: String = group.try_get("group_type")?;
    if group_type != GROUP_TYPE_DYNAMIC {
        return Err(dynamic_group_error(DynamicGroupError::NotDynamic(
            id.clone(),
        )));
    }
    let enabled: bool = group.try_get("is_enabled")?;
    let Some(filter_rule) = param.filter_rule.as_ref() else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_group.filter_rule.required"),
        ])));
    };
    let rule = parse_user_group_rule(filter_rule)?;
    brainid_core::user_group::validate_rule_references(&mut tx, Some(&id), &rule)
        .await
        .map_err(dynamic_group_error)?;
    let actor = actor(&identity);
    sqlx::query(
        "UPDATE brainid_user_group SET filter_rule = $1, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $3",
    )
    .bind(filter_rule.to_string())
    .bind(&actor)
    .bind(&id)
    .execute(&mut *tx)
    .await?;
    let next_version: i32 = sqlx::query_scalar(
        "SELECT COALESCE(MAX(version_), 0) + 1 FROM brainid_user_group_rule_history WHERE group_id = $1",
    )
    .bind(&id)
    .fetch_one(&mut *tx)
    .await?;
    sqlx::query(
        "INSERT INTO brainid_user_group_rule_history (id_, group_id, version_, filter_rule, create_by, create_time) VALUES ($1, $2, $3, $4, $5, CURRENT_TIMESTAMP)",
    )
    .bind(uuid::Uuid::new_v4().to_string())
    .bind(&id)
    .bind(next_version)
    .bind(filter_rule.to_string())
    .bind(&actor)
    .execute(&mut *tx)
    .await?;
    let refresh_status = if enabled {
        brainid_core::user_group::request_group_refresh_in_transaction(&mut tx, &id)
            .await
            .map_err(dynamic_group_error)?;
        sqlx::query_scalar("SELECT refresh_status FROM brainid_user_group WHERE id_ = $1")
            .bind(&id)
            .fetch_one(&mut *tx)
            .await?
    } else {
        brainid_core::user_group::REFRESH_STATUS_IDLE.to_string()
    };
    tx.commit().await?;
    Ok(ok_response(UserGroupRefreshResult { refresh_status }))
}

async fn user_group_preview_rule(
    State(state): State<AppState>,
    Json(param): Json<UserGroupRulePreviewParam>,
) -> ApiResult<Response> {
    let Some(filter_rule) = param.filter_rule.as_ref() else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_group.filter_rule.required"),
        ])));
    };
    let rule = parse_user_group_rule(filter_rule)?;
    let preview = brainid_core::user_group::preview_rule(&state.pool, &rule)
        .await
        .map_err(dynamic_group_error)?;
    let users = preview.users.iter().map(preview_user_result).collect();
    Ok(ok_response(UserGroupRulePreviewResult {
        total: preview.total,
        users,
    }))
}

async fn user_group_refresh(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let Some(group) = load_user_group(&state.pool, &id).await? else {
        return Err(dynamic_group_error(DynamicGroupError::NotFound(id.clone())));
    };
    if group.group_type != GROUP_TYPE_DYNAMIC {
        return Err(dynamic_group_error(DynamicGroupError::NotDynamic(
            id.clone(),
        )));
    }
    if !group.enabled {
        return Err(dynamic_group_error(DynamicGroupError::Disabled(id.clone())));
    }
    brainid_core::user_group::request_group_refresh(&state.pool, &id)
        .await
        .map_err(dynamic_group_error)?;
    let refresh_status: String =
        sqlx::query_scalar("SELECT refresh_status FROM brainid_user_group WHERE id_ = $1")
            .bind(&id)
            .fetch_one(&state.pool)
            .await?;
    Ok(ok_response(UserGroupRefreshResult { refresh_status }))
}

async fn user_group_enable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let mut tx = state.pool.begin().await?;
    let group = sqlx::query(
        "SELECT group_type FROM brainid_user_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) FOR UPDATE",
    )
    .bind(&id)
    .fetch_optional(&mut *tx)
    .await?;
    let Some(group) = group else {
        return Err(dynamic_group_error(DynamicGroupError::NotFound(id.clone())));
    };
    let group_type: String = group.try_get("group_type")?;
    if group_type != GROUP_TYPE_DYNAMIC {
        return Err(dynamic_group_error(DynamicGroupError::NotDynamic(
            id.clone(),
        )));
    }
    let actor = actor(&identity);
    sqlx::query(
        "UPDATE brainid_user_group SET is_enabled = TRUE, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
    )
    .bind(&id)
    .bind(&actor)
    .execute(&mut *tx)
    .await?;
    brainid_core::user_group::request_group_refresh_in_transaction(&mut tx, &id)
        .await
        .map_err(dynamic_group_error)?;
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn user_group_disable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let Some(group) = load_user_group(&state.pool, &id).await? else {
        return Err(dynamic_group_error(DynamicGroupError::NotFound(id)));
    };
    if group.group_type != GROUP_TYPE_DYNAMIC {
        return Err(dynamic_group_error(DynamicGroupError::NotDynamic(id)));
    }
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    sqlx::query(
        "UPDATE brainid_user_group SET is_enabled = FALSE, refresh_status = 'idle', refresh_error = NULL, refresh_started_time = NULL, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
    )
    .bind(&id)
    .bind(&actor)
    .execute(&mut *tx)
    .await?;
    sqlx::query("DELETE FROM brainid_user_group_member WHERE group_id = $1")
        .bind(&id)
        .execute(&mut *tx)
        .await?;
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn user_group_rule_history(
    State(state): State<AppState>,
    Path(id): Path<String>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    ensure_dynamic_user_group(&state.pool, &id).await?;
    let rows = sqlx::query(
        "SELECT id_, group_id, version_, filter_rule, create_by, create_time FROM brainid_user_group_rule_history WHERE group_id = $1 ORDER BY version_ DESC LIMIT $2 OFFSET $3",
    )
    .bind(&id)
    .bind(i64::from(page.page_size))
    .bind(i64::from(page.current_index()) * i64::from(page.page_size))
    .fetch_all(&state.pool)
    .await?;
    let mut items = Vec::new();
    for row in &rows {
        let filter_rule: Option<String> = row.try_get("filter_rule")?;
        let filter_rule = filter_rule
            .map(|raw| serde_json::from_str::<serde_json::Value>(&raw))
            .transpose()
            .map_err(|error| sqlx::Error::Decode(Box::new(error)))?;
        items.push(UserGroupRuleHistoryResult {
            id: row.try_get("id_")?,
            group_id: row.try_get("group_id")?,
            version: row.try_get("version_")?,
            filter_rule,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
        });
    }
    let total: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_user_group_rule_history WHERE group_id = $1",
    )
    .bind(&id)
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

async fn user_group_exception_list(
    State(state): State<AppState>,
    Path(id): Path<String>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let exception_type = validate_exception_type(query.get("exceptionType").map(String::as_str))?;
    ensure_dynamic_user_group(&state.pool, &id).await?;
    let pattern = query
        .get("fullName")
        .filter(|value| !value.trim().is_empty())
        .map(|value| format!("%{value}%"));
    let mut list_builder = QueryBuilder::<Postgres>::new(
        "SELECT u.id_, u.username_, u.password_, u.email_, u.phone_, u.phone_area_code, u.full_name, u.nick_name, u.avatar_, u.data_origin, u.identity_source_id, u.email_verified, u.phone_verified, u.external_id, u.expire_date, u.lock_expired_time, u.need_change_password, u.status_, u.auth_total, u.last_auth_ip, u.last_auth_time, u.expand_, u.last_update_password_time, u.create_by, u.update_by, u.remark_, u.user_type, u.create_time, u.update_time, STRING_AGG(o.display_path, ',') AS org_display_path FROM brainid_user u JOIN brainid_user_group_exception e ON e.user_id = u.id_ AND e.group_id = ",
    );
    list_builder.push_bind(id.clone());
    list_builder.push(" AND e.exception_type = ");
    list_builder.push_bind(exception_type.clone());
    list_builder.push(" AND (e.is_deleted IS NULL OR e.is_deleted = FALSE) LEFT JOIN brainid_organization_member om ON om.user_id = u.id_ AND (om.is_deleted IS NULL OR om.is_deleted = FALSE) LEFT JOIN brainid_organization o ON o.id_ = om.org_id AND (o.is_deleted IS NULL OR o.is_deleted = FALSE) WHERE (u.is_deleted IS NULL OR u.is_deleted = FALSE)");
    if let Some(pattern) = &pattern {
        list_builder
            .push(" AND u.full_name LIKE ")
            .push_bind(pattern.clone());
    }
    list_builder.push(" GROUP BY u.id_ ORDER BY u.id_ LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        let entity = db::user_from_row(row)?;
        let org_display_path: Option<String> = row.try_get("org_display_path")?;
        items.push(svc::group_member_result(&UserRow {
            entity,
            org_display_path,
        }));
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(DISTINCT u.id_) FROM brainid_user u JOIN brainid_user_group_exception e ON e.user_id = u.id_ AND e.group_id = ",
    );
    count_builder.push_bind(id.clone());
    count_builder.push(" AND e.exception_type = ");
    count_builder.push_bind(exception_type.clone());
    count_builder.push(" AND (e.is_deleted IS NULL OR e.is_deleted = FALSE) WHERE (u.is_deleted IS NULL OR u.is_deleted = FALSE)");
    if let Some(pattern) = &pattern {
        count_builder
            .push(" AND u.full_name LIKE ")
            .push_bind(pattern.clone());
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

async fn user_group_exception_add(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
    Json(param): Json<UserGroupExceptionAddParam>,
) -> ApiResult<Response> {
    let exception_type = validate_exception_type(param.exception_type.as_deref())?;
    let user_ids = param
        .user_ids
        .as_deref()
        .map(normalize_exception_user_ids)
        .unwrap_or_default();
    if user_ids.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_group.exception_users.required"),
        ])));
    }
    ensure_dynamic_user_group(&state.pool, &id).await?;
    ensure_exception_users_exist(&state.pool, &user_ids).await?;
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    let mut changed = false;
    for user_id in &user_ids {
        let result = sqlx::query(
            "INSERT INTO brainid_user_group_exception (id_, group_id, user_id, exception_type, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, CURRENT_TIMESTAMP, $5, CURRENT_TIMESTAMP, FALSE) ON CONFLICT DO NOTHING",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(&id)
        .bind(user_id.as_str())
        .bind(&exception_type)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
        changed |= result.rows_affected() > 0;
    }
    if changed {
        brainid_core::user_group::request_group_refresh_in_transaction(&mut tx, &id)
            .await
            .map_err(dynamic_group_error)?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn user_group_exception_remove(
    State(state): State<AppState>,
    Path(id): Path<String>,
    RawQuery(raw): RawQuery,
) -> ApiResult<Response> {
    let exception_type = raw.as_deref().and_then(|raw| {
        url::form_urlencoded::parse(raw.as_bytes())
            .find_map(|(name, value)| (name == "exceptionType").then(|| value.into_owned()))
    });
    let exception_type = validate_exception_type(exception_type.as_deref())?;
    let user_ids = parse_ids(raw, "userIds");
    ensure_dynamic_user_group(&state.pool, &id).await?;
    if user_ids.is_empty() {
        return Ok(ok_response(true));
    }
    let mut tx = state.pool.begin().await?;
    let result = sqlx::query(
        "DELETE FROM brainid_user_group_exception WHERE group_id = $1 AND exception_type = $2 AND user_id = ANY($3) AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .bind(&exception_type)
    .bind(&user_ids)
    .execute(&mut *tx)
    .await?;
    if result.rows_affected() > 0 {
        brainid_core::user_group::request_group_refresh_in_transaction(&mut tx, &id)
            .await
            .map_err(dynamic_group_error)?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn insert_user_history_password(
    tx: &mut sqlx::Transaction<'_, Postgres>,
    user_id: &str,
    encoded_password: &str,
    actor: &str,
) -> Result<(), sqlx::Error> {
    sqlx::query("INSERT INTO brainid_user_history_password (id_, user_id, password_, change_time, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, $4, $4, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(user_id)
        .bind(encoded_password)
        .bind(actor)
        .execute(&mut **tx)
        .await?;
    Ok(())
}

async fn user_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<UserCreateParam>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    if param
        .organization_id
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.organization.required"));
    }
    if param
        .username
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.username.required"));
    }
    if param
        .password
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.login_password.required"));
    }
    if param
        .full_name
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.full_name.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let phone = param
        .phone
        .as_deref()
        .filter(|value| !value.trim().is_empty());
    let email = param
        .email
        .as_deref()
        .filter(|value| !value.trim().is_empty());
    if phone.is_none() && email.is_none() {
        return Err(ApiError(BrainIdException::with_status(
            Messages::get0("error.mgt.account.phone_or_email_required"),
            400,
        )));
    }
    if let Some(email) = email {
        if !is_email_validate(email) {
            return Err(ApiError(crate::services::setting::constraint_violation(&[
                Messages::get0("validation.mgt.email.invalid"),
            ])));
        }
        if user_exists(&state.pool, "email_", email, None).await? {
            return Err(ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.account.email_exists",
            ))));
        }
    }
    if let Some(phone) = phone {
        if !is_phone_validate(phone) {
            return Err(ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.account.invalid_phone_format",
            ))));
        }
        let area = get_phone_area_code(phone).map_err(|_| {
            ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.account.invalid_phone_format",
            )))
        })?;
        let national = get_phone_number(phone).map_err(|_| {
            ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.account.invalid_phone_format",
            )))
        })?;
        if phone_exists(&state.pool, &area, &national, None).await? {
            return Err(ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.account.phone_exists",
            ))));
        }
    }
    let username = param.username.clone().unwrap_or_default();
    if user_exists(&state.pool, "username_", &username, None).await? {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.account.username_exists",
        ))));
    }
    let raw_password = param.password.clone().unwrap_or_default();
    let encoded = crate::services::account::encode_password_blocking(raw_password.clone()).await?;
    let now = chrono::Local::now().naive_local();
    let mut entity = svc::user_create_entity(&param, encoded.clone(), now)?;
    let definitions = load_custom_field_definitions(&state.pool, CustomFieldScope::User).await?;
    let custom_fields =
        validate_and_merge_custom_fields(None, param.custom_fields.as_ref(), &definitions, true)
            .map_err(custom_field_value_error)?;
    entity.expand = if custom_fields.is_empty() {
        None
    } else {
        Some(serialize_custom_fields(&custom_fields))
    };
    crate::password::validate_new_user_password_policy(
        &state.pool,
        param.organization_id.as_deref(),
        &entity,
        &raw_password,
    )
    .await?;
    let id = uuid::Uuid::new_v4().to_string();
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    sqlx::query("INSERT INTO brainid_user (id_, username_, user_type, password_, email_, phone_, phone_area_code, full_name, nick_name, avatar_, data_origin, email_verified, phone_verified, expire_date, status_, auth_total, last_update_password_time, create_by, update_by, remark_, expand_, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, 0, $16, $17, $17, $18, $19, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
        .bind(&id)
        .bind(entity.username.as_deref())
        .bind(entity.user_type.as_ref().map(|value| value.r#type.as_str()))
        .bind(entity.password.as_deref())
        .bind(entity.email.as_deref())
        .bind(entity.phone.as_deref())
        .bind(entity.phone_area_code.as_deref())
        .bind(entity.full_name.as_deref())
        .bind(entity.nick_name.as_deref())
        .bind(entity.avatar.as_deref())
        .bind(entity.data_origin.as_deref())
        .bind(entity.email_verified)
        .bind(entity.phone_verified)
        .bind(entity.expire_date)
        .bind(entity.status.map(|value| value.code_str()))
        .bind(entity.last_update_password_time)
        .bind(&actor)
        .bind(entity.base.remark.as_deref())
        .bind(entity.expand.as_deref())
        .execute(&mut *tx)
        .await?;
    insert_user_history_password(&mut tx, &id, &encoded, &actor).await?;
    sqlx::query("INSERT INTO brainid_user_detail (id_, user_id, create_by, update_by, is_deleted, remark_, create_time, update_time) VALUES ($1, $2, $3, $3, FALSE, '', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(&id)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    if let Some(organization_id) = param.organization_id.as_deref() {
        sqlx::query("INSERT INTO brainid_organization_member (id_, org_id, user_id, create_by, update_by, is_deleted, remark_, create_time, update_time) VALUES ($1, $2, $3, $4, $4, FALSE, '', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
            .bind(uuid::Uuid::new_v4().to_string())
            .bind(organization_id)
            .bind(&id)
            .bind(&actor)
            .execute(&mut *tx)
            .await?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn user_reset_password(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<ResetPasswordParam>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    if param
        .id
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.user_id.required"));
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
    let id = param.id.clone().unwrap_or_default();
    let Some(user) = load_user(&state.pool, &id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.operation_failed_not_found",
        ))));
    };
    if svc::is_administrator(&user) {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        ))));
    }
    use base64::Engine as _;
    let raw = param.password.clone().unwrap_or_default();
    let decoded = base64::engine::general_purpose::URL_SAFE
        .decode(raw.as_bytes())
        .or_else(|_| base64::engine::general_purpose::URL_SAFE_NO_PAD.decode(raw.as_bytes()))
        .map_err(|_| {
            ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.common.operation_failed",
            )))
        })?;
    let password = String::from_utf8(decoded).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        )))
    })?;
    if crate::services::account::matches_password_blocking(
        password.clone(),
        user.password.clone().unwrap_or_default(),
    )
    .await
    {
        return Err(ApiError(
            brainid_support::security::password::exception::password_invalid(Messages::get0(
                "error.uc.password.same_as_current",
            )),
        ));
    }
    crate::password::validate_password_policy(&state.pool, &user, &password).await?;
    let encoded = crate::services::account::encode_password_blocking(password).await?;
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    sqlx::query("UPDATE brainid_user SET password_ = $2, last_update_password_time = CURRENT_TIMESTAMP, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(&id)
        .bind(&encoded)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    insert_user_history_password(&mut tx, &id, &encoded, &actor).await?;
    tx.commit().await?;
    crate::session_termination::terminate_auth_and_mgt_sessions(
        &state,
        user.username.as_deref().unwrap_or_default(),
    )
    .await?;
    Ok(ok_response(true))
}

async fn merge_user_mfa_and_exceptions(
    tx: &mut sqlx::Transaction<'_, Postgres>,
    source_id: &str,
    target_id: &str,
    actor: &str,
) -> Result<(), sqlx::Error> {
    sqlx::query("DELETE FROM brainid_user_mfa_credentials WHERE user_id = $1 AND method IN (SELECT method FROM brainid_user_mfa_credentials WHERE user_id = $2)")
        .bind(source_id)
        .bind(target_id)
        .execute(&mut **tx)
        .await?;
    sqlx::query("UPDATE brainid_user_mfa_credentials SET user_id = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE user_id = $1")
        .bind(source_id)
        .bind(target_id)
        .bind(actor)
        .execute(&mut **tx)
        .await?;
    sqlx::query("DELETE FROM brainid_user_group_exception WHERE user_id = $1 AND group_id IN (SELECT group_id FROM brainid_user_group_exception WHERE user_id = $2)")
        .bind(source_id)
        .bind(target_id)
        .execute(&mut **tx)
        .await?;
    sqlx::query("UPDATE brainid_user_group_exception SET user_id = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE user_id = $1")
        .bind(source_id)
        .bind(target_id)
        .bind(actor)
        .execute(&mut **tx)
        .await?;
    Ok(())
}

async fn user_merge(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<UserMergeParam>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    if param
        .source_user_id
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.user_id.required"));
    }
    if param
        .target_user_id
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.user_id.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let source_id = param.source_user_id.clone().unwrap_or_default();
    let target_id = param.target_user_id.clone().unwrap_or_default();
    if source_id == target_id {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.merge_failed_same_account",
        ))));
    }
    let Some(source) = load_user(&state.pool, &source_id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.merge_failed_source_not_found",
        ))));
    };
    let Some(target) = load_user(&state.pool, &target_id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.merge_failed_target_not_found",
        ))));
    };
    if source
        .user_type
        .as_ref()
        .is_some_and(|value| value.is_admin())
    {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.merge_failed_administrator",
        ))));
    }
    let has_identity = |user: &UserEntity| {
        user.identity_source_id
            .as_deref()
            .is_some_and(|value| !value.trim().is_empty())
            || user
                .external_id
                .as_deref()
                .is_some_and(|value| !value.trim().is_empty())
    };
    let source_has_identity = has_identity(&source);
    let target_has_identity = has_identity(&target);
    if source_has_identity
        && target_has_identity
        && source.identity_source_id != target.identity_source_id
    {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.merge_failed_identity_conflict",
        ))));
    }
    if source_has_identity && target_has_identity && source.external_id != target.external_id {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.merge_failed_identity_conflict",
        ))));
    }
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    sqlx::query("UPDATE brainid_organization_member s SET is_deleted = TRUE WHERE s.user_id = $1 AND EXISTS (SELECT 1 FROM brainid_organization_member t WHERE t.user_id = $2 AND t.org_id = s.org_id AND (t.is_deleted IS NULL OR t.is_deleted = FALSE)) AND (s.is_deleted IS NULL OR s.is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_organization_member SET user_id = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_user_group_member s SET is_deleted = TRUE WHERE s.user_id = $1 AND EXISTS (SELECT 1 FROM brainid_user_group_member t WHERE t.user_id = $2 AND t.group_id = s.group_id AND (t.is_deleted IS NULL OR t.is_deleted = FALSE)) AND (s.is_deleted IS NULL OR s.is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_user_group_member SET user_id = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_position_member s SET is_deleted = TRUE WHERE s.user_id = $1 AND EXISTS (SELECT 1 FROM brainid_position_member t WHERE t.user_id = $2 AND t.position_id = s.position_id AND (t.is_deleted IS NULL OR t.is_deleted = FALSE)) AND (s.is_deleted IS NULL OR s.is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_position_member SET user_id = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_user_idp_bind s SET is_deleted = TRUE WHERE s.user_id = $1 AND EXISTS (SELECT 1 FROM brainid_user_idp_bind t WHERE t.user_id = $2 AND t.third_party_user_id = s.third_party_user_id AND (t.is_deleted IS NULL OR t.is_deleted = FALSE)) AND (s.is_deleted IS NULL OR s.is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_user_idp_bind SET user_id = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_app_access_policy s SET is_deleted = TRUE WHERE s.subject_id = $1 AND s.subject_type = 'USER' AND EXISTS (SELECT 1 FROM brainid_app_access_policy t WHERE t.subject_id = $2 AND t.subject_type = 'USER' AND t.app_id = s.app_id AND (t.is_deleted IS NULL OR t.is_deleted = FALSE)) AND (s.is_deleted IS NULL OR s.is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_app_access_policy SET subject_id = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE subject_id = $1 AND subject_type = 'USER' AND (is_deleted IS NULL OR is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_app_account s SET is_deleted = TRUE WHERE s.user_id = $1 AND EXISTS (SELECT 1 FROM brainid_app_account t WHERE t.user_id = $2 AND t.app_id = s.app_id AND COALESCE(t.account_, '') = COALESCE(s.account_, '') AND (t.is_deleted IS NULL OR t.is_deleted = FALSE)) AND (s.is_deleted IS NULL OR s.is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_app_account s SET default_ = NULL WHERE s.user_id = $1 AND s.default_ = TRUE AND EXISTS (SELECT 1 FROM brainid_app_account t WHERE t.user_id = $2 AND t.app_id = s.app_id AND t.default_ = TRUE AND (t.is_deleted IS NULL OR t.is_deleted = FALSE)) AND (s.is_deleted IS NULL OR s.is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_app_account SET user_id = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)")
        .bind(&source_id)
        .bind(&target_id)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE brainid_user_history_password SET user_id = $2 WHERE user_id = $1")
        .bind(&source_id)
        .bind(&target_id)
        .execute(&mut *tx)
        .await?;
    merge_user_mfa_and_exceptions(&mut tx, &source_id, &target_id, &actor).await?;
    let source_detail = load_user_detail(&state.pool, &source_id).await?;
    if let Some(source_detail) = source_detail {
        let target_detail = load_user_detail(&state.pool, &target_id).await?;
        match target_detail {
            None => {
                sqlx::query("UPDATE brainid_user_detail SET user_id = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
                    .bind(source_detail.base.id.as_deref())
                    .bind(&target_id)
                    .bind(&actor)
                    .execute(&mut *tx)
                    .await?;
            }
            Some(target_detail) => {
                let id_type = target_detail.id_type.or(source_detail.id_type);
                let pick = |target: &Option<String>, source: &Option<String>| -> Option<String> {
                    match target {
                        Some(value) if !value.trim().is_empty() => target.clone(),
                        _ => source.clone(),
                    }
                };
                let id_card = pick(&target_detail.id_card, &source_detail.id_card);
                let website = pick(&target_detail.website, &source_detail.website);
                let address = pick(&target_detail.address, &source_detail.address);
                sqlx::query("UPDATE brainid_user_detail SET is_deleted = TRUE, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
                    .bind(source_detail.base.id.as_deref())
                    .execute(&mut *tx)
                    .await?;
                sqlx::query("UPDATE brainid_user_detail SET id_type = $2, id_card = $3, website_ = $4, address_ = $5, update_by = $6, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
                    .bind(target_detail.base.id.as_deref())
                    .bind(id_type.map(|value| value.code_str()))
                    .bind(id_card.as_deref())
                    .bind(website.as_deref())
                    .bind(address.as_deref())
                    .bind(&actor)
                    .execute(&mut *tx)
                    .await?;
            }
        }
    }
    sqlx::query(
        "UPDATE brainid_user SET is_deleted = TRUE, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
    )
    .bind(&source_id)
    .execute(&mut *tx)
    .await?;
    let blank = |value: &Option<String>| value.as_deref().is_none_or(|text| text.trim().is_empty());
    let mut email = target.email.clone();
    let mut email_verified = target.email_verified;
    if blank(&target.email) && !blank(&source.email) {
        email = source.email.clone();
        email_verified = Some(source.email_verified == Some(true));
    }
    let mut phone = target.phone.clone();
    let mut phone_area = target.phone_area_code.clone();
    let mut phone_verified = target.phone_verified;
    if blank(&target.phone) && !blank(&source.phone) {
        phone = source.phone.clone();
        phone_area = source.phone_area_code.clone();
        phone_verified = Some(source.phone_verified == Some(true));
    }
    let full_name = if blank(&target.full_name) && !blank(&source.full_name) {
        source.full_name.clone()
    } else {
        target.full_name.clone()
    };
    let nick_name = if blank(&target.nick_name) && !blank(&source.nick_name) {
        source.nick_name.clone()
    } else {
        target.nick_name.clone()
    };
    let avatar = if blank(&target.avatar) && !blank(&source.avatar) {
        source.avatar.clone()
    } else {
        target.avatar.clone()
    };
    let mut identity_source_id = target.identity_source_id.clone();
    let mut external_id = target.external_id.clone();
    let mut data_origin = target.data_origin.clone();
    if !target_has_identity && source_has_identity {
        identity_source_id = source.identity_source_id.clone();
        external_id = source.external_id.clone();
        if source
            .data_origin
            .as_deref()
            .is_some_and(|value| !value.is_empty())
        {
            data_origin = source.data_origin.clone();
        }
    }
    let mut merged_expand =
        brainid_core::custom_field::parse_custom_fields(target.expand.as_deref());
    for (key, value) in brainid_core::custom_field::parse_custom_fields(source.expand.as_deref()) {
        merged_expand.entry(key).or_insert(value);
    }
    let expand = if merged_expand.is_empty() {
        target.expand.clone()
    } else {
        Some(serialize_custom_fields(&merged_expand))
    };
    sqlx::query("UPDATE brainid_user SET email_ = $2, email_verified = $3, phone_ = $4, phone_area_code = $5, phone_verified = $6, full_name = $7, nick_name = $8, avatar_ = $9, identity_source_id = $10, external_id = $11, data_origin = $12, expand_ = $13, update_by = $14, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(&target_id)
        .bind(email.as_deref())
        .bind(email_verified)
        .bind(phone.as_deref())
        .bind(phone_area.as_deref())
        .bind(phone_verified)
        .bind(full_name.as_deref())
        .bind(nick_name.as_deref())
        .bind(avatar.as_deref())
        .bind(identity_source_id.as_deref())
        .bind(external_id.as_deref())
        .bind(data_origin.as_deref())
        .bind(expand.as_deref())
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    tx.commit().await?;
    crate::session_termination::terminate_auth_and_mgt_sessions(
        &state,
        source.username.as_deref().unwrap_or_default(),
    )
    .await?;
    Ok(ok_response(true))
}

async fn user_idp_bind_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let Some(user_id) = query
        .get("userId")
        .filter(|value| !value.trim().is_empty())
        .cloned()
    else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_id.required"),
        ])));
    };
    let rows = sqlx::query(
        "SELECT uib.id_, uib.bind_time, tpu.open_id, idp.type_ AS idp_type, idp.name_ AS idp_name FROM brainid_user_idp_bind uib LEFT JOIN brainid_third_party_user tpu ON tpu.id_ = uib.third_party_user_id LEFT JOIN brainid_identity_provider idp ON idp.id_ = tpu.idp_id WHERE uib.user_id = $1 AND (uib.is_deleted IS NULL OR uib.is_deleted = FALSE) ORDER BY uib.bind_time DESC NULLS LAST",
    )
    .bind(&user_id)
    .fetch_all(&state.pool)
    .await?;
    let mut result = Vec::new();
    for row in &rows {
        result.push(UserIdpBindListResult {
            id: row.try_get("id_")?,
            open_id: row.try_get("open_id")?,
            idp_name: row.try_get("idp_name")?,
            idp_type: row.try_get("idp_type")?,
            bind_time: row.try_get("bind_time")?,
        });
    }
    Ok(ok_response(result))
}

async fn user_unbind_idp(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let Some(id) = query
        .get("id")
        .filter(|value| !value.trim().is_empty())
        .cloned()
    else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.binding_id.required"),
        ])));
    };
    let exists: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_user_idp_bind WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    if exists.is_none() {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user_idp_bind.unbind_failed_not_found",
        ))));
    }
    sqlx::query("UPDATE brainid_user_idp_bind SET is_deleted = TRUE, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(&id)
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

async fn user_login_audit_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let Some(user_id) = query
        .get("userId")
        .filter(|value| !value.trim().is_empty())
        .cloned()
    else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.user_id.required"),
        ])));
    };
    let mut page = parse_page(&query);
    page.sorts = parse_login_audit_sorts(&query);
    validate_page(&page)?;
    use brainid_audit::enums::EventStatus;
    use brainid_audit::event::types::EventType;
    use brainid_audit::search::AuditQueryFactory;
    let audit_query = AuditQueryFactory::user_login_audit_query(&user_id, &page)
        .map_err(|error| ApiError(BrainIdException::new(error.to_string())))?;
    let search = state
        .audit
        .elasticsearch()
        .search(&audit_query)
        .await
        .map_err(|error| ApiError(BrainIdException::new(error.to_string())))?;
    let mut items = Vec::new();
    for document in &search.documents {
        let event = document.event.as_ref();
        let event_type = event
            .and_then(|event| event.event_type.as_deref())
            .and_then(EventType::from_code);
        let app_name = match event_type {
            Some(EventType::AppSso) => {
                let app_id = document
                    .targets
                    .as_ref()
                    .and_then(|targets| targets.first())
                    .and_then(|target| target.id.clone());
                match app_id {
                    Some(app_id) => sqlx::query_scalar::<_, Option<String>>(
                        "SELECT name_ FROM brainid_app WHERE id_ = $1",
                    )
                    .bind(&app_id)
                    .fetch_optional(&state.pool)
                    .await?
                    .flatten(),
                    None => None,
                }
            }
            Some(EventType::LoginUc) => Some(brainid_audit::enums::TargetType::Uc.desc()),
            Some(EventType::LoginMgt) => Some(brainid_audit::enums::TargetType::Mgt.desc()),
            _ => None,
        };
        let geo_value = document.geo_location.as_ref();
        let agent_value = document.user_agent.as_ref();
        let platform = agent_value.map(|value| {
            format!(
                "{} {}",
                value.platform.as_deref().unwrap_or("null"),
                value.platform_version.as_deref().unwrap_or("null")
            )
        });
        items.push(UserLoginAuditListResult {
            id: document.id.clone(),
            app_name,
            client_ip: geo_value.and_then(|value| value.ip.clone()),
            platform,
            browser: agent_value.and_then(|value| value.browser.clone()),
            location: geo_value.and_then(|value| value.city_name.clone()),
            event_status: event
                .and_then(|event| event.status.as_deref())
                .and_then(EventStatus::from_code),
            event_time: event
                .and_then(|event| event.time)
                .map(brainid_support::util::date::date_time_to_local_date_time),
        });
    }
    Ok(ok_response(Page::new(
        items,
        Pagination::new(
            search.total,
            crate::handlers::audit::total_pages(search.total, page.page_size),
            page.current,
        ),
    )))
}

async fn user_otp(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let otp_type = query
        .get("type")
        .filter(|value| !value.trim().is_empty())
        .cloned();
    let channel_code = query
        .get("channel")
        .filter(|value| !value.trim().is_empty())
        .cloned();
    let mut messages = Vec::new();
    if otp_type.is_none() {
        messages.push(Messages::get0("validation.mgt.send_scenario.required"));
    }
    let channel = channel_code
        .as_deref()
        .and_then(brainid_communal::enums::MessageNoticeChannel::from_code);
    if channel.is_none() {
        messages.push(Messages::get0("validation.mgt.message_channel.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let target = query.get("target").cloned().unwrap_or_default();
    crate::otp::send_otp_via_redis(
        &state.pool,
        state.rabbitmq.as_ref(),
        &target,
        otp_type.as_deref().unwrap_or_default(),
        channel.unwrap_or(brainid_communal::enums::MessageNoticeChannel::Mail),
    )
    .await
    .map_err(ApiError)?;
    Ok(crate::services::wire::empty_ok_response())
}
pub fn router() -> Router<AppState> {
    Router::new()
        .route(&format!("{API_PREFIX}/user/list"), get(user_list))
        .route(&format!("{API_PREFIX}/user/create"), post(user_create))
        .route(&format!("{API_PREFIX}/user/merge"), post(user_merge))
        .route(
            &format!("{API_PREFIX}/user/reset_password"),
            put(user_reset_password),
        )
        .route(
            &format!("{API_PREFIX}/user/login_audit/list"),
            get(user_login_audit_list),
        )
        .route(
            &format!("{API_PREFIX}/user/idp_bind"),
            get(user_idp_bind_list),
        )
        .route(
            &format!("{API_PREFIX}/user/unbind_idp"),
            delete(user_unbind_idp),
        )
        .route(&format!("{API_PREFIX}/user/otp"), post(user_otp))
        .route(
            &format!("{API_PREFIX}/user/notin_group_list"),
            get(user_not_in_group_list),
        )
        .route(&format!("{API_PREFIX}/user/get/{{id}}"), get(user_get))
        .route(&format!("{API_PREFIX}/user/batch_get"), get(user_batch_get))
        .route(
            &format!("{API_PREFIX}/user/param_check"),
            get(user_param_check),
        )
        .route(
            &format!("{API_PREFIX}/user/enable/{{id}}"),
            put(user_enable),
        )
        .route(
            &format!("{API_PREFIX}/user/disable/{{id}}"),
            put(user_disable),
        )
        .route(
            &format!("{API_PREFIX}/user/unlock/{{id}}"),
            put(user_enable),
        )
        .route(&format!("{API_PREFIX}/user/update"), put(user_update))
        .route(
            &format!("{API_PREFIX}/user/delete/{{id}}"),
            delete(user_delete),
        )
        .route(
            &format!("{API_PREFIX}/user/batch_delete"),
            delete(user_batch_delete),
        )
        .route(&format!("{API_PREFIX}/user_group/list"), get(user_groups))
        .route(
            &format!("{API_PREFIX}/user_group/create"),
            post(user_group_create),
        )
        .route(
            &format!("{API_PREFIX}/user_group/update"),
            put(user_group_update),
        )
        .route(
            &format!("{API_PREFIX}/user_group/get/{{id}}"),
            get(user_group_get),
        )
        .route(
            &format!("{API_PREFIX}/user_group/delete/{{id}}"),
            delete(user_group_delete),
        )
        .route(
            &format!("{API_PREFIX}/user_group/{{id}}/member_list"),
            get(user_group_members),
        )
        .route(
            &format!("{API_PREFIX}/user_group/add_member/{{id}}"),
            post(user_group_add_members),
        )
        .route(
            &format!("{API_PREFIX}/user_group/remove_member/{{id}}"),
            delete(user_group_remove_members),
        )
        .route(
            &format!("{API_PREFIX}/user_group/update_rule"),
            put(user_group_update_rule),
        )
        .route(
            &format!("{API_PREFIX}/user_group/preview_rule"),
            post(user_group_preview_rule),
        )
        .route(
            &format!("{API_PREFIX}/user_group/refresh/{{id}}"),
            post(user_group_refresh),
        )
        .route(
            &format!("{API_PREFIX}/user_group/enable/{{id}}"),
            put(user_group_enable),
        )
        .route(
            &format!("{API_PREFIX}/user_group/disable/{{id}}"),
            put(user_group_disable),
        )
        .route(
            &format!("{API_PREFIX}/user_group/rule_history/{{id}}"),
            get(user_group_rule_history),
        )
        .route(
            &format!("{API_PREFIX}/user_group/exception_list/{{id}}"),
            get(user_group_exception_list),
        )
        .route(
            &format!("{API_PREFIX}/user_group/exception/add/{{id}}"),
            post(user_group_exception_add),
        )
        .route(
            &format!("{API_PREFIX}/user_group/exception/remove/{{id}}"),
            delete(user_group_exception_remove),
        )
}

#[cfg(test)]
mod tests {
    use base64::Engine as _;
    use sqlx::postgres::PgPoolOptions;

    use super::*;

    async fn test_pool() -> Option<PgPool> {
        let url = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())?;
        Some(
            PgPoolOptions::new()
                .max_connections(6)
                .connect(&url)
                .await
                .expect("connect to test postgres"),
        )
    }

    async fn test_app_state(pool: &PgPool) -> AppState {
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

    fn test_admin_identity() -> AdminIdentity {
        AdminIdentity {
            username: Some("mgt_account_test".to_string()),
            ..Default::default()
        }
    }

    fn check(condition: bool, message: impl Into<String>) -> Result<(), String> {
        if condition {
            Ok(())
        } else {
            Err(message.into())
        }
    }

    async fn insert_test_user<'e, E>(
        executor: E,
        id: &str,
        username: &str,
        password_hash: &str,
        user_type: &str,
    ) -> Result<(), sqlx::Error>
    where
        E: sqlx::Executor<'e, Database = Postgres>,
    {
        sqlx::query("INSERT INTO brainid_user (id_, username_, user_type, password_, data_origin, create_by, update_by, is_deleted) VALUES ($1, $2, $3, $4, 'input', 'test', 'test', FALSE)")
            .bind(id)
            .bind(username)
            .bind(user_type)
            .bind(password_hash)
            .execute(executor)
            .await?;
        Ok(())
    }

    async fn cleanup_users_by_name(pool: &PgPool, username: &str) {
        let subquery = "SELECT id_ FROM brainid_user WHERE username_ = $1";
        for sql in [
            format!("DELETE FROM brainid_user_idp_bind WHERE user_id IN ({subquery})"),
            format!("DELETE FROM brainid_user_history_password WHERE user_id IN ({subquery})"),
            format!("DELETE FROM brainid_user_detail WHERE user_id IN ({subquery})"),
            format!("DELETE FROM brainid_organization_member WHERE user_id IN ({subquery})"),
            format!("DELETE FROM brainid_user_group_member WHERE user_id IN ({subquery})"),
            format!("DELETE FROM brainid_user_group_exception WHERE user_id IN ({subquery})"),
            format!("DELETE FROM brainid_user_mfa_credentials WHERE user_id IN ({subquery})"),
        ] {
            sqlx::query(&sql)
                .bind(username)
                .execute(pool)
                .await
                .expect("cleanup user child rows");
        }
        sqlx::query("DELETE FROM brainid_user WHERE username_ = $1")
            .bind(username)
            .execute(pool)
            .await
            .expect("cleanup user row");
    }

    #[test]
    fn exception_type_accepts_only_include_and_exclude() {
        assert_eq!(validate_exception_type(Some("include")).unwrap(), "include");
        assert_eq!(
            validate_exception_type(Some(" exclude ")).unwrap(),
            "exclude"
        );
        for invalid in [None, Some(""), Some("other")] {
            let error = validate_exception_type(invalid).unwrap_err();
            assert_eq!(
                error.0.description(),
                Messages::get0("validation.mgt.user_group.exception_type.invalid")
            );
        }
    }

    #[test]
    fn exception_user_ids_are_trimmed_and_deduplicated() {
        let normalized = normalize_exception_user_ids(&[
            " u1 ".to_string(),
            "u1".to_string(),
            String::new(),
            "   ".to_string(),
            "u2".to_string(),
        ]);
        assert_eq!(normalized, vec!["u1".to_string(), "u2".to_string()]);
        assert!(normalize_exception_user_ids(&[String::new(), "   ".to_string()]).is_empty());
    }

    #[tokio::test]
    async fn hard_delete_user_rows_removes_idp_bindings_and_unblocks_rebind() {
        let Some(pool) = test_pool().await else {
            return;
        };
        let mut tx = pool.begin().await.unwrap();
        let u1 = format!("user_{}", uuid::Uuid::new_v4().simple());
        let u2 = format!("user_{}", uuid::Uuid::new_v4().simple());
        let u1_name = format!("mgt_t_{}", uuid::Uuid::new_v4().simple());
        let u2_name = format!("mgt_t_{}", uuid::Uuid::new_v4().simple());
        let tp1 = format!("tp_{}", uuid::Uuid::new_v4().simple());
        let tp2 = format!("tp_{}", uuid::Uuid::new_v4().simple());
        let tp_other = format!("tp_{}", uuid::Uuid::new_v4().simple());

        let result: Result<(), String> = async {
            insert_test_user(&mut *tx, &u1, &u1_name, "hash", "user")
                .await
                .map_err(|error| error.to_string())?;
            insert_test_user(&mut *tx, &u2, &u2_name, "hash", "user")
                .await
                .map_err(|error| error.to_string())?;
            for (tp_id, open_id) in [
                (&tp1, format!("open_{}", uuid::Uuid::new_v4().simple())),
                (&tp2, format!("open_{}", uuid::Uuid::new_v4().simple())),
                (&tp_other, format!("open_{}", uuid::Uuid::new_v4().simple())),
            ] {
                sqlx::query("INSERT INTO brainid_third_party_user (id_, open_id, idp_id, idp_type, create_by, update_by, is_deleted) VALUES ($1, $2, 'idp-test', 'DINGTALK', 'test', 'test', FALSE)")
                    .bind(tp_id)
                    .bind(open_id)
                    .execute(&mut *tx)
                    .await
                    .map_err(|error| error.to_string())?;
            }
            for (bind_id, user_id, tp_id, deleted) in [
                ("b1", u1.as_str(), tp1.as_str(), false),
                ("b2", u1.as_str(), tp2.as_str(), true),
                ("b3", u2.as_str(), tp_other.as_str(), false),
            ] {
                sqlx::query("INSERT INTO brainid_user_idp_bind (id_, user_id, third_party_user_id, bind_time, create_by, update_by, is_deleted) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, 'test', 'test', $4)")
                    .bind(format!("{bind_id}_{}", uuid::Uuid::new_v4().simple()))
                    .bind(user_id)
                    .bind(tp_id)
                    .bind(deleted)
                    .execute(&mut *tx)
                    .await
                    .map_err(|error| error.to_string())?;
            }

            delete_user_rows(&mut tx, std::slice::from_ref(&u1))
                .await
                .map_err(|error| format!("delete_user_rows failed: {error}"))?;

            let bind_rows_for_u1: i64 =
                sqlx::query_scalar("SELECT COUNT(*) FROM brainid_user_idp_bind WHERE user_id = $1")
                    .bind(&u1)
                    .fetch_one(&mut *tx)
                    .await
                    .map_err(|error| error.to_string())?;
            check(bind_rows_for_u1 == 0, "all binds for deleted user must be gone")?;

            for tp_id in [&tp1, &tp2] {
                let active_count: i64 = sqlx::query_scalar(
                    "SELECT COUNT(*) FROM brainid_user_idp_bind WHERE third_party_user_id = $1 AND COALESCE(is_deleted, false) = false",
                )
                .bind(tp_id)
                .fetch_one(&mut *tx)
                .await
                .map_err(|error| error.to_string())?;
                check(active_count == 0, "active bind count must be zero for rebind")?;

                let found_user: Option<String> = sqlx::query_scalar(
                    "SELECT user_id FROM brainid_user_idp_bind WHERE third_party_user_id = $1 AND COALESCE(is_deleted, false) = false LIMIT 1",
                )
                .bind(tp_id)
                .fetch_optional(&mut *tx)
                .await
                .map_err(|error| error.to_string())?;
                check(
                    found_user.is_none(),
                    "find_idp_bind lookup must not find bindings of hard-deleted user",
                )?;
            }

            for (tp_id, tag) in [(&tp1, "rebind1"), (&tp2, "rebind2")] {
                sqlx::query("INSERT INTO brainid_user_idp_bind (id_, user_id, third_party_user_id, bind_time, create_by, update_by, is_deleted) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, 'test', 'test', FALSE)")
                    .bind(format!("{tag}_{}", uuid::Uuid::new_v4().simple()))
                    .bind(&u2)
                    .bind(tp_id)
                    .execute(&mut *tx)
                    .await
                    .map_err(|error| format!("rebind insert failed: {error}"))?;
            }

            let tp1_owner: Option<String> = sqlx::query_scalar(
                "SELECT user_id FROM brainid_user_idp_bind WHERE third_party_user_id = $1 AND COALESCE(is_deleted, false) = false LIMIT 1",
            )
            .bind(&tp1)
            .fetch_optional(&mut *tx)
            .await
            .map_err(|error| error.to_string())?;
            check(tp1_owner.as_deref() == Some(u2.as_str()), "rebound tp1 must belong to new user")?;

            let untouched_other: i64 = sqlx::query_scalar(
                "SELECT COUNT(*) FROM brainid_user_idp_bind WHERE third_party_user_id = $1 AND COALESCE(is_deleted, false) = false",
            )
            .bind(&tp_other)
            .fetch_one(&mut *tx)
            .await
            .map_err(|error| error.to_string())?;
            check(untouched_other == 1, "other users' binds must remain untouched")?;

            Ok(())
        }
        .await;

        tx.rollback().await.unwrap();
        result.expect("hard delete idp binding regression assertions failed");
    }

    #[tokio::test]
    async fn merge_user_mfa_and_exceptions_prefers_target_and_leaves_no_source_rows() {
        let Some(pool) = test_pool().await else {
            return;
        };
        let mut tx = pool.begin().await.unwrap();
        let source_id = format!("user_{}", uuid::Uuid::new_v4().simple());
        let target_id = format!("user_{}", uuid::Uuid::new_v4().simple());
        let source_name = format!("mgt_t_{}", uuid::Uuid::new_v4().simple());
        let target_name = format!("mgt_t_{}", uuid::Uuid::new_v4().simple());
        let g_overlap = format!("grp_{}", uuid::Uuid::new_v4().simple());
        let g_tomb = format!("grp_{}", uuid::Uuid::new_v4().simple());
        let g_only = format!("grp_{}", uuid::Uuid::new_v4().simple());

        let result: Result<(), String> = async {
            insert_test_user(&mut *tx, &source_id, &source_name, "hash", "user")
                .await
                .map_err(|error| error.to_string())?;
            insert_test_user(&mut *tx, &target_id, &target_name, "hash", "user")
                .await
                .map_err(|error| error.to_string())?;

            let mfa_rows = [
                (&target_id, "OTP", "target-otp-secret", Some(100_i64), true, false),
                (&source_id, "OTP", "source-otp-secret", Some(999_i64), true, false),
                (&target_id, "EMAIL", "target-email-old-secret", None, false, true),
                (&source_id, "EMAIL", "source-email-secret", None, true, false),
                (&source_id, "SMS", "source-sms-secret", Some(777_i64), true, false),
            ];
            for (owner, method, secret, last_step, enabled, deleted) in mfa_rows {
                sqlx::query("INSERT INTO brainid_user_mfa_credentials (id_, user_id, method, secret_, last_used_step, is_enabled, create_by, update_by, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, 'test', 'test', $7)")
                    .bind(uuid::Uuid::new_v4().to_string())
                    .bind(owner)
                    .bind(method)
                    .bind(secret)
                    .bind(last_step)
                    .bind(enabled)
                    .bind(deleted)
                    .execute(&mut *tx)
                    .await
                    .map_err(|error| format!("insert mfa: {error}"))?;
            }

            let exception_rows = [
                (g_overlap.as_str(), target_id.as_str(), "include", false),
                (g_overlap.as_str(), source_id.as_str(), "exclude", false),
                (g_tomb.as_str(), target_id.as_str(), "include", true),
                (g_tomb.as_str(), source_id.as_str(), "exclude", false),
                (g_only.as_str(), source_id.as_str(), "exclude", false),
            ];
            for (group_id, user_id, exception_type, deleted) in exception_rows {
                sqlx::query("INSERT INTO brainid_user_group_exception (id_, group_id, user_id, exception_type, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, 'test', CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, $5)")
                    .bind(uuid::Uuid::new_v4().to_string())
                    .bind(group_id)
                    .bind(user_id)
                    .bind(exception_type)
                    .bind(deleted)
                    .execute(&mut *tx)
                    .await
                    .map_err(|error| format!("insert exception: {error}"))?;
            }

            merge_user_mfa_and_exceptions(&mut tx, &source_id, &target_id, "merge-actor")
                .await
                .map_err(|error| format!("merge helper failed: {error}"))?;
            sqlx::query("UPDATE brainid_user SET is_deleted = TRUE WHERE id_ = $1")
                .bind(&source_id)
                .execute(&mut *tx)
                .await
                .map_err(|error| error.to_string())?;

            let source_mfa_count: i64 = sqlx::query_scalar(
                "SELECT COUNT(*) FROM brainid_user_mfa_credentials WHERE user_id = $1",
            )
            .bind(&source_id)
            .fetch_one(&mut *tx)
            .await
            .map_err(|error| error.to_string())?;
            check(source_mfa_count == 0, "source must have zero MFA rows after merge")?;

            type MfaRow = (String, Option<String>, Option<i64>, bool, bool);
            let target_mfa: Vec<MfaRow> = sqlx::query_as(
                "SELECT method, secret_, last_used_step, is_enabled, is_deleted FROM brainid_user_mfa_credentials WHERE user_id = $1",
            )
            .bind(&target_id)
            .fetch_all(&mut *tx)
            .await
            .map_err(|error| error.to_string())?;
            check(target_mfa.len() == 3, format!("expected 3 target MFA rows, got {}", target_mfa.len()))?;
            let mfa_map: std::collections::HashMap<_, _> = target_mfa
                .into_iter()
                .map(|(method, secret, step, enabled, deleted)| {
                    (method, (secret, step, enabled, deleted))
                })
                .collect();
            check(
                mfa_map.get("OTP")
                    == Some(&(
                        Some("target-otp-secret".to_string()),
                        Some(100),
                        true,
                        false,
                    )),
                "target OTP must be preserved",
            )?;
            check(
                mfa_map.get("SMS")
                    == Some(&(
                        Some("source-sms-secret".to_string()),
                        Some(777),
                        true,
                        false,
                    )),
                "source-only SMS must move to target with last_used_step",
            )?;
            check(
                mfa_map.get("EMAIL")
                    == Some(&(
                        Some("target-email-old-secret".to_string()),
                        None,
                        false,
                        true,
                    )),
                "conflicting EMAIL method must not collide with target tombstone",
            )?;

            let sms_update_by: Option<String> = sqlx::query_scalar(
                "SELECT update_by FROM brainid_user_mfa_credentials WHERE user_id = $1 AND method = 'SMS'",
            )
            .bind(&target_id)
            .fetch_optional(&mut *tx)
            .await
            .map_err(|error| error.to_string())?;
            check(sms_update_by.as_deref() == Some("merge-actor"), "migrated MFA update_by must be actor")?;

            let source_exception_count: i64 = sqlx::query_scalar(
                "SELECT COUNT(*) FROM brainid_user_group_exception WHERE user_id = $1",
            )
            .bind(&source_id)
            .fetch_one(&mut *tx)
            .await
            .map_err(|error| error.to_string())?;
            check(source_exception_count == 0, "source must have zero group exceptions")?;

            let target_exceptions: Vec<(String, String, bool)> = sqlx::query_as(
                "SELECT group_id, exception_type, is_deleted FROM brainid_user_group_exception WHERE user_id = $1",
            )
            .bind(&target_id)
            .fetch_all(&mut *tx)
            .await
            .map_err(|error| error.to_string())?;
            let actual: std::collections::HashSet<(String, String, bool)> =
                target_exceptions.into_iter().collect();
            let expected: std::collections::HashSet<(String, String, bool)> = [
                (g_overlap.clone(), "include".to_string(), false),
                (g_tomb.clone(), "include".to_string(), true),
                (g_only.clone(), "exclude".to_string(), false),
            ]
            .into_iter()
            .collect();
            check(actual == expected, format!("unexpected target exceptions: {actual:?}"))?;

            Ok(())
        }
        .await;

        tx.rollback().await.unwrap();
        result.expect("merge MFA and group exceptions regression assertions failed");
    }

    async fn member_counts(
        pool: &PgPool,
        group_id: &str,
        user_id: &str,
    ) -> Result<(i64, i64), String> {
        let active: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM brainid_user_group_member WHERE group_id = $1 AND user_id = $2 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(group_id)
        .bind(user_id)
        .fetch_one(pool)
        .await
        .map_err(|error| error.to_string())?;
        let total: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM brainid_user_group_member WHERE group_id = $1 AND user_id = $2",
        )
        .bind(group_id)
        .bind(user_id)
        .fetch_one(pool)
        .await
        .map_err(|error| error.to_string())?;
        Ok((active, total))
    }

    #[tokio::test]
    async fn user_group_add_members_deduplicates_skips_active_and_validates_all_users() {
        let Some(pool) = test_pool().await else {
            return;
        };
        let state = test_app_state(&pool).await;
        let group_id = format!("grp_{}", uuid::Uuid::new_v4().simple());
        let group_code = format!("mgt_tg_{}", uuid::Uuid::new_v4().simple());
        let user_ids: Vec<String> = (0..3)
            .map(|_| format!("user_{}", uuid::Uuid::new_v4().simple()))
            .collect();
        let usernames: Vec<String> = (0..3)
            .map(|_| format!("mgt_t_{}", uuid::Uuid::new_v4().simple()))
            .collect();
        let missing_id = format!("user_{}", uuid::Uuid::new_v4().simple());

        let outcome: Result<(), String> = async {
            sqlx::query("INSERT INTO brainid_user_group (id_, name_, code_, create_by, update_by, is_deleted, group_type) VALUES ($1, $2, $3, 'test', 'test', FALSE, $4)")
                .bind(&group_id)
                .bind(&group_code)
                .bind(&group_code)
                .bind(GROUP_TYPE_STATIC)
                .execute(&pool)
                .await
                .map_err(|error| format!("insert group: {error}"))?;
            for index in 0..3 {
                insert_test_user(&pool, &user_ids[index], &usernames[index], "hash", "user")
                    .await
                    .map_err(|error| format!("insert user: {error}"))?;
            }

            user_group_add_members(
                State(state.clone()),
                Extension(test_admin_identity()),
                Path(group_id.clone()),
                RawQuery(Some(format!("userIds={},{}", user_ids[0], user_ids[0]))),
            )
            .await
            .map_err(|error| format!("duplicate ids request failed: {:?}", error.0))?;
            check(
                member_counts(&pool, &group_id, &user_ids[0]).await? == (1, 1),
                "duplicate userIds in one request must insert exactly one member row",
            )?;

            user_group_add_members(
                State(state.clone()),
                Extension(test_admin_identity()),
                Path(group_id.clone()),
                RawQuery(Some(format!("userIds={},{}", user_ids[0], user_ids[1]))),
            )
            .await
            .map_err(|error| format!("existing plus new request failed: {:?}", error.0))?;
            check(
                member_counts(&pool, &group_id, &user_ids[0]).await? == (1, 1),
                "already active user must be skipped without duplicate rows",
            )?;
            check(
                member_counts(&pool, &group_id, &user_ids[1]).await? == (1, 1),
                "new user in mixed batch must be added",
            )?;

            sqlx::query("UPDATE brainid_user_group_member SET is_deleted = TRUE WHERE group_id = $1 AND user_id = $2")
                .bind(&group_id)
                .bind(&user_ids[1])
                .execute(&pool)
                .await
                .map_err(|error| error.to_string())?;
            user_group_add_members(
                State(state.clone()),
                Extension(test_admin_identity()),
                Path(group_id.clone()),
                RawQuery(Some(format!("userIds={}", user_ids[1]))),
            )
            .await
            .map_err(|error| format!("re-add after tombstone failed: {:?}", error.0))?;
            check(
                member_counts(&pool, &group_id, &user_ids[1]).await?.0 == 1,
                "user with deleted tombstone must be re-added as active",
            )?;

            let missing_err = user_group_add_members(
                State(state.clone()),
                Extension(test_admin_identity()),
                Path(group_id.clone()),
                RawQuery(Some(format!(
                    "userIds={},{},{}",
                    user_ids[0], user_ids[2], missing_id
                ))),
            )
            .await
            .map(|_| ())
            .expect_err("batch containing nonexistent user must fail");
            check(
                missing_err.0.error_code()
                    == brainid_support::exception::CONSTRAINT_VIOLATION_EXCEPTION,
                format!("unexpected error code: {}", missing_err.0.error_code()),
            )?;
            check(
                missing_err.0.description() == Messages::get0("error.mgt.position.member_not_found"),
                format!("unexpected member_not_found message: {}", missing_err.0.description()),
            )?;
            check(
                member_counts(&pool, &group_id, &user_ids[2]).await? == (0, 0),
                "nonexistent user in batch must prevent inserting other new users",
            )?;

            user_group_add_members(
                State(state.clone()),
                Extension(test_admin_identity()),
                Path(group_id.clone()),
                RawQuery(Some("userIds=".to_string())),
            )
            .await
            .map_err(|error| format!("empty userIds failed: {:?}", error.0))?;
            Ok(())
        }
        .await;

        sqlx::query("DELETE FROM brainid_user_group_member WHERE group_id = $1")
            .bind(&group_id)
            .execute(&pool)
            .await
            .expect("cleanup group members");
        for username in &usernames {
            cleanup_users_by_name(&pool, username).await;
        }
        sqlx::query("DELETE FROM brainid_user_group WHERE id_ = $1")
            .bind(&group_id)
            .execute(&pool)
            .await
            .expect("cleanup user group");

        outcome.expect("user_group_add_members regression assertions failed");
    }

    #[test]
    fn login_audit_sorts_drive_event_time_direction() {
        use brainid_audit::document::AuditDocumentFields;
        use brainid_audit::search::{AuditQueryFactory, SortDirection};

        let ascending: HashMap<String, String> = HashMap::from([
            ("sorts.sorter".to_string(), "eventTime".to_string()),
            ("sorts.asc".to_string(), "true".to_string()),
        ]);
        let page = PageModel {
            sorts: parse_login_audit_sorts(&ascending),
            ..PageModel::default()
        };
        assert_eq!(
            page.sorts,
            vec![Sort {
                sorter: Some("eventTime".to_string()),
                asc: true,
            }]
        );
        let query = AuditQueryFactory::user_login_audit_query("user-1", &page).unwrap();
        let sort = query.sort.as_ref().unwrap();
        assert_eq!(sort.field, AuditDocumentFields::EVENT_TIME);
        assert_eq!(sort.direction, SortDirection::Asc);

        for raw in ["false", "0"] {
            let mut descending_map = ascending.clone();
            descending_map.insert("sorts.asc".to_string(), raw.to_string());
            let desc_page = PageModel {
                sorts: parse_login_audit_sorts(&descending_map),
                ..PageModel::default()
            };
            let desc_query =
                AuditQueryFactory::user_login_audit_query("user-1", &desc_page).unwrap();
            assert_eq!(
                desc_query.sort.as_ref().unwrap().direction,
                SortDirection::Desc
            );
        }

        let default_asc: HashMap<String, String> =
            HashMap::from([("sorts.sorter".to_string(), "eventTime".to_string())]);
        let default_page = PageModel {
            sorts: parse_login_audit_sorts(&default_asc),
            ..PageModel::default()
        };
        assert_eq!(
            AuditQueryFactory::user_login_audit_query("user-1", &default_page)
                .unwrap()
                .sort
                .unwrap()
                .direction,
            SortDirection::Asc
        );

        for empty_map in [
            HashMap::new(),
            HashMap::from([("sorts.sorter".to_string(), "   ".to_string())]),
        ] {
            let mut page = parse_page(&empty_map);
            page.sorts = parse_login_audit_sorts(&empty_map);
            assert!(page.sorts.is_empty());
            assert_eq!(
                AuditQueryFactory::user_login_audit_query("user-1", &page)
                    .unwrap()
                    .sort
                    .unwrap()
                    .direction,
                SortDirection::Desc
            );
        }
    }

    #[tokio::test]
    async fn user_reset_password_rejects_same_password_without_changing_stored_password() {
        use base64::engine::general_purpose::URL_SAFE_NO_PAD;

        let Some(pool) = test_pool().await else {
            return;
        };
        let state = test_app_state(&pool).await;
        let user_id = format!("user_{}", uuid::Uuid::new_v4().simple());
        let username = format!("mgt_t_{}", uuid::Uuid::new_v4().simple());
        let current_password = "CurrentPass#123";
        let original_hash = crate::password::Argon2PasswordEncoder
            .encode(current_password)
            .unwrap();

        let outcome: Result<(), String> = async {
            insert_test_user(&pool, &user_id, &username, &original_hash, "user")
                .await
                .map_err(|error| error.to_string())?;
            let mut seed_tx = pool.begin().await.map_err(|error| error.to_string())?;
            insert_user_history_password(&mut seed_tx, &user_id, &original_hash, "test")
                .await
                .map_err(|error| error.to_string())?;
            seed_tx.commit().await.map_err(|error| error.to_string())?;

            let same_err = user_reset_password(
                State(state.clone()),
                Extension(test_admin_identity()),
                Json(ResetPasswordParam {
                    id: Some(user_id.clone()),
                    password: Some(URL_SAFE_NO_PAD.encode(current_password)),
                    ..Default::default()
                }),
            )
            .await
            .map(|_| ())
            .expect_err("resetting to the current password must be rejected");
            check(
                same_err.0.error_code() == "password_invalid",
                format!("expected password_invalid, got {}", same_err.0.error_code()),
            )?;
            check(
                same_err.0.http_status() == 400,
                "same password must return HTTP 400",
            )?;
            check(
                same_err.0.description() == Messages::get0("error.uc.password.same_as_current"),
                format!("unexpected description: {}", same_err.0.description()),
            )?;

            let stored_after: String =
                sqlx::query_scalar("SELECT password_ FROM brainid_user WHERE id_ = $1")
                    .bind(&user_id)
                    .fetch_one(&pool)
                    .await
                    .map_err(|error| error.to_string())?;
            check(
                stored_after == original_hash,
                "rejected reset must not change password hash",
            )?;

            let history_after: i64 = sqlx::query_scalar(
                "SELECT COUNT(*) FROM brainid_user_history_password WHERE user_id = $1",
            )
            .bind(&user_id)
            .fetch_one(&pool)
            .await
            .map_err(|error| error.to_string())?;
            check(history_after == 1, "rejected reset must not append history")?;

            let new_password = "FreshPass#456";
            user_reset_password(
                State(state.clone()),
                Extension(test_admin_identity()),
                Json(ResetPasswordParam {
                    id: Some(user_id.clone()),
                    password: Some(URL_SAFE_NO_PAD.encode(new_password)),
                    ..Default::default()
                }),
            )
            .await
            .map_err(|error| format!("different password reset failed: {:?}", error.0))?;
            let rotated_hash: String =
                sqlx::query_scalar("SELECT password_ FROM brainid_user WHERE id_ = $1")
                    .bind(&user_id)
                    .fetch_one(&pool)
                    .await
                    .map_err(|error| error.to_string())?;
            check(
                crate::password::Argon2PasswordEncoder.matches(new_password, &rotated_hash),
                "different password reset must store new password",
            )?;
            Ok(())
        }
        .await;

        cleanup_users_by_name(&pool, &username).await;
        outcome.expect("user_reset_password same-password regression assertions failed");
    }

    #[tokio::test]
    async fn user_reset_password_rejects_administrator_accounts() {
        use base64::engine::general_purpose::URL_SAFE_NO_PAD;

        let Some(pool) = test_pool().await else {
            return;
        };
        let state = test_app_state(&pool).await;
        let user_id = format!("admin_{}", uuid::Uuid::new_v4().simple());
        let username = format!("mgt_ta_{}", uuid::Uuid::new_v4().simple());
        let original_hash = crate::password::Argon2PasswordEncoder
            .encode("AdminPass#123")
            .unwrap();
        let outcome: Result<(), String> = async {
            insert_test_user(&pool, &user_id, &username, &original_hash, "admin")
                .await
                .map_err(|error| error.to_string())?;
            let error = user_reset_password(
                State(state.clone()),
                Extension(test_admin_identity()),
                Json(ResetPasswordParam {
                    id: Some(user_id.clone()),
                    password: Some(URL_SAFE_NO_PAD.encode("AttackerPass#456")),
                    ..Default::default()
                }),
            )
            .await
            .map(|_| ())
            .expect_err("admin password reset must be rejected");
            check(
                error.0.description() == Messages::get0("error.mgt.common.operation_failed"),
                format!("unexpected description: {}", error.0.description()),
            )?;
            let stored_after: String =
                sqlx::query_scalar("SELECT password_ FROM brainid_user WHERE id_ = $1")
                    .bind(&user_id)
                    .fetch_one(&pool)
                    .await
                    .map_err(|error| error.to_string())?;
            check(
                stored_after == original_hash,
                "rejected admin reset must not change password hash",
            )?;
            Ok(())
        }
        .await;
        cleanup_users_by_name(&pool, &username).await;
        outcome.expect("user_reset_password admin guard assertions failed");
    }

    #[test]
    fn open_api_identities_cannot_include_administrators_in_user_lists() {
        let mut open_api = AdminIdentity {
            auth_type: Some("open_api".to_string()),
            ..Default::default()
        };
        open_api.open_api_scopes = vec!["directory:read".to_string()];
        assert!(!can_include_administrators(&open_api));
        let mut mgt = AdminIdentity {
            auth_type: Some("oidc".to_string()),
            permissions: vec!["account:user:view".to_string()],
            ..Default::default()
        };
        assert!(can_include_administrators(&mgt));
        mgt.permissions.push("account:user:manage".to_string());
        assert!(can_include_administrators(&mgt));
    }

    #[test]
    fn apply_user_filters_hides_administrators_unless_allowed() {
        let query = HashMap::from([("includeAdministrator".to_string(), "true".to_string())]);
        let mut hidden = QueryBuilder::<Postgres>::new("SELECT 1 FROM brainid_user u WHERE 1 = 1");
        apply_user_filters(&mut hidden, &query, false);
        assert!(hidden.sql().contains("u.user_type <> 'admin'"));
        let mut visible = QueryBuilder::<Postgres>::new("SELECT 1 FROM brainid_user u WHERE 1 = 1");
        apply_user_filters(&mut visible, &query, true);
        assert!(!visible.sql().contains("u.user_type <> 'admin'"));
        let mut default_hidden =
            QueryBuilder::<Postgres>::new("SELECT 1 FROM brainid_user u WHERE 1 = 1");
        apply_user_filters(&mut default_hidden, &HashMap::new(), true);
        assert!(default_hidden.sql().contains("u.user_type <> 'admin'"));
    }

    #[tokio::test]
    async fn user_create_records_initial_password_history_and_rejects_immediate_reuse() {
        let Some(pool) = test_pool().await else {
            return;
        };
        let state = test_app_state(&pool).await;
        let username = format!("mgt_cu_{}", uuid::Uuid::new_v4().simple());
        let organization_id = format!("org_{}", uuid::Uuid::new_v4().simple());
        let initial_password = "InitPass#7890";

        let outcome: Result<(), String> = async {
            user_create(
                State(state.clone()),
                Extension(test_admin_identity()),
                Json(UserCreateParam {
                    organization_id: Some(organization_id.clone()),
                    username: Some(username.clone()),
                    password: Some(initial_password.to_string()),
                    email: Some(format!("{username}@example.com")),
                    full_name: Some("History Creator".to_string()),
                    ..Default::default()
                }),
            )
            .await
            .map_err(|error| format!("user_create failed: {:?}", error.0))?;

            let created_id: String = sqlx::query_scalar(
                "SELECT id_ FROM brainid_user WHERE username_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
            )
            .bind(&username)
            .fetch_one(&pool)
            .await
            .map_err(|error| format!("load created user id: {error}"))?;
            let history_hashes: Vec<String> = sqlx::query_scalar(
                "SELECT password_ FROM brainid_user_history_password WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
            )
            .bind(&created_id)
            .fetch_all(&pool)
            .await
            .map_err(|error| error.to_string())?;
            check(
                history_hashes.len() == 1,
                format!("expected 1 initial history row, got {}", history_hashes.len()),
            )?;
            check(
                crate::password::Argon2PasswordEncoder.matches(initial_password, &history_hashes[0]),
                "initial history row must hash the initial password",
            )?;
            let stored_hash: String =
                sqlx::query_scalar("SELECT password_ FROM brainid_user WHERE id_ = $1")
                    .bind(&created_id)
                    .fetch_one(&pool)
                    .await
                    .map_err(|error| error.to_string())?;
            check(
                stored_hash == history_hashes[0],
                "initial history hash must match stored user password hash",
            )?;

            let loaded_user = load_user(&pool, &created_id)
                .await
                .map_err(|error| error.to_string())?
                .ok_or_else(|| "created user must load".to_string())?;
            let reuse_err = crate::password::validate_password_policy(
                &pool,
                &loaded_user,
                initial_password,
            )
            .await
            .expect_err("validate_password_policy must reject reusing initial password");
            check(
                reuse_err.error_code() == "password_invalid",
                format!("expected password_invalid, got {}", reuse_err.error_code()),
            )?;
            check(
                reuse_err.description() == Messages::get0("error.support.password.history_matched"),
                format!("expected history_matched message, got {}", reuse_err.description()),
            )?;
            Ok(())
        }
        .await;

        cleanup_users_by_name(&pool, &username).await;
        outcome.expect("user_create initial password history assertions failed");
    }
}
