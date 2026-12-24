use std::collections::{BTreeMap, HashMap, HashSet};

use axum::Router;
use axum::extract::{Extension, Path, Query, RawQuery, State};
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
use brainid_support::repository::page::{Filter, Page, PageModel, Pagination, Sort};
use brainid_support::util::date::date_time_to_local_date_time;

use crate::admin_guard::AdminIdentity;
use crate::handlers::{ApiError, ApiResult};
use crate::services::wire::ok_response;
use crate::state::AppState;

fn parse_query_pairs(raw: Option<&str>) -> Vec<(String, String)> {
    raw.map(|value| {
        url::form_urlencoded::parse(value.as_bytes())
            .map(|(key, value)| (key.into_owned(), value.into_owned()))
            .collect()
    })
    .unwrap_or_default()
}

fn last_query_value<'a>(pairs: &'a [(String, String)], name: &str) -> Option<&'a str> {
    pairs
        .iter()
        .rev()
        .find(|(key, _)| key == name)
        .map(|(_, value)| value.as_str())
}

fn parse_bool_flag(value: &str) -> bool {
    matches!(value.trim().to_ascii_lowercase().as_str(), "true" | "1")
}

fn parse_indexed_param<'a>(key: &'a str, prefix: &str) -> Option<(usize, &'a str)> {
    let rest = key.strip_prefix(prefix)?.strip_prefix('[')?;
    let (index, field) = rest.split_once("].")?;
    Some((index.parse().ok()?, field))
}

fn parse_sorts(pairs: &[(String, String)]) -> Vec<Sort> {
    let mut indexed: BTreeMap<usize, Sort> = BTreeMap::new();
    let mut flat_sorters: Vec<Option<String>> = Vec::new();
    let mut flat_ascs: Vec<Option<bool>> = Vec::new();
    let mut extra = Vec::new();
    for (key, value) in pairs {
        if let Some((index, field)) = parse_indexed_param(key, "sorts") {
            let sort = indexed.entry(index).or_default();
            match field {
                "sorter" => sort.sorter = Some(value.clone()),
                "asc" => sort.asc = parse_bool_flag(value),
                _ => {}
            }
        } else if key == "sorts.sorter" {
            flat_sorters.push(Some(value.clone()));
        } else if key == "sorts.asc" {
            flat_ascs.push(Some(parse_bool_flag(value)));
        } else if key == "sorts"
            && let Ok(items) = serde_json::from_str::<Vec<Sort>>(value)
        {
            extra.extend(items);
        }
    }
    let mut sorts: Vec<Sort> = indexed.into_values().collect();
    let flat_count = flat_sorters.len().max(flat_ascs.len());
    for index in 0..flat_count {
        let mut sort = Sort::default();
        if let Some(sorter) = flat_sorters.get(index).cloned().flatten() {
            sort.sorter = Some(sorter);
        }
        if let Some(asc) = flat_ascs.get(index).cloned().flatten() {
            sort.asc = asc;
        }
        sorts.push(sort);
    }
    sorts.extend(extra);
    sorts
}

fn parse_filters(pairs: &[(String, String)]) -> Vec<Filter> {
    let mut indexed: BTreeMap<usize, Filter> = BTreeMap::new();
    let mut flat_sorters: Vec<Option<String>> = Vec::new();
    let mut flat_values: Vec<Option<String>> = Vec::new();
    let mut extra = Vec::new();
    for (key, value) in pairs {
        if let Some((index, field)) = parse_indexed_param(key, "filters") {
            let filter = indexed.entry(index).or_default();
            match field {
                "sorter" => filter.sorter = Some(value.clone()),
                "value" => filter.value = Some(value.clone()),
                _ => {}
            }
        } else if key == "filters.sorter" {
            flat_sorters.push(Some(value.clone()));
        } else if key == "filters.value" {
            flat_values.push(Some(value.clone()));
        } else if key == "filters"
            && let Ok(items) = serde_json::from_str::<Vec<Filter>>(value)
        {
            extra.extend(items);
        }
    }
    let mut filters: Vec<Filter> = indexed.into_values().collect();
    let flat_count = flat_sorters.len().max(flat_values.len());
    for index in 0..flat_count {
        filters.push(Filter {
            sorter: flat_sorters.get(index).cloned().flatten(),
            value: flat_values.get(index).cloned().flatten(),
        });
    }
    filters.extend(extra);
    filters
}

