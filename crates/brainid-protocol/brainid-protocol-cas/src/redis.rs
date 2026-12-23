use std::sync::Arc;
use std::time::Duration;

use async_trait::async_trait;
use brainid_application_cas::CasProtocolConfig;
use brainid_protocol_core::ProtocolUser;
use brainid_support::crypto::sha256_hex;
use chrono::Utc;

use crate::constant::{
    PGT_KEY_PREFIX, PROXY_GRANTING_TICKET_PREFIX, PROXY_TICKET_PREFIX, TICKET_KEY_PREFIX,
    TICKET_PREFIX,
};
use crate::error::CasError;
use crate::service::CasTicketService;
use crate::store::CasTicketStore;
use crate::ticket::CasTicket;
use crate::token::prefixed_random_token;

pub struct RedisCasTicketService {
    store: Arc<dyn CasTicketStore>,
}

impl RedisCasTicketService {
    pub fn new(store: Arc<dyn CasTicketStore>) -> Self {
        Self { store }
    }

    fn ticket_key(ticket: &str) -> String {
        format!("{TICKET_KEY_PREFIX}{}", sha256_hex(ticket))
    }

    fn pgt_key(pgt_id: &str) -> String {
        format!("{PGT_KEY_PREFIX}{}", sha256_hex(pgt_id))
    }

    fn serialized(ticket: &CasTicket) -> Result<String, CasError> {
        serde_json::to_string(ticket).map_err(|error| CasError::Serialization(error.to_string()))
    }

    fn deserialized(value: &str) -> Result<CasTicket, CasError> {
        serde_json::from_str(value).map_err(|error| CasError::Serialization(error.to_string()))
    }

    fn positive_ttl(duration: chrono::Duration) -> Result<Duration, CasError> {
        duration.to_std().map_err(|_| CasError::InvalidTimeToLive)
    }
}

#[async_trait]
impl CasTicketService for RedisCasTicketService {
    async fn issue(
        &self,
        config: &CasProtocolConfig,
        user: &ProtocolUser,
        service_url: &str,
    ) -> Result<String, CasError> {
        let time_to_live = config
            .ticket_time_to_live
            .ok_or(CasError::MissingTicketTimeToLive)?;
        let ttl = Self::positive_ttl(time_to_live)?;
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
        self.store
            .set(
                &Self::ticket_key(&ticket),
                &Self::serialized(&authorization)?,
                ttl,
            )
            .await?;
        Ok(ticket)
    }

    async fn validate(
        &self,
        config: &CasProtocolConfig,
        service_url: &str,
        ticket: &str,
    ) -> Result<Option<CasTicket>, CasError> {
        let Some(value) = self.store.get_and_delete(&Self::ticket_key(ticket)).await? else {
            return Ok(None);
        };
        let authorization = Self::deserialized(&value)?;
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
        let ttl = Self::positive_ttl(time_to_live)?;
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
        self.store
            .set(&Self::pgt_key(&pgt_id), &Self::serialized(&pgt)?, ttl)
            .await?;
        Ok(pgt_id)
    }

    async fn delete_proxy_granting_ticket(
        &self,
        _config: &CasProtocolConfig,
        pgt_id: &str,
    ) -> Result<(), CasError> {
        self.store.delete(&Self::pgt_key(pgt_id)).await
    }

