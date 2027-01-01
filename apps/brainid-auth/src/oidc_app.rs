use std::collections::HashMap;
use std::sync::{Arc, RwLock};

use async_trait::async_trait;
use axum::Router;
use axum::body::Bytes;
use axum::extract::{Path, State};
use axum::http::{HeaderMap, Method, Uri};
use axum::response::Response;
use axum::routing::{get, post};
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_application_core::exception::{
    app_cert_not_exist_exception, app_not_config_exception, app_not_enable_exception,
    app_not_exist_exception,
};
use brainid_application_oidc::RsaPublicJwk;
use brainid_communal::constant::protocol_constants::oidc_endpoint_constants;
use brainid_protocol_hosting::consent::ConsentService;
use brainid_protocol_oidc::authorization::OAuth2Authorization;
use brainid_protocol_oidc::client::{
    ApplicationScope, ConfiguredClientRepository, OidcClientConfig, RegisteredClient,
    RegisteredClientRepository, registered_client_from_config,
};
use brainid_protocol_oidc::discovery::{AuthorizationServerSettings, ProviderConfiguration};
use brainid_protocol_oidc::error::OidcError;
use brainid_protocol_oidc::principal::SessionRegistry;
use brainid_protocol_oidc::services::{
    AuthorizationConsentService, AuthorizationService, KeyValueStore, RedisAuthorizationService,
};
use brainid_protocol_oidc::token::TokenType;
use brainid_protocol_oidc::token_generation::ExchangeLock;
use brainid_support::exception::BrainIdException;
use chrono::Duration;
use rsa::RsaPublicKey;
use rsa::traits::PublicKeyParts;
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Row};

use crate::infra::effective_aes_key;
use crate::oidc::{InternalJwkSource, SigningMaterial, public_jwk_set_json};
use crate::oidc_http::{self, OidcPasswordAuthenticator, OidcSessions, OidcState, OidcUserLookup};

pub type AppOidcState = Arc<AppOidcShared>;

#[derive(Clone)]
pub struct AppOidcShared {
    pub public_base_url: String,
    pub auth_login_url: String,
    pub configs: Arc<dyn AppOidcConfigStore>,
    pub app_access: Arc<dyn AppAccessChecker>,
    pub clients: Arc<dyn RegisteredClientRepository>,
    pub value_store: Arc<dyn KeyValueStore>,
    pub consents: Arc<dyn AuthorizationConsentService>,
    pub consent: Arc<dyn ConsentService>,
    pub sessions: Arc<dyn OidcSessions>,
    pub users: Arc<dyn OidcUserLookup>,
    pub session_registry: Arc<dyn SessionRegistry>,
    pub exchange_lock: Arc<dyn ExchangeLock>,
    pub password_authenticator: Option<Arc<dyn OidcPasswordAuthenticator>>,
    pub device_authorizations: Option<Arc<dyn crate::oidc_device::DeviceAuthorizationStore>>,
    pub back_channel_logout: Option<Arc<dyn crate::oidc::LogoutTokenDispatch>>,
    pub session_revoked:
        Option<Arc<dyn brainid_core::security::session_termination::SessionRevokedNotifier>>,
    pub redis: Option<redis::aio::ConnectionManager>,
    pub pool: Option<PgPool>,
    pub audit: Option<brainid_audit::runtime::AuditRuntime>,
}

#[async_trait]
pub trait AppOidcConfigStore: Send + Sync {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<OidcClientConfig>, BrainIdException>;

    /// Returns the cached private signing material for the application's active OIDC certificate.
    /// Implementations backed by `brainid_app_cert` decrypt and parse the certificate once per
    /// certificate version.
    async fn signing_material(
        &self,
        _app_code: &str,
    ) -> Result<Option<Arc<SigningMaterial>>, BrainIdException> {
        Ok(None)
    }

    /// Returns the public-only JWKS view for the application's certificate without touching the
    /// private key material.
    async fn public_jwks(
        &self,
        _app_code: &str,
    ) -> Result<Option<Vec<RsaPublicJwk>>, BrainIdException> {
        Ok(None)
    }

    async fn is_enabled(&self, app_code: &str) -> Result<bool, BrainIdException>;
}

#[async_trait]
pub trait AppAccessChecker: Send + Sync {
    async fn can_access(&self, app_code: &str, user_id: &str) -> Result<bool, BrainIdException>;
}

pub struct PgAppAccessChecker {
    pool: PgPool,
    redis: redis::aio::ConnectionManager,
}

impl PgAppAccessChecker {
    pub fn new(pool: PgPool, redis: redis::aio::ConnectionManager) -> Self {
        Self { pool, redis }
    }
}

#[async_trait]
impl AppAccessChecker for PgAppAccessChecker {
    async fn can_access(&self, app_code: &str, user_id: &str) -> Result<bool, BrainIdException> {
        brainid_core::security::authorization::has_app_access(
            &self.pool,
            &self.redis,
            brainid_bd_token::session::AUTH_LOGIN_TYPE,
            user_id,
            app_code,
        )
        .await
        .map_err(|error| BrainIdException::new(error.to_string()))
    }
}

struct CachedAppSigning {
    fingerprint: String,
    material: Arc<SigningMaterial>,
}

struct CachedAppPublicJwks {
    fingerprint: String,
    keys: Vec<RsaPublicJwk>,
}

pub struct PgAppOidcConfigStore {
    pool: PgPool,
    signing_cache: Arc<RwLock<HashMap<String, CachedAppSigning>>>,
    public_jwks_cache: Arc<RwLock<HashMap<String, CachedAppPublicJwks>>>,
}

pub struct PgRegisteredClientRepository {
    pool: PgPool,
}

impl PgRegisteredClientRepository {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    fn load(&self, column: &str, value: &str) -> Result<Option<RegisteredClient>, OidcError> {
        let sql = format!(
            "SELECT oc.*, oc.client_auth_methods::text AS client_auth_methods, oc.auth_grant_types::text AS auth_grant_types, oc.response_types::text AS response_types, oc.redirect_uris::text AS redirect_uris, oc.post_logout_redirect_uris::text AS post_logout_redirect_uris, oc.grant_scopes::text AS grant_scopes, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.is_configured AS configured FROM brainid_app_oidc_config oc INNER JOIN brainid_app a ON a.id_ = oc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE {column} = $1 AND (oc.is_deleted IS NULL OR oc.is_deleted = FALSE) LIMIT 1"
        );
        let row = tokio::runtime::Handle::current()
            .block_on(sqlx::query(&sql).bind(value).fetch_optional(&self.pool))
            .map_err(|error| OidcError::internal(error.to_string()))?;
        let Some(row) = row else {
            return Ok(None);
        };
        let config =
            oidc_config_from_row(&row).map_err(|error| OidcError::internal(error.to_string()))?;
        Ok(Some(registered_client_from_config(&config)))
    }
}

impl RegisteredClientRepository for PgRegisteredClientRepository {
    fn find_by_id(&self, id: &str) -> Result<Option<RegisteredClient>, OidcError> {
        self.load("oc.app_id", id)
    }

    fn find_by_client_id(&self, client_id: &str) -> Result<Option<RegisteredClient>, OidcError> {
        self.load("a.client_id", client_id)
    }
}

impl PgAppOidcConfigStore {
    pub fn new(pool: PgPool) -> Self {
        Self {
            pool,
            signing_cache: Arc::new(RwLock::new(HashMap::new())),
            public_jwks_cache: Arc::new(RwLock::new(HashMap::new())),
        }
    }
}

