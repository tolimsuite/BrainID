use std::time::Duration;

use crate::error::{BdTokenError, BdTokenResult};
use crate::manager::BdTokenManager;
use crate::token::TokenValue;

pub const DEFAULT_SAFE_SERVICE: &str = "";

pub const SAFE_AUTH_VALUE: &str = "ok";

impl BdTokenManager {
    fn safe_key(&self, token: &str, service: &str) -> String {
        self.keys().safe(token, service)
    }

    pub async fn open_safe(
        &self,
        token: &TokenValue,
        service: &str,
        safe_time: i64,
    ) -> BdTokenResult<()> {
        if safe_time < 0 {
            return Err(BdTokenError::ConfigError(
                "safe_time must be >= 0".to_string(),
            ));
        }

        let ttl = if safe_time == 0 {
            None
        } else {
            Some(Duration::from_secs(safe_time as u64))
        };

        self.dao
            .set_string(
                &self.safe_key(token.as_str(), service),
                SAFE_AUTH_VALUE,
                ttl,
            )
            .await?;

        self.event_bus
            .publish(crate::event::BdTokenEvent::open_safe(
                token.as_str(),
                service,
            ))
            .await;

        Ok(())
    }

    pub async fn is_safe(&self, token: &TokenValue, service: &str) -> BdTokenResult<bool> {
        if token.as_str().is_empty() {
            return Ok(false);
        }

        if !self.is_valid(token).await {
            return Ok(false);
        }

        Ok(self
            .dao
            .get_string(&self.safe_key(token.as_str(), service))
            .await?
            .as_deref()
            == Some(SAFE_AUTH_VALUE))
    }

    pub async fn check_safe(&self, token: &TokenValue, service: &str) -> BdTokenResult<()> {
        if !self.is_valid(token).await {
            return Err(BdTokenError::NotLogin);
        }

        if !self.is_safe(token, service).await? {
            return Err(BdTokenError::NotSafe(service.to_string()));
        }

        let event = crate::event::BdTokenEvent::safe_verify(token.as_str(), service);
        self.event_bus.publish(event).await;

        Ok(())
    }

    pub async fn close_safe(&self, token: &TokenValue, service: &str) -> BdTokenResult<()> {
        self.dao
            .delete(&self.safe_key(token.as_str(), service))
            .await?;

        self.event_bus
            .publish(crate::event::BdTokenEvent::close_safe(
                token.as_str(),
                service,
            ))
            .await;

        Ok(())
    }

    pub async fn get_safe_time(
        &self,
        token: &TokenValue,
        service: &str,
    ) -> BdTokenResult<Option<i64>> {
        match self.dao.ttl(&self.safe_key(token.as_str(), service)).await {
            Ok(Some(d)) => Ok(Some(d.as_secs() as i64)),
            Ok(None) => Ok(None),
            Err(e) => Err(e),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::config::BdTokenConfig;
    use bd_token_storage_memory::MemoryStorage;
    use std::sync::Arc;

    fn manager() -> BdTokenManager {
        BdTokenManager::new(Arc::new(MemoryStorage::new()), BdTokenConfig::default())
    }

    #[tokio::test]
    async fn open_check_close_safe() {
        let mgr = manager();
        let token = mgr.login("u1").await.unwrap();
        assert!(!mgr.is_safe(&token, DEFAULT_SAFE_SERVICE).await.unwrap());
        mgr.open_safe(&token, "pay", 120).await.unwrap();
        assert!(mgr.is_safe(&token, "pay").await.unwrap());
        mgr.check_safe(&token, "pay").await.unwrap();
        mgr.close_safe(&token, "pay").await.unwrap();
        assert!(!mgr.is_safe(&token, "pay").await.unwrap());
    }
}
