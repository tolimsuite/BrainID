use async_trait::async_trait;
use brainid_communal::entity::app::AppAccountEntity;
use brainid_communal::entity::app::query::AppAccountQueryParam;
use brainid_communal::entity::app::row::AppAccountRow as AppAccountRecord;
use brainid_communal::enums::app::{AppProtocol, AppType};
use brainid_support::repository::base::BaseEntity;
use chrono::NaiveDateTime;
use sqlx::{FromRow, PgPool};
use uuid::Uuid;

use crate::repository::{AUDIT_USER, now};
use crate::service::Paged;
use crate::service::app_account::AppAccountStore;

#[derive(Clone)]
pub struct SqlxAppAccountStore {
    pool: PgPool,
}

impl SqlxAppAccountStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

const ACCOUNT_COLUMNS: &str = "id_, app_id, user_id, account_::text AS account_, password_, default_, create_time, update_time, create_by, update_by, remark_";

#[derive(FromRow)]
struct AppAccountRow {
    id_: String,
    app_id: Option<String>,
    user_id: Option<String>,
    account_: Option<String>,
    password_: Option<String>,
    default_: Option<bool>,
    create_time: Option<NaiveDateTime>,
    update_time: Option<NaiveDateTime>,
    create_by: Option<String>,
    update_by: Option<String>,
    remark_: Option<String>,
}

impl AppAccountRow {
    fn into_entity(self) -> AppAccountEntity {
        AppAccountEntity {
            base: BaseEntity {
                id: Some(self.id_),
                create_time: self.create_time,
                update_time: self.update_time,
                create_by: self.create_by,
                update_by: self.update_by,
                remark: self.remark_,
            },
            app_id: self.app_id,
            user_id: self.user_id,
            account: self.account_,
            password: self.password_,
            defaulted: self.default_,
        }
    }
}

#[derive(FromRow)]
struct AppAccountListRow {
    id_: String,
    app_id: Option<String>,
    user_id: Option<String>,
    account_: Option<String>,
    create_time: Option<NaiveDateTime>,
    default_: Option<bool>,
    username: Option<String>,
    app_name: Option<String>,
    app_type: Option<String>,
    app_template: Option<String>,
    app_protocol: Option<String>,
}

fn row_to_record(row: AppAccountListRow) -> AppAccountRecord {
    AppAccountRecord {
        entity: AppAccountEntity {
            base: BaseEntity {
                id: Some(row.id_),
                create_time: row.create_time,
                ..BaseEntity::default()
            },
            app_id: row.app_id,
            user_id: row.user_id,
            account: row.account_,
            defaulted: row.default_,
            ..AppAccountEntity::default()
        },
        username: row.username,
        app_name: row.app_name,
        app_template: row.app_template,
        app_protocol: row.app_protocol.as_deref().and_then(AppProtocol::from_code),
        app_type: row
            .app_type
            .as_deref()
            .and_then(|value| AppType::from_code(value).or_else(|| AppType::from_name(value))),
    }
}

const LIST_FROM: &str = "FROM brainid_app_account a LEFT JOIN brainid_user u ON a.user_id = u.id_ AND (u.is_deleted IS NULL OR u.is_deleted = FALSE) LEFT JOIN brainid_app p ON a.app_id = p.id_ AND (p.is_deleted IS NULL OR p.is_deleted = FALSE) WHERE (a.is_deleted IS NULL OR a.is_deleted = FALSE) AND ($1::text IS NULL OR u.username_::text ILIKE $1) AND ($2::text IS NULL OR u.id_ = $2) AND ($3::text IS NULL OR a.account_::text ILIKE $3) AND ($4::text IS NULL OR a.app_id = $4) AND ($5::text IS NULL OR p.name_::text ILIKE $5) AND EXISTS (SELECT 1 FROM brainid_organization_member om JOIN brainid_organization o ON o.id_ = om.org_id AND (o.is_deleted IS NULL OR o.is_deleted = FALSE) WHERE om.user_id = a.user_id AND (om.is_deleted IS NULL OR om.is_deleted = FALSE) AND o.id_ = ANY($6::text[]))";

fn like_pattern(value: &Option<String>) -> Option<String> {
    value
        .as_deref()
        .filter(|text| !text.trim().is_empty())
        .map(|text| format!("%{text}%"))
}

