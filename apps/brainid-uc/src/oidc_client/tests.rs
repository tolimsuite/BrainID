use std::collections::HashMap;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex, OnceLock};

use async_trait::async_trait;
use axum::Router;
use axum::body::{Body, Bytes};
use axum::extract::State as AxumState;
use axum::http::{HeaderMap, HeaderValue, StatusCode, header};
use axum::response::{IntoResponse, Response};
use axum::routing::{get, post};
use base64::Engine;
use base64::engine::general_purpose::{STANDARD, URL_SAFE_NO_PAD};
use brainid_protocol_oidc::logout::BACK_CHANNEL_LOGOUT_EVENT;
use brainid_protocol_oidc::validation::code_challenge_s256;
use brainid_support::crypto::{self, RsaPrivateKey, RsaPublicKey};
use brainid_support::result::ApiRestResult;
use brainid_support::security::savedredirect::{BRAINID_SECURITY_SAVED_REDIRECT, SavedRedirect};
use brainid_support::security::userdetails::UserType;
use chrono::{NaiveDateTime, Utc};
use serde_json::{Value, json};
use sqlx::postgres::PgPoolOptions;
use tower::ServiceExt;

use super::jwt::{
    JsonWebKey, JsonWebKeySet, JwtVerificationError, validate_id_token, validate_logout_token,
};
use super::*;

struct FakeUsers {
    details: Mutex<Option<UserDetails>>,
    updates: Mutex<Vec<(String, String, NaiveDateTime)>>,
    fail_find: AtomicBool,
}

impl FakeUsers {
    fn with_user(details: UserDetails) -> Arc<Self> {
        Arc::new(Self {
            details: Mutex::new(Some(details)),
            updates: Mutex::new(Vec::new()),
            fail_find: AtomicBool::new(false),
        })
    }

    fn without_user() -> Arc<Self> {
        Arc::new(Self {
            details: Mutex::new(None),
            updates: Mutex::new(Vec::new()),
            fail_find: AtomicBool::new(false),
        })
    }

    fn fail_find_details(&self) {
        self.fail_find.store(true, Ordering::SeqCst);
    }

    fn updates(&self) -> Vec<(String, String, NaiveDateTime)> {
        self.updates.lock().unwrap().clone()
    }
}

#[async_trait]
impl OidcUserDirectory for FakeUsers {
    async fn find_user_details(&self, subject: &str) -> Result<Option<UserDetails>, ApiError> {
        if self.fail_find.load(Ordering::SeqCst) {
            return Err(ApiError::Internal(Box::new(std::io::Error::other(
                "database unavailable",
            ))));
        }
        Ok(self
            .details
            .lock()
            .unwrap()
            .clone()
            .filter(|user| user.id == subject))
    }

    async fn update_auth_succeed_info(
        &self,
        user_id: &str,
        ip: &str,
        login_time: NaiveDateTime,
    ) -> Result<(), ApiError> {
        self.updates
            .lock()
            .unwrap()
            .push((user_id.to_string(), ip.to_string(), login_time));
        Ok(())
    }
}

fn active_user() -> UserDetails {
    UserDetails {
        id: "user-1".to_string(),
        username: "alice".to_string(),
        user_type: UserType::user(),
        enabled: true,
        account_non_expired: true,
        credentials_non_expired: true,
        account_non_locked: true,
        need_change_password: Some(false),
        ..UserDetails::default()
    }
}

fn test_key() -> &'static (RsaPrivateKey, RsaPublicKey) {
    static KEY: OnceLock<(RsaPrivateKey, RsaPublicKey)> = OnceLock::new();
    KEY.get_or_init(|| crypto::generate_rsa_key_pair(1024).expect("test rsa key"))
}

fn sign_jwt(private: &RsaPrivateKey, header: Value, claims: Value) -> String {
    let header = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&header).unwrap());
    let claims = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&claims).unwrap());
    let signing_input = format!("{header}.{claims}");
    let signature = crypto::rsa_sign(
        crypto::RsaSignatureDigest::Sha256,
        private,
        signing_input.as_bytes(),
    )
    .expect("signature succeeds");
    format!("{signing_input}.{}", URL_SAFE_NO_PAD.encode(signature))
}

fn jwks(public: &RsaPublicKey, kid: &str) -> JsonWebKeySet {
    JsonWebKeySet {
        keys: vec![JsonWebKey {
            kty: "RSA".to_string(),
            kid: Some(kid.to_string()),
            n: Some(URL_SAFE_NO_PAD.encode(crypto::rsa_public_key_modulus_bytes(public))),
            e: Some(URL_SAFE_NO_PAD.encode(crypto::rsa_public_key_exponent_bytes(public))),
            alg: Some("RS256".to_string()),
        }],
    }
}

#[derive(Debug, Clone)]
struct TokenRequestRecord {
    authorization: Option<String>,
    form: Vec<(String, String)>,
}

struct FakeState {
    nonce: String,
    subject: String,
    sid: Option<String>,
    error: Option<(u16, String, String)>,
    expected_code: Option<String>,
    expected_challenge: Option<String>,
    requests: Vec<TokenRequestRecord>,
    jwks_requests: usize,
    jwks_status: Option<u16>,
    jwks_override: Option<Value>,
    signing_kid: Option<String>,
}

struct FakeOidc {
    issuer: String,
    kid: String,
    private: RsaPrivateKey,
    public: RsaPublicKey,
    state: Mutex<FakeState>,
}

struct FakeOidcServer {
    base_url: String,
    shared: Arc<FakeOidc>,
    task: tokio::task::JoinHandle<()>,
}

impl Drop for FakeOidcServer {
    fn drop(&mut self) {
        self.task.abort();
    }
}

impl FakeOidcServer {
    async fn start() -> Self {
        let (private, public) = test_key().clone();
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0")
            .await
            .expect("bind fake auth");
        let base_url = format!("http://{}", listener.local_addr().unwrap());
        let shared = Arc::new(FakeOidc {
            issuer: format!("{}/connect/uc", base_url),
            kid: "test-key".to_string(),
            private,
            public,
            state: Mutex::new(FakeState {
                nonce: String::new(),
                subject: "user-1".to_string(),
                sid: Some("sid-1".to_string()),
                error: None,
                expected_code: None,
                expected_challenge: None,
                requests: Vec::new(),
                jwks_requests: 0,
                jwks_status: None,
                jwks_override: None,
                signing_kid: None,
            }),
        });
        let app = Router::new()
            .route("/connect/uc/token", post(fake_token))
            .route("/connect/uc/jwks", get(fake_jwks))
            .route("/connect/jwks", get(fake_jwks))
            .with_state(shared.clone());
        let task = tokio::spawn(async move {
            let _ = axum::serve(listener, app).await;
        });
        Self {
            base_url,
            shared,
            task,
        }
    }

    fn configure_authorization(&self, params: &HashMap<String, String>, code: &str) {
        let mut state = self.shared.state.lock().unwrap();
        state.nonce = params.get("nonce").cloned().expect("nonce").clone();
        state.expected_code = Some(code.to_string());
        state.expected_challenge = params.get("code_challenge").cloned();
    }

    fn set_error(&self, status: u16, error: &str, description: &str) {
        self.shared.state.lock().unwrap().error =
            Some((status, error.to_string(), description.to_string()));
    }

    fn set_nonce(&self, nonce: &str) {
        self.shared.state.lock().unwrap().nonce = nonce.to_string();
    }

    fn requests(&self) -> Vec<TokenRequestRecord> {
        self.shared.state.lock().unwrap().requests.clone()
    }

    fn jwks_requests(&self) -> usize {
        self.shared.state.lock().unwrap().jwks_requests
    }

    fn set_jwks_status(&self, status: u16) {
        self.shared.state.lock().unwrap().jwks_status = Some(status);
    }

    fn set_jwks_override(&self, jwks: Value) {
        self.shared.state.lock().unwrap().jwks_override = Some(jwks);
    }

    fn set_signing_kid(&self, kid: &str) {
        self.shared.state.lock().unwrap().signing_kid = Some(kid.to_string());
    }
}

