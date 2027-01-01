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

async fn begin_login(stores: &common::TestAuth, redirect: Option<&str>) -> (String, String) {
    let start = stores.auth.start_login(redirect).await.unwrap();
    let pending = stores
        .pending
        .peek_pending_login(&start.state)
        .await
        .unwrap()
        .unwrap();
    (start.state, pending.nonce)
}

fn jwt_claims_with(
    base_url: &str,
    subject: &str,
    nonce: Option<&str>,
    jti: Option<&str>,
) -> Value {
    let now = now_seconds();
    let mut claims = json!({
        "iss": format!("{}/connect/demo/jwt/sso", base_url.trim_end_matches('/')),
        "aud": "demo",
        "sub": subject,
        "exp": now + 300,
        "iat": now,
    });
    if let Some(jti) = jti {
        claims["jti"] = json!(jti);
    }
    if let Some(nonce) = nonce {
        claims["nonce"] = json!(nonce);
    }
    claims
}

#[tokio::test]
async fn jwt_start_login_builds_url_and_target_url() {
    let server = MockAuthServer::start().await;
    let stores = common::build_auth(jwt_config(&server));

    let start = stores.auth.start_login(None).await.unwrap();
    let url = Url::parse(&start.url).unwrap();
    assert_eq!(url.path(), "/connect/demo/login");
    let query: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert!(
        query.get("nonce").is_some_and(|value| !value.is_empty()),
        "login start must carry a random nonce query parameter"
    );
    assert!(!query.contains_key("target_url"));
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
    assert!(query.get("nonce").is_some_and(|value| !value.is_empty()));

    let unsafe_start = stores
        .auth
        .start_login(Some("https://evil.example/"))
        .await
        .unwrap();
    let url = Url::parse(&unsafe_start.url).unwrap();
    assert_eq!(url.path(), "/connect/demo/login");
    let query: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert!(!query.contains_key("target_url"));
    assert!(query.get("nonce").is_some_and(|value| !value.is_empty()));
}

