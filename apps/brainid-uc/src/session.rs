use std::collections::{BTreeMap, HashSet};
use std::sync::Arc;

use axum::extract::{Query, State};
use axum::http::HeaderMap;
use axum::response::{IntoResponse, Response};
use brainid_communal::entity::account::UserEntity;
use brainid_core::security::session::StoredSession;
use brainid_core::web;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use brainid_support::util::desensitization;
use chrono::{DateTime, Local, NaiveDate, NaiveDateTime, NaiveTime, Utc};
use redis::aio::ConnectionManager;
use serde::{Deserialize, Serialize};
use serde_json::Value;

use crate::AppState;
use crate::error::ApiError;
use crate::user::{PostgresUserStore, UserService, UserStore};

pub const SESSION_NAMESPACE: &str = "brainid:session";
const PRINCIPAL_NAME_INDEX_NAME: &str =
    "brainid.session.FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME";
const SECURITY_CONTEXT_ATTRIBUTE: &str = "BRAINID_SECURITY_CONTEXT";

pub fn session_key(session_id: &str) -> String {
    format!("{SESSION_NAMESPACE}:sessions:{session_id}")
}

pub fn principal_index_key(username: &str) -> String {
    format!("{SESSION_NAMESPACE}:index:{PRINCIPAL_NAME_INDEX_NAME}:{username}")
}

pub fn principal_index_member(session_id: &str) -> String {
    serde_json::Value::String(session_id.to_string()).to_string()
}

pub fn decode_principal_index_member(member: &str) -> String {
    serde_json::from_str::<String>(member).unwrap_or_else(|_| member.to_string())
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize)]
#[serde(rename_all = "snake_case")]
pub enum SessionStatus {
    RequireBindIdp,
    RequireResetPassword,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct CurrentStatusResult {
    pub authenticated: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub status: Option<SessionStatus>,
}

#[derive(Debug, Clone, PartialEq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct CurrentUserResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub account_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub username: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub full_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub nick_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub avatar: Option<String>,
    pub email: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub phone: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct OnlineSessionResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub username: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub geo_location: Option<Value>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub user_agent: Option<Value>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub auth_type: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub login_time: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub last_request: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub session_id: Option<String>,
}

#[derive(Debug, Clone, PartialEq)]
pub struct SessionView {
    pub id: String,
    pub username: String,
    pub session_id: String,
    pub need_change_password: Option<bool>,
    pub login_time: Option<NaiveDateTime>,
    pub authentication_provider: Option<String>,
    pub geo_location: Option<Value>,
    pub user_agent: Option<Value>,
    pub last_request: Option<NaiveDateTime>,
}

#[derive(Debug, Clone, PartialEq)]
pub enum ParsedAuthentication {
    Anonymous,
    IdentityProviderNotBound,
    User(SessionView),
}

#[derive(Debug, Clone)]
pub struct AuthContext {
    pub session_id: String,
    pub session: StoredSession,
    pub user: SessionView,
}

fn value_as_object(value: &Value) -> Option<&serde_json::Map<String, Value>> {
    value.as_object()
}

