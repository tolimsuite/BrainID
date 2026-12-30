use std::sync::Arc;

use async_trait::async_trait;
use brainid_bd_token::core::{BdTokenError, BdTokenResult, StpInterface};
use brainid_bd_token::session::SessionStore;
use sqlx::PgPool;

pub const APP_ACCESS_PERMISSION_PREFIX: &str = "app:access:";
pub const ADMIN_ROLE: &str = "admin";

pub fn app_access_permission(app_code: &str) -> String {
    format!("{APP_ACCESS_PERMISSION_PREFIX}{app_code}")
}

const ACCESSIBLE_APP_CODES_SQL: &str = r#"
SELECT a.code_
FROM brainid_app a
WHERE a.is_enabled = TRUE
  AND (a.is_deleted IS NULL OR a.is_deleted = FALSE)
  AND (
    a.authorization_type = 'all_access'
    OR EXISTS (
      SELECT 1
      FROM brainid_app_access_policy p
      WHERE p.app_id = a.id_
        AND p.is_enabled = TRUE
        AND (p.is_deleted IS NULL OR p.is_deleted = FALSE)
        AND (
          (p.subject_type = 'USER' AND p.subject_id = $1)
          OR (p.subject_type = 'USER_GROUP' AND EXISTS (
            SELECT 1
            FROM brainid_user_group_member m
            INNER JOIN brainid_user_group g ON g.id_ = m.group_id
            WHERE m.user_id = $1
              AND m.group_id = p.subject_id
              AND (m.is_deleted IS NULL OR m.is_deleted = FALSE)
              AND (g.is_deleted IS NULL OR g.is_deleted = FALSE)
              AND g.is_enabled = TRUE
          ))
          OR (p.subject_type = 'ORGANIZATION' AND EXISTS (
            SELECT 1
            FROM brainid_organization_member m
            INNER JOIN brainid_organization o ON o.id_ = m.org_id
            WHERE m.user_id = $1
              AND m.org_id = p.subject_id
              AND (m.is_deleted IS NULL OR m.is_deleted = FALSE)
              AND (o.is_deleted IS NULL OR o.is_deleted = FALSE)
              AND o.is_enabled = TRUE
          ))
          OR (p.subject_type = 'POSITION' AND EXISTS (
            SELECT 1
            FROM brainid_position_member m
            INNER JOIN brainid_position po ON po.id_ = m.position_id
            WHERE m.user_id = $1
              AND m.position_id = p.subject_id
              AND (m.is_deleted IS NULL OR m.is_deleted = FALSE)
              AND (po.is_deleted IS NULL OR po.is_deleted = FALSE)
              AND po.is_enabled = TRUE
          ))
        )
    )
  )
ORDER BY a.code_
"#;

pub struct BrainIdStpInterface {
    pool: PgPool,
}

impl BrainIdStpInterface {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    pub fn install_global(pool: PgPool) -> bool {
        brainid_bd_token::session::install_default_stp_interface(Arc::new(Self::new(pool)))
    }
}

fn authorization_error(error: sqlx::Error) -> BdTokenError {
    BdTokenError::StorageError(format!("app authorization query failed: {error}"))
}

#[async_trait]
impl StpInterface for BrainIdStpInterface {
    async fn get_permission_list(
        &self,
        login_id: &str,
        _login_type: &str,
    ) -> BdTokenResult<Vec<String>> {
        let codes: Vec<String> = sqlx::query_scalar(ACCESSIBLE_APP_CODES_SQL)
            .bind(login_id)
            .fetch_all(&self.pool)
            .await
            .map_err(authorization_error)?;
        Ok(codes
            .into_iter()
            .map(|code| app_access_permission(&code))
            .collect())
    }

