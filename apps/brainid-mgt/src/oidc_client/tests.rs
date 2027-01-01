use std::collections::HashMap;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex, OnceLock};

use async_trait::async_trait;
use axum::Router;
use axum::body::{Body, Bytes};
use axum::extract::State as AxumState;
use axum::http::{HeaderMap, Request, StatusCode, header};
use axum::middleware;
use axum::response::{IntoResponse, Response};
use axum::routing::{get, post};
use base64::Engine;
use base64::engine::general_purpose::{STANDARD, URL_SAFE_NO_PAD};
use brainid_communal::entity::account::UserEntity;
use brainid_communal::enums::UserStatus;
use brainid_core::web;
use brainid_protocol_oidc::logout::BACK_CHANNEL_LOGOUT_EVENT;
use brainid_protocol_oidc::validation::code_challenge_s256;
use brainid_support::repository::base::BaseEntity;
use brainid_support::result::ApiRestResult;
use brainid_support::security::savedredirect::{BRAINID_SECURITY_SAVED_REDIRECT, SavedRedirect};
use brainid_support::security::userdetails::UserType;
use chrono::{NaiveDateTime, Utc};
use rsa::pkcs1v15::SigningKey;
use rsa::signature::{SignatureEncoding, Signer};
use rsa::traits::PublicKeyParts;
use rsa::{RsaPrivateKey, RsaPublicKey};
use serde_json::{Value, json};
use sha2::Sha256;
use sqlx::postgres::PgPoolOptions;
use tower::ServiceExt;

use super::jwt::{JsonWebKey, JsonWebKeySet, JwtVerificationError};
use super::*;
use crate::admin_guard::BRAINID_SECURITY_CONTEXT;
use crate::state::AppState;

const ACCEPT_JSON: &str = "application/json, text/plain, */*";
const ACCEPT_HTML: &str = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8";

struct FakeAdmins {
    details: Mutex<Option<UserEntity>>,
    updates: Mutex<Vec<(String, String, NaiveDateTime)>>,
    fail_find: AtomicBool,
}

impl FakeAdmins {
    fn with_user(details: UserEntity) -> Arc<Self> {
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

    fn updates(&self) -> Vec<(String, String, NaiveDateTime)> {
        self.updates.lock().unwrap().clone()
    }
}

#[async_trait]
impl MgtOidcUserDirectory for FakeAdmins {
    async fn find_user_details(
        &self,
        subject: &str,
    ) -> Result<Option<UserEntity>, OidcClientError> {
        if self.fail_find.load(Ordering::SeqCst) {
            return Err(OidcClientError::other("database unavailable"));
        }
        Ok(self
            .details
            .lock()
            .unwrap()
            .clone()
            .filter(|user| user.base.id.as_deref() == Some(subject)))
    }

    async fn update_auth_succeed_info(
        &self,
        user_id: &str,
        ip: &str,
        login_time: NaiveDateTime,
    ) -> Result<(), OidcClientError> {
        self.updates
            .lock()
            .unwrap()
            .push((user_id.to_string(), ip.to_string(), login_time));
        Ok(())
    }
}

fn active_admin() -> UserEntity {
    UserEntity {
        base: BaseEntity {
            id: Some("admin-1".to_string()),
            ..BaseEntity::default()
        },
        username: Some("alice".to_string()),
        user_type: Some(UserType::admin()),
        email: Some("alice@example.com".to_string()),
        full_name: Some("Alice Admin".to_string()),
        password: Some("stored-hash".to_string()),
        status: None,
        need_change_password: Some(false),
        ..UserEntity::default()
    }
}

fn test_key() -> &'static (RsaPrivateKey, RsaPublicKey) {
    static KEY: OnceLock<(RsaPrivateKey, RsaPublicKey)> = OnceLock::new();
    KEY.get_or_init(|| brainid_support::crypto::generate_rsa_key_pair(1024).expect("test rsa key"))
}

fn sign_jwt(private: &RsaPrivateKey, header: Value, claims: Value) -> String {
    let header = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&header).unwrap());
    let claims = URL_SAFE_NO_PAD.encode(serde_json::to_vec(&claims).unwrap());
    let signing_input = format!("{header}.{claims}");
    let key = SigningKey::<Sha256>::new(private.clone());
    let signature = key.sign(signing_input.as_bytes()).to_bytes();
    format!("{signing_input}.{}", URL_SAFE_NO_PAD.encode(signature))
}

