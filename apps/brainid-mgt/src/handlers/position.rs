use std::collections::{HashMap, HashSet};

use axum::extract::{Extension, Path, Query, RawQuery, State};
use axum::response::Response;
use axum::routing::{delete, get, post, put};
use axum::{Json, Router};
use brainid_core::web::API_PREFIX;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel, Pagination};
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Postgres, QueryBuilder, Row};

use crate::admin_guard::AdminIdentity;
use crate::handlers::{ApiError, ApiResult};
use crate::models::position::{
    PositionCreateParam, PositionListResult, PositionMemberListResult, PositionResult,
    PositionUpdateParam,
};
use crate::services::wire::{ok_response, page_response};
use crate::state::AppState;

const DEFAULT_POSITION_SORT: i32 = 100;
const MAX_POSITION_SORT: i32 = 10_000;
const MAX_POSITION_NAME_CHARS: usize = 100;
const MAX_POSITION_CODE_CHARS: usize = 64;

const POSITION_LIST_COLUMNS: &str = "p.id_, p.name_, p.code_, p.sort_, p.is_enabled, p.remark_, (SELECT COUNT(*) FROM brainid_position_member pm WHERE pm.position_id = p.id_ AND (pm.is_deleted IS NULL OR pm.is_deleted = FALSE)) AS member_count, p.create_time, p.update_time";

#[derive(Debug, Clone, PartialEq, Eq)]
struct ValidatedPosition {
    name: String,
    code: String,
    sort: i32,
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

fn total_pages(total: i64, page_size: i32) -> i32 {
    if page_size <= 0 {
        0
    } else {
        i32::try_from((total + i64::from(page_size) - 1) / i64::from(page_size)).unwrap_or(i32::MAX)
    }
}

fn normalize_ids(ids: &[String]) -> Vec<String> {
    let mut normalized = Vec::new();
    let mut seen = HashSet::new();
    for value in ids {
        let value = value.trim();
        if !value.is_empty() && seen.insert(value.to_string()) {
            normalized.push(value.to_string());
        }
    }
    normalized
}

fn parse_ids(raw: Option<String>, key: &str) -> Vec<String> {
    let raw = raw.unwrap_or_default();
    let mut ids = Vec::new();
    for (name, value) in url::form_urlencoded::parse(raw.as_bytes()) {
        if name == key {
            for part in value.split(',') {
                ids.push(part.to_string());
            }
        }
    }
    normalize_ids(&ids)
}

fn validate_position_id(value: Option<&str>) -> Result<String, &'static str> {
    let Some(id) = value.map(str::trim).filter(|value| !value.is_empty()) else {
        return Err("validation.mgt.position_id.required");
    };
    Ok(id.to_string())
}

fn validate_position_name(value: Option<&str>) -> Result<String, &'static str> {
    let Some(name) = value.map(str::trim).filter(|value| !value.is_empty()) else {
        return Err("validation.mgt.position_name.required");
    };
    if name.chars().count() > MAX_POSITION_NAME_CHARS {
        return Err("validation.mgt.position_name.too_long");
    }
    Ok(name.to_string())
}

fn is_valid_position_code(code: &str) -> bool {
    let mut chars = code.chars();
    let Some(first) = chars.next() else {
        return false;
    };
    if !first.is_ascii_alphabetic() {
        return false;
    }
    code.chars().count() <= MAX_POSITION_CODE_CHARS
        && chars.all(|ch| ch.is_ascii_alphanumeric() || ch == '_' || ch == '-')
}

fn validate_position_code(value: Option<&str>) -> Result<String, &'static str> {
    let Some(code) = value.map(str::trim).filter(|value| !value.is_empty()) else {
        return Err("validation.mgt.position_code.required");
    };
    if !is_valid_position_code(code) {
        return Err("validation.mgt.position_code.invalid");
    }
    Ok(code.to_string())
}

fn validate_position_sort(value: Option<i32>) -> Result<i32, &'static str> {
    let sort = value.unwrap_or(DEFAULT_POSITION_SORT);
    if !(0..=MAX_POSITION_SORT).contains(&sort) {
        return Err("validation.mgt.position_sort.invalid");
    }
    Ok(sort)
}

