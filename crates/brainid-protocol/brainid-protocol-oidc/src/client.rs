use std::collections::{BTreeMap, BTreeSet};
use std::sync::Arc;

use brainid_communal::entity::app::row::AppOidcConfigRow;
use brainid_support::i18n::Messages;
use chrono::{DateTime, Duration, Utc};
use parking_lot::RwLock;

use crate::constants::{ACCESS_TOKEN_FORMAT_SELF_CONTAINED, ID_TOKEN_SIGNING_ALGORITHM};
use crate::error::OidcError;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ClientSettings {
    pub require_authorization_consent: bool,
    pub require_proof_key: bool,
    pub token_endpoint_authentication_signing_algorithm: Option<String>,
    pub back_channel_logout_uri: Option<String>,
}

impl Default for ClientSettings {
    fn default() -> Self {
        Self {
            require_authorization_consent: false,
            require_proof_key: true,
            token_endpoint_authentication_signing_algorithm: None,
            back_channel_logout_uri: None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TokenSettings {
    pub authorization_code_time_to_live: Duration,
    pub access_token_time_to_live: Duration,
    pub device_code_time_to_live: Duration,
    pub refresh_token_time_to_live: Duration,
    pub id_token_signature_algorithm: String,
    pub access_token_format: String,
    pub reuse_refresh_tokens: bool,
}

impl Default for TokenSettings {
    fn default() -> Self {
        Self {
            authorization_code_time_to_live: Duration::minutes(5),
            access_token_time_to_live: Duration::minutes(5),
            device_code_time_to_live: Duration::minutes(5),
            refresh_token_time_to_live: Duration::minutes(60),
            id_token_signature_algorithm: ID_TOKEN_SIGNING_ALGORITHM.to_string(),
            access_token_format: ACCESS_TOKEN_FORMAT_SELF_CONTAINED.to_string(),
            reuse_refresh_tokens: false,
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct RegisteredClient {
    pub id: String,
    pub client_id: String,
    pub client_secret: Option<String>,
    pub client_name: String,
    pub code: String,
    pub client_id_issued_at: Option<DateTime<Utc>>,
    pub client_secret_expires_at: Option<DateTime<Utc>>,
    pub client_authentication_methods: BTreeSet<String>,
    pub authorization_grant_types: BTreeSet<String>,
    pub redirect_uris: BTreeSet<String>,
    pub post_logout_redirect_uris: BTreeSet<String>,
    pub scopes: BTreeSet<String>,
    pub client_settings: ClientSettings,
    pub token_settings: TokenSettings,
}

impl RegisteredClient {
    pub fn builder() -> RegisteredClientBuilder {
        RegisteredClientBuilder::default()
    }

    pub fn has_authentication_method(&self, method: &str) -> bool {
        self.client_authentication_methods.contains(method)
    }

    pub fn has_grant_type(&self, grant_type: &str) -> bool {
        self.authorization_grant_types.contains(grant_type)
    }

    pub fn has_scope(&self, scope: &str) -> bool {
        self.scopes.contains(scope)
    }

    pub fn back_channel_logout_uri(&self) -> Option<&str> {
        self.client_settings.back_channel_logout_uri.as_deref()
    }
}

impl brainid_protocol_core::registered_client::RegisteredClient for RegisteredClient {
    fn id(&self) -> &str {
        &self.id
    }

    fn code(&self) -> &str {
        &self.code
    }

    fn client_id(&self) -> &str {
        &self.client_id
    }

    fn client_name(&self) -> &str {
        &self.client_name
    }

    fn client_id_issued_at(&self) -> Option<DateTime<Utc>> {
        self.client_id_issued_at
    }

    fn client_secret(&self) -> Option<&str> {
        self.client_secret.as_deref()
    }

    fn client_secret_expires_at(&self) -> Option<DateTime<Utc>> {
        self.client_secret_expires_at
    }
}

#[derive(Debug, Clone, Default)]
pub struct RegisteredClientBuilder {
    registered_client: RegisteredClient,
    client_settings_set: bool,
    token_settings_set: bool,
}

impl RegisteredClientBuilder {
    pub fn id(mut self, id: impl Into<String>) -> Self {
        self.registered_client.id = id.into();
        self
    }

    pub fn client_id(mut self, client_id: impl Into<String>) -> Self {
        self.registered_client.client_id = client_id.into();
        self
    }

    pub fn client_name(mut self, client_name: impl Into<String>) -> Self {
        self.registered_client.client_name = client_name.into();
        self
    }

    pub fn client_secret(mut self, client_secret: impl Into<String>) -> Self {
        self.registered_client.client_secret = Some(client_secret.into());
        self
    }

    pub fn client_authentication_method(mut self, method: impl Into<String>) -> Self {
        self.registered_client
            .client_authentication_methods
            .insert(method.into());
        self
    }

    pub fn authorization_grant_type(mut self, grant_type: impl Into<String>) -> Self {
        self.registered_client
            .authorization_grant_types
            .insert(grant_type.into());
        self
    }

    pub fn redirect_uri(mut self, redirect_uri: impl Into<String>) -> Self {
        self.registered_client
            .redirect_uris
            .insert(redirect_uri.into());
        self
    }

    pub fn post_logout_redirect_uri(mut self, redirect_uri: impl Into<String>) -> Self {
        self.registered_client
            .post_logout_redirect_uris
            .insert(redirect_uri.into());
        self
    }

    pub fn scope(mut self, scope: impl Into<String>) -> Self {
        self.registered_client.scopes.insert(scope.into());
        self
    }

    pub fn client_settings(mut self, client_settings: ClientSettings) -> Self {
        self.registered_client.client_settings = client_settings;
        self.client_settings_set = true;
        self
    }

    pub fn token_settings(mut self, token_settings: TokenSettings) -> Self {
        self.registered_client.token_settings = token_settings;
        self.token_settings_set = true;
        self
    }

    pub fn build(mut self) -> RegisteredClient {
        if self
            .registered_client
            .client_authentication_methods
            .is_empty()
        {
            self.registered_client.client_authentication_methods.insert(
                crate::constants::client_authentication_methods::CLIENT_SECRET_BASIC.to_string(),
            );
        }
        if self.registered_client.client_name.is_empty() {
            self.registered_client.client_name = self.registered_client.id.clone();
        }
        let public_authentication = self
            .registered_client
            .client_authentication_methods
            .contains(crate::constants::client_authentication_methods::NONE)
            || self
                .registered_client
                .client_secret
                .as_deref()
                .is_none_or(|secret| secret.trim().is_empty());
        if public_authentication {
            self.registered_client.client_settings.require_proof_key = true;
        }
        if !self.client_settings_set && public_authentication {
            self.registered_client
                .client_settings
                .require_authorization_consent = true;
        }
        if !self.token_settings_set {
            self.registered_client.token_settings = TokenSettings::default();
        }
        self.registered_client
    }
}

pub use brainid_application_oidc::OidcProtocolConfig as OidcClientConfig;

pub fn oidc_client_config_from_app_config(config: &AppOidcConfigRow) -> OidcClientConfig {
    let entity = &config.entity;
    OidcClientConfig {
        app_id: entity.app_id.clone().unwrap_or_default(),
        app_name: config.app_name.clone().unwrap_or_default(),
        client_id: config.client_id.clone().unwrap_or_default(),
        client_secret: config.client_secret.clone().unwrap_or_default(),
        app_code: config.app_code.clone().unwrap_or_default(),
        app_template: config.app_template.clone().unwrap_or_default(),
        client_auth_methods: entity.client_auth_methods.clone(),
        auth_grant_types: entity.auth_grant_types.clone(),
        response_types: entity.response_types.clone(),
        redirect_uris: entity.redirect_uris.clone(),
        post_logout_redirect_uris: entity.post_logout_redirect_uris.clone(),
        grant_scopes: entity.grant_scopes.clone(),
        require_auth_consent: entity.require_auth_consent,
        require_proof_key: entity.require_proof_key,
        token_endpoint_auth_signing_algorithm: entity.token_endpoint_auth_signing_algorithm.clone(),
        authorization_code_time_to_live: entity.authorization_code_time_to_live,
        device_code_time_to_live: entity.device_code_time_to_live,
        refresh_token_time_to_live: entity.refresh_token_time_to_live,
        id_token_time_to_live: entity.id_token_time_to_live,
        access_token_time_to_live: entity.access_token_time_to_live,
        id_token_signature_algorithm: entity.id_token_signature_algorithm.clone(),
        access_token_format: entity.access_token_format.clone(),
        reuse_refresh_token: entity.reuse_refresh_token,
        jwks: Vec::new(),
        configured: config.configured,
    }
}

pub fn registered_client_from_config(config: &OidcClientConfig) -> RegisteredClient {
    let defaults = TokenSettings::default();
    let token_settings = TokenSettings {
        authorization_code_time_to_live: config
            .authorization_code_time_to_live
            .unwrap_or(defaults.authorization_code_time_to_live),
        access_token_time_to_live: config
            .access_token_time_to_live
            .unwrap_or(defaults.access_token_time_to_live),
        device_code_time_to_live: config
            .device_code_time_to_live
            .unwrap_or(defaults.device_code_time_to_live),
        refresh_token_time_to_live: config
            .refresh_token_time_to_live
            .unwrap_or(defaults.refresh_token_time_to_live),
        id_token_signature_algorithm: config
            .id_token_signature_algorithm
            .clone()
            .unwrap_or(defaults.id_token_signature_algorithm),
        access_token_format: config
            .access_token_format
            .clone()
            .unwrap_or(defaults.access_token_format),
        reuse_refresh_tokens: config
            .reuse_refresh_token
            .unwrap_or(defaults.reuse_refresh_tokens),
    };
    let public_client = config.client_secret.trim().is_empty();
    let client_settings = ClientSettings {
        require_authorization_consent: config.require_auth_consent.unwrap_or(false),
        require_proof_key: public_client || config.require_proof_key.unwrap_or(true),
        token_endpoint_authentication_signing_algorithm: config
            .token_endpoint_auth_signing_algorithm
            .clone(),
        back_channel_logout_uri: None,
    };
    let mut builder = RegisteredClient::builder()
        .id(config.app_id.clone())
        .client_name(config.app_name.clone())
        .client_id(config.client_id.clone())
        .client_secret(config.client_secret.clone())
        .client_settings(client_settings)
        .token_settings(token_settings);
    let confidential = !config.client_secret.trim().is_empty();
    for method in &config.client_auth_methods {
        if confidential && method == crate::constants::client_authentication_methods::NONE {
            continue;
        }
        builder = builder.client_authentication_method(method.clone());
    }
    for grant_type in &config.auth_grant_types {
        builder = builder.authorization_grant_type(grant_type.clone());
    }
    for redirect_uri in &config.redirect_uris {
        builder = builder.redirect_uri(redirect_uri.clone());
    }
    for redirect_uri in &config.post_logout_redirect_uris {
        builder = builder.post_logout_redirect_uri(redirect_uri.clone());
    }
    for scope in &config.grant_scopes {
        builder = builder.scope(scope.clone());
    }
    let mut client = builder.build();
    client.code = config.app_code.clone();
    client
}

pub trait RegisteredClientRepository: Send + Sync {
    fn save(&self, _registered_client: &RegisteredClient) -> Result<(), OidcError> {
        Err(OidcError::internal(Messages::get0(
            "error.protocol.oidc.persistence_not_supported",
        )))
    }

    fn find_by_id(&self, id: &str) -> Result<Option<RegisteredClient>, OidcError>;

    fn find_by_client_id(&self, client_id: &str) -> Result<Option<RegisteredClient>, OidcError>;
}

pub trait AppOidcConfigRepository: Send + Sync {
    fn get_by_app_id(&self, app_id: &str) -> Result<Option<AppOidcConfigRow>, OidcError>;

    fn get_by_client_id(&self, client_id: &str) -> Result<Option<AppOidcConfigRow>, OidcError>;
}

pub struct OidcConfigRegisteredClientRepository {
    repository: Arc<dyn AppOidcConfigRepository>,
}

impl OidcConfigRegisteredClientRepository {
    pub fn new(repository: Arc<dyn AppOidcConfigRepository>) -> Self {
        Self { repository }
    }

    fn resolve(config: &AppOidcConfigRow) -> RegisteredClient {
        registered_client_from_config(&oidc_client_config_from_app_config(config))
    }
}

impl RegisteredClientRepository for OidcConfigRegisteredClientRepository {
    fn find_by_id(&self, id: &str) -> Result<Option<RegisteredClient>, OidcError> {
        Ok(self
            .repository
            .get_by_app_id(id)?
            .as_ref()
            .map(Self::resolve))
    }

    fn find_by_client_id(&self, client_id: &str) -> Result<Option<RegisteredClient>, OidcError> {
        Ok(self
            .repository
            .get_by_client_id(client_id)?
            .as_ref()
            .map(Self::resolve))
    }
}

pub trait ApplicationScope: Send + Sync {
    fn app_id(&self) -> String;

    fn client_id(&self) -> String;

    fn oidc_config(&self) -> Option<OidcClientConfig>;
}

pub struct ConfiguredClientRepository {
    fallback: Arc<dyn RegisteredClientRepository>,
    scope: Arc<dyn ApplicationScope>,
}

impl ConfiguredClientRepository {
    pub fn new(
        fallback: Arc<dyn RegisteredClientRepository>,
        scope: Arc<dyn ApplicationScope>,
    ) -> Self {
        Self { fallback, scope }
    }
}

impl RegisteredClientRepository for ConfiguredClientRepository {
    fn save(&self, registered_client: &RegisteredClient) -> Result<(), OidcError> {
        self.fallback.save(registered_client)
    }

    fn find_by_id(&self, id: &str) -> Result<Option<RegisteredClient>, OidcError> {
        if self.scope.app_id() != id {
            return Ok(None);
        }
        match self.scope.oidc_config() {
            Some(config) => Ok(Some(registered_client_from_config(&config))),
            None => self.fallback.find_by_id(id),
        }
    }

    fn find_by_client_id(&self, client_id: &str) -> Result<Option<RegisteredClient>, OidcError> {
        if self.scope.client_id() != client_id {
            return Ok(None);
        }
        match self.scope.oidc_config() {
            Some(config) => Ok(Some(registered_client_from_config(&config))),
            None => self.fallback.find_by_client_id(client_id),
        }
    }
}

#[derive(Default)]
pub struct InMemoryRegisteredClientRepository {
    clients: RwLock<BTreeMap<String, RegisteredClient>>,
}

impl InMemoryRegisteredClientRepository {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn with_clients(clients: impl IntoIterator<Item = RegisteredClient>) -> Self {
        let repository = Self::new();
        for client in clients {
            repository.clients.write().insert(client.id.clone(), client);
        }
        repository
    }
}

impl RegisteredClientRepository for InMemoryRegisteredClientRepository {
    fn save(&self, registered_client: &RegisteredClient) -> Result<(), OidcError> {
        self.clients
            .write()
            .insert(registered_client.id.clone(), registered_client.clone());
        Ok(())
    }

    fn find_by_id(&self, id: &str) -> Result<Option<RegisteredClient>, OidcError> {
        Ok(self.clients.read().get(id).cloned())
    }

    fn find_by_client_id(&self, client_id: &str) -> Result<Option<RegisteredClient>, OidcError> {
        Ok(self
            .clients
            .read()
            .values()
            .find(|client| client.client_id == client_id)
            .cloned())
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::constants::client_authentication_methods as methods;
    use crate::constants::grant_types;

    #[test]
    fn maps_config_lifetimes_to_registered_client_settings() {
        let config = OidcClientConfig {
            app_id: "app-id".into(),
            app_name: "App".into(),
            client_id: "client-id".into(),
            client_secret: "client-secret".into(),
            app_code: "app-code".into(),
            app_template: "oidc".into(),
            client_auth_methods: vec![methods::CLIENT_SECRET_BASIC.into()],
            auth_grant_types: vec![grant_types::AUTHORIZATION_CODE.into()],
            redirect_uris: vec!["https://app.example.com/callback".into()],
            grant_scopes: vec!["openid".into()],
            token_endpoint_auth_signing_algorithm: Some("RS256".into()),
            authorization_code_time_to_live: Some(Duration::minutes(3)),
            device_code_time_to_live: Some(Duration::minutes(7)),
            refresh_token_time_to_live: Some(Duration::minutes(30)),
            access_token_time_to_live: Some(Duration::minutes(20)),
            id_token_time_to_live: Some(Duration::minutes(30)),
            id_token_signature_algorithm: Some("RS256".into()),
            access_token_format: Some("reference".into()),
            reuse_refresh_token: Some(false),
            ..Default::default()
        };
        let client = registered_client_from_config(&config);
        assert_eq!(client.id, "app-id");
        assert_eq!(client.client_id, "client-id");
        assert_eq!(
            client.token_settings.authorization_code_time_to_live,
            Duration::minutes(3)
        );
        assert_eq!(
            client.token_settings.device_code_time_to_live,
            Duration::minutes(7)
        );
        assert_eq!(client.token_settings.access_token_format, "reference");
        assert!(!client.token_settings.reuse_refresh_tokens);
        assert!(client.client_settings.require_proof_key);
        assert!(client.has_grant_type(grant_types::AUTHORIZATION_CODE));
        assert!(client.has_authentication_method(methods::CLIENT_SECRET_BASIC));
        assert!(client.has_scope("openid"));
    }

    #[test]
    fn defaults_pkce_on_and_forces_it_for_public_clients() {
        let defaulted = OidcClientConfig {
            client_id: "client-id".into(),
            client_secret: "client-secret".into(),
            client_auth_methods: vec![methods::CLIENT_SECRET_BASIC.into()],
            ..Default::default()
        };
        assert!(
            registered_client_from_config(&defaulted)
                .client_settings
                .require_proof_key
        );

        let confidential_opt_out = OidcClientConfig {
            require_proof_key: Some(false),
            ..defaulted
        };
        assert!(
            !registered_client_from_config(&confidential_opt_out)
                .client_settings
                .require_proof_key
        );

        let public = OidcClientConfig {
            client_id: "public-client".into(),
            client_secret: String::new(),
            client_auth_methods: vec![methods::NONE.into()],
            require_proof_key: Some(false),
            ..Default::default()
        };
        let client = registered_client_from_config(&public);
        assert!(client.client_settings.require_proof_key);
        assert!(client.has_authentication_method(methods::NONE));

        let built = RegisteredClient::builder()
            .id("public")
            .client_id("public")
            .client_authentication_method(methods::NONE)
            .client_settings(ClientSettings {
                require_proof_key: false,
                ..Default::default()
            })
            .build();
        assert!(built.client_settings.require_proof_key);
    }

    #[test]
    fn default_token_settings_rotate_refresh_tokens() {
        assert!(!TokenSettings::default().reuse_refresh_tokens);
        let client = RegisteredClient::builder()
            .id("app")
            .client_id("app")
            .build();
        assert!(!client.token_settings.reuse_refresh_tokens);
    }

    #[test]
    fn confidential_clients_keep_requiring_a_secret_when_none_is_persisted() {
        let confidential = OidcClientConfig {
            client_id: "client-id".into(),
            client_secret: "client-secret".into(),
            client_auth_methods: vec![methods::CLIENT_SECRET_BASIC.into(), methods::NONE.into()],
            require_proof_key: Some(true),
            ..Default::default()
        };
        let client = registered_client_from_config(&confidential);
        assert!(client.has_authentication_method(methods::CLIENT_SECRET_BASIC));
        assert!(!client.has_authentication_method(methods::NONE));

        let public = OidcClientConfig {
            client_id: "public-client".into(),
            client_secret: String::new(),
            client_auth_methods: vec![methods::NONE.into()],
            require_proof_key: Some(true),
            ..Default::default()
        };
        let client = registered_client_from_config(&public);
        assert!(client.has_authentication_method(methods::NONE));
    }

    struct Scope {
        app_id: String,
        client_id: String,
        config: Option<OidcClientConfig>,
    }

    impl ApplicationScope for Scope {
        fn app_id(&self) -> String {
            self.app_id.clone()
        }

        fn client_id(&self) -> String {
            self.client_id.clone()
        }

        fn oidc_config(&self) -> Option<OidcClientConfig> {
            self.config.clone()
        }
    }

    struct Fallback;

    impl RegisteredClientRepository for Fallback {
        fn find_by_id(&self, _id: &str) -> Result<Option<RegisteredClient>, OidcError> {
            Ok(Some(
                RegisteredClient::builder()
                    .id("fallback")
                    .client_id("fallback")
                    .build(),
            ))
        }

        fn find_by_client_id(
            &self,
            _client_id: &str,
        ) -> Result<Option<RegisteredClient>, OidcError> {
            Ok(Some(
                RegisteredClient::builder()
                    .id("fallback")
                    .client_id("fallback")
                    .build(),
            ))
        }
    }

    #[test]
    fn configured_repository_filters_by_application_and_falls_back_when_unconfigured() {
        let config = OidcClientConfig {
            app_id: "app-id".into(),
            client_id: "client-id".into(),
            client_secret: "secret".into(),
            client_auth_methods: vec![methods::CLIENT_SECRET_BASIC.into()],
            auth_grant_types: vec![grant_types::AUTHORIZATION_CODE.into()],
            grant_scopes: vec!["openid".into()],
            token_endpoint_auth_signing_algorithm: Some("RS256".into()),
            authorization_code_time_to_live: Some(Duration::minutes(3)),
            device_code_time_to_live: Some(Duration::minutes(7)),
            ..Default::default()
        };
        let scope = Arc::new(Scope {
            app_id: "app-id".into(),
            client_id: "client-id".into(),
            config: Some(config),
        });
        let repository = ConfiguredClientRepository::new(Arc::new(Fallback), scope);
        let client = repository.find_by_client_id("client-id").unwrap().unwrap();
        assert_eq!(
            client.token_settings.authorization_code_time_to_live,
            Duration::minutes(3)
        );
        assert_eq!(
            client.token_settings.device_code_time_to_live,
            Duration::minutes(7)
        );
        assert!(repository.find_by_client_id("other").unwrap().is_none());
        assert!(repository.find_by_id("other").unwrap().is_none());
        assert_eq!(
            repository.find_by_id("app-id").unwrap().unwrap().id,
            "app-id"
        );

        let unconfigured_scope = Arc::new(Scope {
            app_id: "app-id".into(),
            client_id: "client-id".into(),
            config: None,
        });
        let unconfigured = ConfiguredClientRepository::new(Arc::new(Fallback), unconfigured_scope);
        assert_eq!(
            unconfigured.find_by_id("app-id").unwrap().unwrap().id,
            "fallback"
        );
    }
}
