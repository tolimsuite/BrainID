use std::collections::HashSet;

use brainid_support::i18n::Messages;
use sqlx::{PgConnection, PgPool, Row};
use uuid::Uuid;

use crate::error::CoreError;
use crate::security::session_termination::{
    SessionRevokedNotifier, hash_session_id, notify_session_revoked,
};

pub const AUTH_SESSION_NAMESPACE: &str = "brainid:auth:session";

pub const LOGOUT_NOTIFICATION_PENDING: &str = "pending";
pub const LOGOUT_NOTIFICATION_DELIVERED: &str = "delivered";
pub const LOGOUT_NOTIFICATION_FAILED: &str = "failed";
pub const LOGOUT_NOTIFICATION_MAX_ATTEMPTS: i32 = 5;
pub const LOGOUT_NOTIFICATION_MAX_ERROR_CHARS: usize = 500;
const LOGOUT_NOTIFICATION_RETRY_DELAYS_SECONDS: [i64; 4] = [5, 30, 120, 600];

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ClaimedLogoutNotification {
    pub id: String,
    pub jti: String,
    pub app_id: String,
    pub app_code: String,
    pub client_id: Option<String>,
    pub logout_notification_url: Option<String>,
    pub session_hash: String,
    pub user_id: String,
    /// Protocol recorded with the session application row (oidc, saml, cas, jwt, form).
    pub protocol: Option<String>,
    pub attempts: i32,
}

pub async fn register_session_application(
    pool: &PgPool,
    session_hash: &str,
    app_id: &str,
    user_id: &str,
    protocol: &str,
) -> Result<(), sqlx::Error> {
    sqlx::query(
        "INSERT INTO brainid_session_application (id_, session_hash, app_id, user_id, protocol, create_time, update_time) VALUES ($1, $2, $3, $4, $5, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) ON CONFLICT (session_hash, app_id) DO UPDATE SET user_id = EXCLUDED.user_id, protocol = EXCLUDED.protocol, update_time = CURRENT_TIMESTAMP",
    )
    .bind(Uuid::new_v4().to_string())
    .bind(session_hash)
    .bind(app_id)
    .bind(user_id)
    .bind(protocol)
    .execute(pool)
    .await?;
    Ok(())
}

pub async fn enqueue_logout_notifications(
    pool: &PgPool,
    raw_session_id: &str,
) -> Result<usize, sqlx::Error> {
    let session_hash = hash_session_id(raw_session_id);
    enqueue_logout_notifications_by_hash(pool, &session_hash).await
}

pub async fn enqueue_logout_notifications_by_hash(
    pool: &PgPool,
    session_hash: &str,
) -> Result<usize, sqlx::Error> {
    let applications = sqlx::query(
        "SELECT sa.app_id, sa.user_id FROM brainid_session_application sa INNER JOIN brainid_app a ON a.id_ = sa.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE sa.session_hash = $1 AND a.logout_notification_url IS NOT NULL AND btrim(a.logout_notification_url) <> ''",
    )
    .bind(session_hash)
    .fetch_all(pool)
    .await?;
    let mut queued = 0usize;
    for application in applications {
        let app_id: String = application.try_get("app_id")?;
        let user_id: String = application.try_get("user_id")?;
        let result = sqlx::query(
            "INSERT INTO brainid_logout_notification (id_, jti, app_id, session_hash, user_id, status, attempts, next_attempt_time, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) ON CONFLICT (session_hash, app_id) DO NOTHING",
        )
        .bind(Uuid::new_v4().to_string())
        .bind(Uuid::new_v4().to_string())
        .bind(&app_id)
        .bind(session_hash)
        .bind(&user_id)
        .bind(LOGOUT_NOTIFICATION_PENDING)
        .execute(pool)
        .await?;
        queued += result.rows_affected() as usize;
    }
    Ok(queued)
}

