use std::collections::{BTreeMap, BTreeSet};
use std::sync::Arc;
use std::time::Duration;

use crate::oidc_device::{DeviceAuthorizationState, DeviceAuthorizationStore};
use async_trait::async_trait;
use bd_token_adapter::storage::{BdStorage, ScanPage, StorageError, StorageResult};
use brainid_bd_token::core::oauth2::{OAuth2Manager, OAuth2RefreshRecord, OAuth2TokenInfo};
use brainid_bd_token::core::{BdTokenConfig, BdTokenDao, BdTokenError};
use brainid_protocol_oidc::authorization::OAuth2Authorization;
use brainid_protocol_oidc::client::RegisteredClientRepository;
use brainid_protocol_oidc::error::OidcError;
use brainid_protocol_oidc::services::{
    AuthorizationConsentService, AuthorizationService, CONSENT_TIMEOUT_SECONDS,
    OAuth2AuthorizationConsent,
};
use brainid_protocol_oidc::token::TokenType;
use brainid_support::exception::BrainIdException;
use chrono::{DateTime, Duration as ChronoDuration, Utc};

pub const OIDC_BDTOKEN_MODE_ENV: &str = "BRAINID_OIDC_BDTOKEN_MODE";

const AUTHORIZATION_DOCUMENT_SEGMENT: &str = "oauth2:authorization:";
const AUTHORIZATION_STATE_SEGMENT: &str = "oauth2:authorization-state:";
const AUTHORIZATION_CODE_SEGMENT: &str = "oauth2:authorization-code:";
const AUTHORIZATION_ACCESS_SEGMENT: &str = "oauth2:authorization-access:";
const AUTHORIZATION_REFRESH_SEGMENT: &str = "oauth2:authorization-refresh:";
const AUTHORIZATION_ID_TOKEN_SEGMENT: &str = "oauth2:authorization-id-token:";
const DEVICE_AUTHORIZATION_SEGMENT: &str = "oauth2:device:";
const DEVICE_USER_CODE_SEGMENT: &str = "oauth2:device-user-code:";

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum OidcBdTokenMode {
    Legacy,

    Shadow,

    Primary,
}

impl OidcBdTokenMode {
    fn from_value(value: Option<&str>) -> Self {
        match value
            .map(|value| value.trim().to_ascii_lowercase())
            .as_deref()
        {
            Some("shadow") => Self::Shadow,
            Some("primary") => Self::Primary,
            _ => Self::Legacy,
        }
    }

    fn mirrors_tokens(self) -> bool {
        !matches!(self, Self::Legacy)
    }

    fn prefers_primary_reads(self) -> bool {
        matches!(self, Self::Primary)
    }
}

pub fn oidc_bdtoken_mode() -> OidcBdTokenMode {
    match brainid_support::config::var(OIDC_BDTOKEN_MODE_ENV) {
        Ok(value) => OidcBdTokenMode::from_value(Some(&value)),
        Err(_) => OidcBdTokenMode::Legacy,
    }
}

pub fn wrap_authorization_service(
    inner: Arc<dyn AuthorizationService>,
    clients: Arc<dyn RegisteredClientRepository>,
) -> Arc<dyn AuthorizationService> {
    let mode = oidc_bdtoken_mode();
    if !mode.mirrors_tokens() {
        return inner;
    }
    let manager = oauth2_manager(&brainid_core::config::redis_url());
    Arc::new(
        BdTokenAuthorizationService::new(inner, manager, clients)
            .with_primary_reads(mode.prefers_primary_reads()),
    )
}

pub fn oauth2_manager(redis_url: &str) -> Arc<OAuth2Manager> {
    let storage: Arc<dyn BdStorage> = Arc::new(BlockingRedisStorage::new(redis_url));
    let config = BdTokenConfig::builder()
        .storage(storage.clone())
        .storage_key_prefix(brainid_bd_token::session::STORAGE_KEY_PREFIX)
        .timeout(brainid_bd_token::session::SESSION_TIMEOUT_SECONDS)
        .build_config();
    let dao = Arc::new(BdTokenDao::new(storage, Arc::new(config)));
    Arc::new(OAuth2Manager::from_dao(dao))
}

#[derive(Debug, Clone)]
struct BlockingRedisStorage {
    url: String,
}

impl BlockingRedisStorage {
    fn new(url: impl Into<String>) -> Self {
        Self { url: url.into() }
    }

    fn connection(&self) -> StorageResult<redis::Connection> {
        let client = redis::Client::open(self.url.as_str())
            .map_err(|error| StorageError::ConnectionError(error.to_string()))?;
        client
            .get_connection()
            .map_err(|error| StorageError::ConnectionError(error.to_string()))
    }

    fn error(error: impl std::fmt::Display) -> StorageError {
        StorageError::OperationFailed(error.to_string())
    }

    fn list_key(key: &str) -> String {
        format!("list:{key}")
    }
}

#[async_trait]
impl BdStorage for BlockingRedisStorage {
    async fn get(&self, key: &str) -> StorageResult<Option<String>> {
        let mut connection = self.connection()?;
        redis::cmd("GET")
            .arg(key)
            .query(&mut connection)
            .map_err(Self::error)
    }

    async fn set(&self, key: &str, value: &str, ttl: Option<Duration>) -> StorageResult<()> {
        let mut connection = self.connection()?;
        let mut command = redis::cmd("SET");
        command.arg(key).arg(value);
        if let Some(ttl) = ttl {
            command.arg("EX").arg(ttl.as_secs().max(1));
        }
        let _: () = command.query(&mut connection).map_err(Self::error)?;
        Ok(())
    }

    async fn delete(&self, key: &str) -> StorageResult<()> {
        let mut connection = self.connection()?;
        let _: i64 = redis::cmd("DEL")
            .arg(key)
            .query(&mut connection)
            .map_err(Self::error)?;
        Ok(())
    }

    async fn exists(&self, key: &str) -> StorageResult<bool> {
        let mut connection = self.connection()?;
        let count: i64 = redis::cmd("EXISTS")
            .arg(key)
            .query(&mut connection)
            .map_err(Self::error)?;
        Ok(count > 0)
    }

    async fn expire(&self, key: &str, ttl: Duration) -> StorageResult<()> {
        let mut connection = self.connection()?;
        let _: i64 = redis::cmd("EXPIRE")
            .arg(key)
            .arg(ttl.as_secs().max(1))
            .query(&mut connection)
            .map_err(Self::error)?;
        Ok(())
    }

    async fn ttl(&self, key: &str) -> StorageResult<Option<Duration>> {
        let mut connection = self.connection()?;
        let millis: i64 = redis::cmd("PTTL")
            .arg(key)
            .query(&mut connection)
            .map_err(Self::error)?;
        Ok((millis >= 0).then(|| Duration::from_millis(millis as u64)))
    }

    async fn clear(&self) -> StorageResult<()> {
        let mut connection = self.connection()?;
        let pattern = format!("{}oauth2:*", brainid_bd_token::session::STORAGE_KEY_PREFIX);
        let mut cursor: u64 = 0;
        loop {
            let (next, keys): (u64, Vec<String>) = redis::cmd("SCAN")
                .arg(cursor)
                .arg("MATCH")
                .arg(&pattern)
                .arg("COUNT")
                .arg(100)
                .query(&mut connection)
                .map_err(Self::error)?;
            for key in keys {
                let _: i64 = redis::cmd("DEL")
                    .arg(&key)
                    .query(&mut connection)
                    .map_err(Self::error)?;
            }
            if next == 0 {
                break;
            }
            cursor = next;
        }
        Ok(())
    }

