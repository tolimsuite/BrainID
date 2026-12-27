use std::collections::BTreeMap;

use chrono::{DateTime, Utc};
use redis::aio::ConnectionManager;
use serde::{Deserialize, Serialize};
use serde_json::Value;

use brainid_bd_token::session::{CLIENT_LOGIN_TYPE, STORAGE_KEY_PREFIX, SessionStore};

use crate::error::CoreError;
use crate::security::session::StoredSession;

pub const CLIENT_SESSION_ATTRIBUTE: &str = "brainid.client.session";
const LOAD_TIMEOUT_SECONDS: i64 = 18000;
const SECURITY_CONTEXT_ATTRIBUTE: &str = "BRAINID_SECURITY_CONTEXT";

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct StoredSessionDocument {
    id: String,
    #[serde(default)]
    service: String,
    creation_time: i64,
    last_accessed_time: i64,
    max_inactive_interval_seconds: i64,
    #[serde(default)]
    attributes: BTreeMap<String, Value>,
}

impl StoredSessionDocument {
    fn from_session(session: &StoredSession, service: &str) -> Self {
        Self {
            id: session.id.clone(),
            service: service.to_string(),
            creation_time: session.creation_time.timestamp_millis(),
            last_accessed_time: session.last_accessed_time.timestamp_millis(),
            max_inactive_interval_seconds: session.max_inactive_interval_seconds,
            attributes: session.attributes.clone(),
        }
    }

    fn into_session(self) -> Option<StoredSession> {
        Some(StoredSession {
            id: self.id,
            creation_time: DateTime::from_timestamp_millis(self.creation_time)?,
            last_accessed_time: DateTime::from_timestamp_millis(self.last_accessed_time)?,
            max_inactive_interval_seconds: self.max_inactive_interval_seconds,
            attributes: self.attributes,
        })
    }
}

fn client_store(redis: &ConnectionManager, timeout_seconds: i64) -> SessionStore {
    SessionStore::from_redis_for_login_type_with_timeout(
        redis.clone(),
        CLIENT_LOGIN_TYPE,
        timeout_seconds.max(1),
    )
}

fn session_document_value(session: &StoredSession, service: &str) -> Result<Value, CoreError> {
    serde_json::to_value(StoredSessionDocument::from_session(session, service))
        .map_err(CoreError::dependency)
}

fn parsed_context(attributes: &BTreeMap<String, Value>) -> Option<Value> {
    let context = attributes.get(SECURITY_CONTEXT_ATTRIBUTE)?;
    let context = match context {
        Value::String(text) => serde_json::from_str::<Value>(text).ok()?,
        other => other.clone(),
    };
    match context {
        Value::String(text) => serde_json::from_str(&text).ok(),
        other => Some(other),
    }
}

pub fn session_principal_id(attributes: &BTreeMap<String, Value>) -> Option<String> {
    let context = parsed_context(attributes)?;
    let authentication = context.get("authentication")?;
    let authentication = match authentication {
        Value::String(text) => serde_json::from_str::<Value>(text).ok()?,
        other => other.clone(),
    };
    authentication
        .get("principal")
        .and_then(|principal| principal.get("id"))
        .and_then(Value::as_str)
        .filter(|value| !value.trim().is_empty())
        .map(str::to_string)
}

pub fn session_principal_username(attributes: &BTreeMap<String, Value>) -> Option<String> {
    let context = parsed_context(attributes)?;
    let authentication = context.get("authentication")?;
    let authentication = match authentication {
        Value::String(text) => serde_json::from_str::<Value>(text).ok()?,
        other => other.clone(),
    };
    authentication
        .get("principal")
        .and_then(|principal| principal.get("username"))
        .and_then(Value::as_str)
        .filter(|value| !value.trim().is_empty())
        .map(str::to_string)
}

pub async fn save_session(
    redis: &mut ConnectionManager,
    session: &StoredSession,
    principal_username: Option<&str>,
    service: &str,
    service_url: &str,
) -> Result<(), CoreError> {
    save_session_with_device(
        redis,
        session,
        principal_username,
        service,
        service_url,
        None,
    )
    .await
}