#[tokio::test]
async fn jwt_callback_verifies_token_and_creates_session() {
    let server = MockAuthServer::start().await;
    let stores = common::build_auth(jwt_config(&server));

    let (state, nonce) = begin_login(&stores, None).await;
    let token = sign_fixture_rs256(jwt_claims_with(
        &server.base_url,
        "jwt-user",
        Some(&nonce),
        Some("jti-jwt-1"),
    ));

    let result = stores
        .auth
        .handle_callback_with_state(
            &params(&[
                ("id_token", &token),
                ("target_url", "/after?ok=1"),
            ]),
            Some(&state),
        )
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

    // Audiences may be an array; sid is stored; invalid target_url sanitizes to "/".
    let (state, nonce) = begin_login(&stores, None).await;
    let mut claims = jwt_claims_with(
        &server.base_url,
        "jwt-user-2",
        Some(&nonce),
        Some("jti-jwt-2"),
    );
    claims["aud"] = json!(["other", "demo"]);
    claims["sid"] = json!("jwt-sid-1");
    let token = sign_fixture_rs256(claims);
    let result = stores
        .auth
        .handle_callback_with_state(
            &params(&[
                ("id_token", &token),
                ("target_url", "https://evil.example/"),
            ]),
            Some(&state),
        )
        .await
        .unwrap();
    assert_eq!(result.session.subject, "jwt-user-2");
    assert_eq!(result.session.sid.as_deref(), Some("jwt-sid-1"));
    assert_eq!(result.redirect_after, "/");

    // Replaying the same id_token (same jti) is rejected.
    let replay = stores
        .auth
        .handle_callback_with_state(
            &params(&[("id_token", &token)]),
            Some(&state),
        )
        .await
        .unwrap_err();
    assert!(matches!(replay, BrainIDError::InvalidRequest(_)));

    // A logout token carrying this sid deletes only the matching JWT session.
    let logout_token = sign_logout_token(
        logout_key(),
        logout_claims(
            &issuer_for(&server.base_url),
            "jti-jwt-sid",
            Some("jwt-user-2"),
            Some("jwt-sid-1"),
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
    assert_eq!(check.status, 401);

    // Logout notification without sid falls back to the subject for JWT sessions.
    let (state, nonce) = begin_login(&stores, None).await;
    let token = sign_fixture_rs256(jwt_claims_with(
        &server.base_url,
        "jwt-user-3",
        Some(&nonce),
        Some("jti-jwt-3"),
    ));
    let result = stores
        .auth
        .handle_callback_with_state(&params(&[("id_token", &token)]), Some(&state))
        .await
        .unwrap();
    let logout_token = sign_logout_token(
        logout_key(),
        logout_claims(
            &issuer_for(&server.base_url),
            "jti-jwt-sub",
            Some("jwt-user-3"),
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
    assert_eq!(check.status, 401);
}

#[tokio::test]
async fn jwt_callback_browser_binding_nonce_and_replay_protection() {
    let server = MockAuthServer::start().await;
    let stores = common::build_auth(jwt_config(&server));

    let (state, nonce) = begin_login(&stores, None).await;
    let token = sign_fixture_rs256(jwt_claims_with(
        &server.base_url,
        "jwt-user",
        Some(&nonce),
        Some("jti-bind-1"),
    ));

    // Missing state cookie (cross-browser/CSRF) is rejected.
    let missing_cookie = stores
        .auth
        .handle_callback_with_state(&params(&[("id_token", &token)]), None)
        .await
        .unwrap_err();
    assert!(matches!(missing_cookie, BrainIDError::InvalidRequest(_)));

    // Wrong state cookie is rejected.
    let wrong_cookie = stores
        .auth
        .handle_callback_with_state(
            &params(&[("id_token", &token)]),
            Some("attacker-state"),
        )
        .await
        .unwrap_err();
    assert!(matches!(wrong_cookie, BrainIDError::InvalidRequest(_)));

    // Nonce mismatch is rejected.
    let bad_nonce_token = sign_fixture_rs256(jwt_claims_with(
        &server.base_url,
        "jwt-user",
        Some("wrong-nonce"),
        Some("jti-bind-2"),
    ));
    let bad_nonce = stores
        .auth
        .handle_callback_with_state(
            &params(&[("id_token", &bad_nonce_token)]),
            Some(&state),
        )
        .await
        .unwrap_err();
    assert!(matches!(bad_nonce, BrainIDError::InvalidToken(_)));

    // IdP-initiated (no pending login) is rejected by default.
    let unsolicited_token = sign_fixture_rs256(jwt_claims_with(
        &server.base_url,
        "jwt-user",
        None,
        Some("jti-unsolicited-1"),
    ));
    let unsolicited = stores
        .auth
        .handle_callback_with_state(&params(&[("id_token", &unsolicited_token)]), None)
        .await
        .unwrap_err();
    assert!(matches!(unsolicited, BrainIDError::InvalidRequest(_)));

    // Explicit opt-in allows unsolicited id_tokens without a nonce.
    let mut opt_in_config = jwt_config(&server);
    opt_in_config.jwt_allow_unsolicited = true;
    let opt_in = common::build_auth(opt_in_config);
    let result = opt_in
        .auth
        .handle_callback_with_state(&params(&[("id_token", &unsolicited_token)]), None)
        .await
        .unwrap();
    assert_eq!(result.session.subject, "jwt-user");
    // Replaying the same jti is rejected even in unsolicited mode.
    let replay = opt_in
        .auth
        .handle_callback_with_state(&params(&[("id_token", &unsolicited_token)]), None)
        .await
        .unwrap_err();
    assert!(matches!(replay, BrainIDError::InvalidToken(_)));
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
    let base = jwt_claims_with(&server.base_url, "jwt-user", None, Some("jti-invalid"));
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
        "missing jti",
        sign_fixture_rs256({
            let mut c = base.clone();
            c.as_object_mut().unwrap().remove("jti");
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
