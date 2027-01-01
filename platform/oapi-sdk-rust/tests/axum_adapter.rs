#![cfg(feature = "axum")]

mod common;

use std::collections::HashMap;
use axum::Router;
use axum::body::Body;
use axum::extract::Extension;
use axum::http::{HeaderMap, HeaderValue, Request, StatusCode, header};
use axum::routing::get;
use brainid_oapi_sdk::axum_adapter::{
    AuthSession, BrainIDRouter, RequireAuth, attach_auth_layer, authenticate_request_headers,
    router, sdk_response_to_axum,
};
use brainid_oapi_sdk::{AuthResult, SdkResponse, SessionStore, compute_test_proof};
use http_body_util::BodyExt;
use serde_json::{Value, json};
use tower::ServiceExt;
use url::Url;

use common::{
    CLIENT_SECRET, app_key, bearer_claims, build_auth, id_token_claims, issuer_for, logout_claims,
    logout_key, mock_auth, save_test_session, sign_logout_token,
};

async fn response_json(response: axum::response::Response) -> Value {
    let bytes = response
        .into_body()
        .collect()
        .await
        .expect("collect body")
        .to_bytes();
    serde_json::from_slice(&bytes).expect("json body")
}

async fn response_text(response: axum::response::Response) -> String {
    let bytes = response
        .into_body()
        .collect()
        .await
        .expect("collect body")
        .to_bytes();
    String::from_utf8_lossy(&bytes).into_owned()
}

fn get_req(uri: &str) -> Request<Body> {
    Request::builder()
        .method("GET")
        .uri(uri)
        .body(Body::empty())
        .unwrap()
}

fn get_with_cookie_req(uri: &str, cookie: &str) -> Request<Body> {
    Request::builder()
        .method("GET")
        .uri(uri)
        .header(header::COOKIE, cookie)
        .body(Body::empty())
        .unwrap()
}

