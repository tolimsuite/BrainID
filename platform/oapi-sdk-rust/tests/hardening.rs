mod common;

use std::collections::HashMap;
use std::sync::Arc;

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use brainid_oapi_sdk::{
    AccessToken, BrainIDAuth, BrainIDConfig, BrainIDError, ClockFn, InMemoryLogoutStore,
    InMemoryPendingLoginStore, InMemorySessionStore, LogoutOutcome, LogoutStore, PendingLogin,
    PendingLoginStore, Session, SessionStore,
};
use serde_json::{Map, json};

use common::{
    MockAuthServer, build_auth, issuer_for, logout_claims, logout_key, save_test_session,
    sign_logout_token, test_config,
};

const FIXTURE_CERT_PEM: &str = include_str!("../../contract-fixtures/saml-test-cert.pem");
const SIGNED_SAML_B64: &str = include_str!("../../contract-fixtures/saml-response-signed.b64");
const FIXED_NOW: u64 = 1_798_441_660;

fn deep_xml(depth: usize) -> String {
    format!("<r>{}{}</r>", "<a>".repeat(depth), "</a>".repeat(depth))
}

fn wide_xml(count: usize) -> String {
    format!("<r>{}{}</r>", "<a/>".repeat(count), "")
}

fn xml_params(name: &str, xml: &str) -> HashMap<String, String> {
    let mut params = HashMap::new();
    params.insert(name.to_string(), STANDARD.encode(xml.as_bytes()));
    params
}

#[tokio::test]
async fn saml_rejects_deep_wide_and_doctype_xml() {
    let mut config = test_config("https://auth.example.com");
    config.protocol = "saml".to_string();
    let auth = BrainIDAuth::new(config).unwrap();

    for xml in [
        deep_xml(200),
        wide_xml(25_000),
        "<!DOCTYPE r [<!ENTITY x \"y\">]><r>&x;</r>".to_string(),
    ] {
        let error = auth
            .handle_callback(&xml_params("SAMLResponse", &xml))
            .await
            .unwrap_err();
        assert!(
            matches!(error, BrainIDError::InvalidToken(_)),
            "unexpected error for hostile XML: {error:?}"
        );
    }
}

#[tokio::test]
async fn cas_rejects_deep_wide_and_doctype_xml() {
    let server = MockAuthServer::start().await;
    let mut config = test_config(&server.base_url);
    config.protocol = "cas".to_string();
    let stores = build_auth(config);

    for response_body in [
        deep_xml(200),
        wide_xml(25_000),
        "<!DOCTYPE serviceResponse [<!ENTITY x \"y\">]><serviceResponse>&x;</serviceResponse>"
            .to_string(),
    ] {
        server.state.set_cas_response(200, &response_body);
        let start = stores.auth.start_login(None).await.unwrap();
        let mut params = HashMap::new();
        params.insert("ticket".to_string(), "ST-xml".to_string());
        let error = stores
            .auth
            .handle_callback_with_state(&params, Some(&start.state))
            .await
            .unwrap_err();
        assert!(
            matches!(error, BrainIDError::InvalidToken(_)),
            "unexpected error for hostile CAS XML: {error:?}"
        );
    }
    assert_eq!(stores.sessions.len().await.unwrap(), 0);
}

#[tokio::test]
async fn logout_falls_back_to_subject_when_sid_matches_nothing() {
    let server = MockAuthServer::start().await;
    let stores = common::mock_auth(&server);
    let issuer = issuer_for(&server.base_url);
    save_test_session(&stores.sessions, "s1", "user-1", Some("sid-local-1")).await;
    save_test_session(&stores.sessions, "s2", "user-2", Some("sid-local-2")).await;

    // sid from a non-SAML protocol never matches the local session sid: fall back to sub.
    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-fallback-1", Some("user-1"), Some("sid-central-9")),
    );
    let outcome = stores
        .auth
        .process_logout_token(&token, None)
        .await
        .unwrap();
    assert_eq!(outcome, brainid_oapi_sdk::LogoutTokenOutcome::Ok { deleted_sessions: 1 });
    assert!(stores.sessions.get_session("s1").await.unwrap().is_none());
    assert!(stores.sessions.get_session("s2").await.unwrap().is_some());
    assert!(stores.logout.revoked_sid("sid-central-9").await.unwrap());
    assert!(stores.logout.revoked_subject("user-1").await.unwrap());
}