async fn fake_token(
    AxumState(server): AxumState<Arc<FakeOidc>>,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    let authorization = headers
        .get(header::AUTHORIZATION)
        .and_then(|value| value.to_str().ok())
        .map(str::to_string);
    let form: Vec<(String, String)> = url::form_urlencoded::parse(&body)
        .map(|(key, value)| (key.into_owned(), value.into_owned()))
        .collect();
    let response = {
        let mut state = server.state.lock().unwrap();
        state.requests.push(TokenRequestRecord {
            authorization: authorization.clone(),
            form: form.clone(),
        });
        if let Some((status, error, description)) = state.error.clone() {
            (
                status,
                json!({ "error": error, "error_description": description }),
            )
        } else {
            let expected_basic = format!("Basic {}", STANDARD.encode("uc:secret"));
            if authorization.as_deref() != Some(expected_basic.as_str()) {
                (401, json!({ "error": "invalid_client" }))
            } else {
                let value = |name: &str| {
                    form.iter()
                        .find(|(key, _)| key == name)
                        .map(|(_, value)| value.clone())
                };
                let valid = value("grant_type").as_deref() == Some("authorization_code")
                    && value("code_verifier").is_some_and(|verifier| {
                        state
                            .expected_challenge
                            .as_deref()
                            .is_none_or(|challenge| code_challenge_s256(&verifier) == challenge)
                    })
                    && state
                        .expected_code
                        .as_deref()
                        .is_none_or(|code| value("code").as_deref() == Some(code));
                if !valid {
                    (400, json!({ "error": "invalid_grant" }))
                } else {
                    let now = Utc::now().timestamp();
                    let mut claims = json!({
                        "iss": server.issuer,
                        "sub": state.subject,
                        "aud": ["uc"],
                        "azp": "uc",
                        "iat": now,
                        "exp": now + 1800,
                        "nonce": state.nonce,
                        "jti": "id-token-jti",
                    });
                    if let Some(sid) = &state.sid {
                        claims["sid"] = json!(sid);
                    }
                    let signing_kid = state
                        .signing_kid
                        .clone()
                        .unwrap_or_else(|| server.kid.clone());
                    let id_token = sign_jwt(
                        &server.private,
                        json!({ "alg": "RS256", "kid": signing_kid }),
                        claims,
                    );
                    (
                        200,
                        json!({
                            "access_token": "access-token",
                            "token_type": "Bearer",
                            "expires_in": 600,
                            "refresh_token": "refresh-token",
                            "id_token": id_token,
                            "scope": "openid profile email phone",
                        }),
                    )
                }
            }
        }
    };
    (
        StatusCode::from_u16(response.0).unwrap(),
        axum::Json(response.1),
    )
        .into_response()
}

async fn fake_jwks(AxumState(server): AxumState<Arc<FakeOidc>>) -> Response {
    let mut state = server.state.lock().unwrap();
    state.jwks_requests += 1;
    if let Some(status) = state.jwks_status {
        return (StatusCode::from_u16(status).unwrap(), "unavailable").into_response();
    }
    if let Some(jwks) = state.jwks_override.clone() {
        return axum::Json(jwks).into_response();
    }
    axum::Json(json!({
        "keys": [{
            "kty": "RSA",
            "kid": server.kid,
            "alg": "RS256",
            "use": "sig",
            "n": URL_SAFE_NO_PAD.encode(crypto::rsa_public_key_modulus_bytes(&server.public)),
            "e": URL_SAFE_NO_PAD.encode(crypto::rsa_public_key_exponent_bytes(&server.public)),
        }]
    }))
    .into_response()
}

fn build_app(
    settings: OidcClientSettings,
    store: Arc<MemoryOidcClientStore>,
    users: Arc<FakeUsers>,
) -> Router {
    let pool = PgPoolOptions::new()
        .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
        .expect("lazy pool");
    let client = redis::Client::open("redis://127.0.0.1:1").expect("redis client");
    let redis = client
        .get_connection_manager_lazy(redis::aio::ConnectionManagerConfig::new())
        .expect("lazy redis");
    let state = AppState {
        audit: brainid_audit::runtime::AuditRuntime::from_env(pool.clone()),
        pool,
        redis,
        oidc_client: OidcClientState::new(settings, store, users),
        rabbitmq: None,
    };
    crate::router(state)
}

fn build_app_with_redis(
    settings: OidcClientSettings,
    store: Arc<MemoryOidcClientStore>,
    users: Arc<FakeUsers>,
    redis: redis::aio::ConnectionManager,
) -> Router {
    let pool = PgPoolOptions::new()
        .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
        .expect("lazy pool");
    let state = AppState {
        audit: brainid_audit::runtime::AuditRuntime::from_env(pool.clone()),
        pool,
        redis,
        oidc_client: OidcClientState::new(settings, store, users),
        rabbitmq: None,
    };
    crate::router(state)
}

fn get_request(uri: &str) -> Request {
    Request::builder()
        .method("GET")
        .uri(uri)
        .body(Body::empty())
        .unwrap()
}

fn post_request(uri: &str, form: &[(&str, &str)], accept: Option<&str>) -> Request {
    let body = url::form_urlencoded::Serializer::new(String::new())
        .extend_pairs(form)
        .finish();
    let mut builder = Request::builder()
        .method("POST")
        .uri(uri)
        .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded");
    if let Some(accept) = accept {
        builder = builder.header(header::ACCEPT, accept);
    }
    builder.body(Body::from(body)).unwrap()
}

async fn send(app: &Router, request: Request) -> Response {
    app.clone().oneshot(request).await.unwrap()
}

async fn body_bytes(response: Response) -> Vec<u8> {
    axum::body::to_bytes(response.into_body(), usize::MAX)
        .await
        .unwrap()
        .to_vec()
}

fn session_cookie_pair(response: &Response) -> String {
    response
        .headers()
        .get_all(header::SET_COOKIE)
        .iter()
        .filter_map(|value| value.to_str().ok())
        .find(|value| value.starts_with(web::SESSION_COOKIE_NAME))
        .and_then(|value| value.split(';').next())
        .expect("session cookie")
        .to_string()
}

fn cookie_session_id(cookie_pair: &str) -> String {
    let mut headers = HeaderMap::new();
    headers.insert(
        header::COOKIE,
        HeaderValue::from_str(cookie_pair).expect("cookie header"),
    );
    crate::session::cookies_session_id(&headers).expect("session id")
}

struct AuthorizationStart {
    cookie: String,
    session_id: String,
    params: HashMap<String, String>,
}

async fn begin_authorization(
    app: &Router,
    server: &FakeOidcServer,
    code: &str,
) -> AuthorizationStart {
    let response = send(app, get_request("/oauth2/authorization/uc?mode=oidc")).await;
    assert_eq!(response.status(), StatusCode::FOUND);
    let location = response
        .headers()
        .get(header::LOCATION)
        .unwrap()
        .to_str()
        .unwrap()
        .to_string();
    let cookie = session_cookie_pair(&response);
    let session_id = cookie_session_id(&cookie);
    let url = url::Url::parse(&location).unwrap();
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    server.configure_authorization(&params, code);
    AuthorizationStart {
        cookie,
        session_id,
        params,
    }
}

fn callback_request(cookie: &str, code: &str, state: &str) -> Request {
    let query = url::form_urlencoded::Serializer::new(String::new())
        .append_pair("code", code)
        .append_pair("state", state)
        .finish();
    Request::builder()
        .method("GET")
        .uri(format!("/login/oauth2/code/uc?{query}"))
        .header(header::COOKIE, cookie)
        .body(Body::empty())
        .unwrap()
}

fn callback_request_accept(cookie: &str, code: &str, state: &str, accept: &str) -> Request {
    let mut request = callback_request(cookie, code, state);
    request
        .headers_mut()
        .insert(header::ACCEPT, HeaderValue::from_str(accept).unwrap());
    request
}

fn ticket_callback_request(cookie: &str, ticket: &str, state: &str) -> Request {
    ticket_callback_request_with_provider_session_hash(cookie, ticket, state, None)
}

fn ticket_callback_request_with_provider_session_hash(
    cookie: &str,
    ticket: &str,
    state: &str,
    provider_session_hash: Option<&str>,
) -> Request {
    let mut serializer = url::form_urlencoded::Serializer::new(String::new());
    serializer.append_pair("ticket", ticket);
    serializer.append_pair("state", state);
    if let Some(provider_session_hash) = provider_session_hash {
        serializer.append_pair("provider_session_hash", provider_session_hash);
    }
    let query = serializer.finish();
    Request::builder()
        .method("GET")
        .uri(format!("/login/oauth2/code/uc?{query}"))
        .header(header::COOKIE, cookie)
        .body(Body::empty())
        .unwrap()
}

struct LoginOutcome {
    response: Response,
    session_id: String,
    cookie: String,
}

async fn complete_login(app: &Router, server: &FakeOidcServer) -> LoginOutcome {
    let start = begin_authorization(app, server, "test-code").await;
    let response = send(
        app,
        callback_request(
            &start.cookie,
            "test-code",
            start.params.get("state").unwrap(),
        ),
    )
    .await;
    let cookie = session_cookie_pair(&response);
    let session_id = cookie_session_id(&cookie);
    LoginOutcome {
        response,
        session_id,
        cookie,
    }
}

fn stored_authorization(
    store: &MemoryOidcClientStore,
    session_id: &str,
) -> StoredAuthorizationRequest {
    let session = store.saved_session(session_id).expect("stored session");
    StoredAuthorizationRequest::from_session_value(
        session
            .attributes
            .get(OIDC_AUTHORIZATION_REQUEST_ATTRIBUTE)
            .expect("authorization request attribute"),
    )
    .expect("stored authorization request")
}

fn logout_token(issuer: &str, sid: Option<&str>, subject: Option<&str>) -> String {
    let (private, _) = test_key();
    let now = Utc::now().timestamp();
    let mut events = serde_json::Map::new();
    events.insert(BACK_CHANNEL_LOGOUT_EVENT.to_string(), json!({}));
    let mut claims = json!({
        "iss": issuer,
        "aud": "uc",
        "iat": now,
        "exp": now + 120,
        "jti": "logout-jti",
        "events": Value::Object(events),
    });
    if let Some(sid) = sid {
        claims["sid"] = json!(sid);
    }
    if let Some(subject) = subject {
        claims["sub"] = json!(subject);
    }
    sign_jwt(
        private,
        json!({ "alg": "RS256", "typ": "logout+jwt", "kid": "test-key" }),
        claims,
    )
}

