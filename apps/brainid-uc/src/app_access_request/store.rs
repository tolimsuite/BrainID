use async_trait::async_trait;
use brainid_communal::enums::app::{
    AppAccessRequestStatus, AppProtocol, AppType, AuthorizationType,
};
use brainid_support::constant::FIRST_PARTY_APP_ID_PREFIX;
use brainid_support::repository::page::{Page, PageModel, Pagination};
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Postgres, QueryBuilder, Row};

use crate::error::ApiError;

use super::model::{
    AccessRequestOwnership, AppAccessRequestResult, NewAppAccessRequest, RequestableApp,
};
use super::service::{AppAccessRequestStore, access_request_error};

const REQUEST_RESULT_COLUMNS: &str = "SELECT r.id_, r.app_id, a.name_ AS app_name, a.icon_ AS app_icon, a.template_ AS app_template, a.protocol_ AS app_protocol, a.type_ AS app_type, a.code_ AS app_code, r.user_id, u.username_, u.full_name, u.avatar_, r.reason_, r.status_, r.review_remark_, r.reviewer_id, r.reviewer_name, r.reviewed_time, r.create_time, r.update_time FROM brainid_app_access_request r LEFT JOIN brainid_app a ON a.id_ = r.app_id LEFT JOIN brainid_user u ON u.id_ = r.user_id";

pub struct PostgresAppAccessRequestStore {
    pool: PgPool,
}

impl PostgresAppAccessRequestStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    fn request_result_from_row(row: &PgRow) -> Result<AppAccessRequestResult, sqlx::Error> {
        let app_protocol: Option<String> = row.try_get("app_protocol")?;
        let app_type: Option<String> = row.try_get("app_type")?;
        let status: Option<String> = row.try_get("status_")?;
        Ok(AppAccessRequestResult {
            id: row.try_get("id_")?,
            app_id: row.try_get("app_id")?,
            app_name: row.try_get("app_name")?,
            app_icon: row.try_get("app_icon")?,
            app_template: row.try_get("app_template")?,
            app_protocol: app_protocol.as_deref().and_then(AppProtocol::from_code),
            app_type: app_type.as_deref().and_then(|value| {
                AppType::from_code(&value.to_ascii_lowercase())
                    .or_else(|| AppType::from_name(value))
            }),
            app_code: row.try_get("app_code")?,
            user_id: row.try_get("user_id")?,
            username: row.try_get("username_")?,
            full_name: row.try_get("full_name")?,
            avatar: row.try_get("avatar_")?,
            reason: row.try_get("reason_")?,
            status: status
                .as_deref()
                .and_then(AppAccessRequestStatus::from_code),
            review_remark: row.try_get("review_remark_")?,
            reviewer_id: row.try_get("reviewer_id")?,
            reviewer_name: row.try_get("reviewer_name")?,
            reviewed_time: row.try_get("reviewed_time")?,
            create_time: row.try_get("create_time")?,
            update_time: row.try_get("update_time")?,
        })
    }

    fn total_pages(total: i64, page_size: i32) -> i32 {
        if page_size <= 0 {
            0
        } else {
            i32::try_from((total + i64::from(page_size) - 1) / i64::from(page_size))
                .unwrap_or(i32::MAX)
        }
    }
}

#[async_trait]
impl AppAccessRequestStore for PostgresAppAccessRequestStore {
    async fn find_requestable_app(&self, app_id: &str) -> Result<Option<RequestableApp>, ApiError> {
        let row = sqlx::query(
            "SELECT authorization_type FROM brainid_app WHERE id_ = $1 AND is_enabled = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE) AND id_ NOT LIKE $2 LIMIT 1",
        )
        .bind(app_id)
        .bind(format!("{FIRST_PARTY_APP_ID_PREFIX}%"))
        .fetch_optional(&self.pool)
        .await?;
        let Some(row) = row else {
            return Ok(None);
        };
        let authorization_type: Option<String> = row.try_get("authorization_type")?;
        Ok(Some(RequestableApp {
            authorization_type: authorization_type
                .as_deref()
                .and_then(AuthorizationType::from_code),
        }))
    }

    async fn user_has_access(
        &self,
        user_id: &str,
        app_id: &str,
        subject_ids: &[String],
    ) -> Result<bool, ApiError> {
        let has_access: bool = sqlx::query_scalar(
            "SELECT EXISTS (SELECT 1 FROM brainid_app a WHERE a.id_ = $2 AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) AND (a.authorization_type = 'all_access' OR EXISTS (SELECT 1 FROM brainid_app_access_policy p WHERE p.app_id = a.id_ AND p.is_enabled = TRUE AND (p.is_deleted IS NULL OR p.is_deleted = FALSE) AND p.subject_type IN ('USER', 'USER_GROUP', 'ORGANIZATION', 'POSITION') AND (p.subject_id = ANY($3::text[]) OR (p.subject_type = 'USER' AND p.subject_id = $1)))))",
        )
        .bind(user_id)
        .bind(app_id)
        .bind(subject_ids.to_vec())
        .fetch_one(&self.pool)
        .await?;
        Ok(has_access)
    }

