use brainid_communal::constant::protocol_constants::{APP_CODE_VARIABLE, oidc_endpoint_constants};
use serde::{Deserialize, Serialize};

use crate::client::{OidcClientConfig, TokenSettings, registered_client_from_config};
use crate::constants::{
    ID_TOKEN_SIGNING_ALGORITHM, SUBJECT_TYPE_PUBLIC, client_authentication_methods, grant_types,
    response_types, scopes,
};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AuthorizationServerSettings {
    pub issuer: String,
    pub authorization_endpoint: String,
    pub token_endpoint: String,
    pub jwk_set_endpoint: String,
    pub oidc_client_registration_endpoint: String,
    pub token_introspection_endpoint: String,
    pub token_revocation_endpoint: String,
    pub oidc_user_info_endpoint: String,
    pub oidc_logout_endpoint: String,
    pub device_authorization_endpoint: String,
    pub device_verification_endpoint: String,
    pub token_settings: TokenSettings,
}

impl AuthorizationServerSettings {
    pub fn for_application(
        public_base_url: &str,
        app_code: &str,
        config: &OidcClientConfig,
    ) -> Self {
        let base = public_base_url.trim_end_matches('/');
        let substitute = |path: &str| path.replace(APP_CODE_VARIABLE, app_code);
        let issuer = format!(
            "{}{}",
            base,
            substitute(oidc_endpoint_constants::OIDC_AUTHORIZE_PATH)
        );
        let registered_client = registered_client_from_config(config);
        Self {
            issuer,
            authorization_endpoint: substitute(oidc_endpoint_constants::AUTHORIZATION_ENDPOINT),
            token_endpoint: substitute(oidc_endpoint_constants::TOKEN_ENDPOINT),
            jwk_set_endpoint: substitute(oidc_endpoint_constants::JWK_SET_ENDPOINT),
            oidc_client_registration_endpoint: substitute(
                oidc_endpoint_constants::OIDC_CLIENT_REGISTRATION_ENDPOINT,
            ),
            token_introspection_endpoint: substitute(
                oidc_endpoint_constants::TOKEN_INTROSPECTION_ENDPOINT,
            ),
            token_revocation_endpoint: substitute(
                oidc_endpoint_constants::TOKEN_REVOCATION_ENDPOINT,
            ),
            oidc_user_info_endpoint: substitute(oidc_endpoint_constants::OIDC_USER_INFO_ENDPOINT),
            oidc_logout_endpoint: substitute(oidc_endpoint_constants::OIDC_LOGOUT_ENDPOINT),
            device_authorization_endpoint: substitute(
                oidc_endpoint_constants::DEVICE_AUTHORIZATION_ENDPOINT,
            ),
            device_verification_endpoint: substitute(
                oidc_endpoint_constants::DEVICE_VERIFICATION_ENDPOINT,
            ),
            token_settings: registered_client.token_settings,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ProviderConfiguration {
    pub issuer: String,
    pub authorization_endpoint: String,
    pub token_endpoint: String,
    pub token_endpoint_auth_methods_supported: Vec<String>,
    pub jwks_uri: String,
    pub userinfo_endpoint: String,
    pub end_session_endpoint: String,
    pub response_types_supported: Vec<String>,
    pub grant_types_supported: Vec<String>,
    pub revocation_endpoint: String,
    pub revocation_endpoint_auth_methods_supported: Vec<String>,
    pub introspection_endpoint: String,
    pub introspection_endpoint_auth_methods_supported: Vec<String>,
    pub subject_types_supported: Vec<String>,
    pub id_token_signing_alg_values_supported: Vec<String>,
    pub scopes_supported: Vec<String>,
}

impl ProviderConfiguration {
    pub fn from_settings(settings: &AuthorizationServerSettings, public_base_url: &str) -> Self {
        let client_auth_methods = vec![
            client_authentication_methods::CLIENT_SECRET_BASIC.to_string(),
            client_authentication_methods::CLIENT_SECRET_POST.to_string(),
            client_authentication_methods::CLIENT_SECRET_JWT.to_string(),
            client_authentication_methods::PRIVATE_KEY_JWT.to_string(),
        ];
        Self {
            issuer: settings.issuer.clone(),
            authorization_endpoint: join_url(public_base_url, &settings.authorization_endpoint),
            token_endpoint: join_url(public_base_url, &settings.token_endpoint),
            token_endpoint_auth_methods_supported: client_auth_methods.clone(),
            jwks_uri: join_url(public_base_url, &settings.jwk_set_endpoint),
            userinfo_endpoint: join_url(public_base_url, &settings.oidc_user_info_endpoint),
            end_session_endpoint: join_url(public_base_url, &settings.oidc_logout_endpoint),
            response_types_supported: vec![
                response_types::CODE.to_string(),
                response_types::TOKEN.to_string(),
                response_types::ID_TOKEN.to_string(),
            ],
            grant_types_supported: vec![
                grant_types::AUTHORIZATION_CODE.to_string(),
                grant_types::PASSWORD.to_string(),
                grant_types::IMPLICIT.to_string(),
                grant_types::REFRESH_TOKEN.to_string(),
            ],
            revocation_endpoint: join_url(public_base_url, &settings.token_revocation_endpoint),
            revocation_endpoint_auth_methods_supported: client_auth_methods.clone(),
            introspection_endpoint: join_url(
                public_base_url,
                &settings.token_introspection_endpoint,
            ),
            introspection_endpoint_auth_methods_supported: client_auth_methods,
            subject_types_supported: vec![SUBJECT_TYPE_PUBLIC.to_string()],
            id_token_signing_alg_values_supported: vec![ID_TOKEN_SIGNING_ALGORITHM.to_string()],
            scopes_supported: vec![
                scopes::OPENID.to_string(),
                scopes::PHONE.to_string(),
                scopes::EMAIL.to_string(),
                scopes::PROFILE.to_string(),
            ],
        }
    }

    pub fn for_application(
        public_base_url: &str,
        app_code: &str,
        config: &OidcClientConfig,
    ) -> Self {
        let settings =
            AuthorizationServerSettings::for_application(public_base_url, app_code, config);
        Self::from_settings(&settings, public_base_url)
    }
}

fn join_url(base: &str, endpoint: &str) -> String {
    if endpoint.starts_with("http://") || endpoint.starts_with("https://") {
        return endpoint.to_string();
    }
    let base = base.trim_end_matches('/');
    if endpoint.starts_with('/') {
        format!("{base}{endpoint}")
    } else {
        format!("{base}/{endpoint}")
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn config() -> OidcClientConfig {
        OidcClientConfig {
            app_id: "app-id".into(),
            app_name: "App".into(),
            client_id: "client-id".into(),
            client_secret: "secret".into(),
            client_auth_methods: vec!["client_secret_basic".into()],
            auth_grant_types: vec!["authorization_code".into()],
            grant_scopes: vec!["openid".into()],
            ..Default::default()
        }
    }

    #[test]
    fn builds_discovery_metadata_like_the_provider_configuration_filter() {
        let configuration =
            ProviderConfiguration::for_application("https://auth.example.com", "uc", &config());
        assert_eq!(
            configuration.issuer,
            "https://auth.example.com/apis/brainid.tolim.cn/v1/authorize/uc/oidc"
        );
        assert_eq!(
            configuration.authorization_endpoint,
            "https://auth.example.com/apis/brainid.tolim.cn/v1/authorize/uc/oauth2/auth"
        );
        assert_eq!(
            configuration.token_endpoint,
            "https://auth.example.com/apis/brainid.tolim.cn/v1/authorize/uc/oauth2/token"
        );
        assert_eq!(
            configuration.jwks_uri,
            "https://auth.example.com/apis/brainid.tolim.cn/v1/authorize/uc/oidc/jwks"
        );
        assert_eq!(
            configuration.userinfo_endpoint,
            "https://auth.example.com/apis/brainid.tolim.cn/v1/authorize/uc/oauth2/userinfo"
        );
        assert_eq!(
            configuration.end_session_endpoint,
            "https://auth.example.com/apis/brainid.tolim.cn/v1/authorize/uc/oidc/connect/logout"
        );
        assert_eq!(
            configuration.revocation_endpoint,
            "https://auth.example.com/apis/brainid.tolim.cn/v1/authorize/uc/oauth2/revoke"
        );
        assert_eq!(
            configuration.introspection_endpoint,
            "https://auth.example.com/apis/brainid.tolim.cn/v1/authorize/uc/oauth2/introspect"
        );
        assert_eq!(
            configuration.response_types_supported,
            vec!["code", "token", "id_token"]
        );
        assert_eq!(
            configuration.grant_types_supported,
            vec![
                "authorization_code",
                "password",
                "implicit",
                "refresh_token"
            ]
        );
        assert_eq!(configuration.subject_types_supported, vec!["public"]);
        assert_eq!(
            configuration.id_token_signing_alg_values_supported,
            vec!["RS256"]
        );
        assert_eq!(
            configuration.scopes_supported,
            vec!["openid", "phone", "email", "profile"]
        );
        assert_eq!(
            configuration.token_endpoint_auth_methods_supported,
            vec![
                "client_secret_basic",
                "client_secret_post",
                "client_secret_jwt",
                "private_key_jwt"
            ]
        );
        assert_eq!(
            configuration.revocation_endpoint_auth_methods_supported,
            configuration.token_endpoint_auth_methods_supported
        );
        assert_eq!(
            configuration.introspection_endpoint_auth_methods_supported,
            configuration.token_endpoint_auth_methods_supported
        );
        let json = serde_json::to_value(&configuration).unwrap();
        assert_eq!(json["jwks_uri"], configuration.jwks_uri);
        assert!(json.get("token_endpoint_auth_methods_supported").is_some());
    }

    #[test]
    fn settings_substitute_app_code_without_leaving_placeholders() {
        let settings = AuthorizationServerSettings::for_application(
            "https://auth.example.com/",
            "mgt",
            &config(),
        );
        for value in [
            &settings.issuer,
            &settings.authorization_endpoint,
            &settings.token_endpoint,
            &settings.jwk_set_endpoint,
            &settings.token_introspection_endpoint,
            &settings.token_revocation_endpoint,
            &settings.oidc_user_info_endpoint,
            &settings.oidc_logout_endpoint,
            &settings.device_authorization_endpoint,
            &settings.device_verification_endpoint,
        ] {
            assert!(value.contains("/authorize/mgt/"));
            assert!(!value.contains("{appCode}"));
        }
        assert_eq!(
            settings.token_settings.authorization_code_time_to_live,
            chrono::Duration::minutes(5)
        );
    }
}
