use std::collections::HashMap;
use std::sync::{Arc, Mutex};
use std::time::Duration;

use rsa::RsaPublicKey;

use crate::config::BrainIDConfig;
use crate::crypto::jwks::JwksCache;
use crate::crypto::keys::load_public_key;
use crate::error::BrainIDError;
use crate::protocol::ProtocolKind;
use crate::store::{
    ClockFn, InMemoryLogoutStore, InMemoryPendingLoginStore, InMemorySessionStore, LogoutStore,
    PendingLoginStore, SessionStore, system_now_seconds,
};

mod login;
mod logout;
mod session;

pub use login::sanitize_redirect_after;
pub(crate) use login::{basic_auth_header, is_safe_redirect_after};
pub use logout::{
    bearer_token_from_header, compute_test_proof, extract_cookie_value, verify_test_proof,
};
pub use session::resolve_authenticated_session;

pub(crate) type SamlMetadataCache = Arc<Mutex<HashMap<String, (u64, Vec<u8>)>>>;
pub(crate) type SamlReplayCache = Arc<Mutex<HashMap<String, u64>>>;

/// Core BrainID authentication / logout client.
pub struct BrainIDAuth {
    pub(crate) config: BrainIDConfig,
    pub(crate) session_store: Arc<dyn SessionStore>,
    pub(crate) pending_login_store: Arc<dyn PendingLoginStore>,
    pub(crate) logout_store: Arc<dyn LogoutStore>,
    pub(crate) jwks_cache: JwksCache,
    pub(crate) http: reqwest::Client,
    pub(crate) now_fn: ClockFn,
    pub(crate) jwt_public_key: Option<RsaPublicKey>,
    pub(crate) saml_metadata_cache: SamlMetadataCache,
    pub(crate) saml_replay_cache: SamlReplayCache,
}

fn prepare_config(config: BrainIDConfig) -> Result<(BrainIDConfig, Option<RsaPublicKey>), BrainIDError> {
    config.validate()?;
    let mut normalized = config;
    normalized.normalize();
    let jwt_public_key = if normalized.protocol_kind() == ProtocolKind::Jwt {
        let key = load_public_key(&normalized.jwt_public_key).map_err(|error| {
            BrainIDError::ConfigError(format!("invalid jwt_public_key: {error}"))
        })?;
        Some(key)
    } else {
        None
    };
    Ok((normalized, jwt_public_key))
}

fn build_http_client(config: &BrainIDConfig) -> Result<reqwest::Client, BrainIDError> {
    let timeout = Duration::from_secs(config.http_timeout_seconds.max(1));
    reqwest::Client::builder()
        .timeout(timeout)
        .build()
        .map_err(|error| {
            BrainIDError::ConfigError(format!("failed to build HTTP client: {error}"))
        })
}

impl BrainIDAuth {
    /// Construct with in-memory stores and a default HTTP client.
    pub fn new(config: BrainIDConfig) -> Result<Self, BrainIDError> {
        let (config, jwt_public_key) = prepare_config(config)?;
        let http = build_http_client(&config)?;
        let jwks_cache = JwksCache::new(http.clone(), config.jwks_cache_ttl_seconds);
        Ok(Self {
            config,
            session_store: Arc::new(InMemorySessionStore::new()),
            pending_login_store: Arc::new(InMemoryPendingLoginStore::new()),
            logout_store: Arc::new(InMemoryLogoutStore::new()),
            jwks_cache,
            http,
            now_fn: Arc::new(system_now_seconds),
            jwt_public_key,
            saml_metadata_cache: Arc::new(Mutex::new(HashMap::new())),
            saml_replay_cache: Arc::new(Mutex::new(HashMap::new())),
        })
    }

    /// Construct with custom stores.
    pub fn with_stores(
        config: BrainIDConfig,
        session_store: Arc<dyn SessionStore>,
        pending_login_store: Arc<dyn PendingLoginStore>,
        logout_store: Arc<dyn LogoutStore>,
    ) -> Result<Self, BrainIDError> {
        let (config, jwt_public_key) = prepare_config(config)?;
        let http = build_http_client(&config)?;
        let jwks_cache = JwksCache::new(http.clone(), config.jwks_cache_ttl_seconds);
        Ok(Self {
            config,
            session_store,
            pending_login_store,
            logout_store,
            jwks_cache,
            http,
            now_fn: Arc::new(system_now_seconds),
            jwt_public_key,
            saml_metadata_cache: Arc::new(Mutex::new(HashMap::new())),
            saml_replay_cache: Arc::new(Mutex::new(HashMap::new())),
        })
    }

    /// Override the clock (unix seconds) used by token/session/protocol time validation and store TTLs.
    pub fn with_clock(mut self, now_fn: ClockFn) -> Self {
        self.session_store.set_clock(now_fn.clone());
        self.pending_login_store.set_clock(now_fn.clone());
        self.logout_store.set_clock(now_fn.clone());
        self.now_fn = now_fn;
        self
    }

    /// Override the HTTP client used for token/JWKS/introspection/metadata calls.
    pub fn with_http_client(mut self, http: reqwest::Client) -> Self {
        self.jwks_cache = JwksCache::new(http.clone(), self.config.jwks_cache_ttl_seconds);
        self.http = http;
        self
    }

    pub fn config(&self) -> &BrainIDConfig {
        &self.config
    }

    pub fn now(&self) -> u64 {
        (self.now_fn)()
    }

    pub fn session_store(&self) -> &Arc<dyn SessionStore> {
        &self.session_store
    }

    pub fn pending_login_store(&self) -> &Arc<dyn PendingLoginStore> {
        &self.pending_login_store
    }

    /// Whether a RabbitMQ logout consumer is configured.
    pub fn rabbitmq_enabled(&self) -> bool {
        !self.config.rabbitmq_url.trim().is_empty()
    }
}

/// Save a locally established session for any protocol.
#[allow(clippy::too_many_arguments)]
pub(crate) async fn save_protocol_session(
    auth: &BrainIDAuth,
    subject: String,
    sid: Option<String>,
    id_token: String,
    access_token: String,
    refresh_token: Option<String>,
    claims: serde_json::Map<String, serde_json::Value>,
    redirect_after: String,
) -> Result<crate::model::CallbackResult, BrainIDError> {
    let now = auth.now();
    let sid = sid.filter(|value| !value.trim().is_empty());
    let session = crate::model::Session {
        session_id: uuid::Uuid::new_v4().to_string(),
        subject,
        sid,
        id_token,
        access_token,
        refresh_token,
        claims,
        created_at: now,
        last_accessed_at: now,
        expires_at: now.saturating_add(auth.config.session_ttl_seconds),
    };
    auth.session_store.save_session(session.clone()).await?;
    let redirect_after = if redirect_after.is_empty() {
        "/".to_string()
    } else {
        redirect_after
    };
    Ok(crate::model::CallbackResult {
        session,
        redirect_after,
    })
}