#[tokio::test]
async fn router_login_redirect_callback_cookie_and_session_check() {
    let server = common::MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let app = router(stores.auth.clone());

    // Login redirect with URL-encoded redirect_after.
    let response = app
        .clone()
        .oneshot(get_req(
            "/auth/login?redirect_after=%2Fdashboard%3Fa%3D1%26b%3D2",
        ))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::CACHE_CONTROL).and_then(|v| v.to_str().ok()),
        Some("no-store")
    );
    let location = response
        .headers()
        .get(header::LOCATION)
        .unwrap()
        .to_str()
        .unwrap()
        .to_string();
    let authorize_url = Url::parse(&location).unwrap();
    assert_eq!(authorize_url.path(), "/connect/demo/authorize");
    let params: HashMap<String, String> = authorize_url.query_pairs().into_owned().collect();
    assert_eq!(params.get("response_type").map(String::as_str), Some("code"));
    assert_eq!(params.get("client_id").map(String::as_str), Some("client-1"));
    assert_eq!(
        params.get("code_challenge_method").map(String::as_str),
        Some("S256")
    );
    let state = params.get("state").cloned().unwrap();
    let state_cookie = response
        .headers()
        .get(header::SET_COOKIE)
        .unwrap()
        .to_str()
        .unwrap()
        .to_string();
    assert!(state_cookie.starts_with("brainid_login_state="));
    assert!(state_cookie.contains("HttpOnly"));
    assert!(state_cookie.contains("SameSite=Lax"));
    assert!(state_cookie.contains("Max-Age=600"));
    let pending = stores
        .pending
        .peek_pending_login(&state)
        .await
        .unwrap()
        .unwrap();
    assert_eq!(pending.redirect_after, "/dashboard?a=1&b=2");
    let _ = response_text(response).await;

    // Callback creates the session and sets the cookie.
    let id_token = app_key().sign_rs256(id_token_claims(
        &server.base_url,
        &pending.nonce,
        "user-1",
        Some("sid-1"),
    ));
    server.state.set_token_body(json!({
        "id_token": id_token,
        "access_token": "access-1",
    }));
    // Cross-browser callback without the state cookie is rejected.
    let rejected = app
        .clone()
        .oneshot(get_req(&format!(
            "/auth/callback?code=code%2B1&state={state}"
        )))
        .await
        .unwrap();
    assert_eq!(rejected.status(), StatusCode::BAD_REQUEST);

    // A fresh login restores a pending state for the browser-bound callback.
    let login = app
        .clone()
        .oneshot(get_req("/auth/login?redirect_after=%2Fdashboard%3Fa%3D1%26b%3D2"))
        .await
        .unwrap();
    let state_cookie = login
        .headers()
        .get(header::SET_COOKIE)
        .unwrap()
        .to_str()
        .unwrap()
        .to_string();
    let location = login
        .headers()
        .get(header::LOCATION)
        .unwrap()
        .to_str()
        .unwrap()
        .to_string();
    let authorize_url = Url::parse(&location).unwrap();
    let params: HashMap<String, String> = authorize_url.query_pairs().into_owned().collect();
    let state = params.get("state").cloned().unwrap();
    let pending = stores
        .pending
        .peek_pending_login(&state)
        .await
        .unwrap()
        .unwrap();
    assert_eq!(pending.redirect_after, "/dashboard?a=1&b=2");
    let _ = response_text(login).await;

    let id_token = app_key().sign_rs256(id_token_claims(
        &server.base_url,
        &pending.nonce,
        "user-1",
        Some("sid-1"),
    ));
    server.state.set_token_body(json!({
        "id_token": id_token,
        "access_token": "access-1",
    }));
    let response = app
        .clone()
        .oneshot(get_with_cookie_req(
            &format!("/auth/callback?code=code%2B1&state={state}"),
            &state_cookie,
        ))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::LOCATION).and_then(|v| v.to_str().ok()),
        Some("/dashboard?a=1&b=2")
    );
    assert_eq!(
        response.headers().get(header::CACHE_CONTROL).and_then(|v| v.to_str().ok()),
        Some("no-store")
    );
    let set_cookie = response
        .headers()
        .get(header::SET_COOKIE)
        .unwrap()
        .to_str()
        .unwrap()
        .to_string();
    let prefix = "brainid_session=";
    let suffix = "; Path=/; Max-Age=18000; HttpOnly; SameSite=Lax";
    assert!(set_cookie.starts_with(prefix));
    assert!(set_cookie.ends_with(suffix));
    let session_id = set_cookie[prefix.len()..set_cookie.len() - suffix.len()].to_string();
    assert_eq!(stores.sessions.len().await.unwrap(), 1);

    // Token request got the decoded code.
    let token_requests = server.state.token_requests();
    assert_eq!(token_requests.len(), 1);
    let form: HashMap<String, String> = url::form_urlencoded::parse(token_requests[0].body.as_bytes())
        .map(|(k, v)| (k.into_owned(), v.into_owned()))
        .collect();
    assert_eq!(form.get("code").map(String::as_str), Some("code+1"));

    // Session check returns authenticated payload.
    let response = app
        .clone()
        .oneshot(get_with_cookie_req(
            "/auth/session-check",
            &format!("brainid_session={session_id}"),
        ))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    assert_eq!(
        response.headers().get(header::CONTENT_TYPE).and_then(|v| v.to_str().ok()),
        Some("application/json")
    );
    assert_eq!(
        response.headers().get(header::CACHE_CONTROL).and_then(|v| v.to_str().ok()),
        Some("no-store")
    );
    let body = response_json(response).await;
    assert_eq!(
        body,
        json!({
            "authenticated": true,
            "subject": "user-1",
            "sid": "sid-1",
            "session_id": session_id,
        })
    );

    // Failed callback returns 400 JSON.
    let response = app
        .clone()
        .oneshot(get_req("/auth/callback?code=x&state=invalid"))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    assert_eq!(
        response.headers().get(header::CONTENT_TYPE).and_then(|v| v.to_str().ok()),
        Some("application/json")
    );
    assert_eq!(
        response.headers().get(header::CACHE_CONTROL).and_then(|v| v.to_str().ok()),
        Some("no-store")
    );
    let body = response_json(response).await;
    assert_eq!(body.get("error"), Some(&json!("invalid_request")));
    assert!(body
        .get("error_description")
        .and_then(Value::as_str)
        .is_some_and(|value| !value.is_empty()));

    // Error query parameter from the authorization server.
    let response = app
        .clone()
        .oneshot(get_req("/auth/callback?error=access_denied&error_description=nope"))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    assert_eq!(
        response_json(response).await.get("error"),
        Some(&json!("invalid_request"))
    );

    // Wrong methods and unknown path.
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri("/auth/login")
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::METHOD_NOT_ALLOWED);
    assert_eq!(
        response.headers().get(header::ALLOW).and_then(|v| v.to_str().ok()),
        Some("GET")
    );
    let response = app
        .clone()
        .oneshot(get_req("/no-such-route"))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::NOT_FOUND);
}

