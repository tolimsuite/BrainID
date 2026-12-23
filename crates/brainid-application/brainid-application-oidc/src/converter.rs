use brainid_communal::constant::protocol_constants::{
    APP_CODE_VARIABLE,
    oidc_endpoint_constants::{
        AUTHORIZATION_ENDPOINT, JWK_SET_ENDPOINT, OIDC_AUTHORIZE_PATH, OIDC_LOGOUT_ENDPOINT,
        OIDC_USER_INFO_ENDPOINT, TOKEN_ENDPOINT, TOKEN_REVOCATION_ENDPOINT,
        WELL_KNOWN_OPENID_CONFIGURATION,
    },
};
use brainid_communal::entity::app::AppOidcConfigEntity;
use brainid_communal::entity::app::row::AppOidcConfigRow;
use brainid_support::util::http_url::format as format_url;
use chrono::Duration;

use crate::contract::{
    AppOidcProtocolEndpoint, AppOidcStandardConfigGetResult, AppOidcStandardSaveConfigParam,
};

#[derive(Debug, Clone, Copy, Default)]
pub struct AppOidcStandardConfigConverter;

impl AppOidcStandardConfigConverter {
    pub fn entity_converter_to_oidc_config_result(
        config: Option<&AppOidcConfigRow>,
        oidc_public_base_url: &str,
    ) -> AppOidcStandardConfigGetResult {
        let Some(config) = config else {
            return AppOidcStandardConfigGetResult::default();
        };
        AppOidcStandardConfigGetResult {
            init_login_url: config.init_login_url.clone(),
            authorization_type: config.authorization_type,
            auth_grant_types: Some(config.entity.auth_grant_types.clone()),
            client_auth_methods: Some(config.entity.client_auth_methods.clone()),
            redirect_uris: Some(config.entity.redirect_uris.clone()),
            post_logout_redirect_uris: if config.entity.post_logout_redirect_uris.is_empty() {
                None
            } else {
                Some(config.entity.post_logout_redirect_uris.clone())
            },
            grant_scopes: Some(config.entity.grant_scopes.clone()),
            require_proof_key: config.entity.require_proof_key,
            token_endpoint_auth_signing_algorithm: config
                .entity
                .token_endpoint_auth_signing_algorithm
                .clone(),
            require_auth_consent: config.entity.require_auth_consent,
            access_token_time_to_live: config
                .entity
                .access_token_time_to_live
                .map(|duration| duration.num_minutes().to_string()),
            refresh_token_time_to_live: config
                .entity
                .refresh_token_time_to_live
                .map(|duration| duration.num_minutes().to_string()),
            authorization_code_time_to_live: config
                .entity
                .authorization_code_time_to_live
                .map(|duration| duration.num_minutes().to_string()),
            device_code_time_to_live: config
                .entity
                .device_code_time_to_live
                .map(|duration| duration.num_minutes().to_string()),
            id_token_time_to_live: config
                .entity
                .id_token_time_to_live
                .map(|duration| duration.num_minutes().to_string()),
            id_token_signature_algorithm: config.entity.id_token_signature_algorithm.clone(),
            protocol_endpoint: Some(protocol_endpoint(
                config.app_code.as_deref().unwrap_or_default(),
                oidc_public_base_url,
            )),
            access_token_format: config.entity.access_token_format.clone(),
            reuse_refresh_token: config.entity.reuse_refresh_token,
        }
    }

