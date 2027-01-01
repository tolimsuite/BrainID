use std::net::SocketAddr;
use std::sync::{Arc, OnceLock};
use std::time::Duration;

use brainid_core::config::{self, DataSourceConfig};
use brainid_core::context::ServerProperties;
use brainid_core::web;
use brainid_open_api::AppState;
use sqlx::PgPool;
use sqlx::postgres::PgPoolOptions;

async fn build_state() -> AppState {
    let ds = DataSourceConfig::from_env();
    let pool = PgPoolOptions::new().max_connections(5).connect_lazy_with(
        ds.url
            .parse::<sqlx::postgres::PgConnectOptions>()
            .expect("valid datasource url")
            .username(&ds.username)
            .password(&ds.password),
    );
    if let Err(error) = brainid_core::migrations::migrate(&pool).await {
        tracing::error!(error = %error, "{}", brainid_support::i18n::Messages::get0("log.open_api.database.migration_failed"));
        std::process::exit(1);
    }
    let _ =
        brainid_core::security::authorization::BrainIdStpInterface::install_global(pool.clone());
    let redis_url = config::redis_url();
    let client = redis::Client::open(redis_url.as_str()).expect("valid redis url");
    let redis = redis::aio::ConnectionManager::new(client)
        .await
        .expect("redis connection manager");
    let audit = brainid_audit::runtime::AuditRuntime::from_env(pool.clone());
    let rabbitmq =
        brainid_core::message::rabbitmq::RabbitMqPublisherFactory::from_env_if_configured()
            .expect("valid rabbitmq configuration");
    let mgt = brainid_mgt::state::AppState {
        pool: pool.clone(),
        redis: redis.clone(),
        rabbitmq: rabbitmq.clone(),
        audit: audit.clone(),
        identity_sources: Arc::new(OnceLock::new()),
        oidc_client: brainid_mgt::oidc_client::OidcClientState::production(
            pool.clone(),
            redis.clone(),
        ),
    };
    let uc = brainid_uc::AppState {
        pool: pool.clone(),
        redis: redis.clone(),
        oidc_client: brainid_uc::oidc_client::OidcClientState::production(
            pool.clone(),
            redis.clone(),
        ),
        rabbitmq: rabbitmq.clone(),
        audit: audit.clone(),
    };
    let settings = brainid_auth::infra::load_all_settings_map(&pool)
        .await
        .unwrap_or_default();
    let otp = Arc::new(
        brainid_auth::infra::CoreOtpPort::new_with_rabbitmq(&redis_url, settings, rabbitmq.clone())
            .expect("redis otp client"),
    );
    let notifier = rabbitmq
        .as_ref()
        .map(|factory| factory.session_revoked_notifier());
    let password_reset = Arc::new(brainid_auth::password_reset::PasswordResetService::new(
        Arc::new(brainid_auth::infra::PgUserRepository::new(pool.clone())),
        otp,
        Arc::new(brainid_auth::infra::RedisSessionStore::new(redis.clone())),
        Arc::new(brainid_auth::password::Argon2PasswordEncoder),
        Arc::new(brainid_auth::infra::PgPasswordPolicy::new(pool.clone())),
        Arc::new(brainid_auth::session_termination::PgSessionRevocation::new(
            redis.clone(),
            None,
            notifier,
            pool.clone(),
        )),
    ));
    let server = ServerProperties::from_env();
    let auth_base_url = if !server.auth_internal_base_url.trim().is_empty() {
        server
            .auth_internal_base_url
            .trim_end_matches('/')
            .to_string()
    } else if !server.auth_public_base_url.trim().is_empty() {
        server
            .auth_public_base_url
            .trim_end_matches('/')
            .to_string()
    } else {
        "http://localhost:1990".to_string()
    };
    let http = reqwest::Client::builder()
        .timeout(Duration::from_secs(5))
        .build()
        .expect("http client");
    AppState {
        pool,
        redis,
        audit,
        mgt,
        uc,
        password_reset,
        http,
        auth_base_url,
    }
}

fn spawn_pending_group_refresh(pool: PgPool) -> tokio::task::JoinHandle<()> {
    tokio::spawn(async move {
        loop {
            match brainid_core::user_group::process_pending_refresh(&pool).await {
                Ok(true) => continue,
                Ok(false) => {
                    tokio::time::sleep(Duration::from_millis(500)).await;
                }
                Err(error) => {
                    tracing::error!(
                        %error,
                        "{}",
                        brainid_support::i18n::Messages::get0(
                            "log.mgt.dynamic_group.process_pending_failed"
                        )
                    );
                    tokio::time::sleep(Duration::from_secs(1)).await;
                }
            }
        }
    })
}

fn spawn_periodic_group_refresh(pool: PgPool) -> tokio::task::JoinHandle<()> {
    tokio::spawn(async move {
        let mut interval = tokio::time::interval(Duration::from_secs(60));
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

fn spawn_dynamic_group_refresh(pool: PgPool) {
    let pending_pool = pool.clone();
    let _pending = brainid_core::request_guard::supervise_worker(
        "open-api-dynamic-group-pending",
        move || spawn_pending_group_refresh(pending_pool.clone()),
    );
    let _periodic = brainid_core::request_guard::supervise_worker(
        "open-api-dynamic-group-periodic",
        move || spawn_periodic_group_refresh(pool.clone()),
    );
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
    web::init(web::WebOptions::for_app("openapi"));
    let state = build_state().await;
    let _identity_source_sync =
        match brainid_mgt::services::identity_source_sync::IdentitySourceSyncRuntime::start(
            &state.mgt,
        )
        .await
        {
            Ok(runtime) => {
                let _ = state.mgt.identity_sources.set(runtime.registry.clone());
                runtime.spawn();
                Some(runtime)
            }
            Err(error) => {
                tracing::error!(%error, "{}", error.description());
                None
            }
        };
    spawn_dynamic_group_refresh(state.pool.clone());
    brainid_open_api::integration::spawn_worker(state.pool.clone());
    let audit = state.audit.clone();
    let app = brainid_open_api::router(state);
    let app = brainid_core::request_guard::apply_request_guard(
        app,
        brainid_core::request_guard::RequestGuardConfig::new(
            256,
            brainid_communal::storage::MAX_UPLOAD_BODY_LIMIT,
            &[
                "/storage/upload",
                "/storage/get",
                "/integration/export/",
                "/integration/scim/v2/",
            ],
        ),
    );
    let port = config::listen_port(1988);
    let address = SocketAddr::from(([0, 0, 0, 0], port));
    let listener = tokio::net::TcpListener::bind(address)
        .await
        .expect("bind listener");
    tracing::info!(
        port,
        "{}",
        brainid_support::i18n::Messages::get0("log.open_api.startup.listening")
    );
    axum::serve(
        listener,
        app.into_make_service_with_connect_info::<SocketAddr>(),
    )
    .with_graceful_shutdown(shutdown_signal())
    .await
    .expect("serve brainid-open-api");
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
