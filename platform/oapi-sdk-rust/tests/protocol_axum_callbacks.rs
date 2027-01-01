#![cfg(feature = "axum")]

mod common;

use std::collections::HashMap;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::Arc;

use axum::body::Body;
use axum::http::{Request, StatusCode, header};
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_oapi_sdk::axum_adapter::router;
use brainid_oapi_sdk::{
    BrainIDAuth, BrainIDConfig, InMemoryLogoutStore, InMemoryPendingLoginStore,
    InMemorySessionStore, PendingLogin, PendingLoginStore,
};
use http_body_util::BodyExt;
use rsa::pkcs1v15::SigningKey;
use rsa::pkcs8::DecodePrivateKey;
use rsa::signature::{SignatureEncoding, Signer};
use rsa::RsaPrivateKey;
use serde_json::{Value, json};
use sha2::Sha256;
use tower::ServiceExt;

use common::{
    MockAuthServer, TestAuth, app_key, build_auth, id_token_claims, mock_auth, test_config,
};

const FIXTURE_KEY_PEM: &str = include_str!("../../contract-fixtures/saml-test-key.pem");
const FIXTURE_CERT_PEM: &str = include_str!("../../contract-fixtures/saml-test-cert.pem");
const SIGNED_SAML_B64: &str = include_str!("../../contract-fixtures/saml-response-signed.b64");
const FIXED_NOW: u64 = 1_798_441_660;
const FIXTURE_REQUEST_ID: &str = "_req-fixture-1";
const FIXTURE_RELAY_STATE: &str = "relay-fixture-1";

async fn body_json(response: axum::response::Response) -> Value {
    let bytes = response
        .into_body()
        .collect()
        .await
        .expect("collect body")
        .to_bytes();
    serde_json::from_slice(&bytes).expect("json body")
}

fn form_body(pairs: &[(&str, &str)]) -> String {
    let mut serializer = url::form_urlencoded::Serializer::new(String::new());
    for (key, value) in pairs {
        serializer.append_pair(key, value);
    }
    serializer.finish()
}

fn form_cookie(header_value: &str) -> String {
    header_value.split(';').next().unwrap_or("").to_string()
}

#[tokio::test]
async fn axum_oidc_callback_accepts_post_form() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let app = router(stores.auth.clone());
    let start = stores.auth.start_login(Some("/post-oidc")).await.unwrap();
    let pending = stores
        .pending
        .peek_pending_login(&start.state)
        .await
        .unwrap()
        .unwrap();
    let id_token = app_key().sign_rs256(id_token_claims(
        &server.base_url,
        &pending.nonce,
        "post-user",
        None,
    ));
    server
        .state
        .set_token_body(json!({"id_token": id_token, "access_token": "a"}));

    // state from query + code from POST form are merged.
    let body = form_body(&[("code", "post-code")]);
    let response = app
        .oneshot(
            Request::builder()
                .method("POST")
                .uri(format!("/auth/callback?state={}", start.state))
                .header(header::COOKIE, format!("brainid_login_state={}", start.state))
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded; charset=UTF-8")
                .body(Body::from(body))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::LOCATION).and_then(|v| v.to_str().ok()),
        Some("/post-oidc")
    );
    let set_cookie = response
        .headers()
        .get(header::SET_COOKIE)
        .unwrap()
        .to_str()
        .unwrap()
        .to_string();
    assert!(set_cookie.starts_with("brainid_session="));
    assert_eq!(stores.sessions.len().await.unwrap(), 1);
    let token_request = &server.state.token_requests()[0];
    let form: HashMap<String, String> =
        url::form_urlencoded::parse(token_request.body.as_bytes())
            .map(|(k, v)| (k.into_owned(), v.into_owned()))
            .collect();
    assert_eq!(form.get("code").map(String::as_str), Some("post-code"));
}

