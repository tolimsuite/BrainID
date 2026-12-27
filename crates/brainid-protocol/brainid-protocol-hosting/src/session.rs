use std::sync::Arc;

use axum::http::HeaderMap;
use axum::response::{IntoResponse, Response};
use brainid_core::security::session::StoredSession;
use brainid_core::web;
use chrono::{DateTime, Local, NaiveDateTime};
use serde_json::Value;

use crate::AppState;
use crate::error::ApiError;
use crate::oidc_client::SESSION_AUTHENTICATION_ATTRIBUTE;
use crate::user::{PostgresUserStore, UserService};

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
    User(SessionView),
}

#[derive(Debug, Clone)]
pub struct AuthContext {
    pub session_id: String,
    pub session: StoredSession,
    pub user: SessionView,
}

fn parse_rfc3339_local(value: Option<&Value>) -> Option<NaiveDateTime> {
    value
        .and_then(Value::as_str)
        .and_then(|text| DateTime::parse_from_rfc3339(text).ok())
        .map(|parsed| parsed.with_timezone(&Local).naive_local())
}

pub fn session_view(session: &StoredSession) -> Option<ParsedAuthentication> {
    let value = session.attributes.get(SESSION_AUTHENTICATION_ATTRIBUTE)?;
    if value.get("authenticated").and_then(Value::as_bool) != Some(true) {
        return None;
    }
    let id = value.get("userId").and_then(Value::as_str)?.to_string();
    let username = value
        .get("username")
        .and_then(Value::as_str)
        .unwrap_or_default()
        .to_string();
    let need_change_password = value.get("needChangePassword").and_then(Value::as_bool);
    let authentication_provider = value
        .get("providerType")
        .and_then(Value::as_str)
        .map(str::to_string);
    let login_time = parse_rfc3339_local(value.get("authenticationTime"));
    let last_request = Some(
        session
            .last_accessed_time
            .with_timezone(&Local)
            .naive_local(),
    );
    Some(ParsedAuthentication::User(SessionView {
        id,
        username,
        session_id: session.id.clone(),
        need_change_password,
        login_time,
        authentication_provider,
        geo_location: None,
        user_agent: None,
        last_request,
    }))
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

fn existing_session_unauthorized_response() -> Response {
    let mut response = web::unauthorized_response();
    response.extensions_mut().remove::<web::SessionCookie>();
    response
}

pub async fn authenticate(state: &AppState, headers: &HeaderMap) -> Result<AuthContext, Response> {
    let Some(session_id) = cookies_session_id(headers) else {
        return Err(web::unauthorized_response());
    };
    let session = match state.oidc_client.store.load_session(&session_id).await {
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
        state
            .oidc_client
            .store
            .delete_session(&session_id)
            .await
            .map_err(|error| error.into_response())?;
        return Err(existing_session_unauthorized_response());
    }
    state
        .oidc_client
        .store
        .touch_session(&session_id, &view.username)
        .await
        .map_err(|error| error.into_response())?;
    Ok(AuthContext {
        session_id,
        session,
        user: view,
    })
}

pub async fn delete_session(
    state: &AppState,
    session_id: &str,
    _username: &str,
) -> Result<(), ApiError> {
    state.oidc_client.store.delete_session(session_id).await
}
