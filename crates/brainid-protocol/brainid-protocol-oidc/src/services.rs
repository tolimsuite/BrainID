use std::collections::{BTreeMap, BTreeSet};
use std::sync::Arc;

use chrono::Duration;
use parking_lot::RwLock;
use serde::{Deserialize, Serialize};

use crate::authorization::OAuth2Authorization;
use crate::client::{ApplicationScope, RegisteredClientRepository};
use crate::constants::OIDC_PROTOCOL_CACHE_PREFIX;
use crate::error::OidcError;
use crate::token::TokenType;

pub const ID_TOKEN_HINT_TTL_SECONDS: u64 = 7 * 24 * 60 * 60;
pub const CONSENT_TIMEOUT_SECONDS: u64 = 10 * 60;

pub fn generate_key(raw_key: &str) -> String {
    brainid_support::crypto::sha256_hex(raw_key)
}

pub trait KeyValueStore: Send + Sync {
    fn get(&self, key: &str) -> Result<Option<String>, String>;

    fn take(&self, key: &str) -> Result<Option<String>, String>;

    fn set_ex(&self, key: &str, value: &str, ttl_seconds: u64) -> Result<(), String>;

    fn delete(&self, keys: &[String]) -> Result<(), String>;

    fn set_members(&self, key: &str) -> Result<BTreeSet<String>, String>;

    fn set_add(&self, key: &str, members: &[String]) -> Result<(), String>;

    fn set_remove(&self, key: &str, members: &[String]) -> Result<(), String>;

    fn expire(&self, key: &str, ttl_seconds: u64) -> Result<(), String>;
}

#[derive(Debug, Default)]
pub struct MemoryKeyValueStore {
    values: RwLock<BTreeMap<String, (String, u64)>>,
    sets: RwLock<BTreeMap<String, BTreeSet<String>>>,
    set_ttls: RwLock<BTreeMap<String, u64>>,
}

impl MemoryKeyValueStore {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn contains_key(&self, key: &str) -> bool {
        self.values.read().contains_key(key) || self.sets.read().contains_key(key)
    }

    pub fn ttl_seconds(&self, key: &str) -> Option<u64> {
        if let Some((_, ttl)) = self.values.read().get(key) {
            return Some(*ttl);
        }
        self.set_ttls.read().get(key).copied()
    }

    pub fn stored_value(&self, key: &str) -> Option<String> {
        self.values.read().get(key).map(|(value, _)| value.clone())
    }

    pub fn stored_members(&self, key: &str) -> BTreeSet<String> {
        self.sets.read().get(key).cloned().unwrap_or_default()
    }
}

impl KeyValueStore for MemoryKeyValueStore {
    fn get(&self, key: &str) -> Result<Option<String>, String> {
        Ok(self.values.read().get(key).map(|(value, _)| value.clone()))
    }

    fn take(&self, key: &str) -> Result<Option<String>, String> {
        Ok(self.values.write().remove(key).map(|(value, _)| value))
    }

    fn set_ex(&self, key: &str, value: &str, ttl_seconds: u64) -> Result<(), String> {
        self.values
            .write()
            .insert(key.to_string(), (value.to_string(), ttl_seconds));
        Ok(())
    }

    fn delete(&self, keys: &[String]) -> Result<(), String> {
        for key in keys {
            self.values.write().remove(key);
            self.sets.write().remove(key);
            self.set_ttls.write().remove(key);
        }
        Ok(())
    }

    fn set_members(&self, key: &str) -> Result<BTreeSet<String>, String> {
        Ok(self.sets.read().get(key).cloned().unwrap_or_default())
    }

    fn set_add(&self, key: &str, members: &[String]) -> Result<(), String> {
        let mut sets = self.sets.write();
        let entry = sets.entry(key.to_string()).or_default();
        for member in members {
            entry.insert(member.clone());
        }
        Ok(())
    }

    fn set_remove(&self, key: &str, members: &[String]) -> Result<(), String> {
        let mut sets = self.sets.write();
        if let Some(entry) = sets.get_mut(key) {
            for member in members {
                entry.remove(member);
            }
            if entry.is_empty() {
                sets.remove(key);
            }
        }
        Ok(())
    }

    fn expire(&self, key: &str, ttl_seconds: u64) -> Result<(), String> {
        if let Some((_, ttl)) = self.values.write().get_mut(key) {
            *ttl = ttl_seconds;
        } else if self.sets.read().contains_key(key) {
            self.set_ttls.write().insert(key.to_string(), ttl_seconds);
        }
        Ok(())
    }
}

