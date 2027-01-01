use std::sync::Arc;

use async_trait::async_trait;
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_application_oidc::{RsaJwk, RsaPublicJwk};
use brainid_communal::entity::authn::IdentityProviderEntity;
use brainid_core::context::ServerProperties;
use brainid_protocol_oidc::authorization::OAuth2Authorization;
use brainid_protocol_oidc::client::{
    ClientSettings, RegisteredClient, RegisteredClientRepository, TokenSettings,
};
use brainid_protocol_oidc::constants::{client_authentication_methods, grant_types, scopes};
use brainid_protocol_oidc::error::OidcError;
use brainid_protocol_oidc::logout::BackChannelLogoutToken;
use brainid_protocol_oidc::principal::hash_session_id;
use brainid_protocol_oidc::services::AuthorizationService;
use brainid_support::crypto;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::security::jwt::Rs256Signer;
use chrono::{DateTime, Duration, Utc};
use rsa::traits::{PrivateKeyParts, PublicKeyParts};
use rsa::{BigUint, RsaPrivateKey, RsaPublicKey};
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};
use sqlx::PgPool;
use tokio::sync::RwLock;

use crate::models::{IdentityProviderResult, LoginConfigResult};
use crate::ports::PasswordEncoder;

pub use brainid_protocol_oidc::principal::hash_session_id as hash_session_id_base64url;

pub const JWK_KEY: &str = "brainid:oidc:internal:jwk";
pub const SESSION_SID_KEY_PREFIX: &str = "brainid:oidc:internal:sid:";
pub const SESSION_INDEX_TTL_SECONDS: u64 = 8 * 24 * 3600;
pub const LOGOUT_TOKEN_TTL_SECONDS: i64 = 120;
pub const DEFAULT_CACHE_PREFIX: &str = "brainid";

pub fn prefixed_key(cache_prefix: &str, key: &str) -> String {
    let prefix = cache_prefix.trim_end_matches(':');
    if prefix.is_empty() {
        key.to_string()
    } else {
        format!("{prefix}:{key}")
    }
}

pub fn to_login_config(entities: &[IdentityProviderEntity]) -> LoginConfigResult {
    LoginConfigResult {
        idps: entities
            .iter()
            .filter_map(|entity| {
                let code = entity.code.clone()?;
                let provider_type = entity.r#type.clone()?;
                Some(IdentityProviderResult {
                    authorization_uri: format!(
                        "{}/authn/{provider_type}/{code}",
                        brainid_core::web::API_PREFIX
                    ),
                    code,
                    name: entity.name.clone().unwrap_or_default(),
                    provider_type,
                    category: entity.category.clone().unwrap_or_default(),
                })
            })
            .collect(),
    }
}

#[async_trait]
pub trait RedisStringStore: Send + Sync {
    async fn get(&self, key: &str) -> Result<Option<String>, BrainIdException>;
    async fn set(&self, key: &str, value: &str) -> Result<(), BrainIdException>;
    /// Atomically stores the value only when the key does not exist (Redis `SET ... NX`).
    /// Implementations backed by in-memory stores may keep the default non-atomic fallback.
    async fn set_if_absent(&self, key: &str, value: &str) -> Result<bool, BrainIdException> {
        if self.get(key).await?.is_some() {
            return Ok(false);
        }
        self.set(key, value).await?;
        Ok(true)
    }
}

pub const INTERNAL_JWK_VERSION: u32 = 2;

#[derive(Clone, Serialize, Deserialize)]
struct StoredInternalKey {
    #[serde(default = "default_key_active")]
    active: bool,
    public: RsaPublicJwk,
    private: String,
}

fn default_key_active() -> bool {
    true
}

#[derive(Clone, Serialize, Deserialize)]
struct StoredInternalJwk {
    v: u32,
    #[serde(default)]
    keys: Vec<StoredInternalKey>,
}

fn jwk_parse_error() -> BrainIdException {
    BrainIdException::new(Messages::get0("error.auth.oidc.jwk_parse_failed"))
}

fn jwk_generate_error() -> BrainIdException {
    BrainIdException::new(Messages::get0("error.auth.oidc.jwk_generate_failed"))
}

fn master_key_missing_error() -> BrainIdException {
    BrainIdException::new(Messages::get0("error.support.crypto.master_key_missing"))
}

fn decryption_failed_error() -> BrainIdException {
    BrainIdException::new(Messages::get0("error.support.crypto.decryption_failed"))
}

/// Cached signing material for one RSA key. The private key is parsed and precomputed once and
/// shared through an `Arc`; `Debug` never prints key material.
pub struct SigningMaterial {
    public: RsaPublicJwk,
    private_key: Arc<RsaPrivateKey>,
    signer: Rs256Signer,
}

impl std::fmt::Debug for SigningMaterial {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("SigningMaterial")
            .field("kid", &self.public.kid)
            .field("kty", &self.public.kty)
            .field("private_key", &"<redacted>")
            .finish()
    }
}

impl SigningMaterial {
    pub fn new(
        kid: &str,
        private_key: RsaPrivateKey,
        public_key: RsaPublicKey,
    ) -> Result<Self, BrainIdException> {
        let public = RsaPublicJwk {
            kty: "RSA".to_string(),
            kid: kid.to_string(),
            n: URL_SAFE_NO_PAD.encode(public_key.n().to_bytes_be()),
            e: URL_SAFE_NO_PAD.encode(public_key.e().to_bytes_be()),
        };
        let signer = Rs256Signer::new(&private_key);
        Ok(Self {
            public,
            private_key: Arc::new(private_key),
            signer,
        })
    }

    pub fn from_rsa_keys(
        kid: &str,
        private_key: &RsaPrivateKey,
        public_key: &RsaPublicKey,
    ) -> Result<Self, BrainIdException> {
        let mut private_key = private_key.clone();
        if private_key.dp().is_none() {
            private_key
                .precompute()
                .map_err(|error| BrainIdException::new(error.to_string()))?;
        }
        Self::new(kid, private_key, public_key.clone())
    }

    pub fn from_jwk(jwk: &RsaJwk) -> Result<Self, BrainIdException> {
        let private_key = private_key_from_jwk(jwk).map_err(|_| jwk_parse_error())?;
        let public_key = public_key_from_jwk(jwk).map_err(|_| jwk_parse_error())?;
        Self::from_rsa_keys(&jwk.kid, &private_key, &public_key)
    }

    pub fn kid(&self) -> &str {
        &self.public.kid
    }

    pub fn public(&self) -> RsaPublicJwk {
        self.public.clone()
    }

    pub fn private_key(&self) -> &RsaPrivateKey {
        &self.private_key
    }

    pub fn sign_jwt(&self, header: &Value, claims: &Value) -> Result<String, BrainIdException> {
        self.signer.sign_jwt(header, claims).map_err(|_| {
            BrainIdException::new(Messages::get0("error.auth.oidc.logout_token_sign_failed"))
        })
    }

    pub fn to_jwk(&self) -> Result<RsaJwk, BrainIdException> {
        let public_key = public_key_from_public_jwk(&self.public)?;
        RsaJwk::from_rsa_keys(&self.public.kid, &self.private_key, &public_key)
            .ok_or_else(jwk_parse_error)
    }

    fn stored_key(&self, master_key: &str) -> Result<StoredInternalKey, BrainIdException> {
        let jwk = self.to_jwk()?;
        let serialized = serde_json::to_string(&jwk).map_err(|_| jwk_generate_error())?;
        let encrypted = crypto::aes_gcm_encrypt(&serialized, master_key).map_err(|_| {
            BrainIdException::new(Messages::get0("error.support.crypto.master_key_invalid"))
        })?;
        Ok(StoredInternalKey {
            active: true,
            public: self.public.clone(),
            private: encrypted,
        })
    }
}

pub struct InternalJwkSource {
    store: Option<Arc<dyn RedisStringStore>>,
    cache_prefix: String,
    db_pool: Option<PgPool>,
    static_key: Option<String>,
    active: RwLock<Option<Vec<Arc<SigningMaterial>>>>,
}

impl InternalJwkSource {
    pub fn new(store: Arc<dyn RedisStringStore>, cache_prefix: impl Into<String>) -> Self {
        Self {
            store: Some(store),
            cache_prefix: cache_prefix.into(),
            db_pool: None,
            static_key: None,
            active: RwLock::new(None),
        }
    }

