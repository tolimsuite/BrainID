mod common;

use std::collections::HashMap;
use std::sync::Arc;
use std::sync::atomic::{AtomicU64, Ordering};

use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_oapi_sdk::{
    BrainIDConfig, BrainIDError, ClockFn, InMemoryPendingLoginStore, PendingLogin,
    PendingLoginStore, compute_test_proof, pkce_s256_challenge, verify_test_proof,
};
use hmac::{Hmac, KeyInit, Mac};
use serde_json::json;
use sha2::{Digest, Sha256};
use url::Url;

use common::{APP_CODE, CLIENT_ID, build_auth, test_config};

#[test]
fn config_defaults_and_derived_urls() {
    let mut config = test_config("https://auth.example.com/");
    config.app_code = "myapp".to_string();
    config.client_id = "cid".to_string();
    config.client_secret = "csecret".to_string();
    config.redirect_uri = "https://app.example.com/cb".to_string();
    config.post_logout_redirect_uri = "https://app.example.com/bye".to_string();

    let config = config.validated().unwrap();
    assert_eq!(config.auth_base_url, "https://auth.example.com");
    assert_eq!(config.issuer(), "https://auth.example.com/connect/myapp");
    assert_eq!(
        config.authorization_endpoint(),
        "https://auth.example.com/connect/myapp/authorize"
    );
    assert_eq!(
        config.token_endpoint(),
        "https://auth.example.com/connect/myapp/token"
    );
    assert_eq!(
        config.app_jwks_uri(),
        "https://auth.example.com/connect/myapp/jwks"
    );
    assert_eq!(
        config.userinfo_endpoint(),
        "https://auth.example.com/connect/myapp/userinfo"
    );
    assert_eq!(
        config.introspection_endpoint(),
        "https://auth.example.com/connect/myapp/introspect"
    );
    assert_eq!(
        config.revocation_endpoint(),
        "https://auth.example.com/connect/myapp/revoke"
    );
    assert_eq!(
        config.end_session_endpoint(),
        "https://auth.example.com/connect/logout"
    );
    assert_eq!(
        config.logout_jwks_uri(),
        "https://auth.example.com/connect/jwks"
    );
    assert_eq!(
        config.openapi_base_url(),
        "https://auth.example.com/apis/brainid.tolim.cn/v1"
    );
    assert_eq!(
        config.logout_notification_path(),
        "/logout/connect/back-channel/myapp"
    );
    assert_eq!(config.rabbitmq_queue(), "brainid.logout.myapp");
    assert_eq!(config.rabbitmq_exchange, "brainid.events");
    assert_eq!(config.rabbitmq_routing_key, "brainid.logout.notification");
    assert_eq!(config.login_path, "/auth/login");
    assert_eq!(config.callback_path, "/auth/callback");
    assert_eq!(config.logout_path, "/logout");
    assert_eq!(config.session_check_path, "/auth/session-check");
    assert_eq!(config.session_cookie_name, "brainid_session");
    assert_eq!(config.session_ttl_seconds, 18000);
    assert_eq!(config.pending_login_ttl_seconds, 600);
    assert_eq!(config.clock_skew_seconds, 60);
    assert_eq!(config.jwks_cache_ttl_seconds, 300);
    assert_eq!(config.revocation_ttl_seconds, 86400);
    assert_eq!(config.http_timeout_seconds, 10);
    assert!(!config.introspection_enabled);
    assert_eq!(
        config.scopes,
        vec!["openid", "profile", "email", "phone"]
    );
    assert!(config.cookie_secure());

    // Debug output must not expose the client secret.
    let debug = format!("{config:?}");
    assert!(!debug.contains("csecret"));
    assert!(debug.contains("<redacted>"));
}

