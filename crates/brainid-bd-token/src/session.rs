use std::collections::HashSet;
use std::sync::Arc;
use std::sync::OnceLock;
use std::sync::atomic::{AtomicI64, Ordering};

use bd_token_core::sso::SsoServer;
use bd_token_core::{
    BdSession, BdTokenConfig, BdTokenError, BdTokenManager, BdTokenResult, ExactMatcher,
    LoginRequest, StpInterface, TokenInfo, TokenValue,
};
use bd_token_storage_redis::RedisStorage;
use chrono::{DateTime, Duration, Utc};
use serde::{Deserialize, Serialize};
use serde_json::Value;

pub const STORAGE_KEY_PREFIX: &str = "brainid:bdtoken:v1:";
pub const USERNAME_SESSION_INDEX_PREFIX: &str = "brainid:bdtoken:v1:username-sessions:";
pub const AUTH_LOGIN_TYPE: &str = "sso";
pub const CLIENT_LOGIN_TYPE: &str = "sso_client";
pub const SESSION_TIMEOUT_SECONDS: i64 = 1800;
const AUTH_LAST_ACCESS_KEY_PREFIX: &str = "brainid:auth:session:last_access:";
const SESSION_SCAN_PAGE_SIZE: usize = 200;

static CONFIGURED_SESSION_TIMEOUT_SECONDS: AtomicI64 = AtomicI64::new(SESSION_TIMEOUT_SECONDS);

static DEFAULT_STP_INTERFACE: OnceLock<Arc<dyn StpInterface>> = OnceLock::new();

pub fn install_default_stp_interface(interface: Arc<dyn StpInterface>) -> bool {
    DEFAULT_STP_INTERFACE.set(interface).is_ok()
}

fn apply_stp_interface(
    manager: BdTokenManager,
    interface: Option<Arc<dyn StpInterface>>,
) -> BdTokenManager {
    let interface = interface.or_else(|| DEFAULT_STP_INTERFACE.get().cloned());
    match interface {
        Some(interface) => manager
            .with_stp_interface(interface)
            .with_permission_matcher(Arc::new(ExactMatcher))
            .with_role_matcher(Arc::new(ExactMatcher)),
        None => manager,
    }
}

pub fn current_session_timeout_seconds() -> i64 {
    CONFIGURED_SESSION_TIMEOUT_SECONDS
        .load(Ordering::Relaxed)
        .max(1)
}

pub fn configure_session_timeout(seconds: i64) {
    if seconds > 0 {
        CONFIGURED_SESSION_TIMEOUT_SECONDS.store(seconds, Ordering::Relaxed);
    }
}

