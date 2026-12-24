use std::collections::HashMap;
use std::sync::{Arc, Mutex};

use async_trait::async_trait;
use brainid_communal::entity::account::{OrganizationEntity, OrganizationMemberEntity, UserEntity};
use brainid_communal::entity::identitysource::{
    IdentitySourceEntity, IdentitySourceEventRecordEntity, IdentitySourceSyncHistoryEntity,
    IdentitySourceSyncRecordEntity,
};
use brainid_communal::enums::app::AppPolicySubjectType;
use brainid_support::constant::SYSTEM_DEFAULT_USER_NAME;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use brainid_synchronizer::repository::{
    AppAccessPolicyRepository, IdentitySourceEventRecordRepository, IdentitySourceRepository,
    IdentitySourceSyncHistoryRepository, IdentitySourceSyncRecordRepository,
    OrganizationMemberRepository, OrganizationRepository, UserDetailRepository,
    UserGroupMemberRepository, UserRepository,
};
use brainid_synchronizer::transaction::{Transaction, TransactionManager};
use chrono::NaiveDateTime;
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Postgres, Row};
use tokio::sync::Mutex as AsyncMutex;
use uuid::Uuid;

use crate::handlers::db::{
    ORGANIZATION_COLUMNS, USER_COLUMNS, organization_from_row, user_from_row,
};
use crate::handlers::identity_source::{SOURCE_COLUMNS, source_from_row};

const ACTIVE: &str = "(is_deleted IS NULL OR is_deleted = FALSE)";

type TransactionHolder = Arc<AsyncMutex<Option<sqlx::Transaction<'static, Postgres>>>>;

#[derive(Default)]
struct SyncTransactionRegistry {
    active: Mutex<HashMap<tokio::task::Id, TransactionHolder>>,
}

impl SyncTransactionRegistry {
    fn lock(&self) -> std::sync::MutexGuard<'_, HashMap<tokio::task::Id, TransactionHolder>> {
        self.active
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
    }

    fn current(&self) -> Option<TransactionHolder> {
        let task_id = tokio::task::try_id()?;
        self.lock().get(&task_id).cloned()
    }

    fn insert(&self, task_id: tokio::task::Id, holder: TransactionHolder) {
        self.lock().insert(task_id, holder);
    }

    fn remove(&self, task_id: tokio::task::Id) {
        self.lock().remove(&task_id);
    }
}

struct SqlSyncTransaction {
    task_id: tokio::task::Id,
    holder: TransactionHolder,
    registry: Arc<SyncTransactionRegistry>,
    finished: bool,
}

#[async_trait]
impl Transaction for SqlSyncTransaction {
    async fn commit(&mut self) -> Result<(), BrainIdException> {
        let transaction = self.holder.lock().await.take();
        self.finished = true;
        self.registry.remove(self.task_id);
        if let Some(transaction) = transaction {
            transaction.commit().await.map_err(db_error)?;
        }
        Ok(())
    }

    async fn rollback(&mut self) -> Result<(), BrainIdException> {
        let transaction = self.holder.lock().await.take();
        self.finished = true;
        self.registry.remove(self.task_id);
        if let Some(transaction) = transaction {
            transaction.rollback().await.map_err(db_error)?;
        }
        Ok(())
    }
}

impl Drop for SqlSyncTransaction {
    fn drop(&mut self) {
        if !self.finished {
            self.registry.remove(self.task_id);
        }
    }
}

fn db_error(error: sqlx::Error) -> BrainIdException {
    tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.mgt.identity_source_sync.repository_failed"));
    BrainIdException::new(Messages::get0("error.mgt.common.operation_failed"))
}

fn audit_actor(value: Option<String>) -> String {
    value
        .filter(|actor| !actor.trim().is_empty())
        .unwrap_or_else(|| SYSTEM_DEFAULT_USER_NAME.to_string())
}

fn audit_time(value: Option<NaiveDateTime>) -> NaiveDateTime {
    value.unwrap_or_else(|| chrono::Local::now().naive_local())
}

pub struct SqlIdentitySourceStore {
    pool: PgPool,
    transactions: Arc<SyncTransactionRegistry>,
    aes_secret: Option<String>,
}

