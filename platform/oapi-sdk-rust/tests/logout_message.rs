mod common;

use brainid_oapi_sdk::{
    BrainIDError, LogoutOutcome, LogoutTokenOutcome, LogoutStore, SessionStore, compute_test_proof,
};
use serde_json::{Value, json};

use common::{
    CLIENT_ID, CLIENT_SECRET, MockAuthServer, build_auth, issuer_for, logout_claims, logout_key,
    logout_key2, mock_auth, save_test_session, sign_logout_token,
};

fn message(app_id: Option<&str>, client_id: Option<&str>, token: &str, jwks_uri: Option<&str>) -> String {
    let mut object = serde_json::Map::new();
    if let Some(app_id) = app_id {
        object.insert("appId".to_string(), json!(app_id));
    }
    if let Some(client_id) = client_id {
        object.insert("clientId".to_string(), json!(client_id));
    }
    object.insert("token".to_string(), json!(token));
    if let Some(jwks_uri) = jwks_uri {
        object.insert("jwksUri".to_string(), json!(jwks_uri));
    }
    Value::Object(object).to_string()
}

#[tokio::test]
async fn logout_message_handles_valid_tokens_and_outcomes() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let issuer = issuer_for(&server.base_url);
    save_test_session(&stores.sessions, "m1", "user-1", Some("sid-m1")).await;
    save_test_session(&stores.sessions, "m2", "user-1", Some("sid-m2")).await;

    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-msg-1", Some("user-1"), Some("sid-m1")),
    );
    let payload = message(Some("app-any"), Some(CLIENT_ID), &token, None);
    let outcome = stores.auth.handle_logout_message(&payload).await.unwrap();
    assert_eq!(outcome, LogoutOutcome::Ok { deleted_sessions: 1 });
    assert!(outcome.handled());
    assert_eq!(outcome.deleted_sessions(), Some(1));
    assert_eq!(outcome.ignored_reason(), None);
    assert!(!outcome.is_duplicate());
    assert!(!outcome.is_test_challenge());
    assert_eq!(outcome.proof(), None);
    assert!(stores.sessions.get_session("m1").await.unwrap().is_none());
    assert!(stores.sessions.get_session("m2").await.unwrap().is_some());

    // Duplicate jti.
    let outcome = stores.auth.handle_logout_message(&payload).await.unwrap();
    assert_eq!(outcome, LogoutOutcome::Duplicate);
    assert!(outcome.is_duplicate());

    // Sub-only token deletes all sessions for the subject.
    save_test_session(&stores.sessions, "m3", "user-2", Some("sid-m3")).await;
    save_test_session(&stores.sessions, "m4", "user-2", None).await;
    let sub_token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-msg-2", Some("user-2"), None),
    );
    let outcome = stores
        .auth
        .handle_logout_message(&message(None, Some(CLIENT_ID), &sub_token, None))
        .await
        .unwrap();
    assert_eq!(outcome, LogoutOutcome::Ok { deleted_sessions: 2 });
    assert!(stores.sessions.get_session("m3").await.unwrap().is_none());
    assert!(stores.sessions.get_session("m4").await.unwrap().is_none());

    // Test challenge outcome.
    let mut test_claims = logout_claims(&issuer, "jti-msg-test", Some("user-1"), Some("sid-m2"));
    test_claims["brainid_test"] = json!(true);
    let test_token = sign_logout_token(logout_key(), test_claims);
    let outcome = stores
        .auth
        .handle_logout_message(&message(None, Some(CLIENT_ID), &test_token, None))
        .await
        .unwrap();
    assert_eq!(
        outcome,
        LogoutOutcome::TestChallenge {
            proof: compute_test_proof("jti-msg-test", CLIENT_SECRET)
        }
    );
    assert!(outcome.is_test_challenge());
    assert_eq!(outcome.proof(), Some(compute_test_proof("jti-msg-test", CLIENT_SECRET).as_str()));
    assert!(stores.sessions.get_session("m2").await.unwrap().is_some());
}

