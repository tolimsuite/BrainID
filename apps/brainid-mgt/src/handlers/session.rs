use std::collections::{BTreeMap, HashMap, HashSet};

use axum::Router;
use axum::extract::{Extension, Query, State};
use axum::http::{HeaderMap, header};
use axum::response::Response;
use axum::routing::{delete, get};
use brainid_bd_token::session::{AUTH_LOGIN_TYPE, BdTokenSession, SessionFilter, SessionStore};
use brainid_core::security::client_session;
use brainid_core::security::session::StoredSession;
use brainid_core::security::session_termination::decode_principal_index_member;
use brainid_core::web::{self, API_PREFIX};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use brainid_support::util::desensitization;
use chrono::{DateTime, Local, NaiveDate, NaiveDateTime, NaiveTime, Utc};
use serde::Serialize;
use serde_json::{Map, Value};

use crate::admin_guard::{
    AdminIdentity, BRAINID_SECURITY_CONTEXT, parse_security_context, session_expired,
};
use crate::handlers::{ApiError, ApiResult};
use crate::services::wire::{empty_ok_response, ok_response, strip_nulls};
use crate::state::AppState;

pub const MGT_SESSION_NAMESPACE: &str = "brainid:mgt:session";
pub const AUTH_SESSION_NAMESPACE: &str = "brainid:auth:session";
const PRINCIPAL_NAME_INDEX_NAME: &str =
    "brainid.session.FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME";

fn decode_index_members(members: Vec<String>) -> Vec<String> {
    members
        .into_iter()
        .map(|member| decode_principal_index_member(&member))
        .collect()
}

fn parse_maybe_json(value: &Value) -> Value {
    match value {
        Value::String(text) => {
            serde_json::from_str::<Value>(text).unwrap_or_else(|_| value.clone())
        }
        other => other.clone(),
    }
}

fn optional_string(value: Option<&Value>) -> Option<String> {
    let value = value?;
    match value {
        Value::String(text) => {
            if text.is_empty() {
                None
            } else {
                Some(text.clone())
            }
        }
        _ => None,
    }
}

fn parse_local_datetime(value: &Value) -> Option<NaiveDateTime> {
    if let Some(text) = value.as_str() {
        for format in ["%Y-%m-%d %H:%M:%S", "%Y-%m-%dT%H:%M:%S"] {
            if let Ok(parsed) = NaiveDateTime::parse_from_str(text, format) {
                return Some(parsed);
            }
        }
        return DateTime::parse_from_rfc3339(text)
            .ok()
            .map(|parsed| parsed.naive_local());
    }
    let array = value.as_array()?;
    if array.len() < 6 {
        return None;
    }
    let number = |index: usize| array.get(index).and_then(Value::as_i64);
    let date = NaiveDate::from_ymd_opt(number(0)? as i32, number(1)? as u32, number(2)? as u32)?;
    let time = NaiveTime::from_hms_opt(number(3)? as u32, number(4)? as u32, number(5)? as u32)?;
    Some(NaiveDateTime::new(date, time))
}

fn format_datetime(value: NaiveDateTime) -> String {
    value.format("%Y-%m-%d %H:%M:%S").to_string()
}

struct ParsedSession {
    id: Option<String>,
    username: Option<String>,
    user_type: Option<String>,
    auth_type: Option<String>,
    login_time: Option<NaiveDateTime>,
    last_request: Option<NaiveDateTime>,
    geo_location: Option<Value>,
    user_agent: Option<Value>,
}

fn parse_stored_session(entries: &HashMap<String, String>) -> Option<ParsedSession> {
    let context = parse_security_context(entries)?;
    let authentication = parse_maybe_json(context.get("authentication")?);
    let principal = parse_maybe_json(authentication.get("principal")?);
    let id = optional_string(principal.get("id"));
    let username = optional_string(principal.get("username"));
    let user_type = match principal.get("userType") {
        Some(Value::String(value)) => Some(value.clone()),
        Some(Value::Object(object)) => optional_string(object.get("type")),
        _ => None,
    };
    let details = authentication
        .get("details")
        .map(parse_maybe_json)
        .unwrap_or(Value::Null);
    if details.is_null() {
        return None;
    }
    let auth_type = match details.get("authenticationProvider") {
        Some(Value::String(value)) => Some(value.clone()),
        Some(Value::Object(object)) => optional_string(object.get("type")),
        _ => None,
    };
    let login_time = details
        .get("authenticationTime")
        .and_then(parse_local_datetime);
    let last_request = entries
        .get("lastAccessedTime")
        .and_then(|value| value.trim().trim_matches('"').parse::<i64>().ok())
        .or_else(|| {
            entries
                .get("lastAccessedTime")
                .and_then(|value| serde_json::from_str::<i64>(value).ok())
        })
        .and_then(DateTime::from_timestamp_millis)
        .map(|value| value.with_timezone(&Local).naive_local());
    let geo_location = details.get("geoLocation").map(parse_maybe_json);
    let user_agent = details.get("userAgent").map(parse_maybe_json);
    Some(ParsedSession {
        id,
        username,
        user_type,
        auth_type,
        login_time,
        last_request,
        geo_location,
        user_agent,
    })
}

fn session_cookie_id(headers: &HeaderMap) -> Option<String> {
    let cookie = headers
        .get(header::COOKIE)
        .and_then(|value| value.to_str().ok())?;
    let encoded = web::cookie_value(cookie, web::SESSION_COOKIE_NAME)?;
    web::parse_session_cookie(&encoded)
}

