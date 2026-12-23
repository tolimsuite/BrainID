use std::collections::BTreeMap;
use std::sync::Arc;

use brainid_communal::constant::config_bean_name_constants::DEFAULT_SECURITY_FILTER_CHAIN;
use chrono::{DateTime, Local, NaiveDateTime, TimeDelta, Utc};
use serde::{Deserialize, Serialize};

use crate::error::CoreError;
use crate::security::configurer::resolve_session_valid_time;
use crate::setting::{SettingRepository, has_text};

pub const CREATION_TIME_KEY: &str = "creationTime";
pub const LAST_ACCESSED_TIME_KEY: &str = "lastAccessedTime";
pub const MAX_INACTIVE_INTERVAL_KEY: &str = "maxInactiveInterval";
pub const ATTRIBUTE_PREFIX: &str = "sessionAttr:";
const SPRING_SECURITY_CONTEXT: &str = "SPRING_SECURITY_CONTEXT";
pub const PRINCIPAL_NAME_INDEX_NAME: &str =
    "org.springframework.session.FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME";

mod optional_local_date_time {
    use chrono::NaiveDateTime;
    use serde::{Deserialize, Deserializer, Serializer};

    const FORMAT: &str = "%Y-%m-%d %H:%M:%S";

    pub fn serialize<S>(value: &Option<NaiveDateTime>, serializer: S) -> Result<S::Ok, S::Error>
    where
        S: Serializer,
    {
        match value {
            Some(value) => serializer.serialize_some(&value.format(FORMAT).to_string()),
            None => serializer.serialize_none(),
        }
    }

