use std::collections::HashMap;
use std::sync::{Mutex, MutexGuard};

use async_trait::async_trait;
use brainid_application_cas::CasProtocolConfig;
use brainid_protocol_core::ProtocolUser;
use chrono::Utc;

use crate::constant::{PROXY_GRANTING_TICKET_PREFIX, PROXY_TICKET_PREFIX, TICKET_PREFIX};
use crate::error::CasError;
use crate::service::CasTicketService;
use crate::ticket::CasTicket;
use crate::token::prefixed_random_token;

#[derive(Debug, Default)]
pub struct InMemoryCasTicketService {
    tickets: Mutex<HashMap<String, CasTicket>>,
}

impl InMemoryCasTicketService {
    pub fn new() -> Self {
        Self::default()
    }

    fn tickets(&self) -> MutexGuard<'_, HashMap<String, CasTicket>> {
        self.tickets
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
    }
}

#[async_trait]
impl CasTicketService for InMemoryCasTicketService {
    async fn issue(
        &self,
        config: &CasProtocolConfig,
        user: &ProtocolUser,
        service_url: &str,
    ) -> Result<String, CasError> {
        let time_to_live = config
            .ticket_time_to_live
            .ok_or(CasError::MissingTicketTimeToLive)?;
        let issued_at = Utc::now();
        let ticket = prefixed_random_token(TICKET_PREFIX);
        let authorization = CasTicket {
            ticket_type: Some("ST".to_string()),
            app_id: Some(config.app_id.clone()),
            user_id: Some(user.id.clone()),
            username: Some(user.username.clone()),
            email: user.email.clone(),
            phone: user.phone.clone(),
            full_name: user.full_name.clone(),
            nick_name: user.nick_name.clone(),
            service_url: Some(service_url.to_string()),
            issued_at: Some(issued_at),
            expires_at: Some(issued_at + time_to_live),
            proxies: Vec::new(),
        };
        self.tickets().insert(ticket.clone(), authorization);
        Ok(ticket)
    }

    async fn validate(
        &self,
        config: &CasProtocolConfig,
        service_url: &str,
        ticket: &str,
    ) -> Result<Option<CasTicket>, CasError> {
        let authorization = self.tickets().remove(ticket);
        let Some(authorization) = authorization else {
            return Ok(None);
        };
        let valid = authorization.app_id.as_deref() == Some(config.app_id.as_str())
            && authorization.service_url.as_deref() == Some(service_url)
            && !authorization.is_expired_at(Utc::now());
        Ok(valid.then_some(authorization))
    }

    async fn create_proxy_granting_ticket(
        &self,
        config: &CasProtocolConfig,
        source: &CasTicket,
        proxies: &[String],
    ) -> Result<String, CasError> {
        let time_to_live = config
            .pgt_time_to_live
            .ok_or(CasError::MissingPgtTimeToLive)?;
        let issued_at = Utc::now();
        let pgt_id = prefixed_random_token(PROXY_GRANTING_TICKET_PREFIX);
        let pgt = CasTicket {
            ticket_type: Some("PGT".to_string()),
            app_id: Some(config.app_id.clone()),
            user_id: source.user_id.clone(),
            username: source.username.clone(),
            email: source.email.clone(),
            phone: source.phone.clone(),
            full_name: source.full_name.clone(),
            nick_name: source.nick_name.clone(),
            service_url: source.service_url.clone(),
            issued_at: Some(issued_at),
            expires_at: Some(issued_at + time_to_live),
            proxies: proxies.to_vec(),
        };
        self.tickets().insert(pgt_id.clone(), pgt);
        Ok(pgt_id)
    }

    async fn delete_proxy_granting_ticket(
        &self,
        _config: &CasProtocolConfig,
        pgt_id: &str,
    ) -> Result<(), CasError> {
        self.tickets().remove(pgt_id);
        Ok(())
    }

    async fn find_proxy_granting_ticket(
        &self,
        config: &CasProtocolConfig,
        pgt_id: &str,
    ) -> Result<Option<CasTicket>, CasError> {
        let pgt = self.tickets().get(pgt_id).cloned();
        let Some(pgt) = pgt else {
            return Ok(None);
        };
        let valid = pgt.app_id.as_deref() == Some(config.app_id.as_str())
            && pgt.ticket_type.as_deref() == Some("PGT")
            && !pgt.is_expired_at(Utc::now());
        Ok(valid.then_some(pgt))
    }

