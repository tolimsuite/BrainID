mod common;

use std::collections::HashMap;

use brainid_oapi_sdk::{BrainIDError, SdkRequest, SdkResponse};
use serde_json::json;
use url::Url;

use common::{
    MockAuthServer, issuer_for, logout_claims, logout_key, sign_logout_token, test_config,
};

const CAS_SUCCESS: &str = r#"<cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas"><cas:authenticationSuccess><cas:user>casuser</cas:user><cas:attributes><cas:userId>u-123</cas:userId><cas:username>alice</cas:username><cas:email>alice@example.com</cas:email><cas:phone>13800000000</cas:phone><cas:displayName>Alice Example</cas:displayName><cas:nickName>alice</cas:nickName><cas:dept>engineering</cas:dept></cas:attributes></cas:authenticationSuccess></cas:serviceResponse>"#;

#[tokio::test]
async fn cas_start_login_builds_service_url() {
    let server = MockAuthServer::start().await;
    let mut config = test_config(&server.base_url);
    config.protocol = "CAS".to_string();
    config.cas_service_url = "https://app.example.com/cas/service".to_string();
    let stores = common::build_auth(config);
    let start = stores.auth.start_login(Some("/ignored")).await.unwrap();
    let url = Url::parse(&start.url).unwrap();
    assert_eq!(
        url.path(),
        "/connect/demo/login"
    );
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert_eq!(
        params.get("service").map(String::as_str),
        Some("https://app.example.com/cas/service")
    );
    assert!(!start.state.is_empty());
    assert!(start.state.chars().all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '_'));

    // Default service falls back to redirect_uri.
    let mut default_config = test_config(&server.base_url);
    default_config.protocol = "cas".to_string();
    let default_stores = common::build_auth(default_config.clone());
    let start = default_stores.auth.start_login(None).await.unwrap();
    let url = Url::parse(&start.url).unwrap();
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert_eq!(
        params.get("service").map(String::as_str),
        Some(default_config.redirect_uri.as_str())
    );
}

#[tokio::test]
async fn cas_callback_success_builds_session_and_logout_by_sub() {
    let server = MockAuthServer::start().await;
    server.state.set_cas_response(200, CAS_SUCCESS);
    let mut config = test_config(&server.base_url);
    config.protocol = "cas".to_string();
    config.cas_service_url = "https://app.example.com/cas/service".to_string();
    let stores = common::build_auth(config.clone());

    let start = stores.auth.start_login(None).await.unwrap();
    let mut params = HashMap::new();
    params.insert("ticket".to_string(), "ST-123".to_string());
    let result = stores
        .auth
        .handle_callback_with_state(&params, Some(&start.state))
        .await
        .unwrap();
    assert_eq!(result.redirect_after, "/");
    let session = &result.session;
    assert_eq!(session.subject, "u-123");
    assert_eq!(session.sid, None);
    assert_eq!(session.id_token, "");
    assert_eq!(session.access_token, "");
    assert_eq!(session.refresh_token, None);
    assert_eq!(session.claims.get("sub"), Some(&json!("u-123")));
    assert_eq!(session.claims.get("username"), Some(&json!("alice")));
    assert_eq!(session.claims.get("preferred_username"), Some(&json!("alice")));
    assert_eq!(session.claims.get("cas_user"), Some(&json!("casuser")));
    assert_eq!(session.claims.get("name"), Some(&json!("Alice Example")));
    assert_eq!(session.claims.get("email"), Some(&json!("alice@example.com")));
    assert_eq!(session.claims.get("phone"), Some(&json!("13800000000")));
    assert_eq!(session.claims.get("nickName"), Some(&json!("alice")));
    assert_eq!(session.claims.get("dept"), Some(&json!("engineering")));
    assert_eq!(session.claims.get("userId"), Some(&json!("u-123")));

    let requests = server.state.cas_requests();
    assert_eq!(requests.len(), 1);
    assert_eq!(requests[0].method, "GET");
    assert_eq!(requests[0].path, "/connect/demo/cas/p3/serviceValidate");
    assert_eq!(
        requests[0].headers.get("accept").map(String::as_str),
        Some("application/xml")
    );
    let query: HashMap<String, String> = url::form_urlencoded::parse(
        requests[0].query.clone().unwrap_or_default().as_bytes(),
    )
    .map(|(k, v)| (k.into_owned(), v.into_owned()))
    .collect();
    assert_eq!(
        query.get("service").map(String::as_str),
        Some("https://app.example.com/cas/service")
    );
    assert_eq!(query.get("ticket").map(String::as_str), Some("ST-123"));

    // Session works through session_check.
    let check = stores
        .auth
        .handle_session_check(Some(&format!("brainid_session={}", session.session_id)), None)
        .await;
    assert_eq!(check.status, 200);
    assert_eq!(check.json_body().unwrap()["subject"], json!("u-123"));

    // Logout notification with only sub deletes the CAS session.
    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer_for(&server.base_url), "jti-cas-sub", Some("u-123"), None),
    );
    let logout = stores
        .auth
        .handle_logout_notification(SdkRequest::new(
            "POST",
            Some("application/jwt"),
            HashMap::new(),
            token.into_bytes(),
        ))
        .await;
    assert_eq!(logout.status, 200);
    let check = stores
        .auth
        .handle_session_check(Some(&format!("brainid_session={}", session.session_id)), None)
        .await;
    assert_eq!(check.status, 401);
    assert_eq!(
        check.json_body().unwrap(),
        json!({"authenticated": false})
    );
}