fn parse_datetime(value: &Value) -> Option<NaiveDateTime> {
    if let Some(text) = value.as_str() {
        for format in ["%Y-%m-%d %H:%M:%S", "%Y-%m-%dT%H:%M:%S"] {
            if let Ok(parsed) = NaiveDateTime::parse_from_str(text, format) {
                return Some(parsed);
            }
        }
        if let Ok(parsed) = DateTime::parse_from_rfc3339(text) {
            return Some(parsed.naive_local());
        }
        return None;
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

fn authentication_provider(value: Option<&Value>) -> Option<String> {
    match value? {
        Value::String(text) => Some(text.clone()),
        Value::Object(object) => object
            .get("type")
            .and_then(Value::as_str)
            .map(str::to_string),
        _ => None,
    }
}

pub fn parse_security_context(value: &Value) -> Option<ParsedAuthentication> {
    let value = match value {
        Value::String(text) => serde_json::from_str::<Value>(text).ok()?,
        other => other.clone(),
    };
    let root = value_as_object(&value)?;
    let context = root
        .get(SECURITY_CONTEXT_ATTRIBUTE)
        .and_then(value_as_object)
        .unwrap_or(root);
    let authentication = context.get("authentication")?.clone();
    let authentication = match authentication {
        Value::String(text) => serde_json::from_str::<Value>(&text).ok()?,
        other => other,
    };
    let auth_object = value_as_object(&authentication)?;
    let principal = auth_object.get("principal")?;
    let principal_object = value_as_object(principal)?;
    let id = principal_object
        .get("id")
        .and_then(Value::as_str)?
        .to_string();
    let username = principal_object
        .get("username")
        .and_then(Value::as_str)
        .unwrap_or_default()
        .to_string();
    let need_change_password = principal_object
        .get("needChangePassword")
        .and_then(Value::as_bool);
    let details = auth_object.get("details").and_then(value_as_object);
    let login_time = details
        .and_then(|details| details.get("authenticationTime"))
        .and_then(parse_datetime);
    let provider =
        authentication_provider(details.and_then(|details| details.get("authenticationProvider")));
    let geo_location = details
        .and_then(|details| details.get("geoLocation"))
        .cloned();
    let user_agent = details
        .and_then(|details| details.get("userAgent"))
        .cloned();
    Some(ParsedAuthentication::User(SessionView {
        id,
        username,
        session_id: String::new(),
        need_change_password,
        login_time,
        authentication_provider: provider,
        geo_location,
        user_agent,
        last_request: None,
    }))
}

pub fn session_view(session: &StoredSession) -> Option<ParsedAuthentication> {
    let context = session.attributes.get(SECURITY_CONTEXT_ATTRIBUTE)?;
    match parse_security_context(context)? {
        ParsedAuthentication::User(mut view) => {
            view.session_id = session.id.clone();
            view.last_request = Some(
                session
                    .last_accessed_time
                    .with_timezone(&Local)
                    .naive_local(),
            );
            Some(ParsedAuthentication::User(view))
        }
        other => Some(other),
    }
}

pub fn security_context_authentication(session: &StoredSession) -> Option<Value> {
    let value = session.attributes.get(SECURITY_CONTEXT_ATTRIBUTE)?;
    let value = match value {
        Value::String(text) => serde_json::from_str::<Value>(text).ok()?,
        other => other.clone(),
    };
    let root = value.as_object()?;
    let context = root
        .get(SECURITY_CONTEXT_ATTRIBUTE)
        .and_then(value_as_object)
        .unwrap_or(root);
    let authentication = context.get("authentication")?;
    match authentication {
        Value::String(text) => serde_json::from_str::<Value>(text).ok(),
        other => Some(other.clone()),
    }
}

pub fn current_status_for(authentication: Option<&ParsedAuthentication>) -> CurrentStatusResult {
    match authentication {
        Some(ParsedAuthentication::User(view)) => CurrentStatusResult {
            authenticated: true,
            status: if view.need_change_password == Some(true) {
                Some(SessionStatus::RequireResetPassword)
            } else {
                None
            },
        },
        Some(ParsedAuthentication::IdentityProviderNotBound) => CurrentStatusResult {
            authenticated: false,
            status: Some(SessionStatus::RequireBindIdp),
        },
        _ => CurrentStatusResult {
            authenticated: false,
            status: None,
        },
    }
}

pub fn select_sessions_to_expire(
    session_ids_param: Option<&str>,
    current_session_id: Option<&str>,
    owned_session_ids: &[String],
) -> Result<Vec<String>, BrainIdException> {
    let Some(session_ids) = session_ids_param.filter(|value| !value.trim().is_empty()) else {
        return Err(BrainIdException::with_status(
            Messages::get0("error.uc.session.id_required"),
            400,
        ));
    };
    let owned: HashSet<&str> = owned_session_ids.iter().map(String::as_str).collect();
    let mut selected = Vec::new();
    let mut seen = HashSet::new();
    for id in session_ids.split(',').map(str::trim) {
        if id.is_empty() {
            continue;
        }
        if Some(id) == current_session_id {
            continue;
        }
        if !owned.contains(id) {
            continue;
        }
        if seen.insert(id.to_string()) {
            selected.push(id.to_string());
        }
    }
    Ok(selected)
}

pub fn to_online_session(view: &SessionView) -> OnlineSessionResult {
    let format_time = |value: Option<NaiveDateTime>| {
        value.map(|time| time.format("%Y-%m-%d %H:%M:%S").to_string())
    };
    OnlineSessionResult {
        id: Some(view.id.clone()),
        username: Some(view.username.clone()),
        geo_location: view.geo_location.clone(),
        user_agent: view.user_agent.clone(),
        auth_type: view.authentication_provider.clone(),
        login_time: format_time(view.login_time),
        last_request: format_time(view.last_request),
        session_id: Some(view.session_id.clone()),
    }
}

pub fn cookies_session_id(headers: &HeaderMap) -> Option<String> {
    let cookie_header = headers.get(axum::http::header::COOKIE)?.to_str().ok()?;
    let value = web::cookie_value(cookie_header, web::SESSION_COOKIE_NAME)?;
    if value.starts_with("v1.") {
        web::parse_session_cookie(&value)
    } else if value.is_empty() {
        None
    } else {
        Some(value)
    }
}

pub async fn touch_session(
    redis: &mut ConnectionManager,
    session: &StoredSession,
    username: &str,
) -> Result<(), ApiError> {
    let now = Utc::now().timestamp_millis();
    let key = session_key(&session.id);
    let _: i64 = redis::cmd("HSET")
        .arg(&key)
        .arg("lastAccessedTime")
        .arg(now)
        .query_async(redis)
        .await?;
    if session.max_inactive_interval_seconds > 0 {
        let _: i64 = redis::cmd("EXPIRE")
            .arg(&key)
            .arg(session.max_inactive_interval_seconds)
            .query_async(redis)
            .await?;
        let _: i64 = redis::cmd("EXPIRE")
            .arg(principal_index_key(username))
            .arg(session.max_inactive_interval_seconds)
            .query_async(redis)
            .await?;
    }
    Ok(())
}

pub async fn load_session(
    redis: &mut ConnectionManager,
    session_id: &str,
) -> Result<Option<StoredSession>, ApiError> {
    let raw: BTreeMap<String, String> = redis::cmd("HGETALL")
        .arg(session_key(session_id))
        .query_async(redis)
        .await?;
    if raw.is_empty() {
        return Ok(None);
    }
    let entries: BTreeMap<String, Value> = raw
        .into_iter()
        .map(|(key, value)| {
            let parsed = serde_json::from_str(&value).unwrap_or(Value::String(value));
            (key, parsed)
        })
        .collect();
    let Some(session) = StoredSession::from_redis_hash(session_id, &entries) else {
        return Ok(None);
    };
    if session.is_expired_at(Utc::now()) {
        return Ok(None);
    }
    Ok(Some(session))
}

fn existing_session_unauthorized_response() -> Response {
    let mut response = web::unauthorized_response();
    response.extensions_mut().remove::<web::SessionCookie>();
    response
}

pub async fn authenticate(state: &AppState, headers: &HeaderMap) -> Result<AuthContext, Response> {
    let Some(session_id) = cookies_session_id(headers) else {
        return Err(web::unauthorized_response());
    };
    let mut redis = state.redis.clone();
    let session = match load_session(&mut redis, &session_id).await {
        Ok(Some(session)) => session,
        Ok(None) => return Err(web::unauthorized_response()),
        Err(error) => return Err(error.into_response()),
    };
    let Some(ParsedAuthentication::User(view)) = session_view(&session) else {
        return Err(existing_session_unauthorized_response());
    };
    let details = UserService::new(Arc::new(PostgresUserStore::new(state.pool.clone())))
        .get_active_user_details(&view.id)
        .await
        .map_err(|error| error.into_response())?;
    if details.is_none() {
        delete_session(&mut redis, &session_id, &view.username)
            .await
            .map_err(|error| error.into_response())?;
        return Err(existing_session_unauthorized_response());
    }
    touch_session(&mut redis, &session, &view.username)
        .await
        .map_err(|error| error.into_response())?;
    Ok(AuthContext {
        session_id,
        session,
        user: view,
    })
}

pub async fn load_session_ids_for_username(
    redis: &mut ConnectionManager,
    username: &str,
) -> Result<Vec<String>, ApiError> {
    let ids: Vec<String> = redis::cmd("SMEMBERS")
        .arg(principal_index_key(username))
        .query_async(redis)
        .await?;
    Ok(ids
        .into_iter()
        .map(|member| decode_principal_index_member(&member))
        .collect())
}

pub async fn load_principal_sessions(
    redis: &mut ConnectionManager,
    username: &str,
) -> Result<Vec<StoredSession>, ApiError> {
    let ids = load_session_ids_for_username(redis, username).await?;
    let mut sessions = Vec::new();
    for session_id in ids {
        if let Some(session) = load_session(redis, &session_id).await? {
            sessions.push(session);
        }
    }
    Ok(sessions)
}

pub async fn delete_session(
    redis: &mut ConnectionManager,
    session_id: &str,
    username: &str,
) -> Result<(), ApiError> {
    let _: i64 = redis::cmd("DEL")
        .arg(session_key(session_id))
        .query_async(redis)
        .await?;
    let _: i64 = redis::cmd("SREM")
        .arg(principal_index_key(username))
        .arg(principal_index_member(session_id))
        .query_async(redis)
        .await?;
    Ok(())
}

pub async fn current_status_handler(
    State(state): State<AppState>,
    headers: HeaderMap,
) -> Result<Response, ApiError> {
    let Some(session_id) = cookies_session_id(&headers) else {
        return Ok(web::json_response(&ApiRestResult::ok(current_status_for(
            None,
        ))));
    };
    let mut redis = state.redis.clone();
    let session = load_session(&mut redis, &session_id).await?;
    let authentication = session.as_ref().and_then(session_view);
    if let (Some(stored), Some(ParsedAuthentication::User(view))) =
        (session.as_ref(), authentication.as_ref())
    {
        touch_session(&mut redis, stored, &view.username).await?;
    }
    Ok(web::json_response(&ApiRestResult::ok(current_status_for(
        authentication.as_ref(),
    ))))
}

pub fn current_user_result(user: &UserEntity) -> CurrentUserResult {
    CurrentUserResult {
        account_id: user.base.id.clone(),
        username: user.username.clone(),
        full_name: user.full_name.clone(),
        nick_name: user.nick_name.clone(),
        avatar: user.avatar.clone(),
        email: user
            .email
            .as_deref()
            .map(desensitization::email_encrypt)
            .unwrap_or_default(),
        phone: user.phone.as_deref().map(desensitization::phone_encrypt),
    }
}

pub async fn current_user_handler(
    State(state): State<AppState>,
    headers: HeaderMap,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let user = PostgresUserStore::new(state.pool.clone())
        .find_by_id(&auth.user.id)
        .await
        .map_err(|error| error.into_response())?;
    let Some(user) = user else {
        return Err(ApiError::from(crate::account::service::user_not_found()).into_response());
    };
    Ok(web::json_response(&ApiRestResult::ok(current_user_result(
        &user,
    ))))
}

pub async fn session_list_handler(
    State(state): State<AppState>,
    headers: HeaderMap,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let mut redis = state.redis.clone();
    let sessions = load_principal_sessions(&mut redis, &auth.user.username)
        .await
        .map_err(|error| error.into_response())?;
    let list = sessions
        .iter()
        .filter_map(session_view)
        .filter_map(|parsed| match parsed {
            ParsedAuthentication::User(view) if view.session_id != auth.session_id => {
                Some(to_online_session(&view))
            }
            _ => None,
        })
        .collect::<Vec<_>>();
    Ok(web::json_response(&ApiRestResult::ok(list)))
}

pub async fn session_remove_handler(
    State(state): State<AppState>,
    headers: HeaderMap,
    query: Result<Query<SessionRemoveQuery>, axum::extract::rejection::QueryRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let Query(query) = query.map_err(|rejection| {
        ApiError::rejection(axum::http::StatusCode::BAD_REQUEST, rejection.body_text())
            .into_response()
    })?;
    let mut redis = state.redis.clone();
    let owned = load_principal_sessions(&mut redis, &auth.user.username)
        .await
        .map_err(|error| error.into_response())?;
    let owned_ids: Vec<String> = owned.iter().map(|session| session.id.clone()).collect();
    let selected = select_sessions_to_expire(
        query.session_ids.as_deref(),
        Some(&auth.session_id),
        &owned_ids,
    )
    .map_err(|error| ApiError::from(error).into_response())?;
    revoke_owned_sessions(&state, &auth.user.username, &selected)
        .await
        .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::<()>::ok_empty()))
}

