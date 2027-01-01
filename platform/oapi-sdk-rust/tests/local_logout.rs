mod common;

use std::collections::HashMap;

use brainid_oapi_sdk::{BrainIDError, LogoutStore, SessionStore, extract_cookie_value};
use url::Url;

use common::{
    CLIENT_ID, MockAuthServer, app_key, bearer_claims, build_auth, mock_auth, save_test_session,
    test_config,
};

#[tokio::test]
async fn local_logout_redirects_with_full_parameters_and_clears_cookie() {
    let server = MockAuthServer::start().await;
    let mut config = server.config();
    config.session_cookie_name = "my_session".to_string();
    config.session_ttl_seconds = 123;
    let stores = build_auth(config);
    save_test_session(&stores.sessions, "s1", "user-1", Some("sid-1")).await;

    let response = stores.auth.handle_local_logout(Some("s1")).await;
    assert_eq!(response.status, 302);
    assert_eq!(response.header("cache-control"), Some("no-store"));
    assert_eq!(
        response.header("set-cookie"),
        Some("my_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax")
    );
    assert!(response.body.is_empty());

    let raw_location = response.header("location").unwrap().to_string();
    assert!(raw_location.starts_with(&format!("{}/connect/logout?", server.base_url)));
    let location = Url::parse(&raw_location).unwrap();
    assert_eq!(location.path(), "/connect/logout");
    let params: HashMap<String, String> = location.query_pairs().into_owned().collect();
    assert_eq!(params.len(), 4);
    assert_eq!(
        params.get("id_token_hint").map(String::as_str),
        Some("id-token-s1")
    );
    assert_eq!(
        params.get("client_id").map(String::as_str),
        Some(CLIENT_ID)
    );
    assert_eq!(
        params.get("post_logout_redirect_uri").map(String::as_str),
        Some("http://localhost/after-logout")
    );
    let state = params.get("state").expect("state param");
    assert_eq!(state.len(), 32);
    assert!(state
        .chars()
        .all(|c| c.is_ascii_alphanumeric() || matches!(c, '-' | '_')));
    assert!(location.query().unwrap().contains("state="));

    // Session deleted and both sid and subject revoked for stateless bearer checks.
    assert!(stores.sessions.get_session("s1").await.unwrap().is_none());
    assert!(stores.logout.revoked_sid("sid-1").await.unwrap());
    assert!(stores.logout.revoked_subject("user-1").await.unwrap());
    let bearer = app_key().sign_rs256(bearer_claims(
        &server.base_url,
        "user-1",
        Some("sid-1"),
        None,
    ));
    assert!(matches!(
        stores.auth.verify_bearer_token(&bearer).await.unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));
    let check = stores
        .auth
        .handle_session_check(Some("my_session=s1"), None)
        .await;
    assert_eq!(check.status, 401);

    // Cookie wrapper extracts the configured cookie name.
    save_test_session(&stores.sessions, "s2", "user-2", Some("sid-2")).await;
    let response = stores
        .auth
        .handle_local_logout_cookie(Some("other=1; my_session=s2"))
        .await;
    assert_eq!(response.status, 302);
    let location = Url::parse(response.header("location").unwrap()).unwrap();
    let params: HashMap<String, String> = location.query_pairs().into_owned().collect();
    assert_eq!(
        params.get("id_token_hint").map(String::as_str),
        Some("id-token-s2")
    );
    assert!(stores.sessions.get_session("s2").await.unwrap().is_none());
}

#[tokio::test]
async fn local_logout_without_id_token_or_session_redirects_to_plain_logout() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let expected = format!("{}/connect/logout", server.base_url);

    for session_id in [None, Some("missing")] {
        let response = stores.auth.handle_local_logout(session_id).await;
        assert_eq!(response.status, 302);
        assert_eq!(response.header("location"), Some(expected.as_str()));
        assert_eq!(
            response.header("set-cookie"),
            Some("brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax")
        );
        assert_eq!(response.header("cache-control"), Some("no-store"));
    }

    // Session with an empty id_token also redirects without parameters.
    let mut session = save_test_session(&stores.sessions, "s-empty", "user-1", None).await;
    session.id_token.clear();
    stores.sessions.save_session(session).await.unwrap();
    let response = stores.auth.handle_local_logout(Some("s-empty")).await;
    assert_eq!(response.header("location"), Some(expected.as_str()));
    assert!(stores.sessions.get_session("s-empty").await.unwrap().is_none());
}

#[tokio::test]
async fn local_logout_without_sid_marks_subject_revoked() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    save_test_session(&stores.sessions, "s-sub", "user-sub", None).await;
    let response = stores.auth.handle_local_logout(Some("s-sub")).await;
    assert_eq!(response.status, 302);
    assert!(stores.logout.revoked_subject("user-sub").await.unwrap());
    let bearer = app_key().sign_rs256(bearer_claims(
        &server.base_url,
        "user-sub",
        None,
        None,
    ));
    assert!(stores.auth.verify_bearer_token(&bearer).await.is_err());
}

