use async_trait::async_trait;
use axum::extract::rejection::QueryRejection;
use axum::extract::{Query, State};
use axum::http::HeaderMap;
use axum::response::{IntoResponse, Response};
use brainid_audit::entity::{GeoLocation, UserAgent};
use brainid_core::web;
use brainid_support::repository::page::{
    DEFAULT_CURRENT, DEFAULT_PAGE_SIZE, Page, PageModel, Pagination,
};
use brainid_support::result::ApiRestResult;
use brainid_support::util::date::local_date_time_to_utc;
use chrono::{NaiveDateTime, SecondsFormat};
use serde::de::DeserializeOwned;
use serde::{Deserialize, Serialize};
use serde_json::Value;
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Row};

use crate::AppState;
use crate::error::{ApiError, FieldViolation};
use crate::session::authenticate;

const LOGIN_RECORD_EVENT_FILTER: &str = "au.actor_id = $1 AND (au.is_deleted IS NULL OR au.is_deleted = FALSE) AND au.event_type IN ('brainid:event:login:uc', 'brainid:event:login:portal', 'brainid:event:login:mgt', 'brainid:event:app:sso') AND NOT (au.event_type IN ('brainid:event:login:uc', 'brainid:event:login:portal') AND COALESCE(au.actor_auth_type, '') = 'oidc' AND EXISTS (SELECT 1 FROM brainid_audit primary_login WHERE primary_login.actor_id = au.actor_id AND primary_login.event_type IN ('brainid:event:login:uc', 'brainid:event:login:portal') AND COALESCE(primary_login.actor_auth_type, '') <> 'oidc' AND primary_login.event_status = au.event_status AND (primary_login.is_deleted IS NULL OR primary_login.is_deleted = FALSE) AND primary_login.id_ <> au.id_ AND primary_login.event_time BETWEEN au.event_time - INTERVAL '5 seconds' AND au.event_time + INTERVAL '5 seconds')) AND NOT (au.event_type IN ('brainid:event:login:uc', 'brainid:event:login:portal') AND COALESCE(au.actor_auth_type, '') <> 'oidc' AND EXISTS (SELECT 1 FROM brainid_audit mgt_login WHERE mgt_login.actor_id = au.actor_id AND mgt_login.event_type = 'brainid:event:login:mgt' AND mgt_login.event_status = au.event_status AND (mgt_login.is_deleted IS NULL OR mgt_login.is_deleted = FALSE) AND mgt_login.event_time BETWEEN au.event_time - INTERVAL '2 seconds' AND au.event_time + INTERVAL '15 seconds'))";

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum LoginRecordEventType {
    LoginUc,
    LoginMgt,
    AppSso,
}

