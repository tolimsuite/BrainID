mod common;

use std::collections::HashMap;
use std::sync::{Arc, Mutex};

use axum::Router;
use axum::body::Body;
use axum::extract::State;
use axum::http::{Request, StatusCode};
use axum::response::{IntoResponse, Response};
use axum::routing::{get, post};
use brainid_oapi_sdk::{
    BrainIDError, BrainIDOpenApiClient, OpenApiAuth, QueryParams,
};
use serde_json::{Map, Value, json};

use common::{CLIENT_ID, CLIENT_SECRET, now_seconds, spawn_router, test_config};

const BASE_PATH: &str = "/apis/brainid.tolim.cn/v1";

#[derive(Debug, Clone)]
struct Recorded {
    method: String,
    path: String,
    query: Option<String>,
    headers: HashMap<String, String>,
    body: String,
}

fn record(parts: &axum::http::request::Parts, bytes: &[u8]) -> Recorded {
    let mut headers = HashMap::new();
    for (name, value) in parts.headers.iter() {
        let entry = headers
            .entry(name.as_str().to_ascii_lowercase())
            .or_insert_with(String::new);
        if !entry.is_empty() {
            entry.push_str(", ");
        }
        entry.push_str(value.to_str().unwrap_or(""));
    }
    Recorded {
        method: parts.method.as_str().to_string(),
        path: parts.uri.path().to_string(),
        query: parts.uri.query().map(str::to_string),
        headers,
        body: String::from_utf8_lossy(bytes).into_owned(),
    }
}

fn json_response(status: u16, value: &Value) -> Response {
    Response::builder()
        .status(StatusCode::from_u16(status).unwrap())
        .header("content-type", "application/json")
        .body(Body::from(serde_json::to_vec(value).unwrap()))
        .unwrap()
}

#[derive(Clone)]
struct OpenApiState {
    requests: Arc<Mutex<Vec<Recorded>>>,
    token_script: Arc<Mutex<Vec<(u16, Value)>>>,
    introspect_response: Arc<Mutex<(u16, Value)>>,
    revoke_response: Arc<Mutex<(u16, Value)>>,
    renew_response: Arc<Mutex<(u16, Value)>>,
    secure_token: Arc<Mutex<String>>,
}

impl OpenApiState {
    fn new() -> Self {
        Self {
            requests: Arc::new(Mutex::new(Vec::new())),
            token_script: Arc::new(Mutex::new(vec![(
                200,
                json!({"access_token": "token-1", "expires_in": 7200, "code": "0", "msg": "成功"}),
            )])),
            introspect_response: Arc::new(Mutex::new((
                200,
                json!({"code": "0", "msg": "ok", "result": {"active": true, "clientId": CLIENT_ID, "expiresIn": 100, "expiresAt": 123}}),
            ))),
            revoke_response: Arc::new(Mutex::new((200, json!({"code": "0", "msg": "ok", "result": true})))),
            renew_response: Arc::new(Mutex::new((
                200,
                json!({"access_token": "renewed-token", "expires_in": 3600, "code": "0", "msg": "ok"}),
            ))),
            secure_token: Arc::new(Mutex::new("token-1".to_string())),
        }
    }

    fn set_token_script(&self, script: Vec<(u16, Value)>) {
        *self.token_script.lock().unwrap() = script;
    }

    fn set_introspect_response(&self, status: u16, value: Value) {
        *self.introspect_response.lock().unwrap() = (status, value);
    }

    fn set_revoke_response(&self, status: u16, value: Value) {
        *self.revoke_response.lock().unwrap() = (status, value);
    }

    fn set_renew_response(&self, status: u16, value: Value) {
        *self.renew_response.lock().unwrap() = (status, value);
    }

    fn set_secure_token(&self, token: &str) {
        *self.secure_token.lock().unwrap() = token.to_string();
    }

    fn requests(&self) -> Vec<Recorded> {
        self.requests.lock().unwrap().clone()
    }

    fn requests_for(&self, path: &str) -> Vec<Recorded> {
        self.requests()
            .into_iter()
            .filter(|request| request.path == path)
            .collect()
    }

    fn clear_requests(&self) {
        self.requests.lock().unwrap().clear();
    }
}

struct MockOpenApiServer {
    base_url: String,
    state: OpenApiState,
    handle: tokio::task::JoinHandle<()>,
}

