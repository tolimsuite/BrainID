mod support;

use std::sync::Arc;

use brainid_protocol_oidc::authorization::{
    AuthorizationRequest, OAuth2Authorization, STATE_ATTRIBUTE,
};
use brainid_protocol_oidc::constants::OIDC_PROTOCOL_CACHE_PREFIX;
use brainid_protocol_oidc::error::error_codes;
use brainid_protocol_oidc::principal::{FactorAuthority, PrincipalAuthentication, UserPrincipal};
use brainid_protocol_oidc::providers::AuthorizationCodeAuthenticationProvider;
use brainid_protocol_oidc::request::{AuthorizationCodeGrantRequest, ClientPrincipal};
use brainid_protocol_oidc::services::{
    AuthorizationService, InMemoryAuthorizationService, generate_key,
};
use brainid_protocol_oidc::token::OAuth2AuthorizationCode;
use chrono::{Duration, Utc};
use serde_json::Value;
use support::*;

const CODE: &str = "authorization-code";
const REDIRECT_URI: &str = "https://app.example.com/callback";

fn registered_client() -> brainid_protocol_oidc::client::RegisteredClient {
    client(
        &["authorization_code", "refresh_token"],
        &["read"],
        REDIRECT_URI,
    )
}

fn authentication() -> AuthorizationCodeGrantRequest {
    let client_principal = ClientPrincipal::authenticated(registered_client(), "none");
    AuthorizationCodeGrantRequest::new(CODE, Some(client_principal), Some(REDIRECT_URI.into()))
}

fn authorization() -> OAuth2Authorization {
    let now = Utc::now();
    let request = AuthorizationRequest::authorization_code("client-id")
        .authorization_uri("https://sso.example.com/oauth2/authorize")
        .redirect_uri(REDIRECT_URI)
        .scopes(["read"])
        .state("state");
    let principal = PrincipalAuthentication::authenticated(UserPrincipal::new("user-1", "alice"));
    OAuth2Authorization::new(
        "registered-client-id",
        "alice",
        "authorization_code",
        scopes(&["read"]),
    )
    .with_id("authorization-id")
    .with_attribute(STATE_ATTRIBUTE, "state")
    .with_authorization_request(&request)
    .unwrap()
    .with_principal_authentication(&principal)
    .unwrap()
    .with_authorization_code(OAuth2AuthorizationCode::new(
        CODE,
        Some(now),
        Some(now + Duration::seconds(300)),
    ))
}

fn provider(
    service: Arc<InMemoryAuthorizationService>,
    generator: Arc<ScriptedGenerator>,
    lock: Arc<RecordingLock>,
) -> AuthorizationCodeAuthenticationProvider {
    AuthorizationCodeAuthenticationProvider::new(service, generator, lock)
}

#[test]
fn rejects_exchange_when_another_request_holds_the_code_lease() {
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::contended());
    let provider = provider(service.clone(), generator.clone(), lock.clone());
    let error = provider.authenticate(&authentication()).unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    assert_eq!(service.find_by_id("authorization-id").unwrap(), None);
    assert_eq!(generator.call_count(), 0);
    assert_eq!(lock.unlock_count(), 0);
}

#[test]
fn uses_a_hash_of_the_code_for_the_lease_and_releases_it() {
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider = provider(service, generator, lock.clone());
    let error = provider.authenticate(&authentication()).unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    let (key, ttl) = lock.last_try().expect("lease attempted");
    assert_eq!(
        key,
        format!(
            "{OIDC_PROTOCOL_CACHE_PREFIX}authorization_code_exchange_lock:{}",
            generate_key(CODE)
        )
    );
    assert!(!key.contains(CODE));
    assert_eq!(ttl, Duration::seconds(30));
    assert_eq!(
        lock.unlock_calls.lock().unwrap().as_slice(),
        &[(key.clone(), "lease-token".to_string())]
    );
}

#[test]
fn completes_a_valid_exchange_and_releases_the_lease() {
    let service = Arc::new(InMemoryAuthorizationService::new());
    service.save(&authorization()).unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider = provider(service.clone(), generator.clone(), lock.clone());
    let result = provider.authenticate(&authentication()).unwrap();
    assert_eq!(result.access_token.token_value, "access-token");
    let saved = service.find_by_id("authorization-id").unwrap().unwrap();
    assert!(saved.authorization_code().unwrap().is_invalidated());
    assert_eq!(
        saved.access_token().unwrap().token.token_value,
        "access-token"
    );
    assert_eq!(
        saved.refresh_token().unwrap().token.token_value,
        "refresh-token"
    );
    assert_eq!(lock.unlock_count(), 1);
    assert_eq!(generator.call_count(), 2);
}

