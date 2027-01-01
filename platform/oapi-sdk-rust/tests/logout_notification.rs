mod common;

use std::collections::HashMap;

use brainid_oapi_sdk::{
    LogoutStore, LogoutTokenOutcome, SdkRequest, SdkResponse, SessionStore, compute_test_proof,
    verify_test_proof,
};
use serde_json::{Value, json};

use common::{
    CLIENT_SECRET, LOGOUT_EVENT, MockAuthServer, issuer_for, logout_claims, logout_key,
    logout_key2, mock_auth, now_seconds, save_test_session, sign_logout_token, test_config,
};

fn assert_json_headers(response: &SdkResponse) {
    assert_eq!(response.header("content-type"), Some("application/json"));
    assert_eq!(response.header("cache-control"), Some("no-store"));
}

#[tokio::test]
async fn invalid_kid_header_values_reject_before_jwks_fetch() {
    for kid in [json!(""), Value::Null, json!(123)] {
        let server = MockAuthServer::start().await;
        let stores = mock_auth(&server);
        let header = json!({"alg": "RS256", "typ": "logout+jwt", "kid": kid});
        let claims = logout_claims(&issuer_for(&server.base_url), "jti-bad-kid", Some("user-1"), Some("sid-1"));
        let token = logout_key().sign_jwt(header, claims);
        let response = stores
            .auth
            .handle_logout_notification(jwt_request(&token))
            .await;
        assert_eq!(response.status, 400);
        assert!(server.state.jwks_calls.lock().unwrap().is_empty());
    }
}

fn jwt_request(token: &str) -> SdkRequest {
    SdkRequest::new(
        "POST",
        Some("application/jwt"),
        HashMap::new(),
        token.as_bytes().to_vec(),
    )
}

fn form_request(body: &str) -> SdkRequest {
    SdkRequest::new(
        "POST",
        Some("application/x-www-form-urlencoded"),
        HashMap::new(),
        body.as_bytes().to_vec(),
    )
}

fn json_request(body: &str) -> SdkRequest {
    SdkRequest::new(
        "POST",
        Some("application/json"),
        HashMap::new(),
        body.as_bytes().to_vec(),
    )
}

fn body_json(response: &SdkResponse) -> Value {
    response.json_body().expect("response body is JSON")
}

#[tokio::test]
async fn logout_jwt_by_sid_deletes_only_matching_sessions() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    save_test_session(&stores.sessions, "s1", "user-1", Some("sid-1")).await;
    save_test_session(&stores.sessions, "s2", "user-1", Some("sid-2")).await;
    save_test_session(&stores.sessions, "s3", "user-2", Some("sid-1")).await;
    save_test_session(&stores.sessions, "s4", "user-1", None).await;

    let claims = logout_claims(&issuer_for(&server.base_url), "jti-sid-1", Some("user-1"), Some("sid-1"));
    let token = sign_logout_token(logout_key(), claims);
    let response = stores
        .auth
        .handle_logout_notification(jwt_request(&token))
        .await;
    assert_eq!(response.status, 200);
    assert_json_headers(&response);
    assert_eq!(body_json(&response), json!({"ok": true}));

    assert!(stores.sessions.get_session("s1").await.unwrap().is_none());
    assert!(stores.sessions.get_session("s3").await.unwrap().is_none());
    assert!(stores.sessions.get_session("s2").await.unwrap().is_some());
    assert!(stores.sessions.get_session("s4").await.unwrap().is_some());
    assert!(stores.logout.revoked_sid("sid-1").await.unwrap());
    assert!(!stores.logout.revoked_subject("user-1").await.unwrap());

    // New sessions for the same subject are not blocked by a sid-only logout.
    save_test_session(&stores.sessions, "s5", "user-1", Some("sid-new")).await;
    assert!(stores.auth.authenticate_session("s5").await.unwrap().is_some());
    assert!(stores.auth.authenticate_session("s1").await.unwrap().is_none());

    // Response bodies never leak the client secret or the raw token.
    let raw = response.body_text();
    assert!(!raw.contains(CLIENT_SECRET));
    assert!(!raw.contains(&token));
}