impl SqlIdentitySourceStore {
    pub fn new(pool: PgPool) -> Self {
        Self {
            pool,
            transactions: Arc::new(SyncTransactionRegistry::default()),
            aes_secret: None,
        }
    }

    pub fn with_aes_secret(mut self, aes_secret: Option<String>) -> Self {
        self.aes_secret = aes_secret;
        self
    }

    fn decrypt_identity_source(
        &self,
        mut entity: IdentitySourceEntity,
    ) -> Result<IdentitySourceEntity, BrainIdException> {
        if let Some(raw) = entity.basic_config.as_deref() {
            let decrypted = crate::services::identity_source_secrets::parse_stored_json(
                raw,
                entity.provider,
                self.aes_secret.as_deref(),
            )?;
            entity.basic_config = Some(decrypted.to_string());
        }
        Ok(entity)
    }

    fn active_transaction(&self) -> Option<TransactionHolder> {
        self.transactions.current()
    }
}

macro_rules! with_sql {
    ($self:expr, |$conn:ident| $body:expr) => {{
        if let Some(holder) = $self.active_transaction() {
            let mut guard = holder.lock().await;
            let $conn = &mut **guard.as_mut().expect("active sql transaction missing");
            $body.await.map_err(db_error)?
        } else {
            let mut connection = $self.pool.acquire().await.map_err(db_error)?;
            let $conn = &mut *connection;
            $body.await.map_err(db_error)?
        }
    }};
}

#[async_trait]
impl TransactionManager for SqlIdentitySourceStore {
    async fn begin(&self) -> Result<Box<dyn Transaction>, BrainIdException> {
        let task_id = tokio::task::try_id().ok_or_else(|| {
            BrainIdException::new(Messages::get0("error.mgt.common.operation_failed"))
        })?;
        let transaction = self.pool.begin().await.map_err(db_error)?;
        let holder: TransactionHolder = Arc::new(AsyncMutex::new(Some(transaction)));
        self.transactions.insert(task_id, holder.clone());
        Ok(Box::new(SqlSyncTransaction {
            task_id,
            holder,
            registry: self.transactions.clone(),
            finished: false,
        }))
    }
}

#[async_trait]
impl IdentitySourceRepository for SqlIdentitySourceStore {
    async fn find_by_enabled_is_true(&self) -> Result<Vec<IdentitySourceEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {SOURCE_COLUMNS} FROM brainid_identity_source WHERE is_enabled = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows = with_sql!(self, |conn| sqlx::query(&sql).fetch_all(conn));
        rows.iter()
            .map(source_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
            .and_then(|entities| {
                entities
                    .into_iter()
                    .map(|entity| self.decrypt_identity_source(entity))
                    .collect()
            })
    }

    async fn find_by_id(&self, id: &str) -> Result<Option<IdentitySourceEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {SOURCE_COLUMNS} FROM brainid_identity_source WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row = with_sql!(self, |conn| sqlx::query(&sql).bind(id).fetch_optional(conn));
        let entity = row
            .as_ref()
            .map(source_from_row)
            .transpose()
            .map_err(db_error)?;
        entity
            .map(|entity| self.decrypt_identity_source(entity))
            .transpose()
    }

    async fn find_by_code(
        &self,
        code: &str,
    ) -> Result<Option<IdentitySourceEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {SOURCE_COLUMNS} FROM brainid_identity_source WHERE code_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row = with_sql!(self, |conn| sqlx::query(&sql)
            .bind(code)
            .fetch_optional(conn));
        let entity = row
            .as_ref()
            .map(source_from_row)
            .transpose()
            .map_err(db_error)?;
        entity
            .map(|entity| self.decrypt_identity_source(entity))
            .transpose()
    }

    async fn update_strategy_config(
        &self,
        id: &str,
        strategy_config: &str,
    ) -> Result<(), BrainIdException> {
        let sql = format!(
            "UPDATE brainid_identity_source SET strategy_config = $2::json WHERE id_ = $1 AND {ACTIVE}"
        );
        with_sql!(self, |conn| sqlx::query(&sql)
            .bind(id)
            .bind(strategy_config)
            .execute(conn));
        Ok(())
    }
}

