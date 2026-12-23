use std::sync::Arc;

use async_trait::async_trait;
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_application_oidc::RsaJwk;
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
use chrono::{DateTime, Duration, Utc};
use rsa::pkcs1v15::SigningKey;
use rsa::signature::{SignatureEncoding, Signer};
use rsa::{BigUint, RsaPrivateKey, RsaPublicKey};
use serde_json::{Value, json};
use sha2::Sha256;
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

/// Port of `LoginConfigConverter.toLoginConfigList`.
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
}

pub struct InternalJwkSource {
    store: Arc<dyn RedisStringStore>,
    cache_prefix: String,
    signing_key: RwLock<Option<RsaJwk>>,
}

impl InternalJwkSource {
    pub fn new(store: Arc<dyn RedisStringStore>, cache_prefix: impl Into<String>) -> Self {
        Self {
            store,
            cache_prefix: cache_prefix.into(),
            signing_key: RwLock::new(None),
        }
    }

    pub fn key_name(&self) -> String {
        prefixed_key(&self.cache_prefix, JWK_KEY)
    }

    pub async fn signing_key(&self) -> Result<RsaJwk, BrainIdException> {
        if let Some(key) = self.signing_key.read().await.clone() {
            return Ok(key);
        }
        let mut guard = self.signing_key.write().await;
        if let Some(key) = guard.clone() {
            return Ok(key);
        }
        let key = self.load_or_create().await?;
        *guard = Some(key.clone());
        Ok(key)
    }

    async fn load_or_create(&self) -> Result<RsaJwk, BrainIdException> {
        let stored = self.store.get(&self.key_name()).await?;
        if let Some(stored) = stored.filter(|value| has_text(value)) {
            let parsed = serde_json::from_str::<RsaJwk>(&stored).map_err(|_| {
                BrainIdException::new(Messages::get0("error.auth.oidc.jwk_parse_failed"))
            })?;
            if parsed.kty != "RSA" {
                return Err(BrainIdException::new(Messages::get0(
                    "error.auth.oidc.jwk_parse_failed",
                )));
            }
            return Ok(parsed);
        }
        let (private_key, public_key) = crypto::generate_rsa_key_pair(2048).map_err(|_| {
            BrainIdException::new(Messages::get0("error.auth.oidc.jwk_generate_failed"))
        })?;
        let kid = uuid::Uuid::new_v4().to_string();
        let jwk = RsaJwk::from_rsa_keys(&kid, &private_key, &public_key).ok_or_else(|| {
            BrainIdException::new(Messages::get0("error.auth.oidc.jwk_generate_failed"))
        })?;
        let serialized = serde_json::to_string(&jwk).map_err(|_| {
            BrainIdException::new(Messages::get0("error.auth.oidc.jwk_generate_failed"))
        })?;
        self.store.set(&self.key_name(), &serialized).await?;
        Ok(jwk)
    }
}

pub fn public_jwk_json(jwk: &RsaJwk) -> Value {
    json!({
        "keys": [{
            "kty": jwk.kty,
            "e": jwk.e,
            "kid": jwk.kid,
            "n": jwk.n,
        }]
    })
}

pub fn private_key_from_jwk(jwk: &RsaJwk) -> Result<RsaPrivateKey, BrainIdException> {
    if jwk.kty != "RSA" {
        return Err(BrainIdException::new(Messages::get0(
            "error.auth.oidc.jwk_parse_failed",
        )));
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
    let error = || BrainIdException::new(Messages::get0("error.auth.oidc.jwk_parse_failed"));
    let n = decode_biguint(&jwk.n).ok_or_else(error)?;
    let e = decode_biguint(&jwk.e).ok_or_else(error)?;
    RsaPublicKey::new(n, e).map_err(|_| error())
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
    let error =
        || BrainIdException::new(Messages::get0("error.auth.oidc.logout_token_sign_failed"));
    let header = URL_SAFE_NO_PAD.encode(serde_json::to_vec(header).map_err(|_| error())?);
    let claims = URL_SAFE_NO_PAD.encode(serde_json::to_vec(claims).map_err(|_| error())?);
    let signing_input = format!("{header}.{claims}");
    let key = private_key_from_jwk(jwk).map_err(|_| error())?;
    let signing_key = SigningKey::<Sha256>::new(key);
    let signature = signing_key.sign(signing_input.as_bytes()).to_bytes();
    Ok(format!(
        "{signing_input}.{}",
        URL_SAFE_NO_PAD.encode(signature)
    ))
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
    let token = BackChannelLogoutToken::from_authorization(
        issuer,
        client,
        authorization,
        session_hash,
        now,
        Some(jwk.kid.clone()),
    )
    .map_err(|_| {
        BrainIdException::new(Messages::get0("error.auth.oidc.logout_token_sign_failed"))
    })?;
    let header = json!({
        "alg": "RS256",
        "typ": "logout+jwt",
        "kid": jwk.kid,
    });
    let claims = serde_json::to_value(&token.claims).map_err(|_| {
        BrainIdException::new(Messages::get0("error.auth.oidc.logout_token_sign_failed"))
    })?;
    sign_rs256_jwt(jwk, &header, &claims)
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
        let jwk = self.jwk_source.signing_key().await?;
        create_logout_token(&self.issuer, client, authorization, session_hash, now, &jwk)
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
    use rsa::pkcs1v15::{Signature as RsaSignature, VerifyingKey};
    use rsa::signature::Verifier;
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
    async fn generates_and_caches_an_internal_rsa_jwk_on_first_use() {
        let store = Arc::new(FakeStringStore::default());
        let source = InternalJwkSource::new(store.clone(), "brainid");
        let key = source.signing_key().await.unwrap();
        assert!(!key.kid.is_empty());
        let stored = store
            .values
            .lock()
            .unwrap()
            .get("brainid:brainid:oidc:internal:jwk")
            .cloned()
            .unwrap();
        assert!(stored.contains("\"kty\":\"RSA\""));
        assert!(stored.contains("\"d\""));
        let again = source.signing_key().await.unwrap();
        assert_eq!(again.kid, key.kid);
        assert_eq!(*store.gets.lock().unwrap(), 1);
        assert_eq!(*store.sets.lock().unwrap(), 1);
    }

    #[tokio::test]
    async fn loads_a_persisted_internal_jwk_without_writing() {
        let store = Arc::new(FakeStringStore::default());
        let persisted = jwk_with_kid("persisted-key");
        store.values.lock().unwrap().insert(
            JWK_KEY.to_string(),
            serde_json::to_string(&persisted).unwrap(),
        );
        let source = InternalJwkSource::new(store.clone(), "");
        assert_eq!(source.signing_key().await.unwrap().kid, "persisted-key");
        assert_eq!(*store.sets.lock().unwrap(), 0);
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
        let jwk_source = Arc::new(InternalJwkSource::new(private_store, ""));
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
        let signature =
            RsaSignature::try_from(URL_SAFE_NO_PAD.decode(parts[2]).unwrap().as_slice()).unwrap();
        VerifyingKey::<Sha256>::new(public)
            .verify(format!("{}.{}", parts[0], parts[1]).as_bytes(), &signature)
            .unwrap();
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