#[tokio::test]
async fn logout_notification_accepts_all_supported_formats() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let issuer = issuer_for(&server.base_url);
    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-format-1", Some("user-1"), Some("sid-1")),
    );

    // application/x-www-form-urlencoded body.
    save_test_session(&stores.sessions, "f1", "user-1", Some("sid-1")).await;
    let encoded = url::form_urlencoded::Serializer::new(String::new())
        .append_pair("logout_token", &token)
        .finish();
    let response = stores
        .auth
        .handle_logout_notification(form_request(&encoded))
        .await;
    assert_eq!(response.status, 200);
    assert_eq!(body_json(&response), json!({"ok": true}));
    assert!(stores.sessions.get_session("f1").await.unwrap().is_none());

    // Query fallback when the form body is empty.
    let token2 = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-format-2", Some("user-1"), Some("sid-2")),
    );
    let mut query = HashMap::new();
    query.insert("logout_token".to_string(), token2.clone());
    let request = SdkRequest::new(
        "POST",
        Some("application/x-www-form-urlencoded"),
        query.clone(),
        Vec::new(),
    );
    let response = stores.auth.handle_logout_notification(request).await;
    assert_eq!(response.status, 200);
    assert_eq!(body_json(&response), json!({"ok": true}));

    // Missing/unknown content type: try form body then query fallback.
    let token3 = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-format-3", Some("user-1"), Some("sid-3")),
    );
    let encoded3 = url::form_urlencoded::Serializer::new(String::new())
        .append_pair("logout_token", &token3)
        .finish();
    let request = SdkRequest::new("POST", None, HashMap::new(), encoded3.into_bytes());
    assert_eq!(stores.auth.handle_logout_notification(request).await.status, 200);

    let token4 = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-format-4", Some("user-1"), Some("sid-4")),
    );
    let mut query4 = HashMap::new();
    query4.insert("logout_token".to_string(), token4);
    let request = SdkRequest::new(
        "POST",
        Some("text/plain"),
        query4,
        b"not a form".to_vec(),
    );
    assert_eq!(stores.auth.handle_logout_notification(request).await.status, 200);

    // application/json body.
    let token5 = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-format-5", Some("user-1"), Some("sid-5")),
    );
    let response = stores
        .auth
        .handle_logout_notification(json_request(&json!({"logout_token": token5}).to_string()))
        .await;
    assert_eq!(response.status, 200);
    assert_eq!(body_json(&response), json!({"ok": true}));

    // application/jwt with parameters and different casing, with whitespace around body.
    let token6 = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-format-6", Some("user-1"), Some("sid-6")),
    );
    let request = SdkRequest::new(
        "POST",
        Some(" Application/JWT ; charset=utf-8"),
        HashMap::new(),
        format!("  {token6}\n").into_bytes(),
    );
    assert_eq!(stores.auth.handle_logout_notification(request).await.status, 200);

    // Format errors.
    let invalid = stores
        .auth
        .handle_logout_notification(json_request("not json"))
        .await;
    assert_eq!(invalid.status, 400);
    assert_json_headers(&invalid);
    assert_eq!(body_json(&invalid).get("error"), Some(&json!("invalid_request")));

    let invalid = stores
        .auth
        .handle_logout_notification(json_request("{}"))
        .await;
    assert_eq!(invalid.status, 400);

    let invalid = stores
        .auth
        .handle_logout_notification(SdkRequest::new(
            "POST",
            Some("application/jwt"),
            HashMap::new(),
            Vec::new(),
        ))
        .await;
    assert_eq!(invalid.status, 400);
    assert_eq!(
        body_json(&invalid).get("error_description"),
        Some(&json!("empty logout token"))
    );

    let invalid = stores
        .auth
        .handle_logout_notification(SdkRequest::new(
            "POST",
            Some("application/jwt"),
            HashMap::new(),
            vec![0xff, 0xfe],
        ))
        .await;
    assert_eq!(invalid.status, 400);
    let invalid = stores
        .auth
        .handle_logout_notification(form_request("other=1"))
        .await;
    assert_eq!(invalid.status, 400);
}

