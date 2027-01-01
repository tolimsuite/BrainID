use async_trait::async_trait;
use brainid_communal::entity::app::AppAccountEntity;
use brainid_support::repository::base::BaseEntity;
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Row};
use uuid::Uuid;

use crate::error::ApiError;

use super::service::AppAccountStore;

const COLUMNS: &str = "id_, app_id, user_id, account_, password_, default_, create_by, create_time, update_by, update_time, remark_";
const NOT_DELETED: &str = "(is_deleted IS NULL OR is_deleted = FALSE)";

pub struct PostgresAppAccountStore {
    pool: PgPool,
}

impl PostgresAppAccountStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    fn account_from_row(row: &PgRow) -> Result<AppAccountEntity, sqlx::Error> {
        Ok(AppAccountEntity {
            base: BaseEntity {
                id: row.try_get("id_")?,
                create_by: row.try_get("create_by")?,
                create_time: row.try_get("create_time")?,
                update_by: row.try_get("update_by")?,
                update_time: row.try_get("update_time")?,
                remark: row.try_get("remark_")?,
            },
            app_id: row.try_get("app_id")?,
            user_id: row.try_get("user_id")?,
            account: row.try_get("account_")?,
            password: row.try_get("password_")?,
            defaulted: row.try_get("default_")?,
        })
    }
}

#[async_trait]
impl AppAccountStore for PostgresAppAccountStore {
    async fn find_by_app_id_and_user_id_and_account(
        &self,
        app_id: &str,
        user_id: &str,
        account: &str,
    ) -> Result<Option<AppAccountEntity>, ApiError> {
        let sql = format!(
            "SELECT {COLUMNS} FROM brainid_app_account WHERE app_id = $1 AND user_id = $2 AND account_ = $3 AND {NOT_DELETED} LIMIT 1"
        );
        let row = sqlx::query(&sql)
            .bind(app_id)
            .bind(user_id)
            .bind(account)
            .fetch_optional(&self.pool)
            .await?;
        row.as_ref()
            .map(Self::account_from_row)
            .transpose()
            .map_err(ApiError::from)
    }

    async fn find_by_app_id_and_user_id_and_defaulted_is_true(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<Option<AppAccountEntity>, ApiError> {
        let sql = format!(
            "SELECT {COLUMNS} FROM brainid_app_account WHERE app_id = $1 AND user_id = $2 AND default_ = TRUE AND {NOT_DELETED} LIMIT 1"
        );
        let row = sqlx::query(&sql)
            .bind(app_id)
            .bind(user_id)
            .fetch_optional(&self.pool)
            .await?;
        row.as_ref()
            .map(Self::account_from_row)
            .transpose()
            .map_err(ApiError::from)
    }

    async fn find_by_id_and_user_id(
        &self,
        id: &str,
        user_id: &str,
    ) -> Result<Option<AppAccountEntity>, ApiError> {
        let sql = format!(
            "SELECT {COLUMNS} FROM brainid_app_account WHERE id_ = $1 AND user_id = $2 AND {NOT_DELETED} LIMIT 1"
        );
        let row = sqlx::query(&sql)
            .bind(id)
            .bind(user_id)
            .fetch_optional(&self.pool)
            .await?;
        row.as_ref()
            .map(Self::account_from_row)
            .transpose()
            .map_err(ApiError::from)
    }

    async fn find_by_app_id_and_user_id(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<Vec<AppAccountEntity>, ApiError> {
        let sql = format!(
            "SELECT {COLUMNS} FROM brainid_app_account WHERE app_id = $1 AND user_id = $2 AND {NOT_DELETED} ORDER BY create_time, id_"
        );
        let rows = sqlx::query(&sql)
            .bind(app_id)
            .bind(user_id)
            .fetch_all(&self.pool)
            .await?;
        rows.iter()
            .map(Self::account_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(ApiError::from)
    }

    async fn save(&self, mut entity: AppAccountEntity, actor: &str) -> Result<(), ApiError> {
        if let Some(id) = entity.base.id.clone() {
            sqlx::query(
                "UPDATE brainid_app_account SET app_id = $2, user_id = $3, account_ = $4, password_ = $5, default_ = $6, update_by = $7, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
            )
            .bind(&id)
            .bind(&entity.app_id)
            .bind(&entity.user_id)
            .bind(&entity.account)
            .bind(&entity.password)
            .bind(entity.defaulted)
            .bind(actor)
            .execute(&self.pool)
            .await?;
        } else {
            entity.base.id = Some(Uuid::now_v7().to_string());
            sqlx::query(
                "INSERT INTO brainid_app_account (id_, app_id, user_id, account_, password_, default_, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, CURRENT_TIMESTAMP, $7, CURRENT_TIMESTAMP, FALSE)",
            )
            .bind(&entity.base.id)
            .bind(&entity.app_id)
            .bind(&entity.user_id)
            .bind(&entity.account)
            .bind(&entity.password)
            .bind(entity.defaulted)
            .bind(actor)
            .execute(&self.pool)
            .await?;
        }
        Ok(())
    }

    async fn delete(&self, id: &str, actor: &str) -> Result<(), ApiError> {
        sqlx::query(
            "UPDATE brainid_app_account SET is_deleted = TRUE, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(id)
        .bind(actor)
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn aes_secret(&self) -> Result<String, ApiError> {
        let value: Option<(String,)> = sqlx::query_as(
            "SELECT value_ FROM brainid_setting WHERE name_ = 'security.aes_secret' AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .fetch_optional(&self.pool)
        .await?;
        let db_value = value
            .map(|(value,)| value)
            .filter(|value| !value.trim().is_empty());
        match brainid_support::crypto::external_master_key() {
            Ok(Some(key)) => Ok(key),
            Ok(None) => db_value.ok_or_else(|| {
                ApiError::Internal(Box::new(std::io::Error::new(
                    std::io::ErrorKind::NotFound,
                    "security.aes_secret setting is missing",
                )))
            }),
            Err(_) => Err(ApiError::Internal(Box::new(std::io::Error::new(
                std::io::ErrorKind::InvalidData,
                "master encryption key is invalid",
            )))),
        }
    }
}