impl Drop for MockOpenApiServer {
    fn drop(&mut self) {
        self.handle.abort();
    }
}

async fn spawn_openapi() -> MockOpenApiServer {
    let state = OpenApiState::new();
    let router = Router::new()
        .route(&format!("{BASE_PATH}/auth/access_token"), post(token_handler))
        .route(
            &format!("{BASE_PATH}/auth/access_token/introspect"),
            post(introspect_handler),
        )
        .route(
            &format!("{BASE_PATH}/auth/access_token/revoke"),
            post(revoke_handler),
        )
        .route(
            &format!("{BASE_PATH}/auth/access_token/renew"),
            post(renew_handler),
        )
        .route(
            &format!("{BASE_PATH}/echo"),
            get(echo_handler).post(echo_handler),
        )
        .route(&format!("{BASE_PATH}/text"), get(text_handler))
        .route(&format!("{BASE_PATH}/json-array"), get(array_handler))
        .route(&format!("{BASE_PATH}/error"), get(error_handler))
        .route(&format!("{BASE_PATH}/error-text"), get(error_text_handler))
        .route(&format!("{BASE_PATH}/secure"), get(secure_handler))
        .route(
            &format!("{BASE_PATH}/secure-401"),
            get(always_401_handler),
        )
        .route("/absolute", get(absolute_handler))
        .with_state(state.clone());
    let (base_url, handle) = spawn_router(router).await;
    MockOpenApiServer {
        base_url,
        state,
        handle,
    }
}

async fn read_body(req: Request<Body>) -> (axum::http::request::Parts, Vec<u8>) {
    let (parts, body) = req.into_parts();
    let bytes = axum::body::to_bytes(body, 1024 * 1024)
        .await
        .unwrap_or_default()
        .to_vec();
    (parts, bytes)
}

async fn token_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    state.requests.lock().unwrap().push(record(&parts, &bytes));
    let mut script = state.token_script.lock().unwrap();
    if script.is_empty() {
        return json_response(500, &json!({"code": "500", "msg": "empty script"}));
    }
    let (status, body) = if script.len() > 1 {
        script.remove(0)
    } else {
        script[0].clone()
    };
    json_response(status, &body)
}

async fn introspect_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    state.requests.lock().unwrap().push(record(&parts, &bytes));
    let (status, body) = state.introspect_response.lock().unwrap().clone();
    json_response(status, &body)
}

async fn revoke_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    state.requests.lock().unwrap().push(record(&parts, &bytes));
    let (status, body) = state.revoke_response.lock().unwrap().clone();
    json_response(status, &body)
}

async fn renew_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    state.requests.lock().unwrap().push(record(&parts, &bytes));
    let (status, body) = state.renew_response.lock().unwrap().clone();
    let mut script = state.token_script.lock().unwrap();
    if status == 200 && body.get("access_token").is_some() {
        *script = vec![(200, body.clone())];
    }
    json_response(status, &body)
}

async fn echo_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    let recorded = record(&parts, &bytes);
    let body_value: Value = if bytes.is_empty() {
        Value::Null
    } else {
        serde_json::from_slice(&bytes)
            .unwrap_or_else(|_| Value::String(String::from_utf8_lossy(&bytes).into_owned()))
    };
    let response = json!({
        "method": recorded.method,
        "path": recorded.path,
        "query": recorded.query,
        "body": body_value,
        "token": recorded.headers.get("x-brainid-access-token"),
        "authorization": recorded.headers.get("authorization"),
        "content_type": recorded.headers.get("content-type"),
        "accept": recorded.headers.get("accept"),
        "custom": recorded.headers.get("x-custom"),
    });
    state.requests.lock().unwrap().push(recorded);
    json_response(200, &response)
}

async fn text_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    state.requests.lock().unwrap().push(record(&parts, &bytes));
    Response::builder()
        .status(200)
        .header("content-type", "text/plain")
        .body(Body::from("plain text response"))
        .unwrap()
}

async fn array_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    state.requests.lock().unwrap().push(record(&parts, &bytes));
    json_response(200, &json!([1, 2, 3]))
}

async fn error_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    state.requests.lock().unwrap().push(record(&parts, &bytes));
    json_response(500, &json!({"code": "5001", "msg": "boom"}))
}

async fn error_text_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    state.requests.lock().unwrap().push(record(&parts, &bytes));
    Response::builder()
        .status(502)
        .header("content-type", "text/plain")
        .body(Body::from("bad gateway"))
        .unwrap()
}

