mod support;

use std::collections::{BTreeMap, BTreeSet};

use brainid_protocol_oidc::constants::token_types;
use brainid_protocol_oidc::principal::{
    FactorAuthority, PrincipalAuthentication, SessionInformation, UserPrincipal,
};
use brainid_protocol_oidc::request::ImplicitRequestToken;
use brainid_protocol_oidc::token_customizer::{TokenCustomizationContext, TokenCustomizer};
use serde_json::Value;
use support::instant;

#[test]
fn generates_id_token_auth_time_from_identity_provider_factor_authority() {
    let issued_at = instant("2026-01-01T00:00:00Z");
    let authenticated_at = instant("2025-12-31T23:59:00Z");
    let principal = PrincipalAuthentication::authenticated(UserPrincipal::new("user-1", "alice"))
        .with_authorities(vec![FactorAuthority::from_authority(
            "FACTOR_FEISHU_OAUTH",
            Some(authenticated_at),
        )])
        .with_identity_provider("FEISHU_OAUTH", "feishu", "FACTOR_FEISHU_OAUTH");
    let factor = principal
        .authorities
        .iter()
        .find(|authority| authority.authority == "FACTOR_FEISHU_OAUTH")
        .unwrap();
    let request = ImplicitRequestToken::new(
        "https://sso.example.com/oauth2/authorize",
        "client-id",
        principal.clone(),
        Some("https://app.example.com/callback".into()),
        Some("state".into()),
        Some(BTreeSet::from(["openid".to_string()])),
        BTreeSet::from(["id_token".to_string()]),
        None,
        Some(BTreeMap::new()),
    );
    let session = SessionInformation::new("alice", "hashed-session-id", issued_at);
    let scopes = BTreeSet::from(["openid".to_string()]);
    let mut claims = BTreeMap::new();
    let context = TokenCustomizationContext {
        token_type: token_types::ID_TOKEN,
        authorized_scopes: &scopes,
        principal: Some(&principal),
        authorization: None,
        implicit_request: Some(&request),
        session_information: Some(&session),
        issued_at: Some(issued_at),
    };
    TokenCustomizer::new()
        .customize(&context, &mut claims)
        .unwrap();
    assert_eq!(
        claims["auth_time"],
        Value::from(factor.issued_at.unwrap().timestamp())
    );
    assert_eq!(claims["sid"], "hashed-session-id");
    assert_eq!(claims["user_type"], "user");
}

#[test]
fn fails_without_factor_authority_when_implicit_id_token_needs_auth_time() {
    let now = instant("2026-01-01T00:00:00Z");
    let principal = PrincipalAuthentication::with_username("alice");
    let request = ImplicitRequestToken::new(
        "https://sso.example.com/oauth2/authorize",
        "client-id",
        principal.clone(),
        None,
        None,
        Some(BTreeSet::from(["openid".to_string()])),
        BTreeSet::from(["id_token".to_string()]),
        None,
        Some(BTreeMap::new()),
    );
    let session = SessionInformation::new("alice", "hashed-session-id", now);
    let scopes = BTreeSet::from(["openid".to_string()]);
    let mut claims = BTreeMap::new();
    let context = TokenCustomizationContext {
        token_type: token_types::ID_TOKEN,
        authorized_scopes: &scopes,
        principal: Some(&principal),
        authorization: None,
        implicit_request: Some(&request),
        session_information: Some(&session),
        issued_at: Some(now),
    };
    let error = TokenCustomizer::new()
        .customize(&context, &mut claims)
        .unwrap_err();
    assert_eq!(error.error_code(), None);
    assert_eq!(error.to_string(), "authenticationTime cannot be null");
}