async fn revoke_owned_sessions(
    state: &AppState,
    username: &str,
    session_ids: &[String],
) -> Result<(), ApiError> {
    let mut redis = state.redis.clone();
    for session_id in session_ids {
        crate::logout_notification::terminate_central_session(state, session_id, username).await;
        delete_session(&mut redis, session_id, username).await?;
    }
    Ok(())
}

#[derive(Debug, Default, Deserialize)]
pub struct SessionRemoveQuery {
    #[serde(default, rename = "sessionIds")]
    pub session_ids: Option<String>,
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use crate::oidc_client::OidcClientStore;

    use super::*;

    fn security_context() -> Value {
        serde_json::json!({
            "authentication": {
                "authorities": [],
                "details": {
                    "authenticationTime": "2026-01-01 12:00:00",
                    "authenticationProvider": {"type": "oidc"},
                    "geoLocation": {"ip": "127.0.0.1"},
                    "userAgent": {"browser": "Chrome"}
                },
                "authenticated": true,
                "principal": {
                    "id": "user-1",
                    "username": "alice",
                    "needChangePassword": true
                }
            }
        })
    }

    #[test]
    fn parses_security_context() {
        let parsed = parse_security_context(&security_context()).unwrap();
        let ParsedAuthentication::User(view) = parsed else {
            panic!("expected user");
        };
        assert_eq!(view.id, "user-1");
        assert_eq!(view.username, "alice");
        assert_eq!(view.need_change_password, Some(true));
        assert_eq!(view.authentication_provider.as_deref(), Some("oidc"));
        assert_eq!(
            view.login_time
                .unwrap()
                .format("%Y-%m-%d %H:%M:%S")
                .to_string(),
            "2026-01-01 12:00:00"
        );
        assert_eq!(view.geo_location.unwrap()["ip"], "127.0.0.1");
    }

