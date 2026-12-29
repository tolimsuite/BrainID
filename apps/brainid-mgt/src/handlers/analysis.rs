use std::collections::HashMap;

use axum::Router;
use axum::extract::{Query, State};
use axum::response::Response;
use axum::routing::get;
use brainid_audit::elasticsearch::{date_histogram_buckets, required_aggregation, term_buckets};
use brainid_audit::enums::AuditTimeInterval;
use brainid_audit::event::types::EventType;
use brainid_audit::repository::{AuthnQuantityResult, AuthnZoneResult};
use brainid_audit::search::{
    APP_AGGREGATION, AuditQueryFactory, PROVIDER_AGGREGATION, STATUS_COUNT_AGGREGATION,
    STATUS_GROUP_AGGREGATION, ZONE_AGGREGATION,
};
use brainid_core::web::API_PREFIX;
use brainid_support::constant::FIRST_PARTY_APP_ID_PREFIX;
use brainid_support::i18n::Messages;
use serde_json::Value;

use crate::handlers::audit::parse_datetime;
use crate::handlers::{ApiError, ApiResult};
use crate::models::analysis::{
    AnalysisQuery, AppVisitRankResult, AuthnHotProviderResult, Interval, OverviewResult,
};
use crate::services::wire::ok_response;
use crate::state::AppState;

fn provider_name(code: &str) -> String {
    match code {
        "feishu_oauth" => "Feishu authentication".to_string(),
        "dingtalk_oauth" => "DingTalk authentication".to_string(),
        "sms" => "SMS code".to_string(),
        "mail" => "Email code".to_string(),
        "username_password" => "Account password".to_string(),
        "form" => "Form".to_string(),
        "jwt" => "JWT".to_string(),
        other => other.to_string(),
    }
}

fn audit_error(error: brainid_audit::error::AuditError) -> ApiError {
    ApiError(brainid_support::exception::BrainIdException::new(
        error.to_string(),
    ))
}

async fn overview(State(state): State<AppState>) -> ApiResult<Response> {
    let app_count: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_app WHERE (is_deleted IS NULL OR is_deleted = FALSE) AND id_ NOT LIKE $1",
    )
    .bind(format!("{FIRST_PARTY_APP_ID_PREFIX}%"))
    .fetch_one(&state.pool)
    .await?;
    let user_count: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_user WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .fetch_one(&state.pool)
    .await?;
    let idp_count: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_identity_provider WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .fetch_one(&state.pool)
    .await?;
    let today = chrono::Local::now().date_naive();
    let start = today.and_hms_opt(0, 0, 0).unwrap_or_default();
    let end = today
        .and_hms_nano_opt(23, 59, 59, 999_999_999)
        .unwrap_or_else(|| today.and_hms_opt(23, 59, 59).unwrap_or_default());
    let count_query = AuditQueryFactory::event_count_query(EventType::LoginUc, start, end)
        .map_err(audit_error)?;
    let today_authn_count = state
        .audit
        .elasticsearch()
        .count(&count_query)
        .await
        .map_err(audit_error)?;
    Ok(ok_response(OverviewResult {
        today_authn_count: Some(today_authn_count.to_string()),
        idp_count: Some(idp_count.to_string()),
        user_count: Some(user_count.to_string()),
        app_count: Some(app_count.to_string()),
    }))
}