pub fn token_info_storage_key(session_id: &str) -> String {
    format!("{STORAGE_KEY_PREFIX}token:{session_id}")
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct BdTokenSession {
    pub session_id: String,
    pub user_id: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub username: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_code: Option<String>,
    pub login_type: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub device_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub user_type: Option<String>,
    pub login_time: DateTime<Utc>,
    pub last_accessed_time: DateTime<Utc>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub geo_location: Option<Value>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub user_agent: Option<Value>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub auth_type: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct SessionFilter {
    pub username: Option<String>,
    pub user_id: Option<String>,
    pub user_type: Option<String>,
    pub app_code: Option<String>,
    pub login_type: Option<String>,
    pub device_id: Option<String>,
}

fn optional_matches(filter: Option<&str>, value: Option<&str>) -> bool {
    match filter {
        Some(expected) => value == Some(expected),
        None => true,
    }
}

impl SessionFilter {
    pub fn matches(&self, session: &BdTokenSession) -> bool {
        let user_id_matches = match self.user_id.as_deref() {
            Some(expected) => session.user_id == expected,
            None => true,
        };
        user_id_matches
            && optional_matches(self.username.as_deref(), session.username.as_deref())
            && optional_matches(self.user_type.as_deref(), session.user_type.as_deref())
            && optional_matches(self.app_code.as_deref(), session.app_code.as_deref())
            && optional_matches(
                self.login_type.as_deref(),
                Some(session.login_type.as_str()),
            )
            && optional_matches(self.device_id.as_deref(), session.device_id.as_deref())
    }
}

fn nonempty_string(value: Option<&Value>) -> Option<String> {
    value
        .and_then(Value::as_str)
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
}

fn decode_json_value(value: &Value) -> Value {
    match value {
        Value::String(text) => {
            serde_json::from_str::<Value>(text).unwrap_or_else(|_| value.clone())
        }
        other => other.clone(),
    }
}

fn type_name(value: Option<&Value>) -> Option<String> {
    match value? {
        Value::String(text) => {
            let trimmed = text.trim();
            (!trimmed.is_empty()).then(|| trimmed.to_string())
        }
        Value::Object(object) => nonempty_string(object.get("type")),
        _ => None,
    }
}

fn epoch_millis(value: Option<&Value>) -> Option<DateTime<Utc>> {
    match value? {
        Value::Number(number) => number.as_i64().and_then(DateTime::from_timestamp_millis),
        Value::String(text) => text
            .trim()
            .parse::<i64>()
            .ok()
            .and_then(DateTime::from_timestamp_millis),
        _ => None,
    }
}

fn rfc3339(value: Option<&Value>) -> Option<DateTime<Utc>> {
    value
        .and_then(Value::as_str)
        .and_then(|text| DateTime::parse_from_rfc3339(text.trim()).ok())
        .map(|parsed| parsed.with_timezone(&Utc))
}

#[derive(Debug, Default)]
struct SecurityContextMetadata {
    username: Option<String>,
    user_type: Option<String>,
    auth_type: Option<String>,
    geo_location: Option<Value>,
    user_agent: Option<Value>,
}

fn security_context_metadata(value: &Value) -> SecurityContextMetadata {
    let root = decode_json_value(value);
    let context = root
        .get("BRAINID_SECURITY_CONTEXT")
        .map(decode_json_value)
        .unwrap_or(root);
    let Some(authentication) = context.get("authentication").map(decode_json_value) else {
        return SecurityContextMetadata::default();
    };
    let principal = authentication.get("principal").map(decode_json_value);
    let details = authentication.get("details").map(decode_json_value);
    SecurityContextMetadata {
        username: principal
            .as_ref()
            .and_then(|value| nonempty_string(value.get("username"))),
        user_type: principal
            .as_ref()
            .and_then(|value| type_name(value.get("userType"))),
        auth_type: details
            .as_ref()
            .and_then(|value| type_name(value.get("authenticationProvider"))),
        geo_location: details
            .as_ref()
            .and_then(|value| value.get("geoLocation"))
            .map(decode_json_value)
            .filter(|value| !value.is_null()),
        user_agent: details
            .as_ref()
            .and_then(|value| value.get("userAgent"))
            .map(decode_json_value)
            .filter(|value| !value.is_null()),
    }
}

#[derive(Clone)]
pub struct SessionStore {
    manager: Arc<BdTokenManager>,
    redis: Option<redis::aio::ConnectionManager>,
    timeout_seconds: i64,
    login_type: String,
}

impl SessionStore {
    pub fn from_redis(redis: redis::aio::ConnectionManager) -> Self {
        Self::from_redis_for_login_type_with_timeout(
            redis,
            AUTH_LOGIN_TYPE,
            current_session_timeout_seconds(),
        )
    }

    pub fn from_redis_for_login_type(
        redis: redis::aio::ConnectionManager,
        login_type: impl Into<String>,
    ) -> Self {
        Self::from_redis_for_login_type_with_timeout(
            redis,
            login_type,
            current_session_timeout_seconds(),
        )
    }

    pub fn from_redis_for_login_type_with_timeout(
        redis: redis::aio::ConnectionManager,
        login_type: impl Into<String>,
        timeout_seconds: i64,
    ) -> Self {
        Self::from_redis_for_login_type_with_timeout_and_stp_interface(
            redis,
            login_type,
            timeout_seconds,
            None,
        )
    }

    pub fn from_redis_for_login_type_with_timeout_and_stp_interface(
        redis: redis::aio::ConnectionManager,
        login_type: impl Into<String>,
        timeout_seconds: i64,
        interface: Option<Arc<dyn StpInterface>>,
    ) -> Self {
        let timeout_seconds = timeout_seconds.max(1);
        let storage = RedisStorage::from_connection_manager(redis.clone(), "");
        let manager = BdTokenConfig::builder()
            .storage(Arc::new(storage))
            .storage_key_prefix(STORAGE_KEY_PREFIX)
            .timeout(timeout_seconds)
            .build_manager_only();
        let manager = apply_stp_interface(manager, interface);
        Self {
            manager: Arc::new(manager),
            redis: Some(redis),
            timeout_seconds,
            login_type: login_type.into(),
        }
    }

    pub fn from_manager(manager: Arc<BdTokenManager>) -> Self {
        Self::from_manager_for_login_type(manager, AUTH_LOGIN_TYPE)
    }

    pub fn from_manager_for_login_type(
        manager: Arc<BdTokenManager>,
        login_type: impl Into<String>,
    ) -> Self {
        let configured = manager.dao().config().timeout;
        let timeout_seconds = if configured > 0 {
            configured
        } else {
            current_session_timeout_seconds()
        };
        Self {
            manager,
            redis: None,
            timeout_seconds,
            login_type: login_type.into(),
        }
    }

    pub fn manager(&self) -> &Arc<BdTokenManager> {
        &self.manager
    }

    pub fn login_type(&self) -> &str {
        &self.login_type
    }

    pub fn timeout_seconds(&self) -> i64 {
        self.timeout_seconds
    }

    pub async fn has_permission(&self, login_id: &str, permission: &str) -> BdTokenResult<bool> {
        self.manager
            .authz_service()
            .has_permission(&self.login_type, login_id, permission)
            .await
    }

    pub fn username_session_index_key(login_type: &str, username: &str) -> String {
        if login_type == AUTH_LOGIN_TYPE {
            format!("{USERNAME_SESSION_INDEX_PREFIX}{username}")
        } else {
            format!("{USERNAME_SESSION_INDEX_PREFIX}{login_type}:{username}")
        }
    }

    fn username_from_extra_data(extra_data: &Value) -> Option<String> {
        extra_data
            .get("username")
            .and_then(Value::as_str)
            .map(str::trim)
            .filter(|username| !username.is_empty())
            .map(str::to_string)
    }

    pub async fn index_username_session(
        &self,
        username: &str,
        session_id: &str,
    ) -> BdTokenResult<()> {
        self.index_username_session_with_ttl(username, session_id, self.timeout_seconds)
            .await
    }

    async fn index_username_session_with_ttl(
        &self,
        username: &str,
        session_id: &str,
        ttl_seconds: i64,
    ) -> BdTokenResult<()> {
        let Some(mut redis) = self.redis.clone() else {
            return Ok(());
        };
        if username.trim().is_empty() {
            return Ok(());
        }
        let key = Self::username_session_index_key(&self.login_type, username);
        redis::cmd("SADD")
            .arg(&key)
            .arg(session_id)
            .query_async::<i64>(&mut redis)
            .await
            .map_err(|error| BdTokenError::StorageError(error.to_string()))?;
        redis::cmd("EXPIRE")
            .arg(&key)
            .arg(ttl_seconds.max(1))
            .query_async::<i64>(&mut redis)
            .await
            .map_err(|error| BdTokenError::StorageError(error.to_string()))?;
        Ok(())
    }

    pub async fn remove_username_index(
        &self,
        username: &str,
        session_id: &str,
    ) -> BdTokenResult<()> {
        self.remove_username_index_for_login_type(&self.login_type, username, session_id)
            .await
    }

    async fn remove_username_index_for_login_type(
        &self,
        login_type: &str,
        username: &str,
        session_id: &str,
    ) -> BdTokenResult<()> {
        let Some(mut redis) = self.redis.clone() else {
            return Ok(());
        };
        let key = Self::username_session_index_key(login_type, username);
        redis::cmd("SREM")
            .arg(&key)
            .arg(session_id)
            .query_async::<i64>(&mut redis)
            .await
            .map_err(|error| BdTokenError::StorageError(error.to_string()))?;
        Ok(())
    }

    async fn username_for_session(&self, session_id: &str) -> Option<String> {
        self.manager
            .get_token_info(&TokenValue::new(session_id))
            .await
            .ok()
            .and_then(|info| info.extra_data)
            .and_then(|extra| Self::username_from_extra_data(&extra))
    }

    pub async fn get_attribute(
        &self,
        session_id: &str,
        name: &str,
    ) -> BdTokenResult<Option<Value>> {
        let token = TokenValue::new(session_id);
        let session = self.manager.get_anon_token_session(&token).await?;
        Ok(session.get::<Value>(name))
    }

    pub async fn set_attribute(
        &self,
        session_id: &str,
        name: &str,
        value: Value,
    ) -> BdTokenResult<()> {
        let token = TokenValue::new(session_id);
        let remaining_ttl = self.token_info_remaining_ttl(session_id).await?;
        let mut session = self.manager.get_anon_token_session(&token).await?;
        session
            .set(name, value)
            .map_err(|error| BdTokenError::SerializationError(error.to_string()))?;
        self.manager.save_token_session(&token, &session).await?;
        self.restore_token_session_timeout(session_id, remaining_ttl)
            .await
    }

    pub async fn remove_attribute(&self, session_id: &str, name: &str) -> BdTokenResult<()> {
        let token = TokenValue::new(session_id);
        let remaining_ttl = self.token_info_remaining_ttl(session_id).await?;
        let mut session = self.manager.get_anon_token_session(&token).await?;
        if session.remove(name).is_some() {
            self.manager.save_token_session(&token, &session).await?;
            self.restore_token_session_timeout(session_id, remaining_ttl)
                .await?;
        }
        Ok(())
    }

    async fn token_info_remaining_ttl(
        &self,
        session_id: &str,
    ) -> BdTokenResult<Option<std::time::Duration>> {
        self.manager
            .dao()
            .ttl(&self.manager.keys().token_info(session_id))
            .await
    }

    async fn restore_token_session_timeout(
        &self,
        session_id: &str,
        remaining_ttl: Option<std::time::Duration>,
    ) -> BdTokenResult<()> {
        let Some(remaining_ttl) = remaining_ttl else {
            return Ok(());
        };
        self.manager
            .dao()
            .storage()
            .expire(
                &self.manager.keys().token_session(session_id),
                remaining_ttl,
            )
            .await
            .map(|_| ())
            .map_err(|error| BdTokenError::StorageError(error.to_string()))
    }

    pub async fn rotate_session_id(&self, old_session_id: &str) -> BdTokenResult<String> {
        let new_session_id = uuid::Uuid::new_v4().to_string();
        let old_token = TokenValue::new(old_session_id);
        let username = self.username_for_session(old_session_id).await;
        let old_session = self.manager.get_anon_token_session(&old_token).await?;
        let new_token = TokenValue::new(&new_session_id);
        let mut new_session: BdSession = old_session.clone();
        new_session.id = format!("token-session:{new_session_id}");
        self.manager
            .save_token_session(&new_token, &new_session)
            .await?;
        self.manager.delete_token_session(&old_token).await?;
        if self.manager.is_valid(&old_token).await {
            self.manager.logout(&old_token).await?;
        }
        if let Some(username) = username {
            self.remove_username_index(&username, old_session_id)
                .await?;
        }
        Ok(new_session_id)
    }

    pub async fn delete_session(&self, session_id: &str) -> BdTokenResult<()> {
        let token = TokenValue::new(session_id);
        let username = self.username_for_session(session_id).await;
        if self.manager.is_valid(&token).await {
            self.manager.logout(&token).await?;
        }
        self.manager.delete_token_session(&token).await?;
        if let Some(username) = username {
            self.remove_username_index(&username, session_id).await?;
        }
        Ok(())
    }

    pub async fn touch_last_access(&self, session_id: &str) -> BdTokenResult<()> {
        let token = TokenValue::new(session_id);
        if !self.manager.is_valid(&token).await {
            return Ok(());
        }
        let Some(mut info) = self.manager.token_repo().get_token_info(session_id).await? else {
            return Ok(());
        };
        let remember_me = info
            .extra_data
            .as_ref()
            .and_then(|extra| extra.get("rememberMe"))
            .and_then(Value::as_bool)
            .unwrap_or(false);
        if !remember_me {
            return self
                .renew_session_timeout(session_id, self.timeout_seconds)
                .await;
        }
        let key = self.manager.keys().token_info(session_id);
        let Some(remaining) = self.manager.dao().ttl(&key).await? else {
            return Ok(());
        };
        if remaining.is_zero() {
            return Ok(());
        }
        info.update_active_time();
        self.manager.token_repo().save_token_info(&info).await?;
        self.manager
            .dao()
            .storage()
            .expire(&key, remaining)
            .await
            .map_err(|error| BdTokenError::StorageError(error.to_string()))
    }

    pub async fn establish_login(
        &self,
        session_id: &str,
        login_id: &str,
        extra_data: Option<Value>,
    ) -> BdTokenResult<()> {
        self.establish_login_with_device(session_id, login_id, extra_data, None)
            .await
    }

    pub async fn establish_login_with_device(
        &self,
        session_id: &str,
        login_id: &str,
        extra_data: Option<Value>,
        device_id: Option<&str>,
    ) -> BdTokenResult<()> {
        let token = TokenValue::new(session_id);
        let username = extra_data.as_ref().and_then(Self::username_from_extra_data);
        if self.manager.is_valid(&token).await {
            let info = self.manager.get_token_info(&token).await?;
            if info.login_id.as_ref() == login_id
                && info.login_type.as_ref() == self.login_type.as_str()
            {
                if let Some(username) = username {
                    self.index_username_session(&username, session_id).await?;
                }
                return Ok(());
            }
            return Err(BdTokenError::InvalidToken(
                "session is bound to another login".to_string(),
            ));
        }
        let mut request = LoginRequest::new(login_id)
            .login_type(self.login_type.as_str())
            .preset_token(session_id);
        if let Some(extra_data) = extra_data {
            request = request.extra_data(extra_data);
        }
        if let Some(device_id) = device_id.map(str::trim).filter(|value| !value.is_empty()) {
            request = request.device(device_id);
        }
        self.manager.auth_service().login(request).await?;
        if let Some(username) = username {
            self.index_username_session(&username, session_id).await?;
        }
        Ok(())
    }

    pub async fn renew_session_timeout(
        &self,
        session_id: &str,
        timeout_seconds: i64,
    ) -> BdTokenResult<()> {
        if timeout_seconds <= 0 {
            return Err(BdTokenError::ConfigError(
                "session timeout must be positive".to_string(),
            ));
        }
        let token = TokenValue::new(session_id);
        let info = self.manager.get_token_info(&token).await?;
        let login_id = info.login_id.to_string();
        let username = info
            .extra_data
            .as_ref()
            .and_then(Self::username_from_extra_data);
        self.manager.renew_timeout(&token, timeout_seconds).await?;
        let ttl = std::time::Duration::from_secs(timeout_seconds as u64);
        let keys = [
            self.manager.keys().token_session(session_id),
            self.manager.keys().token_id_mapping(session_id),
            self.manager
                .keys()
                .login_token_index(self.login_type.as_str(), &login_id),
            self.manager
                .keys()
                .login_token(self.login_type.as_str(), &login_id),
            self.manager
                .keys()
                .account_session(self.login_type.as_str(), &login_id),
        ];
        for key in keys {
            self.manager
                .dao()
                .storage()
                .expire(&key, ttl)
                .await
                .map_err(|error| BdTokenError::StorageError(error.to_string()))?;
        }
        if let Some(username) = username {
            self.index_username_session_with_ttl(&username, session_id, timeout_seconds)
                .await?;
        }
        Ok(())
    }

    pub async fn is_logged_in(&self, session_id: &str) -> bool {
        self.manager.is_valid(&TokenValue::new(session_id)).await
    }

    pub async fn active_session_ids(&self, login_id: &str) -> BdTokenResult<Vec<String>> {
        if login_id.trim().is_empty() {
            return Ok(Vec::new());
        }
        let mut seen = HashSet::new();
        let mut sessions = Vec::new();
        for token in self
            .manager
            .get_all_tokens_by_login_id(self.login_type.as_str(), login_id)
            .await?
        {
            if self.manager.is_valid(&token).await && seen.insert(token.as_str().to_string()) {
                sessions.push(token.as_str().to_string());
            }
        }
        Ok(sessions)
    }

    pub async fn active_sessions_for_username(
        &self,
        username: &str,
    ) -> BdTokenResult<Vec<(String, i64)>> {
        let Some(mut redis) = self.redis.clone() else {
            return Ok(Vec::new());
        };
        if username.trim().is_empty() {
            return Ok(Vec::new());
        }
        let key = Self::username_session_index_key(&self.login_type, username);
        let members: Vec<String> = redis::cmd("SMEMBERS")
            .arg(&key)
            .query_async(&mut redis)
            .await
            .map_err(|error| BdTokenError::StorageError(error.to_string()))?;
        let mut sessions = Vec::new();
        for session_id in members {
            let token = TokenValue::new(&session_id);
            if !self.manager.is_valid(&token).await {
                continue;
            }
            let Ok(info) = self.manager.get_token_info(&token).await else {
                continue;
            };
            if info.login_type.as_ref() != self.login_type.as_str() {
                continue;
            }
            sessions.push((session_id, info.last_active_time.timestamp_millis()));
        }
        sessions.sort_by(|left, right| left.1.cmp(&right.1).then_with(|| left.0.cmp(&right.0)));
        Ok(sessions)
    }

    pub async fn active_sessions_for_username_in_service(
        &self,
        username: &str,
        service: &str,
    ) -> BdTokenResult<Vec<(String, i64)>> {
        let sessions = self.active_sessions_for_username(username).await?;
        let mut filtered = Vec::new();
        for (session_id, last_active) in sessions {
            let Ok(info) = self
                .manager
                .get_token_info(&TokenValue::new(&session_id))
                .await
            else {
                continue;
            };
            if info
                .extra_data
                .as_ref()
                .and_then(|extra| extra.get("service"))
                .and_then(Value::as_str)
                == Some(service)
            {
                filtered.push((session_id, last_active));
            }
        }
        Ok(filtered)
    }

    pub async fn enforce_session_limit(
        &self,
        login_id: &str,
        current_session_id: &str,
        maximum_sessions: i64,
    ) -> BdTokenResult<Vec<String>> {
        if maximum_sessions <= 0 || login_id.trim().is_empty() {
            return Ok(Vec::new());
        }

        let tokens = self
            .manager
            .get_all_tokens_by_login_id(self.login_type.as_str(), login_id)
            .await?;
        let mut candidates = Vec::new();
        for token in tokens {
            if token.as_str() == current_session_id || !self.manager.is_valid(&token).await {
                continue;
            }
            let Ok(info) = self.manager.get_token_info(&token).await else {
                continue;
            };
            candidates.push((info.last_active_time, token.as_str().to_string(), token));
        }
        if (candidates.len() as i64) < maximum_sessions {
            return Ok(Vec::new());
        }

        candidates.sort_by(|left, right| left.0.cmp(&right.0).then_with(|| left.1.cmp(&right.1)));
        let expire_count = (candidates.len() as i64 - maximum_sessions + 1) as usize;
        let mut expired = Vec::with_capacity(expire_count);
        for (_, session_id, _token) in candidates.into_iter().take(expire_count) {
            self.delete_session(&session_id).await?;
            expired.push(session_id);
        }
        Ok(expired)
    }

    async fn scan_token_ids(&self) -> BdTokenResult<Vec<String>> {
        let keys = self.manager.keys();
        let pattern = keys.token_scan_pattern(None);
        let mut cursor = 0u64;
        let mut seen = HashSet::new();
        let mut ids = Vec::new();
        loop {
            let page = self
                .manager
                .dao()
                .scan(&pattern, cursor, SESSION_SCAN_PAGE_SIZE)
                .await?;
            for key in &page.keys {
                let Some(token) = keys.parse_token_from_key(key, None) else {
                    continue;
                };
                if token.is_empty() || !seen.insert(token.to_string()) {
                    continue;
                }
                ids.push(token.to_string());
            }
            if page.next_cursor == 0 || page.next_cursor == cursor {
                break;
            }
            cursor = page.next_cursor;
        }
        Ok(ids)
    }

    async fn auth_last_access_time(&self, session_id: &str) -> Option<DateTime<Utc>> {
        let mut redis = self.redis.clone()?;
        let key = format!("{AUTH_LAST_ACCESS_KEY_PREFIX}{session_id}");
        let raw: Option<String> = redis::cmd("GET")
            .arg(&key)
            .query_async(&mut redis)
            .await
            .ok()?;
        raw.and_then(|text| rfc3339(Some(&Value::String(text))))
    }

    async fn build_session(&self, info: &TokenInfo, session: &BdSession) -> BdTokenSession {
        let extra = info.extra_data.as_ref();
        let mut username = extra.and_then(|value| nonempty_string(value.get("username")));
        let mut app_code = extra.and_then(|value| nonempty_string(value.get("service")));
        let mut auth_type = extra.and_then(|value| nonempty_string(value.get("providerType")));
        let mut device_id = info
            .device
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .map(str::to_string);
        if device_id.is_none() {
            device_id = extra.and_then(|value| nonempty_string(value.get("deviceId")));
        }
        let mut user_type = None;
        let mut geo_location = None;
        let mut user_agent = None;
        let mut last_accessed_time = info.last_active_time;
        let login_time = info.create_time;

        if let Some(raw) = session.get::<Value>("brainid.auth.authentication") {
            let authentication = decode_json_value(&raw);
            username = username.or_else(|| nonempty_string(authentication.get("username")));
            user_type = user_type.or_else(|| type_name(authentication.get("userType")));
            auth_type = auth_type.or_else(|| nonempty_string(authentication.get("providerType")));
        }
        if let Some(raw) = session.get::<Value>("brainid.client.session") {
            let document = decode_json_value(&raw);
            app_code = app_code.or_else(|| nonempty_string(document.get("service")));
            if let Some(value) = epoch_millis(document.get("lastAccessedTime")) {
                last_accessed_time = value;
            }
            if let Some(attributes) = document.get("attributes").map(decode_json_value)
                && let Some(context) = attributes.get("BRAINID_SECURITY_CONTEXT")
            {
                let metadata = security_context_metadata(context);
                username = username.or(metadata.username);
                user_type = user_type.or(metadata.user_type);
                auth_type = auth_type.or(metadata.auth_type);
                geo_location = geo_location.or(metadata.geo_location);
                user_agent = user_agent.or(metadata.user_agent);
            }
        }
        if let Some(raw) = session.get::<Value>("BRAINID_SECURITY_CONTEXT") {
            let metadata = security_context_metadata(&raw);
            username = username.or(metadata.username);
            user_type = user_type.or(metadata.user_type);
            auth_type = auth_type.or(metadata.auth_type);
            geo_location = geo_location.or(metadata.geo_location);
            user_agent = user_agent.or(metadata.user_agent);
        }
        if let Some(last_access) = self.auth_last_access_time(info.token.as_str()).await
            && last_access > last_accessed_time
        {
            last_accessed_time = last_access;
        }
        BdTokenSession {
            session_id: info.token.as_str().to_string(),
            user_id: info.login_id.to_string(),
            username,
            app_code,
            login_type: info.login_type.to_string(),
            device_id,
            user_type,
            login_time,
            last_accessed_time,
            geo_location,
            user_agent,
            auth_type,
        }
    }

    pub async fn active_session(&self, session_id: &str) -> BdTokenResult<Option<BdTokenSession>> {
        let session_id = session_id.trim();
        if session_id.is_empty() {
            return Ok(None);
        }
        let Some(info) = self.manager.token_repo().get_token_info(session_id).await? else {
            return Ok(None);
        };
        let active_timeout = info.effective_active_timeout(self.manager.dao().config());
        if info.is_expired() || info.is_freeze(active_timeout) {
            return Ok(None);
        }
        if self
            .manager
            .token_repo()
            .check_mapping_marker(session_id)
            .await
            .is_err()
        {
            return Ok(None);
        }
        let token = TokenValue::new(session_id);
        let session = self.manager.get_anon_token_session(&token).await?;
        Ok(Some(self.build_session(&info, &session).await))
    }

    pub async fn session_device_id(&self, session_id: &str) -> BdTokenResult<Option<String>> {
        Ok(self
            .active_session(session_id)
            .await?
            .and_then(|session| session.device_id))
    }

    pub async fn active_session_expire_time(
        &self,
        session_id: &str,
    ) -> BdTokenResult<Option<DateTime<Utc>>> {
        let session_id = session_id.trim();
        if session_id.is_empty() {
            return Ok(None);
        }
        let Some(info) = self.manager.token_repo().get_token_info(session_id).await? else {
            return Ok(None);
        };
        if let Some(expire_time) = info.expire_time {
            return Ok(Some(expire_time));
        }
        let active_timeout = info.effective_active_timeout(self.manager.dao().config());
        if active_timeout <= 0 {
            return Ok(None);
        }
        Ok(Some(
            info.last_active_time + Duration::seconds(active_timeout),
        ))
    }

    pub async fn list_active_sessions(
        &self,
        filter: &SessionFilter,
    ) -> BdTokenResult<Vec<BdTokenSession>> {
        let mut sessions = Vec::new();
        for session_id in self.scan_token_ids().await? {
            let Some(session) = self.active_session(&session_id).await? else {
                continue;
            };
            if filter.matches(&session) {
                sessions.push(session);
            }
        }
        sessions.sort_by(|left, right| {
            right
                .last_accessed_time
                .cmp(&left.last_accessed_time)
                .then_with(|| left.session_id.cmp(&right.session_id))
        });
        Ok(sessions)
    }

    async fn revoke_single_token(
        &self,
        session_id: &str,
        login_type: &str,
        username: Option<&str>,
    ) -> BdTokenResult<()> {
        let token = TokenValue::new(session_id);
        self.manager.logout(&token).await?;
        self.manager.delete_token_session(&token).await?;
        self.manager
            .token_repo()
            .delete_token_info(session_id)
            .await?;
        if let Some(username) = username.filter(|value| !value.trim().is_empty()) {
            self.remove_username_index_for_login_type(login_type, username, session_id)
                .await?;
        }
        Ok(())
    }

    pub async fn terminate_session(
        &self,
        session_id: &str,
    ) -> BdTokenResult<Option<BdTokenSession>> {
        let session_id = session_id.trim();
        if session_id.is_empty() {
            return Ok(None);
        }
        let Some(info) = self.manager.token_repo().get_token_info(session_id).await? else {
            return Ok(None);
        };
        let token = TokenValue::new(session_id);
        let session = self.manager.get_anon_token_session(&token).await?;
        let summary = self.build_session(&info, &session).await;
        self.revoke_single_token(
            session_id,
            info.login_type.as_ref(),
            summary.username.as_deref(),
        )
        .await?;
        Ok(Some(summary))
    }

    pub async fn terminate_device_sessions(
        &self,
        user_id: &str,
        device_id: &str,
    ) -> BdTokenResult<Vec<String>> {
        let user_id = user_id.trim();
        let device_id = device_id.trim();
        if user_id.is_empty() || device_id.is_empty() {
            return Ok(Vec::new());
        }
        let filter = SessionFilter {
            user_id: Some(user_id.to_string()),
            device_id: Some(device_id.to_string()),
            ..SessionFilter::default()
        };
        let sessions = self.list_active_sessions(&filter).await?;
        let server = SsoServer::new(self.manager.clone());
        server.logout_by_device(user_id, device_id).await?;
        let mut revoked = Vec::with_capacity(sessions.len());
        for session in sessions {
            let token = TokenValue::new(&session.session_id);
            if self.manager.is_valid(&token).await {
                self.revoke_single_token(
                    &session.session_id,
                    &session.login_type,
                    session.username.as_deref(),
                )
                .await?;
            } else {
                let _ = self.manager.delete_token_session(&token).await;
                if let Some(username) = session.username.as_deref() {
                    self.remove_username_index_for_login_type(
                        &session.login_type,
                        username,
                        &session.session_id,
                    )
                    .await?;
                }
            }
            revoked.push(session.session_id);
        }
        revoked.sort();
        revoked.dedup();
        Ok(revoked)
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Arc;

    use bd_token_core::BdTokenConfig;
    use bd_token_storage_memory::MemoryStorage;
    use serde_json::json;

    use super::*;

    #[tokio::test]
    async fn active_session_expire_time_uses_token_expiry_or_active_timeout() {
        let manager = Arc::new(
            BdTokenConfig::builder()
                .storage(Arc::new(MemoryStorage::new()))
                .storage_key_prefix(STORAGE_KEY_PREFIX)
                .timeout(SESSION_TIMEOUT_SECONDS)
                .build_manager_only(),
        );
        let store = SessionStore::from_manager(manager.clone());
        assert_eq!(
            store
                .active_session_expire_time("missing")
                .await
                .expect("missing expiry"),
            None
        );
        let session_id = uuid::Uuid::new_v4().to_string();
        store
            .establish_login(&session_id, "user-1", Some(json!({"username": "alice"})))
            .await
            .expect("login");
        let info = manager
            .get_token_info(&TokenValue::new(&session_id))
            .await
            .expect("token info");
        let expected = info.expire_time.expect("login sets expiry");
        assert_eq!(
            store
                .active_session_expire_time(&session_id)
                .await
                .expect("expiry"),
            Some(expected)
        );

        let fallback_manager = Arc::new(
            BdTokenConfig::builder()
                .storage(Arc::new(MemoryStorage::new()))
                .storage_key_prefix(STORAGE_KEY_PREFIX)
                .timeout(-1)
                .active_timeout(600)
                .build_manager_only(),
        );
        let fallback_store = SessionStore::from_manager(fallback_manager.clone());
        let fallback_id = uuid::Uuid::new_v4().to_string();
        fallback_store
            .establish_login(&fallback_id, "user-2", None)
            .await
            .expect("fallback login");
        let fallback_info = fallback_manager
            .get_token_info(&TokenValue::new(&fallback_id))
            .await
            .expect("fallback token info");
        assert!(fallback_info.expire_time.is_none());
        assert_eq!(
            fallback_store
                .active_session_expire_time(&fallback_id)
                .await
                .expect("fallback expiry"),
            Some(fallback_info.last_active_time + Duration::seconds(600))
        );
    }
}
