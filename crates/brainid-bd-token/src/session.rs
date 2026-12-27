use std::collections::HashSet;
use std::sync::Arc;
use std::sync::OnceLock;
use std::sync::atomic::{AtomicI64, Ordering};

use bd_token_core::{
    BdSession, BdTokenConfig, BdTokenError, BdTokenManager, BdTokenResult, ExactMatcher,
    LoginRequest, StpInterface, TokenValue,
};
use bd_token_storage_redis::RedisStorage;
use serde_json::Value;

pub const STORAGE_KEY_PREFIX: &str = "brainid:bdtoken:v1:";
pub const USERNAME_SESSION_INDEX_PREFIX: &str = "brainid:bdtoken:v1:username-sessions:";
pub const AUTH_LOGIN_TYPE: &str = "sso";
pub const CLIENT_LOGIN_TYPE: &str = "sso_client";
pub const SESSION_TIMEOUT_SECONDS: i64 = 1800;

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
        let Some(mut redis) = self.redis.clone() else {
            return Ok(());
        };
        let key = Self::username_session_index_key(&self.login_type, username);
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
}