    async fn find_proxy_granting_ticket(
        &self,
        config: &CasProtocolConfig,
        pgt_id: &str,
    ) -> Result<Option<CasTicket>, CasError> {
        let Some(value) = self.store.get(&Self::pgt_key(pgt_id)).await? else {
            return Ok(None);
        };
        let pgt = Self::deserialized(&value)?;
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
        let ttl = Self::positive_ttl(time_to_live)?;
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
        self.store
            .set(
                &Self::ticket_key(&ticket),
                &Self::serialized(&authorization)?,
                ttl,
            )
            .await?;
        Ok(ticket)
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use chrono::TimeZone;

    use super::*;
    use crate::test_support::{test_config, user};

    #[derive(Default)]
    struct FakeStore {
        values: Mutex<HashMap<String, (String, Duration)>>,
    }

    impl FakeStore {
        fn put(&self, key: &str, value: &str) {
            self.values
                .lock()
                .unwrap()
                .insert(key.to_string(), (value.to_string(), Duration::from_secs(0)));
        }

        fn ttl(&self, key: &str) -> Option<Duration> {
            self.values.lock().unwrap().get(key).map(|(_, ttl)| *ttl)
        }

        fn contains(&self, key: &str) -> bool {
            self.values.lock().unwrap().contains_key(key)
        }
    }

    #[async_trait]
    impl CasTicketStore for FakeStore {
        async fn set(&self, key: &str, value: &str, ttl: Duration) -> Result<(), CasError> {
            self.values
                .lock()
                .unwrap()
                .insert(key.to_string(), (value.to_string(), ttl));
            Ok(())
        }

        async fn get(&self, key: &str) -> Result<Option<String>, CasError> {
            Ok(self
                .values
                .lock()
                .unwrap()
                .get(key)
                .map(|(value, _)| value.clone()))
        }

        async fn get_and_delete(&self, key: &str) -> Result<Option<String>, CasError> {
            Ok(self
                .values
                .lock()
                .unwrap()
                .remove(key)
                .map(|(value, _)| value))
        }

        async fn delete(&self, key: &str) -> Result<(), CasError> {
            self.values.lock().unwrap().remove(key);
            Ok(())
        }
    }

    fn service() -> (Arc<FakeStore>, RedisCasTicketService) {
        let store = Arc::new(FakeStore::default());
        let service = RedisCasTicketService::new(store.clone());
        (store, service)
    }

    #[tokio::test]
    async fn issues_and_consumes_ticket_once() {
        let (store, ticket_service) = service();
        let config = test_config("app-id");
        let service_url = "https://app.example.com/cas";
        let ticket = ticket_service
            .issue(&config, &user(), service_url)
            .await
            .unwrap();
        assert!(ticket.starts_with("ST-"));
        let ticket_key = RedisCasTicketService::ticket_key(&ticket);
        assert_eq!(
            ticket_key,
            format!("protocol:cas:ticket:{}", sha256_hex(&ticket))
        );
        assert!(store.contains(&ticket_key));
        assert_eq!(store.ttl(&ticket_key), Some(Duration::from_secs(60)));

        let validated = ticket_service
            .validate(&config, service_url, &ticket)
            .await
            .unwrap()
            .unwrap();
        assert_eq!(validated.username.as_deref(), Some("alice"));
        assert!(!store.contains(&ticket_key));
        assert!(
            ticket_service
                .validate(&config, service_url, &ticket)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn rejects_ticket_for_different_service_and_application() {
        let (store, ticket_service) = service();
        let config = test_config("app-id");
        let service_url = "https://app.example.com/cas";
        let ticket = ticket_service
            .issue(&config, &user(), service_url)
            .await
            .unwrap();
        assert!(
            ticket_service
                .validate(&config, "https://evil.example.com/cas", &ticket)
                .await
                .unwrap()
                .is_none()
        );
        assert!(!store.contains(&RedisCasTicketService::ticket_key(&ticket)));

        let ticket = ticket_service
            .issue(&config, &user(), service_url)
            .await
            .unwrap();
        assert!(
            ticket_service
                .validate(&test_config("other-app"), service_url, &ticket)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn manages_proxy_granting_ticket_lifecycle() {
        let (store, ticket_service) = service();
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
        let pgt_key = RedisCasTicketService::pgt_key(&pgt_id);
        assert_eq!(store.ttl(&pgt_key), Some(Duration::from_secs(28800)));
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
        assert!(!store.contains(&pgt_key));
        assert!(
            ticket_service
                .find_proxy_granting_ticket(&config, &pgt_id)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn rejects_expired_and_wrong_type_stored_tickets() {
        let (store, ticket_service) = service();
        let config = test_config("app-id");
        let expired = CasTicket {
            ticket_type: Some("ST".to_string()),
            app_id: Some(config.app_id.clone()),
            service_url: Some("https://app.example.com/cas".to_string()),
            expires_at: Some(Utc.with_ymd_and_hms(2020, 1, 1, 0, 0, 0).unwrap()),
            ..Default::default()
        };
        let ticket = "ST-expired";
        store.put(
            &RedisCasTicketService::ticket_key(ticket),
            &serde_json::to_string(&expired).unwrap(),
        );
        assert!(
            ticket_service
                .validate(&config, "https://app.example.com/cas", ticket)
                .await
                .unwrap()
                .is_none()
        );

        let wrong_type = CasTicket {
            ticket_type: Some("ST".to_string()),
            app_id: Some(config.app_id.clone()),
            expires_at: Some(Utc::now() + chrono::Duration::seconds(60)),
            ..Default::default()
        };
        store.put(
            &RedisCasTicketService::pgt_key("PGT-wrong"),
            &serde_json::to_string(&wrong_type).unwrap(),
        );
        assert!(
            ticket_service
                .find_proxy_granting_ticket(&config, "PGT-wrong")
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn reports_serialization_and_time_to_live_errors() {
        let (store, ticket_service) = service();
        let config = test_config("app-id");
        store.put(&RedisCasTicketService::ticket_key("ST-bad"), "not-json");
        let result = ticket_service
            .validate(&config, "https://app.example.com/cas", "ST-bad")
            .await;
        assert!(matches!(result, Err(CasError::Serialization(_))));

        let mut missing = config.clone();
        missing.ticket_time_to_live = None;
        assert_eq!(
            ticket_service
                .issue(&missing, &user(), "https://app.example.com/cas")
                .await,
            Err(CasError::MissingTicketTimeToLive)
        );

        let mut missing = config.clone();
        missing.pgt_time_to_live = None;
        assert_eq!(
            ticket_service
                .create_proxy_granting_ticket(&missing, &CasTicket::default(), &[])
                .await,
            Err(CasError::MissingPgtTimeToLive)
        );

        let mut negative = config;
        negative.ticket_time_to_live = Some(chrono::Duration::seconds(-1));
        assert_eq!(
            ticket_service
                .issue(&negative, &user(), "https://app.example.com/cas")
                .await,
            Err(CasError::InvalidTimeToLive)
        );
    }
}