    async fn set_if_absent(
        &self,
        key: &str,
        value: &str,
        ttl: Option<Duration>,
    ) -> StorageResult<bool> {
        let mut connection = self.connection()?;
        let mut command = redis::cmd("SET");
        command.arg(key).arg(value).arg("NX");
        if let Some(ttl) = ttl {
            command.arg("EX").arg(ttl.as_secs().max(1));
        }
        let outcome: Option<String> = command.query(&mut connection).map_err(Self::error)?;
        Ok(outcome.is_some())
    }

    async fn get_del(&self, key: &str) -> StorageResult<Option<String>> {
        let mut connection = self.connection()?;
        redis::cmd("GETDEL")
            .arg(key)
            .query(&mut connection)
            .map_err(Self::error)
    }

    async fn compare_and_swap(
        &self,
        key: &str,
        expected: Option<&str>,
        new_value: &str,
        ttl: Option<Duration>,
    ) -> StorageResult<bool> {
        let mut connection = self.connection()?;
        let script = r#"
            local current = redis.call('GET', KEYS[1])
            if current == false then current = '' end
            if current ~= ARGV[1] then return 0 end
            if tonumber(ARGV[3]) > 0 then
                redis.call('SET', KEYS[1], ARGV[2], 'EX', ARGV[3])
            else
                redis.call('SET', KEYS[1], ARGV[2])
            end
            return 1
        "#;
        let swapped: i32 = redis::Script::new(script)
            .key(key)
            .arg(expected.unwrap_or(""))
            .arg(new_value)
            .arg(ttl.map(|value| value.as_secs()).unwrap_or(0))
            .invoke(&mut connection)
            .map_err(Self::error)?;
        Ok(swapped == 1)
    }

    async fn compare_and_delete(&self, key: &str, expected: &str) -> StorageResult<bool> {
        let mut connection = self.connection()?;
        let script = r#"
            local current = redis.call('GET', KEYS[1])
            if current == false then current = '' end
            if current ~= ARGV[1] then return 0 end
            redis.call('DEL', KEYS[1])
            return 1
        "#;
        let deleted: i32 = redis::Script::new(script)
            .key(key)
            .arg(expected)
            .invoke(&mut connection)
            .map_err(Self::error)?;
        Ok(deleted == 1)
    }

    async fn list_push(
        &self,
        key: &str,
        member: &str,
        unique: bool,
        ttl: Option<Duration>,
    ) -> StorageResult<usize> {
        let mut connection = self.connection()?;
        let list_key = Self::list_key(key);
        let script = r#"
            local list_key = KEYS[1]
            local member = ARGV[1]
            local unique = tonumber(ARGV[2])
            local ttl_secs = tonumber(ARGV[3])
            if unique == 1 then
                local items = redis.call('LRANGE', list_key, 0, -1)
                for i, v in ipairs(items) do
                    if v == member then
                        if ttl_secs > 0 then redis.call('EXPIRE', list_key, ttl_secs) end
                        return #items
                    end
                end
            end
            local len = redis.call('RPUSH', list_key, member)
            if ttl_secs > 0 then redis.call('EXPIRE', list_key, ttl_secs) end
            return len
        "#;
        let length: i64 = redis::Script::new(script)
            .key(&list_key)
            .arg(member)
            .arg(if unique { 1 } else { 0 })
            .arg(ttl.map(|value| value.as_secs()).unwrap_or(0))
            .invoke(&mut connection)
            .map_err(Self::error)?;
        Ok(length.max(0) as usize)
    }

    async fn list_remove(&self, key: &str, member: &str) -> StorageResult<bool> {
        let mut connection = self.connection()?;
        let removed: i64 = redis::cmd("LREM")
            .arg(Self::list_key(key))
            .arg(0)
            .arg(member)
            .query(&mut connection)
            .map_err(Self::error)?;
        Ok(removed > 0)
    }

    async fn list_range(
        &self,
        key: &str,
        start: usize,
        limit: Option<usize>,
    ) -> StorageResult<Vec<String>> {
        let mut connection = self.connection()?;
        let stop = match limit {
            Some(limit) => start.saturating_add(limit).saturating_sub(1) as isize,
            None => -1,
        };
        redis::cmd("LRANGE")
            .arg(Self::list_key(key))
            .arg(start as isize)
            .arg(stop)
            .query(&mut connection)
            .map_err(Self::error)
    }

    async fn list_len(&self, key: &str) -> StorageResult<usize> {
        let mut connection = self.connection()?;
        let length: i64 = redis::cmd("LLEN")
            .arg(Self::list_key(key))
            .query(&mut connection)
            .map_err(Self::error)?;
        Ok(length.max(0) as usize)
    }

    async fn scan(&self, pattern: &str, cursor: u64, limit: usize) -> StorageResult<ScanPage> {
        let mut connection = self.connection()?;
        let (next, raw_keys): (u64, Vec<String>) = redis::cmd("SCAN")
            .arg(cursor)
            .arg("MATCH")
            .arg(pattern)
            .arg("COUNT")
            .arg(limit.max(1))
            .query(&mut connection)
            .map_err(Self::error)?;
        let keys = raw_keys
            .into_iter()
            .filter(|key| !key.starts_with("list:"))
            .collect();
        Ok(ScanPage {
            keys,
            next_cursor: next,
        })
    }
}

#[derive(Default)]
struct DesiredRecords {
    access: Vec<(OAuth2TokenInfo, i64)>,
    refresh: Vec<(String, OAuth2RefreshRecord, i64)>,
}

#[derive(Debug, Clone, Copy, Default)]
struct AuthorizationLifetime {
    authorization_code: i64,
    access_token: i64,
    refresh_token: i64,
    id_token: i64,
    document: i64,
}

pub struct BdTokenAuthorizationService {
    inner: Arc<dyn AuthorizationService>,
    manager: Arc<OAuth2Manager>,
    clients: Arc<dyn RegisteredClientRepository>,
    primary_reads: bool,
}

impl BdTokenAuthorizationService {
    pub fn new(
        inner: Arc<dyn AuthorizationService>,
        manager: Arc<OAuth2Manager>,
        clients: Arc<dyn RegisteredClientRepository>,
    ) -> Self {
        Self {
            inner,
            manager,
            clients,
            primary_reads: false,
        }
    }

    pub fn with_primary_reads(mut self, primary_reads: bool) -> Self {
        self.primary_reads = primary_reads;
        self
    }

    fn bd_error(error: impl std::fmt::Display) -> OidcError {
        OidcError::internal(error.to_string())
    }

    fn token_values(authorization: &OAuth2Authorization) -> Vec<String> {
        let mut values = Vec::new();
        if let Some(token) = authorization.access_token() {
            values.push(token.token.token_value.clone());
        }
        if let Some(token) = authorization.refresh_token() {
            values.push(token.token.token_value.clone());
        }
        values.extend(
            authorization
                .previous_refresh_tokens()
                .iter()
                .map(|token| token.token_value.clone()),
        );
        values
    }

    fn with_authentication_factor(
        authorization: &OAuth2Authorization,
    ) -> Result<OAuth2Authorization, OidcError> {
        let Some(authentication) = authorization.principal_authentication()? else {
            return Ok(authorization.clone());
        };
        let enriched = authentication.with_password_factor();
        if enriched == authentication {
            return Ok(authorization.clone());
        }
        let mut updated = authorization.clone();
        updated.set_principal_authentication(&enriched)?;
        Ok(updated)
    }