#[test]
fn client_secret_validation_rejects_a_blank_secret_like_the_legacy_configuration() {
    let blank =
        OidcClientSettings::new("https://auth.example.com", "https://uc.example.com", "   ");
    assert_eq!(
        validate_client_secret(&blank).unwrap_err(),
        Messages::get(
            "error.auth.client.secret_missing",
            &[UC_CLIENT_ID.to_string()]
        )
    );
    let secret = OidcClientSettings::new(
        "https://auth.example.com",
        "https://uc.example.com",
        "secret",
    );
    assert!(validate_client_secret(&secret).is_ok());
}

#[test]
fn remapped_public_port_uses_internal_auth_base_for_server_calls() {
    let settings = OidcClientSettings::new(
        "http://127.0.0.1:2090",
        "http://uc.localhost:2090",
        "secret",
    )
    .with_internal_auth_base_url("http://127.0.0.1:1990/");
    assert_eq!(
        settings.authorization_endpoint(),
        "http://127.0.0.1:2090/connect/uc/authorize"
    );
    assert_eq!(
        settings.logout_endpoint(),
        "http://127.0.0.1:2090/connect/logout"
    );
    assert_eq!(
        settings.redirect_uri(),
        "http://uc.localhost:2090/login/oauth2/code/uc"
    );
    assert_eq!(
        settings.token_endpoint(),
        "http://127.0.0.1:1990/connect/uc/token"
    );
    assert_eq!(settings.jwks_uri(), "http://127.0.0.1:1990/connect/uc/jwks");
}

#[tokio::test]
async fn authorization_request_redirects_with_state_nonce_pkce_and_session() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings.clone(), store.clone(), users);

    let start = begin_authorization(&app, &server, "test-code").await;
    assert_eq!(
        start.params.get("response_type").map(String::as_str),
        Some("code")
    );
    assert_eq!(
        start.params.get("client_id").map(String::as_str),
        Some("uc")
    );
    assert_eq!(
        start.params.get("scope").map(String::as_str),
        Some("openid profile email phone")
    );
    assert_eq!(
        start.params.get("redirect_uri").map(String::as_str),
        Some("https://uc.example.com/login/oauth2/code/uc")
    );
    assert_eq!(
        start
            .params
            .get("code_challenge_method")
            .map(String::as_str),
        Some("S256")
    );
    assert_eq!(start.params.get("state").unwrap().len(), 44);
    assert_eq!(start.params.get("nonce").unwrap().len(), 43);
    let stored = stored_authorization(&store, &start.session_id);
    assert_eq!(stored.state, *start.params.get("state").unwrap());
    assert_eq!(
        *start.params.get("nonce").unwrap(),
        code_challenge_s256(&stored.nonce)
    );
    assert_eq!(
        code_challenge_s256(&stored.code_verifier),
        *start.params.get("code_challenge").unwrap()
    );
    assert_eq!(store.session_count(), 1);
    assert!(store.index_members("alice").is_empty());

    let response = send(
        &app,
        Request::builder()
            .method("GET")
            .uri("/oauth2/authorization/uc?mode=oidc")
            .header(header::COOKIE, &start.cookie)
            .body(Body::empty())
            .unwrap(),
    )
    .await;
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(response.headers().get("x-xss-protection").unwrap(), "0");
    assert!(response.headers().get("content-security-policy").is_none());
    assert!(response.headers().get(header::VARY).is_none());
    assert!(
        response
            .headers()
            .get_all(header::SET_COOKIE)
            .iter()
            .filter_map(|value| value.to_str().ok())
            .all(|value| !value.starts_with(web::SESSION_COOKIE_NAME))
    );
    let refreshed = stored_authorization(&store, &start.session_id);
    assert_ne!(refreshed.state, stored.state);
    assert_eq!(store.session_count(), 1);
}

#[tokio::test]
async fn multiple_pending_authorizations_survive_session_rotation_across_tabs() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users);
    let first = begin_authorization(&app, &server, "code-a").await;
    let response = send(
        &app,
        Request::builder()
            .method("GET")
            .uri("/oauth2/authorization/uc?mode=oidc")
            .header(header::COOKIE, &first.cookie)
            .body(Body::empty())
            .unwrap(),
    )
    .await;
    assert_eq!(response.status(), StatusCode::FOUND);
    let second_params = url::Url::parse(
        response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap(),
    )
    .unwrap()
    .query_pairs()
    .into_owned()
    .collect::<HashMap<_, _>>();
    server.configure_authorization(&second_params, "code-b");
    let first_state = first.params.get("state").unwrap().clone();
    let second_state = second_params.get("state").unwrap().clone();
    assert_ne!(first_state, second_state);

    let response = send(
        &app,
        callback_request(&first.cookie, "code-b", &second_state),
    )
    .await;
    assert_eq!(response.status(), StatusCode::FOUND);
    let cookie = session_cookie_pair(&response);
    let new_session_id = cookie_session_id(&cookie);
    let remaining =
        pending_authorization_requests(&store.saved_session(&new_session_id).unwrap().attributes);
    assert_eq!(remaining.len(), 1);
    assert_eq!(remaining[0].state, first_state);

    server.configure_authorization(&first.params, "code-a");
    let response = send(&app, callback_request(&cookie, "code-a", &first_state)).await;
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(response.headers().get(header::LOCATION).unwrap(), "/");
}

#[tokio::test]
async fn stale_html_callback_recovers_without_whitelabel_page() {
    const ACCEPT_HTML: &str = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8";
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users);
    let start = begin_authorization(&app, &server, "test-code").await;
    let state = start.params.get("state").unwrap().clone();
    let response = send(
        &app,
        callback_request_accept(&start.cookie, "test-code", "wrong-state", ACCEPT_HTML),
    )
    .await;
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::LOCATION).unwrap(),
        "/oauth2/authorization/uc"
    );
    assert_eq!(stored_authorization(&store, &start.session_id).state, state);
    assert!(server.requests().is_empty());

    let response = send(&app, callback_request(&start.cookie, "test-code", &state)).await;
    assert_eq!(response.status(), StatusCode::FOUND);
    let cookie = session_cookie_pair(&response);
    let response = send(
        &app,
        callback_request_accept(&cookie, "test-code", &state, ACCEPT_HTML),
    )
    .await;
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(response.headers().get(header::LOCATION).unwrap(), "/");

    let response = send(
        &app,
        callback_request_accept("", "test-code", "stale-state", ACCEPT_HTML),
    )
    .await;
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    let body = String::from_utf8(body_bytes(response).await).unwrap();
    assert!(body.contains("href=\"/oauth2/authorization/uc\""));
    assert!(!body.contains("Whitelabel Error Page"));
}