#[allow(clippy::too_many_arguments)]
pub async fn save_session_with_device(
    redis: &mut ConnectionManager,
    session: &StoredSession,
    principal_username: Option<&str>,
    service: &str,
    service_url: &str,
    device_id: Option<&str>,
) -> Result<(), CoreError> {
    let timeout_seconds = session.max_inactive_interval_seconds.max(1);
    let store = client_store(redis, timeout_seconds);
    store
        .set_attribute(
            &session.id,
            CLIENT_SESSION_ATTRIBUTE,
            session_document_value(session, service)?,
        )
        .await
        .map_err(CoreError::dependency)?;
    let Some(username) = principal_username
        .map(str::trim)
        .filter(|value| !value.is_empty())
    else {
        return Ok(());
    };
    let Some(login_id) = session_principal_id(&session.attributes) else {
        return Err(CoreError::dependency(std::io::Error::other(
            "authenticated session is missing a security context",
        )));
    };
    let device_id = device_id.map(str::trim).filter(|value| !value.is_empty());
    let mut extra_data = serde_json::json!({
        "username": username,
        "service": service,
        "service_url": service_url,
    });
    if let Some(device_id) = device_id {
        extra_data["deviceId"] = Value::String(device_id.to_string());
    }
    store
        .establish_login_with_device(&session.id, &login_id, Some(extra_data), device_id)
        .await
        .map_err(CoreError::dependency)?;
    store
        .renew_session_timeout(&session.id, timeout_seconds)
        .await
        .map_err(CoreError::dependency)?;
    Ok(())
}

pub async fn load_session(
    redis: &mut ConnectionManager,
    session_id: &str,
    service: &str,
) -> Result<Option<StoredSession>, CoreError> {
    let store = client_store(redis, LOAD_TIMEOUT_SECONDS);
    let Some(value) = store
        .get_attribute(session_id, CLIENT_SESSION_ATTRIBUTE)
        .await
        .map_err(CoreError::dependency)?
    else {
        return Ok(None);
    };
    let Some(document) = serde_json::from_value::<StoredSessionDocument>(value).ok() else {
        return Ok(None);
    };
    if document.service != service {
        return Ok(None);
    }
    let Some(session) = document.into_session() else {
        return Ok(None);
    };
    if session.is_expired_at(Utc::now()) {
        return Ok(None);
    }
    if session_principal_id(&session.attributes).is_some() && !store.is_logged_in(session_id).await
    {
        return Ok(None);
    }
    Ok(Some(session))
}

pub async fn touch_session(
    redis: &mut ConnectionManager,
    session: &StoredSession,
    service: &str,
) -> Result<(), CoreError> {
    let timeout_seconds = session.max_inactive_interval_seconds.max(1);
    let store = client_store(redis, timeout_seconds);
    if !store.is_logged_in(&session.id).await {
        return Ok(());
    }
    let mut updated = session.clone();
    updated.last_accessed_time = Utc::now();
    let touched = async {
        store
            .set_attribute(
                &session.id,
                CLIENT_SESSION_ATTRIBUTE,
                session_document_value(&updated, service)?,
            )
            .await
            .map_err(CoreError::dependency)?;
        store
            .renew_session_timeout(&session.id, timeout_seconds)
            .await
            .map_err(CoreError::dependency)?;
        Ok(())
    }
    .await;
    if touched.is_err() && !store.is_logged_in(&session.id).await {
        return Ok(());
    }
    touched
}

pub async fn load_session_ids_for_username(
    redis: &mut ConnectionManager,
    username: &str,
    service: &str,
) -> Result<Vec<String>, CoreError> {
    let store = client_store(redis, LOAD_TIMEOUT_SECONDS);
    let active = store
        .active_sessions_for_username_in_service(username, service)
        .await
        .map_err(CoreError::dependency)?;
    Ok(active
        .into_iter()
        .map(|(session_id, _)| session_id)
        .collect())
}

pub async fn delete_service_sessions_for_username(
    redis: &mut ConnectionManager,
    username: &str,
    service: &str,
) -> Result<Vec<String>, CoreError> {
    if username.trim().is_empty() {
        return Ok(Vec::new());
    }
    let session_ids = load_session_ids_for_username(redis, username, service).await?;
    for session_id in &session_ids {
        delete_session(redis, session_id, username).await?;
    }
    Ok(session_ids)
}

pub async fn delete_session(
    redis: &mut ConnectionManager,
    session_id: &str,
    username: &str,
) -> Result<(), CoreError> {
    let store = client_store(redis, LOAD_TIMEOUT_SECONDS);
    store
        .delete_session(session_id)
        .await
        .map_err(CoreError::dependency)?;
    if !username.trim().is_empty() {
        store
            .remove_username_index(username, session_id)
            .await
            .map_err(CoreError::dependency)?;
    }
    Ok(())
}