fn parse_analysis_query(query: &HashMap<String, String>) -> ApiResult<AnalysisQuery> {
    let start = query
        .get("startTime")
        .and_then(|value| parse_datetime(value));
    let end = query.get("endTime").and_then(|value| parse_datetime(value));
    let mut messages = Vec::new();
    if start.is_none() {
        messages.push(Messages::get0("validation.mgt.start_date.required"));
    }
    if end.is_none() {
        messages.push(Messages::get0("validation.mgt.end_date.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    Ok(AnalysisQuery {
        start_time: start,
        end_time: end,
    })
}

async fn authn_quantity(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let params = parse_analysis_query(&query)?;
    let interval = params.time_interval().unwrap_or(Interval::Hour);
    let audit_interval = match interval {
        Interval::Hour => AuditTimeInterval::Hour,
        Interval::Day => AuditTimeInterval::Day,
        Interval::Month => AuditTimeInterval::Month,
    };
    let start = params.start_time.unwrap_or_default();
    let end = params.end_time.unwrap_or_default();
    let audit_query = AuditQueryFactory::authn_quantity_query(
        &[EventType::LoginUc, EventType::AppSso],
        start,
        end,
        audit_interval,
    )
    .map_err(audit_error)?;
    let search = state
        .audit
        .elasticsearch()
        .search(&audit_query)
        .await
        .map_err(audit_error)?;
    let status_group = required_aggregation(search.aggregations.as_ref(), STATUS_GROUP_AGGREGATION)
        .map_err(audit_error)?;
    let mut results = Vec::new();
    if let Some(buckets) = status_group.get("buckets").and_then(Value::as_array) {
        for status_bucket in buckets {
            let status = status_bucket
                .get("key")
                .map(|key| match key {
                    Value::String(value) => value.clone(),
                    other => other.to_string(),
                })
                .unwrap_or_default();
            let count_aggregate = status_bucket.get(STATUS_COUNT_AGGREGATION).ok_or_else(|| {
                audit_error(brainid_audit::error::AuditError::MissingAggregation(
                    STATUS_COUNT_AGGREGATION.to_string(),
                ))
            })?;
            for (epoch_millis, count) in
                date_histogram_buckets(count_aggregate).map_err(audit_error)?
            {
                results.push(AuthnQuantityResult::new(
                    audit_interval.format(epoch_millis).unwrap_or_default(),
                    count,
                    status.clone(),
                ));
            }
        }
    }
    Ok(ok_response(results))
}

async fn authn_hot_provider(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let params = parse_analysis_query(&query)?;
    let audit_query = AuditQueryFactory::authn_hot_provider_query(
        &[EventType::LoginUc, EventType::AppSso],
        params.start_time.unwrap_or_default(),
        params.end_time.unwrap_or_default(),
    )
    .map_err(audit_error)?;
    let search = state
        .audit
        .elasticsearch()
        .search(&audit_query)
        .await
        .map_err(audit_error)?;
    let providers = required_aggregation(search.aggregations.as_ref(), PROVIDER_AGGREGATION)
        .map_err(audit_error)?;
    let results: Vec<AuthnHotProviderResult> = term_buckets(providers)
        .map_err(audit_error)?
        .into_iter()
        .filter(|(key, _)| !key.is_empty())
        .map(|(key, count)| AuthnHotProviderResult {
            name: Some(provider_name(&key)),
            count: Some(count),
        })
        .collect();
    Ok(ok_response(results))
}

async fn authn_zone(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let params = parse_analysis_query(&query)?;
    let audit_query = AuditQueryFactory::authn_zone_query(
        &[EventType::LoginUc, EventType::AppSso],
        params.start_time.unwrap_or_default(),
        params.end_time.unwrap_or_default(),
    )
    .map_err(audit_error)?;
    let search = state
        .audit
        .elasticsearch()
        .search(&audit_query)
        .await
        .map_err(audit_error)?;
    let zones = required_aggregation(search.aggregations.as_ref(), ZONE_AGGREGATION)
        .map_err(audit_error)?;
    let results: Vec<AuthnZoneResult> = term_buckets(zones)
        .map_err(audit_error)?
        .into_iter()
        .map(|(name, count)| AuthnZoneResult::new(name, count))
        .collect();
    Ok(ok_response(results))
}

async fn app_visit_rank(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let params = parse_analysis_query(&query)?;
    let audit_query = AuditQueryFactory::app_visit_rank_query(
        EventType::AppSso,
        params.start_time.unwrap_or_default(),
        params.end_time.unwrap_or_default(),
    )
    .map_err(audit_error)?;
    let search = state
        .audit
        .elasticsearch()
        .search(&audit_query)
        .await
        .map_err(audit_error)?;
    let apps =
        required_aggregation(search.aggregations.as_ref(), APP_AGGREGATION).map_err(audit_error)?;
    let mut results = Vec::new();
    for (app_id, count) in term_buckets(apps).map_err(audit_error)? {
        let name: Option<String> =
            sqlx::query_scalar::<_, Option<String>>("SELECT name_ FROM brainid_app WHERE id_ = $1")
                .bind(&app_id)
                .fetch_optional(&state.pool)
                .await?
                .flatten();
        results.push(AppVisitRankResult {
            name,
            count: Some(count),
        });
    }
    Ok(ok_response(results))
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(&format!("{API_PREFIX}/analysis/overview"), get(overview))
        .route(
            &format!("{API_PREFIX}/analysis/authn/quantity"),
            get(authn_quantity),
        )
        .route(
            &format!("{API_PREFIX}/analysis/authn/hot_provider"),
            get(authn_hot_provider),
        )
        .route(
            &format!("{API_PREFIX}/analysis/authn/zone"),
            get(authn_zone),
        )
        .route(
            &format!("{API_PREFIX}/analysis/app/visit_rank"),
            get(app_visit_rank),
        )
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_audit::repository::AuditStatisticsResult;

    #[test]
    fn provider_names_match_legacy_enum_names() {
        assert_eq!(provider_name("feishu_oauth"), "Feishu authentication");
        assert_eq!(provider_name("dingtalk_oauth"), "DingTalk authentication");
        assert_eq!(provider_name("sms"), "SMS code");
        assert_eq!(provider_name("mail"), "Email code");
        assert_eq!(provider_name("username_password"), "Account password");
        assert_eq!(provider_name("form"), "Form");
        assert_eq!(provider_name("jwt"), "JWT");
        assert_eq!(provider_name("custom"), "custom");
    }

    #[test]
    fn analysis_query_requires_both_bounds() {
        let query = HashMap::new();
        let error = parse_analysis_query(&query).unwrap_err();
        assert_eq!(error.0.http_status(), 400);
        let mut query = HashMap::new();
        query.insert("startTime".to_string(), "2026-12-01 00:00:00".to_string());
        query.insert("endTime".to_string(), "2026-12-02 00:00:00".to_string());
        assert!(parse_analysis_query(&query).is_ok());
    }

    #[test]
    fn statistics_result_shape_is_preserved() {
        let result = AuditStatisticsResult::new(Some("k".to_string()), 2);
        assert_eq!(result.count, 2);
    }

    #[test]
    fn analysis_query_accepts_rfc3339_bounds() {
        use brainid_support::util::date::local_date_time_to_utc;
        let mut query = HashMap::new();
        query.insert("startTime".to_string(), "2026-12-01T00:00:00Z".to_string());
        query.insert(
            "endTime".to_string(),
            "2026-12-01T08:00:00+08:00".to_string(),
        );
        let parsed = parse_analysis_query(&query).unwrap();
        assert_eq!(
            local_date_time_to_utc(parsed.start_time.unwrap()).unwrap(),
            chrono::DateTime::parse_from_rfc3339("2026-12-01T00:00:00Z")
                .unwrap()
                .with_timezone(&chrono::Utc)
        );
        assert_eq!(
            local_date_time_to_utc(parsed.end_time.unwrap()).unwrap(),
            chrono::DateTime::parse_from_rfc3339("2026-12-01T08:00:00+08:00")
                .unwrap()
                .with_timezone(&chrono::Utc)
        );
    }
}
