use std::collections::HashMap;
use std::sync::Arc;

use argon2::password_hash::{PasswordHash, PasswordHasher, PasswordVerifier, SaltString};
use argon2::{Algorithm, Argon2, Params, Version};
use brainid_communal::entity::account::UserEntity;
use brainid_core::error::CoreError;
use brainid_core::security::password::manager::{
    DefaultPasswordPolicyManager, UserHistoryPasswordRepository, UserInfo, UserRepository,
};
use brainid_core::security::password::resolution::effective_password_policy_settings_for_optional_user;
use brainid_core::setting::SettingRepository;
use brainid_core::setting::password_policy_setting_constants::{
    PASSWORD_POLICY_DEFAULT_SETTINGS, PASSWORD_POLICY_HISTORY_PASSWORD_CHECK,
    PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
};
use brainid_core::setting::{parse_bool, parse_usize_setting, value_or_default};
use brainid_support::crypto;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::security::password::{DefaultPasswordWeakLib, PasswordMatcher};
use sqlx::PgPool;

pub const ARGON2_MEMORY_KIB: u32 = 1 << 14;
pub const ARGON2_ITERATIONS: u32 = 2;
pub const ARGON2_PARALLELISM: u32 = 1;
pub const ARGON2_HASH_LENGTH: usize = 32;
pub const ARGON2_SALT_LENGTH: usize = 16;

#[derive(Debug, Clone, Copy, Default)]
pub struct Argon2PasswordEncoder;

impl Argon2PasswordEncoder {
    fn argon2() -> Argon2<'static> {
        let params = Params::new(
            ARGON2_MEMORY_KIB,
            ARGON2_ITERATIONS,
            ARGON2_PARALLELISM,
            Some(ARGON2_HASH_LENGTH),
        )
        .expect("static Argon2 parameters are valid");
        Argon2::new(Algorithm::Argon2id, Version::V0x13, params)
    }

    pub fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
        let salt_bytes = crypto::random_bytes(ARGON2_SALT_LENGTH);
        let salt = SaltString::encode_b64(&salt_bytes).map_err(|_| {
            BrainIdException::new(Messages::get0("error.mgt.common.operation_failed"))
        })?;
        let hash = Self::argon2()
            .hash_password(raw_password.as_bytes(), &salt)
            .map_err(|_| {
                BrainIdException::new(Messages::get0("error.mgt.common.operation_failed"))
            })?;
        Ok(format!("{{argon2}}{hash}"))
    }

    pub fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
        if let Some(noop) = encoded_password.strip_prefix("{noop}") {
            return crypto::constant_time_equals(noop.as_bytes(), raw_password.as_bytes());
        }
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

struct SnapshotSettings {
    values: HashMap<String, String>,
}

impl SettingRepository for SnapshotSettings {
    fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
        Ok(self.values.get(name).cloned())
    }

    fn save(&self, _name: &str, _value: &str) -> Result<(), CoreError> {
        Ok(())
    }
}

struct EmptyUserRepository;

impl UserRepository for EmptyUserRepository {
    fn find_by_id(&self, _user_id: &str) -> Result<Option<UserInfo>, CoreError> {
        Ok(None)
    }
}

struct FixedHistoryPasswordRepository {
    passwords: Vec<String>,
}

impl UserHistoryPasswordRepository for FixedHistoryPasswordRepository {
    fn find_latest_passwords(
        &self,
        _user_id: &str,
        _limit: usize,
    ) -> Result<Vec<String>, CoreError> {
        Ok(self.passwords.clone())
    }
}

fn password_policy_manager(
    snapshot: Arc<SnapshotSettings>,
    history_passwords: Vec<String>,
    matcher: Arc<dyn PasswordMatcher>,
) -> Result<DefaultPasswordPolicyManager, CoreError> {
    DefaultPasswordPolicyManager::new(
        Arc::new(EmptyUserRepository),
        Arc::new(FixedHistoryPasswordRepository {
            passwords: history_passwords,
        }),
        snapshot,
        Arc::new(DefaultPasswordWeakLib::new()),
        matcher,
    )
}