    fn authorization_lifetime(
        &self,
        authorization: &OAuth2Authorization,
    ) -> Result<AuthorizationLifetime, OidcError> {
        let settings = match self
            .clients
            .find_by_id(&authorization.registered_client_id)?
        {
            Some(client) => client.token_settings,
            None => brainid_protocol_oidc::client::TokenSettings::default(),
        };
        let authorization_code = settings.authorization_code_time_to_live.num_seconds();
        let access_token = settings.access_token_time_to_live.num_seconds();
        let refresh_token = settings.refresh_token_time_to_live.num_seconds();
        let id_token = brainid_protocol_oidc::services::ID_TOKEN_HINT_TTL_SECONDS as i64;
        let document = if authorization.refresh_token().is_some() {
            access_token.max(refresh_token).max(id_token)
        } else {
            access_token.max(id_token)
        };
        Ok(AuthorizationLifetime {
            authorization_code,
            access_token,
            refresh_token,
            id_token,
            document,
        })
    }

    fn oauth2_document_key(id: &str) -> String {
        format!(
            "{}{}{}",
            brainid_bd_token::session::STORAGE_KEY_PREFIX,
            AUTHORIZATION_DOCUMENT_SEGMENT,
            id
        )
    }

    fn oauth2_alias_key(segment: &str, token: &str) -> String {
        format!(
            "{}{}{}",
            brainid_bd_token::session::STORAGE_KEY_PREFIX,
            segment,
            brainid_support::crypto::sha256_hex(token)
        )
    }

    fn duration_from_seconds(seconds: i64) -> Option<Duration> {
        (seconds > 0).then(|| Duration::from_secs(seconds as u64))
    }

    fn authorization_aliases(
        authorization: &OAuth2Authorization,
        lifetime: &AuthorizationLifetime,
    ) -> BTreeMap<String, i64> {
        let mut aliases = BTreeMap::new();
        if let Some(state) = authorization.state()
            && !state.is_empty()
        {
            aliases.insert(
                Self::oauth2_alias_key(AUTHORIZATION_STATE_SEGMENT, state),
                lifetime.authorization_code,
            );
        }
        if let Some(token) = authorization.authorization_code() {
            aliases.insert(
                Self::oauth2_alias_key(AUTHORIZATION_CODE_SEGMENT, &token.token.token_value),
                lifetime.authorization_code,
            );
        }
        if let Some(token) = authorization.access_token() {
            aliases.insert(
                Self::oauth2_alias_key(AUTHORIZATION_ACCESS_SEGMENT, &token.token.token_value),
                lifetime.access_token,
            );
        }
        if let Some(token) = authorization.refresh_token() {
            aliases.insert(
                Self::oauth2_alias_key(AUTHORIZATION_REFRESH_SEGMENT, &token.token.token_value),
                lifetime.refresh_token,
            );
        }
        for token in authorization.previous_refresh_tokens() {
            aliases.insert(
                Self::oauth2_alias_key(AUTHORIZATION_REFRESH_SEGMENT, &token.token_value),
                lifetime.refresh_token,
            );
        }
        if let Some(token) = authorization.id_token() {
            aliases.insert(
                Self::oauth2_alias_key(AUTHORIZATION_ID_TOKEN_SEGMENT, &token.token.token_value),
                lifetime.id_token,
            );
        }
        aliases
    }

    fn authorization_alias_keys(authorization: &OAuth2Authorization) -> BTreeSet<String> {
        Self::authorization_aliases(authorization, &AuthorizationLifetime::default())
            .into_keys()
            .collect()
    }

    fn load_authorization_document(
        &self,
        id: &str,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        let document = futures::executor::block_on(
            self.manager
                .dao()
                .get_object::<OAuth2Authorization>(&Self::oauth2_document_key(id)),
        )
        .map_err(Self::bd_error)?;
        document
            .as_ref()
            .map(Self::with_authentication_factor)
            .transpose()
    }

    fn find_authorization_document_by_token(
        &self,
        token: &str,
        token_type: Option<TokenType>,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        if token.is_empty() {
            return Ok(None);
        }
        let aliases = match token_type {
            Some(TokenType::State) => {
                vec![Self::oauth2_alias_key(AUTHORIZATION_STATE_SEGMENT, token)]
            }
            Some(TokenType::Code) => {
                vec![Self::oauth2_alias_key(AUTHORIZATION_CODE_SEGMENT, token)]
            }
            Some(TokenType::AccessToken) => {
                vec![Self::oauth2_alias_key(AUTHORIZATION_ACCESS_SEGMENT, token)]
            }
            Some(TokenType::RefreshToken) => {
                vec![Self::oauth2_alias_key(AUTHORIZATION_REFRESH_SEGMENT, token)]
            }
            Some(TokenType::IdToken) => {
                vec![Self::oauth2_alias_key(
                    AUTHORIZATION_ID_TOKEN_SEGMENT,
                    token,
                )]
            }
            None => vec![
                Self::oauth2_alias_key(AUTHORIZATION_STATE_SEGMENT, token),
                Self::oauth2_alias_key(AUTHORIZATION_CODE_SEGMENT, token),
                Self::oauth2_alias_key(AUTHORIZATION_ACCESS_SEGMENT, token),
                Self::oauth2_alias_key(AUTHORIZATION_REFRESH_SEGMENT, token),
            ],
        };
        let dao = self.manager.dao();
        for alias in aliases {
            let authorization_id =
                futures::executor::block_on(dao.get_string(&alias)).map_err(Self::bd_error)?;
            let Some(authorization_id) = authorization_id else {
                continue;
            };
            if let Some(document) = self.load_authorization_document(&authorization_id)? {
                return Ok(Some(document));
            }
        }
        Ok(None)
    }

    fn save_authorization_document(
        &self,
        authorization: &OAuth2Authorization,
        previous: Option<&OAuth2Authorization>,
    ) -> Result<(), OidcError> {
        let document = Self::with_authentication_factor(authorization)?;
        let lifetime = self.authorization_lifetime(&document)?;
        let aliases = Self::authorization_aliases(&document, &lifetime);
        let dao = self.manager.dao();
        futures::executor::block_on(dao.set_object(
            &Self::oauth2_document_key(&document.id),
            &document,
            Self::duration_from_seconds(lifetime.document),
        ))
        .map_err(Self::bd_error)?;
        for (alias, ttl_seconds) in &aliases {
            futures::executor::block_on(dao.set_string(
                alias,
                &document.id,
                Self::duration_from_seconds(*ttl_seconds),
            ))
            .map_err(Self::bd_error)?;
        }
        if let Some(previous) = previous {
            let previous = Self::with_authentication_factor(previous)?;
            for alias in Self::authorization_alias_keys(&previous) {
                if !aliases.contains_key(&alias) {
                    futures::executor::block_on(dao.delete(&alias)).map_err(Self::bd_error)?;
                }
            }
        }
        Ok(())
    }

    fn remove_authorization_document(
        &self,
        authorization: &OAuth2Authorization,
        previous: Option<&OAuth2Authorization>,
    ) -> Result<(), OidcError> {
        let mut keys = Self::authorization_alias_keys(authorization);
        keys.insert(Self::oauth2_document_key(&authorization.id));
        if let Some(previous) = previous {
            keys.extend(Self::authorization_alias_keys(previous));
        }
        let dao = self.manager.dao();
        for key in keys {
            futures::executor::block_on(dao.delete(&key)).map_err(Self::bd_error)?;
        }
        Ok(())
    }

