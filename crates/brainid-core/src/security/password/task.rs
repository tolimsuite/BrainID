use std::sync::Arc;

use brainid_communal::enums::{MailType, SmsType, UserStatus};
use brainid_support::i18n::Messages;
use chrono::{Local, NaiveDate, NaiveDateTime, TimeDelta};

use crate::error::CoreError;
use crate::message::msg_variable::EXPIRE_DAYS;
use crate::message::{MailPublisher, MessageParameters, SmsPublisher};
use crate::security::task::SecurityTaskRepository;
use crate::setting::password_policy_setting_constants::{
    PASSWORD_POLICY_DEFAULT_SETTINGS, PASSWORD_POLICY_VALID_DAYS,
    PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS,
};
use crate::setting::{SettingRepository, has_text, parse_i64_setting, value_or_default};

pub trait PasswordExpireTask {
    fn execute(&self) -> Result<(), CoreError>;
}

fn expire_days(repository: &dyn SettingRepository, name: &str) -> Result<i64, CoreError> {
    let value = value_or_default(repository, name, PASSWORD_POLICY_DEFAULT_SETTINGS)?;
    parse_i64_setting(name, &value)
}

fn invalid_days(name: &str, days: i64) -> CoreError {
    CoreError::InvalidSetting {
        name: name.to_string(),
        value: days.to_string(),
    }
}

pub fn password_expiry_date(
    last_update_password_time: NaiveDateTime,
    password_valid_days: i64,
) -> Option<NaiveDate> {
    let delta = TimeDelta::try_days(password_valid_days)?;
    Some(last_update_password_time.checked_add_signed(delta)?.date())
}

pub fn password_expiry_days_remaining(
    last_update_password_time: NaiveDateTime,
    password_valid_days: i64,
    today: NaiveDate,
) -> Option<i64> {
    Some(
        password_expiry_date(last_update_password_time, password_valid_days)?
            .signed_duration_since(today)
            .num_days(),
    )
}

#[derive(Clone)]
pub struct PasswordExpireLockTask {
    setting_repository: Arc<dyn SettingRepository>,
    user_repository: Arc<dyn SecurityTaskRepository>,
}

impl PasswordExpireLockTask {
    pub fn new(
        setting_repository: Arc<dyn SettingRepository>,
        user_repository: Arc<dyn SecurityTaskRepository>,
    ) -> Self {
        Self {
            setting_repository,
            user_repository,
        }
    }

    pub fn execute(&self) -> Result<(), CoreError> {
        self.execute_at(Local::now().naive_local())
    }

    pub fn execute_at(&self, now: NaiveDateTime) -> Result<(), CoreError> {
        tracing::info!(
            "{}",
            Messages::get0("log.core.task.password_expire_lock.started")
        );
        let days = expire_days(self.setting_repository.as_ref(), PASSWORD_POLICY_VALID_DAYS)?;
        let delta = TimeDelta::try_days(days)
            .ok_or_else(|| invalid_days(PASSWORD_POLICY_VALID_DAYS, days))?;
        let cutoff = now
            .checked_sub_signed(delta)
            .ok_or_else(|| invalid_days(PASSWORD_POLICY_VALID_DAYS, days))?;
        self.user_repository.lock_password_expired_users(
            UserStatus::ExpiredLocked,
            UserStatus::PasswordExpiredLocked,
            cutoff,
        )?;
        tracing::info!(
            "{}",
            Messages::get0("log.core.task.password_expire_lock.finished")
        );
        Ok(())
    }
}

impl PasswordExpireTask for PasswordExpireLockTask {
    fn execute(&self) -> Result<(), CoreError> {
        PasswordExpireLockTask::execute(self)
    }
}

#[derive(Clone)]
pub struct PasswordExpireWarnTask {
    setting_repository: Arc<dyn SettingRepository>,
    user_repository: Arc<dyn SecurityTaskRepository>,
    mail_publisher: Arc<dyn MailPublisher>,
    sms_publisher: Arc<dyn SmsPublisher>,
}

impl PasswordExpireWarnTask {
    pub fn new(
        setting_repository: Arc<dyn SettingRepository>,
        user_repository: Arc<dyn SecurityTaskRepository>,
        mail_publisher: Arc<dyn MailPublisher>,
        sms_publisher: Arc<dyn SmsPublisher>,
    ) -> Self {
        Self {
            setting_repository,
            user_repository,
            mail_publisher,
            sms_publisher,
        }
    }

    pub fn execute(&self) -> Result<(), CoreError> {
        self.execute_at(Local::now().naive_local())
    }

