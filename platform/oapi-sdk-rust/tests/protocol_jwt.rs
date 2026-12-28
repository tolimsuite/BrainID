mod common;

use std::collections::HashMap;

use base64::Engine;
use base64::engine::general_purpose::{STANDARD, URL_SAFE_NO_PAD};
use brainid_oapi_sdk::{
    BrainIDAuth, BrainIDConfig, BrainIDError, SdkRequest,
};
use rsa::pkcs1::DecodeRsaPrivateKey;
use rsa::pkcs8::{DecodePrivateKey, EncodePublicKey, LineEnding};
use rsa::pkcs1v15::SigningKey;
use rsa::signature::{SignatureEncoding, Signer};
use rsa::traits::PublicKeyParts;
use rsa::{RsaPrivateKey, RsaPublicKey};
use serde_json::{Value, json};
use sha2::Sha256;
use url::Url;

use common::{
    MockAuthServer, app_key, issuer_for, logout_claims, logout_key, mock_auth, now_seconds,
    save_test_session, sign_logout_token, test_config,
};

const FIXTURE_KEY_PEM: &str = include_str!("../../contract-fixtures/saml-test-key.pem");
const FIXTURE_CERT_PEM: &str = include_str!("../../contract-fixtures/saml-test-cert.pem");

fn fixture_private_key() -> RsaPrivateKey {
    RsaPrivateKey::from_pkcs8_pem(FIXTURE_KEY_PEM)
        .or_else(|_| RsaPrivateKey::from_pkcs1_pem(FIXTURE_KEY_PEM))
        .expect("fixture private key")
}

fn fixture_public_key() -> RsaPublicKey {
    RsaPublicKey::from(&fixture_private_key())
}

fn sign_fixture_jwt(header: Value, claims: Value) -> String {
    let key = fixture_private_key();
    let header_b64 = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&header).unwrap());
    let claims_b64 = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&claims).unwrap());
    let signing_input = format!("{header_b64}.{claims_b64}");
    let signing_key = SigningKey::<Sha256>::new(key);
    let signature = signing_key.sign(signing_input.as_bytes());
    format!(
        "{signing_input}.{}",
        URL_SAFE_NO_PAD.encode(signature.to_bytes())
    )
}

fn sign_fixture_rs256(claims: Value) -> String {
    sign_fixture_jwt(
        json!({"alg": "RS256", "typ": "JWT", "kid": "jwt-test"}),
        claims,
    )
}

fn jwt_config(server: &MockAuthServer) -> BrainIDConfig {
    let mut config = test_config(&server.base_url);
    config.protocol = "jwt".to_string();
    config.jwt_public_key = FIXTURE_CERT_PEM.to_string();
    config
}

fn jwt_claims(base_url: &str, subject: &str) -> Value {
    let now = now_seconds();
    json!({
        "iss": format!("{}/connect/demo/jwt/sso", base_url.trim_end_matches('/')),
        "aud": "demo",
        "sub": subject,
        "exp": now + 300,
        "iat": now,
    })
}

fn params(pairs: &[(&str, &str)]) -> HashMap<String, String> {
    pairs
        .iter()
        .map(|(key, value)| ((*key).to_string(), (*value).to_string()))
        .collect()
}

#[test]
fn jwt_protocol_requires_public_key_and_parses_all_key_formats() {
    let base = test_config("https://auth.example.com");
    let mut missing = base.clone();
    missing.protocol = "jwt".to_string();
    assert!(matches!(
        missing.validate().unwrap_err(),
        BrainIDError::ConfigError(_)
    ));
    assert!(matches!(
        BrainIDAuth::new(missing),
        Err(BrainIDError::ConfigError(_))
    ));

    let mut invalid = base.clone();
    invalid.protocol = "jwt".to_string();
    invalid.jwt_public_key = "not a key".to_string();
    assert!(matches!(
        BrainIDAuth::new(invalid),
        Err(BrainIDError::ConfigError(_))
    ));

    // PEM certificate.
    let mut cert_config = base.clone();
    cert_config.protocol = "JWT".to_string();
    cert_config.jwt_public_key = FIXTURE_CERT_PEM.to_string();
    assert!(BrainIDAuth::new(cert_config).is_ok());

    // PEM public key.
    let public_pem = fixture_public_key()
        .to_public_key_pem(LineEnding::LF)
        .unwrap();
    let mut pem_config = base.clone();
    pem_config.protocol = "jwt".to_string();
    pem_config.jwt_public_key = public_pem;
    assert!(BrainIDAuth::new(pem_config).is_ok());

    // RSA JWK JSON.
    let public = fixture_public_key();
    let jwk = json!({
        "kty": "RSA",
        "kid": "jwt-test",
        "alg": "RS256",
        "n": URL_SAFE_NO_PAD.encode(public.n().to_bytes_be()),
        "e": URL_SAFE_NO_PAD.encode(public.e().to_bytes_be()),
    });
    let mut jwk_config = base.clone();
    jwk_config.protocol = "jwt".to_string();
    jwk_config.jwt_public_key = jwk.to_string();
    assert!(BrainIDAuth::new(jwk_config).is_ok());

    // Unknown protocol.
    let mut unknown = base;
    unknown.protocol = "ldap".to_string();
    assert!(matches!(
        unknown.validate().unwrap_err(),
        BrainIDError::ConfigError(_)
    ));
}