#[test]
fn invalidates_the_code_when_the_exchanging_client_does_not_match() {
    let service = Arc::new(InMemoryAuthorizationService::new());
    service.save(&authorization()).unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider = provider(service.clone(), generator, lock);
    let mut other_client = registered_client();
    other_client.client_id = "other-client".into();
    let client_principal = ClientPrincipal::authenticated(other_client, "none");
    let request =
        AuthorizationCodeGrantRequest::new(CODE, Some(client_principal), Some(REDIRECT_URI.into()));
    let error = provider.authenticate(&request).unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    let saved = service.find_by_id("authorization-id").unwrap().unwrap();
    assert!(saved.authorization_code().unwrap().is_invalidated());
}

#[test]
fn rejects_redirect_uri_mismatch_without_consuming_the_code() {
    let service = Arc::new(InMemoryAuthorizationService::new());
    service.save(&authorization()).unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider = provider(service.clone(), generator, lock);
    let client_principal = ClientPrincipal::authenticated(registered_client(), "none");
    let request = AuthorizationCodeGrantRequest::new(
        CODE,
        Some(client_principal),
        Some("https://app.example.com/other".into()),
    );
    let error = provider.authenticate(&request).unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    let saved = service.find_by_id("authorization-id").unwrap().unwrap();
    assert!(!saved.authorization_code().unwrap().is_invalidated());
}

#[test]
fn id_token_exchange_hashes_the_latest_session_id_and_returns_id_token() {
    let service = Arc::new(InMemoryAuthorizationService::new());
    let issued_at = Utc::now();
    let request = AuthorizationRequest::authorization_code("client-id")
        .redirect_uri(REDIRECT_URI)
        .scopes(["openid"])
        .state("state");
    let principal = PrincipalAuthentication::authenticated(UserPrincipal::new("user-1", "alice"))
        .with_authorities(vec![FactorAuthority::password(Some(issued_at))]);
    let authorization = OAuth2Authorization::new(
        "registered-client-id",
        "alice",
        "authorization_code",
        scopes(&["openid"]),
    )
    .with_id("authorization-id")
    .with_authorization_request(&request)
    .unwrap()
    .with_principal_authentication(&principal)
    .unwrap()
    .with_authorization_code(OAuth2AuthorizationCode::new(
        CODE,
        Some(issued_at),
        Some(issued_at + Duration::seconds(300)),
    ));
    service.save(&authorization).unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let sessions = Arc::new(SessionFixture(vec![
        brainid_protocol_oidc::principal::SessionInformation::new(
            "alice",
            "older-session",
            issued_at,
        ),
        brainid_protocol_oidc::principal::SessionInformation::new(
            "alice",
            "raw-session-id",
            issued_at + Duration::seconds(10),
        ),
    ]));
    let provider = AuthorizationCodeAuthenticationProvider::new(service, generator.clone(), lock)
        .with_session_registry(sessions);
    let client_principal = ClientPrincipal::authenticated(
        client(
            &["authorization_code", "refresh_token"],
            &["openid"],
            REDIRECT_URI,
        ),
        "none",
    );
    let request =
        AuthorizationCodeGrantRequest::new(CODE, Some(client_principal), Some(REDIRECT_URI.into()));
    let result = provider.authenticate(&request).unwrap();
    assert_eq!(
        result.additional_parameters["id_token"],
        Value::String("id-token".into())
    );
    let calls = generator.calls.lock().unwrap();
    let id_call = calls
        .iter()
        .find(|call| call.token_type == "id_token")
        .unwrap();
    assert_eq!(
        id_call.session_id.as_deref(),
        Some(brainid_protocol_oidc::principal::hash_session_id("raw-session-id").as_str())
    );
}

#[test]
fn returns_server_error_when_access_token_generation_fails() {
    let service = Arc::new(InMemoryAuthorizationService::new());
    service.save(&authorization()).unwrap();
    let generator = Arc::new(ScriptedGenerator {
        access_token: None,
        ..ScriptedGenerator::standard()
    });
    let lock = Arc::new(RecordingLock::granted());
    let provider = provider(service, generator, lock);
    let error = provider.authenticate(&authentication()).unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::SERVER_ERROR));
}

#[test]
fn rejects_unauthenticated_client() {
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider = provider(service, generator, lock.clone());
    let client_principal = ClientPrincipal::unauthenticated(registered_client(), "none");
    let request = AuthorizationCodeGrantRequest::new(CODE, Some(client_principal), None);
    let error = provider.authenticate(&request).unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_CLIENT));
    assert_eq!(lock.try_calls.lock().unwrap().len(), 0);
}
