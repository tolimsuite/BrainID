use std::sync::Arc;

use bd_token_adapter::serializer::SharedSerializer;
use bd_token_adapter::storage::BdStorage;
use bd_token_core::config::TokenStyle;
use bd_token_core::event::{BdTokenEventBus, BdTokenListener};
use bd_token_core::keys::BdKeyLayout;
use bd_token_core::{BdTokenConfig, BdTokenManager};

#[derive(Clone)]
pub struct BdTokenState {
    pub manager: Arc<BdTokenManager>,
}

impl std::fmt::Debug for BdTokenState {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("BdTokenState")
            .field("manager", &self.manager)
            .finish()
    }
}

impl BdTokenState {
    pub fn new(storage: Arc<dyn BdStorage>, config: BdTokenConfig) -> Self {
        Self {
            manager: Arc::new(BdTokenManager::new(storage, config)),
        }
    }

    pub fn from_manager(manager: BdTokenManager) -> Self {
        Self {
            manager: Arc::new(manager),
        }
    }

    pub fn builder() -> BdTokenStateBuilder {
        BdTokenStateBuilder::default()
    }
}

#[derive(Default)]
pub struct BdTokenStateBuilder {
    config_builder: bd_token_core::config::BdTokenConfigBuilder,
}

impl std::fmt::Debug for BdTokenStateBuilder {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("BdTokenStateBuilder { .. }")
    }
}

impl BdTokenStateBuilder {
    pub fn storage(mut self, storage: Arc<dyn BdStorage>) -> Self {
        self.config_builder = self.config_builder.storage(storage);
        self
    }

    pub fn token_name(mut self, name: impl Into<String>) -> Self {
        self.config_builder = self.config_builder.token_name(name);
        self
    }

    pub fn token_style(mut self, style: TokenStyle) -> Self {
        self.config_builder = self.config_builder.token_style(style);
        self
    }

    pub fn timeout(mut self, timeout: i64) -> Self {
        self.config_builder = self.config_builder.timeout(timeout);
        self
    }

    pub fn active_timeout(mut self, timeout: i64) -> Self {
        self.config_builder = self.config_builder.active_timeout(timeout);
        self
    }

    pub fn dynamic_active_timeout(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.dynamic_active_timeout(enabled);
        self
    }

    pub fn auto_renew(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.auto_renew(enabled);
        self
    }

    pub fn renew_threshold(mut self, seconds: i64) -> Self {
        self.config_builder = self.config_builder.renew_threshold(seconds);
        self
    }

    pub fn is_concurrent(mut self, concurrent: bool) -> Self {
        self.config_builder = self.config_builder.is_concurrent(concurrent);
        self
    }

    pub fn is_share(mut self, share: bool) -> Self {
        self.config_builder = self.config_builder.is_share(share);
        self
    }

    pub fn is_log(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.is_log(enabled);
        self
    }

    pub fn is_read_header(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.is_read_header(enabled);
        self
    }

    pub fn is_read_cookie(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.is_read_cookie(enabled);
        self
    }

    pub fn is_read_body(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.is_read_body(enabled);
        self
    }

    pub fn token_prefix(mut self, prefix: impl Into<String>) -> Self {
        self.config_builder = self.config_builder.token_prefix(prefix);
        self
    }

    pub fn is_write_cookie(mut self, write: bool) -> Self {
        self.config_builder = self.config_builder.is_write_cookie(write);
        self
    }

    pub fn cookie_domain(mut self, domain: impl Into<String>) -> Self {
        self.config_builder = self.config_builder.cookie_domain(domain);
        self
    }

    pub fn cookie_path(mut self, path: impl Into<String>) -> Self {
        self.config_builder = self.config_builder.cookie_path(path);
        self
    }

    pub fn cookie_http_only(mut self, http_only: bool) -> Self {
        self.config_builder = self.config_builder.cookie_http_only(http_only);
        self
    }

    pub fn cookie_secure(mut self, secure: bool) -> Self {
        self.config_builder = self.config_builder.cookie_secure(secure);
        self
    }

    pub fn cookie_same_site(mut self, same_site: bd_token_adapter::context::SameSite) -> Self {
        self.config_builder = self.config_builder.cookie_same_site(same_site);
        self
    }

    pub fn max_login_count(mut self, count: i64) -> Self {
        self.config_builder = self.config_builder.max_login_count(count);
        self
    }

    pub fn overflow_logout_mode(mut self, mode: bd_token_core::config::LogoutMode) -> Self {
        self.config_builder = self.config_builder.overflow_logout_mode(mode);
        self
    }

    pub fn replaced_login_exit_mode(
        mut self,
        mode: bd_token_core::config::ReplacedLoginExitMode,
    ) -> Self {
        self.config_builder = self.config_builder.replaced_login_exit_mode(mode);
        self
    }