    fn delete_token_value(&self, token: &str) -> Result<(), OidcError> {
        if token.is_empty() {
            return Ok(());
        }
        futures::executor::block_on(self.manager.delete_oauth2_access_token(token))
            .map_err(Self::bd_error)?;
        futures::executor::block_on(self.manager.delete_oauth2_refresh_token(token))
            .map_err(Self::bd_error)?;
        Ok(())
    }

    fn find_access_token_primary(
        &self,
        token: &str,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        match futures::executor::block_on(self.manager.verify_access_token(token)) {
            Ok(_) => {
                if let Some(document) =
                    self.find_authorization_document_by_token(token, Some(TokenType::AccessToken))?
                {
                    return Ok(Some(document));
                }
                self.inner
                    .find_by_token(token, Some(TokenType::AccessToken))
            }
            Err(BdTokenError::TokenExpired) => Ok(None),
            Err(BdTokenError::OAuth2AccessTokenNotFound) => {
                if let Some(document) =
                    self.find_authorization_document_by_token(token, Some(TokenType::AccessToken))?
                {
                    return Ok(Some(document));
                }
                self.inner
                    .find_by_token(token, Some(TokenType::AccessToken))
            }
            Err(error) => Err(Self::bd_error(error)),
        }
    }

    fn find_refresh_token_primary(
        &self,
        token: &str,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        if let Some(document) =
            self.find_authorization_document_by_token(token, Some(TokenType::RefreshToken))?
        {
            return Ok(Some(document));
        }
        match futures::executor::block_on(self.manager.load_oauth2_refresh_record(token)) {
            Ok(_) => self
                .inner
                .find_by_token(token, Some(TokenType::RefreshToken)),
            Err(error) => Err(Self::bd_error(error)),
        }
    }

    fn find_typed_token_primary(
        &self,
        token: &str,
        token_type: TokenType,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        if let Some(document) =
            self.find_authorization_document_by_token(token, Some(token_type))?
        {
            return Ok(Some(document));
        }
        self.inner.find_by_token(token, None)
    }

    fn find_unspecified_token_primary(
        &self,
        token: &str,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        match futures::executor::block_on(self.manager.verify_access_token(token)) {
            Ok(_) => {
                if let Some(document) =
                    self.find_authorization_document_by_token(token, Some(TokenType::AccessToken))?
                {
                    return Ok(Some(document));
                }
                return self
                    .inner
                    .find_by_token(token, Some(TokenType::AccessToken));
            }
            Err(BdTokenError::TokenExpired) => return Ok(None),
            Err(BdTokenError::OAuth2AccessTokenNotFound) => {}
            Err(error) => return Err(Self::bd_error(error)),
        }
        match futures::executor::block_on(self.manager.load_oauth2_refresh_record(token)) {
            Ok(Some(_)) => {
                if let Some(document) =
                    self.find_authorization_document_by_token(token, Some(TokenType::RefreshToken))?
                {
                    return Ok(Some(document));
                }
                return self
                    .inner
                    .find_by_token(token, Some(TokenType::RefreshToken));
            }
            Ok(None) => {}
            Err(error) => return Err(Self::bd_error(error)),
        }
        if let Some(document) = self.find_authorization_document_by_token(token, None)? {
            return Ok(Some(document));
        }
        self.inner.find_by_token(token, None)
    }

    fn desired_records(
        &self,
        authorization: &OAuth2Authorization,
        now: DateTime<Utc>,
    ) -> Result<DesiredRecords, OidcError> {
        let client = self
            .clients
            .find_by_id(&authorization.registered_client_id)?;
        let (client_id, access_default, refresh_default) = match client {
            Some(client) => (
                client.client_id,
                client
                    .token_settings
                    .access_token_time_to_live
                    .num_seconds(),
                client
                    .token_settings
                    .refresh_token_time_to_live
                    .num_seconds(),
            ),
            None => (authorization.registered_client_id.clone(), 3600, 2_592_000),
        };
        let subject = authorization.subject()?;
        let mut desired = DesiredRecords::default();
        if let Some(token) = authorization
            .access_token()
            .filter(|token| token.is_active(now))
        {
            let expires_at = token.token.expires_at.unwrap_or_else(|| {
                token.token.issued_at.unwrap_or(now)
                    + ChronoDuration::seconds(access_default.max(1))
            });
            let ttl = (expires_at - now).num_seconds();
            if ttl > 0 {
                desired.access.push((
                    OAuth2TokenInfo {
                        access_token: token.token.token_value.clone(),
                        client_id: client_id.clone(),
                        user_id: subject.clone(),
                        scope: token.token.scopes.iter().cloned().collect(),
                        created_at: token.token.issued_at.unwrap_or(now),
                        expires_at,
                        refresh_token: authorization
                            .refresh_token()
                            .filter(|refresh| refresh.is_active(now))
                            .map(|refresh| refresh.token.token_value.clone()),
                    },
                    ttl,
                ));
            }
        }
        if let Some(token) = authorization
            .refresh_token()
            .filter(|token| token.is_active(now))
        {
            let expires_at = token.token.expires_at.unwrap_or_else(|| {
                token.token.issued_at.unwrap_or(now)
                    + ChronoDuration::seconds(refresh_default.max(1))
            });
            let ttl = (expires_at - now).num_seconds();
            if ttl > 0 {
                desired.refresh.push((
                    token.token.token_value.clone(),
                    OAuth2RefreshRecord {
                        user_id: subject,
                        client_id,
                        scope: authorization.authorized_scopes.iter().cloned().collect(),
                        access_token: authorization
                            .access_token()
                            .map(|access| access.token.token_value.clone())
                            .unwrap_or_default(),
                        created_at: token.token.issued_at.unwrap_or(now),
                    },
                    ttl,
                ));
            }
        }
        Ok(desired)
    }
}

impl AuthorizationService for BdTokenAuthorizationService {
    fn save(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        let previous = self.inner.find_by_id(&authorization.id)?;
        let previous_document = self.load_authorization_document(&authorization.id)?;
        self.inner.save(authorization)?;
        let now = Utc::now();
        let desired = self.desired_records(authorization, now)?;
        let desired_values: BTreeSet<&str> = desired
            .access
            .iter()
            .map(|(info, _)| info.access_token.as_str())
            .chain(desired.refresh.iter().map(|(token, _, _)| token.as_str()))
            .collect();
        if let Some(previous) = previous.as_ref() {
            for token in Self::token_values(previous) {
                if !desired_values.contains(token.as_str()) {
                    self.delete_token_value(&token)?;
                }
            }
        }
        for (info, ttl) in &desired.access {
            futures::executor::block_on(self.manager.store_oauth2_access_token(info, *ttl))
                .map_err(Self::bd_error)?;
        }
        for (token, record, ttl) in &desired.refresh {
            futures::executor::block_on(
                self.manager
                    .store_oauth2_refresh_record(token, record, *ttl),
            )
            .map_err(Self::bd_error)?;
        }
        self.save_authorization_document(authorization, previous_document.as_ref())?;
        Ok(())
    }

    fn remove(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        let previous = self.inner.find_by_id(&authorization.id)?;
        let previous_document = self.load_authorization_document(&authorization.id)?;
        let mut tokens = Self::token_values(authorization);
        if let Some(previous) = previous.as_ref() {
            tokens.extend(Self::token_values(previous));
        }
        tokens.sort();
        tokens.dedup();
        self.inner.remove(authorization)?;
        for token in tokens {
            self.delete_token_value(&token)?;
        }
        self.remove_authorization_document(authorization, previous_document.as_ref())?;
        Ok(())
    }

