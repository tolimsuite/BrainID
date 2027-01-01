mod common;

use std::collections::HashMap;

use base64::Engine;
use base64::engine::general_purpose::{STANDARD, URL_SAFE_NO_PAD};
use brainid_oapi_sdk::{BrainIDError, SessionStore};
use serde_json::{Value, json};

use common::{
    APP_CODE, CLIENT_ID, CLIENT_SECRET, MockAuthServer, TestAuth, app_key, app_key2, id_token_claims,
    logout_key, mock_auth, now_seconds,
};

fn callback_params(code: &str, state: &str) -> HashMap<String, String> {
    let mut params = HashMap::new();
    params.insert("code".to_string(), code.to_string());
    params.insert("state".to_string(), state.to_string());
    params
}

async fn start_login_with_pending(stores: &TestAuth, redirect: Option<&str>) -> (String, String) {
    let start = stores.auth.start_login(redirect).await.unwrap();
    let pending = stores
        .pending
        .peek_pending_login(&start.state)
        .await
        .unwrap()
        .unwrap();
    (start.state, pending.nonce)
}

#[tokio::test]
async fn handle_callback_success_creates_session() {
    let server = MockAuthServer::start().await;
    let mut config = server.config();
    config.session_ttl_seconds = 120;
    let stores = common::build_auth(config.clone());
    let start = stores.auth.start_login(Some("/after")).await.unwrap();
    let pending = stores
        .pending
        .peek_pending_login(&start.state)
        .await
        .unwrap()
        .unwrap();
    assert_eq!(pending.redirect_after, "/after");

    let claims = id_token_claims(&server.base_url, &pending.nonce, "user-1", Some("sid-1"));
    let id_token = app_key().sign_rs256(claims.clone());
    server.state.set_token_body(json!({
        "id_token": id_token,
        "access_token": "access-token-1",
        "refresh_token": "refresh-token-1",
        "expires_in": 1200,
    }));

    let before = now_seconds();
    let result = stores
        .auth
        .handle_callback_with_state(&callback_params("code-123", &start.state), Some(&start.state))
        .await
        .unwrap();
    let after = now_seconds();

    assert_eq!(result.redirect_after, "/after");
    let session = &result.session;
    assert!(!session.session_id.is_empty());
    assert_eq!(session.subject, "user-1");
    assert_eq!(session.sid.as_deref(), Some("sid-1"));
    assert_eq!(session.id_token, id_token);
    assert_eq!(session.access_token, "access-token-1");
    assert_eq!(session.refresh_token.as_deref(), Some("refresh-token-1"));
    assert_eq!(session.claims.get("sub"), Some(&json!("user-1")));
    assert_eq!(session.claims.get("nonce"), Some(&json!(pending.nonce)));
    assert_eq!(Value::Object(session.claims.clone()), claims);
    assert!(session.created_at >= before && session.created_at <= after);
    assert_eq!(session.last_accessed_at, session.created_at);
    assert_eq!(session.expires_at, session.created_at + 120);

    // Session is persisted and authenticatable.
    let loaded = stores
        .auth
        .authenticate_session(&session.session_id)
        .await
        .unwrap()
        .expect("session exists");
    assert_eq!(loaded.subject, "user-1");
    assert_eq!(
        stores.sessions.get_session(&session.session_id).await.unwrap(),
        Some(session.clone())
    );

    // Verify token request shape.
    let requests = server.state.token_requests();
    assert_eq!(requests.len(), 1);
    let request = &requests[0];
    assert_eq!(request.method, "POST");
    assert_eq!(request.path, format!("/connect/{APP_CODE}/token"));
    let expected_basic = format!(
        "Basic {}",
        STANDARD.encode(format!("{CLIENT_ID}:{CLIENT_SECRET}"))
    );
    assert_eq!(
        request.headers.get("authorization").map(String::as_str),
        Some(expected_basic.as_str())
    );
    assert_eq!(
        request.headers.get("accept").map(String::as_str),
        Some("application/json")
    );
    assert!(request
        .headers
        .get("content-type")
        .is_some_and(|value| value.starts_with("application/x-www-form-urlencoded")));
    let form: HashMap<String, String> = url::form_urlencoded::parse(request.body.as_bytes())
        .map(|(k, v)| (k.into_owned(), v.into_owned()))
        .collect();
    assert_eq!(form.get("grant_type").map(String::as_str), Some("authorization_code"));
    assert_eq!(form.get("code").map(String::as_str), Some("code-123"));
    assert_eq!(
        form.get("redirect_uri").map(String::as_str),
        Some(config.redirect_uri.as_str())
    );
    assert_eq!(
        form.get("code_verifier").map(String::as_str),
        Some(pending.code_verifier.as_str())
    );

    // Pending login was consumed: replaying the state fails.
    let replay = stores
        .auth
        .handle_callback_with_state(&callback_params("code-123", &start.state), Some(&start.state))
        .await
        .unwrap_err();
    assert!(matches!(replay, BrainIDError::InvalidRequest(_)));
    assert_eq!(server.state.token_requests().len(), 1);
}

