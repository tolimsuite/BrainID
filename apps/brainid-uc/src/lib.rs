pub mod account;
pub mod app;
pub mod app_access_request;
pub mod app_account;
pub mod audit;
pub mod authentication;
pub mod csrf_policy;
pub mod error;
pub mod lock_middleware;
pub mod lock_specs;
pub mod login_record;
pub mod logout_notification;
pub mod oidc_client;
pub mod password;
pub mod protocol_audit;
pub mod public_secret;
pub mod runtime;
pub mod session;
pub mod storage_file;
pub mod user;

use std::sync::Arc;

use axum::Router;
use axum::extract::State;
use axum::middleware;
use axum::routing::{delete, get, post, put};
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
    pub oidc_client: oidc_client::OidcClientState,
    pub rabbitmq: Option<brainid_core::message::rabbitmq::RabbitMqPublisherFactory>,
    pub audit: brainid_audit::runtime::AuditRuntime,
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

async fn system_config(State(state): State<AppState>) -> axum::response::Response {
    brainid_core::system_config::public_config_response(&state.pool).await
}

async fn system_icon(State(state): State<AppState>) -> axum::response::Response {
    brainid_core::system_config::public_icon_response(&state.pool).await
}

async fn csrf_middleware(
    request: axum::extract::Request,
    next: axum::middleware::Next,
) -> axum::response::Response {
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
        .route(&format!("{V1_API_PATH}/system/config"), get(system_config))
        .route(&format!("{V1_API_PATH}/system/icon"), get(system_icon))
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
            &format!("{session_path}/device/remove"),
            delete(session::session_device_remove_handler),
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
            &format!("{V1_API_PATH}/account/login_records"),
            get(login_record::login_records_handler),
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
            &format!("{V1_API_PATH}/app/access_request/create"),
            post(app_access_request::handlers::create),
        )
        .route(
            &format!("{V1_API_PATH}/app/access_request/cancel/{{id}}"),
            delete(app_access_request::handlers::cancel),
        )
        .route(
            &format!("{V1_API_PATH}/app/access_request/my_list"),
            get(app_access_request::handlers::my_list),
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
        .layer(middleware::from_fn(csrf_middleware))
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
    let _ =
        brainid_core::security::authorization::BrainIdStpInterface::install_global(pool.clone());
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
        let system_config_refresh: brainid_core::message::rabbitmq::ConfigRefreshCallback =
            Arc::new(|| {
                brainid_core::system_config::invalidate_system_config_cache();
                Ok(())
            });
        registry.register(
            brainid_core::system_config::SYSTEM_CONFIG_BEAN_NAME,
            system_config_refresh,
        );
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
    AppState {
        audit: brainid_audit::runtime::AuditRuntime::from_env(pool.clone()),
        pool,
        redis,
        oidc_client,
        rabbitmq,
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
    AppState {
        audit: brainid_audit::runtime::AuditRuntime::from_env(pool.clone()),
        pool,
        redis,
        oidc_client: oidc_client::OidcClientState::new(settings, store, Arc::new(NoUsers)),
        rabbitmq: None,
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
        AppState {
            audit: brainid_audit::runtime::AuditRuntime::from_env(pool.clone()),
            pool,
            redis,
            oidc_client,
            rabbitmq: None,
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
}
