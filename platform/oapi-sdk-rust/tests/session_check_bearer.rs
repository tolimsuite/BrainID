mod common;

use std::collections::HashMap;
use std::sync::Arc;

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use brainid_oapi_sdk::{
    BrainIDError, InMemoryLogoutStore, InMemoryPendingLoginStore, InMemorySessionStore,
    LogoutStore, LogoutTokenOutcome, Session, SessionStore, resolve_authenticated_session,
};
use serde_json::{Value, json};

use common::{
    CLIENT_ID, CLIENT_SECRET, MockAuthServer, app_key, app_key2, bearer_claims, build_auth,
    issuer_for, logout_claims, logout_key, mock_auth, now_seconds, save_test_session,
    sign_logout_token,
};

fn assert_json_no_store(response: &brainid_oapi_sdk::SdkResponse) {
    assert_eq!(response.header("content-type"), Some("application/json"));
    assert_eq!(response.header("cache-control"), Some("no-store"));
}

fn bearer_header(token: &str) -> String {
    format!("Bearer {token}")
}

#[tokio::test]
async fn session_check_cookie_bearer_and_local_logout() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    save_test_session(&stores.sessions, "s1", "user-1", Some("sid-1")).await;

    let response = stores
        .auth
        .handle_session_check(Some("foo=bar; brainid_session=s1; baz=qux"), None)
        .await;
    assert_eq!(response.status, 200);
    assert_json_no_store(&response);
    assert_eq!(
        response.json_body().unwrap(),
        json!({
            "authenticated": true,
            "subject": "user-1",
            "sid": "sid-1",
            "session_id": "s1",
        })
    );

    let response = stores.auth.handle_session_check(None, None).await;
    assert_eq!(response.status, 401);
    assert_json_no_store(&response);
    assert_eq!(response.json_body().unwrap(), json!({"authenticated": false}));

    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=unknown"), None)
        .await;
    assert_eq!(response.status, 401);

    let response = stores
        .auth
        .handle_session_check(Some("brainid_session="), None)
        .await;
    assert_eq!(response.status, 401);

    // Cookie with session lacking sid reports null sid.
    save_test_session(&stores.sessions, "s-nosid", "user-2", None).await;
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s-nosid"), None)
        .await;
    assert_eq!(response.status, 200);
    assert_eq!(
        response.json_body().unwrap(),
        json!({
            "authenticated": true,
            "subject": "user-2",
            "sid": null,
            "session_id": "s-nosid",
        })
    );

    // GET/POST allowed; others return 405 with Allow header.
    let post = stores
        .auth
        .handle_session_check_for_method("POST", Some("brainid_session=s1"), None)
        .await;
    assert_eq!(post.status, 200);
    let get = stores
        .auth
        .handle_session_check_for_method("GET", Some("brainid_session=s1"), None)
        .await;
    assert_eq!(get.status, 200);
    let put = stores
        .auth
        .handle_session_check_for_method("PUT", Some("brainid_session=s1"), None)
        .await;
    assert_eq!(put.status, 405);
    assert_eq!(put.header("allow"), Some("GET, POST"));
    assert_json_no_store(&put);
    assert_eq!(
        put.json_body().unwrap(),
        json!({"error": "method_not_allowed"})
    );

    // Bearer JWT works and reports session_id null.
    let token = app_key().sign_rs256(bearer_claims(&server.base_url, "user-1", Some("sid-1"), Some("jti-1")));
    let response = stores
        .auth
        .handle_session_check(None, Some(&bearer_header(&token)))
        .await;
    assert_eq!(response.status, 200);
    assert_eq!(
        response.json_body().unwrap(),
        json!({
            "authenticated": true,
            "subject": "user-1",
            "sid": "sid-1",
            "session_id": null,
        })
    );

    // Invalid cookie falls back to valid bearer.
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=bogus"), Some(&bearer_header(&token)))
        .await;
    assert_eq!(response.status, 200);

    // Invalid bearer.
    let response = stores
        .auth
        .handle_session_check(None, Some("Bearer bad.token.value"))
        .await;
    assert_eq!(response.status, 401);
    assert_eq!(response.json_body().unwrap(), json!({"authenticated": false}));
    let response = stores
        .auth
        .handle_session_check(None, Some("Basic abc"))
        .await;
    assert_eq!(response.status, 401);

    // Local logout removes session and revokes the sid immediately.
    let logout = stores.auth.handle_local_logout(Some("s1")).await;
    assert_eq!(logout.status, 302);
    assert!(stores.logout.revoked_sid("sid-1").await.unwrap());
    assert!(stores.sessions.get_session("s1").await.unwrap().is_none());
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s1"), None)
        .await;
    assert_eq!(response.status, 401);
    let error = stores.auth.verify_bearer_token(&token).await.unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    // resolve_authenticated_session returns a bearer principal for valid tokens.
    let token2 = app_key().sign_rs256(bearer_claims(&server.base_url, "user-9", Some("sid-9"), None));
    let resolved = resolve_authenticated_session(
        &stores.auth,
        None,
        Some(&bearer_header(&token2)),
    )
    .await
    .expect("resolved bearer");
    assert_eq!(resolved.subject, "user-9");
    assert_eq!(resolved.sid.as_deref(), Some("sid-9"));
    assert!(resolved.session_id.is_none());
}

