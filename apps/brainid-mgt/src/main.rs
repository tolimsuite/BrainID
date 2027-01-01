use std::net::SocketAddr;
use std::sync::Arc;

use axum::Router;
use axum::extract::{Request, State};
use axum::middleware;
use axum::routing::{get, post};
use brainid_core::config::{self, DataSourceConfig};
use brainid_core::web;
use brainid_mgt::admin_guard::require_admin;
use brainid_mgt::handlers::router as api_router;
use brainid_mgt::state::AppState;
use sqlx::postgres::PgPoolOptions;

fn actuator_json(body: serde_json::Value) -> axum::response::Response {
    let bytes = serde_json::to_vec(&body).unwrap_or_default();
    let mut response = axum::response::Response::new(axum::body::Body::from(bytes));
    response.headers_mut().insert(
        axum::http::header::CONTENT_TYPE,
        axum::http::HeaderValue::from_static("application/vnd.brainid.actuator.v3+json"),
    );
    response
}

async fn api_fallback(request: axum::extract::Request) -> axum::response::Response {
    if request.uri().path().starts_with("/apis/") {
        return web::unauthorized_response();
    }
    let mut response = web::json_response(&serde_json::json!({ "status": 404 }));
    *response.status_mut() = axum::http::StatusCode::NOT_FOUND;
    response
}

async fn health() -> axum::response::Response {
    actuator_json(serde_json::json!({ "groups": ["liveness", "readiness"], "status": "UP" }))
}

async fn readiness() -> axum::response::Response {
    actuator_json(serde_json::json!({ "status": "UP" }))
}

async fn content_security_policy_middleware(
    State(state): State<AppState>,
    mut request: Request,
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
        match brainid_mgt::services::setting::load_content_security_policy(&state.pool).await {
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
                        &[error.description().to_string()]
                    )
                );
            }
        }
    }
    next.run(request).await
}

async fn build_state() -> AppState {
    let ds = DataSourceConfig::from_env();
    let pool = PgPoolOptions::new().max_connections(5).connect_lazy_with(
        ds.url
            .parse::<sqlx::postgres::PgConnectOptions>()
            .expect("valid datasource url")
            .username(&ds.username)
            .password(&ds.password)
            .options([("timezone", "Asia/Shanghai")]),
    );
    if let Err(error) = brainid_core::migrations::migrate(&pool).await {
        tracing::error!(error = %error, "{}", brainid_support::i18n::Messages::get0("log.mgt.database.migration_failed"));
        std::process::exit(1);
    }
    let _ =
        brainid_core::security::authorization::BrainIdStpInterface::install_global(pool.clone());
    let client = redis::Client::open(config::redis_url()).expect("valid redis url");
    let redis = redis::aio::ConnectionManager::new(client)
        .await
        .expect("redis connection manager");
    let rabbitmq =
        brainid_core::message::rabbitmq::RabbitMqPublisherFactory::from_env_if_configured()
            .expect("valid rabbitmq configuration");
    let audit = brainid_audit::runtime::AuditRuntime::from_env(pool.clone());
    let oidc_client =
        brainid_mgt::oidc_client::OidcClientState::production(pool.clone(), redis.clone());
    AppState {
        pool,
        redis,
        rabbitmq,
        audit,
        identity_sources: std::sync::Arc::new(std::sync::OnceLock::new()),
        oidc_client,
    }
}

async fn csrf_middleware(
    request: axum::extract::Request,
    next: axum::middleware::Next,
) -> axum::response::Response {
    brainid_core::csrf::enforce(
        request,
        next,
        brainid_mgt::csrf_policy::ignored,
        brainid_core::csrf::CsrfFailureMode::RedirectHtml,
    )
    .await
}

fn affects_dynamic_group_members(path: &str) -> bool {
    let Some(suffix) = path.strip_prefix(web::API_PREFIX) else {
        return false;
    };
    if suffix == "/user_group/preview_rule" {
        return false;
    }
    [
        "/user",
        "/organization",
        "/user_group",
        "/position",
        "/identity_source",
        "/setting/administrator",
        "/synchronizer/event_receive",
    ]
    .iter()
    .any(|prefix| suffix == *prefix || suffix.starts_with(&format!("{prefix}/")))
}