async fn scan_session_ids(redis: &mut redis::aio::ConnectionManager) -> ApiResult<Vec<String>> {
    let mut ids = client_session::scan_service_session_ids(redis, "mgt")
        .await
        .map_err(|error| {
            tracing::error!(%error, "{}", Messages::get0("log.mgt.session.scan_failed"));
            ApiError::from(error)
        })?;
    let prefix = format!("{MGT_SESSION_NAMESPACE}:sessions:");
    let mut cursor: String = "0".to_string();
    loop {
        let (next, keys): (String, Vec<String>) = redis::cmd("SCAN")
            .arg(&cursor)
            .arg("MATCH")
            .arg(format!("{prefix}*"))
            .arg("COUNT")
            .arg(500)
            .query_async(redis)
            .await
            .map_err(|error| {
                tracing::error!(%error, "{}", Messages::get0("log.mgt.session.scan_failed"));
                ApiError(brainid_support::exception::BrainIdException::new(
                    Messages::get0("error.mgt.common.operation_failed"),
                ))
            })?;
        for key in keys {
            if let Some(id) = key.strip_prefix(&prefix)
                && !id.is_empty()
                && !ids.iter().any(|existing| existing == id)
            {
                ids.push(id.to_string());
            }
        }
        if next == "0" {
            break;
        }
        cursor = next;
    }
    Ok(ids)
}

fn session_entries_from_stored(session: &StoredSession) -> HashMap<String, String> {
    let mut entries = HashMap::new();
    entries.insert(
        "lastAccessedTime".to_string(),
        session.last_accessed_time.timestamp_millis().to_string(),
    );
    entries.insert(
        "maxInactiveInterval".to_string(),
        session.max_inactive_interval_seconds.to_string(),
    );
    for (name, value) in &session.attributes {
        entries.insert(format!("sessionAttr:{name}"), value.to_string());
    }
    entries
}

async fn load_session_entries(
    state: &AppState,
    session_id: &str,
) -> Option<HashMap<String, String>> {
    let session = state
        .oidc_client
        .store
        .load_session(session_id)
        .await
        .ok()
        .flatten()?;
    Some(session_entries_from_stored(&session))
}

fn query_value(query: &HashMap<String, String>, name: &str) -> Option<String> {
    query
        .get(name)
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .map(str::to_string)
}

fn session_filter_from_query(query: &HashMap<String, String>) -> SessionFilter {
    SessionFilter {
        username: query_value(query, "username"),
        user_id: query_value(query, "userId"),
        user_type: query_value(query, "userType"),
        app_code: query_value(query, "appCode"),
        login_type: query_value(query, "loginType"),
        device_id: query_value(query, "deviceId"),
    }
}

fn format_utc_datetime(value: DateTime<Utc>) -> String {
    format_datetime(value.with_timezone(&Local).naive_local())
}

fn session_to_object(session: &BdTokenSession) -> Map<String, Value> {
    let mut object = Map::new();
    object.insert("id".to_string(), Value::String(session.user_id.clone()));
    object.insert("userId".to_string(), Value::String(session.user_id.clone()));
    object.insert(
        "sessionId".to_string(),
        Value::String(session.session_id.clone()),
    );
    object.insert(
        "loginType".to_string(),
        Value::String(session.login_type.clone()),
    );
    if let Some(username) = &session.username {
        object.insert("username".to_string(), Value::String(username.clone()));
    }
    if let Some(app_code) = &session.app_code {
        object.insert("appCode".to_string(), Value::String(app_code.clone()));
    }
    if let Some(device_id) = &session.device_id {
        object.insert("deviceId".to_string(), Value::String(device_id.clone()));
    }
    if let Some(user_type) = &session.user_type {
        object.insert("userType".to_string(), Value::String(user_type.clone()));
    }
    if let Some(auth_type) = &session.auth_type {
        object.insert("authType".to_string(), Value::String(auth_type.clone()));
    }
    if let Some(value) = &session.geo_location {
        object.insert("geoLocation".to_string(), value.clone());
    }
    if let Some(value) = &session.user_agent {
        object.insert("userAgent".to_string(), value.clone());
    }
    object.insert(
        "loginTime".to_string(),
        Value::String(format_utc_datetime(session.login_time)),
    );
    object.insert(
        "lastRequest".to_string(),
        Value::String(format_utc_datetime(session.last_accessed_time)),
    );
    object
}

fn enrich_session_object(object: &mut Map<String, Value>, session: &BdTokenSession) {
    let mut fill = |key: &str, value: Option<Value>| {
        if let Some(value) = value
            && !value.is_null()
            && object.get(key).is_none_or(Value::is_null)
        {
            object.insert(key.to_string(), value);
        }
    };
    fill("userId", Some(Value::String(session.user_id.clone())));
    fill("appCode", session.app_code.clone().map(Value::String));
    fill("loginType", Some(Value::String(session.login_type.clone())));
    fill("deviceId", session.device_id.clone().map(Value::String));
    fill("username", session.username.clone().map(Value::String));
    fill("userType", session.user_type.clone().map(Value::String));
    fill("authType", session.auth_type.clone().map(Value::String));
    fill("geoLocation", session.geo_location.clone());
    fill("userAgent", session.user_agent.clone());
    fill(
        "loginTime",
        Some(Value::String(format_utc_datetime(session.login_time))),
    );
    fill(
        "lastRequest",
        Some(Value::String(format_utc_datetime(
            session.last_accessed_time,
        ))),
    );
    if object.get("id").is_none_or(Value::is_null) {
        object.insert("id".to_string(), Value::String(session.user_id.clone()));
    }
}

fn bd_token_scan_error(error: impl std::fmt::Display) -> ApiError {
    tracing::error!(%error, "{}", Messages::get0("log.mgt.session.scan_failed"));
    ApiError(BrainIdException::new(Messages::get0(
        "error.mgt.common.operation_failed",
    )))
}

#[derive(Debug, Clone, PartialEq, Eq, Hash)]
enum SessionRowGroupKey {
    User(String),
    Session(String),
}

fn row_string<'a>(object: &'a Map<String, Value>, key: &str) -> Option<&'a str> {
    object
        .get(key)
        .and_then(Value::as_str)
        .map(str::trim)
        .filter(|value| !value.is_empty())
}

fn row_datetime(object: &Map<String, Value>, key: &str) -> Option<NaiveDateTime> {
    object.get(key).and_then(parse_local_datetime)
}

