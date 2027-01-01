use std::collections::{BTreeSet, HashMap};
use std::sync::Arc;

use argon2::password_hash::{PasswordHash, PasswordHasher, PasswordVerifier, SaltString};
use argon2::{Algorithm, Argon2, Params, Version};
use brainid_communal::entity::account::UserEntity;
use brainid_core::error::CoreError;
use brainid_core::security::password::manager::{
    DefaultPasswordPolicyManager, UserHistoryPasswordRepository, UserInfo, UserRepository,
};
use brainid_core::security::password::resolution::{
    PasswordPolicyMembership, effective_password_policy_settings_for_membership,
    effective_password_policy_settings_for_optional_user,
};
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

use crate::services::account::run_password_hash_cpu;

pub const ARGON2_MEMORY_KIB: u32 = 19_456;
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

async fn load_history_passwords(
    pool: &PgPool,
    snapshot: &SnapshotSettings,
    user_id: Option<&str>,
) -> Result<Vec<String>, BrainIdException> {
    let history_enabled = parse_bool(
        &value_or_default(
            snapshot,
            PASSWORD_POLICY_HISTORY_PASSWORD_CHECK,
            PASSWORD_POLICY_DEFAULT_SETTINGS,
        )
        .map_err(CoreError::into_brain_id_exception)?,
    );
    if !history_enabled {
        return Ok(Vec::new());
    }
    let count_value = value_or_default(
        snapshot,
        PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
        PASSWORD_POLICY_DEFAULT_SETTINGS,
    )
    .map_err(CoreError::into_brain_id_exception)?;
    let count = parse_usize_setting(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT, &count_value)
        .map_err(CoreError::into_brain_id_exception)?;
    let rows: Vec<(String,)> = sqlx::query_as(
        "SELECT password_ FROM brainid_user_history_password WHERE user_id = $1 AND password_ IS NOT NULL AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC LIMIT $2",
    )
    .bind(user_id.unwrap_or_default())
    .bind(count as i64)
    .fetch_all(pool)
    .await
    .map_err(|error| BrainIdException::new(error.to_string()))?;
    Ok(rows.into_iter().map(|(password,)| password).collect())
}

async fn validate_password_with_policy(
    snapshot: Arc<SnapshotSettings>,
    history_passwords: Vec<String>,
    user: UserEntity,
    password: String,
) -> Result<(), BrainIdException> {
    run_password_hash_cpu(move || {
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
            .validate_for_user(&user_info, &password)
            .map_err(CoreError::into_brain_id_exception)
    })
    .await?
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
    let history_passwords =
        load_history_passwords(pool, snapshot.as_ref(), user.base.id.as_deref()).await?;
    validate_password_with_policy(
        snapshot,
        history_passwords,
        user.clone(),
        password.to_string(),
    )
    .await
}

pub async fn validate_new_user_password_policy(
    pool: &PgPool,
    organization_id: Option<&str>,
    user: &UserEntity,
    password: &str,
) -> Result<(), BrainIdException> {
    let membership = PasswordPolicyMembership {
        user_id: String::new(),
        user_group_ids: BTreeSet::new(),
        organization_ids: organization_id
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .map(|value| BTreeSet::from([value.to_string()]))
            .unwrap_or_default(),
        position_ids: BTreeSet::new(),
    };
    let values = effective_password_policy_settings_for_membership(pool, &membership)
        .await
        .map_err(CoreError::into_brain_id_exception)?;
    validate_password_with_policy(
        Arc::new(SnapshotSettings { values }),
        Vec::new(),
        user.clone(),
        password.to_string(),
    )
    .await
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
    fn encodes_argon2id_with_owasp_parameters_and_verifies() {
        let encoder = Argon2PasswordEncoder;
        let encoded = encoder.encode("S3cret-passphrase").unwrap();
        assert!(encoded.starts_with("{argon2}$argon2id$v=19$m=19456,t=2,p=1$"));
        assert!(encoder.matches("S3cret-passphrase", &encoded));
        assert!(!encoder.matches("wrong", &encoded));
        assert!(!encoder.matches("plain", "{noop}plain"));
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

    #[tokio::test]
    async fn custom_organization_policy_applies_to_new_user_password_validation() {
        let Some(url) = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())
        else {
            return;
        };
        let pool = sqlx::postgres::PgPoolOptions::new()
            .max_connections(4)
            .connect(&url)
            .await
            .expect("connect to test postgres");

        let suffix = uuid::Uuid::new_v4().simple().to_string();
        let policy_id = format!("pol_{}", uuid::Uuid::new_v4().simple());
        let subject_pk = format!("sub_{}", uuid::Uuid::new_v4().simple());
        let org_a = format!("org_a_{suffix}");
        let org_b = format!("org_b_{suffix}");
        let user = UserEntity {
            username: Some("newcomer_xyz".to_string()),
            full_name: Some("New Person".to_string()),
            ..Default::default()
        };

        let outcome: Result<(), String> = async {
            sqlx::query("INSERT INTO brainid_password_policies (id_, name_, priority_, user_scope, password_least_length, is_enabled, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, 1, 'CUSTOM', 12, TRUE, 'test', CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, FALSE)")
                .bind(&policy_id)
                .bind(format!("mgt_tp_{suffix}"))
                .execute(&pool)
                .await
                .map_err(|error| format!("insert policy: {error}"))?;
            sqlx::query("INSERT INTO brainid_password_policy_subjects (id_, policy_id, subject_type, subject_id, excluded, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, 'ORGANIZATION', $3, FALSE, 'test', CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, FALSE)")
                .bind(&subject_pk)
                .bind(&policy_id)
                .bind(&org_a)
                .execute(&pool)
                .await
                .map_err(|error| format!("insert policy subject: {error}"))?;

            let org_a_short = validate_new_user_password_policy(&pool, Some(&org_a), &user, "k7m2xq9")
                .await
                .expect_err("12-char CUSTOM policy must reject 7-char password for org A");
            if org_a_short.error_code() != "password_invalid" || org_a_short.http_status() != 400 {
                return Err(format!(
                    "unexpected org A policy error: code={} status={} desc={}",
                    org_a_short.error_code(),
                    org_a_short.http_status(),
                    org_a_short.description()
                ));
            }

            validate_new_user_password_policy(&pool, Some(&org_b), &user, "k7m2xq9")
                .await
                .map_err(|error| {
                    format!(
                        "org B short password should follow global policy: {}",
                        error.description()
                    )
                })?;
            validate_new_user_password_policy(&pool, None, &user, "k7m2xq9")
                .await
                .map_err(|error| {
                    format!(
                        "no-org password should follow global policy: {}",
                        error.description()
                    )
                })?;
            validate_new_user_password_policy(&pool, Some(&org_a), &user, "k7m2xq9p4z8w")
                .await
                .map_err(|error| {
                    format!(
                        "org A 12-char password should pass CUSTOM policy: {}",
                        error.description()
                    )
                })?;
            Ok(())
        }
        .await;

        sqlx::query("DELETE FROM brainid_password_policy_subjects WHERE policy_id = $1")
            .bind(&policy_id)
            .execute(&pool)
            .await
            .expect("cleanup policy subjects");
        sqlx::query("DELETE FROM brainid_password_policies WHERE id_ = $1")
            .bind(&policy_id)
            .execute(&pool)
            .await
            .expect("cleanup policy row");

        outcome.expect("custom organization password policy assertions failed");
    }
}
