use chrono::Utc;
use sqlx::{PgConnection, PgPool, Row};

use crate::user_group::GROUP_TYPE_DYNAMIC;
use crate::user_group::error::DynamicGroupError;
use crate::user_group::references::collect_references;
use crate::user_group::rule::parse_rule;
use crate::user_group::service::refresh_group;
use crate::user_group::time::utc_to_shanghai_naive;

pub const REFRESH_STATUS_IDLE: &str = "idle";
pub const REFRESH_STATUS_PENDING: &str = "pending";
pub const REFRESH_STATUS_RUNNING: &str = "running";
pub const REFRESH_STATUS_SUCCESS: &str = "success";
pub const REFRESH_STATUS_FAILED: &str = "failed";

const STALE_RUNNING_AFTER_MINUTES: i64 = 10;
const REFRESH_ERROR_MAX_CHARS: usize = 500;

const REQUEST_ONE_SQL: &str = "UPDATE brainid_user_group SET refresh_generation = refresh_generation + 1, refresh_status = CASE WHEN refresh_status = 'running' THEN 'running' ELSE 'pending' END WHERE id_ = $1 AND group_type = 'dynamic' AND is_enabled = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE)";

const REQUEST_ALL_SQL: &str = "UPDATE brainid_user_group SET refresh_generation = refresh_generation + 1, refresh_status = CASE WHEN refresh_status = 'running' THEN 'running' ELSE 'pending' END WHERE group_type = 'dynamic' AND is_enabled = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE)";

const CLAIM_SQL: &str = "WITH candidate AS (SELECT id_ FROM brainid_user_group WHERE group_type = $1 AND is_enabled = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE) AND (refresh_status = 'pending' OR (refresh_status = 'running' AND (refresh_started_time IS NULL OR refresh_started_time < $2))) ORDER BY id_ LIMIT 1 FOR UPDATE SKIP LOCKED) UPDATE brainid_user_group AS g SET refresh_status = 'running', refresh_started_time = $3 FROM candidate WHERE g.id_ = candidate.id_ RETURNING g.id_, g.refresh_generation";

const SUCCESS_SQL: &str = "UPDATE brainid_user_group SET refresh_status = CASE WHEN refresh_generation = $2 THEN 'success' ELSE 'pending' END, refresh_error = NULL, refresh_started_time = NULL WHERE id_ = $1 AND group_type = 'dynamic' AND is_enabled = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE)";

const FAILURE_SQL: &str = "UPDATE brainid_user_group SET refresh_status = CASE WHEN refresh_generation = $2 THEN 'failed' ELSE 'pending' END, refresh_error = CASE WHEN refresh_generation = $2 THEN $3 ELSE NULL END, refresh_started_time = NULL WHERE id_ = $1 AND group_type = 'dynamic' AND is_enabled = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE)";

struct ClaimedRefresh {
    group_id: String,
    generation: i64,
}

pub async fn request_group_refresh(pool: &PgPool, group_id: &str) -> Result<(), DynamicGroupError> {
    let mut connection = pool.acquire().await?;
    request_group_refresh_in_transaction(&mut connection, group_id).await
}

pub async fn request_group_refresh_in_transaction(
    conn: &mut PgConnection,
    group_id: &str,
) -> Result<(), DynamicGroupError> {
    sqlx::query(REQUEST_ONE_SQL)
        .bind(group_id)
        .execute(&mut *conn)
        .await?;
    Ok(())
}

pub async fn request_refresh_all(pool: &PgPool) -> Result<(), DynamicGroupError> {
    sqlx::query(REQUEST_ALL_SQL).execute(pool).await?;
    Ok(())
}

pub async fn request_refresh_all_in_transaction(
    conn: &mut PgConnection,
) -> Result<(), DynamicGroupError> {
    sqlx::query(REQUEST_ALL_SQL).execute(&mut *conn).await?;
    Ok(())
}

pub async fn process_pending_refresh(pool: &PgPool) -> Result<bool, DynamicGroupError> {
    let Some(claim) = claim_pending_refresh(pool).await? else {
        return Ok(false);
    };
    match refresh_group(pool, &claim.group_id).await {
        Ok(_) => {
            sqlx::query(SUCCESS_SQL)
                .bind(&claim.group_id)
                .bind(claim.generation)
                .execute(pool)
                .await?;
            request_dependent_groups(pool, &claim.group_id).await?;
        }
        Err(error) => {
            let message: String = error
                .to_string()
                .chars()
                .take(REFRESH_ERROR_MAX_CHARS)
                .collect();
            sqlx::query(FAILURE_SQL)
                .bind(&claim.group_id)
                .bind(claim.generation)
                .bind(&message)
                .execute(pool)
                .await?;
        }
    }
    Ok(true)
}

async fn request_dependent_groups(
    pool: &PgPool,
    refreshed_group_id: &str,
) -> Result<(), DynamicGroupError> {
    let rows = sqlx::query(
        "SELECT id_, filter_rule FROM brainid_user_group WHERE group_type = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) AND id_ <> $2",
    )
    .bind(GROUP_TYPE_DYNAMIC)
    .bind(refreshed_group_id)
    .fetch_all(pool)
    .await?;
    let mut dependents = Vec::new();
    for row in &rows {
        let id: String = row.try_get("id_")?;
        let filter_rule: Option<String> = row.try_get("filter_rule")?;
        let Some(filter_rule) = filter_rule else {
            continue;
        };
        let Ok(rule) = parse_rule(&filter_rule) else {
            continue;
        };
        if collect_references(&rule).contains(refreshed_group_id) {
            dependents.push(id);
        }
    }
    for dependent in dependents {
        request_group_refresh(pool, &dependent).await?;
    }
    Ok(())
}

async fn claim_pending_refresh(pool: &PgPool) -> Result<Option<ClaimedRefresh>, sqlx::Error> {
    let now = utc_to_shanghai_naive(Utc::now());
    let stale_before = now - chrono::Duration::minutes(STALE_RUNNING_AFTER_MINUTES);
    let mut tx = pool.begin().await?;
    let row = sqlx::query(CLAIM_SQL)
        .bind(GROUP_TYPE_DYNAMIC)
        .bind(stale_before)
        .bind(now)
        .fetch_optional(&mut *tx)
        .await?;
    tx.commit().await?;
    let Some(row) = row else {
        return Ok(None);
    };
    Ok(Some(ClaimedRefresh {
        group_id: row.try_get("id_")?,
        generation: row.try_get("refresh_generation")?,
    }))
}