#[tokio::test]
async fn axum_cas_post_callback_and_error_response() {
    let server = MockAuthServer::start().await;
    let mut config = test_config(&server.base_url);
    config.protocol = "cas".to_string();
    let stores = build_auth(config);
    let app = router(stores.auth.clone());
    server.state.set_cas_response(
        200,
        r#"<cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas"><cas:authenticationSuccess><cas:user>casuser</cas:user><cas:attributes><cas:userId>u-123</cas:userId><cas:username>alice</cas:username></cas:attributes></cas:authenticationSuccess></cas:serviceResponse>"#,
    );
    let start = stores.auth.start_login(None).await.unwrap();
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri("/auth/callback")
                .header(header::COOKIE, format!("brainid_login_state={}", start.state))
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(Body::from(form_body(&[("ticket", "ST-axum")])))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::LOCATION).and_then(|v| v.to_str().ok()),
        Some("/")
    );
    let cookie = form_cookie(response.headers().get(header::SET_COOKIE).unwrap().to_str().unwrap());
    assert!(stores.sessions.len().await.unwrap() == 1);
    let check = app
        .clone()
        .oneshot(
            Request::builder()
                .method("GET")
                .uri("/auth/session-check")
                .header(header::COOKIE, cookie.clone())
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(check.status(), StatusCode::OK);
    assert_eq!(body_json(check).await["subject"], json!("u-123"));

    // CAS server failure surfaces as 500 server_error on the callback route.
    server.state.set_cas_response(500, "down");
    let start = stores.auth.start_login(None).await.unwrap();
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri("/auth/callback")
                .header(header::COOKIE, format!("brainid_login_state={}", start.state))
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(Body::from(form_body(&[("ticket", "ST-fail")])))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::INTERNAL_SERVER_ERROR);
    assert_eq!(
        response.headers().get(header::CONTENT_TYPE).and_then(|v| v.to_str().ok()),
        Some("application/json")
    );
    assert_eq!(
        response.headers().get(header::CACHE_CONTROL).and_then(|v| v.to_str().ok()),
        Some("no-store")
    );
    let body = body_json(response).await;
    assert_eq!(body.get("error"), Some(&json!("server_error")));

    // Non-OIDC local logout redirects to plain /connect/logout without RP parameters.
    let response = app
        .oneshot(
            Request::builder()
                .method("GET")
                .uri("/logout")
                .header(header::COOKIE, cookie.clone())
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::LOCATION).and_then(|v| v.to_str().ok()),
        Some(format!("{}/connect/logout", server.base_url).as_str())
    );
}

fn fixture_private_key() -> RsaPrivateKey {
    RsaPrivateKey::from_pkcs8_pem(FIXTURE_KEY_PEM).expect("fixture key")
}

fn sign_fixture_rs256(claims: Value) -> String {
    let header = json!({"alg": "RS256", "typ": "JWT", "kid": "jwt-test"});
    let header_b64 = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&header).unwrap());
    let claims_b64 = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&claims).unwrap());
    let signing_input = format!("{header_b64}.{claims_b64}");
    let signing_key = SigningKey::<Sha256>::new(fixture_private_key());
    let signature = signing_key.sign(signing_input.as_bytes());
    format!(
        "{signing_input}.{}",
        URL_SAFE_NO_PAD.encode(signature.to_bytes())
    )
}

#[tokio::test]
async fn axum_jwt_post_and_get_callback_and_plain_logout() {
    let server = MockAuthServer::start().await;
    let mut config = test_config(&server.base_url);
    config.protocol = "jwt".to_string();
    config.jwt_public_key = FIXTURE_CERT_PEM.to_string();
    let stores = build_auth(config);
    let app = router(stores.auth.clone());
    let now = common::now_seconds();
    let start = stores.auth.start_login(None).await.unwrap();
    let pending = stores
        .pending
        .peek_pending_login(&start.state)
        .await
        .unwrap()
        .unwrap();
    let claims = json!({
        "iss": format!("{}/connect/demo/jwt/sso", server.base_url),
        "aud": "demo",
        "sub": "jwt-axum-user",
        "exp": now + 300,
        "iat": now,
        "nonce": pending.nonce,
        "jti": "jti-axum-1",
    });
    let token = sign_fixture_rs256(claims);

    // POST form callback.
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri("/auth/callback")
                .header(header::COOKIE, format!("brainid_login_state={}", start.state))
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(Body::from(form_body(&[
                    ("id_token", &token),
                    ("target_url", "/jwt-post"),
                ])))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::LOCATION).and_then(|v| v.to_str().ok()),
        Some("/jwt-post")
    );
    let cookie = form_cookie(response.headers().get(header::SET_COOKIE).unwrap().to_str().unwrap());

    // GET query callback.
    let start2 = stores.auth.start_login(None).await.unwrap();
    let pending2 = stores
        .pending
        .peek_pending_login(&start2.state)
        .await
        .unwrap()
        .unwrap();
    let claims2 = json!({
        "iss": format!("{}/connect/demo/jwt/sso", server.base_url),
        "aud": ["other", "demo"],
        "sub": "jwt-axum-user-2",
        "exp": now + 300,
        "iat": now,
        "nonce": pending2.nonce,
        "jti": "jti-axum-2",
    });
    let token2 = sign_fixture_rs256(claims2);
    let query = form_body(&[("id_token", &token2), ("target_url", "/jwt-get")]);
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("GET")
                .uri(format!("/auth/callback?{query}"))
                .header(header::COOKIE, format!("brainid_login_state={}", start2.state))
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::LOCATION).and_then(|v| v.to_str().ok()),
        Some("/jwt-get")
    );

    // Invalid JWT is a 400 JSON error.
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri("/auth/callback")
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(Body::from(form_body(&[("id_token", "bad-token")])))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    assert_eq!(
        body_json(response).await.get("error"),
        Some(&json!("invalid_request"))
    );

    // JWT session has id_token set, but local logout is non-OIDC and redirects plainly.
    let response = app
        .oneshot(
            Request::builder()
                .method("GET")
                .uri("/logout")
                .header(header::COOKIE, cookie.clone())
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::LOCATION).and_then(|v| v.to_str().ok()),
        Some(format!("{}/connect/logout", server.base_url).as_str())
    );
}