#[tokio::test]
async fn local_logout_revokes_both_sid_and_subject_for_bearer_checks() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);

    save_test_session(&stores.sessions, "s-both", "user-both", Some("sid-both")).await;
    let response = stores.auth.handle_local_logout(Some("s-both")).await;
    assert_eq!(response.status, 302);
    assert!(stores.logout.revoked_sid("sid-both").await.unwrap());
    assert!(stores.logout.revoked_subject("user-both").await.unwrap());

    // A bearer token for the same subject under a different sid is still rejected.
    let same_subject_bearer = app_key().sign_rs256(bearer_claims(
        &server.base_url,
        "user-both",
        Some("sid-other"),
        None,
    ));
    assert!(matches!(
        stores.auth.verify_bearer_token(&same_subject_bearer).await.unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));
    let check = stores
        .auth
        .handle_session_check(None, Some(&format!("Bearer {same_subject_bearer}")))
        .await;
    assert_eq!(check.status, 401);

    save_test_session(&stores.sessions, "s-sid-only", "", Some("sid-only")).await;
    let response = stores.auth.handle_local_logout(Some("s-sid-only")).await;
    assert_eq!(response.status, 302);
    assert!(stores.logout.revoked_sid("sid-only").await.unwrap());
    assert!(!stores.logout.revoked_subject("").await.unwrap());
    let sid_bearer = app_key().sign_rs256(bearer_claims(
        &server.base_url,
        "unrelated-subject",
        Some("sid-only"),
        None,
    ));
    assert!(matches!(
        stores.auth.verify_bearer_token(&sid_bearer).await.unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));
}

#[tokio::test]
async fn logout_redirect_url_encoding_and_state_uniqueness() {
    let server = MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let base = format!("{}/connect/logout", server.base_url);

    assert_eq!(stores.auth.logout_redirect_url(None), base);
    assert_eq!(stores.auth.logout_redirect_url(Some("   ")), base);

    let raw_token = "id token+/=&\u{4e2d}";
    let url1 = stores.auth.logout_redirect_url(Some(raw_token));
    let url2 = stores.auth.logout_redirect_url(Some(raw_token));
    let parsed1 = Url::parse(&url1).unwrap();
    assert_eq!(parsed1.path(), "/connect/logout");
    let params1: HashMap<String, String> = parsed1.query_pairs().into_owned().collect();
    assert_eq!(
        params1.get("id_token_hint").map(String::as_str),
        Some(raw_token)
    );
    assert_eq!(
        params1.get("client_id").map(String::as_str),
        Some(CLIENT_ID)
    );
    assert_eq!(
        params1.get("post_logout_redirect_uri").map(String::as_str),
        Some("http://localhost/after-logout")
    );
    let state1 = params1.get("state").unwrap();
    assert_eq!(state1.len(), 32);

    let parsed2 = Url::parse(&url2).unwrap();
    let params2: HashMap<String, String> = parsed2.query_pairs().into_owned().collect();
    assert_ne!(params2.get("state").unwrap(), state1);
}

#[tokio::test]
async fn cookie_secure_flag_applies_to_session_and_clear_cookies() {
    let mut config = test_config("https://auth.example.com");
    let stores = build_auth(config.clone());
    assert_eq!(
        stores.auth.session_cookie_header("session-1"),
        "brainid_session=session-1; Path=/; Max-Age=18000; HttpOnly; SameSite=Lax; Secure"
    );
    assert_eq!(
        stores.auth.clear_session_cookie_header(),
        "brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax; Secure"
    );

    config.auth_base_url = "http://auth.example.com".to_string();
    config.session_ttl_seconds = 60;
    config.cookie_secure = Some(true);
    let stores = build_auth(config);
    assert_eq!(
        stores.auth.session_cookie_header("s"),
        "brainid_session=s; Path=/; Max-Age=60; HttpOnly; SameSite=Lax; Secure"
    );

    // Add a session and exercise local logout with Secure cookies.
    save_test_session(&stores.sessions, "s-secure", "user-1", None).await;
    let response = stores.auth.handle_local_logout(Some("s-secure")).await;
    assert_eq!(
        response.header("set-cookie"),
        Some("brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax; Secure")
    );
}

#[test]
fn cookie_and_bearer_header_parsing_helpers() {
    assert_eq!(
        extract_cookie_value("a=1; brainid_session=abc; b=2", "brainid_session"),
        Some("abc".to_string())
    );
    assert_eq!(
        extract_cookie_value("brainid_session=\"quoted\"", "brainid_session"),
        Some("quoted".to_string())
    );
    assert_eq!(extract_cookie_value("brainid_session=; a=1", "brainid_session"), None);
    assert_eq!(extract_cookie_value("", "brainid_session"), None);
    assert_eq!(
        brainid_oapi_sdk::bearer_token_from_header("bearer  token-123 "),
        Some("token-123".to_string())
    );
    assert_eq!(
        brainid_oapi_sdk::bearer_token_from_header("Basic abc"),
        None
    );
    assert_eq!(brainid_oapi_sdk::bearer_token_from_header("Bearer   "), None);
}