#[tokio::test]
async fn logout_message_filters_client_id_and_app_id() {
    let server = MockAuthServer::start().await;
    let mut config = server.config();
    config.app_id = "app-1".to_string();
    let stores = build_auth(config);
    let issuer = issuer_for(&server.base_url);
    save_test_session(&stores.sessions, "f1", "user-1", Some("sid-f1")).await;
    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-filter-1", Some("user-1"), Some("sid-f1")),
    );

    // Missing / mismatched / non-string clientId are ignored without processing the token.
    for client_id in [None, Some("other-client"), Some("")] {
        let outcome = stores
            .auth
            .handle_logout_message(&message(Some("app-1"), client_id, &token, None))
            .await
            .unwrap();
        assert_eq!(
            outcome,
            LogoutOutcome::Ignored {
                reason: "client_id_mismatch".to_string()
            }
        );
        assert!(!outcome.handled());
        assert_eq!(outcome.ignored_reason(), Some("client_id_mismatch"));
    }
    let non_string_client = json!({"clientId": 123, "token": token}).to_string();
    assert_eq!(
        stores
            .auth
            .handle_logout_message(&non_string_client)
            .await
            .unwrap(),
        LogoutOutcome::Ignored {
            reason: "client_id_mismatch".to_string()
        }
    );
    assert!(stores.sessions.get_session("f1").await.unwrap().is_some());
    assert_eq!(server.state.jwks_calls("/connect/jwks"), 0);

    // app_id configured: mismatching appId is ignored, matching or missing proceeds.
    let outcome = stores
        .auth
        .handle_logout_message(&message(Some("app-2"), Some(CLIENT_ID), &token, None))
        .await
        .unwrap();
    assert_eq!(
        outcome,
        LogoutOutcome::Ignored {
            reason: "app_id_mismatch".to_string()
        }
    );
    assert_eq!(server.state.jwks_calls("/connect/jwks"), 0);
    assert!(stores.sessions.get_session("f1").await.unwrap().is_some());

    let outcome = stores
        .auth
        .handle_logout_message(&message(Some("app-1"), Some(CLIENT_ID), &token, None))
        .await
        .unwrap();
    assert_eq!(outcome, LogoutOutcome::Ok { deleted_sessions: 1 });
    assert!(stores.sessions.get_session("f1").await.unwrap().is_none());

    // When app_id is not configured, message appId is not filtered.
    save_test_session(&stores.sessions, "f2", "user-2", Some("sid-f2")).await;
    let token2 = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-filter-2", Some("user-2"), Some("sid-f2")),
    );
    let no_app_id = mock_auth(&server);
    let outcome = no_app_id
        .auth
        .handle_logout_message(&message(Some("some-app"), Some(CLIENT_ID), &token2, None))
        .await
        .unwrap();
    // No matching local session exists in this new auth instance, but token processing succeeds.
    assert_eq!(outcome, LogoutOutcome::Ok { deleted_sessions: 0 });
}

#[tokio::test]
async fn logout_message_rejects_invalid_messages_and_classifies_errors() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let issuer = issuer_for(&server.base_url);

    for payload in [
        "not json",
        "[]",
        "null",
        "{}",
        r#"{"clientId":"client-1"}"#,
        r#"{"clientId":"client-1","token":""}"#,
        r#"{"clientId":"client-1","token":"   "}"#,
        r#"{"clientId":"client-1","token":123}"#,
    ] {
        let error = stores.auth.handle_logout_message(payload).await.unwrap_err();
        assert!(
            matches!(error, BrainIDError::InvalidMessage(_)),
            "payload {payload} gave {error:?}"
        );
    }

    // Invalid token -> permanent InvalidToken.
    let invalid_token = sign_logout_token(
        logout_key2(),
        logout_claims(&issuer, "jti-bad-sig", Some("user-1"), Some("sid-1")),
    );
    let error = stores
        .auth
        .handle_logout_message(&message(None, Some(CLIENT_ID), &invalid_token, None))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    // JWKS failure -> retryable ServerError.
    server.state.set_logout_jwks_status(503);
    let failing = build_auth(server.config());
    let valid_token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-jwks-down", Some("user-1"), Some("sid-1")),
    );
    let error = failing
        .auth
        .handle_logout_message(&message(None, Some(CLIENT_ID), &valid_token, None))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::ServerError(_)));
    assert!(!format!("{error}").contains(CLIENT_SECRET));
}