async fn secure_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    let recorded = record(&parts, &bytes);
    let token = recorded
        .headers
        .get("x-brainid-access-token")
        .cloned()
        .unwrap_or_default();
    let expected = state.secure_token.lock().unwrap().clone();
    state.requests.lock().unwrap().push(recorded);
    if token == expected && !expected.is_empty() {
        json_response(200, &json!({"ok": true, "token": token}))
    } else {
        (StatusCode::UNAUTHORIZED, axum::Json(json!({"code": "401", "msg": "expired"}))).into_response()
    }
}

async fn always_401_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    state.requests.lock().unwrap().push(record(&parts, &bytes));
    (StatusCode::UNAUTHORIZED, axum::Json(json!({"code": "401", "msg": "unauthorized"}))).into_response()
}

async fn absolute_handler(State(state): State<OpenApiState>, req: Request<Body>) -> Response {
    let (parts, bytes) = read_body(req).await;
    state.requests.lock().unwrap().push(record(&parts, &bytes));
    json_response(200, &json!({"absolute": true}))
}

fn client_for(server: &MockOpenApiServer) -> BrainIDOpenApiClient {
    BrainIDOpenApiClient::new(
        format!("{}{BASE_PATH}", server.base_url),
        CLIENT_ID,
        CLIENT_SECRET,
    )
    .unwrap()
}

fn query_map(pairs: &[(&str, Value)]) -> QueryParams {
    let mut map = Map::new();
    for (key, value) in pairs {
        map.insert((*key).to_string(), value.clone());
    }
    map
}

#[tokio::test]
async fn access_token_request_cache_concurrency_and_ttl() {
    let server = spawn_openapi().await;
    let client = client_for(&server);
    let before = now_seconds();
    let token = client.get_access_token(false).await.unwrap();
    let after = now_seconds();
    assert_eq!(token.access_token, "token-1");
    assert_eq!(token.expires_in, 7200);
    assert!(token.expires_at_unix >= before + 7140);
    assert!(token.expires_at_unix <= after + 7140);

    let requests = server.state.requests_for(&format!("{BASE_PATH}/auth/access_token"));
    assert_eq!(requests.len(), 1);
    assert_eq!(requests[0].method, "POST");
    let body: Value = serde_json::from_str(&requests[0].body).unwrap();
    assert_eq!(body, json!({"client_id": CLIENT_ID, "client_secret": CLIENT_SECRET}));
    assert!(body.get("clientId").is_none());
    assert!(requests[0]
        .headers
        .get("content-type")
        .is_some_and(|value| value.starts_with("application/json")));

    // Cached hit does not call the server.
    let cached = client.get_access_token(false).await.unwrap();
    assert_eq!(cached, token);
    assert_eq!(
        server
            .state
            .requests_for(&format!("{BASE_PATH}/auth/access_token"))
            .len(),
        1
    );

    // Force refresh always requests a new token.
    server.state.set_token_script(vec![
        (
            200,
            json!({"access_token": "token-2", "expires_in": 60, "code": "0"}),
        ),
        (
            200,
            json!({"access_token": "token-3", "expires_in": 3600}),
        ),
    ]);
    let forced = client.get_access_token(true).await.unwrap();
    assert_eq!(forced.access_token, "token-2");
    assert_eq!(forced.expires_in, 60);
    assert!(
        forced.expires_at_unix == now_seconds() + 60
            || forced.expires_at_unix == now_seconds() + 59
            || forced.expires_at_unix == now_seconds() + 61
    );
    assert_eq!(
        server
            .state
            .requests_for(&format!("{BASE_PATH}/auth/access_token"))
            .len(),
        2
    );

    // Concurrent cache misses issue only one request.
    client.clear_cache().await;
    server.state.set_token_script(vec![(
        200,
        json!({"access_token": "token-concurrent", "expires_in": 3600, "code": "0", "msg": "ok"}),
    )]);
    let client = Arc::new(client);
    let before_count = server
        .state
        .requests_for(&format!("{BASE_PATH}/auth/access_token"))
        .len();
    let mut handles = Vec::new();
    for _ in 0..8 {
        let client = client.clone();
        handles.push(tokio::spawn(async move {
            client.get_access_token(false).await.unwrap()
        }));
    }
    let mut tokens = Vec::new();
    for handle in handles {
        tokens.push(handle.await.unwrap());
    }
    for token in &tokens {
        assert_eq!(token.access_token, "token-concurrent");
    }
    assert_eq!(
        server
            .state
            .requests_for(&format!("{BASE_PATH}/auth/access_token"))
            .len(),
        before_count + 1
    );

    // expires_in <= 60 uses now + expires_in; expires_in = 0 expires immediately.
    client.clear_cache().await;
    server.state.set_token_script(vec![
        (
            200,
            json!({"access_token": "zero-token", "expires_in": 0, "code": "0"}),
        ),
        (
            200,
            json!({"access_token": "zero-token-2", "expires_in": 0, "code": "0"}),
        ),
    ]);
    let zero = client.get_access_token(false).await.unwrap();
    assert_eq!(zero.access_token, "zero-token");
    assert!(zero.expires_at_unix <= now_seconds() + 1);
    let zero2 = client.get_access_token(false).await.unwrap();
    assert_eq!(zero2.access_token, "zero-token-2");
}

