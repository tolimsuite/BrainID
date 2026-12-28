#![allow(dead_code)]

use std::collections::HashMap;
use std::sync::{Arc, Mutex, OnceLock};
use std::time::{SystemTime, UNIX_EPOCH};

use axum::Router;
use axum::body::Body;
use axum::extract::State;
use axum::http::{Request, StatusCode};
use axum::response::Response;
use axum::routing::{get, post};
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_oapi_sdk::{
    BrainIDAuth, BrainIDConfig, InMemoryLogoutStore, InMemoryPendingLoginStore,
    InMemorySessionStore, Session, SessionStore,
};
use rand::thread_rng;
use rsa::pkcs1v15::SigningKey;
use rsa::signature::{SignatureEncoding, Signer};
use rsa::traits::PublicKeyParts;
use rsa::{RsaPrivateKey, RsaPublicKey};
use serde_json::{Map, Value, json};
use sha2::Sha256;
use tokio::net::TcpListener;
use tokio::task::JoinHandle;

pub const APP_CODE: &str = "demo";
pub const CLIENT_ID: &str = "client-1";
pub const CLIENT_SECRET: &str = "secret-value";
pub const LOGOUT_EVENT: &str = "http://schemas.openid.net/event/backchannel-logout";

pub struct TestKey {
    private: RsaPrivateKey,
    pub kid: String,
}

impl TestKey {
    pub fn generate(kid: &str) -> Self {
        let mut rng = thread_rng();
        let private = RsaPrivateKey::new(&mut rng, 2048).expect("generate RSA test key");
        Self {
            private,
            kid: kid.to_string(),
        }
    }

    pub fn jwk(&self) -> Value {
        let public = RsaPublicKey::from(&self.private);
        let n = URL_SAFE_NO_PAD.encode(public.n().to_bytes_be());
        let e = URL_SAFE_NO_PAD.encode(public.e().to_bytes_be());
        json!({
            "kty": "RSA",
            "kid": self.kid,
            "use": "sig",
            "alg": "RS256",
            "n": n,
            "e": e,
        })
    }

    pub fn sign_jwt(&self, header: Value, claims: Value) -> String {
        let header_b64 = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&header).unwrap());
        let claims_b64 = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&claims).unwrap());
        let signing_input = format!("{header_b64}.{claims_b64}");
        let signing_key = SigningKey::<Sha256>::new(self.private.clone());
        let signature = signing_key.sign(signing_input.as_bytes());
        format!(
            "{signing_input}.{}",
            URL_SAFE_NO_PAD.encode(signature.to_bytes())
        )
    }

    pub fn sign_rs256(&self, claims: Value) -> String {
        self.sign_jwt(
            json!({"alg": "RS256", "typ": "JWT", "kid": self.kid}),
            claims,
        )
    }
}

pub fn app_key() -> &'static TestKey {
    static KEY: OnceLock<TestKey> = OnceLock::new();
    KEY.get_or_init(|| TestKey::generate("app-key-1"))
}

pub fn app_key2() -> &'static TestKey {
    static KEY: OnceLock<TestKey> = OnceLock::new();
    KEY.get_or_init(|| TestKey::generate("app-key-2"))
}

pub fn logout_key() -> &'static TestKey {
    static KEY: OnceLock<TestKey> = OnceLock::new();
    KEY.get_or_init(|| TestKey::generate("logout-key-1"))
}

pub fn logout_key2() -> &'static TestKey {
    static KEY: OnceLock<TestKey> = OnceLock::new();
    KEY.get_or_init(|| TestKey::generate("logout-key-2"))
}

pub fn now_seconds() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .expect("system clock")
        .as_secs()
}

pub fn issuer_for(base_url: &str) -> String {
    format!("{}/connect/{APP_CODE}", base_url.trim_end_matches('/'))
}

pub fn test_config(base_url: &str) -> BrainIDConfig {
    BrainIDConfig::new(
        base_url,
        APP_CODE,
        CLIENT_ID,
        CLIENT_SECRET,
        "http://localhost/app/callback",
        "http://localhost/after-logout",
    )
}

#[derive(Debug, Clone)]
pub struct RecordedRequest {
    pub method: String,
    pub path: String,
    pub query: Option<String>,
    pub headers: HashMap<String, String>,
    pub body: String,
}

fn record_request(parts: &axum::http::request::Parts, body: &[u8]) -> RecordedRequest {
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
    RecordedRequest {
        method: parts.method.as_str().to_string(),
        path: parts.uri.path().to_string(),
        query: parts.uri.query().map(str::to_string),
        headers,
        body: String::from_utf8_lossy(body).into_owned(),
    }
}

