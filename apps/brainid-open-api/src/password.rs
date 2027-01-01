use argon2::password_hash::{PasswordHash, PasswordHasher, PasswordVerifier, SaltString};
use argon2::{Algorithm, Argon2, Params, Version};
use async_trait::async_trait;
use brainid_communal::entity::account::UserEntity;
use rand::Rng;

use std::collections::{BTreeSet, HashMap};
use std::sync::{Arc, Mutex};

use brainid_core::error::CoreError;
use brainid_core::security::password::manager::{
    DefaultPasswordPolicyManager, UserHistoryPasswordRepository, UserInfo, UserRepository,
};
use brainid_core::security::password::resolution::{
    PasswordPolicyMembership, effective_password_policy_settings_for_membership,
    effective_password_policy_settings_for_optional_user,
};
use brainid_core::setting::SettingRepository;
use brainid_support::security::password::{DefaultPasswordWeakLib, PasswordMatcher};
use sqlx::PgPool;

use crate::error::{ServiceError, ServiceResult};

#[async_trait]
pub trait PasswordPolicy: Send + Sync {
    async fn validate(&self, user: &UserEntity, password: &str) -> ServiceResult<()>;

    async fn validate_new_user(
        &self,
        _organization_id: Option<&str>,
        user: &UserEntity,
        password: &str,
    ) -> ServiceResult<()> {
        self.validate(user, password).await
    }
}

pub trait PasswordEncoder: Send + Sync {
    fn encode(&self, raw_password: &str) -> Result<String, String>;
}

#[derive(Debug, Clone, Copy, Default)]
pub struct Argon2PasswordEncoder;

impl Argon2PasswordEncoder {
    pub const SALT_LENGTH: usize = 16;
    pub const HASH_LENGTH: usize = 32;
    pub const MEMORY_COST_KIB: u32 = 19_456;
    pub const TIME_COST: u32 = 2;
    pub const PARALLELISM: u32 = 1;

    pub fn new() -> Self {
        Self
    }

    fn argon2() -> Argon2<'static> {
        let params = Params::new(
            Self::MEMORY_COST_KIB,
            Self::TIME_COST,
            Self::PARALLELISM,
            Some(Self::HASH_LENGTH),
        )
        .expect("static Argon2 parameters are valid");
        Argon2::new(Algorithm::Argon2id, Version::V0x13, params)
    }

    /// Verifies a stored client secret: `{argon2}`/PHC hashes, legacy bcrypt/pbkdf2 hashes, and
    /// raw passwords are never handled here (the caller compares legacy plaintext separately).
    pub fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
        let stripped = encoded_password
            .strip_prefix("{argon2}")
            .unwrap_or(encoded_password);
        if let Some(hash) = stripped.strip_prefix("{bcrypt}") {
            return brainid_support::security::password::verify_bcrypt(raw_password, hash);
        }
        if let Some(hash) = stripped.strip_prefix("{pbkdf2}") {
            return brainid_support::security::password::verify_pbkdf2(raw_password, hash);
        }
        let Ok(parsed) = PasswordHash::new(stripped) else {
            return false;
        };
        Self::argon2()
            .verify_password(raw_password.as_bytes(), &parsed)
            .is_ok()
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

pub struct CorePasswordPolicy<'a> {
    pub pool: &'a PgPool,
}

