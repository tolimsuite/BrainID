pub mod constant;
pub mod context;
pub mod endpoint;
pub mod error;
pub mod in_memory;
pub mod proxy_callback;
pub mod redis;
pub mod registry;
pub mod service;
pub mod store;
#[cfg(test)]
mod test_support;
pub mod ticket;
mod token;

pub use context::{CAS_CONFIG_KEY, CasApplicationContext, current_config, with_config};
pub use endpoint::{
    CasAuditEvent, CasAuditEventKind, CasEndpointAccess, CasLoginOutcome, CasLogoutOutcome,
    CasResponse, CasValidationRequest, authorize_cas_request, endpoint_matchers, handle_login,
    handle_logout, handle_proxy, handle_service_validation, is_allowed_proxy_callback,
    is_allowed_service, is_valid_target_service,
};
pub use error::CasError;
pub use in_memory::InMemoryCasTicketService;
pub use proxy_callback::{CasProxyCallback, build_proxy_callback_url};
pub use redis::RedisCasTicketService;
pub use registry::CasServiceRegistry;
pub use service::CasTicketService;
pub use store::CasTicketStore;
pub use ticket::CasTicket;
