use std::collections::HashMap;
use std::future::Future;
use std::sync::Arc;
use std::time::Duration;

use brainid_communal::enums::UserStatus;
use brainid_core::error::CoreError;
use brainid_core::message::mail::MailPublisher;
use brainid_core::message::rabbitmq::RabbitMqPublisherFactory;
use brainid_core::message::sms::SmsPublisher;
use brainid_core::security::password::task::{PasswordExpireLockTask, PasswordExpireWarnTask};
use brainid_core::security::scheduler::{ScheduledLock, ScheduledTask, ScheduledTaskRuntime};
use brainid_core::security::task::{
    PasswordExpiryUser, SecurityTaskRepository, UserExpireLockTask, UserUnlockTask,
};
use brainid_core::setting::SettingRepository;
use chrono::NaiveDateTime;
use sqlx::{PgPool, Row};
use tokio::runtime::Handle;

pub const USER_UNLOCK_CRON: &str = "0 */1 * * * ?";
pub const USER_EXPIRE_LOCK_CRON: &str = "0 0 0 * * ?";
pub const PASSWORD_EXPIRE_LOCK_CRON: &str = "0 0 0 * * ?";
pub const PASSWORD_EXPIRE_WARN_CRON: &str = "0 0 0 * * ?";
pub const SMS_SEND_RECORD_RETENTION_CRON: &str = "0 30 2 * * ?";

pub const USER_UNLOCK_LOCK_TYPE: &str = "brainid_auth::tasks::user_unlock";
pub const USER_EXPIRE_LOCK_LOCK_TYPE: &str = "brainid_auth::tasks::user_expire_lock";
pub const PASSWORD_EXPIRE_LOCK_LOCK_TYPE: &str = "brainid_auth::tasks::password_expire_lock";
pub const PASSWORD_EXPIRE_WARN_LOCK_TYPE: &str = "brainid_auth::tasks::password_expire_warn";
pub const SMS_SEND_RECORD_RETENTION_LOCK_TYPE: &str =
    "brainid_auth::tasks::sms_send_record_retention";
pub const SMS_SEND_RECORD_RETENTION_DAYS: i32 = 30;

const USER_UNLOCK_LEASE: Duration = Duration::from_secs(50);
const SCHEDULER_ENABLED_ENV: &str = "BRAINID_SCHEDULER_ENABLED";
const SCHEDULER_CRON_OVERRIDE_ENV: &str = "BRAINID_SCHEDULER_CRON_OVERRIDE";

#[derive(Clone)]
struct BlockingDatabase {
    pool: PgPool,
    runtime: Option<Handle>,
}

impl BlockingDatabase {
    fn new(pool: PgPool) -> Self {
        Self {
            pool,
            runtime: Handle::try_current().ok(),
        }
    }

    fn run<T, F>(&self, future: F) -> Result<T, CoreError>
    where
        T: Send + 'static,
        F: Future<Output = Result<T, CoreError>> + Send + 'static,
    {
        match self.runtime.as_ref() {
            Some(runtime) => {
                let (sender, receiver) = std::sync::mpsc::sync_channel(1);
                runtime.spawn(async move {
                    let _ = sender.send(future.await);
                });
                receiver.recv().map_err(|_| {
                    CoreError::Message("the scheduled task database runtime stopped".to_string())
                })?
            }
            None => {
                let runtime = tokio::runtime::Builder::new_current_thread()
                    .enable_all()
                    .build()
                    .map_err(CoreError::dependency)?;
                runtime.block_on(future)
            }
        }
    }
}

#[derive(Clone)]
pub struct PgSecurityTaskRepository {
    database: BlockingDatabase,
}

impl PgSecurityTaskRepository {
    pub fn new(pool: PgPool) -> Self {
        Self {
            database: BlockingDatabase::new(pool),
        }
    }
}

fn expiry_user_from_row(row: &sqlx::postgres::PgRow) -> Result<PasswordExpiryUser, CoreError> {
    let id: Option<String> = row.try_get("id_").map_err(CoreError::dependency)?;
    let username: Option<String> = row.try_get("username_").map_err(CoreError::dependency)?;
    let email: Option<String> = row.try_get("email_").map_err(CoreError::dependency)?;
    let phone: Option<String> = row.try_get("phone_").map_err(CoreError::dependency)?;
    let last_update_password_time: NaiveDateTime = row
        .try_get("last_update_password_time")
        .map_err(CoreError::dependency)?;
    Ok(PasswordExpiryUser {
        id: id.unwrap_or_default(),
        username: username.unwrap_or_default(),
        email: email.unwrap_or_default(),
        phone: phone.unwrap_or_default(),
        last_update_password_time,
    })
}

