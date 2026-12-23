use std::net::SocketAddr;

use brainid_core::config::{self, DataSourceConfig};
use brainid_core::web;
use brainid_open_api::AppState;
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
        tracing::error!(error = %error, "database migration failed");
        std::process::exit(1);
    }
    let client = redis::Client::open(config::redis_url()).expect("valid redis url");
    let redis = redis::aio::ConnectionManager::new(client)
        .await
        .expect("redis connection manager");
    let audit = brainid_audit::runtime::AuditRuntime::from_env(pool.clone());
    AppState { pool, redis, audit }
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
    let app = brainid_open_api::router(state);
    let port = config::listen_port(1988);
    let address = SocketAddr::from(([0, 0, 0, 0], port));
    let listener = tokio::net::TcpListener::bind(address)
        .await
        .expect("bind listener");
    tracing::info!(port, "brainid-open-api listening");
    axum::serve(listener, app)
        .await
        .expect("serve brainid-open-api");
}