    /// Builds a source backed directly by cached signing material (used for application-scoped
    /// OIDC certificates loaded from `brainid_app_cert`).
    pub fn from_signing_material(material: Arc<SigningMaterial>) -> Self {
        Self {
            store: None,
            cache_prefix: String::new(),
            db_pool: None,
            static_key: None,
            active: RwLock::new(Some(vec![material])),
        }
    }

    /// Supplies the database pool used to resolve the legacy `security.aes_secret` row when no
    /// external `BRAINID_SECURITY_AESMASTERKEY` is configured.
    pub fn with_pool(mut self, pool: PgPool) -> Self {
        self.db_pool = Some(pool);
        self
    }

    /// Supplies a fixed master key (tests and non-database callers). The external environment key
    /// still takes precedence.
    pub fn with_master_key(mut self, key: impl Into<String>) -> Self {
        self.static_key = Some(key.into());
        self
    }

    pub fn key_name(&self) -> String {
        prefixed_key(&self.cache_prefix, JWK_KEY)
    }

    async fn master_key(&self) -> Result<Option<String>, BrainIdException> {
        match crypto::external_master_key() {
            Ok(Some(key)) => return Ok(Some(key)),
            Ok(None) => {}
            Err(_) => {
                return Err(BrainIdException::new(Messages::get0(
                    "error.support.crypto.master_key_invalid",
                )));
            }
        }
        if let Some(key) = self
            .static_key
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
        {
            return Ok(Some(key.to_string()));
        }
        if let Some(pool) = &self.db_pool {
            let db_key: Option<String> = sqlx::query_scalar(
                "SELECT value_ FROM brainid_setting WHERE name_ = 'security.aes_secret' AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
            )
            .fetch_optional(pool)
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
            return Ok(db_key.filter(|value| !value.trim().is_empty()));
        }
        Ok(None)
    }

    pub async fn signing_key(&self) -> Result<RsaJwk, BrainIdException> {
        self.signing_material().await?.to_jwk()
    }

    pub async fn signing_material(&self) -> Result<Arc<SigningMaterial>, BrainIdException> {
        self.active_materials()
            .await?
            .into_iter()
            .next()
            .ok_or_else(jwk_parse_error)
    }

    async fn active_materials(&self) -> Result<Vec<Arc<SigningMaterial>>, BrainIdException> {
        if let Some(active) = self.active.read().await.clone()
            && !active.is_empty()
        {
            return Ok(active);
        }
        let mut guard = self.active.write().await;
        if let Some(active) = guard.clone()
            && !active.is_empty()
        {
            return Ok(active);
        }
        let active = self.load_or_create_active().await?;
        *guard = Some(active.clone());
        Ok(active)
    }

    /// Publishes only public JWK fields for every active key. This never decrypts or parses the
    /// private components and is safe to call from the public `/connect/jwks` endpoint.
    pub async fn public_jwks(&self) -> Result<Vec<RsaPublicJwk>, BrainIdException> {
        if let Some(active) = self.active.read().await.clone()
            && !active.is_empty()
        {
            return Ok(active.iter().map(|material| material.public()).collect());
        }
        let store = self.store.as_ref().ok_or_else(jwk_parse_error)?;
        let stored = store
            .get(&self.key_name())
            .await?
            .filter(|value| has_text(value))
            .ok_or_else(jwk_parse_error)?;
        public_jwks_from_stored(&stored)
    }

    /// Generates a new RSA signing key, makes it the primary kid and keeps all previously active
    /// keys published in JWKS for verification of unexpired tokens.
    pub async fn rotate_key(&self) -> Result<RsaPublicJwk, BrainIdException> {
        let store = self.store.as_ref().ok_or_else(jwk_parse_error)?;
        let master_key = self
            .master_key()
            .await?
            .ok_or_else(master_key_missing_error)?;
        let existing = match store
            .get(&self.key_name())
            .await?
            .filter(|value| has_text(value))
        {
            Some(_) => self.active_materials().await?,
            None => Vec::new(),
        };
        let (private_key, public_key) =
            crypto::generate_rsa_key_pair(2048).map_err(|_| jwk_generate_error())?;
        let kid = uuid::Uuid::new_v4().to_string();
        let material = Arc::new(SigningMaterial::new(&kid, private_key, public_key)?);
        let mut materials = vec![material.clone()];
        materials.extend(existing);
        let keys = materials
            .iter()
            .map(|material| material.stored_key(&master_key))
            .collect::<Result<Vec<_>, _>>()?;
        let document = StoredInternalJwk {
            v: INTERNAL_JWK_VERSION,
            keys,
        };
        let serialized = serde_json::to_string(&document).map_err(|_| jwk_generate_error())?;
        store.set(&self.key_name(), &serialized).await?;
        *self.active.write().await = Some(materials);
        Ok(material.public())
    }

    async fn load_or_create_active(&self) -> Result<Vec<Arc<SigningMaterial>>, BrainIdException> {
        let store = self.store.as_ref().ok_or_else(jwk_parse_error)?;
        let key_name = self.key_name();
        let stored = store.get(&key_name).await?;
        if let Some(stored) = stored.filter(|value| has_text(value)) {
            return self.parse_or_migrate(&stored, store, &key_name).await;
        }
        let master_key = self
            .master_key()
            .await?
            .ok_or_else(master_key_missing_error)?;
        let (private_key, public_key) =
            crypto::generate_rsa_key_pair(2048).map_err(|_| jwk_generate_error())?;
        let kid = uuid::Uuid::new_v4().to_string();
        let material = Arc::new(SigningMaterial::new(&kid, private_key, public_key)?);
        let document = StoredInternalJwk {
            v: INTERNAL_JWK_VERSION,
            keys: vec![material.stored_key(&master_key)?],
        };
        let serialized = serde_json::to_string(&document).map_err(|_| jwk_generate_error())?;
        if store.set_if_absent(&key_name, &serialized).await? {
            return Ok(vec![material]);
        }
        let winner = store
            .get(&key_name)
            .await?
            .filter(|value| has_text(value))
            .ok_or_else(jwk_parse_error)?;
        self.parse_or_migrate(&winner, store, &key_name).await
    }

    async fn parse_or_migrate(
        &self,
        stored: &str,
        store: &Arc<dyn RedisStringStore>,
        key_name: &str,
    ) -> Result<Vec<Arc<SigningMaterial>>, BrainIdException> {
        let document: Value = serde_json::from_str(stored).map_err(|_| jwk_parse_error())?;
        let version = document
            .as_object()
            .and_then(|object| object.get("v"))
            .and_then(Value::as_u64);
        match version {
            Some(version) if version == u64::from(INTERNAL_JWK_VERSION) => {
                self.parse_versioned(stored).await
            }
            Some(_) => Err(jwk_parse_error()),
            None => self.parse_legacy_and_migrate(stored, store, key_name).await,
        }
    }

    async fn parse_versioned(
        &self,
        stored: &str,
    ) -> Result<Vec<Arc<SigningMaterial>>, BrainIdException> {
        let document: StoredInternalJwk =
            serde_json::from_str(stored).map_err(|_| jwk_parse_error())?;
        let master_key = self
            .master_key()
            .await?
            .ok_or_else(master_key_missing_error)?;
        let mut active = Vec::new();
        for entry in document.keys.into_iter().filter(|entry| entry.active) {
            if !entry.public.is_rsa() {
                return Err(jwk_parse_error());
            }
            let plaintext = crypto::aes_gcm_decrypt(&entry.private, &master_key).map_err(
                |error| match error {
                    crypto::CryptoError::UnsupportedVersion => BrainIdException::new(
                        Messages::get0("error.support.crypto.ciphertext_version_unsupported"),
                    ),
                    _ => decryption_failed_error(),
                },
            )?;
            let jwk: RsaJwk = serde_json::from_str(&plaintext).map_err(|_| jwk_parse_error())?;
            if !jwk.is_rsa() || jwk.kid != entry.public.kid {
                return Err(jwk_parse_error());
            }
            let material = Arc::new(SigningMaterial::from_jwk(&jwk)?);
            if material.public() != entry.public {
                return Err(jwk_parse_error());
            }
            active.push(material);
        }
        if active.is_empty() {
            return Err(jwk_parse_error());
        }
        Ok(active)
    }