    async fn get_role_list(&self, login_id: &str, _login_type: &str) -> BdTokenResult<Vec<String>> {
        let is_admin: bool = sqlx::query_scalar(
            "SELECT EXISTS (SELECT 1 FROM brainid_user u WHERE u.id_ = $1 AND u.user_type = 'admin' AND (u.is_deleted IS NULL OR u.is_deleted = FALSE))",
        )
        .bind(login_id)
        .fetch_one(&self.pool)
        .await
        .map_err(authorization_error)?;
        Ok(if is_admin {
            vec![ADMIN_ROLE.to_string()]
        } else {
            Vec::new()
        })
    }
}

pub async fn has_app_access(
    pool: &PgPool,
    redis: &redis::aio::ConnectionManager,
    login_type: &str,
    user_id: &str,
    app_code: &str,
) -> BdTokenResult<bool> {
    let store = SessionStore::from_redis_for_login_type_with_timeout_and_stp_interface(
        redis.clone(),
        login_type,
        brainid_bd_token::session::current_session_timeout_seconds(),
        Some(Arc::new(BrainIdStpInterface::new(pool.clone()))),
    );
    store
        .has_permission(user_id, &app_access_permission(app_code))
        .await
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn app_access_permission_uses_the_application_code() {
        assert_eq!(app_access_permission("console"), "app:access:console");
    }

    #[tokio::test]
    async fn database_interface_reads_admin_role_and_app_permissions() {
        let Ok(url) = std::env::var("BRAINID_TEST_DATABASE_URL") else {
            return;
        };
        let pool = sqlx::PgPool::connect(&url).await.expect("test database");
        let admin: Option<String> = sqlx::query_scalar(
            "SELECT id_ FROM brainid_user WHERE user_type = 'admin' AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .fetch_optional(&pool)
        .await
        .expect("admin lookup");
        let Some(admin_id) = admin else {
            return;
        };
        let interface = BrainIdStpInterface::new(pool);
        let roles = interface
            .get_role_list(&admin_id, "sso")
            .await
            .expect("admin roles");
        assert!(roles.contains(&ADMIN_ROLE.to_string()));
        let permissions = interface
            .get_permission_list(&admin_id, "sso")
            .await
            .expect("admin permissions");
        assert!(
            permissions
                .iter()
                .all(|permission| permission.starts_with(APP_ACCESS_PERMISSION_PREFIX))
        );
    }

    #[tokio::test]
    async fn session_store_permission_check_uses_the_brainid_interface() {
        let (Ok(database_url), Ok(redis_url)) = (
            std::env::var("BRAINID_TEST_DATABASE_URL"),
            std::env::var("BRAINID_TEST_REDIS_URL"),
        ) else {
            return;
        };
        let pool = sqlx::PgPool::connect(&database_url)
            .await
            .expect("test database");
        let redis =
            redis::aio::ConnectionManager::new(redis::Client::open(redis_url).expect("redis url"))
                .await
                .expect("redis connection");
        let admin_id: Option<String> = sqlx::query_scalar(
            "SELECT id_ FROM brainid_user WHERE user_type = 'admin' AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .fetch_optional(&pool)
        .await
        .expect("admin lookup");
        let Some(admin_id) = admin_id else {
            return;
        };
        let app_code: Option<String> = sqlx::query_scalar(
            "SELECT code_ FROM brainid_app WHERE is_enabled = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE) AND authorization_type = 'all_access' LIMIT 1",
        )
        .fetch_optional(&pool)
        .await
        .expect("all_access app lookup");
        let Some(app_code) = app_code else {
            return;
        };
        assert!(
            has_app_access(
                &pool,
                &redis,
                brainid_bd_token::session::CLIENT_LOGIN_TYPE,
                &admin_id,
                &app_code,
            )
            .await
            .expect("bd-token permission check")
        );
        assert!(
            !has_app_access(
                &pool,
                &redis,
                brainid_bd_token::session::CLIENT_LOGIN_TYPE,
                &admin_id,
                "missing-app-for-authz-test",
            )
            .await
            .expect("bd-token permission check")
        );
    }
}