#[async_trait]
impl IdentitySourceSyncHistoryRepository for SqlIdentitySourceStore {
    async fn save(
        &self,
        mut entity: IdentitySourceSyncHistoryEntity,
    ) -> Result<IdentitySourceSyncHistoryEntity, BrainIdException> {
        let id = entity
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        entity.base.id = Some(id.clone());
        let create_by = audit_actor(entity.base.create_by.take());
        let create_time = audit_time(entity.base.create_time);
        let update_by = audit_actor(entity.base.update_by.take());
        let update_time = audit_time(entity.base.update_time);
        entity.base.create_by = Some(create_by.clone());
        entity.base.create_time = Some(create_time);
        entity.base.update_by = Some(update_by.clone());
        entity.base.update_time = Some(update_time);
        let sql = "INSERT INTO brainid_identity_source_sync_history (id_, batch_, identity_source_id, created_count, updated_count, deleted_count, skipped_count, start_time, end_time, object_type, trigger_type, status_, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17, FALSE) ON CONFLICT (id_) DO UPDATE SET batch_ = EXCLUDED.batch_, identity_source_id = EXCLUDED.identity_source_id, created_count = EXCLUDED.created_count, updated_count = EXCLUDED.updated_count, deleted_count = EXCLUDED.deleted_count, skipped_count = EXCLUDED.skipped_count, start_time = EXCLUDED.start_time, end_time = EXCLUDED.end_time, object_type = EXCLUDED.object_type, trigger_type = EXCLUDED.trigger_type, status_ = EXCLUDED.status_, update_by = EXCLUDED.update_by, update_time = EXCLUDED.update_time, remark_ = EXCLUDED.remark_, is_deleted = FALSE";
        with_sql!(self, |conn| sqlx::query(sql)
            .bind(&id)
            .bind(entity.batch.as_deref())
            .bind(entity.identity_source_id.as_deref())
            .bind(entity.created_count.map(i64::from))
            .bind(entity.updated_count.map(i64::from))
            .bind(entity.deleted_count.map(i64::from))
            .bind(entity.skipped_count.map(i64::from))
            .bind(entity.start_time)
            .bind(entity.end_time)
            .bind(entity.object_type.map(|value| value.code_str()))
            .bind(entity.trigger_type.map(|value| value.code_str()))
            .bind(entity.status.map(|value| value.code_str()))
            .bind(&create_by)
            .bind(create_time)
            .bind(&update_by)
            .bind(update_time)
            .bind(entity.base.remark.as_deref())
            .execute(conn));
        Ok(entity)
    }
}

#[async_trait]
impl IdentitySourceSyncRecordRepository for SqlIdentitySourceStore {
    async fn batch_save(
        &self,
        entities: Vec<IdentitySourceSyncRecordEntity>,
    ) -> Result<(), BrainIdException> {
        for entity in entities {
            let id = entity
                .base
                .id
                .clone()
                .unwrap_or_else(|| Uuid::new_v4().to_string());
            let create_by = audit_actor(entity.base.create_by.clone());
            let create_time = audit_time(entity.base.create_time);
            let update_by = audit_actor(entity.base.update_by.clone());
            let update_time = audit_time(entity.base.update_time);
            let sql = "INSERT INTO brainid_identity_source_sync_record (id_, sync_history_id, action_type, object_id, object_name, object_type, status_, desc_, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, FALSE)";
            with_sql!(self, |conn| sqlx::query(sql)
                .bind(&id)
                .bind(entity.sync_history_id.as_deref())
                .bind(entity.action_type.map(|value| value.code_str()))
                .bind(entity.object_id.as_deref())
                .bind(entity.object_name.as_deref())
                .bind(entity.object_type.map(|value| value.code_str()))
                .bind(entity.status.map(|value| value.code_str()))
                .bind(entity.desc.as_deref())
                .bind(&create_by)
                .bind(create_time)
                .bind(&update_by)
                .bind(update_time)
                .bind(entity.base.remark.as_deref())
                .execute(conn));
        }
        Ok(())
    }
}

