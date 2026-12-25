pub mod account;
pub mod app;
pub mod app_account;
pub mod audit;
pub mod authentication;
pub mod cas_hosting;
pub mod csrf_policy;
pub mod error;
pub mod form_hosting;
pub mod jwt_hosting;
pub mod lock_middleware;
pub mod lock_specs;
pub mod logout_notification;
pub mod oidc_client;
pub mod password;
pub mod protocol;
pub mod protocol_audit;
pub mod protocol_support;
pub mod public_secret;
pub mod runtime;
pub mod saml_hosting;
pub mod session;
pub mod storage_file;
pub mod user;

use std::sync::Arc;

use axum::Router;
use axum::extract::State;
use axum::middleware;
use axum::routing::{any, delete, get, post, put};
use brainid_core::config::{self, DataSourceConfig};
use brainid_core::context::ServerProperties;
use brainid_core::web;
use brainid_support::constant::V1_API_PATH;
use redis::aio::ConnectionManager;
use sqlx::PgPool;
use sqlx::postgres::PgPoolOptions;

#[derive(Clone)]
pub struct AppState {
    pub pool: PgPool,
    pub redis: ConnectionManager,
    pub saml_replay: Arc<dyn brainid_protocol_saml::replay::SamlReplayCache>,
    pub oidc_client: oidc_client::OidcClientState,
    pub rabbitmq: Option<brainid_core::message::rabbitmq::RabbitMqPublisherFactory>,
    pub audit: brainid_audit::runtime::AuditRuntime,
    pub protocol_session_limiter: Arc<protocol_support::AnonymousSessionLimiter>,
}

fn actuator_json(body: serde_json::Value) -> axum::response::Response {
    let bytes = serde_json::to_vec(&body).unwrap_or_default();
    let mut response = axum::response::Response::new(axum::body::Body::from(bytes));
    response.headers_mut().insert(
        axum::http::header::CONTENT_TYPE,
        axum::http::HeaderValue::from_static("application/vnd.brainid.actuator.v3+json"),
    );
    response
}

async fn health() -> axum::response::Response {
    actuator_json(serde_json::json!({ "groups": ["liveness", "readiness"], "status": "UP" }))
}

async fn readiness() -> axum::response::Response {
    actuator_json(serde_json::json!({ "status": "UP" }))
}

async fn api_fallback(request: axum::extract::Request) -> axum::response::Response {
    if request.uri().path().starts_with("/apis/") {
        return web::unauthorized_response();
    }
    let mut response = web::json_response(&serde_json::json!({ "status": 404 }));
    *response.status_mut() = axum::http::StatusCode::NOT_FOUND;
    response
}

pub fn uc_public_base_url() -> String {
    let value = ServerProperties::from_env().uc_public_base_url;
    if value.trim().is_empty() {
        "http://localhost:1989".to_string()
    } else {
        value.trim_end_matches('/').to_string()
    }
}

async fn csrf_middleware(
    State(state): State<AppState>,
    request: axum::extract::Request,
    next: axum::middleware::Next,
) -> axum::response::Response {
    if let Some(kind) = csrf_policy::protocol_sso_post_kind(request.method(), request.uri().path())
    {
        return match protocol_support::protocol_sso_post_csrf_gate(&state, kind, request).await {
            Ok(request) => next.run(request).await,
            Err(response) => response,
        };
    }
    brainid_core::csrf::enforce(
        request,
        next,
        csrf_policy::ignored,
        brainid_core::csrf::CsrfFailureMode::RedirectHtml,
    )
    .await
}

#[derive(Default)]
struct ContentSecurityPolicySettings {
    values: std::collections::HashMap<String, String>,
}

impl brainid_core::setting::SettingRepository for ContentSecurityPolicySettings {
    fn find_by_name(&self, name: &str) -> Result<Option<String>, brainid_core::error::CoreError> {
        Ok(self.values.get(name).cloned())
    }

    fn save(&self, _name: &str, _value: &str) -> Result<(), brainid_core::error::CoreError> {
        Ok(())
    }
}

fn content_security_policy_from_values(
    values: std::collections::HashMap<String, String>,
) -> Result<String, brainid_core::error::CoreError> {
    let settings = ContentSecurityPolicySettings { values };
    brainid_core::security::configurer::resolve_content_security_policy(&settings)
}

