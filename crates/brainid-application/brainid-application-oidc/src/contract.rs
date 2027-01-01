use brainid_application_core::validation::{is_http_url, is_valid_url};
use brainid_communal::enums::app::AuthorizationType;
use brainid_communal::validation::ValidationViolation;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppOidcStandardSaveConfigParam {
    pub auth_grant_types: Option<Vec<String>>,
    pub redirect_uris: Option<Vec<String>>,
    pub post_logout_redirect_uris: Vec<String>,
    pub init_login_url: Option<String>,
    pub grant_scopes: Option<Vec<String>>,
    pub client_auth_methods: Vec<String>,
    pub require_proof_key: Option<bool>,
    #[serde(deserialize_with = "brainid_application_core::numeric::deserialize_optional_i64")]
    pub access_token_time_to_live: Option<i64>,
    pub access_token_format: Option<String>,
    #[serde(deserialize_with = "brainid_application_core::numeric::deserialize_optional_i64")]
    pub refresh_token_time_to_live: Option<i64>,
    #[serde(deserialize_with = "brainid_application_core::numeric::deserialize_optional_i64")]
    pub authorization_code_time_to_live: Option<i64>,
    #[serde(deserialize_with = "brainid_application_core::numeric::deserialize_optional_i64")]
    pub device_code_time_to_live: Option<i64>,
    #[serde(deserialize_with = "brainid_application_core::numeric::deserialize_optional_i64")]
    pub id_token_time_to_live: Option<i64>,
    pub id_token_signature_algorithm: Option<String>,
    pub token_endpoint_auth_signing_algorithm: Option<String>,
    pub reuse_refresh_token: Option<bool>,
    pub require_auth_consent: Option<bool>,
}

impl Default for AppOidcStandardSaveConfigParam {
    fn default() -> Self {
        Self {
            auth_grant_types: None,
            redirect_uris: None,
            post_logout_redirect_uris: Vec::new(),
            init_login_url: None,
            grant_scopes: None,
            client_auth_methods: Vec::new(),
            require_proof_key: Some(true),
            access_token_time_to_live: None,
            access_token_format: None,
            refresh_token_time_to_live: None,
            authorization_code_time_to_live: None,
            device_code_time_to_live: None,
            id_token_time_to_live: None,
            id_token_signature_algorithm: None,
            token_endpoint_auth_signing_algorithm: None,
            reuse_refresh_token: None,
            require_auth_consent: None,
        }
    }
}