impl SecurityTaskRepository for PgSecurityTaskRepository {
    fn lock_expired_users(&self, expired_locked: UserStatus) -> Result<usize, CoreError> {
        let pool = self.database.pool.clone();
        self.database.run(async move {
            let result = sqlx::query(
                "UPDATE brainid_user SET status_ = $1 WHERE expire_date <= CURRENT_DATE AND status_ <> $1 AND COALESCE(is_deleted, false) = false",
            )
            .bind(expired_locked.code_str())
            .execute(&pool)
            .await
            .map_err(CoreError::dependency)?;
            Ok(result.rows_affected() as usize)
        })
    }

    fn unlock_locked_users(
        &self,
        enabled: UserStatus,
        locked: UserStatus,
        locked_before: NaiveDateTime,
    ) -> Result<usize, CoreError> {
        let pool = self.database.pool.clone();
        self.database.run(async move {
            let result = sqlx::query(
                "UPDATE brainid_user SET status_ = $1, lock_expired_time = NULL WHERE status_ = $2 AND COALESCE(is_deleted, false) = false AND lock_expired_time IS NOT NULL AND ((lock_expired_time > update_time AND lock_expired_time <= CURRENT_TIMESTAMP) OR (lock_expired_time <= update_time AND update_time < $3))",
            )
            .bind(enabled.code_str())
            .bind(locked.code_str())
            .bind(locked_before)
            .execute(&pool)
            .await
            .map_err(CoreError::dependency)?;
            Ok(result.rows_affected() as usize)
        })
    }

    fn lock_password_expired_users(
        &self,
        expired_locked: UserStatus,
        password_expired_locked: UserStatus,
        cutoff: NaiveDateTime,
    ) -> Result<usize, CoreError> {
        let pool = self.database.pool.clone();
        self.database.run(async move {
            let result = sqlx::query(
                "UPDATE brainid_user SET status_ = $3 WHERE status_ = $1 AND last_update_password_time IS NOT NULL AND last_update_password_time < $2 AND COALESCE(is_deleted, false) = false",
            )
            .bind(expired_locked.code_str())
            .bind(cutoff)
            .bind(password_expired_locked.code_str())
            .execute(&pool)
            .await
            .map_err(CoreError::dependency)?;
            Ok(result.rows_affected() as usize)
        })
    }

    fn find_enabled_users_with_last_password_update_before(
        &self,
        status: UserStatus,
        before: NaiveDateTime,
    ) -> Result<Vec<PasswordExpiryUser>, CoreError> {
        let pool = self.database.pool.clone();
        self.database.run(async move {
            let rows = sqlx::query(
                "SELECT id_, username_, email_, phone_, last_update_password_time FROM brainid_user WHERE status_ = $1 AND last_update_password_time < $2 AND COALESCE(is_deleted, false) = false",
            )
            .bind(status.code_str())
            .bind(before)
            .fetch_all(&pool)
            .await
            .map_err(CoreError::dependency)?;
            rows.iter().map(expiry_user_from_row).collect()
        })
    }

    fn effective_password_policy_settings_for_users(
        &self,
        user_ids: &[String],
    ) -> Result<HashMap<String, HashMap<String, String>>, CoreError> {
        let pool = self.database.pool.clone();
        let user_ids = user_ids.to_vec();
        self.database.run(async move {
            brainid_core::security::password::resolution::effective_password_policy_settings_for_users(
                &pool, &user_ids,
            )
            .await
        })
    }

    fn find_enabled_users_for_password_expiry(
        &self,
        status: UserStatus,
    ) -> Result<Vec<PasswordExpiryUser>, CoreError> {
        let pool = self.database.pool.clone();
        self.database.run(async move {
            let rows = sqlx::query(
                "SELECT id_, username_, email_, phone_, last_update_password_time FROM brainid_user WHERE status_ = $1 AND last_update_password_time IS NOT NULL AND COALESCE(is_deleted, false) = false",
            )
            .bind(status.code_str())
            .fetch_all(&pool)
            .await
            .map_err(CoreError::dependency)?;
            rows.iter().map(expiry_user_from_row).collect()
        })
    }

