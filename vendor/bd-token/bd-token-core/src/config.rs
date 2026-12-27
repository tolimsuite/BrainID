use crate::error::{BdTokenError, BdTokenResult};
use crate::event::{BdTokenEventBus, BdTokenListener};
use crate::keys::BdKeyLayout;
use bd_token_adapter::serializer::SharedSerializer;
use bd_token_adapter::storage::BdStorage;
use serde::{Deserialize, Serialize, de::DeserializeOwned};
use std::sync::Arc;
use std::time::Duration;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BdTokenConfig {
    pub token_name: String,

    pub timeout: i64,

    pub active_timeout: i64,

    pub dynamic_active_timeout: bool,

    pub auto_renew: bool,

    pub renew_threshold: i64,

    pub is_concurrent: bool,

    pub is_share: bool,

    pub token_style: TokenStyle,

    pub is_log: bool,

    pub is_read_cookie: bool,

    pub is_read_header: bool,

    pub is_read_body: bool,

    #[serde(default)]
    pub token_prefix: Option<String>,

    #[serde(default)]
    pub cookie: TokenCookieConfig,

    pub jwt_secret_key: Option<String>,

    pub jwt_algorithm: Option<String>,

    pub jwt_issuer: Option<String>,

    pub jwt_audience: Option<String>,

    pub jwt_fallback_on_error: bool,

    pub enable_nonce: bool,

    pub nonce_timeout: i64,

    pub enable_refresh_token: bool,

    pub refresh_token_timeout: i64,

    pub storage_key_prefix: String,

    #[serde(default)]
    pub key_layout: BdKeyLayout,

    pub max_login_count: i64,

    pub overflow_logout_mode: LogoutMode,

    pub replaced_login_exit_mode: ReplacedLoginExitMode,

    pub replaced_range: ReplacedRange,

    pub right_now_create_token_session: bool,

    pub token_session_check_login: bool,

    pub logout_range: LogoutRange,

    pub is_logout_keep_token_session: bool,

    #[serde(default)]
    pub grant_cache_ttl: i64,

    #[serde(default = "default_grant_cache_max_entries")]
    pub grant_cache_max_entries: usize,

    #[serde(default = "default_true")]
    pub grant_cache_single_flight: bool,

    #[serde(default = "default_true")]
    pub grant_request_scope: bool,

    #[serde(default)]
    pub grant_write_policy: GrantWritePolicy,

    #[serde(default)]
    pub role_wildcard: bool,

    #[serde(default)]
    pub context_auto_create: bool,

    #[serde(default)]
    pub http_basic: String,

    #[serde(default = "default_same_token_timeout")]
    pub same_token_timeout: i64,

    #[serde(default = "default_same_token_header")]
    pub same_token_header: String,

    #[serde(default = "default_max_try_times")]
    pub max_try_times: i32,

    #[serde(default)]
    pub sign_secret_key: Option<String>,

    #[serde(default = "default_sign_window_secs")]
    pub sign_window_secs: i64,

    #[serde(skip, default)]
    pub serializer: SharedSerializer,
}

fn default_grant_cache_max_entries() -> usize {
    4096
}

fn default_true() -> bool {
    true
}

fn default_same_token_timeout() -> i64 {
    86400
}

fn default_same_token_header() -> String {
    "SA-SAME-TOKEN".to_string()
}

fn default_max_try_times() -> i32 {
    12
}

fn default_sign_window_secs() -> i64 {
    300
}

