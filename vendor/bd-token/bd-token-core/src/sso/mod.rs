mod checker;
mod session_store;
mod sign;
mod slo;
mod ticket_store;

pub use checker::{LocalTicketChecker, TicketChecker};
pub use session_store::SsoSessionStore;
pub use sign::{RequestSign, map_sign_err_to_sso};
pub use slo::{NoopSloNotifier, SloNotifier};
pub use ticket_store::SsoTicketStore;

#[cfg(feature = "sso-http")]
pub use checker::HttpTicketChecker;
#[cfg(feature = "sso-http")]
pub use slo::{HttpSloNotifier, SignedSloNotifier};

use std::collections::BTreeMap;
use std::sync::Arc;

use chrono::{DateTime, Duration as ChronoDuration, Utc};
use serde::{Deserialize, Serialize};

use crate::error::{BdTokenError, BdTokenResult};
use crate::keys::{LOGIN_TYPE_DEFAULT, LOGIN_TYPE_SSO, LOGIN_TYPE_SSO_CLIENT};
use crate::manager::BdTokenManager;

type LogoutCallback = Arc<dyn Fn(&str) -> bool + Send + Sync>;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SsoTicket {
    pub ticket_id: String,

    pub service: String,

    pub login_id: String,

    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub device_id: Option<String>,

    pub create_time: DateTime<Utc>,

    pub expire_time: DateTime<Utc>,

    pub used: bool,
}

impl SsoTicket {
    pub fn new(login_id: String, service: String, timeout_seconds: i64) -> Self {
        let now = Utc::now();
        Self {
            ticket_id: uuid::Uuid::new_v4().to_string(),
            service,
            login_id,
            device_id: None,
            create_time: now,
            expire_time: now + ChronoDuration::seconds(timeout_seconds),
            used: false,
        }
    }

    pub fn new_with_device(
        login_id: String,
        service: String,
        timeout_seconds: i64,
        device_id: Option<String>,
    ) -> Self {
        let mut ticket = Self::new(login_id, service, timeout_seconds);
        ticket.device_id = device_id.filter(|value| !value.trim().is_empty());
        ticket
    }

    pub fn is_expired(&self) -> bool {
        Utc::now() > self.expire_time
    }