fn session_row_group_key(object: &Map<String, Value>) -> Option<SessionRowGroupKey> {
    let user_id = row_string(object, "userId").or_else(|| row_string(object, "id"));
    if let Some(user_id) = user_id {
        return Some(SessionRowGroupKey::User(user_id.to_string()));
    }
    row_string(object, "sessionId")
        .map(|session_id| SessionRowGroupKey::Session(session_id.to_string()))
}

fn primary_session_index(rows: &[Map<String, Value>]) -> usize {
    rows.iter()
        .enumerate()
        .min_by_key(|(index, row)| {
            let auth_rank = if row_string(row, "loginType") == Some(AUTH_LOGIN_TYPE) {
                0u8
            } else if row_string(row, "appCode") == Some("auth") {
                1u8
            } else {
                2u8
            };
            let last_request = row_datetime(row, "lastRequest")
                .map(|value| value.and_utc().timestamp_millis())
                .unwrap_or(i64::MIN);
            (auth_rank, std::cmp::Reverse(last_request), *index)
        })
        .map(|(index, _)| index)
        .unwrap_or(0)
}

fn session_preference_order(rows: &[Map<String, Value>], primary_index: usize) -> Vec<usize> {
    let mut order = Vec::with_capacity(rows.len());
    order.push(primary_index);
    let mut remaining: Vec<usize> = (0..rows.len())
        .filter(|index| *index != primary_index)
        .collect();
    remaining.sort_by_key(|index| {
        let last_request = row_datetime(&rows[*index], "lastRequest")
            .map(|value| value.and_utc().timestamp_millis())
            .unwrap_or(i64::MIN);
        (std::cmp::Reverse(last_request), *index)
    });
    order.extend(remaining);
    order
}

fn first_row_string(rows: &[Map<String, Value>], order: &[usize], key: &str) -> Option<String> {
    order
        .iter()
        .find_map(|index| row_string(&rows[*index], key).map(str::to_string))
}

fn value_is_present(value: &Value) -> bool {
    match value {
        Value::Null => false,
        Value::String(text) => !text.trim().is_empty(),
        _ => true,
    }
}

fn first_row_value(rows: &[Map<String, Value>], order: &[usize], key: &str) -> Option<Value> {
    order.iter().find_map(|index| {
        rows[*index]
            .get(key)
            .filter(|value| value_is_present(value))
            .cloned()
    })
}

fn merged_timestamp(rows: &[Map<String, Value>], key: &str, earliest: bool) -> Option<String> {
    let mut selected: Option<NaiveDateTime> = None;
    let mut fallback = None;
    for row in rows {
        let Some(value) = row.get(key) else {
            continue;
        };
        match parse_local_datetime(value) {
            Some(parsed) => {
                selected = Some(match selected {
                    Some(current) if earliest => current.min(parsed),
                    Some(current) => current.max(parsed),
                    None => parsed,
                });
            }
            None => {
                if let Some(text) = row_string(row, key)
                    && fallback.is_none()
                {
                    fallback = Some(text.to_string());
                }
            }
        }
    }
    selected.map(format_datetime).or(fallback)
}

fn merge_session_group(rows: Vec<Map<String, Value>>) -> Map<String, Value> {
    let primary_index = primary_session_index(&rows);
    let order = session_preference_order(&rows, primary_index);
    let mut merged = rows[primary_index].clone();
    let contains_current = rows
        .iter()
        .any(|row| row.get("current").and_then(Value::as_bool) == Some(true));
    if contains_current {
        merged.insert("current".to_string(), Value::Bool(true));
    } else {
        merged.remove("current");
    }

    let mut session_ids = Vec::new();
    if let Some(session_id) = row_string(&rows[primary_index], "sessionId") {
        session_ids.push(session_id.to_string());
    }
    for (index, row) in rows.iter().enumerate() {
        if index == primary_index {
            continue;
        }
        if let Some(session_id) = row_string(row, "sessionId")
            && !session_ids
                .iter()
                .any(|existing| existing.as_str() == session_id)
        {
            session_ids.push(session_id.to_string());
        }
    }
    if let Some(session_id) = first_row_string(&rows, &order, "sessionId") {
        merged.insert("sessionId".to_string(), Value::String(session_id));
    } else {
        merged.remove("sessionId");
    }
    merged.insert(
        "sessionIds".to_string(),
        Value::Array(session_ids.into_iter().map(Value::String).collect()),
    );

    let mut app_codes: Vec<String> = rows
        .iter()
        .filter_map(|row| row_string(row, "appCode"))
        .map(str::to_string)
        .collect();
    app_codes.sort();
    app_codes.dedup();
    if let Some(app_code) = first_row_string(&rows, &order, "appCode") {
        merged.insert("appCode".to_string(), Value::String(app_code));
    } else {
        merged.remove("appCode");
    }
    merged.insert(
        "appCodes".to_string(),
        Value::Array(app_codes.into_iter().map(Value::String).collect()),
    );

    let mut login_types: Vec<String> = rows
        .iter()
        .filter_map(|row| row_string(row, "loginType"))
        .map(str::to_string)
        .collect();
    login_types.sort();
    login_types.dedup();
    if let Some(login_type) = first_row_string(&rows, &order, "loginType") {
        merged.insert("loginType".to_string(), Value::String(login_type));
    } else {
        merged.remove("loginType");
    }
    merged.insert(
        "loginTypes".to_string(),
        Value::Array(login_types.into_iter().map(Value::String).collect()),
    );

    let mut device_ids: Vec<String> = rows
        .iter()
        .filter_map(|row| row_string(row, "deviceId"))
        .map(str::to_string)
        .collect();
    device_ids.sort();
    device_ids.dedup();
    if device_ids.is_empty() {
        merged.remove("deviceIds");
    } else {
        merged.insert(
            "deviceIds".to_string(),
            Value::Array(device_ids.into_iter().map(Value::String).collect()),
        );
    }
    for key in ["id", "userId", "username", "userType", "deviceId"] {
        if let Some(value) = first_row_string(&rows, &order, key) {
            merged.insert(key.to_string(), Value::String(value));
        } else {
            merged.remove(key);
        }
    }
    for (key, earliest) in [("loginTime", true), ("lastRequest", false)] {
        if let Some(value) = merged_timestamp(&rows, key, earliest) {
            merged.insert(key.to_string(), Value::String(value));
        } else {
            merged.remove(key);
        }
    }
    for key in ["geoLocation", "userAgent", "authType"] {
        if let Some(value) = first_row_value(&rows, &order, key) {
            merged.insert(key.to_string(), value);
        } else {
            merged.remove(key);
        }
    }
    merged
}