    fn find_by_id(&self, id: &str) -> Result<Option<OAuth2Authorization>, OidcError> {
        if self.primary_reads
            && let Some(document) = self.load_authorization_document(id)?
        {
            return Ok(Some(document));
        }
        self.inner.find_by_id(id)
    }

    fn find_by_token(
        &self,
        token: &str,
        token_type: Option<TokenType>,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        if self.primary_reads {
            return match token_type {
                Some(TokenType::AccessToken) => self.find_access_token_primary(token),
                Some(TokenType::RefreshToken) => self.find_refresh_token_primary(token),
                None => self.find_unspecified_token_primary(token),
                Some(token_type) => self.find_typed_token_primary(token, token_type),
            };
        }
        self.inner.find_by_token(token, token_type)
    }
}

pub struct BdTokenAuthorizationConsentService {
    inner: Arc<dyn AuthorizationConsentService>,
    manager: Arc<OAuth2Manager>,
    primary_reads: bool,
}

impl BdTokenAuthorizationConsentService {
    pub fn new(inner: Arc<dyn AuthorizationConsentService>, manager: Arc<OAuth2Manager>) -> Self {
        Self {
            inner,
            manager,
            primary_reads: false,
        }
    }

    pub fn with_primary_reads(mut self, primary_reads: bool) -> Self {
        self.primary_reads = primary_reads;
        self
    }

    fn consent_key(registered_client_id: &str, principal_name: &str) -> String {
        let path = format!("{registered_client_id}\n{principal_name}");
        format!(
            "{}oauth2:consent:{}",
            brainid_bd_token::session::STORAGE_KEY_PREFIX,
            brainid_support::crypto::sha256_hex(&path)
        )
    }

    fn bd_error(error: impl std::fmt::Display) -> OidcError {
        OidcError::internal(error.to_string())
    }

    fn stored_consent(
        &self,
        registered_client_id: &str,
        principal_name: &str,
    ) -> Result<Option<OAuth2AuthorizationConsent>, OidcError> {
        futures::executor::block_on(self.manager.dao().get_object::<OAuth2AuthorizationConsent>(
            &Self::consent_key(registered_client_id, principal_name),
        ))
        .map_err(Self::bd_error)
    }
}

impl AuthorizationConsentService for BdTokenAuthorizationConsentService {
    fn save(&self, consent: &OAuth2AuthorizationConsent) -> Result<(), OidcError> {
        self.inner.save(consent)?;
        futures::executor::block_on(self.manager.dao().set_object(
            &Self::consent_key(&consent.registered_client_id, &consent.principal_name),
            consent,
            Some(Duration::from_secs(CONSENT_TIMEOUT_SECONDS)),
        ))
        .map_err(Self::bd_error)
    }

    fn remove(&self, consent: &OAuth2AuthorizationConsent) -> Result<(), OidcError> {
        self.inner.remove(consent)?;
        futures::executor::block_on(self.manager.dao().delete(&Self::consent_key(
            &consent.registered_client_id,
            &consent.principal_name,
        )))
        .map_err(Self::bd_error)
    }

    fn find_by_id(
        &self,
        registered_client_id: &str,
        principal_name: &str,
    ) -> Result<Option<OAuth2AuthorizationConsent>, OidcError> {
        if registered_client_id.is_empty() || principal_name.is_empty() {
            return Ok(None);
        }
        if self.primary_reads
            && let Some(consent) = self.stored_consent(registered_client_id, principal_name)?
        {
            return Ok(Some(consent));
        }
        self.inner.find_by_id(registered_client_id, principal_name)
    }
}

pub fn wrap_consent_service(
    inner: Arc<dyn AuthorizationConsentService>,
) -> Arc<dyn AuthorizationConsentService> {
    let mode = oidc_bdtoken_mode();
    if !mode.mirrors_tokens() {
        return inner;
    }
    let manager = oauth2_manager(&brainid_core::config::redis_url());
    Arc::new(
        BdTokenAuthorizationConsentService::new(inner, manager)
            .with_primary_reads(mode.prefers_primary_reads()),
    )
}

pub struct BdTokenDeviceAuthorizationStore {
    inner: Arc<dyn DeviceAuthorizationStore>,
    manager: Arc<OAuth2Manager>,
    primary_reads: bool,
}

impl BdTokenDeviceAuthorizationStore {
    pub fn new(inner: Arc<dyn DeviceAuthorizationStore>, manager: Arc<OAuth2Manager>) -> Self {
        Self {
            inner,
            manager,
            primary_reads: false,
        }
    }

    pub fn with_primary_reads(mut self, primary_reads: bool) -> Self {
        self.primary_reads = primary_reads;
        self
    }

    fn device_key(device_code: &str) -> String {
        format!(
            "{}{}{}",
            brainid_bd_token::session::STORAGE_KEY_PREFIX,
            DEVICE_AUTHORIZATION_SEGMENT,
            brainid_support::crypto::sha256_hex(device_code)
        )
    }

    fn user_code_key(user_code: &str) -> String {
        format!(
            "{}{}{}",
            brainid_bd_token::session::STORAGE_KEY_PREFIX,
            DEVICE_USER_CODE_SEGMENT,
            brainid_support::crypto::sha256_hex(user_code)
        )
    }

    fn ttl_seconds(authorization: &DeviceAuthorizationState) -> u64 {
        authorization
            .expires_at
            .map(|expires_at| (expires_at - Utc::now()).num_seconds())
            .unwrap_or_default()
            .max(1) as u64
    }

    fn bd_error(error: impl std::fmt::Display) -> BrainIdException {
        BrainIdException::new(error.to_string())
    }

    fn load_document(
        &self,
        device_code: &str,
    ) -> Result<Option<DeviceAuthorizationState>, BrainIdException> {
        futures::executor::block_on(
            self.manager
                .dao()
                .get_object::<DeviceAuthorizationState>(&Self::device_key(device_code)),
        )
        .map_err(Self::bd_error)
    }

    fn delete_document(&self, device_code: &str) -> Result<(), BrainIdException> {
        futures::executor::block_on(self.manager.dao().delete(&Self::device_key(device_code)))
            .map_err(Self::bd_error)
    }
}

impl DeviceAuthorizationStore for BdTokenDeviceAuthorizationStore {
    fn save(
        &self,
        device_code: &str,
        authorization: &DeviceAuthorizationState,
    ) -> Result<(), BrainIdException> {
        self.inner.save(device_code, authorization)?;
        futures::executor::block_on(self.manager.dao().set_object(
            &Self::device_key(device_code),
            authorization,
            Some(Duration::from_secs(Self::ttl_seconds(authorization))),
        ))
        .map_err(Self::bd_error)
    }

    fn find(
        &self,
        device_code: &str,
    ) -> Result<Option<DeviceAuthorizationState>, BrainIdException> {
        if self.primary_reads
            && let Some(document) = self.load_document(device_code)?
        {
            return Ok(Some(document));
        }
        self.inner.find(device_code)
    }