    fn lock_password_expired_user(
        &self,
        user_id: &str,
        expired_locked: UserStatus,
        password_expired_locked: UserStatus,
    ) -> Result<usize, CoreError> {
        let pool = self.database.pool.clone();
        let user_id = user_id.to_string();
        self.database.run(async move {
            let result = sqlx::query(
                "UPDATE brainid_user SET status_ = $3 WHERE id_ = $1 AND status_ = $2 AND last_update_password_time IS NOT NULL AND COALESCE(is_deleted, false) = false",
            )
            .bind(&user_id)
            .bind(expired_locked.code_str())
            .bind(password_expired_locked.code_str())
            .execute(&pool)
            .await
            .map_err(CoreError::dependency)?;
            Ok(result.rows_affected() as usize)
        })
    }
}

#[derive(Clone)]
pub struct PgSettingRepository {
    database: BlockingDatabase,
}

impl PgSettingRepository {
    pub fn new(pool: PgPool) -> Self {
        Self {
            database: BlockingDatabase::new(pool),
        }
    }
}

impl SettingRepository for PgSettingRepository {
    fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
        let pool = self.database.pool.clone();
        let name = name.to_string();
        self.database.run(async move {
            let value: Option<String> = sqlx::query_scalar(
                "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND COALESCE(is_deleted, false) = false LIMIT 1",
            )
            .bind(&name)
            .fetch_optional(&pool)
            .await
            .map_err(CoreError::dependency)?
            .flatten();
            Ok(value)
        })
    }

    fn save(&self, _name: &str, _value: &str) -> Result<(), CoreError> {
        Err(CoreError::Message(
            "PgSettingRepository is read-only".to_string(),
        ))
    }
}

pub fn scheduler_enabled() -> bool {
    match brainid_support::config::var(SCHEDULER_ENABLED_ENV) {
        Ok(value) => !matches!(
            value.trim().to_ascii_lowercase().as_str(),
            "false" | "0" | "no" | "off"
        ),
        Err(_) => true,
    }
}

fn configured_cron(default: &'static str) -> String {
    brainid_support::config::var(SCHEDULER_CRON_OVERRIDE_ENV)
        .ok()
        .filter(|value| !value.trim().is_empty())
        .unwrap_or_else(|| default.to_string())
}

pub fn core_maintenance_tasks(
    pool: PgPool,
    rabbitmq: Option<RabbitMqPublisherFactory>,
) -> Vec<ScheduledTask> {
    let settings: Arc<dyn SettingRepository> = Arc::new(PgSettingRepository::new(pool.clone()));
    let retention_database = BlockingDatabase::new(pool.clone());
    let users: Arc<dyn SecurityTaskRepository> = Arc::new(PgSecurityTaskRepository::new(pool));
    let (mail_publisher, sms_publisher): (Arc<dyn MailPublisher>, Arc<dyn SmsPublisher>) =
        match rabbitmq {
            Some(factory) => (
                factory.mail_publisher_with_settings(None, settings.clone()),
                factory.sms_publisher_with_settings(None, settings.clone()),
            ),
            None => (
                Arc::new(crate::infra::UnavailableMailPublisher),
                Arc::new(crate::infra::UnavailableSmsPublisher),
            ),
        };
    let user_unlock = UserUnlockTask::new(users.clone(), settings.clone());
    let user_expire_lock = UserExpireLockTask::new(users.clone());
    let password_expire_lock = PasswordExpireLockTask::new(settings.clone(), users.clone());
    let password_expire_warn =
        PasswordExpireWarnTask::new(settings, users, mail_publisher, sms_publisher);
    vec![
        ScheduledTask::new(
            "UserUnlockTask",
            configured_cron(USER_UNLOCK_CRON),
            Some(
                ScheduledLock::new(USER_UNLOCK_LOCK_TYPE, "execute")
                    .with_lease(USER_UNLOCK_LEASE)
                    .without_exception(),
            ),
            move || user_unlock.execute(),
        ),
        ScheduledTask::new(
            "UserExpireLockTask",
            configured_cron(USER_EXPIRE_LOCK_CRON),
            Some(ScheduledLock::new(USER_EXPIRE_LOCK_LOCK_TYPE, "execute").without_exception()),
            move || user_expire_lock.execute(),
        ),
        ScheduledTask::new(
            "PasswordExpireLockTask",
            configured_cron(PASSWORD_EXPIRE_LOCK_CRON),
            Some(ScheduledLock::new(PASSWORD_EXPIRE_LOCK_LOCK_TYPE, "execute").without_exception()),
            move || password_expire_lock.execute(),
        ),
        ScheduledTask::new(
            "PasswordExpireWarnTask",
            configured_cron(PASSWORD_EXPIRE_WARN_CRON),
            Some(ScheduledLock::new(PASSWORD_EXPIRE_WARN_LOCK_TYPE, "execute").without_exception()),
            move || password_expire_warn.execute(),
        ),
        ScheduledTask::new(
            "SmsSendRecordRetentionTask",
            configured_cron(SMS_SEND_RECORD_RETENTION_CRON),
            Some(
                ScheduledLock::new(SMS_SEND_RECORD_RETENTION_LOCK_TYPE, "execute")
                    .without_exception(),
            ),
            move || {
                let database = retention_database.clone();
                let pool = database.pool.clone();
                database.run(async move {
                    sqlx::query(
                        "DELETE FROM brainid_sms_send_record WHERE create_time < CURRENT_TIMESTAMP - make_interval(days => $1)",
                    )
                    .bind(SMS_SEND_RECORD_RETENTION_DAYS)
                    .execute(&pool)
                    .await
                    .map_err(CoreError::dependency)?;
                    Ok(())
                })
            },
        ),
    ]
}

