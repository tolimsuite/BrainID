use std::collections::HashMap;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::entity::account::UserEntity;
use brainid_communal::entity::account::row::UserIdpBindRow;
use brainid_communal::entity::authn::IdentityProviderEntity;
use brainid_core::error::CoreError;
use brainid_core::security::password::manager::{
    DefaultPasswordPolicyManager, UserHistoryPasswordRepository, UserInfo,
    UserRepository as PolicyUserRepository,
};
use brainid_core::setting::password_policy_setting_constants::{
    PASSWORD_POLICY_DEFAULT_SETTINGS, PASSWORD_POLICY_HISTORY_PASSWORD_CHECK,
    PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT, PASSWORD_POLICY_KEYS,
};
use brainid_core::setting::{SettingRepository, parse_bool, parse_usize_setting, value_or_default};
use brainid_support::repository::base::BaseEntity;
use brainid_support::security::password::{DefaultPasswordWeakLib, PasswordMatcher};
use chrono::NaiveDateTime;
use sqlx::{PgPool, Row};
use uuid::Uuid;

use crate::error::ApiError;
use crate::password::{DefaultPasswordEncoder, PasswordEncoder};
use crate::user::{PostgresUserStore, UserStore};

use super::service::{AccountStore, PasswordPolicy};

pub struct PostgresAccountStore {
    pool: PgPool,
}

impl PostgresAccountStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    fn users(&self) -> PostgresUserStore {
        PostgresUserStore::new(self.pool.clone())
    }
}

#[async_trait]
impl AccountStore for PostgresAccountStore {
    async fn find_user_by_id(&self, id: &str) -> Result<Option<UserEntity>, ApiError> {
        self.users().find_by_id(id).await
    }

    async fn find_user_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, ApiError> {
        self.users().find_by_phone(phone).await
    }

    async fn find_user_by_email(&self, email: &str) -> Result<Option<UserEntity>, ApiError> {
        self.users().find_by_email(email).await
    }