    fn consume(
        &self,
        device_code: &str,
    ) -> Result<Option<DeviceAuthorizationState>, BrainIdException> {
        let document = if self.primary_reads {
            self.load_document(device_code)?
        } else {
            None
        };
        let legacy = self.inner.consume(device_code)?;
        let user_code = document
            .as_ref()
            .or(legacy.as_ref())
            .map(|authorization| authorization.user_code.clone())
            .filter(|user_code| !user_code.is_empty());
        self.delete_document(device_code)?;
        if let Some(user_code) = user_code {
            futures::executor::block_on(
                self.manager.dao().delete(&Self::user_code_key(&user_code)),
            )
            .map_err(Self::bd_error)?;
        }
        Ok(document.or(legacy))
    }

    fn bind_user_code(&self, user_code: &str, device_code: &str) -> Result<(), BrainIdException> {
        self.inner.bind_user_code(user_code, device_code)?;
        let Some(authorization) = self.find(device_code)? else {
            return Ok(());
        };
        futures::executor::block_on(self.manager.dao().set_string(
            &Self::user_code_key(user_code),
            device_code,
            Some(Duration::from_secs(Self::ttl_seconds(&authorization))),
        ))
        .map_err(Self::bd_error)
    }

    fn find_device_code_by_user_code(
        &self,
        user_code: &str,
    ) -> Result<Option<String>, BrainIdException> {
        if self.primary_reads {
            let device_code = futures::executor::block_on(
                self.manager
                    .dao()
                    .get_string(&Self::user_code_key(user_code)),
            )
            .map_err(Self::bd_error)?;
            if let Some(device_code) = device_code {
                return Ok(Some(device_code));
            }
        }
        self.inner.find_device_code_by_user_code(user_code)
    }
}

pub fn wrap_device_authorization_store(
    inner: Arc<dyn DeviceAuthorizationStore>,
) -> Arc<dyn DeviceAuthorizationStore> {
    let mode = oidc_bdtoken_mode();
    if !mode.mirrors_tokens() {
        return inner;
    }
    let manager = oauth2_manager(&brainid_core::config::redis_url());
    Arc::new(
        BdTokenDeviceAuthorizationStore::new(inner, manager)
            .with_primary_reads(mode.prefers_primary_reads()),
    )
}

#[cfg(test)]
mod tests {
    use super::*;
    use bd_token_storage_memory::MemoryStorage;
    use brainid_protocol_oidc::client::{
        InMemoryRegisteredClientRepository, RegisteredClient, TokenSettings,
    };
    use brainid_protocol_oidc::services::InMemoryAuthorizationService;
    use brainid_protocol_oidc::token::{OAuth2AccessToken, OAuth2RefreshToken};

    fn client_repository() -> Arc<dyn RegisteredClientRepository> {
        let client = RegisteredClient::builder()
            .id("reg-uc")
            .client_id("uc")
            .client_name("UC")
            .token_settings(TokenSettings {
                access_token_time_to_live: ChronoDuration::minutes(10),
                refresh_token_time_to_live: ChronoDuration::hours(8),
                ..Default::default()
            })
            .build();
        Arc::new(InMemoryRegisteredClientRepository::with_clients([client]))
    }

    fn authorization(
        id: &str,
        access_token: &str,
        refresh_token: &str,
        now: DateTime<Utc>,
    ) -> OAuth2Authorization {
        let scopes = BTreeSet::from(["openid".to_string()]);
        OAuth2Authorization::new("reg-uc", "alice", "authorization_code", scopes.clone())
            .with_id(id)
            .with_access_token(OAuth2AccessToken::bearer(
                access_token,
                Some(now),
                Some(now + ChronoDuration::minutes(10)),
                scopes,
            ))
            .with_refresh_token(OAuth2RefreshToken::new(
                refresh_token,
                Some(now),
                Some(now + ChronoDuration::hours(8)),
            ))
    }

    #[test]
    fn shadow_adapter_mirrors_active_tokens_removes_rotated_ones_and_cleans_up() {
        let inner = Arc::new(InMemoryAuthorizationService::new());
        let manager = Arc::new(OAuth2Manager::new(Arc::new(MemoryStorage::new())));
        let service =
            BdTokenAuthorizationService::new(inner.clone(), manager.clone(), client_repository());
        let now = Utc::now();
        let original = authorization("auth-1", "access-1", "refresh-1", now);
        service.save(&original).expect("save original");
        assert!(inner.find_by_id("auth-1").expect("inner find").is_some());
        let info = futures::executor::block_on(manager.verify_access_token("access-1"))
            .expect("access mirrored");
        assert_eq!(info.client_id, "uc");
        assert_eq!(info.user_id, "alice");
        assert_eq!(info.scope, vec!["openid".to_string()]);
        assert_eq!(info.refresh_token.as_deref(), Some("refresh-1"));
        assert!(
            futures::executor::block_on(manager.load_oauth2_refresh_record("refresh-1"))
                .expect("load refresh")
                .is_some()
        );

        let mut rotated = original.clone();
        rotated
            .tokens
            .access_token
            .as_mut()
            .expect("access")
            .invalidate();
        rotated
            .tokens
            .refresh_token
            .as_mut()
            .expect("refresh")
            .invalidate();
        rotated.tokens.access_token = Some(brainid_protocol_oidc::token::AuthorizationToken::new(
            OAuth2AccessToken::bearer(
                "access-2",
                Some(now),
                Some(now + ChronoDuration::minutes(10)),
                BTreeSet::from(["openid".to_string()]),
            ),
        ));
        rotated.tokens.refresh_token = Some(brainid_protocol_oidc::token::AuthorizationToken::new(
            OAuth2RefreshToken::new("refresh-2", Some(now), Some(now + ChronoDuration::hours(8))),
        ));
        service.save(&rotated).expect("save rotated");
        assert!(futures::executor::block_on(manager.verify_access_token("access-1")).is_err());
        assert!(
            futures::executor::block_on(manager.load_oauth2_refresh_record("refresh-1"))
                .expect("load old refresh")
                .is_none()
        );
        assert!(futures::executor::block_on(manager.verify_access_token("access-2")).is_ok());
        assert!(
            futures::executor::block_on(manager.load_oauth2_refresh_record("refresh-2"))
                .expect("load new refresh")
                .is_some()
        );

        service.remove(&rotated).expect("remove authorization");
        assert!(
            inner
                .find_by_id("auth-1")
                .expect("inner find gone")
                .is_none()
        );
        assert!(futures::executor::block_on(manager.verify_access_token("access-2")).is_err());
        assert!(
            futures::executor::block_on(manager.load_oauth2_refresh_record("refresh-2"))
                .expect("load removed refresh")
                .is_none()
        );
    }

