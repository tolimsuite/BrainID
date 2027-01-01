pub mod app_account;
pub mod authentication;
pub mod cas_hosting;
pub mod consent;
pub mod csrf_policy;
pub mod error;
pub mod form_hosting;
pub mod jwt_hosting;
pub mod logout_notification;
pub mod oidc_client;
pub mod protocol;
pub mod protocol_audit;
pub mod protocol_support;
pub mod saml_hosting;
pub mod session;
pub mod user;

#[cfg(test)]
pub(crate) mod test_support;

use std::sync::{Arc, RwLock};

use axum::Router;
use axum::extract::FromRef;
use axum::middleware;
use axum::routing::{any, get};
use brainid_core::context::ServerProperties;
use redis::aio::ConnectionManager;
use sqlx::PgPool;

#[derive(Clone)]
pub struct AppState {
    pub pool: PgPool,
    pub redis: ConnectionManager,
    pub saml_replay: Arc<dyn brainid_protocol_saml::replay::SamlReplayCache>,
    pub oidc_client: oidc_client::OidcClientState,
    pub rabbitmq: Option<brainid_core::message::rabbitmq::RabbitMqPublisherFactory>,
    pub audit: brainid_audit::runtime::AuditRuntime,
    pub protocol_session_limiter: Arc<protocol_support::AnonymousSessionLimiter>,
    pub consent: Arc<dyn consent::ConsentService>,
}

static AUTH_PUBLIC_BASE_URL_CACHE: RwLock<Option<String>> = RwLock::new(None);

fn compute_auth_public_base_url() -> String {
    let server = ServerProperties::from_env();
    let configured = brainid_support::config::var("brainid.server.auth-public-base-url")
        .or_else(|_| brainid_support::config::var("BRAINID_SERVER_AUTHPUBLICBASEURL"))
        .unwrap_or(server.auth_public_base_url);
    if configured.trim().is_empty() {
        "http://localhost:1990".to_string()
    } else {
        configured.trim().trim_end_matches('/').to_string()
    }
}

pub fn auth_public_base_url() -> String {
    if let Some(cached) = AUTH_PUBLIC_BASE_URL_CACHE
        .read()
        .unwrap_or_else(|poisoned| poisoned.into_inner())
        .as_ref()
    {
        return cached.clone();
    }
    let computed = compute_auth_public_base_url();
    let mut cache = AUTH_PUBLIC_BASE_URL_CACHE
        .write()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    cache.get_or_insert(computed).clone()
}

#[cfg(test)]
pub(crate) fn reset_auth_public_base_url_cache() {
    *AUTH_PUBLIC_BASE_URL_CACHE
        .write()
        .unwrap_or_else(|poisoned| poisoned.into_inner()) = None;
}

pub fn router<S>() -> Router<S>
where
    S: Clone + Send + Sync + 'static,
    AppState: FromRef<S>,
{
    Router::new()
        .route(
            "/connect/{appCode}/cas/{*rest}",
            any(cas_hosting::cas_dispatch),
        )
        .route(
            "/connect/{appCode}/form/sso",
            get(form_hosting::form_dispatch).post(form_hosting::form_dispatch),
        )
        .route(
            "/connect/{appCode}/form/initiator",
            get(form_hosting::form_dispatch).post(form_hosting::form_dispatch),
        )
        .route(
            "/connect/{appCode}/jwt/sso",
            get(jwt_hosting::jwt_sso_dispatch).post(jwt_hosting::jwt_sso_dispatch),
        )
        .route(
            "/connect/{appCode}/jwt/initiator",
            get(jwt_hosting::jwt_sso_dispatch).post(jwt_hosting::jwt_sso_dispatch),
        )
        .route(
            "/connect/{appCode}/jwt/slo",
            get(jwt_hosting::jwt_slo_dispatch).post(jwt_hosting::jwt_slo_dispatch),
        )
        .route(
            "/connect/{appCode}/saml/metadata",
            get(saml_hosting::saml_metadata_dispatch),
        )
        .route(
            "/connect/{appCode}/saml/sso",
            get(saml_hosting::saml_sso_dispatch).post(saml_hosting::saml_sso_dispatch),
        )
        .route(
            "/connect/{appCode}/saml/slo",
            get(saml_hosting::saml_slo_dispatch).post(saml_hosting::saml_slo_dispatch),
        )
        .route(
            "/connect/{appCode}/saml/slo/init",
            get(saml_hosting::saml_slo_init_dispatch).post(saml_hosting::saml_slo_init_dispatch),
        )
        .layer(middleware::from_fn(error::path_middleware))
}