fn json_axum_response(status: u16, value: &Value) -> Response {
    let status = StatusCode::from_u16(status).unwrap_or(StatusCode::INTERNAL_SERVER_ERROR);
    Response::builder()
        .status(status)
        .header("content-type", "application/json")
        .body(Body::from(serde_json::to_vec(value).unwrap()))
        .unwrap()
}

#[derive(Clone)]
pub struct MockAuthState {
    pub token_status: Arc<Mutex<u16>>,
    pub token_body: Arc<Mutex<Value>>,
    pub token_requests: Arc<Mutex<Vec<RecordedRequest>>>,
    pub app_jwks: Arc<Mutex<Value>>,
    pub app_jwks_status: Arc<Mutex<u16>>,
    pub logout_jwks: Arc<Mutex<Value>>,
    pub logout_jwks_status: Arc<Mutex<u16>>,
    pub alt_jwks: Arc<Mutex<Value>>,
    pub jwks_calls: Arc<Mutex<Vec<String>>>,
    pub introspect_responses: Arc<Mutex<HashMap<String, Value>>>,
    pub introspect_status: Arc<Mutex<u16>>,
    pub introspect_requests: Arc<Mutex<Vec<RecordedRequest>>>,
    pub cas_status: Arc<Mutex<u16>>,
    pub cas_body: Arc<Mutex<String>>,
    pub cas_requests: Arc<Mutex<Vec<RecordedRequest>>>,
    pub metadata_status: Arc<Mutex<u16>>,
    pub metadata_body: Arc<Mutex<String>>,
    pub metadata_requests: Arc<Mutex<Vec<RecordedRequest>>>,
}

impl MockAuthState {
    pub fn new() -> Self {
        Self {
            token_status: Arc::new(Mutex::new(200)),
            token_body: Arc::new(Mutex::new(json!({}))),
            token_requests: Arc::new(Mutex::new(Vec::new())),
            app_jwks: Arc::new(Mutex::new(json!({"keys": [app_key().jwk()]}))),
            app_jwks_status: Arc::new(Mutex::new(200)),
            logout_jwks: Arc::new(Mutex::new(json!({"keys": [logout_key().jwk()]}))),
            logout_jwks_status: Arc::new(Mutex::new(200)),
            alt_jwks: Arc::new(Mutex::new(json!({"keys": [logout_key2().jwk()]}))),
            jwks_calls: Arc::new(Mutex::new(Vec::new())),
            introspect_responses: Arc::new(Mutex::new(HashMap::new())),
            introspect_status: Arc::new(Mutex::new(200)),
            introspect_requests: Arc::new(Mutex::new(Vec::new())),
            cas_status: Arc::new(Mutex::new(200)),
            cas_body: Arc::new(Mutex::new(String::new())),
            cas_requests: Arc::new(Mutex::new(Vec::new())),
            metadata_status: Arc::new(Mutex::new(200)),
            metadata_body: Arc::new(Mutex::new(String::new())),
            metadata_requests: Arc::new(Mutex::new(Vec::new())),
        }
    }

    pub fn set_token_body(&self, body: Value) {
        *self.token_body.lock().unwrap() = body;
    }

    pub fn set_token_status(&self, status: u16) {
        *self.token_status.lock().unwrap() = status;
    }

    pub fn set_app_jwks(&self, jwks: Value) {
        *self.app_jwks.lock().unwrap() = jwks;
    }

    pub fn set_logout_jwks(&self, jwks: Value) {
        *self.logout_jwks.lock().unwrap() = jwks;
    }

    pub fn set_logout_jwks_status(&self, status: u16) {
        *self.logout_jwks_status.lock().unwrap() = status;
    }

    pub fn set_app_jwks_status(&self, status: u16) {
        *self.app_jwks_status.lock().unwrap() = status;
    }

    pub fn set_alt_jwks(&self, jwks: Value) {
        *self.alt_jwks.lock().unwrap() = jwks;
    }

    pub fn set_introspection(&self, token: &str, response: Value) {
        self.introspect_responses
            .lock()
            .unwrap()
            .insert(token.to_string(), response);
    }

    pub fn set_introspect_status(&self, status: u16) {
        *self.introspect_status.lock().unwrap() = status;
    }

    pub fn set_cas_response(&self, status: u16, body: &str) {
        *self.cas_status.lock().unwrap() = status;
        *self.cas_body.lock().unwrap() = body.to_string();
    }

    pub fn cas_requests(&self) -> Vec<RecordedRequest> {
        self.cas_requests.lock().unwrap().clone()
    }

    pub fn set_metadata_response(&self, status: u16, body: &str) {
        *self.metadata_status.lock().unwrap() = status;
        *self.metadata_body.lock().unwrap() = body.to_string();
    }

    pub fn metadata_calls(&self) -> usize {
        self.metadata_requests.lock().unwrap().len()
    }