fn db_error(error: sqlx::Error) -> BrainIdException {
    BrainIdException::new(error.to_string())
}

fn parse_vec(raw: Option<String>) -> Vec<String> {
    raw.filter(|text| !text.trim().is_empty() && text.trim() != "null")
        .and_then(|text| serde_json::from_str(&text).ok())
        .unwrap_or_default()
}

fn hibernate_duration(value: Option<i64>) -> Option<Duration> {
    value.map(Duration::nanoseconds)
}

fn oidc_config_from_row(row: &PgRow) -> Result<OidcClientConfig, sqlx::Error> {
    let seconds = |column: &str| -> Result<Option<Duration>, sqlx::Error> {
        Ok(hibernate_duration(row.try_get::<Option<i64>, _>(column)?))
    };
    Ok(OidcClientConfig {
        app_id: row.try_get("app_id")?,
        app_name: row.try_get("app_name")?,
        client_id: row.try_get("client_id")?,
        client_secret: row.try_get("client_secret")?,
        app_code: row.try_get("app_code")?,
        app_template: row.try_get("app_template")?,
        client_auth_methods: parse_vec(row.try_get("client_auth_methods")?),
        auth_grant_types: parse_vec(row.try_get("auth_grant_types")?),
        response_types: parse_vec(row.try_get("response_types")?),
        redirect_uris: parse_vec(row.try_get("redirect_uris")?),
        post_logout_redirect_uris: parse_vec(row.try_get("post_logout_redirect_uris")?),
        grant_scopes: parse_vec(row.try_get("grant_scopes")?),
        require_auth_consent: row.try_get("require_auth_consent")?,
        require_proof_key: row.try_get("require_proof_key")?,
        token_endpoint_auth_signing_algorithm: row
            .try_get("token_endpoint_auth_signing_algorithm")?,
        authorization_code_time_to_live: seconds("authorization_code_time_to_live")?,
        device_code_time_to_live: seconds("device_code_time_to_live")?,
        refresh_token_time_to_live: seconds("refresh_token_time_to_live")?,
        id_token_time_to_live: seconds("id_token_time_to_live")?,
        access_token_time_to_live: seconds("access_token_time_to_live")?,
        id_token_signature_algorithm: row.try_get("id_token_signature_algorithm")?,
        access_token_format: row.try_get("access_token_format")?,
        reuse_refresh_token: row.try_get("reuse_refresh_token")?,
        jwks: Vec::new(),
        configured: row.try_get("configured")?,
    })
}

fn cert_fingerprint(parts: &[&str]) -> String {
    brainid_support::crypto::sha256_hex(parts.join("\u{0}"))
}

fn public_jwk_from_public_key(kid: &str, public_key: &RsaPublicKey) -> RsaPublicJwk {
    RsaPublicJwk {
        kty: "RSA".to_string(),
        kid: kid.to_string(),
        n: URL_SAFE_NO_PAD.encode(public_key.n().to_bytes_be()),
        e: URL_SAFE_NO_PAD.encode(public_key.e().to_bytes_be()),
    }
}

#[async_trait]
impl AppOidcConfigStore for PgAppOidcConfigStore {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<OidcClientConfig>, BrainIdException> {
        let row = sqlx::query("SELECT oc.*, oc.client_auth_methods::text AS client_auth_methods, oc.auth_grant_types::text AS auth_grant_types, oc.response_types::text AS response_types, oc.redirect_uris::text AS redirect_uris, oc.post_logout_redirect_uris::text AS post_logout_redirect_uris, oc.grant_scopes::text AS grant_scopes, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.is_configured AS configured, a.logout_notification_url FROM brainid_app_oidc_config oc INNER JOIN brainid_app a ON a.id_ = oc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE a.code_ = $1 AND (oc.is_deleted IS NULL OR oc.is_deleted = FALSE) LIMIT 1")
            .bind(app_code)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        let Some(row) = row else {
            return Ok(None);
        };
        let logout_notification_url: Option<String> =
            row.try_get("logout_notification_url").map_err(db_error)?;
        if !logout_notification_url.is_some_and(|value| !value.trim().is_empty()) {
            return Err(app_not_config_exception());
        }
        let config = oidc_config_from_row(&row).map_err(db_error)?;
        Ok(Some(config))
    }

    async fn signing_material(
        &self,
        app_code: &str,
    ) -> Result<Option<Arc<SigningMaterial>>, BrainIdException> {
        let row = sqlx::query("SELECT c.id_, c.private_key, c.public_key FROM brainid_app_cert c INNER JOIN brainid_app a ON a.id_ = c.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE a.code_ = $1 AND c.using_type = 'oidc_jwk' AND (c.is_deleted IS NULL OR c.is_deleted = FALSE) ORDER BY c.create_time DESC NULLS LAST LIMIT 1")
            .bind(app_code)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        let Some(row) = row else {
            return Ok(None);
        };
        let cert_id = row
            .try_get::<Option<String>, _>("id_")
            .map_err(db_error)?
            .unwrap_or_default();
        let stored_private = row
            .try_get::<Option<String>, _>("private_key")
            .map_err(db_error)?
            .unwrap_or_default();
        let stored_public = row
            .try_get::<Option<String>, _>("public_key")
            .map_err(db_error)?
            .unwrap_or_default();
        let fingerprint = cert_fingerprint(&[&cert_id, &stored_private, &stored_public]);
        if let Ok(cache) = self.signing_cache.read()
            && let Some(cached) = cache.get(app_code)
            && cached.fingerprint == fingerprint
        {
            return Ok(Some(cached.material.clone()));
        }
        let key = effective_aes_key(&self.pool).await?;
        let decrypt_error = || {
            BrainIdException::new(brainid_support::i18n::Messages::get0(
                "error.auth.oidc.private_key_decrypt_failed",
            ))
        };
        let plaintext_pem =
            brainid_support::crypto::decrypt_private_key_at_rest(&stored_private, key.as_deref())
                .map_err(|_| decrypt_error())?;
        if brainid_support::crypto::private_key_needs_upgrade(&stored_private)
            && let Some(master_key) = key.as_deref()
            && let Ok(encrypted) =
                brainid_support::crypto::encrypt_at_rest(&stored_private, Some(master_key))
        {
            let updated = sqlx::query(
                "UPDATE brainid_app_cert SET private_key = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND private_key = $3",
            )
            .bind(&cert_id)
            .bind(&encrypted)
            .bind(&stored_private)
            .execute(&self.pool)
            .await;
            if let Err(error) = updated {
                tracing::warn!(
                    %error,
                    "{}",
                    brainid_support::i18n::Messages::get0("log.auth.app_cert.migration_failed")
                );
            }
        }
        let private_key = brainid_support::util::cert::read_private_key(&plaintext_pem, "")
            .map_err(|error| BrainIdException::new(error.description().to_string()))?;
        let public_key = brainid_support::util::cert::read_public_key(&stored_public, "")
            .map_err(|error| BrainIdException::new(error.description().to_string()))?;
        let material = Arc::new(SigningMaterial::from_rsa_keys(
            &cert_id,
            &private_key,
            &public_key,
        )?);
        if let Ok(mut cache) = self.signing_cache.write() {
            cache.insert(
                app_code.to_string(),
                CachedAppSigning {
                    fingerprint,
                    material: material.clone(),
                },
            );
        }
        Ok(Some(material))
    }