impl AppOidcStandardSaveConfigParam {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        match &self.auth_grant_types {
            None => violations.push(ValidationViolation::new(
                "authGrantTypes",
                "validation.application.oidc.grant_type.required",
            )),
            Some(values) => {
                for value in values {
                    if value.trim().is_empty() {
                        violations.push(ValidationViolation::new(
                            "authGrantTypes",
                            "validation.application.oidc.grant_type.required",
                        ));
                    }
                }
            }
        }
        match &self.redirect_uris {
            None => violations.push(ValidationViolation::new(
                "redirectUris",
                "validation.application.oidc.login_redirect_uri.required",
            )),
            Some(values) => {
                for value in values {
                    if value.trim().is_empty() {
                        violations.push(ValidationViolation::new(
                            "redirectUris",
                            "validation.application.oidc.login_redirect_uri.required",
                        ));
                    }
                    if !is_valid_url(value) {
                        violations.push(ValidationViolation::new(
                            "redirectUris",
                            "validation.application.oidc.login_redirect_uri.invalid",
                        ));
                    }
                }
            }
        }
        for value in &self.post_logout_redirect_uris {
            if value.trim().is_empty() {
                violations.push(ValidationViolation::new(
                    "postLogoutRedirectUris",
                    "validation.application.oidc.post_logout_redirect_uri.required",
                ));
            }
            if !is_valid_url(value) {
                violations.push(ValidationViolation::new(
                    "postLogoutRedirectUris",
                    "validation.application.oidc.post_logout_redirect_uri.invalid",
                ));
            }
        }
        if let Some(init_login_url) = self.init_login_url.as_deref()
            && !init_login_url.trim().is_empty()
            && !is_http_url(init_login_url)
        {
            violations.push(ValidationViolation::new(
                "initLoginUrl",
                "validation.application.oidc.init_login_url.invalid",
            ));
        }
        if self.grant_scopes.is_none() {
            violations.push(ValidationViolation::new(
                "grantScopes",
                "validation.application.oidc.scope.required",
            ));
        }
        if self.access_token_time_to_live.is_none() {
            violations.push(ValidationViolation::new(
                "accessTokenTimeToLive",
                "validation.application.oidc.access_token_ttl.required",
            ));
        }
        if self.refresh_token_time_to_live.is_none() {
            violations.push(ValidationViolation::new(
                "refreshTokenTimeToLive",
                "validation.application.oidc.refresh_token_ttl.required",
            ));
        }
        if self.authorization_code_time_to_live.is_none() {
            violations.push(ValidationViolation::new(
                "authorizationCodeTimeToLive",
                "validation.application.oidc.authorization_code_ttl.required",
            ));
        }
        if self.id_token_time_to_live.is_none() {
            violations.push(ValidationViolation::new(
                "idTokenTimeToLive",
                "validation.application.id_token_ttl.required",
            ));
        }
        if self
            .id_token_signature_algorithm
            .as_deref()
            .is_none_or(|value| value.trim().is_empty())
        {
            violations.push(ValidationViolation::new(
                "idTokenSignatureAlgorithm",
                "validation.application.oidc.id_token_signing_algorithm.required",
            ));
        }
        if violations.is_empty() {
            Ok(())
        } else {
            Err(violations)
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppOidcStandardConfigGetResult {
    pub init_login_url: Option<String>,
    pub authorization_type: Option<AuthorizationType>,
    pub auth_grant_types: Option<Vec<String>>,
    pub client_auth_methods: Option<Vec<String>>,
    pub redirect_uris: Option<Vec<String>>,
    pub post_logout_redirect_uris: Option<Vec<String>>,
    pub grant_scopes: Option<Vec<String>>,
    pub require_proof_key: Option<bool>,
    pub token_endpoint_auth_signing_algorithm: Option<String>,
    pub require_auth_consent: Option<bool>,
    pub access_token_time_to_live: Option<String>,
    pub refresh_token_time_to_live: Option<String>,
    pub authorization_code_time_to_live: Option<String>,
    pub device_code_time_to_live: Option<String>,
    pub id_token_time_to_live: Option<String>,
    pub id_token_signature_algorithm: Option<String>,
    pub protocol_endpoint: Option<AppOidcProtocolEndpoint>,
    pub access_token_format: Option<String>,
    pub reuse_refresh_token: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppOidcProtocolEndpoint {
    pub issuer: String,
    pub discovery_endpoint: String,
    pub userinfo_endpoint: String,
    pub jwks_endpoint: String,
    pub revoke_endpoint: String,
    pub token_endpoint: String,
    pub authorization_endpoint: String,
    pub end_session_endpoint: String,
}

#[cfg(test)]
mod tests {
    use super::*;

    fn valid_param() -> AppOidcStandardSaveConfigParam {
        AppOidcStandardSaveConfigParam {
            auth_grant_types: Some(vec!["authorization_code".to_string()]),
            redirect_uris: Some(vec!["https://app.example.com/callback".to_string()]),
            grant_scopes: Some(vec!["openid".to_string()]),
            access_token_time_to_live: Some(20),
            refresh_token_time_to_live: Some(30),
            authorization_code_time_to_live: Some(5),
            id_token_time_to_live: Some(30),
            id_token_signature_algorithm: Some("RS256".to_string()),
            ..AppOidcStandardSaveConfigParam::default()
        }
    }

    #[test]
    fn defaults_require_proof_key_to_true() {
        assert_eq!(
            AppOidcStandardSaveConfigParam::default().require_proof_key,
            Some(true)
        );
    }

    #[test]
    fn absent_proof_key_deserializes_as_true_but_null_stays_none() {
        let absent: AppOidcStandardSaveConfigParam =
            serde_json::from_str("{}").expect("empty json deserializes");
        assert_eq!(absent.require_proof_key, Some(true));
        let null: AppOidcStandardSaveConfigParam =
            serde_json::from_str("{ \"requireProofKey\": null }").expect("null deserializes");
        assert_eq!(null.require_proof_key, None);
    }

    #[test]
    fn rejects_non_http_and_credentialed_init_login_urls() {
        let mut param = valid_param();
        param.init_login_url = Some("javascript:alert(1)".to_string());
        let violations = param
            .validate()
            .expect_err("invalid init login URL is rejected");
        assert_eq!(
            violations[0].message_key(),
            "validation.application.oidc.init_login_url.invalid"
        );
        param.init_login_url = Some("https://user:pass@app.example.com/login".to_string());
        assert!(param.validate().is_err());
        param.init_login_url = Some("https://app.example.com/login".to_string());
        assert!(param.validate().is_ok());
        param.init_login_url = Some("   ".to_string());
        assert!(param.validate().is_ok());
    }

    #[test]
    fn validates_a_valid_parameter() {
        assert!(valid_param().validate().is_ok());
    }

    #[test]
    fn reports_all_missing_required_fields() {
        let violations = AppOidcStandardSaveConfigParam::default()
            .validate()
            .expect_err("empty param is rejected");
        let keys: Vec<_> = violations
            .iter()
            .map(|violation| violation.message_key())
            .collect();
        assert_eq!(
            keys,
            vec![
                "validation.application.oidc.grant_type.required",
                "validation.application.oidc.login_redirect_uri.required",
                "validation.application.oidc.scope.required",
                "validation.application.oidc.access_token_ttl.required",
                "validation.application.oidc.refresh_token_ttl.required",
                "validation.application.oidc.authorization_code_ttl.required",
                "validation.application.id_token_ttl.required",
                "validation.application.oidc.id_token_signing_algorithm.required",
            ]
        );
    }

    #[test]
    fn validates_redirect_uri_lists_and_blank_grant_types() {
        let mut param = valid_param();
        param.auth_grant_types = Some(vec![" ".to_string()]);
        param.redirect_uris = Some(vec!["not-a-url".to_string(), " ".to_string()]);
        param.post_logout_redirect_uris = vec!["not-a-url".to_string()];
        let violations = param.validate().expect_err("invalid values are rejected");
        let keys: Vec<_> = violations
            .iter()
            .map(|violation| violation.message_key())
            .collect();
        for expected in [
            "validation.application.oidc.grant_type.required",
            "validation.application.oidc.login_redirect_uri.required",
            "validation.application.oidc.login_redirect_uri.invalid",
            "validation.application.oidc.post_logout_redirect_uri.invalid",
        ] {
            assert!(keys.contains(&expected), "missing {expected}");
        }
    }

    #[test]
    fn accepts_numeric_string_time_to_live_values_from_the_form() {
        let param: AppOidcStandardSaveConfigParam = serde_json::from_value(serde_json::json!({
            "authGrantTypes": ["authorization_code"],
            "redirectUris": ["https://app.example.com/callback"],
            "accessTokenTimeToLive": "20",
            "refreshTokenTimeToLive": "60",
            "authorizationCodeTimeToLive": "5",
            "idTokenTimeToLive": "15"
        }))
        .unwrap();
        assert_eq!(param.access_token_time_to_live, Some(20));
        assert_eq!(param.refresh_token_time_to_live, Some(60));
        assert_eq!(param.authorization_code_time_to_live, Some(5));
        assert_eq!(param.id_token_time_to_live, Some(15));
    }

    #[test]
    fn deserializes_ttl_numbers_and_unknown_fields() {
        let json = serde_json::json!({
            "authGrantTypes": ["authorization_code"],
            "redirectUris": ["https://app.example.com/callback"],
            "grantScopes": ["openid"],
            "accessTokenTimeToLive": 20,
            "refreshTokenTimeToLive": 30,
            "authorizationCodeTimeToLive": 5,
            "idTokenTimeToLive": 30,
            "idTokenSignatureAlgorithm": "RS256",
            "unknown": true
        });
        let param: AppOidcStandardSaveConfigParam =
            serde_json::from_value(json).expect("oidc param deserializes");
        assert_eq!(param.access_token_time_to_live, Some(20));
        assert_eq!(param.require_proof_key, Some(true));
        assert!(param.validate().is_ok());
    }
}