#[test]
fn config_internal_urls_and_overrides() {
    let mut config = test_config("https://auth.example.com");
    config.auth_internal_base_url = "https://internal.svc/".to_string();
    config.openapi_base_url = "https://api.internal/oapi/".to_string();
    config.logout_jwks_uri = "https://jwks.internal/custom/".to_string();
    let config = config.validated().unwrap();

    assert_eq!(
        config.token_endpoint(),
        "https://internal.svc/connect/demo/token"
    );
    assert_eq!(
        config.app_jwks_uri(),
        "https://internal.svc/connect/demo/jwks"
    );
    assert_eq!(
        config.userinfo_endpoint(),
        "https://internal.svc/connect/demo/userinfo"
    );
    assert_eq!(
        config.introspection_endpoint(),
        "https://internal.svc/connect/demo/introspect"
    );
    assert_eq!(
        config.revocation_endpoint(),
        "https://internal.svc/connect/demo/revoke"
    );
    assert_eq!(
        config.issuer(),
        "https://auth.example.com/connect/demo"
    );
    assert_eq!(
        config.authorization_endpoint(),
        "https://auth.example.com/connect/demo/authorize"
    );
    assert_eq!(
        config.end_session_endpoint(),
        "https://auth.example.com/connect/logout"
    );
    assert_eq!(config.logout_jwks_uri(), "https://jwks.internal/custom");
    assert_eq!(config.openapi_base_url(), "https://api.internal/oapi");
    assert!(config.logout_jwks_uri_explicit());

    let mut internal_only = test_config("https://auth.example.com");
    internal_only.auth_internal_base_url = "http://internal.local:1990/".to_string();
    let internal_only = internal_only.validated().unwrap();
    assert_eq!(
        internal_only.logout_jwks_uri(),
        "http://internal.local:1990/connect/jwks"
    );
    assert!(!internal_only.logout_jwks_uri_explicit());

    let mut custom_cookie = test_config("https://auth.example.com");
    custom_cookie.cookie_secure = Some(false);
    assert!(!custom_cookie.cookie_secure());
    let http_config = test_config("http://auth.example.com");
    assert!(!http_config.cookie_secure());
    let mut secure_override = http_config.clone();
    secure_override.cookie_secure = Some(true);
    assert!(secure_override.cookie_secure());

    let mut custom_paths = test_config("http://auth.example.com");
    custom_paths.logout_notification_path = "/custom/slo".to_string();
    custom_paths.rabbitmq_queue = "custom.queue".to_string();
    custom_paths.scopes = vec!["openid".to_string()];
    assert_eq!(custom_paths.logout_notification_path(), "/custom/slo");
    assert_eq!(custom_paths.rabbitmq_queue(), "custom.queue");
    assert_eq!(custom_paths.scopes_string(), "openid");
}

#[test]
fn config_validation_failures() {
    let base = test_config("https://auth.example.com");
    assert!(base.validate().is_ok());

    for field in [
        "auth_base_url",
        "app_code",
        "client_id",
        "client_secret",
        "redirect_uri",
        "post_logout_redirect_uri",
    ] {
        let mut config = base.clone();
        match field {
            "auth_base_url" => config.auth_base_url.clear(),
            "app_code" => config.app_code.clear(),
            "client_id" => config.client_id.clear(),
            "client_secret" => config.client_secret.clear(),
            "redirect_uri" => config.redirect_uri.clear(),
            "post_logout_redirect_uri" => config.post_logout_redirect_uri.clear(),
            _ => unreachable!(),
        }
        let error = config.validate().unwrap_err();
        assert!(
            matches!(error, BrainIDError::ConfigError(_)),
            "field {field} should fail validation"
        );
    }

    type ConfigMutation = Box<dyn Fn(&mut BrainIDConfig)>;
    let invalid_cases: Vec<ConfigMutation> = vec![
        Box::new(|c| c.auth_base_url = "ftp://auth.example.com".to_string()),
        Box::new(|c| c.auth_base_url = "not a url".to_string()),
        Box::new(|c| c.auth_internal_base_url = "not a url".to_string()),
        Box::new(|c| c.openapi_base_url = "ftp://api.example.com".to_string()),
        Box::new(|c| c.logout_jwks_uri = "not a url".to_string()),
        Box::new(|c| c.redirect_uri = "/relative".to_string()),
        Box::new(|c| c.post_logout_redirect_uri = "relative".to_string()),
        Box::new(|c| c.rabbitmq_url = "not a url".to_string()),
        Box::new(|c| c.scopes.push(String::new())),
    ];
    for mutate in invalid_cases {
        let mut config = base.clone();
        mutate(&mut config);
        assert!(matches!(
            config.validate().unwrap_err(),
            BrainIDError::ConfigError(_)
        ));
    }

    let parsed = BrainIDConfig::from_json_str(
        r#"{
            "authBaseUrl": "https://auth.example.com/",
            "appCode": "demo",
            "clientId": "client-1",
            "clientSecret": "secret-value",
            "redirectUri": "http://localhost/app/callback",
            "postLogoutRedirectUri": "http://localhost/after-logout"
        }"#,
    )
    .unwrap();
    assert_eq!(parsed.app_code, "demo");
    assert!(BrainIDConfig::from_json_str("not json").is_err());
    assert!(BrainIDConfig::from_json_str("{}").is_err());
}