    #[test]
    fn parses_json_encoded_context_string_and_array_datetime() {
        let mut context = security_context();
        context["authentication"]["details"]["authenticationTime"] =
            serde_json::json!([2026, 1, 1, 12, 0, 0]);
        let text = context.to_string();
        let parsed = parse_security_context(&Value::String(text)).unwrap();
        let ParsedAuthentication::User(view) = parsed else {
            panic!("expected user");
        };
        assert_eq!(view.login_time.unwrap().to_string(), "2026-01-01 12:00:00");
    }

    #[test]
    fn reports_anonymous_and_binding_required_sessions() {
        let anonymous = current_status_for(Some(&ParsedAuthentication::Anonymous));
        assert!(!anonymous.authenticated);
        assert!(anonymous.status.is_none());
        let binding = current_status_for(Some(&ParsedAuthentication::IdentityProviderNotBound));
        assert!(!binding.authenticated);
        assert_eq!(binding.status, Some(SessionStatus::RequireBindIdp));
        let json = serde_json::to_value(&binding).unwrap();
        assert_eq!(json["status"], "require_bind_idp");
        let anonymous_json = serde_json::to_value(&anonymous).unwrap();
        assert!(anonymous_json.get("status").is_none());
    }

    #[test]
    fn reports_reset_password_required_for_user() {
        let ParsedAuthentication::User(view) = parse_security_context(&security_context()).unwrap()
        else {
            panic!("expected user");
        };
        let status = current_status_for(Some(&ParsedAuthentication::User(view)));
        assert!(status.authenticated);
        assert_eq!(status.status, Some(SessionStatus::RequireResetPassword));
        let json = serde_json::to_value(&status).unwrap();
        assert_eq!(json["status"], "require_reset_password");
    }

