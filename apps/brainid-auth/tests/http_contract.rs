//! Rust-native HTTP contract smoke test for the auth application.
//!
//! Runs only when `BRAINID_HTTP_SMOKE=1`; the surrounding `verify-all.sh` workflow starts the
//! PostgreSQL/Redis middleware and bootstraps the database first.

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
    let session_key = format!("brainid:auth:session:sessions:{SESSION_ID}");
    let session = r#"{"attributes":{"brainid.auth.authentication":{"authenticated":true,"needChangePassword":false}}}"#;
    redis::cmd("SET")
        .arg(&session_key)
        .arg(session)
        .arg("EX")
        .arg(86400)
        .query_async::<()>(&mut redis)
        .await
        .expect("seed the auth session");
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

    let (status, body) = send(
        &http,
        http.get(format!("{base}/.well-known/openid-configuration")),
    )
    .await;
    assert_eq!(status, 200);
    assert_eq!(body["issuer"], Value::String(base.clone()));

    let (status, body) = send(&http, http.get(format!("{base}/oauth2/jwks"))).await;
    assert_eq!(status, 200);
    assert!(!body["keys"].as_array().expect("keys array").is_empty());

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

    let (status, _) = send(
        &http,
        http.post(format!("{base}{api}/authorize/nope/oidc/whatever")),
    )
    .await;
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
}