#[cfg(test)]
pub(crate) fn test_state_with_store(store: Arc<dyn oidc_client::OidcClientStore>) -> AppState {
    let pool = sqlx::postgres::PgPoolOptions::new()
        .acquire_timeout(std::time::Duration::from_millis(100))
        .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
        .expect("lazy pool");
    let client = redis::Client::open("redis://127.0.0.1:1").expect("redis client");
    let redis = client
        .get_connection_manager_lazy(redis::aio::ConnectionManagerConfig::new())
        .expect("lazy connection manager");
    let protocol_session_limiter = Arc::new(protocol_support::AnonymousSessionLimiter::new(
        redis.clone(),
    ));
    AppState {
        audit: brainid_audit::runtime::AuditRuntime::from_env(pool.clone()),
        pool,
        redis,
        saml_replay: Arc::new(saml_hosting::RedisSamlReplayCache::new(
            "redis://127.0.0.1:1",
        )),
        oidc_client: oidc_client::OidcClientState::new(store),
        rabbitmq: None,
        protocol_session_limiter,
        consent: Arc::new(consent::MemoryConsentService::new()),
    }
}

#[cfg(test)]
mod routing_tests {
    use super::*;
    use std::collections::BTreeMap;
    use std::sync::Arc;

    use axum::body::Body;
    use axum::extract::{Request, State};
    use axum::http::{Method, StatusCode, header};
    use axum::middleware::{self, Next};
    use axum::response::Response;
    use base64::Engine;
    use base64::engine::general_purpose::URL_SAFE_NO_PAD;
    use brainid_core::web;
    use tower::ServiceExt;

    use crate::oidc_client::{MemoryOidcClientStore, OidcClientStore, SessionToSave};

    async fn csrf_test_middleware(
        State(state): State<AppState>,
        request: Request,
        next: Next,
    ) -> Response {
        if let Some(kind) =
            csrf_policy::protocol_sso_post_kind(request.method(), request.uri().path())
        {
            return match protocol_support::protocol_sso_post_csrf_gate(&state, kind, request).await
            {
                Ok(request) => next.run(request).await,
                Err(response) => response,
            };
        }
        brainid_core::csrf::enforce_in_scope(
            request,
            next,
            csrf_policy::ignored,
            brainid_core::csrf::CsrfFailureMode::Forbidden,
            |path| {
                brainid_core::web::is_api_path(path)
                    || path.starts_with("/connect/")
                    || path == "/connect"
            },
        )
        .await
    }

    fn test_app(state: AppState) -> Router {
        router::<AppState>()
            .layer(middleware::from_fn_with_state(
                state.clone(),
                csrf_test_middleware,
            ))
            .with_state(state)
    }

    async fn seed_authenticated_session(store: &MemoryOidcClientStore) {
        let now = chrono::Utc::now();
        let attributes = BTreeMap::from([(
            "brainid.auth.authentication".to_string(),
            serde_json::json!({
                "authenticated": true,
                "userId": "user-id",
                "username": "alice",
                "needChangePassword": false,
                "providerType": "oidc",
                "authenticationTime": "2026-12-24T12:00:00Z"
            }),
        )]);
        store
            .save_session(
                "authenticated-session",
                &SessionToSave {
                    creation_time: now,
                    last_accessed_time: now,
                    max_inactive_interval_seconds: 1800,
                    attributes: &attributes,
                    principal_username: Some("alice"),
                },
            )
            .await
            .unwrap();
    }

    #[test]
    fn auth_public_base_url_is_cached_and_resettable() {
        let first = auth_public_base_url();
        assert!(
            first.starts_with("http://") || first.starts_with("https://"),
            "unexpected auth public base url: {first}"
        );
        reset_auth_public_base_url_cache();
        assert_eq!(auth_public_base_url(), first);
    }

    #[tokio::test]
    async fn protocol_routes_expose_expected_methods() {
        let store = Arc::new(MemoryOidcClientStore::new());
        let app = test_app(test_state_with_store(store));
        let cases = [
            (Method::PUT, "/connect/app/form/sso"),
            (Method::PUT, "/connect/app/form/initiator"),
            (Method::DELETE, "/connect/app/jwt/sso"),
            (Method::PUT, "/connect/app/jwt/slo"),
            (Method::POST, "/connect/app/saml/metadata"),
            (Method::PUT, "/connect/app/saml/sso"),
            (Method::PUT, "/connect/app/saml/slo"),
            (Method::PUT, "/connect/app/saml/slo/init"),
        ];
        for (method, uri) in cases {
            let response = app
                .clone()
                .oneshot(
                    Request::builder()
                        .method(method)
                        .uri(uri)
                        .header("cookie", "__Host-Csrf-Cookie-9gw1t3s3=unit-token")
                        .header("brainid-csrf", "unit-token")
                        .body(Body::empty())
                        .unwrap(),
                )
                .await
                .unwrap();
            assert_eq!(response.status(), StatusCode::METHOD_NOT_ALLOWED, "{uri}");
        }
    }