#[tokio::test]
async fn router_callback_sets_secure_cookie_when_configured() {
    let server = common::MockAuthServer::start().await;
    let mut config = server.config();
    config.cookie_secure = Some(true);
    config.session_ttl_seconds = 90;
    let stores = build_auth(config);
    let app = router(stores.auth.clone());
    let start = stores.auth.start_login(Some("/ok")).await.unwrap();
    let pending = stores
        .pending
        .peek_pending_login(&start.state)
        .await
        .unwrap()
        .unwrap();
    let id_token = app_key().sign_rs256(id_token_claims(
        &server.base_url,
        &pending.nonce,
        "user-1",
        None,
    ));
    server.state.set_token_body(json!({"id_token": id_token}));
    let response = app
        .oneshot(get_with_cookie_req(
            &format!("/auth/callback?code=c&state={}", start.state),
            &format!("brainid_login_state={}", start.state),
        ))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    let cookies: Vec<&str> = response
        .headers()
        .get_all(header::SET_COOKIE)
        .iter()
        .map(|value| value.to_str().unwrap())
        .collect();
    assert!(cookies
        .iter()
        .any(|cookie| cookie.ends_with("; Path=/; Max-Age=90; HttpOnly; SameSite=Lax; Secure")));
    assert!(cookies.iter().any(|cookie| cookie.starts_with("brainid_login_state=;")));
}

#[tokio::test]
async fn router_logout_notification_and_errors() {
    let server = common::MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let app = router(stores.auth.clone());
    let notification_path = "/logout/connect/back-channel/demo";
    let issuer = issuer_for(&server.base_url);
    save_test_session(&stores.sessions, "s1", "user-1", Some("sid-1")).await;

    let token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-router-1", Some("user-1"), Some("sid-1")),
    );
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri(notification_path)
                .header(header::CONTENT_TYPE, "application/jwt")
                .body(Body::from(token.clone()))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    assert_eq!(
        response.headers().get(header::CONTENT_TYPE).and_then(|v| v.to_str().ok()),
        Some("application/json")
    );
    assert_eq!(
        response.headers().get(header::CACHE_CONTROL).and_then(|v| v.to_str().ok()),
        Some("no-store")
    );
    assert_eq!(response_json(response).await, json!({"ok": true}));
    assert!(stores.sessions.get_session("s1").await.unwrap().is_none());

    // Form body and query fallback.
    let form_token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-router-2", Some("user-1"), None),
    );
    let encoded = url::form_urlencoded::Serializer::new(String::new())
        .append_pair("logout_token", &form_token)
        .finish();
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri(notification_path)
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(Body::from(encoded))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    assert_eq!(response_json(response).await, json!({"ok": true}));

    let query_token = sign_logout_token(
        logout_key(),
        logout_claims(&issuer, "jti-router-3", Some("user-1"), None),
    );
    let query_encoded = url::form_urlencoded::Serializer::new(String::new())
        .append_pair("logout_token", &query_token)
        .finish();
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri(format!("{notification_path}?{query_encoded}"))
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    assert_eq!(response_json(response).await, json!({"ok": true}));

    // Test challenge through axum route.
    let mut test_claims = logout_claims(&issuer, "jti-router-test", Some("user-1"), None);
    test_claims["brainid_test"] = json!(true);
    let test_token = sign_logout_token(logout_key(), test_claims);
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri(notification_path)
                .header(header::CONTENT_TYPE, "application/jwt")
                .body(Body::from(test_token))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    let body = response_json(response).await;
    assert_eq!(body.get("test"), Some(&json!(true)));
    assert_eq!(
        body.get("proof").and_then(Value::as_str),
        Some(compute_test_proof("jti-router-test", CLIENT_SECRET).as_str())
    );

    // Invalid token -> 400.
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri(notification_path)
                .header(header::CONTENT_TYPE, "application/jwt")
                .body(Body::from("bad-token"))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    assert_eq!(
        response_json(response).await.get("error"),
        Some(&json!("invalid_request"))
    );

    // Oversized body -> 400 body too large.
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri(notification_path)
                .header(header::CONTENT_TYPE, "application/jwt")
                .body(Body::from(vec![b'a'; 128 * 1024 + 1]))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    assert_eq!(
        response_json(response).await,
        json!({"error": "invalid_request", "error_description": "body too large"})
    );

    // Wrong method -> 405 with Allow: POST.
    let response = app
        .clone()
        .oneshot(get_req(notification_path))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::METHOD_NOT_ALLOWED);
    assert_eq!(
        response.headers().get(header::ALLOW).and_then(|v| v.to_str().ok()),
        Some("POST")
    );
    assert_eq!(
        response_json(response).await,
        json!({"error": "method_not_allowed"})
    );
}