fn jwks(public: &RsaPublicKey, kid: &str) -> JsonWebKeySet {
    JsonWebKeySet {
        keys: vec![JsonWebKey {
            kty: "RSA".to_string(),
            kid: Some(kid.to_string()),
            n: Some(URL_SAFE_NO_PAD.encode(public.n().to_bytes_be())),
            e: Some(URL_SAFE_NO_PAD.encode(public.e().to_bytes_be())),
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
}

struct FakeOidc {
    issuer: String,
    kid: Mutex<String>,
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
            issuer: format!("{}/connect/mgt", base_url),
            kid: Mutex::new("test-key".to_string()),
            private,
            public,
            state: Mutex::new(FakeState {
                nonce: String::new(),
                subject: "admin-1".to_string(),
                sid: Some("sid-1".to_string()),
                error: None,
                expected_code: None,
                expected_challenge: None,
                requests: Vec::new(),
            }),
        });
        let app = Router::new()
            .route("/connect/mgt/token", post(fake_token))
            .route("/connect/mgt/jwks", get(fake_jwks))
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
        state.nonce = params.get("nonce").cloned().expect("nonce");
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

    fn rotate_kid(&self, kid: &str) {
        *self.shared.kid.lock().unwrap() = kid.to_string();
    }

    fn requests(&self) -> Vec<TokenRequestRecord> {
        self.shared.state.lock().unwrap().requests.clone()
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
            let expected_basic = format!("Basic {}", STANDARD.encode("mgt:secret"));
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
                        "aud": ["mgt"],
                        "azp": "mgt",
                        "iat": now,
                        "exp": now + 1800,
                        "nonce": state.nonce,
                        "jti": "id-token-jti",
                    });
                    if let Some(sid) = &state.sid {
                        claims["sid"] = json!(sid);
                    }
                    let kid = server.kid.lock().unwrap().clone();
                    let id_token = sign_jwt(
                        &server.private,
                        json!({ "alg": "RS256", "kid": kid }),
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
    axum::Json(json!({
        "keys": [{
            "kty": "RSA",
            "kid": server.kid.lock().unwrap().clone(),
            "alg": "RS256",
            "use": "sig",
            "n": URL_SAFE_NO_PAD.encode(server.public.n().to_bytes_be()),
            "e": URL_SAFE_NO_PAD.encode(server.public.e().to_bytes_be()),
        }]
    }))
    .into_response()
}

struct FakeSessionPolicy {
    policy: Mutex<OidcSessionPolicy>,
}

impl FakeSessionPolicy {
    fn new(valid_time_seconds: i64, maximum: i64) -> Arc<Self> {
        Arc::new(Self {
            policy: Mutex::new(OidcSessionPolicy {
                valid_time_seconds,
                maximum,
            }),
        })
    }
}

#[async_trait]
impl OidcSessionPolicyProvider for FakeSessionPolicy {
    async fn load(&self) -> Result<OidcSessionPolicy, OidcClientError> {
        Ok(*self.policy.lock().unwrap())
    }
}

fn build_app(
    settings: OidcClientSettings,
    store: Arc<MemoryOidcClientStore>,
    admins: Arc<FakeAdmins>,
) -> Router {
    build_app_with_session_policy(settings, store, admins, Arc::new(StaticOidcSessionPolicy))
}

fn build_app_with_session_policy(
    settings: OidcClientSettings,
    store: Arc<MemoryOidcClientStore>,
    admins: Arc<FakeAdmins>,
    session_policy: Arc<dyn OidcSessionPolicyProvider>,
) -> Router {
    let pool = PgPoolOptions::new()
        .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
        .expect("lazy pool");
    let client = redis::Client::open("redis://127.0.0.1:1").expect("redis client");
    let redis = client
        .get_connection_manager_lazy(redis::aio::ConnectionManagerConfig::new())
        .expect("lazy redis");
    let state = AppState {
        pool: pool.clone(),
        redis,
        rabbitmq: None,
        audit: brainid_audit::runtime::AuditRuntime::from_env(pool),
        identity_sources: Arc::new(std::sync::OnceLock::new()),
        oidc_client: OidcClientState::new(settings, store, admins)
            .with_session_policy(session_policy),
    };
    Router::new()
        .merge(crate::oidc_client::router())
        .layer(middleware::from_fn(web::context_middleware))
        .with_state(state)
}

fn get_request(uri: &str, accept: &str) -> Request<Body> {
    Request::builder()
        .method("GET")
        .uri(uri)
        .header(header::ACCEPT, accept)
        .body(Body::empty())
        .unwrap()
}

fn post_request(uri: &str, form: &[(&str, &str)], accept: Option<&str>) -> Request<Body> {
    Request::builder()
        .method("POST")
        .uri(uri)
        .header(header::ACCEPT, accept.unwrap_or(ACCEPT_JSON))
        .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
        .body(Body::from(
            url::form_urlencoded::Serializer::new(String::new())
                .extend_pairs(form)
                .finish(),
        ))
        .unwrap()
}

async fn send(app: &Router, request: Request<Body>) -> Response {
    app.clone().oneshot(request).await.expect("response")
}

async fn body_bytes(response: Response) -> Vec<u8> {
    axum::body::to_bytes(response.into_body(), 8 * 1024 * 1024)
        .await
        .expect("body")
        .to_vec()
}

fn session_cookie_pair(response: &Response) -> String {
    for value in response.headers().get_all(header::SET_COOKIE) {
        let text = value.to_str().expect("set-cookie");
        if let Some(rest) = text.strip_prefix(&format!("{}=", web::SESSION_COOKIE_NAME)) {
            return rest.split(';').next().unwrap().to_string();
        }
    }
    panic!("missing session cookie in {:?}", response.headers());
}

fn cookie_session_id(cookie_value: &str) -> String {
    web::parse_session_cookie(cookie_value).expect("session cookie slot")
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
    let response = send(
        app,
        get_request("/oauth2/authorization/mgt?mode=oidc", ACCEPT_HTML),
    )
    .await;
    assert_eq!(response.status(), StatusCode::FOUND);
    let location = response
        .headers()
        .get(header::LOCATION)
        .expect("location")
        .to_str()
        .unwrap()
        .to_string();
    let url = url::Url::parse(&location).expect("absolute location");
    assert_eq!(url.origin().ascii_serialization(), server.base_url);
    assert_eq!(url.path(), "/connect/mgt/authorize");
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    server.configure_authorization(&params, code);
    let cookie_value = session_cookie_pair(&response);
    let session_id = cookie_session_id(&cookie_value);
    AuthorizationStart {
        cookie: format!("{}={}", web::SESSION_COOKIE_NAME, cookie_value),
        session_id,
        params,
    }
}

fn callback_request(cookie: &str, code: &str, state: &str) -> Request<Body> {
    callback_request_accept(cookie, code, state, ACCEPT_HTML)
}

fn callback_request_accept(cookie: &str, code: &str, state: &str, accept: &str) -> Request<Body> {
    let query = url::form_urlencoded::Serializer::new(String::new())
        .append_pair("code", code)
        .append_pair("state", state)
        .finish();
    Request::builder()
        .method("GET")
        .uri(format!("{OIDC_CALLBACK_PATH}?{query}"))
        .header(header::COOKIE, cookie)
        .header(header::ACCEPT, accept)
        .body(Body::empty())
        .unwrap()
}

struct LoginOutcome {
    cookie: String,
    session_id: String,
    id_token: String,
    response_status: StatusCode,
    location: Option<String>,
}

async fn complete_login(
    app: &Router,
    server: &FakeOidcServer,
    store: &MemoryOidcClientStore,
) -> LoginOutcome {
    let start = begin_authorization(app, server, "test-code").await;
    let state_value = start.params.get("state").expect("state").clone();
    let response = send(
        app,
        callback_request(&start.cookie, "test-code", &state_value),
    )
    .await;
    let status = response.status();
    let location = response
        .headers()
        .get(header::LOCATION)
        .and_then(|value| value.to_str().ok())
        .map(str::to_string);
    let cookie_value = if status == StatusCode::FOUND {
        session_cookie_pair(&response)
    } else {
        String::new()
    };
    let session_id = if cookie_value.is_empty() {
        String::new()
    } else {
        cookie_session_id(&cookie_value)
    };
    let id_token = if session_id.is_empty() {
        String::new()
    } else {
        store
            .saved_session(&session_id)
            .and_then(|session| {
                session
                    .attributes
                    .get(OIDC_ID_TOKEN_ATTRIBUTE)
                    .and_then(Value::as_str)
                    .map(str::to_string)
            })
            .unwrap_or_default()
    };
    LoginOutcome {
        cookie: if cookie_value.is_empty() {
            String::new()
        } else {
            format!("{}={}", web::SESSION_COOKIE_NAME, cookie_value)
        },
        session_id,
        id_token,
        response_status: status,
        location,
    }
}

fn logout_token(
    server: &FakeOidcServer,
    session_id: Option<&str>,
    subject: Option<&str>,
) -> String {
    let now = Utc::now();
    let mut events = serde_json::Map::new();
    events.insert(BACK_CHANNEL_LOGOUT_EVENT.to_string(), json!({}));
    let mut claims = json!({
        "iss": server.shared.issuer,
        "aud": "mgt",
        "iat": now.timestamp(),
        "exp": (now + chrono::Duration::seconds(120)).timestamp(),
        "jti": "logout-jti",
        "events": Value::Object(events),
    });
    if let Some(sid) = session_id {
        claims["sid"] = json!(sid);
    }
    if let Some(subject) = subject {
        claims["sub"] = json!(subject);
    }
    sign_jwt(
        &server.shared.private,
        json!({ "alg": "RS256", "typ": "logout+jwt", "kid": server.shared.kid.lock().unwrap().clone() }),
        claims,
    )
}

fn settings_for(server: &FakeOidcServer) -> OidcClientSettings {
    OidcClientSettings::new(&server.base_url, "https://mgt.example.com", "secret")
}

#[test]
fn client_settings_validate_secret_and_public_base_urls() {
    let valid = OidcClientSettings::new(
        "https://auth.example.com/",
        "https://mgt.example.com/",
        "secret",
    );
    assert_eq!(valid.auth_base_url, "https://auth.example.com");
    assert_eq!(valid.mgt_base_url, "https://mgt.example.com");
    assert_eq!(
        valid.redirect_uri(),
        "https://mgt.example.com/login/oauth2/code/mgt"
    );
    assert_eq!(valid.post_logout_redirect_uri(), "https://mgt.example.com/");
    assert_eq!(
        valid.forbidden_redirect_uri(),
        "https://mgt.example.com/403"
    );
    assert!(validate_settings(&valid).is_ok());
    let blank_secret =
        OidcClientSettings::new("https://auth.example.com", "https://mgt.example.com", " ");
    assert!(
        validate_client_secret(&blank_secret)
            .unwrap_err()
            .contains("mgt")
    );
    let blank_mgt = OidcClientSettings::new("https://auth.example.com", " ", "secret");
    assert!(validate_settings(&blank_mgt).unwrap_err().contains("mgt"));
    let blank_auth = OidcClientSettings::new(" ", "https://mgt.example.com", "secret");
    assert!(validate_settings(&blank_auth).is_err());
}

#[test]
fn remapped_public_port_uses_internal_auth_base_for_server_calls() {
    let settings = OidcClientSettings::new(
        "http://127.0.0.1:2090",
        "http://mgt.localhost:2090",
        "secret",
    )
    .with_internal_auth_base_url("http://127.0.0.1:1990/");
    assert_eq!(
        settings.authorization_endpoint(),
        "http://127.0.0.1:2090/connect/mgt/authorize"
    );
    assert_eq!(
        settings.logout_endpoint(),
        "http://127.0.0.1:2090/connect/logout"
    );
    assert_eq!(
        settings.redirect_uri(),
        "http://mgt.localhost:2090/login/oauth2/code/mgt"
    );
    assert_eq!(
        settings.token_endpoint(),
        "http://127.0.0.1:1990/connect/mgt/token"
    );
    assert_eq!(
        settings.jwks_uri(),
        "http://127.0.0.1:1990/connect/mgt/jwks"
    );
}

#[test]
fn authorization_redirect_uses_the_mgt_client_and_pkce_challenge() {
    let settings = OidcClientSettings::new(
        "https://auth.example.com/",
        "https://mgt.example.com/",
        "secret",
    );
    let stored = StoredAuthorizationRequest {
        state: "state-1".to_string(),
        nonce: "nonce-1".to_string(),
        code_verifier: "verifier-1".to_string(),
        redirect_uri: settings.redirect_uri(),
        client_id: MGT_CLIENT_ID.to_string(),
    };
    let location = build_authorization_redirect(&settings, &stored).unwrap();
    let parsed: url::Url = location.parse().unwrap();
    let params: HashMap<String, String> = parsed.query_pairs().into_owned().collect();
    assert_eq!(params.get("client_id").map(String::as_str), Some("mgt"));
    assert_eq!(
        params.get("redirect_uri").map(String::as_str),
        Some("https://mgt.example.com/login/oauth2/code/mgt")
    );
    assert_eq!(
        params.get("scope").map(String::as_str),
        Some("openid profile email phone")
    );
    assert_eq!(
        params.get("code_challenge").map(String::as_str),
        Some(code_challenge_s256("verifier-1").as_str())
    );
    assert_eq!(
        params.get("nonce").map(String::as_str),
        Some(code_challenge_s256("nonce-1").as_str())
    );
    assert_eq!(
        params.get("code_challenge_method").map(String::as_str),
        Some("S256")
    );
    let value = stored.to_session_value(&settings);
    assert_eq!(value["attributes"]["registrationId"], "mgt");
    assert_eq!(value["attributes"]["nonce"], "nonce-1");
    assert_eq!(value["attributes"]["code_verifier"], "verifier-1");
    assert_eq!(
        value["additionalParameters"]["nonce"],
        code_challenge_s256("nonce-1")
    );
    assert_eq!(value["clientId"], "mgt");
    assert_eq!(
        StoredAuthorizationRequest::from_session_value(&value),
        Some(stored)
    );
}

#[test]
fn authorization_request_parses_the_legacy_flat_session_shape() {
    let value = json!({
        "state": "state-1",
        "nonce": "nonce-1",
        "codeVerifier": "verifier-1",
        "redirectUri": "https://mgt.example.com/login/oauth2/code/mgt",
        "clientId": "mgt",
    });
    let parsed = StoredAuthorizationRequest::from_session_value(&value).unwrap();
    assert_eq!(parsed.state, "state-1");
    assert_eq!(parsed.nonce, "nonce-1");
    assert_eq!(parsed.code_verifier, "verifier-1");
    assert_eq!(parsed.client_id, "mgt");
}

#[tokio::test]
async fn authorization_request_redirects_with_state_nonce_pkce_and_session() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins);
    let start = begin_authorization(&app, &server, "test-code").await;
    let params = &start.params;
    assert_eq!(
        params.get("response_type").map(String::as_str),
        Some("code")
    );
    assert_eq!(params.get("client_id").map(String::as_str), Some("mgt"));
    assert_eq!(
        params.get("redirect_uri").map(String::as_str),
        Some("https://mgt.example.com/login/oauth2/code/mgt")
    );
    assert_eq!(
        params.get("scope").map(String::as_str),
        Some("openid profile email phone")
    );
    assert!(params.get("state").is_some_and(|value| !value.is_empty()));
    assert!(params.get("nonce").is_some_and(|value| value.len() == 43));
    assert!(
        params
            .get("code_challenge")
            .is_some_and(|value| value.len() == 43)
    );
    assert_eq!(
        params.get("code_challenge_method").map(String::as_str),
        Some("S256")
    );
    let session = store.saved_session(&start.session_id).expect("session");
    let stored = StoredAuthorizationRequest::from_session_value(
        session
            .attributes
            .get(OIDC_AUTHORIZATION_REQUEST_ATTRIBUTE)
            .unwrap(),
    )
    .expect("stored request");
    assert_eq!(Some(&stored.state), params.get("state"));
    assert_eq!(stored.client_id, "mgt");
    assert_eq!(
        params.get("code_challenge"),
        Some(&code_challenge_s256(&stored.code_verifier))
    );
    assert_eq!(
        params.get("nonce"),
        Some(&code_challenge_s256(&stored.nonce))
    );
    assert_eq!(session.max_inactive_interval_seconds, 18000);
}