    async fn public_jwks(
        &self,
        app_code: &str,
    ) -> Result<Option<Vec<RsaPublicJwk>>, BrainIdException> {
        let row = sqlx::query("SELECT c.id_, c.public_key FROM brainid_app_cert c INNER JOIN brainid_app a ON a.id_ = c.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE a.code_ = $1 AND c.using_type = 'oidc_jwk' AND (c.is_deleted IS NULL OR c.is_deleted = FALSE) ORDER BY c.create_time DESC NULLS LAST LIMIT 1")
            .bind(app_code)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        let Some(row) = row else {
            return Ok(None);
        };
        let cert_id = row
            .try_get::<Option<String>, _>("id_")
            .map_err(db_error)?
            .unwrap_or_default();
        let public_pem = row
            .try_get::<Option<String>, _>("public_key")
            .map_err(db_error)?
            .unwrap_or_default();
        let fingerprint = cert_fingerprint(&[&cert_id, &public_pem]);
        if let Ok(cache) = self.public_jwks_cache.read()
            && let Some(cached) = cache.get(app_code)
            && cached.fingerprint == fingerprint
        {
            return Ok(Some(cached.keys.clone()));
        }
        let public_key = brainid_support::util::cert::read_public_key(&public_pem, "")
            .map_err(|error| BrainIdException::new(error.description().to_string()))?;
        let keys = vec![public_jwk_from_public_key(&cert_id, &public_key)];
        if let Ok(mut cache) = self.public_jwks_cache.write() {
            cache.insert(
                app_code.to_string(),
                CachedAppPublicJwks {
                    fingerprint,
                    keys: keys.clone(),
                },
            );
        }
        Ok(Some(keys))
    }

    async fn is_enabled(&self, app_code: &str) -> Result<bool, BrainIdException> {
        let row = sqlx::query("SELECT a.is_enabled FROM brainid_app a WHERE a.code_ = $1 AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) LIMIT 1")
            .bind(app_code)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        let Some(row) = row else {
            return Ok(false);
        };
        let enabled: Option<bool> = row.try_get("is_enabled").map_err(db_error)?;
        Ok(enabled.unwrap_or(false))
    }
}

struct ConfigScope {
    config: OidcClientConfig,
}

impl ApplicationScope for ConfigScope {
    fn app_id(&self) -> String {
        self.config.app_id.clone()
    }

    fn client_id(&self) -> String {
        self.config.client_id.clone()
    }

    fn oidc_config(&self) -> Option<OidcClientConfig> {
        Some(self.config.clone())
    }
}

struct AppScopedAuthorizationService {
    inner: Arc<dyn AuthorizationService>,
    app_id: String,
}

impl AppScopedAuthorizationService {
    fn owned(&self, authorization: &OAuth2Authorization) -> bool {
        authorization.registered_client_id == self.app_id
    }
}

impl AuthorizationService for AppScopedAuthorizationService {
    fn save(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        if self.owned(authorization) {
            self.inner.save(authorization)
        } else {
            Ok(())
        }
    }

    fn remove(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        if self.owned(authorization) {
            self.inner.remove(authorization)
        } else {
            Ok(())
        }
    }

    fn find_by_id(&self, id: &str) -> Result<Option<OAuth2Authorization>, OidcError> {
        Ok(self
            .inner
            .find_by_id(id)?
            .filter(|authorization| self.owned(authorization)))
    }

    fn find_by_token(
        &self,
        token: &str,
        token_type: Option<TokenType>,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        Ok(self
            .inner
            .find_by_token(token, token_type)?
            .filter(|authorization| self.owned(authorization)))
    }
}

pub fn build_oidc_state(
    shared: &AppOidcShared,
    config: &OidcClientConfig,
    material: Option<Arc<SigningMaterial>>,
) -> Option<OidcState> {
    let settings = AuthorizationServerSettings::for_application(
        &shared.public_base_url,
        &config.app_code,
        config,
    );
    let material = match material {
        Some(material) => material,
        None => {
            let jwk = config.jwks.first()?;
            Arc::new(SigningMaterial::from_jwk(jwk).ok()?)
        }
    };
    let jwk_source = Arc::new(InternalJwkSource::from_signing_material(material));
    let scope = Arc::new(ConfigScope {
        config: config.clone(),
    });
    let clients: Arc<dyn RegisteredClientRepository> = Arc::new(ConfiguredClientRepository::new(
        shared.clients.clone(),
        scope,
    ));
    let scoped_base: Arc<dyn AuthorizationService> = Arc::new(RedisAuthorizationService::new(
        shared.value_store.clone(),
        clients.clone(),
    ));
    let scoped_base = crate::oidc_bdtoken::wrap_authorization_service(scoped_base, clients.clone());
    let authorizations: Arc<dyn AuthorizationService> = Arc::new(AppScopedAuthorizationService {
        inner: scoped_base,
        app_id: config.app_id.clone(),
    });
    let authorization_endpoint = format!(
        "{}{}",
        shared.public_base_url.trim_end_matches('/'),
        settings.authorization_endpoint
    );
    let device_verification_uri = format!(
        "{}{}",
        shared.public_base_url.trim_end_matches('/'),
        settings.device_verification_endpoint
    );
    Some(OidcState {
        issuer: settings.issuer.clone(),
        auth_login_url: shared.auth_login_url.clone(),
        jwk_source,
        clients,
        authorizations,
        consents: shared.consents.clone(),
        exchange_lock: shared.exchange_lock.clone(),
        session_registry: shared.session_registry.clone(),
        sessions: shared.sessions.clone(),
        users: shared.users.clone(),
        back_channel_logout: shared.back_channel_logout.clone(),
        session_revoked: shared.session_revoked.clone(),
        authorization_endpoint,
        password_authenticator: shared.password_authenticator.clone(),
        app_access: Some(shared.app_access.clone()),
        device_authorizations: shared.device_authorizations.clone(),
        device_verification_uri,
        app_scoped: true,
        id_token_time_to_live: config.id_token_time_to_live,
        app_config: Some(config.clone()),
        redis: shared.redis.clone(),
        pool: shared.pool.clone(),
        auth_public_base_url: shared.public_base_url.clone(),
        unified_consent: Some(shared.consent.clone()),
        audit: shared.audit.clone(),
    })
}

fn exception(error: &BrainIdException) -> Response {
    crate::error::exception_response(error)
}

fn app_access_denied_response() -> Response {
    exception(&BrainIdException::detailed(
        "app_access_denied",
        brainid_support::i18n::Messages::get0("error.communal.app.access_denied"),
        403,
    ))
}

async fn check_app_access(
    shared: &AppOidcShared,
    app_code: &str,
    headers: &HeaderMap,
) -> Option<Response> {
    let session_id = crate::oidc_http::session_id_from_headers(headers)?;
    let authentication = match shared.sessions.authentication(&session_id).await {
        Ok(Some(authentication)) => authentication,
        Ok(None) => return None,
        Err(_) => return Some(crate::oidc_http::internal_error_response()),
    };
    match shared
        .app_access
        .can_access(app_code, &authentication.user_id)
        .await
    {
        Ok(true) => None,
        Ok(false) => Some(app_access_denied_response()),
        Err(_) => Some(crate::oidc_http::internal_error_response()),
    }
}