    async fn issue_proxy_ticket(
        &self,
        config: &CasProtocolConfig,
        pgt: &CasTicket,
        target_service: &str,
    ) -> Result<String, CasError> {
        let time_to_live = config
            .ticket_time_to_live
            .ok_or(CasError::MissingTicketTimeToLive)?;
        let issued_at = Utc::now();
        let ticket = prefixed_random_token(PROXY_TICKET_PREFIX);
        let mut proxies = pgt.proxies.clone();
        if let Some(service_url) = &pgt.service_url {
            proxies.push(service_url.clone());
        }
        let authorization = CasTicket {
            ticket_type: Some("PT".to_string()),
            app_id: Some(config.app_id.clone()),
            user_id: pgt.user_id.clone(),
            username: pgt.username.clone(),
            email: pgt.email.clone(),
            phone: pgt.phone.clone(),
            full_name: pgt.full_name.clone(),
            nick_name: pgt.nick_name.clone(),
            service_url: Some(target_service.to_string()),
            issued_at: Some(issued_at),
            expires_at: Some(issued_at + time_to_live),
            proxies,
        };
        self.tickets().insert(ticket.clone(), authorization);
        Ok(ticket)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_support::{test_config, user};

    #[tokio::test]
    async fn issues_and_consumes_ticket_once() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let service_url = "https://app.example.com/cas";

        let ticket = ticket_service
            .issue(&config, &user(), service_url)
            .await
            .unwrap();
        assert!(ticket.starts_with("ST-"));
        assert_eq!(ticket.len(), 51);

        let validated = ticket_service
            .validate(&config, service_url, &ticket)
            .await
            .unwrap()
            .unwrap();
        assert_eq!(validated.username.as_deref(), Some("alice"));
        assert_eq!(validated.ticket_type.as_deref(), Some("ST"));
        assert_eq!(validated.email.as_deref(), Some("alice@example.com"));
        assert!(validated.proxies.is_empty());
        assert!(
            ticket_service
                .validate(&config, service_url, &ticket)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn rejects_ticket_for_different_service_and_consumes_it() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let ticket = ticket_service
            .issue(&config, &user(), "https://app.example.com/cas")
            .await
            .unwrap();

        assert!(
            ticket_service
                .validate(&config, "https://evil.example.com/cas", &ticket)
                .await
                .unwrap()
                .is_none()
        );
        assert!(
            ticket_service
                .validate(&config, "https://app.example.com/cas", &ticket)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn rejects_ticket_for_different_application() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let ticket = ticket_service
            .issue(&config, &user(), "https://app.example.com/cas")
            .await
            .unwrap();

        assert!(
            ticket_service
                .validate(
                    &test_config("other-app"),
                    "https://app.example.com/cas",
                    &ticket
                )
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn rejects_expired_ticket() {
        let ticket_service = InMemoryCasTicketService::new();
        let mut config = test_config("app-id");
        config.ticket_time_to_live = Some(chrono::Duration::seconds(-1));
        let ticket = ticket_service
            .issue(&config, &user(), "https://app.example.com/cas")
            .await
            .unwrap();

        assert!(
            ticket_service
                .validate(&config, "https://app.example.com/cas", &ticket)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn manages_proxy_granting_ticket_lifecycle() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let service_url = "https://app.example.com/cas";
        let ticket = ticket_service
            .issue(&config, &user(), service_url)
            .await
            .unwrap();
        let source = ticket_service
            .validate(&config, service_url, &ticket)
            .await
            .unwrap()
            .unwrap();

        let pgt_id = ticket_service
            .create_proxy_granting_ticket(&config, &source, &[])
            .await
            .unwrap();
        assert!(pgt_id.starts_with("PGT-"));
        let pgt = ticket_service
            .find_proxy_granting_ticket(&config, &pgt_id)
            .await
            .unwrap()
            .unwrap();
        assert_eq!(pgt.ticket_type.as_deref(), Some("PGT"));
        assert!(
            ticket_service
                .find_proxy_granting_ticket(&test_config("other-app"), &pgt_id)
                .await
                .unwrap()
                .is_none()
        );

        let target_service = "https://target.example.com/app";
        let proxy_ticket = ticket_service
            .issue_proxy_ticket(&config, &pgt, target_service)
            .await
            .unwrap();
        assert!(proxy_ticket.starts_with("PT-"));
        let validated_proxy = ticket_service
            .validate(&config, target_service, &proxy_ticket)
            .await
            .unwrap()
            .unwrap();
        assert_eq!(validated_proxy.ticket_type.as_deref(), Some("PT"));
        assert_eq!(validated_proxy.proxies, vec![service_url.to_string()]);

        ticket_service
            .delete_proxy_granting_ticket(&config, &pgt_id)
            .await
            .unwrap();
        assert!(
            ticket_service
                .find_proxy_granting_ticket(&config, &pgt_id)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn expires_proxy_granting_tickets() {
        let ticket_service = InMemoryCasTicketService::new();
        let mut config = test_config("app-id");
        config.pgt_time_to_live = Some(chrono::Duration::seconds(-1));
        let source = CasTicket {
            ticket_type: Some("ST".to_string()),
            app_id: Some(config.app_id.clone()),
            ..Default::default()
        };
        let pgt_id = ticket_service
            .create_proxy_granting_ticket(&config, &source, &[])
            .await
            .unwrap();
        assert!(
            ticket_service
                .find_proxy_granting_ticket(&config, &pgt_id)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn requires_configured_time_to_live() {
        let ticket_service = InMemoryCasTicketService::new();
        let mut config = test_config("app-id");
        config.ticket_time_to_live = None;
        let result = ticket_service
            .issue(&config, &user(), "https://app.example.com/cas")
            .await;
        assert_eq!(result, Err(CasError::MissingTicketTimeToLive));

        let mut config = test_config("app-id");
        config.pgt_time_to_live = None;
        let source = CasTicket::default();
        let result = ticket_service
            .create_proxy_granting_ticket(&config, &source, &[])
            .await;
        assert_eq!(result, Err(CasError::MissingPgtTimeToLive));
    }
}