#[tokio::test]
async fn callback_exchanges_code_verifies_id_token_and_creates_uc_session() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings.clone(), store.clone(), users.clone());
    let start = begin_authorization(&app, &server, "test-code").await;
    let stored = stored_authorization(&store, &start.session_id);
    let old_session_id = start.session_id.clone();

    let response = send(
        &app,
        callback_request(
            &start.cookie,
            "test-code",
            start.params.get("state").unwrap(),
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(response.headers().get(header::LOCATION).unwrap(), "/");
    let csrf_cookies: Vec<&str> = response
        .headers()
        .get_all(header::SET_COOKIE)
        .iter()
        .filter_map(|value| value.to_str().ok())
        .filter(|value| value.starts_with(web::CSRF_COOKIE_NAME))
        .collect();
    assert!(csrf_cookies.iter().any(|value| value.contains("1970")));
    assert!(csrf_cookies.iter().any(|value| !value.contains("1970")));
    let cookie = session_cookie_pair(&response);
    let new_session_id = cookie_session_id(&cookie);
    assert_ne!(new_session_id, old_session_id);
    assert!(store.saved_session(&old_session_id).is_none());
    let session = store.saved_session(&new_session_id).expect("new session");
    let parsed = crate::session::session_view(&session).expect("session view");
    let crate::session::ParsedAuthentication::User(view) = parsed else {
        panic!("expected authenticated user");
    };
    assert_eq!(view.id, "user-1");
    assert_eq!(view.username, "alice");
    assert_eq!(view.authentication_provider.as_deref(), Some("oidc"));
    assert_eq!(view.need_change_password, Some(false));
    let id_token = session
        .attributes
        .get(OIDC_ID_TOKEN_ATTRIBUTE)
        .and_then(Value::as_str)
        .expect("stored id token");
    assert_eq!(id_token.split('.').count(), 3);
    assert!(
        !session
            .attributes
            .contains_key(BRAINID_SECURITY_SAVED_REDIRECT)
    );
    assert_eq!(store.index_members("alice"), vec![new_session_id.clone()]);
    let registry = store
        .registry_entry(&new_session_id)
        .expect("registry entry");
    assert_eq!(registry.subject.as_deref(), Some("user-1"));
    assert_eq!(
        registry.issuer.as_deref(),
        Some(format!("{}/connect/uc", server.base_url).as_str())
    );
    assert_eq!(registry.audience, Some(vec!["uc".to_string()]));
    assert_eq!(registry.provider_session_id.as_deref(), Some("sid-1"));
    let updates = users.updates();
    assert_eq!(updates.len(), 1);
    assert_eq!(updates[0].0, "user-1");

    let requests = server.requests();
    assert_eq!(requests.len(), 1);
    let request = &requests[0];
    let decoded = STANDARD
        .decode(
            request
                .authorization
                .as_deref()
                .unwrap()
                .strip_prefix("Basic ")
                .unwrap(),
        )
        .unwrap();
    assert_eq!(String::from_utf8(decoded).unwrap(), "uc:secret");
    let form: HashMap<_, _> = request.form.iter().cloned().collect();
    assert_eq!(
        form.get("grant_type").map(String::as_str),
        Some("authorization_code")
    );
    assert_eq!(form.get("code").map(String::as_str), Some("test-code"));
    assert_eq!(
        form.get("redirect_uri").map(String::as_str),
        Some("https://uc.example.com/login/oauth2/code/uc")
    );
    assert_eq!(
        form.get("code_verifier").map(String::as_str),
        Some(stored.code_verifier.as_str())
    );
}

#[tokio::test]
async fn callback_resumes_saved_get_redirect_and_removes_it_from_new_session() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users);
    let start = begin_authorization(&app, &server, "test-code").await;
    let session = store.saved_session(&start.session_id).unwrap();
    let mut attributes = session.attributes.clone();
    attributes.insert(
        BRAINID_SECURITY_SAVED_REDIRECT.to_string(),
        serde_json::to_value(SavedRedirect {
            action: Some("/apps".to_string()),
            raw_query: Some("tab=two".to_string()),
            method: "GET".to_string(),
            parameters: Vec::new(),
        })
        .unwrap(),
    );
    store
        .save_session(
            &start.session_id,
            &SessionToSave {
                creation_time: session.creation_time,
                last_accessed_time: Utc::now(),
                max_inactive_interval_seconds: session.max_inactive_interval_seconds,
                attributes: &attributes,
                principal_username: None,
            },
        )
        .await
        .unwrap();
    let response = send(
        &app,
        callback_request(
            &start.cookie,
            "test-code",
            start.params.get("state").unwrap(),
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(
        response.headers().get(header::LOCATION).unwrap(),
        "/apps?tab=two"
    );
    let cookie = session_cookie_pair(&response);
    let new_session_id = cookie_session_id(&cookie);
    let saved = store.saved_session(&new_session_id).unwrap();
    assert!(
        !saved
            .attributes
            .contains_key(BRAINID_SECURITY_SAVED_REDIRECT)
    );
    assert!(saved.attributes.contains_key("BRAINID_SECURITY_CONTEXT"));
}

#[tokio::test]
async fn callback_resumes_saved_post_redirect_with_matching_csrf_token() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users);
    let start = begin_authorization(&app, &server, "test-code").await;
    let session = store.saved_session(&start.session_id).unwrap();
    let mut attributes = session.attributes.clone();
    attributes.insert(
        BRAINID_SECURITY_SAVED_REDIRECT.to_string(),
        serde_json::to_value(SavedRedirect {
            action: Some("/connect/app-comment/saml/sso".to_string()),
            raw_query: None,
            method: "POST".to_string(),
            parameters: vec![
                brainid_support::security::savedredirect::Parameter::new("SAMLRequest", "abc+def"),
                brainid_support::security::savedredirect::Parameter::new("RelayState", "relay-1"),
            ],
        })
        .unwrap(),
    );
    store
        .save_session(
            &start.session_id,
            &SessionToSave {
                creation_time: session.creation_time,
                last_accessed_time: Utc::now(),
                max_inactive_interval_seconds: session.max_inactive_interval_seconds,
                attributes: &attributes,
                principal_username: None,
            },
        )
        .await
        .unwrap();
    let response = send(
        &app,
        callback_request(
            &start.cookie,
            "test-code",
            start.params.get("state").unwrap(),
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::OK);
    let csrf_cookie = response
        .headers()
        .get_all(header::SET_COOKIE)
        .iter()
        .filter_map(|value| value.to_str().ok())
        .filter_map(|value| value.strip_prefix(&format!("{}=", web::CSRF_COOKIE_NAME)))
        .filter(|value| !value.starts_with(";"))
        .find_map(|value| value.split(';').next())
        .expect("rotated csrf cookie")
        .to_string();
    assert!(!csrf_cookie.is_empty());
    let html = String::from_utf8(body_bytes(response).await).unwrap();
    assert!(html.contains("method=\"post\""));
    assert!(html.contains("name=\"SAMLRequest\""));
    let marker = "name=\"_csrf\" value=\"";
    let start = html.find(marker).expect("csrf field") + marker.len();
    let token = &html[start..start + html[start..].find('"').unwrap()];
    let bytes = URL_SAFE_NO_PAD.decode(token).expect("csrf token encoding");
    let (random, masked) = bytes.split_at(csrf_cookie.len());
    let decoded: Vec<u8> = random
        .iter()
        .zip(masked)
        .map(|(left, right)| left ^ right)
        .collect();
    assert_eq!(decoded, csrf_cookie.as_bytes());
}

#[tokio::test]
async fn callback_rejects_invalid_or_missing_state_before_exchanging_code() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users);
    let start = begin_authorization(&app, &server, "test-code").await;
    let response = send(
        &app,
        callback_request(&start.cookie, "test-code", "wrong-state"),
    )
    .await;
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    let body: Value = serde_json::from_slice(&body_bytes(response).await).unwrap();
    assert_eq!(body["status"], json!(401));
    assert_eq!(body["error"], json!("Unauthorized"));
    assert!(body.get("message").is_none());
    assert_eq!(body["path"], json!("/login/oauth2/code/uc"));
    assert!(body.get("success").is_none());
    assert!(body.get("requestId").is_none());
    assert!(body["timestamp"].is_string());
    assert!(server.requests().is_empty());
    assert_eq!(store.session_count(), 1);

    let response = send(
        &app,
        callback_request("", "test-code", start.params.get("state").unwrap()),
    )
    .await;
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    assert!(server.requests().is_empty());
}

#[tokio::test]
async fn callback_maps_token_endpoint_errors_and_bad_nonce_to_login_failure() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users.clone());
    let start = begin_authorization(&app, &server, "test-code").await;
    server.set_error(400, "invalid_grant", "expired");
    let response = send(
        &app,
        callback_request(
            &start.cookie,
            "test-code",
            start.params.get("state").unwrap(),
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    assert_eq!(server.requests().len(), 1);
    assert!(users.updates().is_empty());

    let server2 = FakeOidcServer::start().await;
    let store2 = Arc::new(MemoryOidcClientStore::new());
    let users2 = FakeUsers::with_user(active_user());
    let settings2 = OidcClientSettings::new(&server2.base_url, "https://uc.example.com", "secret");
    let app2 = build_app(settings2, store2.clone(), users2.clone());
    let start2 = begin_authorization(&app2, &server2, "test-code").await;
    server2.set_nonce("tampered-nonce");
    let response = send(
        &app2,
        callback_request(
            &start2.cookie,
            "test-code",
            start2.params.get("state").unwrap(),
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    assert!(users2.updates().is_empty());
    assert!(store2.registry_entry(&start2.session_id).is_none());
}

async fn assert_boot_error_dispatch(response: Response, status: StatusCode) -> Value {
    assert_eq!(response.status(), status);
    assert_eq!(
        response.headers().get(header::CONTENT_TYPE).unwrap(),
        "application/json"
    );
    let body: Value = serde_json::from_slice(&body_bytes(response).await).unwrap();
    assert_eq!(body.as_object().unwrap().len(), 4);
    assert_eq!(body["status"], json!(status.as_u16()));
    assert_eq!(body["path"], json!(OIDC_CALLBACK_PATH));
    assert_eq!(body["error"], json!(status.canonical_reason().unwrap()));
    assert!(body["timestamp"].is_string());
    assert!(body.get("message").is_none());
    assert!(body.get("success").is_none());
    assert!(body.get("requestId").is_none());
    body
}

#[tokio::test]
async fn callback_token_transport_failure_uses_the_login_failure_dispatch() {
    let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
    let dead_port = listener.local_addr().unwrap().port();
    drop(listener);
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(
        format!("http://127.0.0.1:{dead_port}"),
        "https://uc.example.com",
        "secret",
    );
    let app = build_app(settings, store.clone(), users.clone());
    let start = begin_authorization(&app, &server, "test-code").await;
    let response = send(
        &app,
        callback_request(
            &start.cookie,
            "test-code",
            start.params.get("state").unwrap(),
        ),
    )
    .await;
    assert_boot_error_dispatch(response, StatusCode::UNAUTHORIZED).await;
    assert!(users.updates().is_empty());
    assert!(store.registry_entry(&start.session_id).is_none());
}

#[tokio::test]
async fn callback_jwks_failure_uses_the_login_failure_dispatch() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users.clone());
    let start = begin_authorization(&app, &server, "test-code").await;
    server.set_jwks_status(500);
    let response = send(
        &app,
        callback_request(
            &start.cookie,
            "test-code",
            start.params.get("state").unwrap(),
        ),
    )
    .await;
    assert_boot_error_dispatch(response, StatusCode::UNAUTHORIZED).await;
    assert_eq!(server.requests().len(), 1);
    assert_eq!(server.jwks_requests(), 1);
    assert!(users.updates().is_empty());
    assert!(store.registry_entry(&start.session_id).is_none());
}

#[tokio::test]
async fn callback_database_failure_uses_the_server_error_dispatch() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    users.fail_find_details();
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users.clone());
    let start = begin_authorization(&app, &server, "test-code").await;
    let response = send(
        &app,
        callback_request(
            &start.cookie,
            "test-code",
            start.params.get("state").unwrap(),
        ),
    )
    .await;
    assert_boot_error_dispatch(response, StatusCode::INTERNAL_SERVER_ERROR).await;
    assert_eq!(server.requests().len(), 1);
    assert_eq!(server.jwks_requests(), 1);
    assert!(users.updates().is_empty());
}