async fn load_config(shared: &AppOidcShared, app_code: &str) -> Result<OidcClientConfig, Response> {
    let config = match shared.configs.find_by_app_code(app_code).await {
        Ok(Some(config)) => config,
        Ok(None) => return Err(exception(&app_not_exist_exception())),
        Err(error) => return Err(exception(&error)),
    };
    if config.configured != Some(true) {
        return Err(exception(&app_not_config_exception()));
    }
    match shared.configs.is_enabled(app_code).await {
        Ok(true) => {}
        Ok(false) => return Err(exception(&app_not_enable_exception())),
        Err(error) => return Err(exception(&error)),
    }
    Ok(config)
}

async fn resolve_state(shared: &AppOidcShared, app_code: &str) -> Result<OidcState, Response> {
    let config = load_config(shared, app_code).await?;
    let material = shared
        .configs
        .signing_material(app_code)
        .await
        .map_err(|error| exception(&error))?;
    build_oidc_state(shared, &config, material)
        .ok_or_else(|| exception(&app_cert_not_exist_exception()))
}

pub async fn discovery(
    State(shared): State<AppOidcState>,
    Path(app_code): Path<String>,
) -> Response {
    let config = match load_config(&shared, &app_code).await {
        Ok(config) => config,
        Err(response) => return response,
    };
    let settings =
        AuthorizationServerSettings::for_application(&shared.public_base_url, &app_code, &config);
    let document = ProviderConfiguration::from_settings(&settings, &shared.public_base_url);
    brainid_core::web::json_response(&document)
}

pub async fn jwks(State(shared): State<AppOidcState>, Path(app_code): Path<String>) -> Response {
    let config = match load_config(&shared, &app_code).await {
        Ok(config) => config,
        Err(response) => return response,
    };
    let keys = match shared.configs.public_jwks(&app_code).await {
        Ok(Some(keys)) => keys,
        Ok(None) => match config.jwks.first() {
            Some(jwk) => vec![jwk.public()],
            None => return exception(&app_cert_not_exist_exception()),
        },
        Err(error) => return exception(&error),
    };
    if keys.is_empty() {
        return exception(&app_cert_not_exist_exception());
    }
    brainid_core::web::json_response(&public_jwk_set_json(&keys))
}

pub async fn authorize(
    State(shared): State<AppOidcState>,
    Path(app_code): Path<String>,
    method: Method,
    uri: Uri,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    authorize_for_app(shared, app_code, method, uri, headers, body).await
}

pub async fn authorize_for_app(
    shared: AppOidcState,
    app_code: String,
    method: Method,
    uri: Uri,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    if let Some(response) = check_app_access(&shared, &app_code, &headers).await {
        return response;
    }
    match resolve_state(&shared, &app_code).await {
        Ok(state) => oidc_http::authorize(State(state), method, uri, headers, body).await,
        Err(response) => response,
    }
}

pub async fn token(
    State(shared): State<AppOidcState>,
    Path(app_code): Path<String>,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    match resolve_state(&shared, &app_code).await {
        Ok(state) => oidc_http::token(State(state), headers, body).await,
        Err(response) => response,
    }
}

pub async fn introspect(
    State(shared): State<AppOidcState>,
    Path(app_code): Path<String>,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    match resolve_state(&shared, &app_code).await {
        Ok(state) => oidc_http::introspect(State(state), headers, body).await,
        Err(response) => response,
    }
}

pub async fn revoke(
    State(shared): State<AppOidcState>,
    Path(app_code): Path<String>,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    match resolve_state(&shared, &app_code).await {
        Ok(state) => oidc_http::revoke(State(state), headers, body).await,
        Err(response) => response,
    }
}

pub async fn userinfo(
    State(shared): State<AppOidcState>,
    Path(app_code): Path<String>,
    headers: HeaderMap,
) -> Response {
    match resolve_state(&shared, &app_code).await {
        Ok(state) => oidc_http::userinfo(State(state), headers).await,
        Err(response) => response,
    }
}

pub async fn logout(
    State(shared): State<AppOidcState>,
    Path(app_code): Path<String>,
    method: Method,
    uri: Uri,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    match resolve_state(&shared, &app_code).await {
        Ok(state) => oidc_http::logout(State(state), method, uri, headers, body).await,
        Err(response) => response,
    }
}

pub async fn device_authorization(
    State(shared): State<AppOidcState>,
    Path(app_code): Path<String>,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    if let Some(response) = check_app_access(&shared, &app_code, &headers).await {
        return response;
    }
    match resolve_state(&shared, &app_code).await {
        Ok(state) => crate::oidc_device::device_authorization(State(state), headers, body).await,
        Err(response) => response,
    }
}

pub async fn device_verification(
    State(shared): State<AppOidcState>,
    Path(app_code): Path<String>,
    method: Method,
    uri: Uri,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    if let Some(response) = check_app_access(&shared, &app_code, &headers).await {
        return response;
    }
    match resolve_state(&shared, &app_code).await {
        Ok(state) => {
            crate::oidc_device::device_verification(State(state), method, uri, headers, body).await
        }
        Err(response) => response,
    }
}

pub fn routes() -> Router<AppOidcState> {
    Router::new()
        .route(
            oidc_endpoint_constants::WELL_KNOWN_OPENID_CONFIGURATION,
            get(discovery),
        )
        .route(oidc_endpoint_constants::JWK_SET_ENDPOINT, get(jwks))
        .route(
            oidc_endpoint_constants::AUTHORIZATION_ENDPOINT,
            get(authorize).post(authorize),
        )
        .route(oidc_endpoint_constants::TOKEN_ENDPOINT, post(token))
        .route(
            oidc_endpoint_constants::TOKEN_INTROSPECTION_ENDPOINT,
            post(introspect),
        )
        .route(
            oidc_endpoint_constants::TOKEN_REVOCATION_ENDPOINT,
            post(revoke),
        )
        .route(
            oidc_endpoint_constants::OIDC_USER_INFO_ENDPOINT,
            get(userinfo).post(userinfo),
        )
        .route(
            oidc_endpoint_constants::DEVICE_AUTHORIZATION_ENDPOINT,
            post(device_authorization),
        )
        .route(
            oidc_endpoint_constants::DEVICE_VERIFICATION_ENDPOINT,
            get(device_verification).post(device_verification),
        )
}

#[cfg(test)]
mod tests {
    use std::collections::{HashMap, HashSet};
    use std::sync::{Mutex, OnceLock};

    use axum::body::Body;
    use axum::http::Request as HttpRequest;
    use axum::http::{StatusCode, header};
    use base64::Engine;
    use base64::engine::general_purpose::STANDARD;
    use brainid_protocol_oidc::client::InMemoryRegisteredClientRepository;
    use brainid_protocol_oidc::error::OidcError;
    use brainid_protocol_oidc::principal::{
        FactorAuthority, PrincipalAuthentication, SessionInformation, UserPrincipal,
    };
    use brainid_protocol_oidc::services::{
        InMemoryAuthorizationConsentService, MemoryKeyValueStore,
    };
    use brainid_protocol_oidc::token_generation::{ExchangeLock, PasswordAuthenticationError};
    use brainid_support::exception::BrainIdException;
    use brainid_support::i18n::Messages;
    use brainid_support::security::savedredirect::SavedRedirect;
    use chrono::Utc;
    use http_body_util::BodyExt;
    use serde_json::Value;
    use tower::ServiceExt;