#[tokio::test]
async fn logout_by_subject_deletes_all_sessions_and_duplicate_jti_is_idempotent() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let issuer = issuer_for(&server.base_url);
    save_test_session(&stores.sessions, "u1-a", "user-1", Some("sid-a")).await;
    save_test_session(&stores.sessions, "u1-b", "user-1", Some("sid-b")).await;
    save_test_session(&stores.sessions, "u2-a", "user-2", Some("sid-c")).await;

    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-sub-1", Some("user-1"), None),
    );
    let first = stores
        .auth
        .handle_logout_notification(jwt_request(&token))
        .await;
    assert_eq!(first.status, 200);
    assert_eq!(body_json(&first), json!({"ok": true}));
    assert!(stores.sessions.get_session("u1-a").await.unwrap().is_none());
    assert!(stores.sessions.get_session("u1-b").await.unwrap().is_none());
    assert!(stores.sessions.get_session("u2-a").await.unwrap().is_some());
    assert!(stores.logout.revoked_subject("user-1").await.unwrap());
    assert!(!stores.logout.revoked_sid("sid-a").await.unwrap());
    assert!(stores.auth.authenticate_session("u1-a").await.unwrap().is_none());

    // A fresh session for the revoked subject is rejected and deleted.
    save_test_session(&stores.sessions, "u1-new", "user-1", Some("sid-new")).await;
    assert!(stores.auth.authenticate_session("u1-new").await.unwrap().is_none());

    let second = stores
        .auth
        .handle_logout_notification(jwt_request(&token))
        .await;
    assert_eq!(second.status, 200);
    assert_json_headers(&second);
    assert_eq!(body_json(&second), json!({"ok": true, "duplicate": true}));

    // Unknown sid with valid token is still 200 and idempotent.
    let unknown = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-unknown-sid", Some("user-x"), Some("sid-does-not-exist")),
    );
    let response = stores
        .auth
        .handle_logout_notification(jwt_request(&unknown))
        .await;
    assert_eq!(response.status, 200);
    assert_eq!(body_json(&response), json!({"ok": true}));

    // Direct process_logout_token returns deleted_sessions count.
    save_test_session(&stores.sessions, "u2-b", "user-2", Some("sid-z")).await;
    let token2 = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-count", Some("user-2"), Some("sid-z")),
    );
    let outcome = stores
        .auth
        .process_logout_token(&token2, None)
        .await
        .unwrap();
    assert_eq!(outcome, LogoutTokenOutcome::Ok { deleted_sessions: 1 });
}