fn parse_page(pairs: &[(String, String)]) -> PageModel {
    let mut page = PageModel::default();
    if let Some(value) =
        last_query_value(pairs, "current").and_then(|value| value.parse::<i32>().ok())
    {
        page.current = value;
    }
    if let Some(value) =
        last_query_value(pairs, "pageSize").and_then(|value| value.parse::<i32>().ok())
    {
        page.page_size = value;
    }
    page.sorts = parse_sorts(pairs);
    page.filters = parse_filters(pairs);
    page
}

fn parse_event_types(pairs: &[(String, String)]) -> Option<Vec<EventType>> {
    let mut event_types = Vec::new();
    for (key, value) in pairs {
        if key != "eventType" {
            continue;
        }
        for part in value.split(',') {
            let Some(event_type) = EventType::from_code(part.trim()) else {
                continue;
            };
            if !event_types.contains(&event_type) {
                event_types.push(event_type);
            }
        }
    }
    (!event_types.is_empty()).then_some(event_types)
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
    let value = value.trim();
    if let Ok(parsed) = chrono::DateTime::parse_from_rfc3339(value) {
        return Some(date_time_to_local_date_time(
            parsed.with_timezone(&chrono::Utc),
        ));
    }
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
    RawQuery(raw_query): RawQuery,
) -> ApiResult<Response> {
    let pairs = parse_query_pairs(raw_query.as_deref());
    let page = parse_page(&pairs);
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
    let event_types = parse_event_types(&pairs);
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

    #[test]
    fn parses_rfc3339_datetime_to_the_same_utc_instant() {
        use brainid_support::util::date::local_date_time_to_utc;
        for value in [
            "2026-12-22T10:30:15Z",
            "2026-12-22T18:30:15+08:00",
            "2026-12-22T05:30:15-05:00",
        ] {
            let parsed = parse_datetime(value).unwrap();
            let expected = chrono::DateTime::parse_from_rfc3339(value)
                .unwrap()
                .with_timezone(&chrono::Utc);
            assert_eq!(local_date_time_to_utc(parsed).unwrap(), expected);
        }
        assert_eq!(
            parse_datetime("2026-12-22 10:30:15"),
            chrono::NaiveDate::from_ymd_opt(2026, 12, 22)
                .unwrap()
                .and_hms_opt(10, 30, 15)
        );
    }

    #[test]
    fn parses_repeated_event_types_and_page_model_sorts_and_filters() {
        let pairs = parse_query_pairs(Some(
            "eventType=brainid:event:login:mgt&eventType=brainid:event:logout:mgt&current=2&pageSize=20&sorts%5B0%5D.sorter=eventTime&sorts%5B0%5D.asc=true&filters%5B0%5D.sorter=eventStatus&filters%5B0%5D.value=fail",
        ));
        let event_types = parse_event_types(&pairs).unwrap();
        assert_eq!(event_types, vec![EventType::LoginMgt, EventType::LogoutMgt]);
        let page = parse_page(&pairs);
        assert_eq!(page.current, 2);
        assert_eq!(page.page_size, 20);
        assert_eq!(
            page.sorts,
            vec![Sort {
                sorter: Some("eventTime".to_string()),
                asc: true,
            }]
        );
        assert_eq!(
            page.filters,
            vec![Filter {
                sorter: Some("eventStatus".to_string()),
                value: Some("fail".to_string()),
            }]
        );
    }

    #[test]
    fn parses_dotted_sorts_and_legacy_comma_event_types() {
        let pairs = parse_query_pairs(Some(
            "eventType=brainid:event:login:uc,brainid:event:login:mgt&sorts.sorter=eventTime&sorts.asc=false",
        ));
        let event_types = parse_event_types(&pairs).unwrap();
        assert!(event_types.contains(&EventType::LoginUc));
        assert!(event_types.contains(&EventType::LoginMgt));
        let page = parse_page(&pairs);
        assert_eq!(
            page.sorts,
            vec![Sort {
                sorter: Some("eventTime".to_string()),
                asc: false,
            }]
        );
    }
}