fn default_true_cookie_http_only() -> bool {
    true
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct TokenCookieConfig {
    #[serde(default)]
    pub is_write_cookie: bool,

    pub domain: Option<String>,

    pub path: Option<String>,
    #[serde(default = "default_true_cookie_http_only")]
    pub http_only: bool,
    #[serde(default)]
    pub secure: bool,

    pub same_site: Option<bd_token_adapter::context::SameSite>,
}

impl Default for TokenCookieConfig {
    fn default() -> Self {
        Self {
            is_write_cookie: false,
            domain: None,
            path: Some("/".into()),
            http_only: true,
            secure: false,
            same_site: Some(bd_token_adapter::context::SameSite::Lax),
        }
    }
}

impl Default for BdTokenConfig {
    fn default() -> Self {
        Self {
            token_name: "bd-token".to_string(),
            timeout: 2592000,
            active_timeout: -1,
            dynamic_active_timeout: false,

            auto_renew: false,
            renew_threshold: 300,
            is_concurrent: true,
            is_share: false,
            token_style: TokenStyle::Uuid,
            is_log: false,
            is_read_cookie: true,
            is_read_header: true,
            is_read_body: true,
            token_prefix: None,
            cookie: TokenCookieConfig::default(),
            jwt_secret_key: None,
            jwt_algorithm: Some("HS256".to_string()),
            jwt_issuer: None,
            jwt_audience: None,
            jwt_fallback_on_error: false,
            enable_nonce: false,
            nonce_timeout: -1,
            enable_refresh_token: false,
            refresh_token_timeout: 604800,
            storage_key_prefix: "sa:".to_string(),
            key_layout: BdKeyLayout::ThreeSegment,
            max_login_count: -1,
            overflow_logout_mode: LogoutMode::Logout,
            replaced_login_exit_mode: ReplacedLoginExitMode::OldDevice,
            replaced_range: ReplacedRange::CurrDeviceType,
            right_now_create_token_session: false,
            token_session_check_login: true,
            logout_range: LogoutRange::Token,
            is_logout_keep_token_session: false,
            grant_cache_ttl: 0,
            grant_cache_max_entries: default_grant_cache_max_entries(),
            grant_cache_single_flight: true,
            grant_request_scope: true,
            grant_write_policy: GrantWritePolicy::Warn,
            role_wildcard: false,
            context_auto_create: false,
            http_basic: String::new(),
            same_token_timeout: 86400,
            same_token_header: "SA-SAME-TOKEN".to_string(),
            max_try_times: 12,
            sign_secret_key: None,
            sign_window_secs: 300,
            serializer: SharedSerializer::default(),
        }
    }
}

impl BdTokenConfig {
    pub fn builder() -> BdTokenConfigBuilder {
        BdTokenConfigBuilder::default()
    }

    pub fn timeout_duration(&self) -> Option<Duration> {
        if self.timeout < 0 {
            None
        } else {
            Some(Duration::from_secs(self.timeout as u64))
        }
    }

    pub fn validate_jwt(&self) -> BdTokenResult<()> {
        if matches!(self.token_style, TokenStyle::Jwt) {
            match self.jwt_secret_key.as_deref() {
                Some(s) if !s.trim().is_empty() => Ok(()),
                _ => Err(BdTokenError::ConfigError(
                    "jwt_secret_key required for Jwt token style".into(),
                )),
            }
        } else {
            Ok(())
        }
    }

    pub fn validate_token_io(&self) -> BdTokenResult<()> {
        if !self.is_read_header && !self.is_read_cookie && !self.is_read_body {
            return Err(BdTokenError::ConfigError(
                "at least one of is_read_header, is_read_cookie, is_read_body must be true".into(),
            ));
        }
        if let Some(p) = self.token_prefix.as_deref() {
            if p.is_empty() {
                return Err(BdTokenError::ConfigError(
                    "token_prefix cannot be empty; use None to disable a custom prefix".into(),
                ));
            }
        }
        Ok(())
    }

    pub fn grant_cache_duration(&self) -> Option<Duration> {
        if self.grant_cache_ttl > 0 {
            Some(Duration::from_secs(self.grant_cache_ttl as u64))
        } else {
            None
        }
    }

    #[deprecated(
        since = "0.2.0",
        note = "Use BdKeys named key methods (token_info / login_token / ...) instead"
    )]
    pub fn make_key(&self, suffix: &str, id: &str) -> String {
        format!("{}{}{}", self.storage_key_prefix, suffix, id)
    }

    pub fn key_prefix(&self) -> &str {
        &self.storage_key_prefix
    }

    pub fn encode<T: Serialize + ?Sized>(&self, value: &T) -> BdTokenResult<String> {
        self.serializer.encode(value).map_err(BdTokenError::from)
    }

    pub fn decode<T: DeserializeOwned>(&self, raw: &str) -> BdTokenResult<T> {
        self.serializer.decode(raw).map_err(BdTokenError::from)
    }
}