#[tokio::test]
async fn logout_subject_matches_identity_aliases_in_session_claims() {
    let server = MockAuthServer::start().await;
    let stores = common::mock_auth(&server);
    let issuer = issuer_for(&server.base_url);
    let now = common::now_seconds();
    let mut claims = Map::new();
    claims.insert("sub".to_string(), json!("alice"));
    claims.insert("userId".to_string(), json!("u-123"));
    claims.insert("username".to_string(), json!("alice"));
    let session = Session {
        session_id: "alias-1".to_string(),
        subject: "alice".to_string(),
        sid: None,
        id_token: String::new(),
        access_token: String::new(),
        refresh_token: None,
        claims,
        created_at: now,
        last_accessed_at: now,
        expires_at: now + 3600,
    };
    stores.sessions.save_session(session).await.unwrap();

    // Central logout token carries the BrainID user id, which matches the CAS/Form userId claim.
    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-alias-1", Some("u-123"), None),
    );
    let outcome = stores
        .auth
        .process_logout_token(&token, None)
        .await
        .unwrap();
    assert_eq!(outcome, brainid_oapi_sdk::LogoutTokenOutcome::Ok { deleted_sessions: 1 });
    assert!(stores.sessions.get_session("alias-1").await.unwrap().is_none());
    assert!(stores.logout.revoked_subject("u-123").await.unwrap());

    // A newly saved session carrying the revoked alias is rejected on authentication.
    let mut claims = Map::new();
    claims.insert("userId".to_string(), json!("u-123"));
    let fresh = Session {
        session_id: "alias-2".to_string(),
        subject: "bob".to_string(),
        sid: None,
        id_token: String::new(),
        access_token: String::new(),
        refresh_token: None,
        claims,
        created_at: now,
        last_accessed_at: now,
        expires_at: now + 3600,
    };
    stores.sessions.save_session(fresh).await.unwrap();
    assert!(
        stores
            .auth
            .authenticate_session("alias-2")
            .await
            .unwrap()
            .is_none()
    );
}

#[tokio::test]
async fn saml_replay_protection_uses_configurable_logout_store() {
    let issuer = "https://auth.example.com/connect/demo-app";
    let logout_store = Arc::new(InMemoryLogoutStore::new());
    let clock: ClockFn = Arc::new(|| FIXED_NOW);
    let build = |logout: Arc<InMemoryLogoutStore>| {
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
        config.saml_idp_entity_id = issuer.to_string();
        config.saml_idp_certificate = FIXTURE_CERT_PEM.to_string();
        let sessions = Arc::new(InMemorySessionStore::with_clock(clock.clone()));
        let pending = Arc::new(InMemoryPendingLoginStore::with_clock(clock.clone()));
        let auth = BrainIDAuth::with_stores(config, sessions.clone(), pending.clone(), logout)
            .unwrap()
            .with_clock(clock.clone());
        (auth, pending)
    };
    let (auth1, pending1) = build(logout_store.clone());
    let (auth2, pending2) = build(logout_store.clone());
    pending1
        .save_pending_login(
            PendingLogin {
                state: "relay-fixture-1".to_string(),
                nonce: String::new(),
                code_verifier: String::new(),
                redirect_after: "/".to_string(),
                created_at: FIXED_NOW,
                request_id: "_req-fixture-1".to_string(),
                state_cookie_hash: String::new(),
            },
            600,
        )
        .await
        .unwrap();
    pending2
        .save_pending_login(
            PendingLogin {
                state: "relay-fixture-1".to_string(),
                nonce: String::new(),
                code_verifier: String::new(),
                redirect_after: "/".to_string(),
                created_at: FIXED_NOW,
                request_id: "_req-fixture-1".to_string(),
                state_cookie_hash: String::new(),
            },
            600,
        )
        .await
        .unwrap();
    let params = || {
        let mut params = HashMap::new();
        params.insert("SAMLResponse".to_string(), SIGNED_SAML_B64.trim().to_string());
        params.insert("RelayState".to_string(), "relay-fixture-1".to_string());
        params
    };
    let first = auth1
        .handle_callback_with_state(&params(), Some("relay-fixture-1"))
        .await
        .unwrap();
    assert!(!first.session.session_id.is_empty());
    // A second instance sharing the configurable LogoutStore rejects the replayed response.
    let replay = auth2
        .handle_callback_with_state(&params(), Some("relay-fixture-1"))
        .await
        .unwrap_err();
    assert!(matches!(replay, BrainIDError::InvalidToken(_)));
    assert!(logout_store
        .revoked_jti("saml:response:_1223dc54-a359-43e9-8208-f29eea277fd0")
        .await
        .unwrap());
}