    pub fn app_oidc_standard_save_config_param_to_entity(
        config: &AppOidcStandardSaveConfigParam,
    ) -> AppOidcConfigEntity {
        let mut entity = AppOidcConfigEntity::default();
        if !config.client_auth_methods.is_empty() {
            entity.client_auth_methods = config.client_auth_methods.clone();
        }
        if let Some(values) = &config.auth_grant_types
            && !values.is_empty()
        {
            entity.auth_grant_types = values.clone();
        }
        if let Some(values) = &config.redirect_uris
            && !values.is_empty()
        {
            entity.redirect_uris = values.clone();
        }
        if !config.post_logout_redirect_uris.is_empty() {
            entity.post_logout_redirect_uris = config.post_logout_redirect_uris.clone();
        }
        if let Some(values) = &config.grant_scopes
            && !values.is_empty()
        {
            entity.grant_scopes = values.clone();
        }
        entity.require_auth_consent = config.require_auth_consent;
        entity.require_proof_key = config.require_proof_key;
        entity.token_endpoint_auth_signing_algorithm =
            config.token_endpoint_auth_signing_algorithm.clone();
        entity.refresh_token_time_to_live =
            config.refresh_token_time_to_live.map(Duration::minutes);
        entity.authorization_code_time_to_live = config
            .authorization_code_time_to_live
            .map(Duration::minutes);
        entity.device_code_time_to_live = config.device_code_time_to_live.map(Duration::minutes);
        entity.id_token_time_to_live = config.id_token_time_to_live.map(Duration::minutes);
        entity.access_token_time_to_live = config.access_token_time_to_live.map(Duration::minutes);
        entity.id_token_signature_algorithm = config.id_token_signature_algorithm.clone();
        entity.access_token_format = config.access_token_format.clone();
        entity.reuse_refresh_token = config.reuse_refresh_token;
        entity
    }
}

pub fn protocol_endpoint(app_code: &str, base_url: &str) -> AppOidcProtocolEndpoint {
    let replace = |path: &str| format!("{base_url}{path}").replace(APP_CODE_VARIABLE, app_code);
    let formatted = |path: &str| format_url(&replace(path));
    AppOidcProtocolEndpoint {
        issuer: replace(OIDC_AUTHORIZE_PATH),
        discovery_endpoint: formatted(WELL_KNOWN_OPENID_CONFIGURATION),
        userinfo_endpoint: formatted(OIDC_USER_INFO_ENDPOINT),
        jwks_endpoint: formatted(JWK_SET_ENDPOINT),
        revoke_endpoint: formatted(TOKEN_REVOCATION_ENDPOINT),
        token_endpoint: formatted(TOKEN_ENDPOINT),
        authorization_endpoint: formatted(AUTHORIZATION_ENDPOINT),
        end_session_endpoint: formatted(OIDC_LOGOUT_ENDPOINT),
    }
}

#[cfg(test)]
mod tests {
    use brainid_communal::enums::app::AuthorizationType;

    use super::*;

    #[test]
    fn maps_save_param_to_entity() {
        let param = AppOidcStandardSaveConfigParam {
            client_auth_methods: vec!["client_secret_basic".to_string()],
            auth_grant_types: Some(vec![
                "authorization_code".to_string(),
                "refresh_token".to_string(),
            ]),
            redirect_uris: Some(vec!["https://app.example.com/callback".to_string()]),
            post_logout_redirect_uris: vec!["https://app.example.com/logout".to_string()],
            grant_scopes: Some(vec!["openid".to_string(), "profile".to_string()]),
            require_auth_consent: Some(true),
            require_proof_key: Some(true),
            token_endpoint_auth_signing_algorithm: Some("RS256".to_string()),
            refresh_token_time_to_live: Some(30),
            authorization_code_time_to_live: Some(5),
            device_code_time_to_live: Some(5),
            id_token_time_to_live: Some(30),
            access_token_time_to_live: Some(20),
            id_token_signature_algorithm: Some("RS256".to_string()),
            access_token_format: Some("reference".to_string()),
            reuse_refresh_token: Some(false),
            ..AppOidcStandardSaveConfigParam::default()
        };
        let entity =
            AppOidcStandardConfigConverter::app_oidc_standard_save_config_param_to_entity(&param);
        assert_eq!(entity.client_auth_methods, vec!["client_secret_basic"]);
        assert_eq!(
            entity.auth_grant_types,
            vec!["authorization_code", "refresh_token"]
        );
        assert_eq!(
            entity.redirect_uris,
            vec!["https://app.example.com/callback"]
        );
        assert_eq!(
            entity.post_logout_redirect_uris,
            vec!["https://app.example.com/logout"]
        );
        assert_eq!(entity.grant_scopes, vec!["openid", "profile"]);
        assert_eq!(entity.require_auth_consent, Some(true));
        assert_eq!(entity.require_proof_key, Some(true));
        assert_eq!(
            entity.token_endpoint_auth_signing_algorithm.as_deref(),
            Some("RS256")
        );
        assert_eq!(
            entity.refresh_token_time_to_live,
            Some(Duration::minutes(30))
        );
        assert_eq!(
            entity.authorization_code_time_to_live,
            Some(Duration::minutes(5))
        );
        assert_eq!(entity.device_code_time_to_live, Some(Duration::minutes(5)));
        assert_eq!(entity.id_token_time_to_live, Some(Duration::minutes(30)));
        assert_eq!(
            entity.access_token_time_to_live,
            Some(Duration::minutes(20))
        );
        assert_eq!(
            entity.id_token_signature_algorithm.as_deref(),
            Some("RS256")
        );
        assert_eq!(entity.access_token_format.as_deref(), Some("reference"));
        assert_eq!(entity.reuse_refresh_token, Some(false));
    }