fn group_session_rows(rows: Vec<Map<String, Value>>) -> Vec<Map<String, Value>> {
    let mut groups: Vec<Vec<Map<String, Value>>> = Vec::new();
    let mut index_by_key: HashMap<SessionRowGroupKey, usize> = HashMap::new();
    for row in rows {
        if let Some(key) = session_row_group_key(&row) {
            if let Some(&index) = index_by_key.get(&key) {
                groups[index].push(row);
                continue;
            }
            index_by_key.insert(key, groups.len());
        }
        groups.push(vec![row]);
    }
    groups.into_iter().map(merge_session_group).collect()
}

fn mark_current_admin_session(
    object: &mut Map<String, Value>,
    session_id: &str,
    current_session: Option<&str>,
) {
    if current_session.is_some_and(|current| current == session_id) {
        object.insert("current".to_string(), Value::Bool(true));
    }
}

async fn session_list(
    State(state): State<AppState>,
    headers: HeaderMap,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let current_session = session_cookie_id(&headers);
    let filter = session_filter_from_query(&query);
    let token_store = SessionStore::from_redis(state.redis.clone());
    let token_sessions = token_store
        .list_active_sessions(&filter)
        .await
        .map_err(bd_token_scan_error)?;
    let mut redis = state.redis.clone();
    let session_ids = match filter.username.as_deref() {
        Some(username) => {
            client_session::load_session_ids_for_username(&mut redis, username, "mgt")
                .await
                .map_err(|error| {
                    tracing::error!(%error, "{}", Messages::get0("log.mgt.session.scan_failed"));
                    ApiError::from(error)
                })?
        }
        None => scan_session_ids(&mut redis).await?,
    };
    let now = Utc::now().timestamp_millis();
    let mut results: Vec<Map<String, Value>> = Vec::new();
    let mut index_by_session: HashMap<String, usize> = HashMap::new();
    let legacy_filters_present = filter.user_id.is_some()
        || filter.app_code.is_some()
        || filter.login_type.is_some()
        || filter.device_id.is_some();
    if !legacy_filters_present {
        for session_id in session_ids {
            let Some(entries) = load_session_entries(&state, &session_id).await else {
                continue;
            };
            if session_expired(&entries, now) {
                continue;
            }
            let Some(parsed) = parse_stored_session(&entries) else {
                continue;
            };
            if let Some(filter_user_type) = &filter.user_type
                && parsed.user_type.as_deref() != Some(filter_user_type.as_str())
            {
                continue;
            }
            let mut object = Map::new();
            if let Some(id) = parsed.id {
                object.insert("id".to_string(), Value::String(id));
            }
            if let Some(username) = parsed.username {
                object.insert("username".to_string(), Value::String(username));
            }
            if let Some(value) = parsed.geo_location {
                object.insert("geoLocation".to_string(), value);
            }
            if let Some(value) = parsed.user_agent {
                object.insert("userAgent".to_string(), value);
            }
            if let Some(value) = parsed.auth_type {
                object.insert("authType".to_string(), Value::String(value));
            }
            if let Some(value) = parsed.user_type {
                object.insert("userType".to_string(), Value::String(value));
            }
            if let Some(value) = parsed.login_time {
                object.insert(
                    "loginTime".to_string(),
                    Value::String(format_datetime(value)),
                );
            }
            if let Some(value) = parsed.last_request {
                object.insert(
                    "lastRequest".to_string(),
                    Value::String(format_datetime(value)),
                );
            }
            object.insert("sessionId".to_string(), Value::String(session_id.clone()));
            mark_current_admin_session(&mut object, &session_id, current_session.as_deref());
            index_by_session.insert(session_id, results.len());
            results.push(object);
        }
    }
    for token_session in token_sessions {
        if let Some(&index) = index_by_session.get(&token_session.session_id) {
            enrich_session_object(&mut results[index], &token_session);
            mark_current_admin_session(
                &mut results[index],
                &token_session.session_id,
                current_session.as_deref(),
            );
            continue;
        }
        let mut object = session_to_object(&token_session);
        mark_current_admin_session(
            &mut object,
            &token_session.session_id,
            current_session.as_deref(),
        );
        index_by_session.insert(token_session.session_id.clone(), results.len());
        results.push(object);
    }
    let results: Vec<Value> = group_session_rows(results)
        .into_iter()
        .map(Value::Object)
        .collect();
    Ok(ok_response(results))
}