#[tokio::test]
async fn secret_bearing_models_redact_debug_output() {
    let session = Session {
        session_id: "sid-model".to_string(),
        subject: "user-1".to_string(),
        sid: Some("central-sid".to_string()),
        id_token: "secret-id-token".to_string(),
        access_token: "secret-access-token".to_string(),
        refresh_token: Some("secret-refresh-token".to_string()),
        claims: Map::new(),
        created_at: 1,
        last_accessed_at: 1,
        expires_at: 2,
    };
    let debug = format!("{session:?}");
    assert!(debug.contains("<redacted>"));
    assert!(!debug.contains("secret-id-token"));
    assert!(!debug.contains("secret-access-token"));
    assert!(!debug.contains("secret-refresh-token"));
    assert!(debug.contains("user-1"));

    let pending = PendingLogin {
        state: "state-visible".to_string(),
        nonce: "nonce-visible".to_string(),
        code_verifier: "secret-code-verifier".to_string(),
        redirect_after: "/".to_string(),
        created_at: 1,
        request_id: String::new(),
        state_cookie_hash: "secret-state-hash".to_string(),
    };
    let debug = format!("{pending:?}");
    assert!(debug.contains("<redacted>"));
    assert!(!debug.contains("secret-code-verifier"));
    assert!(!debug.contains("secret-state-hash"));
    assert!(debug.contains("state-visible"));

    let token = AccessToken {
        access_token: "secret-openapi-token".to_string(),
        expires_in: 7200,
        expires_at_unix: 9999,
    };
    let debug = format!("{token:?}");
    assert!(debug.contains("<redacted>"));
    assert!(!debug.contains("secret-openapi-token"));
}

#[tokio::test]
async fn rabbitmq_ignores_forged_jwks_uri() {
    let server = MockAuthServer::start().await;
    let stores = common::mock_auth(&server);
    let issuer = issuer_for(&server.base_url);
    save_test_session(&stores.sessions, "keep-1", "user-1", Some("sid-keep-1")).await;
    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-forged", Some("user-1"), Some("sid-keep-1")),
    );
    let payload = json!({
        "clientId": common::CLIENT_ID,
        "token": token,
        "jwksUri": "file:///etc/passwd"
    })
    .to_string();
    let error = stores.auth.handle_logout_message(&payload).await.unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidRequest(_)));
    // The session is untouched because the forged override was rejected before verification.
    assert!(stores.sessions.get_session("keep-1").await.unwrap().is_some());

    // A valid RabbitMQ message with a loopback JWKS override still works.
    let alt_uri = format!("{}/connect/jwks", server.base_url);
    let payload = json!({
        "clientId": common::CLIENT_ID,
        "token": token,
        "jwksUri": alt_uri
    })
    .to_string();
    let outcome = stores.auth.handle_logout_message(&payload).await.unwrap();
    assert_eq!(outcome, LogoutOutcome::Ok { deleted_sessions: 1 });
}