pub async fn migrate_session_applications(
    pool: &PgPool,
    old_session_hash: &str,
    new_session_hash: &str,
) -> Result<usize, sqlx::Error> {
    if old_session_hash == new_session_hash {
        return Ok(0);
    }
    let mut transaction = pool.begin().await?;
    sqlx::query(
        "UPDATE brainid_session_application target SET protocol = COALESCE(target.protocol, source.protocol), create_time = LEAST(target.create_time, source.create_time), update_time = GREATEST(target.update_time, source.update_time) FROM brainid_session_application source WHERE target.session_hash = $2 AND source.session_hash = $1 AND source.app_id = target.app_id",
    )
    .bind(old_session_hash)
    .bind(new_session_hash)
    .execute(&mut *transaction)
    .await?;
    let removed = sqlx::query(
        "DELETE FROM brainid_session_application source USING brainid_session_application target WHERE source.session_hash = $1 AND target.session_hash = $2 AND source.app_id = target.app_id",
    )
    .bind(old_session_hash)
    .bind(new_session_hash)
    .execute(&mut *transaction)
    .await?;
    let moved = sqlx::query(
        "UPDATE brainid_session_application SET session_hash = $2 WHERE session_hash = $1",
    )
    .bind(old_session_hash)
    .bind(new_session_hash)
    .execute(&mut *transaction)
    .await?;
    transaction.commit().await?;
    Ok(removed.rows_affected() as usize + moved.rows_affected() as usize)
}

pub async fn terminate_central_session(
    pool: &PgPool,
    redis: &redis::aio::ConnectionManager,
    username: &str,
    session_hash: &str,
    notifier: Option<&dyn SessionRevokedNotifier>,
) -> Result<usize, CoreError> {
    let tokens = brainid_bd_token::session::SessionStore::from_redis(redis.clone());
    let token_sessions: HashSet<String> = tokens
        .active_sessions_for_username(username)
        .await
        .map_err(CoreError::dependency)?
        .into_iter()
        .map(|(session_id, _)| session_id)
        .collect();
    let mut matched = 0usize;
    for session_id in token_sessions {
        if hash_session_id(&session_id) != session_hash {
            continue;
        }
        tokens
            .delete_session(&session_id)
            .await
            .map_err(CoreError::dependency)?;
        notify_session_revoked(notifier, &session_id);
        matched += 1;
        if let Err(error) = enqueue_logout_notifications(pool, &session_id).await {
            tracing::error!(
                %error,
                "{}",
                Messages::get0("log.core.logout_notification.enqueue_failed")
            );
        }
    }
    Ok(matched)
}

pub async fn terminate_all_sessions_for_username(
    pool: &PgPool,
    redis: &redis::aio::ConnectionManager,
    username: &str,
    notifier: Option<&dyn SessionRevokedNotifier>,
) -> Result<usize, CoreError> {
    if username.trim().is_empty() {
        return Ok(0);
    }
    let tokens = brainid_bd_token::session::SessionStore::from_redis(redis.clone());
    let token_sessions: HashSet<String> = tokens
        .active_sessions_for_username(username)
        .await
        .map_err(CoreError::dependency)?
        .into_iter()
        .map(|(session_id, _)| session_id)
        .collect();
    let mut revoked = 0usize;
    for session_id in token_sessions {
        tokens
            .delete_session(&session_id)
            .await
            .map_err(CoreError::dependency)?;
        notify_session_revoked(notifier, &session_id);
        revoked += 1;
        if let Err(error) = enqueue_logout_notifications(pool, &session_id).await {
            tracing::error!(
                %error,
                "{}",
                Messages::get0("log.core.logout_notification.enqueue_failed")
            );
        }
    }
    Ok(revoked)
}

pub async fn claim_due_logout_notification(
    connection: &mut PgConnection,
) -> Result<Option<ClaimedLogoutNotification>, sqlx::Error> {
    let row = sqlx::query(
        "SELECT d.id_, d.jti, d.app_id, d.session_hash, d.user_id, d.attempts, a.client_id, a.code_ AS app_code, a.logout_notification_url, sa.protocol AS protocol FROM brainid_logout_notification d LEFT JOIN brainid_app a ON a.id_ = d.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) LEFT JOIN brainid_session_application sa ON sa.session_hash = d.session_hash AND sa.app_id = d.app_id WHERE d.status = $1 AND d.next_attempt_time <= CURRENT_TIMESTAMP ORDER BY d.next_attempt_time, d.id_ LIMIT 1 FOR UPDATE OF d SKIP LOCKED",
    )
    .bind(LOGOUT_NOTIFICATION_PENDING)
    .fetch_optional(&mut *connection)
    .await?;
    row.map(|row| {
        Ok(ClaimedLogoutNotification {
            id: row.try_get("id_")?,
            jti: row.try_get("jti")?,
            app_id: row.try_get("app_id")?,
            app_code: row
                .try_get::<Option<String>, _>("app_code")?
                .unwrap_or_default(),
            client_id: row.try_get("client_id")?,
            logout_notification_url: row.try_get("logout_notification_url")?,
            session_hash: row.try_get("session_hash")?,
            user_id: row.try_get("user_id")?,
            protocol: row.try_get("protocol")?,
            attempts: row.try_get("attempts")?,
        })
    })
    .transpose()
}