pub trait AuthorizationService: Send + Sync {
    fn save(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError>;

    fn remove(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError>;

    fn find_by_id(&self, id: &str) -> Result<Option<OAuth2Authorization>, OidcError>;

    fn find_by_token(
        &self,
        token: &str,
        token_type: Option<TokenType>,
    ) -> Result<Option<OAuth2Authorization>, OidcError>;
}

#[derive(Default)]
pub struct InMemoryAuthorizationService {
    authorizations: RwLock<BTreeMap<String, OAuth2Authorization>>,
}

impl InMemoryAuthorizationService {
    pub fn new() -> Self {
        Self::default()
    }
}

impl AuthorizationService for InMemoryAuthorizationService {
    fn save(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        self.authorizations
            .write()
            .insert(authorization.id.clone(), authorization.clone());
        Ok(())
    }

    fn remove(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        self.authorizations.write().remove(&authorization.id);
        Ok(())
    }

    fn find_by_id(&self, id: &str) -> Result<Option<OAuth2Authorization>, OidcError> {
        Ok(self.authorizations.read().get(id).cloned())
    }

    fn find_by_token(
        &self,
        token: &str,
        token_type: Option<TokenType>,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        if token.is_empty() {
            return Ok(None);
        }
        Ok(self
            .authorizations
            .read()
            .values()
            .find(|authorization| authorization.matches_token(token, token_type))
            .cloned())
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OAuth2AuthorizationConsent {
    pub registered_client_id: String,
    pub principal_name: String,
    pub scopes: BTreeSet<String>,
}

impl OAuth2AuthorizationConsent {
    pub fn new(registered_client_id: impl Into<String>, principal_name: impl Into<String>) -> Self {
        Self {
            registered_client_id: registered_client_id.into(),
            principal_name: principal_name.into(),
            scopes: BTreeSet::new(),
        }
    }

    pub fn with_scopes(mut self, scopes: impl IntoIterator<Item = impl Into<String>>) -> Self {
        self.scopes = scopes.into_iter().map(Into::into).collect();
        self
    }

    pub fn add_scope(&mut self, scope: impl Into<String>) {
        self.scopes.insert(scope.into());
    }

    pub fn has_scope(&self, scope: &str) -> bool {
        self.scopes.contains(scope)
    }
}

pub trait AuthorizationConsentService: Send + Sync {
    fn save(&self, consent: &OAuth2AuthorizationConsent) -> Result<(), OidcError>;

    fn remove(&self, consent: &OAuth2AuthorizationConsent) -> Result<(), OidcError>;

    fn find_by_id(
        &self,
        registered_client_id: &str,
        principal_name: &str,
    ) -> Result<Option<OAuth2AuthorizationConsent>, OidcError>;
}

#[derive(Default)]
pub struct InMemoryAuthorizationConsentService {
    consents: RwLock<BTreeMap<(String, String), OAuth2AuthorizationConsent>>,
}

impl InMemoryAuthorizationConsentService {
    pub fn new() -> Self {
        Self::default()
    }
}

impl AuthorizationConsentService for InMemoryAuthorizationConsentService {
    fn save(&self, consent: &OAuth2AuthorizationConsent) -> Result<(), OidcError> {
        self.consents.write().insert(
            (
                consent.registered_client_id.clone(),
                consent.principal_name.clone(),
            ),
            consent.clone(),
        );
        Ok(())
    }

    fn remove(&self, consent: &OAuth2AuthorizationConsent) -> Result<(), OidcError> {
        self.consents.write().remove(&(
            consent.registered_client_id.clone(),
            consent.principal_name.clone(),
        ));
        Ok(())
    }

    fn find_by_id(
        &self,
        registered_client_id: &str,
        principal_name: &str,
    ) -> Result<Option<OAuth2AuthorizationConsent>, OidcError> {
        Ok(self
            .consents
            .read()
            .get(&(registered_client_id.to_string(), principal_name.to_string()))
            .cloned())
    }
}

pub struct RedisAuthorizationService {
    store: Arc<dyn KeyValueStore>,
    client_repository: Arc<dyn RegisteredClientRepository>,
    prefix: String,
}

impl RedisAuthorizationService {
    pub fn new(
        store: Arc<dyn KeyValueStore>,
        client_repository: Arc<dyn RegisteredClientRepository>,
    ) -> Self {
        Self {
            store,
            client_repository,
            prefix: OIDC_PROTOCOL_CACHE_PREFIX.to_string(),
        }
    }

    pub fn with_prefix(mut self, prefix: impl Into<String>) -> Self {
        self.prefix = prefix.into();
        self
    }

    pub fn prefix(&self) -> &str {
        &self.prefix
    }

    pub fn id_key(&self, authorization_id: &str) -> String {
        format!("{}id_to_authorization:{authorization_id}", self.prefix)
    }

    pub fn state_key(&self, state: &str) -> String {
        format!(
            "{}{}",
            self.token_key_prefix("state_to_authorization:"),
            generate_key(state)
        )
    }

    pub fn code_key(&self, code: &str) -> String {
        format!(
            "{}{}",
            self.token_key_prefix("code_to_authorization:"),
            generate_key(code)
        )
    }

    pub fn access_token_key(&self, token: &str) -> String {
        format!(
            "{}{}",
            self.token_key_prefix("access_to_authorization:"),
            generate_key(token)
        )
    }

    pub fn refresh_token_key(&self, token: &str) -> String {
        format!(
            "{}{}",
            self.token_key_prefix("refresh_to_authorization:"),
            generate_key(token)
        )
    }

    pub fn id_token_key(&self, token: &str) -> String {
        format!(
            "{}{}",
            self.token_key_prefix("uid_to_authorizations:"),
            generate_key(token)
        )
    }

    pub fn correlations_key(&self, authorization_id: &str) -> String {
        format!("{}id_to_correlations:{authorization_id}", self.prefix)
    }

    pub fn client_authorization_ids_key(&self, client_id: &str) -> String {
        format!("{}cid_to_authorizations:{client_id}", self.prefix)
    }

    fn token_key_prefix(&self, segment: &str) -> String {
        format!("{}{}", self.prefix, segment)
    }

    fn storage_error(error: String) -> OidcError {
        OidcError::internal(error)
    }

    fn serialize(authorization: &OAuth2Authorization) -> Result<String, OidcError> {
        serde_json::to_string(authorization).map_err(|error| OidcError::internal(error.to_string()))
    }

    fn deserialize(payload: &str) -> Result<OAuth2Authorization, OidcError> {
        match serde_json::from_str::<OAuth2Authorization>(payload) {
            Ok(authorization) => Ok(authorization),
            Err(error) => {
                let value = serde_json::from_str::<serde_json::Value>(payload)
                    .map_err(|_| OidcError::internal(error.to_string()))?;
                crate::legacy_authorization::from_java_authorization(&value)
                    .ok_or_else(|| OidcError::internal(error.to_string()))
            }
        }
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

    fn find_by_alias(&self, key: &str) -> Result<Option<OAuth2Authorization>, OidcError> {
        let Some(authorization_id) = self.store.get(key).map_err(Self::storage_error)? else {
            return Ok(None);
        };
        self.find_by_id(&authorization_id)
    }
}

impl AuthorizationService for RedisAuthorizationService {
    fn save(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        let authorization = Self::with_authentication_factor(authorization)?;
        let registered_client = self
            .client_repository
            .find_by_id(&authorization.registered_client_id)?
            .ok_or_else(|| {
                OidcError::internal(format!(
                    "registered client not found: {}",
                    authorization.registered_client_id
                ))
            })?;
        let token_settings = &registered_client.token_settings;
        let code_ttl = token_settings.authorization_code_time_to_live;
        let access_token_ttl = token_settings.access_token_time_to_live;
        let refresh_token_ttl = token_settings.refresh_token_time_to_live;
        let id_token_ttl = Duration::seconds(ID_TOKEN_HINT_TTL_SECONDS as i64);
        let max = if authorization.refresh_token().is_none() {
            access_token_ttl.max(id_token_ttl)
        } else {
            access_token_ttl.max(refresh_token_ttl).max(id_token_ttl)
        };
        let max_seconds = max.num_seconds().max(0) as u64;
        let authorization_id = authorization.id.as_str();
        let id_key = self.id_key(authorization_id);
        let cid_key = self.client_authorization_ids_key(&authorization.registered_client_id);
        let correlations_key = self.correlations_key(authorization_id);
        let previous_correlations = self
            .store
            .set_members(&correlations_key)
            .map_err(Self::storage_error)?;
        let payload = Self::serialize(&authorization)?;
        self.store
            .set_ex(&id_key, &payload, max_seconds)
            .map_err(Self::storage_error)?;
        self.store
            .set_add(&cid_key, &[authorization_id.to_string()])
            .map_err(Self::storage_error)?;
        self.store
            .expire(&cid_key, max_seconds)
            .map_err(Self::storage_error)?;
        let mut correlation_values = BTreeSet::new();
        if let Some(state) = authorization
            .attributes
            .get(crate::authorization::STATE_ATTRIBUTE)
            .and_then(serde_json::Value::as_str)
        {
            let key = self.state_key(state);
            self.store
                .set_ex(&key, authorization_id, code_ttl.num_seconds().max(0) as u64)
                .map_err(Self::storage_error)?;
            correlation_values.insert(key);
        }
        if let Some(token) = authorization.authorization_code() {
            let key = self.code_key(&token.token.token_value);
            self.store
                .set_ex(&key, authorization_id, code_ttl.num_seconds().max(0) as u64)
                .map_err(Self::storage_error)?;
            correlation_values.insert(key);
        }
        if let Some(token) = authorization.access_token() {
            let key = self.access_token_key(&token.token.token_value);
            self.store
                .set_ex(
                    &key,
                    authorization_id,
                    access_token_ttl.num_seconds().max(0) as u64,
                )
                .map_err(Self::storage_error)?;
            correlation_values.insert(key);
        }
        if let Some(token) = authorization.refresh_token() {
            let key = self.refresh_token_key(&token.token.token_value);
            self.store
                .set_ex(
                    &key,
                    authorization_id,
                    refresh_token_ttl.num_seconds().max(0) as u64,
                )
                .map_err(Self::storage_error)?;
            correlation_values.insert(key);
        }
        for retired in authorization.previous_refresh_tokens() {
            let key = self.refresh_token_key(&retired.token_value);
            self.store
                .set_ex(
                    &key,
                    authorization_id,
                    refresh_token_ttl.num_seconds().max(0) as u64,
                )
                .map_err(Self::storage_error)?;
            correlation_values.insert(key);
        }
        if let Some(token) = authorization.id_token() {
            let key = self.id_token_key(&token.token.token_value);
            self.store
                .set_ex(&key, authorization_id, ID_TOKEN_HINT_TTL_SECONDS)
                .map_err(Self::storage_error)?;
            correlation_values.insert(key);
        }
        if !correlation_values.is_empty() {
            let members: Vec<String> = correlation_values.iter().cloned().collect();
            self.store
                .set_add(&correlations_key, &members)
                .map_err(Self::storage_error)?;
            self.store
                .expire(&correlations_key, max_seconds)
                .map_err(Self::storage_error)?;
        }
        let stale: Vec<String> = previous_correlations
            .difference(&correlation_values)
            .cloned()
            .collect();
        if !stale.is_empty() {
            self.store
                .set_remove(&correlations_key, &stale)
                .map_err(Self::storage_error)?;
            self.store.delete(&stale).map_err(Self::storage_error)?;
        }
        if correlation_values.is_empty() {
            self.store
                .delete(&[correlations_key])
                .map_err(Self::storage_error)?;
        }
        Ok(())
    }

    fn remove(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        let correlations_key = self.correlations_key(&authorization.id);
        let mut keys = vec![self.id_key(&authorization.id), correlations_key.clone()];
        let correlations = self
            .store
            .set_members(&correlations_key)
            .map_err(Self::storage_error)?;
        keys.extend(correlations);
        self.store.delete(&keys).map_err(Self::storage_error)?;
        self.store
            .set_remove(
                &self.client_authorization_ids_key(&authorization.registered_client_id),
                std::slice::from_ref(&authorization.id),
            )
            .map_err(Self::storage_error)?;
        Ok(())
    }

    fn find_by_id(&self, id: &str) -> Result<Option<OAuth2Authorization>, OidcError> {
        let Some(payload) = self
            .store
            .get(&self.id_key(id))
            .map_err(Self::storage_error)?
        else {
            return Ok(None);
        };
        match Self::deserialize(&payload) {
            Ok(authorization) => Ok(Some(Self::with_authentication_factor(&authorization)?)),
            Err(error) if crate::legacy_authorization::is_legacy_payload(&payload) => {
                let _ = error;
                Ok(None)
            }
            Err(error) => Err(error),
        }
    }

    fn find_by_token(
        &self,
        token: &str,
        token_type: Option<TokenType>,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        if token.is_empty() {
            return Ok(None);
        }
        match token_type {
            None => {
                for key in [
                    self.state_key(token),
                    self.code_key(token),
                    self.access_token_key(token),
                    self.refresh_token_key(token),
                ] {
                    if let Some(found) = self.find_by_alias(&key)? {
                        return Ok(Some(found));
                    }
                    if self.store.get(&key).map_err(Self::storage_error)?.is_some() {
                        return Ok(None);
                    }
                }
                Ok(None)
            }
            Some(TokenType::State) => self.find_by_alias(&self.state_key(token)),
            Some(TokenType::Code) => self.find_by_alias(&self.code_key(token)),
            Some(TokenType::AccessToken) => self.find_by_alias(&self.access_token_key(token)),
            Some(TokenType::RefreshToken) => self.find_by_alias(&self.refresh_token_key(token)),
            Some(TokenType::IdToken) => self.find_by_alias(&self.id_token_key(token)),
        }
    }
}

pub struct RedisAuthorizationConsentService {
    store: Arc<dyn KeyValueStore>,
}

impl RedisAuthorizationConsentService {
    pub fn new(store: Arc<dyn KeyValueStore>) -> Self {
        Self { store }
    }

    pub fn key(registered_client_id: &str, principal_name: &str) -> String {
        format!("token:consent:{registered_client_id}:{principal_name}")
    }

    fn serialize(consent: &OAuth2AuthorizationConsent) -> Result<String, OidcError> {
        serde_json::to_string(consent).map_err(|error| OidcError::internal(error.to_string()))
    }

    fn deserialize(payload: &str) -> Result<OAuth2AuthorizationConsent, OidcError> {
        serde_json::from_str(payload).map_err(|error| OidcError::internal(error.to_string()))
    }
}

impl AuthorizationConsentService for RedisAuthorizationConsentService {
    fn save(&self, consent: &OAuth2AuthorizationConsent) -> Result<(), OidcError> {
        let payload = Self::serialize(consent)?;
        self.store
            .set_ex(
                &Self::key(&consent.registered_client_id, &consent.principal_name),
                &payload,
                CONSENT_TIMEOUT_SECONDS,
            )
            .map_err(OidcError::internal)
    }

    fn remove(&self, consent: &OAuth2AuthorizationConsent) -> Result<(), OidcError> {
        self.store
            .delete(&[Self::key(
                &consent.registered_client_id,
                &consent.principal_name,
            )])
            .map_err(OidcError::internal)
    }

    fn find_by_id(
        &self,
        registered_client_id: &str,
        principal_name: &str,
    ) -> Result<Option<OAuth2AuthorizationConsent>, OidcError> {
        if registered_client_id.is_empty() || principal_name.is_empty() {
            return Ok(None);
        }
        let Some(payload) = self
            .store
            .get(&Self::key(registered_client_id, principal_name))
            .map_err(OidcError::internal)?
        else {
            return Ok(None);
        };
        Ok(Some(Self::deserialize(&payload)?))
    }
}

pub struct ScopedAuthorizationService {
    inner: Arc<dyn AuthorizationService>,
    scope: Arc<dyn ApplicationScope>,
}

impl ScopedAuthorizationService {
    pub fn new(inner: Arc<dyn AuthorizationService>, scope: Arc<dyn ApplicationScope>) -> Self {
        Self { inner, scope }
    }

    fn matches_scope(&self, authorization: &OAuth2Authorization) -> bool {
        authorization.registered_client_id == self.scope.app_id()
    }
}

impl AuthorizationService for ScopedAuthorizationService {
    fn save(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        if self.matches_scope(authorization) {
            self.inner.save(authorization)
        } else {
            Ok(())
        }
    }

    fn remove(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        if self.matches_scope(authorization) {
            self.inner.remove(authorization)
        } else {
            Ok(())
        }
    }

    fn find_by_id(&self, id: &str) -> Result<Option<OAuth2Authorization>, OidcError> {
        Ok(self
            .inner
            .find_by_id(id)?
            .filter(|authorization| self.matches_scope(authorization)))
    }

    fn find_by_token(
        &self,
        token: &str,
        token_type: Option<TokenType>,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        Ok(self
            .inner
            .find_by_token(token, token_type)?
            .filter(|authorization| self.matches_scope(authorization)))
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::client::{
        InMemoryRegisteredClientRepository, OidcClientConfig, registered_client_from_config,
    };
    use crate::principal::{AuthenticationDetails, PrincipalAuthentication, UserPrincipal};
    use crate::token::{
        OAuth2AccessToken, OAuth2AuthorizationCode, OAuth2RefreshToken, OidcIdToken,
    };
    use chrono::{DateTime, Utc};

    fn registered_client_repository() -> Arc<dyn RegisteredClientRepository> {
        let config = OidcClientConfig {
            app_id: "registered-client-id".into(),
            app_name: "App".into(),
            client_id: "client-id".into(),
            client_secret: "secret".into(),
            client_auth_methods: vec!["none".into()],
            auth_grant_types: vec!["authorization_code".into()],
            grant_scopes: vec!["openid".into()],
            ..Default::default()
        };
        Arc::new(InMemoryRegisteredClientRepository::with_clients([
            registered_client_from_config(&config),
        ]))
    }

    fn instant(text: &str) -> DateTime<Utc> {
        DateTime::parse_from_rfc3339(text)
            .unwrap()
            .with_timezone(&Utc)
    }

    fn authorization() -> OAuth2Authorization {
        let issued_at = instant("2026-01-01T00:00:00Z");
        OAuth2Authorization::new(
            "registered-client-id",
            "alice",
            "authorization_code",
            BTreeSet::from(["openid".into()]),
        )
        .with_id("authorization-id")
        .with_attribute("state", "state-value")
        .with_authorization_code(OAuth2AuthorizationCode::new(
            "code-value",
            Some(issued_at),
            Some(issued_at + Duration::seconds(300)),
        ))
        .with_access_token(OAuth2AccessToken::bearer(
            "access-token",
            Some(issued_at),
            Some(issued_at + Duration::seconds(300)),
            BTreeSet::from(["openid".into()]),
        ))
    }

    fn service(store: Arc<MemoryKeyValueStore>) -> RedisAuthorizationService {
        RedisAuthorizationService::new(store, registered_client_repository())
    }

    #[test]
    fn redis_save_round_trips_through_find_by_id_and_token_indexes() {
        let store = Arc::new(MemoryKeyValueStore::new());
        let service = service(store.clone());
        let authorization = authorization();
        service.save(&authorization).unwrap();
        let restored = service.find_by_id("authorization-id").unwrap().unwrap();
        assert_eq!(restored.id, "authorization-id");
        assert_eq!(restored.registered_client_id, "registered-client-id");
        assert_eq!(restored.principal_name, "alice");
        assert_eq!(restored.state(), Some("state-value"));
        assert_eq!(
            restored.authorization_code().unwrap().token.token_value,
            "code-value"
        );
        assert_eq!(
            restored.access_token().unwrap().token.token_value,
            "access-token"
        );
        assert_eq!(
            service
                .find_by_token("state-value", Some(TokenType::State))
                .unwrap()
                .unwrap()
                .id,
            "authorization-id"
        );
        assert_eq!(
            service
                .find_by_token("code-value", Some(TokenType::Code))
                .unwrap()
                .unwrap()
                .id,
            "authorization-id"
        );
        assert_eq!(
            service
                .find_by_token("access-token", Some(TokenType::AccessToken))
                .unwrap()
                .unwrap()
                .id,
            "authorization-id"
        );
        assert_eq!(
            service
                .find_by_token("code-value", None)
                .unwrap()
                .unwrap()
                .id,
            "authorization-id"
        );
    }

    #[test]
    fn redis_save_stores_hashed_correlation_keys_and_expected_ttls() {
        let store = Arc::new(MemoryKeyValueStore::new());
        let service = service(store.clone());
        let authorization = authorization();
        service.save(&authorization).unwrap();
        let state_key = service.state_key("state-value");
        let code_key = service.code_key("code-value");
        let access_key = service.access_token_key("access-token");
        let id_key = service.id_key("authorization-id");
        assert!(state_key.contains(&generate_key("state-value")));
        assert!(!state_key.contains("state-value"));
        assert!(store.contains_key(&state_key));
        assert!(store.contains_key(&code_key));
        assert!(store.contains_key(&access_key));
        assert!(!store.stored_value(&id_key).unwrap().is_empty());
        assert_eq!(
            store
                .stored_members(&service.correlations_key("authorization-id"))
                .len(),
            3
        );
        assert_eq!(
            store.stored_members(&service.client_authorization_ids_key("registered-client-id")),
            BTreeSet::from(["authorization-id".to_string()])
        );
        assert_eq!(store.ttl_seconds(&id_key), Some(ID_TOKEN_HINT_TTL_SECONDS));
        assert_eq!(store.ttl_seconds(&state_key), Some(300));
        assert_eq!(store.ttl_seconds(&code_key), Some(300));
        assert_eq!(store.ttl_seconds(&access_key), Some(300));
    }

    #[test]
    fn redis_save_retains_id_token_logout_hint_for_seven_days() {
        let store = Arc::new(MemoryKeyValueStore::new());
        let service = service(store.clone());
        let issued_at = instant("2026-01-01T00:00:00Z");
        let authorization = authorization().with_id_token(OidcIdToken::new(
            "id-token",
            Some(issued_at),
            Some(issued_at + Duration::seconds(300)),
            BTreeMap::from([("sub".into(), serde_json::Value::String("alice".into()))]),
        ));
        service.save(&authorization).unwrap();
        assert_eq!(
            store.ttl_seconds(&service.id_token_key("id-token")),
            Some(ID_TOKEN_HINT_TTL_SECONDS)
        );
        assert_eq!(
            store.ttl_seconds(&service.id_key("authorization-id")),
            Some(ID_TOKEN_HINT_TTL_SECONDS)
        );
        let restored = service
            .find_by_token("id-token", Some(TokenType::IdToken))
            .unwrap()
            .unwrap();
        assert_eq!(restored.id_token().unwrap().token.token_value, "id-token");
    }

    #[test]
    fn redis_save_backfills_password_factor_for_legacy_authentication() {
        let store = Arc::new(MemoryKeyValueStore::new());
        let service = service(store);
        let authentication_time = instant("2026-01-01T08:00:00Z");
        let authentication =
            PrincipalAuthentication::authenticated(UserPrincipal::new("user-1", "alice"))
                .with_details(AuthenticationDetails {
                    remote_address: Some("127.0.0.1".into()),
                    session_id: Some("session-id".into()),
                    authentication_time: Some(authentication_time),
                });
        let legacy = authorization()
            .with_attribute("principal", serde_json::to_value(&authentication).unwrap())
            .with_attribute(
                crate::authorization::STATE_ATTRIBUTE,
                serde_json::json!("legacy-state"),
            );
        service.save(&legacy).unwrap();
        let restored = service.find_by_id("authorization-id").unwrap().unwrap();
        let restored_auth = restored.principal_authentication().unwrap().unwrap();
        assert_eq!(restored_auth.authorities.len(), 1);
        assert_eq!(restored_auth.authorities[0].authority, "FACTOR_PASSWORD");
        assert_eq!(
            restored_auth.authorities[0].issued_at,
            Some(authentication_time)
        );
    }

    #[test]
    fn redis_find_by_id_backfills_password_factor_for_stored_legacy_authorization() {
        let store = Arc::new(MemoryKeyValueStore::new());
        let service = service(store.clone());
        let authentication =
            PrincipalAuthentication::authenticated(UserPrincipal::new("user-1", "alice"))
                .with_details(AuthenticationDetails {
                    authentication_time: Some(instant("2026-01-01T08:00:00Z")),
                    ..Default::default()
                });
        let legacy = authorization()
            .with_attribute("principal", serde_json::to_value(&authentication).unwrap());
        store
            .set_ex(
                &service.id_key("authorization-id"),
                &serde_json::to_string(&legacy).unwrap(),
                300,
            )
            .unwrap();
        let restored = service.find_by_id("authorization-id").unwrap().unwrap();
        let restored_auth = restored.principal_authentication().unwrap().unwrap();
        assert_eq!(restored_auth.authorities[0].authority, "FACTOR_PASSWORD");
    }

    #[test]
    fn redis_remove_deletes_state_and_correlations() {
        let store = Arc::new(MemoryKeyValueStore::new());
        let service = service(store.clone());
        let authorization = authorization();
        service.save(&authorization).unwrap();
        service.remove(&authorization).unwrap();
        assert!(!store.contains_key(&service.id_key("authorization-id")));
        assert!(!store.contains_key(&service.correlations_key("authorization-id")));
        assert!(!store.contains_key(&service.state_key("state-value")));
        assert!(!store.contains_key(&service.code_key("code-value")));
        assert!(
            store
                .stored_members(&service.client_authorization_ids_key("registered-client-id"))
                .is_empty()
        );
    }

    #[test]
    fn redis_save_keeps_retired_refresh_token_alias_for_replay_detection() {
        let store = Arc::new(MemoryKeyValueStore::new());
        let service = service(store.clone());
        let issued_at = instant("2026-01-01T00:00:00Z");
        let old_refresh = OAuth2RefreshToken::new(
            "old-refresh-token",
            Some(issued_at),
            Some(issued_at + Duration::seconds(3600)),
        );
        let authorization = authorization().with_refresh_token(old_refresh);
        service.save(&authorization).unwrap();
        let old_key = service.refresh_token_key("old-refresh-token");
        assert!(store.contains_key(&old_key));
        let rotated = authorization
            .clone()
            .with_attribute("state", "state-value")
            .with_refresh_token(OAuth2RefreshToken::new(
                "new-refresh-token",
                Some(issued_at),
                Some(issued_at + Duration::seconds(3600)),
            ));
        let mut rotated = rotated;
        rotated
            .tokens
            .previous_refresh_tokens
            .push(OAuth2RefreshToken::new(
                "old-refresh-token",
                Some(issued_at),
                Some(issued_at + Duration::seconds(3600)),
            ));
        rotated.tokens.refresh_token = Some(crate::token::AuthorizationToken::new(
            OAuth2RefreshToken::new(
                "new-refresh-token",
                Some(issued_at),
                Some(issued_at + Duration::seconds(3600)),
            ),
        ));
        service.save(&rotated).unwrap();
        assert!(store.contains_key(&old_key));
        let retired = service
            .find_by_token("old-refresh-token", Some(TokenType::RefreshToken))
            .unwrap()
            .unwrap();
        assert_eq!(retired.id, "authorization-id");
        let new_key = service.refresh_token_key("new-refresh-token");
        assert!(store.contains_key(&new_key));
        let members = store.stored_members(&service.correlations_key("authorization-id"));
        assert!(members.contains(&old_key));
        assert!(members.contains(&new_key));
    }

    #[test]
    fn in_memory_authorization_and_consent_services_preserve_objects() {
        let service = InMemoryAuthorizationService::new();
        let authorization = authorization();
        service.save(&authorization).unwrap();
        assert_eq!(
            service.find_by_id("authorization-id").unwrap(),
            Some(authorization.clone())
        );
        assert_eq!(
            service
                .find_by_token("state-value", Some(TokenType::State))
                .unwrap()
                .unwrap()
                .id,
            "authorization-id"
        );
        service.remove(&authorization).unwrap();
        assert!(service.find_by_id("authorization-id").unwrap().is_none());
        let consents = InMemoryAuthorizationConsentService::new();
        let consent =
            OAuth2AuthorizationConsent::new("client", "alice").with_scopes(["openid", "profile"]);
        consents.save(&consent).unwrap();
        assert_eq!(
            consents.find_by_id("client", "alice").unwrap(),
            Some(consent.clone())
        );
        consents.remove(&consent).unwrap();
        assert!(consents.find_by_id("client", "alice").unwrap().is_none());
    }

    #[test]
    fn redis_consent_service_uses_legacy_key_and_ten_minute_ttl() {
        let store = Arc::new(MemoryKeyValueStore::new());
        let service = RedisAuthorizationConsentService::new(store.clone());
        let consent = OAuth2AuthorizationConsent::new("client-id", "alice").with_scopes(["openid"]);
        service.save(&consent).unwrap();
        let key = RedisAuthorizationConsentService::key("client-id", "alice");
        assert_eq!(key, "token:consent:client-id:alice");
        assert_eq!(store.ttl_seconds(&key), Some(CONSENT_TIMEOUT_SECONDS));
        assert_eq!(
            service.find_by_id("client-id", "alice").unwrap(),
            Some(consent.clone())
        );
        service.remove(&consent).unwrap();
        assert!(service.find_by_id("client-id", "alice").unwrap().is_none());
    }

    struct FixedScope;

    impl ApplicationScope for FixedScope {
        fn app_id(&self) -> String {
            "registered-client-id".into()
        }

        fn client_id(&self) -> String {
            "client-id".into()
        }

        fn oidc_config(&self) -> Option<OidcClientConfig> {
            None
        }
    }

    #[test]
    fn scoped_authorization_service_filters_other_registered_clients() {
        let inner = Arc::new(InMemoryAuthorizationService::new());
        let service = ScopedAuthorizationService::new(inner, Arc::new(FixedScope));
        let mut foreign = authorization();
        foreign.registered_client_id = "other-client".into();
        service.save(&foreign).unwrap();
        assert!(service.find_by_id("authorization-id").unwrap().is_none());
        let own = authorization();
        service.save(&own).unwrap();
        assert!(service.find_by_id("authorization-id").unwrap().is_some());
        assert!(service.find_by_token("code-value", None).unwrap().is_some());
        service.remove(&own).unwrap();
        assert!(service.find_by_id("authorization-id").unwrap().is_none());
    }

    fn legacy_java_authorization_json() -> String {
        r#"
{
  "@class": "org.springframework.security.oauth2.server.authorization.OAuth2Authorization",
  "attributes": {
    "org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest": {
      "additionalParameters": {"nonce": "nonce-value", "code_challenge": "challenge", "code_challenge_method": "S256"},
      "attributes": {},
      "authorizationGrantType": {"@class": "org.springframework.security.oauth2.core.AuthorizationGrantType", "value": "authorization_code"},
      "authorizationRequestUri": "https://sso.example.com/oauth2/authorize?response_type=code&client_id=client-id",
      "authorizationUri": "https://sso.example.com/oauth2/authorize",
      "clientId": "client-id",
      "redirectUri": "https://app.example.com/callback",
      "responseType": {"value": "code"},
      "scopes": ["openid", "profile"],
      "state": "state-value"
    },
    "java.security.Principal": {
      "authenticated": true,
      "authorities": [{"@class": "org.springframework.security.core.authority.FactorGrantedAuthority", "authority": "FACTOR_PASSWORD", "issuedAt": "2026-01-01T00:00:00Z"}],
      "credentials": null,
      "details": {"@class": "cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails", "authenticationTime": "2026-01-01 08:00:00", "remoteAddress": "127.0.0.1", "sessionId": "session-id"},
      "name": "alice",
      "principal": {"@class": "cn.tolim.brainid.support.security.userdetails.UserDetails", "id": "user-1", "username": "alice", "email": "alice@example.com", "emailVerified": true, "phone": "13800000000", "phoneVerified": true, "nickName": "Alice", "avatar": "https://avatar", "userType": {"type": "user", "name": "User"}, "updateTime": "2026-01-01T00:00:00"}
    },
    "state": "state-value"
  },
  "authorizationGrantType": {"@class": "org.springframework.security.oauth2.core.AuthorizationGrantType", "value": "authorization_code"},
  "authorizedScopes": ["openid", "profile"],
  "id": "authorization-id",
  "principalName": "alice",
  "registeredClientId": "registered-client-id",
  "tokens": {
    "org.springframework.security.oauth2.core.OAuth2AccessToken": {
      "@class": "org.springframework.security.oauth2.server.authorization.OAuth2Authorization$Token",
      "token": {"tokenType": {"@class": "org.springframework.security.oauth2.core.OAuth2AccessToken$TokenType", "value": "Bearer"}, "tokenValue": "access-token", "issuedAt": "2026-01-01T00:00:00Z", "expiresAt": "2026-01-01T00:05:00Z", "scopes": ["openid", "profile"]},
      "metadata": {"metadata.token.invalidated": false, "metadata.token.claims": {"sub": "user-1", "scope": "openid profile"}}
    },
    "org.springframework.security.oauth2.core.OAuth2RefreshToken": {
      "@class": "org.springframework.security.oauth2.server.authorization.OAuth2Authorization$Token",
      "token": {"tokenValue": "refresh-token", "issuedAt": "2026-01-01T00:00:00Z", "expiresAt": "2026-01-01T01:00:00Z"},
      "metadata": {"metadata.token.invalidated": false}
    },
    "org.springframework.security.oauth2.core.oidc.OidcIdToken": {
      "@class": "org.springframework.security.oauth2.server.authorization.OAuth2Authorization$Token",
      "token": {"tokenValue": "id-token", "issuedAt": "2026-01-01T00:00:00Z", "expiresAt": "2026-01-01T00:30:00Z", "claims": {"sub": "user-1", "preferred_username": "alice"}},
      "metadata": {"metadata.token.invalidated": false}
    },
    "org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationCode": {
      "@class": "org.springframework.security.oauth2.server.authorization.OAuth2Authorization$Token",
      "token": {"tokenValue": "code-value", "issuedAt": "2026-01-01T00:00:00Z", "expiresAt": "2026-01-01T00:05:00Z"},
      "metadata": {"metadata.token.invalidated": false}
    }
  }
}
"#
        .to_string()
    }

    #[test]
    fn redis_reads_java_0_1_7_authorization_json() {
        let store = Arc::new(MemoryKeyValueStore::new());
        let service = service(store.clone());
        store
            .set_ex(
                &service.id_key("authorization-id"),
                &legacy_java_authorization_json(),
                300,
            )
            .unwrap();
        store
            .set_ex(&service.state_key("state-value"), "authorization-id", 300)
            .unwrap();
        store
            .set_ex(
                &service.access_token_key("access-token"),
                "authorization-id",
                300,
            )
            .unwrap();
        let restored = service.find_by_id("authorization-id").unwrap().unwrap();
        assert_eq!(restored.principal_name, "alice");
        assert_eq!(restored.authorization_grant_type, "authorization_code");
        assert_eq!(
            restored.authorized_scopes,
            BTreeSet::from(["openid".to_string(), "profile".to_string()])
        );
        assert_eq!(restored.state(), Some("state-value"));
        assert_eq!(
            restored.access_token().unwrap().token.token_value,
            "access-token"
        );
        assert_eq!(restored.access_token().unwrap().token.token_type, "Bearer");
        assert_eq!(
            restored.access_token().unwrap().claims().unwrap()["sub"],
            "user-1"
        );
        assert_eq!(
            restored.refresh_token().unwrap().token.token_value,
            "refresh-token"
        );
        assert_eq!(restored.id_token().unwrap().token.claims["sub"], "user-1");
        let request = restored.authorization_request().unwrap().unwrap();
        assert_eq!(request.client_id, "client-id");
        assert_eq!(request.state.as_deref(), Some("state-value"));
        assert_eq!(request.additional_parameters["code_challenge"], "challenge");
        let authentication = restored.principal_authentication().unwrap().unwrap();
        assert_eq!(authentication.principal.id, "user-1");
        assert_eq!(authentication.principal.username, "alice");
        assert_eq!(
            authentication.principal.email.as_deref(),
            Some("alice@example.com")
        );
        assert_eq!(authentication.principal.nick_name.as_deref(), Some("Alice"));
        assert_eq!(authentication.principal.user_type.as_deref(), Some("user"));
        assert_eq!(authentication.authorities.len(), 1);
        assert_eq!(authentication.authorities[0].authority, "FACTOR_PASSWORD");
        assert_eq!(
            authentication.authorities[0].issued_at,
            Some(instant("2026-01-01T00:00:00Z"))
        );
        assert_eq!(
            authentication
                .details
                .as_ref()
                .unwrap()
                .session_id
                .as_deref(),
            Some("session-id")
        );
        assert_eq!(
            service
                .find_by_token("access-token", Some(TokenType::AccessToken))
                .unwrap()
                .unwrap()
                .id,
            "authorization-id"
        );
        assert_eq!(
            service
                .find_by_token("state-value", Some(TokenType::State))
                .unwrap()
                .unwrap()
                .id,
            "authorization-id"
        );
    }

    #[test]
    fn unconvertible_legacy_authorization_is_not_found_instead_of_error() {
        let store = Arc::new(MemoryKeyValueStore::new());
        let service = service(store.clone());
        store
            .set_ex(
                &service.id_key("authorization-id"),
                r#"{"@class":"org.springframework.security.oauth2.server.authorization.OAuth2Authorization","id":123,"tokens":{}}"#,
                300,
            )
            .unwrap();
        assert!(service.find_by_id("authorization-id").unwrap().is_none());
        store
            .set_ex(
                &service.access_token_key("access-token"),
                "authorization-id",
                300,
            )
            .unwrap();
        assert!(
            service
                .find_by_token("access-token", Some(TokenType::AccessToken))
                .unwrap()
                .is_none()
        );
    }
}
