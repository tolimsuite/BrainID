mod common;

use std::collections::HashMap;

use brainid_oapi_sdk::{BrainIDError, SdkRequest};
use serde_json::json;
use url::Url;

use common::{
    MockAuthServer, issuer_for, logout_claims, logout_key, mock_auth, sign_logout_token,
    test_config,
};

fn params(pairs: &[(&str, &str)]) -> HashMap<String, String> {
    pairs
        .iter()
        .map(|(key, value)| ((*key).to_string(), (*value).to_string()))
        .collect()
}

fn form_config(server: &MockAuthServer) -> brainid_oapi_sdk::BrainIDConfig {
    let mut config = test_config(&server.base_url);
    config.protocol = "form".to_string();
    config
}

#[tokio::test]
async fn form_start_login_and_callback_excludes_password() {
    let server = MockAuthServer::start().await;
    let stores = common::build_auth(form_config(&server));
    let start = stores.auth.start_login(Some("/ignored")).await.unwrap();
    let url = Url::parse(&start.url).unwrap();
    assert_eq!(url.path(), "/connect/demo/login");
    assert_eq!(url.query(), None);
    assert!(!start.state.is_empty());

    let result = stores
        .auth
        .handle_callback_with_state(&params(&[
            ("username", "alice"),
            ("password", "super-secret-password"),
            ("email", "alice@example.com"),
            ("dept", "engineering"),
        ]), Some(&start.state))
        .await
        .unwrap();
    let session = &result.session;
    assert_eq!(result.redirect_after, "/");
    assert_eq!(session.subject, "alice");
    assert_eq!(session.sid, None);
    assert_eq!(session.id_token, "");
    assert_eq!(session.access_token, "");
    assert_eq!(session.claims.get("sub"), Some(&json!("alice")));
    assert_eq!(session.claims.get("username"), Some(&json!("alice")));
    assert_eq!(session.claims.get("email"), Some(&json!("alice@example.com")));
    assert_eq!(session.claims.get("dept"), Some(&json!("engineering")));
    assert!(session.claims.get("password").is_none());
    let serialized = serde_json::to_string(session).unwrap();
    assert!(!serialized.contains("super-secret-password"));
    assert!(!serialized.contains("\"password\""));

    let check = stores
        .auth
        .handle_session_check(
            Some(&format!("brainid_session={}", session.session_id)),
            None,
        )
        .await;
    assert_eq!(check.status, 200);
    assert_eq!(check.json_body().unwrap()["subject"], json!("alice"));

    // Email is optional extra form data; claims only need username/password rules.
    let start = stores.auth.start_login(None).await.unwrap();
    let result = stores
        .auth
        .handle_callback_with_state(
            &params(&[("username", "bob"), ("password", "pw")]),
            Some(&start.state),
        )
        .await
        .unwrap();
    assert_eq!(result.session.subject, "bob");
    assert_eq!(result.session.claims.get("username"), Some(&json!("bob")));
    assert!(result.session.claims.get("password").is_none());
}

#[tokio::test]
async fn form_callback_custom_fields_and_subject_field() {
    let server = MockAuthServer::start().await;
    let mut config = form_config(&server);
    config.form_username_field = "user".to_string();
    config.form_password_field = "passcode".to_string();
    config.form_subject_field = "uid".to_string();
    let stores = common::build_auth(config);

    let start = stores.auth.start_login(None).await.unwrap();
    let result = stores
        .auth
        .handle_callback_with_state(
            &params(&[
                ("user", "  bob  "),
                ("passcode", "custom-secret"),
                ("uid", "  u-999  "),
                ("role", "admin"),
            ]),
            Some(&start.state),
        )
        .await
        .unwrap();
    let session = &result.session;
    assert_eq!(session.subject, "u-999");
    assert_eq!(session.claims.get("sub"), Some(&json!("u-999")));
    assert_eq!(session.claims.get("username"), Some(&json!("bob")));
    assert_eq!(session.claims.get("role"), Some(&json!("admin")));
    assert!(session.claims.get("passcode").is_none());
    assert!(session.claims.get("password").is_none());
    let serialized = serde_json::to_string(session).unwrap();
    assert!(!serialized.contains("custom-secret"));
    assert!(!serialized.contains("passcode"));

    // Empty subject field value falls back to username.
    let start = stores.auth.start_login(None).await.unwrap();
    let result = stores
        .auth
        .handle_callback_with_state(
            &params(&[
                ("user", "carol"),
                ("passcode", "pw"),
                ("uid", "   "),
            ]),
            Some(&start.state),
        )
        .await
        .unwrap();
    assert_eq!(result.session.subject, "carol");
    assert_eq!(result.session.claims.get("sub"), Some(&json!("carol")));

    // Missing custom username field is an InvalidRequest and never leaks password.
    let start = stores.auth.start_login(None).await.unwrap();
    let error = stores
        .auth
        .handle_callback_with_state(
            &params(&[("passcode", "top-secret")]),
            Some(&start.state),
        )
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidRequest(_)));
    assert!(!format!("{error}").contains("top-secret"));
}

#[tokio::test]
async fn form_missing_username_and_session_logout_flow() {
    let server = MockAuthServer::start().await;
    let mut config = form_config(&server);
    config.introspection_enabled = false;
    let stores = common::build_auth(config);

    for request in [
        params(&[("password", "secret-value")]),
        params(&[("username", "   "), ("password", "secret-value")]),
    ] {
        let error = stores.auth.handle_callback(&request).await.unwrap_err();
        assert!(matches!(error, BrainIDError::InvalidRequest(_)));
        assert!(!format!("{error}").contains("secret-value"));
    }
    assert_eq!(stores.sessions.len().await.unwrap(), 0);

    let start = stores.auth.start_login(None).await.unwrap();
    let result = stores
        .auth
        .handle_callback_with_state(
            &params(&[("username", "dave"), ("password", "pw")]),
            Some(&start.state),
        )
        .await
        .unwrap();
    let cookie = format!("brainid_session={}", result.session.session_id);

    // Local logout for non-OIDC redirects to plain /connect/logout (even if id_token were set).
    let logout = stores.auth.handle_local_logout_cookie(Some(&cookie)).await;
    assert_eq!(logout.status, 302);
    assert_eq!(
        logout.header("location"),
        Some(format!("{}/connect/logout", server.base_url).as_str())
    );
    assert_eq!(
        logout.header("set-cookie"),
        Some("brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax")
    );
    let check = stores.auth.handle_session_check(Some(&cookie), None).await;
    assert_eq!(check.status, 401);

    // Logout notification by subject removes Form session as well.
    let start = stores.auth.start_login(None).await.unwrap();
    let result = stores
        .auth
        .handle_callback_with_state(
            &params(&[("username", "erin"), ("password", "pw")]),
            Some(&start.state),
        )
        .await
        .unwrap();
    let cookie = format!("brainid_session={}", result.session.session_id);
    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer_for(&server.base_url), "jti-form-sub", Some("erin"), None),
    );
    let response = stores
        .auth
        .handle_logout_notification(SdkRequest::new(
            "POST",
            Some("application/jwt"),
            HashMap::new(),
            token.into_bytes(),
        ))
        .await;
    assert_eq!(response.status, 200);
    let check = stores.auth.handle_session_check(Some(&cookie), None).await;
    assert_eq!(check.status, 401);
    let _ = mock_auth;
}