#[tokio::test]
async fn cas_callback_without_user_id_uses_cas_user_and_username() {
    let server = MockAuthServer::start().await;
    let xml = r#"<cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas"><cas:authenticationSuccess><cas:user>plainuser</cas:user><cas:attributes><cas:email>plain@example.com</cas:email></cas:attributes></cas:authenticationSuccess></cas:serviceResponse>"#;
    server.state.set_cas_response(200, xml);
    let mut config = test_config(&server.base_url);
    config.protocol = "cas".to_string();
    let stores = common::build_auth(config);
    let start = stores.auth.start_login(None).await.unwrap();
    let mut params = HashMap::new();
    params.insert("ticket".to_string(), "ST-plain".to_string());
    let result = stores
        .auth
        .handle_callback_with_state(&params, Some(&start.state))
        .await
        .unwrap();
    assert_eq!(result.session.subject, "plainuser");
    assert_eq!(result.session.claims.get("sub"), Some(&json!("plainuser")));
    assert_eq!(result.session.claims.get("username"), Some(&json!("plainuser")));
    assert_eq!(
        result.session.claims.get("preferred_username"),
        Some(&json!("plainuser"))
    );
    assert_eq!(result.session.claims.get("cas_user"), Some(&json!("plainuser")));
    assert_eq!(result.session.claims.get("email"), Some(&json!("plain@example.com")));
    assert_eq!(result.session.claims.get("name"), None);
}

#[tokio::test]
async fn cas_callback_error_classification() {
    let server = MockAuthServer::start().await;
    let mut config = test_config(&server.base_url);
    config.protocol = "cas".to_string();
    let stores = common::build_auth(config);

    // Missing ticket is an invalid request and does not call the server.
    let start = stores.auth.start_login(None).await.unwrap();
    let error = stores
        .auth
        .handle_callback_with_state(&HashMap::new(), Some(&start.state))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidRequest(_)));
    assert!(server.state.cas_requests().is_empty());

    let mut params = HashMap::new();
    params.insert("ticket".to_string(), "ST-1".to_string());

    let start = stores.auth.start_login(None).await.unwrap();
    server.state.set_cas_response(
        200,
        r#"<cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas"><cas:authenticationFailure code="INVALID_TICKET">bad ticket</cas:authenticationFailure></cas:serviceResponse>"#,
    );
    assert!(matches!(
        stores
            .auth
            .handle_callback_with_state(&params, Some(&start.state))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    let start = stores.auth.start_login(None).await.unwrap();
    server.state.set_cas_response(200, "<not-xml");
    assert!(matches!(
        stores
            .auth
            .handle_callback_with_state(&params, Some(&start.state))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    let start = stores.auth.start_login(None).await.unwrap();
    server.state.set_cas_response(200, "<other/>");
    assert!(matches!(
        stores
            .auth
            .handle_callback_with_state(&params, Some(&start.state))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    let start = stores.auth.start_login(None).await.unwrap();
    server
        .state
        .set_cas_response(200, "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\"><cas:authenticationSuccess><cas:user></cas:user></cas:authenticationSuccess></cas:serviceResponse>");
    assert!(matches!(
        stores
            .auth
            .handle_callback_with_state(&params, Some(&start.state))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    let start = stores.auth.start_login(None).await.unwrap();
    server.state.set_cas_response(500, "server error");
    assert!(matches!(
        stores
            .auth
            .handle_callback_with_state(&params, Some(&start.state))
            .await
            .unwrap_err(),
        BrainIDError::ServerError(_)
    ));
    assert_eq!(stores.sessions.len().await.unwrap(), 0);

    // Ensure no response body leak helper compiles.
    let _ = SdkResponse::new(200);
}