    pub fn execute_at(&self, now: NaiveDateTime) -> Result<(), CoreError> {
        tracing::info!(
            "{}",
            Messages::get0("log.core.task.password_expire_warn.started")
        );
        let valid_days = expire_days(self.setting_repository.as_ref(), PASSWORD_POLICY_VALID_DAYS)?;
        let warn_days = expire_days(
            self.setting_repository.as_ref(),
            PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS,
        )?;
        let delta = TimeDelta::try_days(warn_days)
            .ok_or_else(|| invalid_days(PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS, warn_days))?;
        let before = now
            .checked_sub_signed(delta)
            .ok_or_else(|| invalid_days(PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS, warn_days))?;
        let users = self
            .user_repository
            .find_enabled_users_with_last_password_update_before(UserStatus::Enabled, before)?;
        let today = now.date();
        for user in users {
            let remaining =
                password_expiry_days_remaining(user.last_update_password_time, valid_days, today)
                    .ok_or_else(|| invalid_days(PASSWORD_POLICY_VALID_DAYS, valid_days))?;
            if has_text(&user.email) {
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.core.task.password_expire_warn.email",
                        std::slice::from_ref(&user.username),
                    )
                );
                let mut parameters = MessageParameters::new();
                parameters.insert(EXPIRE_DAYS.to_string(), remaining.to_string());
                self.mail_publisher.publish(
                    MailType::PasswordSoonExpiredRemind,
                    &user.email,
                    parameters,
                )?;
            }
            if has_text(&user.phone) {
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.core.task.password_expire_warn.sms",
                        std::slice::from_ref(&user.username),
                    )
                );
                let mut parameters = MessageParameters::new();
                parameters.insert(EXPIRE_DAYS.to_string(), remaining.to_string());
                self.sms_publisher.publish(
                    SmsType::PasswordSoonExpiredRemind,
                    &user.phone,
                    parameters,
                )?;
            }
        }
        tracing::info!(
            "{}",
            Messages::get0("log.core.task.password_expire_warn.finished")
        );
        Ok(())
    }
}

impl PasswordExpireTask for PasswordExpireWarnTask {
    fn execute(&self) -> Result<(), CoreError> {
        PasswordExpireWarnTask::execute(self)
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use chrono::NaiveDate;

    use super::*;
    use crate::security::task::PasswordExpiryUser;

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
        locked: Mutex<Vec<(UserStatus, UserStatus, NaiveDateTime)>>,
        users: Vec<PasswordExpiryUser>,
        before: Mutex<Option<NaiveDateTime>>,
    }

    impl SecurityTaskRepository for RecordingRepository {
        fn lock_expired_users(&self, _expired_locked: UserStatus) -> Result<usize, CoreError> {
            panic!("unexpected expired user lock")
        }

        fn unlock_locked_users(
            &self,
            _enabled: UserStatus,
            _locked: UserStatus,
            _locked_before: NaiveDateTime,
        ) -> Result<usize, CoreError> {
            panic!("unexpected user unlock")
        }

        fn lock_password_expired_users(
            &self,
            expired_locked: UserStatus,
            password_expired_locked: UserStatus,
            cutoff: NaiveDateTime,
        ) -> Result<usize, CoreError> {
            self.locked
                .lock()
                .unwrap()
                .push((expired_locked, password_expired_locked, cutoff));
            Ok(1)
        }

        fn find_enabled_users_with_last_password_update_before(
            &self,
            _status: UserStatus,
            before: NaiveDateTime,
        ) -> Result<Vec<PasswordExpiryUser>, CoreError> {
            *self.before.lock().unwrap() = Some(before);
            Ok(self.users.clone())
        }
    }

    #[derive(Default)]
    struct RecordingMailPublisher {
        calls: Mutex<Vec<(MailType, String, MessageParameters)>>,
    }

    impl MailPublisher for RecordingMailPublisher {
        fn publish(
            &self,
            mail_type: MailType,
            receiver: &str,
            parameters: MessageParameters,
        ) -> Result<(), CoreError> {
            self.calls
                .lock()
                .unwrap()
                .push((mail_type, receiver.to_string(), parameters));
            Ok(())
        }

        fn publish_verify_code(
            &self,
            _receiver: &str,
            _mail_type: MailType,
            _verify_code: &str,
        ) -> Result<(), CoreError> {
            panic!("unexpected verify code mail")
        }
    }

    #[derive(Default)]
    struct RecordingSmsPublisher {
        calls: Mutex<Vec<(SmsType, String, MessageParameters)>>,
    }