async fn session_remove(
    State(state): State<AppState>,
    headers: HeaderMap,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let raw = query
        .get("sessionIds")
        .map(String::as_str)
        .unwrap_or_default();
    if raw.trim().is_empty() {
        let body = ApiRestResult::<Value>::err_message(
            Messages::get0("error.mgt.session.id_required"),
            "400",
        );
        let value = serde_json::to_value(body).unwrap_or(Value::Null);
        return Ok(web::json_response(&strip_nulls(value)));
    }
    let current_session = session_cookie_id(&headers);
    let mut redis = state.redis.clone();
    let token_store = SessionStore::from_redis(state.redis.clone());
    let protected = crate::session_termination::current_session_protection(
        &state,
        &token_store,
        current_session.as_deref(),
    )
    .await?;
    let mut revoked: HashSet<String> = HashSet::new();
    let mut legacy_usernames: HashSet<String> = HashSet::new();
    for raw_id in raw.split(',') {
        let session_id = raw_id.trim();
        if session_id.is_empty() || protected.contains(session_id) {
            continue;
        }
        let terminated = crate::session_termination::terminate_bd_token_session(
            &state,
            &token_store,
            session_id,
            &protected,
        )
        .await?;
        if !terminated.is_empty() {
            revoked.extend(terminated);
            continue;
        }
        if let Some(entries) = load_session_entries(&state, session_id).await {
            let username = parse_stored_session(&entries)
                .and_then(|parsed| parsed.username)
                .unwrap_or_default();
            if !username.is_empty() {
                legacy_usernames.insert(username.clone());
            }
            client_session::delete_session(&mut redis, session_id, &username).await?;
            revoked.insert(session_id.to_string());
        }
    }
    for username in &legacy_usernames {
        let mgt_ids =
            client_session::load_session_ids_for_username(&mut redis, username, "mgt").await?;
        for id in mgt_ids {
            if current_session.as_deref() == Some(id.as_str()) {
                continue;
            }
            client_session::delete_session(&mut redis, &id, username).await?;
            revoked.insert(id);
        }
        let key = format!("{AUTH_SESSION_NAMESPACE}:index:{PRINCIPAL_NAME_INDEX_NAME}:{username}");
        let ids: Vec<String> = redis::cmd("SMEMBERS")
            .arg(&key)
            .query_async(&mut redis)
            .await
            .unwrap_or_default();
        for id in decode_index_members(ids) {
            if current_session.as_deref() == Some(id.as_str()) {
                continue;
            }
            let _: i64 = redis::cmd("DEL")
                .arg(format!("{AUTH_SESSION_NAMESPACE}:sessions:{id}"))
                .query_async(&mut redis)
                .await
                .unwrap_or(0);
            revoked.insert(id);
        }
    }
    for username in &legacy_usernames {
        let token_session_ids = crate::session_termination::revoke_auth_token_sessions(
            &state.pool,
            &state.redis,
            username,
            None,
            &HashSet::new(),
            &protected,
        )
        .await?;
        revoked.extend(token_session_ids);
        let uc_ids =
            crate::session_termination::revoke_uc_token_sessions(&state.redis, username).await?;
        revoked.extend(uc_ids);
    }
    let revoked: Vec<String> = revoked.into_iter().collect();
    crate::session_termination::notify_and_enqueue_revoked_sessions(&state, &revoked).await;
    Ok(empty_ok_response())
}

async fn session_remove_by_device(
    State(state): State<AppState>,
    headers: HeaderMap,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let device_ids = query_value(&query, "deviceId")
        .or_else(|| query_value(&query, "deviceIds"))
        .ok_or_else(|| {
            ApiError(BrainIdException::with_status(
                Messages::get0("error.mgt.session.device_id_required"),
                400,
            ))
        })?;
    let user_id = match query_value(&query, "userId") {
        Some(value) => value,
        None => {
            let Some(username) = query_value(&query, "username") else {
                return Err(ApiError(BrainIdException::with_status(
                    Messages::get0("error.mgt.session.user_id_required"),
                    400,
                )));
            };
            let user_id: Option<String> = sqlx::query_scalar(
                "SELECT id_ FROM brainid_user WHERE username_ = $1 AND COALESCE(is_deleted, false) = false LIMIT 1",
            )
            .bind(username)
            .fetch_optional(&state.pool)
            .await?;
            user_id.ok_or_else(|| {
                ApiError(BrainIdException::with_status(
                    Messages::get0("error.mgt.user.not_found"),
                    404,
                ))
            })?
        }
    };
    let current_session = session_cookie_id(&headers);
    let token_store = SessionStore::from_redis(state.redis.clone());
    let protected = crate::session_termination::current_session_protection(
        &state,
        &token_store,
        current_session.as_deref(),
    )
    .await?;
    let mut revoked = Vec::new();
    for raw_device in device_ids.split(',') {
        let device_id = raw_device.trim();
        if device_id.is_empty() {
            continue;
        }
        let ids = crate::session_termination::terminate_bd_token_device_sessions(
            &token_store,
            &user_id,
            device_id,
            &protected,
        )
        .await?;
        revoked.extend(ids);
    }
    crate::session_termination::notify_and_enqueue_revoked_sessions(&state, &revoked).await;
    Ok(empty_ok_response())
}

struct RemoveAllTarget {
    user_id: String,
    username: Option<String>,
}

async fn resolve_remove_all_target(
    pool: &sqlx::PgPool,
    user_id: Option<String>,
    username: Option<String>,
) -> ApiResult<RemoveAllTarget> {
    match (user_id, username) {
        (None, None) => Err(ApiError(BrainIdException::with_status(
            Messages::get0("error.mgt.session.user_id_required"),
            400,
        ))),
        (user_id, Some(username)) => {
            let row: Option<(String, String)> = sqlx::query_as(
                "SELECT id_, username_ FROM brainid_user WHERE username_ = $1 ORDER BY CASE WHEN COALESCE(is_deleted, false) = false THEN 0 ELSE 1 END, create_time DESC LIMIT 1",
            )
            .bind(&username)
            .fetch_optional(pool)
            .await?;
            let Some((resolved_id, resolved_username)) = row else {
                return Err(ApiError(BrainIdException::with_status(
                    Messages::get0("error.mgt.user.not_found"),
                    404,
                )));
            };
            Ok(RemoveAllTarget {
                user_id: user_id.unwrap_or(resolved_id),
                username: Some(resolved_username),
            })
        }
        (Some(user_id), None) => {
            let username: Option<String> = sqlx::query_scalar::<_, Option<String>>(
                "SELECT username_ FROM brainid_user WHERE id_ = $1 ORDER BY CASE WHEN COALESCE(is_deleted, false) = false THEN 0 ELSE 1 END, create_time DESC LIMIT 1",
            )
            .bind(&user_id)
            .fetch_optional(pool)
            .await?
            .flatten();
            Ok(RemoveAllTarget { user_id, username })
        }
    }
}