#[tokio::test]
async fn access_token_errors_and_response_variations() {
    let server = spawn_openapi().await;
    let client = client_for(&server);

    let cases: Vec<(u16, Value, Option<&str>, Option<&str>)> = vec![
        (
            200,
            json!({"access_token": "x", "expires_in": 100, "code": "40001", "msg": "bad"}),
            Some("40001"),
            Some("bad"),
        ),
        (
            200,
            json!({"access_token": "x", "expires_in": 100, "code": "not-zero"}),
            Some("not-zero"),
            None,
        ),
        (
            500,
            json!({"code": "500", "msg": "boom"}),
            Some("500"),
            Some("boom"),
        ),
        (200, json!({"access_token": "", "expires_in": 100}), None, None),
        (200, json!({"access_token": "x"}), None, None),
        (200, json!({"access_token": "x", "expires_in": "abc"}), None, None),
        (200, json!({"expires_in": 100}), None, None),
        (200, json!([1, 2, 3]), None, None),
        (500, json!("boom"), None, None),
    ];
    for (status, body, expected_code, expected_msg) in cases {
        server.state.set_token_script(vec![(status, body.clone())]);
        client.clear_cache().await;
        let error = client
            .get_access_token(false)
            .await
            .expect_err(&format!("body {body} should fail"));
        match error {
            BrainIDError::OpenApiError(error) => {
                assert_eq!(error.status, Some(status));
                if expected_code.is_some() {
                    assert_eq!(error.code.as_deref(), expected_code);
                }
                if expected_msg.is_some() {
                    assert_eq!(error.msg.as_deref(), expected_msg);
                }
                assert!(error.body.is_some());
                let display = format!("{error}");
                assert!(!display.contains(CLIENT_SECRET));
            }
            other => panic!("unexpected error: {other:?}"),
        }
    }

    // Empty/absent/numeric-zero code values are accepted.
    for body in [
        json!({"access_token": "ok-1", "expires_in": 100}),
        json!({"access_token": "ok-2", "expires_in": 100, "code": ""}),
        json!({"access_token": "ok-3", "expires_in": 100, "code": "0"}),
        json!({"access_token": "ok-4", "expires_in": "100", "code": 0}),
    ] {
        server.state.set_token_script(vec![(200, body.clone())]);
        client.clear_cache().await;
        let token = client.get_access_token(false).await.unwrap();
        assert!(token.access_token.starts_with("ok-"));
    }

    // from_config defaults to {auth_base_url}/apis/brainid.tolim.cn/v1.
    let mut config = test_config(&server.base_url);
    config.client_id = CLIENT_ID.to_string();
    config.client_secret = CLIENT_SECRET.to_string();
    server.state.set_token_script(vec![(
        200,
        json!({"access_token": "from-config", "expires_in": 100, "code": "0"}),
    )]);
    let from_config = BrainIDOpenApiClient::from_config(&config).unwrap();
    assert_eq!(
        from_config.get_access_token(false).await.unwrap().access_token,
        "from-config"
    );
    let config_client = BrainIDOpenApiClient::with_timeout(
        format!("{}{BASE_PATH}", server.base_url),
        CLIENT_ID,
        CLIENT_SECRET,
        5,
    )
    .unwrap();
    assert!(config_client.base_url().ends_with(BASE_PATH));

    assert!(matches!(
        BrainIDOpenApiClient::new("not-a-url", CLIENT_ID, CLIENT_SECRET),
        Err(BrainIDError::ConfigError(_))
    ));
    assert!(matches!(
        BrainIDOpenApiClient::new("ftp://example.com", CLIENT_ID, CLIENT_SECRET),
        Err(BrainIDError::ConfigError(_))
    ));
    assert!(matches!(
        BrainIDOpenApiClient::new("http://example.com", "", CLIENT_SECRET),
        Err(BrainIDError::ConfigError(_))
    ));
    let mut invalid_config = test_config(&server.base_url);
    invalid_config.client_id.clear();
    assert!(matches!(
        BrainIDOpenApiClient::from_config(&invalid_config),
        Err(BrainIDError::ConfigError(_))
    ));
}