async fn load_content_security_policy(
    pool: &PgPool,
) -> Result<String, brainid_core::error::CoreError> {
    let names = [
        brainid_core::setting::security_setting_constants::SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY,
        brainid_core::setting::storage_provider_setting_constants::STORAGE_PROVIDER_KEY,
    ];
    let rows: Vec<(String, Option<String>)> = sqlx::query_as(
        "SELECT name_, value_ FROM brainid_setting WHERE name_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&names[..])
    .fetch_all(pool)
    .await
    .map_err(|error| brainid_core::error::CoreError::Message(error.to_string()))?;
    content_security_policy_from_values(
        rows.into_iter()
            .filter_map(|(name, value)| value.map(|value| (name, value)))
            .collect(),
    )
}

async fn content_security_policy_middleware(
    State(state): State<AppState>,
    mut request: axum::extract::Request,
    next: middleware::Next,
) -> axum::response::Response {
    let accept = request
        .headers()
        .get(axum::http::header::ACCEPT)
        .and_then(|value| value.to_str().ok());
    if brainid_core::security::filter::should_apply_content_security_policy(
        request.uri().path(),
        accept,
    ) {
        match load_content_security_policy(&state.pool).await {
            Ok(policy) => {
                request
                    .extensions_mut()
                    .insert(web::ContentSecurityPolicy(policy));
            }
            Err(error) => {
                tracing::warn!(
                    "{}",
                    brainid_support::i18n::Messages::get(
                        "log.auth.content_security_policy.resolve_failed",
                        &[error.to_string()]
                    )
                );
            }
        }
    }
    next.run(request).await
}

pub fn router(state: AppState) -> Router {
    let account_path = format!("{V1_API_PATH}/account");
    let app_path = format!("{V1_API_PATH}/app");
    let session_path = format!("{V1_API_PATH}/session");
    let authorize_path = format!("{V1_API_PATH}/authorize");
    Router::new()
        .route("/actuator/health", get(health))
        .route("/actuator/health/readiness", get(readiness))
        .route("/actuator/health/liveness", get(readiness))
        .route("/oauth2/authorization/uc", get(oidc_client::authorize))
        .route("/login/oauth2/code/uc", get(oidc_client::callback))
        .route(
            &format!("{V1_API_PATH}/public_secret"),
            get(public_secret::public_secret),
        )
        .route(&format!("{V1_API_PATH}/logout"), post(oidc_client::logout))
        .route(
            "/logout/connect/back-channel/uc",
            post(oidc_client::back_channel_logout),
        )
        .route(
            &format!("{session_path}/current_status"),
            get(session::current_status_handler),
        )
        .route(
            &format!("{session_path}/current_user"),
            get(session::current_user_handler),
        )
        .route(
            &format!("{session_path}/list"),
            get(session::session_list_handler),
        )
        .route(
            &format!("{session_path}/remove"),
            delete(session::session_remove_handler),
        )
        .route(
            &format!("{account_path}/change_info"),
            put(account::handlers::change_info),
        )
        .route(
            &format!("{account_path}/prepare_change_password"),
            post(account::handlers::prepare_change_password),
        )
        .route(
            &format!("{account_path}/change_password"),
            put(account::handlers::change_password),
        )
        .route(
            &format!("{account_path}/reset_password"),
            put(account::handlers::reset_password),
        )
        .route(
            &format!("{account_path}/prepare_change_phone"),
            post(account::handlers::prepare_change_phone),
        )
        .route(
            &format!("{account_path}/change_phone"),
            put(account::handlers::change_phone),
        )
        .route(
            &format!("{account_path}/prepare_change_email"),
            post(account::handlers::prepare_change_email),
        )
        .route(
            &format!("{account_path}/change_email"),
            put(account::handlers::change_email),
        )
        .route(
            &format!("{account_path}/bound_idp"),
            get(account::handlers::bound_idp),
        )
        .route(
            &format!("{account_path}/unbind_idp/{{id}}"),
            delete(account::handlers::unbind_idp),
        )
        .route(&format!("{app_path}/count"), get(app::handlers::app_count))
        .route(&format!("{app_path}/list"), get(app::handlers::app_list))
        .route(
            &format!("{app_path}/group_list"),
            get(app::handlers::app_group_list),
        )
        .route(
            &format!("{app_path}/account/{{app_id}}"),
            get(app_account::handlers::get_app_account_list),
        )
        .route(
            &format!("{app_path}/account/create"),
            post(app_account::handlers::create_app_account),
        )
        .route(
            &format!("{app_path}/account/activate_default/{{id}}"),
            put(app_account::handlers::activate_default),
        )
        .route(
            &format!("{app_path}/account/deactivate_default/{{id}}"),
            put(app_account::handlers::deactivate_default),
        )
        .route(
            &format!("{app_path}/account/delete/{{id}}"),
            delete(app_account::handlers::delete_app_account),
        )
        .route(
            &format!("{V1_API_PATH}/authorize/cas/{{app_code}}/{{*rest}}"),
            any(cas_hosting::cas_dispatch),
        )
        .route(
            &format!("{authorize_path}/form/{{app_code}}/sso"),
            get(form_hosting::form_dispatch).post(form_hosting::form_dispatch),
        )
        .route(
            &format!("{authorize_path}/form/{{app_code}}/initiator"),
            get(form_hosting::form_dispatch).post(form_hosting::form_dispatch),
        )
        .route(
            &format!("{authorize_path}/jwt/{{app_code}}/sso"),
            get(jwt_hosting::jwt_sso_dispatch).post(jwt_hosting::jwt_sso_dispatch),
        )
        .route(
            &format!("{authorize_path}/jwt/{{app_code}}/initiator"),
            get(jwt_hosting::jwt_sso_dispatch).post(jwt_hosting::jwt_sso_dispatch),
        )
        .route(
            &format!("{authorize_path}/jwt/{{app_code}}/slo"),
            get(jwt_hosting::jwt_slo_dispatch).post(jwt_hosting::jwt_slo_dispatch),
        )
        .route(
            &format!("{authorize_path}/saml/{{app_code}}/metadata"),
            get(saml_hosting::saml_metadata_dispatch),
        )
        .route(
            &format!("{authorize_path}/saml/{{app_code}}/sso"),
            get(saml_hosting::saml_sso_dispatch).post(saml_hosting::saml_sso_dispatch),
        )
        .route(
            &format!("{authorize_path}/saml/{{app_code}}/slo"),
            get(saml_hosting::saml_slo_dispatch).post(saml_hosting::saml_slo_dispatch),
        )
        .route(
            &format!("{authorize_path}/saml/{{app_code}}/slo/init"),
            get(saml_hosting::saml_slo_init_dispatch).post(saml_hosting::saml_slo_init_dispatch),
        )
        .merge(storage_file::router())
        .fallback(api_fallback)
        .layer(middleware::from_fn_with_state(
            state.clone(),
            crate::audit::audit_middleware,
        ))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            crate::lock_middleware::lock_middleware,
        ))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            csrf_middleware,
        ))
        .layer(middleware::from_fn(web::context_middleware))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            content_security_policy_middleware,
        ))
        .layer(middleware::from_fn(oidc_client::oauth_profile_middleware))
        .layer(middleware::from_fn(error::path_middleware))
        .with_state(state)
}