#[tokio::test]
async fn handle_callback_defaults_and_empty_access_token() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let (state, nonce) = start_login_with_pending(&stores, None).await;
    let id_token = app_key().sign_rs256(id_token_claims(&server.base_url, &nonce, "user-2", None));
    server.state.set_token_body(json!({
        "id_token": id_token,
        "access_token": "",
    }));
    let result = stores
        .auth
        .handle_callback_with_state(&callback_params("code-2", &state), Some(&state))
        .await
        .unwrap();
    assert_eq!(result.redirect_after, "/");
    assert_eq!(result.session.access_token, "");
    assert_eq!(result.session.refresh_token, None);
    assert_eq!(result.session.sid, None);
}

#[tokio::test]
async fn handle_callback_rejects_invalid_parameters_and_token_responses() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);

    let mut error_params = HashMap::new();
    error_params.insert("error".to_string(), "access_denied".to_string());
    error_params.insert("error_description".to_string(), "user cancelled".to_string());
    let error = stores.auth.handle_callback(&error_params).await.unwrap_err();
    match error {
        BrainIDError::InvalidRequest(message) => {
            assert!(message.contains("access_denied"));
            assert!(message.contains("user cancelled"));
        }
        other => panic!("unexpected error: {other:?}"),
    }

    let mut missing_code = HashMap::new();
    missing_code.insert("state".to_string(), "x".to_string());
    assert!(matches!(
        stores.auth.handle_callback(&missing_code).await.unwrap_err(),
        BrainIDError::InvalidRequest(_)
    ));
    let mut missing_state = HashMap::new();
    missing_state.insert("code".to_string(), "x".to_string());
    assert!(matches!(
        stores.auth.handle_callback(&missing_state).await.unwrap_err(),
        BrainIDError::InvalidRequest(_)
    ));
    let unknown_state = callback_params("code", "unknown-state");
    assert!(matches!(
        stores.auth.handle_callback(&unknown_state).await.unwrap_err(),
        BrainIDError::InvalidRequest(_)
    ));
    assert!(server.state.token_requests().is_empty());

    // Non-2xx token endpoint response.
    let (state, _) = start_login_with_pending(&stores, None).await;
    server.state.set_token_status(400);
    server.state.set_token_body(json!({
        "error": "invalid_grant",
        "error_description": "code expired",
    }));
    let error = stores
        .auth
        .handle_callback_with_state(&callback_params("code", &state), Some(&state))
        .await
        .unwrap_err();
    match error {
        BrainIDError::TokenExchangeError(message) => {
            assert!(message.contains("400"));
            assert!(message.contains("invalid_grant"));
            assert!(message.contains("code expired"));
            assert!(!message.contains(CLIENT_SECRET));
        }
        other => panic!("unexpected error: {other:?}"),
    }

    // Missing id_token, invalid JSON, missing fields.
    server.state.set_token_status(200);
    for body in [
        json!({"access_token": "only-access"}),
        json!({"id_token": ""}),
        json!({"id_token": 123}),
        json!({"id_token": "x", "access_token": 5}),
        json!({"id_token": "x", "refresh_token": 5}),
        json!({"id_token": "x", "expires_in": "abc"}),
    ] {
        let (state, _) = start_login_with_pending(&stores, None).await;
        server.state.set_token_body(body);
        assert!(matches!(
            stores
                .auth
                .handle_callback_with_state(&callback_params("code", &state), Some(&state))
                .await
                .unwrap_err(),
            BrainIDError::TokenExchangeError(_)
        ));
    }
    assert!(stores.sessions.len().await.unwrap() == 0);

    // Token endpoint returns non-JSON.
    let (state, _) = start_login_with_pending(&stores, None).await;
    server.state.set_token_body(json!("just text"));
    assert!(matches!(
        stores
            .auth
            .handle_callback_with_state(&callback_params("code", &state), Some(&state))
            .await
            .unwrap_err(),
        BrainIDError::TokenExchangeError(_)
    ));
}

async fn run_id_token_case(
    server: &MockAuthServer,
    stores: &TestAuth,
    mutate: impl FnOnce(&mut Value, u64),
    sign_with: &common::TestKey,
) -> Result<(), BrainIDError> {
    let (state, nonce) = start_login_with_pending(stores, None).await;
    let now = now_seconds();
    let mut claims = id_token_claims(&server.base_url, &nonce, "user-1", Some("sid-1"));
    mutate(&mut claims, now);
    let token = sign_with.sign_rs256(claims);
    server.state.set_token_body(json!({
        "id_token": token,
        "access_token": "access",
    }));
    stores
        .auth
        .handle_callback_with_state(&callback_params("code", &state), Some(&state))
        .await
        .map(|_| ())
}