impl LoginRecordEventType {
    pub fn from_code(code: &str) -> Option<Self> {
        match code {
            "brainid:event:login:uc" | "brainid:event:login:portal" => Some(Self::LoginUc),
            "brainid:event:login:mgt" => Some(Self::LoginMgt),
            "brainid:event:app:sso" => Some(Self::AppSso),
            _ => None,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum LoginRecordStatus {
    Success,
    Fail,
}

impl LoginRecordStatus {
    pub fn from_code(code: &str) -> Option<Self> {
        match code {
            "success" => Some(Self::Success),
            "fail" => Some(Self::Fail),
            _ => None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct LoginRecordResult {
    pub id: String,
    pub event_type: LoginRecordEventType,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_code: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_icon: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub method: Option<String>,
    pub status: LoginRecordStatus,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub user_agent: Option<UserAgent>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub geo_location: Option<GeoLocation>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub event_time: Option<String>,
}

#[derive(Debug, Clone, Default, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct LoginRecordQueryParams {
    pub current: Option<i32>,
    pub page_size: Option<i32>,
}

#[derive(Debug, Clone, PartialEq)]
pub struct LoginRecordRow {
    pub id: String,
    pub event_type: Option<String>,
    pub event_content: Option<String>,
    pub event_status: Option<String>,
    pub actor_auth_type: Option<String>,
    pub user_agent: Option<Value>,
    pub geo_location: Option<Value>,
    pub event_time: Option<NaiveDateTime>,
    pub target_app_id: Option<String>,
    pub target_app_name: Option<String>,
    pub app_name: Option<String>,
    pub app_code: Option<String>,
    pub app_icon: Option<String>,
}

#[derive(Debug, Clone, PartialEq)]
pub struct PagedLoginRecords {
    pub total: i64,
    pub rows: Vec<LoginRecordRow>,
}

#[async_trait]
pub trait LoginRecordStore: Send + Sync {
    async fn list_login_records(
        &self,
        actor_id: &str,
        offset: i64,
        limit: i64,
    ) -> Result<PagedLoginRecords, ApiError>;
}

pub struct PostgresLoginRecordStore {
    pool: PgPool,
}

impl PostgresLoginRecordStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl LoginRecordStore for PostgresLoginRecordStore {
    async fn list_login_records(
        &self,
        actor_id: &str,
        offset: i64,
        limit: i64,
    ) -> Result<PagedLoginRecords, ApiError> {
        let count_sql = format!(
            "SELECT COUNT(*)::bigint FROM brainid_audit au WHERE {LOGIN_RECORD_EVENT_FILTER}"
        );
        let total: i64 = sqlx::query_scalar(&count_sql)
            .bind(actor_id)
            .fetch_one(&self.pool)
            .await?;
        let page_sql = format!(
            "SELECT au.id_ AS id_, au.event_type AS event_type, au.event_content AS event_content, au.event_status AS event_status, au.actor_auth_type AS actor_auth_type, au.user_agent AS user_agent, au.geo_location AS geo_location, au.event_time AS event_time, app_target.target_app_id AS target_app_id, app_target.target_app_name AS target_app_name, app.name_ AS app_name, app.code_ AS app_code, app.icon_ AS app_icon FROM brainid_audit au LEFT JOIN LATERAL (SELECT elem->>'id' AS target_app_id, elem->>'name' AS target_app_name FROM jsonb_array_elements(CASE WHEN au.target_ IS NOT NULL AND jsonb_typeof(au.target_::jsonb) = 'array' THEN au.target_::jsonb ELSE '[]'::jsonb END) AS elem WHERE au.event_type = 'brainid:event:app:sso' AND elem->>'type' = 'application' LIMIT 1) app_target ON au.event_type = 'brainid:event:app:sso' LEFT JOIN brainid_app app ON au.event_type = 'brainid:event:app:sso' AND app.id_ = app_target.target_app_id WHERE {LOGIN_RECORD_EVENT_FILTER} ORDER BY au.event_time DESC, au.id_ DESC LIMIT $2 OFFSET $3"
        );
        let rows = sqlx::query(&page_sql)
            .bind(actor_id)
            .bind(limit)
            .bind(offset)
            .fetch_all(&self.pool)
            .await?;
        let rows = rows
            .iter()
            .map(login_record_row_from_pg_row)
            .collect::<Result<Vec<_>, _>>()?;
        Ok(PagedLoginRecords { total, rows })
    }
}

fn login_record_row_from_pg_row(row: &PgRow) -> Result<LoginRecordRow, sqlx::Error> {
    Ok(LoginRecordRow {
        id: row.try_get("id_")?,
        event_type: row.try_get("event_type")?,
        event_content: row.try_get("event_content")?,
        event_status: row.try_get("event_status")?,
        actor_auth_type: row.try_get("actor_auth_type")?,
        user_agent: row.try_get("user_agent")?,
        geo_location: row.try_get("geo_location")?,
        event_time: row.try_get("event_time")?,
        target_app_id: row.try_get("target_app_id")?,
        target_app_name: row.try_get("target_app_name")?,
        app_name: row.try_get("app_name")?,
        app_code: row.try_get("app_code")?,
        app_icon: row.try_get("app_icon")?,
    })
}

fn non_blank(value: Option<String>) -> Option<String> {
    value
        .map(|value| value.trim().to_string())
        .filter(|value| !value.is_empty())
}

fn auth_type_from_content(content: Option<&str>) -> Option<String> {
    let value: Value = serde_json::from_str(content?).ok()?;
    value
        .get("auth_type")
        .and_then(Value::as_str)
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
}

fn parse_json_entity<T: DeserializeOwned>(value: Option<Value>) -> Option<T> {
    match value? {
        Value::Null => None,
        Value::String(text) => serde_json::from_str(&text).ok(),
        other => serde_json::from_value(other).ok(),
    }
}

fn decode_error(message: impl Into<String>) -> ApiError {
    ApiError::from(sqlx::Error::Decode(Box::new(std::io::Error::new(
        std::io::ErrorKind::InvalidData,
        message.into(),
    ))))
}

pub fn login_record_from_row(row: LoginRecordRow) -> Result<LoginRecordResult, ApiError> {
    let event_type = LoginRecordEventType::from_code(row.event_type.as_deref().unwrap_or_default())
        .ok_or_else(|| {
            decode_error(format!(
                "unknown login record event type: {:?}",
                row.event_type
            ))
        })?;
    let status = LoginRecordStatus::from_code(row.event_status.as_deref().unwrap_or_default())
        .ok_or_else(|| {
            decode_error(format!(
                "unknown login record status: {:?}",
                row.event_status
            ))
        })?;
    let method = non_blank(row.actor_auth_type)
        .or_else(|| auth_type_from_content(row.event_content.as_deref()));
    let (app_id, app_name, app_code, app_icon) = if event_type == LoginRecordEventType::AppSso {
        let app_id = non_blank(row.target_app_id);
        let app_name = non_blank(row.app_name).or_else(|| non_blank(row.target_app_name));
        (
            app_id,
            app_name,
            non_blank(row.app_code),
            non_blank(row.app_icon),
        )
    } else {
        (None, None, None, None)
    };
    let event_time = row
        .event_time
        .and_then(|time| local_date_time_to_utc(time).ok())
        .map(|time| time.to_rfc3339_opts(SecondsFormat::Millis, true));
    Ok(LoginRecordResult {
        id: row.id,
        event_type,
        app_id,
        app_name,
        app_code,
        app_icon,
        method,
        status,
        user_agent: parse_json_entity(row.user_agent),
        geo_location: parse_json_entity(row.geo_location),
        event_time,
    })
}

pub struct LoginRecordService<'a> {
    store: &'a dyn LoginRecordStore,
}

impl<'a> LoginRecordService<'a> {
    pub fn new(store: &'a dyn LoginRecordStore) -> Self {
        Self { store }
    }

    pub async fn list_login_records(
        &self,
        user_id: &str,
        page_model: &PageModel,
    ) -> Result<Page<LoginRecordResult>, ApiError> {
        let current = page_model.current_index();
        let page_size = page_model.page_size.max(1);
        let offset = i64::from(current.max(0)) * i64::from(page_size);
        let limit = i64::from(page_size);
        let paged = self
            .store
            .list_login_records(user_id, offset, limit)
            .await?;
        let list = paged
            .rows
            .into_iter()
            .map(login_record_from_row)
            .collect::<Result<Vec<_>, _>>()?;
        let total = paged.total;
        let page_size = i64::from(page_size);
        let total_pages = if total == 0 {
            0
        } else {
            ((total + page_size - 1) / page_size) as i32
        };
        Ok(Page::new(
            list,
            Pagination::new(total, total_pages, current + 1),
        ))
    }
}

fn query_value<T>(query: Result<Query<T>, QueryRejection>) -> Result<T, Response> {
    query.map(|Query(value)| value).map_err(|rejection| {
        ApiError::rejection(rejection.status(), rejection.body_text()).into_response()
    })
}

pub async fn login_records_handler(
    State(state): State<AppState>,
    headers: HeaderMap,
    query: Result<Query<LoginRecordQueryParams>, QueryRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let query = query_value(query)?;
    let page_model = PageModel {
        current: query.current.unwrap_or(DEFAULT_CURRENT),
        page_size: query.page_size.unwrap_or(DEFAULT_PAGE_SIZE),
        ..PageModel::default()
    };
    if let Err(violations) = page_model.validate() {
        let fields: Vec<FieldViolation> = violations
            .iter()
            .map(|violation| FieldViolation::new(violation.field, violation.message_key))
            .collect();
        return Err(ApiError::Validation(fields).into_response());
    }
    let store = PostgresLoginRecordStore::new(state.pool.clone());
    let page = LoginRecordService::new(&store)
        .list_login_records(&auth.user.id, &page_model)
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::ok(page)))
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use chrono::NaiveDate;
    use serde_json::json;

    use super::*;

    fn row() -> LoginRecordRow {
        LoginRecordRow {
            id: "audit-1".to_string(),
            event_type: Some("brainid:event:login:uc".to_string()),
            event_content: Some(
                json!({"auth_type": "mail", "desc": "alice: Sign in to User Center"}).to_string(),
            ),
            event_status: Some("success".to_string()),
            actor_auth_type: Some("username_password".to_string()),
            user_agent: Some(json!({
                "deviceType": "desktop",
                "platform": "macOS",
                "platformVersion": "14",
                "browser": "Chrome",
                "browserType": "browser",
                "browserMajorVersion": "120"
            })),
            geo_location: Some(json!({
                "ip": "10.0.0.5",
                "countryCode": "CN",
                "countryName": "China",
                "provinceCode": "11",
                "provinceName": "Beijing",
                "cityCode": "1101",
                "cityName": "Beijing",
                "provider": {"provider": "default", "name": "ip2region"}
            })),
            event_time: Some(
                NaiveDate::from_ymd_opt(2026, 12, 30)
                    .unwrap()
                    .and_hms_opt(10, 0, 0)
                    .unwrap(),
            ),
            target_app_id: None,
            target_app_name: None,
            app_name: None,
            app_code: None,
            app_icon: None,
        }
    }

    #[test]
    fn maps_legacy_portal_login_rows_to_login_uc_with_camel_case_user_agent_and_geo() {
        let mut legacy = row();
        legacy.event_type = Some("brainid:event:login:portal".to_string());
        let result = login_record_from_row(legacy).unwrap();
        assert_eq!(result.event_type, LoginRecordEventType::LoginUc);
        assert_eq!(result.status, LoginRecordStatus::Success);
        assert_eq!(result.method.as_deref(), Some("username_password"));
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["eventType"], "login_uc");
        assert_eq!(value["status"], "success");
        assert_eq!(value["method"], "username_password");
        assert_eq!(value["userAgent"]["platform"], "macOS");
        assert_eq!(value["userAgent"]["browserMajorVersion"], "120");
        assert_eq!(value["geoLocation"]["countryName"], "China");
        assert_eq!(value["geoLocation"]["provinceName"], "Beijing");
        assert_eq!(value["geoLocation"]["cityName"], "Beijing");
        let expected_time = local_date_time_to_utc(row().event_time.unwrap())
            .unwrap()
            .to_rfc3339_opts(SecondsFormat::Millis, true);
        assert_eq!(value["eventTime"], expected_time);
        assert!(value.get("appId").is_none());
    }

    #[test]
    fn method_falls_back_to_event_content_auth_type() {
        let mut entry = row();
        entry.actor_auth_type = None;
        let result = login_record_from_row(entry).unwrap();
        assert_eq!(result.method.as_deref(), Some("mail"));
        let mut missing = row();
        missing.actor_auth_type = None;
        missing.event_content = Some("error: failure".to_string());
        let result = login_record_from_row(missing).unwrap();
        assert_eq!(result.method, None);
    }

    #[test]
    fn app_sso_records_resolve_application_fields_and_fall_back_to_target_name() {
        let mut entry = row();
        entry.event_type = Some("brainid:event:app:sso".to_string());
        entry.actor_auth_type = Some("oidc".to_string());
        entry.event_status = Some("fail".to_string());
        entry.target_app_id = Some("app-1".to_string());
        entry.target_app_name = Some("Target App".to_string());
        entry.app_name = None;
        entry.app_code = Some("app-one".to_string());
        entry.app_icon = Some("https://example.com/icon.png".to_string());
        let result = login_record_from_row(entry).unwrap();
        assert_eq!(result.event_type, LoginRecordEventType::AppSso);
        assert_eq!(result.status, LoginRecordStatus::Fail);
        assert_eq!(result.app_id.as_deref(), Some("app-1"));
        assert_eq!(result.app_name.as_deref(), Some("Target App"));
        assert_eq!(result.app_code.as_deref(), Some("app-one"));
        assert_eq!(
            result.app_icon.as_deref(),
            Some("https://example.com/icon.png")
        );
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["eventType"], "app_sso");
        assert_eq!(value["appName"], "Target App");
    }

