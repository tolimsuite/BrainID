use async_trait::async_trait;
use brainid_communal::entity::app::query::AppGroupQueryParam;
use brainid_communal::entity::app::row::AppGroupRow;
use brainid_communal::entity::app::{AppEntity, AppGroupEntity};
use brainid_communal::enums::app::{AppGroupType, AppProtocol, AppType, AuthorizationType};
use brainid_support::repository::base::BaseEntity;
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Postgres, QueryBuilder, Row};

use crate::error::ApiError;

use super::service::AppStore;

pub struct PostgresAppStore {
    pool: PgPool,
}

impl PostgresAppStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    fn app_from_row(row: &PgRow) -> Result<AppEntity, sqlx::Error> {
        let protocol: Option<String> = row.try_get("protocol_")?;
        let app_type: Option<String> = row.try_get("type_")?;
        let authorization_type: Option<String> = row.try_get("authorization_type")?;
        Ok(AppEntity {
            base: BaseEntity {
                id: row.try_get("id_")?,
                remark: row.try_get("remark_")?,
                ..BaseEntity::default()
            },
            name: row.try_get("name_")?,
            code: row.try_get("code_")?,
            client_id: row.try_get("client_id")?,
            client_secret: row.try_get("client_secret")?,
            template: row.try_get("template_")?,
            protocol: protocol.as_deref().and_then(AppProtocol::from_code),
            r#type: app_type
                .as_deref()
                .and_then(|value| AppType::from_code(&value.to_ascii_lowercase())),
            icon: row.try_get("icon_")?,
            init_login_url: row.try_get("init_login_url")?,
            authorization_type: authorization_type
                .as_deref()
                .and_then(AuthorizationType::from_code),
            enabled: row.try_get("is_enabled")?,
            ..AppEntity::default()
        })
    }
}

#[async_trait]
impl AppStore for PostgresAppStore {
    async fn find_by_ids(&self, ids: &[String]) -> Result<Vec<AppEntity>, ApiError> {
        if ids.is_empty() {
            return Ok(Vec::new());
        }
        let rows = sqlx::query(
            "SELECT id_, name_, code_, client_id, client_secret, template_, protocol_, type_, icon_, init_login_url, authorization_type, is_enabled, remark_ FROM brainid_app WHERE id_ = ANY($1::text[]) AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY array_position($1::text[], id_)",
        )
        .bind(ids.to_vec())
        .fetch_all(&self.pool)
        .await?;
        rows.iter()
            .map(Self::app_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(ApiError::from)
    }

    async fn group_list(
        &self,
        subject_ids: &[String],
        query: AppGroupQueryParam,
    ) -> Result<Vec<AppGroupRow>, ApiError> {
        let mut builder = QueryBuilder::<Postgres>::new(
            "SELECT g.id_, g.name_, g.code_, g.type_, g.create_time, g.remark_, COALESCE(ass.app_count, 0) AS app_count FROM brainid_app_group g LEFT JOIN (SELECT aga.group_id AS group_id, COUNT(DISTINCT aga.id_) AS app_count FROM brainid_app_group_association aga LEFT JOIN brainid_app app ON app.id_ = aga.app_id AND (app.is_deleted IS NULL OR app.is_deleted = FALSE) LEFT JOIN brainid_app_access_policy app_acce ON app.id_ = app_acce.app_id AND app_acce.is_enabled = TRUE AND (app_acce.is_deleted IS NULL OR app_acce.is_deleted = FALSE) WHERE (aga.is_deleted IS NULL OR aga.is_deleted = FALSE) AND (app_acce.subject_id = ANY(",
        );
        builder.push_bind(subject_ids.to_vec());
        builder.push("::text[]) OR app.authorization_type = 'all_access')");
        if let Some(app_name) = query
            .app_name
            .as_deref()
            .filter(|value| !value.trim().is_empty())
        {
            builder.push(" AND app.name_ LIKE ");
            builder.push_bind(format!("%{app_name}%"));
        }
        builder.push(
            " GROUP BY aga.group_id) ass ON g.id_ = ass.group_id WHERE (g.is_deleted IS NULL OR g.is_deleted = FALSE)",
        );
        if let Some(name) = query
            .name
            .as_deref()
            .filter(|value| !value.trim().is_empty())
        {
            builder.push(" AND g.name_ LIKE ");
            builder.push_bind(format!("%{name}%"));
        }
        if let Some(code) = query
            .code
            .as_deref()
            .filter(|value| !value.trim().is_empty())
        {
            builder.push(" AND g.code_ LIKE ");
            builder.push_bind(format!("%{code}%"));
        }
        if let Some(group_type) = query.r#type {
            builder.push(" AND g.type_ = ");
            builder.push_bind(group_type.code_str().to_string());
        }
        let rows = builder.build().fetch_all(&self.pool).await?;
        let mut groups = Vec::with_capacity(rows.len());
        for row in rows {
            let group_type: Option<String> = row.try_get("type_")?;
            let app_count: i64 = row.try_get("app_count")?;
            groups.push(AppGroupRow {
                entity: AppGroupEntity {
                    base: BaseEntity {
                        id: row.try_get("id_")?,
                        create_time: row.try_get("create_time")?,
                        remark: row.try_get("remark_")?,
                        ..BaseEntity::default()
                    },
                    name: row.try_get("name_")?,
                    code: row.try_get("code_")?,
                    r#type: group_type.as_deref().and_then(|value| {
                        AppGroupType::from_code(value)
                            .or_else(|| AppGroupType::from_code(&value.to_ascii_lowercase()))
                    }),
                },
                app_count: Some(app_count.to_string()),
            });
        }
        Ok(groups)
    }
}