#[tokio::test]
async fn handle_callback_rejects_invalid_id_tokens() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);

    type ClaimMutation = Box<dyn Fn(&mut Value, u64)>;
    let cases: Vec<(&str, ClaimMutation)> = vec![
        ("nonce mismatch", Box::new(|claims, _| claims["nonce"] = json!("wrong"))),
        ("aud mismatch", Box::new(|claims, _| claims["aud"] = json!("other-client"))),
        (
            "aud array mismatch",
            Box::new(|claims, _| claims["aud"] = json!(["other", "another"])),
        ),
        ("expired", Box::new(|claims, now| claims["exp"] = json!(now - 120))),
        ("future iat", Box::new(|claims, now| claims["iat"] = json!(now + 3600))),
        ("issuer mismatch", Box::new(|claims, _| claims["iss"] = json!("https://evil.example/connect/demo"))),
        ("missing sub", Box::new(|claims, _| {
            claims.as_object_mut().unwrap().remove("sub");
        })),
        ("empty sub", Box::new(|claims, _| claims["sub"] = json!(""))),
        ("missing nonce", Box::new(|claims, _| {
            claims.as_object_mut().unwrap().remove("nonce");
        })),
        ("missing exp", Box::new(|claims, _| {
            claims.as_object_mut().unwrap().remove("exp");
        })),
    ];
    for (name, mutate) in cases {
        let error = match run_id_token_case(&server, &stores, mutate, app_key()).await {
            Ok(_) => panic!("case {name} unexpectedly succeeded"),
            Err(error) => error,
        };
        assert!(
            matches!(error, BrainIDError::InvalidToken(_)),
            "case {name} expected InvalidToken, got {error:?}"
        );
    }

    // Bad signature (signed with key2 while JWKS only has key1).
    let error = run_id_token_case(&server, &stores, |_, _| {}, app_key2())
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    // Unsupported alg.
    let (state, nonce) = start_login_with_pending(&stores, None).await;
    let claims = id_token_claims(&server.base_url, &nonce, "user-1", None);
    let header = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&json!({"alg": "HS256", "typ": "JWT"})).unwrap());
    let payload = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&claims).unwrap());
    let token = format!("{header}.{payload}.{}", URL_SAFE_NO_PAD.encode("sig"));
    server.state.set_token_body(json!({"id_token": token}));
    let error = stores
        .auth
        .handle_callback_with_state(&callback_params("code", &state), Some(&state))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    assert_eq!(stores.sessions.len().await.unwrap(), 0);
}

#[tokio::test]
async fn jwks_cache_refreshes_on_kid_rotation_and_supports_single_jwk() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);

    let (state, nonce) = start_login_with_pending(&stores, None).await;
    let token = app_key().sign_rs256(id_token_claims(&server.base_url, &nonce, "user-1", None));
    server.state.set_token_body(json!({"id_token": token}));
    stores
        .auth
        .handle_callback_with_state(&callback_params("code-1", &state), Some(&state))
        .await
        .unwrap();
    assert_eq!(server.state.jwks_calls("/connect/demo/jwks"), 1);

    // Second verify uses cache.
    let verify_token =
        app_key().sign_rs256(id_token_claims(&server.base_url, "n1", "user-1", None));
    stores.auth.verify_id_token(&verify_token, "n1").await.unwrap();
    assert_eq!(server.state.jwks_calls("/connect/demo/jwks"), 1);

    // Rotate the JWKS to key2, sign a callback ID token with key2: forces one refresh.
    server
        .state
        .set_app_jwks(json!({"keys": [app_key2().jwk()]}));
    let (state, nonce) = start_login_with_pending(&stores, None).await;
    let token = app_key2().sign_rs256(id_token_claims(&server.base_url, &nonce, "user-2", None));
    server.state.set_token_body(json!({"id_token": token}));
    let result = stores
        .auth
        .handle_callback_with_state(&callback_params("code-2", &state), Some(&state))
        .await
        .unwrap();
    assert_eq!(result.session.subject, "user-2");
    assert_eq!(server.state.jwks_calls("/connect/demo/jwks"), 2);

    // Single JWK object (without "keys" wrapper) is accepted.
    server.state.set_app_jwks(app_key().jwk());
    let fresh = common::build_auth(server.config());
    let token = app_key().sign_rs256(id_token_claims(&server.base_url, "n2", "user-3", None));
    fresh.auth.verify_id_token(&token, "n2").await.unwrap();

    // Unknown kid after refresh fails.
    let token = logout_key().sign_rs256(id_token_claims(&server.base_url, "n3", "user-4", None));
    let error = fresh.auth.verify_id_token(&token, "n3").await.unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    // JWKS HTTP failure is a retryable ServerError.
    server.state.set_app_jwks_status(500);
    let fresh = common::build_auth(server.config());
    let token = app_key().sign_rs256(id_token_claims(&server.base_url, "n4", "user-5", None));
    let error = fresh.auth.verify_id_token(&token, "n4").await.unwrap_err();
    assert!(matches!(error, BrainIDError::ServerError(_)));
}