#[tokio::test]
async fn multiple_pending_authorizations_survive_session_rotation_across_tabs() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins);
    let first = begin_authorization(&app, &server, "code-a").await;
    let response = send(
        &app,
        Request::builder()
            .method("GET")
            .uri("/oauth2/authorization/mgt?mode=oidc")
            .header(header::COOKIE, &first.cookie)
            .header(header::ACCEPT, ACCEPT_HTML)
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
    let cookie_value = session_cookie_pair(&response);
    let new_session_id = cookie_session_id(&cookie_value);
    let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, cookie_value);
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
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins);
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
        "/oauth2/authorization/mgt"
    );
    assert_eq!(
        pending_authorization_requests(&store.saved_session(&start.session_id).unwrap().attributes)
            [0]
        .state,
        state
    );
    assert!(server.requests().is_empty());

    let response = send(&app, callback_request(&start.cookie, "test-code", &state)).await;
    assert_eq!(response.status(), StatusCode::FOUND);
    let cookie_value = session_cookie_pair(&response);
    let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, cookie_value);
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
    assert!(body.contains("href=\"/oauth2/authorization/mgt\""));
    assert!(!body.contains("Whitelabel Error Page"));
}

#[tokio::test]
async fn callback_exchanges_code_verifies_id_token_and_creates_mgt_session() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins.clone());
    let start = begin_authorization(&app, &server, "test-code").await;
    let state_value = start.params.get("state").unwrap().clone();
    let response = send(
        &app,
        callback_request(&start.cookie, "test-code", &state_value),
    )
    .await;
    assert_eq!(response.status(), StatusCode::FOUND);
    assert_eq!(response.headers().get(header::LOCATION).unwrap(), "/");
    let cookie_value = session_cookie_pair(&response);
    let new_session_id = cookie_session_id(&cookie_value);
    assert_ne!(new_session_id, start.session_id);
    let set_cookies = response
        .headers()
        .get_all(header::SET_COOKIE)
        .iter()
        .map(|value| value.to_str().unwrap().to_string())
        .collect::<Vec<_>>();
    assert!(
        set_cookies
            .iter()
            .any(|value| value.starts_with(web::CSRF_COOKIE_NAME) && value.contains("1970"))
    );
    assert!(
        set_cookies
            .iter()
            .any(|value| value.starts_with(web::CSRF_COOKIE_NAME) && !value.contains("1970"))
    );
    assert!(store.saved_session(&start.session_id).is_none());
    assert!(store.registry_entry(&start.session_id).is_none());
    let session = store.saved_session(&new_session_id).expect("new session");
    let context = session
        .attributes
        .get(BRAINID_SECURITY_CONTEXT)
        .expect("security context");
    let identity = admin_identity_from_context(context, &new_session_id).expect("admin identity");
    assert_eq!(identity.user_id.as_deref(), Some("admin-1"));
    assert_eq!(identity.username.as_deref(), Some("alice"));
    assert_eq!(identity.user_type, "admin");
    assert_eq!(identity.auth_type.as_deref(), Some("oidc"));
    assert_eq!(
        context["authentication"]["principal"]["authorities"][0]["authority"],
        "admin"
    );
    assert_eq!(context["authentication"]["authenticated"], true);
    assert_eq!(
        context["authentication"]["details"]["authenticationProvider"]["type"],
        "oidc"
    );
    assert!(session.attributes.contains_key(OIDC_ID_TOKEN_ATTRIBUTE));
    assert!(
        !session
            .attributes
            .contains_key(OIDC_AUTHORIZATION_REQUEST_ATTRIBUTE)
    );
    let entry = store
        .registry_entry(&new_session_id)
        .expect("registry entry");
    assert_eq!(entry.subject.as_deref(), Some("admin-1"));
    assert_eq!(
        entry.issuer.as_deref(),
        Some(format!("{}/connect/mgt", server.base_url).as_str())
    );
    assert_eq!(entry.audience.as_deref(), Some(&["mgt".to_string()][..]));
    assert_eq!(entry.provider_session_id.as_deref(), Some("sid-1"));
    assert!(store.index_members("alice").contains(&new_session_id));
    assert!(!store.index_members("alice").contains(&start.session_id));
    let requests = server.requests();
    assert_eq!(requests.len(), 1);
    assert_eq!(
        requests[0].authorization.as_deref(),
        Some(format!("Basic {}", STANDARD.encode("mgt:secret")).as_str())
    );
    let form = |name: &str| {
        requests[0]
            .form
            .iter()
            .find(|(key, _)| key == name)
            .map(|(_, value)| value.clone())
    };
    assert_eq!(form("grant_type").as_deref(), Some("authorization_code"));
    assert_eq!(form("code").as_deref(), Some("test-code"));
    assert_eq!(
        form("redirect_uri").as_deref(),
        Some("https://mgt.example.com/login/oauth2/code/mgt")
    );
    let verifier = form("code_verifier").expect("code_verifier");
    assert_eq!(
        Some(&code_challenge_s256(&verifier)),
        start.params.get("code_challenge")
    );
    let updates = admins.updates();
    assert_eq!(updates.len(), 1);
    assert_eq!(updates[0].0, "admin-1");
    assert_eq!(updates[0].1, "unknown");
}

