use std::collections::HashMap;

use axum::extract::{Extension, Path, Query, State};
use axum::response::Response;
use axum::routing::{delete, get, post};
use axum::{Json, Router};
use brainid_communal::entity::password_policy::{
    PasswordPolicyEntity, PasswordPolicySubjectEntity,
};
use brainid_communal::enums::authn::{
    AuthenticationPolicySubjectType, AuthenticationPolicyUserScope,
};
use brainid_core::web::API_PREFIX;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use brainid_support::repository::page::{Page, PageModel, Pagination};
use sqlx::postgres::PgRow;
use sqlx::{Postgres, QueryBuilder, Row};

use crate::admin_guard::AdminIdentity;
use crate::handlers::{ApiError, ApiResult};
use crate::models::password_policy::{PasswordPolicySaveParam, PasswordPolicySortParam};
use crate::services::password_policy as svc;
use crate::services::wire::ok_response;
use crate::state::AppState;

const POLICY_COLUMNS: &str = "id_, name_, priority_, user_scope, password_biggest_length, password_least_length, password_complexity, custom_weak_password, weak_password_check, include_account_check, not_same_chars, history_password_check, history_password_check_count, illegal_sequence_check, password_valid_days, password_valid_warn_before_days, is_enabled, create_by, update_by, remark_, create_time, update_time";
const SUBJECT_COLUMNS: &str = "id_, policy_id, subject_type, subject_id, excluded, create_by, update_by, remark_, create_time, update_time";

fn actor(identity: &AdminIdentity) -> String {
    identity
        .username
        .clone()
        .or_else(|| identity.user_id.clone())
        .unwrap_or_else(|| "SYSTEM".to_string())
}

