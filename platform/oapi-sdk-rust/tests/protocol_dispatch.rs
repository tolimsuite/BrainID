mod common;

use std::str::FromStr;

use brainid_oapi_sdk::{
    BrainIDAuth, BrainIDError, LogoutStore, ProtocolKind, Session, SessionStore,
};
use serde_json::json;

use common::{build_auth, test_config};

const FIXTURE_CERT_PEM: &str = include_str!("../../contract-fixtures/saml-test-cert.pem");

#[test]
fn protocol_config_parsing_defaults_and_derived_values() {
    assert_eq!(ProtocolKind::default(), ProtocolKind::Oidc);
    assert_eq!(ProtocolKind::parse("OIDC"), Some(ProtocolKind::Oidc));
    assert_eq!(ProtocolKind::parse("Saml"), Some(ProtocolKind::Saml));
    assert_eq!(ProtocolKind::parse("cas"), Some(ProtocolKind::Cas));
    assert_eq!(ProtocolKind::parse("JWT"), Some(ProtocolKind::Jwt));
    assert_eq!(ProtocolKind::parse(" form "), Some(ProtocolKind::Form));
    assert_eq!(ProtocolKind::parse("ldap"), None);
    assert_eq!(ProtocolKind::from_str("SAML").unwrap(), ProtocolKind::Saml);
    assert!(ProtocolKind::from_str("ldap").is_err());
    assert_eq!(ProtocolKind::Cas.to_string(), "cas");
    assert_eq!(
        serde_json::to_value(ProtocolKind::Jwt).unwrap(),
        json!("jwt")
    );
    assert_eq!(
        serde_json::from_value::<ProtocolKind>(json!("form")).unwrap(),
        ProtocolKind::Form
    );

    let base = test_config("https://auth.example.com");
    assert_eq!(base.protocol, "oidc");
    assert_eq!(base.protocol_kind(), ProtocolKind::Oidc);
    assert_eq!(base.saml_name_id_format, "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified");
    assert!(base.saml_require_signature);
    assert_eq!(base.form_username_field, "username");
    assert_eq!(base.form_password_field, "password");
    assert_eq!(base.form_subject_field, "");
    assert_eq!(base.cas_service_url(), base.redirect_uri);
    assert_eq!(base.saml_sp_entity_id(), base.redirect_uri);
    assert_eq!(base.saml_acs_url(), base.redirect_uri);
    assert_eq!(
        base.saml_idp_entity_id(),
        "https://auth.example.com/connect/demo/saml"
    );
    assert_eq!(
        base.saml_idp_sso_url(),
        "https://auth.example.com/connect/demo/saml/sso"
    );
    assert_eq!(
        base.saml_idp_metadata_url(),
        "https://auth.example.com/connect/demo/saml/metadata"
    );
    assert_eq!(
        base.jwt_issuer(),
        "https://auth.example.com/connect/demo/jwt/sso"
    );
    assert_eq!(
        base.cas_service_validate_endpoint(),
        "https://auth.example.com/connect/demo/cas/p3/serviceValidate"
    );

    let mut overridden = base.clone();
    overridden.auth_internal_base_url = "http://internal.local:1990/".to_string();
    overridden.cas_service_url = "https://sp.example.com/cas".to_string();
    overridden.saml_sp_entity_id = "https://sp.example.com/sp".to_string();
    overridden.saml_acs_url = "https://sp.example.com/acs".to_string();
    overridden.saml_idp_entity_id = "https://idp.example.com".to_string();
    overridden.saml_idp_sso_url = "https://idp.example.com/sso".to_string();
    overridden.saml_idp_metadata_url = "https://idp.example.com/metadata".to_string();
    overridden.saml_name_id_format = String::new();
    overridden.saml_idp_certificate = FIXTURE_CERT_PEM.to_string();
    overridden.saml_sp_private_key = "private-key-secret".to_string();
    overridden.saml_sp_encryption_private_key = "encryption-key-secret".to_string();
    overridden.form_username_field = String::new();
    overridden.form_password_field = String::new();
    let normalized = overridden.validated().unwrap();
    assert_eq!(normalized.cas_service_url(), "https://sp.example.com/cas");
    assert_eq!(normalized.saml_sp_entity_id(), "https://sp.example.com/sp");
    assert_eq!(normalized.saml_acs_url(), "https://sp.example.com/acs");
    assert_eq!(normalized.saml_idp_entity_id(), "https://idp.example.com");
    assert_eq!(normalized.saml_idp_sso_url(), "https://idp.example.com/sso");
    assert_eq!(
        normalized.saml_idp_metadata_url(),
        "https://idp.example.com/metadata"
    );
    assert_eq!(
        normalized.saml_name_id_format(),
        "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified"
    );
    assert_eq!(normalized.form_username_field(), "username");
    assert_eq!(normalized.form_password_field(), "password");
    assert_eq!(
        normalized.cas_service_validate_endpoint(),
        "http://internal.local:1990/connect/demo/cas/p3/serviceValidate"
    );
    let debug = format!("{normalized:?}");
    assert!(!debug.contains("private-key-secret"));
    assert!(!debug.contains("encryption-key-secret"));
    assert!(debug.contains("<redacted>"));

    // protocols are normalized case-insensitively.
    for (raw, expected) in [
        ("OIDC", ProtocolKind::Oidc),
        ("SAML", ProtocolKind::Saml),
        ("CAS", ProtocolKind::Cas),
        ("Form", ProtocolKind::Form),
    ] {
        let mut config = base.clone();
        config.protocol = raw.to_string();
        let validated = config.validated().unwrap();
        assert_eq!(validated.protocol, expected.as_str());
        assert_eq!(validated.protocol_kind(), expected);
    }
    let mut empty_protocol = base.clone();
    empty_protocol.protocol = String::new();
    let validated = empty_protocol.validated().unwrap();
    assert_eq!(validated.protocol, "oidc");

    let mut jwt_config = base.clone();
    jwt_config.protocol = "JWT".to_string();
    jwt_config.jwt_public_key = FIXTURE_CERT_PEM.to_string();
    let validated = jwt_config.clone().validated().unwrap();
    assert_eq!(validated.protocol, "jwt");
    assert!(BrainIDAuth::new(jwt_config).is_ok());

    let mut invalid_protocol = base.clone();
    invalid_protocol.protocol = "ldap".to_string();
    assert!(matches!(
        invalid_protocol.validate().unwrap_err(),
        BrainIDError::ConfigError(_)
    ));

    let mut missing_jwt_key = base.clone();
    missing_jwt_key.protocol = "jwt".to_string();
    assert!(matches!(
        missing_jwt_key.validate().unwrap_err(),
        BrainIDError::ConfigError(_)
    ));

    let mut invalid_jwt_key = base.clone();
    invalid_jwt_key.protocol = "jwt".to_string();
    invalid_jwt_key.jwt_public_key = "not a key".to_string();
    assert!(matches!(
        invalid_jwt_key.validate().unwrap_err(),
        BrainIDError::ConfigError(_)
    ));

    // Optional SAML URL validation.
    let mut invalid_metadata = base.clone();
    invalid_metadata.saml_idp_metadata_url = "not-a-url".to_string();
    assert!(matches!(
        invalid_metadata.validate().unwrap_err(),
        BrainIDError::ConfigError(_)
    ));
    let mut invalid_cas = base.clone();
    invalid_cas.cas_service_url = "relative/path".to_string();
    assert!(matches!(
        invalid_cas.validate().unwrap_err(),
        BrainIDError::ConfigError(_)
    ));
}