#[tokio::test]
async fn callback_resumes_saved_get_and_post_redirects() {
    for (method, action, raw_query, expected_kind) in [
        ("GET", "/users", Some("page=2"), "redirect"),
        ("POST", "/users/save", None, "html"),
    ] {
        let server = FakeOidcServer::start().await;
        let store = Arc::new(MemoryOidcClientStore::new());
        let admins = FakeAdmins::with_user(active_admin());
        let app = build_app(settings_for(&server), store.clone(), admins);
        let start = begin_authorization(&app, &server, "test-code").await;
        let session = store.saved_session(&start.session_id).unwrap();
        let mut attributes = session.attributes.clone();
        attributes.insert(
            BRAINID_SECURITY_SAVED_REDIRECT.to_string(),
            serde_json::to_value(SavedRedirect {
                action: Some(action.to_string()),
                raw_query: raw_query.map(str::to_string),
                method: method.to_string(),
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
        let cookie_value = session_cookie_pair(&response);
        let new_session_id = cookie_session_id(&cookie_value);
        if expected_kind == "redirect" {
            assert_eq!(response.status(), StatusCode::FOUND);
            assert_eq!(
                response.headers().get(header::LOCATION).unwrap(),
                "/users?page=2"
            );
        } else {
            let body = String::from_utf8(body_bytes(response).await).unwrap();
            assert!(body.contains("method=\"post\" action=\"/users/save\""));
            assert!(body.contains("resumeForm"));
        }
        let saved = store.saved_session(&new_session_id).unwrap();
        assert!(
            !saved
                .attributes
                .contains_key(BRAINID_SECURITY_SAVED_REDIRECT)
        );
        assert!(saved.attributes.contains_key(BRAINID_SECURITY_CONTEXT));
    }
}

#[tokio::test]
async fn callback_rejects_invalid_or_missing_state_before_exchanging_code() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins);
    let start = begin_authorization(&app, &server, "test-code").await;
    let response = send(
        &app,
        callback_request_accept(&start.cookie, "test-code", "wrong-state", ACCEPT_JSON),
    )
    .await;
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    let body: Value = serde_json::from_slice(&body_bytes(response).await).unwrap();
    assert_eq!(body["status"], 401);
    assert_eq!(body["error"], "Unauthorized");
    assert_eq!(body["path"], OIDC_CALLBACK_PATH);
    assert!(server.requests().is_empty());
    let response = send(&app, get_request(OIDC_CALLBACK_PATH, ACCEPT_JSON)).await;
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    assert!(server.requests().is_empty());
}

#[tokio::test]
async fn callback_maps_token_endpoint_errors_and_bad_nonce_to_login_failure() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins);
    server.set_error(400, "invalid_grant", "authorization code is invalid");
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
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    assert!(store.saved_session(&start.session_id).is_some());
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins);
    let start = begin_authorization(&app, &server, "test-code").await;
    server.set_nonce("other-nonce");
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
    assert!(store.saved_session(&start.session_id).is_some());
}

