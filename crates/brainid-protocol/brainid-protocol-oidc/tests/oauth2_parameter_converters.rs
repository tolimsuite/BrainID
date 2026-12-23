mod support;

use brainid_protocol_oidc::client::RegisteredClient;
use brainid_protocol_oidc::constants::client_authentication_methods;
use brainid_protocol_oidc::error::error_codes;
use brainid_protocol_oidc::request::ClientPrincipal;
use brainid_protocol_oidc::validation::{
    ImplicitRequestConverter, PasswordGrantConverter, RequestParameters, append_url,
};
use http::Method;
use std::collections::BTreeMap;
use support::*;

fn client_principal() -> ClientPrincipal {
    let client = RegisteredClient::builder()
        .id("registered-client-id")
        .client_id("client-id")
        .client_authentication_method(client_authentication_methods::CLIENT_SECRET_BASIC)
        .build();
    ClientPrincipal::authenticated(client, client_authentication_methods::CLIENT_SECRET_BASIC)
}

fn implicit_parameters() -> Vec<(&'static str, &'static str)> {
    vec![
        ("response_type", "id_token"),
        ("client_id", "client-id"),
        ("redirect_uri", "https://app.example.com/callback"),
        ("scope", "openid profile"),
        ("state", "state-value"),
    ]
}

#[test]
fn implicit_converter_accepts_oidc_post_requests_and_rejects_non_oidc_posts() {
    let mut parameters = RequestParameters::from_pairs(implicit_parameters());
    let token = ImplicitRequestConverter
        .convert(
            &Method::POST,
            &parameters,
            "https://sso.example.com/oauth2/authorize",
            None,
        )
        .unwrap()
        .unwrap();
    assert_eq!(token.response_types, scopes(&["id_token"]));
    parameters = RequestParameters::from_pairs([
        ("response_type", "id_token"),
        ("client_id", "client-id"),
        ("redirect_uri", "https://app.example.com/callback"),
        ("scope", "profile"),
    ]);
    assert!(
        ImplicitRequestConverter
            .convert(
                &Method::POST,
                &parameters,
                "https://sso.example.com/oauth2/authorize",
                None
            )
            .unwrap()
            .is_none()
    );
}

#[test]
fn implicit_converter_rejects_duplicate_and_unsupported_parameters() {
    let mut parameters = RequestParameters::from_pairs(implicit_parameters());
    parameters.add("response_type", "id_token");
    let error = ImplicitRequestConverter
        .convert(
            &Method::GET,
            &parameters,
            "https://sso.example.com/oauth2/authorize",
            None,
        )
        .unwrap_err();
    assert_eq!(error.error_code(), error_codes::INVALID_REQUEST);

    let mut parameters = RequestParameters::from_pairs(implicit_parameters());
    parameters.add("scope", "openid");
    let error = ImplicitRequestConverter
        .convert(
            &Method::GET,
            &parameters,
            "https://sso.example.com/oauth2/authorize",
            None,
        )
        .unwrap_err();
    assert_eq!(error.error_code(), error_codes::INVALID_REQUEST);

    let parameters = RequestParameters::from_pairs([
        ("response_type", "code"),
        ("client_id", "client-id"),
        ("redirect_uri", "https://app.example.com/callback"),
    ]);
    let error = ImplicitRequestConverter
        .convert(
            &Method::GET,
            &parameters,
            "https://sso.example.com/oauth2/authorize",
            None,
        )
        .unwrap_err();
    assert_eq!(error.error_code(), error_codes::UNSUPPORTED_RESPONSE_TYPE);
}

#[test]
fn implicit_converter_keeps_multi_valued_additional_parameters_as_arrays() {
    let mut parameters = RequestParameters::from_pairs(implicit_parameters());
    parameters.add("resource", "one");
    parameters.add("resource", "two");
    let token = ImplicitRequestConverter
        .convert(
            &Method::GET,
            &parameters,
            "https://sso.example.com/oauth2/authorize",
            Some(brainid_protocol_oidc::principal::PrincipalAuthentication::with_username("alice")),
        )
        .unwrap()
        .unwrap();
    assert_eq!(
        token.additional_parameters["resource"],
        serde_json::json!(["one", "two"])
    );
    assert!(!token.additional_parameters.contains_key("client_id"));
}

#[test]
fn password_converter_handles_duplicates_and_extra_parameters() {
    let converter = PasswordGrantConverter;
    let parameters = RequestParameters::from_pairs([
        ("grant_type", "password"),
        ("username", "alice"),
        ("password", "secret"),
        ("scope", "openid profile"),
        ("audience", "api"),
    ]);
    let request = converter
        .convert(&parameters, Some(client_principal()))
        .unwrap()
        .unwrap();
    assert_eq!(request.additional_parameters["scope"], "openid profile");
    assert_eq!(request.additional_parameters["audience"], "api");
    assert!(!request.additional_parameters.contains_key("client_id"));
    assert!(!request.additional_parameters.contains_key("grant_type"));
    let mut duplicate = RequestParameters::from_pairs([
        ("grant_type", "password"),
        ("username", "alice"),
        ("password", "secret"),
        ("username", "bob"),
    ]);
    assert_eq!(
        converter.convert(&duplicate, None).unwrap_err().error_code,
        error_codes::INVALID_REQUEST
    );
    duplicate = RequestParameters::from_pairs([
        ("grant_type", "password"),
        ("username", "alice"),
        ("password", "secret"),
        ("scope", "openid"),
        ("scope", "profile"),
    ]);
    assert_eq!(
        converter.convert(&duplicate, None).unwrap_err().error_code,
        error_codes::INVALID_REQUEST
    );
    let missing_username =
        RequestParameters::from_pairs([("grant_type", "password"), ("password", "secret")]);
    assert_eq!(
        converter
            .convert(&missing_username, None)
            .unwrap_err()
            .error_code,
        error_codes::INVALID_REQUEST
    );
}

#[test]
fn request_parameters_decode_urlencoded_queries() {
    let parameters =
        RequestParameters::from_query("name=alice+smith&scope=openid%20profile&x=1&x=2");
    assert_eq!(parameters.get_first("name"), Some("alice smith"));
    assert_eq!(parameters.get_first("scope"), Some("openid profile"));
    assert_eq!(parameters.values("x"), &["1".to_string(), "2".to_string()]);
    assert_eq!(parameters.len("missing"), 0);
}

#[test]
fn append_url_rejects_invalid_base_urls() {
    let error = append_url("not a url", &BTreeMap::new(), &BTreeMap::new(), true).unwrap_err();
    assert_eq!(error.error_code, error_codes::SERVER_ERROR);
}
