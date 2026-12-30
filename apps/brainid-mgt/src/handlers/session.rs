use std::collections::{BTreeMap, HashMap, HashSet};

use axum::Router;
use axum::extract::{Extension, Query, State};
use axum::http::{HeaderMap, header};
use axum::response::Response;
use axum::routing::{delete, get};
use brainid_bd_token::session::{BdTokenSession, SessionFilter, SessionStore};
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
    let mut results: Vec<Value> = Vec::new();
    let mut index_by_session: HashMap<String, usize> = HashMap::new();
    let legacy_filters_present = filter.user_id.is_some()
        || filter.app_code.is_some()
        || filter.login_type.is_some()
        || filter.device_id.is_some();
    if !legacy_filters_present {
        for session_id in session_ids {
            if current_session.as_deref() == Some(session_id.as_str()) {
                continue;
            }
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
            index_by_session.insert(session_id, results.len());
            results.push(Value::Object(object));
        }
    }
    for token_session in token_sessions {
        if current_session.as_deref() == Some(token_session.session_id.as_str()) {
            continue;
        }
        if let Some(&index) = index_by_session.get(&token_session.session_id) {
            if let Some(Value::Object(object)) = results.get_mut(index) {
                enrich_session_object(object, &token_session);
            }
            continue;
        }
        index_by_session.insert(token_session.session_id.clone(), results.len());
        results.push(Value::Object(session_to_object(&token_session)));
    }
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
    let mut revoked: HashSet<String> = HashSet::new();
    let mut legacy_usernames: HashSet<String> = HashSet::new();
    for raw_id in raw.split(',') {
        let session_id = raw_id.trim();
        if session_id.is_empty() || current_session.as_deref() == Some(session_id) {
            continue;
        }
        let terminated = crate::session_termination::terminate_bd_token_session(
            &state,
            &token_store,
            session_id,
            current_session.as_deref(),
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
            current_session.as_deref(),
        )
        .await?;
        revoked.extend(ids);
    }
    crate::session_termination::notify_and_enqueue_revoked_sessions(&state, &revoked).await;
    Ok(empty_ok_response())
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

    fn token_session(
        session_id: &str,
        login_type: &str,
        app_code: Option<&str>,
        device_id: Option<&str>,
    ) -> BdTokenSession {
        BdTokenSession {
            session_id: session_id.to_string(),
            user_id: "user-1".to_string(),
            username: Some("alice".to_string()),
            app_code: app_code.map(str::to_string),
            login_type: login_type.to_string(),
            device_id: device_id.map(str::to_string),
            user_type: Some("admin".to_string()),
            login_time: DateTime::from_timestamp_millis(1_700_000_000_000).unwrap(),
            last_accessed_time: DateTime::from_timestamp_millis(1_700_000_001_000).unwrap(),
            geo_location: Some(serde_json::json!({"ip": "127.0.0.1"})),
            user_agent: Some(serde_json::json!({"browser": "Chrome"})),
            auth_type: Some("oidc".to_string()),
        }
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
}