    #[test]
    fn returns_client_auth_consent_and_signing_algorithm_from_stored_config() {
        let entity = AppOidcConfigEntity {
            app_id: Some("app-id".to_string()),
            client_auth_methods: vec!["client_secret_basic".to_string()],
            require_auth_consent: Some(true),
            require_proof_key: Some(true),
            token_endpoint_auth_signing_algorithm: Some("RS256".to_string()),
            refresh_token_time_to_live: Some(Duration::minutes(30)),
            authorization_code_time_to_live: Some(Duration::minutes(5)),
            device_code_time_to_live: Some(Duration::minutes(5)),
            id_token_time_to_live: Some(Duration::minutes(30)),
            access_token_time_to_live: Some(Duration::minutes(20)),
            id_token_signature_algorithm: Some("RS256".to_string()),
            access_token_format: Some("reference".to_string()),
            reuse_refresh_token: Some(false),
            ..AppOidcConfigEntity::default()
        };
        let config = AppOidcConfigRow {
            entity,
            app_code: Some("app-code".to_string()),
            app_name: Some("app-name".to_string()),
            app_template: Some("oidc".to_string()),
            client_id: Some("client-id".to_string()),
            client_secret: Some("client-secret".to_string()),
            init_login_url: Some("https://app.example.com/login".to_string()),
            authorization_type: Some(AuthorizationType::Authorization),
            enabled: Some(true),
            configured: Some(true),
        };
        let result = AppOidcStandardConfigConverter::entity_converter_to_oidc_config_result(
            Some(&config),
            "https://auth.example.com",
        );
        assert_eq!(
            result.client_auth_methods,
            Some(vec!["client_secret_basic".to_string()])
        );
        assert_eq!(
            result.token_endpoint_auth_signing_algorithm.as_deref(),
            Some("RS256")
        );
        assert_eq!(result.require_auth_consent, Some(true));
        assert_eq!(result.refresh_token_time_to_live.as_deref(), Some("30"));
        assert_eq!(result.id_token_time_to_live.as_deref(), Some("30"));
        assert_eq!(
            result.authorization_type,
            Some(AuthorizationType::Authorization)
        );
        let endpoint = result.protocol_endpoint.expect("endpoint is set");
        assert_eq!(
            endpoint.issuer,
            "https://auth.example.com/apis/brainid.tolim.cn/v1/authorize/app-code/oidc"
        );
        assert_eq!(
            endpoint.token_endpoint,
            "https://auth.example.com/apis/brainid.tolim.cn/v1/authorize/app-code/oauth2/token"
        );
        assert_eq!(
            endpoint.discovery_endpoint,
            "https://auth.example.com/apis/brainid.tolim.cn/v1/authorize/app-code/oidc/.well-known/openid-configuration"
        );
    }

    #[test]
    fn missing_stored_config_returns_an_empty_result() {
        let result = AppOidcStandardConfigConverter::entity_converter_to_oidc_config_result(
            None,
            "https://auth.example.com",
        );
        assert_eq!(result, AppOidcStandardConfigGetResult::default());
        assert!(result.init_login_url.is_none());
        assert!(result.protocol_endpoint.is_none());
    }

    #[test]
    fn omits_empty_post_logout_redirect_uris() {
        let result = AppOidcStandardConfigConverter::entity_converter_to_oidc_config_result(
            Some(&AppOidcConfigRow::default()),
            "https://auth.example.com",
        );
        assert_eq!(result.post_logout_redirect_uris, None);
        assert_eq!(result.redirect_uris, Some(Vec::new()));
    }
}