pub async fn mark_logout_notification_delivered(
    connection: &mut PgConnection,
    id: &str,
) -> Result<(), sqlx::Error> {
    sqlx::query(
        "UPDATE brainid_logout_notification SET status = $2, delivered_time = CURRENT_TIMESTAMP, last_attempt_time = CURRENT_TIMESTAMP, last_error = NULL, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
    )
    .bind(id)
    .bind(LOGOUT_NOTIFICATION_DELIVERED)
    .execute(&mut *connection)
    .await?;
    Ok(())
}

pub async fn mark_logout_notification_retry(
    connection: &mut PgConnection,
    id: &str,
    attempts: i32,
    delay_seconds: i64,
    last_error: &str,
) -> Result<(), sqlx::Error> {
    sqlx::query(
        "UPDATE brainid_logout_notification SET status = $2, attempts = $3, last_attempt_time = CURRENT_TIMESTAMP, last_error = $4, next_attempt_time = CURRENT_TIMESTAMP + ($5::bigint * INTERVAL '1 second'), update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
    )
    .bind(id)
    .bind(LOGOUT_NOTIFICATION_PENDING)
    .bind(attempts)
    .bind(truncate_logout_notification_error(last_error))
    .bind(delay_seconds)
    .execute(&mut *connection)
    .await?;
    Ok(())
}

pub async fn mark_logout_notification_failed(
    connection: &mut PgConnection,
    id: &str,
    attempts: i32,
    last_error: &str,
) -> Result<(), sqlx::Error> {
    sqlx::query(
        "UPDATE brainid_logout_notification SET status = $2, attempts = $3, last_attempt_time = CURRENT_TIMESTAMP, last_error = $4, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
    )
    .bind(id)
    .bind(LOGOUT_NOTIFICATION_FAILED)
    .bind(attempts)
    .bind(truncate_logout_notification_error(last_error))
    .execute(&mut *connection)
    .await?;
    Ok(())
}

pub fn logout_notification_retry_delay_seconds(attempts: i32) -> Option<i64> {
    let index = attempts.checked_sub(1)?;
    LOGOUT_NOTIFICATION_RETRY_DELAYS_SECONDS
        .get(usize::try_from(index).ok()?)
        .copied()
}

pub fn truncate_logout_notification_error(error: &str) -> String {
    error
        .chars()
        .take(LOGOUT_NOTIFICATION_MAX_ERROR_CHARS)
        .collect()
}

#[cfg(test)]
mod tests {
    use sqlx::postgres::{PgConnectOptions, PgPoolOptions};

    use super::*;

