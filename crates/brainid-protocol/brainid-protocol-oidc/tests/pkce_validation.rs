mod support;

use std::collections::BTreeMap;

use brainid_protocol_oidc::authorization::AuthorizationRequest;
use brainid_protocol_oidc::error::error_codes;
use brainid_protocol_oidc::validation::{
    code_challenge_s256, generate_code_verifier, validate_pkce_authorization_request,
    validate_pkce_token_request,
};
use serde_json::Value;
use support::client;

fn pkce_client(require_proof_key: bool) -> brainid_protocol_oidc::client::RegisteredClient {
    let mut registered = client(
        &["authorization_code"],
        &["openid"],
        "https://app.example.com/callback",
    );
    registered.client_settings.require_proof_key = require_proof_key;
    registered
}

#[test]
fn s256_matches_the_rfc7636_example() {
    assert_eq!(
        code_challenge_s256("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
        "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
    );
}

#[test]
fn generated_code_verifiers_are_url_safe_and_unique() {
    let first = generate_code_verifier();
    let second = generate_code_verifier();
    assert_eq!(first.len(), 43);
    assert_ne!(first, second);
    assert!(
        first
            .chars()
            .all(|character| character.is_ascii_alphanumeric()
                || character == '-'
                || character == '_')
    );
}

#[test]
fn rejects_missing_or_invalid_code_verifier_when_challenge_was_sent() {
    let client = pkce_client(true);
    let verifier = generate_code_verifier();
    let request = AuthorizationRequest::authorization_code("client-id")
        .additional_parameter("code_challenge", code_challenge_s256(&verifier))
        .additional_parameter("code_challenge_method", "S256");
    assert_eq!(
        validate_pkce_token_request(&client, &request, None)
            .unwrap_err()
            .error_code,
        error_codes::INVALID_GRANT
    );
    assert_eq!(
        validate_pkce_token_request(&client, &request, Some("wrong"))
            .unwrap_err()
            .error_code,
        error_codes::INVALID_GRANT
    );
    assert!(validate_pkce_token_request(&client, &request, Some(&verifier)).is_ok());
}

#[test]
fn rejects_verifier_without_challenge_or_proof_key_requirement() {
    let client = pkce_client(false);
    let request = AuthorizationRequest::authorization_code("client-id");
    let error = validate_pkce_token_request(&client, &request, Some("verifier")).unwrap_err();
    assert_eq!(error.error_code, error_codes::INVALID_GRANT);
    assert!(validate_pkce_token_request(&client, &request, None).is_ok());
    let required = pkce_client(true);
    let error = validate_pkce_token_request(&required, &request, None).unwrap_err();
    assert_eq!(error.error_code, error_codes::INVALID_GRANT);
}

#[test]
fn rejects_plain_challenge_methods() {
    let client = pkce_client(true);
    let request = AuthorizationRequest::authorization_code("client-id")
        .additional_parameter("code_challenge", "plain-verifier")
        .additional_parameter("code_challenge_method", "plain");
    let error = validate_pkce_token_request(&client, &request, Some("plain-verifier")).unwrap_err();
    assert_eq!(error.error_code, error_codes::INVALID_GRANT);
    let parameters = BTreeMap::from([
        (
            "code_challenge".to_string(),
            Value::String("plain-verifier".into()),
        ),
        (
            "code_challenge_method".to_string(),
            Value::String("plain".into()),
        ),
    ]);
    let error = validate_pkce_authorization_request(&client, &parameters).unwrap_err();
    assert_eq!(error.error_code, error_codes::INVALID_REQUEST);
    assert_eq!(
        error.description.unwrap(),
        OAuth2ErrorText::parameter("code_challenge_method")
    );
}

#[test]
fn authorization_validation_requires_challenge_only_when_configured() {
    let required = pkce_client(true);
    let optional = pkce_client(false);
    let empty = BTreeMap::new();
    assert_eq!(
        validate_pkce_authorization_request(&required, &empty)
            .unwrap_err()
            .error_code,
        error_codes::INVALID_REQUEST
    );
    assert!(validate_pkce_authorization_request(&optional, &empty).is_ok());
    let verifier = generate_code_verifier();
    let parameters = BTreeMap::from([
        (
            "code_challenge".to_string(),
            Value::String(code_challenge_s256(&verifier)),
        ),
        (
            "code_challenge_method".to_string(),
            Value::String("S256".into()),
        ),
    ]);
    assert!(validate_pkce_authorization_request(&required, &parameters).is_ok());
}

struct OAuth2ErrorText;

impl OAuth2ErrorText {
    fn parameter(parameter: &str) -> String {
        brainid_support::i18n::Messages::get(
            "error.protocol.oidc.oauth2_parameter",
            &[parameter.to_string()],
        )
    }
}