pub async fn build_state() -> AppState {
    let ds = DataSourceConfig::from_env();
    let pool = PgPoolOptions::new().max_connections(5).connect_lazy_with(
        ds.url
            .parse::<sqlx::postgres::PgConnectOptions>()
            .expect("valid datasource url")
            .username(&ds.username)
            .password(&ds.password),
    );
    if let Err(error) = brainid_core::migrations::migrate(&pool).await {
        tracing::error!(error = %error, "{}", brainid_support::i18n::Messages::get0("log.uc.database.migration_failed"));
        std::process::exit(1);
    }
    let redis_url = config::redis_url();
    let client = redis::Client::open(redis_url.clone()).expect("valid redis url");
    let redis = ConnectionManager::new(client)
        .await
        .expect("redis connection manager");
    let rabbitmq =
        brainid_core::message::rabbitmq::RabbitMqPublisherFactory::from_env_if_configured()
            .expect("valid rabbitmq configuration");
    if let Some(factory) = rabbitmq.as_ref() {
        let registry = Arc::new(brainid_core::message::rabbitmq::ConfigRefreshRegistry::new());
        let oidc_registry = Arc::new(
            brainid_core::security::session_revocation::RedisOidcClientSessionRegistry::new(
                redis_url.clone(),
                "brainid:oidc:client-session:uc",
            ),
        );
        let session_registry = Arc::new(
            brainid_core::security::session_revocation::RedisLocalSessionRegistry::new(
                redis_url.clone(),
                session::SESSION_NAMESPACE,
            ),
        );
        let handler = Arc::new(
            brainid_core::message::rabbitmq::RabbitMqConsumerHandler::new()
                .with_config_refresh(registry)
                .with_session_revocation(oidc_registry, session_registry)
                .with_mail_delivery(Arc::new(
                    brainid_core::message::mail::DatabaseMailDelivery::new(pool.clone()),
                ))
                .with_sms_delivery(Arc::new(
                    brainid_core::message::sms::DatabaseSmsDelivery::new(pool.clone()),
                )),
        );
        factory
            .spawn_consumers(handler)
            .expect("rabbitmq consumers");
    }
    let oidc_client = oidc_client::OidcClientState::production(pool.clone(), redis.clone());
    let protocol_session_limiter = Arc::new(protocol_support::AnonymousSessionLimiter::new(
        redis.clone(),
    ));
    AppState {
        audit: brainid_audit::runtime::AuditRuntime::from_env(pool.clone()),
        pool,
        redis,
        saml_replay: Arc::new(saml_hosting::RedisSamlReplayCache::new(redis_url)),
        oidc_client,
        rabbitmq,
        protocol_session_limiter,
    }
}

