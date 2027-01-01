use async_trait::async_trait;
use brainid_communal::entity::account::OrganizationEntity;
use brainid_communal::enums::account::{CustomFieldScope, OrganizationType};
use brainid_core::custom_field::{
    CustomFieldDefinition, load_custom_field_definitions, serialize_custom_fields,
};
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

const ORGANIZATION_COLUMNS: &str = "id_, name_::text AS name_, code_::text AS code_, type_, parent_id, path_, display_path, external_id, data_origin, identity_source_id, order_, is_leaf, is_enabled, create_by, create_time, update_by, update_time, remark_, custom_fields";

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
    custom_fields: Option<String>,
}

fn parse_custom_fields_column(
    raw: Option<String>,
) -> Result<Option<serde_json::Map<String, serde_json::Value>>, sqlx::Error> {
    match raw {
        Some(raw) if !raw.trim().is_empty() && !raw.trim().eq_ignore_ascii_case("null") => {
            let map: serde_json::Map<String, serde_json::Value> =
                serde_json::from_str(&raw).map_err(|error| sqlx::Error::Decode(Box::new(error)))?;
            Ok(if map.is_empty() { None } else { Some(map) })
        }
        _ => Ok(None),
    }
}

fn serialize_entity_custom_fields(entity: &OrganizationEntity) -> Option<String> {
    entity
        .custom_fields
        .as_ref()
        .filter(|fields| !fields.is_empty())
        .map(serialize_custom_fields)
}

fn row_to_organization(row: OrganizationRow) -> Result<OrganizationEntity, sqlx::Error> {
    Ok(OrganizationEntity {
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
        custom_fields: parse_custom_fields_column(row.custom_fields)?,
    })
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
        row.map(row_to_organization).transpose()
    }

    async fn code_exists(&self, code: &str) -> Result<bool, sqlx::Error> {
        sqlx::query_scalar(
            "SELECT EXISTS(SELECT 1 FROM brainid_organization WHERE code_ = $1::citext AND (is_deleted IS NULL OR is_deleted = FALSE))",
        )
        .bind(code)
        .fetch_one(&self.pool)
        .await
    }

    async fn insert(&self, entity: &OrganizationEntity) -> Result<(), sqlx::Error> {
        let custom_fields = serialize_entity_custom_fields(entity);
        sqlx::query(
            "INSERT INTO brainid_organization (id_, name_, code_, type_, parent_id, path_, display_path, external_id, data_origin, identity_source_id, order_, is_leaf, is_enabled, create_by, update_by, remark_, custom_fields, create_time, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17, $18, $19, FALSE)",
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
        .bind(custom_fields)
        .bind(now())
        .bind(now())
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn update(&self, entity: &OrganizationEntity) -> Result<(), sqlx::Error> {
        let custom_fields = serialize_entity_custom_fields(entity);
        sqlx::query(
            "UPDATE brainid_organization SET name_ = $2, type_ = $3, order_ = $4, is_enabled = $5, remark_ = $6, display_path = $7, custom_fields = $8, update_by = $9, update_time = $10 WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(entity.base.id.as_deref())
        .bind(entity.name.as_deref())
        .bind(type_code(entity))
        .bind(entity.order)
        .bind(entity.enabled)
        .bind(entity.base.remark.as_deref())
        .bind(entity.display_path.as_deref())
        .bind(custom_fields)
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
        rows.into_iter().map(row_to_organization).collect()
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
            items: rows
                .into_iter()
                .map(row_to_organization)
                .collect::<Result<Vec<_>, _>>()?,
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
        row.map(row_to_organization).transpose()
    }

    async fn load_custom_field_definitions(
        &self,
        scope: CustomFieldScope,
    ) -> Result<Vec<CustomFieldDefinition>, sqlx::Error> {
        load_custom_field_definitions(&self.pool, scope).await
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use uuid::Uuid;

    #[tokio::test]
    async fn organization_code_exists_ignores_soft_deleted_rows_and_allows_reuse() {
        let Some(url) = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())
        else {
            return;
        };
        let pool = PgPool::connect(&url).await.expect("postgres pool");
        let store = SqlxOrganizationStore::new(pool.clone());
        let suffix = Uuid::new_v4().simple().to_string();
        let code = format!("Oapi-Org-{suffix}");
        let id_a = format!("oapi-t5a-a-{suffix}");
        let id_b = format!("oapi-t5a-b-{suffix}");

        let entity = |id: &str| OrganizationEntity {
            base: BaseEntity {
                id: Some(id.to_string()),
                ..BaseEntity::default()
            },
            name: Some(format!("Oapi Test {id}")),
            code: Some(code.clone()),
            r#type: Some(OrganizationType::Department),
            path: Some(format!("/{id}")),
            display_path: Some(format!("/Oapi Test {id}")),
            data_origin: Some("input".to_string()),
            enabled: Some(true),
            leaf: Some(true),
            ..OrganizationEntity::default()
        };

        let outcome: Result<(bool, bool, bool), sqlx::Error> = async {
            store.insert(&entity(&id_a)).await?;
            let active_exists = store.code_exists(&code.to_lowercase()).await?;

            sqlx::query("UPDATE brainid_organization SET is_deleted = TRUE WHERE id_ = $1")
                .bind(&id_a)
                .execute(&pool)
                .await?;
            let after_soft_delete = store.code_exists(&code).await?;

            store.insert(&entity(&id_b)).await?;
            let reused_exists = store.code_exists(&code).await?;
            Ok((active_exists, after_soft_delete, reused_exists))
        }
        .await;

        sqlx::query("DELETE FROM brainid_organization WHERE id_ = ANY($1)")
            .bind(vec![id_a.clone(), id_b.clone()])
            .execute(&pool)
            .await
            .expect("clean up test organizations");

        let (active_exists, after_soft_delete, reused_exists) = outcome.expect("org code fixture");
        assert!(active_exists);
        assert!(!after_soft_delete);
        assert!(reused_exists);
    }
}
