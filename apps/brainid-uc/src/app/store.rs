use async_trait::async_trait;
use brainid_communal::entity::app::query::AppGroupQueryParam;
use brainid_communal::entity::app::row::AppGroupRow;
use brainid_communal::entity::app::{AppEntity, AppGroupEntity};
use brainid_communal::enums::app::{
    AppAccessRequestStatus, AppGroupType, AppProtocol, AppType, AuthorizationType,
};
use brainid_support::constant::FIRST_PARTY_APP_ID_PREFIX;
use brainid_support::repository::base::BaseEntity;
use chrono::NaiveDateTime;
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Postgres, QueryBuilder, Row};

use crate::error::ApiError;

use super::model::{AppAccessRequestSummary, CatalogApp};
use super::service::AppStore;

const CATALOG_VISIBILITY: &str = "a.is_enabled = TRUE AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) AND a.id_ NOT LIKE $3 AND (a.authorization_type IN ('all_access', 'approval') OR EXISTS (SELECT 1 FROM brainid_app_access_policy p WHERE p.app_id = a.id_ AND p.is_enabled = TRUE AND (p.is_deleted IS NULL OR p.is_deleted = FALSE) AND p.subject_type IN ('USER', 'USER_GROUP', 'ORGANIZATION', 'POSITION') AND (p.subject_id = ANY($2::text[]) OR (p.subject_type = 'USER' AND p.subject_id = $1))))";

pub struct PostgresAppStore {
    pool: PgPool,
}

impl PostgresAppStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    fn catalog_app_from_row(row: &PgRow) -> Result<CatalogApp, sqlx::Error> {
        let protocol: Option<String> = row.try_get("protocol_")?;
        let app_type: Option<String> = row.try_get("type_")?;
        let authorization_type: Option<String> = row.try_get("authorization_type")?;
        let group_ids: Vec<String> = row.try_get("group_ids")?;
        let request_id: Option<String> = row.try_get("request_id")?;
        let request_status: Option<String> = row.try_get("request_status")?;
        let request_reason: Option<String> = row.try_get("request_reason")?;
        let review_remark: Option<String> = row.try_get("review_remark")?;
        let reviewed_time: Option<NaiveDateTime> = row.try_get("reviewed_time")?;
        let login_count: i64 = row.try_get("login_count")?;
        let latest_request = request_id.map(|id| AppAccessRequestSummary {
            id: Some(id),
            status: request_status
                .as_deref()
                .and_then(AppAccessRequestStatus::from_code),
            reason: request_reason,
            review_remark,
            reviewed_time,
        });
        Ok(CatalogApp {
            entity: AppEntity {
                base: BaseEntity {
                    id: row.try_get("id_")?,
                    remark: row.try_get("remark_")?,
                    ..BaseEntity::default()
                },
                name: row.try_get("name_")?,
                code: row.try_get("code_")?,
                template: row.try_get("template_")?,
                protocol: protocol.as_deref().and_then(AppProtocol::from_code),
                r#type: app_type.as_deref().and_then(|value| {
                    AppType::from_code(&value.to_ascii_lowercase())
                        .or_else(|| AppType::from_name(value))
                }),
                icon: row.try_get("icon_")?,
                init_login_url: row.try_get("init_login_url")?,
                authorization_type: authorization_type
                    .as_deref()
                    .and_then(AuthorizationType::from_code),
                enabled: row.try_get("is_enabled")?,
                ..AppEntity::default()
            },
            group_ids,
            authorized: row.try_get("authorized")?,
            latest_request,
            login_count,
        })
    }
}