pub fn spawn_core_maintenance_tasks(
    pool: PgPool,
    redis: redis::aio::ConnectionManager,
    rabbitmq: Option<RabbitMqPublisherFactory>,
) -> Option<ScheduledTaskRuntime> {
    if !scheduler_enabled() {
        return None;
    }
    let tasks = core_maintenance_tasks(pool, rabbitmq);
    Some(ScheduledTaskRuntime::spawn(tasks, redis))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn core_task_cron_expressions_match_legacy_scheduled_annotations() {
        assert_eq!(USER_UNLOCK_CRON, "0 */1 * * * ?");
        assert_eq!(USER_EXPIRE_LOCK_CRON, "0 0 0 * * ?");
        assert_eq!(PASSWORD_EXPIRE_LOCK_CRON, "0 0 0 * * ?");
        assert_eq!(PASSWORD_EXPIRE_WARN_CRON, "0 0 0 * * ?");
    }

    #[test]
    fn core_task_lock_keys_match_legacy_lock_aspect() {
        assert_eq!(
            ScheduledLock::new(USER_UNLOCK_LOCK_TYPE, "execute").key(),
            "brainid:lock:keys3389a99dbf6abd0c392dc046dd5d2b06832dc967bd5c9634f70cc49cea8bbf93"
        );
        assert_eq!(
            ScheduledLock::new(USER_EXPIRE_LOCK_LOCK_TYPE, "execute").key(),
            "brainid:lock:keys5099b49f1cf7157e8eeb65acc4519c5172d3903d4de16abf9fb44331ccb7dcf0"
        );
        assert_eq!(
            ScheduledLock::new(PASSWORD_EXPIRE_LOCK_LOCK_TYPE, "execute").key(),
            "brainid:lock:keysb5cc588f08f170b3a552c92717998ad85de16c089cf2084c38e793c3d9a9cb21"
        );
        assert_eq!(
            ScheduledLock::new(PASSWORD_EXPIRE_WARN_LOCK_TYPE, "execute").key(),
            "brainid:lock:keyse5ac53010a23fd5ca949e925a2a6ee6d66c767f0fc7ef7a526131a2a1060ae16"
        );
    }

    #[tokio::test]
    async fn core_task_definitions_carry_the_expected_lock_leases() {
        let pool = PgPool::connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .expect("lazy pool");
        let tasks = core_maintenance_tasks(pool, None);
        let named: Vec<(&str, &str)> = tasks
            .iter()
            .map(|task| (task.name(), task.cron_expression()))
            .collect();
        let unlock_cron = configured_cron(USER_UNLOCK_CRON);
        let expire_cron = configured_cron(USER_EXPIRE_LOCK_CRON);
        let password_lock_cron = configured_cron(PASSWORD_EXPIRE_LOCK_CRON);
        let password_warn_cron = configured_cron(PASSWORD_EXPIRE_WARN_CRON);
        let sms_retention_cron = configured_cron(SMS_SEND_RECORD_RETENTION_CRON);
        assert_eq!(
            named,
            vec![
                ("UserUnlockTask", unlock_cron.as_str()),
                ("UserExpireLockTask", expire_cron.as_str()),
                ("PasswordExpireLockTask", password_lock_cron.as_str()),
                ("PasswordExpireWarnTask", password_warn_cron.as_str()),
                ("SmsSendRecordRetentionTask", sms_retention_cron.as_str()),
            ]
        );
        let unlock = tasks[0].lock().expect("unlock lock");
        assert_eq!(unlock.lease, Duration::from_secs(50));
        assert!(!unlock.throw_exception);
        for task in &tasks[1..] {
            let lock = task.lock().expect("task lock");
            assert_eq!(lock.lease, Duration::from_secs(1800));
            assert!(!lock.throw_exception);
        }
    }
}