fn validate_create_position(
    param: &PositionCreateParam,
) -> Result<ValidatedPosition, Vec<&'static str>> {
    let mut keys = Vec::new();
    let name = match validate_position_name(param.name.as_deref()) {
        Ok(value) => Some(value),
        Err(key) => {
            keys.push(key);
            None
        }
    };
    let code = match validate_position_code(param.code.as_deref()) {
        Ok(value) => Some(value),
        Err(key) => {
            keys.push(key);
            None
        }
    };
    let sort = match validate_position_sort(param.sort) {
        Ok(value) => Some(value),
        Err(key) => {
            keys.push(key);
            None
        }
    };
    match (name, code, sort) {
        (Some(name), Some(code), Some(sort)) if keys.is_empty() => {
            Ok(ValidatedPosition { name, code, sort })
        }
        _ => Err(keys),
    }
}

fn normalize_remark(value: Option<&str>) -> Option<String> {
    value
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
}

fn parse_enabled_filter(value: Option<&str>) -> Option<bool> {
    match value.map(str::trim).map(str::to_ascii_lowercase).as_deref() {
        Some("true") => Some(true),
        Some("false") => Some(false),
        _ => None,
    }
}

fn position_not_found() -> BrainIdException {
    BrainIdException::with_status(Messages::get0("error.mgt.position.not_found"), 404)
}

fn position_code_exists() -> BrainIdException {
    BrainIdException::with_status(Messages::get0("error.mgt.position.code_exists"), 409)
}

fn constraint_violation(key: &str) -> ApiError {
    ApiError(crate::services::setting::constraint_violation(&[
        Messages::get0(key),
    ]))
}

fn position_result_from_row(row: &PgRow) -> Result<PositionListResult, sqlx::Error> {
    Ok(PositionListResult {
        id: row.try_get("id_")?,
        name: row.try_get("name_")?,
        code: row.try_get("code_")?,
        sort: row.try_get("sort_")?,
        enabled: row.try_get("is_enabled")?,
        remark: row.try_get("remark_")?,
        member_count: row.try_get("member_count")?,
        create_time: row.try_get("create_time")?,
        update_time: row.try_get("update_time")?,
    })
}

fn push_position_filters(
    builder: &mut QueryBuilder<'_, Postgres>,
    query: &HashMap<String, String>,
) {
    if let Some(name) = query
        .get("name")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
    {
        builder
            .push(" AND p.name_ LIKE ")
            .push_bind(format!("%{name}%"));
    }
    if let Some(code) = query
        .get("code")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
    {
        builder
            .push(" AND p.code_ LIKE ")
            .push_bind(format!("%{code}%"));
    }
    if let Some(enabled) = parse_enabled_filter(query.get("enabled").map(String::as_str)) {
        builder.push(" AND p.is_enabled = ").push_bind(enabled);
    }
}

fn push_member_filters(
    builder: &mut QueryBuilder<'_, Postgres>,
    full_name: &Option<String>,
    keyword: &Option<String>,
) {
    if let Some(pattern) = full_name {
        builder
            .push(" AND u.full_name LIKE ")
            .push_bind(pattern.clone());
    }
    if let Some(pattern) = keyword {
        builder
            .push(" AND (u.username_ LIKE ")
            .push_bind(pattern.clone());
        builder
            .push(" OR u.full_name LIKE ")
            .push_bind(pattern.clone());
        builder
            .push(" OR u.email_ LIKE ")
            .push_bind(pattern.clone());
        builder
            .push(" OR u.phone_ LIKE ")
            .push_bind(pattern.clone())
            .push(")");
    }
}