    pub fn deserialize<'de, D>(deserializer: D) -> Result<Option<NaiveDateTime>, D::Error>
    where
        D: Deserializer<'de>,
    {
        let raw = Option::<String>::deserialize(deserializer)?;
        raw.map(|value| {
            NaiveDateTime::parse_from_str(&value, FORMAT).map_err(serde::de::Error::custom)
        })
        .transpose()
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Session {
    pub session_id: Option<String>,
    pub id: String,
    pub username: String,
    pub geo_location: Option<serde_json::Value>,
    pub user_agent: Option<serde_json::Value>,
    pub user_type: Option<String>,
    pub authentication_provider: Option<String>,
    #[serde(default, with = "optional_local_date_time")]
    pub authentication_time: Option<NaiveDateTime>,
    #[serde(default, with = "optional_local_date_time")]
    pub last_request_time: Option<NaiveDateTime>,
}

impl Session {
    pub fn new(id: impl Into<String>, username: impl Into<String>) -> Self {
        Self {
            session_id: None,
            id: id.into(),
            username: username.into(),
            geo_location: None,
            user_agent: None,
            user_type: None,
            authentication_provider: None,
            authentication_time: None,
            last_request_time: None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct StoredSession {
    pub id: String,
    pub creation_time: DateTime<Utc>,
    pub last_accessed_time: DateTime<Utc>,
    pub max_inactive_interval_seconds: i64,
    pub attributes: BTreeMap<String, serde_json::Value>,
}

fn number_to_i64(value: &serde_json::Value) -> Option<i64> {
    value
        .as_i64()
        .or_else(|| value.as_str().and_then(|text| text.parse().ok()))
        .or_else(|| {
            value
                .as_f64()
                .filter(|number| number.fract() == 0.0)
                .map(|number| number as i64)
        })
}

impl StoredSession {
    pub fn from_redis_hash(
        id: &str,
        entries: &BTreeMap<String, serde_json::Value>,
    ) -> Option<Self> {
        let creation_time =
            DateTime::from_timestamp_millis(number_to_i64(entries.get(CREATION_TIME_KEY)?)?)?;
        let last_accessed_time =
            DateTime::from_timestamp_millis(number_to_i64(entries.get(LAST_ACCESSED_TIME_KEY)?)?)?;
        let max_inactive_interval_seconds = number_to_i64(entries.get(MAX_INACTIVE_INTERVAL_KEY)?)?;
        let attributes = entries
            .iter()
            .filter_map(|(key, value)| {
                key.strip_prefix(ATTRIBUTE_PREFIX)
                    .map(|name| (name.to_string(), value.clone()))
            })
            .collect();
        Some(Self {
            id: id.to_string(),
            creation_time,
            last_accessed_time,
            max_inactive_interval_seconds,
            attributes,
        })
    }

    pub fn is_expired_at(&self, now: DateTime<Utc>) -> bool {
        if self.max_inactive_interval_seconds < 0 {
            return false;
        }
        let Some(interval) = TimeDelta::try_seconds(self.max_inactive_interval_seconds) else {
            return true;
        };
        now.checked_sub_signed(interval)
            .is_some_and(|threshold| threshold >= self.last_accessed_time)
    }

    fn session_details(&self) -> Option<Session> {
        let value = self.attributes.get(SPRING_SECURITY_CONTEXT)?;
        let context: StoredSecurityContext = serde_json::from_value(value.clone()).ok()?;
        let authentication = context.authentication?;
        let details = authentication.details?;
        let mut session = Session::new(
            authentication.principal.id,
            authentication.principal.username,
        );
        session.session_id = Some(self.id.clone());
        session.last_request_time =
            Some(self.last_accessed_time.with_timezone(&Local).naive_local());
        session.authentication_time = details.authentication_time;
        session.authentication_provider = details.authentication_provider;
        session.user_type = authentication.principal.user_type;
        session.geo_location = details.geo_location;
        session.user_agent = details.user_agent;
        Some(session)
    }
}

#[derive(Deserialize)]
struct StoredSecurityContext {
    authentication: Option<StoredAuthentication>,
}

#[derive(Deserialize)]
struct StoredAuthentication {
    principal: StoredPrincipal,
    details: Option<StoredAuthenticationDetails>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct StoredPrincipal {
    id: String,
    username: String,
    user_type: Option<String>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct StoredAuthenticationDetails {
    #[serde(default, with = "optional_local_date_time")]
    authentication_time: Option<NaiveDateTime>,
    authentication_provider: Option<String>,
    geo_location: Option<serde_json::Value>,
    user_agent: Option<serde_json::Value>,
}

pub trait SessionRedisStore: Send + Sync {
    fn hash_get_all(&self, key: &str) -> Result<BTreeMap<String, serde_json::Value>, CoreError>;
    fn set_members(&self, key: &str) -> Result<Vec<String>, CoreError>;
    fn keys_with_prefix(&self, prefix: &str) -> Result<Vec<String>, CoreError>;
    fn delete(&self, key: &str) -> Result<(), CoreError>;
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SessionInformation {
    pub session_id: String,
    pub principal: String,
    pub expired: bool,
}

pub trait SessionRegistry: Send + Sync {
    fn get_all_sessions(
        &self,
        principal: &str,
        include_expired: bool,
    ) -> Result<Vec<SessionInformation>, CoreError>;

    fn remove_session_information(&self, session_id: &str) -> Result<(), CoreError>;
}

pub struct ClusterSessionRegistry {
    namespace: String,
    store: Arc<dyn SessionRedisStore>,
}

impl ClusterSessionRegistry {
    pub fn new(namespace: impl Into<String>, store: Arc<dyn SessionRedisStore>) -> Self {
        Self {
            namespace: namespace.into(),
            store,
        }
    }

    pub fn namespace(&self) -> &str {
        &self.namespace
    }

    pub fn principal_key_prefix(&self) -> String {
        format!("{}:index:{PRINCIPAL_NAME_INDEX_NAME}:", self.namespace)
    }

    pub fn principal_key(&self, principal_name: &str) -> String {
        format!("{}{principal_name}", self.principal_key_prefix())
    }

    pub fn session_key_prefix(&self) -> String {
        format!("{}:sessions:", self.namespace)
    }

    fn session_key(&self, session_id: &str) -> String {
        format!("{}{session_id}", self.session_key_prefix())
    }

    pub fn get_session_ids(&self, principal_name: &str) -> Result<Vec<String>, CoreError> {
        self.store.set_members(&self.principal_key(principal_name))
    }

    pub fn get_session_list(&self, session_ids: &[String]) -> Result<Vec<Session>, CoreError> {
        self.get_session_list_at(session_ids, Utc::now())
    }

    pub fn get_session_list_at(
        &self,
        session_ids: &[String],
        now: DateTime<Utc>,
    ) -> Result<Vec<Session>, CoreError> {
        let mut sessions = Vec::new();
        for session_id in session_ids {
            let entries = self.store.hash_get_all(&self.session_key(session_id))?;
            if entries.is_empty() {
                continue;
            }
            let Some(stored) = StoredSession::from_redis_hash(session_id, &entries) else {
                continue;
            };
            if stored.is_expired_at(now) {
                continue;
            }
            if let Some(details) = stored.session_details() {
                sessions.push(details);
            }
        }
        Ok(sessions)
    }

    pub fn get_session_list_for_username(&self, username: &str) -> Result<Vec<Session>, CoreError> {
        let session_ids = self.get_session_ids(username)?;
        if session_ids.is_empty() {
            return Ok(Vec::new());
        }
        self.get_session_list(&session_ids)
    }

    pub fn get_all_principals(&self) -> Result<Vec<Session>, CoreError> {
        let prefix = self.principal_key_prefix();
        let keys = self.store.keys_with_prefix(&prefix)?;
        let mut session_ids = Vec::new();
        for key in keys {
            let principal_name = key.strip_prefix(&prefix).unwrap_or(&key);
            session_ids.extend(self.get_session_ids(principal_name)?);
        }
        self.get_session_list(&session_ids)
    }

    pub fn delete_session(&self, session_id: &str) -> Result<(), CoreError> {
        self.store.delete(&self.session_key(session_id))
    }
}

impl SessionRegistry for ClusterSessionRegistry {
    fn get_all_sessions(
        &self,
        principal: &str,
        include_expired: bool,
    ) -> Result<Vec<SessionInformation>, CoreError> {
        let now = Utc::now();
        let mut sessions = Vec::new();
        for session_id in self.get_session_ids(principal)? {
            let entries = self.store.hash_get_all(&self.session_key(&session_id))?;
            if entries.is_empty() {
                continue;
            }
            let Some(stored) = StoredSession::from_redis_hash(&session_id, &entries) else {
                continue;
            };
            let expired = stored.is_expired_at(now);
            if expired && !include_expired {
                continue;
            }
            sessions.push(SessionInformation {
                session_id,
                principal: principal.to_string(),
                expired,
            });
        }
        Ok(sessions)
    }

    fn remove_session_information(&self, session_id: &str) -> Result<(), CoreError> {
        self.delete_session(session_id)
    }
}

pub struct SsoSessionManager {
    session_registry: Arc<dyn SessionRegistry>,
}

impl SsoSessionManager {
    pub fn new(session_registry: Arc<dyn SessionRegistry>) -> Self {
        Self { session_registry }
    }

    pub fn terminate_user_sessions(&self, username: &str) -> Result<(), CoreError> {
        if !has_text(username) {
            return Ok(());
        }
        for session in self.session_registry.get_all_sessions(username, false)? {
            self.session_registry
                .remove_session_information(&session.session_id)?;
        }
        Ok(())
    }
}

pub trait SessionValiditySession {
    fn max_inactive_interval_seconds(&self) -> i64;
    fn set_max_inactive_interval_seconds(&mut self, seconds: i64);
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SessionTimeout {
    max_inactive_interval_seconds: i64,
}

impl SessionTimeout {
    pub fn new(max_inactive_interval_seconds: i64) -> Self {
        Self {
            max_inactive_interval_seconds,
        }
    }

    pub fn seconds(&self) -> i64 {
        self.max_inactive_interval_seconds
    }
}

impl SessionValiditySession for SessionTimeout {
    fn max_inactive_interval_seconds(&self) -> i64 {
        self.max_inactive_interval_seconds
    }

    fn set_max_inactive_interval_seconds(&mut self, seconds: i64) {
        self.max_inactive_interval_seconds = seconds;
    }
}

pub struct SessionValidityFilter {
    setting_repository: Arc<dyn SettingRepository>,
    session_valid_time_seconds: i64,
}

impl SessionValidityFilter {
    pub fn new(setting_repository: Arc<dyn SettingRepository>) -> Result<Self, CoreError> {
        let session_valid_time_seconds = resolve_session_valid_time(setting_repository.as_ref())?;
        Ok(Self {
            setting_repository,
            session_valid_time_seconds,
        })
    }

    pub fn session_valid_time_seconds(&self) -> i64 {
        self.session_valid_time_seconds
    }

    pub fn apply(&self, session: Option<&mut dyn SessionValiditySession>) {
        if let Some(session) = session
            && session.max_inactive_interval_seconds() != self.session_valid_time_seconds
        {
            session.set_max_inactive_interval_seconds(self.session_valid_time_seconds);
        }
    }

    pub fn on_refresh(&mut self, event_name: Option<&str>) -> Result<(), CoreError> {
        if event_name.is_none() || event_name == Some(DEFAULT_SECURITY_FILTER_CHAIN) {
            self.session_valid_time_seconds =
                resolve_session_valid_time(self.setting_repository.as_ref())?;
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use brainid_communal::constant::config_bean_name_constants::DEFAULT_SECURITY_FILTER_CHAIN;
    use chrono::NaiveDate;
    use serde_json::json;

    use super::*;
    use crate::setting::security_setting_constants::SECURITY_BASIC_SESSION_VALID_TIME;

    struct MemorySettings {
        value: Mutex<Option<String>>,
    }

    impl MemorySettings {
        fn new(value: Option<&str>) -> Self {
            Self {
                value: Mutex::new(value.map(str::to_string)),
            }
        }

        fn set(&self, value: &str) {
            *self.value.lock().unwrap() = Some(value.to_string());
        }
    }

    impl SettingRepository for MemorySettings {
        fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
            if name == SECURITY_BASIC_SESSION_VALID_TIME {
                return Ok(self.value.lock().unwrap().clone());
            }
            Ok(None)
        }

        fn save(&self, _name: &str, _value: &str) -> Result<(), CoreError> {
            Ok(())
        }
    }

    #[derive(Default)]
    struct RecordingRegistry {
        sessions: Vec<SessionInformation>,
        get_calls: Mutex<Vec<(String, bool)>>,
        removed: Mutex<Vec<String>>,
    }

    impl SessionRegistry for RecordingRegistry {
        fn get_all_sessions(
            &self,
            principal: &str,
            include_expired: bool,
        ) -> Result<Vec<SessionInformation>, CoreError> {
            self.get_calls
                .lock()
                .unwrap()
                .push((principal.to_string(), include_expired));
            Ok(self.sessions.clone())
        }

        fn remove_session_information(&self, session_id: &str) -> Result<(), CoreError> {
            self.removed.lock().unwrap().push(session_id.to_string());
            Ok(())
        }
    }

    #[test]
    fn removes_every_sso_session_for_the_user() {
        let registry = Arc::new(RecordingRegistry {
            sessions: vec![
                SessionInformation {
                    session_id: "auth-session-1".to_string(),
                    principal: "alice".to_string(),
                    expired: false,
                },
                SessionInformation {
                    session_id: "auth-session-2".to_string(),
                    principal: "alice".to_string(),
                    expired: false,
                },
            ],
            ..RecordingRegistry::default()
        });
        let manager = SsoSessionManager::new(registry.clone());
        manager.terminate_user_sessions("alice").unwrap();
        assert_eq!(
            registry.get_calls.lock().unwrap().as_slice(),
            &[("alice".to_string(), false)]
        );
        assert_eq!(
            registry.removed.lock().unwrap().as_slice(),
            &["auth-session-1".to_string(), "auth-session-2".to_string()]
        );
    }

    #[test]
    fn ignores_blank_username() {
        let registry = Arc::new(RecordingRegistry::default());
        let manager = SsoSessionManager::new(registry.clone());
        manager.terminate_user_sessions(" ").unwrap();
        assert!(registry.get_calls.lock().unwrap().is_empty());
        assert!(registry.removed.lock().unwrap().is_empty());
    }

    #[test]
    fn applies_configured_validity_to_existing_session() {
        let settings = Arc::new(MemorySettings::new(Some("900")));
        let filter = SessionValidityFilter::new(settings).unwrap();
        let mut session = SessionTimeout::new(1800);
        filter.apply(Some(&mut session));
        assert_eq!(session.seconds(), 900);
    }

    #[test]
    fn refreshes_configured_validity_on_security_chain_refresh() {
        let settings = Arc::new(MemorySettings::new(Some("600")));
        let mut filter = SessionValidityFilter::new(settings.clone()).unwrap();
        assert_eq!(filter.session_valid_time_seconds(), 600);
        settings.set("1200");
        filter
            .on_refresh(Some(DEFAULT_SECURITY_FILTER_CHAIN))
            .unwrap();
        assert_eq!(filter.session_valid_time_seconds(), 1200);
        settings.set("1500");
        filter.on_refresh(Some("otherFilterChain")).unwrap();
        assert_eq!(filter.session_valid_time_seconds(), 1200);
        let mut session = SessionTimeout::new(600);
        filter.apply(Some(&mut session));
        assert_eq!(session.seconds(), 1200);
        filter.on_refresh(None).unwrap();
        assert_eq!(filter.session_valid_time_seconds(), 1500);
    }

    #[test]
    fn discards_session_entries_without_metadata() {
        let mut entries = BTreeMap::new();
        entries.insert("sessionAttr:key".to_string(), json!("value"));
        assert!(StoredSession::from_redis_hash("session-id", &entries).is_none());
    }

    #[test]
    fn maps_session_entries_with_metadata() {
        let mut entries = BTreeMap::new();
        entries.insert(CREATION_TIME_KEY.to_string(), json!(1_i64));
        entries.insert(LAST_ACCESSED_TIME_KEY.to_string(), json!(2_i64));
        entries.insert(MAX_INACTIVE_INTERVAL_KEY.to_string(), json!(60_i64));
        entries.insert("sessionAttr:key".to_string(), json!("value"));
        let session = StoredSession::from_redis_hash("session-id", &entries).unwrap();
        assert_eq!(session.id, "session-id");
        assert_eq!(session.creation_time.timestamp_millis(), 1);
        assert_eq!(session.last_accessed_time.timestamp_millis(), 2);
        assert_eq!(session.max_inactive_interval_seconds, 60);
        assert_eq!(session.attributes.get("key"), Some(&json!("value")));
    }

    fn security_context() -> serde_json::Value {
        json!({
            "authentication": {
                "principal": {"id": "user-1", "username": "alice", "userType": "ADMIN"},
                "details": {
                    "authenticationTime": "2026-01-01 10:00:00",
                    "authenticationProvider": "password",
                    "geoLocation": {"countryCode": "CN"},
                    "userAgent": {"browser": "Chrome"}
                }
            }
        })
    }

    fn stored_session_hash(
        last_accessed_ms: i64,
        max_inactive_interval: i64,
        context: Option<serde_json::Value>,
    ) -> BTreeMap<String, serde_json::Value> {
        let mut entries = BTreeMap::new();
        entries.insert(CREATION_TIME_KEY.to_string(), json!(1_i64));
        entries.insert(LAST_ACCESSED_TIME_KEY.to_string(), json!(last_accessed_ms));
        entries.insert(
            MAX_INACTIVE_INTERVAL_KEY.to_string(),
            json!(max_inactive_interval),
        );
        if let Some(context) = context {
            entries.insert(
                format!("{ATTRIBUTE_PREFIX}{SPRING_SECURITY_CONTEXT}"),
                context,
            );
        }
        entries
    }

    #[derive(Default)]
    struct MockStore {
        hashes: Mutex<HashMap<String, BTreeMap<String, serde_json::Value>>>,
        sets: Mutex<HashMap<String, Vec<String>>>,
        keys: Mutex<Vec<String>>,
        deleted: Mutex<Vec<String>>,
    }

    impl SessionRedisStore for MockStore {
        fn hash_get_all(
            &self,
            key: &str,
        ) -> Result<BTreeMap<String, serde_json::Value>, CoreError> {
            Ok(self
                .hashes
                .lock()
                .unwrap()
                .get(key)
                .cloned()
                .unwrap_or_default())
        }

        fn set_members(&self, key: &str) -> Result<Vec<String>, CoreError> {
            Ok(self
                .sets
                .lock()
                .unwrap()
                .get(key)
                .cloned()
                .unwrap_or_default())
        }

        fn keys_with_prefix(&self, prefix: &str) -> Result<Vec<String>, CoreError> {
            Ok(self
                .keys
                .lock()
                .unwrap()
                .iter()
                .filter(|key| key.starts_with(prefix))
                .cloned()
                .collect())
        }

        fn delete(&self, key: &str) -> Result<(), CoreError> {
            self.deleted.lock().unwrap().push(key.to_string());
            Ok(())
        }
    }

    #[test]
    fn uses_spring_session_key_layout() {
        let registry = ClusterSessionRegistry::new("brainid-auth", Arc::new(MockStore::default()));
        assert_eq!(registry.namespace(), "brainid-auth");
        assert_eq!(
            registry.principal_key_prefix(),
            "brainid-auth:index:org.springframework.session.FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME:"
        );
        assert_eq!(
            registry.principal_key("alice"),
            "brainid-auth:index:org.springframework.session.FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME:alice"
        );
        assert_eq!(registry.session_key_prefix(), "brainid-auth:sessions:");
    }

    #[test]
    fn loads_session_details_from_security_context() {
        let now = DateTime::from_timestamp_millis(1_800_000_000_000).unwrap();
        let last_accessed = now - TimeDelta::hours(1);
        let store = Arc::new(MockStore::default());
        let key = "ns:sessions:session-id".to_string();
        store.hashes.lock().unwrap().insert(
            key,
            stored_session_hash(
                last_accessed.timestamp_millis(),
                7200,
                Some(security_context()),
            ),
        );
        let sessions = ClusterSessionRegistry::new("ns", store)
            .get_session_list_at(&["session-id".to_string()], now)
            .unwrap();
        assert_eq!(sessions.len(), 1);
        let session = &sessions[0];
        assert_eq!(session.session_id.as_deref(), Some("session-id"));
        assert_eq!(session.id, "user-1");
        assert_eq!(session.username, "alice");
        assert_eq!(session.user_type.as_deref(), Some("ADMIN"));
        assert_eq!(session.authentication_provider.as_deref(), Some("password"));
        assert_eq!(
            session.authentication_time,
            Some(
                NaiveDate::from_ymd_opt(2026, 1, 1)
                    .unwrap()
                    .and_hms_opt(10, 0, 0)
                    .unwrap()
            )
        );
        assert_eq!(
            session.last_request_time,
            Some(last_accessed.with_timezone(&Local).naive_local())
        );
        assert_eq!(session.geo_location, Some(json!({"countryCode": "CN"})));
        assert_eq!(session.user_agent, Some(json!({"browser": "Chrome"})));
    }

    #[test]
    fn skips_expired_sessions_when_loading_details() {
        let now = DateTime::from_timestamp_millis(1_800_000_000_000).unwrap();
        let last_accessed = now - TimeDelta::hours(3);
        let store = Arc::new(MockStore::default());
        store.hashes.lock().unwrap().insert(
            "ns:sessions:expired".to_string(),
            stored_session_hash(
                last_accessed.timestamp_millis(),
                3600,
                Some(security_context()),
            ),
        );
        let sessions = ClusterSessionRegistry::new("ns", store)
            .get_session_list_at(&["expired".to_string()], now)
            .unwrap();
        assert!(sessions.is_empty());
    }

    #[test]
    fn session_expiry_matches_map_session_semantics() {
        let now = DateTime::from_timestamp_millis(1_800_000_000_000).unwrap();
        let mut entries =
            stored_session_hash((now - TimeDelta::seconds(60)).timestamp_millis(), 60, None);
        let session = StoredSession::from_redis_hash("id", &entries).unwrap();
        assert!(session.is_expired_at(now));
        assert!(!session.is_expired_at(now - TimeDelta::seconds(1)));
        entries.insert(MAX_INACTIVE_INTERVAL_KEY.to_string(), json!(-1));
        let never_expiring = StoredSession::from_redis_hash("id", &entries).unwrap();
        assert!(!never_expiring.is_expired_at(now + TimeDelta::days(365)));
    }

    #[test]
    fn registry_lists_and_deletes_sessions_by_principal() {
        let now = Utc::now();
        let store = Arc::new(MockStore::default());
        let prefix = "ns:index:org.springframework.session.FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME:";
        store
            .sets
            .lock()
            .unwrap()
            .insert(format!("{prefix}alice"), vec!["s1".to_string()]);
        store.hashes.lock().unwrap().insert(
            "ns:sessions:s1".to_string(),
            stored_session_hash(now.timestamp_millis(), 3600, Some(security_context())),
        );
        store.keys.lock().unwrap().push(format!("{prefix}alice"));
        let registry = ClusterSessionRegistry::new("ns", store.clone());
        let by_username = registry.get_session_list_for_username("alice").unwrap();
        assert_eq!(by_username.len(), 1);
        assert_eq!(by_username[0].username, "alice");
        let all = registry.get_all_principals().unwrap();
        assert_eq!(all.len(), 1);
        registry.remove_session_information("s1").unwrap();
        assert_eq!(store.deleted.lock().unwrap().as_slice(), ["ns:sessions:s1"]);
    }

    #[test]
    fn session_information_filters_expired_unless_requested() {
        let now = Utc::now();
        let store = Arc::new(MockStore::default());
        let key = "ns:index:org.springframework.session.FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME:alice";
        store
            .sets
            .lock()
            .unwrap()
            .insert(key.to_string(), vec!["expired".to_string()]);
        store.hashes.lock().unwrap().insert(
            "ns:sessions:expired".to_string(),
            stored_session_hash(
                (now - TimeDelta::hours(2)).timestamp_millis(),
                60,
                Some(security_context()),
            ),
        );
        let registry = ClusterSessionRegistry::new("ns", store);
        assert!(
            registry
                .get_all_sessions("alice", false)
                .unwrap()
                .is_empty()
        );
        let included = registry.get_all_sessions("alice", true).unwrap();
        assert_eq!(included.len(), 1);
        assert!(included[0].expired);
    }
}