#[cfg(test)]
pub(crate) fn test_state_with_store(store: Arc<dyn oidc_client::OidcClientStore>) -> AppState {
    struct NoUsers;
    #[async_trait::async_trait]
    impl oidc_client::OidcUserDirectory for NoUsers {
        async fn find_user_details(
            &self,
            _subject: &str,
        ) -> Result<Option<crate::user::UserDetails>, error::ApiError> {
            Ok(None)
        }

        async fn update_auth_succeed_info(
            &self,
            _user_id: &str,
            _ip: &str,
            _login_time: chrono::NaiveDateTime,
        ) -> Result<(), error::ApiError> {
            Ok(())
        }
    }

    let pool = sqlx::postgres::PgPoolOptions::new()
        .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
        .expect("lazy pool");
    let client = redis::Client::open("redis://127.0.0.1:1").expect("redis client");
    let redis = client
        .get_connection_manager_lazy(redis::aio::ConnectionManagerConfig::new())
        .expect("lazy connection manager");
    let settings = oidc_client::OidcClientSettings::new(
        "https://auth.example.com",
        "https://uc.example.com",
        "secret",
    );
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
        oidc_client: oidc_client::OidcClientState::new(settings, store, Arc::new(NoUsers)),
        rabbitmq: None,
        protocol_session_limiter,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use axum::body::Body;
    use axum::http::{Method, Request, StatusCode};
    use tower::ServiceExt;

    fn test_state() -> AppState {
        let pool = PgPoolOptions::new()
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .expect("lazy pool");
        let client = redis::Client::open("redis://127.0.0.1:1").expect("redis client");
        let redis = client
            .get_connection_manager_lazy(redis::aio::ConnectionManagerConfig::new())
            .expect("lazy connection manager");
        let oidc_client = oidc_client::OidcClientState::production(pool.clone(), redis.clone());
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
            oidc_client,
            rabbitmq: None,
            protocol_session_limiter,
        }
    }

    #[test]
    fn content_security_policy_uses_the_saved_policy_and_storage_domain() {
        let values = std::collections::HashMap::from([
            (
                brainid_core::setting::security_setting_constants::SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY
                    .to_string(),
                "default-src 'self'; img-src 'self';".to_string(),
            ),
            (
                brainid_core::setting::storage_provider_setting_constants::STORAGE_PROVIDER_KEY
                    .to_string(),
                r#"{"config":{"domain":"https://cdn.example.com"}}"#.to_string(),
            ),
        ]);
        assert_eq!(
            content_security_policy_from_values(values).unwrap(),
            "default-src 'self'; img-src 'self' https://cdn.example.com;"
        );
    }

    #[tokio::test]
    async fn protocol_routes_expose_expected_methods() {
        let app = router(test_state());
        let cases = [
            (
                Method::PUT,
                "/apis/brainid.tolim.cn/v1/authorize/form/app/sso",
            ),
            (
                Method::PUT,
                "/apis/brainid.tolim.cn/v1/authorize/form/app/initiator",
            ),
            (
                Method::DELETE,
                "/apis/brainid.tolim.cn/v1/authorize/jwt/app/sso",
            ),
            (
                Method::PUT,
                "/apis/brainid.tolim.cn/v1/authorize/jwt/app/slo",
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/saml/app/metadata",
            ),
            (
                Method::PUT,
                "/apis/brainid.tolim.cn/v1/authorize/saml/app/sso",
            ),
            (
                Method::PUT,
                "/apis/brainid.tolim.cn/v1/authorize/saml/app/slo",
            ),
            (
                Method::PUT,
                "/apis/brainid.tolim.cn/v1/authorize/saml/app/slo/init",
            ),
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
    async fn storage_routes_require_authentication_and_expose_their_methods() {
        let app = router(test_state());
        for (method, uri, expected) in [
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/storage/upload",
                StatusCode::UNAUTHORIZED,
            ),
            (
                Method::GET,
                "/apis/brainid.tolim.cn/v1/storage/get?path=BrainID/file.png",
                StatusCode::UNAUTHORIZED,
            ),
            (
                Method::GET,
                "/apis/brainid.tolim.cn/v1/storage/upload",
                StatusCode::METHOD_NOT_ALLOWED,
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/storage/get?path=BrainID/file.png",
                StatusCode::METHOD_NOT_ALLOWED,
            ),
        ] {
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
            assert_eq!(response.status(), expected, "{uri}");
        }
    }

    #[tokio::test]
    async fn csrf_rejects_unsafe_business_requests_without_a_token() {
        let app = router(test_state());
        for (method, uri) in [
            (Method::POST, "/apis/brainid.tolim.cn/v1/storage/upload"),
            (Method::PUT, "/apis/brainid.tolim.cn/v1/account/change_info"),
            (Method::DELETE, "/apis/brainid.tolim.cn/v1/session/remove"),
        ] {
            let response = app
                .clone()
                .oneshot(
                    Request::builder()
                        .method(method)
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
    async fn csrf_rejects_cookie_side_effect_protocol_posts_without_a_token() {
        let app = router(test_state());
        for uri in [
            "/apis/brainid.tolim.cn/v1/authorize/jwt/app/slo",
            "/apis/brainid.tolim.cn/v1/authorize/cas/app/logout",
            "/apis/brainid.tolim.cn/v1/authorize/saml/app/slo/init",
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
        let app = router(test_state());
        let token = "unit-token";
        let body = format!("_csrf={}", csrf_policy::encode_form_token(token));
        let response = app
            .clone()
            .oneshot(
                Request::builder()
                    .method(Method::POST)
                    .uri("/apis/brainid.tolim.cn/v1/authorize/jwt/app/slo")
                    .header("cookie", "__Host-Csrf-Cookie-9gw1t3s3=unit-token")
                    .header("content-type", "application/x-www-form-urlencoded")
                    .body(Body::from(body))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_ne!(response.status(), StatusCode::FORBIDDEN);
    }

    async fn seed_authenticated_session(store: &oidc_client::MemoryOidcClientStore) {
        use crate::oidc_client::OidcClientStore;

        let now = chrono::Utc::now();
        let attributes = std::collections::BTreeMap::from([(
            "BRAINID_SECURITY_CONTEXT".to_string(),
            serde_json::json!({
                "authentication": {
                    "principal": {
                        "id": "user-id",
                        "username": "alice",
                        "needChangePassword": false
                    },
                    "details": {"authenticationTime": "2026-12-24 12:00:00"}
                }
            }),
        )]);
        store
            .save_session(
                "authenticated-session",
                &oidc_client::SessionToSave {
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

    fn protocol_sso_csrf_stub_app(state: AppState) -> Router {
        Router::new()
            .route(
                "/apis/brainid.tolim.cn/v1/authorize/form/app-code/sso",
                post(|| async { "handler" }),
            )
            .layer(middleware::from_fn_with_state(
                state.clone(),
                csrf_middleware,
            ))
            .layer(middleware::from_fn(web::context_middleware))
    }

    #[tokio::test]
    async fn protocol_sso_csrf_middleware_confirms_with_one_cookie_and_resumes() {
        let store = Arc::new(oidc_client::MemoryOidcClientStore::new());
        seed_authenticated_session(&store).await;
        let state = test_state_with_store(store.clone());
        let app = protocol_sso_csrf_stub_app(state);
        let path = "/apis/brainid.tolim.cn/v1/authorize/form/app-code/sso";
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
            .get_all(axum::http::header::SET_COOKIE)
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
        let bytes =
            base64::Engine::decode(&base64::engine::general_purpose::URL_SAFE_NO_PAD, &encoded)
                .unwrap();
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