#[tokio::test]
async fn jwt_start_login_builds_url_and_target_url() {
    let server = MockAuthServer::start().await;
    let stores = common::build_auth(jwt_config(&server));

    let start = stores.auth.start_login(None).await.unwrap();
    assert_eq!(
        start.url,
        format!("{}/connect/demo/login", server.base_url)
    );
    assert!(!start.state.is_empty());

    let start = stores
        .auth
        .start_login(Some("/dashboard?x=1"))
        .await
        .unwrap();
    let url = Url::parse(&start.url).unwrap();
    assert_eq!(url.path(), "/connect/demo/login");
    let query: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert_eq!(
        query.get("target_url").map(String::as_str),
        Some("/dashboard?x=1")
    );

    let unsafe_start = stores
        .auth
        .start_login(Some("https://evil.example/"))
        .await
        .unwrap();
    assert_eq!(
        unsafe_start.url,
        format!("{}/connect/demo/login", server.base_url)
    );
    assert!(!unsafe_start.url.contains("target_url"));
}

#[tokio::test]
async fn jwt_callback_verifies_token_and_creates_session() {
    let server = MockAuthServer::start().await;
    let stores = common::build_auth(jwt_config(&server));
    let token = sign_fixture_rs256(jwt_claims(&server.base_url, "jwt-user"));

    let result = stores
        .auth
        .handle_callback(&params(&[
            ("id_token", &token),
            ("target_url", "/after?ok=1"),
        ]))
        .await
        .unwrap();
    assert_eq!(result.session.subject, "jwt-user");
    assert_eq!(result.session.sid, None);
    assert_eq!(result.session.id_token, token);
    assert_eq!(result.session.access_token, "");
    assert_eq!(result.redirect_after, "/after?ok=1");
    assert_eq!(result.session.claims.get("sub"), Some(&json!("jwt-user")));
    assert_eq!(result.session.claims.get("aud"), Some(&json!("demo")));

    // Session check works with the issued cookie.
    let check = stores
        .auth
        .handle_session_check(
            Some(&format!("brainid_session={}", result.session.session_id)),
            None,
        )
        .await;
    assert_eq!(check.status, 200);
    assert_eq!(check.json_body().unwrap()["subject"], json!("jwt-user"));

    // Audiences may be an array; sid may be present; invalid target_url sanitizes to "/".
    let mut claims = jwt_claims(&server.base_url, "jwt-user-2");
    claims["aud"] = json!(["other", "demo"]);
    claims["sid"] = json!("jwt-sid-1");
    let token = sign_fixture_rs256(claims);
    let result = stores
        .auth
        .handle_callback(&params(&[
            ("id_token", &token),
            ("target_url", "https://evil.example/"),
        ]))
        .await
        .unwrap();
    assert_eq!(result.session.subject, "jwt-user-2");
    assert_eq!(result.session.sid.as_deref(), Some("jwt-sid-1"));
    assert_eq!(result.redirect_after, "/");

    // Logout notification by sub deletes the local sessions.
    let logout_token = sign_logout_token(
        logout_key(),
        logout_claims(
            &issuer_for(&server.base_url),
            "jti-jwt-sub",
            Some("jwt-user"),
            None,
        ),
    );
    let response = stores
        .auth
        .handle_logout_notification(SdkRequest::new(
            "POST",
            Some("application/jwt"),
            HashMap::new(),
            logout_token.into_bytes(),
        ))
        .await;
    assert_eq!(response.status, 200);
    let check = stores
        .auth
        .handle_session_check(
            Some(&format!("brainid_session={}", result.session.session_id)),
            None,
        )
        .await;
    // jwt-user-2 session not affected by jwt-user logout.
    assert_eq!(check.status, 200);
    let response = stores
        .auth
        .handle_logout_notification(SdkRequest::new(
            "POST",
            Some("application/jwt"),
            HashMap::new(),
            sign_logout_token(
                logout_key(),
                logout_claims(
                    &issuer_for(&server.base_url),
                    "jti-jwt-sub-2",
                    Some("jwt-user-2"),
                    None,
                ),
            )
            .into_bytes(),
        ))
        .await;
    assert_eq!(response.status, 200);
    let check = stores
        .auth
        .handle_session_check(
            Some(&format!("brainid_session={}", result.session.session_id)),
            None,
        )
        .await;
    assert_eq!(check.status, 401);
}

