mod support;

use std::sync::Arc;

use brainid_communal::entity::app::AppOidcConfigEntity;
use brainid_communal::entity::app::row::AppOidcConfigRow;
use brainid_protocol_oidc::client::{
    AppOidcConfigRepository, OidcClientConfig, OidcConfigRegisteredClientRepository,
    RegisteredClientRepository, oidc_client_config_from_app_config,
};
use brainid_protocol_oidc::error::OidcError;
use chrono::Duration;

fn po() -> AppOidcConfigRow {
    AppOidcConfigRow {
        app_code: Some("app-code".into()),
        app_name: Some("App".into()),
        app_template: Some("oidc".into()),
        client_id: Some("client-id".into()),
        client_secret: Some("client-secret".into()),
        configured: Some(true),
        entity: AppOidcConfigEntity {
            app_id: Some("app-id".into()),
            client_auth_methods: vec!["client_secret_basic".into()],
            auth_grant_types: vec!["authorization_code".into()],
            response_types: vec!["code".into()],
            redirect_uris: vec!["https://app.example.com/callback".into()],
            post_logout_redirect_uris: vec!["https://app.example.com/logout".into()],
            grant_scopes: vec!["openid".into(), "profile".into()],
            require_auth_consent: Some(true),
            require_proof_key: Some(true),
            token_endpoint_auth_signing_algorithm: Some("RS256".into()),
            authorization_code_time_to_live: Some(Duration::minutes(3)),
            device_code_time_to_live: Some(Duration::minutes(7)),
            refresh_token_time_to_live: Some(Duration::minutes(30)),
            id_token_time_to_live: Some(Duration::minutes(30)),
            access_token_time_to_live: Some(Duration::minutes(20)),
            id_token_signature_algorithm: Some("RS256".into()),
            access_token_format: Some("reference".into()),
            reuse_refresh_token: Some(false),
            ..Default::default()
        },
        ..Default::default()
    }
}

struct ConfigRepository(AppOidcConfigRow);

impl AppOidcConfigRepository for ConfigRepository {
    fn get_by_app_id(&self, app_id: &str) -> Result<Option<AppOidcConfigRow>, OidcError> {
        Ok((app_id == "app-id").then(|| self.0.clone()))
    }

    fn get_by_client_id(&self, client_id: &str) -> Result<Option<AppOidcConfigRow>, OidcError> {
        Ok((client_id == "client-id").then(|| self.0.clone()))
    }
}

#[test]
fn maps_app_oidc_config_po_to_client_config() {
    let config: OidcClientConfig = oidc_client_config_from_app_config(&po());
    assert_eq!(config.app_id, "app-id");
    assert_eq!(config.client_id, "client-id");
    assert_eq!(config.client_secret, "client-secret");
    assert_eq!(config.app_code, "app-code");
    assert_eq!(config.response_types, vec!["code"]);
    assert_eq!(config.require_auth_consent, Some(true));
    assert_eq!(
        config.authorization_code_time_to_live,
        Some(Duration::minutes(3))
    );
    assert_eq!(config.device_code_time_to_live, Some(Duration::minutes(7)));
    assert_eq!(config.reuse_refresh_token, Some(false));
    assert_eq!(config.configured, Some(true));
}

#[test]
fn oidc_config_registered_client_repository_finds_clients_and_rejects_save() {
    let repository = OidcConfigRegisteredClientRepository::new(Arc::new(ConfigRepository(po())));
    let by_id = repository.find_by_id("app-id").unwrap().unwrap();
    assert_eq!(by_id.id, "app-id");
    assert_eq!(by_id.client_id, "client-id");
    assert_eq!(by_id.code, "app-code");
    assert_eq!(
        by_id.token_settings.authorization_code_time_to_live,
        Duration::minutes(3)
    );
    assert_eq!(
        by_id.token_settings.device_code_time_to_live,
        Duration::minutes(7)
    );
    assert_eq!(
        by_id.token_settings.access_token_time_to_live,
        Duration::minutes(20)
    );
    assert_eq!(by_id.token_settings.access_token_format, "reference");
    assert!(by_id.client_settings.require_proof_key);
    assert!(by_id.client_settings.require_authorization_consent);
    assert!(by_id.has_scope("openid"));
    assert!(
        by_id
            .redirect_uris
            .contains("https://app.example.com/callback")
    );
    assert_eq!(
        repository
            .find_by_client_id("client-id")
            .unwrap()
            .unwrap()
            .id,
        "app-id"
    );
    assert!(repository.find_by_id("missing").unwrap().is_none());
    assert!(repository.find_by_client_id("missing").unwrap().is_none());
    let error = repository.save(&by_id).unwrap_err();
    assert_eq!(
        error.to_string(),
        brainid_support::i18n::Messages::get0("error.protocol.oidc.persistence_not_supported")
    );
}