#[tokio::test]
async fn non_oidc_local_logout_redirects_to_plain_connect_logout() {
    let base = test_config("https://auth.example.com");
    for protocol in ["cas", "form"] {
        let mut config = base.clone();
        config.protocol = protocol.to_string();
        let stores = build_auth(config);
        let session = Session {
            session_id: "s-non-oidc".to_string(),
            subject: "user-1".to_string(),
            sid: Some("sid-1".to_string()),
            id_token: "id-token-should-be-ignored".to_string(),
            access_token: String::new(),
            refresh_token: None,
            claims: serde_json::Map::new(),
            created_at: 1,
            last_accessed_at: 1,
            expires_at: u64::MAX,
        };
        stores.sessions.save_session(session).await.unwrap();
        assert_eq!(
            stores.auth.logout_redirect_url(Some("id-token-should-be-ignored")),
            "https://auth.example.com/connect/logout"
        );
        let response = stores.auth.handle_local_logout(Some("s-non-oidc")).await;
        assert_eq!(response.status, 302);
        assert_eq!(
            response.header("location"),
            Some("https://auth.example.com/connect/logout")
        );
        assert!(response.header("location").unwrap().find('?').is_none());
        assert!(stores.sessions.get_session("s-non-oidc").await.unwrap().is_none());
        assert!(stores.logout.revoked_sid("sid-1").await.unwrap());
    }

    // JWT with valid public key also redirects plainly despite session.id_token being set.
    let mut jwt_config = base.clone();
    jwt_config.protocol = "jwt".to_string();
    jwt_config.jwt_public_key = FIXTURE_CERT_PEM.to_string();
    let stores = build_auth(jwt_config);
    let session = Session {
        session_id: "s-jwt".to_string(),
        subject: "user-jwt".to_string(),
        sid: None,
        id_token: "jwt-token-value".to_string(),
        access_token: String::new(),
        refresh_token: None,
        claims: serde_json::Map::new(),
        created_at: 1,
        last_accessed_at: 1,
        expires_at: u64::MAX,
    };
    stores.sessions.save_session(session).await.unwrap();
    let response = stores.auth.handle_local_logout(Some("s-jwt")).await;
    assert_eq!(response.status, 302);
    assert_eq!(
        response.header("location"),
        Some("https://auth.example.com/connect/logout")
    );
    assert!(stores.logout.revoked_subject("user-jwt").await.unwrap());

    // OIDC still appends RP-initiated logout parameters.
    let oidc_stores = build_auth(base.clone());
    let oidc_url = oidc_stores.auth.logout_redirect_url(Some("id-token-oidc"));
    assert!(oidc_url.starts_with("https://auth.example.com/connect/logout?"));
    assert!(oidc_url.contains("id_token_hint=id-token-oidc"));
}
