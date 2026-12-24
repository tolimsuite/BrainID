//! `GET /apis/brainid.tolim.cn/v1/public_secret` (shared `PublicSecretEndpoint` bean from
//! brainid-core). legacy exposes it on mgt as well; the Rust mgt port previously missed it.

use axum::extract::{Query, State};
use axum::http::HeaderMap;
use axum::response::{IntoResponse, Response};
use brainid_core::web;
use brainid_support::crypto::generate_aes_key;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use chrono::Utc;
use serde::Deserialize;
use serde_json::json;
use uuid::Uuid;

use crate::admin_guard::cookies_session_id;
use crate::handlers::ApiError;
use crate::oidc_client::{DEFAULT_SESSION_MAX_INACTIVE_SECONDS, SessionToSave};
use crate::state::AppState;

const LOGIN_SECRET_ATTR: &str = "BRAINID_LOGIN_SECRET";
const ENCRYPT_SECRET_ATTR: &str = "BRAINID_ENCRYPT_SECRET";

#[derive(Debug, Deserialize)]
pub struct PublicSecretQuery {
    #[serde(rename = "type")]
    secret_type: Option<String>,
}

fn type_violation() -> Response {
    ApiError(BrainIdException::with_status(
        Messages::get0("validation.core.secret.type_required"),
        400,
    ))
    .into_response()
}

pub async fn public_secret(
    State(state): State<AppState>,
    headers: HeaderMap,
    Query(query): Query<PublicSecretQuery>,
) -> Response {
    let (attr, mapped) = match query.secret_type.as_deref() {
        Some("login") => ("login", LOGIN_SECRET_ATTR),
        Some("encrypt") => ("encrypt", ENCRYPT_SECRET_ATTR),
        _ => return type_violation(),
    };

    let key = generate_aes_key();
    let cookie_session = cookies_session_id(&headers);
    let existing = match cookie_session.as_deref() {
        Some(session_id) => match state.oidc_client.store.load_session(session_id).await {
            Ok(session) => session,
            Err(error) => {
                tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.mgt.public_secret.session_load_failed"));
                return ApiError(BrainIdException::new(Messages::get0(
                    "error.mgt.common.operation_failed",
                )))
                .into_response();
            }
        },
        None => None,
    };
    let session_id = match &existing {
        Some(session) => session.id.clone(),
        None => Uuid::new_v4().to_string(),
    };
    let now = Utc::now();
    let mut attributes = existing
        .as_ref()
        .map(|session| session.attributes.clone())
        .unwrap_or_default();
    attributes.insert(attr.to_string(), json!(key));
    attributes.insert(mapped.to_string(), json!(key));
    let save = SessionToSave {
        creation_time: existing
            .as_ref()
            .map(|session| session.creation_time)
            .unwrap_or(now),
        last_accessed_time: now,
        max_inactive_interval_seconds: existing
            .as_ref()
            .map(|session| session.max_inactive_interval_seconds)
            .filter(|value| *value > 0)
            .unwrap_or(DEFAULT_SESSION_MAX_INACTIVE_SECONDS),
        attributes: &attributes,
        principal_username: None,
    };
    if let Err(error) = state
        .oidc_client
        .store
        .save_session(&session_id, &save)
        .await
    {
        tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.mgt.public_secret.session_save_failed"));
        return ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        )))
        .into_response();
    }

    let mut response = web::json_response(&ApiRestResult::ok(json!({ "secret": key })));
    if existing.is_none() {
        response
            .extensions_mut()
            .insert(web::SessionCookie(session_id));
    }
    response
}