    #[test]
    fn bd_token_document_store_serves_primary_reads_and_cleans_rotated_aliases() {
        let inner = Arc::new(InMemoryAuthorizationService::new());
        let manager = Arc::new(OAuth2Manager::new(Arc::new(MemoryStorage::new())));
        let service =
            BdTokenAuthorizationService::new(inner.clone(), manager.clone(), client_repository());
        let now = Utc::now();
        let original = authorization("auth-document", "access-document", "refresh-document", now)
            .with_attribute("state", "state-document")
            .with_authorization_code(brainid_protocol_oidc::token::OAuth2AuthorizationCode::new(
                "code-document",
                Some(now),
                Some(now + ChronoDuration::minutes(5)),
            ));
        service.save(&original).expect("save document");
        assert_eq!(
            service
                .load_authorization_document("auth-document")
                .expect("load document")
                .expect("document stored")
                .id,
            "auth-document"
        );

        let primary = BdTokenAuthorizationService::new(
            Arc::new(InMemoryAuthorizationService::new()),
            manager.clone(),
            client_repository(),
        )
        .with_primary_reads(true);
        assert_eq!(
            primary
                .find_by_id("auth-document")
                .expect("find by id")
                .expect("document by id")
                .id,
            "auth-document"
        );
        for (token, token_type) in [
            ("state-document", TokenType::State),
            ("code-document", TokenType::Code),
            ("access-document", TokenType::AccessToken),
            ("refresh-document", TokenType::RefreshToken),
        ] {
            let found = primary
                .find_by_token(token, Some(token_type))
                .expect("primary find")
                .expect("document alias found");
            assert_eq!(found.id, "auth-document");
        }

        let mut rotated = original.clone();
        rotated.set_attribute("state", "state-document-2");
        rotated.tokens.refresh_token = Some(brainid_protocol_oidc::token::AuthorizationToken::new(
            OAuth2RefreshToken::new(
                "refresh-document-2",
                Some(now),
                Some(now + ChronoDuration::hours(8)),
            ),
        ));
        service.save(&rotated).expect("save rotated document");
        assert!(
            primary
                .find_by_token("state-document", Some(TokenType::State))
                .expect("old state lookup")
                .is_none()
        );
        assert!(
            primary
                .find_by_token("refresh-document", Some(TokenType::RefreshToken))
                .expect("old refresh lookup")
                .is_none()
        );
        assert_eq!(
            primary
                .find_by_token("state-document-2", Some(TokenType::State))
                .expect("new state lookup")
                .expect("new state")
                .id,
            "auth-document"
        );

        service.remove(&rotated).expect("remove document");
        assert!(
            service
                .load_authorization_document("auth-document")
                .expect("load removed")
                .is_none()
        );
        assert!(
            primary
                .find_by_id("auth-document")
                .expect("removed id lookup")
                .is_none()
        );
        assert!(
            primary
                .find_by_token("state-document-2", Some(TokenType::State))
                .expect("removed state lookup")
                .is_none()
        );
    }