#[tokio::test]
async fn callback_redirects_to_auth_logout_when_uc_user_is_missing_or_inactive() {
    let server = FakeOidcServer::start().await;
    for users in [
        FakeUsers::without_user(),
        FakeUsers::with_user(UserDetails {
            enabled: false,
            ..active_user()
        }),
    ] {
        let store = Arc::new(MemoryOidcClientStore::new());
        let settings =
            OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
        let app = build_app(settings, store.clone(), users.clone());
        let start = begin_authorization(&app, &server, "test-code").await;
        let response = send(
            &app,
            callback_request(
                &start.cookie,
                "test-code",
                start.params.get("state").unwrap(),
            ),
        )
        .await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap();
        assert!(location.starts_with(&format!("{}/connect/logout?", server.base_url)));
        let url = url::Url::parse(location).unwrap();
        let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
        assert_eq!(params.get("client_id").map(String::as_str), Some("uc"));
        assert_eq!(
            params.get("post_logout_redirect_uri").map(String::as_str),
            Some("https://uc.example.com/403")
        );
        assert!(
            params
                .get("id_token_hint")
                .is_some_and(|value| !value.is_empty())
        );
        assert_eq!(store.session_count(), 0);
        assert!(users.updates().is_empty());
    }
}

#[tokio::test]
async fn logout_returns_rp_initiated_url_and_invalidates_local_session() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users);
    let login = complete_login(&app, &server).await;
    assert_eq!(login.response.status(), StatusCode::FOUND);
    let id_token = store
        .saved_session(&login.session_id)
        .unwrap()
        .attributes
        .get(OIDC_ID_TOKEN_ATTRIBUTE)
        .and_then(Value::as_str)
        .unwrap()
        .to_string();
    let response = send(
        &app,
        Request::builder()
            .method("POST")
            .uri(format!("{}/logout", brainid_support::constant::V1_API_PATH))
            .header(
                header::COOKIE,
                format!("{}; __Host-Csrf-Cookie-9gw1t3s3=unit-token", login.cookie),
            )
            .header("brainid-csrf", "unit-token")
            .header(header::ACCEPT, "application/json")
            .body(Body::empty())
            .unwrap(),
    )
    .await;
    assert_eq!(response.status(), StatusCode::OK);
    let session_set = response
        .headers()
        .get_all(header::SET_COOKIE)
        .iter()
        .filter_map(|value| value.to_str().ok())
        .find(|value| value.starts_with(web::SESSION_COOKIE_NAME))
        .expect("anonymous session cookie");
    assert!(!session_set.contains("Max-Age=0"));
    let anonymous_session_id = session_set
        .split(';')
        .next()
        .and_then(|pair| pair.split_once('='))
        .and_then(|(_, value)| web::parse_session_cookie(value))
        .expect("anonymous UC session slot");
    assert_ne!(anonymous_session_id, login.session_id);
    assert!(store.saved_session(&anonymous_session_id).is_some());
    let body: Value = serde_json::from_slice(&body_bytes(response).await).unwrap();
    let logout_url = body["result"]["logoutUrl"].as_str().unwrap();
    let url = url::Url::parse(logout_url).unwrap();
    assert_eq!(url.path(), "/connect/logout");
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert_eq!(
        params.get("id_token_hint").map(String::as_str),
        Some(id_token.as_str())
    );
    assert_eq!(params.get("client_id").map(String::as_str), Some("uc"));
    assert_eq!(
        params.get("post_logout_redirect_uri").map(String::as_str),
        Some("https://uc.example.com/")
    );
    assert!(store.saved_session(&login.session_id).is_none());
    assert!(store.registry_entry(&login.session_id).is_none());
    assert!(store.index_members("alice").is_empty());
    let response = send(
        &app,
        Request::builder()
            .method("POST")
            .uri(format!("{}/logout", brainid_support::constant::V1_API_PATH))
            .header(header::COOKIE, "__Host-Csrf-Cookie-9gw1t3s3=unit-token")
            .header("brainid-csrf", "unit-token")
            .header(header::ACCEPT, "application/json")
            .body(Body::empty())
            .unwrap(),
    )
    .await;
    assert_eq!(response.status(), StatusCode::OK);
    let body: Value = serde_json::from_slice(&body_bytes(response).await).unwrap();
    assert!(body["result"].get("logoutUrl").is_none());

    let login = complete_login(&app, &server).await;
    let response = send(
        &app,
        Request::builder()
            .method("POST")
            .uri(format!("{}/logout", brainid_support::constant::V1_API_PATH))
            .header(
                header::COOKIE,
                format!("{}; __Host-Csrf-Cookie-9gw1t3s3=unit-token", login.cookie),
            )
            .header("brainid-csrf", "unit-token")
            .header(header::ACCEPT, "text/html")
            .body(Body::empty())
            .unwrap(),
    )
    .await;
    assert_eq!(response.status(), StatusCode::FOUND);
    let location = response
        .headers()
        .get(header::LOCATION)
        .unwrap()
        .to_str()
        .unwrap();
    assert!(location.starts_with(&format!("{}/connect/logout?", server.base_url)));
}

#[tokio::test]
async fn back_channel_logout_invalidates_matching_uc_session_and_registry() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users);
    let login = complete_login(&app, &server).await;
    assert_eq!(login.response.status(), StatusCode::FOUND);
    let token = logout_token(
        &format!("{}/connect/uc", server.base_url),
        Some("sid-1"),
        Some("user-1"),
    );
    let response = send(
        &app,
        post_request(
            "/logout/connect/back-channel/uc",
            &[("logout_token", &token)],
            None,
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::OK);
    assert!(store.saved_session(&login.session_id).is_none());
    assert!(store.registry_entry(&login.session_id).is_none());
    assert!(store.index_members("alice").is_empty());

    let login = complete_login(&app, &server).await;
    let token = logout_token(
        &format!("{}/connect/uc", server.base_url),
        None,
        Some("user-1"),
    );
    let response = send(
        &app,
        post_request(
            "/logout/connect/back-channel/uc",
            &[("logout_token", &token)],
            None,
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::OK);
    assert!(store.saved_session(&login.session_id).is_none());

    let login = complete_login(&app, &server).await;
    let token = logout_token("https://other-issuer.example.com", Some("sid-1"), None);
    let response = send(
        &app,
        post_request(
            "/logout/connect/back-channel/uc",
            &[("logout_token", &token)],
            None,
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    let body: Value = serde_json::from_slice(&body_bytes(response).await).unwrap();
    assert_eq!(body["error"], json!("invalid_request"));
    assert!(body["error_description"].is_string());
    assert_eq!(
        body["error_uri"],
        json!("https://openid.net/specs/openid-connect-backchannel-1_0.html#Validation")
    );
    assert!(store.saved_session(&login.session_id).is_some());

    let response = send(
        &app,
        post_request("/logout/connect/back-channel/uc", &[], None),
    )
    .await;
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    let body: Value = serde_json::from_slice(&body_bytes(response).await).unwrap();
    assert_eq!(body["error"], json!("invalid_request"));
    assert!(body.get("error_description").is_none());
    assert!(body.get("error_uri").is_none());
}

#[tokio::test]
async fn back_channel_logout_accepts_application_jwt_body() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users);
    let login = complete_login(&app, &server).await;
    assert_eq!(login.response.status(), StatusCode::FOUND);
    let token = logout_token(
        &format!("{}/connect/uc", server.base_url),
        Some("sid-1"),
        Some("user-1"),
    );
    let request = Request::builder()
        .method("POST")
        .uri("/logout/connect/back-channel/uc")
        .header(header::CONTENT_TYPE, "application/jwt")
        .body(Body::from(token))
        .unwrap();
    let response = send(&app, request).await;
    assert_eq!(response.status(), StatusCode::OK);
    assert!(store.saved_session(&login.session_id).is_none());
    assert!(store.registry_entry(&login.session_id).is_none());
    assert!(store.index_members("alice").is_empty());
}

#[tokio::test]
async fn jwks_is_fetched_once_and_cached_between_logins() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store, users);
    let first = complete_login(&app, &server).await;
    assert_eq!(first.response.status(), StatusCode::FOUND);
    assert_eq!(server.jwks_requests(), 1);
    let second = complete_login(&app, &server).await;
    assert_eq!(second.response.status(), StatusCode::FOUND);
    assert_eq!(server.jwks_requests(), 1);
}

#[tokio::test]
async fn jwks_refresh_reloads_the_key_set_after_a_cache_hit() {
    let server = FakeOidcServer::start().await;
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let http = OidcHttpClient::new();
    let first = http.fetch_jwks(&settings).await.unwrap();
    let cached = http.fetch_jwks(&settings).await.unwrap();
    assert_eq!(server.jwks_requests(), 1);
    assert_eq!(first.keys[0].kid, cached.keys[0].kid);
    let refreshed = http.refresh_jwks(&settings).await.unwrap().unwrap();
    assert_eq!(server.jwks_requests(), 2);
    assert_eq!(refreshed.keys[0].kid.as_deref(), Some("test-key"));
}