pub async fn scan_service_session_ids(
    redis: &mut ConnectionManager,
    service: &str,
) -> Result<Vec<String>, CoreError> {
    let prefix = format!("{STORAGE_KEY_PREFIX}token:");
    let pattern = format!("{prefix}*");
    let mut cursor = "0".to_string();
    let mut ids = Vec::new();
    loop {
        let (next, keys): (String, Vec<String>) = redis::cmd("SCAN")
            .arg(&cursor)
            .arg("MATCH")
            .arg(&pattern)
            .arg("COUNT")
            .arg(500)
            .query_async(redis)
            .await
            .map_err(CoreError::dependency)?;
        for key in keys {
            let Some(raw): Option<String> = redis::cmd("GET")
                .arg(&key)
                .query_async(redis)
                .await
                .map_err(CoreError::dependency)?
            else {
                continue;
            };
            let Ok(info) = serde_json::from_str::<Value>(&raw) else {
                continue;
            };
            if info.get("login_type").and_then(Value::as_str) != Some(CLIENT_LOGIN_TYPE) {
                continue;
            }
            if info
                .get("extra_data")
                .and_then(|extra| extra.get("service"))
                .and_then(Value::as_str)
                != Some(service)
            {
                continue;
            }
            if let Some(session_id) = key.strip_prefix(&prefix)
                && !session_id.is_empty()
            {
                ids.push(session_id.to_string());
            }
        }
        if next == "0" {
            break;
        }
        cursor = next;
    }
    ids.sort();
    ids.dedup();
    Ok(ids)
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_bd_token::session::{CLIENT_LOGIN_TYPE, SessionStore};

    async fn test_redis() -> Option<ConnectionManager> {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return None;
        };
        let client = redis::Client::open(url).expect("redis url");
        Some(
            ConnectionManager::new(client)
                .await
                .expect("redis connection"),
        )
    }

    #[tokio::test]
    async fn delete_service_sessions_for_username_removes_only_the_requested_service() {
        let Some(mut redis) = test_redis().await else {
            return;
        };
        let username = format!("multi-service-{}", uuid::Uuid::new_v4());
        let login_id = format!("multi-service-user-{}", uuid::Uuid::new_v4());
        let uc_id = uuid::Uuid::new_v4().to_string();
        let mgt_id = uuid::Uuid::new_v4().to_string();
        let store = SessionStore::from_redis_for_login_type_with_timeout(
            redis.clone(),
            CLIENT_LOGIN_TYPE,
            1800,
        );
        for (id, service) in [(&uc_id, "uc"), (&mgt_id, "mgt")] {
            store
                .establish_login(
                    id,
                    &login_id,
                    Some(serde_json::json!({
                        "username": username,
                        "service": service,
                        "service_url": "http://localhost"
                    })),
                )
                .await
                .expect("establish login");
        }
        let ids = delete_service_sessions_for_username(&mut redis, &username, "uc")
            .await
            .expect("delete uc sessions");
        assert_eq!(ids, vec![uc_id.clone()]);
        assert!(!store.is_logged_in(&uc_id).await);
        assert!(store.is_logged_in(&mgt_id).await);
        delete_service_sessions_for_username(&mut redis, &username, "mgt")
            .await
            .expect("delete mgt sessions");
        assert!(!store.is_logged_in(&mgt_id).await);
    }

    #[tokio::test]
    async fn save_session_with_device_records_the_device_on_the_client_token() {
        let Some(mut redis) = test_redis().await else {
            return;
        };
        let login_id = format!("device-user-{}", uuid::Uuid::new_v4());
        let username = format!("device-username-{}", uuid::Uuid::new_v4());
        let session_id = uuid::Uuid::new_v4().to_string();
        let device_id = format!("device-{}", uuid::Uuid::new_v4());
        let attributes = BTreeMap::from([(
            SECURITY_CONTEXT_ATTRIBUTE.to_string(),
            serde_json::json!({
                "authentication": {
                    "authenticated": true,
                    "principal": { "id": login_id, "username": username }
                }
            }),
        )]);
        let now = Utc::now();
        let session = StoredSession {
            id: session_id.clone(),
            creation_time: now,
            last_accessed_time: now,
            max_inactive_interval_seconds: 3600,
            attributes,
        };
        save_session_with_device(
            &mut redis,
            &session,
            Some(&username),
            "uc",
            "http://uc.localhost:8080",
            Some(&device_id),
        )
        .await
        .expect("save device session");
        let store = SessionStore::from_redis_for_login_type_with_timeout(
            redis.clone(),
            CLIENT_LOGIN_TYPE,
            1800,
        );
        let info = store
            .manager()
            .get_token_info(&brainid_bd_token::core::TokenValue::new(&session_id))
            .await
            .expect("client token info");
        assert_eq!(info.device.as_deref(), Some(device_id.as_str()));
        let extra = info.extra_data.as_ref().expect("extra data");
        assert_eq!(extra.get("service").and_then(Value::as_str), Some("uc"));
        assert_eq!(
            extra.get("deviceId").and_then(Value::as_str),
            Some(device_id.as_str())
        );
        delete_session(&mut redis, &session_id, &username)
            .await
            .expect("cleanup device session");
        assert!(!store.is_logged_in(&session_id).await);
    }
}