    async fn parse_legacy_and_migrate(
        &self,
        stored: &str,
        store: &Arc<dyn RedisStringStore>,
        key_name: &str,
    ) -> Result<Vec<Arc<SigningMaterial>>, BrainIdException> {
        let jwk: RsaJwk = serde_json::from_str(stored).map_err(|_| jwk_parse_error())?;
        if !jwk.is_rsa() {
            return Err(jwk_parse_error());
        }
        let material = Arc::new(SigningMaterial::from_jwk(&jwk)?);
        // Lazy migration: rewrite the legacy plaintext single-JWK value as an encrypted document.
        // If no master key is available (database-only test stores without a key source), keep
        // reading the legacy value so existing tests and upgraded deployments stay functional.
        if let Ok(Some(master_key)) = self.master_key().await {
            let document = StoredInternalJwk {
                v: INTERNAL_JWK_VERSION,
                keys: vec![material.stored_key(&master_key)?],
            };
            if let Ok(serialized) = serde_json::to_string(&document)
                && let Err(error) = store.set(key_name, &serialized).await
            {
                tracing::warn!(
                    %error,
                    "{}",
                    Messages::get0("log.auth.jwks.migration_failed")
                );
            }
        }
        Ok(vec![material])
    }
}

/// Parses the public-only JWKS view from the stored internal key document. Versioned documents
/// expose `keys[].public`; legacy single-JWK documents expose only the public fields and ignore
/// the private components without parsing them.
pub fn public_jwks_from_stored(stored: &str) -> Result<Vec<RsaPublicJwk>, BrainIdException> {
    let document: Value = serde_json::from_str(stored).map_err(|_| jwk_parse_error())?;
    let object = document.as_object().ok_or_else(jwk_parse_error)?;
    if object.get("v").and_then(Value::as_u64) == Some(u64::from(INTERNAL_JWK_VERSION)) {
        let entries = object
            .get("keys")
            .and_then(Value::as_array)
            .ok_or_else(jwk_parse_error)?;
        let mut public_keys = Vec::new();
        for entry in entries {
            let entry = entry.as_object().ok_or_else(jwk_parse_error)?;
            if !entry.get("active").and_then(Value::as_bool).unwrap_or(true) {
                continue;
            }
            let public = entry.get("public").ok_or_else(jwk_parse_error)?;
            let public: RsaPublicJwk =
                serde_json::from_value(public.clone()).map_err(|_| jwk_parse_error())?;
            if !public.is_rsa() {
                return Err(jwk_parse_error());
            }
            public_keys.push(public);
        }
        if public_keys.is_empty() {
            return Err(jwk_parse_error());
        }
        return Ok(public_keys);
    }
    let text = |field: &str| -> Result<String, BrainIdException> {
        object
            .get(field)
            .and_then(Value::as_str)
            .map(str::to_string)
            .ok_or_else(jwk_parse_error)
    };
    let public = RsaPublicJwk {
        kty: text("kty")?,
        kid: text("kid")?,
        n: text("n")?,
        e: text("e")?,
    };
    if !public.is_rsa() {
        return Err(jwk_parse_error());
    }
    Ok(vec![public])
}

pub fn public_jwk_json(jwk: &RsaJwk) -> Value {
    let public = jwk.public();
    json!({
        "keys": [{
            "kty": public.kty,
            "e": public.e,
            "kid": public.kid,
            "n": public.n,
        }]
    })
}

pub fn public_jwk_set_json(keys: &[RsaPublicJwk]) -> Value {
    json!({ "keys": keys })
}

pub fn private_key_from_jwk(jwk: &RsaJwk) -> Result<RsaPrivateKey, BrainIdException> {
    if jwk.kty != "RSA" {
        return Err(jwk_parse_error());
    }
    let error =
        || BrainIdException::new(Messages::get0("error.auth.oidc.logout_token_sign_failed"));
    let n = decode_biguint(&jwk.n).ok_or_else(error)?;
    let e = decode_biguint(&jwk.e).ok_or_else(error)?;
    let d = decode_biguint(&jwk.d).ok_or_else(error)?;
    let p = decode_biguint(&jwk.p).ok_or_else(error)?;
    let q = decode_biguint(&jwk.q).ok_or_else(error)?;
    RsaPrivateKey::from_components(n, e, d, vec![p, q]).map_err(|_| error())
}

pub fn public_key_from_jwk(jwk: &RsaJwk) -> Result<RsaPublicKey, BrainIdException> {
    let error = jwk_parse_error;
    let n = decode_biguint(&jwk.n).ok_or_else(error)?;
    let e = decode_biguint(&jwk.e).ok_or_else(error)?;
    RsaPublicKey::new(n, e).map_err(|_| error())
}

fn public_key_from_public_jwk(public: &RsaPublicJwk) -> Result<RsaPublicKey, BrainIdException> {
    let n = decode_biguint(&public.n).ok_or_else(jwk_parse_error)?;
    let e = decode_biguint(&public.e).ok_or_else(jwk_parse_error)?;
    RsaPublicKey::new(n, e).map_err(|_| jwk_parse_error())
}

fn decode_biguint(component: &str) -> Option<BigUint> {
    URL_SAFE_NO_PAD
        .decode(component)
        .ok()
        .map(|bytes| BigUint::from_bytes_be(&bytes))
}

pub fn sign_rs256_jwt(
    jwk: &RsaJwk,
    header: &Value,
    claims: &Value,
) -> Result<String, BrainIdException> {
    let material = SigningMaterial::from_jwk(jwk).map_err(|_| {
        BrainIdException::new(Messages::get0("error.auth.oidc.logout_token_sign_failed"))
    })?;
    material.sign_jwt(header, claims)
}

pub fn sign_rs256_jwt_with_material(
    material: &SigningMaterial,
    header: &Value,
    claims: &Value,
) -> Result<String, BrainIdException> {
    material.sign_jwt(header, claims)
}

fn logout_claims(
    issuer: &str,
    client: &RegisteredClient,
    authorization: &OAuth2Authorization,
    session_hash: &str,
    now: DateTime<Utc>,
    kid: &str,
) -> Result<(Value, Value), BrainIdException> {
    let token = BackChannelLogoutToken::from_authorization(
        issuer,
        client,
        authorization,
        session_hash,
        now,
        Some(kid.to_string()),
    )
    .map_err(|_| {
        BrainIdException::new(Messages::get0("error.auth.oidc.logout_token_sign_failed"))
    })?;
    let header = json!({
        "alg": "RS256",
        "typ": "logout+jwt",
        "kid": kid,
    });
    let claims = serde_json::to_value(&token.claims).map_err(|_| {
        BrainIdException::new(Messages::get0("error.auth.oidc.logout_token_sign_failed"))
    })?;
    Ok((header, claims))
}

#[allow(clippy::too_many_arguments)]
pub fn create_logout_token(
    issuer: &str,
    client: &RegisteredClient,
    authorization: &OAuth2Authorization,
    session_hash: &str,
    now: DateTime<Utc>,
    jwk: &RsaJwk,
) -> Result<String, BrainIdException> {
    let material = SigningMaterial::from_jwk(jwk).map_err(|_| {
        BrainIdException::new(Messages::get0("error.auth.oidc.logout_token_sign_failed"))
    })?;
    create_logout_token_with_material(issuer, client, authorization, session_hash, now, &material)
}

#[allow(clippy::too_many_arguments)]
pub fn create_logout_token_with_material(
    issuer: &str,
    client: &RegisteredClient,
    authorization: &OAuth2Authorization,
    session_hash: &str,
    now: DateTime<Utc>,
    material: &SigningMaterial,
) -> Result<String, BrainIdException> {
    let (header, claims) = logout_claims(
        issuer,
        client,
        authorization,
        session_hash,
        now,
        material.kid(),
    )?;
    material.sign_jwt(&header, &claims)
}

#[async_trait]
pub trait SessionIndexRedis: Send + Sync {
    async fn set_add(&self, key: &str, member: &str) -> Result<(), BrainIdException>;
    async fn expire(&self, key: &str, ttl_seconds: u64) -> Result<(), BrainIdException>;
    async fn set_remove(&self, key: &str, member: &str) -> Result<(), BrainIdException>;
    async fn set_members(&self, key: &str) -> Result<Vec<String>, BrainIdException>;
    async fn delete(&self, key: &str) -> Result<(), BrainIdException>;
}

pub struct SessionAuthorizationIndex {
    store: Arc<dyn SessionIndexRedis>,
    cache_prefix: String,
}