#[tokio::test]
async fn logout_notification_rejects_invalid_tokens() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let issuer = issuer_for(&server.base_url);
    let now = now_seconds();
    save_test_session(&stores.sessions, "keep", "user-keep", Some("sid-keep")).await;

    let base = logout_claims(&issuer, "jti-base", Some("user-1"), Some("sid-1"));
    let mut cases: Vec<(&str, String)> = Vec::new();
    cases.push((
        "bad signature",
        sign_logout_token(logout_key2(), base.clone()),
    ));
    for (name, mutate) in [
        (
            "wrong iss",
            Box::new(|claims: &mut Value| claims["iss"] = json!("https://evil.example/connect/demo"))
                as Box<dyn Fn(&mut Value)>,
        ),
        (
            "wrong aud",
            Box::new(|claims: &mut Value| claims["aud"] = json!("other-client")),
        ),
        (
            "wrong aud array",
            Box::new(|claims: &mut Value| claims["aud"] = json!(["other", "another"])),
        ),
        (
            "missing jti",
            Box::new(|claims: &mut Value| {
                claims.as_object_mut().unwrap().remove("jti");
            }),
        ),
        (
            "empty jti",
            Box::new(|claims: &mut Value| claims["jti"] = json!("")),
        ),
        (
            "non-string jti",
            Box::new(|claims: &mut Value| claims["jti"] = json!(42)),
        ),
        (
            "nonce present",
            Box::new(|claims: &mut Value| claims["nonce"] = json!("nonce-1")),
        ),
        (
            "missing events",
            Box::new(|claims: &mut Value| {
                claims.as_object_mut().unwrap().remove("events");
            }),
        ),
        (
            "events not object",
            Box::new(|claims: &mut Value| claims["events"] = json!("bad")),
        ),
        (
            "events missing key",
            Box::new(|claims: &mut Value| claims["events"] = json!({"other": {}})),
        ),
        (
            "events value not object",
            Box::new(|claims: &mut Value| claims["events"] = json!({LOGOUT_EVENT: "bad"})),
        ),
        (
            "future iat",
            Box::new(move |claims: &mut Value| claims["iat"] = json!(now + 3600)),
        ),
        (
            "missing iat",
            Box::new(|claims: &mut Value| {
                claims.as_object_mut().unwrap().remove("iat");
            }),
        ),
        (
            "non-numeric iat",
            Box::new(|claims: &mut Value| claims["iat"] = json!("now")),
        ),
        (
            "expired exp",
            Box::new(move |claims: &mut Value| claims["exp"] = json!(now - 3600)),
        ),
        (
            "non-numeric exp",
            Box::new(|claims: &mut Value| claims["exp"] = json!("later")),
        ),
        (
            "missing sub and sid",
            Box::new(|claims: &mut Value| {
                let obj = claims.as_object_mut().unwrap();
                obj.remove("sub");
                obj.remove("sid");
            }),
        ),
        (
            "empty sub and sid",
            Box::new(|claims: &mut Value| {
                claims["sub"] = json!("");
                claims["sid"] = json!("");
            }),
        ),
        (
            "non-string sub",
            Box::new(|claims: &mut Value| claims["sub"] = json!(123)),
        ),
        (
            "non-string sid",
            Box::new(|claims: &mut Value| claims["sid"] = json!(123)),
        ),
        (
            "null sub",
            Box::new(|claims: &mut Value| claims["sub"] = Value::Null),
        ),
    ] {
        let mut claims = base.clone();
        mutate(&mut claims);
        cases.push((name, sign_logout_token(logout_key(), claims)));
    }

    // Wrong typ / missing typ / unsupported alg.
    cases.push((
        "wrong typ",
        logout_key().sign_jwt(
            json!({"alg": "RS256", "typ": "JWT", "kid": logout_key().kid}),
            base.clone(),
        ),
    ));
    cases.push((
        "missing typ",
        logout_key().sign_jwt(
            json!({"alg": "RS256", "kid": logout_key().kid}),
            base.clone(),
        ),
    ));
    cases.push((
        "alg HS256",
        {
            use base64::Engine;
            use base64::engine::general_purpose::URL_SAFE_NO_PAD;
            let header = URL_SAFE_NO_PAD
                .encode(serde_json::to_vec(&json!({"alg": "HS256", "typ": "logout+jwt"})).unwrap());
            let payload = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&base).unwrap());
            format!(
                "{header}.{payload}.{}",
                URL_SAFE_NO_PAD.encode("signature")
            )
        },
    ));
    cases.push(("malformed", "not-a-jwt".to_string()));
    cases.push(("two segments", "aaa.bbb".to_string()));
    cases.push((
        "empty payload segment",
        format!("{}.e30.", "eyJhbGciOiJSUzI1NiIsInR5cCI6ImxvZ291dCtqd3QifQ"),
    ));

    for (name, token) in cases {
        let response = stores
            .auth
            .handle_logout_notification(jwt_request(&token))
            .await;
        assert_eq!(response.status, 400, "case {name} should return 400");
        assert_json_headers(&response);
        let body = body_json(&response);
        assert_eq!(
            body.get("error"),
            Some(&json!("invalid_request")),
            "case {name}"
        );
        assert!(
            body.get("error_description")
                .and_then(Value::as_str)
                .is_some_and(|value| !value.is_empty()),
            "case {name} should include error_description"
        );
        let text = response.body_text();
        assert!(!text.contains(CLIENT_SECRET), "case {name} leaked secret");
        if token.len() > 20 {
            assert!(!text.contains(&token), "case {name} leaked token");
        }
    }
    assert!(stores.sessions.get_session("keep").await.unwrap().is_some());
    assert_eq!(stores.sessions.len().await.unwrap(), 1);
}