fn validate_with_values(
    values: HashMap<String, String>,
    user: &UserEntity,
    password: &str,
) -> ServiceResult<()> {
    let settings = Arc::new(SnapshotSettings {
        values: Mutex::new(values),
    });
    let user_info = UserInfo {
        id: user.base.id.clone(),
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

#[async_trait]
impl PasswordPolicy for CorePasswordPolicy<'_> {
    async fn validate(&self, user: &UserEntity, password: &str) -> ServiceResult<()> {
        let values = effective_password_policy_settings_for_optional_user(
            self.pool,
            user.base.id.as_deref(),
        )
        .await
        .map_err(|error| ServiceError::Internal(error.to_string()))?;
        validate_with_values(values, user, password)
    }

    async fn validate_new_user(
        &self,
        organization_id: Option<&str>,
        user: &UserEntity,
        password: &str,
    ) -> ServiceResult<()> {
        let organization_ids = organization_id
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .map(|value| BTreeSet::from([value.to_string()]))
            .unwrap_or_default();
        let membership = PasswordPolicyMembership {
            user_id: String::new(),
            organization_ids,
            user_group_ids: BTreeSet::new(),
            position_ids: BTreeSet::new(),
        };
        let values = effective_password_policy_settings_for_membership(self.pool, &membership)
            .await
            .map_err(|error| ServiceError::Internal(error.to_string()))?;
        validate_with_values(values, user, password)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn encodes_with_the_delegating_password_prefix_and_owasp_parameters() {
        let hash = Argon2PasswordEncoder::new().encode("secret").unwrap();
        assert!(hash.starts_with("{argon2}$argon2id$v=19$m=19456,t=2,p=1$"));
        assert!(!hash.contains("secret"));
        let second = Argon2PasswordEncoder::new().encode("secret").unwrap();
        assert_ne!(hash, second);
    }

    #[tokio::test]
    async fn validate_new_user_matches_custom_policy_for_target_organization() {
        let Some(url) = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())
        else {
            return;
        };
        let pool = sqlx::postgres::PgPoolOptions::new()
            .max_connections(2)
            .connect(&url)
            .await
            .expect("postgres pool");
        let suffix = uuid::Uuid::new_v4().simple().to_string();
        let policy_id = format!("oapi-pw-pol-{suffix}");
        let subject_id = format!("oapi-pw-sub-{suffix}");
        let org_a = format!("oapi-pw-org-a-{suffix}");
        let org_b = format!("oapi-pw-org-b-{suffix}");

        type PolicyOutcomes = (ServiceResult<()>, ServiceResult<()>, ServiceResult<()>);

        let outcome: Result<PolicyOutcomes, sqlx::Error> = async {
            sqlx::query(
                "INSERT INTO brainid_password_policies (id_, name_, priority_, user_scope, password_least_length, password_complexity, weak_password_check, include_account_check, history_password_check, is_enabled, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, 1, 'CUSTOM', 12, '0', FALSE, FALSE, FALSE, TRUE, 'oapi-test', 'oapi-test', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
            )
            .bind(&policy_id)
            .bind(format!("oapi-test-{suffix}"))
            .execute(&pool)
            .await?;
            sqlx::query(
                "INSERT INTO brainid_password_policy_subjects (id_, policy_id, subject_type, subject_id, excluded, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, 'ORGANIZATION', $3, FALSE, 'oapi-test', 'oapi-test', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
            )
            .bind(&subject_id)
            .bind(&policy_id)
            .bind(&org_a)
            .execute(&pool)
            .await?;

            let policy = CorePasswordPolicy { pool: &pool };
            let user = UserEntity {
                username: Some("oapi-new-user".to_string()),
                ..UserEntity::default()
            };
            let short_in_a = policy
                .validate_new_user(Some(&org_a), &user, "Zx9Qw7Er")
                .await;
            let short_in_b = policy
                .validate_new_user(Some(&org_b), &user, "Zx9Qw7Er")
                .await;
            let long_in_a = policy
                .validate_new_user(Some(&org_a), &user, "Zx9Qw7ErT5yH")
                .await;
            Ok((short_in_a, short_in_b, long_in_a))
        }
        .await;

        let mut tx = pool.begin().await.expect("cleanup tx");
        sqlx::query("DELETE FROM brainid_password_policy_subjects WHERE policy_id = $1")
            .bind(&policy_id)
            .execute(&mut *tx)
            .await
            .expect("clean up test policy subjects");
        sqlx::query("DELETE FROM brainid_password_policies WHERE id_ = $1")
            .bind(&policy_id)
            .execute(&mut *tx)
            .await
            .expect("clean up test policies");
        tx.commit().await.expect("cleanup commit");

        let (short_in_a, short_in_b, long_in_a) = outcome.expect("policy fixture");
        assert!(matches!(short_in_a, Err(ServiceError::PasswordPolicy)));
        assert!(short_in_b.is_ok());
        assert!(long_in_a.is_ok());
    }
}