    use super::*;
    use crate::oidc_http::SessionAuthentication;

    fn shared_jwk() -> brainid_application_oidc::RsaJwk {
        static JWK: OnceLock<brainid_application_oidc::RsaJwk> = OnceLock::new();
        JWK.get_or_init(|| {
            let (private, public) = brainid_support::crypto::generate_rsa_key_pair(2048).unwrap();
            brainid_application_oidc::RsaJwk::from_rsa_keys("app-kid", &private, &public).unwrap()
        })
        .clone()
    }

    fn test_user() -> UserPrincipal {
        UserPrincipal {
            id: "user-1".into(),
            username: "alice".into(),
            email: Some("alice@example.com".into()),
            email_verified: Some(true),
            phone: None,
            phone_verified: None,
            nick_name: Some("Alice".into()),
            avatar: None,
            update_time: Some(
                chrono::DateTime::parse_from_rfc3339("2026-01-01T12:34:56Z")
                    .unwrap()
                    .with_timezone(&Utc),
            ),
            user_type: Some("user".into()),
        }
    }

    fn app_config(app_id: &str, app_code: &str, client_id: &str) -> OidcClientConfig {
        OidcClientConfig {
            app_id: app_id.into(),
            app_name: "App One".into(),
            client_id: client_id.into(),
            client_secret: "secret".into(),
            app_code: app_code.into(),
            app_template: "oidc".into(),
            client_auth_methods: vec!["client_secret_basic".into(), "client_secret_post".into()],
            auth_grant_types: vec![
                "authorization_code".into(),
                "refresh_token".into(),
                "password".into(),
                "implicit".into(),
            ],
            response_types: vec!["code".into(), "token".into(), "id_token".into()],
            redirect_uris: vec!["https://app.example.com/callback".into()],
            post_logout_redirect_uris: vec!["https://app.example.com/logout".into()],
            grant_scopes: vec!["openid".into(), "profile".into(), "email".into()],
            require_auth_consent: Some(false),
            require_proof_key: Some(false),
            token_endpoint_auth_signing_algorithm: None,
            authorization_code_time_to_live: Some(Duration::minutes(5)),
            device_code_time_to_live: Some(Duration::minutes(5)),
            refresh_token_time_to_live: Some(Duration::hours(1)),
            id_token_time_to_live: Some(Duration::minutes(15)),
            access_token_time_to_live: Some(Duration::minutes(10)),
            id_token_signature_algorithm: Some("RS256".into()),
            access_token_format: Some("self-contained".into()),
            reuse_refresh_token: Some(false),
            jwks: vec![shared_jwk()],
            configured: Some(true),
        }
    }

    struct MemoryConfigStore {
        configs: Mutex<HashMap<String, OidcClientConfig>>,
        disabled: Mutex<HashSet<String>>,
    }

    #[async_trait]
    impl AppOidcConfigStore for MemoryConfigStore {
        async fn find_by_app_code(
            &self,
            app_code: &str,
        ) -> Result<Option<OidcClientConfig>, BrainIdException> {
            Ok(self.configs.lock().unwrap().get(app_code).cloned())
        }

        async fn is_enabled(&self, app_code: &str) -> Result<bool, BrainIdException> {
            Ok(!self.disabled.lock().unwrap().contains(app_code))
        }
    }

    struct TestSessions {
        saved: Mutex<HashMap<String, SavedRedirect>>,
        removed: Mutex<Vec<String>>,
        applications: Vec<String>,
    }

    #[async_trait]
    impl OidcSessions for TestSessions {
        async fn authentication(
            &self,
            session_id: &str,
        ) -> Result<Option<SessionAuthentication>, BrainIdException> {
            if session_id == "session-1" {
                return Ok(Some(SessionAuthentication {
                    user_id: "user-1".into(),
                    username: "alice".into(),
                    need_change_password: false,
                    authenticated_at: Some(Utc::now()),
                    applications: self.applications.clone(),
                    authorities: Vec::new(),
                    provider_type: Some("username_password".into()),
                }));
            }
            Ok(None)
        }

        async fn save_saved_request(
            &self,
            session_id: &str,
            saved: &SavedRedirect,
        ) -> Result<(), BrainIdException> {
            self.saved
                .lock()
                .unwrap()
                .insert(session_id.to_string(), saved.clone());
            Ok(())
        }

        async fn remove_saved_request(&self, session_id: &str) -> Result<(), BrainIdException> {
            self.saved.lock().unwrap().remove(session_id);
            Ok(())
        }

        async fn remove_session(&self, session_id: &str) -> Result<(), BrainIdException> {
            self.removed.lock().unwrap().push(session_id.to_string());
            Ok(())
        }

        async fn touch_last_access(&self, _session_id: &str) -> Result<(), BrainIdException> {
            Ok(())
        }
    }

    struct TestUsers;

    #[async_trait]
    impl OidcUserLookup for TestUsers {
        async fn find_user_principal(
            &self,
            user_id: &str,
        ) -> Result<Option<UserPrincipal>, BrainIdException> {
            Ok((user_id == "user-1").then(test_user))
        }
    }

    struct TestRegistry;

    impl SessionRegistry for TestRegistry {
        fn get_all_sessions(
            &self,
            _principal: &str,
            _include_expired: bool,
        ) -> Result<Vec<SessionInformation>, OidcError> {
            Ok(Vec::new())
        }
    }

    #[derive(Default)]
    struct MemoryExchangeLock {
        held: Mutex<HashMap<String, String>>,
    }

    impl ExchangeLock for MemoryExchangeLock {
        fn try_lock(&self, key: &str, _ttl: Duration) -> Result<Option<String>, OidcError> {
            let mut held = self.held.lock().unwrap();
            if held.contains_key(key) {
                return Ok(None);
            }
            let token = uuid::Uuid::new_v4().to_string();
            held.insert(key.to_string(), token.clone());
            Ok(Some(token))
        }

        fn unlock(&self, key: &str, lease_token: &str) -> Result<(), OidcError> {
            let mut held = self.held.lock().unwrap();
            if held.get(key).map(String::as_str) == Some(lease_token) {
                held.remove(key);
            }
            Ok(())
        }
    }

    struct TestPasswordAuthenticator;

    #[async_trait]
    impl OidcPasswordAuthenticator for TestPasswordAuthenticator {
        async fn authenticate_password(
            &self,
            username: &str,
            password: &str,
        ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
            if username != "alice" {
                return Err(PasswordAuthenticationError::UsernameNotFound);
            }
            if password != "secret" {
                return Err(PasswordAuthenticationError::BadCredentials {
                    description: "bad credentials".into(),
                });
            }
            Ok(PrincipalAuthentication::authenticated(test_user())
                .with_authorities(vec![FactorAuthority::password(Some(Utc::now()))]))
        }
    }

    struct TestAppAccess {
        allowed: Arc<Mutex<Vec<String>>>,
    }

    #[async_trait]
    impl AppAccessChecker for TestAppAccess {
        async fn can_access(
            &self,
            app_code: &str,
            _user_id: &str,
        ) -> Result<bool, BrainIdException> {
            Ok(self
                .allowed
                .lock()
                .unwrap()
                .iter()
                .any(|code| code == app_code))
        }
    }

