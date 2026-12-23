use async_trait::async_trait;
use brainid_communal::entity::account::OrganizationEntity;
use brainid_communal::enums::account::OrganizationType;
use brainid_support::repository::base::BaseEntity;
use chrono::NaiveDateTime;
use sqlx::{FromRow, PgPool};

use crate::repository::{AUDIT_USER, now};
use crate::service::Paged;
use crate::service::organization::OrganizationStore;

#[derive(Clone)]
pub struct SqlxOrganizationStore {
    pool: PgPool,
}

impl SqlxOrganizationStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

const ORGANIZATION_COLUMNS: &str = "id_, name_::text AS name_, code_::text AS code_, type_, parent_id, path_, display_path, external_id, data_origin, identity_source_id, order_, is_leaf, is_enabled, create_by, create_time, update_by, update_time, remark_";

#[derive(FromRow)]
struct OrganizationRow {
    id_: String,
    name_: Option<String>,
    code_: Option<String>,
    type_: Option<String>,
    parent_id: Option<String>,
    path_: Option<String>,
    display_path: Option<String>,
    external_id: Option<String>,
    data_origin: Option<String>,
    identity_source_id: Option<String>,
    order_: Option<i64>,
    is_leaf: Option<bool>,
    is_enabled: Option<bool>,
    create_by: Option<String>,
    create_time: Option<NaiveDateTime>,
    update_by: Option<String>,
    update_time: Option<NaiveDateTime>,
    remark_: Option<String>,
}

fn row_to_organization(row: OrganizationRow) -> OrganizationEntity {
    OrganizationEntity {
        base: BaseEntity {
            id: Some(row.id_),
            remark: row.remark_,
            create_by: row.create_by,
            create_time: row.create_time,
            update_by: row.update_by,
            update_time: row.update_time,
        },
        name: row.name_,
        code: row.code_,
        r#type: row.type_.as_deref().and_then(OrganizationType::from_code),
        parent_id: row.parent_id,
        path: row.path_,
        display_path: row.display_path,
        external_id: row.external_id,
        data_origin: row.data_origin,
        identity_source_id: row.identity_source_id,
        order: row.order_,
        leaf: row.is_leaf,
        enabled: row.is_enabled,
    }
}

fn type_code(entity: &OrganizationEntity) -> Option<String> {
    entity
        .r#type
        .map(|organization_type| organization_type.code_str().to_string())
}

