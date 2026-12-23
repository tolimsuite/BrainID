mod support;

use std::collections::{BTreeMap, BTreeSet};

use brainid_protocol_oidc::authorization::{
    AuthorizationRequest, OAuth2Authorization, STATE_ATTRIBUTE,
};
use brainid_protocol_oidc::principal::{
    AuthenticationDetails, FactorAuthority, PrincipalAuthentication, UserPrincipal,
};
use brainid_protocol_oidc::token::{OAuth2AccessToken, OAuth2AuthorizationCode, OidcIdToken};
use support::*;

#[test]
fn round_trips_authorization() {
    let issued_at = instant("2026-01-01T00:00:00Z");
    let authorization = OAuth2Authorization::new(
        "registered-client-id",
        "alice",
        "authorization_code",
        scopes(&["openid"]),
    )
    .with_id("authorization-id")
    .with_attribute(STATE_ATTRIBUTE, "state-value")
    .with_authorization_code(OAuth2AuthorizationCode::new(
        "code-value",
        Some(issued_at),
        Some(issued_at + chrono::Duration::seconds(300)),
    ))
    .with_access_token(OAuth2AccessToken::bearer(
        "access-token",
        Some(issued_at),
        Some(issued_at + chrono::Duration::seconds(300)),
        scopes(&["openid"]),
    ));
    let json = serde_json::to_string(&authorization).unwrap();
    let restored: OAuth2Authorization = serde_json::from_str(&json).unwrap();
    assert_eq!(restored.id, "authorization-id");
    assert_eq!(restored.registered_client_id, "registered-client-id");
    assert_eq!(restored.principal_name, "alice");
    assert_eq!(
        restored.authorized_scopes,
        BTreeSet::from(["openid".to_string()])
    );
    assert_eq!(restored.state(), Some("state-value"));
    assert_eq!(
        restored.authorization_code().unwrap().token.token_value,
        "code-value"
    );
    assert_eq!(
        restored.access_token().unwrap().token.token_value,
        "access-token"
    );
    assert_eq!(restored, authorization);
}

#[test]
fn round_trips_authorization_with_principal_details() {
    let principal = UserPrincipal::new("user-1", "alice");
    let authentication = PrincipalAuthentication::authenticated(principal.clone()).with_details(
        AuthenticationDetails {
            remote_address: Some("127.0.0.1".into()),
            session_id: Some("session-id".into()),
            authentication_time: Some(instant("2026-01-01T00:00:00Z")),
        },
    );
    let authorization = OAuth2Authorization::new(
        "registered-client-id",
        "alice",
        "authorization_code",
        scopes(&["openid"]),
    )
    .with_id("authorization-id")
    .with_principal_authentication(&authentication)
    .unwrap();
    let json = serde_json::to_string(&authorization).unwrap();
    let restored: OAuth2Authorization = serde_json::from_str(&json).unwrap();
    let restored_authentication = restored.principal_authentication().unwrap().unwrap();
    assert_eq!(restored_authentication.principal.id, "user-1");
    assert_eq!(
        restored_authentication
            .details
            .as_ref()
            .unwrap()
            .remote_address
            .as_deref(),
        Some("127.0.0.1")
    );
}

#[test]
fn round_trips_authorization_with_identity_provider_authentication() {
    let principal = UserPrincipal::new("user-1", "alice");
    let authentication = PrincipalAuthentication::authenticated(principal)
        .with_authorities(vec![FactorAuthority::from_authority(
            "FACTOR_FEISHU_OAUTH",
            None,
        )])
        .with_identity_provider("FEISHU_OAUTH", "feishu", "FACTOR_FEISHU_OAUTH");
    let authorization = OAuth2Authorization::new(
        "registered-client-id",
        "alice",
        "authorization_code",
        scopes(&["openid"]),
    )
    .with_id("authorization-id")
    .with_principal_authentication(&authentication)
    .unwrap();
    let json = serde_json::to_string(&authorization).unwrap();
    let restored: OAuth2Authorization = serde_json::from_str(&json).unwrap();
    let restored_authentication = restored.principal_authentication().unwrap().unwrap();
    assert_eq!(
        restored_authentication.provider_type.as_deref(),
        Some("FEISHU_OAUTH")
    );
    assert_eq!(
        restored_authentication.provider_id.as_deref(),
        Some("feishu")
    );
    assert_eq!(restored_authentication.principal.id, "user-1");
    assert_eq!(restored_authentication.authorities.len(), 1);
    assert_eq!(
        restored_authentication.authorities[0].authority,
        "FACTOR_FEISHU_OAUTH"
    );
}

#[test]
fn round_trips_tokens_and_ignores_unknown_fields() {
    let issued_at = instant("2026-01-01T00:00:00Z");
    let authorization = OAuth2Authorization::new(
        "registered-client-id",
        "alice",
        "authorization_code",
        BTreeSet::new(),
    )
    .with_id("authorization-id")
    .with_authorization_request(
        &AuthorizationRequest::authorization_code("client-id")
            .redirect_uri("https://app.example.com/callback"),
    )
    .unwrap()
    .with_id_token(OidcIdToken::new(
        "id-token",
        Some(issued_at),
        Some(issued_at + chrono::Duration::seconds(300)),
        BTreeMap::from([("sub".to_string(), serde_json::Value::String("alice".into()))]),
    ));
    let mut value = serde_json::to_value(&authorization).unwrap();
    value["unknownField"] = serde_json::json!("ignored");
    let restored: OAuth2Authorization = serde_json::from_value(value).unwrap();
    assert_eq!(restored.id_token().unwrap().token.token_value, "id-token");
    assert_eq!(
        restored.authorization_request().unwrap().unwrap().client_id,
        "client-id"
    );
}
