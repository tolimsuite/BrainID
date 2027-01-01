use std::collections::{BTreeMap, BTreeSet, HashMap, HashSet};
use std::sync::Arc;

use axum::extract::{Query, State};
use axum::http::HeaderMap;
use axum::response::{IntoResponse, Response};
use brainid_bd_token::session::{
    AUTH_LOGIN_TYPE, BdTokenSession, CLIENT_LOGIN_TYPE, SessionFilter, SessionStore,
};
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
    pub user_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub username: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub user_type: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_code: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub login_type: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub device_id: Option<String>,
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
    #[serde(skip_serializing_if = "Option::is_none")]
    pub current: Option<bool>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub session_ids: Option<Vec<String>>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_codes: Option<Vec<String>>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub login_types: Option<Vec<String>>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub expire_time: Option<String>,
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
    to_online_session_with_device(view, None)
}

pub fn to_online_session_with_device(
    view: &SessionView,
    device_id: Option<String>,
) -> OnlineSessionResult {
    let format_time = |value: Option<NaiveDateTime>| {
        value.map(|time| time.format("%Y-%m-%d %H:%M:%S").to_string())
    };
    OnlineSessionResult {
        id: Some(view.id.clone()),
        user_id: Some(view.id.clone()),
        username: Some(view.username.clone()),
        user_type: None,
        app_code: Some("uc".to_string()),
        login_type: Some(CLIENT_LOGIN_TYPE.to_string()),
        device_id,
        geo_location: view.geo_location.clone(),
        user_agent: view.user_agent.clone(),
        auth_type: view.authentication_provider.clone(),
        login_time: format_time(view.login_time),
        last_request: format_time(view.last_request),
        session_id: Some(view.session_id.clone()),
        current: None,
        session_ids: None,
        app_codes: None,
        login_types: None,
        expire_time: None,
    }
}

fn format_local_utc_time(value: DateTime<Utc>) -> String {
    value
        .with_timezone(&Local)
        .naive_local()
        .format("%Y-%m-%d %H:%M:%S")
        .to_string()
}

fn primary_session_rank(session: &BdTokenSession, current_session_id: &str) -> u8 {
    if session.session_id == current_session_id {
        0
    } else if session.app_code.as_deref() == Some("uc") {
        1
    } else if session.login_type == AUTH_LOGIN_TYPE {
        2
    } else {
        3
    }
}

fn session_group_key(session: &BdTokenSession) -> String {
    match session
        .device_id
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
    {
        Some(device_id) => format!("device:{device_id}"),
        None => format!("session:{}", session.session_id),
    }
}

fn first_session_text(
    ordered: &[&BdTokenSession],
    pick: impl Fn(&BdTokenSession) -> Option<&str>,
) -> Option<String> {
    ordered.iter().find_map(|session| {
        pick(session)
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .map(str::to_string)
    })
}

