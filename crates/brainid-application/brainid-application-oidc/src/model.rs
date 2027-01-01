use chrono::Duration;
use serde::{Deserialize, Serialize};

use crate::jwk::RsaJwk;

#[derive(Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OidcProtocolConfig {
    pub app_id: String,
    pub app_name: String,
    pub client_id: String,
    pub client_secret: String,
    pub app_code: String,
    pub app_template: String,
    pub client_auth_methods: Vec<String>,
    pub auth_grant_types: Vec<String>,
    pub response_types: Vec<String>,
    pub redirect_uris: Vec<String>,
    pub post_logout_redirect_uris: Vec<String>,
    pub grant_scopes: Vec<String>,
    pub require_auth_consent: Option<bool>,
    pub require_proof_key: Option<bool>,
    pub token_endpoint_auth_signing_algorithm: Option<String>,
    #[serde(with = "brainid_application_core::duration")]
    pub authorization_code_time_to_live: Option<Duration>,
    #[serde(with = "brainid_application_core::duration")]
    pub device_code_time_to_live: Option<Duration>,
    #[serde(with = "brainid_application_core::duration")]
    pub refresh_token_time_to_live: Option<Duration>,
    #[serde(with = "brainid_application_core::duration")]
    pub id_token_time_to_live: Option<Duration>,
    #[serde(with = "brainid_application_core::duration")]
    pub access_token_time_to_live: Option<Duration>,
    pub id_token_signature_algorithm: Option<String>,
    pub access_token_format: Option<String>,
    pub reuse_refresh_token: Option<bool>,
    pub jwks: Vec<RsaJwk>,
    pub configured: Option<bool>,
}

impl std::fmt::Debug for OidcProtocolConfig {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("OidcProtocolConfig")
            .field("app_id", &self.app_id)
            .field("app_code", &self.app_code)
            .field("client_id", &self.client_id)
            .field(
                "client_secret",
                &(!self.client_secret.is_empty()).then_some("[redacted]"),
            )
            .field("jwks", &self.jwks.len())
            .field("configured", &self.configured)
            .finish_non_exhaustive()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_camel_case_and_iso_durations() {
        let config = OidcProtocolConfig {
            app_id: "app-1".to_string(),
            app_name: "OIDC app".to_string(),
            client_id: "client".to_string(),
            client_secret: "secret".to_string(),
            app_code: "oidc-app".to_string(),
            app_template: "oidc".to_string(),
            client_auth_methods: vec!["client_secret_basic".to_string()],
            auth_grant_types: vec!["authorization_code".to_string()],
            response_types: vec!["code".to_string()],
            redirect_uris: vec!["https://app.example.com/callback".to_string()],
            post_logout_redirect_uris: vec!["https://app.example.com/logout".to_string()],
            grant_scopes: vec!["openid".to_string(), "profile".to_string()],
            require_auth_consent: Some(true),
            require_proof_key: Some(false),
            token_endpoint_auth_signing_algorithm: Some("RS256".to_string()),
            authorization_code_time_to_live: Some(Duration::minutes(5)),
            device_code_time_to_live: Some(Duration::minutes(5)),
            refresh_token_time_to_live: Some(Duration::minutes(30)),
            id_token_time_to_live: Some(Duration::minutes(30)),
            access_token_time_to_live: Some(Duration::minutes(20)),
            id_token_signature_algorithm: Some("RS256".to_string()),
            access_token_format: Some("reference".to_string()),
            reuse_refresh_token: Some(false),
            jwks: Vec::new(),
            configured: Some(true),
        };
        let json = serde_json::to_value(&config).expect("oidc protocol config serializes");
        assert_eq!(json["appId"], "app-1");
        assert_eq!(json["clientAuthMethods"][0], "client_secret_basic");
        assert_eq!(json["grantScopes"][1], "profile");
        assert_eq!(json["requireAuthConsent"], true);
        assert_eq!(json["refreshTokenTimeToLive"], "PT30M");
        assert_eq!(json["accessTokenTimeToLive"], "PT20M");
        assert_eq!(json["jwks"], serde_json::json!([]));
        let decoded: OidcProtocolConfig =
            serde_json::from_value(json).expect("oidc protocol config deserializes");
        assert_eq!(decoded, config);
    }

    #[test]
    fn defaults_collections_to_empty() {
        let config = OidcProtocolConfig::default();
        assert!(config.redirect_uris.is_empty());
        assert!(config.post_logout_redirect_uris.is_empty());
        assert!(config.grant_scopes.is_empty());
        assert!(config.client_auth_methods.is_empty());
        assert!(config.response_types.is_empty());
        assert!(config.jwks.is_empty());
    }
}
