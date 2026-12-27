use std::sync::Arc;
use std::time::Duration;

use crate::config::BdTokenConfig;
use crate::dao::BdTokenDao;
use crate::error::{BdTokenError, BdTokenResult};
use crate::keys::{AccountNs, BdKeys, LoginId};
use crate::session::{BdSession, BdTerminalInfo};
use crate::token::TokenValue;

pub struct SessionRepo {
    dao: Arc<BdTokenDao>,
    config: Arc<BdTokenConfig>,
}

impl std::fmt::Debug for SessionRepo {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("SessionRepo { .. }")
    }
}

impl SessionRepo {
    pub fn new(dao: Arc<BdTokenDao>, config: Arc<BdTokenConfig>) -> Self {
        Self { dao, config }
    }

    fn session_ttl(&self) -> Option<Duration> {
        self.dao.default_ttl()
    }

    fn ns(login_type: &str, login_id: &str) -> BdTokenResult<AccountNs> {
        let id =
            LoginId::try_new(login_id).map_err(|e| BdTokenError::ConfigError(e.to_string()))?;
        Ok(BdKeys::account_ns(login_type, &id))
    }

    fn account_session_key(&self, ns: &AccountNs) -> BdTokenResult<String> {
        self.dao
            .keys()
            .session_by_ns(ns)
            .map_err(|e| BdTokenError::ConfigError(e.to_string()))
    }

    pub async fn get_by_ns(&self, ns: &AccountNs) -> BdTokenResult<BdSession> {
        let key = self.account_session_key(ns)?;
        if let Some(session) = self.dao.get_object::<BdSession>(&key).await? {
            return Ok(session);
        }
        Ok(BdSession::new(ns.as_str()))
    }

    pub async fn get_account_session(
        &self,
        login_type: &str,
        login_id: &str,
    ) -> BdTokenResult<BdSession> {
        let ns = Self::ns(login_type, login_id)?;
        self.get_by_ns(&ns).await
    }

    pub async fn snapshot_account_session(&self, ns: &AccountNs) -> BdTokenResult<Option<String>> {
        let key = self.account_session_key(ns)?;
        self.dao.get_string(&key).await
    }

    pub async fn save_by_ns(&self, ns: &AccountNs, session: &BdSession) -> BdTokenResult<()> {
        let key = self.account_session_key(ns)?;
        self.dao.set_object(&key, session, self.session_ttl()).await
    }

    pub async fn save_account_session(
        &self,
        login_type: &str,
        login_id: &str,
        session: &BdSession,
    ) -> BdTokenResult<()> {
        let ns = Self::ns(login_type, login_id)?;
        self.save_by_ns(&ns, session).await
    }

    pub async fn save_session_object(&self, session: &BdSession) -> BdTokenResult<()> {
        let ns = AccountNs::from_trusted(session.id.clone());
        self.save_by_ns(&ns, session).await
    }

    pub async fn delete_by_ns(&self, ns: &AccountNs) -> BdTokenResult<()> {
        let key = self.account_session_key(ns)?;
        self.dao.delete(&key).await
    }

    pub async fn delete_account_session(
        &self,
        login_type: &str,
        login_id: &str,
    ) -> BdTokenResult<()> {
        let ns = Self::ns(login_type, login_id)?;
        self.delete_by_ns(&ns).await
    }

    pub async fn add_terminal(
        &self,
        ns: &AccountNs,
        terminal: BdTerminalInfo,
    ) -> BdTokenResult<()> {
        let mut session = self.get_by_ns(ns).await?;
        session.add_terminal(terminal);
        self.save_by_ns(ns, &session).await
    }

    pub async fn remove_terminal(&self, ns: &AccountNs, token: &str) -> BdTokenResult<bool> {
        let mut session = self.get_by_ns(ns).await?;
        if session.remove_terminal(token).is_none() {
            return Ok(false);
        }
        self.save_by_ns(ns, &session).await?;
        Ok(true)
    }

    pub async fn terminal_count(&self, ns: &AccountNs) -> BdTokenResult<usize> {
        Ok(self.get_by_ns(ns).await?.terminal_count())
    }

    pub async fn get_terminal_list(
        &self,
        ns: &AccountNs,
        device_type: Option<&str>,
    ) -> BdTokenResult<Vec<BdTerminalInfo>> {
        Ok(self
            .get_by_ns(ns)
            .await?
            .get_terminal_list_by_device_type(device_type))
    }

    pub async fn get_token_list(
        &self,
        ns: &AccountNs,
        device_type: Option<&str>,
    ) -> BdTokenResult<Vec<String>> {
        Ok(self
            .get_by_ns(ns)
            .await?
            .get_token_value_list_by_device_type(device_type))
    }

    pub async fn get_terminal(
        &self,
        ns: &AccountNs,
        token: &str,
    ) -> BdTokenResult<Option<BdTerminalInfo>> {
        Ok(self.get_by_ns(ns).await?.get_terminal(token).cloned())
    }

    fn token_session_ttl(&self) -> Option<Duration> {
        self.dao.default_ttl()
    }

    pub async fn create_token_session(&self, token: &TokenValue) -> BdTokenResult<()> {
        let session = BdSession::new(format!("token-session:{}", token.as_str()));
        self.save_token_session(token, &session).await
    }

    pub async fn save_token_session(
        &self,
        token: &TokenValue,
        session: &BdSession,
    ) -> BdTokenResult<()> {
        let key = self.dao.keys().token_session(token.as_str());
        self.dao
            .set_object(&key, session, self.token_session_ttl())
            .await
    }

    pub async fn get_token_session(&self, token: &TokenValue) -> BdTokenResult<Option<BdSession>> {
        let key = self.dao.keys().token_session(token.as_str());
        self.dao.get_object(&key).await
    }

    pub async fn delete_token_session(&self, token: &TokenValue) -> BdTokenResult<()> {
        self.dao
            .delete(&self.dao.keys().token_session(token.as_str()))
            .await
    }

    pub fn token_session_key(&self, token: &str) -> String {
        self.dao.keys().token_session(token)
    }

    pub fn config(&self) -> &Arc<BdTokenConfig> {
        &self.config
    }
}