#[tokio::test]
async fn callback_body_limit_accepts_over_one_mib_and_rejects_over_eight_mib() {
    let server = common::MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let app = router(stores.auth.clone());

    let padding = "a".repeat(1_500_000);
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri("/auth/callback")
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(Body::from(format!("padding={padding}")))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    assert_eq!(
        response_json(response).await,
        json!({"error": "invalid_request", "error_description": "missing code"})
    );

    let oversized = vec![b'a'; 8 * 1024 * 1024 + 1];
    let response = app
        .oneshot(
            Request::builder()
                .method("POST")
                .uri("/auth/callback")
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(Body::from(oversized))
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    assert_eq!(
        response_json(response).await,
        json!({"error": "invalid_request", "error_description": "body too large"})
    );
}

#[tokio::test]
async fn router_local_logout_and_session_check() {
    let server = common::MockAuthServer::start().await;
    let stores = mock_auth(&server);
    let app = router(stores.auth.clone());
    save_test_session(&stores.sessions, "s1", "user-1", Some("sid-1")).await;
    save_test_session(&stores.sessions, "s2", "user-2", Some("sid-2")).await;

    // GET local logout with cookie -> 302 to BrainID with params and clear cookie.
    let response = app
        .clone()
        .oneshot(get_with_cookie_req("/logout", "brainid_session=s1"))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::CACHE_CONTROL).and_then(|v| v.to_str().ok()),
        Some("no-store")
    );
    assert_eq!(
        response.headers().get(header::SET_COOKIE).and_then(|v| v.to_str().ok()),
        Some("brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax")
    );
    let location = response
        .headers()
        .get(header::LOCATION)
        .unwrap()
        .to_str()
        .unwrap()
        .to_string();
    let logout_url = Url::parse(&location).unwrap();
    assert_eq!(logout_url.path(), "/connect/logout");
    let params: HashMap<String, String> = logout_url.query_pairs().into_owned().collect();
    assert_eq!(
        params.get("id_token_hint").map(String::as_str),
        Some("id-token-s1")
    );
    assert_eq!(params.get("client_id").map(String::as_str), Some("client-1"));
    assert_eq!(
        params.get("post_logout_redirect_uri").map(String::as_str),
        Some("http://localhost/after-logout")
    );
    assert_eq!(params.get("state").map(String::len), Some(32));
    assert!(stores.sessions.get_session("s1").await.unwrap().is_none());

    // POST local logout without session -> plain /connect/logout.
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("POST")
                .uri("/logout")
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

    // PUT local logout -> 405.
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("PUT")
                .uri("/logout")
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::METHOD_NOT_ALLOWED);
    assert_eq!(
        response.headers().get(header::ALLOW).and_then(|v| v.to_str().ok()),
        Some("GET, POST")
    );

    // Session check without credentials -> 401.
    let response = app
        .clone()
        .oneshot(get_req("/auth/session-check"))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    assert_eq!(
        response.headers().get(header::CONTENT_TYPE).and_then(|v| v.to_str().ok()),
        Some("application/json")
    );
    assert_eq!(
        response.headers().get(header::CACHE_CONTROL).and_then(|v| v.to_str().ok()),
        Some("no-store")
    );
    assert_eq!(
        response_json(response).await,
        json!({"authenticated": false})
    );

    // Session check with cookie for s2 -> 200 for GET and POST.
    for method in ["GET", "POST"] {
        let response = app
            .clone()
            .oneshot(
                Request::builder()
                    .method(method)
                    .uri("/auth/session-check")
                    .header(header::COOKIE, "brainid_session=s2")
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        assert_eq!(
            response_json(response).await,
            json!({
                "authenticated": true,
                "subject": "user-2",
                "sid": "sid-2",
                "session_id": "s2",
            })
        );
    }

    // Bearer token authentication.
    let token = app_key().sign_rs256(bearer_claims(
        &server.base_url,
        "user-bearer",
        Some("sid-bearer"),
        None,
    ));
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("GET")
                .uri("/auth/session-check")
                .header(header::AUTHORIZATION, format!("Bearer {token}"))
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    let body = response_json(response).await;
    assert_eq!(body.get("subject"), Some(&json!("user-bearer")));
    assert_eq!(body.get("sid"), Some(&json!("sid-bearer")));
    assert_eq!(body.get("session_id"), Some(&Value::Null));

    // Invalid bearer -> 401.
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("GET")
                .uri("/auth/session-check")
                .header(header::AUTHORIZATION, "Bearer invalid.token.value")
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);

    // PUT session check -> 405 with Allow: GET, POST.
    let response = app
        .clone()
        .oneshot(
            Request::builder()
                .method("PUT")
                .uri("/auth/session-check")
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::METHOD_NOT_ALLOWED);
    assert_eq!(
        response.headers().get(header::ALLOW).and_then(|v| v.to_str().ok()),
        Some("GET, POST")
    );
    assert_eq!(
        response_json(response).await,
        json!({"error": "method_not_allowed"})
    );

    // Local logout removes s2; session check becomes 401.
    let response = app
        .clone()
        .oneshot(get_with_cookie_req("/logout", "brainid_session=s2"))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::FOUND);
    let response = app
        .clone()
        .oneshot(get_with_cookie_req("/auth/session-check", "brainid_session=s2"))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
}