    #[test]
    fn expires_only_owned_non_current_sessions() {
        let owned = vec![
            "current".to_string(),
            "owned".to_string(),
            "owned".to_string(),
        ];
        let selected = select_sessions_to_expire(
            Some("current, owned, foreign, unknown, "),
            Some("current"),
            &owned,
        )
        .unwrap();
        assert_eq!(selected, vec!["owned".to_string()]);
    }

    #[test]
    fn rejects_blank_session_list() {
        for value in [None, Some(" "), Some("")] {
            let error = select_sessions_to_expire(value, Some("current"), &[]).unwrap_err();
            assert_eq!(error.http_status(), 400);
            assert_eq!(
                error.description(),
                Messages::get0("error.uc.session.id_required")
            );
        }
    }

    #[test]
    fn maps_online_session_datetime_format() {
        let view = SessionView {
            id: "user-1".to_string(),
            username: "alice".to_string(),
            session_id: "session-1".to_string(),
            need_change_password: None,
            login_time: Some(
                NaiveDate::from_ymd_opt(2026, 1, 2)
                    .unwrap()
                    .and_hms_opt(3, 4, 5)
                    .unwrap(),
            ),
            authentication_provider: Some("oidc".to_string()),
            geo_location: None,
            user_agent: None,
            last_request: Some(
                NaiveDate::from_ymd_opt(2026, 1, 2)
                    .unwrap()
                    .and_hms_opt(3, 5, 6)
                    .unwrap(),
            ),
        };
        let online = to_online_session(&view);
        assert_eq!(online.login_time.as_deref(), Some("2026-01-02 03:04:05"));
        assert_eq!(online.last_request.as_deref(), Some("2026-01-02 03:05:06"));
        assert_eq!(online.session_id.as_deref(), Some("session-1"));
    }

