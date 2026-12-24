use argon2::password_hash::{PasswordHasher, SaltString};
use argon2::{Algorithm, Argon2, Params, Version};
use async_trait::async_trait;
use brainid_communal::entity::account::UserEntity;
use rand::RngCore;

use std::collections::HashMap;
use std::sync::{Arc, Mutex};

use brainid_core::error::CoreError;
use brainid_core::security::password::manager::{
    DefaultPasswordPolicyManager, UserHistoryPasswordRepository, UserInfo, UserRepository,
};
use brainid_core::setting::SettingRepository;
use brainid_support::security::password::{DefaultPasswordWeakLib, PasswordMatcher};
use sqlx::PgPool;

use crate::error::{ServiceError, ServiceResult};

/// Password policy validation applied before a user is created.
#[async_trait]
pub trait PasswordPolicy: Send + Sync {
    async fn validate(&self, user: &UserEntity, password: &str) -> ServiceResult<()>;
}

/// Mirrors the legacy `PasswordEncoder` bean used by the legacy converter.
pub trait PasswordEncoder: Send + Sync {
    fn encode(&self, raw_password: &str) -> Result<String, String>;
}

/// Argon2id encoder with `Argon2PasswordEncoder.defaultsForExtendedSecurity_v5_8()` parameters.
#[derive(Debug, Clone, Copy, Default)]
pub struct Argon2PasswordEncoder;

impl Argon2PasswordEncoder {
    pub const SALT_LENGTH: usize = 16;
    pub const HASH_LENGTH: usize = 32;
    pub const MEMORY_COST_KIB: u32 = 16_384;
    pub const TIME_COST: u32 = 2;
    pub const PARALLELISM: u32 = 1;

    pub fn new() -> Self {
        Self
    }
}

impl PasswordEncoder for Argon2PasswordEncoder {
    fn encode(&self, raw_password: &str) -> Result<String, String> {
        let mut salt_bytes = [0u8; Self::SALT_LENGTH];
        rand::rng().fill_bytes(&mut salt_bytes);
        let salt = SaltString::encode_b64(&salt_bytes).map_err(|error| error.to_string())?;
        let params = Params::new(
            Self::MEMORY_COST_KIB,
            Self::TIME_COST,
            Self::PARALLELISM,
            Some(Self::HASH_LENGTH),
        )
        .map_err(|error| error.to_string())?;
        let argon2 = Argon2::new(Algorithm::Argon2id, Version::V0x13, params);
        let hash = argon2
            .hash_password(raw_password.as_bytes(), &salt)
            .map_err(|error| error.to_string())?;
        Ok(format!("{{argon2}}{hash}"))
    }
}

struct SnapshotSettings {
    values: Mutex<HashMap<String, String>>,
}

impl SettingRepository for SnapshotSettings {
    fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
        Ok(self.values.lock().unwrap().get(name).cloned())
    }

    fn save(&self, name: &str, value: &str) -> Result<(), CoreError> {
        self.values
            .lock()
            .unwrap()
            .insert(name.to_string(), value.to_string());
        Ok(())
    }
}

struct NoopUserRepository;

impl UserRepository for NoopUserRepository {
    fn find_by_id(&self, _user_id: &str) -> Result<Option<UserInfo>, CoreError> {
        Ok(None)
    }
}

struct NoopHistoryRepository;

impl UserHistoryPasswordRepository for NoopHistoryRepository {
    fn find_latest_passwords(
        &self,
        _user_id: &str,
        _limit: usize,
    ) -> Result<Vec<String>, CoreError> {
        Ok(Vec::new())
    }
}

/// Applies the shared password policy manager to a newly created user.
pub struct CorePasswordPolicy<'a> {
    pub pool: &'a PgPool,
}

#[async_trait]
impl PasswordPolicy for CorePasswordPolicy<'_> {
    async fn validate(&self, user: &UserEntity, password: &str) -> ServiceResult<()> {
        let rows: Vec<(String, Option<String>)> = sqlx::query_as(
            "SELECT name_, value_ FROM brainid_setting WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .fetch_all(self.pool)
        .await?;
        let values: HashMap<String, String> = rows
            .into_iter()
            .filter_map(|(name, value)| value.map(|value| (name, value)))
            .collect();
        let settings = Arc::new(SnapshotSettings {
            values: Mutex::new(values),
        });
        let user_info = UserInfo {
            id: None,
            username: user.username.clone().unwrap_or_default(),
            full_name: user.full_name.clone().unwrap_or_default(),
            nick_name: user.nick_name.clone().unwrap_or_default(),
            phone: user.phone.clone().unwrap_or_default(),
            email: user.email.clone().unwrap_or_default(),
        };
        let matcher: Arc<dyn PasswordMatcher> = Arc::new(|_: &str, _: &str| false);
        let manager = DefaultPasswordPolicyManager::new(
            Arc::new(NoopUserRepository),
            Arc::new(NoopHistoryRepository),
            settings,
            Arc::new(DefaultPasswordWeakLib::new()),
            matcher,
        )
        .map_err(|error| ServiceError::Internal(error.to_string()))?;
        manager
            .validate_for_user(&user_info, password)
            .map_err(|error| {
                let message = error
                    .as_brain_id()
                    .map(|exception| exception.description().to_string())
                    .unwrap_or_else(|| error.to_string());
                tracing::warn!(error = %message, "{}", brainid_support::i18n::Messages::get0("log.open_api.password_policy.rejected"));
                ServiceError::PasswordPolicy
            })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn encodes_with_the_delegating_password_prefix_and_legacy_parameters() {
        let hash = Argon2PasswordEncoder::new().encode("secret").unwrap();
        assert!(hash.starts_with("{argon2}$argon2id$v=19$m=16384,t=2,p=1$"));
        assert!(!hash.contains("secret"));
        let second = Argon2PasswordEncoder::new().encode("secret").unwrap();
        assert_ne!(hash, second);
    }
}