    async fn test_environment() -> Option<(PgPool, PgPool, String)> {
        let url = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())?;
        let options: PgConnectOptions = url.parse().expect("valid test database URL");
        let admin = PgPoolOptions::new()
            .max_connections(1)
            .connect_with(options.clone())
            .await
            .expect("connect to test database");
        let schema = format!(
            "brainid_logout_notification_test_{}",
            Uuid::new_v4().simple()
        );
        sqlx::query(&format!("CREATE SCHEMA \"{schema}\""))
            .execute(&admin)
            .await
            .expect("create test schema");
        let pool = PgPoolOptions::new()
            .max_connections(4)
            .connect_with(options.options([("search_path", format!("{schema},public"))]))
            .await
            .expect("connect to test schema");
        crate::migrations::migrate(&pool)
            .await
            .expect("apply migrations");
        Some((admin, pool, schema))
    }

    async fn drop_schema(admin: &PgPool, schema: &str) {
        sqlx::query(&format!("DROP SCHEMA IF EXISTS \"{schema}\" CASCADE"))
            .execute(admin)
            .await
            .expect("drop test schema");
    }

    async fn seed_app(
        pool: &PgPool,
        id: &str,
        logout_notification_url: Option<&str>,
        deleted: bool,
    ) {
        sqlx::query(
            "INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, is_enabled, create_by, update_by, is_deleted, logout_notification_url) VALUES ($1, $2, $3, $4, 'secret', TRUE, 'test', 'test', $5, $6)",
        )
        .bind(id)
        .bind(format!("name-{id}"))
        .bind(format!("code-{id}"))
        .bind(format!("client-{id}"))
        .bind(deleted)
        .bind(logout_notification_url)
        .execute(pool)
        .await
        .expect("seed app");
    }

    #[test]
    fn retry_delays_cover_four_retries_and_then_fail() {
        assert_eq!(logout_notification_retry_delay_seconds(1), Some(5));
        assert_eq!(logout_notification_retry_delay_seconds(2), Some(30));
        assert_eq!(logout_notification_retry_delay_seconds(3), Some(120));
        assert_eq!(logout_notification_retry_delay_seconds(4), Some(600));
        assert_eq!(logout_notification_retry_delay_seconds(5), None);
        assert_eq!(logout_notification_retry_delay_seconds(0), None);
    }

    #[test]
    fn error_text_is_truncated_by_characters() {
        let long = "错".repeat(LOGOUT_NOTIFICATION_MAX_ERROR_CHARS + 20);
        let truncated = truncate_logout_notification_error(&long);
        assert_eq!(
            truncated.chars().count(),
            LOGOUT_NOTIFICATION_MAX_ERROR_CHARS
        );
    }

    #[tokio::test]
    async fn register_session_application_upserts_by_session_and_app() {
        let Some((admin, pool, schema)) = test_environment().await else {
            return;
        };
        register_session_application(&pool, "hash-1", "app-1", "user-1", "oidc")
            .await
            .unwrap();
        register_session_application(&pool, "hash-1", "app-1", "user-2", "saml")
            .await
            .unwrap();
        register_session_application(&pool, "hash-1", "app-2", "user-1", "oidc")
            .await
            .unwrap();
        let rows: Vec<(String, String, String)> = sqlx::query_as(
            "SELECT app_id, user_id, protocol FROM brainid_session_application WHERE session_hash = $1 ORDER BY app_id",
        )
        .bind("hash-1")
        .fetch_all(&pool)
        .await
        .unwrap();
        assert_eq!(
            rows,
            vec![
                (
                    "app-1".to_string(),
                    "user-2".to_string(),
                    "saml".to_string()
                ),
                (
                    "app-2".to_string(),
                    "user-1".to_string(),
                    "oidc".to_string()
                ),
            ]
        );
        drop_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn enqueue_is_idempotent_and_only_targets_apps_with_a_notification_url() {
        let Some((admin, pool, schema)) = test_environment().await else {
            return;
        };
        seed_app(
            &pool,
            "app-notifiable",
            Some("https://app.example.com/logout"),
            false,
        )
        .await;
        seed_app(&pool, "app-no-url", None, false).await;
        seed_app(&pool, "app-blank-url", Some("  "), false).await;
        seed_app(
            &pool,
            "app-deleted",
            Some("https://deleted.example.com/logout"),
            true,
        )
        .await;
        for app_id in [
            "app-notifiable",
            "app-no-url",
            "app-blank-url",
            "app-deleted",
        ] {
            register_session_application(
                &pool,
                &hash_session_id("raw-session"),
                app_id,
                "user-1",
                "oidc",
            )
            .await
            .unwrap();
        }
        assert_eq!(
            enqueue_logout_notifications(&pool, "raw-session")
                .await
                .unwrap(),
            1
        );
        assert_eq!(
            enqueue_logout_notifications(&pool, "raw-session")
                .await
                .unwrap(),
            0
        );
        let row: (String, String, String, String, String, i32) = sqlx::query_as(
            "SELECT app_id, session_hash, user_id, status, jti, attempts FROM brainid_logout_notification",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(row.0, "app-notifiable");
        assert_eq!(row.1, hash_session_id("raw-session"));
        assert_eq!(row.2, "user-1");
        assert_eq!(row.3, LOGOUT_NOTIFICATION_PENDING);
        assert!(Uuid::parse_str(&row.4).is_ok());
        assert_eq!(row.5, 0);
        drop_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn claim_retry_and_delivery_update_the_outbox_row() {
        let Some((admin, pool, schema)) = test_environment().await else {
            return;
        };
        seed_app(
            &pool,
            "app-1",
            Some("https://app.example.com/logout"),
            false,
        )
        .await;
        register_session_application(
            &pool,
            &hash_session_id("raw-session"),
            "app-1",
            "user-1",
            "oidc",
        )
        .await
        .unwrap();
        enqueue_logout_notifications(&pool, "raw-session")
            .await
            .unwrap();

        let mut tx = pool.begin().await.unwrap();
        let claimed = claim_due_logout_notification(&mut tx)
            .await
            .unwrap()
            .expect("due notification");
        assert_eq!(claimed.app_id, "app-1");
        assert_eq!(claimed.client_id.as_deref(), Some("client-app-1"));
        assert_eq!(
            claimed.logout_notification_url.as_deref(),
            Some("https://app.example.com/logout")
        );
        assert_eq!(claimed.protocol.as_deref(), Some("oidc"));
        mark_logout_notification_retry(&mut tx, &claimed.id, 1, 5, "temporary failure")
            .await
            .unwrap();
        tx.commit().await.unwrap();

        let mut tx = pool.begin().await.unwrap();
        assert!(
            claim_due_logout_notification(&mut tx)
                .await
                .unwrap()
                .is_none()
        );
        tx.commit().await.unwrap();
        sqlx::query("UPDATE brainid_logout_notification SET next_attempt_time = CURRENT_TIMESTAMP - INTERVAL '1 second'")
            .execute(&pool)
            .await
            .unwrap();

        let mut tx = pool.begin().await.unwrap();
        let claimed = claim_due_logout_notification(&mut tx)
            .await
            .unwrap()
            .expect("retryable notification");
        assert_eq!(claimed.attempts, 1);
        mark_logout_notification_delivered(&mut tx, &claimed.id)
            .await
            .unwrap();
        tx.commit().await.unwrap();

        let row: (String, i32, Option<String>, bool, bool) = sqlx::query_as(
            "SELECT status, attempts, last_error, delivered_time IS NOT NULL, last_attempt_time IS NOT NULL FROM brainid_logout_notification",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(row.0, LOGOUT_NOTIFICATION_DELIVERED);
        assert_eq!(row.1, 1);
        assert_eq!(row.2, None);
        assert!(row.3);
        assert!(row.4);
        drop_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn failed_notification_records_attempts_and_last_error() {
        let Some((admin, pool, schema)) = test_environment().await else {
            return;
        };
        seed_app(
            &pool,
            "app-1",
            Some("https://app.example.com/logout"),
            false,
        )
        .await;
        register_session_application(&pool, "hash-1", "app-1", "user-1", "oidc")
            .await
            .unwrap();
        enqueue_logout_notifications_by_hash(&pool, "hash-1")
            .await
            .unwrap();
        let mut tx = pool.begin().await.unwrap();
        let claimed = claim_due_logout_notification(&mut tx)
            .await
            .unwrap()
            .expect("due notification");
        mark_logout_notification_failed(&mut tx, &claimed.id, 5, "final failure")
            .await
            .unwrap();
        tx.commit().await.unwrap();
        let row: (String, i32, Option<String>) =
            sqlx::query_as("SELECT status, attempts, last_error FROM brainid_logout_notification")
                .fetch_one(&pool)
                .await
                .unwrap();
        assert_eq!(
            row,
            (
                LOGOUT_NOTIFICATION_FAILED.to_string(),
                5,
                Some("final failure".to_string())
            )
        );
        drop_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn terminate_central_session_revokes_matching_bd_token_session() {
        let Some((admin, pool, schema)) = test_environment().await else {
            return;
        };
        let Ok(redis_url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            drop_schema(&admin, &schema).await;
            return;
        };
        let client = redis::Client::open(redis_url).expect("valid redis url");
        let redis = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection manager");
        let username = format!("logout-token-user-{}", Uuid::new_v4().simple());
        let login_id = Uuid::new_v4().to_string();
        sqlx::query(
            "INSERT INTO brainid_user (id_, username_, password_, data_origin, create_by, update_by) VALUES ($1, $2, 'x', 'test', 'test', 'test')",
        )
        .bind(&login_id)
        .bind(&username)
        .execute(&pool)
        .await
        .unwrap();
        let tokens = brainid_bd_token::session::SessionStore::from_redis(redis.clone());
        let session_id = Uuid::new_v4().to_string();
        let other_session_id = Uuid::new_v4().to_string();
        for target in [&session_id, &other_session_id] {
            tokens
                .establish_login(
                    target,
                    &login_id,
                    Some(serde_json::json!({ "username": username.clone() })),
                )
                .await
                .unwrap();
        }
        let session_hash = hash_session_id(&session_id);
        seed_app(
            &pool,
            "app-token",
            Some("https://app.example.com/logout"),
            false,
        )
        .await;
        register_session_application(&pool, &session_hash, "app-token", &login_id, "oidc")
            .await
            .unwrap();

        let matched = terminate_central_session(&pool, &redis, &username, &session_hash, None)
            .await
            .unwrap();
        assert_eq!(matched, 1);
        assert!(!tokens.is_logged_in(&session_id).await);
        assert!(tokens.is_logged_in(&other_session_id).await);
        let queued: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM brainid_logout_notification WHERE session_hash = $1",
        )
        .bind(&session_hash)
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(queued, 1);
        tokens.delete_session(&other_session_id).await.unwrap();
        drop_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn terminate_all_sessions_revokes_every_auth_and_client_session() {
        let Some((admin, pool, schema)) = test_environment().await else {
            return;
        };
        let Ok(redis_url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            drop_schema(&admin, &schema).await;
            return;
        };
        let client = redis::Client::open(redis_url).expect("valid redis url");
        let redis = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection manager");
        let username = format!("logout-all-user-{}", Uuid::new_v4().simple());
        let login_id = Uuid::new_v4().to_string();
        sqlx::query(
            "INSERT INTO brainid_user (id_, username_, password_, data_origin, create_by, update_by) VALUES ($1, $2, 'x', 'test', 'test', 'test')",
        )
        .bind(&login_id)
        .bind(&username)
        .execute(&pool)
        .await
        .unwrap();
        let auth_tokens = brainid_bd_token::session::SessionStore::from_redis(redis.clone());
        let auth_sessions = [Uuid::new_v4().to_string(), Uuid::new_v4().to_string()];
        for session_id in &auth_sessions {
            auth_tokens
                .establish_login(
                    session_id,
                    &login_id,
                    Some(serde_json::json!({ "username": username.clone() })),
                )
                .await
                .unwrap();
        }
        let client_tokens = brainid_bd_token::session::SessionStore::from_redis_for_login_type(
            redis.clone(),
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
        );
        let client_sessions = [Uuid::new_v4().to_string(), Uuid::new_v4().to_string()];
        for (session_id, service) in client_sessions.iter().zip(["uc", "mgt"]) {
            client_tokens
                .establish_login(
                    session_id,
                    &login_id,
                    Some(serde_json::json!({
                        "username": username.clone(),
                        "service": service
                    })),
                )
                .await
                .unwrap();
        }

        let revoked = terminate_all_sessions_for_username(&pool, &redis, &username, None)
            .await
            .unwrap();
        assert_eq!(revoked, 4);
        for session_id in &auth_sessions {
            assert!(!auth_tokens.is_logged_in(session_id).await);
        }
        for session_id in &client_sessions {
            assert!(!client_tokens.is_logged_in(session_id).await);
        }
        drop_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn migrate_session_applications_moves_old_rows_and_merges_duplicates() {
        let Some((admin, pool, schema)) = test_environment().await else {
            return;
        };
        for (hash, app, user, protocol) in [
            ("old-hash", "app-a", "user-1", "oidc"),
            ("old-hash", "app-b", "user-1", "saml"),
            ("new-hash", "app-b", "user-2", "oidc"),
            ("new-hash", "app-c", "user-3", "cas"),
            ("other-hash", "app-a", "user-4", "jwt"),
        ] {
            register_session_application(&pool, hash, app, user, protocol)
                .await
                .unwrap();
        }
        sqlx::query(
            "UPDATE brainid_session_application SET protocol = NULL WHERE session_hash = 'new-hash' AND app_id = 'app-b'",
        )
        .execute(&pool)
        .await
        .unwrap();

        assert_eq!(
            migrate_session_applications(&pool, "old-hash", "new-hash")
                .await
                .unwrap(),
            2
        );
        let old_count: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM brainid_session_application WHERE session_hash = 'old-hash'",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(old_count, 0);
        let rows: Vec<(String, String, Option<String>)> = sqlx::query_as(
            "SELECT app_id, user_id, protocol FROM brainid_session_application WHERE session_hash = 'new-hash' ORDER BY app_id",
        )
        .fetch_all(&pool)
        .await
        .unwrap();
        assert_eq!(
            rows,
            vec![
                (
                    "app-a".to_string(),
                    "user-1".to_string(),
                    Some("oidc".to_string())
                ),
                (
                    "app-b".to_string(),
                    "user-2".to_string(),
                    Some("saml".to_string())
                ),
                (
                    "app-c".to_string(),
                    "user-3".to_string(),
                    Some("cas".to_string())
                ),
            ]
        );
        let other: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM brainid_session_application WHERE session_hash = 'other-hash'",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(other, 1);
        assert_eq!(
            migrate_session_applications(&pool, "old-hash", "new-hash")
                .await
                .unwrap(),
            0
        );
        assert_eq!(
            migrate_session_applications(&pool, "new-hash", "new-hash")
                .await
                .unwrap(),
            0
        );
        drop_schema(&admin, &schema).await;
    }
}