impl SessionAuthorizationIndex {
    pub fn new(store: Arc<dyn SessionIndexRedis>, cache_prefix: impl Into<String>) -> Self {
        Self {
            store,
            cache_prefix: cache_prefix.into(),
        }
    }

    pub fn key(&self, session_id: &str) -> String {
        prefixed_key(
            &self.cache_prefix,
            &format!("{SESSION_SID_KEY_PREFIX}{session_id}"),
        )
    }

    pub async fn add(
        &self,
        session_id: &str,
        authorization_id: &str,
    ) -> Result<(), BrainIdException> {
        let key = self.key(session_id);
        self.store.set_add(&key, authorization_id).await?;
        self.store.expire(&key, SESSION_INDEX_TTL_SECONDS).await
    }

    pub async fn remove(
        &self,
        session_id: &str,
        authorization_id: &str,
    ) -> Result<(), BrainIdException> {
        self.store
            .set_remove(&self.key(session_id), authorization_id)
            .await
    }

    pub async fn authorization_ids(
        &self,
        session_id: &str,
    ) -> Result<Vec<String>, BrainIdException> {
        self.store.set_members(&self.key(session_id)).await
    }

    pub async fn clear(&self, session_id: &str) -> Result<(), BrainIdException> {
        self.store.delete(&self.key(session_id)).await
    }
}

pub struct SessionIndexedAuthorizationService {
    base: Arc<dyn AuthorizationService>,
    session_index: Arc<SessionAuthorizationIndex>,
}

impl SessionIndexedAuthorizationService {
    pub fn new(
        base: Arc<dyn AuthorizationService>,
        session_index: Arc<SessionAuthorizationIndex>,
    ) -> Self {
        Self {
            base,
            session_index,
        }
    }

    pub fn find_by_id(&self, id: &str) -> Result<Option<OAuth2Authorization>, OidcError> {
        self.base.find_by_id(id)
    }

    pub async fn save(&self, authorization: &OAuth2Authorization) -> Result<(), BrainIdException> {
        self.base
            .save(authorization)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        if let Some(session_id) = authorization_session_id(authorization) {
            self.session_index
                .add(session_id, &authorization.id)
                .await?;
        }
        Ok(())
    }

    pub async fn remove(
        &self,
        authorization: &OAuth2Authorization,
    ) -> Result<(), BrainIdException> {
        if let Some(session_id) = authorization_session_id(authorization) {
            self.session_index
                .remove(session_id, &authorization.id)
                .await?;
        }
        self.base
            .remove(authorization)
            .map_err(|error| BrainIdException::new(error.to_string()))
    }
}

fn authorization_session_id(authorization: &OAuth2Authorization) -> Option<&str> {
    authorization
        .id_token()
        .and_then(|token| token.token.claim_str("sid"))
        .filter(|sid| has_text(sid))
}

pub struct BuiltInRegisteredClientRepository {
    clients: Vec<RegisteredClient>,
    delegate: Option<Arc<dyn RegisteredClientRepository>>,
}

impl BuiltInRegisteredClientRepository {
    pub fn new(
        clients: Vec<RegisteredClient>,
        delegate: Option<Arc<dyn RegisteredClientRepository>>,
    ) -> Self {
        Self { clients, delegate }
    }

    pub fn built_in_only(clients: Vec<RegisteredClient>) -> Self {
        Self {
            clients,
            delegate: None,
        }
    }

    fn find(&self, predicate: impl Fn(&RegisteredClient) -> bool) -> Option<RegisteredClient> {
        self.clients
            .iter()
            .find(|client| predicate(client))
            .cloned()
    }
}

impl RegisteredClientRepository for BuiltInRegisteredClientRepository {
    fn save(&self, registered_client: &RegisteredClient) -> Result<(), OidcError> {
        match &self.delegate {
            Some(delegate) => delegate.save(registered_client),
            None => Err(OidcError::internal(Messages::get0(
                "error.protocol.oidc.persistence_not_supported",
            ))),
        }
    }

    fn find_by_id(&self, id: &str) -> Result<Option<RegisteredClient>, OidcError> {
        if let Some(client) = self.find(|client| client.id == id) {
            return Ok(Some(client));
        }
        match &self.delegate {
            Some(delegate) => delegate.find_by_id(id),
            None => Ok(None),
        }
    }