fn tampered_logout_token(issuer: &str, sid: Option<&str>, subject: Option<&str>) -> String {
    let token = logout_token(issuer, sid, subject);
    let (signing_input, signature) = token.rsplit_once('.').expect("jwt signature");
    let replacement = if signature.ends_with('A') { 'B' } else { 'A' };
    format!(
        "{signing_input}.{}{}",
        &signature[..signature.len() - 1],
        replacement
    )
}

#[tokio::test]
async fn backchannel_refresh_is_cooldown_limited_and_does_not_pollute_login_jwks() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users);
    let login = complete_login(&app, &server).await;
    assert_eq!(login.response.status(), StatusCode::FOUND);
    assert_eq!(server.jwks_requests(), 1);
    let (_, other_public) = crypto::generate_rsa_key_pair(1024).expect("other test rsa key");
    server.set_jwks_override(json!({
        "keys": [{
            "kty": "RSA",
            "kid": "other-key",
            "alg": "RS256",
            "n": URL_SAFE_NO_PAD.encode(crypto::rsa_public_key_modulus_bytes(&other_public)),
            "e": URL_SAFE_NO_PAD.encode(crypto::rsa_public_key_exponent_bytes(&other_public)),
        }]
    }));
    let invalid = tampered_logout_token(
        &format!("{}/connect/uc", server.base_url),
        Some("sid-1"),
        Some("user-1"),
    );
    let first = send(
        &app,
        post_request(
            "/logout/connect/back-channel/uc",
            &[("logout_token", &invalid)],
            None,
        ),
    )
    .await;
    assert_eq!(first.status(), StatusCode::BAD_REQUEST);
    assert_eq!(server.jwks_requests(), 3);
    assert!(store.saved_session(&login.session_id).is_some());
    let second = send(
        &app,
        post_request(
            "/logout/connect/back-channel/uc",
            &[("logout_token", &invalid)],
            None,
        ),
    )
    .await;
    assert_eq!(second.status(), StatusCode::BAD_REQUEST);
    assert_eq!(server.jwks_requests(), 3);
    assert!(store.saved_session(&login.session_id).is_some());
    let next_login = complete_login(&app, &server).await;
    assert_eq!(next_login.response.status(), StatusCode::FOUND);
    assert_eq!(server.jwks_requests(), 3);
}

#[tokio::test]
async fn jwks_cache_refetches_only_after_the_five_minute_lifetime() {
    let server = FakeOidcServer::start().await;
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let http = OidcHttpClient::new();
    http.fetch_jwks(&settings).await.unwrap();
    http.expire_jwks_cache();
    http.fetch_jwks(&settings).await.unwrap();
    assert_eq!(server.jwks_requests(), 2);
}

#[tokio::test]
async fn callback_does_not_refetch_jwks_for_unknown_keys_within_the_cache_lifetime() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(&server.base_url, "https://uc.example.com", "secret");
    let app = build_app(settings, store.clone(), users);
    let first = complete_login(&app, &server).await;
    assert_eq!(first.response.status(), StatusCode::FOUND);
    assert_eq!(server.jwks_requests(), 1);
    server.set_signing_kid("rotated-unknown-kid");
    let start = begin_authorization(&app, &server, "test-code").await;
    let response = send(
        &app,
        callback_request(
            &start.cookie,
            "test-code",
            start.params.get("state").unwrap(),
        ),
    )
    .await;
    assert_boot_error_dispatch(response, StatusCode::UNAUTHORIZED).await;
    assert_eq!(server.jwks_requests(), 1);
    assert!(store.registry_entry(&start.session_id).is_none());
}

#[test]
fn builds_geo_location_and_user_agent_details() {
    let geo = build_geo_location_json("127.0.0.1");
    assert_eq!(geo["ip"], "127.0.0.1");
    assert_eq!(geo["countryName"], "0");
    assert_eq!(geo["provinceName"], "0");
    assert_eq!(geo["cityName"], "内网IP");
    assert_eq!(geo["provinceCode"], Value::Null);
    assert_eq!(geo["provider"]["provider"], "default");
    assert_eq!(geo["provider"]["name"], "ip2region");

    let chrome = build_user_agent_json(Some(
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
    ));
    assert_eq!(chrome["browser"], "Chrome");
    assert_eq!(chrome["browserType"], "Browser");
    assert_eq!(chrome["browserMajorVersion"], "131");
    assert_eq!(chrome["platform"], "macOS");
    assert_eq!(chrome["platformVersion"], "10.15");
    assert_eq!(chrome["deviceType"], "Desktop");
    assert_eq!(chrome["renderingEngineMaker"], Value::Null);

    let firefox = build_user_agent_json(Some(
        "Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0",
    ));
    assert_eq!(firefox["browser"], "Firefox");
    assert_eq!(firefox["browserMajorVersion"], "133");
    assert_eq!(firefox["platform"], "Linux");

    let node = build_user_agent_json(Some("node"));
    assert_eq!(node["browser"], "Default Browser");
    assert_eq!(node["browserType"], "Default Browser");
    let missing = build_user_agent_json(None);
    assert_eq!(missing["browser"], "Unknown");
    assert_eq!(missing["platform"], "Unknown");
}

#[test]
fn user_agent_heuristic_matches_browscap_for_common_browsers() {
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0",
    ));
    assert_eq!(ua["browser"], "Edge");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "131");
    assert_eq!(ua["deviceType"], "Desktop");
    assert_eq!(ua["platform"], "Win10");
    assert_eq!(ua["platformVersion"], "10.0");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_6) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15",
    ));
    assert_eq!(ua["browser"], "Safari");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "0");
    assert_eq!(ua["deviceType"], "Desktop");
    assert_eq!(ua["platform"], "MacOSX");
    assert_eq!(ua["platformVersion"], "10");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1",
    ));
    assert_eq!(ua["browser"], "Safari");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "0");
    assert_eq!(ua["deviceType"], "Mobile Phone");
    assert_eq!(ua["platform"], "iOS");
    assert_eq!(ua["platformVersion"], "Unknown");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (iPad; CPU OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1",
    ));
    assert_eq!(ua["browser"], "Safari");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "0");
    assert_eq!(ua["deviceType"], "Tablet");
    assert_eq!(ua["platform"], "iOS");
    assert_eq!(ua["platformVersion"], "Unknown");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
    ));
    assert_eq!(ua["browser"], "Chrome");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "131");
    assert_eq!(ua["deviceType"], "Mobile Phone");
    assert_eq!(ua["platform"], "Android");
    assert_eq!(ua["platformVersion"], "Unknown");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (Linux; Android 14; SM-X710) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
    ));
    assert_eq!(ua["browser"], "Chrome");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "131");
    assert_eq!(ua["deviceType"], "Tablet");
    assert_eq!(ua["platform"], "Android");
    assert_eq!(ua["platformVersion"], "Unknown");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (X11; CrOS x86_64 14541.0.0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
    ));
    assert_eq!(ua["browser"], "Chrome");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "131");
    assert_eq!(ua["deviceType"], "Desktop");
    assert_eq!(ua["platform"], "ChromeOS");
    assert_eq!(ua["platformVersion"], "Unknown");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (Windows NT 6.1; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0",
    ));
    assert_eq!(ua["browser"], "Firefox");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "133");
    assert_eq!(ua["deviceType"], "Desktop");
    assert_eq!(ua["platform"], "Win7");
    assert_eq!(ua["platformVersion"], "6.1");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (X11; Ubuntu; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0",
    ));
    assert_eq!(ua["browser"], "Firefox");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "133");
    assert_eq!(ua["deviceType"], "Desktop");
    assert_eq!(ua["platform"], "Ubuntu");
    assert_eq!(ua["platformVersion"], "Unknown");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 OPR/114.0.0.0",
    ));
    assert_eq!(ua["browser"], "Opera");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "114");
    assert_eq!(ua["deviceType"], "Desktop");
    assert_eq!(ua["platform"], "Win10");
    assert_eq!(ua["platformVersion"], "10.0");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 YaBrowser/24.10.0.0 Safari/537.36",
    ));
    assert_eq!(ua["browser"], "Yandex Browser");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "0");
    assert_eq!(ua["deviceType"], "Desktop");
    assert_eq!(ua["platform"], "Win10");
    assert_eq!(ua["platformVersion"], "10.0");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) CriOS/131.0.6778.108 Mobile/15E148 Safari/604.1",
    ));
    assert_eq!(ua["browser"], "Chrome");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "131");
    assert_eq!(ua["deviceType"], "Mobile Phone");
    assert_eq!(ua["platform"], "iOS");
    assert_eq!(ua["platformVersion"], "Unknown");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) FxiOS/133.0 Mobile/15E148 Safari/605.1.15",
    ));
    assert_eq!(ua["browser"], "Firefox for iOS");
    assert_eq!(ua["browserType"], "Browser");
    assert_eq!(ua["browserMajorVersion"], "133");
    assert_eq!(ua["deviceType"], "Mobile Phone");
    assert_eq!(ua["platform"], "iOS");
    assert_eq!(ua["platformVersion"], "Unknown");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)",
    ));
    assert_eq!(ua["browser"], "Google Bot");
    assert_eq!(ua["browserType"], "Bot");
    assert_eq!(ua["browserMajorVersion"], "2");
    assert_eq!(ua["deviceType"], "Unknown");
    assert_eq!(ua["platform"], "Unknown");
    assert_eq!(ua["platformVersion"], "Unknown");
    let ua = build_user_agent_json(Some(
        "Mozilla/5.0 (compatible; bingbot/2.0; +http://www.bing.com/bingbot.htm)",
    ));
    assert_eq!(ua["browser"], "BingBot");
    assert_eq!(ua["browserType"], "Bot");
    assert_eq!(ua["browserMajorVersion"], "2");
    assert_eq!(ua["deviceType"], "Unknown");
    assert_eq!(ua["platform"], "Unknown");
    assert_eq!(ua["platformVersion"], "Unknown");
}

