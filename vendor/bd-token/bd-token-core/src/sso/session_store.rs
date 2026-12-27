use std::sync::Arc;
use std::time::Duration;

use crate::dao::BdTokenDao;
use crate::error::{BdTokenError, BdTokenResult};
use crate::sso::SsoSession;

pub struct SsoSessionStore {
    dao: Arc<BdTokenDao>,
    ttl: Option<Duration>,
}

impl std::fmt::Debug for SsoSessionStore {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("SsoSessionStore { .. }")
    }
}

impl SsoSessionStore {
    pub fn new(dao: Arc<BdTokenDao>, timeout_seconds: i64) -> Self {
        let ttl = (timeout_seconds > 0).then(|| Duration::from_secs(timeout_seconds as u64));
        Self { dao, ttl }
    }

    pub async fn upsert_client(&self, login_id: &str, service: &str) -> BdTokenResult<()> {
        self.upsert_client_inner(login_id, service, None).await
    }

    pub async fn upsert_client_for_device(
        &self,
        login_id: &str,
        service: &str,
        device_id: &str,
    ) -> BdTokenResult<()> {
        self.upsert_client_inner(login_id, service, Some(device_id))
            .await
    }

    async fn upsert_client_inner(
        &self,
        login_id: &str,
        service: &str,
        device_id: Option<&str>,
    ) -> BdTokenResult<()> {
        let key = self.dao.keys().sso_session(login_id);
        for _ in 0..8 {
            let current = self.dao.get_string(&key).await?;
            let mut session = match &current {
                Some(raw) => self.dao.decode::<SsoSession>(raw)?,
                None => SsoSession::new(login_id.to_string()),
            };
            match device_id {
                Some(device_id) => session.add_client_for_device(service.to_string(), device_id),
                None => session.add_client(service.to_string()),
            }
            let new_raw = self.dao.encode(&session)?;
            let ok = self
                .dao
                .cas(&key, current.as_deref(), &new_raw, self.ttl)
                .await?;
            if ok {
                return Ok(());
            }
        }
        Err(BdTokenError::InternalError(
            "SSO session CAS retries exhausted".into(),
        ))
    }

    pub async fn remove_device(
        &self,
        login_id: &str,
        device_id: &str,
    ) -> BdTokenResult<Vec<String>> {
        let key = self.dao.keys().sso_session(login_id);
        for _ in 0..8 {
            let Some(current) = self.dao.get_string(&key).await? else {
                return Ok(Vec::new());
            };
            let mut session = self.dao.decode::<SsoSession>(&current)?;
            let Some(clients) = session.device_clients.remove(device_id) else {
                return Ok(Vec::new());
            };
            let new_raw = self.dao.encode(&session)?;
            let ok = self
                .dao
                .cas(&key, Some(current.as_str()), &new_raw, self.ttl)
                .await?;
            if ok {
                return Ok(clients);
            }
        }
        Err(BdTokenError::InternalError(
            "SSO session CAS retries exhausted".into(),
        ))
    }

    pub async fn remove(&self, login_id: &str) -> BdTokenResult<Vec<String>> {
        let key = self.dao.keys().sso_session(login_id);
        let session = self.dao.get_object::<SsoSession>(&key).await?;
        let clients = session.map(|s| s.clients).unwrap_or_default();
        self.dao.delete(&key).await?;
        Ok(clients)
    }

    pub async fn get(&self, login_id: &str) -> BdTokenResult<Option<SsoSession>> {
        let key = self.dao.keys().sso_session(login_id);
        self.dao.get_object(&key).await
    }
}
