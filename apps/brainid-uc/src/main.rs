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
    let audit = state.audit.clone();
    let app = brainid_uc::router(state);
    let app = brainid_core::request_guard::apply_request_guard(
        app,
        brainid_core::request_guard::RequestGuardConfig::new(
            256,
            // Outer ceiling matches the absolute storage body limit; the UC
            // storage route and handler enforce the lower ordinary-user ceiling.
            brainid_communal::storage::MAX_UPLOAD_BODY_LIMIT,
            &["/storage/upload", "/storage/get"],
        ),
    );
    let port = config::listen_port(1989);
    let address = SocketAddr::from(([0, 0, 0, 0], port));
    let listener = tokio::net::TcpListener::bind(address)
        .await
        .expect("bind listener");
    tracing::info!(
        port,
        "{}",
        brainid_support::i18n::Messages::get0("log.uc.startup.listening")
    );
    axum::serve(
        listener,
        app.into_make_service_with_connect_info::<SocketAddr>(),
    )
    .with_graceful_shutdown(shutdown_signal())
    .await
    .expect("serve brainid-uc");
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