    fn find_by_client_id(&self, client_id: &str) -> Result<Option<RegisteredClient>, OidcError> {
        if let Some(client) = self.find(|client| client.client_id == client_id) {
            return Ok(Some(client));
        }
        match &self.delegate {
            Some(delegate) => delegate.find_by_client_id(client_id),
            None => Ok(None),
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct InternalClientsConfig {
    pub uc_base_url: String,
    pub mgt_base_url: String,
    pub uc_secret: String,
    pub mgt_secret: String,
}

impl InternalClientsConfig {
    pub fn from_env() -> Self {
        let server = ServerProperties::from_env();
        Self {
            uc_base_url: server.uc_public_base_url,
            mgt_base_url: server.mgt_public_base_url,
            uc_secret: env_secret(
                "BRAINID_AUTH_CLIENTS_UC_SECRET",
                "brainid.auth.clients.uc-secret",
            ),
            mgt_secret: env_secret(
                "BRAINID_AUTH_CLIENTS_MGT_SECRET",
                "brainid.auth.clients.mgt-secret",
            ),
        }
    }
}

fn env_secret(env_name: &str, property_name: &str) -> String {
    brainid_support::config::var(env_name)
        .or_else(|_| brainid_support::config::var(property_name))
        .unwrap_or_default()
}

#[derive(Debug)]
pub struct InternalClientRegistrations {
    clients: Vec<RegisteredClient>,
}

impl InternalClientRegistrations {
    pub fn new(
        config: &InternalClientsConfig,
        encoder: &dyn PasswordEncoder,
    ) -> Result<Self, BrainIdException> {
        let uc = internal_client("uc", &config.uc_base_url, &config.uc_secret, encoder)?;
        let mgt = internal_client("mgt", &config.mgt_base_url, &config.mgt_secret, encoder)?;
        Ok(Self {
            clients: vec![uc, mgt],
        })
    }

    pub fn clients(&self) -> &[RegisteredClient] {
        &self.clients
    }

    pub fn into_clients(self) -> Vec<RegisteredClient> {
        self.clients
    }
}

fn internal_client(
    client_id: &str,
    base_url: &str,
    client_secret: &str,
    encoder: &dyn PasswordEncoder,
) -> Result<RegisteredClient, BrainIdException> {
    if !has_text(client_secret) {
        return Err(BrainIdException::new(Messages::get(
            "error.auth.client.secret_missing",
            &[client_id.to_string()],
        )));
    }
    if !has_text(base_url) {
        return Err(BrainIdException::new(Messages::get(
            "error.auth.client.base_url_missing",
            &[client_id.to_string()],
        )));
    }
    let normalized = base_url.trim_end_matches('/');
    let client_settings = ClientSettings {
        require_authorization_consent: false,
        require_proof_key: true,
        token_endpoint_authentication_signing_algorithm: None,
        back_channel_logout_uri: Some(format!(
            "{normalized}/logout/connect/back-channel/{client_id}"
        )),
    };
    let token_settings = TokenSettings {
        access_token_time_to_live: Duration::minutes(10),
        refresh_token_time_to_live: Duration::hours(8),
        reuse_refresh_tokens: false,
        ..TokenSettings::default()
    };
    Ok(RegisteredClient::builder()
        .id(format!("internal-{client_id}"))
        .client_id(client_id)
        .client_name(format!("BrainID {client_id}"))
        .client_secret(encoder.encode(client_secret)?)
        .client_authentication_method(client_authentication_methods::CLIENT_SECRET_BASIC)
        .authorization_grant_type(grant_types::AUTHORIZATION_CODE)
        .authorization_grant_type(grant_types::REFRESH_TOKEN)
        .redirect_uri(format!("{normalized}/login/oauth2/code/{client_id}"))
        .post_logout_redirect_uri(format!("{normalized}/"))
        .post_logout_redirect_uri(format!("{normalized}/403"))
        .scope(scopes::OPENID)
        .scope(scopes::PROFILE)
        .scope(scopes::EMAIL)
        .scope(scopes::PHONE)
        .client_settings(client_settings)
        .token_settings(token_settings)
        .build())
}

#[async_trait]
pub trait LogoutAuthorizationStore: Send + Sync {
    async fn find_authorization(
        &self,
        authorization_id: &str,
    ) -> Result<Option<OAuth2Authorization>, BrainIdException>;
    async fn remove_authorization(
        &self,
        authorization: &OAuth2Authorization,
    ) -> Result<(), BrainIdException>;
    async fn find_client(
        &self,
        registered_client_id: &str,
    ) -> Result<Option<RegisteredClient>, BrainIdException>;
}

#[async_trait]
pub trait LogoutHttpClient: Send + Sync {
    async fn post_logout_token(
        &self,
        logout_uri: &str,
        logout_token: &str,
    ) -> Result<bool, BrainIdException>;
}

pub struct BackChannelLogoutSender {
    issuer: String,
    store: Arc<dyn LogoutAuthorizationStore>,
    session_index: Arc<SessionAuthorizationIndex>,
    jwk_source: Arc<InternalJwkSource>,
    http: Arc<dyn LogoutHttpClient>,
}

impl BackChannelLogoutSender {
    pub fn new(
        issuer: impl Into<String>,
        store: Arc<dyn LogoutAuthorizationStore>,
        session_index: Arc<SessionAuthorizationIndex>,
        jwk_source: Arc<InternalJwkSource>,
        http: Arc<dyn LogoutHttpClient>,
    ) -> Self {
        Self {
            issuer: issuer.into(),
            store,
            session_index,
            jwk_source,
            http,
        }
    }

    pub async fn create_logout_token(
        &self,
        authorization: &OAuth2Authorization,
        client: &RegisteredClient,
        session_hash: &str,
        now: DateTime<Utc>,
    ) -> Result<String, BrainIdException> {
        let material = self.jwk_source.signing_material().await?;
        create_logout_token_with_material(
            &self.issuer,
            client,
            authorization,
            session_hash,
            now,
            &material,
        )
    }

    pub async fn dispatch(
        &self,
        session_id: &str,
        now: DateTime<Utc>,
    ) -> Result<(), BrainIdException> {
        let sid = hash_session_id(session_id);
        let authorization_ids = self.session_index.authorization_ids(&sid).await?;
        let mut delivered_to_all = true;
        for authorization_id in authorization_ids {
            if self.send_to_client(&sid, &authorization_id, now).await? {
                self.session_index.remove(&sid, &authorization_id).await?;
            } else {
                delivered_to_all = false;
            }
        }
        if delivered_to_all {
            self.session_index.clear(&sid).await?;
        }
        Ok(())
    }

    async fn send_to_client(
        &self,
        sid: &str,
        authorization_id: &str,
        now: DateTime<Utc>,
    ) -> Result<bool, BrainIdException> {
        let Some(authorization) = self.store.find_authorization(authorization_id).await? else {
            return Ok(true);
        };
        let Some(client) = self
            .store
            .find_client(&authorization.registered_client_id)
            .await?
        else {
            self.store.remove_authorization(&authorization).await?;
            return Ok(true);
        };
        let Some(logout_uri) = client
            .client_settings
            .back_channel_logout_uri
            .as_deref()
            .filter(|uri| has_text(uri))
            .map(str::to_string)
        else {
            self.store.remove_authorization(&authorization).await?;
            return Ok(true);
        };
        let logout_token = self
            .create_logout_token(&authorization, &client, sid, now)
            .await?;
        if !self
            .http
            .post_logout_token(&logout_uri, &logout_token)
            .await?
        {
            tracing::warn!(
                "{}",
                Messages::get(
                    "log.auth.oidc.back_channel_failed",
                    std::slice::from_ref(&client.client_id)
                )
            );
            return Ok(false);
        }
        tracing::info!(
            "{}",
            Messages::get(
                "log.auth.oidc.back_channel_sent",
                std::slice::from_ref(&client.client_id)
            )
        );
        self.store.remove_authorization(&authorization).await?;
        Ok(true)
    }
}

#[async_trait]
pub trait LogoutTokenDispatch: Send + Sync {
    async fn dispatch(&self, session_id: &str, now: DateTime<Utc>) -> Result<(), BrainIdException>;
}

#[async_trait]
impl LogoutTokenDispatch for BackChannelLogoutSender {
    async fn dispatch(&self, session_id: &str, now: DateTime<Utc>) -> Result<(), BrainIdException> {
        BackChannelLogoutSender::dispatch(self, session_id, now).await
    }
}

pub struct SessionLogoutListener {
    sender: Arc<dyn LogoutTokenDispatch>,
    publisher: Arc<dyn brainid_rabbitmq::publisher::MessagePublisher + Send + Sync>,
}

impl SessionLogoutListener {
    pub fn new(
        sender: Arc<dyn LogoutTokenDispatch>,
        publisher: Arc<dyn brainid_rabbitmq::publisher::MessagePublisher + Send + Sync>,
    ) -> Self {
        Self { sender, publisher }
    }

    pub async fn on_session_destroyed(&self, session_id: &str, now: DateTime<Utc>) {
        if let Err(error) = self.sender.dispatch(session_id, now).await {
            tracing::error!(
                "{}",
                Messages::get0("log.auth.oidc.back_channel_dispatch_failed")
            );
            let _ = error;
        }
        let payload = match serde_json::to_string(
            &brainid_rabbitmq::message::SessionRevokedMessage::new(hash_session_id(session_id)),
        ) {
            Ok(payload) => payload,
            Err(_) => return,
        };
        if self
            .publisher
            .publish_json(
                brainid_rabbitmq::constant::SESSION_REVOKED_ROUTING_KEY,
                &payload,
            )
            .is_err()
        {
            tracing::error!(
                "{}",
                Messages::get0("log.auth.oidc.session_revoked_publish_failed")
            );
        }
    }
}

fn has_text(value: &str) -> bool {
    !value.trim().is_empty()
}

#[cfg(test)]
mod tests {
    use std::collections::{BTreeMap, BTreeSet, HashMap};
    use std::sync::Mutex;

    use base64::engine::general_purpose::URL_SAFE_NO_PAD;
    use brainid_protocol_oidc::client::InMemoryRegisteredClientRepository;
    use brainid_protocol_oidc::principal::{PrincipalAuthentication, UserPrincipal};
    use brainid_protocol_oidc::services::InMemoryAuthorizationService;
    use brainid_protocol_oidc::token::OidcIdToken;
    use brainid_support::exception::BrainIdException;
    use serde_json::Value;

    use super::*;

    #[derive(Default)]
    struct FakeStringStore {
        values: Mutex<HashMap<String, String>>,
        gets: Mutex<u32>,
        sets: Mutex<u32>,
    }

    #[async_trait::async_trait]
    impl RedisStringStore for FakeStringStore {
        async fn get(&self, key: &str) -> Result<Option<String>, BrainIdException> {
            *self.gets.lock().unwrap() += 1;
            Ok(self.values.lock().unwrap().get(key).cloned())
        }
        async fn set(&self, key: &str, value: &str) -> Result<(), BrainIdException> {
            *self.sets.lock().unwrap() += 1;
            self.values
                .lock()
                .unwrap()
                .insert(key.to_string(), value.to_string());
            Ok(())
        }
        async fn set_if_absent(&self, key: &str, value: &str) -> Result<bool, BrainIdException> {
            let mut values = self.values.lock().unwrap();
            if values.contains_key(key) {
                return Ok(false);
            }
            *self.sets.lock().unwrap() += 1;
            values.insert(key.to_string(), value.to_string());
            Ok(true)
        }
    }

    #[derive(Default)]
    struct FakeIndexStore {
        sets: Mutex<HashMap<String, BTreeSet<String>>>,
        expiries: Mutex<Vec<(String, u64)>>,
    }

    #[async_trait::async_trait]
    impl SessionIndexRedis for FakeIndexStore {
        async fn set_add(&self, key: &str, member: &str) -> Result<(), BrainIdException> {
            self.sets
                .lock()
                .unwrap()
                .entry(key.to_string())
                .or_default()
                .insert(member.to_string());
            Ok(())
        }
        async fn expire(&self, key: &str, ttl_seconds: u64) -> Result<(), BrainIdException> {
            self.expiries
                .lock()
                .unwrap()
                .push((key.to_string(), ttl_seconds));
            Ok(())
        }
        async fn set_remove(&self, key: &str, member: &str) -> Result<(), BrainIdException> {
            if let Some(set) = self.sets.lock().unwrap().get_mut(key) {
                set.remove(member);
            }
            Ok(())
        }
        async fn set_members(&self, key: &str) -> Result<Vec<String>, BrainIdException> {
            Ok(self
                .sets
                .lock()
                .unwrap()
                .get(key)
                .map(|set| set.iter().cloned().collect())
                .unwrap_or_default())
        }
        async fn delete(&self, key: &str) -> Result<(), BrainIdException> {
            self.sets.lock().unwrap().remove(key);
            Ok(())
        }
    }

    struct PlainEncoder;
    impl PasswordEncoder for PlainEncoder {
        fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
            raw_password == encoded_password
        }
        fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
            Ok(format!("enc:{raw_password}"))
        }
    }

    fn client() -> RegisteredClient {
        RegisteredClient::builder()
            .id("internal-uc")
            .client_id("uc")
            .client_secret("{noop}secret")
            .client_authentication_method(client_authentication_methods::CLIENT_SECRET_BASIC)
            .authorization_grant_type(grant_types::AUTHORIZATION_CODE)
            .redirect_uri("https://id.example.com/login/oauth2/code/uc")
            .build()
    }

    fn authorization(client: &RegisteredClient) -> OAuth2Authorization {
        OAuth2Authorization::new(
            client.id.clone(),
            "alice",
            grant_types::AUTHORIZATION_CODE,
            BTreeSet::new(),
        )
        .with_id("authorization-1")
    }

    fn authorization_with_principal(client: &RegisteredClient) -> OAuth2Authorization {
        let principal =
            PrincipalAuthentication::authenticated(UserPrincipal::new("account-1", "alice"));
        authorization(client)
            .with_principal_authentication(&principal)
            .unwrap()
    }

    #[tokio::test]
    async fn generates_and_caches_an_encrypted_internal_rsa_jwk_on_first_use() {
        let master_key = crypto::generate_aes_key();
        let store = Arc::new(FakeStringStore::default());
        let source =
            InternalJwkSource::new(store.clone(), "brainid").with_master_key(master_key.clone());
        let key = source.signing_key().await.unwrap();
        assert!(!key.kid.is_empty());
        let stored = store
            .values
            .lock()
            .unwrap()
            .get("brainid:brainid:oidc:internal:jwk")
            .cloned()
            .unwrap();
        let document: Value = serde_json::from_str(&stored).unwrap();
        assert_eq!(document["v"], 2);
        assert_eq!(document["keys"][0]["public"]["kid"], key.kid);
        assert!(!stored.contains("\"d\":"));
        let encrypted_private = document["keys"][0]["private"].as_str().unwrap();
        assert!(encrypted_private.starts_with("v1:"));
        let plaintext = crypto::aes_gcm_decrypt(encrypted_private, &master_key).unwrap();
        let decrypted: RsaJwk = serde_json::from_str(&plaintext).unwrap();
        assert_eq!(decrypted.kid, key.kid);
        let again = source.signing_key().await.unwrap();
        assert_eq!(again.kid, key.kid);
        assert_eq!(*store.gets.lock().unwrap(), 1);
        assert_eq!(*store.sets.lock().unwrap(), 1);
    }

    #[tokio::test]
    async fn migrates_a_legacy_plaintext_internal_jwk_on_read() {
        let master_key = crypto::generate_aes_key();
        let store = Arc::new(FakeStringStore::default());
        let persisted = jwk_with_kid("persisted-key");
        store.values.lock().unwrap().insert(
            JWK_KEY.to_string(),
            serde_json::to_string(&persisted).unwrap(),
        );
        let source = InternalJwkSource::new(store.clone(), "").with_master_key(master_key.clone());
        assert_eq!(source.signing_key().await.unwrap().kid, "persisted-key");
        assert_eq!(*store.sets.lock().unwrap(), 1);
        let stored = store.values.lock().unwrap().get(JWK_KEY).cloned().unwrap();
        assert!(!stored.contains("\"d\":"));
        let document: Value = serde_json::from_str(&stored).unwrap();
        assert_eq!(document["v"], 2);
        let plaintext = crypto::aes_gcm_decrypt(
            document["keys"][0]["private"].as_str().unwrap(),
            &master_key,
        )
        .unwrap();
        assert!(plaintext.contains("\"d\":"));
        assert!(public_jwks_from_stored(&stored).unwrap()[0].kid == "persisted-key");
    }

    #[tokio::test]
    async fn loads_a_legacy_internal_jwk_without_a_key_source_without_rewriting() {
        let store = Arc::new(FakeStringStore::default());
        let persisted = jwk_with_kid("persisted-key");
        store.values.lock().unwrap().insert(
            JWK_KEY.to_string(),
            serde_json::to_string(&persisted).unwrap(),
        );
        let source = InternalJwkSource::new(store.clone(), "");
        assert_eq!(source.signing_key().await.unwrap().kid, "persisted-key");
        assert_eq!(*store.sets.lock().unwrap(), 0);
        assert_eq!(source.public_jwks().await.unwrap()[0].kid, "persisted-key");
    }

    #[tokio::test]
    async fn rotates_internal_keys_and_publishes_all_active_public_keys() {
        let master_key = crypto::generate_aes_key();
        let store = Arc::new(FakeStringStore::default());
        let source = InternalJwkSource::new(store.clone(), "").with_master_key(master_key.clone());
        let first = source.signing_key().await.unwrap();
        let second = source.rotate_key().await.unwrap();
        assert_ne!(first.kid, second.kid);
        let keys = source.public_jwks().await.unwrap();
        assert_eq!(keys.len(), 2);
        assert_eq!(keys[0].kid, second.kid);
        assert_eq!(keys[1].kid, first.kid);
        assert_eq!(source.signing_key().await.unwrap().kid, second.kid);
        // A fresh instance reads both active keys from the encrypted document.
        let reloaded = InternalJwkSource::new(store, "").with_master_key(master_key);
        let keys = reloaded.public_jwks().await.unwrap();
        assert_eq!(keys.len(), 2);
        assert_eq!(reloaded.signing_key().await.unwrap().kid, second.kid);
        let stored = serde_json::to_string(&keys).unwrap();
        assert!(!stored.contains("\"d\":"));
    }

    #[tokio::test]
    async fn internal_key_parsing_fails_closed_when_the_master_key_is_wrong() {
        let master_key = crypto::generate_aes_key();
        let store = Arc::new(FakeStringStore::default());
        let source = InternalJwkSource::new(store.clone(), "").with_master_key(master_key.clone());
        source.signing_key().await.unwrap();
        let stored = store.values.lock().unwrap().get(JWK_KEY).cloned().unwrap();
        // Public JWKS parsing never needs the master key or private key.
        assert_eq!(public_jwks_from_stored(&stored).unwrap().len(), 1);
        let wrong = InternalJwkSource::new(store, "").with_master_key(crypto::generate_aes_key());
        assert!(wrong.signing_key().await.is_err());
    }

    fn jwk_with_kid(kid: &str) -> RsaJwk {
        let (private, public) = crypto::generate_rsa_key_pair(2048).unwrap();
        RsaJwk::from_rsa_keys(kid, &private, &public).unwrap()
    }

    #[tokio::test]
    async fn session_index_add_sets_expiry_and_clear_deletes() {
        let store = Arc::new(FakeIndexStore::default());
        let index = SessionAuthorizationIndex::new(store.clone(), "");
        index.add("sid-1", "authorization-1").await.unwrap();
        let key = "brainid:oidc:internal:sid:sid-1".to_string();
        assert_eq!(
            index.authorization_ids("sid-1").await.unwrap(),
            vec!["authorization-1".to_string()]
        );
        assert_eq!(
            store.expiries.lock().unwrap().as_slice(),
            &[(key.clone(), SESSION_INDEX_TTL_SECONDS)]
        );
        index.clear("sid-1").await.unwrap();
        assert!(index.authorization_ids("sid-1").await.unwrap().is_empty());
    }

    #[tokio::test]
    async fn session_index_returns_empty_for_missing_key() {
        let store = Arc::new(FakeIndexStore::default());
        let index = SessionAuthorizationIndex::new(store, "");
        assert!(index.authorization_ids("missing").await.unwrap().is_empty());
    }

    #[tokio::test]
    async fn session_indexed_service_tracks_sid_claims_on_save_and_remove() {
        let store = Arc::new(FakeIndexStore::default());
        let index = Arc::new(SessionAuthorizationIndex::new(store, ""));
        let service = SessionIndexedAuthorizationService::new(
            Arc::new(InMemoryAuthorizationService::new()),
            index.clone(),
        );
        let client = client();
        let mut authorization = authorization(&client);
        let id_token = OidcIdToken::new(
            "id-token",
            None,
            None,
            BTreeMap::from([("sid".to_string(), Value::String("sid-hash".into()))]),
        );
        authorization = authorization.with_id_token(id_token);
        service.save(&authorization).await.unwrap();
        assert_eq!(
            index.authorization_ids("sid-hash").await.unwrap(),
            vec!["authorization-1".to_string()]
        );
        service.remove(&authorization).await.unwrap();
        assert!(
            index
                .authorization_ids("sid-hash")
                .await
                .unwrap()
                .is_empty()
        );
    }

    #[test]
    fn built_in_repository_prefers_built_in_clients_and_falls_back_to_delegate() {
        let uc = client();
        let app = RegisteredClient::builder()
            .id("app-registration")
            .client_id("app-client")
            .redirect_uri("https://id.example.com/callback")
            .build();
        let delegate = Arc::new(InMemoryRegisteredClientRepository::with_clients([
            app.clone()
        ]));
        let repository = BuiltInRegisteredClientRepository::new(vec![uc.clone()], Some(delegate));
        assert_eq!(
            repository.find_by_client_id("uc").unwrap().unwrap().id,
            "internal-uc"
        );
        assert_eq!(
            repository
                .find_by_client_id("app-client")
                .unwrap()
                .unwrap()
                .id,
            "app-registration"
        );
        assert_eq!(
            repository
                .find_by_id("internal-uc")
                .unwrap()
                .unwrap()
                .client_id,
            "uc"
        );
        assert_eq!(
            repository
                .find_by_id("app-registration")
                .unwrap()
                .unwrap()
                .client_id,
            "app-client"
        );
        let built_in_only = BuiltInRegisteredClientRepository::built_in_only(vec![uc]);
        assert!(
            built_in_only
                .find_by_client_id("app-client")
                .unwrap()
                .is_none()
        );
        assert!(built_in_only.save(&app).is_err());
    }

    #[test]
    fn internal_clients_match_the_legacy_registration_and_settings() {
        let registrations = InternalClientRegistrations::new(
            &InternalClientsConfig {
                uc_base_url: "https://id.example.com/".into(),
                mgt_base_url: "https://console.example.com".into(),
                uc_secret: "uc-secret".into(),
                mgt_secret: "mgt-secret".into(),
            },
            &PlainEncoder,
        )
        .unwrap();
        let clients = registrations.clients();
        assert_eq!(clients.len(), 2);
        let uc = &clients[0];
        assert_eq!(uc.id, "internal-uc");
        assert_eq!(uc.client_id, "uc");
        assert_eq!(uc.client_name, "BrainID uc");
        assert_eq!(uc.client_secret.as_deref(), Some("enc:uc-secret"));
        assert_eq!(
            uc.redirect_uris,
            BTreeSet::from(["https://id.example.com/login/oauth2/code/uc".to_string()])
        );
        assert_eq!(uc.post_logout_redirect_uris.len(), 2);
        assert!(uc.scopes.contains("openid"));
        assert!(uc.scopes.contains("phone"));
        assert!(uc.client_settings.require_proof_key);
        assert!(!uc.client_settings.require_authorization_consent);
        assert_eq!(
            uc.client_settings.back_channel_logout_uri.as_deref(),
            Some("https://id.example.com/logout/connect/back-channel/uc")
        );
        assert_eq!(
            uc.token_settings.access_token_time_to_live,
            Duration::minutes(10)
        );
        assert_eq!(
            uc.token_settings.refresh_token_time_to_live,
            Duration::hours(8)
        );
        assert!(!uc.token_settings.reuse_refresh_tokens);
        assert_eq!(clients[1].id, "internal-mgt");
    }

    #[test]
    fn internal_client_rejects_missing_secret_or_base_url() {
        let missing_secret = InternalClientRegistrations::new(
            &InternalClientsConfig {
                uc_base_url: "https://id.example.com".into(),
                mgt_base_url: "https://console.example.com".into(),
                uc_secret: "".into(),
                mgt_secret: "mgt-secret".into(),
            },
            &PlainEncoder,
        )
        .unwrap_err();
        assert_eq!(
            missing_secret.description(),
            Messages::get("error.auth.client.secret_missing", &["uc".to_string()])
        );
        let missing_url = InternalClientRegistrations::new(
            &InternalClientsConfig {
                uc_base_url: "https://id.example.com".into(),
                mgt_base_url: " ".into(),
                uc_secret: "uc-secret".into(),
                mgt_secret: "mgt-secret".into(),
            },
            &PlainEncoder,
        )
        .unwrap_err();
        assert!(missing_url.description().contains("mgt"));
    }

    struct LogoutFixture {
        jwk: RsaJwk,
        client: RegisteredClient,
        store: Arc<FakeLogoutStore>,
        index: Arc<SessionAuthorizationIndex>,
        http: Arc<FakeHttp>,
        sender: BackChannelLogoutSender,
    }

    #[derive(Default)]
    struct FakeLogoutStore {
        authorizations: Mutex<HashMap<String, OAuth2Authorization>>,
        clients: Mutex<HashMap<String, RegisteredClient>>,
        removed: Mutex<Vec<String>>,
    }

    #[async_trait::async_trait]
    impl LogoutAuthorizationStore for FakeLogoutStore {
        async fn find_authorization(
            &self,
            authorization_id: &str,
        ) -> Result<Option<OAuth2Authorization>, BrainIdException> {
            Ok(self
                .authorizations
                .lock()
                .unwrap()
                .get(authorization_id)
                .cloned())
        }
        async fn remove_authorization(
            &self,
            authorization: &OAuth2Authorization,
        ) -> Result<(), BrainIdException> {
            self.removed.lock().unwrap().push(authorization.id.clone());
            self.authorizations
                .lock()
                .unwrap()
                .remove(&authorization.id);
            Ok(())
        }
        async fn find_client(
            &self,
            registered_client_id: &str,
        ) -> Result<Option<RegisteredClient>, BrainIdException> {
            Ok(self
                .clients
                .lock()
                .unwrap()
                .get(registered_client_id)
                .cloned())
        }
    }

    #[derive(Default)]
    struct FakeHttp {
        success: Mutex<bool>,
        posts: Mutex<Vec<(String, String)>>,
    }

    #[async_trait::async_trait]
    impl LogoutHttpClient for FakeHttp {
        async fn post_logout_token(
            &self,
            logout_uri: &str,
            logout_token: &str,
        ) -> Result<bool, BrainIdException> {
            self.posts
                .lock()
                .unwrap()
                .push((logout_uri.to_string(), logout_token.to_string()));
            Ok(*self.success.lock().unwrap())
        }
    }

    async fn logout_fixture(with_uri: bool) -> LogoutFixture {
        let jwk = jwk_with_kid("test-key");
        let private_store = Arc::new(FakeStringStore::default());
        private_store
            .values
            .lock()
            .unwrap()
            .insert(JWK_KEY.to_string(), serde_json::to_string(&jwk).unwrap());
        let jwk_source = Arc::new(
            InternalJwkSource::new(private_store, "").with_master_key(crypto::generate_aes_key()),
        );
        let mut client = client();
        if with_uri {
            client.client_settings.back_channel_logout_uri =
                Some("https://id.example.com/logout/connect/back-channel/uc".into());
        }
        let authorization = authorization(&client);
        let store = Arc::new(FakeLogoutStore::default());
        store
            .clients
            .lock()
            .unwrap()
            .insert(client.id.clone(), client.clone());
        store
            .authorizations
            .lock()
            .unwrap()
            .insert(authorization.id.clone(), authorization);
        let index_store = Arc::new(FakeIndexStore::default());
        let index = Arc::new(SessionAuthorizationIndex::new(index_store, ""));
        let sid = hash_session_id("session-id");
        index.add(&sid, "authorization-1").await.unwrap();
        let http = Arc::new(FakeHttp::default());
        *http.success.lock().unwrap() = true;
        let sender = BackChannelLogoutSender::new(
            "https://sso.example.com",
            store.clone(),
            index.clone(),
            jwk_source,
            http.clone(),
        );
        LogoutFixture {
            jwk,
            client,
            store,
            index,
            http,
            sender,
        }
    }

    #[tokio::test]
    async fn creates_a_signed_logout_token_with_required_claims() {
        let fixture = logout_fixture(false).await;
        let authorization = authorization(&fixture.client);
        let now = DateTime::parse_from_rfc3339("2026-01-01T00:00:00Z")
            .unwrap()
            .with_timezone(&Utc);
        let token = fixture
            .sender
            .create_logout_token(&authorization, &fixture.client, "sid-hash", now)
            .await
            .unwrap();
        let parts: Vec<&str> = token.split('.').collect();
        assert_eq!(parts.len(), 3);
        let header: Value =
            serde_json::from_slice(&URL_SAFE_NO_PAD.decode(parts[0]).unwrap()).unwrap();
        assert_eq!(header["typ"], "logout+jwt");
        assert_eq!(header["kid"], "test-key");
        assert_eq!(header["alg"], "RS256");
        let claims: Value =
            serde_json::from_slice(&URL_SAFE_NO_PAD.decode(parts[1]).unwrap()).unwrap();
        assert_eq!(claims["iss"], "https://sso.example.com");
        assert_eq!(claims["aud"], "uc");
        assert_eq!(claims["sub"], "alice");
        assert_eq!(claims["sid"], "sid-hash");
        assert!(claims.get("nonce").is_none());
        assert!(claims["jti"].as_str().is_some_and(|jti| !jti.is_empty()));
        assert!(
            claims["events"]
                .as_object()
                .unwrap()
                .contains_key("http://schemas.openid.net/event/backchannel-logout")
        );
        let public = public_key_from_jwk(&fixture.jwk).unwrap();
        let signature = URL_SAFE_NO_PAD.decode(parts[2]).unwrap();
        assert!(brainid_support::security::jwt::verify_rs256_signature(
            &public,
            format!("{}.{}", parts[0], parts[1]).as_bytes(),
            &signature,
        ));
    }

    #[tokio::test]
    async fn logout_token_uses_the_user_identifier_as_subject_when_principal_is_stored() {
        let fixture = logout_fixture(false).await;
        let authorization = authorization_with_principal(&fixture.client);
        let now = DateTime::parse_from_rfc3339("2026-01-01T00:00:00Z")
            .unwrap()
            .with_timezone(&Utc);
        let token = fixture
            .sender
            .create_logout_token(&authorization, &fixture.client, "sid-hash", now)
            .await
            .unwrap();
        let parts: Vec<&str> = token.split('.').collect();
        let claims: Value =
            serde_json::from_slice(&URL_SAFE_NO_PAD.decode(parts[1]).unwrap()).unwrap();
        assert_eq!(claims["sub"], "account-1");
    }

    #[test]
    fn hashes_session_id_like_the_authorization_server() {
        assert_eq!(
            hash_session_id("abc"),
            "ungWv48Bz-pBQUDeXa4iI7ADYaOWF3qctBD_YfIAFa0"
        );
    }

    #[tokio::test]
    async fn revokes_authorization_when_the_client_has_no_back_channel_logout_uri() {
        let fixture = logout_fixture(false).await;
        let now = Utc::now();
        fixture.sender.dispatch("session-id", now).await.unwrap();
        assert_eq!(
            fixture.store.removed.lock().unwrap().as_slice(),
            &["authorization-1".to_string()]
        );
        assert!(
            fixture
                .index
                .authorization_ids(&hash_session_id("session-id"))
                .await
                .unwrap()
                .is_empty()
        );
    }

    #[tokio::test]
    async fn revokes_authorization_when_the_client_cannot_be_resolved() {
        let fixture = logout_fixture(true).await;
        fixture.store.clients.lock().unwrap().clear();
        fixture
            .sender
            .dispatch("session-id", Utc::now())
            .await
            .unwrap();
        assert_eq!(
            fixture.store.removed.lock().unwrap().as_slice(),
            &["authorization-1".to_string()]
        );
    }

    #[tokio::test]
    async fn keeps_authorization_and_index_when_back_channel_delivery_fails() {
        let fixture = logout_fixture(true).await;
        *fixture.http.success.lock().unwrap() = false;
        fixture
            .sender
            .dispatch("session-id", Utc::now())
            .await
            .unwrap();
        assert!(fixture.store.removed.lock().unwrap().is_empty());
        assert_eq!(
            fixture
                .index
                .authorization_ids(&hash_session_id("session-id"))
                .await
                .unwrap()
                .len(),
            1
        );
        assert_eq!(fixture.http.posts.lock().unwrap().len(), 1);
        assert_eq!(
            fixture.http.posts.lock().unwrap()[0].0,
            "https://id.example.com/logout/connect/back-channel/uc"
        );
    }

    #[tokio::test]
    async fn removes_authorization_after_successful_back_channel_delivery() {
        let fixture = logout_fixture(true).await;
        fixture
            .sender
            .dispatch("session-id", Utc::now())
            .await
            .unwrap();
        assert_eq!(
            fixture.store.removed.lock().unwrap().as_slice(),
            &["authorization-1".to_string()]
        );
        assert!(
            fixture
                .index
                .authorization_ids(&hash_session_id("session-id"))
                .await
                .unwrap()
                .is_empty()
        );
    }

    struct RecordingSender {
        dispatched: Mutex<Vec<String>>,
    }

    #[async_trait::async_trait]
    impl LogoutTokenDispatch for RecordingSender {
        async fn dispatch(
            &self,
            session_id: &str,
            _now: DateTime<Utc>,
        ) -> Result<(), BrainIdException> {
            self.dispatched.lock().unwrap().push(session_id.to_string());
            Ok(())
        }
    }

    struct RecordingPublisher {
        records: Mutex<Vec<(String, String)>>,
        fail: bool,
    }

    impl brainid_rabbitmq::publisher::MessagePublisher for RecordingPublisher {
        fn publish_json(
            &self,
            routing_key: &str,
            payload_json: &str,
        ) -> Result<(), brainid_rabbitmq::error::RabbitMqError> {
            self.records
                .lock()
                .unwrap()
                .push((routing_key.to_string(), payload_json.to_string()));
            if self.fail {
                Err(brainid_rabbitmq::error::RabbitMqError::Transport(
                    "broker unavailable".into(),
                ))
            } else {
                Ok(())
            }
        }
    }

    #[tokio::test]
    async fn publishes_session_revocation_when_the_auth_session_is_destroyed() {
        let sender = Arc::new(RecordingSender {
            dispatched: Mutex::new(Vec::new()),
        });
        let publisher = Arc::new(RecordingPublisher {
            records: Mutex::new(Vec::new()),
            fail: false,
        });
        let listener = SessionLogoutListener::new(sender.clone(), publisher.clone());
        listener.on_session_destroyed("session-1", Utc::now()).await;
        assert_eq!(
            sender.dispatched.lock().unwrap().as_slice(),
            &["session-1".to_string()]
        );
        let records = publisher.records.lock().unwrap();
        assert_eq!(records.len(), 1);
        assert_eq!(
            records[0].0,
            brainid_rabbitmq::constant::SESSION_REVOKED_ROUTING_KEY
        );
        let payload: Value = serde_json::from_str(&records[0].1).unwrap();
        assert_eq!(payload["sid"], hash_session_id("session-1"));
    }

    #[tokio::test]
    async fn still_sends_back_channel_logout_when_rabbitmq_publish_fails() {
        let sender = Arc::new(RecordingSender {
            dispatched: Mutex::new(Vec::new()),
        });
        let publisher = Arc::new(RecordingPublisher {
            records: Mutex::new(Vec::new()),
            fail: true,
        });
        let listener = SessionLogoutListener::new(sender.clone(), publisher);
        listener.on_session_destroyed("session-1", Utc::now()).await;
        assert_eq!(sender.dispatched.lock().unwrap().len(), 1);
    }

    #[test]
    fn login_config_uses_the_identity_provider_authorization_path_prefix() {
        let entity = brainid_communal::entity::authn::IdentityProviderEntity {
            code: Some("corp".into()),
            name: Some("Corp".into()),
            r#type: Some("feishu_oauth".into()),
            category: Some("enterprise".into()),
            ..Default::default()
        };
        let config = to_login_config(&[entity]);
        assert_eq!(config.idps.len(), 1);
        assert_eq!(
            config.idps[0].authorization_uri,
            "/apis/brainid.tolim.cn/v1/authn/feishu_oauth/corp"
        );
    }
}