    #[test]
    fn masks_current_user_contact_fields() {
        assert_eq!(
            desensitization::email_encrypt("alice@example.com"),
            "a****@example.com"
        );
        assert_eq!(desensitization::phone_encrypt("13800138000"), "138****8000");
    }

    #[test]
    fn session_cookie_envelope_yields_slot_session_id() {
        let value = web::session_cookie_value("session-1");
        assert_eq!(
            web::parse_session_cookie(&value).as_deref(),
            Some("session-1")
        );
    }

    #[test]
    fn current_user_result_omits_absent_phone() {
        let result = CurrentUserResult {
            account_id: None,
            username: None,
            full_name: None,
            nick_name: None,
            avatar: None,
            email: String::new(),
            phone: None,
        };
        let json = serde_json::to_value(result).unwrap();
        assert_eq!(json["email"], "");
        assert!(json.get("phone").is_none());
    }

    #[test]
    fn online_session_exposes_geo_and_user_agent() {
        let view = SessionView {
            id: "user-1".to_string(),
            username: "alice".to_string(),
            session_id: "session-1".to_string(),
            need_change_password: None,
            login_time: None,
            authentication_provider: None,
            geo_location: Some(serde_json::json!({
                "ip": "127.0.0.1",
                "provider": {"provider": "default"}
            })),
            user_agent: Some(serde_json::json!({"browser": "Chrome"})),
            last_request: None,
        };
        let json = serde_json::to_value(to_online_session(&view)).unwrap();
        assert_eq!(json["geoLocation"]["ip"], "127.0.0.1");
        assert_eq!(json["geoLocation"]["provider"]["provider"], "default");
        assert_eq!(json["userAgent"]["browser"], "Chrome");
    }

    #[test]
    fn session_index_members_use_json_string_encoding() {
        let member = principal_index_member("session-1");
        assert_eq!(member, "\"session-1\"");
        assert_eq!(decode_principal_index_member(&member), "session-1");
    }

    #[test]
    fn unauthorized_for_an_existing_anonymous_session_does_not_replace_the_cookie() {
        let response = existing_session_unauthorized_response();
        assert_eq!(response.status(), axum::http::StatusCode::UNAUTHORIZED);
        assert!(response.extensions().get::<web::SessionCookie>().is_none());
        assert!(
            web::unauthorized_response()
                .extensions()
                .get::<web::SessionCookie>()
                .is_some()
        );
    }

    #[test]
    fn decodes_plain_session_index_member() {
        assert_eq!(decode_principal_index_member("session-1"), "session-1");
    }

    #[derive(Default)]
    struct FakeRedis {
        hashes: HashMap<String, HashMap<String, String>>,
        sets: HashMap<String, Vec<String>>,
        log: Vec<Vec<String>>,
    }