#[tokio::test]
async fn session_check_reflects_logout_notification_expiry_and_revocation() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let issuer = issuer_for(&server.base_url);
    save_test_session(&stores.sessions, "s1", "user-1", Some("sid-1")).await;
    save_test_session(&stores.sessions, "s2", "user-1", Some("sid-2")).await;
    save_test_session(&stores.sessions, "s3", "user-2", Some("sid-3")).await;

    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-session-check", Some("user-1"), Some("sid-1")),
    );
    let logout = stores
        .auth
        .handle_logout_notification(brainid_oapi_sdk::SdkRequest::new(
            "POST",
            Some("application/jwt"),
            HashMap::new(),
            token.into_bytes(),
        ))
        .await;
    assert_eq!(logout.status, 200);

    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s1"), None)
        .await;
    assert_eq!(response.status, 401);
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s2"), None)
        .await;
    assert_eq!(response.status, 200);

    // Subject revocation via logout token with only sub.
    let subject_token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-session-check-sub", Some("user-2"), None),
    );
    let logout = stores
        .auth
        .handle_logout_notification(brainid_oapi_sdk::SdkRequest::new(
            "POST",
            Some("application/jwt"),
            HashMap::new(),
            subject_token.into_bytes(),
        ))
        .await;
    assert_eq!(logout.status, 200);
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s3"), None)
        .await;
    assert_eq!(response.status, 401);

    // Direct revocation checks.
    let mut session = save_test_session(&stores.sessions, "s4", "user-4", Some("sid-4")).await;
    stores.logout.mark_revoked_sid("sid-4", 3600).await.unwrap();
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s4"), None)
        .await;
    assert_eq!(response.status, 401);
    assert!(stores.sessions.get_session("s4").await.unwrap().is_none());

    session.session_id = "s5".to_string();
    session.sid = Some("sid-5".to_string());
    session.subject = "user-5".to_string();
    stores.sessions.save_session(session.clone()).await.unwrap();
    stores
        .logout
        .mark_revoked_subject("user-5", 3600)
        .await
        .unwrap();
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s5"), None)
        .await;
    assert_eq!(response.status, 401);

    // Expired session returns 401.
    let now = now_seconds();
    let mut expired = session.clone();
    expired.session_id = "s6".to_string();
    expired.subject = "user-6".to_string();
    expired.sid = None;
    expired.expires_at = now - 1;
    stores.sessions.save_session(expired).await.unwrap();
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s6"), None)
        .await;
    assert_eq!(response.status, 401);

    // Invalid/revoked bearer tokens return 401.
    let revoked_token = app_key().sign_rs256(bearer_claims(
        &server.base_url,
        "user-1",
        Some("sid-1"),
        Some("jti-bearer-1"),
    ));
    let response = stores
        .auth
        .handle_session_check(None, Some(&bearer_header(&revoked_token)))
        .await;
    assert_eq!(response.status, 401);
}