#[tokio::test]
async fn callback_redirects_to_auth_logout_when_admin_is_missing_inactive_or_not_admin() {
    let variants = [
        None,
        Some({
            let mut user = active_admin();
            user.status = Some(UserStatus::Disabled);
            user
        }),
        Some({
            let mut user = active_admin();
            user.user_type = Some(UserType::user());
            user
        }),
    ];
    for variant in variants {
        let server = FakeOidcServer::start().await;
        let store = Arc::new(MemoryOidcClientStore::new());
        let admins = match variant.clone() {
            Some(user) => FakeAdmins::with_user(user),
            None => FakeAdmins::without_user(),
        };
        let app = build_app(settings_for(&server), store.clone(), admins);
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
        let url = url::Url::parse(location).unwrap();
        assert_eq!(url.origin().ascii_serialization(), server.base_url);
        assert_eq!(url.path(), "/connect/logout");
        let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
        assert_eq!(params.get("client_id").map(String::as_str), Some("mgt"));
        assert_eq!(
            params.get("post_logout_redirect_uri").map(String::as_str),
            Some("https://mgt.example.com/403")
        );
        assert!(
            params
                .get("id_token_hint")
                .is_some_and(|value| value.contains('.'))
        );
        assert!(store.saved_session(&start.session_id).is_none());
        assert!(store.registry_entry(&start.session_id).is_none());
    }
}