async fn position_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {POSITION_LIST_COLUMNS} FROM brainid_position p WHERE (p.is_deleted IS NULL OR p.is_deleted = FALSE)"
    ));
    push_position_filters(&mut list_builder, &query);
    list_builder.push(" ORDER BY p.sort_ ASC, p.create_time ASC LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::with_capacity(rows.len());
    for row in &rows {
        items.push(position_result_from_row(row)?);
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_position p WHERE (p.is_deleted IS NULL OR p.is_deleted = FALSE)",
    );
    push_position_filters(&mut count_builder, &query);
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(page_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn position_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<PositionCreateParam>,
) -> ApiResult<Response> {
    let validated = match validate_create_position(&param) {
        Ok(validated) => validated,
        Err(keys) => {
            let messages: Vec<String> = keys.into_iter().map(Messages::get0).collect();
            return Err(ApiError(crate::services::setting::constraint_violation(
                &messages,
            )));
        }
    };
    let exists: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM brainid_position WHERE code_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE))",
    )
    .bind(&validated.code)
    .fetch_one(&state.pool)
    .await?;
    if exists {
        return Err(ApiError(position_code_exists()));
    }
    let id = uuid::Uuid::new_v4().to_string();
    let actor = actor(&identity);
    let remark = normalize_remark(param.remark.as_deref());
    let enabled = param.enabled.unwrap_or(true);
    let result = sqlx::query(
        "INSERT INTO brainid_position (id_, name_, code_, sort_, is_enabled, remark_, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, $7, $7, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
    )
    .bind(&id)
    .bind(&validated.name)
    .bind(&validated.code)
    .bind(validated.sort)
    .bind(enabled)
    .bind(remark.as_deref())
    .bind(&actor)
    .execute(&state.pool)
    .await;
    match result {
        Ok(_) => Ok(ok_response(true)),
        Err(error)
            if error
                .as_database_error()
                .is_some_and(|database_error| database_error.is_unique_violation()) =>
        {
            Err(ApiError(position_code_exists()))
        }
        Err(error) => Err(ApiError::from(error)),
    }
}