async fn dynamic_group_refresh_middleware(
    State(state): State<AppState>,
    request: Request,
    next: middleware::Next,
) -> axum::response::Response {
    let path = request.uri().path().to_string();
    let method = request.method().clone();
    let response = next.run(request).await;
    if !method.is_safe()
        && response.status().is_success()
        && affects_dynamic_group_members(&path)
        && let Err(error) = brainid_core::user_group::request_refresh_all(&state.pool).await
    {
        tracing::error!(
            %error,
            path = %path,
            "{}",
            brainid_support::i18n::Messages::get0("log.mgt.dynamic_group.refresh_failed")
        );
    }
    response
}

fn spawn_pending_group_refresh(pool: sqlx::PgPool) -> tokio::task::JoinHandle<()> {
    tokio::spawn(async move {
        loop {
            match brainid_core::user_group::process_pending_refresh(&pool).await {
                Ok(true) => continue,
                Ok(false) => {
                    tokio::time::sleep(std::time::Duration::from_millis(500)).await;
                }
                Err(error) => {
                    tracing::error!(
                        %error,
                        "{}",
                        brainid_support::i18n::Messages::get0(
                            "log.mgt.dynamic_group.process_pending_failed"
                        )
                    );
                    tokio::time::sleep(std::time::Duration::from_secs(1)).await;
                }
            }
        }
    })
}

fn spawn_periodic_group_refresh(pool: sqlx::PgPool) -> tokio::task::JoinHandle<()> {
    tokio::spawn(async move {
        let mut interval = tokio::time::interval(std::time::Duration::from_secs(60));
        interval.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay);
        interval.tick().await;
        loop {
            interval.tick().await;
            if let Err(error) = brainid_core::user_group::request_refresh_all(&pool).await {
                tracing::error!(
                    %error,
                    "{}",
                    brainid_support::i18n::Messages::get0(
                        "log.mgt.dynamic_group.periodic_refresh_failed"
                    )
                );
            }
        }
    })
}

fn spawn_dynamic_group_refresh(pool: sqlx::PgPool) {
    let pending_pool = pool.clone();
    let _pending =
        brainid_core::request_guard::supervise_worker("mgt-dynamic-group-pending", move || {
            spawn_pending_group_refresh(pending_pool.clone())
        });
    let _periodic =
        brainid_core::request_guard::supervise_worker("mgt-dynamic-group-periodic", move || {
            spawn_periodic_group_refresh(pool.clone())
        });
}