#[tokio::test]
async fn start_login_builds_complete_pkce_url_and_pending_state() {
    let stores = build_auth(test_config("https://auth.example.com"));
    let start = stores
        .auth
        .start_login(Some("/dashboard?tab=1"))
        .await
        .unwrap();
    let url = Url::parse(&start.url).unwrap();
    assert_eq!(url.origin().ascii_serialization(), "https://auth.example.com");
    assert_eq!(url.path(), "/connect/demo/authorize");
    let params: HashMap<String, String> = url.query_pairs().into_owned().collect();
    assert_eq!(params.get("response_type").map(String::as_str), Some("code"));
    assert_eq!(params.get("client_id").map(String::as_str), Some(CLIENT_ID));
    assert_eq!(
        params.get("redirect_uri").map(String::as_str),
        Some("http://localhost/app/callback")
    );
    assert_eq!(
        params.get("scope").map(String::as_str),
        Some("openid profile email phone")
    );
    assert_eq!(params.get("state").map(String::as_str), Some(start.state.as_str()));
    assert_eq!(params.get("code_challenge_method").map(String::as_str), Some("S256"));
    assert!(!params.get("nonce").unwrap().is_empty());

    let pending = stores
        .pending
        .peek_pending_login(&start.state)
        .await
        .unwrap()
        .expect("pending login saved");
    assert_eq!(pending.state, start.state);
    assert_eq!(Some(&pending.nonce), params.get("nonce"));
    assert_eq!(pending.redirect_after, "/dashboard?tab=1");
    assert!(pending.created_at > 0);
    assert!(pending.code_verifier.len() >= 43 && pending.code_verifier.len() <= 128);
    assert!(pending
        .code_verifier
        .chars()
        .all(|c| c.is_ascii_alphanumeric() || matches!(c, '-' | '.' | '_' | '~')));

    let challenge = params.get("code_challenge").unwrap();
    assert_eq!(challenge, &pkce_s256_challenge(&pending.code_verifier));
    let digest = Sha256::digest(pending.code_verifier.as_bytes());
    assert_eq!(challenge, &URL_SAFE_NO_PAD.encode(digest));

    // Every login produces fresh random state/nonce/verifier.
    let second = stores.auth.start_login(None).await.unwrap();
    assert_ne!(second.state, start.state);
    let pending_second = stores
        .pending
        .peek_pending_login(&second.state)
        .await
        .unwrap()
        .unwrap();
    assert_ne!(pending_second.nonce, pending.nonce);
    assert_ne!(pending_second.code_verifier, pending.code_verifier);

    // State is consumed exactly once.
    let first_consume = stores
        .pending
        .consume_pending_login(&start.state)
        .await
        .unwrap();
    assert_eq!(first_consume.as_ref(), Some(&pending));
    assert!(stores
        .pending
        .consume_pending_login(&start.state)
        .await
        .unwrap()
        .is_none());
    assert!(stores
        .pending
        .consume_pending_login(&second.state)
        .await
        .unwrap()
        .is_some());
}