#[async_trait]
impl IdentitySourceEventRecordRepository for SqlIdentitySourceStore {
    async fn batch_save(
        &self,
        entities: Vec<IdentitySourceEventRecordEntity>,
    ) -> Result<(), BrainIdException> {
        for entity in entities {
            let id = entity
                .base
                .id
                .clone()
                .unwrap_or_else(|| Uuid::new_v4().to_string());
            let create_by = audit_actor(entity.base.create_by.clone());
            let create_time = audit_time(entity.base.create_time);
            let update_by = audit_actor(entity.base.update_by.clone());
            let update_time = audit_time(entity.base.update_time);
            let sql = "INSERT INTO brainid_identity_source_event_record (id_, identity_source_id, action_type, object_id, object_name, object_type, event_time, status_, desc_, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, FALSE)";
            with_sql!(self, |conn| sqlx::query(sql)
                .bind(&id)
                .bind(entity.identity_source_id.as_deref())
                .bind(entity.action_type.map(|value| value.code_str()))
                .bind(entity.object_id.as_deref())
                .bind(entity.object_name.as_deref())
                .bind(entity.object_type.map(|value| value.code_str()))
                .bind(entity.event_time)
                .bind(entity.status.map(|value| value.code_str()))
                .bind(entity.desc.as_deref())
                .bind(&create_by)
                .bind(create_time)
                .bind(&update_by)
                .bind(update_time)
                .bind(entity.base.remark.as_deref())
                .execute(conn));
        }
        Ok(())
    }
}
#[async_trait]
impl UserRepository for SqlIdentitySourceStore {
    async fn find_all_by_identity_source_id(
        &self,
        identity_source_id: &str,
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE identity_source_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows = with_sql!(self, |conn| sqlx::query(&sql)
            .bind(identity_source_id)
            .fetch_all(conn));
        rows.iter()
            .map(user_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
    }

    async fn find_all_by_org_id_not_exist_and_identity_source_id(
        &self,
        identity_source_id: &str,
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user u WHERE u.identity_source_id = $1 AND (u.is_deleted IS NULL OR u.is_deleted = FALSE) AND NOT EXISTS (SELECT 1 FROM brainid_organization_member om WHERE om.user_id = u.id_ AND (om.is_deleted IS NULL OR om.is_deleted = FALSE))"
        );
        let rows = with_sql!(self, |conn| sqlx::query(&sql)
            .bind(identity_source_id)
            .fetch_all(conn));
        rows.iter()
            .map(user_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
    }

    async fn find_by_identity_source_id_and_external_id(
        &self,
        identity_source_id: &str,
        external_id: &str,
    ) -> Result<Option<UserEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE identity_source_id = $1 AND external_id = $2 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row = with_sql!(self, |conn| sqlx::query(&sql)
            .bind(identity_source_id)
            .bind(external_id)
            .fetch_optional(conn));
        row.as_ref()
            .map(user_from_row)
            .transpose()
            .map_err(db_error)
    }

