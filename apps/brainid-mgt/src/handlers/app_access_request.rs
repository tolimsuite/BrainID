use std::collections::HashMap;

use axum::extract::{Extension, Query, State};
use axum::response::Response;
use axum::routing::{get, put};
use axum::{Json, Router};
use brainid_communal::enums::app::{AppAccessRequestStatus, AppProtocol, AppType};
use brainid_core::web::API_PREFIX;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel, Pagination};
use sqlx::postgres::PgRow;
use sqlx::{Postgres, QueryBuilder, Row};

use crate::admin_guard::AdminIdentity;
use crate::handlers::{ApiError, ApiResult};
use crate::models::app_access_request::{AppAccessRequestResult, AppAccessRequestReviewParam};
use crate::services::wire::ok_response;
use crate::state::AppState;

const MAX_REVIEW_REMARK_CHARS: usize = 500;

const REQUEST_COLUMNS: &str = "r.id_, r.app_id, a.name_ AS app_name, a.icon_ AS app_icon, a.template_ AS app_template, a.protocol_ AS app_protocol, a.type_ AS app_type, a.code_ AS app_code, r.user_id, u.username_, u.full_name, u.avatar_, r.reason_, r.status_, r.review_remark_, r.reviewer_id, r.reviewer_name, r.reviewed_time, r.create_time, r.update_time";

const REQUEST_FROM: &str = "FROM brainid_app_access_request r LEFT JOIN brainid_app a ON a.id_ = r.app_id LEFT JOIN brainid_user u ON u.id_ = r.user_id WHERE (r.is_deleted IS NULL OR r.is_deleted = FALSE)";

#[derive(Debug, Clone, PartialEq, Eq)]
struct ValidatedReview {
    id: String,
    remark: Option<String>,
}

fn actor(identity: &AdminIdentity) -> String {
    identity
        .username
        .clone()
        .filter(|value| !value.trim().is_empty())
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

fn validate_review_param(
    param: &AppAccessRequestReviewParam,
) -> Result<ValidatedReview, BrainIdException> {
    let mut messages = Vec::new();
    let id = param
        .id
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty());
    if id.is_none() {
        messages.push(Messages::get0(
            "validation.mgt.app_access_request.id_required",
        ));
    }
    if param
        .remark
        .as_deref()
        .is_some_and(|remark| remark.chars().count() > MAX_REVIEW_REMARK_CHARS)
    {
        messages.push(Messages::get0(
            "validation.mgt.app_access_request.remark_too_long",
        ));
    }
    if !messages.is_empty() {
        return Err(crate::services::setting::constraint_violation(&messages));
    }
    let remark = param
        .remark
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string);
    Ok(ValidatedReview {
        id: id.unwrap_or_default().to_string(),
        remark,
    })
}

fn request_result_from_row(row: &PgRow) -> Result<AppAccessRequestResult, sqlx::Error> {
    let app_protocol: Option<String> = row.try_get("app_protocol")?;
    let app_type: Option<String> = row.try_get("app_type")?;
    let status: Option<String> = row.try_get("status_")?;
    Ok(AppAccessRequestResult {
        id: row.try_get("id_")?,
        app_id: row.try_get("app_id")?,
        app_name: row.try_get("app_name")?,
        app_icon: row.try_get("app_icon")?,
        app_template: row.try_get("app_template")?,
        app_protocol: app_protocol.as_deref().and_then(AppProtocol::from_code),
        app_type: app_type.as_deref().and_then(|value| {
            AppType::from_code(&value.to_ascii_lowercase()).or_else(|| AppType::from_name(value))
        }),
        app_code: row.try_get("app_code")?,
        user_id: row.try_get("user_id")?,
        username: row.try_get("username_")?,
        full_name: row.try_get("full_name")?,
        avatar: row.try_get("avatar_")?,
        reason: row.try_get("reason_")?,
        status: status
            .as_deref()
            .and_then(AppAccessRequestStatus::from_code),
        review_remark: row.try_get("review_remark_")?,
        reviewer_id: row.try_get("reviewer_id")?,
        reviewer_name: row.try_get("reviewer_name")?,
        reviewed_time: row.try_get("reviewed_time")?,
        create_time: row.try_get("create_time")?,
        update_time: row.try_get("update_time")?,
    })
}

fn push_filters(builder: &mut QueryBuilder<'_, Postgres>, query: &HashMap<String, String>) {
    if let Some(status) = query
        .get("status")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
    {
        builder
            .push(" AND r.status_ = ")
            .push_bind(status.to_string());
    }
    if let Some(app_name) = query
        .get("appName")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
    {
        builder
            .push(" AND a.name_ ILIKE ")
            .push_bind(format!("%{app_name}%"));
    }
    if let Some(username) = query
        .get("username")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
    {
        let pattern = format!("%{username}%");
        builder
            .push(" AND (u.username_ ILIKE ")
            .push_bind(pattern.clone())
            .push(" OR u.full_name ILIKE ")
            .push_bind(pattern)
            .push(")");
    }
}

