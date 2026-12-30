use std::collections::HashSet;
use std::sync::Arc;

use axum::extract::{Query, State};
use axum::http::HeaderMap;
use axum::response::{IntoResponse, Response};
use brainid_bd_token::session::{CLIENT_LOGIN_TYPE, SessionStore};
use brainid_communal::entity::account::UserEntity;
use brainid_core::security::session::StoredSession;
use brainid_core::web;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use brainid_support::util::desensitization;
use chrono::{DateTime, Local, NaiveDate, NaiveDateTime, NaiveTime};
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
        app_code: Some("uc".to_string()),
        login_type: Some(CLIENT_LOGIN_TYPE.to_string()),
        device_id,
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

pub async fn session_list_handler(
    State(state): State<AppState>,
    headers: HeaderMap,
) -> Result<Response, Response> {
    let auth = authenticate(&state, &headers).await?;
    let mut redis = state.redis.clone();
    let sessions = load_principal_sessions(&mut redis, &auth.user.username)
        .await
        .map_err(|error| error.into_response())?;
    let token_store = SessionStore::from_redis_for_login_type(redis.clone(), CLIENT_LOGIN_TYPE);
    let mut list = Vec::new();
    for session in &sessions {
        let Some(ParsedAuthentication::User(view)) = session_view(session) else {
            continue;
        };
        if view.session_id == auth.session_id {
            continue;
        }
        let device_id = token_store
            .session_device_id(&view.session_id)
            .await
            .map_err(|error| ApiError::from(error).into_response())?;
        list.push(to_online_session_with_device(&view, device_id));
    }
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
    let device_selection =
        !parse_device_ids(query.device_ids.as_deref(), query.device_id.as_deref()).is_empty();
    let selected = selected_owned_sessions(&state, &auth, &query, false).await?;
    if device_selection {
        revoke_owned_device_sessions(&state, &auth.user.id, &auth.user.username, &selected)
            .await
            .map_err(|error| error.into_response())?;
    } else {
        revoke_owned_sessions(&state, &auth.user.username, &selected)
            .await
            .map_err(|error| error.into_response())?;
    }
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
    let selected = selected_owned_sessions(&state, &auth, &query, true).await?;
    revoke_owned_device_sessions(&state, &auth.user.id, &auth.user.username, &selected)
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

async fn owned_session_device_ids(
    token_store: &SessionStore,
    sessions: &[StoredSession],
) -> Result<Vec<(String, Option<String>)>, ApiError> {
    let mut owned = Vec::with_capacity(sessions.len());
    for session in sessions {
        let device_id = token_store.session_device_id(&session.id).await?;
        owned.push((session.id.clone(), device_id));
    }
    Ok(owned)
}

async fn selected_owned_sessions(
    state: &AppState,
    auth: &AuthContext,
    query: &SessionRemoveQuery,
    device_only: bool,
) -> Result<Vec<String>, Response> {
    let mut redis = state.redis.clone();
    let owned = load_principal_sessions(&mut redis, &auth.user.username)
        .await
        .map_err(|error| error.into_response())?;
    let owned_ids: Vec<String> = owned.iter().map(|session| session.id.clone()).collect();
    let device_ids = parse_device_ids(query.device_ids.as_deref(), query.device_id.as_deref());
    let has_session_ids = query
        .session_ids
        .as_deref()
        .is_some_and(|value| !value.trim().is_empty());
    if device_only && device_ids.is_empty() {
        return Err(ApiError::from(BrainIdException::with_status(
            Messages::get0("error.uc.session.device_id_required"),
            400,
        ))
        .into_response());
    }
    if !device_only && !has_session_ids && device_ids.is_empty() {
        return Err(ApiError::from(BrainIdException::with_status(
            Messages::get0("error.uc.session.id_required"),
            400,
        ))
        .into_response());
    }
    let mut selected = Vec::new();
    if !device_only && has_session_ids {
        selected = select_sessions_to_expire(
            query.session_ids.as_deref(),
            Some(&auth.session_id),
            &owned_ids,
        )
        .map_err(|error| ApiError::from(error).into_response())?;
    }
    if !device_ids.is_empty() {
        let token_store = SessionStore::from_redis_for_login_type(redis.clone(), CLIENT_LOGIN_TYPE);
        let owned_devices = owned_session_device_ids(&token_store, &owned)
            .await
            .map_err(|error| error.into_response())?;
        selected.extend(select_device_sessions(
            &device_ids,
            Some(&auth.session_id),
            &owned_devices,
        ));
    }
    selected.sort();
    selected.dedup();
    Ok(selected)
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
) -> Result<(), ApiError> {
    let mut redis = state.redis.clone();
    let mut revoked = Vec::new();
    for session_id in session_ids {
        crate::logout_notification::terminate_central_session(state, session_id, username).await;
        delete_session(&mut redis, session_id, username).await?;
        revoked.push(session_id.clone());
    }
    notify_and_enqueue_uc_revoked_sessions(state, &revoked).await;
    Ok(())
}

async fn revoke_owned_device_sessions(
    state: &AppState,
    user_id: &str,
    username: &str,
    session_ids: &[String],
) -> Result<(), ApiError> {
    let mut redis = state.redis.clone();
    let token_store = SessionStore::from_redis_for_login_type(redis.clone(), CLIENT_LOGIN_TYPE);
    let mut device_ids = Vec::new();
    for session_id in session_ids {
        let Some(device_id) = token_store
            .session_device_id(session_id)
            .await
            .map_err(ApiError::from)?
        else {
            continue;
        };
        if !device_ids.contains(&device_id) {
            device_ids.push(device_id);
        }
    }
    let mut revoked = Vec::new();
    for device_id in device_ids {
        let ids = token_store
            .terminate_device_sessions(user_id, &device_id)
            .await
            .map_err(ApiError::from)?;
        revoked.extend(ids);
    }
    for session_id in session_ids {
        crate::logout_notification::terminate_central_session(state, session_id, username).await;
        delete_session(&mut redis, session_id, username).await?;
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

    use chrono::Utc;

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
        revoke_owned_sessions(&state, &username, std::slice::from_ref(&uc_session_id))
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
        revoke_owned_sessions(&state, &username, std::slice::from_ref(&uc_session_id))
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