#[tokio::test]
async fn logout_kid_rotation_kidless_and_single_jwk() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let issuer = issuer_for(&server.base_url);
    save_test_session(&stores.sessions, "rot-1", "user-1", Some("sid-rot")).await;

    let token1 = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-rot-1", Some("user-1"), Some("sid-rot")),
    );
    let response = stores
        .auth
        .handle_logout_notification(jwt_request(&token1))
        .await;
    assert_eq!(response.status, 200);
    assert_eq!(server.state.jwks_calls("/connect/jwks"), 1);

    // Rotate keys on the server; the old kid is cached but missing in the new set.
    server
        .state
        .set_logout_jwks(json!({"keys": [logout_key2().jwk()]}));
    save_test_session(&stores.sessions, "rot-2", "user-1", Some("sid-rot")).await;
    let token2 = sign_logout_token(
        logout_key2(),
        logout_claims(&issuer, "jti-rot-2", Some("user-1"), Some("sid-rot")),
    );
    let response = stores
        .auth
        .handle_logout_notification(jwt_request(&token2))
        .await;
    assert_eq!(response.status, 200);
    assert_eq!(body_json(&response), json!({"ok": true}));
    assert_eq!(server.state.jwks_calls("/connect/jwks"), 2);
    assert!(stores.sessions.get_session("rot-2").await.unwrap().is_none());

    // Unknown kid forces one refresh and still fails.
    let unknown_kid_token = logout_key2().sign_jwt(
        json!({"alg": "RS256", "typ": "logout+jwt", "kid": "no-such-kid"}),
        logout_claims(&issuer, "jti-unknown-kid", Some("user-1"), Some("sid-rot")),
    );
    let response = stores
        .auth
        .handle_logout_notification(jwt_request(&unknown_kid_token))
        .await;
    assert_eq!(response.status, 400);
    assert_eq!(server.state.jwks_calls("/connect/jwks"), 3);

    // Kidless token uses any RSA key; signature failure triggers refresh.
    let kidless = logout_key2().sign_jwt(
        json!({"alg": "RS256", "typ": "logout+jwt"}),
        logout_claims(&issuer, "jti-kidless-1", Some("user-1"), Some("sid-rot")),
    );
    let response = stores
        .auth
        .handle_logout_notification(jwt_request(&kidless))
        .await;
    assert_eq!(response.status, 200);

    server
        .state
        .set_logout_jwks(json!({"keys": [logout_key().jwk()]}));
    let kidless_rotated = logout_key().sign_jwt(
        json!({"alg": "RS256", "typ": "logout+jwt"}),
        logout_claims(&issuer, "jti-kidless-2", Some("user-1"), Some("sid-rot")),
    );
    let response = stores
        .auth
        .handle_logout_notification(jwt_request(&kidless_rotated))
        .await;
    assert_eq!(response.status, 200);

    // Single JWK object document.
    server.state.set_logout_jwks(logout_key2().jwk());
    let fresh = common::build_auth(test_config(&server.base_url));
    let single_token = sign_logout_token(
        logout_key2(),
        logout_claims(&issuer, "jti-single", Some("user-1"), Some("sid-single")),
    );
    let response = fresh
        .auth
        .handle_logout_notification(jwt_request(&single_token))
        .await;
    assert_eq!(response.status, 200);
}