#[test]
fn id_token_validation_checks_signature_claims_nonce_and_expiry() {
    let (private, public) = test_key();
    let jwks = jwks(public, "test-key");
    let now = Utc::now();
    let claims = json!({
        "iss": "https://auth.example.com",
        "sub": "user-1",
        "aud": ["uc"],
        "azp": "uc",
        "iat": now.timestamp(),
        "exp": (now + chrono::Duration::minutes(30)).timestamp(),
        "nonce": "nonce-1",
        "sid": "sid-1",
    });
    let token = sign_jwt(
        private,
        json!({ "alg": "RS256", "kid": "test-key" }),
        claims.clone(),
    );
    let validated = validate_id_token(
        &token,
        &jwks,
        "https://auth.example.com",
        "uc",
        "nonce-1",
        now,
    )
    .unwrap();
    assert_eq!(validated.subject, "user-1");
    assert_eq!(validated.issuer, "https://auth.example.com");
    assert_eq!(validated.audiences, vec!["uc"]);
    assert_eq!(validated.session_id.as_deref(), Some("sid-1"));

    assert_eq!(
        validate_id_token(
            &token,
            &jwks,
            "https://auth.example.com",
            "uc",
            "other-nonce",
            now
        )
        .unwrap_err(),
        JwtVerificationError::Nonce
    );
    assert_eq!(
        validate_id_token(
            &token,
            &jwks,
            "https://other.example.com",
            "uc",
            "nonce-1",
            now
        )
        .unwrap_err(),
        JwtVerificationError::Issuer
    );
    assert_eq!(
        validate_id_token(
            &token,
            &jwks,
            "https://auth.example.com",
            "mgt",
            "nonce-1",
            now
        )
        .unwrap_err(),
        JwtVerificationError::Audience
    );
    let expired = sign_jwt(
        private,
        json!({ "alg": "RS256", "kid": "test-key" }),
        json!({
            "iss": "https://auth.example.com",
            "sub": "user-1",
            "aud": "uc",
            "iat": (now - chrono::Duration::hours(2)).timestamp(),
            "exp": (now - chrono::Duration::hours(1)).timestamp(),
            "nonce": "nonce-1",
        }),
    );
    assert_eq!(
        validate_id_token(
            &expired,
            &jwks,
            "https://auth.example.com",
            "uc",
            "nonce-1",
            now
        )
        .unwrap_err(),
        JwtVerificationError::Expired
    );
    let mut tampered = token.clone();
    let replacement = if tampered.ends_with('A') { "B" } else { "A" };
    tampered.pop();
    tampered.push_str(replacement);
    assert_eq!(
        validate_id_token(
            &tampered,
            &jwks,
            "https://auth.example.com",
            "uc",
            "nonce-1",
            now
        )
        .unwrap_err(),
        JwtVerificationError::Signature
    );
    let unsigned = sign_jwt(
        private,
        json!({ "alg": "none", "kid": "test-key" }),
        claims.clone(),
    );
    assert_eq!(
        validate_id_token(
            &unsigned,
            &jwks,
            "https://auth.example.com",
            "uc",
            "nonce-1",
            now
        )
        .unwrap_err(),
        JwtVerificationError::Algorithm
    );
    let unknown_key = sign_jwt(
        private,
        json!({ "alg": "RS256", "kid": "other-key" }),
        claims,
    );
    assert_eq!(
        validate_id_token(
            &unknown_key,
            &jwks,
            "https://auth.example.com",
            "uc",
            "nonce-1",
            now
        )
        .unwrap_err(),
        JwtVerificationError::Key
    );
}

#[test]
fn logout_token_validation_requires_backchannel_event_and_rejects_nonce() {
    let (private, public) = test_key();
    let jwks = jwks(public, "test-key");
    let now = Utc::now();
    let mut events = serde_json::Map::new();
    events.insert(BACK_CHANNEL_LOGOUT_EVENT.to_string(), json!({}));
    let base_claims = json!({
        "iss": "https://auth.example.com",
        "aud": "uc",
        "iat": now.timestamp(),
        "exp": (now + chrono::Duration::seconds(120)).timestamp(),
        "jti": "logout-jti",
        "sid": "sid-1",
        "events": Value::Object(events),
    });
    let token = sign_jwt(
        private,
        json!({ "alg": "RS256", "typ": "logout+jwt", "kid": "test-key" }),
        base_claims.clone(),
    );
    let validated =
        validate_logout_token(&token, &jwks, "https://auth.example.com", "uc", now).unwrap();
    assert_eq!(validated.session_id.as_deref(), Some("sid-1"));
    assert_eq!(validated.subject, None);

    let mut with_nonce = base_claims.clone();
    with_nonce["nonce"] = json!("nonce-1");
    let token = sign_jwt(
        private,
        json!({ "alg": "RS256", "typ": "logout+jwt", "kid": "test-key" }),
        with_nonce,
    );
    assert_eq!(
        validate_logout_token(&token, &jwks, "https://auth.example.com", "uc", now).unwrap_err(),
        JwtVerificationError::Claims
    );

    let mut no_events = base_claims;
    no_events.as_object_mut().unwrap().remove("events");
    let token = sign_jwt(
        private,
        json!({ "alg": "RS256", "typ": "logout+jwt", "kid": "test-key" }),
        no_events,
    );
    assert_eq!(
        validate_logout_token(&token, &jwks, "https://auth.example.com", "uc", now).unwrap_err(),
        JwtVerificationError::LogoutEvent
    );
}

#[test]
fn authorization_redirect_uses_configured_endpoints_and_pkce_challenge() {
    let settings = OidcClientSettings::new(
        "https://auth.example.com/",
        "https://uc.example.com/",
        "secret",
    );
    let stored = StoredAuthorizationRequest {
        state: "state-1".to_string(),
        nonce: "nonce-1".to_string(),
        code_verifier: "verifier-1".to_string(),
        redirect_uri: settings.redirect_uri(),
        client_id: UC_CLIENT_ID.to_string(),
    };
    let location = build_authorization_redirect(&settings, &stored).unwrap();
    let url: url::Url = location.parse().unwrap();
    assert_eq!(
        url.origin().ascii_serialization(),
        "https://auth.example.com"
    );
    assert_eq!(url.path(), "/connect/uc/authorize");
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert_eq!(params.get("client_id").map(String::as_str), Some("uc"));
    assert_eq!(
        params.get("code_challenge").map(String::as_str),
        Some(code_challenge_s256("verifier-1").as_str())
    );
    assert_eq!(
        params.get("redirect_uri").map(String::as_str),
        Some("https://uc.example.com/login/oauth2/code/uc")
    );
    assert_eq!(
        params.get("code_challenge_method").map(String::as_str),
        Some("S256")
    );
    assert_eq!(
        params.get("nonce").map(String::as_str),
        Some(code_challenge_s256("nonce-1").as_str())
    );
}

#[test]
fn authorization_request_session_value_uses_native_shape() {
    let settings = OidcClientSettings::new(
        "https://auth.example.com/",
        "https://uc.example.com/",
        "secret",
    );
    let stored = StoredAuthorizationRequest {
        state: "state-1".to_string(),
        nonce: "nonce-1".to_string(),
        code_verifier: "verifier-1".to_string(),
        redirect_uri: settings.redirect_uri(),
        client_id: UC_CLIENT_ID.to_string(),
    };
    let value = stored.to_session_value(&settings);
    assert_eq!(value["attributes"]["nonce"], "nonce-1");
    assert_eq!(value["attributes"]["code_verifier"], "verifier-1");
    assert_eq!(value["attributes"]["registrationId"], "uc");
    assert_eq!(
        value["additionalParameters"]["nonce"],
        code_challenge_s256("nonce-1")
    );
    assert_eq!(
        value["additionalParameters"]["code_challenge"],
        code_challenge_s256("verifier-1")
    );
    assert_eq!(
        value["additionalParameters"]["code_challenge_method"],
        "S256"
    );
    assert_eq!(
        value["authorizationGrantType"]["value"],
        "authorization_code"
    );
    assert_eq!(value["responseType"]["value"], "code");
    assert_eq!(
        value["scopes"],
        json!(["openid", "profile", "email", "phone"])
    );
    assert_eq!(
        value["authorizationUri"],
        "https://auth.example.com/connect/uc/authorize"
    );
    assert_eq!(value["clientId"], "uc");
    assert!(
        value["authorizationRequestUri"]
            .as_str()
            .unwrap()
            .starts_with("https://auth.example.com/connect/uc/authorize?response_type=code")
    );
    let parsed = StoredAuthorizationRequest::from_session_value(&value).unwrap();
    assert_eq!(parsed, stored);
}