fn header_token(recorded: &Recorded) -> Option<&str> {
    recorded
        .headers
        .get("x-brainid-access-token")
        .map(String::as_str)
}

#[tokio::test]
async fn introspect_revoke_renew_paths_headers_and_errors() {
    let server = spawn_openapi().await;
    let client = client_for(&server);
    assert_eq!(
        client.get_access_token(false).await.unwrap().access_token,
        "token-1"
    );
    server.state.clear_requests();

    let introspect_path = format!("{BASE_PATH}/auth/access_token/introspect");
    let result = client.introspect_access_token(None).await.unwrap();
    assert_eq!(result.get("active"), Some(&json!(true)));
    assert_eq!(result.get("clientId"), Some(&json!(CLIENT_ID)));
    let requests = server.state.requests_for(&introspect_path);
    assert_eq!(requests.len(), 1);
    assert_eq!(requests[0].method, "POST");
    assert_eq!(header_token(&requests[0]), Some("token-1"));
    assert_eq!(
        serde_json::from_str::<Value>(&requests[0].body).unwrap(),
        json!({})
    );
    assert!(requests[0]
        .headers
        .get("content-type")
        .is_some_and(|value| value.starts_with("application/json")));

    client
        .introspect_access_token(Some("explicit-token"))
        .await
        .unwrap();
    let requests = server.state.requests_for(&introspect_path);
    assert_eq!(requests.len(), 2);
    assert_eq!(
        serde_json::from_str::<Value>(&requests[1].body).unwrap(),
        json!({"token": "explicit-token"})
    );
    assert_eq!(header_token(&requests[1]), Some("token-1"));

    server
        .state
        .set_introspect_response(200, json!({"code": "4001", "msg": "bad token"}));
    let error = client.introspect_access_token(None).await.unwrap_err();
    match error {
        BrainIDError::OpenApiError(error) => {
            assert_eq!(error.status, Some(200));
            assert_eq!(error.code.as_deref(), Some("4001"));
            assert_eq!(error.msg.as_deref(), Some("bad token"));
        }
        other => panic!("unexpected: {other:?}"),
    }
    server
        .state
        .set_introspect_response(500, json!({"code": "500", "msg": "server"}));
    assert!(matches!(
        client.introspect_access_token(None).await.unwrap_err(),
        BrainIDError::OpenApiError(_)
    ));
    server
        .state
        .set_introspect_response(200, json!({"code": "0", "msg": "ok"}));
    assert!(matches!(
        client.introspect_access_token(None).await.unwrap_err(),
        BrainIDError::OpenApiError(_)
    ));
    server
        .state
        .set_introspect_response(200, json!({"code": "0", "result": "not-object"}));
    assert!(matches!(
        client.introspect_access_token(None).await.unwrap_err(),
        BrainIDError::OpenApiError(_)
    ));
    server
        .state
        .set_introspect_response(200, json!({"code": "", "result": {"active": true}}));
    assert!(matches!(
        client.introspect_access_token(None).await.unwrap_err(),
        BrainIDError::OpenApiError(_)
    ));
    server.state.set_introspect_response(
        200,
        json!({"code": "0", "msg": "ok", "result": {"active": true}}),
    );

    // Revoke.
    let revoke_path = format!("{BASE_PATH}/auth/access_token/revoke");
    assert!(client.revoke_access_token(None).await.unwrap());
    let requests = server.state.requests_for(&revoke_path);
    assert_eq!(requests.len(), 1);
    assert_eq!(header_token(&requests[0]), Some("token-1"));
    assert_eq!(
        serde_json::from_str::<Value>(&requests[0].body).unwrap(),
        json!({})
    );
    assert!(client.revoke_access_token(Some("other")).await.unwrap());
    let requests = server.state.requests_for(&revoke_path);
    assert_eq!(
        serde_json::from_str::<Value>(&requests[1].body).unwrap(),
        json!({"token": "other"})
    );
    server
        .state
        .set_revoke_response(200, json!({"code": "0", "result": false}));
    assert!(!client.revoke_access_token(None).await.unwrap());
    server
        .state
        .set_revoke_response(200, json!({"code": "5002", "msg": "revoke failed"}));
    assert!(matches!(
        client.revoke_access_token(None).await.unwrap_err(),
        BrainIDError::OpenApiError(_)
    ));
    server.state.set_revoke_response(400, json!({"code": "bad"}));
    assert!(matches!(
        client.revoke_access_token(None).await.unwrap_err(),
        BrainIDError::OpenApiError(_)
    ));
    server
        .state
        .set_revoke_response(200, json!({"code": "0", "result": "yes"}));
    assert!(matches!(
        client.revoke_access_token(None).await.unwrap_err(),
        BrainIDError::OpenApiError(_)
    ));
    server
        .state
        .set_revoke_response(200, json!({"code": "0", "result": true}));

    // Renew replaces cache.
    let renew_path = format!("{BASE_PATH}/auth/access_token/renew");
    let renewed = client.renew_access_token().await.unwrap();
    assert_eq!(renewed.access_token, "renewed-token");
    assert_eq!(renewed.expires_in, 3600);
    let requests = server.state.requests_for(&renew_path);
    assert_eq!(requests.len(), 1);
    assert_eq!(header_token(&requests[0]), Some("token-1"));

    let cached = client.get_access_token(false).await.unwrap();
    assert_eq!(cached.access_token, "renewed-token");
    // Renww did not trigger /auth/access_token.
    assert!(server
        .state
        .requests_for(&format!("{BASE_PATH}/auth/access_token"))
        .is_empty());
    client.introspect_access_token(None).await.unwrap();
    let requests = server.state.requests_for(&introspect_path);
    assert_eq!(header_token(requests.last().unwrap()), Some("renewed-token"));

    // Renew failure keeps the cached token.
    server
        .state
        .set_renew_response(500, json!({"code": "500", "msg": "renew failed"}));
    assert!(matches!(
        client.renew_access_token().await.unwrap_err(),
        BrainIDError::OpenApiError(_)
    ));
    assert_eq!(
        client.get_access_token(false).await.unwrap().access_token,
        "renewed-token"
    );
}

