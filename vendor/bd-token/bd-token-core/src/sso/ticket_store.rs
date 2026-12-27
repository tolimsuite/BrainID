use std::sync::Arc;
use std::time::Duration;

use crate::dao::BdTokenDao;
use crate::error::{BdTokenError, BdTokenResult};
use crate::sso::SsoTicket;

pub struct SsoTicketStore {
    dao: Arc<BdTokenDao>,
    ticket_ttl_secs: i64,
}

impl std::fmt::Debug for SsoTicketStore {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("SsoTicketStore { .. }")
    }
}

impl SsoTicketStore {
    pub fn new(dao: Arc<BdTokenDao>, ticket_ttl_secs: i64) -> Self {
        Self {
            dao,
            ticket_ttl_secs,
        }
    }

    fn ttl(&self) -> Option<Duration> {
        if self.ticket_ttl_secs > 0 {
            Some(Duration::from_secs(self.ticket_ttl_secs as u64))
        } else {
            None
        }
    }

    pub async fn save(&self, ticket: &SsoTicket) -> BdTokenResult<()> {
        let key = self.dao.keys().sso_ticket(&ticket.ticket_id);
        self.dao.set_object(&key, ticket, self.ttl()).await
    }

    pub async fn get(&self, ticket_id: &str) -> BdTokenResult<Option<SsoTicket>> {
        let key = self.dao.keys().sso_ticket(ticket_id);
        self.dao.get_object(&key).await
    }

    pub async fn consume(&self, ticket_id: &str, service: &str) -> BdTokenResult<String> {
        self.consume_with_device(ticket_id, service)
            .await
            .map(|(login_id, _)| login_id)
    }

    pub async fn consume_with_device(
        &self,
        ticket_id: &str,
        service: &str,
    ) -> BdTokenResult<(String, Option<String>)> {
        let key = self.dao.keys().sso_ticket(ticket_id);
        let raw = self
            .dao
            .take_string(&key)
            .await?
            .ok_or(BdTokenError::InvalidTicket)?;
        let ticket: SsoTicket = self.dao.decode(&raw)?;
        if !ticket.is_valid() {
            return Err(BdTokenError::TicketExpired);
        }
        if ticket.service != service {
            return Err(BdTokenError::ServiceMismatch);
        }
        Ok((ticket.login_id, ticket.device_id))
    }

    pub async fn check(&self, ticket_id: &str, service: &str) -> BdTokenResult<(String, i64)> {
        let (login_id, remain_seconds, _) = self.check_with_device(ticket_id, service).await?;
        Ok((login_id, remain_seconds))
    }

    pub async fn check_with_device(
        &self,
        ticket_id: &str,
        service: &str,
    ) -> BdTokenResult<(String, i64, Option<String>)> {
        let ticket = self
            .get(ticket_id)
            .await?
            .ok_or(BdTokenError::InvalidTicket)?;
        if !ticket.is_valid() {
            return Err(BdTokenError::TicketExpired);
        }
        if ticket.service != service {
            return Err(BdTokenError::ServiceMismatch);
        }
        let remain = ticket.expire_time.signed_duration_since(chrono::Utc::now());
        Ok((
            ticket.login_id,
            remain.num_seconds().max(0),
            ticket.device_id,
        ))
    }
}