#[tokio::test]
async fn logout_test_challenge_returns_proof_without_deleting_sessions() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let issuer = issuer_for(&server.base_url);
    save_test_session(&stores.sessions, "keep-1", "user-1", Some("sid-1")).await;

    let mut claims = logout_claims(&issuer, "jti-test-1", Some("user-1"), Some("sid-1"));
    claims["brainid_test"] = json!(true);
    let token = sign_logout_token(logout_key(), claims);
    for _ in 0..2 {
        let response = stores
            .auth
            .handle_logout_notification(jwt_request(&token))
            .await;
        assert_eq!(response.status, 200);
        assert_json_headers(&response);
        let body = body_json(&response);
        let proof = body.get("proof").and_then(Value::as_str).unwrap();
        assert_eq!(proof, compute_test_proof("jti-test-1", CLIENT_SECRET));
        assert_eq!(body.get("test"), Some(&json!(true)));
        assert_eq!(body.as_object().unwrap().len(), 2);
        assert!(verify_test_proof(proof, "jti-test-1", CLIENT_SECRET));
        assert!(!verify_test_proof(proof, "jti-test-1", "wrong"));
    }
    assert!(stores.sessions.get_session("keep-1").await.unwrap().is_some());
    assert!(!stores.logout.revoked_sid("sid-1").await.unwrap());
    assert!(!stores.logout.revoked_jti("jti-test-1").await.unwrap());

    // sub === "brainid:slo-verification" also triggers the challenge.
    let mut verification = logout_claims(&issuer, "jti-test-2", Some("brainid:slo-verification"), None);
    verification.as_object_mut().unwrap().remove("exp");
    let token = sign_logout_token(logout_key(), verification);
    let response = stores
        .auth
        .handle_logout_notification(jwt_request(&token))
        .await;
    assert_eq!(response.status, 200);
    let body = body_json(&response);
    assert_eq!(body.get("test"), Some(&json!(true)));
    assert_eq!(
        body.get("proof").and_then(Value::as_str),
        Some(compute_test_proof("jti-test-2", CLIENT_SECRET).as_str())
    );
    assert!(stores.sessions.get_session("keep-1").await.unwrap().is_some());

    // Non-boolean brainid_test does not trigger the challenge; normal logout runs.
    let mut non_boolean = logout_claims(&issuer, "jti-test-3", Some("user-1"), Some("sid-1"));
    non_boolean["brainid_test"] = json!("true");
    let token = sign_logout_token(logout_key(), non_boolean);
    let response = stores
        .auth
        .handle_logout_notification(jwt_request(&token))
        .await;
    assert_eq!(response.status, 200);
    assert_eq!(body_json(&response), json!({"ok": true}));
    assert!(stores.sessions.get_session("keep-1").await.unwrap().is_none());
}

#[tokio::test]
async fn logout_notification_method_limits_jwks_failures_and_trailing_slash_claims() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let issuer = issuer_for(&server.base_url);

    // Method handling.
    let get_response = stores
        .auth
        .handle_logout_notification(SdkRequest::new(
            "GET",
            Some("application/jwt"),
            HashMap::new(),
            Vec::new(),
        ))
        .await;
    assert_eq!(get_response.status, 405);
    assert_eq!(get_response.header("allow"), Some("POST"));
    assert_json_headers(&get_response);
    assert_eq!(body_json(&get_response), json!({"error": "method_not_allowed"}));

    // Body too large.
    let too_large = stores
        .auth
        .handle_logout_notification(SdkRequest::new(
            "POST",
            Some("application/jwt"),
            HashMap::new(),
            vec![b'a'; 128 * 1024 + 1],
        ))
        .await;
    assert_eq!(too_large.status, 400);
    assert_json_headers(&too_large);
    assert_eq!(
        body_json(&too_large),
        json!({"error": "invalid_request", "error_description": "body too large"})
    );

    // Trailing slash in issuer, array audience, and optional exp are accepted.
    let mut claims = logout_claims(&format!("{issuer}/"), "jti-slash", Some("user-1"), None);
    claims["aud"] = json!(["other", "client-1"]);
    claims.as_object_mut().unwrap().remove("exp");
    let token = sign_logout_token(logout_key(), claims);
    let response = stores
        .auth
        .handle_logout_notification(jwt_request(&token))
        .await;
    assert_eq!(response.status, 200);
    assert_eq!(body_json(&response), json!({"ok": true}));

    // JWKS server failure -> 500 server_error.
    let failing = common::build_auth(test_config(&server.base_url));
    server.state.set_logout_jwks_status(500);
    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-server-fail", Some("user-2"), None),
    );
    let response = failing
        .auth
        .handle_logout_notification(jwt_request(&token))
        .await;
    assert_eq!(response.status, 500);
    assert_json_headers(&response);
    let body = body_json(&response);
    assert_eq!(body.get("error"), Some(&json!("server_error")));
    assert!(body
        .get("error_description")
        .and_then(Value::as_str)
        .is_some_and(|value| !value.is_empty()));
    let response_text = response.body_text();
    assert!(!response_text.contains(CLIENT_SECRET));
    assert!(!response_text.contains(&server.base_url));
}