    impl FakeRedis {
        fn execute(&mut self, args: &[String]) -> Vec<u8> {
            self.log.push(args.to_vec());
            let command = args
                .first()
                .map(|value| value.to_ascii_uppercase())
                .unwrap_or_default();
            match command.as_str() {
                "SMEMBERS" => {
                    let members = self.sets.get(&args[1]).cloned().unwrap_or_default();
                    array_bulk(&members)
                }
                "TYPE" => {
                    let kind = if self.hashes.contains_key(&args[1]) {
                        "hash"
                    } else if self.sets.contains_key(&args[1]) {
                        "set"
                    } else {
                        "none"
                    };
                    format!("+{kind}\r\n").into_bytes()
                }
                "HGETALL" => {
                    let mut items = Vec::new();
                    if let Some(hash) = self.hashes.get(&args[1]) {
                        for (field, value) in hash {
                            items.push(field.clone());
                            items.push(value.clone());
                        }
                    }
                    array_bulk(&items)
                }
                "SCAN" => b"*2\r\n$1\r\n0\r\n*0\r\n".to_vec(),
                "DEL" => {
                    let mut removed = 0;
                    for key in &args[1..] {
                        if self.hashes.remove(key).is_some() {
                            removed += 1;
                        }
                        if self.sets.remove(key).is_some() {
                            removed += 1;
                        }
                    }
                    format!(":{removed}\r\n").into_bytes()
                }
                "SREM" => {
                    let mut removed = 0;
                    if let Some(members) = self.sets.get_mut(&args[1]) {
                        for member in &args[2..] {
                            let before = members.len();
                            members.retain(|value| value != member);
                            if members.len() != before {
                                removed += 1;
                            }
                        }
                    }
                    format!(":{removed}\r\n").into_bytes()
                }
                "GET" => b"$-1\r\n".to_vec(),
                "PING" => b"+PONG\r\n".to_vec(),
                "CLIENT" => b"+OK\r\n".to_vec(),
                _ => b"-ERR unknown command\r\n".to_vec(),
            }
        }
    }

    fn array_bulk(items: &[String]) -> Vec<u8> {
        let mut out = format!("*{}\r\n", items.len()).into_bytes();
        for item in items {
            out.extend_from_slice(format!("${}\r\n", item.len()).as_bytes());
            out.extend_from_slice(item.as_bytes());
            out.extend_from_slice(b"\r\n");
        }
        out
    }

    async fn route_redis(stream: tokio::net::TcpStream, state: Arc<Mutex<FakeRedis>>) {
        use tokio::io::{AsyncBufReadExt, AsyncReadExt, AsyncWriteExt, BufReader};

        let (reader, mut writer) = stream.into_split();
        let mut reader = BufReader::new(reader);
        loop {
            let mut line = String::new();
            match reader.read_line(&mut line).await {
                Ok(0) | Err(_) => return,
                Ok(_) => {}
            }
            let Some(count) = line
                .trim_end()
                .strip_prefix('*')
                .and_then(|value| value.parse::<usize>().ok())
            else {
                return;
            };
            let mut args = Vec::with_capacity(count);
            for _ in 0..count {
                let mut length_line = String::new();
                if reader.read_line(&mut length_line).await.is_err() {
                    return;
                }
                let Some(length) = length_line
                    .trim_end()
                    .strip_prefix('$')
                    .and_then(|value| value.parse::<usize>().ok())
                else {
                    return;
                };
                let mut buffer = vec![0u8; length + 2];
                if reader.read_exact(&mut buffer).await.is_err() {
                    return;
                }
                args.push(String::from_utf8_lossy(&buffer[..length]).into_owned());
            }
            let reply = state.lock().unwrap().execute(&args);
            if writer.write_all(&reply).await.is_err() || writer.flush().await.is_err() {
                return;
            }
        }
    }

    async fn fake_redis() -> (redis::aio::ConnectionManager, Arc<Mutex<FakeRedis>>) {
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let addr = listener.local_addr().unwrap();
        let state = Arc::new(Mutex::new(FakeRedis::default()));
        let server_state = state.clone();
        tokio::spawn(async move {
            loop {
                let Ok((stream, _)) = listener.accept().await else {
                    return;
                };
                tokio::spawn(route_redis(stream, server_state.clone()));
            }
        });
        let client = redis::Client::open(format!("redis://{addr}")).unwrap();
        let manager = redis::aio::ConnectionManager::new(client).await.unwrap();
        (manager, state)
    }

    fn seed_auth_session(state: &mut FakeRedis, username: &str, raw_session_id: &str) {
        use brainid_core::security::session_termination::{
            principal_index_key as auth_index_key, principal_index_member as auth_index_member,
            session_key as auth_session_key,
        };

        let namespace = brainid_core::logout_notification::AUTH_SESSION_NAMESPACE;
        let now = chrono::Utc::now().timestamp_millis();
        let context = serde_json::json!({
            "authentication": {
                "principal": {"id": "user-1", "username": username}
            }
        })
        .to_string();
        state.hashes.insert(
            auth_session_key(namespace, raw_session_id),
            HashMap::from([
                ("creationTime".to_string(), now.to_string()),
                ("lastAccessedTime".to_string(), now.to_string()),
                ("maxInactiveInterval".to_string(), "1800".to_string()),
                ("sessionAttr:BRAINID_SECURITY_CONTEXT".to_string(), context),
            ]),
        );
        state.sets.insert(
            auth_index_key(namespace, username),
            vec![auth_index_member(raw_session_id)],
        );
    }