    async fn update_profile(
        &self,
        id: &str,
        full_name: Option<&str>,
        nick_name: Option<&str>,
        avatar: Option<&str>,
        actor: &str,
    ) -> Result<(), ApiError> {
        sqlx::query(
            "UPDATE brainid_user SET full_name = COALESCE($2, full_name), nick_name = COALESCE($3, nick_name), avatar_ = COALESCE($4, avatar_), update_by = $5, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(id)
        .bind(full_name)
        .bind(nick_name)
        .bind(avatar)
        .bind(actor)
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn ensure_user_detail(&self, user_id: &str, actor: &str) -> Result<(), ApiError> {
        sqlx::query(
            "INSERT INTO brainid_user_detail (id_, user_id, create_by, create_time, update_by, update_time, is_deleted) SELECT $1, $2, $3, CURRENT_TIMESTAMP, $3, CURRENT_TIMESTAMP, FALSE WHERE NOT EXISTS (SELECT 1 FROM brainid_user_detail WHERE user_id = $2 AND (is_deleted IS NULL OR is_deleted = FALSE))",
        )
        .bind(Uuid::now_v7().to_string())
        .bind(user_id)
        .bind(actor)
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn persist_password_change(
        &self,
        user_id: &str,
        encoded_password: &str,
        change_time: NaiveDateTime,
        actor: &str,
    ) -> Result<(), ApiError> {
        let mut transaction = self.pool.begin().await?;
        sqlx::query(
            "UPDATE brainid_user SET password_ = $2, last_update_password_time = $3, need_change_password = FALSE, update_by = $4, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(user_id)
        .bind(encoded_password)
        .bind(change_time)
        .bind(actor)
        .execute(&mut *transaction)
        .await?;
        sqlx::query(
            "INSERT INTO brainid_user_history_password (id_, user_id, password_, change_time, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, CURRENT_TIMESTAMP, $5, CURRENT_TIMESTAMP, FALSE)",
        )
        .bind(Uuid::now_v7().to_string())
        .bind(user_id)
        .bind(encoded_password)
        .bind(change_time)
        .bind(actor)
        .execute(&mut *transaction)
        .await?;
        transaction.commit().await?;
        Ok(())
    }

    async fn update_phone(
        &self,
        id: &str,
        phone: &str,
        area_code: &str,
        actor: &str,
    ) -> Result<(), ApiError> {
        sqlx::query(
            "UPDATE brainid_user SET phone_ = $2, phone_area_code = $3, phone_verified = TRUE, update_by = $4, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(id)
        .bind(phone)
        .bind(area_code)
        .bind(actor)
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn update_email(&self, id: &str, email: &str, actor: &str) -> Result<(), ApiError> {
        sqlx::query(
            "UPDATE brainid_user SET email_ = $2, email_verified = TRUE, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(id)
        .bind(email)
        .bind(actor)
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn list_enabled_displayed_identity_providers(
        &self,
    ) -> Result<Vec<IdentityProviderEntity>, ApiError> {
        let rows = sqlx::query(
            "SELECT id_, name_, code_, type_, category_, is_enabled, is_displayed FROM brainid_identity_provider WHERE is_enabled = TRUE AND is_displayed = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY create_time, id_",
        )
        .fetch_all(&self.pool)
        .await?;
        let mut providers = Vec::with_capacity(rows.len());
        for row in rows {
            let id: String = row.try_get("id_")?;
            providers.push(IdentityProviderEntity {
                base: BaseEntity {
                    id: Some(id),
                    ..BaseEntity::default()
                },
                name: row.try_get("name_")?,
                code: row.try_get("code_")?,
                r#type: row.try_get("type_")?,
                category: row.try_get("category_")?,
                enabled: row.try_get("is_enabled")?,
                displayed: row.try_get("is_displayed")?,
                ..IdentityProviderEntity::default()
            });
        }
        Ok(providers)
    }

    async fn list_user_idp_bindings(&self, user_id: &str) -> Result<Vec<UserIdpBindRow>, ApiError> {
        let rows = sqlx::query(
            "SELECT uib.id_, uib.user_id, tpu.idp_id FROM brainid_user_idp_bind uib LEFT JOIN brainid_third_party_user tpu ON tpu.id_ = uib.third_party_user_id WHERE uib.user_id = $1 AND (uib.is_deleted IS NULL OR uib.is_deleted = FALSE)",
        )
        .bind(user_id)
        .fetch_all(&self.pool)
        .await?;
        let mut bindings = Vec::with_capacity(rows.len());
        for row in rows {
            bindings.push(UserIdpBindRow {
                id: row.try_get("id_")?,
                user_id: row.try_get("user_id")?,
                idp_id: row.try_get("idp_id")?,
                ..UserIdpBindRow::default()
            });
        }
        Ok(bindings)
    }

    async fn delete_user_idp_binding(&self, id: &str, user_id: &str) -> Result<bool, ApiError> {
        let result = sqlx::query(
            "UPDATE brainid_user_idp_bind SET is_deleted = TRUE, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND user_id = $2 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(id)
        .bind(user_id)
        .bind(user_id)
        .execute(&self.pool)
        .await?;
        Ok(result.rows_affected() > 0)
    }
}

struct SnapshotSettings {
    values: HashMap<String, String>,
}

impl SettingRepository for SnapshotSettings {
    fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
        Ok(self.values.get(name).cloned())
    }

    fn save(&self, name: &str, _value: &str) -> Result<(), CoreError> {
        Err(CoreError::Message(format!(
            "password policy settings snapshot is read-only: {name}"
        )))
    }
}

struct EmptyPolicyUsers;

impl PolicyUserRepository for EmptyPolicyUsers {
    fn find_by_id(&self, _id: &str) -> Result<Option<UserInfo>, CoreError> {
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

pub struct PostgresPasswordPolicy {
    pool: PgPool,
}

impl PostgresPasswordPolicy {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl PasswordPolicy for PostgresPasswordPolicy {
    async fn validate(&self, user: &UserEntity, password: &str) -> Result<(), ApiError> {
        let keys: Vec<String> = PASSWORD_POLICY_KEYS
            .iter()
            .map(|key| (*key).to_string())
            .collect();
        let rows: Vec<(String, Option<String>)> = sqlx::query_as(
            "SELECT name_, value_ FROM brainid_setting WHERE name_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(&keys)
        .fetch_all(&self.pool)
        .await?;
        let values: HashMap<String, String> = rows
            .into_iter()
            .filter_map(|(name, value)| value.map(|value| (name, value)))
            .collect();
        let snapshot = SnapshotSettings { values };
        let history_enabled_value = value_or_default(
            &snapshot,
            PASSWORD_POLICY_HISTORY_PASSWORD_CHECK,
            PASSWORD_POLICY_DEFAULT_SETTINGS,
        )?;
        let history_enabled = parse_bool(&history_enabled_value);
        let history_passwords = if history_enabled {
            let count_value = value_or_default(
                &snapshot,
                PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
                PASSWORD_POLICY_DEFAULT_SETTINGS,
            )?;
            let count =
                parse_usize_setting(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT, &count_value)?;
            let rows: Vec<(String,)> = sqlx::query_as(
                "SELECT password_ FROM brainid_user_history_password WHERE user_id = $1 AND password_ IS NOT NULL AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC LIMIT $2",
            )
            .bind(user.base.id.as_deref().unwrap_or_default())
            .bind(count as i64)
            .fetch_all(&self.pool)
            .await?;
            rows.into_iter().map(|(password,)| password).collect()
        } else {
            Vec::new()
        };
        let matcher: Arc<dyn PasswordMatcher> =
            Arc::new(|raw: &str, encoded: &str| DefaultPasswordEncoder.matches(raw, encoded));
        let manager = DefaultPasswordPolicyManager::new(
            Arc::new(EmptyPolicyUsers),
            Arc::new(FixedHistoryPasswordRepository {
                passwords: history_passwords,
            }),
            Arc::new(snapshot),
            Arc::new(DefaultPasswordWeakLib::new()),
            matcher,
        )?;
        let user_info = UserInfo {
            id: user.base.id.clone(),
            username: user.username.clone().unwrap_or_default(),
            full_name: user.full_name.clone().unwrap_or_default(),
            nick_name: user.nick_name.clone().unwrap_or_default(),
            phone: user.phone.clone().unwrap_or_default(),
            email: user.email.clone().unwrap_or_default(),
        };
        manager.validate_for_user(&user_info, password)?;
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn snapshot_settings_are_read_only() {
        let settings = SnapshotSettings {
            values: HashMap::from([("key".to_string(), "value".to_string())]),
        };
        assert_eq!(
            settings.find_by_name("key").unwrap().as_deref(),
            Some("value")
        );
        assert!(settings.find_by_name("missing").unwrap().is_none());
        assert!(settings.save("key", "other").is_err());
    }

    #[test]
    fn fixed_history_repository_returns_recorded_passwords() {
        let repository = FixedHistoryPasswordRepository {
            passwords: vec!["encoded".to_string()],
        };
        assert_eq!(
            repository.find_latest_passwords("user-1", 5).unwrap(),
            vec!["encoded".to_string()]
        );
    }
}
