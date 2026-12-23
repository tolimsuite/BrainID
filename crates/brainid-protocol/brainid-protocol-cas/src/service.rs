use async_trait::async_trait;
use brainid_application_cas::CasProtocolConfig;
use brainid_protocol_core::ProtocolUser;

use crate::error::CasError;
use crate::ticket::CasTicket;

#[async_trait]
pub trait CasTicketService: Send + Sync {
    async fn issue(
        &self,
        config: &CasProtocolConfig,
        user: &ProtocolUser,
        service_url: &str,
    ) -> Result<String, CasError>;

    async fn validate(
        &self,
        config: &CasProtocolConfig,
        service_url: &str,
        ticket: &str,
    ) -> Result<Option<CasTicket>, CasError>;

    async fn create_proxy_granting_ticket(
        &self,
        config: &CasProtocolConfig,
        source: &CasTicket,
        proxies: &[String],
    ) -> Result<String, CasError>;

    async fn delete_proxy_granting_ticket(
        &self,
        config: &CasProtocolConfig,
        pgt_id: &str,
    ) -> Result<(), CasError>;

    async fn find_proxy_granting_ticket(
        &self,
        config: &CasProtocolConfig,
        pgt_id: &str,
    ) -> Result<Option<CasTicket>, CasError>;

    async fn issue_proxy_ticket(
        &self,
        config: &CasProtocolConfig,
        pgt: &CasTicket,
        target_service: &str,
    ) -> Result<String, CasError>;
}