async fn request_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut list_builder =
        QueryBuilder::<Postgres>::new(format!("SELECT {REQUEST_COLUMNS} {REQUEST_FROM}"));
    push_filters(&mut list_builder, &query);
    list_builder.push(" ORDER BY r.create_time DESC, r.id_ DESC LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::with_capacity(rows.len());
    for row in &rows {
        items.push(request_result_from_row(row)?);
    }
    let mut count_builder =
        QueryBuilder::<Postgres>::new(format!("SELECT COUNT(*) {REQUEST_FROM}"));
    push_filters(&mut count_builder, &query);
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(ok_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn review_request(
    state: &AppState,
    identity: &AdminIdentity,
    param: &AppAccessRequestReviewParam,
    approve: bool,
) -> ApiResult<()> {
    let validated = validate_review_param(param).map_err(ApiError)?;
    let reviewer_id = identity
        .user_id
        .clone()
        .filter(|value| !value.trim().is_empty());
    let reviewer_name = identity
        .username
        .clone()
        .filter(|value| !value.trim().is_empty())
        .or_else(|| reviewer_id.clone());
    let actor = actor(identity);
    let mut tx = state.pool.begin().await?;
    let row = sqlx::query(
        "SELECT r.id_, r.app_id, r.user_id, r.status_ FROM brainid_app_access_request r INNER JOIN brainid_app a ON a.id_ = r.app_id INNER JOIN brainid_user u ON u.id_ = r.user_id WHERE r.id_ = $1 AND (r.is_deleted IS NULL OR r.is_deleted = FALSE) FOR UPDATE OF r",
    )
    .bind(&validated.id)
    .fetch_optional(&mut *tx)
    .await?;
    let Some(row) = row else {
        return Err(ApiError(BrainIdException::detailed(
            "app_access_request_not_found",
            Messages::get0("error.mgt.app_access_request.not_found"),
            404,
        )));
    };
    let status: Option<String> = row.try_get("status_")?;
    if status.as_deref() != Some(AppAccessRequestStatus::Pending.code_str()) {
        return Err(ApiError(BrainIdException::detailed(
            "app_access_request_not_pending",
            Messages::get0("error.mgt.app_access_request.not_pending"),
            409,
        )));
    }
    let app_id: String = row.try_get("app_id")?;
    let user_id: String = row.try_get("user_id")?;
    let target_status = if approve {
        AppAccessRequestStatus::Approved
    } else {
        AppAccessRequestStatus::Rejected
    };
    sqlx::query(
        "UPDATE brainid_app_access_request SET status_ = $2, review_remark_ = $3, reviewer_id = $4, reviewer_name = $5, reviewed_time = CURRENT_TIMESTAMP, update_by = $6, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
    )
    .bind(&validated.id)
    .bind(target_status.code_str())
    .bind(validated.remark.as_deref())
    .bind(reviewer_id.as_deref())
    .bind(reviewer_name.as_deref())
    .bind(&actor)
    .execute(&mut *tx)
    .await?;
    if approve {
        let existing: Option<String> = sqlx::query_scalar(
            "SELECT id_ FROM brainid_app_access_policy WHERE app_id = $1 AND subject_id = $2 AND subject_type = 'USER' AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY create_time ASC NULLS LAST, id_ ASC LIMIT 1",
        )
        .bind(&app_id)
        .bind(&user_id)
        .fetch_optional(&mut *tx)
        .await?;
        if let Some(policy_id) = existing {
            sqlx::query(
                "UPDATE brainid_app_access_policy SET is_enabled = TRUE, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
            )
            .bind(&policy_id)
            .bind(&actor)
            .execute(&mut *tx)
            .await?;
        } else {
            sqlx::query(
                "INSERT INTO brainid_app_access_policy (id_, app_id, subject_id, subject_type, is_enabled, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, 'USER', TRUE, $4, $4, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
            )
            .bind(uuid::Uuid::new_v4().to_string())
            .bind(&app_id)
            .bind(&user_id)
            .bind(&actor)
            .execute(&mut *tx)
            .await?;
        }
    }
    tx.commit().await?;
    Ok(())
}

async fn approve(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AppAccessRequestReviewParam>,
) -> ApiResult<Response> {
    review_request(&state, &identity, &param, true).await?;
    Ok(ok_response(true))
}

async fn reject(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AppAccessRequestReviewParam>,
) -> ApiResult<Response> {
    review_request(&state, &identity, &param, false).await?;
    Ok(ok_response(true))
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/app/access_request/list"),
            get(request_list),
        )
        .route(
            &format!("{API_PREFIX}/app/access_request/approve"),
            put(approve),
        )
        .route(
            &format!("{API_PREFIX}/app/access_request/reject"),
            put(reject),
        )
}

#[cfg(test)]
mod tests {
    use super::*;

    fn constraint_messages(error: BrainIdException) -> String {
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.error_code(),
            brainid_support::exception::CONSTRAINT_VIOLATION_EXCEPTION
        );
        error.description().to_string()
    }

    #[test]
    fn validates_review_id_and_remark_length() {
        let error = validate_review_param(&AppAccessRequestReviewParam::default()).unwrap_err();
        assert_eq!(
            constraint_messages(error),
            Messages::get0("validation.mgt.app_access_request.id_required")
        );
        let at_limit = AppAccessRequestReviewParam {
            id: Some("req-1".to_string()),
            remark: Some("a".repeat(MAX_REVIEW_REMARK_CHARS)),
        };
        assert_eq!(
            validate_review_param(&at_limit).unwrap(),
            ValidatedReview {
                id: "req-1".to_string(),
                remark: Some("a".repeat(MAX_REVIEW_REMARK_CHARS)),
            }
        );
        let error = validate_review_param(&AppAccessRequestReviewParam {
            id: Some("req-1".to_string()),
            remark: Some("a".repeat(MAX_REVIEW_REMARK_CHARS + 1)),
        })
        .unwrap_err();
        assert_eq!(
            constraint_messages(error),
            Messages::get0("validation.mgt.app_access_request.remark_too_long")
        );
    }

    #[test]
    fn review_validation_trims_values_and_drops_blank_remark() {
        let validated = validate_review_param(&AppAccessRequestReviewParam {
            id: Some("  req-1  ".to_string()),
            remark: Some("   ".to_string()),
        })
        .unwrap();
        assert_eq!(validated.id, "req-1");
        assert_eq!(validated.remark, None);
    }
}
