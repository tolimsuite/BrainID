use std::sync::{Arc, OnceLock};

use brainid_audit::runtime::AuditRuntime;
use brainid_synchronizer::configuration::IdentitySourceBeanRegistry;
use sqlx::PgPool;

use crate::oidc_client::OidcClientState;

#[derive(Clone)]
pub struct AppState {
    pub pool: PgPool,
    pub redis: redis::aio::ConnectionManager,
    pub rabbitmq: Option<brainid_core::message::rabbitmq::RabbitMqPublisherFactory>,
    pub audit: AuditRuntime,
    /// Registry populated by `IdentitySourceSyncRuntime::start`; the event receive
    /// endpoint reads the registered source bean from here like legacy's
    /// `ApplicationContext.getBean(IdentitySourceBeanUtils.getSourceBeanName(id))`.
    pub identity_sources: Arc<OnceLock<Arc<IdentitySourceBeanRegistry>>>,
    pub oidc_client: OidcClientState,
}
