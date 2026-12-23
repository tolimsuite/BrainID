use std::collections::{HashMap, HashSet};

use axum::Router;
use axum::extract::{Extension, Path, Query, State};
use axum::response::Response;
use axum::routing::get;
use brainid_audit::endpoint::payload::AuditListResult;
use brainid_audit::enums::EventStatus;
use brainid_audit::event::types::EventType;
use brainid_audit::repository::{AuditUserProfile, AuditUserRepository};
use brainid_audit::search::AuditQueryFactory;
use brainid_audit::service::build_audit_dict;
use brainid_audit::service::converter::AuditDataConverter;
use brainid_core::web::API_PREFIX;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel, Pagination};

use crate::admin_guard::AdminIdentity;
use crate::handlers::{ApiError, ApiResult};
use crate::services::wire::ok_response;
use crate::state::AppState;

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

pub fn total_pages(total: i64, page_size: i32) -> i32 {
    if page_size <= 0 {
        0
    } else {
        i32::try_from((total + i64::from(page_size) - 1) / i64::from(page_size)).unwrap_or(i32::MAX)
    }
}

pub fn parse_datetime(value: &str) -> Option<chrono::NaiveDateTime> {
    use chrono::NaiveDateTime;
    NaiveDateTime::parse_from_str(value, "%Y-%m-%d %H:%M:%S")
        .or_else(|_| NaiveDateTime::parse_from_str(value, "%Y-%m-%dT%H:%M:%S"))
        .or_else(|_| NaiveDateTime::parse_from_str(value, "%Y-%m-%dT%H:%M:%S%.f"))
        .ok()
}

#[derive(Debug, Default)]
struct LoadedAuditUsers(HashMap<String, AuditUserProfile>);

impl AuditUserRepository for LoadedAuditUsers {
    fn find_by_id(&self, id: &str) -> Option<AuditUserProfile> {
        self.0.get(id).cloned()
    }
}

async fn load_audit_users(
    pool: &sqlx::PgPool,
    documents: &[brainid_audit::document::AuditDocument],
) -> Result<LoadedAuditUsers, sqlx::Error> {
    let ids: Vec<String> = documents
        .iter()
        .filter_map(|document| document.actor.as_ref())
        .filter_map(|actor| actor.id.clone())
        .collect::<HashSet<_>>()
        .into_iter()
        .collect();
    if ids.is_empty() {
        return Ok(LoadedAuditUsers::default());
    }
    let rows: Vec<(String, Option<String>, Option<String>)> = sqlx::query_as(
        "SELECT id_, full_name, username_ FROM brainid_user WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&ids)
    .fetch_all(pool)
    .await?;
    let mut users = LoadedAuditUsers::default();
    for (id, full_name, username) in rows {
        users.0.insert(
            id,
            AuditUserProfile {
                full_name,
                username,
            },
        );
    }
    Ok(users)
}

async fn audit_list(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let Some(user_type) = query
        .get("userType")
        .filter(|value| !value.trim().is_empty())
        .cloned()
    else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.audit.user_type.required"),
        ])));
    };
    let actor_ids: Option<Vec<String>> = if let Some(username) = query
        .get("username")
        .filter(|value| !value.trim().is_empty())
    {
        let ids: Vec<String> = sqlx::query_scalar(
            "SELECT id_ FROM brainid_user WHERE full_name LIKE $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(format!("%{username}%"))
        .fetch_all(&state.pool)
        .await?;
        if ids.is_empty() {
            return Ok(ok_response(Page::new(
                Vec::<AuditListResult>::new(),
                Pagination::new(0, 0, page.current),
            )));
        }
        Some(ids)
    } else if user_type == "admin" {
        Some(identity.user_id.clone().into_iter().collect())
    } else {
        None
    };
    let event_types: Option<Vec<EventType>> = query.get("eventType").map(|raw| {
        raw.split(',')
            .map(str::trim)
            .filter_map(EventType::from_code)
            .collect()
    });
    let event_status = query
        .get("eventStatus")
        .filter(|value| !value.trim().is_empty())
        .and_then(|value| EventStatus::from_code(value.trim()));
    let start_time = query
        .get("startEventTime")
        .and_then(|value| parse_datetime(value));
    let end_time = query
        .get("endEventTime")
        .and_then(|value| parse_datetime(value));
    let audit_query = AuditQueryFactory::audit_list_query(
        actor_ids.as_deref(),
        Some(user_type.as_str()),
        event_types.as_deref(),
        event_status,
        start_time,
        end_time,
        &page,
    )
    .map_err(audit_error)?;
    let search = state
        .audit
        .elasticsearch()
        .search(&audit_query)
        .await
        .map_err(audit_error)?;
    let users = load_audit_users(&state.pool, &search.documents)
        .await
        .map_err(ApiError::from)?;
    let result = AuditDataConverter::search_hits_convert_to_audit_list_result(
        &search.documents,
        search.total,
        &page,
        &users,
    )
    .map_err(audit_error)?;
    Ok(ok_response(result))
}

fn audit_error(error: brainid_audit::error::AuditError) -> ApiError {
    ApiError(brainid_support::exception::BrainIdException::new(
        error.to_string(),
    ))
}

async fn audit_types(Path(user_type): Path<String>) -> Response {
    ok_response(build_audit_dict(&user_type))
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(&format!("{API_PREFIX}/audit/list"), get(audit_list))
        .route(
            &format!("{API_PREFIX}/audit/types/{{user_type}}"),
            get(audit_types),
        )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_legacy_datetime_and_page_totals() {
        assert!(parse_datetime("2026-12-22 10:30:15").is_some());
        assert!(parse_datetime("2026-12-22T10:30:15").is_some());
        assert!(parse_datetime("bad").is_none());
        assert_eq!(total_pages(21, 10), 3);
        assert_eq!(total_pages(0, 10), 0);
    }
}
