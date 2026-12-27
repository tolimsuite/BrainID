use std::time::Duration;

use crate::error::{BdTokenError, BdTokenResult};
use crate::keys::LOGIN_TYPE_DEFAULT;
use crate::manager::BdTokenManager;

pub const DEFAULT_DISABLE_SERVICE: &str = "login";

pub const MIN_DISABLE_LEVEL: i32 = 1;

pub const NOT_DISABLE_LEVEL: i32 = -2;

pub const DEFAULT_DISABLE_LEVEL: i32 = 1;

impl BdTokenManager {
    #[inline]
    fn disable_key_ns(&self, login_type: &str, login_id: &str, service: &str) -> String {
        self.keys().disable(login_type, login_id, service)
    }

    pub async fn disable_level_with_type(
        &self,
        login_type: &str,
        login_id: &str,
        service: &str,
        level: i32,
        time: i64,
    ) -> BdTokenResult<()> {
        if login_id.trim().is_empty() {
            return Err(BdTokenError::ConfigError(
                "login_id is required for disable".to_string(),
            ));
        }
        if service.trim().is_empty() {
            return Err(BdTokenError::ConfigError(
                "service is required for disable".to_string(),
            ));
        }
        if level < MIN_DISABLE_LEVEL && level != 0 {
            return Err(BdTokenError::ConfigError(format!(
                "disable level must be >= {MIN_DISABLE_LEVEL} (0 allowed)"
            )));
        }

        let ttl = if time < 0 {
            None
        } else {
            Some(Duration::from_secs(time as u64))
        };

        self.dao
            .set_string(
                &self.disable_key_ns(login_type, login_id, service),
                &level.to_string(),
                ttl,
            )
            .await?;

        let ns = self.account_ns(login_type, login_id);
        let event = crate::event::BdTokenEvent::banned(ns.as_str(), service, level)
            .with_login_type(login_type);
        self.event_bus.publish(event).await;

        Ok(())
    }

    pub async fn disable_with_type(
        &self,
        login_type: &str,
        login_id: &str,
        time: i64,
    ) -> BdTokenResult<()> {
        self.disable_level_with_type(
            login_type,
            login_id,
            DEFAULT_DISABLE_SERVICE,
            DEFAULT_DISABLE_LEVEL,
            time,
        )
        .await
    }

    pub async fn get_disable_level_with_type(
        &self,
        login_type: &str,
        login_id: &str,
        service: &str,
    ) -> BdTokenResult<i32> {
        let key = self.disable_key_ns(login_type, login_id, service);
        let value = self.dao.get_string(&key).await?;

        if let Some(v) = value {
            return v.parse::<i32>().map_err(|_| {
                BdTokenError::StorageError(format!("invalid disable level for key {key}"))
            });
        }

        if let Some(level) = self.authz_service().is_disabled(login_id, service).await? {
            return Ok(level);
        }

        Ok(NOT_DISABLE_LEVEL)
    }

    pub async fn is_disable_level_with_type(
        &self,
        login_type: &str,
        login_id: &str,
        service: &str,
        level: i32,
    ) -> BdTokenResult<bool> {
        let disable_level = self
            .get_disable_level_with_type(login_type, login_id, service)
            .await?;
        if disable_level == NOT_DISABLE_LEVEL {
            return Ok(false);
        }
        Ok(disable_level >= level)
    }

    pub async fn check_disable_level_with_type(
        &self,
        login_type: &str,
        login_id: &str,
        service: &str,
        level: i32,
    ) -> BdTokenResult<()> {
        let disable_level = self
            .get_disable_level_with_type(login_type, login_id, service)
            .await?;
        if disable_level == NOT_DISABLE_LEVEL {
            return Ok(());
        }
        if disable_level >= level {
            return Err(BdTokenError::AccountBanned(format!(
                "service={service} level={disable_level}"
            )));
        }
        Ok(())
    }

    pub async fn check_disable_services_with_type(
        &self,
        login_type: &str,
        login_id: &str,
        services: &[&str],
        level: i32,
    ) -> BdTokenResult<()> {
        for service in services {
            self.check_disable_level_with_type(login_type, login_id, service, level)
                .await?;
        }
        Ok(())
    }

    pub async fn untie_disable_with_type(
        &self,
        login_type: &str,
        login_id: &str,
        service: &str,
    ) -> BdTokenResult<()> {
        self.dao
            .delete(&self.disable_key_ns(login_type, login_id, service))
            .await?;

        let ns = self.account_ns(login_type, login_id);
        let event =
            crate::event::BdTokenEvent::unbanned(ns.as_str(), service).with_login_type(login_type);
        self.event_bus.publish(event).await;

        Ok(())
    }

    pub async fn disable_level(
        &self,
        login_id: &str,
        service: &str,
        level: i32,
        time: i64,
    ) -> BdTokenResult<()> {
        self.disable_level_with_type(LOGIN_TYPE_DEFAULT, login_id, service, level, time)
            .await
    }

    pub async fn disable(&self, login_id: &str, time: i64) -> BdTokenResult<()> {
        self.disable_with_type(LOGIN_TYPE_DEFAULT, login_id, time)
            .await
    }

    pub async fn get_disable_level(&self, login_id: &str, service: &str) -> BdTokenResult<i32> {
        self.get_disable_level_with_type(LOGIN_TYPE_DEFAULT, login_id, service)
            .await
    }

    pub async fn is_disable_level(
        &self,
        login_id: &str,
        service: &str,
        level: i32,
    ) -> BdTokenResult<bool> {
        self.is_disable_level_with_type(LOGIN_TYPE_DEFAULT, login_id, service, level)
            .await
    }

    pub async fn check_disable_level(
        &self,
        login_id: &str,
        service: &str,
        level: i32,
    ) -> BdTokenResult<()> {
        self.check_disable_level_with_type(LOGIN_TYPE_DEFAULT, login_id, service, level)
            .await
    }

    pub async fn check_disable_services(
        &self,
        login_id: &str,
        services: &[&str],
        level: i32,
    ) -> BdTokenResult<()> {
        self.check_disable_services_with_type(LOGIN_TYPE_DEFAULT, login_id, services, level)
            .await
    }

    pub async fn untie_disable(&self, login_id: &str, service: &str) -> BdTokenResult<()> {
        self.untie_disable_with_type(LOGIN_TYPE_DEFAULT, login_id, service)
            .await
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
    async fn disable_and_check_level() {
        let mgr = manager();
        mgr.disable_level("u1", "login", 2, 60).await.unwrap();
        assert!(mgr.is_disable_level("u1", "login", 1).await.unwrap());
        assert!(mgr.is_disable_level("u1", "login", 2).await.unwrap());
        assert!(!mgr.is_disable_level("u1", "login", 3).await.unwrap());
        assert!(mgr.check_disable_level("u1", "login", 2).await.is_err());
        mgr.untie_disable("u1", "login").await.unwrap();
        assert_eq!(
            mgr.get_disable_level("u1", "login").await.unwrap(),
            NOT_DISABLE_LEVEL
        );
    }
}