#[tokio::test]
async fn start_login_rejects_unsafe_redirect_after() {
    let stores = build_auth(test_config("https://auth.example.com"));
    let unsafe_targets = [
        "https://evil.example/path",
        "//evil.example/path",
        "javascript:alert(1)",
        "relative/path",
        "/\\evil.example",
        "",
        "/ok\nInjected: yes",
    ];
    for target in unsafe_targets {
        let start = stores.auth.start_login(Some(target)).await.unwrap();
        let pending = stores
            .pending
            .peek_pending_login(&start.state)
            .await
            .unwrap()
            .unwrap();
        assert_eq!(pending.redirect_after, "/", "target {target:?} must fall back");
    }
    let start = stores
        .auth
        .start_login(Some("/safe/path?q=http://example.com"))
        .await
        .unwrap();
    let pending = stores
        .pending
        .peek_pending_login(&start.state)
        .await
        .unwrap()
        .unwrap();
    assert_eq!(pending.redirect_after, "/safe/path?q=http://example.com");
}

#[tokio::test]
async fn pending_login_store_ttl_and_atomic_consume() {
    let clock = Arc::new(AtomicU64::new(1000));
    let clock_ref = clock.clone();
    let clock_fn: ClockFn = Arc::new(move || clock_ref.load(Ordering::SeqCst));
    let store = InMemoryPendingLoginStore::with_clock(clock_fn);
    let pending = PendingLogin {
        state: "state-1".to_string(),
        nonce: "nonce".to_string(),
        code_verifier: "verifier".to_string(),
        redirect_after: "/".to_string(),
        created_at: 1000,
        request_id: String::new(),
        state_cookie_hash: String::new(),
    };
    store.save_pending_login(pending.clone(), 10).await.unwrap();
    clock.store(1009, Ordering::SeqCst);
    assert_eq!(
        store.consume_pending_login("state-1").await.unwrap(),
        Some(pending.clone())
    );
    assert!(store.consume_pending_login("state-1").await.unwrap().is_none());

    store.save_pending_login(pending.clone(), 10).await.unwrap();
    clock.store(1019, Ordering::SeqCst);
    assert!(store.consume_pending_login("state-1").await.unwrap().is_none());
    assert!(store.is_empty().await.unwrap());
}

#[test]
fn test_proof_computation_and_constant_time_verification() {
    let jti = "jti-123";
    let secret = "secret-value";
    let proof = compute_test_proof(jti, secret);
    let mut mac = Hmac::<Sha256>::new_from_slice(secret.as_bytes()).unwrap();
    mac.update(jti.as_bytes());
    let expected: String = mac
        .finalize()
        .into_bytes()
        .iter()
        .map(|byte| format!("{byte:02x}"))
        .collect();
    assert_eq!(proof, expected);
    assert_eq!(proof.len(), 64);
    assert!(proof.chars().all(|c| c.is_ascii_hexdigit() && !c.is_ascii_uppercase()));
    assert!(verify_test_proof(&proof, jti, secret));
    assert!(!verify_test_proof(&proof, "other-jti", secret));
    assert!(!verify_test_proof(&proof, jti, "other-secret"));
    assert!(!verify_test_proof(&proof.to_uppercase(), jti, secret));
    assert!(!verify_test_proof("", jti, secret));
}

#[test]
fn config_serialization_and_public_types_are_usable() {
    let config = test_config("https://auth.example.com");
    let config_json = json!({
        "auth_base_url": config.auth_base_url,
        "app_code": config.app_code,
        "client_id": config.client_id,
        "client_secret": config.client_secret,
        "redirect_uri": config.redirect_uri,
        "post_logout_redirect_uri": config.post_logout_redirect_uri,
    });
    let parsed: BrainIDConfig = serde_json::from_value(config_json).unwrap();
    assert_eq!(parsed.app_code, APP_CODE);
    assert_eq!(parsed.scopes.len(), 4);
}
