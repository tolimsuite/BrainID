use std::process::{Child, Command, Stdio};
use std::time::{Duration, Instant};

use serde_json::Value;

const AUTH_COOKIE: &str =
    "__Secure-Session-Cookie-44wiygwj=v1.YXV0aD0yOTBiZDhjNy0xM2U3LTRmMWEtYmM1Yi02ZTVjODRiYzU3Mzc";
const SESSION_ID: &str = "290bd8c7-13e7-4f1a-bc5b-6e5c84bc5737";
const INTERNAL_JWK_KEY: &str = "brainid:brainid:oidc:internal:jwk";
const INTERNAL_JWK: &str = include_str!("fixtures/internal_jwk.json");

struct TestServer {
    child: Child,
    base: String,
}

impl Drop for TestServer {
    fn drop(&mut self) {
        let _ = self.child.kill();
        let _ = self.child.wait();
    }
}

fn free_port() -> u16 {
    std::net::TcpListener::bind("127.0.0.1:0")
        .expect("bind ephemeral port")
        .local_addr()
        .expect("local addr")
        .port()
}

async fn wait_ready(http: &reqwest::Client, base: &str) {
    let deadline = Instant::now() + Duration::from_secs(90);
    loop {
        let ready = http
            .get(format!("{base}/actuator/health/readiness"))
            .send()
            .await
            .is_ok_and(|response| response.status().is_success());
        if ready {
            return;
        }
        if Instant::now() >= deadline {
            panic!("brainid-auth did not become ready at {base}");
        }
        tokio::time::sleep(Duration::from_millis(200)).await;
    }
}

async fn send(_http: &reqwest::Client, request: reqwest::RequestBuilder) -> (u16, Value) {
    let response = request
        .send()
        .await
        .expect("request to brainid-auth failed");
    let status = response.status().as_u16();
    let body = response
        .json::<Value>()
        .await
        .expect("response body must be JSON");
    (status, body)
}

