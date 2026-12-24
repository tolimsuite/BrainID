mod support;

use std::sync::Arc;

use brainid_protocol_oidc::authorization::OAuth2Authorization;
use brainid_protocol_oidc::error::error_codes;
use brainid_protocol_oidc::providers::{TokenRevocationOutcome, TokenRevocationProvider};
use brainid_protocol_oidc::request::{ClientPrincipal, TokenRevocationRequest};
use brainid_protocol_oidc::services::{AuthorizationService, InMemoryAuthorizationService};
use brainid_protocol_oidc::token::{
    OAuth2AccessToken, OAuth2AuthorizationCode, OAuth2RefreshToken, TokenKind,
};
use support::*;

fn fixture() -> (
    Arc<InMemoryAuthorizationService>,
    brainid_protocol_oidc::client::RegisteredClient,
) {
    let client = client(
        &["authorization_code", "refresh_token"],
        &["openid"],
        "https://app.example.com/callback",
    );
    let authorization = OAuth2Authorization::new(
        "registered-client-id",
        "alice",
        "authorization_code",
        scopes(&["openid"]),
    )
    .with_id("authorization-id")
    .with_authorization_code(OAuth2AuthorizationCode::new("code", None, None))
    .with_access_token(OAuth2AccessToken::bearer(
        "access",
        None,
        None,
        scopes(&["openid"]),
    ))
    .with_refresh_token(OAuth2RefreshToken::new("refresh", None, None));
    let service = Arc::new(InMemoryAuthorizationService::new());
    service.save(&authorization).unwrap();
    (service, client)
}

#[test]
fn revoking_refresh_token_invalidates_access_token_and_code() {
    let (service, client) = fixture();
    let provider = TokenRevocationProvider::new(service.clone());
    let request = TokenRevocationRequest::new(
        "refresh",
        None,
        Some(ClientPrincipal::authenticated(
            client,
            "client_secret_basic",
        )),
    );
    let outcome = provider.authenticate(&request).unwrap();
    assert_eq!(
        outcome,
        TokenRevocationOutcome::Revoked(TokenKind::RefreshToken)
    );
    let stored = service.find_by_id("authorization-id").unwrap().unwrap();
    assert!(stored.refresh_token().unwrap().is_invalidated());
    assert!(stored.access_token().unwrap().is_invalidated());
    assert!(stored.authorization_code().unwrap().is_invalidated());
}

#[test]
fn revoking_access_token_only_invalidates_the_access_token() {
    let (service, client) = fixture();
    let provider = TokenRevocationProvider::new(service.clone());
    let request = TokenRevocationRequest::new(
        "access",
        Some("access_token".into()),
        Some(ClientPrincipal::authenticated(
            client,
            "client_secret_basic",
        )),
    );
    let outcome = provider.authenticate(&request).unwrap();
    assert_eq!(
        outcome,
        TokenRevocationOutcome::Revoked(TokenKind::AccessToken)
    );
    let stored = service.find_by_id("authorization-id").unwrap().unwrap();
    assert!(stored.access_token().unwrap().is_invalidated());
    assert!(!stored.refresh_token().unwrap().is_invalidated());
    assert!(!stored.authorization_code().unwrap().is_invalidated());
}

#[test]
fn unknown_token_returns_not_found_without_error() {
    let (service, client) = fixture();
    let provider = TokenRevocationProvider::new(service);
    let request = TokenRevocationRequest::new(
        "missing",
        None,
        Some(ClientPrincipal::authenticated(
            client,
            "client_secret_basic",
        )),
    );
    assert_eq!(
        provider.authenticate(&request).unwrap(),
        TokenRevocationOutcome::NotFound
    );
}

#[test]
fn revoking_a_retired_refresh_token_succeeds_without_revoking_the_current_tokens() {
    let (service, client) = fixture();
    let mut authorization = service.find_by_id("authorization-id").unwrap().unwrap();
    authorization
        .tokens
        .previous_refresh_tokens
        .push(OAuth2RefreshToken::new("retired", None, None));
    service.save(&authorization).unwrap();
    let provider = TokenRevocationProvider::new(service.clone());
    let request = TokenRevocationRequest::new(
        "retired",
        None,
        Some(ClientPrincipal::authenticated(
            client,
            "client_secret_basic",
        )),
    );
    assert_eq!(
        provider.authenticate(&request).unwrap(),
        TokenRevocationOutcome::NotFound
    );
    let stored = service.find_by_id("authorization-id").unwrap().unwrap();
    assert!(!stored.refresh_token().unwrap().is_invalidated());
    assert!(!stored.access_token().unwrap().is_invalidated());
}

#[test]
fn rejects_revocation_from_another_client() {
    let (service, mut client) = fixture();
    client.id = "other-client".into();
    let provider = TokenRevocationProvider::new(service.clone());
    let request = TokenRevocationRequest::new(
        "refresh",
        None,
        Some(ClientPrincipal::authenticated(
            client,
            "client_secret_basic",
        )),
    );
    let error = provider.authenticate(&request).unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_CLIENT));
    let stored = service.find_by_id("authorization-id").unwrap().unwrap();
    assert!(!stored.refresh_token().unwrap().is_invalidated());
}

#[test]
fn rejects_unauthenticated_client() {
    let (service, client) = fixture();
    let provider = TokenRevocationProvider::new(service);
    let request = TokenRevocationRequest::new(
        "refresh",
        None,
        Some(ClientPrincipal::unauthenticated(client, "none")),
    );
    let error = provider.authenticate(&request).unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_CLIENT));
}