async fn session_remove_all(
    State(state): State<AppState>,
    headers: HeaderMap,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let target = resolve_remove_all_target(
        &state.pool,
        query_value(&query, "userId"),
        query_value(&query, "username"),
    )
    .await?;
    let current_session = session_cookie_id(&headers);
    let token_store = SessionStore::from_redis(state.redis.clone());
    let protected = crate::session_termination::current_session_protection(
        &state,
        &token_store,
        current_session.as_deref(),
    )
    .await?;
    let mut revoked = crate::session_termination::terminate_bd_token_sessions_for_user(
        &token_store,
        &target.user_id,
        &protected,
    )
    .await?;
    if let Some(username) = target.username.as_deref() {
        revoked.extend(
            crate::session_termination::terminate_legacy_mgt_sessions_except(
                &state,
                username,
                current_session.as_deref(),
            )
            .await?,
        );
    }
    crate::session_termination::notify_and_enqueue_revoked_sessions(&state, &revoked).await;
    Ok(empty_ok_response())
}

pub fn open_api_router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/session/current_user"),
            get(current_user),
        )
        .route(
            &format!("{API_PREFIX}/session/remove_by_device"),
            delete(session_remove_by_device),
        )
        .route(
            &format!("{API_PREFIX}/session/remove_all"),
            delete(session_remove_all),
        )
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/session/current_user"),
            get(current_user),
        )
        .route(&format!("{API_PREFIX}/session/list"), get(session_list))
        .route(
            &format!("{API_PREFIX}/session/remove"),
            delete(session_remove),
        )
        .route(
            &format!("{API_PREFIX}/session/remove_by_device"),
            delete(session_remove_by_device),
        )
        .route(
            &format!("{API_PREFIX}/session/remove_all"),
            delete(session_remove_all),
        )
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
struct CurrentStatusResult {
    authenticated: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    status: Option<&'static str>,
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
struct CurrentUserResult {
    account_id: String,
    username: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    full_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    nick_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    avatar: Option<String>,
    email: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    phone: Option<String>,
}

fn session_authentication_status(
    attributes: &BTreeMap<String, Value>,
) -> (bool, Option<&'static str>) {
    let Some(context) = attributes.get(BRAINID_SECURITY_CONTEXT) else {
        return (false, None);
    };
    let context = match context {
        Value::String(text) => serde_json::from_str::<Value>(text).ok(),
        other => Some(other.clone()),
    };
    let Some(context) = context else {
        return (false, None);
    };
    let Some(authentication) = context.get("authentication") else {
        return (false, None);
    };
    let authentication = match authentication {
        Value::String(text) => serde_json::from_str::<Value>(text).ok(),
        other => Some(other.clone()),
    };
    let Some(authentication) = authentication else {
        return (false, None);
    };
    let authenticated = authentication
        .get("authenticated")
        .and_then(Value::as_bool)
        .unwrap_or(false);
    let need_change_password = authentication
        .get("principal")
        .and_then(|principal| principal.get("needChangePassword"))
        .and_then(Value::as_bool);
    let status =
        (authenticated && need_change_password == Some(true)).then_some("require_reset_password");
    (authenticated, status)
}

pub async fn current_status(
    State(state): State<AppState>,
    headers: HeaderMap,
) -> ApiResult<Response> {
    let Some(session_id) = crate::admin_guard::cookies_session_id(&headers) else {
        return Ok(web::json_response(&ApiRestResult::ok(
            CurrentStatusResult {
                authenticated: false,
                status: None,
            },
        )));
    };
    let session = state
        .oidc_client
        .store
        .load_session(&session_id)
        .await
        .map_err(|error| {
            tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.mgt.session.status_read_failed"));
            ApiError(brainid_support::exception::BrainIdException::new(
                Messages::get0("error.mgt.common.operation_failed"),
            ))
        })?;
    let (authenticated, status) = session
        .as_ref()
        .map(|session| session_authentication_status(&session.attributes))
        .unwrap_or((false, None));
    Ok(web::json_response(&ApiRestResult::ok(
        CurrentStatusResult {
            authenticated,
            status,
        },
    )))
}

async fn current_user(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
) -> ApiResult<Response> {
    let Some(user_id) = identity.user_id.as_deref() else {
        return Err(ApiError(brainid_support::exception::BrainIdException::new(
            Messages::get0("error.mgt.user.not_found"),
        )));
    };
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        crate::handlers::db::USER_COLUMNS
    ))
    .bind(user_id)
    .fetch_optional(&state.pool)
    .await?;
    let Some(row) = row else {
        return Err(ApiError(brainid_support::exception::BrainIdException::new(
            Messages::get0("error.mgt.user.not_found"),
        )));
    };
    let user = crate::handlers::db::user_from_row(&row)?;
    let result = CurrentUserResult {
        account_id: user.base.id.clone().unwrap_or_default(),
        username: user.username.clone().unwrap_or_default(),
        full_name: user.full_name.clone(),
        nick_name: user.nick_name.clone(),
        avatar: user.avatar.clone(),
        email: user
            .email
            .as_deref()
            .map(desensitization::email_encrypt)
            .unwrap_or_default(),
        phone: user.phone.as_deref().map(desensitization::phone_encrypt),
    };
    Ok(ok_response(result))
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::admin_guard::BRAINID_SECURITY_CONTEXT;

    #[test]
    fn extracts_principal_and_details_from_security_context() {
        let mut entries = HashMap::new();
        entries.insert(
            format!("sessionAttr:{BRAINID_SECURITY_CONTEXT}"),
            serde_json::json!({
                "authentication": {
                    "principal": {
                        "id": "u1",
                        "username": "alice",
                        "userType": {"type": "user", "name": "User"}
                    },
                    "details": {
                        "authenticationProvider": {"type": "username_password"},
                        "authenticationTime": "2026-12-22T10:30:15",
                        "userAgent": {"browser": "Chrome"},
                        "geoLocation": {"ip": "127.0.0.1"}
                    }
                }
            })
            .to_string(),
        );
        entries.insert("lastAccessedTime".to_string(), "1700000000000".to_string());
        entries.insert("maxInactiveInterval".to_string(), "1800".to_string());
        let parsed = parse_stored_session(&entries).expect("session parses");
        assert_eq!(parsed.id.as_deref(), Some("u1"));
        assert_eq!(parsed.username.as_deref(), Some("alice"));
        assert_eq!(parsed.user_type.as_deref(), Some("user"));
        assert_eq!(parsed.auth_type.as_deref(), Some("username_password"));
        assert!(parsed.login_time.is_some());
        assert!(parsed.user_agent.is_some());
    }

    #[test]
    fn parses_array_and_string_datetimes() {
        assert_eq!(
            parse_local_datetime(&serde_json::json!([2026, 12, 22, 10, 30, 15])),
            Some(
                NaiveDate::from_ymd_opt(2026, 12, 22)
                    .unwrap()
                    .and_hms_opt(10, 30, 15)
                    .unwrap()
            )
        );
        assert!(parse_local_datetime(&serde_json::json!("2026-12-22 10:30:15")).is_some());
    }

    #[test]
    fn decodes_json_encoded_principal_index_members() {
        let members = vec!["\"session-1\"".to_string(), "session-2".to_string()];
        assert_eq!(
            decode_index_members(members),
            vec!["session-1".to_string(), "session-2".to_string()]
        );
    }

    #[test]
    fn current_status_reads_admin_authentication_and_reset_flag() {
        let mut attributes = BTreeMap::new();
        assert_eq!(session_authentication_status(&attributes), (false, None));
        attributes.insert(
            BRAINID_SECURITY_CONTEXT.to_string(),
            serde_json::json!({
                "authentication": {
                    "authenticated": true,
                    "principal": {"needChangePassword": false}
                }
            }),
        );
        assert_eq!(session_authentication_status(&attributes), (true, None));
        attributes.insert(
            BRAINID_SECURITY_CONTEXT.to_string(),
            serde_json::json!({
                "authentication": {
                    "authenticated": true,
                    "principal": {"needChangePassword": true}
                }
            }),
        );
        assert_eq!(
            session_authentication_status(&attributes),
            (true, Some("require_reset_password"))
        );
    }

    fn token_session_at(
        session_id: &str,
        login_type: &str,
        app_code: Option<&str>,
        device_id: Option<&str>,
        login_time_ms: i64,
        last_accessed_ms: i64,
    ) -> BdTokenSession {
        BdTokenSession {
            session_id: session_id.to_string(),
            user_id: "user-1".to_string(),
            username: Some("alice".to_string()),
            app_code: app_code.map(str::to_string),
            login_type: login_type.to_string(),
            device_id: device_id.map(str::to_string),
            user_type: Some("admin".to_string()),
            login_time: DateTime::from_timestamp_millis(login_time_ms).unwrap(),
            last_accessed_time: DateTime::from_timestamp_millis(last_accessed_ms).unwrap(),
            geo_location: Some(serde_json::json!({"ip": "127.0.0.1"})),
            user_agent: Some(serde_json::json!({"browser": "Chrome"})),
            auth_type: Some("oidc".to_string()),
        }
    }

    fn token_session(
        session_id: &str,
        login_type: &str,
        app_code: Option<&str>,
        device_id: Option<&str>,
    ) -> BdTokenSession {
        token_session_at(
            session_id,
            login_type,
            app_code,
            device_id,
            1_700_000_000_000,
            1_700_000_001_000,
        )
    }

    #[test]
    fn parses_session_list_filters_from_query() {
        let query = HashMap::from([
            ("username".to_string(), " alice ".to_string()),
            ("userType".to_string(), "admin".to_string()),
            ("appCode".to_string(), "mgt".to_string()),
            ("loginType".to_string(), "sso_client".to_string()),
            ("deviceId".to_string(), "device-1".to_string()),
            ("ignored".to_string(), "value".to_string()),
        ]);
        let filter = session_filter_from_query(&query);
        assert_eq!(filter.username.as_deref(), Some("alice"));
        assert_eq!(filter.user_type.as_deref(), Some("admin"));
        assert_eq!(filter.app_code.as_deref(), Some("mgt"));
        assert_eq!(filter.login_type.as_deref(), Some("sso_client"));
        assert_eq!(filter.device_id.as_deref(), Some("device-1"));
        assert!(filter.user_id.is_none());
    }

    #[test]
    fn session_object_exposes_bd_token_identity_and_metadata() {
        let session = token_session(
            "session-1",
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
            Some("mgt"),
            Some("device-1"),
        );
        let value = Value::Object(session_to_object(&session));
        assert_eq!(value["sessionId"], "session-1");
        assert_eq!(value["id"], "user-1");
        assert_eq!(value["userId"], "user-1");
        assert_eq!(value["username"], "alice");
        assert_eq!(value["appCode"], "mgt");
        assert_eq!(value["loginType"], "sso_client");
        assert_eq!(value["deviceId"], "device-1");
        assert_eq!(value["userType"], "admin");
        assert_eq!(value["authType"], "oidc");
        assert_eq!(value["geoLocation"]["ip"], "127.0.0.1");
        assert_eq!(value["userAgent"]["browser"], "Chrome");
        assert!(value["loginTime"].as_str().is_some());
        assert!(value["lastRequest"].as_str().is_some());
    }

    #[test]
    fn enriching_a_stored_session_adds_optional_fields_without_overwriting_existing_ones() {
        let session = token_session(
            "session-1",
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
            Some("mgt"),
            Some("device-1"),
        );
        let mut object = Map::new();
        object.insert("id".to_string(), Value::String("user-1".to_string()));
        object.insert(
            "username".to_string(),
            Value::String("stored-name".to_string()),
        );
        enrich_session_object(&mut object, &session);
        assert_eq!(object["username"], "stored-name");
        assert_eq!(object["userId"], "user-1");
        assert_eq!(object["appCode"], "mgt");
        assert_eq!(object["loginType"], "sso_client");
        assert_eq!(object["deviceId"], "device-1");
    }

    #[test]
    fn groups_auth_and_client_sessions_for_the_same_user_across_devices() {
        let mut auth = session_to_object(&token_session_at(
            "auth-session",
            AUTH_LOGIN_TYPE,
            Some("auth"),
            Some("device-1"),
            1_700_000_000_000,
            1_700_000_001_000,
        ));
        auth.insert(
            "loginTime".to_string(),
            Value::String("2026-12-30 09:00:00".to_string()),
        );
        auth.insert(
            "lastRequest".to_string(),
            Value::String("2026-12-30 09:05:00".to_string()),
        );
        auth.insert(
            "authType".to_string(),
            Value::String("username_password".to_string()),
        );
        auth.insert(
            "geoLocation".to_string(),
            serde_json::json!({"ip": "10.0.0.1"}),
        );
        let mut client = session_to_object(&token_session_at(
            "uc-session",
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
            Some("uc"),
            Some("device-1"),
            1_700_000_100_000,
            1_700_000_101_000,
        ));
        client.insert(
            "loginTime".to_string(),
            Value::String("2026-12-30 10:00:00".to_string()),
        );
        client.insert(
            "lastRequest".to_string(),
            Value::String("2026-12-30 10:05:00".to_string()),
        );
        client.insert("authType".to_string(), Value::String("oidc".to_string()));
        client.insert(
            "geoLocation".to_string(),
            serde_json::json!({"ip": "10.0.0.2"}),
        );
        let mut mgt = session_to_object(&token_session(
            "mgt-session",
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
            Some("mgt"),
            Some("device-2"),
        ));
        mgt.insert(
            "loginTime".to_string(),
            Value::String("2026-12-30 09:30:00".to_string()),
        );
        mgt.insert(
            "lastRequest".to_string(),
            Value::String("2026-12-30 10:02:00".to_string()),
        );

        let grouped = group_session_rows(vec![client, auth, mgt]);
        assert_eq!(grouped.len(), 1);
        let row = &grouped[0];
        assert_eq!(row["sessionId"], "auth-session");
        assert_eq!(
            row["sessionIds"],
            serde_json::json!(["auth-session", "uc-session", "mgt-session"])
        );
        assert_eq!(row["appCode"], "auth");
        assert_eq!(row["appCodes"], serde_json::json!(["auth", "mgt", "uc"]));
        assert_eq!(row["loginType"], AUTH_LOGIN_TYPE);
        assert_eq!(
            row["loginTypes"],
            serde_json::json!([
                AUTH_LOGIN_TYPE,
                brainid_bd_token::session::CLIENT_LOGIN_TYPE
            ])
        );
        assert_eq!(row["id"], "user-1");
        assert_eq!(row["userId"], "user-1");
        assert_eq!(row["username"], "alice");
        assert_eq!(row["userType"], "admin");
        assert_eq!(row["deviceId"], "device-1");
        assert_eq!(
            row["deviceIds"],
            serde_json::json!(["device-1", "device-2"])
        );
        assert_eq!(row["loginTime"], "2026-12-30 09:00:00");
        assert_eq!(row["lastRequest"], "2026-12-30 10:05:00");
        assert_eq!(row["geoLocation"], serde_json::json!({"ip": "10.0.0.1"}));
        assert_eq!(row["authType"], "username_password");
        assert!(row.get("current").is_none());
    }

    #[test]
    fn keeps_sessions_for_different_users_separate() {
        let auth = session_to_object(&token_session(
            "auth-session",
            AUTH_LOGIN_TYPE,
            Some("auth"),
            Some("device-1"),
        ));
        let mut client = session_to_object(&token_session(
            "uc-session",
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
            Some("uc"),
            Some("device-2"),
        ));
        client.insert("id".to_string(), Value::String("user-2".to_string()));
        client.insert("userId".to_string(), Value::String("user-2".to_string()));
        let grouped = group_session_rows(vec![auth, client]);
        assert_eq!(grouped.len(), 2);
        assert_eq!(
            grouped[0]["sessionIds"],
            serde_json::json!(["auth-session"])
        );
        assert_eq!(grouped[1]["sessionIds"], serde_json::json!(["uc-session"]));
    }

    #[test]
    fn groups_sessions_without_device_ids_for_the_same_user() {
        let auth = session_to_object(&token_session(
            "auth-session",
            AUTH_LOGIN_TYPE,
            Some("auth"),
            None,
        ));
        let client = session_to_object(&token_session(
            "uc-session",
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
            Some("uc"),
            None,
        ));
        let grouped = group_session_rows(vec![auth, client]);
        assert_eq!(grouped.len(), 1);
        assert_eq!(
            grouped[0]["sessionIds"],
            serde_json::json!(["auth-session", "uc-session"])
        );
        assert!(grouped[0].get("deviceId").is_none());
        assert!(grouped[0].get("deviceIds").is_none());
    }

    #[test]
    fn marks_only_the_current_admin_session() {
        let mut current = Map::new();
        mark_current_admin_session(&mut current, "mgt-session", Some("mgt-session"));
        assert_eq!(current["current"], Value::Bool(true));

        let mut other = Map::new();
        mark_current_admin_session(&mut other, "uc-session", Some("mgt-session"));
        assert!(other.get("current").is_none());
    }

    #[test]
    fn merge_keeps_current_flag_when_any_grouped_session_is_current() {
        let auth = session_to_object(&token_session(
            "auth-session",
            AUTH_LOGIN_TYPE,
            Some("auth"),
            Some("device-1"),
        ));
        let mut mgt = session_to_object(&token_session(
            "mgt-session",
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
            Some("mgt"),
            Some("device-1"),
        ));
        mgt.insert("current".to_string(), Value::Bool(true));

        let grouped = group_session_rows(vec![auth, mgt]);
        assert_eq!(grouped.len(), 1);
        assert_eq!(grouped[0]["current"], Value::Bool(true));
        assert_eq!(grouped[0]["appCodes"], serde_json::json!(["auth", "mgt"]));
    }
}