async fn position_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<PositionUpdateParam>,
) -> ApiResult<Response> {
    let id = match validate_position_id(param.id.as_deref()) {
        Ok(id) => id,
        Err(key) => return Err(constraint_violation(key)),
    };
    let existing_code: Option<String> = sqlx::query_scalar(
        "SELECT code_ FROM brainid_position WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    let Some(existing_code) = existing_code else {
        return Err(ApiError(position_not_found()));
    };
    let mut messages = Vec::new();
    let mut name = None;
    if let Some(value) = param.name.as_deref() {
        match validate_position_name(Some(value)) {
            Ok(validated) => name = Some(validated),
            Err(key) => messages.push(Messages::get0(key)),
        }
    }
    let mut code = None;
    if let Some(value) = param.code.as_deref() {
        match validate_position_code(Some(value)) {
            Ok(validated) => code = Some(validated),
            Err(key) => messages.push(Messages::get0(key)),
        }
    }
    let mut sort = None;
    if let Some(value) = param.sort {
        match validate_position_sort(Some(value)) {
            Ok(validated) => sort = Some(validated),
            Err(key) => messages.push(Messages::get0(key)),
        }
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    if let Some(code) = code.as_deref()
        && code != existing_code.as_str()
    {
        let code_taken: bool = sqlx::query_scalar(
            "SELECT EXISTS (SELECT 1 FROM brainid_position WHERE code_ = $1 AND id_ <> $2 AND (is_deleted IS NULL OR is_deleted = FALSE))",
        )
        .bind(code)
        .bind(&id)
        .fetch_one(&state.pool)
        .await?;
        if code_taken {
            return Err(ApiError(position_code_exists()));
        }
    }
    let actor = actor(&identity);
    let (remark_provided, remark) = match param.remark.as_deref() {
        Some(value) => (true, normalize_remark(Some(value))),
        None => (false, None),
    };
    let result = sqlx::query(
        "UPDATE brainid_position SET name_ = COALESCE($1, name_), code_ = COALESCE($2, code_), sort_ = COALESCE($3, sort_), is_enabled = COALESCE($4, is_enabled), remark_ = CASE WHEN $5 THEN $6 ELSE remark_ END, update_by = $7, update_time = CURRENT_TIMESTAMP WHERE id_ = $8 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(name)
    .bind(code)
    .bind(sort)
    .bind(param.enabled)
    .bind(remark_provided)
    .bind(remark)
    .bind(&actor)
    .bind(&id)
    .execute(&state.pool)
    .await;
    match result {
        Ok(_) => Ok(ok_response(true)),
        Err(error)
            if error
                .as_database_error()
                .is_some_and(|database_error| database_error.is_unique_violation()) =>
        {
            Err(ApiError(position_code_exists()))
        }
        Err(error) => Err(ApiError::from(error)),
    }
}

async fn position_get(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let row = sqlx::query(&format!(
        "SELECT {POSITION_LIST_COLUMNS} FROM brainid_position p WHERE p.id_ = $1 AND (p.is_deleted IS NULL OR p.is_deleted = FALSE)"
    ))
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    let result = match row.as_ref() {
        Some(row) => Some(position_result_from_row(row)?),
        None => None,
    };
    Ok(ok_response(result))
}

async fn position_delete(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let mut tx = state.pool.begin().await?;
    let existing: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_position WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) FOR UPDATE",
    )
    .bind(&id)
    .fetch_optional(&mut *tx)
    .await?;
    if existing.is_none() {
        return Err(ApiError(position_not_found()));
    }
    let members: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_position_member WHERE position_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_one(&mut *tx)
    .await?;
    if members > 0 {
        return Err(constraint_violation(
            "error.mgt.position.delete_contains_users",
        ));
    }
    sqlx::query(
        "UPDATE brainid_app_access_policy SET is_deleted = TRUE WHERE subject_type = 'POSITION' AND subject_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .execute(&mut *tx)
    .await?;
    sqlx::query("DELETE FROM brainid_position WHERE id_ = $1")
        .bind(&id)
        .execute(&mut *tx)
        .await?;
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn position_set_enabled(state: &AppState, id: &str, enabled: bool) -> ApiResult<Response> {
    let updated = sqlx::query(
        "UPDATE brainid_position SET is_enabled = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(id)
    .bind(enabled)
    .execute(&state.pool)
    .await?
    .rows_affected();
    if updated == 0 {
        return Err(ApiError(position_not_found()));
    }
    Ok(ok_response(true))
}

async fn position_enable(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    position_set_enabled(&state, &id, true).await
}

async fn position_disable(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    position_set_enabled(&state, &id, false).await
}

async fn position_members(
    State(state): State<AppState>,
    Path(id): Path<String>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let full_name = query
        .get("fullName")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .map(|value| format!("%{value}%"));
    let keyword = query
        .get("keyword")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .map(|value| format!("%{value}%"));
    let mut list_builder = QueryBuilder::<Postgres>::new(
        "SELECT u.id_, u.username_, u.full_name, u.email_, u.phone_, u.avatar_, STRING_AGG(o.display_path, ',') AS org_display_path FROM brainid_user u JOIN brainid_position_member pm ON pm.user_id = u.id_ AND (pm.is_deleted IS NULL OR pm.is_deleted = FALSE) LEFT JOIN brainid_organization_member om ON om.user_id = u.id_ AND (om.is_deleted IS NULL OR om.is_deleted = FALSE) LEFT JOIN brainid_organization o ON o.id_ = om.org_id AND (o.is_deleted IS NULL OR o.is_deleted = FALSE) WHERE (u.is_deleted IS NULL OR u.is_deleted = FALSE) AND pm.position_id = ",
    );
    list_builder.push_bind(id.clone());
    push_member_filters(&mut list_builder, &full_name, &keyword);
    list_builder.push(" GROUP BY u.id_ ORDER BY u.create_time DESC NULLS LAST LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::with_capacity(rows.len());
    for row in &rows {
        items.push(PositionMemberListResult {
            id: row.try_get("id_")?,
            username: row.try_get("username_")?,
            full_name: row.try_get("full_name")?,
            email: row.try_get("email_")?,
            phone: row.try_get("phone_")?,
            avatar: row.try_get("avatar_")?,
            org_display_path: row.try_get("org_display_path")?,
        });
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(DISTINCT u.id_) FROM brainid_user u JOIN brainid_position_member pm ON pm.user_id = u.id_ AND (pm.is_deleted IS NULL OR pm.is_deleted = FALSE) WHERE (u.is_deleted IS NULL OR u.is_deleted = FALSE) AND pm.position_id = ",
    );
    count_builder.push_bind(id.clone());
    push_member_filters(&mut count_builder, &full_name, &keyword);
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(page_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn position_add_member(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
    RawQuery(raw): RawQuery,
) -> ApiResult<Response> {
    let user_ids = parse_ids(raw, "userIds");
    let mut tx = state.pool.begin().await?;
    let locked: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_position WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) FOR UPDATE",
    )
    .bind(&id)
    .fetch_optional(&mut *tx)
    .await?;
    if locked.is_none() {
        return Err(ApiError(position_not_found()));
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
        return Err(constraint_violation("error.mgt.position.member_not_found"));
    }
    let actor = actor(&identity);
    for user_id in &user_ids {
        let existing: Option<String> = sqlx::query_scalar(
            "SELECT id_ FROM brainid_position_member WHERE position_id = $1 AND user_id = $2 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .bind(&id)
        .bind(user_id)
        .fetch_optional(&mut *tx)
        .await?;
        if existing.is_some() {
            continue;
        }
        sqlx::query(
            "INSERT INTO brainid_position_member (id_, position_id, user_id, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $4, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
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

async fn position_remove_member(
    State(state): State<AppState>,
    Path(id): Path<String>,
    RawQuery(raw): RawQuery,
) -> ApiResult<Response> {
    let user_ids = parse_ids(raw, "userIds");
    let existing: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_position WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    if existing.is_none() {
        return Err(ApiError(position_not_found()));
    }
    if !user_ids.is_empty() {
        sqlx::query(
            "DELETE FROM brainid_position_member WHERE position_id = $1 AND user_id = ANY($2)",
        )
        .bind(&id)
        .bind(&user_ids)
        .execute(&state.pool)
        .await?;
    }
    Ok(ok_response(true))
}

pub(crate) async fn position_list_for_user(
    pool: &PgPool,
    user_id: &str,
) -> Result<Vec<PositionListResult>, sqlx::Error> {
    let rows = sqlx::query(&format!(
        "SELECT {POSITION_LIST_COLUMNS} FROM brainid_position p WHERE (p.is_deleted IS NULL OR p.is_deleted = FALSE) AND EXISTS (SELECT 1 FROM brainid_position_member pm WHERE pm.position_id = p.id_ AND pm.user_id = $1 AND (pm.is_deleted IS NULL OR pm.is_deleted = FALSE)) ORDER BY p.sort_ ASC, p.create_time ASC"
    ))
    .bind(user_id)
    .fetch_all(pool)
    .await?;
    let mut results = Vec::with_capacity(rows.len());
    for row in &rows {
        results.push(position_result_from_row(row)?);
    }
    Ok(results)
}

async fn position_user_list(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let positions: Vec<PositionResult> = position_list_for_user(&state.pool, &id).await?;
    Ok(ok_response(positions))
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(&format!("{API_PREFIX}/position/list"), get(position_list))
        .route(
            &format!("{API_PREFIX}/position/create"),
            post(position_create),
        )
        .route(
            &format!("{API_PREFIX}/position/update"),
            put(position_update),
        )
        .route(
            &format!("{API_PREFIX}/position/get/{{id}}"),
            get(position_get),
        )
        .route(
            &format!("{API_PREFIX}/position/delete/{{id}}"),
            delete(position_delete),
        )
        .route(
            &format!("{API_PREFIX}/position/enable/{{id}}"),
            put(position_enable),
        )
        .route(
            &format!("{API_PREFIX}/position/disable/{{id}}"),
            put(position_disable),
        )
        .route(
            &format!("{API_PREFIX}/position/{{id}}/member_list"),
            get(position_members),
        )
        .route(
            &format!("{API_PREFIX}/position/add_member/{{id}}"),
            post(position_add_member),
        )
        .route(
            &format!("{API_PREFIX}/position/remove_member/{{id}}"),
            delete(position_remove_member),
        )
        .route(
            &format!("{API_PREFIX}/position/user/{{id}}"),
            get(position_user_list),
        )
}

#[cfg(test)]
mod tests {
    use super::{
        PositionCreateParam, PositionUpdateParam, normalize_ids, normalize_remark,
        parse_enabled_filter, parse_ids, validate_create_position, validate_position_code,
        validate_position_id, validate_position_name, validate_position_sort,
    };

    #[test]
    fn position_id_requires_non_blank_text_and_trims() {
        assert_eq!(
            validate_position_id(None),
            Err("validation.mgt.position_id.required")
        );
        assert_eq!(
            validate_position_id(Some("   ")),
            Err("validation.mgt.position_id.required")
        );
        assert_eq!(validate_position_id(Some(" p1 ")), Ok("p1".to_string()));
    }

    #[test]
    fn position_name_requires_non_blank_text_and_limits_length() {
        assert_eq!(
            validate_position_name(None),
            Err("validation.mgt.position_name.required")
        );
        assert_eq!(
            validate_position_name(Some("   ")),
            Err("validation.mgt.position_name.required")
        );
        let too_long = "名".repeat(101);
        assert_eq!(
            validate_position_name(Some(&too_long)),
            Err("validation.mgt.position_name.too_long")
        );
        assert_eq!(
            validate_position_name(Some(" 研发 ")),
            Ok("研发".to_string())
        );
        let max = "名".repeat(100);
        assert_eq!(validate_position_name(Some(&max)), Ok(max));
    }

    #[test]
    fn position_code_requires_letter_start_and_ascii_identifier() {
        for value in [None, Some(""), Some("   ")] {
            assert_eq!(
                validate_position_code(value),
                Err("validation.mgt.position_code.required")
            );
        }
        for value in ["1abc", "_abc", "abc def", "ab@c", "中文"] {
            assert_eq!(
                validate_position_code(Some(value)),
                Err("validation.mgt.position_code.invalid")
            );
        }
        let too_long = format!("A{}", "a".repeat(64));
        assert_eq!(
            validate_position_code(Some(&too_long)),
            Err("validation.mgt.position_code.invalid")
        );
        assert_eq!(
            validate_position_code(Some(" A1_b-2 ")),
            Ok("A1_b-2".to_string())
        );
        let max = format!("A{}", "a".repeat(63));
        assert_eq!(validate_position_code(Some(&max)), Ok(max));
    }

    #[test]
    fn position_sort_defaults_to_hundred_and_enforces_range() {
        assert_eq!(validate_position_sort(None), Ok(100));
        assert_eq!(validate_position_sort(Some(0)), Ok(0));
        assert_eq!(validate_position_sort(Some(10_000)), Ok(10_000));
        for invalid in [-1, 10_001] {
            assert_eq!(
                validate_position_sort(Some(invalid)),
                Err("validation.mgt.position_sort.invalid")
            );
        }
    }

    #[test]
    fn create_validation_collects_all_field_errors() {
        let param = PositionCreateParam {
            name: None,
            code: Some("1bad".to_string()),
            sort: Some(-1),
            ..Default::default()
        };
        assert_eq!(
            validate_create_position(&param),
            Err(vec![
                "validation.mgt.position_name.required",
                "validation.mgt.position_code.invalid",
                "validation.mgt.position_sort.invalid",
            ])
        );
    }

    #[test]
    fn member_ids_are_trimmed_deduplicated_and_ignore_blanks() {
        let normalized = normalize_ids(&[
            " u1 ".to_string(),
            "u1".to_string(),
            String::new(),
            "   ".to_string(),
            "u2".to_string(),
        ]);
        assert_eq!(normalized, vec!["u1".to_string(), "u2".to_string()]);
        assert_eq!(
            parse_ids(
                Some("userIds=u1,u2&userIds=%20u2%20,,&other=u3".to_string()),
                "userIds"
            ),
            vec!["u1".to_string(), "u2".to_string()]
        );
        assert!(parse_ids(Some("other=u1".to_string()), "userIds").is_empty());
    }

    #[test]
    fn position_remark_normalization_clears_blank_text() {
        assert_eq!(normalize_remark(Some(" note ")), Some("note".to_string()));
        assert_eq!(normalize_remark(Some("   ")), None);
        assert_eq!(normalize_remark(None), None);
    }

    #[test]
    fn update_remark_distinguishes_omitted_from_cleared() {
        let omitted: PositionUpdateParam =
            serde_json::from_value(serde_json::json!({"id": "p1"})).unwrap();
        assert_eq!(omitted.remark, None);
        let cleared: PositionUpdateParam =
            serde_json::from_value(serde_json::json!({"id": "p1", "remark": null})).unwrap();
        assert_eq!(cleared.remark.as_deref(), Some(""));
        assert_eq!(normalize_remark(cleared.remark.as_deref()), None);
        let blank: PositionUpdateParam =
            serde_json::from_value(serde_json::json!({"id": "p1", "remark": " "})).unwrap();
        assert_eq!(normalize_remark(blank.remark.as_deref()), None);
    }

    #[test]
    fn enabled_filter_parses_true_and_false_only() {
        assert_eq!(parse_enabled_filter(Some("true")), Some(true));
        assert_eq!(parse_enabled_filter(Some(" FALSE ")), Some(false));
        assert_eq!(parse_enabled_filter(Some("yes")), None);
        assert_eq!(parse_enabled_filter(None), None);
    }
}
