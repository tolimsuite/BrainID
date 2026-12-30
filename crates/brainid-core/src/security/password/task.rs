use std::collections::HashMap;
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

fn effective_expire_days(
    setting_repository: &dyn SettingRepository,
    user_settings: Option<&HashMap<String, String>>,
    name: &str,
) -> Result<i64, CoreError> {
    if let Some(value) = user_settings.and_then(|values| values.get(name)) {
        return parse_i64_setting(name, value);
    }
    expire_days(setting_repository, name)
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
        let users = self
            .user_repository
            .find_enabled_users_for_password_expiry(UserStatus::ExpiredLocked)?;
        let user_ids: Vec<String> = users.iter().map(|user| user.id.clone()).collect();
        let settings_by_user = self
            .user_repository
            .effective_password_policy_settings_for_users(&user_ids)?;
        for user in users {
            let days = effective_expire_days(
                self.setting_repository.as_ref(),
                settings_by_user.get(&user.id),
                PASSWORD_POLICY_VALID_DAYS,
            )?;
            let delta = TimeDelta::try_days(days)
                .ok_or_else(|| invalid_days(PASSWORD_POLICY_VALID_DAYS, days))?;
            let cutoff = now
                .checked_sub_signed(delta)
                .ok_or_else(|| invalid_days(PASSWORD_POLICY_VALID_DAYS, days))?;
            if user.last_update_password_time < cutoff {
                self.user_repository.lock_password_expired_user(
                    &user.id,
                    UserStatus::ExpiredLocked,
                    UserStatus::PasswordExpiredLocked,
                )?;
            }
        }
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
        let users = self
            .user_repository
            .find_enabled_users_for_password_expiry(UserStatus::Enabled)?;
        let user_ids: Vec<String> = users.iter().map(|user| user.id.clone()).collect();
        let settings_by_user = self
            .user_repository
            .effective_password_policy_settings_for_users(&user_ids)?;
        let today = now.date();
        for user in users {
            let user_settings = settings_by_user.get(&user.id);
            let valid_days = effective_expire_days(
                self.setting_repository.as_ref(),
                user_settings,
                PASSWORD_POLICY_VALID_DAYS,
            )?;
            let warn_days = effective_expire_days(
                self.setting_repository.as_ref(),
                user_settings,
                PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS,
            )?;
            if TimeDelta::try_days(valid_days).is_none() {
                return Err(invalid_days(PASSWORD_POLICY_VALID_DAYS, valid_days));
            }
            if TimeDelta::try_days(warn_days).is_none() {
                return Err(invalid_days(
                    PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS,
                    warn_days,
                ));
            }
            let remaining =
                password_expiry_days_remaining(user.last_update_password_time, valid_days, today)
                    .ok_or_else(|| invalid_days(PASSWORD_POLICY_VALID_DAYS, valid_days))?;
            if remaining < 0 || remaining > warn_days {
                continue;
            }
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
        locked: Mutex<Vec<(String, UserStatus, UserStatus)>>,
        users: Vec<PasswordExpiryUser>,
        settings_by_user: HashMap<String, HashMap<String, String>>,
        queried_status: Mutex<Option<UserStatus>>,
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
            _expired_locked: UserStatus,
            _password_expired_locked: UserStatus,
            _cutoff: NaiveDateTime,
        ) -> Result<usize, CoreError> {
            panic!("unexpected bulk password expiry lock")
        }

        fn find_enabled_users_with_last_password_update_before(
            &self,
            _status: UserStatus,
            _before: NaiveDateTime,
        ) -> Result<Vec<PasswordExpiryUser>, CoreError> {
            panic!("unexpected password expiry query")
        }

        fn effective_password_policy_settings_for_users(
            &self,
            user_ids: &[String],
        ) -> Result<HashMap<String, HashMap<String, String>>, CoreError> {
            Ok(user_ids
                .iter()
                .filter_map(|id| {
                    self.settings_by_user
                        .get(id)
                        .map(|settings| (id.clone(), settings.clone()))
                })
                .collect())
        }

        fn find_enabled_users_for_password_expiry(
            &self,
            status: UserStatus,
        ) -> Result<Vec<PasswordExpiryUser>, CoreError> {
            *self.queried_status.lock().unwrap() = Some(status);
            Ok(self.users.clone())
        }

        fn lock_password_expired_user(
            &self,
            user_id: &str,
            expired_locked: UserStatus,
            password_expired_locked: UserStatus,
        ) -> Result<usize, CoreError> {
            self.locked.lock().unwrap().push((
                user_id.to_string(),
                expired_locked,
                password_expired_locked,
            ));
            Ok(1)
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

    fn expiry_user(id: &str, last_update_password_time: NaiveDateTime) -> PasswordExpiryUser {
        PasswordExpiryUser {
            id: id.to_string(),
            username: id.to_string(),
            email: format!("{id}@example.com"),
            phone: String::new(),
            last_update_password_time,
        }
    }

    #[test]
    fn locks_expired_passwords_using_per_user_policy_days() {
        let now = fixed_time();
        let repository = Arc::new(RecordingRepository {
            users: vec![
                expiry_user("policy-30", now - TimeDelta::days(40)),
                expiry_user("default-120", now - TimeDelta::days(40)),
                expiry_user("expired-default", now - TimeDelta::days(121)),
            ],
            settings_by_user: HashMap::from([(
                "policy-30".to_string(),
                HashMap::from([(PASSWORD_POLICY_VALID_DAYS.to_string(), "30".to_string())]),
            )]),
            ..Default::default()
        });
        let settings = Arc::new(MemorySettings::default());
        let task = PasswordExpireLockTask::new(settings, repository.clone());
        task.execute_at(now).unwrap();
        let locked = repository.locked.lock().unwrap().clone();
        assert_eq!(locked.len(), 2);
        assert_eq!(locked[0].0, "policy-30");
        assert_eq!(locked[0].1, UserStatus::ExpiredLocked);
        assert_eq!(locked[0].2, UserStatus::PasswordExpiredLocked);
        assert_eq!(locked[1].0, "expired-default");
        assert_eq!(
            *repository.queried_status.lock().unwrap(),
            Some(UserStatus::ExpiredLocked)
        );
    }

    #[test]
    fn reminds_enabled_users_whose_password_expires_inside_warning_window() {
        let now = fixed_time();
        let mut expiring = expiry_user("expiring", now - TimeDelta::days(119));
        expiring.username = "expiring".to_string();
        expiring.email = "expiring@example.com".to_string();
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
            *repository.queried_status.lock().unwrap(),
            Some(UserStatus::Enabled)
        );
    }

    #[test]
    fn warns_by_sms_when_only_a_phone_is_present_and_uses_configured_days() {
        let now = fixed_time();
        let mut expiring = expiry_user("phone-user", now - TimeDelta::days(25));
        expiring.email = String::new();
        expiring.phone = "13800138000".to_string();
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
    fn warns_using_each_users_effective_validity_and_warning_days() {
        let now = fixed_time();
        let repository = Arc::new(RecordingRepository {
            users: vec![
                expiry_user("short-policy", now - TimeDelta::days(26)),
                expiry_user("default-policy", now - TimeDelta::days(26)),
                expiry_user("already-expired", now - TimeDelta::days(18)),
            ],
            settings_by_user: HashMap::from([
                (
                    "short-policy".to_string(),
                    HashMap::from([
                        (PASSWORD_POLICY_VALID_DAYS.to_string(), "30".to_string()),
                        (
                            PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS.to_string(),
                            "5".to_string(),
                        ),
                    ]),
                ),
                (
                    "already-expired".to_string(),
                    HashMap::from([
                        (PASSWORD_POLICY_VALID_DAYS.to_string(), "10".to_string()),
                        (
                            PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS.to_string(),
                            "2".to_string(),
                        ),
                    ]),
                ),
            ]),
            ..Default::default()
        });
        let mail = Arc::new(RecordingMailPublisher::default());
        let sms = Arc::new(RecordingSmsPublisher::default());
        let settings = Arc::new(MemorySettings::default());
        let task = PasswordExpireWarnTask::new(settings, repository, mail.clone(), sms);
        task.execute_at(now).unwrap();
        let calls = mail.calls.lock().unwrap().clone();
        assert_eq!(calls.len(), 1);
        assert_eq!(calls[0].1, "short-policy@example.com");
        assert_eq!(calls[0].2.get(EXPIRE_DAYS), Some(&"4".to_string()));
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