#[async_trait]
impl OrganizationStore for SqlxOrganizationStore {
    async fn find_by_id(&self, id: &str) -> Result<Option<OrganizationEntity>, sqlx::Error> {
        let sql = format!(
            "SELECT {ORGANIZATION_COLUMNS} FROM brainid_organization WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row: Option<OrganizationRow> = sqlx::query_as(&sql)
            .bind(id)
            .fetch_optional(&self.pool)
            .await?;
        Ok(row.map(row_to_organization))
    }

    async fn insert(&self, entity: &OrganizationEntity) -> Result<(), sqlx::Error> {
        sqlx::query(
            "INSERT INTO brainid_organization (id_, name_, code_, type_, parent_id, path_, display_path, external_id, data_origin, identity_source_id, order_, is_leaf, is_enabled, create_by, update_by, remark_, create_time, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17, $18, FALSE)",
        )
        .bind(entity.base.id.as_deref())
        .bind(entity.name.as_deref())
        .bind(entity.code.as_deref())
        .bind(type_code(entity))
        .bind(entity.parent_id.as_deref())
        .bind(entity.path.as_deref())
        .bind(entity.display_path.as_deref())
        .bind(entity.external_id.as_deref())
        .bind(entity.data_origin.as_deref())
        .bind(entity.identity_source_id.as_deref())
        .bind(entity.order)
        .bind(entity.leaf)
        .bind(entity.enabled)
        .bind(AUDIT_USER)
        .bind(AUDIT_USER)
        .bind(entity.base.remark.as_deref())
        .bind(now())
        .bind(now())
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn update(&self, entity: &OrganizationEntity) -> Result<(), sqlx::Error> {
        sqlx::query(
            "UPDATE brainid_organization SET name_ = $2, type_ = $3, order_ = $4, is_enabled = $5, remark_ = $6, display_path = $7, update_by = $8, update_time = $9 WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(entity.base.id.as_deref())
        .bind(entity.name.as_deref())
        .bind(type_code(entity))
        .bind(entity.order)
        .bind(entity.enabled)
        .bind(entity.base.remark.as_deref())
        .bind(entity.display_path.as_deref())
        .bind(AUDIT_USER)
        .bind(now())
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn update_leaf(&self, id: &str, leaf: bool) -> Result<(), sqlx::Error> {
        sqlx::query("UPDATE brainid_organization SET is_leaf = $2 WHERE id_ = $1")
            .bind(id)
            .bind(leaf)
            .execute(&self.pool)
            .await?;
        Ok(())
    }

    async fn update_status(&self, id: &str, enabled: bool) -> Result<(), sqlx::Error> {
        sqlx::query("UPDATE brainid_organization SET is_enabled = $2 WHERE id_ = $1")
            .bind(id)
            .bind(enabled)
            .execute(&self.pool)
            .await?;
        Ok(())
    }

    async fn delete_by_id(&self, id: &str) -> Result<(), sqlx::Error> {
        sqlx::query("UPDATE brainid_organization SET is_deleted = TRUE WHERE id_ = $1")
            .bind(id)
            .execute(&self.pool)
            .await?;
        Ok(())
    }

    async fn find_by_parent_id(
        &self,
        parent_id: &str,
    ) -> Result<Vec<OrganizationEntity>, sqlx::Error> {
        let sql = format!(
            "SELECT {ORGANIZATION_COLUMNS} FROM brainid_organization WHERE parent_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)"
        );
        let rows: Vec<OrganizationRow> = sqlx::query_as(&sql)
            .bind(parent_id)
            .fetch_all(&self.pool)
            .await?;
        Ok(rows.into_iter().map(row_to_organization).collect())
    }

    async fn find_by_parent_id_paged(
        &self,
        parent_id: &str,
        offset: i64,
        limit: i64,
    ) -> Result<Paged<OrganizationEntity>, sqlx::Error> {
        let list_sql = format!(
            "SELECT {ORGANIZATION_COLUMNS} FROM brainid_organization WHERE parent_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY order_ ASC LIMIT $2 OFFSET $3"
        );
        let rows: Vec<OrganizationRow> = sqlx::query_as(&list_sql)
            .bind(parent_id)
            .bind(limit)
            .bind(offset)
            .fetch_all(&self.pool)
            .await?;
        let total: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM brainid_organization WHERE parent_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(parent_id)
        .fetch_one(&self.pool)
        .await?;
        Ok(Paged {
            items: rows.into_iter().map(row_to_organization).collect(),
            total,
        })
    }

    async fn count_members_in_subtree(&self, org_id: &str) -> Result<i64, sqlx::Error> {
        sqlx::query_scalar(
            "SELECT COUNT(DISTINCT usr.id_) FROM brainid_user usr JOIN brainid_organization_member om ON usr.id_ = om.user_id AND (om.is_deleted IS NULL OR om.is_deleted = FALSE) JOIN brainid_organization o ON o.id_ = om.org_id AND (o.is_deleted IS NULL OR o.is_deleted = FALSE) WHERE (usr.is_deleted IS NULL OR usr.is_deleted = FALSE) AND (o.id_ = $1 OR POSITION($1 IN o.path_) > 0)",
        )
        .bind(org_id)
        .fetch_one(&self.pool)
        .await
    }

    async fn find_by_external_id(
        &self,
        external_id: &str,
    ) -> Result<Option<OrganizationEntity>, sqlx::Error> {
        let sql = format!(
            "SELECT {ORGANIZATION_COLUMNS} FROM brainid_organization WHERE external_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row: Option<OrganizationRow> = sqlx::query_as(&sql)
            .bind(external_id)
            .fetch_optional(&self.pool)
            .await?;
        Ok(row.map(row_to_organization))
    }
}