#[tokio::test]
async fn cas_form_and_saml_callbacks_require_matching_state_cookie() {
    let server = MockAuthServer::start().await;
    server.state.set_cas_response(
        200,
        r#"<cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas"><cas:authenticationSuccess><cas:user>alice</cas:user></cas:authenticationSuccess></cas:serviceResponse>"#,
    );

    // CAS: wrong cookie is rejected without consuming pending; correct cookie succeeds.
    let mut cas_config = test_config(&server.base_url);
    cas_config.protocol = "cas".to_string();
    let cas = build_auth(cas_config);
    let cas_start = cas.auth.start_login(None).await.unwrap();
    let cas_params = HashMap::from([("ticket".to_string(), "ST-1".to_string())]);
    let error = cas
        .auth
        .handle_callback_with_state(&cas_params, Some("attacker"))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidRequest(_)));
    let ok = cas
        .auth
        .handle_callback_with_state(&cas_params, Some(&cas_start.state))
        .await
        .unwrap();
    assert_eq!(ok.session.subject, "alice");

    // Form: missing/wrong cookie is rejected; correct cookie succeeds.
    let mut form_config = test_config(&server.base_url);
    form_config.protocol = "form".to_string();
    let form = build_auth(form_config);
    let form_start = form.auth.start_login(None).await.unwrap();
    let form_params = HashMap::from([
        ("username".to_string(), "bob".to_string()),
        ("password".to_string(), "pw".to_string()),
    ]);
    assert!(matches!(
        form.auth
            .handle_callback_with_state(&form_params, None)
            .await
            .unwrap_err(),
        BrainIDError::InvalidRequest(_)
    ));
    assert!(matches!(
        form.auth
            .handle_callback_with_state(&form_params, Some("wrong"))
            .await
            .unwrap_err(),
        BrainIDError::InvalidRequest(_)
    ));
    let ok = form
        .auth
        .handle_callback_with_state(&form_params, Some(&form_start.state))
        .await
        .unwrap();
    assert_eq!(ok.session.subject, "bob");

    // SAML: seeded pending bound to RelayState; wrong cookie is rejected, matching cookie succeeds.
    let issuer = "https://auth.example.com/connect/demo-app";
    let clock: ClockFn = Arc::new(|| FIXED_NOW);
    let mut saml_config = BrainIDConfig::new(
        "https://auth.example.com",
        "demo-app",
        "client-1",
        "secret-value",
        "https://app.example.com/auth/callback",
        "https://app.example.com/after-logout",
    );
    saml_config.protocol = "saml".to_string();
    saml_config.saml_sp_entity_id = "https://app.example.com/saml/metadata".to_string();
    saml_config.saml_idp_entity_id = issuer.to_string();
    saml_config.saml_idp_certificate = FIXTURE_CERT_PEM.to_string();
    let sessions = Arc::new(InMemorySessionStore::with_clock(clock.clone()));
    let pending = Arc::new(InMemoryPendingLoginStore::with_clock(clock.clone()));
    let logout = Arc::new(InMemoryLogoutStore::with_clock(clock.clone()));
    let saml = BrainIDAuth::with_stores(saml_config, sessions, pending.clone(), logout)
        .unwrap()
        .with_clock(clock.clone());
    let seed = || PendingLogin {
        state: "relay-fixture-1".to_string(),
        nonce: String::new(),
        code_verifier: String::new(),
        redirect_after: "/".to_string(),
        created_at: FIXED_NOW,
        request_id: "_req-fixture-1".to_string(),
        state_cookie_hash: String::new(),
    };
    let params = || {
        let mut params = HashMap::new();
        params.insert("SAMLResponse".to_string(), SIGNED_SAML_B64.trim().to_string());
        params.insert("RelayState".to_string(), "relay-fixture-1".to_string());
        params
    };
    pending
        .save_pending_login(seed(), 600)
        .await
        .unwrap();
    let error = saml
        .handle_callback_with_state(&params(), Some("attacker-cookie"))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidRequest(_)));
    pending
        .save_pending_login(seed(), 600)
        .await
        .unwrap();
    let ok = saml
        .handle_callback_with_state(&params(), Some("relay-fixture-1"))
        .await
        .unwrap();
    assert_eq!(ok.session.sid.as_deref(), Some("sid-fixture-hash-1"));
}