#[tokio::test]
async fn jwt_callback_rejects_invalid_requests_and_tokens() {
    let server = MockAuthServer::start().await;
    let stores = common::build_auth(jwt_config(&server));

    assert!(matches!(
        stores.auth.handle_callback(&HashMap::new()).await.unwrap_err(),
        BrainIDError::InvalidRequest(_)
    ));
    assert!(matches!(
        stores
            .auth
            .handle_callback(&params(&[("id_token", "   ")]))
            .await
            .unwrap_err(),
        BrainIDError::InvalidRequest(_)
    ));
    assert!(matches!(
        stores
            .auth
            .handle_callback(&params(&[("id_token", "not-a-jwt")]))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    let now = now_seconds();
    let base = jwt_claims(&server.base_url, "jwt-user");
    let mut cases: Vec<(&str, String)> = Vec::new();
    cases.push((
        "wrong issuer",
        sign_fixture_rs256({
            let mut c = base.clone();
            c["iss"] = json!("https://evil.example/connect/demo/jwt/sso");
            c
        }),
    ));
    cases.push((
        "wrong audience",
        sign_fixture_rs256({
            let mut c = base.clone();
            c["aud"] = json!("client-1");
            c
        }),
    ));
    cases.push((
        "expired",
        sign_fixture_rs256({
            let mut c = base.clone();
            c["exp"] = json!(now - 3600);
            c
        }),
    ));
    cases.push((
        "missing exp",
        sign_fixture_rs256({
            let mut c = base.clone();
            c.as_object_mut().unwrap().remove("exp");
            c
        }),
    ));
    cases.push((
        "future iat",
        sign_fixture_rs256({
            let mut c = base.clone();
            c["iat"] = json!(now + 3600);
            c
        }),
    ));
    cases.push((
        "missing sub",
        sign_fixture_rs256({
            let mut c = base.clone();
            c.as_object_mut().unwrap().remove("sub");
            c
        }),
    ));
    cases.push((
        "bad signature",
        {
            // Signed with a different key (common app_key), using fixture cert for validation.
            let private = RsaPrivateKey::new(&mut rand::thread_rng(), 2048).unwrap();
            let header_b64 = URL_SAFE_NO_PAD.encode(
                serde_json::to_vec(&json!({"alg": "RS256", "typ": "JWT"})).unwrap(),
            );
            let claims_b64 = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&base).unwrap());
            let signing_input = format!("{header_b64}.{claims_b64}");
            let signing_key = SigningKey::<Sha256>::new(private);
            let signature = signing_key.sign(signing_input.as_bytes());
            format!(
                "{signing_input}.{}",
                URL_SAFE_NO_PAD.encode(signature.to_bytes())
            )
        },
    ));
    cases.push((
        "wrong alg",
        {
            let header_b64 =
                URL_SAFE_NO_PAD.encode(serde_json::to_vec(&json!({"alg": "HS256"})).unwrap());
            let claims_b64 = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&base).unwrap());
            format!("{header_b64}.{claims_b64}.{}", STANDARD.encode("sig"))
        },
    ));
    let _ = app_key;
    for (name, token) in cases {
        let error = stores
            .auth
            .handle_callback(&params(&[("id_token", &token)]))
            .await
            .expect_err(&format!("case {name} should fail"));
        assert!(
            matches!(error, BrainIDError::InvalidToken(_)),
            "case {name} got {error:?}"
        );
    }
    assert_eq!(stores.sessions.len().await.unwrap(), 0);
    let _ = save_test_session;
    let _ = mock_auth;
}