    fn shared_for(configs: Vec<OidcClientConfig>) -> AppOidcState {
        let applications: Vec<String> = configs
            .iter()
            .map(|config| config.app_code.clone())
            .collect();
        let consent = Arc::new(brainid_protocol_hosting::consent::MemoryConsentService::new());
        for config in &configs {
            consent.insert_app(brainid_protocol_hosting::consent::ConsentAppInfo {
                app_id: config.app_id.clone(),
                app_code: config.app_code.clone(),
                app_name: config.app_name.clone(),
                app_icon: None,
                enabled: true,
                require_auth_consent: config.require_auth_consent.unwrap_or(false),
            });
        }
        let map = configs
            .into_iter()
            .map(|config| (config.app_code.clone(), config))
            .collect();
        Arc::new(AppOidcShared {
            public_base_url: "https://auth.example.com".into(),
            auth_login_url: "https://auth.example.com/login".into(),
            configs: Arc::new(MemoryConfigStore {
                configs: Mutex::new(map),
                disabled: Mutex::new(HashSet::new()),
            }),
            app_access: Arc::new(TestAppAccess {
                allowed: Arc::new(Mutex::new(applications.clone())),
            }),
            clients: Arc::new(InMemoryRegisteredClientRepository::new()),
            value_store: Arc::new(MemoryKeyValueStore::new()),
            consents: Arc::new(InMemoryAuthorizationConsentService::new()),
            consent,
            sessions: Arc::new(TestSessions {
                saved: Mutex::new(HashMap::new()),
                removed: Mutex::new(Vec::new()),
                applications,
            }),
            users: Arc::new(TestUsers),
            session_registry: Arc::new(TestRegistry),
            exchange_lock: Arc::new(MemoryExchangeLock::default()),
            password_authenticator: Some(Arc::new(TestPasswordAuthenticator)),
            device_authorizations: Some(Arc::new(
                crate::oidc_device::MemoryDeviceAuthorizationStore::default(),
            )),
            back_channel_logout: None,
            session_revoked: None,
            redis: None,
            pool: None,
            audit: None,
        })
    }

    fn app_for(configs: Vec<OidcClientConfig>) -> Router {
        routes().with_state(shared_for(configs))
    }

    fn app_for_with_access(
        configs: Vec<OidcClientConfig>,
        allowed_codes: Vec<String>,
    ) -> (Router, Arc<Mutex<Vec<String>>>) {
        let allowed = Arc::new(Mutex::new(allowed_codes));
        let mut inner = (*shared_for(configs)).clone();
        inner.app_access = Arc::new(TestAppAccess {
            allowed: allowed.clone(),
        });
        (routes().with_state(Arc::new(inner)), allowed)
    }

    fn session_cookie() -> String {
        format!(
            "{}={}",
            brainid_core::web::SESSION_COOKIE_NAME,
            brainid_core::web::session_cookie_value("session-1")
        )
    }

    fn basic(client_id: &str, secret: &str) -> String {
        format!("Basic {}", STANDARD.encode(format!("{client_id}:{secret}")))
    }

    fn form(pairs: &[(&str, &str)]) -> String {
        url::form_urlencoded::Serializer::new(String::new())
            .extend_pairs(pairs.iter().copied())
            .finish()
    }

    async fn send(app: &Router, request: HttpRequest<Body>) -> Response {
        app.clone().oneshot(request).await.unwrap()
    }

    async fn body_json(response: Response) -> Value {
        let bytes = response.into_body().collect().await.unwrap().to_bytes();
        serde_json::from_slice(&bytes).unwrap_or(Value::Null)
    }

    async fn post_form(
        app: &Router,
        uri: &str,
        authorization: Option<&str>,
        body: String,
    ) -> Response {
        let mut builder = HttpRequest::builder()
            .method("POST")
            .uri(uri)
            .header("content-type", "application/x-www-form-urlencoded");
        if let Some(authorization) = authorization {
            builder = builder.header("authorization", authorization);
        }
        send(app, builder.body(Body::from(body)).unwrap()).await
    }

    fn decode_jwt(token: &str) -> Value {
        let payload = token.split('.').nth(1).unwrap();
        let bytes = base64::engine::general_purpose::URL_SAFE_NO_PAD
            .decode(payload)
            .unwrap();
        serde_json::from_slice(&bytes).unwrap()
    }

    const AUTH_BASE: &str = "/connect/app-one";

