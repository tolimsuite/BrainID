use std::collections::HashMap;
use std::sync::Arc;

use brainid_communal::enums::UserStatus;
use brainid_support::i18n::Messages;
use chrono::{Local, NaiveDateTime, TimeDelta};

use crate::context;
use crate::error::CoreError;
use crate::setting::SettingRepository;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PasswordExpiryUser {
    pub id: String,
    pub username: String,
    pub email: String,
    pub phone: String,
    pub last_update_password_time: NaiveDateTime,
}

pub trait SecurityTaskRepository: Send + Sync {
    fn lock_expired_users(&self, expired_locked: UserStatus) -> Result<usize, CoreError>;

    fn unlock_locked_users(
        &self,
        enabled: UserStatus,
        locked: UserStatus,
        locked_before: NaiveDateTime,
    ) -> Result<usize, CoreError>;

    fn lock_password_expired_users(
        &self,
        expired_locked: UserStatus,
        password_expired_locked: UserStatus,
        cutoff: NaiveDateTime,
    ) -> Result<usize, CoreError>;

    fn find_enabled_users_with_last_password_update_before(
        &self,
        status: UserStatus,
        before: NaiveDateTime,
    ) -> Result<Vec<PasswordExpiryUser>, CoreError>;

    fn effective_password_policy_settings_for_users(
        &self,
        _user_ids: &[String],
    ) -> Result<HashMap<String, HashMap<String, String>>, CoreError> {
        Ok(HashMap::new())
    }

    fn find_enabled_users_for_password_expiry(
        &self,
        status: UserStatus,
    ) -> Result<Vec<PasswordExpiryUser>, CoreError> {
        self.find_enabled_users_with_last_password_update_before(status, NaiveDateTime::MAX)
    }

    fn lock_password_expired_user(
        &self,
        _user_id: &str,
        _expired_locked: UserStatus,
        _password_expired_locked: UserStatus,
    ) -> Result<usize, CoreError> {
        Ok(0)
    }
}

#[derive(Clone)]
pub struct UserExpireLockTask {
    user_repository: Arc<dyn SecurityTaskRepository>,
}

impl UserExpireLockTask {
    pub fn new(user_repository: Arc<dyn SecurityTaskRepository>) -> Self {
        Self { user_repository }
    }

    pub fn execute(&self) -> Result<(), CoreError> {
        tracing::info!(
            "{}",
            Messages::get0("log.core.task.user_expire_lock.started")
        );
        let locked = self
            .user_repository
            .lock_expired_users(UserStatus::ExpiredLocked)?;
        tracing::info!(
            "{}",
            Messages::get(
                "log.core.task.user_expire_lock.pending",
                &[locked.to_string()]
            )
        );
        tracing::info!(
            "{}",
            Messages::get0("log.core.task.user_expire_lock.finished")
        );
        Ok(())
    }
}

#[derive(Clone)]
pub struct UserUnlockTask {
    user_repository: Arc<dyn SecurityTaskRepository>,
    setting_repository: Arc<dyn SettingRepository>,
}

impl UserUnlockTask {
    pub fn new(
        user_repository: Arc<dyn SecurityTaskRepository>,
        setting_repository: Arc<dyn SettingRepository>,
    ) -> Self {
        Self {
            user_repository,
            setting_repository,
        }
    }

    pub fn execute(&self) -> Result<(), CoreError> {
        self.execute_at(Local::now().naive_local())
    }