#[tokio::test]
async fn session_check_with_introspection_enabled() {
    let server = MockAuthServer::start().await;
    let mut config = server.config();
    config.introspection_enabled = true;
    let stores = build_auth(config);

    save_test_session(&stores.sessions, "s-active", "user-1", Some("sid-1")).await;
    server
        .state
        .set_introspection("access-token-s-active", json!({"active": true}));
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s-active"), None)
        .await;
    assert_eq!(response.status, 200);
    assert_eq!(
        response.json_body().unwrap().get("authenticated"),
        Some(&json!(true))
    );

    let requests = server.state.introspect_requests();
    assert_eq!(requests.len(), 1);
    assert_eq!(requests[0].method, "POST");
    assert_eq!(requests[0].path, "/connect/demo/introspect");
    let expected_basic = format!(
        "Basic {}",
        STANDARD.encode(format!("{CLIENT_ID}:{CLIENT_SECRET}"))
    );
    assert_eq!(
        requests[0].headers.get("authorization").map(String::as_str),
        Some(expected_basic.as_str())
    );
    assert!(requests[0]
        .headers
        .get("content-type")
        .is_some_and(|value| value.starts_with("application/x-www-form-urlencoded")));
    let form: HashMap<String, String> = url::form_urlencoded::parse(requests[0].body.as_bytes())
        .map(|(k, v)| (k.into_owned(), v.into_owned()))
        .collect();
    assert_eq!(
        form.get("token").map(String::as_str),
        Some("access-token-s-active")
    );
    assert_eq!(
        form.get("token_type_hint").map(String::as_str),
        Some("access_token")
    );

    // Introspection inactive deletes the local session.
    save_test_session(&stores.sessions, "s-inactive", "user-2", Some("sid-2")).await;
    server
        .state
        .set_introspection("access-token-s-inactive", json!({"active": false}));
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s-inactive"), None)
        .await;
    assert_eq!(response.status, 401);
    assert!(stores.sessions.get_session("s-inactive").await.unwrap().is_none());

    // Introspection HTTP failure fails closed and deletes the session.
    save_test_session(&stores.sessions, "s-error", "user-3", Some("sid-3")).await;
    server.state.set_introspect_status(500);
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s-error"), None)
        .await;
    assert_eq!(response.status, 401);
    assert!(stores.sessions.get_session("s-error").await.unwrap().is_none());
    server.state.set_introspect_status(200);

    // Active response must be strict boolean true.
    save_test_session(&stores.sessions, "s-string", "user-4", Some("sid-4")).await;
    server
        .state
        .set_introspection("access-token-s-string", json!({"active": "true"}));
    let response = stores
        .auth
        .handle_session_check(Some("brainid_session=s-string"), None)
        .await;
    assert_eq!(response.status, 401);
}