    #[tokio::test]
    async fn app_scoped_discovery_and_jwks_use_the_application_issuer_and_key() {
        let app = app_for(vec![app_config("app-1", "app-one", "app-client")]);
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(format!("{AUTH_BASE}/.well-known/openid-configuration"))
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let document = body_json(response).await;
        let issuer = "https://auth.example.com/connect/app-one";
        assert_eq!(document["issuer"], issuer);
        assert_eq!(
            document["authorization_endpoint"],
            "https://auth.example.com/connect/app-one/authorize"
        );
        assert_eq!(
            document["token_endpoint"],
            "https://auth.example.com/connect/app-one/token"
        );
        assert_eq!(
            document["jwks_uri"],
            "https://auth.example.com/connect/app-one/jwks"
        );
        assert_eq!(
            document["userinfo_endpoint"],
            "https://auth.example.com/connect/app-one/userinfo"
        );
        assert_eq!(
            document["end_session_endpoint"],
            "https://auth.example.com/connect/logout"
        );
        let response_types = document["response_types_supported"].as_array().unwrap();
        assert!(response_types.contains(&Value::String("token".into())));
        assert!(response_types.contains(&Value::String("id_token".into())));
        let grant_types = document["grant_types_supported"].as_array().unwrap();
        assert!(grant_types.contains(&Value::String("password".into())));
        assert!(grant_types.contains(&Value::String("implicit".into())));
        assert!(grant_types.contains(&Value::String("authorization_code".into())));
        let scopes = document["scopes_supported"].as_array().unwrap();
        assert!(scopes.contains(&Value::String("openid".into())));

        let response = send(
            &app,
            HttpRequest::builder()
                .uri(format!("{AUTH_BASE}/jwks"))
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let jwks = body_json(response).await;
        assert_eq!(jwks["keys"][0]["kid"], shared_jwk().kid);
        assert_eq!(jwks["keys"][0]["kty"], "RSA");
        assert!(jwks["keys"][0].get("d").is_none());
    }

    #[tokio::test]
    async fn app_scoped_authorization_code_flow_issues_tokens_and_userinfo() {
        let app = app_for(vec![app_config("app-1", "app-one", "app-client")]);
        let uri = format!(
            "{AUTH_BASE}/authorize?response_type=code&client_id=app-client&redirect_uri={}&scope={}&state=state-value",
            urlencoding::encode("https://app.example.com/callback"),
            urlencoding::encode("openid profile email"),
        );
        let request = HttpRequest::builder()
            .uri(&uri)
            .header("cookie", session_cookie())
            .body(Body::empty())
            .unwrap();
        let response = send(&app, request).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(location.starts_with("https://app.example.com/callback?"));
        let parsed = url::Url::parse(&location).unwrap();
        let code = parsed
            .query_pairs()
            .find(|(key, _)| key == "code")
            .map(|(_, value)| value.into_owned())
            .unwrap();
        let response = post_form(
            &app,
            &format!("{AUTH_BASE}/token"),
            Some(&basic("app-client", "secret")),
            form(&[
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", "https://app.example.com/callback"),
            ]),
        )
        .await;
        let status = response.status();
        let tokens = body_json(response).await;
        assert_eq!(status, StatusCode::OK, "token response: {tokens}");
        let issuer = "https://auth.example.com/connect/app-one";
        let access = decode_jwt(tokens["access_token"].as_str().unwrap());
        assert_eq!(access["iss"], issuer);
        assert_eq!(access["aud"], "app-client");
        assert_eq!(access["sub"], "user-1");
        assert_eq!(
            access["exp"].as_i64().unwrap() - access["iat"].as_i64().unwrap(),
            600
        );
        let id_claims = decode_jwt(tokens["id_token"].as_str().unwrap());
        assert_eq!(id_claims["iss"], issuer);
        assert_eq!(id_claims["sub"], "user-1");
        assert_eq!(id_claims["aud"], "app-client");
        assert_eq!(
            id_claims["exp"].as_i64().unwrap() - id_claims["iat"].as_i64().unwrap(),
            900
        );
        assert!(tokens["refresh_token"].as_str().is_some());

        let response = send(
            &app,
            HttpRequest::builder()
                .uri(format!("{AUTH_BASE}/userinfo"))
                .header(
                    "authorization",
                    format!("Bearer {}", tokens["access_token"].as_str().unwrap()),
                )
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        assert_eq!(body_json(response).await["sub"], "user-1");

        let response = send(
            &app,
            HttpRequest::builder()
                .uri(format!("{AUTH_BASE}/userinfo"))
                .header("authorization", "Bearer missing-token")
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        let body = body_json(response).await;
        assert_eq!(body["error"], "invalid_token");
        assert_eq!(
            body["error_uri"],
            "https://brainid.tolim.cn/docs/application/oidc/faq"
        );
    }

    #[tokio::test]
    async fn app_scoped_endpoints_reject_other_app_clients_and_hide_other_app_tokens() {
        let app = app_for(vec![
            app_config("app-1", "app-one", "app-client"),
            app_config("app-2", "app-two", "other-client"),
        ]);
        let uri = format!(
            "{AUTH_BASE}/authorize?response_type=code&client_id=app-client&redirect_uri={}&scope=openid&state=state-value",
            urlencoding::encode("https://app.example.com/callback"),
        );
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        let code = url::Url::parse(&location)
            .unwrap()
            .query_pairs()
            .find(|(key, _)| key == "code")
            .map(|(_, value)| value.into_owned())
            .unwrap();
        let response = post_form(
            &app,
            "/connect/app-two/token",
            Some(&basic("app-client", "secret")),
            form(&[
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", "https://app.example.com/callback"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        assert_eq!(body_json(response).await["error"], "invalid_client");

        let response = post_form(
            &app,
            &format!("{AUTH_BASE}/token"),
            Some(&basic("app-client", "secret")),
            form(&[
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", "https://app.example.com/callback"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let tokens = body_json(response).await;
        let access = tokens["access_token"].as_str().unwrap();

        let response = post_form(
            &app,
            "/connect/app-two/introspect",
            Some(&basic("other-client", "secret")),
            form(&[("token", access)]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        assert_eq!(body_json(response).await["active"], false);
    }

    #[tokio::test]
    async fn app_scoped_password_grant_authenticates_the_resource_owner() {
        let app = app_for(vec![app_config("app-1", "app-one", "app-client")]);
        let response = post_form(
            &app,
            &format!("{AUTH_BASE}/token"),
            Some(&basic("app-client", "secret")),
            form(&[
                ("grant_type", "password"),
                ("username", "alice"),
                ("password", "secret"),
                ("scope", "openid profile"),
            ]),
        )
        .await;
        let status = response.status();
        let tokens = body_json(response).await;
        assert_eq!(status, StatusCode::OK, "token response: {tokens}");
        let access = decode_jwt(tokens["access_token"].as_str().unwrap());
        assert_eq!(access["sub"], "user-1");
        assert_eq!(access["iss"], "https://auth.example.com/connect/app-one");
        assert_eq!(
            access["exp"].as_i64().unwrap() - access["iat"].as_i64().unwrap(),
            600
        );
        let id_claims = decode_jwt(tokens["id_token"].as_str().unwrap());
        assert_eq!(
            id_claims["exp"].as_i64().unwrap() - id_claims["iat"].as_i64().unwrap(),
            900
        );
        let response = post_form(
            &app,
            &format!("{AUTH_BASE}/token"),
            Some(&basic("app-client", "secret")),
            form(&[
                ("grant_type", "password"),
                ("username", "alice"),
                ("password", "wrong"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_grant");
    }

    #[tokio::test]
    async fn password_grant_rejects_resource_owner_without_app_access() {
        let (app, _) = app_for_with_access(
            vec![app_config("app-1", "app-one", "app-client")],
            vec!["other-app".into()],
        );
        let response = post_form(
            &app,
            &format!("{AUTH_BASE}/token"),
            Some(&basic("app-client", "secret")),
            form(&[
                ("grant_type", "password"),
                ("username", "alice"),
                ("password", "secret"),
                ("scope", "openid profile"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_grant");
    }

    #[tokio::test]
    async fn refresh_token_grant_rejects_after_app_access_is_revoked() {
        let (app, allowed) = app_for_with_access(
            vec![app_config("app-1", "app-one", "app-client")],
            vec!["app-one".into()],
        );
        let response = post_form(
            &app,
            &format!("{AUTH_BASE}/token"),
            Some(&basic("app-client", "secret")),
            form(&[
                ("grant_type", "password"),
                ("username", "alice"),
                ("password", "secret"),
                ("scope", "openid profile"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let refresh_token = body_json(response).await["refresh_token"]
            .as_str()
            .unwrap()
            .to_string();
        allowed.lock().unwrap().clear();
        let response = post_form(
            &app,
            &format!("{AUTH_BASE}/token"),
            Some(&basic("app-client", "secret")),
            form(&[
                ("grant_type", "refresh_token"),
                ("refresh_token", &refresh_token),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_grant");
    }

    #[tokio::test]
    async fn authorization_code_exchange_rejects_after_app_access_is_revoked() {
        let (app, allowed) = app_for_with_access(
            vec![app_config("app-1", "app-one", "app-client")],
            vec!["app-one".into()],
        );
        let uri = format!(
            "{AUTH_BASE}/authorize?response_type=code&client_id=app-client&redirect_uri={}&scope={}",
            urlencoding::encode("https://app.example.com/callback"),
            urlencoding::encode("openid profile"),
        );
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        let code = url::Url::parse(&location)
            .unwrap()
            .query_pairs()
            .find(|(key, _)| key == "code")
            .map(|(_, value)| value.into_owned())
            .unwrap();
        allowed.lock().unwrap().clear();
        let response = post_form(
            &app,
            &format!("{AUTH_BASE}/token"),
            Some(&basic("app-client", "secret")),
            form(&[
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", "https://app.example.com/callback"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_grant");
    }

    #[tokio::test]
    async fn unknown_and_unconfigured_app_codes_return_the_application_error_envelope() {
        let app = app_for(vec![
            app_config("app-1", "app-one", "app-client"),
            OidcClientConfig {
                configured: Some(false),
                ..app_config("app-3", "app-off", "app-off-client")
            },
        ]);
        let response = send(
            &app,
            HttpRequest::builder()
                .uri("/connect/missing/.well-known/openid-configuration")
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::INTERNAL_SERVER_ERROR);
        let body = body_json(response).await;
        assert_eq!(body["success"], false);
        assert_eq!(
            body["message"],
            Messages::get0("error.application.app.not_found")
        );
        let response = send(
            &app,
            HttpRequest::builder()
                .uri("/connect/app-off/.well-known/openid-configuration")
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::INTERNAL_SERVER_ERROR);
        let body = body_json(response).await;
        assert_eq!(
            body["message"],
            Messages::get0("error.application.app.not_configured")
        );
    }

    #[tokio::test]
    async fn disabled_app_rejects_token_introspection_and_userinfo() {
        let config = app_config("app-1", "app-one", "app-client");
        let shared = shared_for(vec![config.clone()]);
        let mut state = (*shared).clone();
        state.configs = Arc::new(MemoryConfigStore {
            configs: Mutex::new(HashMap::from([("app-one".to_string(), config)])),
            disabled: Mutex::new(HashSet::from(["app-one".to_string()])),
        });
        let app = routes().with_state(Arc::new(state));
        let expected = Messages::get0("error.application.app.not_enabled");
        let response = post_form(
            &app,
            &format!("{AUTH_BASE}/token"),
            Some(&basic("app-client", "secret")),
            form(&[("grant_type", "authorization_code"), ("code", "missing")]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::INTERNAL_SERVER_ERROR);
        assert_eq!(body_json(response).await["message"], expected);
        let response = post_form(
            &app,
            &format!("{AUTH_BASE}/introspect"),
            Some(&basic("app-client", "secret")),
            form(&[("token", "missing")]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::INTERNAL_SERVER_ERROR);
        assert_eq!(body_json(response).await["message"], expected);
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(format!("{AUTH_BASE}/userinfo"))
                .header("authorization", "Bearer missing")
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::INTERNAL_SERVER_ERROR);
        assert_eq!(body_json(response).await["message"], expected);
    }

    #[tokio::test]
    async fn app_scoped_implicit_authorize_and_logout_use_application_issuer() {
        let app = app_for(vec![app_config("app-1", "app-one", "app-client")]);
        let uri = format!(
            "{AUTH_BASE}/authorize?response_type=id_token&client_id=app-client&redirect_uri={}&scope=openid&state=state-value&nonce=nonce-value",
            urlencoding::encode("https://app.example.com/callback"),
        );
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(location.starts_with("https://app.example.com/callback#"));
        let fragment = location.split_once('#').unwrap().1;
        let pairs: HashMap<String, String> = url::form_urlencoded::parse(fragment.as_bytes())
            .into_owned()
            .collect();
        let id_token = pairs.get("id_token").unwrap();
        let claims = decode_jwt(id_token);
        assert_eq!(claims["iss"], "https://auth.example.com/connect/app-one");
        assert_eq!(claims["nonce"], "nonce-value");
        assert_eq!(
            claims["exp"].as_i64().unwrap() - claims["iat"].as_i64().unwrap(),
            900
        );
        assert_eq!(pairs.get("state").map(String::as_str), Some("state-value"));
    }

    #[test]
    fn app_oidc_config_time_to_live_columns_are_hibernate_nanoseconds() {
        assert_eq!(
            hibernate_duration(Some(900_000_000_000)),
            Some(Duration::minutes(15))
        );
        assert_eq!(
            hibernate_duration(Some(3_600_000_000_000)),
            Some(Duration::hours(1))
        );
        assert_eq!(hibernate_duration(None), None);
    }

    #[tokio::test]
    async fn app_scoped_authorize_and_device_authorization_require_application_access() {
        let shared = shared_for(vec![app_config("app-1", "app-one", "app-client")]);
        let mut limited = (*shared).clone();
        limited.sessions = Arc::new(TestSessions {
            saved: Mutex::new(HashMap::new()),
            removed: Mutex::new(Vec::new()),
            applications: Vec::new(),
        });
        limited.app_access = Arc::new(TestAppAccess {
            allowed: Arc::new(Mutex::new(Vec::new())),
        });
        let app = routes().with_state(Arc::new(limited));
        let uri = format!(
            "{AUTH_BASE}/authorize?response_type=code&client_id=app-client&redirect_uri={}&scope=openid&state=state-value",
            urlencoding::encode("https://app.example.com/callback"),
        );
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FORBIDDEN);
        let body = body_json(response).await;
        assert_eq!(
            body["message"],
            Messages::get0("error.communal.app.access_denied")
        );
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(&uri)
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let response = send(
            &app,
            HttpRequest::builder()
                .method("POST")
                .uri(format!("{AUTH_BASE}/device_authorization"))
                .header("cookie", session_cookie())
                .header("content-type", "application/x-www-form-urlencoded")
                .header("authorization", basic("app-client", "secret"))
                .body(Body::from("scope=openid"))
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FORBIDDEN);
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(format!(
                    "{AUTH_BASE}/device_verification?user_code=BCDF-GHJK"
                ))
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FORBIDDEN);
        let body = body_json(response).await;
        assert_eq!(
            body["message"],
            Messages::get0("error.communal.app.access_denied")
        );
    }

    #[tokio::test]
    async fn app_scoped_authorize_rechecks_live_access_and_honors_revocation() {
        let shared = shared_for(vec![app_config("app-1", "app-one", "app-client")]);
        let mut state = (*shared).clone();
        let allowed = Arc::new(Mutex::new(vec!["app-one".to_string()]));
        state.app_access = Arc::new(TestAppAccess {
            allowed: allowed.clone(),
        });
        state.sessions = Arc::new(TestSessions {
            saved: Mutex::new(HashMap::new()),
            removed: Mutex::new(Vec::new()),
            applications: Vec::new(),
        });
        let app = routes().with_state(Arc::new(state));
        let uri = format!(
            "{AUTH_BASE}/authorize?response_type=code&client_id=app-client&redirect_uri={}&scope=openid&state=state-value",
            urlencoding::encode("https://app.example.com/callback"),
        );
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        allowed.lock().unwrap().clear();
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(&uri)
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FORBIDDEN);
    }

    #[tokio::test]
    async fn app_scoped_authorize_without_parameters_uses_first_redirect_uri_and_configured_scopes()
    {
        let app = app_for(vec![app_config("app-1", "app-one", "app-client")]);
        let response = send(
            &app,
            HttpRequest::builder()
                .uri(format!("{AUTH_BASE}/authorize"))
                .header("cookie", session_cookie())
                .body(Body::empty())
                .unwrap(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        let parsed = url::Url::parse(&location).unwrap();
        assert_eq!(parsed.host_str(), Some("app.example.com"));
        assert_eq!(parsed.path(), "/callback");
        let pairs: HashMap<String, String> = parsed.query_pairs().into_owned().collect();
        let code = pairs.get("code").expect("authorization code");
        let state = pairs.get("state").expect("generated state");
        assert_eq!(state.len(), 32);
        assert!(
            state
                .chars()
                .all(|character| character.is_ascii_lowercase() || character.is_ascii_digit())
        );
        let response = post_form(
            &app,
            &format!("{AUTH_BASE}/token"),
            Some(&basic("app-client", "secret")),
            form(&[
                ("grant_type", "authorization_code"),
                ("code", code),
                ("redirect_uri", "https://app.example.com/callback"),
            ]),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let token = body_json(response).await;
        assert!(token["access_token"].as_str().is_some());
        let claims = decode_jwt(token["access_token"].as_str().unwrap());
        let scope = claims["scope"].as_array().unwrap();
        assert!(scope.contains(&Value::String("openid".into())));
        assert!(scope.contains(&Value::String("email".into())));
    }
}
