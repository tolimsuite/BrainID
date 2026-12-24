mod support;

use std::collections::{BTreeMap, BTreeSet};
use std::sync::Arc;

use brainid_protocol_oidc::client::{
    InMemoryRegisteredClientRepository, OidcClientConfig, registered_client_from_config,
};
use brainid_protocol_oidc::error::error_codes;
use brainid_protocol_oidc::principal::{
    PrincipalAuthentication, SessionInformation, hash_session_id,
};
use brainid_protocol_oidc::providers::ImplicitRequestAuthenticationProvider;
use brainid_protocol_oidc::request::{ImplicitAuthenticationResult, ImplicitRequestToken};
use brainid_protocol_oidc::services::{AuthorizationService, InMemoryAuthorizationService};
use chrono::Utc;
use serde_json::Value;
use support::*;

fn registered_client() -> brainid_protocol_oidc::client::RegisteredClient {
    client(
        &["implicit"],
        &["openid"],
        "https://app.example.com/callback",
    )
}

fn request(principal: PrincipalAuthentication, response_types: &[&str]) -> ImplicitRequestToken {
    ImplicitRequestToken::new(
        "https://sso.example.com/oauth2/authorize",
        "client-id",
        principal,
        Some("https://app.example.com/callback".into()),
        Some("state".into()),
        Some(scopes(&["openid"])),
        response_types
            .iter()
            .map(|value| (*value).to_string())
            .collect(),
        None,
        Some(BTreeMap::from([(
            "nonce".to_string(),
            Value::String("nonce-value".into()),
        )])),
    )
}

#[test]
fn adds_hashed_session_information_to_the_id_token_context() {
    let clients = clients(registered_client());
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::id_only());
    let now = Utc::now();
    let sessions = Arc::new(SessionFixture(vec![SessionInformation::new(
        "alice",
        "raw-session-id",
        now,
    )]));
    let provider =
        ImplicitRequestAuthenticationProvider::new(clients, service.clone(), generator.clone())
            .with_session_registry(sessions);
    let result = provider
        .authenticate(&request(
            PrincipalAuthentication::with_username("alice"),
            &["id_token"],
        ))
        .unwrap();
    let ImplicitAuthenticationResult::Authorized(authentication) = result else {
        panic!("expected authorized implicit authentication");
    };
    assert_eq!(
        authentication.additional_parameters["id_token"],
        Value::String("id-token".into())
    );
    let calls = generator.calls.lock().unwrap();
    assert_eq!(calls.len(), 1);
    assert_eq!(calls[0].token_type, "id_token");
    assert_eq!(
        calls[0].session_id.as_deref(),
        Some(hash_session_id("raw-session-id").as_str())
    );
    drop(calls);
    let calls = generator.calls.lock().unwrap();
    assert_eq!(calls[0].scopes, scopes(&["openid"]));
}

#[test]
fn saves_implicit_authorization_with_id_token() {
    let clients = clients(registered_client());
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::id_only());
    let provider = ImplicitRequestAuthenticationProvider::new(clients, service.clone(), generator);
    let result = provider
        .authenticate(&request(
            PrincipalAuthentication::with_username("alice"),
            &["id_token"],
        ))
        .unwrap();
    let ImplicitAuthenticationResult::Authorized(authentication) = result else {
        panic!("expected authorized implicit authentication");
    };
    assert_eq!(
        authentication.additional_parameters["response_type"],
        Value::String("id_token".into())
    );
    assert_eq!(authentication.additional_parameters["state"], "state");
    let stored = service
        .find_by_token(
            "id-token",
            Some(brainid_protocol_oidc::token::TokenType::IdToken),
        )
        .unwrap()
        .expect("saved implicit authorization");
    assert_eq!(stored.id_token().unwrap().token.token_value, "id-token");
    assert_eq!(stored.principal_name, "alice");
    assert_eq!(stored.authorization_grant_type, "implicit");
}

