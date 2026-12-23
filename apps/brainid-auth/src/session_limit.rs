use std::collections::BTreeMap;

use async_trait::async_trait;
use brainid_support::exception::BrainIdException;
use chrono::{DateTime, Utc};
use serde_json::Value;

pub const SESSION_NAMESPACE: &str = "brainid:auth:session";
/// Spring Session's `SpringSessionBackedSessionInformation.EXPIRED` attribute name. Sessions
/// marked with it are skipped by the session registry and rejected by `ConcurrentSessionFilter`.
pub const EXPIRED_SESSION_ATTRIBUTE: &str =
    "org.springframework.session.security.SpringSessionBackedSessionInformation.EXPIRED";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ConcurrentSessionInfo {
    pub username: Option<String>,
    pub authenticated: bool,
    pub expired: bool,
    pub last_accessed: Option<DateTime<Utc>>,
}

#[async_trait]
pub trait ConcurrentSessionStore: Send + Sync {
    async fn session_ids(&self) -> Result<Vec<String>, BrainIdException>;
    async fn session_info(
        &self,
        session_id: &str,
    ) -> Result<Option<ConcurrentSessionInfo>, BrainIdException>;
    async fn mark_expired(&self, session_id: &str) -> Result<(), BrainIdException>;
}

pub fn is_expired_marker(value: &Value) -> bool {
    match value {
        Value::Bool(flag) => *flag,
        Value::String(text) => text == "true" || text == "\"true\"",
        _ => false,
    }
}

fn parse_timestamp(value: Option<&Value>) -> Option<DateTime<Utc>> {
    value
        .and_then(Value::as_str)
        .and_then(|text| DateTime::parse_from_rfc3339(text).ok())
        .map(|parsed| parsed.with_timezone(&Utc))
}

fn parse_spring_context(value: &Value) -> Option<(bool, Option<String>)> {
    let authentication = value.get("authentication")?;
    let authenticated = authentication
        .get("authenticated")
        .and_then(Value::as_bool)
        .unwrap_or(true);
    let username = authentication
        .get("principal")
        .and_then(|principal| principal.get("username"))
        .and_then(Value::as_str)
        .map(str::to_string);
    Some((authenticated, username))
}

/// Parses this app's JSON session document (attributes map) into the registry view.
pub fn parse_document_session(session_id: &str, raw: &str) -> Option<ConcurrentSessionInfo> {
    let _ = session_id;
    let document: Value = serde_json::from_str(raw).ok()?;
    let attributes = document.get("attributes")?;
    let expired = attributes
        .get(EXPIRED_SESSION_ATTRIBUTE)
        .is_some_and(is_expired_marker);
    let authentication = attributes.get("brainid.auth.authentication");
    let (authenticated, username, last_accessed) = match authentication {
        Some(value) if value.get("authenticated").and_then(Value::as_bool) == Some(true) => (
            true,
            value
                .get("username")
                .and_then(Value::as_str)
                .map(str::to_string),
            parse_timestamp(value.get("lastAccessTime"))
                .or_else(|| parse_timestamp(value.get("authenticationTime"))),
        ),
        _ => match attributes
            .get("SPRING_SECURITY_CONTEXT")
            .and_then(parse_spring_context)
        {
            Some((authenticated, username)) => (authenticated, username, None),
            None => (false, None, None),
        },
    };
    Some(ConcurrentSessionInfo {
        username,
        authenticated,
        expired,
        last_accessed,
    })
}

/// Parses a Spring Session Redis hash (Java-compatible session layout).
pub fn parse_hash_session(
    session_id: &str,
    entries: &BTreeMap<String, String>,
) -> Option<ConcurrentSessionInfo> {
    let _ = session_id;
    let expired = entries
        .get(&format!("sessionAttr:{EXPIRED_SESSION_ATTRIBUTE}"))
        .map(|raw| is_expired_marker(&Value::String(raw.clone())))
        .unwrap_or(false);
    let last_accessed = entries
        .get("lastAccessedTime")
        .and_then(|text| text.parse::<i64>().ok())
        .and_then(DateTime::<Utc>::from_timestamp_millis);
    let custom = entries
        .get("sessionAttr:brainid.auth.authentication")
        .and_then(|raw| serde_json::from_str::<Value>(raw).ok());
    let spring = entries
        .get("sessionAttr:SPRING_SECURITY_CONTEXT")
        .and_then(|raw| serde_json::from_str::<Value>(raw).ok());
    let (authenticated, username) = match custom.as_ref() {
        Some(value) if value.get("authenticated").and_then(Value::as_bool) == Some(true) => (
            true,
            value
                .get("username")
                .and_then(Value::as_str)
                .map(str::to_string),
        ),
        _ => spring
            .as_ref()
            .and_then(parse_spring_context)
            .unwrap_or((false, None)),
    };
    Some(ConcurrentSessionInfo {
        username,
        authenticated,
        expired,
        last_accessed,
    })
}