    #[test]
    fn blocking_redis_storage_adapter_persists_active_tokens_in_redis() {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return;
        };
        let manager = oauth2_manager(&url);
        let inner = Arc::new(InMemoryAuthorizationService::new());
        let service = BdTokenAuthorizationService::new(inner, manager.clone(), client_repository());
        let suffix = uuid::Uuid::new_v4().simple().to_string();
        let auth_id = format!("bdtoken-oidc-auth-{suffix}");
        let access = format!("bdtoken-oidc-access-{suffix}");
        let refresh = format!("bdtoken-oidc-refresh-{suffix}");
        let now = Utc::now();
        let authorization = authorization(&auth_id, &access, &refresh, now);
        service
            .save(&authorization)
            .expect("save through blocking redis");
        assert_eq!(
            service
                .load_authorization_document(&auth_id)
                .expect("load authorization document")
                .expect("document stored in redis")
                .id,
            auth_id
        );
        let info = futures::executor::block_on(manager.verify_access_token(&access))
            .expect("access token stored in redis");
        assert_eq!(info.client_id, "uc");
        assert!(
            futures::executor::block_on(manager.load_oauth2_refresh_record(&refresh))
                .expect("refresh record stored in redis")
                .is_some()
        );
        let mut connection = redis::Client::open(url)
            .expect("redis url")
            .get_connection()
            .expect("redis connection");
        let ttl: i64 = redis::cmd("PTTL")
            .arg(format!(
                "{}oauth2:token:{access}",
                brainid_bd_token::session::STORAGE_KEY_PREFIX
            ))
            .query(&mut connection)
            .expect("token record ttl");
        assert!(ttl > 0);
        let document_ttl: i64 = redis::cmd("PTTL")
            .arg(format!(
                "{}oauth2:authorization:{auth_id}",
                brainid_bd_token::session::STORAGE_KEY_PREFIX
            ))
            .query(&mut connection)
            .expect("authorization document ttl");
        assert!(document_ttl > 0);
        service
            .remove(&authorization)
            .expect("cleanup redis records");
        assert!(futures::executor::block_on(manager.verify_access_token(&access)).is_err());
        assert!(
            futures::executor::block_on(manager.load_oauth2_refresh_record(&refresh))
                .expect("refresh gone")
                .is_none()
        );
        assert!(
            service
                .load_authorization_document(&auth_id)
                .expect("load removed document")
                .is_none()
        );
    }

    #[test]
    fn bd_token_consent_store_mirrors_and_serves_primary_reads() {
        use brainid_protocol_oidc::services::{
            InMemoryAuthorizationConsentService, OAuth2AuthorizationConsent,
        };
        let inner = Arc::new(InMemoryAuthorizationConsentService::new());
        let manager = Arc::new(OAuth2Manager::new(Arc::new(MemoryStorage::new())));
        let service = BdTokenAuthorizationConsentService::new(inner.clone(), manager.clone());
        let consent =
            OAuth2AuthorizationConsent::new("reg-uc", "alice").with_scopes(["openid", "profile"]);
        service.save(&consent).expect("save consent");
        assert!(
            inner
                .find_by_id("reg-uc", "alice")
                .expect("legacy consent")
                .is_some()
        );

        let primary = BdTokenAuthorizationConsentService::new(
            Arc::new(InMemoryAuthorizationConsentService::new()),
            manager.clone(),
        )
        .with_primary_reads(true);
        let found = primary
            .find_by_id("reg-uc", "alice")
            .expect("primary consent lookup")
            .expect("bd-token consent found");
        assert!(found.has_scope("openid"));
        assert!(found.has_scope("profile"));
        let key = BdTokenAuthorizationConsentService::consent_key("reg-uc", "alice");
        let ttl = futures::executor::block_on(manager.dao().ttl(&key)).expect("consent ttl lookup");
        assert!(ttl.is_some());

        let legacy = OAuth2AuthorizationConsent::new("reg-uc", "bob").with_scopes(["openid"]);
        inner.save(&legacy).expect("legacy-only consent");
        let primary_with_legacy =
            BdTokenAuthorizationConsentService::new(inner.clone(), manager.clone())
                .with_primary_reads(true);
        assert!(
            primary_with_legacy
                .find_by_id("reg-uc", "bob")
                .expect("legacy fallback")
                .is_some()
        );

        service.remove(&consent).expect("remove consent");
        assert!(
            inner
                .find_by_id("reg-uc", "alice")
                .expect("legacy consent gone")
                .is_none()
        );
        assert!(
            primary
                .find_by_id("reg-uc", "alice")
                .expect("primary consent gone")
                .is_none()
        );
    }

    #[test]
    fn bd_token_device_store_mirrors_codes_and_primary_consumes_once() {
        let inner = Arc::new(crate::oidc_device::MemoryDeviceAuthorizationStore::default());
        let manager = Arc::new(OAuth2Manager::new(Arc::new(MemoryStorage::new())));
        let service = BdTokenDeviceAuthorizationStore::new(inner.clone(), manager.clone());
        let state = DeviceAuthorizationState {
            registered_client_id: "reg-uc".to_string(),
            requested_scopes: BTreeSet::from(["openid".to_string()]),
            user_code: "ABCD-EFGH".to_string(),
            expires_at: Some(Utc::now() + ChronoDuration::minutes(5)),
            ..DeviceAuthorizationState::default()
        };
        service.save("device-doc", &state).expect("save device");
        service
            .bind_user_code("ABCD-EFGH", "device-doc")
            .expect("bind user code");
        assert!(inner.find("device-doc").expect("legacy find").is_some());

        let primary = BdTokenDeviceAuthorizationStore::new(
            Arc::new(crate::oidc_device::MemoryDeviceAuthorizationStore::default()),
            manager.clone(),
        )
        .with_primary_reads(true);
        assert_eq!(
            primary
                .find("device-doc")
                .expect("primary find")
                .expect("document")
                .user_code,
            "ABCD-EFGH"
        );
        assert_eq!(
            primary
                .find_device_code_by_user_code("ABCD-EFGH")
                .expect("primary user code")
                .as_deref(),
            Some("device-doc")
        );
        let ttl = futures::executor::block_on(
            manager
                .dao()
                .ttl(&BdTokenDeviceAuthorizationStore::device_key("device-doc")),
        )
        .expect("ttl lookup");
        assert!(ttl.is_some());
        let consumed = primary
            .consume("device-doc")
            .expect("consume")
            .expect("consumed document");
        assert_eq!(consumed.user_code, "ABCD-EFGH");
        assert!(
            primary
                .find("device-doc")
                .expect("find after consume")
                .is_none()
        );
        assert!(
            primary
                .consume("device-doc")
                .expect("consume again")
                .is_none()
        );

        let legacy = Arc::new(crate::oidc_device::MemoryDeviceAuthorizationStore::default());
        legacy.save("legacy-device", &state).expect("legacy save");
        legacy
            .bind_user_code("ABCD-EFGH", "legacy-device")
            .expect("legacy bind");
        let primary_with_legacy =
            BdTokenDeviceAuthorizationStore::new(legacy, manager.clone()).with_primary_reads(true);
        assert_eq!(
            primary_with_legacy
                .find("legacy-device")
                .expect("fallback find")
                .expect("legacy state")
                .user_code,
            "ABCD-EFGH"
        );
        assert_eq!(
            primary_with_legacy
                .find_device_code_by_user_code("ABCD-EFGH")
                .expect("fallback user code")
                .as_deref(),
            Some("legacy-device")
        );
    }

    #[test]
    fn oidc_bdtoken_mode_parses_primary_and_falls_back_to_legacy() {
        assert_eq!(OidcBdTokenMode::from_value(None), OidcBdTokenMode::Legacy);
        assert_eq!(
            OidcBdTokenMode::from_value(Some("legacy")),
            OidcBdTokenMode::Legacy
        );
        assert_eq!(
            OidcBdTokenMode::from_value(Some(" Shadow ")),
            OidcBdTokenMode::Shadow
        );
        assert_eq!(
            OidcBdTokenMode::from_value(Some("PRIMARY")),
            OidcBdTokenMode::Primary
        );
        assert_eq!(
            OidcBdTokenMode::from_value(Some("unknown")),
            OidcBdTokenMode::Legacy
        );
    }

    #[test]
    fn primary_reads_use_bd_token_records_and_keep_legacy_fallback() {
        let inner = Arc::new(InMemoryAuthorizationService::new());
        let manager = Arc::new(OAuth2Manager::new(Arc::new(MemoryStorage::new())));
        let writer =
            BdTokenAuthorizationService::new(inner.clone(), manager.clone(), client_repository());
        let now = Utc::now();
        let mirrored = authorization("auth-primary", "access-primary", "refresh-primary", now);
        writer.save(&mirrored).expect("mirror original");
        let primary =
            BdTokenAuthorizationService::new(inner.clone(), manager.clone(), client_repository())
                .with_primary_reads(true);

        for (token, token_type) in [
            ("access-primary", Some(TokenType::AccessToken)),
            ("refresh-primary", Some(TokenType::RefreshToken)),
            ("access-primary", None),
            ("refresh-primary", None),
        ] {
            let found = primary
                .find_by_token(token, token_type)
                .expect("primary token lookup")
                .expect("primary token found");
            assert_eq!(found.id, "auth-primary");
        }

        let legacy = authorization("auth-legacy", "access-legacy", "refresh-legacy", now);
        inner.save(&legacy).expect("legacy-only save");
        assert_eq!(
            primary
                .find_by_token("access-legacy", Some(TokenType::AccessToken))
                .expect("legacy access lookup")
                .expect("legacy access found")
                .id,
            "auth-legacy"
        );
        assert_eq!(
            primary
                .find_by_token("refresh-legacy", Some(TokenType::RefreshToken))
                .expect("legacy refresh lookup")
                .expect("legacy refresh found")
                .id,
            "auth-legacy"
        );
    }

    #[test]
    fn primary_reads_reject_expired_bd_token_record_without_legacy_read() {
        let inner = Arc::new(InMemoryAuthorizationService::new());
        let manager = Arc::new(OAuth2Manager::new(Arc::new(MemoryStorage::new())));
        let writer =
            BdTokenAuthorizationService::new(inner.clone(), manager.clone(), client_repository());
        let now = Utc::now();
        writer
            .save(&authorization(
                "auth-expired",
                "access-expired-record",
                "refresh-expired-record",
                now,
            ))
            .expect("mirror original");
        let mut info =
            futures::executor::block_on(manager.verify_access_token("access-expired-record"))
                .expect("mirrored access record");
        info.expires_at = now - ChronoDuration::seconds(5);
        futures::executor::block_on(manager.store_oauth2_access_token(&info, 60))
            .expect("overwrite record as expired");
        let primary =
            BdTokenAuthorizationService::new(inner.clone(), manager.clone(), client_repository())
                .with_primary_reads(true);

        assert!(
            primary
                .find_by_token("access-expired-record", Some(TokenType::AccessToken))
                .expect("primary expired lookup")
                .is_none()
        );
        assert!(
            futures::executor::block_on(manager.verify_access_token("access-expired-record"))
                .is_err()
        );
        assert!(
            writer
                .find_by_token("access-expired-record", Some(TokenType::AccessToken))
                .expect("legacy lookup still reads the document")
                .is_some()
        );
    }

    #[test]
    fn primary_reads_fall_back_to_legacy_for_retired_refresh_tokens() {
        let inner = Arc::new(InMemoryAuthorizationService::new());
        let manager = Arc::new(OAuth2Manager::new(Arc::new(MemoryStorage::new())));
        let writer =
            BdTokenAuthorizationService::new(inner.clone(), manager.clone(), client_repository());
        let now = Utc::now();
        let original = authorization("auth-retired", "access-retired", "refresh-old", now);
        writer.save(&original).expect("mirror original");
        let retired = original.refresh_token().expect("refresh").token.clone();
        let mut rotated = original.clone();
        rotated.tokens.refresh_token = Some(brainid_protocol_oidc::token::AuthorizationToken::new(
            OAuth2RefreshToken::new(
                "refresh-new",
                Some(now),
                Some(now + ChronoDuration::hours(8)),
            ),
        ));
        rotated.tokens.previous_refresh_tokens.push(retired);
        writer.save(&rotated).expect("save rotated");
        assert!(
            futures::executor::block_on(manager.load_oauth2_refresh_record("refresh-old"))
                .expect("retired record removed")
                .is_none()
        );
        let primary =
            BdTokenAuthorizationService::new(inner.clone(), manager.clone(), client_repository())
                .with_primary_reads(true);
        let found = primary
            .find_by_token("refresh-old", Some(TokenType::RefreshToken))
            .expect("retired refresh lookup")
            .expect("retired refresh falls back to legacy");
        assert!(found.matches_retired_refresh_token("refresh-old"));
    }
}