#[test]
fn issues_access_token_when_token_response_type_is_requested() {
    let clients = clients(registered_client());
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::standard());
    let provider =
        ImplicitRequestAuthenticationProvider::new(clients, service.clone(), generator.clone());
    let result = provider
        .authenticate(&request(
            PrincipalAuthentication::with_username("alice"),
            &["token"],
        ))
        .unwrap();
    let ImplicitAuthenticationResult::Authorized(authentication) = result else {
        panic!("expected authorized implicit authentication");
    };
    assert_eq!(
        authentication.access_token.as_ref().unwrap().token_value,
        "access-token"
    );
    let calls = generator.calls.lock().unwrap();
    assert_eq!(calls.len(), 1);
    assert_eq!(calls[0].token_type, "access_token");
}

#[test]
fn returns_authorization_required_when_principal_is_not_authenticated() {
    let clients = clients(registered_client());
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::standard());
    let provider = ImplicitRequestAuthenticationProvider::new(clients, service, generator.clone());
    let result = provider
        .authenticate(&request(
            PrincipalAuthentication::anonymous(),
            &["id_token"],
        ))
        .unwrap();
    assert!(matches!(
        result,
        ImplicitAuthenticationResult::AuthorizationRequired(_)
    ));
    assert_eq!(generator.call_count(), 0);
}

#[test]
fn rejects_unknown_client_with_invalid_request() {
    let clients = Arc::new(InMemoryRegisteredClientRepository::new());
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::standard());
    let provider = ImplicitRequestAuthenticationProvider::new(clients, service, generator);
    let error = provider
        .authenticate(&request(
            PrincipalAuthentication::with_username("alice"),
            &["id_token"],
        ))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_REQUEST));
    assert!(
        error
            .oauth_error()
            .is_some_and(|error| error.description.is_some())
    );
    assert!(error.request().is_some());
    assert!(error.request().unwrap().redirect_uri.is_none());
}

#[test]
fn returns_server_error_when_id_token_generation_fails() {
    let clients = clients(registered_client());
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator {
        id_token: None,
        ..ScriptedGenerator::standard()
    });
    let provider = ImplicitRequestAuthenticationProvider::new(clients, service, generator);
    let error = provider
        .authenticate(&request(
            PrincipalAuthentication::with_username("alice"),
            &["id_token"],
        ))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::SERVER_ERROR));
}

#[test]
fn maps_client_repository_failures_to_internal_errors() {
    struct FailingRepository;

    impl brainid_protocol_oidc::client::RegisteredClientRepository for FailingRepository {
        fn find_by_id(
            &self,
            _id: &str,
        ) -> Result<
            Option<brainid_protocol_oidc::client::RegisteredClient>,
            brainid_protocol_oidc::error::OidcError,
        > {
            Err(brainid_protocol_oidc::error::OidcError::internal("db down"))
        }

        fn find_by_client_id(
            &self,
            _client_id: &str,
        ) -> Result<
            Option<brainid_protocol_oidc::client::RegisteredClient>,
            brainid_protocol_oidc::error::OidcError,
        > {
            Err(brainid_protocol_oidc::error::OidcError::internal("db down"))
        }
    }

    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::standard());
    let provider =
        ImplicitRequestAuthenticationProvider::new(Arc::new(FailingRepository), service, generator);
    let error = provider
        .authenticate(&request(
            PrincipalAuthentication::with_username("alice"),
            &["id_token"],
        ))
        .unwrap_err();
    assert_eq!(error.error_code(), None);
    assert_eq!(error.to_string(), "db down");
}

#[test]
fn uses_configured_client_literals_for_registration() {
    let config = OidcClientConfig {
        app_id: "app".into(),
        app_name: "App".into(),
        client_id: "client".into(),
        client_secret: "secret".into(),
        client_auth_methods: vec!["none".into()],
        auth_grant_types: vec!["implicit".into()],
        redirect_uris: vec!["https://app.example.com/callback".into()],
        grant_scopes: vec!["openid".into()],
        require_proof_key: Some(false),
        ..Default::default()
    };
    let registered = registered_client_from_config(&config);
    assert_eq!(registered.id, "app");
    assert!(registered.has_grant_type("implicit"));
    let _: BTreeSet<String> = registered.scopes;
}