#[tokio::main]
async fn main() {
    if let Err(error) = brainid_support::config::init() {
        eprintln!("brainid configuration error: {error}");
        std::process::exit(1);
    }
    tracing_subscriber::fmt()
        .with_env_filter(
            tracing_subscriber::EnvFilter::try_from_default_env().unwrap_or_else(|_| "info".into()),
        )
        .init();
    brainid_core::web::init(web::WebOptions::for_app("mgt"));
    let settings = brainid_mgt::oidc_client::OidcClientSettings::from_env();
    if let Err(message) = brainid_mgt::oidc_client::validate_settings(&settings) {
        panic!("{message}");
    }
    let state = build_state().await;
    if let Err(error) = brainid_mgt::initializer::initialize(&state.pool).await {
        tracing::error!(error = %error, "{}", brainid_support::i18n::Messages::get0("log.mgt.initialization_failed"));
        std::process::exit(1);
    }
    if let Some(factory) = state.rabbitmq.as_ref() {
        let redis_url = config::redis_url();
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
                "brainid:oidc:client-session:mgt",
            ),
        );
        let session_registry = Arc::new(
            brainid_core::security::session_revocation::RedisLocalSessionRegistry::new(
                redis_url,
                "brainid:mgt:session",
            ),
        );
        let handler = Arc::new(
            brainid_core::message::rabbitmq::RabbitMqConsumerHandler::new()
                .with_config_refresh(registry)
                .with_session_revocation(oidc_registry, session_registry)
                .with_mail_delivery(Arc::new(
                    brainid_core::message::mail::DatabaseMailDelivery::new(state.pool.clone()),
                ))
                .with_sms_delivery(Arc::new(
                    brainid_core::message::sms::DatabaseSmsDelivery::new(state.pool.clone()),
                )),
        );
        factory
            .spawn_consumers(handler)
            .expect("rabbitmq consumers");
    }
    let _identity_source_sync =
        match brainid_mgt::services::identity_source_sync::IdentitySourceSyncRuntime::start(&state)
            .await
        {
            Ok(runtime) => {
                let _ = state.identity_sources.set(runtime.registry.clone());
                runtime.spawn();
                Some(runtime)
            }
            Err(error) => {
                tracing::error!(error = %error, "{}", error.description());
                None
            }
        };
    spawn_dynamic_group_refresh(state.pool.clone());
    let protected = api_router()
        .layer(middleware::from_fn_with_state(
            state.clone(),
            brainid_mgt::audit::audit_middleware,
        ))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            brainid_mgt::lock_middleware::lock_middleware,
        ))
        .layer(middleware::from_fn_with_state(state.clone(), require_admin));
    let audit = state.audit.clone();
    let app = Router::new()
        .route("/actuator/health", get(health))
        .route("/actuator/health/readiness", get(readiness))
        .route("/actuator/health/liveness", get(readiness))
        .route(
            "/apis/brainid.tolim.cn/v1/session/current_status",
            get(brainid_mgt::handlers::session::current_status),
        )
        .route(
            "/oauth2/authorization/mgt",
            get(brainid_mgt::oidc_client::authorize),
        )
        .route(
            "/login/oauth2/code/mgt",
            get(brainid_mgt::oidc_client::callback),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/logout",
            post(brainid_mgt::oidc_client::logout),
        )
        .route(
            "/logout/connect/back-channel/mgt",
            post(brainid_mgt::oidc_client::back_channel_logout),
        )
        .route(
            "/apis/brainid.tolim.cn/v1/public_secret",
            get(brainid_mgt::public_secret::public_secret),
        )
        .merge(protected)
        .merge(brainid_mgt::handlers::profile::public_router())
        .merge(brainid_mgt::handlers::system_config::public_router())
        .merge(brainid_mgt::handlers::identity_source::public_router())
        .fallback(api_fallback)
        .layer(middleware::from_fn_with_state(
            state.clone(),
            dynamic_group_refresh_middleware,
        ))
        .layer(middleware::from_fn(csrf_middleware))
        .layer(middleware::from_fn(web::context_middleware))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            content_security_policy_middleware,
        ))
        .with_state(state);
    let app = brainid_core::request_guard::apply_request_guard(
        app,
        brainid_core::request_guard::RequestGuardConfig::new(
            256,
            brainid_communal::storage::MAX_UPLOAD_BODY_LIMIT,
            &[
                "/storage/upload",
                "/storage/get",
                "/identity_source/sync/execute/",
            ],
        ),
    );
    let port = config::listen_port(1898);
    let address = SocketAddr::from(([0, 0, 0, 0], port));
    let listener = tokio::net::TcpListener::bind(address)
        .await
        .expect("bind listener");
    tracing::info!(
        port,
        "{}",
        brainid_support::i18n::Messages::get0("log.mgt.startup.listening")
    );
    axum::serve(
        listener,
        app.into_make_service_with_connect_info::<SocketAddr>(),
    )
    .with_graceful_shutdown(shutdown_signal())
    .await
    .expect("serve brainid-mgt");
    audit.drain().await;
}

async fn shutdown_signal() {
    let ctrl_c = async {
        let _ = tokio::signal::ctrl_c().await;
    };
    #[cfg(unix)]
    let terminate = async {
        if let Ok(mut signal) =
            tokio::signal::unix::signal(tokio::signal::unix::SignalKind::terminate())
        {
            signal.recv().await;
        } else {
            std::future::pending::<()>().await;
        }
    };
    #[cfg(not(unix))]
    let terminate = std::future::pending::<()>();
    tokio::select! {
        _ = ctrl_c => {}
        _ = terminate => {}
    }
}

#[cfg(test)]
mod tests {
    use super::affects_dynamic_group_members;

    #[test]
    fn dynamic_group_refresh_covers_member_affecting_paths() {
        for path in [
            "/apis/brainid.tolim.cn/v1/user/update",
            "/apis/brainid.tolim.cn/v1/user/enable/u-1",
            "/apis/brainid.tolim.cn/v1/organization/move",
            "/apis/brainid.tolim.cn/v1/user_group/update_rule",
            "/apis/brainid.tolim.cn/v1/position/add_member/p-1",
            "/apis/brainid.tolim.cn/v1/identity_source/sync/execute/is-1",
            "/apis/brainid.tolim.cn/v1/setting/administrator/update",
            "/apis/brainid.tolim.cn/v1/synchronizer/event_receive/feishu",
        ] {
            assert!(affects_dynamic_group_members(path), "{path}");
        }
        assert!(!affects_dynamic_group_members(
            "/apis/brainid.tolim.cn/v1/app/update"
        ));
        assert!(!affects_dynamic_group_members(
            "/apis/brainid.tolim.cn/v1/user_group/preview_rule"
        ));
        assert!(!affects_dynamic_group_members("/actuator/health"));
    }
}