pub fn online_sessions_from_bd_token(
    sessions: &[BdTokenSession],
    current_session_id: &str,
    expire_times: &HashMap<String, DateTime<Utc>>,
) -> Vec<OnlineSessionResult> {
    let mut groups: BTreeMap<String, Vec<&BdTokenSession>> = BTreeMap::new();
    for session in sessions {
        groups
            .entry(session_group_key(session))
            .or_default()
            .push(session);
    }
    let mut entries: Vec<(DateTime<Utc>, String, OnlineSessionResult)> = groups
        .into_iter()
        .map(|(group_key, mut group)| {
            group.sort_by(|left, right| {
                primary_session_rank(left, current_session_id)
                    .cmp(&primary_session_rank(right, current_session_id))
                    .then_with(|| right.last_accessed_time.cmp(&left.last_accessed_time))
                    .then_with(|| left.session_id.cmp(&right.session_id))
            });
            let primary = group[0];
            let login_time = group
                .iter()
                .map(|session| session.login_time)
                .min()
                .map(format_local_utc_time);
            let last_request = group
                .iter()
                .map(|session| session.last_accessed_time)
                .max()
                .map(format_local_utc_time);
            let latest = group
                .iter()
                .map(|session| session.last_accessed_time)
                .max()
                .unwrap_or(primary.last_accessed_time);
            let expire_time = expire_times
                .get(&primary.session_id)
                .copied()
                .or_else(|| {
                    group
                        .iter()
                        .find_map(|session| expire_times.get(&session.session_id).copied())
                })
                .map(format_local_utc_time);
            let session_ids: Vec<String> = group
                .iter()
                .map(|session| session.session_id.clone())
                .collect::<BTreeSet<_>>()
                .into_iter()
                .collect();
            let app_codes: Vec<String> = group
                .iter()
                .filter_map(|session| session.app_code.as_deref())
                .map(str::trim)
                .filter(|value| !value.is_empty())
                .map(str::to_string)
                .collect::<BTreeSet<_>>()
                .into_iter()
                .collect();
            let login_types: Vec<String> = group
                .iter()
                .map(|session| session.login_type.trim())
                .filter(|value| !value.is_empty())
                .map(str::to_string)
                .collect::<BTreeSet<_>>()
                .into_iter()
                .collect();
            let result = OnlineSessionResult {
                id: Some(primary.user_id.clone()),
                user_id: Some(primary.user_id.clone()),
                username: first_session_text(&group, |session| session.username.as_deref()),
                user_type: first_session_text(&group, |session| session.user_type.as_deref()),
                app_code: primary
                    .app_code
                    .as_deref()
                    .map(str::trim)
                    .filter(|value| !value.is_empty())
                    .map(str::to_string),
                login_type: Some(primary.login_type.clone()),
                device_id: first_session_text(&group, |session| session.device_id.as_deref()),
                geo_location: primary.geo_location.clone().or_else(|| {
                    group
                        .iter()
                        .find_map(|session| session.geo_location.clone())
                }),
                user_agent: primary
                    .user_agent
                    .clone()
                    .or_else(|| group.iter().find_map(|session| session.user_agent.clone())),
                auth_type: first_session_text(&group, |session| session.auth_type.as_deref()),
                login_time,
                last_request,
                session_id: Some(primary.session_id.clone()),
                current: Some(
                    group
                        .iter()
                        .any(|session| session.session_id == current_session_id),
                ),
                session_ids: Some(session_ids),
                app_codes: Some(app_codes),
                login_types: Some(login_types),
                expire_time,
            };
            (
                latest,
                result.session_id.clone().unwrap_or(group_key),
                result,
            )
        })
        .collect();
    entries.sort_by(|left, right| right.0.cmp(&left.0).then_with(|| left.1.cmp(&right.1)));
    entries.into_iter().map(|(_, _, result)| result).collect()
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

pub(crate) async fn save_bd_token_session(
    redis: &mut ConnectionManager,
    session: &StoredSession,
    principal_username: Option<&str>,
) -> Result<(), ApiError> {
    save_bd_token_session_with_device(redis, session, principal_username, None).await
}

pub(crate) async fn save_bd_token_session_with_device(
    redis: &mut ConnectionManager,
    session: &StoredSession,
    principal_username: Option<&str>,
    device_id: Option<&str>,
) -> Result<(), ApiError> {
    let service_url = crate::uc_public_base_url();
    brainid_core::security::client_session::save_session_with_device(
        redis,
        session,
        principal_username,
        "uc",
        &service_url,
        device_id,
    )
    .await
    .map_err(ApiError::from)
}

pub async fn touch_session(
    redis: &mut ConnectionManager,
    session: &StoredSession,
) -> Result<(), ApiError> {
    brainid_core::security::client_session::touch_session(redis, session, "uc")
        .await
        .map_err(ApiError::from)
}

pub async fn load_session(
    redis: &mut ConnectionManager,
    session_id: &str,
) -> Result<Option<StoredSession>, ApiError> {
    brainid_core::security::client_session::load_session(redis, session_id, "uc")
        .await
        .map_err(ApiError::from)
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
    touch_session(&mut redis, &session)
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
    brainid_core::security::client_session::load_session_ids_for_username(redis, username, "uc")
        .await
        .map_err(ApiError::from)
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
    brainid_core::security::client_session::delete_session(redis, session_id, username)
        .await
        .map_err(ApiError::from)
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
    if let (Some(stored), Some(ParsedAuthentication::User(_))) =
        (session.as_ref(), authentication.as_ref())
    {
        touch_session(&mut redis, stored).await?;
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

pub async fn session_list_for_user(
    state: &AppState,
    user_id: &str,
    current_session_id: &str,
) -> Result<Vec<OnlineSessionResult>, ApiError> {
    let token_store = SessionStore::from_redis(state.redis.clone());
    let sessions = token_store
        .list_active_sessions(&SessionFilter {
            user_id: Some(user_id.to_string()),
            ..SessionFilter::default()
        })
        .await
        .map_err(ApiError::from)?;
    let mut expire_times = HashMap::new();
    for session in &sessions {
        if let Some(expire_time) = token_store
            .active_session_expire_time(&session.session_id)
            .await
            .map_err(ApiError::from)?
        {
            expire_times.insert(session.session_id.clone(), expire_time);
        }
    }
    Ok(online_sessions_from_bd_token(
        &sessions,
        current_session_id,
        &expire_times,
    ))
}

pub async fn session_list_handler(
    State(state): State<AppState>,
    headers: HeaderMap,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let list = session_list_for_user(&state, &auth.user.id, &auth.session_id)
        .await
        .map_err(|error| error.into_response())?;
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
    remove_owned_sessions_for_user(
        &state,
        &auth.user.id,
        &auth.user.username,
        Some(&auth.session_id),
        &query,
        false,
    )
    .await
    .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::<()>::ok_empty()))
}

pub async fn session_device_remove_handler(
    State(state): State<AppState>,
    headers: HeaderMap,
    query: Result<Query<SessionRemoveQuery>, axum::extract::rejection::QueryRejection>,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let Query(query) = query.map_err(|rejection| {
        ApiError::rejection(axum::http::StatusCode::BAD_REQUEST, rejection.body_text())
            .into_response()
    })?;
    remove_owned_sessions_for_user(
        &state,
        &auth.user.id,
        &auth.user.username,
        Some(&auth.session_id),
        &query,
        true,
    )
    .await
    .map_err(|error| error.into_response())?;
    Ok(web::json_response(&ApiRestResult::<()>::ok_empty()))
}

pub fn parse_device_ids(device_ids: Option<&str>, device_id: Option<&str>) -> Vec<String> {
    let mut values = Vec::new();
    let mut seen = HashSet::new();
    for raw in [device_ids, device_id].into_iter().flatten() {
        for value in raw.split(',').map(str::trim) {
            if !value.is_empty() && seen.insert(value.to_string()) {
                values.push(value.to_string());
            }
        }
    }
    values
}

pub fn select_device_sessions(
    device_ids: &[String],
    current_session_id: Option<&str>,
    owned_sessions: &[(String, Option<String>)],
) -> Vec<String> {
    if device_ids.is_empty() {
        return Vec::new();
    }
    let devices: HashSet<&str> = device_ids.iter().map(String::as_str).collect();
    let mut selected = Vec::new();
    for (session_id, device_id) in owned_sessions {
        if Some(session_id.as_str()) == current_session_id {
            continue;
        }
        let Some(device_id) = device_id.as_deref() else {
            continue;
        };
        if devices.contains(device_id) && !selected.iter().any(|id| id == session_id) {
            selected.push(session_id.clone());
        }
    }
    selected
}

async fn load_owned_session_entries(
    state: &AppState,
    user_id: &str,
    username: &str,
) -> Result<Vec<(String, Option<String>)>, ApiError> {
    let token_store = SessionStore::from_redis(state.redis.clone());
    let active = token_store
        .list_active_sessions(&SessionFilter {
            user_id: Some(user_id.to_string()),
            ..SessionFilter::default()
        })
        .await?;
    let mut entries: HashMap<String, Option<String>> = HashMap::new();
    for session in active {
        entries.insert(session.session_id, session.device_id);
    }
    let mut redis = state.redis.clone();
    let legacy = load_principal_sessions(&mut redis, username).await?;
    for session in legacy {
        if entries.contains_key(&session.id) {
            continue;
        }
        let Some(ParsedAuthentication::User(view)) = session_view(&session) else {
            continue;
        };
        if view.id != user_id {
            continue;
        }
        let device_id = token_store.session_device_id(&session.id).await?;
        entries.insert(session.id, device_id);
    }
    let mut entries: Vec<(String, Option<String>)> = entries.into_iter().collect();
    entries.sort_by(|left, right| left.0.cmp(&right.0));
    Ok(entries)
}

async fn selected_owned_sessions(
    state: &AppState,
    user_id: &str,
    username: &str,
    current_session_id: Option<&str>,
    query: &SessionRemoveQuery,
    device_only: bool,
) -> Result<Vec<String>, ApiError> {
    let owned = load_owned_session_entries(state, user_id, username).await?;
    let owned_ids: Vec<String> = owned
        .iter()
        .map(|(session_id, _)| session_id.clone())
        .collect();
    let device_ids = parse_device_ids(query.device_ids.as_deref(), query.device_id.as_deref());
    let has_session_ids = query
        .session_ids
        .as_deref()
        .is_some_and(|value| !value.trim().is_empty());
    if device_only && device_ids.is_empty() {
        return Err(ApiError::from(BrainIdException::with_status(
            Messages::get0("error.uc.session.device_id_required"),
            400,
        )));
    }
    if !device_only && !has_session_ids && device_ids.is_empty() {
        return Err(ApiError::from(BrainIdException::with_status(
            Messages::get0("error.uc.session.id_required"),
            400,
        )));
    }
    let mut selected = Vec::new();
    if !device_only && has_session_ids {
        selected =
            select_sessions_to_expire(query.session_ids.as_deref(), current_session_id, &owned_ids)
                .map_err(ApiError::from)?;
    }
    if !device_ids.is_empty() {
        selected.extend(select_device_sessions(
            &device_ids,
            current_session_id,
            &owned,
        ));
    }
    selected.sort();
    selected.dedup();
    Ok(selected)
}

pub async fn remove_owned_sessions_for_user(
    state: &AppState,
    user_id: &str,
    username: &str,
    current_session_id: Option<&str>,
    query: &SessionRemoveQuery,
    device_only: bool,
) -> Result<(), ApiError> {
    let selected = selected_owned_sessions(
        state,
        user_id,
        username,
        current_session_id,
        query,
        device_only,
    )
    .await?;
    revoke_owned_sessions(state, username, &selected, current_session_id).await
}

async fn notify_and_enqueue_uc_revoked_sessions(state: &AppState, session_ids: &[String]) {
    let mut ids: Vec<String> = session_ids
        .iter()
        .map(|value| value.trim().to_string())
        .filter(|value| !value.is_empty())
        .collect();
    ids.sort();
    ids.dedup();
    if ids.is_empty() {
        return;
    }
    let notifier = state
        .rabbitmq
        .as_ref()
        .map(|factory| factory.session_revoked_notifier());
    for session_id in &ids {
        brainid_core::security::session_termination::notify_session_revoked(
            notifier.as_deref(),
            session_id,
        );
    }
    for session_id in &ids {
        if let Err(error) =
            brainid_core::logout_notification::enqueue_logout_notifications(&state.pool, session_id)
                .await
        {
            tracing::warn!(
                %error,
                "{}",
                Messages::get(
                    "log.uc.logout_notification.enqueue_failed",
                    &[error.to_string()]
                )
            );
        }
    }
}

async fn revoke_owned_sessions(
    state: &AppState,
    username: &str,
    session_ids: &[String],
    current_session_id: Option<&str>,
) -> Result<(), ApiError> {
    let mut redis = state.redis.clone();
    let token_store = SessionStore::from_redis(redis.clone());
    let mut revoked = Vec::new();
    for session_id in session_ids {
        if current_session_id == Some(session_id.as_str()) {
            continue;
        }
        crate::logout_notification::terminate_central_session(state, session_id, username).await;
        let terminated = token_store
            .terminate_session(session_id)
            .await
            .map_err(ApiError::from)?;
        if terminated.is_none() {
            delete_session(&mut redis, session_id, username).await?;
        }
        revoked.push(session_id.clone());
    }
    notify_and_enqueue_uc_revoked_sessions(state, &revoked).await;
    Ok(())
}

#[derive(Debug, Default, Deserialize)]
pub struct SessionRemoveQuery {
    #[serde(default, rename = "sessionIds")]
    pub session_ids: Option<String>,
    #[serde(default, rename = "deviceIds")]
    pub device_ids: Option<String>,
    #[serde(default, rename = "deviceId")]
    pub device_id: Option<String>,
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeMap;

    use chrono::{TimeZone, Utc};

    use crate::oidc_client::OidcClientStore;

    use super::*;

    fn bd_session(
        session_id: &str,
        app_code: Option<&str>,
        login_type: &str,
        device_id: Option<&str>,
        login_time: DateTime<Utc>,
        last_accessed_time: DateTime<Utc>,
    ) -> BdTokenSession {
        BdTokenSession {
            session_id: session_id.to_string(),
            user_id: "user-1".to_string(),
            username: Some("alice".to_string()),
            app_code: app_code.map(str::to_string),
            login_type: login_type.to_string(),
            device_id: device_id.map(str::to_string),
            user_type: Some("user".to_string()),
            login_time,
            last_accessed_time,
            geo_location: None,
            user_agent: None,
            auth_type: None,
        }
    }

    #[test]
    fn groups_online_sessions_by_device_or_session_and_marks_current() {
        let t1 = Utc.with_ymd_and_hms(2026, 12, 30, 8, 0, 0).unwrap();
        let t2 = Utc.with_ymd_and_hms(2026, 12, 30, 9, 0, 0).unwrap();
        let t3 = Utc.with_ymd_and_hms(2026, 12, 30, 10, 0, 0).unwrap();
        let expire_auth = Utc.with_ymd_and_hms(2026, 12, 30, 11, 0, 0).unwrap();
        let expire_uc = Utc.with_ymd_and_hms(2026, 12, 30, 12, 0, 0).unwrap();
        let expire_other = Utc.with_ymd_and_hms(2026, 12, 30, 13, 0, 0).unwrap();
        let mut auth = bd_session(
            "auth-a",
            Some("auth"),
            AUTH_LOGIN_TYPE,
            Some("device-a"),
            t1,
            t2,
        );
        auth.geo_location = Some(serde_json::json!({"ip": "10.0.0.5"}));
        auth.auth_type = Some("username_password".to_string());
        let mut current = bd_session(
            "uc-a",
            Some("uc"),
            CLIENT_LOGIN_TYPE,
            Some("device-a"),
            t1,
            t3,
        );
        current.user_agent = Some(serde_json::json!({"browser": "Chrome"}));
        current.auth_type = Some("oidc".to_string());
        let other = bd_session("uc-b", Some("uc"), CLIENT_LOGIN_TYPE, None, t2, t2);
        let expire_times = HashMap::from([
            ("auth-a".to_string(), expire_auth),
            ("uc-a".to_string(), expire_uc),
            ("uc-b".to_string(), expire_other),
        ]);
        let sessions =
            online_sessions_from_bd_token(&[auth, current, other], "uc-a", &expire_times);
        assert_eq!(sessions.len(), 2);
        let device_group = &sessions[0];
        assert_eq!(device_group.session_id.as_deref(), Some("uc-a"));
        assert_eq!(device_group.user_id.as_deref(), Some("user-1"));
        assert_eq!(device_group.username.as_deref(), Some("alice"));
        assert_eq!(device_group.user_type.as_deref(), Some("user"));
        assert_eq!(device_group.device_id.as_deref(), Some("device-a"));
        assert_eq!(device_group.app_code.as_deref(), Some("uc"));
        assert_eq!(device_group.login_type.as_deref(), Some("sso_client"));
        assert_eq!(
            device_group.session_ids,
            Some(vec!["auth-a".to_string(), "uc-a".to_string()])
        );
        assert_eq!(
            device_group.app_codes,
            Some(vec!["auth".to_string(), "uc".to_string()])
        );
        assert_eq!(
            device_group.login_types,
            Some(vec!["sso".to_string(), "sso_client".to_string()])
        );
        assert_eq!(device_group.current, Some(true));
        assert_eq!(device_group.auth_type.as_deref(), Some("oidc"));
        assert_eq!(
            device_group.geo_location.as_ref().unwrap()["ip"],
            "10.0.0.5"
        );
        assert_eq!(
            device_group.user_agent.as_ref().unwrap()["browser"],
            "Chrome"
        );
        assert_eq!(
            device_group.login_time.as_deref(),
            Some(format_local_utc_time(t1).as_str())
        );
        assert_eq!(
            device_group.last_request.as_deref(),
            Some(format_local_utc_time(t3).as_str())
        );
        assert_eq!(
            device_group.expire_time.as_deref(),
            Some(format_local_utc_time(expire_uc).as_str())
        );

        let standalone = &sessions[1];
        assert_eq!(standalone.session_id.as_deref(), Some("uc-b"));
        assert_eq!(standalone.current, Some(false));
        assert_eq!(standalone.device_id, None);
        assert_eq!(standalone.session_ids, Some(vec!["uc-b".to_string()]));
    }

    #[test]
    fn prefers_auth_sso_when_group_has_no_current_or_uc_session() {
        let t1 = Utc.with_ymd_and_hms(2026, 12, 30, 8, 0, 0).unwrap();
        let t2 = Utc.with_ymd_and_hms(2026, 12, 30, 9, 0, 0).unwrap();
        let auth = bd_session(
            "auth-b",
            Some("auth"),
            AUTH_LOGIN_TYPE,
            Some("device-b"),
            t1,
            t1,
        );
        let mgt = bd_session(
            "mgt-b",
            Some("mgt"),
            CLIENT_LOGIN_TYPE,
            Some("device-b"),
            t1,
            t2,
        );
        let result = online_sessions_from_bd_token(&[mgt, auth], "other", &HashMap::new());
        assert_eq!(result.len(), 1);
        assert_eq!(result[0].session_id.as_deref(), Some("auth-b"));
        assert_eq!(result[0].login_type.as_deref(), Some(AUTH_LOGIN_TYPE));
        assert_eq!(
            result[0].app_codes,
            Some(vec!["auth".to_string(), "mgt".to_string()])
        );
        assert_eq!(result[0].current, Some(false));
    }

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
    fn selects_only_owned_device_sessions_and_skips_the_current_session() {
        let owned = vec![
            ("current".to_string(), Some("device-a".to_string())),
            ("other-a".to_string(), Some("device-a".to_string())),
            ("other-b".to_string(), Some("device-b".to_string())),
            ("unknown-device".to_string(), None),
        ];
        let selected = select_device_sessions(
            &["device-a".to_string(), "device-b".to_string()],
            Some("current"),
            &owned,
        );
        assert_eq!(selected, vec!["other-a".to_string(), "other-b".to_string()]);
        assert!(
            select_device_sessions(&["foreign-device".to_string()], Some("current"), &owned)
                .is_empty()
        );
    }

    #[test]
    fn parses_device_ids_from_both_query_parameters() {
        assert_eq!(
            parse_device_ids(Some(" device-a, device-b "), Some("device-b,device-c")),
            vec![
                "device-a".to_string(),
                "device-b".to_string(),
                "device-c".to_string()
            ]
        );
        assert!(parse_device_ids(None, Some(" ")).is_empty());
    }

    #[test]
    fn online_session_exposes_device_and_identity_fields() {
        let view = SessionView {
            id: "user-1".to_string(),
            username: "alice".to_string(),
            session_id: "session-1".to_string(),
            need_change_password: None,
            login_time: None,
            authentication_provider: Some("oidc".to_string()),
            geo_location: None,
            user_agent: None,
            last_request: None,
        };
        let json = serde_json::to_value(to_online_session_with_device(
            &view,
            Some("device-1".to_string()),
        ))
        .unwrap();
        assert_eq!(json["userId"], "user-1");
        assert_eq!(json["appCode"], "uc");
        assert_eq!(json["loginType"], "sso_client");
        assert_eq!(json["deviceId"], "device-1");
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
    async fn removing_owned_sessions_terminates_the_matching_bd_token_session() {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return;
        };
        let client = redis::Client::open(url).expect("redis url");
        let redis = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection");
        let suffix = uuid::Uuid::new_v4().simple().to_string();
        let username = format!("alice-{suffix}");
        let login_id = format!("user-{suffix}");
        let auth_session_id = format!("auth-session-{suffix}");
        let uc_session_id = format!("uc-session-{suffix}");
        let auth_tokens = brainid_bd_token::session::SessionStore::from_redis(redis.clone());
        let uc_tokens = brainid_bd_token::session::SessionStore::from_redis_for_login_type(
            redis.clone(),
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
        );
        auth_tokens
            .establish_login(
                &auth_session_id,
                &login_id,
                Some(serde_json::json!({ "username": username.clone() })),
            )
            .await
            .unwrap();
        uc_tokens
            .establish_login(
                &uc_session_id,
                &login_id,
                Some(serde_json::json!({ "username": username.clone(), "service": "uc" })),
            )
            .await
            .unwrap();
        let store = Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        store
            .save_registry_entry(&oidc_session_entry(
                &uc_session_id,
                Some(
                    &brainid_core::security::session_termination::hash_session_id(&auth_session_id),
                ),
            ))
            .await
            .unwrap();
        let state = logout_test_state(store, redis).await;
        revoke_owned_sessions(
            &state,
            &username,
            std::slice::from_ref(&uc_session_id),
            None,
        )
        .await
        .unwrap();
        assert!(!auth_tokens.is_logged_in(&auth_session_id).await);
        assert!(!uc_tokens.is_logged_in(&uc_session_id).await);
    }

    #[tokio::test]
    async fn removing_owned_sessions_skips_the_central_session_without_provider_session_id() {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return;
        };
        let client = redis::Client::open(url).expect("redis url");
        let redis = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection");
        let suffix = uuid::Uuid::new_v4().simple().to_string();
        let username = format!("bob-{suffix}");
        let login_id = format!("user-{suffix}");
        let auth_session_id = format!("auth-session-{suffix}");
        let uc_session_id = format!("uc-session-{suffix}");
        let auth_tokens = brainid_bd_token::session::SessionStore::from_redis(redis.clone());
        let uc_tokens = brainid_bd_token::session::SessionStore::from_redis_for_login_type(
            redis.clone(),
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
        );
        auth_tokens
            .establish_login(
                &auth_session_id,
                &login_id,
                Some(serde_json::json!({ "username": username.clone() })),
            )
            .await
            .unwrap();
        uc_tokens
            .establish_login(
                &uc_session_id,
                &login_id,
                Some(serde_json::json!({ "username": username.clone(), "service": "uc" })),
            )
            .await
            .unwrap();
        let store = Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        store
            .save_registry_entry(&oidc_session_entry(&uc_session_id, None))
            .await
            .unwrap();
        let state = logout_test_state(store, redis).await;
        revoke_owned_sessions(
            &state,
            &username,
            std::slice::from_ref(&uc_session_id),
            None,
        )
        .await
        .unwrap();
        assert!(auth_tokens.is_logged_in(&auth_session_id).await);
        assert!(!uc_tokens.is_logged_in(&uc_session_id).await);
        let _ = auth_tokens.delete_session(&auth_session_id).await;
    }

    #[tokio::test]
    async fn bd_token_store_persists_sso_client_sessions_and_username_index() {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return;
        };
        let client = redis::Client::open(url).expect("redis url");
        let mut redis = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection");
        let session_id = uuid::Uuid::new_v4().to_string();
        let login_id = format!("uc-bd-token-login-{}", uuid::Uuid::new_v4());
        let username = format!("uc-bd-token-user-{}", uuid::Uuid::new_v4());
        let now = Utc::now();
        let context = serde_json::json!({
            "authentication": {
                "authenticated": true,
                "principal": {
                    "id": login_id.clone(),
                    "username": username.clone(),
                    "needChangePassword": false
                },
                "details": {
                    "authenticationTime": "2026-12-25 12:00:00",
                    "authenticationProvider": {"type": "oidc"}
                }
            }
        });
        let session = StoredSession {
            id: session_id.clone(),
            creation_time: now,
            last_accessed_time: now,
            max_inactive_interval_seconds: 3600,
            attributes: BTreeMap::from([(SECURITY_CONTEXT_ATTRIBUTE.to_string(), context)]),
        };
        save_bd_token_session(&mut redis, &session, Some(&username))
            .await
            .expect("save bd-token session");
        let loaded = load_session(&mut redis, &session_id)
            .await
            .expect("load session")
            .expect("stored session");
        assert_eq!(loaded.id, session_id);
        assert_eq!(loaded.max_inactive_interval_seconds, 3600);
        let client_store =
            brainid_bd_token::session::SessionStore::from_redis_for_login_type_with_timeout(
                redis.clone(),
                brainid_bd_token::session::CLIENT_LOGIN_TYPE,
                3600,
            );
        assert!(client_store.is_logged_in(&session_id).await);
        let info = client_store
            .manager()
            .get_token_info(&brainid_bd_token::core::TokenValue::new(&session_id))
            .await
            .expect("token info");
        assert_eq!(info.login_id.as_ref(), login_id.as_str());
        assert_eq!(info.login_type.as_ref(), "sso_client");
        assert_eq!(
            info.extra_data
                .as_ref()
                .and_then(|extra| extra.get("service"))
                .and_then(Value::as_str),
            Some("uc")
        );
        assert!(
            load_session_ids_for_username(&mut redis, &username)
                .await
                .expect("session ids")
                .contains(&session_id)
        );
        let before_touch = loaded.last_accessed_time;
        tokio::time::sleep(std::time::Duration::from_millis(20)).await;
        touch_session(&mut redis, &loaded)
            .await
            .expect("touch session");
        let touched = load_session(&mut redis, &session_id)
            .await
            .expect("load touched")
            .expect("touched session");
        assert!(touched.last_accessed_time > before_touch);
        assert!(client_store.is_logged_in(&session_id).await);
        delete_session(&mut redis, &session_id, &username)
            .await
            .expect("delete session");
        assert!(
            load_session(&mut redis, &session_id)
                .await
                .expect("load deleted")
                .is_none()
        );
        assert!(!client_store.is_logged_in(&session_id).await);
        assert!(
            load_session_ids_for_username(&mut redis, &username)
                .await
                .expect("session ids after delete")
                .is_empty()
        );

        let anonymous_id = uuid::Uuid::new_v4().to_string();
        let anonymous = StoredSession {
            id: anonymous_id.clone(),
            creation_time: now,
            last_accessed_time: now,
            max_inactive_interval_seconds: 1800,
            attributes: BTreeMap::new(),
        };
        save_bd_token_session(&mut redis, &anonymous, None)
            .await
            .expect("save anonymous session");
        assert!(
            load_session(&mut redis, &anonymous_id)
                .await
                .expect("load anonymous")
                .is_some()
        );
        assert!(!client_store.is_logged_in(&anonymous_id).await);
        delete_session(&mut redis, &anonymous_id, "")
            .await
            .expect("delete anonymous session");
        assert!(
            load_session(&mut redis, &anonymous_id)
                .await
                .expect("load after delete")
                .is_none()
        );
    }
}