#[tokio::test]
async fn generic_request_auth_query_headers_and_transparency() {
    let server = spawn_openapi().await;
    let client = client_for(&server);
    let echo_path = format!("{BASE_PATH}/echo");

    let mut query = query_map(&[
        ("str", json!("hello world")),
        ("num", json!(42)),
        ("flag", json!(true)),
        ("off", json!(false)),
        ("tag", json!(["a", "b"])),
        ("null", Value::Null),
        ("special", json!("a b&c=d/?")),
    ]);
    query.insert("extra".to_string(), json!("x"));

    let response = client
        .request(
            "GET",
            "/echo",
            Some(&query),
            None,
            None,
            OpenApiAuth::App,
            None,
        )
        .await
        .unwrap();
    assert_eq!(response.get("method"), Some(&json!("GET")));
    assert_eq!(response.get("path"), Some(&json!(echo_path)));
    assert_eq!(response.get("token"), Some(&json!("token-1")));
    assert_eq!(response.get("body"), Some(&Value::Null));

    let recorded = server.state.requests_for(&echo_path);
    assert_eq!(recorded.len(), 1);
    let query_string = recorded[0].query.clone().unwrap();
    let pairs: Vec<(String, String)> = url::form_urlencoded::parse(query_string.as_bytes())
        .map(|(k, v)| (k.into_owned(), v.into_owned()))
        .collect();
    assert!(pairs.contains(&("str".to_string(), "hello world".to_string())));
    assert!(pairs.contains(&("num".to_string(), "42".to_string())));
    assert!(pairs.contains(&("flag".to_string(), "true".to_string())));
    assert!(pairs.contains(&("off".to_string(), "false".to_string())));
    assert!(pairs.contains(&("tag".to_string(), "a".to_string())));
    assert!(pairs.contains(&("tag".to_string(), "b".to_string())));
    assert!(pairs.contains(&("special".to_string(), "a b&c=d/?".to_string())));
    assert!(!pairs.iter().any(|(key, _)| key == "null"));

    // POST JSON with relative path without leading slash (single slash join).
    server.state.clear_requests();
    let body = json!({"name": "测试", "n": 1});
    let response = client
        .request(
            "post",
            "echo",
            None,
            Some(&body),
            None,
            OpenApiAuth::App,
            None,
        )
        .await
        .unwrap();
    assert_eq!(response.get("method"), Some(&json!("POST")));
    assert_eq!(response.get("body"), Some(&body));
    assert_eq!(
        response.get("content_type"),
        Some(&json!("application/json"))
    );
    assert_eq!(response.get("token"), Some(&json!("token-1")));

    // Auth none adds no auth headers; auth user adds Bearer and requires token.
    server.state.clear_requests();
    let response = client
        .request(
            "GET",
            "/echo",
            None,
            None,
            None,
            OpenApiAuth::None,
            None,
        )
        .await
        .unwrap();
    assert_eq!(response.get("token"), Some(&Value::Null));
    assert_eq!(response.get("authorization"), Some(&Value::Null));

    let error = client
        .request(
            "GET",
            "/echo",
            None,
            None,
            None,
            OpenApiAuth::User,
            None,
        )
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidRequest(_)));
    let error = client
        .request(
            "GET",
            "/echo",
            None,
            None,
            None,
            OpenApiAuth::User,
            Some("  "),
        )
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidRequest(_)));

    let response = client
        .request(
            "GET",
            "/echo",
            None,
            None,
            None,
            OpenApiAuth::User,
            Some("user-token"),
        )
        .await
        .unwrap();
    assert_eq!(
        response.get("authorization"),
        Some(&json!("Bearer user-token"))
    );
    assert_eq!(response.get("token"), Some(&Value::Null));

    // Custom headers override defaults case-insensitively.
    server.state.clear_requests();
    let mut custom_headers = HashMap::new();
    custom_headers.insert("content-type".to_string(), "application/vnd.custom+json".to_string());
    custom_headers.insert("ACCEPT".to_string(), "text/custom".to_string());
    custom_headers.insert(
        "X-BrainID-Access-Token".to_string(),
        "override-token".to_string(),
    );
    custom_headers.insert("X-Custom".to_string(), "abc".to_string());
    let response = client
        .request(
            "POST",
            "/echo",
            None,
            Some(&json!({"a": 1})),
            Some(&custom_headers),
            OpenApiAuth::App,
            None,
        )
        .await
        .unwrap();
    assert_eq!(
        response.get("content_type"),
        Some(&json!("application/vnd.custom+json"))
    );
    assert_eq!(response.get("accept"), Some(&json!("text/custom")));
    assert_eq!(response.get("token"), Some(&json!("override-token")));
    assert_eq!(response.get("custom"), Some(&json!("abc")));
    let recorded = server.state.requests_for(&echo_path);
    assert_eq!(recorded.len(), 1);
    assert_eq!(
        recorded[0].headers.get("content-type").map(String::as_str),
        Some("application/vnd.custom+json")
    );
    assert_eq!(
        recorded[0].headers.get("x-brainid-access-token").map(String::as_str),
        Some("override-token")
    );

    // Absolute URL bypasses base_url.
    let absolute = format!("{}/absolute", server.base_url);
    let response = client
        .request(
            "GET",
            &absolute,
            None,
            None,
            None,
            OpenApiAuth::None,
            None,
        )
        .await
        .unwrap();
    assert_eq!(response, json!({"absolute": true}));

    // Non-JSON response returns text; JSON arrays parse.
    let text = client
        .request("GET", "/text", None, None, None, OpenApiAuth::None, None)
        .await
        .unwrap();
    assert_eq!(text, Value::String("plain text response".to_string()));
    let array = client
        .request(
            "GET",
            "/json-array",
            None,
            None,
            None,
            OpenApiAuth::None,
            None,
        )
        .await
        .unwrap();
    assert_eq!(array, json!([1, 2, 3]));

    // Non-2xx responses raise OpenApiError with status/body/code/msg.
    let error = client
        .request("GET", "/error", None, None, None, OpenApiAuth::None, None)
        .await
        .unwrap_err();
    match error {
        BrainIDError::OpenApiError(error) => {
            assert_eq!(error.status, Some(500));
            assert_eq!(error.code.as_deref(), Some("5001"));
            assert_eq!(error.msg.as_deref(), Some("boom"));
            assert!(error.body.as_deref().unwrap().contains("boom"));
        }
        other => panic!("unexpected: {other:?}"),
    }
    let error = client
        .request(
            "GET",
            "/error-text",
            None,
            None,
            None,
            OpenApiAuth::None,
            None,
        )
        .await
        .unwrap_err();
    match error {
        BrainIDError::OpenApiError(error) => {
            assert_eq!(error.status, Some(502));
            assert_eq!(error.body.as_deref(), Some("bad gateway"));
        }
        other => panic!("unexpected: {other:?}"),
    }

    // Invalid method.
    assert!(matches!(
        client
            .request(
                "BAD METHOD",
                "/echo",
                None,
                None,
                None,
                OpenApiAuth::None,
                None,
            )
            .await
            .unwrap_err(),
        BrainIDError::InvalidRequest(_)
    ));
}