#[tokio::test]
async fn axum_form_post_callback_session_and_validation() {
    let server = MockAuthServer::start().await;
    let mut config = test_config(&server.base_url);
    config.protocol = "form".to_string();
    let stores = build_auth(config);
    let app = router(stores.auth.clone());

    // Missing username -> 400 JSON error.
    let start = stores.auth.start_login(None).await.unwrap();
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri("/auth/callback")
                .header(header::COOKIE, format!("brainid_login_state={}", start.state))
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(Body::from(form_body(&[
                    ("password", "secret"),
                ])))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    assert_eq!(
        body_json(response).await.get("error"),
        Some(&json!("invalid_request"))
    );

    let start = stores.auth.start_login(None).await.unwrap();
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri("/auth/callback")
                .header(header::COOKIE, format!("brainid_login_state={}", start.state))
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(Body::from(form_body(&[
                    ("username", "form-axum-user"),
                    ("password", "form-secret-password"),
                    ("email", "form@example.com"),
                ])))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::LOCATION).and_then(|v| v.to_str().ok()),
        Some("/")
    );
    let cookie = form_cookie(response.headers().get(header::SET_COOKIE).unwrap().to_str().unwrap());
    let check = app
        .oneshot(
            Request::builder()
                .method("GET")
                .uri("/auth/session-check")
                .header(header::COOKIE, cookie.clone())
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(check.status(), StatusCode::OK);
    let body = body_json(check).await;
    assert_eq!(body["subject"], json!("form-axum-user"));
}

fn fixed_clock_auth(config: BrainIDConfig) -> TestAuth {
    let clock = Arc::new(AtomicU64::new(FIXED_NOW));
    let clock_ref = clock.clone();
    let clock_fn: brainid_oapi_sdk::ClockFn =
        Arc::new(move || clock_ref.load(Ordering::SeqCst));
    let sessions = Arc::new(InMemorySessionStore::with_clock(clock_fn.clone()));
    let pending = Arc::new(InMemoryPendingLoginStore::with_clock(clock_fn.clone()));
    let logout = Arc::new(InMemoryLogoutStore::with_clock(clock_fn.clone()));
    let auth = Arc::new(
        BrainIDAuth::with_stores(config, sessions.clone(), pending.clone(), logout.clone())
            .unwrap()
            .with_clock(clock_fn),
    );
    TestAuth {
        auth,
        sessions,
        pending,
        logout,
    }
}

#[tokio::test]
async fn axum_saml_post_callback_with_fixture() {
    let mut config = BrainIDConfig::new(
        "https://auth.example.com",
        "demo-app",
        "client-1",
        "secret-value",
        "https://app.example.com/auth/callback",
        "https://app.example.com/after-logout",
    );
    config.protocol = "saml".to_string();
    config.saml_sp_entity_id = "https://app.example.com/saml/metadata".to_string();
    // Shared fixture IDP entity ID (contract fixture); the SDK default is the real BrainID /saml suffix.
    config.saml_idp_entity_id = "https://auth.example.com/connect/demo-app".to_string();
    config.saml_idp_certificate = FIXTURE_CERT_PEM.to_string();
    let stores = fixed_clock_auth(config);
    stores
        .pending
        .save_pending_login(
            PendingLogin {
                state: FIXTURE_RELAY_STATE.to_string(),
                nonce: String::new(),
                code_verifier: String::new(),
                redirect_after: "/saml-axum".to_string(),
                created_at: FIXED_NOW,
                request_id: FIXTURE_REQUEST_ID.to_string(),
                state_cookie_hash: String::new(),
            },
            600,
        )
        .await
        .unwrap();
    let app = router(stores.auth.clone());
    let body = form_body(&[
        ("SAMLResponse", SIGNED_SAML_B64.trim()),
        ("RelayState", FIXTURE_RELAY_STATE),
    ]);
    let response = app
        .oneshot(
            Request::builder()
                .method("POST")
                .uri("/auth/callback")
                .header(
                    header::COOKIE,
                    format!("brainid_login_state={FIXTURE_RELAY_STATE}"),
                )
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(Body::from(body))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::LOCATION).and_then(|v| v.to_str().ok()),
        Some("/saml-axum")
    );
    assert!(response.headers().get(header::SET_COOKIE).is_some());
    assert_eq!(stores.sessions.len().await.unwrap(), 1);
}