#[tokio::test]
async fn logout_returns_rp_initiated_url_and_invalidates_local_session() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins);
    let login = complete_login(&app, &server, &store).await;
    assert_eq!(login.response_status, StatusCode::FOUND);
    assert_eq!(login.location.as_deref(), Some("/"));
    let request = Request::builder()
        .method("POST")
        .uri(format!("{}/logout", web::API_PREFIX))
        .header(header::COOKIE, &login.cookie)
        .header(header::ACCEPT, ACCEPT_JSON)
        .body(Body::empty())
        .unwrap();
    let response = send(&app, request).await;
    assert_eq!(response.status(), StatusCode::OK);
    let set_cookies = response
        .headers()
        .get_all(header::SET_COOKIE)
        .iter()
        .map(|value| value.to_str().unwrap().to_string())
        .collect::<Vec<_>>();
    assert!(
        set_cookies
            .iter()
            .any(|value| value.starts_with(web::CSRF_COOKIE_NAME) && value.contains("1970"))
    );
    let anonymous_value = session_cookie_pair(&response);
    let anonymous_session_id = cookie_session_id(&anonymous_value);
    assert_ne!(anonymous_session_id, login.session_id);
    let body: Value = serde_json::from_slice(&body_bytes(response).await).unwrap();
    assert_eq!(body["success"], true);
    let logout_url = body["result"]["logoutUrl"].as_str().expect("logoutUrl");
    let url = url::Url::parse(logout_url).unwrap();
    assert_eq!(url.origin().ascii_serialization(), server.base_url);
    assert_eq!(url.path(), "/connect/logout");
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert_eq!(
        params.get("id_token_hint").map(String::as_str),
        Some(login.id_token.as_str())
    );
    assert_eq!(params.get("client_id").map(String::as_str), Some("mgt"));
    assert_eq!(
        params.get("post_logout_redirect_uri").map(String::as_str),
        Some("https://mgt.example.com/")
    );
    assert!(store.saved_session(&login.session_id).is_none());
    assert!(store.registry_entry(&login.session_id).is_none());
    let anonymous = store
        .saved_session(&anonymous_session_id)
        .expect("anonymous session");
    assert!(anonymous.attributes.is_empty());
}

#[tokio::test]
async fn back_channel_logout_invalidates_matching_mgt_session_and_registry() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins);
    let login = complete_login(&app, &server, &store).await;
    let token = logout_token(&server, Some("sid-1"), None);
    let response = send(
        &app,
        post_request(
            "/logout/connect/back-channel/mgt",
            &[("logout_token", &token)],
            None,
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::OK);
    assert!(store.saved_session(&login.session_id).is_none());
    assert!(store.registry_entry(&login.session_id).is_none());
    let response = send(
        &app,
        post_request("/logout/connect/back-channel/mgt", &[], None),
    )
    .await;
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    let body: Value = serde_json::from_slice(&body_bytes(response).await).unwrap();
    assert_eq!(body["error"], "invalid_request");
    let response = send(
        &app,
        post_request(
            "/logout/connect/back-channel/mgt",
            &[("logout_token", "not-a-jwt")],
            None,
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    let body: Value = serde_json::from_slice(&body_bytes(response).await).unwrap();
    assert_eq!(body["error"], "invalid_request");
    assert!(body["error_description"].is_string());
}

#[tokio::test]
async fn back_channel_logout_accepts_application_jwt_body() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins);
    let login = complete_login(&app, &server, &store).await;
    let token = logout_token(&server, Some("sid-1"), None);
    let request = Request::builder()
        .method("POST")
        .uri("/logout/connect/back-channel/mgt")
        .header(header::CONTENT_TYPE, "application/jwt")
        .header(header::ACCEPT, ACCEPT_JSON)
        .body(Body::from(token))
        .unwrap();
    let response = send(&app, request).await;
    assert_eq!(response.status(), StatusCode::OK);
    assert!(store.saved_session(&login.session_id).is_none());
    assert!(store.registry_entry(&login.session_id).is_none());
}

#[tokio::test]
async fn back_channel_logout_matches_subject_when_sid_is_absent() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins);
    let login = complete_login(&app, &server, &store).await;
    let token = logout_token(&server, None, Some("admin-1"));
    let response = send(
        &app,
        post_request(
            "/logout/connect/back-channel/mgt",
            &[("logout_token", &token)],
            Some(ACCEPT_HTML),
        ),
    )
    .await;
    assert_eq!(response.status(), StatusCode::OK);
    assert!(store.saved_session(&login.session_id).is_none());
}

