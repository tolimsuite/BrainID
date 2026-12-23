mod support;

use std::sync::Arc;

use brainid_protocol_oidc::client::RegisteredClient;
use brainid_protocol_oidc::error::error_codes;
use brainid_protocol_oidc::principal::{
    PrincipalAuthentication, SessionInformation, hash_session_id,
};
use brainid_protocol_oidc::providers::ResourceOwnerPasswordAuthenticationProvider;
use brainid_protocol_oidc::request::{ClientPrincipal, PasswordGrantRequest};
use brainid_protocol_oidc::services::{AuthorizationService, InMemoryAuthorizationService};
use brainid_protocol_oidc::token_generation::PasswordAuthenticationError;
use chrono::Utc;
use serde_json::Value;
use support::*;

fn password_client(with_refresh: bool) -> RegisteredClient {
    let grants: &[&str] = if with_refresh {
        &["password", "refresh_token"]
    } else {
        &["password"]
    };
    client(
        grants,
        &["openid", "read"],
        "https://app.example.com/callback",
    )
}

fn request(
    client: &RegisteredClient,
    scope_list: &[&str],
    auth_method: &str,
) -> PasswordGrantRequest {
    PasswordGrantRequest::new(
        "alice",
        "secret",
        scopes(scope_list),
        Some(ClientPrincipal::authenticated(client.clone(), auth_method)),
        Default::default(),
    )
}

#[test]
fn authenticates_password_grant_and_issues_tokens() {
    let client = password_client(true);
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::standard());
    let now = Utc::now();
    let sessions = Arc::new(SessionFixture(vec![SessionInformation::new(
        "alice",
        "raw-session-id",
        now,
    )]));
    let provider = ResourceOwnerPasswordAuthenticationProvider::new(
        service.clone(),
        generator.clone(),
        Arc::new(FixedPasswordAuthenticator),
    )
    .with_session_registry(sessions);
    let result = provider
        .authenticate(&request(&client, &["openid"], "client_secret_basic"))
        .unwrap();
    assert_eq!(result.access_token.token_value, "access-token");
    assert_eq!(
        result.refresh_token.as_ref().unwrap().token_value,
        "refresh-token"
    );
    assert_eq!(
        result.additional_parameters["id_token"],
        Value::String("id-token".into())
    );
    let calls = generator.calls.lock().unwrap();
    let types: Vec<String> = calls.iter().map(|call| call.token_type.clone()).collect();
    assert_eq!(types, vec!["access_token", "refresh_token", "id_token"]);
    assert_eq!(
        calls[2].session_id.as_deref(),
        Some(hash_session_id("raw-session-id").as_str())
    );
    drop(calls);
    let saved = service
        .find_by_token(
            "access-token",
            Some(brainid_protocol_oidc::token::TokenType::AccessToken),
        )
        .unwrap()
        .unwrap();
    assert_eq!(saved.authorization_grant_type, "password");
    assert_eq!(saved.principal_name, "alice");
    assert!(saved.principal_authentication().unwrap().is_some());
}

#[test]
fn maps_authentication_failures_to_invalid_grant() {
    let client = password_client(false);
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::standard());
    let provider = ResourceOwnerPasswordAuthenticationProvider::new(
        service,
        generator.clone(),
        Arc::new(FixedPasswordAuthenticator),
    );
    let bad = PasswordGrantRequest::new(
        "alice",
        "wrong",
        scopes(&["openid"]),
        Some(ClientPrincipal::authenticated(
            client.clone(),
            "client_secret_basic",
        )),
        Default::default(),
    );
    let error = provider.authenticate(&bad).unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    assert_eq!(
        error.oauth_error().unwrap().description.as_deref(),
        Some("bad credentials")
    );
    assert_eq!(generator.call_count(), 0);

    struct MissingUser;
    impl brainid_protocol_oidc::token_generation::PasswordAuthenticator for MissingUser {
        fn authenticate(
            &self,
            _username: &str,
            _password: &str,
        ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
            Err(PasswordAuthenticationError::UsernameNotFound)
        }
    }
    let provider = ResourceOwnerPasswordAuthenticationProvider::new(
        Arc::new(InMemoryAuthorizationService::new()),
        generator,
        Arc::new(MissingUser),
    );
    let error = provider
        .authenticate(&request(&client, &["openid"], "client_secret_basic"))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    assert_eq!(
        error.oauth_error().unwrap().description.as_deref(),
        Some(
            brainid_support::i18n::Messages::get0("error.protocol.oidc.username_not_found")
                .as_str()
        )
    );
}

#[test]
fn validates_scope_and_grant_type() {
    let client = password_client(false);
    let provider = ResourceOwnerPasswordAuthenticationProvider::new(
        Arc::new(InMemoryAuthorizationService::new()),
        Arc::new(ScriptedGenerator::standard()),
        Arc::new(FixedPasswordAuthenticator),
    );
    let error = provider
        .authenticate(&request(&client, &["admin"], "client_secret_basic"))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_SCOPE));
    let mut no_grant = client;
    no_grant.authorization_grant_types.clear();
    let error = provider
        .authenticate(&request(&no_grant, &["openid"], "client_secret_basic"))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::UNAUTHORIZED_CLIENT));
}

#[test]
fn does_not_issue_refresh_token_for_unauthenticated_public_client() {
    let client = password_client(true);
    let service = Arc::new(InMemoryAuthorizationService::new());
    let generator = Arc::new(ScriptedGenerator::standard());
    let provider = ResourceOwnerPasswordAuthenticationProvider::new(
        service,
        generator.clone(),
        Arc::new(FixedPasswordAuthenticator),
    );
    let result = provider
        .authenticate(&request(&client, &["read"], "none"))
        .unwrap();
    assert!(result.refresh_token.is_none());
    assert!(!result.additional_parameters.contains_key("id_token"));
    let calls = generator.calls.lock().unwrap();
    assert_eq!(calls.len(), 1);
    assert_eq!(calls[0].token_type, "access_token");
}