    pub fn execute_at(&self, now: NaiveDateTime) -> Result<(), CoreError> {
        tracing::info!("{}", Messages::get0("log.core.task.user_unlock.started"));
        let auto_unlock_minutes = context::auto_unlock_time(self.setting_repository.as_ref())?;
        let delta = TimeDelta::try_minutes(auto_unlock_minutes).ok_or_else(|| {
            CoreError::InvalidSetting {
                name: crate::setting::security_setting_constants::SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME.to_string(),
                value: auto_unlock_minutes.to_string(),
            }
        })?;
        let locked_before = now.checked_sub_signed(delta).ok_or_else(|| {
            CoreError::InvalidSetting {
                name: crate::setting::security_setting_constants::SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME.to_string(),
                value: auto_unlock_minutes.to_string(),
            }
        })?;
        let unlocked = self.user_repository.unlock_locked_users(
            UserStatus::Enabled,
            UserStatus::Locked,
            locked_before,
        )?;
        tracing::info!(
            "{}",
            Messages::get("log.core.task.user_unlock.pending", &[unlocked.to_string()])
        );
        tracing::info!("{}", Messages::get0("log.core.task.user_unlock.finished"));
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use chrono::NaiveDate;

    use super::*;
    use crate::setting::security_setting_constants::SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME;

    #[derive(Default)]
    struct MemorySettings {
        values: Mutex<HashMap<String, String>>,
    }

    impl MemorySettings {
        fn with(entries: &[(&str, &str)]) -> Self {
            let values = entries
                .iter()
                .map(|(key, value)| ((*key).to_string(), (*value).to_string()))
                .collect();
            Self {
                values: Mutex::new(values),
            }
        }
    }

    impl SettingRepository for MemorySettings {
        fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
            Ok(self.values.lock().unwrap().get(name).cloned())
        }

        fn save(&self, name: &str, value: &str) -> Result<(), CoreError> {
            self.values
                .lock()
                .unwrap()
                .insert(name.to_string(), value.to_string());
            Ok(())
        }
    }

    #[derive(Default)]
    struct RecordingRepository {
        locked: Mutex<Vec<UserStatus>>,
        unlocked: Mutex<Vec<(UserStatus, UserStatus, NaiveDateTime)>>,
        unlock_result: usize,
    }

    impl SecurityTaskRepository for RecordingRepository {
        fn lock_expired_users(&self, expired_locked: UserStatus) -> Result<usize, CoreError> {
            self.locked.lock().unwrap().push(expired_locked);
            Ok(1)
        }

        fn unlock_locked_users(
            &self,
            enabled: UserStatus,
            locked: UserStatus,
            locked_before: NaiveDateTime,
        ) -> Result<usize, CoreError> {
            self.unlocked
                .lock()
                .unwrap()
                .push((enabled, locked, locked_before));
            Ok(self.unlock_result)
        }

        fn lock_password_expired_users(
            &self,
            _expired_locked: UserStatus,
            _password_expired_locked: UserStatus,
            _cutoff: NaiveDateTime,
        ) -> Result<usize, CoreError> {
            panic!("unexpected password expiration update")
        }

        fn find_enabled_users_with_last_password_update_before(
            &self,
            _status: UserStatus,
            _before: NaiveDateTime,
        ) -> Result<Vec<PasswordExpiryUser>, CoreError> {
            panic!("unexpected password expiry query")
        }
    }

    fn fixed_time() -> NaiveDateTime {
        NaiveDate::from_ymd_opt(2026, 1, 1)
            .unwrap()
            .and_hms_opt(12, 0, 0)
            .unwrap()
    }

    #[test]
    fn locks_expired_users_with_one_bulk_update() {
        let repository = Arc::new(RecordingRepository::default());
        let task = UserExpireLockTask::new(repository.clone());
        task.execute().unwrap();
        assert_eq!(
            repository.locked.lock().unwrap().as_slice(),
            &[UserStatus::ExpiredLocked]
        );
        assert!(repository.unlocked.lock().unwrap().is_empty());
    }

    #[test]
    fn unlocks_locked_users_with_the_configured_auto_unlock_window() {
        let repository = Arc::new(RecordingRepository {
            unlock_result: 2,
            ..RecordingRepository::default()
        });
        let settings = Arc::new(MemorySettings::with(&[(
            SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME,
            "10",
        )]));
        let task = UserUnlockTask::new(repository.clone(), settings);
        let now = fixed_time();
        task.execute_at(now).unwrap();
        let unlocked = repository.unlocked.lock().unwrap().clone();
        assert_eq!(unlocked.len(), 1);
        assert_eq!(unlocked[0].0, UserStatus::Enabled);
        assert_eq!(unlocked[0].1, UserStatus::Locked);
        assert_eq!(unlocked[0].2, now - TimeDelta::minutes(10));
        assert!(unlocked[0].2 < now);
    }

    #[test]
    fn auto_unlock_falls_back_to_three_minutes() {
        let repository = Arc::new(RecordingRepository::default());
        let settings = Arc::new(MemorySettings::default());
        let task = UserUnlockTask::new(repository.clone(), settings);
        let now = fixed_time();
        task.execute_at(now).unwrap();
        let unlocked = repository.unlocked.lock().unwrap().clone();
        assert_eq!(unlocked[0].2, now - TimeDelta::minutes(3));
    }
}