pub async fn validate_password_policy(
    pool: &PgPool,
    user: &UserEntity,
    password: &str,
) -> Result<(), BrainIdException> {
    let values =
        effective_password_policy_settings_for_optional_user(pool, user.base.id.as_deref())
            .await
            .map_err(CoreError::into_brain_id_exception)?;
    let snapshot = Arc::new(SnapshotSettings { values });
    let history_enabled = parse_bool(
        &value_or_default(
            snapshot.as_ref(),
            PASSWORD_POLICY_HISTORY_PASSWORD_CHECK,
            PASSWORD_POLICY_DEFAULT_SETTINGS,
        )
        .map_err(CoreError::into_brain_id_exception)?,
    );
    let history_passwords = if history_enabled {
        let count_value = value_or_default(
            snapshot.as_ref(),
            PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
            PASSWORD_POLICY_DEFAULT_SETTINGS,
        )
        .map_err(CoreError::into_brain_id_exception)?;
        let count = parse_usize_setting(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT, &count_value)
            .map_err(CoreError::into_brain_id_exception)?;
        let rows: Vec<(String,)> = sqlx::query_as(
            "SELECT password_ FROM brainid_user_history_password WHERE user_id = $1 AND password_ IS NOT NULL AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC LIMIT $2",
        )
        .bind(user.base.id.as_deref().unwrap_or_default())
        .bind(count as i64)
        .fetch_all(pool)
        .await
        .map_err(|error| BrainIdException::new(error.to_string()))?;
        rows.into_iter().map(|(password,)| password).collect()
    } else {
        Vec::new()
    };
    let matcher: Arc<dyn PasswordMatcher> =
        Arc::new(|raw: &str, encoded: &str| Argon2PasswordEncoder.matches(raw, encoded));
    let manager = password_policy_manager(snapshot, history_passwords, matcher)
        .map_err(CoreError::into_brain_id_exception)?;
    let user_info = UserInfo {
        id: user.base.id.clone(),
        username: user.username.clone().unwrap_or_default(),
        full_name: user.full_name.clone().unwrap_or_default(),
        nick_name: user.nick_name.clone().unwrap_or_default(),
        phone: user.phone.clone().unwrap_or_default(),
        email: user.email.clone().unwrap_or_default(),
    };
    manager
        .validate_for_user(&user_info, password)
        .map_err(CoreError::into_brain_id_exception)?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;

    use brainid_communal::entity::password_policy::PasswordPolicyEntity;
    use brainid_core::security::password::resolution::effective_settings_from_policy;
    use brainid_core::setting::password_policy_setting_constants::{
        PASSWORD_POLICY_BIGGEST_LENGTH, PASSWORD_POLICY_LEAST_LENGTH,
    };

    use super::*;

    #[test]
    fn effective_policy_settings_are_enforced_for_mgt_password_changes() {
        let global = HashMap::from([
            (PASSWORD_POLICY_LEAST_LENGTH.to_string(), "6".to_string()),
            (PASSWORD_POLICY_BIGGEST_LENGTH.to_string(), "20".to_string()),
            (
                PASSWORD_POLICY_HISTORY_PASSWORD_CHECK.to_string(),
                "false".to_string(),
            ),
        ]);
        let policy = PasswordPolicyEntity {
            password_least_length: Some(12),
            ..Default::default()
        };
        let effective = effective_settings_from_policy(&global, Some(&policy));
        let snapshot = Arc::new(SnapshotSettings { values: effective });
        let manager = password_policy_manager(
            snapshot,
            Vec::new(),
            Arc::new(|raw: &str, encoded: &str| raw == encoded),
        )
        .unwrap();
        let user = UserInfo {
            id: Some("user-1".to_string()),
            username: "alice".to_string(),
            ..Default::default()
        };
        assert!(manager.validate_for_user(&user, "short123").is_err());
        manager.validate_for_user(&user, "longenough12").unwrap();
    }

    #[test]
    fn encodes_argon2id_with_legacy_defaults_and_verifies() {
        let encoder = Argon2PasswordEncoder;
        let encoded = encoder.encode("S3cret-passphrase").unwrap();
        assert!(encoded.starts_with("{argon2}$argon2id$v=19$m=16384,t=2,p=1$"));
        assert!(encoder.matches("S3cret-passphrase", &encoded));
        assert!(!encoder.matches("wrong", &encoded));
        assert!(encoder.matches("plain", "{noop}plain"));
        assert!(!encoder.matches("plain", "{bcrypt}$2a$10$not-supported"));
        assert!(!encoder.matches("anything", "not-a-hash"));
    }

    #[test]
    fn verifies_legacy_bcrypt_and_pbkdf2_prefixed_hashes() {
        let encoder = Argon2PasswordEncoder;
        let bcrypt = "{bcrypt}$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG"; // nosemgrep: generic.secrets.security.detected-bcrypt-hash.detected-bcrypt-hash
        assert!(encoder.matches("password", bcrypt));
        assert!(!encoder.matches("wrong", bcrypt));
        let pbkdf2 = "{pbkdf2}00112233445566778899aabbccddeeffc03c3f259d236b79a41e1ab1be2e0c4896e75bf997c0bad685ca85fb135a0a4d";
        assert!(encoder.matches("Legacy-passphrase", pbkdf2));
        assert!(!encoder.matches("wrong", pbkdf2));
        assert!(!encoder.matches("Legacy-passphrase", "{pbkdf2}zz"));
    }
}