    impl SmsPublisher for RecordingSmsPublisher {
        fn publish(
            &self,
            sms_type: SmsType,
            receiver: &str,
            parameters: MessageParameters,
        ) -> Result<(), CoreError> {
            self.calls
                .lock()
                .unwrap()
                .push((sms_type, receiver.to_string(), parameters));
            Ok(())
        }

        fn publish_verify_code(
            &self,
            _receiver: &str,
            _sms_type: SmsType,
            _verify_code: &str,
        ) -> Result<(), CoreError> {
            panic!("unexpected verify code sms")
        }
    }

    fn fixed_time() -> NaiveDateTime {
        NaiveDate::from_ymd_opt(2026, 1, 1)
            .unwrap()
            .and_hms_opt(0, 0, 0)
            .unwrap()
    }

    #[test]
    fn locks_expired_passwords_with_one_database_update() {
        let repository = Arc::new(RecordingRepository::default());
        let settings = Arc::new(MemorySettings::default());
        let task = PasswordExpireLockTask::new(settings, repository.clone());
        let now = fixed_time();
        task.execute_at(now).unwrap();
        let locked = repository.locked.lock().unwrap().clone();
        assert_eq!(locked.len(), 1);
        assert_eq!(locked[0].0, UserStatus::ExpiredLocked);
        assert_eq!(locked[0].1, UserStatus::PasswordExpiredLocked);
        assert_eq!(locked[0].2, now - TimeDelta::days(120));
    }

    #[test]
    fn reminds_enabled_users_whose_password_expires_inside_warning_window() {
        let now = fixed_time();
        let expiring = PasswordExpiryUser {
            username: "expiring".to_string(),
            email: "expiring@example.com".to_string(),
            phone: String::new(),
            last_update_password_time: now - TimeDelta::days(119),
        };
        let repository = Arc::new(RecordingRepository {
            users: vec![expiring],
            ..RecordingRepository::default()
        });
        let mail = Arc::new(RecordingMailPublisher::default());
        let sms = Arc::new(RecordingSmsPublisher::default());
        let settings = Arc::new(MemorySettings::default());
        let task =
            PasswordExpireWarnTask::new(settings, repository.clone(), mail.clone(), sms.clone());
        task.execute_at(now).unwrap();
        let calls = mail.calls.lock().unwrap().clone();
        assert_eq!(calls.len(), 1);
        assert_eq!(calls[0].0, MailType::PasswordSoonExpiredRemind);
        assert_eq!(calls[0].1, "expiring@example.com");
        assert_eq!(calls[0].2.get(EXPIRE_DAYS), Some(&"1".to_string()));
        assert!(sms.calls.lock().unwrap().is_empty());
        assert_eq!(
            *repository.before.lock().unwrap(),
            Some(now - TimeDelta::days(7))
        );
    }

    #[test]
    fn warns_by_sms_when_only_a_phone_is_present_and_uses_configured_days() {
        let now = fixed_time();
        let expiring = PasswordExpiryUser {
            username: "phone-user".to_string(),
            email: String::new(),
            phone: "13800138000".to_string(),
            last_update_password_time: now - TimeDelta::days(25),
        };
        let repository = Arc::new(RecordingRepository {
            users: vec![expiring],
            ..RecordingRepository::default()
        });
        let mail = Arc::new(RecordingMailPublisher::default());
        let sms = Arc::new(RecordingSmsPublisher::default());
        let settings = Arc::new(MemorySettings::with(&[(PASSWORD_POLICY_VALID_DAYS, "30")]));
        let task = PasswordExpireWarnTask::new(settings, repository, mail.clone(), sms.clone());
        task.execute_at(now).unwrap();
        assert!(mail.calls.lock().unwrap().is_empty());
        let calls = sms.calls.lock().unwrap().clone();
        assert_eq!(calls.len(), 1);
        assert_eq!(calls[0].0, SmsType::PasswordSoonExpiredRemind);
        assert_eq!(calls[0].1, "13800138000");
        assert_eq!(calls[0].2.get(EXPIRE_DAYS), Some(&"5".to_string()));
    }

    #[test]
    fn computes_password_expiry_date_and_remaining_days() {
        let last_update = NaiveDate::from_ymd_opt(2025, 12, 1)
            .unwrap()
            .and_hms_opt(23, 59, 59)
            .unwrap();
        assert_eq!(
            password_expiry_date(last_update, 120),
            Some(NaiveDate::from_ymd_opt(2026, 3, 31).unwrap())
        );
        assert_eq!(
            password_expiry_days_remaining(
                last_update,
                120,
                NaiveDate::from_ymd_opt(2026, 3, 1).unwrap()
            ),
            Some(30)
        );
    }
}