#[test]
fn id_token_validation_checks_signature_claims_nonce_and_expiry() {
    let (private, public) = test_key();
    let jwks = jwks(public, "test-key");
    let now = Utc::now();
    let claims = json!({
        "iss": "https://auth.example.com",
        "sub": "admin-1",
        "aud": ["mgt"],
        "azp": "mgt",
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
        "mgt",
        "nonce-1",
        now,
    )
    .unwrap();
    assert_eq!(validated.subject, "admin-1");
    assert_eq!(validated.audiences, vec!["mgt"]);
    assert_eq!(validated.session_id.as_deref(), Some("sid-1"));
    assert_eq!(
        validate_id_token(
            &token,
            &jwks,
            "https://auth.example.com",
            "mgt",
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
            "https://auth.example.com",
            "uc",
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
            "sub": "admin-1",
            "aud": "mgt",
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
            "mgt",
            "nonce-1",
            now
        )
        .unwrap_err(),
        JwtVerificationError::Expired
    );
    let mut tampered = token.clone();
    let replacement = if tampered.ends_with('A') { 'B' } else { 'A' };
    tampered.pop();
    tampered.push(replacement);
    assert_eq!(
        validate_id_token(
            &tampered,
            &jwks,
            "https://auth.example.com",
            "mgt",
            "nonce-1",
            now
        )
        .unwrap_err(),
        JwtVerificationError::Signature
    );
    let unsigned = sign_jwt(private, json!({ "alg": "none", "kid": "test-key" }), claims);
    assert_eq!(
        validate_id_token(
            &unsigned,
            &jwks,
            "https://auth.example.com",
            "mgt",
            "nonce-1",
            now
        )
        .unwrap_err(),
        JwtVerificationError::Algorithm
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
        "aud": "mgt",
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
        validate_logout_token(&token, &jwks, "https://auth.example.com", "mgt", now).unwrap();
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
        validate_logout_token(&token, &jwks, "https://auth.example.com", "mgt", now).unwrap_err(),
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
        validate_logout_token(&token, &jwks, "https://auth.example.com", "mgt", now).unwrap_err(),
        JwtVerificationError::LogoutEvent
    );
}

#[test]
fn logout_url_is_omitted_without_an_id_token() {
    let settings = OidcClientSettings::new(
        "https://auth.example.com",
        "https://mgt.example.com",
        "secret",
    );
    assert_eq!(build_logout_url(&settings, None), None);
    assert_eq!(build_logout_url(&settings, Some(" ")), None);
    let url = url::Url::parse(&build_logout_url(&settings, Some("token-1")).unwrap()).unwrap();
    assert_eq!(
        url.origin().ascii_serialization(),
        "https://auth.example.com"
    );
    assert_eq!(url.path(), "/connect/logout");
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert_eq!(
        params.get("id_token_hint").map(String::as_str),
        Some("token-1")
    );
    assert_eq!(params.get("client_id").map(String::as_str), Some("mgt"));
    assert_eq!(
        params.get("post_logout_redirect_uri").map(String::as_str),
        Some("https://mgt.example.com/")
    );
}

#[test]
fn api_rest_result_shape_is_unchanged_by_logout_result() {
    let value = serde_json::to_value(ApiRestResult::ok(LogoutResult { logout_url: None })).unwrap();
    assert_eq!(value["result"], json!({}));
}

#[tokio::test]
async fn callback_refreshes_jwks_cache_when_id_token_kid_rotates() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app(settings_for(&server), store.clone(), admins);
    let first = complete_login(&app, &server, &store).await;
    assert_eq!(first.response_status, StatusCode::FOUND);
    assert!(!first.session_id.is_empty());
    server.rotate_kid("rotated-key");
    let second = complete_login(&app, &server, &store).await;
    assert_eq!(second.response_status, StatusCode::FOUND);
    assert!(!second.session_id.is_empty());
    assert_ne!(first.id_token, second.id_token);
}

#[test]
fn unknown_kid_refresh_is_throttled() {
    let now = std::time::Instant::now();
    assert!(should_refresh_unknown_kid(None, now));
    assert!(!should_refresh_unknown_kid(
        Some(now),
        now + std::time::Duration::from_secs(29)
    ));
    assert!(should_refresh_unknown_kid(
        Some(now),
        now + UNKNOWN_KID_REFRESH_INTERVAL
    ));
}

#[test]
fn session_policy_resolves_persisted_values_and_defaults() {
    let values = std::collections::BTreeMap::from([
        (
            brainid_core::setting::security_setting_constants::SECURITY_BASIC_SESSION_VALID_TIME
                .to_string(),
            "3600".to_string(),
        ),
        (
            brainid_core::setting::security_setting_constants::SECURITY_SESSION_MAXIMUM.to_string(),
            "2".to_string(),
        ),
    ]);
    let policy =
        session_policy_from_settings(&crate::services::setting::MapSettings { values }).unwrap();
    assert_eq!(policy.valid_time_seconds, 3600);
    assert_eq!(policy.maximum, 2);
    let defaults = session_policy_from_settings(&crate::services::setting::MapSettings {
        values: std::collections::BTreeMap::new(),
    })
    .unwrap();
    assert_eq!(defaults.valid_time_seconds, 18000);
    assert_eq!(defaults.maximum, -1);
}

#[tokio::test]
async fn authorization_and_callback_use_the_configured_session_timeout() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app_with_session_policy(
        settings_for(&server),
        store.clone(),
        admins,
        FakeSessionPolicy::new(1200, -1),
    );
    let start = begin_authorization(&app, &server, "test-code").await;
    assert_eq!(
        store
            .saved_session(&start.session_id)
            .unwrap()
            .max_inactive_interval_seconds,
        1200
    );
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
    let new_session_id = cookie_session_id(&session_cookie_pair(&response));
    assert_eq!(
        store
            .saved_session(&new_session_id)
            .unwrap()
            .max_inactive_interval_seconds,
        1200
    );
}