/// Port of `ConcurrentSessionControlAuthenticationStrategy.allowableSessionsExceeded`: when the
/// user already holds at least `maximum_sessions` unexpired sessions, the least recently used
/// sessions are marked expired so adding the current session keeps the total at the maximum.
pub async fn enforce_concurrent_session_limit<S: ConcurrentSessionStore + ?Sized>(
    store: &S,
    username: &str,
    current_session_id: &str,
    maximum_sessions: i64,
) -> Result<usize, BrainIdException> {
    if maximum_sessions <= 0 || username.trim().is_empty() {
        return Ok(0);
    }
    let mut candidates: Vec<(bool, DateTime<Utc>, String)> = Vec::new();
    for session_id in store.session_ids().await? {
        if session_id == current_session_id {
            continue;
        }
        let Some(info) = store.session_info(&session_id).await? else {
            continue;
        };
        if !info.authenticated || info.expired || info.username.as_deref() != Some(username) {
            continue;
        }
        candidates.push((
            info.last_accessed.is_some(),
            info.last_accessed.unwrap_or(DateTime::<Utc>::UNIX_EPOCH),
            session_id,
        ));
    }
    if (candidates.len() as i64) < maximum_sessions {
        return Ok(0);
    }
    candidates.sort();
    let expire_count = (candidates.len() as i64 - maximum_sessions + 1) as usize;
    for (_, _, session_id) in candidates.iter().take(expire_count) {
        store.mark_expired(session_id).await?;
    }
    Ok(expire_count.min(candidates.len()))
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use super::*;

    #[derive(Default)]
    struct MemorySessions {
        sessions: Mutex<HashMap<String, ConcurrentSessionInfo>>,
    }

    impl MemorySessions {
        fn insert(&self, id: &str, username: &str, last_accessed: Option<i64>, expired: bool) {
            self.sessions.lock().unwrap().insert(
                id.to_string(),
                ConcurrentSessionInfo {
                    username: Some(username.to_string()),
                    authenticated: true,
                    expired,
                    last_accessed: last_accessed.and_then(DateTime::<Utc>::from_timestamp_millis),
                },
            );
        }
    }

    #[async_trait]
    impl ConcurrentSessionStore for MemorySessions {
        async fn session_ids(&self) -> Result<Vec<String>, BrainIdException> {
            Ok(self.sessions.lock().unwrap().keys().cloned().collect())
        }
        async fn session_info(
            &self,
            session_id: &str,
        ) -> Result<Option<ConcurrentSessionInfo>, BrainIdException> {
            Ok(self.sessions.lock().unwrap().get(session_id).cloned())
        }
        async fn mark_expired(&self, session_id: &str) -> Result<(), BrainIdException> {
            if let Some(info) = self.sessions.lock().unwrap().get_mut(session_id) {
                info.expired = true;
            }
            Ok(())
        }
    }

    fn expired_ids(store: &MemorySessions) -> Vec<String> {
        let mut ids: Vec<String> = store
            .sessions
            .lock()
            .unwrap()
            .iter()
            .filter(|(_, info)| info.expired)
            .map(|(id, _)| id.clone())
            .collect();
        ids.sort();
        ids
    }

    #[tokio::test]
    async fn no_expiry_below_the_limit_or_for_a_non_positive_maximum() {
        let store = MemorySessions::default();
        store.insert("other", "alice", Some(1), false);
        assert_eq!(
            enforce_concurrent_session_limit(&store, "alice", "current", 2)
                .await
                .unwrap(),
            0
        );
        store.insert("old", "alice", Some(2), false);
        assert_eq!(
            enforce_concurrent_session_limit(&store, "alice", "current", -1)
                .await
                .unwrap(),
            0
        );
        assert_eq!(
            enforce_concurrent_session_limit(&store, "alice", "current", 0)
                .await
                .unwrap(),
            0
        );
        assert!(expired_ids(&store).is_empty());
    }

    #[tokio::test]
    async fn expires_the_least_recently_used_session_when_the_limit_is_reached() {
        let store = MemorySessions::default();
        store.insert("newer", "alice", Some(200), false);
        store.insert("older", "alice", Some(100), false);
        store.insert("bob", "bob", Some(1), false);
        store.insert("gone", "alice", Some(1), true);
        assert_eq!(
            enforce_concurrent_session_limit(&store, "alice", "current", 2)
                .await
                .unwrap(),
            1
        );
        assert_eq!(expired_ids(&store), vec!["gone", "older"]);
        assert!(!store.sessions.lock().unwrap()["newer"].expired);
        assert!(!store.sessions.lock().unwrap()["bob"].expired);
    }

    #[tokio::test]
    async fn expires_the_oldest_surplus_sessions_when_over_the_limit() {
        let store = MemorySessions::default();
        store.insert("one", "alice", Some(100), false);
        store.insert("two", "alice", Some(200), false);
        store.insert("three", "alice", Some(300), false);
        store.insert("current", "alice", Some(400), false);
        assert_eq!(
            enforce_concurrent_session_limit(&store, "alice", "current", 2)
                .await
                .unwrap(),
            2
        );
        assert_eq!(expired_ids(&store), vec!["one", "two"]);
        assert!(!store.sessions.lock().unwrap()["current"].expired);
    }

    #[tokio::test]
    async fn a_session_without_last_access_is_treated_as_the_oldest() {
        let store = MemorySessions::default();
        store.insert("unknown", "alice", None, false);
        store.insert("known", "alice", Some(1), false);
        enforce_concurrent_session_limit(&store, "alice", "current", 1)
            .await
            .unwrap();
        assert_eq!(expired_ids(&store), vec!["known", "unknown"]);
    }

    #[test]
    fn parses_document_sessions_with_expired_marker_and_last_access() {
        let raw = serde_json::json!({
            "attributes": {
                "brainid.auth.authentication": {
                    "authenticated": true,
                    "username": "alice",
                    "lastAccessTime": "2026-12-22T10:00:00Z"
                },
                EXPIRED_SESSION_ATTRIBUTE: true
            }
        })
        .to_string();
        let parsed = parse_document_session("s1", &raw).unwrap();
        assert!(parsed.authenticated);
        assert!(parsed.expired);
        assert_eq!(parsed.username.as_deref(), Some("alice"));
        assert_eq!(
            parsed.last_accessed.unwrap().to_rfc3339(),
            "2026-12-22T10:00:00+00:00"
        );
        let anonymous = serde_json::json!({"attributes": {}}).to_string();
        let parsed = parse_document_session("s2", &anonymous).unwrap();
        assert!(!parsed.authenticated);
        assert!(!parsed.expired);
        assert!(parsed.username.is_none());
    }

    #[test]
    fn parses_spring_hash_sessions_with_principal_and_expired_attribute() {
        let entries = BTreeMap::from([
            (
                "sessionAttr:SPRING_SECURITY_CONTEXT".to_string(),
                serde_json::json!({
                    "authentication": {
                        "authenticated": true,
                        "principal": {"username": "alice"}
                    }
                })
                .to_string(),
            ),
            ("lastAccessedTime".to_string(), "1700000000000".to_string()),
            (
                format!("sessionAttr:{EXPIRED_SESSION_ATTRIBUTE}"),
                "true".to_string(),
            ),
        ]);
        let parsed = parse_hash_session("s1", &entries).unwrap();
        assert!(parsed.authenticated);
        assert!(parsed.expired);
        assert_eq!(parsed.username.as_deref(), Some("alice"));
        assert_eq!(
            parsed.last_accessed.unwrap().timestamp_millis(),
            1_700_000_000_000
        );
    }
}