async fn whoami_extractor(AuthSession(session): AuthSession) -> axum::Json<Value> {
    match session {
        Some(auth) => axum::Json(json!({
            "authenticated": true,
            "subject": auth.subject,
            "sid": auth.sid,
            "session_id": auth.session_id,
        })),
        None => axum::Json(json!({"authenticated": false})),
    }
}

async fn protected_route(RequireAuth(auth): RequireAuth) -> axum::Json<Value> {
    axum::Json(json!({"subject": auth.subject, "sid": auth.sid}))
}

async fn extension_route(extension: Option<Extension<AuthResult>>) -> axum::Json<Value> {
    match extension {
        Some(Extension(auth)) => axum::Json(json!({"subject": auth.subject})),
        None => axum::Json(json!({"subject": Value::Null})),
    }
}

#[tokio::test]
async fn extractors_middleware_and_response_conversion() {
    let server = common::MockAuthServer::start().await;
    let stores = mock_auth(&server);
    save_test_session(&stores.sessions, "s-extract", "user-1", Some("sid-1")).await;
    let auth = stores.auth.clone();

    // Helper function.
    let mut headers = HeaderMap::new();
    headers.insert(
        header::COOKIE,
        HeaderValue::from_static("brainid_session=s-extract"),
    );
    let resolved = authenticate_request_headers(&auth, &headers)
        .await
        .expect("cookie resolves");
    assert_eq!(resolved.subject, "user-1");
    let token = app_key().sign_rs256(bearer_claims(
        &server.base_url,
        "user-bearer",
        None,
        None,
    ));
    let mut bearer_headers = HeaderMap::new();
    bearer_headers.insert(
        header::AUTHORIZATION,
        HeaderValue::from_str(&format!("Bearer {token}")).unwrap(),
    );
    let resolved = authenticate_request_headers(&auth, &bearer_headers)
        .await
        .expect("bearer resolves");
    assert_eq!(resolved.subject, "user-bearer");
    assert!(authenticate_request_headers(&auth, &HeaderMap::new())
        .await
        .is_none());

    // AuthSession extractor with state Arc<BrainIDAuth>.
    let extractor_app: Router = Router::new()
        .route("/whoami", get(whoami_extractor))
        .with_state(auth.clone());
    let response = extractor_app
        .clone()
        .oneshot(get_with_cookie_req("/whoami", "brainid_session=s-extract"))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    assert_eq!(
        response_json(response).await,
        json!({
            "authenticated": true,
            "subject": "user-1",
            "sid": "sid-1",
            "session_id": "s-extract",
        })
    );
    let response = extractor_app
        .clone()
        .oneshot(get_req("/whoami"))
        .await
        .unwrap();
    assert_eq!(
        response_json(response).await,
        json!({"authenticated": false})
    );

    // RequireAuth extractor returns 401 JSON without credentials.
    let protected_app: Router = Router::new()
        .route("/protected", get(protected_route))
        .with_state(auth.clone());
    let response = protected_app
        .clone()
        .oneshot(get_req("/protected"))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    assert_eq!(
        response.headers().get(header::CONTENT_TYPE).and_then(|v| v.to_str().ok()),
        Some("application/json")
    );
    assert_eq!(
        response.headers().get(header::CACHE_CONTROL).and_then(|v| v.to_str().ok()),
        Some("no-store")
    );
    assert_eq!(
        response_json(response).await,
        json!({"authenticated": false})
    );
    let response = protected_app
        .clone()
        .oneshot(
            Request::builder()
                .method("GET")
                .uri("/protected")
                .header(header::AUTHORIZATION, format!("Bearer {token}"))
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    assert_eq!(
        response_json(response).await,
        json!({"subject": "user-bearer", "sid": null})
    );

    // Middleware injects AuthResult into request extensions.
    let layered = attach_auth_layer(
        Router::new().route("/ext", get(extension_route)),
        auth.clone(),
    );
    let response = layered
        .clone()
        .oneshot(get_with_cookie_req("/ext", "brainid_session=s-extract"))
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    assert_eq!(
        response_json(response).await,
        json!({"subject": "user-1"})
    );
    let response = layered.oneshot(get_req("/ext")).await.unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    assert_eq!(
        response_json(response).await,
        json!({"subject": Value::Null})
    );

    // BrainIDRouter wrapper mounts the same routes.
    let wrapped = BrainIDRouter::new(auth.clone()).into_router();
    let response = wrapped.oneshot(get_req("/auth/session-check")).await.unwrap();
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);

    // Response conversion helper.
    let sdk = SdkResponse::json(418, &json!({"hello": "world"}));
    let response = sdk_response_to_axum(sdk.clone());
    assert_eq!(response.status(), StatusCode::IM_A_TEAPOT);
    assert_eq!(
        response.headers().get(header::CONTENT_TYPE).and_then(|v| v.to_str().ok()),
        Some("application/json")
    );
    assert_eq!(response_json(response).await, json!({"hello": "world"}));
    let response = sdk.into_axum_response();
    assert_eq!(response.status(), StatusCode::IM_A_TEAPOT);
}