fn exact_value(value: &Option<String>) -> Option<&str> {
    value.as_deref().filter(|text| !text.trim().is_empty())
}

#[async_trait]
impl AppAccountStore for SqlxAppAccountStore {
    async fn list(
        &self,
        query: &AppAccountQueryParam,
        allowed_organization_ids: &[String],
        offset: i64,
        limit: i64,
    ) -> Result<Paged<AppAccountRecord>, sqlx::Error> {
        let username = like_pattern(&query.username);
        let user_id = exact_value(&query.user_id);
        let account = like_pattern(&query.account);
        let app_id = exact_value(&query.app_id);
        let app_name = like_pattern(&query.app_name);
        let list_sql = format!(
            "SELECT a.id_, a.app_id, a.user_id, a.account_::text AS account_, a.create_time, a.default_, u.username_::text AS username, p.name_::text AS app_name, p.type_ AS app_type, p.template_ AS app_template, p.protocol_ AS app_protocol {LIST_FROM} LIMIT $7 OFFSET $8"
        );
        let rows: Vec<AppAccountListRow> = sqlx::query_as(&list_sql)
            .bind(&username)
            .bind(user_id)
            .bind(&account)
            .bind(app_id)
            .bind(&app_name)
            .bind(allowed_organization_ids)
            .bind(limit)
            .bind(offset)
            .fetch_all(&self.pool)
            .await?;
        let count_sql = format!("SELECT COUNT(DISTINCT a.id_) {LIST_FROM}");
        let total: i64 = sqlx::query_scalar(&count_sql)
            .bind(&username)
            .bind(user_id)
            .bind(&account)
            .bind(app_id)
            .bind(&app_name)
            .bind(allowed_organization_ids)
            .fetch_one(&self.pool)
            .await?;
        Ok(Paged {
            items: rows.into_iter().map(row_to_record).collect(),
            total,
        })
    }

    async fn find_by_app_id_and_user_id(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<Vec<AppAccountEntity>, sqlx::Error> {
        let sql = format!(
            "SELECT {ACCOUNT_COLUMNS} FROM brainid_app_account WHERE app_id = $1 AND user_id = $2 AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows: Vec<AppAccountRow> = sqlx::query_as(&sql)
            .bind(app_id)
            .bind(user_id)
            .fetch_all(&self.pool)
            .await?;
        Ok(rows.into_iter().map(AppAccountRow::into_entity).collect())
    }

    async fn find_user_type_by_id(&self, user_id: &str) -> Result<Option<String>, sqlx::Error> {
        sqlx::query_scalar(
            "SELECT user_type FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .bind(user_id)
        .fetch_optional(&self.pool)
        .await
    }

    async fn save(&self, mut entity: AppAccountEntity) -> Result<AppAccountEntity, sqlx::Error> {
        let id = entity
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        entity.base.id = Some(id.clone());
        sqlx::query(
            "INSERT INTO brainid_app_account (id_, app_id, user_id, account_, password_, default_, create_by, update_by, create_time, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, FALSE)",
        )
        .bind(&id)
        .bind(entity.app_id.as_deref())
        .bind(entity.user_id.as_deref())
        .bind(entity.account.as_deref())
        .bind(entity.password.as_deref())
        .bind(entity.defaulted)
        .bind(AUDIT_USER)
        .bind(AUDIT_USER)
        .bind(now())
        .bind(now())
        .execute(&self.pool)
        .await?;
        Ok(entity)
    }

    async fn find_by_id_and_app_id(
        &self,
        id: &str,
        app_id: &str,
    ) -> Result<Option<AppAccountEntity>, sqlx::Error> {
        let sql = format!(
            "SELECT {ACCOUNT_COLUMNS} FROM brainid_app_account WHERE id_ = $1 AND app_id = $2 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row: Option<AppAccountRow> = sqlx::query_as(&sql)
            .bind(id)
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await?;
        Ok(row.map(AppAccountRow::into_entity))
    }

    async fn delete(&self, id: &str) -> Result<(), sqlx::Error> {
        sqlx::query("UPDATE brainid_app_account SET is_deleted = TRUE WHERE id_ = $1")
            .bind(id)
            .execute(&self.pool)
            .await?;
        Ok(())
    }
}
