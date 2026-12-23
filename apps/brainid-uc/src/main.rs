use std::net::SocketAddr;

use brainid_core::config;
use brainid_core::web;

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
    web::init(web::WebOptions::for_app("uc"));
    let settings = brainid_uc::oidc_client::OidcClientSettings::from_env();
    if let Err(message) = brainid_uc::oidc_client::validate_client_secret(&settings) {
        panic!("{message}");
    }
    let state = brainid_uc::build_state().await;
    let app = brainid_uc::router(state);
    let port = config::listen_port(1989);
    let address = SocketAddr::from(([0, 0, 0, 0], port));
    let listener = tokio::net::TcpListener::bind(address)
        .await
        .expect("bind listener");
    tracing::info!(port, "brainid-uc listening");
    axum::serve(
        listener,
        app.into_make_service_with_connect_info::<SocketAddr>(),
    )
    .await
    .expect("serve brainid-uc");
}