#[tokio::test]
async fn callback_enforces_the_configured_session_maximum() {
    let server = FakeOidcServer::start().await;
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let app = build_app_with_session_policy(
        settings_for(&server),
        store.clone(),
        admins,
        FakeSessionPolicy::new(18000, 1),
    );
    let first = complete_login(&app, &server, &store).await;
    assert_eq!(first.response_status, StatusCode::FOUND);
    assert!(store.saved_session(&first.session_id).is_some());
    let second = complete_login(&app, &server, &store).await;
    assert_eq!(second.response_status, StatusCode::FOUND);
    assert!(store.saved_session(&first.session_id).is_none());
    assert!(store.registry_entry(&first.session_id).is_none());
    assert!(store.saved_session(&second.session_id).is_some());
}

fn ticket_callback_request(cookie: &str, ticket: &str, state: &str) -> Request<Body> {
    ticket_callback_request_with_provider_session_hash(cookie, ticket, state, None)
}

fn ticket_callback_request_with_provider_session_hash(
    cookie: &str,
    ticket: &str,
    state: &str,
    provider_session_hash: Option<&str>,
) -> Request<Body> {
    let mut serializer = url::form_urlencoded::Serializer::new(String::new());
    serializer.append_pair("ticket", ticket);
    serializer.append_pair("state", state);
    if let Some(provider_session_hash) = provider_session_hash {
        serializer.append_pair("provider_session_hash", provider_session_hash);
    }
    let query = serializer.finish();
    Request::builder()
        .method("GET")
        .uri(format!("{OIDC_CALLBACK_PATH}?{query}"))
        .header(header::COOKIE, cookie)
        .header(header::ACCEPT, ACCEPT_HTML)
        .body(Body::empty())
        .unwrap()
}

fn build_app_with_redis(
    settings: OidcClientSettings,
    store: Arc<MemoryOidcClientStore>,
    admins: Arc<FakeAdmins>,
    redis: redis::aio::ConnectionManager,
) -> Router {
    let pool = PgPoolOptions::new()
        .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
        .expect("lazy pool");
    let state = AppState {
        pool: pool.clone(),
        redis,
        rabbitmq: None,
        audit: brainid_audit::runtime::AuditRuntime::from_env(pool),
        identity_sources: Arc::new(std::sync::OnceLock::new()),
        oidc_client: OidcClientState::new(settings, store, admins),
    };
    Router::new()
        .merge(crate::oidc_client::router())
        .layer(middleware::from_fn(web::context_middleware))
        .with_state(state)
}

#[tokio::test]
async fn default_authorization_starts_oidc_and_stores_state() {
    let store = Arc::new(MemoryOidcClientStore::new());
    let admins = FakeAdmins::with_user(active_admin());
    let settings = OidcClientSettings::new(
        "https://auth.example.com",
        "https://mgt.example.com",
        "secret",
    );
    let app = build_app(settings.clone(), store.clone(), admins);
    let response = send(&app, get_request("/oauth2/authorization/mgt", ACCEPT_HTML)).await;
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
    assert_eq!(url.path(), "/connect/mgt/authorize");
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert_eq!(
        params.get("response_type").map(String::as_str),
        Some("code")
    );
    assert_eq!(params.get("client_id").map(String::as_str), Some("mgt"));
    assert_eq!(
        params.get("redirect_uri").map(String::as_str),
        Some(settings.redirect_uri().as_str())
    );
    let state = params.get("state").unwrap();
    assert_eq!(state.len(), 44);
    let cookie_value = session_cookie_pair(&response);
    let session_id = cookie_session_id(&cookie_value);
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
        "https://mgt.example.com",
        "secret",
    );
    let app = build_app(settings, store, FakeAdmins::with_user(active_admin()));
    let response = send(&app, get_request("/oauth2/authorization/mgt", ACCEPT_HTML)).await;
    let cookie_value = session_cookie_pair(&response);
    let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, cookie_value);
    let response = send(
        &app,
        ticket_callback_request(&cookie, "a-ticket", "wrong-state"),
    )
    .await;
    assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
}

#[tokio::test]
async fn ticket_callback_consumes_the_ticket_and_creates_an_mgt_session() {
    let Ok(redis_url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
        return;
    };
    let client = redis::Client::open(redis_url).expect("redis url");
    let redis = redis::aio::ConnectionManager::new(client)
        .await
        .expect("redis manager");
    let login_id = format!("ticket-admin-{}", uuid::Uuid::new_v4());
    let mut admin = active_admin();
    admin.base.id = Some(login_id.clone());
    admin.username = Some("ticket-admin".to_string());
    let admins = FakeAdmins::with_user(admin);
    let store = Arc::new(MemoryOidcClientStore::new());
    let settings = OidcClientSettings::new(
        "https://auth.example.com",
        "https://mgt.example.com",
        "secret",
    );
    let service = settings.redirect_uri();
    let app = build_app_with_redis(settings, store.clone(), admins.clone(), redis.clone());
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
            .validate_ticket(&ticket, "https://other.example.com/login/oauth2/code/mgt")
            .await
            .is_err()
    );

    let response = send(&app, get_request("/oauth2/authorization/mgt", ACCEPT_HTML)).await;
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
    let cookie_value = session_cookie_pair(&response);
    let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, cookie_value);
    let old_session_id = cookie_session_id(&cookie_value);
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
    let new_cookie_value = session_cookie_pair(&response);
    let new_session_id = cookie_session_id(&new_cookie_value);
    assert_ne!(new_session_id, old_session_id);
    assert!(store.load_session(&old_session_id).await.unwrap().is_none());
    let session = store.load_session(&new_session_id).await.unwrap().unwrap();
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
    assert_eq!(admins.updates().len(), 1);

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
    // An untrusted peer cannot spoof the forwarded header.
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