    async fn find_by_identity_source_id_and_external_id_in(
        &self,
        identity_source_id: &str,
        external_ids: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE identity_source_id = $1 AND external_id = ANY($2) AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows = with_sql!(self, |conn| sqlx::query(&sql)
            .bind(identity_source_id)
            .bind(external_ids)
            .fetch_all(conn));
        rows.iter()
            .map(user_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
    }

    async fn find_all_by_username_in(
        &self,
        usernames: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE username_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows = with_sql!(self, |conn| sqlx::query(&sql)
            .bind(usernames)
            .fetch_all(conn));
        rows.iter()
            .map(user_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
    }

    async fn find_all_by_email_in(
        &self,
        emails: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE email_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows = with_sql!(self, |conn| sqlx::query(&sql).bind(emails).fetch_all(conn));
        rows.iter()
            .map(user_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
    }

    async fn find_all_by_phone_in(
        &self,
        phones: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE phone_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows = with_sql!(self, |conn| sqlx::query(&sql).bind(phones).fetch_all(conn));
        rows.iter()
            .map(user_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
    }

    async fn batch_save(&self, users: Vec<UserEntity>) -> Result<(), BrainIdException> {
        for user in users {
            let id = user
                .base
                .id
                .clone()
                .unwrap_or_else(|| Uuid::new_v4().to_string());
            let email = user.email.clone().filter(|value| !value.trim().is_empty());
            let phone = user.phone.clone().filter(|value| !value.trim().is_empty());
            let create_by = audit_actor(user.base.create_by.clone());
            let create_time = audit_time(user.base.create_time);
            let update_by = audit_actor(user.base.update_by.clone());
            let update_time = audit_time(user.base.update_time);
            let sql = "INSERT INTO brainid_user (id_, username_, password_, email_, phone_, phone_area_code, full_name, nick_name, avatar_, external_id, expire_date, status_, email_verified, phone_verified, auth_total, last_auth_ip, last_auth_time, expand_, data_origin, identity_source_id, last_update_password_time, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17, $18, $19, $20, $21, $22, $23, $24, $25, $26, FALSE)";
            with_sql!(self, |conn| sqlx::query(sql)
                .bind(&id)
                .bind(user.username.as_deref())
                .bind(user.password.as_deref())
                .bind(email.as_deref())
                .bind(phone.as_deref())
                .bind(user.phone_area_code.as_deref())
                .bind(user.full_name.as_deref())
                .bind(user.nick_name.as_deref())
                .bind(user.avatar.as_deref())
                .bind(user.external_id.as_deref())
                .bind(user.expire_date)
                .bind(user.status.map(|value| value.code_str()))
                .bind(user.email_verified.unwrap_or(false))
                .bind(user.phone_verified.unwrap_or(false))
                .bind(user.auth_total.unwrap_or(0))
                .bind(user.last_auth_ip.as_deref())
                .bind(user.last_auth_time)
                .bind(user.expand.as_deref())
                .bind(user.data_origin.as_deref())
                .bind(user.identity_source_id.as_deref())
                .bind(user.last_update_password_time)
                .bind(&create_by)
                .bind(create_time)
                .bind(&update_by)
                .bind(update_time)
                .bind(user.base.remark.as_deref())
                .execute(conn));
        }
        Ok(())
    }

    async fn batch_update(&self, users: Vec<UserEntity>) -> Result<(), BrainIdException> {
        for user in users {
            let id = user.base.id.as_deref().unwrap_or_default();
            let email = user.email.clone().filter(|value| !value.trim().is_empty());
            let phone = user.phone.clone().filter(|value| !value.trim().is_empty());
            let create_by = audit_actor(user.base.create_by.clone());
            let create_time = audit_time(user.base.create_time);
            let update_by = audit_actor(user.base.update_by.clone());
            let update_time = audit_time(user.base.update_time);
            let sql = "UPDATE brainid_user SET username_ = $2, password_ = $3, email_ = $4, phone_ = $5, phone_area_code = $6, full_name = $7, nick_name = $8, avatar_ = $9, external_id = $10, expire_date = $11, status_ = $12, email_verified = $13, phone_verified = $14, auth_total = $15, last_auth_ip = $16, last_auth_time = $17, expand_ = $18, data_origin = $19, identity_source_id = $20, last_update_password_time = $21, create_by = $22, create_time = $23, update_by = $24, update_time = $25, remark_ = $26 WHERE id_ = $1";
            with_sql!(self, |conn| sqlx::query(sql)
                .bind(id)
                .bind(user.username.as_deref())
                .bind(user.password.as_deref())
                .bind(email.as_deref())
                .bind(phone.as_deref())
                .bind(user.phone_area_code.as_deref())
                .bind(user.full_name.as_deref())
                .bind(user.nick_name.as_deref())
                .bind(user.avatar.as_deref())
                .bind(user.external_id.as_deref())
                .bind(user.expire_date)
                .bind(user.status.map(|value| value.code_str()))
                .bind(user.email_verified.unwrap_or(false))
                .bind(user.phone_verified.unwrap_or(false))
                .bind(user.auth_total.unwrap_or(0))
                .bind(user.last_auth_ip.as_deref())
                .bind(user.last_auth_time)
                .bind(user.expand.as_deref())
                .bind(user.data_origin.as_deref())
                .bind(user.identity_source_id.as_deref())
                .bind(user.last_update_password_time)
                .bind(&create_by)
                .bind(create_time)
                .bind(&update_by)
                .bind(update_time)
                .bind(user.base.remark.as_deref())
                .execute(conn));
        }
        Ok(())
    }

    async fn delete_all_by_id(&self, ids: Vec<String>) -> Result<(), BrainIdException> {
        let sql = "UPDATE brainid_user SET is_deleted = TRUE WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)";
        with_sql!(self, |conn| sqlx::query(sql).bind(&ids).execute(conn));
        Ok(())
    }
}

#[async_trait]
impl UserDetailRepository for SqlIdentitySourceStore {
    async fn delete_all_by_user_id_in(
        &self,
        user_ids: Vec<String>,
    ) -> Result<(), BrainIdException> {
        let sql = "UPDATE brainid_user_detail SET is_deleted = TRUE WHERE user_id = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)";
        with_sql!(self, |conn| sqlx::query(sql).bind(&user_ids).execute(conn));
        Ok(())
    }
}

#[async_trait]
impl OrganizationRepository for SqlIdentitySourceStore {
    async fn find_by_id(&self, id: &str) -> Result<Option<OrganizationEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {ORGANIZATION_COLUMNS} FROM brainid_organization WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row = with_sql!(self, |conn| sqlx::query(&sql).bind(id).fetch_optional(conn));
        row.as_ref()
            .map(organization_from_row)
            .transpose()
            .map_err(db_error)
    }

    async fn find_by_identity_source_id(
        &self,
        identity_source_id: &str,
    ) -> Result<Vec<OrganizationEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {ORGANIZATION_COLUMNS} FROM brainid_organization WHERE identity_source_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows = with_sql!(self, |conn| sqlx::query(&sql)
            .bind(identity_source_id)
            .fetch_all(conn));
        rows.iter()
            .map(organization_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
    }

    async fn find_by_identity_source_id_and_external_id(
        &self,
        identity_source_id: &str,
        external_id: &str,
    ) -> Result<Option<OrganizationEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {ORGANIZATION_COLUMNS} FROM brainid_organization WHERE identity_source_id = $1 AND external_id = $2 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row = with_sql!(self, |conn| sqlx::query(&sql)
            .bind(identity_source_id)
            .bind(external_id)
            .fetch_optional(conn));
        row.as_ref()
            .map(organization_from_row)
            .transpose()
            .map_err(db_error)
    }

    async fn find_by_identity_source_id_and_external_id_in(
        &self,
        identity_source_id: &str,
        external_ids: &[String],
    ) -> Result<Vec<OrganizationEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {ORGANIZATION_COLUMNS} FROM brainid_organization WHERE identity_source_id = $1 AND external_id = ANY($2) AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows = with_sql!(self, |conn| sqlx::query(&sql)
            .bind(identity_source_id)
            .bind(external_ids)
            .fetch_all(conn));
        rows.iter()
            .map(organization_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
    }

    async fn find_by_identity_source_id_and_id_in(
        &self,
        identity_source_id: &str,
        ids: &[String],
    ) -> Result<Vec<OrganizationEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {ORGANIZATION_COLUMNS} FROM brainid_organization WHERE identity_source_id = $1 AND id_ = ANY($2) AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows = with_sql!(self, |conn| sqlx::query(&sql)
            .bind(identity_source_id)
            .bind(ids)
            .fetch_all(conn));
        rows.iter()
            .map(organization_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
    }

    async fn find_by_parent_id(
        &self,
        parent_id: &str,
    ) -> Result<Vec<OrganizationEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {ORGANIZATION_COLUMNS} FROM brainid_organization WHERE parent_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows = with_sql!(self, |conn| sqlx::query(&sql)
            .bind(parent_id)
            .fetch_all(conn));
        rows.iter()
            .map(organization_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
    }

    async fn save(
        &self,
        mut entity: OrganizationEntity,
    ) -> Result<OrganizationEntity, BrainIdException> {
        let id = entity
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        entity.base.id = Some(id.clone());
        let create_by = audit_actor(entity.base.create_by.take());
        let create_time = audit_time(entity.base.create_time);
        let update_by = audit_actor(entity.base.update_by.take());
        let update_time = audit_time(entity.base.update_time);
        entity.base.create_by = Some(create_by.clone());
        entity.base.create_time = Some(create_time);
        entity.base.update_by = Some(update_by.clone());
        entity.base.update_time = Some(update_time);
        let sql = "INSERT INTO brainid_organization (id_, name_, code_, type_, parent_id, path_, display_path, external_id, data_origin, identity_source_id, order_, is_leaf, is_enabled, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17, $18, FALSE) ON CONFLICT (id_) DO UPDATE SET name_ = EXCLUDED.name_, code_ = EXCLUDED.code_, type_ = EXCLUDED.type_, parent_id = EXCLUDED.parent_id, path_ = EXCLUDED.path_, display_path = EXCLUDED.display_path, external_id = EXCLUDED.external_id, data_origin = EXCLUDED.data_origin, identity_source_id = EXCLUDED.identity_source_id, order_ = EXCLUDED.order_, is_leaf = EXCLUDED.is_leaf, is_enabled = EXCLUDED.is_enabled, update_by = EXCLUDED.update_by, update_time = EXCLUDED.update_time, remark_ = EXCLUDED.remark_, is_deleted = FALSE";
        with_sql!(self, |conn| sqlx::query(sql)
            .bind(&id)
            .bind(entity.name.as_deref())
            .bind(entity.code.as_deref())
            .bind(entity.r#type.map(|value| value.code_str()))
            .bind(entity.parent_id.as_deref())
            .bind(entity.path.as_deref())
            .bind(entity.display_path.as_deref())
            .bind(entity.external_id.as_deref())
            .bind(entity.data_origin.as_deref())
            .bind(entity.identity_source_id.as_deref())
            .bind(entity.order)
            .bind(entity.leaf)
            .bind(entity.enabled)
            .bind(&create_by)
            .bind(create_time)
            .bind(&update_by)
            .bind(update_time)
            .bind(entity.base.remark.as_deref())
            .execute(conn));
        Ok(entity)
    }

    async fn batch_save(&self, entities: Vec<OrganizationEntity>) -> Result<(), BrainIdException> {
        for entity in entities {
            <Self as OrganizationRepository>::save(self, entity).await?;
        }
        Ok(())
    }

    async fn batch_update(
        &self,
        entities: Vec<OrganizationEntity>,
    ) -> Result<(), BrainIdException> {
        for mut entity in entities {
            let id = entity.base.id.clone().unwrap_or_default();
            let create_by = audit_actor(entity.base.create_by.take());
            let create_time = audit_time(entity.base.create_time);
            let update_by = audit_actor(entity.base.update_by.take());
            let update_time = audit_time(entity.base.update_time);
            let sql = "UPDATE brainid_organization SET name_ = $2, code_ = $3, type_ = $4, parent_id = $5, path_ = $6, display_path = $7, external_id = $8, data_origin = $9, identity_source_id = $10, order_ = $11, is_leaf = $12, is_enabled = $13, create_by = $14, create_time = $15, update_by = $16, update_time = $17, remark_ = $18 WHERE id_ = $1";
            with_sql!(self, |conn| sqlx::query(sql)
                .bind(&id)
                .bind(entity.name.as_deref())
                .bind(entity.code.as_deref())
                .bind(entity.r#type.map(|value| value.code_str()))
                .bind(entity.parent_id.as_deref())
                .bind(entity.path.as_deref())
                .bind(entity.display_path.as_deref())
                .bind(entity.external_id.as_deref())
                .bind(entity.data_origin.as_deref())
                .bind(entity.identity_source_id.as_deref())
                .bind(entity.order)
                .bind(entity.leaf)
                .bind(entity.enabled)
                .bind(&create_by)
                .bind(create_time)
                .bind(&update_by)
                .bind(update_time)
                .bind(entity.base.remark.as_deref())
                .execute(conn));
        }
        Ok(())
    }

    async fn delete_all_by_id(&self, ids: Vec<String>) -> Result<(), BrainIdException> {
        let sql = "UPDATE brainid_organization SET is_deleted = TRUE WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)";
        with_sql!(self, |conn| sqlx::query(sql).bind(&ids).execute(conn));
        Ok(())
    }

    async fn update_is_leaf(&self, id: &str, leaf: bool) -> Result<(), BrainIdException> {
        let sql = "UPDATE brainid_organization SET is_leaf = $2 WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)";
        with_sql!(self, |conn| sqlx::query(sql)
            .bind(id)
            .bind(leaf)
            .execute(conn));
        Ok(())
    }
}

fn organization_member_from_row(row: &PgRow) -> Result<OrganizationMemberEntity, sqlx::Error> {
    Ok(OrganizationMemberEntity {
        base: BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        org_id: row.try_get("org_id")?,
        user_id: row.try_get("user_id")?,
    })
}

#[async_trait]
impl OrganizationMemberRepository for SqlIdentitySourceStore {
    async fn find_all_by_user_id(
        &self,
        user_id: &str,
    ) -> Result<Vec<OrganizationMemberEntity>, BrainIdException> {
        let sql = "SELECT id_, org_id, user_id, create_by, create_time, update_by, update_time, remark_ FROM brainid_organization_member WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)";
        let rows = with_sql!(self, |conn| sqlx::query(sql).bind(user_id).fetch_all(conn));
        rows.iter()
            .map(organization_member_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(db_error)
    }

    async fn batch_save(
        &self,
        entities: Vec<OrganizationMemberEntity>,
    ) -> Result<(), BrainIdException> {
        for entity in entities {
            let id = entity
                .base
                .id
                .clone()
                .unwrap_or_else(|| Uuid::new_v4().to_string());
            let create_by = audit_actor(entity.base.create_by.clone());
            let create_time = audit_time(entity.base.create_time);
            let update_by = audit_actor(entity.base.update_by.clone());
            let update_time = audit_time(entity.base.update_time);
            let sql = "INSERT INTO brainid_organization_member (id_, org_id, user_id, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, FALSE)";
            with_sql!(self, |conn| sqlx::query(sql)
                .bind(&id)
                .bind(entity.org_id.as_deref())
                .bind(entity.user_id.as_deref())
                .bind(&create_by)
                .bind(create_time)
                .bind(&update_by)
                .bind(update_time)
                .bind(entity.base.remark.as_deref())
                .execute(conn));
        }
        Ok(())
    }

    async fn delete_all_by_user_id_in(
        &self,
        user_ids: Vec<String>,
    ) -> Result<(), BrainIdException> {
        let sql = "UPDATE brainid_organization_member SET is_deleted = TRUE WHERE user_id = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)";
        with_sql!(self, |conn| sqlx::query(sql).bind(&user_ids).execute(conn));
        Ok(())
    }

    async fn delete_all_by_org_id_in(&self, org_ids: Vec<String>) -> Result<(), BrainIdException> {
        let sql = "UPDATE brainid_organization_member SET is_deleted = TRUE WHERE org_id = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)";
        with_sql!(self, |conn| sqlx::query(sql).bind(&org_ids).execute(conn));
        Ok(())
    }

    async fn delete_by_org_id_and_user_id(
        &self,
        org_id: &str,
        user_id: &str,
    ) -> Result<(), BrainIdException> {
        let sql = "UPDATE brainid_organization_member SET is_deleted = TRUE WHERE org_id = $1 AND user_id = $2 AND (is_deleted IS NULL OR is_deleted = FALSE)";
        with_sql!(self, |conn| sqlx::query(sql)
            .bind(org_id)
            .bind(user_id)
            .execute(conn));
        Ok(())
    }
}

#[async_trait]
impl UserGroupMemberRepository for SqlIdentitySourceStore {
    async fn delete_all_by_user_id_in(
        &self,
        user_ids: Vec<String>,
    ) -> Result<(), BrainIdException> {
        let sql = "UPDATE brainid_user_group_member SET is_deleted = TRUE WHERE user_id = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)";
        with_sql!(self, |conn| sqlx::query(sql).bind(&user_ids).execute(conn));
        Ok(())
    }
}

#[async_trait]
impl AppAccessPolicyRepository for SqlIdentitySourceStore {
    async fn delete_all_by_subject_id_in_and_subject_type(
        &self,
        subject_ids: Vec<String>,
        subject_type: AppPolicySubjectType,
    ) -> Result<(), BrainIdException> {
        let sql = "UPDATE brainid_app_access_policy SET is_deleted = TRUE WHERE subject_id = ANY($1) AND subject_type = $2 AND (is_deleted IS NULL OR is_deleted = FALSE)";
        with_sql!(self, |conn| sqlx::query(sql)
            .bind(&subject_ids)
            .bind(subject_type.code_str())
            .execute(conn));
        Ok(())
    }
}