#[tokio::test]
async fn verify_bearer_token_jwt_and_revocation() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);

    let claims = bearer_claims(&server.base_url, "user-1", Some("sid-1"), Some("jti-1"));
    let token = app_key().sign_rs256(claims.clone());
    let verified = stores.auth.verify_bearer_token(&token).await.unwrap();
    assert_eq!(verified.get("sub"), Some(&json!("user-1")));
    assert_eq!(verified.get("sid"), Some(&json!("sid-1")));

    let mut array_aud = claims.clone();
    array_aud["aud"] = json!(["other-client", "client-1"]);
    let token_array = app_key().sign_rs256(array_aud);
    assert!(stores.auth.verify_bearer_token(&token_array).await.is_ok());

    // Invalid token cases.
    let now = now_seconds();
    let invalid_cases: Vec<(&str, String)> = vec![
        (
            "expired",
            app_key().sign_rs256({
                let mut c = claims.clone();
                c["exp"] = json!(now - 3600);
                c
            }),
        ),
        (
            "missing exp",
            app_key().sign_rs256({
                let mut c = claims.clone();
                c.as_object_mut().unwrap().remove("exp");
                c
            }),
        ),
        (
            "future nbf",
            app_key().sign_rs256({
                let mut c = claims.clone();
                c["nbf"] = json!(now + 3600);
                c
            }),
        ),
        (
            "wrong issuer",
            app_key().sign_rs256({
                let mut c = claims.clone();
                c["iss"] = json!("https://evil.example/connect/demo");
                c
            }),
        ),
        (
            "wrong audience",
            app_key().sign_rs256({
                let mut c = claims.clone();
                c["aud"] = json!("other-client");
                c
            }),
        ),
        (
            "bad signature",
            app_key2().sign_rs256(claims.clone()),
        ),
        (
            "wrong alg",
            {
                use base64::Engine;
                use base64::engine::general_purpose::URL_SAFE_NO_PAD;
                let header = URL_SAFE_NO_PAD
                    .encode(serde_json::to_vec(&json!({"alg": "HS256"})).unwrap());
                let payload = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&claims).unwrap());
                format!("{header}.{payload}.{}", URL_SAFE_NO_PAD.encode("sig"))
            },
        ),
        ("malformed", "not-a-jwt".to_string()),
        ("two segments", "aaa.bbb".to_string()),
        ("empty", String::new()),
    ];
    for (name, token) in invalid_cases {
        let error = stores
            .auth
            .verify_bearer_token(&token)
            .await
            .expect_err(&format!("case {name} should fail"));
        assert!(
            matches!(error, BrainIDError::InvalidToken(_)),
            "case {name}: {error:?}"
        );
    }

    // Revocation checks.
    stores.logout.mark_revoked_sid("sid-rev", 3600).await.unwrap();
    let sid_token = app_key().sign_rs256(bearer_claims(
        &server.base_url,
        "user-1",
        Some("sid-rev"),
        Some("jti-2"),
    ));
    assert!(matches!(
        stores.auth.verify_bearer_token(&sid_token).await.unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));
    let no_sid_token = app_key().sign_rs256(bearer_claims(
        &server.base_url,
        "user-1",
        None,
        Some("jti-3"),
    ));
    assert!(stores.auth.verify_bearer_token(&no_sid_token).await.is_ok());

    stores
        .logout
        .mark_revoked_subject("user-rev", 3600)
        .await
        .unwrap();
    let subject_token = app_key().sign_rs256(bearer_claims(
        &server.base_url,
        "user-rev",
        None,
        Some("jti-4"),
    ));
    assert!(matches!(
        stores
            .auth
            .verify_bearer_token(&subject_token)
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    stores
        .logout
        .mark_jti_seen("jti-rev", 3600)
        .await
        .unwrap();
    let jti_token = app_key().sign_rs256(bearer_claims(
        &server.base_url,
        "user-1",
        Some("sid-ok"),
        Some("jti-rev"),
    ));
    assert!(matches!(
        stores.auth.verify_bearer_token(&jti_token).await.unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    // JWKS rotation refresh for bearer verification.
    server.state.set_app_jwks(json!({"keys": [app_key2().jwk()]}));
    let rotated = app_key2().sign_rs256(bearer_claims(
        &server.base_url,
        "user-2",
        None,
        Some("jti-rot"),
    ));
    let verified = stores.auth.verify_bearer_token(&rotated).await.unwrap();
    assert_eq!(verified.get("sub"), Some(&json!("user-2")));
}

#[tokio::test]
async fn verify_bearer_token_opaque_and_introspection_switches() {
    let server = MockAuthServer::start().await;

    // Introspection disabled: opaque token fails without calling introspect.
    let disabled = mock_auth(&server);
    let error = disabled
        .auth
        .verify_bearer_token("opaque-token")
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));
    assert!(server.state.introspect_requests().is_empty());

    // Introspection enabled: opaque token uses introspection.
    let mut config = server.config();
    config.introspection_enabled = true;
    let stores = build_auth(config);
    server.state.set_introspection(
        "opaque-ok",
        json!({"active": true, "sub": "opaque-user", "clientId": CLIENT_ID}),
    );
    let result = stores.auth.verify_bearer_token("opaque-ok").await.unwrap();
    assert_eq!(result.get("active"), Some(&json!(true)));
    assert_eq!(result.get("sub"), Some(&json!("opaque-user")));

    assert!(!server.state.introspect_requests().is_empty());
    let request = server.state.introspect_requests().pop().unwrap();
    assert_eq!(request.path, "/connect/demo/introspect");
    let expected_basic = format!(
        "Basic {}",
        STANDARD.encode(format!("{CLIENT_ID}:{CLIENT_SECRET}"))
    );
    assert_eq!(
        request.headers.get("authorization").map(String::as_str),
        Some(expected_basic.as_str())
    );
    let form: HashMap<String, String> = url::form_urlencoded::parse(request.body.as_bytes())
        .map(|(k, v)| (k.into_owned(), v.into_owned()))
        .collect();
    assert_eq!(form.get("token").map(String::as_str), Some("opaque-ok"));
    assert_eq!(
        form.get("token_type_hint").map(String::as_str),
        Some("access_token")
    );

    server
        .state
        .set_introspection("opaque-inactive", json!({"active": false}));
    assert!(matches!(
        stores
            .auth
            .verify_bearer_token("opaque-inactive")
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));
    assert!(matches!(
        stores
            .auth
            .verify_bearer_token("opaque-unknown")
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));
    server
        .state
        .set_introspection("opaque-string", json!({"active": "true"}));
    assert!(matches!(
        stores
            .auth
            .verify_bearer_token("opaque-string")
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    // JWT tokens also need active introspection when enabled.
    let jwt_claims = bearer_claims(&server.base_url, "user-1", Some("sid-1"), None);
    let jwt = app_key().sign_rs256(jwt_claims.clone());
    server
        .state
        .set_introspection(&jwt, json!({"active": true}));
    let verified = stores.auth.verify_bearer_token(&jwt).await.unwrap();
    assert_eq!(verified.get("sub"), Some(&json!("user-1")));
    assert!(verified.get("active").is_none());

    server
        .state
        .set_introspection(&jwt, json!({"active": false}));
    assert!(matches!(
        stores.auth.verify_bearer_token(&jwt).await.unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    // Introspection failure fails closed.
    server.state.set_introspect_status(500);
    assert!(matches!(
        stores
            .auth
            .verify_bearer_token("opaque-ok")
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));
    assert!(matches!(
        stores.auth.introspect_token("opaque-ok").await.unwrap_err(),
        BrainIDError::ServerError(_)
    ));
    server.state.set_introspect_status(200);

    // Opaque token session check reports the introspected subject.
    let response = stores
        .auth
        .handle_session_check(None, Some("Bearer opaque-ok"))
        .await;
    assert_eq!(response.status, 200);
    let body = response.json_body().unwrap();
    assert_eq!(body.get("subject"), Some(&json!("opaque-user")));
    assert_eq!(body.get("session_id"), Some(&Value::Null));

    // Invalid bearer for opaque when introspection disabled.
    let error = disabled.auth.verify_bearer_token("").await.unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));
}

#[tokio::test]
async fn authenticate_session_updates_activity_and_removes_expired_or_revoked() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);

    let mut session = save_test_session(&stores.sessions, "s-activity", "user-1", Some("sid-1")).await;
    session.last_accessed_at = 1;
    stores.sessions.save_session(session.clone()).await.unwrap();
    let before = now_seconds();
    let loaded = stores
        .auth
        .authenticate_session("s-activity")
        .await
        .unwrap()
        .expect("session valid");
    assert!(loaded.last_accessed_at >= before);
    let saved = stores
        .sessions
        .get_session("s-activity")
        .await
        .unwrap()
        .unwrap();
    assert_eq!(saved.last_accessed_at, loaded.last_accessed_at);

    assert!(stores.auth.authenticate_session("missing").await.unwrap().is_none());
    assert!(stores.auth.authenticate_session("").await.unwrap().is_none());

    let mut expired = session.clone();
    expired.session_id = "s-expired".to_string();
    expired.expires_at = now_seconds() - 10;
    stores.sessions.save_session(expired).await.unwrap();
    assert!(stores
        .auth
        .authenticate_session("s-expired")
        .await
        .unwrap()
        .is_none());

    let mut sid_revoked = session.clone();
    sid_revoked.session_id = "s-sid-revoked".to_string();
    sid_revoked.sid = Some("sid-revoked".to_string());
    stores.sessions.save_session(sid_revoked).await.unwrap();
    stores
        .logout
        .mark_revoked_sid("sid-revoked", 3600)
        .await
        .unwrap();
    assert!(stores
        .auth
        .authenticate_session("s-sid-revoked")
        .await
        .unwrap()
        .is_none());
    assert!(stores
        .sessions
        .get_session("s-sid-revoked")
        .await
        .unwrap()
        .is_none());

    let mut subject_revoked = session.clone();
    subject_revoked.session_id = "s-subject-revoked".to_string();
    subject_revoked.subject = "user-revoked".to_string();
    subject_revoked.sid = Some("sid-other".to_string());
    stores
        .sessions
        .save_session(subject_revoked)
        .await
        .unwrap();
    stores
        .logout
        .mark_revoked_subject("user-revoked", 3600)
        .await
        .unwrap();
    assert!(stores
        .auth
        .authenticate_session("s-subject-revoked")
        .await
        .unwrap()
        .is_none());
    assert!(stores
        .sessions
        .get_session("s-subject-revoked")
        .await
        .unwrap()
        .is_none());

    // Session created with an explicit sid and a revoked jti is not affected by jti revocation.
    stores.logout.mark_jti_seen("jti-only", 3600).await.unwrap();
    let mut other = session.clone();
    other.session_id = "s-other".to_string();
    other.subject = "user-other".to_string();
    other.sid = Some("sid-other-2".to_string());
    other.expires_at = now_seconds() + 600;
    stores.sessions.save_session(other).await.unwrap();
    assert!(stores
        .auth
        .authenticate_session("s-other")
        .await
        .unwrap()
        .is_some());
}

#[tokio::test]
async fn custom_stores_are_used_by_auth() {
    let server = MockAuthServer::start().await;
    let sessions = Arc::new(InMemorySessionStore::new());
    let pending = Arc::new(InMemoryPendingLoginStore::new());
    let logout = Arc::new(InMemoryLogoutStore::new());
    let auth = Arc::new(
        brainid_oapi_sdk::BrainIDAuth::with_stores(
            server.config(),
            sessions.clone(),
            pending.clone(),
            logout.clone(),
        )
        .unwrap(),
    );
    save_test_session(&sessions, "custom-session", "user-1", None).await;
    assert_eq!(
        auth.authenticate_session("custom-session")
            .await
            .unwrap()
            .unwrap()
            .subject,
        "user-1"
    );
    let token = app_key().sign_rs256(bearer_claims(&server.base_url, "user-1", None, None));
    assert!(auth.verify_bearer_token(&token).await.is_ok());
    let outcome = auth
        .process_logout_token(
            &sign_logout_token(
                logout_key(),
                logout_claims(
                    &issuer_for(&server.base_url),
                    "jti-custom",
                    Some("user-1"),
                    None,
                ),
            ),
            None,
        )
        .await
        .unwrap();
    assert_eq!(outcome, LogoutTokenOutcome::Ok { deleted_sessions: 1 });
    let _: Option<Session> = sessions.get_session("custom-session").await.unwrap();
}