    pub fn metadata_requests(&self) -> Vec<RecordedRequest> {
        self.metadata_requests.lock().unwrap().clone()
    }

    pub fn token_requests(&self) -> Vec<RecordedRequest> {
        self.token_requests.lock().unwrap().clone()
    }

    pub fn introspect_requests(&self) -> Vec<RecordedRequest> {
        self.introspect_requests.lock().unwrap().clone()
    }

    pub fn jwks_calls(&self, path: &str) -> usize {
        self.jwks_calls
            .lock()
            .unwrap()
            .iter()
            .filter(|call| call.as_str() == path)
            .count()
    }
}

impl Default for MockAuthState {
    fn default() -> Self {
        Self::new()
    }
}

async fn token_handler(State(state): State<MockAuthState>, req: Request<Body>) -> Response {
    let (parts, body) = req.into_parts();
    let bytes = axum::body::to_bytes(body, 1024 * 1024).await.unwrap_or_default();
    let recorded = record_request(&parts, &bytes);
    state.token_requests.lock().unwrap().push(recorded);
    let status = *state.token_status.lock().unwrap();
    let body = state.token_body.lock().unwrap().clone();
    json_axum_response(status, &body)
}

async fn app_jwks_handler(State(state): State<MockAuthState>) -> Response {
    state
        .jwks_calls
        .lock()
        .unwrap()
        .push(format!("/connect/{APP_CODE}/jwks"));
    let status = *state.app_jwks_status.lock().unwrap();
    let jwks = state.app_jwks.lock().unwrap().clone();
    json_axum_response(status, &jwks)
}

async fn logout_jwks_handler(State(state): State<MockAuthState>) -> Response {
    state
        .jwks_calls
        .lock()
        .unwrap()
        .push("/connect/jwks".to_string());
    let status = *state.logout_jwks_status.lock().unwrap();
    let jwks = state.logout_jwks.lock().unwrap().clone();
    json_axum_response(status, &jwks)
}

async fn alt_jwks_handler(State(state): State<MockAuthState>) -> Response {
    state
        .jwks_calls
        .lock()
        .unwrap()
        .push("/connect/jwks-alt".to_string());
    let jwks = state.alt_jwks.lock().unwrap().clone();
    json_axum_response(200, &jwks)
}

async fn cas_handler(State(state): State<MockAuthState>, req: Request<Body>) -> Response {
    let (parts, body) = req.into_parts();
    let bytes = axum::body::to_bytes(body, 1024 * 1024).await.unwrap_or_default();
    state
        .cas_requests
        .lock()
        .unwrap()
        .push(record_request(&parts, &bytes));
    let status = *state.cas_status.lock().unwrap();
    let text = state.cas_body.lock().unwrap().clone();
    Response::builder()
        .status(StatusCode::from_u16(status).unwrap_or(StatusCode::OK))
        .header("content-type", "application/xml;charset=UTF-8")
        .body(Body::from(text))
        .unwrap()
}

async fn metadata_handler(State(state): State<MockAuthState>, req: Request<Body>) -> Response {
    let (parts, body) = req.into_parts();
    let bytes = axum::body::to_bytes(body, 1024 * 1024).await.unwrap_or_default();
    state
        .metadata_requests
        .lock()
        .unwrap()
        .push(record_request(&parts, &bytes));
    let status = *state.metadata_status.lock().unwrap();
    let text = state.metadata_body.lock().unwrap().clone();
    Response::builder()
        .status(StatusCode::from_u16(status).unwrap_or(StatusCode::OK))
        .header("content-type", "application/xml")
        .body(Body::from(text))
        .unwrap()
}

async fn introspect_handler(State(state): State<MockAuthState>, req: Request<Body>) -> Response {
    let (parts, body) = req.into_parts();
    let bytes = axum::body::to_bytes(body, 1024 * 1024).await.unwrap_or_default();
    let recorded = record_request(&parts, &bytes);
    state.introspect_requests.lock().unwrap().push(recorded);
    let status = *state.introspect_status.lock().unwrap();
    if status != 200 {
        return json_axum_response(status, &json!({"error": "server_error"}));
    }
    let form: HashMap<String, String> = url::form_urlencoded::parse(&bytes)
        .map(|(k, v)| (k.into_owned(), v.into_owned()))
        .collect();
    let token = form.get("token").cloned().unwrap_or_default();
    let response = state
        .introspect_responses
        .lock()
        .unwrap()
        .get(&token)
        .cloned()
        .unwrap_or_else(|| json!({"active": false}));
    json_axum_response(200, &response)
}