    #[test]
    fn login_record_filter_keeps_sso_logins_and_deduplicates_only_paired_rows() {
        let filter = LOGIN_RECORD_EVENT_FILTER;
        assert!(filter.contains("'brainid:event:login:uc'"));
        assert!(filter.contains("'brainid:event:login:portal'"));
        assert!(filter.contains("'brainid:event:login:mgt'"));
        assert!(filter.contains("'brainid:event:app:sso'"));
        assert!(filter.contains("COALESCE(au.actor_auth_type, '') = 'oidc'"));
        assert!(filter.contains("primary_login.event_status = au.event_status"));
        assert!(filter.contains("mgt_login.event_type = 'brainid:event:login:mgt'"));
        assert!(filter.contains("mgt_login.event_status = au.event_status"));
        assert!(filter.contains("au.actor_id = $1"));
        assert!(filter.contains("(au.is_deleted IS NULL OR au.is_deleted = FALSE)"));
        assert!(!filter.contains("AND au.actor_auth_type = 'oidc')"));
    }

    struct FakeStore {
        result: PagedLoginRecords,
        queries: Mutex<Vec<(String, i64, i64)>>,
    }

    #[async_trait]
    impl LoginRecordStore for FakeStore {
        async fn list_login_records(
            &self,
            actor_id: &str,
            offset: i64,
            limit: i64,
        ) -> Result<PagedLoginRecords, ApiError> {
            self.queries
                .lock()
                .unwrap()
                .push((actor_id.to_string(), offset, limit));
            Ok(self.result.clone())
        }
    }

    #[tokio::test]
    async fn service_paginates_rows_and_preserves_total() {
        let store = FakeStore {
            result: PagedLoginRecords {
                total: 5,
                rows: vec![row()],
            },
            queries: Mutex::new(Vec::new()),
        };
        let page = LoginRecordService::new(&store)
            .list_login_records(
                "user-1",
                &PageModel {
                    current: 2,
                    page_size: 2,
                    ..PageModel::default()
                },
            )
            .await
            .unwrap();
        assert_eq!(page.list.len(), 1);
        assert_eq!(page.pagination.total, 5);
        assert_eq!(page.pagination.total_pages, 3);
        assert_eq!(page.pagination.current, 2);
        assert_eq!(
            *store.queries.lock().unwrap(),
            vec![("user-1".to_string(), 2, 2)]
        );
    }
}