#[tokio::test(flavor = "multi_thread")]
async fn auth_http_contract() {
    if brainid_support::config::var("BRAINID_HTTP_SMOKE").as_deref() != Ok("1") {
        return;
    }

    let redis_client =
        redis::Client::open(brainid_core::config::redis_url()).expect("create Redis client");
    let mut redis = redis_client
        .get_multiplexed_async_connection()
        .await
        .expect("connect to Redis for the auth session fixture");
    let session_connection = redis::aio::ConnectionManager::new(redis_client)
        .await
        .expect("connect to Redis for the bd-token session fixture");
    let session_store = brainid_bd_token::session::SessionStore::from_redis(session_connection);
    session_store
        .set_attribute(
            SESSION_ID,
            "brainid.auth.authentication",
            serde_json::json!({"authenticated": true, "needChangePassword": false}),
        )
        .await
        .expect("seed auth session attribute");
    session_store
        .establish_login(
            SESSION_ID,
            "http-contract-user",
            Some(serde_json::json!({"username": "http-contract-user"})),
        )
        .await
        .expect("seed bd-token auth session");
    redis::cmd("SET")
        .arg(INTERNAL_JWK_KEY)
        .arg(INTERNAL_JWK.trim())
        .query_async::<()>(&mut redis)
        .await
        .expect("seed the internal JWK");

    let port = free_port();
    let base = format!("http://127.0.0.1:{port}");
    let workspace_root = std::path::Path::new(env!("CARGO_MANIFEST_DIR"))
        .parent()
        .and_then(std::path::Path::parent)
        .expect("workspace root");
    let mut command = Command::new(env!("CARGO_BIN_EXE_brainid-auth"));
    command
        .current_dir(workspace_root)
        .env("PORT", port.to_string())
        .env("BRAINID_SERVER_AUTHPUBLICBASEURL", &base)
        .env("BRAINID_SESSION_COOKIE_SECURE", "false")
        .env("BRAINID_SESSION_COOKIE_SAME_SITE", "lax")
        .env("BRAINID_SCHEDULER_ENABLED", "false")
        .stdout(Stdio::null())
        .stderr(Stdio::null());
    if std::env::var_os("BRAINID_AUTH_UC_CLIENT_SECRET").is_none() {
        command.env("BRAINID_AUTH_UC_CLIENT_SECRET", "changemechangeme");
    }
    if std::env::var_os("BRAINID_AUTH_MGT_CLIENT_SECRET").is_none() {
        command.env("BRAINID_AUTH_MGT_CLIENT_SECRET", "changemechangeme");
    }
    let child = command.spawn().expect("spawn brainid-auth");
    let server = TestServer {
        child,
        base: base.clone(),
    };
    let http = reqwest::Client::builder()
        .redirect(reqwest::redirect::Policy::none())
        .build()
        .expect("build HTTP client");
    wait_ready(&http, &server.base).await;

    let api = "/apis/brainid.tolim.cn/v1";

    let (status, body) = send(&http, http.get(format!("{base}{api}/login/config"))).await;
    assert_eq!(status, 200);
    assert_eq!(body["success"], Value::Bool(true));

    let (status, body) = send(
        &http,
        http.get(format!("{base}{api}/public_secret?type=login")),
    )
    .await;
    assert_eq!(status, 200);
    assert!(body["result"]["secret"].is_string());

    let (status, body) = send(&http, http.get(format!("{base}/connect/jwks"))).await;
    assert_eq!(status, 200);
    assert!(!body["keys"].as_array().expect("keys array").is_empty());

    let (status, _) = send(
        &http,
        http.get(format!("{base}/.well-known/openid-configuration")),
    )
    .await;
    assert_eq!(status, 404);

    let (status, body) = send(&http, http.get(format!("{base}/actuator/health"))).await;
    assert_eq!(status, 200);
    assert_eq!(body["status"], Value::String("UP".into()));

    let (status, body) = send(&http, http.get(format!("{base}/actuator/health/readiness"))).await;
    assert_eq!(status, 200);
    assert_eq!(body["status"], Value::String("UP".into()));

    let (status, body) = send(
        &http,
        http.get(format!("{base}{api}/session/current_status")),
    )
    .await;
    assert_eq!(status, 200);
    assert_eq!(body["result"]["authenticated"], Value::Bool(false));

    let (status, body) = send(
        &http,
        http.get(format!("{base}{api}/session/current_status"))
            .header(reqwest::header::COOKIE, AUTH_COOKIE),
    )
    .await;
    assert_eq!(status, 200);
    assert_eq!(body["result"]["authenticated"], Value::Bool(true));

    let (status, body) = send(&http, http.post(format!("{base}{api}/logout"))).await;
    assert_eq!(status, 403);
    assert_eq!(body["status"], Value::from(403));

    let (status, body) = send(
        &http,
        http.post(format!("{base}{api}/logout"))
            .header(
                reqwest::header::COOKIE,
                "__Host-Csrf-Cookie-9gw1t3s3=csrf-negative-token",
            )
            .header("brainid-csrf", "wrong-token"),
    )
    .await;
    assert_eq!(status, 403);
    assert_eq!(body["status"], Value::from(403));

    let (status, _) = send(
        &http,
        http.post(format!("{base}{api}/login"))
            .header(reqwest::header::CONTENT_TYPE, "application/json")
            .body("{}"),
    )
    .await;
    assert_eq!(status, 403);

    let (status, _) = send(&http, http.post(format!("{base}/connect/nope/whatever"))).await;
    assert_eq!(status, 403);

    let ds = brainid_core::config::DataSourceConfig::from_env();
    let connect_options = ds
        .url
        .parse::<sqlx::postgres::PgConnectOptions>()
        .expect("valid auth test database url")
        .username(&ds.username)
        .password(&ds.password);
    let pool = sqlx::postgres::PgPoolOptions::new()
        .max_connections(1)
        .connect_with(connect_options)
        .await
        .expect("connect to auth test database");
    let provider_id = uuid::Uuid::new_v4().to_string();
    let provider_code = format!("http-contract-feishu-{}", &provider_id[..8]);
    sqlx::query(
        "INSERT INTO brainid_identity_provider (id_, name_, code_, type_, config_, category_, is_enabled, is_displayed, create_by, update_by, is_deleted) VALUES ($1, $2, $3, $4, $5::json, $6, TRUE, TRUE, 'http-contract', 'http-contract', FALSE)",
    )
    .bind(&provider_id)
    .bind("HTTP contract Feishu")
    .bind(&provider_code)
    .bind("feishu_oauth")
    .bind(r#"{"appId":"test-app-id","appSecret":"test-app-secret"}"#)
    .bind("enterprise")
    .execute(&pool)
    .await
    .expect("seed identity provider");
    let response = http
        .get(format!("{base}{api}/authn/feishu_oauth/{provider_code}"))
        .header(reqwest::header::ACCEPT, "text/html")
        .send()
        .await
        .expect("request identity provider redirect");
    let status = response.status().as_u16();
    let location = response
        .headers()
        .get(reqwest::header::LOCATION)
        .and_then(|value| value.to_str().ok())
        .unwrap_or_default()
        .to_string();
    sqlx::query("DELETE FROM brainid_identity_provider WHERE id_ = $1")
        .bind(&provider_id)
        .execute(&pool)
        .await
        .expect("remove seeded identity provider");
    assert_eq!(status, 302);
    assert!(
        location.starts_with("https://passport.feishu.cn/suite/passport/oauth/authorize?"),
        "unexpected identity provider redirect: {location}"
    );

    let oidc_fixture = format!("http-contract-oidc-{}", &provider_id[..8]);
    let oidc_app_id = format!("http-contract-app-{}", &provider_id[..8]);
    let oidc_config_id = format!("http-contract-config-{}", &provider_id[..8]);
    let oidc_cert_id = format!("http-contract-cert-{}", &provider_id[..8]);
    let oidc_client_id = format!("http-contract-client-{}", &provider_id[..8]);
    let oidc_redirect_uri = "http://localhost:1989/login/oauth2/code/http-contract";
    let (private_key, public_key) =
        brainid_support::crypto::generate_rsa_key_pair(2048).expect("generate app signing key");
    let private_pem =
        brainid_support::util::cert::encode_pem_private_key(&private_key).expect("private pem");
    let public_pem =
        brainid_support::util::cert::encode_pem_public_key(&public_key).expect("public pem");
    sqlx::query(
        "INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, protocol_, type_, template_, authorization_type, is_configured, is_enabled, logout_notification_url, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, 'HTTP Contract OIDC', $2, $3, 'http-contract-secret', 'OIDC', 'standard', 'oidc', 'all_access', TRUE, TRUE, 'http://127.0.0.1:1990/connect/logout', 'http-contract', CURRENT_TIMESTAMP, 'http-contract', CURRENT_TIMESTAMP, FALSE)",
    )
    .bind(&oidc_app_id)
    .bind(&oidc_fixture)
    .bind(&oidc_client_id)
    .execute(&pool)
    .await
    .expect("seed unified login app");
    sqlx::query(
        "INSERT INTO brainid_app_oidc_config (id_, app_id, client_auth_methods, auth_grant_types, response_types, redirect_uris, post_logout_redirect_uris, grant_scopes, require_auth_consent, require_proof_key, reuse_refresh_token, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3::json, $4::json, $5::json, $6, $7, $8::json, FALSE, TRUE, TRUE, 'http-contract', CURRENT_TIMESTAMP, 'http-contract', CURRENT_TIMESTAMP, FALSE)",
    )
    .bind(&oidc_config_id)
    .bind(&oidc_app_id)
    .bind(r#"["client_secret_basic","client_secret_post"]"#)
    .bind(r#"["authorization_code","refresh_token"]"#)
    .bind(r#"["code"]"#)
    .bind(format!(r#"["{oidc_redirect_uri}"]"#))
    .bind(r#"["http://localhost:1989/logout"]"#)
    .bind(r#"["openid","profile","email","phone"]"#)
    .execute(&pool)
    .await
    .expect("seed unified login oidc config");
    sqlx::query(
        "INSERT INTO brainid_app_cert (id_, app_id, sign_algo, key_long, private_key, public_key, using_type, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, 'SHA256WITHRSA', '2048', $3, $4, 'oidc_jwk', 'http-contract', CURRENT_TIMESTAMP, 'http-contract', CURRENT_TIMESTAMP, FALSE)",
    )
    .bind(&oidc_cert_id)
    .bind(&oidc_app_id)
    .bind(&private_pem)
    .bind(&public_pem)
    .execute(&pool)
    .await
    .expect("seed unified login app cert");
    let unified_login_uri = format!(
        "{base}/connect/{oidc_fixture}/login?response_type=code&client_id={oidc_client_id}&redirect_uri=http%3A%2F%2Flocalhost%3A1989%2Flogin%2Foauth2%2Fcode%2Fhttp-contract&scope=openid%20profile&state=http-contract-state&code_challenge={}&code_challenge_method=S256",
        "a".repeat(43)
    );
    let response = http
        .get(&unified_login_uri)
        .send()
        .await
        .expect("request unified login entry");
    let status = response.status().as_u16();
    let location = response
        .headers()
        .get(reqwest::header::LOCATION)
        .and_then(|value| value.to_str().ok())
        .unwrap_or_default()
        .to_string();
    let set_cookies: Vec<String> = response
        .headers()
        .get_all(reqwest::header::SET_COOKIE)
        .iter()
        .filter_map(|value| value.to_str().ok())
        .map(str::to_string)
        .collect();
    sqlx::query("DELETE FROM brainid_app_cert WHERE id_ = $1")
        .bind(&oidc_cert_id)
        .execute(&pool)
        .await
        .expect("remove unified login app cert");
    sqlx::query("DELETE FROM brainid_app_oidc_config WHERE id_ = $1")
        .bind(&oidc_config_id)
        .execute(&pool)
        .await
        .expect("remove unified login oidc config");
    sqlx::query("DELETE FROM brainid_app WHERE id_ = $1")
        .bind(&oidc_app_id)
        .execute(&pool)
        .await
        .expect("remove unified login app");
    assert_eq!(
        status, 302,
        "unified login must dispatch without a path extraction failure"
    );
    assert_eq!(location, format!("{base}/login"));
    assert!(
        set_cookies.iter().any(
            |cookie| cookie.contains("__Secure-Session-Cookie-44wiygwj=")
                && cookie.contains("; Secure")
        ),
        "unified login must create the login session with Secure: {set_cookies:?}"
    );
    session_store
        .delete_session(SESSION_ID)
        .await
        .expect("remove seeded bd-token auth session");
}