#[tokio::test]
async fn generic_request_refreshes_on_401_once() {
    let server = spawn_openapi().await;
    server.state.set_token_script(vec![
        (
            200,
            json!({"access_token": "token-old", "expires_in": 3600, "code": "0"}),
        ),
        (
            200,
            json!({"access_token": "token-new", "expires_in": 3600, "code": "0"}),
        ),
    ]);
    server.state.set_secure_token("token-new");
    let client = client_for(&server);
    let secure_path = format!("{BASE_PATH}/secure");

    // Prime cache with token-old.
    assert_eq!(
        client.get_access_token(false).await.unwrap().access_token,
        "token-old"
    );
    server.state.clear_requests();
    let response = client
        .request("GET", "/secure", None, None, None, OpenApiAuth::App, None)
        .await
        .unwrap();
    assert_eq!(response.get("ok"), Some(&json!(true)));
    assert_eq!(response.get("token"), Some(&json!("token-new")));

    let secure_requests = server.state.requests_for(&secure_path);
    assert_eq!(secure_requests.len(), 2);
    assert_eq!(header_token(&secure_requests[0]), Some("token-old"));
    assert_eq!(header_token(&secure_requests[1]), Some("token-new"));
    let token_requests = server
        .state
        .requests_for(&format!("{BASE_PATH}/auth/access_token"));
    assert_eq!(token_requests.len(), 1);
    assert_eq!(
        client.get_access_token(false).await.unwrap().access_token,
        "token-new"
    );

    // Persistent 401 only retries once and then surfaces OpenApiError.
    server.state.clear_requests();
    let err = client
        .request(
            "GET",
            "/secure-401",
            None,
            None,
            None,
            OpenApiAuth::App,
            None,
        )
        .await
        .unwrap_err();
    match err {
        BrainIDError::OpenApiError(error) => {
            assert_eq!(error.status, Some(401));
            assert_eq!(error.code.as_deref(), Some("401"));
        }
        other => panic!("unexpected: {other:?}"),
    }
    assert_eq!(
        server
            .state
            .requests_for(&format!("{BASE_PATH}/secure-401"))
            .len(),
        2
    );
    assert_eq!(
        server
            .state
            .requests_for(&format!("{BASE_PATH}/auth/access_token"))
            .len(),
        1
    );

    // User-auth 401 is not refreshed.
    server.state.clear_requests();
    let err = client
        .request(
            "GET",
            "/secure-401",
            None,
            None,
            None,
            OpenApiAuth::User,
            Some("user-token"),
        )
        .await
        .unwrap_err();
    assert!(matches!(err, BrainIDError::OpenApiError(_)));
    assert_eq!(
        server
            .state
            .requests_for(&format!("{BASE_PATH}/secure-401"))
            .len(),
        1
    );
    assert!(server
        .state
        .requests_for(&format!("{BASE_PATH}/auth/access_token"))
        .is_empty());
}

#[test]
fn open_api_auth_enum_parsing() {
    assert_eq!(OpenApiAuth::parse("app"), Some(OpenApiAuth::App));
    assert_eq!(OpenApiAuth::parse("USER"), Some(OpenApiAuth::User));
    assert_eq!(OpenApiAuth::parse("none"), Some(OpenApiAuth::None));
    assert_eq!(OpenApiAuth::parse("other"), None);
    assert_eq!(OpenApiAuth::default(), OpenApiAuth::App);
}