#[async_trait]
impl AppStore for PostgresAppStore {
    async fn catalog_apps(
        &self,
        user_id: &str,
        subject_ids: &[String],
    ) -> Result<Vec<CatalogApp>, ApiError> {
        let sql = format!(
            "SELECT a.id_, a.name_, a.code_, a.template_, a.protocol_, a.type_, a.icon_, a.init_login_url, a.authorization_type, a.is_enabled, a.remark_, COALESCE(array_agg(DISTINCT aga.group_id) FILTER (WHERE aga.group_id IS NOT NULL), '{{}}'::text[]) AS group_ids, (a.authorization_type = 'all_access' OR EXISTS (SELECT 1 FROM brainid_app_access_policy p WHERE p.app_id = a.id_ AND p.is_enabled = TRUE AND (p.is_deleted IS NULL OR p.is_deleted = FALSE) AND p.subject_type IN ('USER', 'USER_GROUP', 'ORGANIZATION', 'POSITION') AND (p.subject_id = ANY($2::text[]) OR (p.subject_type = 'USER' AND p.subject_id = $1)))) AS authorized, COALESCE((SELECT COUNT(*)::bigint FROM brainid_audit au WHERE au.actor_id = $1 AND au.event_type = 'brainid:event:app:sso' AND au.event_status = 'success' AND (au.is_deleted IS NULL OR au.is_deleted = FALSE) AND au.target_ IS NOT NULL AND au.target_::jsonb @> jsonb_build_array(jsonb_build_object('id', a.id_, 'type', 'application'))), 0)::bigint AS login_count, req.id_ AS request_id, req.status_ AS request_status, req.reason_ AS request_reason, req.review_remark_ AS review_remark, req.reviewed_time AS reviewed_time FROM brainid_app a LEFT JOIN brainid_app_group_association aga ON aga.app_id = a.id_ AND (aga.is_deleted IS NULL OR aga.is_deleted = FALSE) LEFT JOIN LATERAL (SELECT id_, status_, reason_, review_remark_, reviewed_time FROM brainid_app_access_request r WHERE r.app_id = a.id_ AND r.user_id = $1 AND (r.is_deleted IS NULL OR r.is_deleted = FALSE) ORDER BY r.create_time DESC, r.id_ DESC LIMIT 1) req ON TRUE WHERE {CATALOG_VISIBILITY} GROUP BY a.id_, req.id_, req.status_, req.reason_, req.review_remark_, req.reviewed_time ORDER BY a.name_ NULLS LAST, a.id_"
        );
        let rows = sqlx::query(&sql)
            .bind(user_id)
            .bind(subject_ids.to_vec())
            .bind(format!("{FIRST_PARTY_APP_ID_PREFIX}%"))
            .fetch_all(&self.pool)
            .await?;
        rows.iter()
            .map(Self::catalog_app_from_row)
            .collect::<Result<Vec<_>, _>>()
            .map_err(ApiError::from)
    }

    async fn group_list(
        &self,
        subject_ids: &[String],
        query: AppGroupQueryParam,
    ) -> Result<Vec<AppGroupRow>, ApiError> {
        let mut builder = QueryBuilder::<Postgres>::new(
            "SELECT g.id_, g.name_, g.code_, g.type_, g.create_time, g.remark_, COALESCE(ass.app_count, 0) AS app_count FROM brainid_app_group g LEFT JOIN (SELECT aga.group_id AS group_id, COUNT(DISTINCT aga.app_id) AS app_count FROM brainid_app_group_association aga INNER JOIN brainid_app app ON app.id_ = aga.app_id AND app.is_enabled = TRUE AND (app.is_deleted IS NULL OR app.is_deleted = FALSE) AND app.id_ NOT LIKE ",
        );
        builder.push_bind(format!("{FIRST_PARTY_APP_ID_PREFIX}%"));
        builder.push(
            " WHERE (aga.is_deleted IS NULL OR aga.is_deleted = FALSE) AND (app.authorization_type IN ('all_access', 'approval') OR EXISTS (SELECT 1 FROM brainid_app_access_policy p WHERE p.app_id = app.id_ AND p.is_enabled = TRUE AND (p.is_deleted IS NULL OR p.is_deleted = FALSE) AND p.subject_type IN ('USER', 'USER_GROUP', 'ORGANIZATION', 'POSITION') AND p.subject_id = ANY(",
        );
        builder.push_bind(subject_ids.to_vec());
        builder.push("::text[])))");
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