    async fn has_pending_request(&self, app_id: &str, user_id: &str) -> Result<bool, ApiError> {
        let pending: bool = sqlx::query_scalar(
            "SELECT EXISTS (SELECT 1 FROM brainid_app_access_request WHERE app_id = $1 AND user_id = $2 AND status_ = 'PENDING' AND (is_deleted IS NULL OR is_deleted = FALSE))",
        )
        .bind(app_id)
        .bind(user_id)
        .fetch_one(&self.pool)
        .await?;
        Ok(pending)
    }

    async fn insert_request(
        &self,
        request: NewAppAccessRequest,
    ) -> Result<AppAccessRequestResult, ApiError> {
        let mut tx = self.pool.begin().await?;
        sqlx::query(
            "INSERT INTO brainid_app_access_request (id_, app_id, user_id, status_, reason_, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, CURRENT_TIMESTAMP, $7, CURRENT_TIMESTAMP, FALSE)",
        )
        .bind(&request.id)
        .bind(&request.app_id)
        .bind(&request.user_id)
        .bind(request.status.code_str())
        .bind(request.reason.as_deref())
        .bind(&request.create_by)
        .bind(&request.update_by)
        .execute(&mut *tx)
        .await
        .map_err(|error| {
            if error
                .as_database_error()
                .and_then(|database| database.code())
                .as_deref()
                == Some("23505")
            {
                ApiError::from(access_request_error(
                    "error.uc.app_access_request.pending_exists",
                ))
            } else {
                ApiError::from(error)
            }
        })?;
        let sql = format!(
            "{REQUEST_RESULT_COLUMNS} WHERE r.id_ = $1 AND (r.is_deleted IS NULL OR r.is_deleted = FALSE)"
        );
        let row = sqlx::query(&sql)
            .bind(&request.id)
            .fetch_one(&mut *tx)
            .await?;
        let result = Self::request_result_from_row(&row)?;
        tx.commit().await?;
        Ok(result)
    }

    async fn find_request_ownership(
        &self,
        id: &str,
    ) -> Result<Option<AccessRequestOwnership>, ApiError> {
        let row = sqlx::query(
            "SELECT user_id, status_ FROM brainid_app_access_request WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .bind(id)
        .fetch_optional(&self.pool)
        .await?;
        let Some(row) = row else {
            return Ok(None);
        };
        let status: Option<String> = row.try_get("status_")?;
        Ok(Some(AccessRequestOwnership {
            user_id: row.try_get("user_id")?,
            status: status
                .as_deref()
                .and_then(AppAccessRequestStatus::from_code),
        }))
    }

    async fn cancel_request(&self, id: &str, actor: &str) -> Result<(), ApiError> {
        let updated = sqlx::query(
            "UPDATE brainid_app_access_request SET status_ = 'CANCELLED', update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND status_ = 'PENDING' AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(id)
        .bind(actor)
        .execute(&self.pool)
        .await?
        .rows_affected();
        if updated == 0 {
            return Err(access_request_error("error.uc.app_access_request.not_pending").into());
        }
        Ok(())
    }

    async fn list_my_requests(
        &self,
        user_id: &str,
        status: Option<AppAccessRequestStatus>,
        page: &PageModel,
    ) -> Result<Page<AppAccessRequestResult>, ApiError> {
        let mut list_builder = QueryBuilder::<Postgres>::new(REQUEST_RESULT_COLUMNS);
        list_builder
            .push(" WHERE (r.is_deleted IS NULL OR r.is_deleted = FALSE) AND r.user_id = ")
            .push_bind(user_id.to_string());
        if let Some(status) = status {
            list_builder
                .push(" AND r.status_ = ")
                .push_bind(status.code_str().to_string());
        }
        list_builder.push(" ORDER BY r.create_time DESC, r.id_ DESC LIMIT ");
        list_builder.push_bind(i64::from(page.page_size));
        list_builder.push(" OFFSET ");
        list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
        let rows = list_builder.build().fetch_all(&self.pool).await?;
        let mut items = Vec::with_capacity(rows.len());
        for row in &rows {
            items.push(Self::request_result_from_row(row)?);
        }
        let mut count_builder = QueryBuilder::<Postgres>::new(
            "SELECT COUNT(*) FROM brainid_app_access_request r WHERE (r.is_deleted IS NULL OR r.is_deleted = FALSE) AND r.user_id = ",
        );
        count_builder.push_bind(user_id.to_string());
        if let Some(status) = status {
            count_builder
                .push(" AND r.status_ = ")
                .push_bind(status.code_str().to_string());
        }
        let total: i64 = count_builder
            .build_query_scalar()
            .fetch_one(&self.pool)
            .await?;
        Ok(Page::new(
            items,
            Pagination::new(
                total,
                Self::total_pages(total, page.page_size),
                page.current,
            ),
        ))
    }
}