    pub fn is_valid(&self) -> bool {
        !self.used && !self.is_expired()
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SsoLoginResult {
    pub ticket: SsoTicket,

    pub token: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SsoSession {
    pub login_id: String,

    pub clients: Vec<String>,

    #[serde(default)]
    pub device_clients: BTreeMap<String, Vec<String>>,

    pub create_time: DateTime<Utc>,

    pub last_active_time: DateTime<Utc>,
}

impl SsoSession {
    pub fn new(login_id: String) -> Self {
        let now = Utc::now();
        Self {
            login_id,
            clients: Vec::new(),
            device_clients: BTreeMap::new(),
            create_time: now,
            last_active_time: now,
        }
    }

    pub fn add_client(&mut self, service: String) {
        if !self.clients.contains(&service) {
            self.clients.push(service);
        }
        self.last_active_time = Utc::now();
    }

    pub fn remove_client(&mut self, service: &str) {
        self.clients.retain(|c| c != service);
        self.last_active_time = Utc::now();
    }

    pub fn add_client_for_device(&mut self, service: String, device_id: &str) {
        if device_id.trim().is_empty() {
            self.add_client(service);
            return;
        }
        self.add_client(service.clone());
        let clients = self
            .device_clients
            .entry(device_id.to_string())
            .or_default();
        if !clients.contains(&service) {
            clients.push(service);
        }
    }

    pub fn clients_for_device(&self, device_id: &str) -> Vec<String> {
        self.device_clients
            .get(device_id)
            .cloned()
            .unwrap_or_default()
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CheckTicketResult {
    pub login_id: String,

    pub remain_seconds: i64,

    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub device_id: Option<String>,
}

pub struct SsoServer {
    manager: Arc<BdTokenManager>,
    tickets: SsoTicketStore,
    sessions: SsoSessionStore,
    sign: RequestSign,
    slo_notifier: Arc<dyn SloNotifier>,
    ticket_timeout: i64,
    session_timeout: i64,
    allow_cross_domain: bool,
    allowed_origins: Vec<String>,
}

impl std::fmt::Debug for SsoServer {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("SsoServer { .. }")
    }
}

impl SsoServer {
    pub fn new(manager: Arc<BdTokenManager>) -> Self {
        let dao = manager.dao().clone();
        let cfg = SsoConfig::default();
        let session_timeout = manager.dao().config().timeout;
        Self {
            tickets: SsoTicketStore::new(dao.clone(), cfg.ticket_timeout),
            sessions: SsoSessionStore::new(dao.clone(), session_timeout),
            sign: RequestSign::new(cfg.sign_secret.clone(), cfg.sign_window_secs).with_dao(dao),
            slo_notifier: Arc::new(NoopSloNotifier),
            manager,
            ticket_timeout: cfg.ticket_timeout,
            session_timeout,
            allow_cross_domain: cfg.allow_cross_domain,
            allowed_origins: cfg.allowed_origins,
        }
    }

    pub fn with_config(mut self, config: &SsoConfig) -> Self {
        self.ticket_timeout = config.ticket_timeout;
        self.session_timeout = config.session_timeout;
        self.allow_cross_domain = config.allow_cross_domain;
        self.allowed_origins = config.allowed_origins.clone();
        let dao = self.manager.dao().clone();
        self.tickets = SsoTicketStore::new(dao.clone(), config.ticket_timeout);
        self.sessions = SsoSessionStore::new(dao.clone(), config.session_timeout);
        self.sign =
            RequestSign::new(config.sign_secret.clone(), config.sign_window_secs).with_dao(dao);
        self
    }

    pub fn with_session_timeout(mut self, timeout: i64) -> Self {
        self.session_timeout = timeout;
        let dao = self.manager.dao().clone();
        self.sessions = SsoSessionStore::new(dao, timeout);
        self
    }

    pub fn with_ticket_timeout(mut self, timeout: i64) -> Self {
        self.ticket_timeout = timeout;
        let dao = self.manager.dao().clone();
        self.tickets = SsoTicketStore::new(dao, timeout);
        self
    }

    pub fn with_slo_notifier(mut self, notifier: Arc<dyn SloNotifier>) -> Self {
        self.slo_notifier = notifier;
        self
    }

    pub fn sign(&self) -> &RequestSign {
        &self.sign
    }

    pub fn is_allowed_origin(&self, origin: &str) -> bool {
        if !self.allow_cross_domain {
            return false;
        }
        self.allowed_origins
            .iter()
            .any(|allowed| allowed == "*" || allowed == origin)
    }

    fn validate_service_access(&self, service: &str) -> BdTokenResult<()> {
        if !self.allow_cross_domain {
            return Ok(());
        }
        if self
            .allowed_origins
            .iter()
            .any(|allowed| allowed == "*" || allowed == service)
        {
            return Ok(());
        }
        Err(BdTokenError::ServiceMismatch)
    }

    pub async fn create_ticket(
        &self,
        login_id: String,
        service: String,
    ) -> BdTokenResult<SsoTicket> {
        self.create_ticket_with_device(login_id, service, None)
            .await
    }

    pub async fn create_ticket_with_device(
        &self,
        login_id: String,
        service: String,
        device_id: Option<String>,
    ) -> BdTokenResult<SsoTicket> {
        self.validate_service_access(&service)?;
        let device_id = device_id
            .map(|value| value.trim().to_string())
            .filter(|value| !value.is_empty());
        let ticket = SsoTicket::new_with_device(
            login_id.clone(),
            service.clone(),
            self.ticket_timeout,
            device_id.clone(),
        );
        self.tickets.save(&ticket).await?;
        match device_id.as_deref() {
            Some(device_id) => {
                self.sessions
                    .upsert_client_for_device(&login_id, &service, device_id)
                    .await?;
            }
            None => self.sessions.upsert_client(&login_id, &service).await?,
        }
        Ok(ticket)
    }

    pub async fn validate_ticket(&self, ticket_id: &str, service: &str) -> BdTokenResult<String> {
        self.validate_ticket_with_device(ticket_id, service)
            .await
            .map(|(login_id, _)| login_id)
    }

    pub async fn validate_ticket_with_device(
        &self,
        ticket_id: &str,
        service: &str,
    ) -> BdTokenResult<(String, Option<String>)> {
        self.validate_service_access(service)?;

        let (preview, _) = self.tickets.check(ticket_id, service).await?;
        if !self.check_session(&preview).await {
            return Err(BdTokenError::SsoSessionNotFound);
        }
        self.tickets.consume_with_device(ticket_id, service).await
    }

    pub async fn check_ticket(
        &self,
        ticket_id: &str,
        service: &str,
    ) -> BdTokenResult<CheckTicketResult> {
        self.validate_service_access(service)?;
        let (login_id, remain_seconds, device_id) =
            self.tickets.check_with_device(ticket_id, service).await?;
        Ok(CheckTicketResult {
            login_id,
            remain_seconds,
            device_id,
        })
    }

    pub fn build_slo_logout_urls(client_urls: &[String]) -> Vec<String> {
        client_urls
            .iter()
            .map(|client| {
                let base = client.trim_end_matches('/');
                format!(
                    "{}/sso/logout?slo=1&service={}",
                    base,
                    urlencoding::encode(client)
                )
            })
            .collect()
    }

    pub fn build_slo_logout_urls_by_device(client_urls: &[String], device_id: &str) -> Vec<String> {
        let suffix = format!("&deviceId={}", urlencoding::encode(device_id));
        Self::build_slo_logout_urls(client_urls)
            .into_iter()
            .map(|url| format!("{url}{suffix}"))
            .collect()
    }

    pub async fn logout_with_slo(&self, login_id: &str) -> BdTokenResult<Vec<String>> {
        let clients = self.logout(login_id).await?;
        let urls = Self::build_slo_logout_urls(&clients);
        for url in &urls {
            if let Err(e) = self.slo_notifier.notify_logout(url, login_id).await {
                tracing::warn!(url = %url, error = %e, "SLO notify failed");
            }
        }
        Ok(urls)
    }

    pub async fn logout_with_slo_by_device(
        &self,
        login_id: &str,
        device_id: &str,
    ) -> BdTokenResult<Vec<String>> {
        let clients = self.logout_by_device(login_id, device_id).await?;
        let urls = Self::build_slo_logout_urls_by_device(&clients, device_id);
        for url in &urls {
            if let Err(e) = self.slo_notifier.notify_logout(url, login_id).await {
                tracing::warn!(url = %url, error = %e, "SLO notify failed");
            }
        }
        Ok(urls)
    }

    pub async fn login(&self, login_id: String, service: String) -> BdTokenResult<SsoTicket> {
        self.login_with_token(login_id, service)
            .await
            .map(|result| result.ticket)
    }

    pub async fn login_with_token(
        &self,
        login_id: String,
        service: String,
    ) -> BdTokenResult<SsoLoginResult> {
        self.validate_service_access(&service)?;
        let token = self
            .manager
            .login_with_options(
                &login_id,
                Some(LOGIN_TYPE_SSO.to_string()),
                None,
                Some(serde_json::json!({
                    "sso_mode": true,
                    "service": service.clone()
                })),
                None,
                None,
            )
            .await?;
        let ticket = self.create_ticket(login_id, service).await?;
        Ok(SsoLoginResult {
            ticket,
            token: token.as_str().to_string(),
        })
    }

    pub async fn login_with_token_and_device(
        &self,
        login_id: String,
        service: String,
        device_id: String,
    ) -> BdTokenResult<SsoLoginResult> {
        let device_id = device_id.trim().to_string();
        if device_id.is_empty() {
            return Err(BdTokenError::ConfigError(
                "SSO device_id must not be empty".to_string(),
            ));
        }
        self.validate_service_access(&service)?;
        let token = self
            .manager
            .login_with_options(
                &login_id,
                Some(LOGIN_TYPE_SSO.to_string()),
                Some(device_id.clone()),
                Some(serde_json::json!({
                    "sso_mode": true,
                    "service": service.clone(),
                    "device_id": device_id.clone()
                })),
                None,
                None,
            )
            .await?;
        let ticket = self
            .create_ticket_with_device(login_id, service, Some(device_id))
            .await?;
        Ok(SsoLoginResult {
            ticket,
            token: token.as_str().to_string(),
        })
    }

    pub async fn logout(&self, login_id: &str) -> BdTokenResult<Vec<String>> {
        let clients = self.sessions.remove(login_id).await?;
        let _ = self
            .manager
            .logout_by_login_id(LOGIN_TYPE_SSO, login_id)
            .await;
        let _ = self
            .manager
            .logout_by_login_id(LOGIN_TYPE_SSO_CLIENT, login_id)
            .await;
        self.manager
            .logout_by_login_id(LOGIN_TYPE_DEFAULT, login_id)
            .await?;
        Ok(clients)
    }

    pub async fn logout_by_device(
        &self,
        login_id: &str,
        device_id: &str,
    ) -> BdTokenResult<Vec<String>> {
        let device_id = device_id.trim();
        if device_id.is_empty() {
            return Ok(Vec::new());
        }
        let clients = self.sessions.remove_device(login_id, device_id).await?;
        let _ = self
            .manager
            .logout_by_login_id_and_device(LOGIN_TYPE_SSO, login_id, device_id)
            .await;
        let _ = self
            .manager
            .logout_by_login_id_and_device(LOGIN_TYPE_SSO_CLIENT, login_id, device_id)
            .await;
        self.manager
            .logout_by_login_id_and_device(LOGIN_TYPE_DEFAULT, login_id, device_id)
            .await?;
        Ok(clients)
    }

    pub async fn get_session(&self, login_id: &str) -> Option<SsoSession> {
        self.sessions.get(login_id).await.ok().flatten()
    }

    pub async fn check_session(&self, login_id: &str) -> bool {
        if self.get_session(login_id).await.is_none() {
            return false;
        }
        let Ok(tokens) = self
            .manager
            .get_token_value_list_by_login_id(LOGIN_TYPE_SSO, login_id, None)
            .await
        else {
            return false;
        };
        for token in tokens {
            if self.manager.is_valid(&crate::TokenValue::new(token)).await {
                return true;
            }
        }
        false
    }

    pub async fn cleanup_expired_tickets(&self) {}

    pub async fn get_active_clients(&self, login_id: &str) -> Vec<String> {
        self.get_session(login_id)
            .await
            .map(|s| s.clients)
            .unwrap_or_default()
    }

    pub async fn get_active_clients_for_device(
        &self,
        login_id: &str,
        device_id: &str,
    ) -> Vec<String> {
        self.get_session(login_id)
            .await
            .map(|session| session.clients_for_device(device_id))
            .unwrap_or_default()
    }

    pub async fn is_logged_in(&self, login_id: &str) -> bool {
        if self.get_session(login_id).await.is_none() {
            return false;
        }
        self.manager
            .get_token_value_list_by_login_id(LOGIN_TYPE_SSO, login_id, None)
            .await
            .map(|v| !v.is_empty())
            .unwrap_or(false)
    }
}

pub struct SsoClient {
    manager: Arc<BdTokenManager>,
    server_url: String,
    service_url: String,
    logout_callback: Option<LogoutCallback>,
    checker: Option<Arc<dyn TicketChecker>>,
}

impl std::fmt::Debug for SsoClient {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("SsoClient { .. }")
    }
}

impl SsoClient {
    pub fn new(manager: Arc<BdTokenManager>, server_url: String, service_url: String) -> Self {
        Self {
            manager,
            server_url,
            service_url,
            logout_callback: None,
            checker: None,
        }
    }

    pub fn with_logout_callback<F>(mut self, callback: F) -> Self
    where
        F: Fn(&str) -> bool + Send + Sync + 'static,
    {
        self.logout_callback = Some(Arc::new(callback));
        self
    }

    pub fn with_ticket_checker(mut self, checker: Arc<dyn TicketChecker>) -> Self {
        self.checker = Some(checker);
        self
    }

    pub fn get_login_url(&self) -> String {
        format!(
            "{}?service={}",
            self.server_url,
            urlencoding::encode(&self.service_url)
        )
    }

    pub fn get_logout_url(&self) -> String {
        format!(
            "{}/logout?service={}",
            self.server_url,
            urlencoding::encode(&self.service_url)
        )
    }

    pub async fn check_local_login(&self, login_id: &str) -> bool {
        let sso_ok = self
            .manager
            .get_token_value_list_by_login_id(LOGIN_TYPE_SSO_CLIENT, login_id, None)
            .await
            .map(|v| !v.is_empty())
            .unwrap_or(false);
        if sso_ok {
            return true;
        }
        self.manager
            .get_token_value_list_by_login_id(LOGIN_TYPE_DEFAULT, login_id, None)
            .await
            .map(|v| !v.is_empty())
            .unwrap_or(false)
    }

    pub async fn process_ticket(&self, ticket: &str, service: &str) -> BdTokenResult<String> {
        if service != self.service_url {
            return Err(BdTokenError::ServiceMismatch);
        }
        let checker = self.checker.as_ref().ok_or_else(|| {
            BdTokenError::ConfigError("SSO ticket checker is not configured".into())
        })?;
        checker.check_and_consume(ticket, service).await
    }

    pub async fn login_by_ticket(&self, login_id: String) -> BdTokenResult<String> {
        self.login_by_ticket_with_device(login_id, None).await
    }

    pub async fn login_by_ticket_with_device(
        &self,
        login_id: String,
        device_id: Option<String>,
    ) -> BdTokenResult<String> {
        let device_id = device_id
            .map(|value| value.trim().to_string())
            .filter(|value| !value.is_empty());
        let token = self
            .manager
            .login_with_options(
                &login_id,
                Some(LOGIN_TYPE_SSO_CLIENT.to_string()),
                device_id,
                Some(serde_json::json!({
                    "sso_client": true,
                    "service_url": self.service_url.clone()
                })),
                None,
                None,
            )
            .await?;
        Ok(token.to_string())
    }

    pub async fn handle_logout(&self, login_id: &str) -> BdTokenResult<()> {
        if let Some(callback) = &self.logout_callback {
            callback(login_id);
        }
        let _ = self
            .manager
            .logout_by_login_id(LOGIN_TYPE_SSO_CLIENT, login_id)
            .await;
        self.manager
            .logout_by_login_id(LOGIN_TYPE_DEFAULT, login_id)
            .await?;
        Ok(())
    }

    pub fn server_url(&self) -> &str {
        &self.server_url
    }

    pub fn service_url(&self) -> &str {
        &self.service_url
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SsoConfig {
    pub server_url: String,

    pub ticket_timeout: i64,

    pub session_timeout: i64,

    pub allow_cross_domain: bool,

    pub allowed_origins: Vec<String>,

    pub sign_secret: String,

    pub sign_window_secs: i64,
}

impl Default for SsoConfig {
    fn default() -> Self {
        Self {
            server_url: "http://localhost:8080/sso".to_string(),
            ticket_timeout: 300,
            session_timeout: 1800,
            allow_cross_domain: false,
            allowed_origins: vec![],
            sign_secret: String::new(),
            sign_window_secs: 300,
        }
    }
}

impl SsoConfig {
    pub fn builder() -> SsoConfigBuilder {
        SsoConfigBuilder::default()
    }
}

#[derive(Default)]
pub struct SsoConfigBuilder {
    config: SsoConfig,
}

impl std::fmt::Debug for SsoConfigBuilder {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("SsoConfigBuilder { .. }")
    }
}

impl SsoConfigBuilder {
    pub fn server_url(mut self, url: impl Into<String>) -> Self {
        self.config.server_url = url.into();
        self
    }

    pub fn ticket_timeout(mut self, timeout: i64) -> Self {
        self.config.ticket_timeout = timeout;
        self
    }

    pub fn session_timeout(mut self, timeout: i64) -> Self {
        self.config.session_timeout = timeout;
        self
    }

    pub fn allow_cross_domain(mut self, allow: bool) -> Self {
        self.config.allow_cross_domain = allow;
        self
    }

    pub fn allowed_origins(mut self, origins: Vec<String>) -> Self {
        self.config.allowed_origins = origins;
        self
    }

    pub fn add_allowed_origin(mut self, origin: String) -> Self {
        self.config.allowed_origins.push(origin);
        self
    }

    pub fn sign_secret(mut self, secret: impl Into<String>) -> Self {
        self.config.sign_secret = secret.into();
        self
    }

    pub fn sign_window_secs(mut self, secs: i64) -> Self {
        self.config.sign_window_secs = secs;
        self
    }

    pub fn build(self) -> SsoConfig {
        self.config
    }
}

pub struct SsoManager {
    server: Option<Arc<SsoServer>>,
    client: Option<Arc<SsoClient>>,
    config: SsoConfig,
}

impl std::fmt::Debug for SsoManager {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("SsoManager { .. }")
    }
}

impl SsoManager {
    pub fn new(config: SsoConfig) -> Self {
        Self {
            server: None,
            client: None,
            config,
        }
    }

    pub fn with_server(mut self, server: Arc<SsoServer>) -> Self {
        self.server = Some(server);
        self
    }

    pub fn with_client(mut self, client: Arc<SsoClient>) -> Self {
        self.client = Some(client);
        self
    }

    pub fn server(&self) -> Option<&Arc<SsoServer>> {
        self.server.as_ref()
    }

    pub fn client(&self) -> Option<&Arc<SsoClient>> {
        self.client.as_ref()
    }

    pub fn config(&self) -> &SsoConfig {
        &self.config
    }

    pub fn is_allowed_origin(&self, origin: &str) -> bool {
        if !self.config.allow_cross_domain {
            return false;
        }
        self.config
            .allowed_origins
            .iter()
            .any(|allowed| allowed == "*" || allowed == origin)
    }
}

#[cfg(test)]
mod device_tests {
    use std::sync::{Arc, Mutex};

    use async_trait::async_trait;
    use bd_token_storage_memory::MemoryStorage;

    use super::*;
    use crate::config::BdTokenConfig;
    use crate::token::TokenValue;

    fn test_manager() -> Arc<BdTokenManager> {
        let config = BdTokenConfig {
            is_concurrent: true,
            ..Default::default()
        };
        Arc::new(BdTokenManager::new(Arc::new(MemoryStorage::new()), config))
    }

    fn test_server() -> (Arc<BdTokenManager>, SsoServer) {
        let manager = test_manager();
        let server = SsoServer::new(manager.clone());
        (manager, server)
    }

    #[tokio::test]
    async fn login_with_token_and_device_persists_device_and_ticket_metadata() {
        let (manager, server) = test_server();
        let result = server
            .login_with_token_and_device(
                "user-1".into(),
                "https://app.example".into(),
                "device-a".into(),
            )
            .await
            .unwrap();
        assert_eq!(result.ticket.device_id.as_deref(), Some("device-a"));
        let info = manager
            .get_token_info(&TokenValue::new(&result.token))
            .await
            .unwrap();
        assert_eq!(info.device.as_deref(), Some("device-a"));
        let session = server.get_session("user-1").await.unwrap();
        assert_eq!(
            session.clients_for_device("device-a"),
            vec!["https://app.example".to_string()]
        );
        assert_eq!(
            server
                .get_active_clients_for_device("user-1", "device-a")
                .await,
            vec!["https://app.example".to_string()]
        );
        let checked = server
            .check_ticket(&result.ticket.ticket_id, "https://app.example")
            .await
            .unwrap();
        assert_eq!(checked.device_id.as_deref(), Some("device-a"));
        let (login_id, device) = server
            .validate_ticket_with_device(&result.ticket.ticket_id, "https://app.example")
            .await
            .unwrap();
        assert_eq!(login_id, "user-1");
        assert_eq!(device.as_deref(), Some("device-a"));
        assert!(matches!(
            server
                .validate_ticket(&result.ticket.ticket_id, "https://app.example")
                .await,
            Err(BdTokenError::InvalidTicket)
        ));
    }

    #[tokio::test]
    async fn logout_by_device_revokes_only_that_device() {
        let (manager, server) = test_server();
        let a1 = server
            .login_with_token_and_device(
                "user-1".into(),
                "https://app-a.example".into(),
                "device-a".into(),
            )
            .await
            .unwrap();
        let a2 = server
            .login_with_token_and_device(
                "user-1".into(),
                "https://app-a.example".into(),
                "device-a".into(),
            )
            .await
            .unwrap();
        let b = server
            .login_with_token_and_device(
                "user-1".into(),
                "https://app-b.example".into(),
                "device-b".into(),
            )
            .await
            .unwrap();
        let client = SsoClient::new(
            manager.clone(),
            "https://sso.example".into(),
            "https://app-a.example".into(),
        );
        let client_a = client
            .login_by_ticket_with_device("user-1".into(), Some("device-a".into()))
            .await
            .unwrap();
        let client_b = client
            .login_by_ticket_with_device("user-1".into(), Some("device-b".into()))
            .await
            .unwrap();
        assert_eq!(
            manager
                .get_token_info(&TokenValue::new(&client_a))
                .await
                .unwrap()
                .device
                .as_deref(),
            Some("device-a")
        );

        let clients = server.logout_by_device("user-1", "device-a").await.unwrap();
        assert_eq!(clients, vec!["https://app-a.example".to_string()]);
        assert!(!manager.is_valid(&TokenValue::new(&a1.token)).await);
        assert!(!manager.is_valid(&TokenValue::new(&a2.token)).await);
        assert!(!manager.is_valid(&TokenValue::new(&client_a)).await);
        assert!(manager.is_valid(&TokenValue::new(&b.token)).await);
        assert!(manager.is_valid(&TokenValue::new(&client_b)).await);
        assert!(server.check_session("user-1").await);
        assert!(
            server
                .get_active_clients_for_device("user-1", "device-a")
                .await
                .is_empty()
        );
        assert_eq!(
            server
                .get_active_clients_for_device("user-1", "device-b")
                .await,
            vec!["https://app-b.example".to_string()]
        );

        assert!(
            server
                .logout_by_device("user-1", "missing")
                .await
                .unwrap()
                .is_empty()
        );
        assert!(
            server
                .logout_by_device("user-1", "  ")
                .await
                .unwrap()
                .is_empty()
        );
        assert!(manager.is_valid(&TokenValue::new(&b.token)).await);

        server.logout("user-1").await.unwrap();
        assert!(!manager.is_valid(&TokenValue::new(&b.token)).await);
        assert!(!manager.is_valid(&TokenValue::new(&client_b)).await);
        assert!(!server.check_session("user-1").await);
        assert!(server.get_session("user-1").await.is_none());
    }

    #[tokio::test]
    async fn login_without_device_keeps_old_semantics_and_all_logout_clears_devices() {
        let (manager, server) = test_server();
        let plain = server
            .login_with_token("user-1".into(), "https://app.example".into())
            .await
            .unwrap();
        assert_eq!(plain.ticket.device_id, None);
        assert!(
            server
                .get_active_clients_for_device("user-1", "device-a")
                .await
                .is_empty()
        );
        assert!(
            server
                .login_with_token_and_device(
                    "user-1".into(),
                    "https://app.example".into(),
                    "   ".into(),
                )
                .await
                .is_err()
        );

        let a = server
            .login_with_token_and_device(
                "user-1".into(),
                "https://app.example".into(),
                "device-a".into(),
            )
            .await
            .unwrap();
        let b = server
            .login_with_token_and_device(
                "user-1".into(),
                "https://app.example".into(),
                "device-b".into(),
            )
            .await
            .unwrap();
        assert!(manager.is_valid(&TokenValue::new(&a.token)).await);
        assert!(manager.is_valid(&TokenValue::new(&b.token)).await);
        assert!(manager.is_valid(&TokenValue::new(&plain.token)).await);
        server.logout("user-1").await.unwrap();
        assert!(!manager.is_valid(&TokenValue::new(&a.token)).await);
        assert!(!manager.is_valid(&TokenValue::new(&b.token)).await);
        assert!(!manager.is_valid(&TokenValue::new(&plain.token)).await);
    }

    struct RecordingSloNotifier {
        calls: Arc<Mutex<Vec<(String, String)>>>,
    }

    #[async_trait]
    impl SloNotifier for RecordingSloNotifier {
        async fn notify_logout(&self, logout_url: &str, login_id: &str) -> BdTokenResult<()> {
            self.calls
                .lock()
                .unwrap()
                .push((logout_url.to_string(), login_id.to_string()));
            Ok(())
        }
    }

    #[tokio::test]
    async fn logout_with_slo_by_device_only_employs_that_devices_clients() {
        let manager = test_manager();
        let calls = Arc::new(Mutex::new(Vec::new()));
        let server =
            SsoServer::new(manager.clone()).with_slo_notifier(Arc::new(RecordingSloNotifier {
                calls: calls.clone(),
            }));
        let a = server
            .login_with_token_and_device(
                "user-1".into(),
                "https://app-a.example".into(),
                "device-a".into(),
            )
            .await
            .unwrap();
        let b = server
            .login_with_token_and_device(
                "user-1".into(),
                "https://app-b.example".into(),
                "device-b".into(),
            )
            .await
            .unwrap();
        let urls = server
            .logout_with_slo_by_device("user-1", "device-a")
            .await
            .unwrap();
        assert_eq!(urls.len(), 1);
        assert!(urls[0].contains("deviceId=device-a"));
        assert!(urls[0].starts_with("https://app-a.example/sso/logout?"));
        let calls = calls.lock().unwrap();
        assert_eq!(calls.len(), 1);
        assert_eq!(calls[0].0, urls[0]);
        assert_eq!(calls[0].1, "user-1");
        assert!(!manager.is_valid(&TokenValue::new(&a.token)).await);
        assert!(manager.is_valid(&TokenValue::new(&b.token)).await);
    }

    #[tokio::test]
    async fn logout_by_device_does_not_widen_when_logout_range_is_account() {
        let config = BdTokenConfig {
            is_concurrent: true,
            logout_range: crate::config::LogoutRange::Account,
            ..Default::default()
        };
        let manager = Arc::new(BdTokenManager::new(Arc::new(MemoryStorage::new()), config));
        let server = SsoServer::new(manager.clone());
        let a = server
            .login_with_token_and_device(
                "user-1".into(),
                "https://app.example".into(),
                "device-a".into(),
            )
            .await
            .unwrap();
        let b = server
            .login_with_token_and_device(
                "user-1".into(),
                "https://app.example".into(),
                "device-b".into(),
            )
            .await
            .unwrap();
        server.logout_by_device("user-1", "device-a").await.unwrap();
        assert!(!manager.is_valid(&TokenValue::new(&a.token)).await);
        assert!(manager.is_valid(&TokenValue::new(&b.token)).await);
    }
}