    fn seed_uc_session(state: &mut FakeRedis, username: &str, session_id: &str) {
        state.hashes.insert(
            session_key(session_id),
            HashMap::from([("lastAccessedTime".to_string(), "0".to_string())]),
        );
        state.sets.insert(
            principal_index_key(username),
            vec![principal_index_member(session_id)],
        );
    }

    async fn logout_test_state(
        store: Arc<dyn crate::oidc_client::OidcClientStore>,
        redis: redis::aio::ConnectionManager,
    ) -> AppState {
        let mut state = crate::test_state_with_store(store);
        state.redis = redis;
        state.pool = sqlx::postgres::PgPoolOptions::new()
            .acquire_timeout(std::time::Duration::from_millis(50))
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .unwrap();
        state
    }

    fn oidc_session_entry(
        session_id: &str,
        provider_session_id: Option<&str>,
    ) -> crate::oidc_client::OidcSessionEntry {
        crate::oidc_client::OidcSessionEntry {
            session_id: session_id.to_string(),
            authorities: Default::default(),
            subject: None,
            issuer: None,
            audience: None,
            provider_session_id: provider_session_id.map(str::to_string),
        }
    }

    #[tokio::test]
    async fn removing_owned_sessions_terminates_the_central_session_first() {
        use brainid_core::security::session_termination::{
            hash_session_id, session_key as auth_session_key,
        };

        let (redis, fake) = fake_redis().await;
        let store = Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        store
            .save_registry_entry(&oidc_session_entry(
                "uc-session-1",
                Some(&hash_session_id("auth-session-1")),
            ))
            .await
            .unwrap();
        let state = logout_test_state(store, redis).await;
        {
            let mut fake = fake.lock().unwrap();
            seed_auth_session(&mut fake, "alice", "auth-session-1");
            seed_uc_session(&mut fake, "alice", "uc-session-1");
        }
        revoke_owned_sessions(&state, "alice", &["uc-session-1".to_string()])
            .await
            .unwrap();
        let fake = fake.lock().unwrap();
        let auth_key = auth_session_key(
            brainid_core::logout_notification::AUTH_SESSION_NAMESPACE,
            "auth-session-1",
        );
        let uc_key = session_key("uc-session-1");
        assert!(!fake.hashes.contains_key(&auth_key));
        assert!(!fake.hashes.contains_key(&uc_key));
        let auth_del = fake
            .log
            .iter()
            .position(|args| {
                args.len() > 1 && args[0].eq_ignore_ascii_case("DEL") && args[1] == auth_key
            })
            .expect("central session DEL");
        let uc_del = fake
            .log
            .iter()
            .position(|args| {
                args.len() > 1 && args[0].eq_ignore_ascii_case("DEL") && args[1] == uc_key
            })
            .expect("UC session DEL");
        assert!(auth_del < uc_del);
    }

    #[tokio::test]
    async fn removing_owned_sessions_skips_the_central_session_without_provider_session_id() {
        use brainid_core::security::session_termination::session_key as auth_session_key;

        let (redis, fake) = fake_redis().await;
        let store = Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        store
            .save_registry_entry(&oidc_session_entry("uc-session-1", None))
            .await
            .unwrap();
        let state = logout_test_state(store, redis).await;
        {
            let mut fake = fake.lock().unwrap();
            seed_auth_session(&mut fake, "alice", "auth-session-1");
            seed_uc_session(&mut fake, "alice", "uc-session-1");
        }
        revoke_owned_sessions(&state, "alice", &["uc-session-1".to_string()])
            .await
            .unwrap();
        let fake = fake.lock().unwrap();
        let auth_key = auth_session_key(
            brainid_core::logout_notification::AUTH_SESSION_NAMESPACE,
            "auth-session-1",
        );
        assert!(fake.hashes.contains_key(&auth_key));
        assert!(!fake.hashes.contains_key(&session_key("uc-session-1")));
        assert!(!fake.log.iter().any(|args| {
            args.len() > 1 && args[0].eq_ignore_ascii_case("DEL") && args[1] == auth_key
        }));
    }
}