#[test]
fn authorization_request_parses_the_legacy_flat_session_shape() {
    let value = json!({
        "state": "state-1",
        "nonce": "nonce-1",
        "codeVerifier": "verifier-1",
        "redirectUri": "https://uc.example.com/login/oauth2/code/uc",
        "clientId": "uc"
    });
    let parsed = StoredAuthorizationRequest::from_session_value(&value).unwrap();
    assert_eq!(parsed.state, "state-1");
    assert_eq!(parsed.nonce, "nonce-1");
    assert_eq!(parsed.code_verifier, "verifier-1");
    assert_eq!(
        parsed.redirect_uri,
        "https://uc.example.com/login/oauth2/code/uc"
    );
    assert_eq!(parsed.client_id, "uc");
}

#[test]
fn logout_url_is_omitted_without_an_id_token() {
    let settings = OidcClientSettings::new(
        "https://auth.example.com",
        "https://uc.example.com",
        "secret",
    );
    assert_eq!(build_logout_url(&settings, None), None);
    assert_eq!(build_logout_url(&settings, Some(" ")), None);
    let url = build_logout_url(&settings, Some("token-1")).unwrap();
    assert!(url.starts_with("https://auth.example.com/connect/logout?"));
    assert!(url.contains("id_token_hint=token-1"));
    assert!(url.contains("client_id=uc"));
}

#[test]
fn api_rest_result_shape_is_unchanged_by_logout_result() {
    let value = serde_json::to_value(ApiRestResult::ok(LogoutResult { logout_url: None })).unwrap();
    assert_eq!(value["result"], json!({}));
}

#[tokio::test]
async fn default_authorization_starts_oidc_and_stores_state() {
    let store = Arc::new(MemoryOidcClientStore::new());
    let users = FakeUsers::with_user(active_user());
    let settings = OidcClientSettings::new(
        "https://auth.example.com",
        "https://uc.example.com",
        "secret",
    );
    let app = build_app(settings.clone(), store.clone(), users);
    let response = send(&app, get_request("/oauth2/authorization/uc")).await;
    assert_eq!(response.status(), StatusCode::FOUND);
    let location = response
        .headers()
        .get(header::LOCATION)
        .unwrap()
        .to_str()
        .unwrap()
        .to_string();
    let url = url::Url::parse(&location).unwrap();
    assert_eq!(
        url.origin().ascii_serialization(),
        "https://auth.example.com"
    );
    assert_eq!(url.path(), "/connect/uc/authorize");
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert_eq!(
        params.get("response_type").map(String::as_str),
        Some("code")
    );
    assert_eq!(params.get("client_id").map(String::as_str), Some("uc"));
    assert_eq!(
        params.get("redirect_uri").map(String::as_str),
        Some(settings.redirect_uri().as_str())
    );
    let state = params.get("state").unwrap();
    assert_eq!(state.len(), 44);
    let cookie = session_cookie_pair(&response);
    let session_id = cookie_session_id(&cookie);
    let session = store.load_session(&session_id).await.unwrap().unwrap();
    let stored = StoredAuthorizationRequest::from_session_value(
        session
            .attributes
            .get(OIDC_AUTHORIZATION_REQUEST_ATTRIBUTE)
            .unwrap(),
    )
    .unwrap();
    assert_eq!(&stored.state, state);
    assert!(!session.attributes.contains_key(SSO_TICKET_LOGIN_ATTRIBUTE));
}

#[tokio::test]
async fn ticket_callback_rejects_a_mismatched_state_before_consuming_the_ticket() {
    let store = Arc::new(MemoryOidcClientStore::new());
    let settings = OidcClientSettings::new(
        "https://auth.example.com",
        "https://uc.example.com",
        "secret",
    );
    let app = build_app(settings, store, FakeUsers::with_user(active_user()));
    let response = send(&app, get_request("/oauth2/authorization/uc")).await;
    let cookie = session_cookie_pair(&response);
    let response = send(
        &app,
        ticket_callback_request(&cookie, "a-ticket", "wrong-state"),
    )
    .await;
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
}

#[tokio::test]
async fn ticket_callback_consumes_the_ticket_and_creates_a_uc_session() {
    let Ok(redis_url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
        return;
    };
    let client = redis::Client::open(redis_url).expect("redis url");
    let redis = redis::aio::ConnectionManager::new(client)
        .await
        .expect("redis manager");
    let login_id = format!("ticket-user-{}", uuid::Uuid::new_v4());
    let mut user = active_user();
    user.id = login_id.clone();
    user.username = "ticket-user".to_string();
    let users = FakeUsers::with_user(user);
    let store = Arc::new(MemoryOidcClientStore::new());
    let settings = OidcClientSettings::new(
        "https://auth.example.com",
        "https://uc.example.com",
        "secret",
    );
    let service = settings.redirect_uri();
    let app = build_app_with_redis(settings, store.clone(), users.clone(), redis.clone());
    let manager = brainid_bd_token::session::SessionStore::from_redis(redis.clone())
        .manager()
        .clone();
    let server = brainid_bd_token::core::sso::SsoServer::new(manager.clone());
    let device_id = brainid_core::security::session_termination::hash_session_id(&format!(
        "auth-session-{}",
        uuid::Uuid::new_v4()
    ));
    let login = server
        .login_with_token_and_device(login_id.clone(), service.clone(), device_id.clone())
        .await
        .expect("sso login");
    let ticket = login.ticket.ticket_id.clone();
    assert!(
        server
            .validate_ticket(&ticket, "https://other.example.com/login/oauth2/code/uc")
            .await
            .is_err()
    );

    let response = send(&app, get_request("/oauth2/authorization/uc")).await;
    assert_eq!(response.status(), StatusCode::FOUND);
    let location = response
        .headers()
        .get(header::LOCATION)
        .unwrap()
        .to_str()
        .unwrap()
        .to_string();
    let url = url::Url::parse(&location).unwrap();
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    let state = params.get("state").unwrap().clone();
    let unrelated_provider_hash = brainid_core::security::session_termination::hash_session_id(
        &format!("other-auth-session-{}", uuid::Uuid::new_v4()),
    );
    let cookie = session_cookie_pair(&response);
    let old_session_id = cookie_session_id(&cookie);
    let wrong_state = send(
        &app,
        ticket_callback_request(&cookie, &ticket, "wrong-state"),
    )
    .await;
    assert_eq!(wrong_state.status(), StatusCode::UNAUTHORIZED);

    let response = send(
        &app,
        ticket_callback_request_with_provider_session_hash(
            &cookie,
            &ticket,
            &state,
            Some(&unrelated_provider_hash),
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::FOUND);
    let new_cookie = session_cookie_pair(&response);
    let new_session_id = cookie_session_id(&new_cookie);
    assert_ne!(new_session_id, old_session_id);
    assert!(store.load_session(&old_session_id).await.unwrap().is_none());
    let session = store.load_session(&new_session_id).await.unwrap().unwrap();
    match crate::session::session_view(&session) {
        Some(crate::session::ParsedAuthentication::User(view)) => {
            assert_eq!(view.username, "ticket-user");
        }
        _ => panic!("expected an authenticated ticket session view"),
    }
    assert!(session.attributes.contains_key("BRAINID_SECURITY_CONTEXT"));
    assert!(!session.attributes.contains_key(OIDC_ID_TOKEN_ATTRIBUTE));
    let entry = store
        .get_registry_entry(&new_session_id)
        .await
        .unwrap()
        .unwrap();
    assert_eq!(entry.subject.as_deref(), Some(login_id.as_str()));
    assert_eq!(
        entry.provider_session_id.as_deref(),
        Some(device_id.as_str())
    );
    assert_eq!(users.updates().len(), 1);

    assert!(server.validate_ticket(&ticket, &service).await.is_err());
    let _ = server.logout(&login_id).await;
}

#[test]
fn callback_client_ip_uses_configured_trusted_proxies() {
    use brainid_support::security::web::ClientIpResolver;

    let (resolver, invalid) = ClientIpResolver::from_proxy_entries(["10.0.0.0/8"]);
    assert!(invalid.is_empty());
    let mut headers = HeaderMap::new();
    headers.insert("x-forwarded-for", "203.0.113.10, 10.0.0.5".parse().unwrap());
    assert_eq!(
        super::client_ip_for_request_with(&headers, "10.0.0.5", &resolver),
        "203.0.113.10"
    );
    assert_eq!(
        super::client_ip_for_request_with(&headers, "198.51.100.20", &resolver),
        "198.51.100.20"
    );
}

#[test]
fn callback_client_ip_malformed_proxy_entry_never_grants_trust() {
    use brainid_support::security::web::ClientIpResolver;

    let (resolver, invalid) = ClientIpResolver::from_proxy_entries(["bogus", "10.0.0.0/8"]);
    assert_eq!(invalid, vec!["bogus".to_string()]);
    let mut headers = HeaderMap::new();
    headers.insert("x-forwarded-for", "203.0.113.9, 10.1.2.3".parse().unwrap());
    assert_eq!(
        super::client_ip_for_request_with(&headers, "10.1.2.3", &resolver),
        "203.0.113.9"
    );
    let (malformed_only, invalid) = ClientIpResolver::from_proxy_entries(["bogus"]);
    assert_eq!(invalid, vec!["bogus".to_string()]);
    let mut spoofed = HeaderMap::new();
    spoofed.insert("x-forwarded-for", "203.0.113.9".parse().unwrap());
    assert_eq!(
        super::client_ip_for_request_with(&spoofed, "203.0.113.10", &malformed_only),
        "203.0.113.10"
    );
}