pub fn mock_auth_router(state: MockAuthState) -> Router {
    Router::new()
        .route("/connect/demo/token", post(token_handler))
        .route("/connect/demo/jwks", get(app_jwks_handler))
        .route("/connect/jwks", get(logout_jwks_handler))
        .route("/connect/jwks-alt", get(alt_jwks_handler))
        .route("/connect/demo/introspect", post(introspect_handler))
        .route(
            "/connect/demo/cas/p3/serviceValidate",
            get(cas_handler),
        )
        .route("/saml/metadata", get(metadata_handler))
        .with_state(state)
}

pub async fn spawn_router(app: Router) -> (String, JoinHandle<()>) {
    let listener = TcpListener::bind("127.0.0.1:0").await.expect("bind mock server");
    let addr = listener.local_addr().expect("local addr");
    let handle = tokio::spawn(async move {
        let _ = axum::serve(listener, app).await;
    });
    (format!("http://{addr}"), handle)
}

pub struct MockAuthServer {
    pub base_url: String,
    pub state: MockAuthState,
    handle: JoinHandle<()>,
}

impl MockAuthServer {
    pub async fn start() -> Self {
        let state = MockAuthState::new();
        let router = mock_auth_router(state.clone());
        let (base_url, handle) = spawn_router(router).await;
        Self {
            base_url,
            state,
            handle,
        }
    }

    pub fn config(&self) -> BrainIDConfig {
        test_config(&self.base_url)
    }
}

impl Drop for MockAuthServer {
    fn drop(&mut self) {
        self.handle.abort();
    }
}

pub struct TestAuth {
    pub auth: Arc<BrainIDAuth>,
    pub sessions: Arc<InMemorySessionStore>,
    pub pending: Arc<InMemoryPendingLoginStore>,
    pub logout: Arc<InMemoryLogoutStore>,
}

pub fn build_auth(config: BrainIDConfig) -> TestAuth {
    let sessions = Arc::new(InMemorySessionStore::new());
    let pending = Arc::new(InMemoryPendingLoginStore::new());
    let logout = Arc::new(InMemoryLogoutStore::new());
    let auth = Arc::new(
        BrainIDAuth::with_stores(
            config,
            sessions.clone(),
            pending.clone(),
            logout.clone(),
        )
        .expect("build BrainIDAuth"),
    );
    TestAuth {
        auth,
        sessions,
        pending,
        logout,
    }
}

pub fn mock_auth(server: &MockAuthServer) -> TestAuth {
    build_auth(server.config())
}

pub fn id_token_claims(
    base_url: &str,
    nonce: &str,
    subject: &str,
    sid: Option<&str>,
) -> Value {
    let now = now_seconds();
    let mut claims = json!({
        "iss": issuer_for(base_url),
        "aud": CLIENT_ID,
        "sub": subject,
        "exp": now + 300,
        "iat": now,
        "nonce": nonce,
    });
    if let Some(sid) = sid {
        claims["sid"] = json!(sid);
    }
    claims
}

pub fn logout_claims(
    issuer: &str,
    jti: &str,
    sub: Option<&str>,
    sid: Option<&str>,
) -> Value {
    let now = now_seconds();
    let mut claims = json!({
        "iss": issuer,
        "aud": CLIENT_ID,
        "iat": now,
        "exp": now + 120,
        "jti": jti,
        "events": {LOGOUT_EVENT: {}},
    });
    if let Some(sub) = sub {
        claims["sub"] = json!(sub);
    }
    if let Some(sid) = sid {
        claims["sid"] = json!(sid);
    }
    claims
}

pub fn sign_logout_token(key: &TestKey, claims: Value) -> String {
    key.sign_jwt(
        json!({"alg": "RS256", "typ": "logout+jwt", "kid": key.kid}),
        claims,
    )
}

pub fn bearer_claims(base_url: &str, subject: &str, sid: Option<&str>, jti: Option<&str>) -> Value {
    let now = now_seconds();
    let mut claims = json!({
        "iss": issuer_for(base_url),
        "aud": CLIENT_ID,
        "sub": subject,
        "exp": now + 300,
        "iat": now,
    });
    if let Some(sid) = sid {
        claims["sid"] = json!(sid);
    }
    if let Some(jti) = jti {
        claims["jti"] = json!(jti);
    }
    claims
}

pub async fn save_test_session(
    store: &InMemorySessionStore,
    session_id: &str,
    subject: &str,
    sid: Option<&str>,
) -> Session {
    let now = now_seconds();
    let session = Session {
        session_id: session_id.to_string(),
        subject: subject.to_string(),
        sid: sid.map(str::to_string),
        id_token: format!("id-token-{session_id}"),
        access_token: format!("access-token-{session_id}"),
        refresh_token: None,
        claims: Map::new(),
        created_at: now,
        last_accessed_at: now,
        expires_at: now + 3600,
    };
    store.save_session(session.clone()).await.unwrap();
    session
}