#[derive(Debug, Clone, Copy, Serialize, Deserialize)]
pub enum TokenStyle {
    Uuid,

    SimpleUuid,

    Random32,

    Random64,

    Random128,

    Jwt,

    Hash,

    Timestamp,

    Tik,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum LogoutMode {
    #[default]
    Logout,

    KickOut,

    Replaced,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum ReplacedLoginExitMode {
    #[default]
    OldDevice,

    NewDevice,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum ReplacedRange {
    #[default]
    CurrDeviceType,

    AllDeviceType,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum GrantWritePolicy {
    Allow,

    #[default]
    Warn,

    Reject,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum LogoutRange {
    #[default]
    Token,

    Account,
}

#[derive(Default)]
pub struct BdTokenConfigBuilder {
    config: BdTokenConfig,

    storage: Option<Arc<dyn BdStorage>>,

    listeners: Vec<Arc<dyn BdTokenListener>>,

    serializer: Option<SharedSerializer>,

    event_bus: Option<BdTokenEventBus>,
}

impl std::fmt::Debug for BdTokenConfigBuilder {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("BdTokenConfigBuilder { .. }")
    }
}

impl BdTokenConfigBuilder {
    pub fn token_name(mut self, name: impl Into<String>) -> Self {
        self.config.token_name = name.into();
        self
    }

    pub fn timeout(mut self, timeout: i64) -> Self {
        self.config.timeout = timeout;
        self
    }

    pub fn active_timeout(mut self, timeout: i64) -> Self {
        self.config.active_timeout = timeout;
        self
    }

    pub fn dynamic_active_timeout(mut self, enabled: bool) -> Self {
        self.config.dynamic_active_timeout = enabled;
        self
    }

    pub fn auto_renew(mut self, enabled: bool) -> Self {
        self.config.auto_renew = enabled;
        self
    }

    pub fn renew_threshold(mut self, seconds: i64) -> Self {
        self.config.renew_threshold = seconds;
        self
    }

    pub fn is_concurrent(mut self, concurrent: bool) -> Self {
        self.config.is_concurrent = concurrent;
        self
    }

    pub fn is_share(mut self, share: bool) -> Self {
        self.config.is_share = share;
        self
    }

    pub fn token_style(mut self, style: TokenStyle) -> Self {
        self.config.token_style = style;
        self
    }

    pub fn is_log(mut self, enabled: bool) -> Self {
        self.config.is_log = enabled;
        self
    }

    pub fn is_read_header(mut self, enabled: bool) -> Self {
        self.config.is_read_header = enabled;
        self
    }

    pub fn is_read_cookie(mut self, enabled: bool) -> Self {
        self.config.is_read_cookie = enabled;
        self
    }

    pub fn is_read_body(mut self, enabled: bool) -> Self {
        self.config.is_read_body = enabled;
        self
    }

    pub fn token_prefix(mut self, prefix: impl Into<String>) -> Self {
        self.config.token_prefix = Some(prefix.into());
        self
    }

    pub fn is_write_cookie(mut self, write: bool) -> Self {
        self.config.cookie.is_write_cookie = write;
        self
    }

    pub fn cookie_domain(mut self, domain: impl Into<String>) -> Self {
        self.config.cookie.domain = Some(domain.into());
        self
    }

    pub fn cookie_path(mut self, path: impl Into<String>) -> Self {
        self.config.cookie.path = Some(path.into());
        self
    }

    pub fn cookie_http_only(mut self, http_only: bool) -> Self {
        self.config.cookie.http_only = http_only;
        self
    }

    pub fn cookie_secure(mut self, secure: bool) -> Self {
        self.config.cookie.secure = secure;
        self
    }

    pub fn cookie_same_site(mut self, same_site: bd_token_adapter::context::SameSite) -> Self {
        self.config.cookie.same_site = Some(same_site);
        self
    }

    pub fn storage_key_prefix(mut self, prefix: impl Into<String>) -> Self {
        self.config.storage_key_prefix = prefix.into();
        self
    }

    pub fn key_layout(mut self, layout: BdKeyLayout) -> Self {
        self.config.key_layout = layout;
        self
    }

    pub fn jwt_secret_key(mut self, key: impl Into<String>) -> Self {
        self.config.jwt_secret_key = Some(key.into());
        self
    }

    pub fn jwt_algorithm(mut self, algorithm: impl Into<String>) -> Self {
        self.config.jwt_algorithm = Some(algorithm.into());
        self
    }

    pub fn jwt_issuer(mut self, issuer: impl Into<String>) -> Self {
        self.config.jwt_issuer = Some(issuer.into());
        self
    }

    pub fn jwt_audience(mut self, audience: impl Into<String>) -> Self {
        self.config.jwt_audience = Some(audience.into());
        self
    }

    pub fn jwt_fallback_on_error(mut self, fallback: bool) -> Self {
        self.config.jwt_fallback_on_error = fallback;
        self
    }

    pub fn enable_nonce(mut self, enable: bool) -> Self {
        self.config.enable_nonce = enable;
        self
    }

    pub fn nonce_timeout(mut self, timeout: i64) -> Self {
        self.config.nonce_timeout = timeout;
        self
    }

    pub fn enable_refresh_token(mut self, enable: bool) -> Self {
        self.config.enable_refresh_token = enable;
        self
    }

    pub fn refresh_token_timeout(mut self, timeout: i64) -> Self {
        self.config.refresh_token_timeout = timeout;
        self
    }

    pub fn max_login_count(mut self, count: i64) -> Self {
        self.config.max_login_count = count;
        self
    }

    pub fn overflow_logout_mode(mut self, mode: LogoutMode) -> Self {
        self.config.overflow_logout_mode = mode;
        self
    }

    pub fn replaced_login_exit_mode(mut self, mode: ReplacedLoginExitMode) -> Self {
        self.config.replaced_login_exit_mode = mode;
        self
    }

    pub fn replaced_range(mut self, range: ReplacedRange) -> Self {
        self.config.replaced_range = range;
        self
    }

    pub fn right_now_create_token_session(mut self, enabled: bool) -> Self {
        self.config.right_now_create_token_session = enabled;
        self
    }

    pub fn token_session_check_login(mut self, enabled: bool) -> Self {
        self.config.token_session_check_login = enabled;
        self
    }

    pub fn logout_range(mut self, range: LogoutRange) -> Self {
        self.config.logout_range = range;
        self
    }

    pub fn is_logout_keep_token_session(mut self, keep: bool) -> Self {
        self.config.is_logout_keep_token_session = keep;
        self
    }

    pub fn grant_cache_ttl(mut self, seconds: i64) -> Self {
        self.config.grant_cache_ttl = seconds;
        self
    }

    pub fn grant_cache_max_entries(mut self, max: usize) -> Self {
        self.config.grant_cache_max_entries = max;
        self
    }

    pub fn grant_cache_single_flight(mut self, enabled: bool) -> Self {
        self.config.grant_cache_single_flight = enabled;
        self
    }

    pub fn grant_request_scope(mut self, enabled: bool) -> Self {
        self.config.grant_request_scope = enabled;
        self
    }

    pub fn grant_write_policy(mut self, policy: GrantWritePolicy) -> Self {
        self.config.grant_write_policy = policy;
        self
    }

    pub fn role_wildcard(mut self, enabled: bool) -> Self {
        self.config.role_wildcard = enabled;
        self
    }

    pub fn context_auto_create(mut self, enable: bool) -> Self {
        self.config.context_auto_create = enable;
        self
    }

    pub fn http_basic(mut self, account: impl Into<String>) -> Self {
        self.config.http_basic = account.into();
        self
    }

    pub fn same_token_timeout(mut self, timeout: i64) -> Self {
        self.config.same_token_timeout = timeout;
        self
    }

    pub fn same_token_header(mut self, name: impl Into<String>) -> Self {
        self.config.same_token_header = name.into();
        self
    }

    pub fn max_try_times(mut self, n: i32) -> Self {
        self.config.max_try_times = n;
        self
    }

    pub fn sign_secret_key(mut self, key: impl Into<String>) -> Self {
        self.config.sign_secret_key = Some(key.into());
        self
    }

    pub fn sign_window_secs(mut self, secs: i64) -> Self {
        self.config.sign_window_secs = secs;
        self
    }

    pub fn serializer(mut self, serializer: SharedSerializer) -> Self {
        self.serializer = Some(serializer);
        self
    }

    pub fn storage(mut self, storage: Arc<dyn BdStorage>) -> Self {
        self.storage = Some(storage);
        self
    }

    pub fn event_bus(mut self, bus: BdTokenEventBus) -> Self {
        self.event_bus = Some(bus);
        self
    }

    pub fn register_listener(mut self, listener: Arc<dyn BdTokenListener>) -> Self {
        self.listeners.push(listener);
        self
    }

    #[allow(clippy::panic)]
    pub fn build(self) -> crate::BdTokenManager {
        self.try_build()
            .unwrap_or_else(|e| panic!("BdTokenConfigBuilder::build failed: {e}"))
    }

    pub fn try_build(self) -> BdTokenResult<crate::BdTokenManager> {
        let manager = self.try_build_manager_only()?;
        if let Err(BdTokenError::AlreadyInitialized) =
            crate::StpUtil::try_init_manager(manager.clone())
        {
            tracing::warn!(
                "StpUtil already initialized; returning Manager without replacing global instance"
            );
        }
        Ok(manager)
    }

    #[allow(clippy::panic)]
    pub fn build_manager_only(self) -> crate::BdTokenManager {
        self.try_build_manager_only()
            .unwrap_or_else(|e| panic!("BdTokenConfigBuilder::build_manager_only failed: {e}"))
    }

    fn try_build_manager_only(self) -> BdTokenResult<crate::BdTokenManager> {
        let mut config = self.config;
        if let Some(serializer) = self.serializer {
            config.serializer = serializer;
        }
        config.validate_jwt()?;
        config.validate_token_io()?;
        let storage = self.storage.ok_or_else(|| {
            BdTokenError::ConfigError("Storage must be set before building BdTokenManager".into())
        })?;
        let mut manager = crate::BdTokenManager::new(storage, config);

        if let Some(bus) = self.event_bus {
            manager = manager.with_event_bus(bus);
        }

        if !self.listeners.is_empty() {
            let event_bus = manager.event_bus();
            for listener in self.listeners {
                event_bus.register(listener);
            }
        }

        Ok(manager)
    }

    #[allow(clippy::panic)]
    pub fn build_config(self) -> BdTokenConfig {
        self.try_build_config()
            .unwrap_or_else(|e| panic!("BdTokenConfigBuilder::build_config failed: {e}"))
    }

    pub fn try_build_config(self) -> BdTokenResult<BdTokenConfig> {
        let mut config = self.config;
        if let Some(serializer) = self.serializer {
            config.serializer = serializer;
        }
        config.validate_jwt()?;
        Ok(config)
    }
}