#[tokio::test]
async fn logout_message_jwks_uri_override_and_precedence() {
    let server = MockAuthServer::start().await;
    let issuer = issuer_for(&server.base_url);
    let alt_uri = format!("{}/connect/jwks-alt", server.base_url);

    // No explicit config: message jwksUri is used.
    let stores = mock_auth(&server);
    save_test_session(&stores.sessions, "alt-1", "user-1", Some("sid-alt-1")).await;
    let alt_token = sign_logout_token(
        logout_key2(),
        logout_claims(&issuer, "jti-alt-1", Some("user-1"), Some("sid-alt-1")),
    );
    let payload = message(None, Some(CLIENT_ID), &alt_token, Some(&alt_uri));
    let outcome = stores.auth.handle_logout_message(&payload).await.unwrap();
    assert_eq!(outcome, LogoutOutcome::Ok { deleted_sessions: 1 });
    assert_eq!(server.state.jwks_calls("/connect/jwks-alt"), 1);
    assert_eq!(server.state.jwks_calls("/connect/jwks"), 0);

    // Empty jwksUri is treated as absent and falls back to the default JWKS.
    save_test_session(&stores.sessions, "alt-2", "user-1", Some("sid-alt-2")).await;
    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-alt-2", Some("user-1"), Some("sid-alt-2")),
    );
    let outcome = stores
        .auth
        .handle_logout_message(&message(None, Some(CLIENT_ID), &token, Some("")))
        .await
        .unwrap();
    assert_eq!(outcome, LogoutOutcome::Ok { deleted_sessions: 1 });
    assert_eq!(server.state.jwks_calls("/connect/jwks"), 1);

    // Message-supplied jwksUri must be an absolute http(s) URL with a host; non-loopback
    // plain HTTP, data:, file: and relative values are rejected before any fetch.
    for forged in [
        "data:application/json;base64,e30=",
        "file:///etc/passwd",
        "/connect/jwks",
        "http://evil.example/jwks",
        "ftp://127.0.0.1/jwks",
    ] {
        let payload = message(None, Some(CLIENT_ID), &token, Some(forged));
        let error = stores.auth.handle_logout_message(&payload).await.unwrap_err();
        assert!(
            matches!(error, BrainIDError::InvalidRequest(_)),
            "forged jwksUri {forged} should be rejected"
        );
    }
    assert_eq!(server.state.jwks_calls("/connect/jwks-alt"), 1);
    assert_eq!(server.state.jwks_calls("/connect/jwks"), 1);

    // Explicit config logout_jwks_uri always wins over the message jwksUri.
    let mut config = server.config();
    config.logout_jwks_uri = format!("{}/connect/jwks", server.base_url);
    let explicit = build_auth(config);
    save_test_session(&explicit.sessions, "exp-1", "user-1", Some("sid-exp-1")).await;
    let default_token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-exp-1", Some("user-1"), Some("sid-exp-1")),
    );
    let outcome = explicit
        .auth
        .handle_logout_message(&message(
            None,
            Some(CLIENT_ID),
            &default_token,
            Some(&alt_uri),
        ))
        .await
        .unwrap();
    assert_eq!(outcome, LogoutOutcome::Ok { deleted_sessions: 1 });

    // Explicit config ignores even a forged data: jwksUri override.
    save_test_session(&explicit.sessions, "exp-forged", "user-1", Some("sid-exp-forged")).await;
    let forged_token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-exp-forged", Some("user-1"), Some("sid-exp-forged")),
    );
    let outcome = explicit
        .auth
        .handle_logout_message(&message(
            None,
            Some(CLIENT_ID),
            &forged_token,
            Some("data:application/json;base64,e30="),
        ))
        .await
        .unwrap();
    assert_eq!(outcome, LogoutOutcome::Ok { deleted_sessions: 1 });

    // Token only in alt JWKS fails when explicit config points to default JWKS.
    let alt_only_token = sign_logout_token(
        logout_key2(),
        logout_claims(&issuer, "jti-exp-2", Some("user-1"), None),
    );
    let error = explicit
        .auth
        .handle_logout_message(&message(
            None,
            Some(CLIENT_ID),
            &alt_only_token,
            Some(&alt_uri),
        ))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    // Empty message jwksUri is harmless when explicit config exists.
    save_test_session(&explicit.sessions, "exp-3", "user-1", Some("sid-exp-3")).await;
    let token3 = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-exp-3", Some("user-1"), Some("sid-exp-3")),
    );
    let outcome = explicit
        .auth
        .handle_logout_message(&message(None, Some(CLIENT_ID), &token3, Some("")))
        .await
        .unwrap();
    assert_eq!(outcome, LogoutOutcome::Ok { deleted_sessions: 1 });
}

#[tokio::test]
async fn logout_message_direct_process_logout_token_api() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let issuer = issuer_for(&server.base_url);
    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-direct", Some("user-1"), Some("sid-1")),
    );
    let outcome = stores.auth.process_logout_token(&token, None).await.unwrap();
    assert_eq!(outcome, LogoutTokenOutcome::Ok { deleted_sessions: 0 });
    let duplicate = stores.auth.process_logout_token(&token, None).await.unwrap();
    assert_eq!(duplicate, LogoutTokenOutcome::Duplicate);
    assert!(stores.logout.revoked_jti("jti-direct").await.unwrap());
    assert!(stores
        .logout
        .revoked_sid("sid-1")
        .await
        .unwrap());
}