    pub fn replaced_range(mut self, range: bd_token_core::config::ReplacedRange) -> Self {
        self.config_builder = self.config_builder.replaced_range(range);
        self
    }

    pub fn storage_key_prefix(mut self, prefix: impl Into<String>) -> Self {
        self.config_builder = self.config_builder.storage_key_prefix(prefix);
        self
    }

    pub fn key_layout(mut self, layout: BdKeyLayout) -> Self {
        self.config_builder = self.config_builder.key_layout(layout);
        self
    }

    pub fn jwt_secret_key(mut self, key: impl Into<String>) -> Self {
        self.config_builder = self.config_builder.jwt_secret_key(key);
        self
    }

    pub fn jwt_algorithm(mut self, algorithm: impl Into<String>) -> Self {
        self.config_builder = self.config_builder.jwt_algorithm(algorithm);
        self
    }

    pub fn jwt_issuer(mut self, issuer: impl Into<String>) -> Self {
        self.config_builder = self.config_builder.jwt_issuer(issuer);
        self
    }

    pub fn jwt_audience(mut self, audience: impl Into<String>) -> Self {
        self.config_builder = self.config_builder.jwt_audience(audience);
        self
    }

    pub fn jwt_fallback_on_error(mut self, fallback: bool) -> Self {
        self.config_builder = self.config_builder.jwt_fallback_on_error(fallback);
        self
    }

    pub fn enable_nonce(mut self, enable: bool) -> Self {
        self.config_builder = self.config_builder.enable_nonce(enable);
        self
    }

    pub fn nonce_timeout(mut self, timeout: i64) -> Self {
        self.config_builder = self.config_builder.nonce_timeout(timeout);
        self
    }

    pub fn enable_refresh_token(mut self, enable: bool) -> Self {
        self.config_builder = self.config_builder.enable_refresh_token(enable);
        self
    }

    pub fn refresh_token_timeout(mut self, timeout: i64) -> Self {
        self.config_builder = self.config_builder.refresh_token_timeout(timeout);
        self
    }

    pub fn right_now_create_token_session(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.right_now_create_token_session(enabled);
        self
    }

    pub fn token_session_check_login(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.token_session_check_login(enabled);
        self
    }

    pub fn logout_range(mut self, range: bd_token_core::config::LogoutRange) -> Self {
        self.config_builder = self.config_builder.logout_range(range);
        self
    }

    pub fn is_logout_keep_token_session(mut self, keep: bool) -> Self {
        self.config_builder = self.config_builder.is_logout_keep_token_session(keep);
        self
    }

    pub fn grant_cache_ttl(mut self, seconds: i64) -> Self {
        self.config_builder = self.config_builder.grant_cache_ttl(seconds);
        self
    }

    pub fn grant_cache_max_entries(mut self, max: usize) -> Self {
        self.config_builder = self.config_builder.grant_cache_max_entries(max);
        self
    }

    pub fn grant_cache_single_flight(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.grant_cache_single_flight(enabled);
        self
    }

    pub fn grant_request_scope(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.grant_request_scope(enabled);
        self
    }

    pub fn grant_write_policy(mut self, policy: bd_token_core::config::GrantWritePolicy) -> Self {
        self.config_builder = self.config_builder.grant_write_policy(policy);
        self
    }

    pub fn role_wildcard(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.role_wildcard(enabled);
        self
    }

    pub fn context_auto_create(mut self, enabled: bool) -> Self {
        self.config_builder = self.config_builder.context_auto_create(enabled);
        self
    }

    pub fn max_try_times(mut self, n: i32) -> Self {
        self.config_builder = self.config_builder.max_try_times(n);
        self
    }

    pub fn sign_secret_key(mut self, key: impl Into<String>) -> Self {
        self.config_builder = self.config_builder.sign_secret_key(key);
        self
    }

    pub fn sign_window_secs(mut self, secs: i64) -> Self {
        self.config_builder = self.config_builder.sign_window_secs(secs);
        self
    }

    pub fn serializer(mut self, serializer: SharedSerializer) -> Self {
        self.config_builder = self.config_builder.serializer(serializer);
        self
    }

    pub fn event_bus(mut self, bus: BdTokenEventBus) -> Self {
        self.config_builder = self.config_builder.event_bus(bus);
        self
    }

    pub fn register_listener(mut self, listener: Arc<dyn BdTokenListener>) -> Self {
        self.config_builder = self.config_builder.register_listener(listener);
        self
    }

    pub fn build(self) -> BdTokenState {
        let manager = self.config_builder.build();
        BdTokenState {
            manager: Arc::new(manager),
        }
    }
}