fn not_found() -> ApiError {
    ApiError(BrainIdException::with_status(
        Messages::get0("error.mgt.password_policy.not_found"),
        404,
    ))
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

fn policy_from_row(row: &PgRow) -> Result<PasswordPolicyEntity, sqlx::Error> {
    let user_scope: Option<String> = row.try_get("user_scope")?;
    Ok(PasswordPolicyEntity {
        base: BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        name: row.try_get("name_")?,
        priority: row.try_get("priority_")?,
        user_scope: user_scope
            .as_deref()
            .and_then(AuthenticationPolicyUserScope::from_code),
        password_biggest_length: row.try_get("password_biggest_length")?,
        password_least_length: row.try_get("password_least_length")?,
        password_complexity: row.try_get("password_complexity")?,
        custom_weak_password: row.try_get("custom_weak_password")?,
        weak_password_check: row.try_get("weak_password_check")?,
        include_account_check: row.try_get("include_account_check")?,
        not_same_chars: row.try_get("not_same_chars")?,
        history_password_check: row.try_get("history_password_check")?,
        history_password_check_count: row.try_get("history_password_check_count")?,
        illegal_sequence_check: row.try_get("illegal_sequence_check")?,
        password_valid_days: row.try_get("password_valid_days")?,
        password_valid_warn_before_days: row.try_get("password_valid_warn_before_days")?,
        enabled: row.try_get("is_enabled")?,
    })
}

fn subject_from_row(row: &PgRow) -> Result<PasswordPolicySubjectEntity, sqlx::Error> {
    let subject_type: Option<String> = row.try_get("subject_type")?;
    Ok(PasswordPolicySubjectEntity {
        base: BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        policy_id: row.try_get("policy_id")?,
        subject_type: subject_type
            .as_deref()
            .and_then(AuthenticationPolicySubjectType::from_code),
        subject_id: row.try_get("subject_id")?,
        excluded: row.try_get("excluded")?,
    })
}

async fn load_policy(
    state: &AppState,
    id: &str,
) -> ApiResult<(PasswordPolicyEntity, Vec<PasswordPolicySubjectEntity>)> {
    let row = sqlx::query(&format!(
        "SELECT {POLICY_COLUMNS} FROM brainid_password_policies WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)"
    ))
    .bind(id)
    .fetch_optional(&state.pool)
    .await?
    .ok_or_else(not_found)?;
    let entity = policy_from_row(&row)?;
    let subject_rows = sqlx::query(&format!(
        "SELECT {SUBJECT_COLUMNS} FROM brainid_password_policy_subjects WHERE policy_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY create_time ASC, id_ ASC"
    ))
    .bind(id)
    .fetch_all(&state.pool)
    .await?;
    let mut subjects = Vec::new();
    for row in &subject_rows {
        subjects.push(subject_from_row(row)?);
    }
    Ok((entity, subjects))
}

async fn policy_get(State(state): State<AppState>, Path(id): Path<String>) -> ApiResult<Response> {
    let (entity, subjects) = load_policy(&state, &id).await?;
    Ok(ok_response(svc::password_policy_result(&entity, &subjects)))
}

async fn policy_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let apply_filters = |builder: &mut QueryBuilder<'_, Postgres>| {
        builder.push(" AND (is_deleted IS NULL OR is_deleted = FALSE)");
        if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
            builder
                .push(" AND LOWER(name_) LIKE ")
                .push_bind(format!("%{}%", name.trim().to_lowercase()));
        }
        if let Some(enabled) = query
            .get("enabled")
            .filter(|value| !value.trim().is_empty())
        {
            builder
                .push(" AND is_enabled = ")
                .push_bind(enabled == "true");
        }
    };
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {POLICY_COLUMNS} FROM brainid_password_policies WHERE 1 = 1"
    ));
    apply_filters(&mut list_builder);
    list_builder.push(" ORDER BY priority_ ASC, create_time ASC LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut entities = Vec::new();
    let mut ids = Vec::new();
    for row in &rows {
        let entity = policy_from_row(row)?;
        if let Some(id) = entity.base.id.clone() {
            ids.push(id);
        }
        entities.push(entity);
    }
    let mut subjects: Vec<PasswordPolicySubjectEntity> = Vec::new();
    if !ids.is_empty() {
        let subject_rows = sqlx::query(&format!(
            "SELECT {SUBJECT_COLUMNS} FROM brainid_password_policy_subjects WHERE policy_id = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY create_time ASC, id_ ASC"
        ))
        .bind(ids)
        .fetch_all(&state.pool)
        .await?;
        for row in &subject_rows {
            subjects.push(subject_from_row(row)?);
        }
    }
    let mut items = Vec::new();
    for entity in &entities {
        let id = entity.base.id.as_deref().unwrap_or_default();
        let entity_subjects: Vec<_> = subjects
            .iter()
            .filter(|subject| subject.policy_id.as_deref() == Some(id))
            .cloned()
            .collect();
        items.push(svc::password_policy_result(entity, &entity_subjects));
    }
    let mut count_builder =
        QueryBuilder::<Postgres>::new("SELECT COUNT(*) FROM brainid_password_policies WHERE 1 = 1");
    apply_filters(&mut count_builder);
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(ok_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn write_policy_subjects(
    tx: &mut sqlx::Transaction<'_, Postgres>,
    policy_id: &str,
    param: &PasswordPolicySaveParam,
    actor: &str,
) -> Result<(), sqlx::Error> {
    sqlx::query("DELETE FROM brainid_password_policy_subjects WHERE policy_id = $1")
        .bind(policy_id)
        .execute(&mut **tx)
        .await?;
    let subjects = svc::password_policy_condition_entities(policy_id, param);
    for subject in &subjects {
        sqlx::query(
            "INSERT INTO brainid_password_policy_subjects (id_, policy_id, subject_type, subject_id, excluded, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, $6, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(subject.policy_id.clone())
        .bind(subject.subject_type.map(|kind| kind.code_str()))
        .bind(subject.subject_id.clone())
        .bind(subject.excluded)
        .bind(actor)
        .execute(&mut **tx)
        .await?;
    }
    Ok(())
}

async fn policy_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<PasswordPolicySaveParam>,
) -> ApiResult<Response> {
    svc::validate_password_policy(&param)?;
    let entity = svc::build_password_policy(&param, None);
    let id = uuid::Uuid::new_v4().to_string();
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    sqlx::query(
        "INSERT INTO brainid_password_policies (id_, name_, priority_, user_scope, password_biggest_length, password_least_length, password_complexity, custom_weak_password, weak_password_check, include_account_check, not_same_chars, history_password_check, history_password_check_count, illegal_sequence_check, password_valid_days, password_valid_warn_before_days, is_enabled, create_by, update_by, remark_, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, TRUE, $17, $17, $18, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
    )
    .bind(&id)
    .bind(entity.name.clone())
    .bind(entity.priority)
    .bind(entity.user_scope.map(|value| value.code_str()))
    .bind(entity.password_biggest_length)
    .bind(entity.password_least_length)
    .bind(entity.password_complexity.clone())
    .bind(entity.custom_weak_password.clone())
    .bind(entity.weak_password_check)
    .bind(entity.include_account_check)
    .bind(entity.not_same_chars)
    .bind(entity.history_password_check)
    .bind(entity.history_password_check_count)
    .bind(entity.illegal_sequence_check)
    .bind(entity.password_valid_days)
    .bind(entity.password_valid_warn_before_days)
    .bind(&actor)
    .bind(entity.base.remark.clone())
    .execute(&mut *tx)
    .await?;
    write_policy_subjects(&mut tx, &id, &param, &actor).await?;
    tx.commit().await?;
    Ok(ok_response(id))
}

async fn policy_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
    Json(param): Json<PasswordPolicySaveParam>,
) -> ApiResult<Response> {
    svc::validate_password_policy(&param)?;
    let row = sqlx::query(&format!(
        "SELECT {POLICY_COLUMNS} FROM brainid_password_policies WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)"
    ))
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?
    .ok_or_else(not_found)?;
    let existing = policy_from_row(&row)?;
    let entity = svc::build_password_policy(&param, Some(&existing));
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    sqlx::query(
        "UPDATE brainid_password_policies SET name_ = $1, priority_ = $2, user_scope = $3, password_biggest_length = $4, password_least_length = $5, password_complexity = $6, custom_weak_password = $7, weak_password_check = $8, include_account_check = $9, not_same_chars = $10, history_password_check = $11, history_password_check_count = $12, illegal_sequence_check = $13, password_valid_days = $14, password_valid_warn_before_days = $15, update_by = $16, remark_ = $17, update_time = CURRENT_TIMESTAMP WHERE id_ = $18",
    )
    .bind(entity.name.clone())
    .bind(entity.priority)
    .bind(entity.user_scope.map(|value| value.code_str()))
    .bind(entity.password_biggest_length)
    .bind(entity.password_least_length)
    .bind(entity.password_complexity.clone())
    .bind(entity.custom_weak_password.clone())
    .bind(entity.weak_password_check)
    .bind(entity.include_account_check)
    .bind(entity.not_same_chars)
    .bind(entity.history_password_check)
    .bind(entity.history_password_check_count)
    .bind(entity.illegal_sequence_check)
    .bind(entity.password_valid_days)
    .bind(entity.password_valid_warn_before_days)
    .bind(&actor)
    .bind(entity.base.remark.clone())
    .bind(&id)
    .execute(&mut *tx)
    .await?;
    write_policy_subjects(&mut tx, &id, &param, &actor).await?;
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn policy_delete(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let exists: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_password_policies WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_one(&state.pool)
    .await?;
    if exists == 0 {
        return Err(not_found());
    }
    let mut tx = state.pool.begin().await?;
    for statement in [
        "DELETE FROM brainid_password_policy_subjects WHERE policy_id = $1",
        "DELETE FROM brainid_password_policies WHERE id_ = $1",
    ] {
        sqlx::query(statement).bind(&id).execute(&mut *tx).await?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn policy_set_status(
    state: &AppState,
    id: &str,
    enabled: bool,
    identity: &AdminIdentity,
) -> ApiResult<Response> {
    let exists: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_password_policies WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(id)
    .fetch_one(&state.pool)
    .await?;
    if exists == 0 {
        return Err(not_found());
    }
    sqlx::query(
        "UPDATE brainid_password_policies SET is_enabled = $1, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $3",
    )
    .bind(enabled)
    .bind(actor(identity))
    .bind(id)
    .execute(&state.pool)
    .await?;
    Ok(ok_response(true))
}

async fn policy_enable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    policy_set_status(&state, &id, true, &identity).await
}

async fn policy_disable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    policy_set_status(&state, &id, false, &identity).await
}

async fn policy_sort(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<PasswordPolicySortParam>,
) -> ApiResult<Response> {
    let ordered = svc::sort_priority_ids(&param.ids);
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    for (id, priority) in ordered {
        sqlx::query(
            "UPDATE brainid_password_policies SET priority_ = $1, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $3 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(priority)
        .bind(&actor)
        .bind(&id)
        .execute(&mut *tx)
        .await?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/setting/security/password_policy/list"),
            get(policy_list),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/password_policy/get/{{id}}"),
            get(policy_get),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/password_policy/create"),
            post(policy_create),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/password_policy/update/{{id}}"),
            post(policy_update),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/password_policy/delete/{{id}}"),
            delete(policy_delete),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/password_policy/enable/{{id}}"),
            post(policy_enable),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/password_policy/disable/{{id}}"),
            post(policy_disable),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/password_policy/sort"),
            post(policy_sort),
        )
}