    #[tokio::test]
    async fn csrf_rejects_cookie_side_effect_protocol_posts_without_a_token() {
        let app = test_app(test_state_with_store(
            Arc::new(MemoryOidcClientStore::new()),
        ));
        for uri in [
            "/connect/app/jwt/slo",
            "/connect/app/cas/logout",
            "/connect/app/saml/slo/init",
        ] {
            let response = app
                .clone()
                .oneshot(
                    Request::builder()
                        .method(Method::POST)
                        .uri(uri)
                        .body(Body::empty())
                        .unwrap(),
                )
                .await
                .unwrap();
            assert_eq!(response.status(), StatusCode::FORBIDDEN, "{uri}");
        }
    }

    #[tokio::test]
    async fn csrf_accepts_a_same_origin_form_token_on_protocol_posts() {
        let app = test_app(test_state_with_store(
            Arc::new(MemoryOidcClientStore::new()),
        ));
        let token = "unit-token";
        let body = format!("_csrf={}", csrf_policy::encode_form_token(token));
        let response = app
            .oneshot(
                Request::builder()
                    .method(Method::POST)
                    .uri("/connect/app/jwt/slo")
                    .header("cookie", "__Host-Csrf-Cookie-9gw1t3s3=unit-token")
                    .header("content-type", "application/x-www-form-urlencoded")
                    .body(Body::from(body))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_ne!(response.status(), StatusCode::FORBIDDEN);
    }

    fn csrf_stub_app(state: AppState) -> Router {
        Router::new()
            .route(
                "/connect/app-code/form/sso",
                axum::routing::post(|| async { "handler" }),
            )
            .layer(middleware::from_fn_with_state(
                state.clone(),
                csrf_test_middleware,
            ))
            .layer(middleware::from_fn(web::context_middleware))
            .with_state(state)
    }

    #[tokio::test]
    async fn protocol_sso_csrf_middleware_confirms_with_one_cookie_and_resumes() {
        let store = Arc::new(MemoryOidcClientStore::new());
        seed_authenticated_session(&store).await;
        let state = test_state_with_store(store.clone());
        let app = csrf_stub_app(state);
        let path = "/connect/app-code/form/sso";
        let request = || {
            Request::builder()
                .method(Method::POST)
                .uri(format!("{path}?RelayState=r1"))
                .header(
                    "cookie",
                    format!("{}={}", web::SESSION_COOKIE_NAME, "authenticated-session"),
                )
                .header("accept", "text/html")
                .header("content-type", "application/x-www-form-urlencoded")
                .body(Body::from("username=alice"))
                .unwrap()
        };
        let response = app.clone().oneshot(request()).await.unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        let cookies: Vec<String> = response
            .headers()
            .get_all(header::SET_COOKIE)
            .iter()
            .filter_map(|value| value.to_str().ok())
            .map(str::to_string)
            .collect();
        let csrf_cookies: Vec<&String> = cookies
            .iter()
            .filter(|value| value.starts_with(&format!("{}=", web::CSRF_COOKIE_NAME)))
            .collect();
        assert_eq!(csrf_cookies.len(), 1);
        let token = csrf_cookies[0]
            .split(';')
            .next()
            .unwrap()
            .split_once('=')
            .unwrap()
            .1
            .to_string();
        let body = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let html = String::from_utf8(body.to_vec()).unwrap();
        let marker = "name=\"_csrf\" value=\"";
        let start = html.find(marker).expect("csrf input") + marker.len();
        let end = html[start..].find('"').expect("csrf value end") + start;
        let encoded = html[start..end].to_string();
        let bytes = URL_SAFE_NO_PAD.decode(&encoded).unwrap();
        let (random, masked) = bytes.split_at(token.len());
        let decoded: Vec<u8> = random
            .iter()
            .zip(masked)
            .map(|(left, right)| left ^ right)
            .collect();
        assert_eq!(decoded, token.as_bytes());
        let cookie = format!(
            "{}={}; {}={}",
            web::SESSION_COOKIE_NAME,
            "authenticated-session",
            web::CSRF_COOKIE_NAME,
            token
        );
        let body = format!("RelayState=r1&username=alice&_csrf={encoded}");
        let response = app
            .oneshot(
                Request::builder()
                    .method(Method::POST)
                    .uri(path)
                    .header("cookie", cookie)
                    .header("accept", "text/html")
                    .header("content-type", "application/x-www-form-urlencoded")
                    .body(Body::from(body))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        let body = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        assert_eq!(&body[..], b"handler");
    }
}
