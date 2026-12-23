use std::sync::Arc;

use brainid_support::security::password::{
    HistoryPasswordValidator, PasswordComplexityRule, PasswordComplexityRuleValidator,
    PasswordContinuousSameCharValidator, PasswordIllegalSequenceValidator,
    PasswordIncludeUserInfoValidator, PasswordLengthValidator, PasswordMatcher, PasswordValidator,
    PasswordWeakLib, WeakPasswordValidator,
};

use crate::error::CoreError;
use crate::setting::password_policy_setting_constants::{
    PASSWORD_POLICY_ACCOUNT_CHECK, PASSWORD_POLICY_BIGGEST_LENGTH, PASSWORD_POLICY_COMPLEXITY,
    PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD, PASSWORD_POLICY_DEFAULT_SETTINGS,
    PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
    PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK, PASSWORD_POLICY_LEAST_LENGTH,
    PASSWORD_POLICY_NOT_SAME_CHARS, PASSWORD_POLICY_WEAK_PASSWORD_CHECK,
};
use crate::setting::{SettingRepository, parse_bool, parse_usize_setting, value_or_default};

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct UserInfo {
    pub id: Option<String>,
    pub username: String,
    pub full_name: String,
    pub nick_name: String,
    pub phone: String,
    pub email: String,
}

pub trait UserRepository: Send + Sync {
    fn find_by_id(&self, user_id: &str) -> Result<Option<UserInfo>, CoreError>;
}

pub trait UserHistoryPasswordRepository: Send + Sync {
    fn find_latest_passwords(&self, user_id: &str, limit: usize) -> Result<Vec<String>, CoreError>;
}

struct SharedPasswordMatcher(Arc<dyn PasswordMatcher>);

impl PasswordMatcher for SharedPasswordMatcher {
    fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
        self.0.matches(raw_password, encoded_password)
    }
}

pub struct DefaultPasswordPolicyManager {
    providers: Vec<Box<dyn PasswordValidator + Send + Sync>>,
    user_repository: Arc<dyn UserRepository>,
    user_history_password_repository: Arc<dyn UserHistoryPasswordRepository>,
    setting_repository: Arc<dyn SettingRepository>,
    password_matcher: Arc<dyn PasswordMatcher>,
}

fn setting_value(repository: &dyn SettingRepository, name: &str) -> Result<String, CoreError> {
    value_or_default(repository, name, PASSWORD_POLICY_DEFAULT_SETTINGS)
}

fn bool_setting(repository: &dyn SettingRepository, name: &str) -> Result<bool, CoreError> {
    Ok(parse_bool(&setting_value(repository, name)?))
}

fn usize_setting(repository: &dyn SettingRepository, name: &str) -> Result<usize, CoreError> {
    let value = setting_value(repository, name)?;
    parse_usize_setting(name, &value)
}

impl DefaultPasswordPolicyManager {
    pub fn new(
        user_repository: Arc<dyn UserRepository>,
        user_history_password_repository: Arc<dyn UserHistoryPasswordRepository>,
        setting_repository: Arc<dyn SettingRepository>,
        password_weak_lib: Arc<dyn PasswordWeakLib + Send + Sync>,
        password_matcher: Arc<dyn PasswordMatcher>,
    ) -> Result<Self, CoreError> {
        let illegal_sequence_enabled = bool_setting(
            setting_repository.as_ref(),
            PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK,
        )?;
        let repeated_characters =
            usize_setting(setting_repository.as_ref(), PASSWORD_POLICY_NOT_SAME_CHARS)?;
        let least_length =
            usize_setting(setting_repository.as_ref(), PASSWORD_POLICY_LEAST_LENGTH)?;
        let biggest_length =
            usize_setting(setting_repository.as_ref(), PASSWORD_POLICY_BIGGEST_LENGTH)?;
        let complexity_code =
            setting_value(setting_repository.as_ref(), PASSWORD_POLICY_COMPLEXITY)?;
        let complexity_rule =
            PasswordComplexityRule::from_code(&complexity_code).map_err(CoreError::from)?;
        let weak_password_validator = if bool_setting(
            setting_repository.as_ref(),
            PASSWORD_POLICY_WEAK_PASSWORD_CHECK,
        )? {
            let mut weak_passwords = Vec::new();
            if let Some(custom) =
                setting_repository.find_by_name(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD)?
            {
                weak_passwords.extend(custom.split(',').map(str::to_string));
            }
            weak_passwords.extend(password_weak_lib.word_list());
            WeakPasswordValidator::with_passwords(weak_passwords)
        } else {
            WeakPasswordValidator::new(false)
        };
        let providers: Vec<Box<dyn PasswordValidator + Send + Sync>> = vec![
            Box::new(PasswordIllegalSequenceValidator::new(
                illegal_sequence_enabled,
            )),
            Box::new(PasswordContinuousSameCharValidator::new(
                repeated_characters,
            )),
            Box::new(PasswordLengthValidator::new(least_length, biggest_length)),
            Box::new(PasswordComplexityRuleValidator::new(complexity_rule)),
            Box::new(weak_password_validator),
        ];
        Ok(Self {
            providers,
            user_repository,
            user_history_password_repository,
            setting_repository,
            password_matcher,
        })
    }

    pub fn validate_for_user(&self, user: &UserInfo, password: &str) -> Result<(), CoreError> {
        let user_info_validator = if self.is_account_info_check_enabled()? {
            PasswordIncludeUserInfoValidator::with_user_info(
                &user.full_name,
                &user.nick_name,
                &user.username,
                &user.phone,
                &user.email,
            )
        } else {
            PasswordIncludeUserInfoValidator::new(false)
        };
        let history_validator = match user.id.as_deref() {
            Some(user_id) if !user_id.trim().is_empty() => {
                Some(self.history_password_validator(user_id)?)
            }
            _ => None,
        };
        self.validate_providers(password)?;
        user_info_validator.validate(password)?;
        if let Some(validator) = &history_validator {
            validator.validate(password)?;
        }
        Ok(())
    }

    pub fn validate_by_user_id(&self, user_id: &str, password: &str) -> Result<(), CoreError> {
        let user_info_validator = self.user_info_validator_by_id(user_id)?;
        let history_validator = self.history_password_validator(user_id)?;
        self.validate_providers(password)?;
        user_info_validator.validate(password)?;
        history_validator.validate(password)?;
        Ok(())
    }

    fn validate_providers(&self, password: &str) -> Result<(), CoreError> {
        for validator in &self.providers {
            validator.validate(password)?;
        }
        Ok(())
    }

    fn is_account_info_check_enabled(&self) -> Result<bool, CoreError> {
        bool_setting(
            self.setting_repository.as_ref(),
            PASSWORD_POLICY_ACCOUNT_CHECK,
        )
    }

    fn user_info_validator_by_id(
        &self,
        user_id: &str,
    ) -> Result<PasswordIncludeUserInfoValidator, CoreError> {
        if !self.is_account_info_check_enabled()? {
            return Ok(PasswordIncludeUserInfoValidator::new(false));
        }
        match self.user_repository.find_by_id(user_id)? {
            Some(user) => Ok(PasswordIncludeUserInfoValidator::with_user_info(
                &user.full_name,
                &user.nick_name,
                &user.username,
                &user.phone,
                &user.email,
            )),
            None => Ok(PasswordIncludeUserInfoValidator::new(false)),
        }
    }

    fn history_password_validator(
        &self,
        user_id: &str,
    ) -> Result<HistoryPasswordValidator, CoreError> {
        if !bool_setting(
            self.setting_repository.as_ref(),
            PASSWORD_POLICY_HISTORY_PASSWORD_CHECK,
        )? {
            return Ok(HistoryPasswordValidator::new(false));
        }
        let count = usize_setting(
            self.setting_repository.as_ref(),
            PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
        )?;
        let history = self
            .user_history_password_repository
            .find_latest_passwords(user_id, count)?;
        Ok(HistoryPasswordValidator::with_history(
            history,
            SharedPasswordMatcher(self.password_matcher.clone()),
        ))
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use brainid_support::i18n::{Locale, Messages};

    use super::*;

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

    struct EmptyWeakLib;

    impl PasswordWeakLib for EmptyWeakLib {
        fn word_list(&self) -> Vec<String> {
            Vec::new()
        }

        fn word_exists(&self, _word: &str) -> bool {
            false
        }
    }

    #[derive(Default)]
    struct RecordingUserRepository {
        user: Option<UserInfo>,
        calls: Mutex<Vec<String>>,
    }

    impl UserRepository for RecordingUserRepository {
        fn find_by_id(&self, user_id: &str) -> Result<Option<UserInfo>, CoreError> {
            self.calls.lock().unwrap().push(user_id.to_string());
            Ok(self.user.clone())
        }
    }

    struct RecordingHistoryRepository {
        passwords: Vec<String>,
        calls: Mutex<Vec<(String, usize)>>,
    }

    impl UserHistoryPasswordRepository for RecordingHistoryRepository {
        fn find_latest_passwords(
            &self,
            user_id: &str,
            limit: usize,
        ) -> Result<Vec<String>, CoreError> {
            self.calls
                .lock()
                .unwrap()
                .push((user_id.to_string(), limit));
            Ok(self.passwords.clone())
        }
    }

    fn password_matcher() -> Arc<dyn PasswordMatcher> {
        Arc::new(|raw: &str, encoded: &str| raw == encoded)
    }

    fn manager(
        settings: Arc<MemorySettings>,
        users: Arc<RecordingUserRepository>,
        history: Arc<RecordingHistoryRepository>,
    ) -> DefaultPasswordPolicyManager {
        DefaultPasswordPolicyManager::new(
            users,
            history,
            settings,
            Arc::new(EmptyWeakLib),
            password_matcher(),
        )
        .unwrap()
    }

    fn default_mocks(
        settings: MemorySettings,
    ) -> (
        Arc<MemorySettings>,
        Arc<RecordingUserRepository>,
        Arc<RecordingHistoryRepository>,
    ) {
        (
            Arc::new(settings),
            Arc::new(RecordingUserRepository::default()),
            Arc::new(RecordingHistoryRepository {
                passwords: Vec::new(),
                calls: Mutex::new(Vec::new()),
            }),
        )
    }

    #[test]
    fn account_info_check_validates_a_new_user_without_looking_them_up_by_id() {
        let (settings, users, history) = default_mocks(MemorySettings::with(&[
            (PASSWORD_POLICY_ACCOUNT_CHECK, "true"),
            (PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, "false"),
        ]));
        let manager = manager(settings, users.clone(), history);
        let new_user = UserInfo {
            username: "alice".to_string(),
            full_name: "Alice Doe".to_string(),
            ..UserInfo::default()
        };
        let error = manager
            .validate_for_user(&new_user, "alice-pass")
            .unwrap_err();
        assert_eq!(
            error.as_brain_id().map(|exception| exception.error_code()),
            Some("password_invalid")
        );
        assert!(users.calls.lock().unwrap().is_empty());
    }

    #[test]
    fn account_info_check_allows_a_new_user_password_without_user_info() {
        let (settings, users, history) = default_mocks(MemorySettings::with(&[
            (PASSWORD_POLICY_ACCOUNT_CHECK, "true"),
            (PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, "false"),
        ]));
        let manager = manager(settings, users.clone(), history);
        let new_user = UserInfo {
            username: "alice".to_string(),
            full_name: "Alice Doe".to_string(),
            ..UserInfo::default()
        };
        manager.validate_for_user(&new_user, "k7m2xq9w").unwrap();
        assert!(users.calls.lock().unwrap().is_empty());
    }

    #[test]
    fn custom_weak_passwords_are_read_from_the_comma_separated_setting() {
        let (settings, users, history) = default_mocks(MemorySettings::with(&[
            (PASSWORD_POLICY_WEAK_PASSWORD_CHECK, "true"),
            (
                PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD,
                "weakpassword1,weakpassword2",
            ),
            (PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, "false"),
        ]));
        let manager = manager(settings, users, history);
        let user = UserInfo {
            id: Some("user-1".to_string()),
            ..UserInfo::default()
        };
        let error = manager
            .validate_for_user(&user, "weakpassword2")
            .unwrap_err();
        let exception = error.as_brain_id().unwrap();
        assert_eq!(exception.error_code(), "password_invalid");
        assert_eq!(
            exception.description(),
            Messages::get_locale(Locale::ZhCn, "error.support.password.too_weak", &[])
        );
        manager.validate_for_user(&user, "k7m2xq9w").unwrap();
    }

    #[test]
    fn user_id_validation_uses_configured_history_count_and_matcher() {
        let (settings, users, _) = default_mocks(MemorySettings::with(&[
            (PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, "true"),
            (PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT, "2"),
        ]));
        let history = Arc::new(RecordingHistoryRepository {
            passwords: vec!["oldpassword".to_string()],
            calls: Mutex::new(Vec::new()),
        });
        let manager = manager(settings, users, history.clone());
        let error = manager
            .validate_by_user_id("user-1", "oldpassword")
            .unwrap_err();
        assert_eq!(
            error.as_brain_id().map(|exception| exception.error_code()),
            Some("password_invalid")
        );
        assert_eq!(
            history.calls.lock().unwrap().as_slice(),
            &[("user-1".to_string(), 2)]
        );
    }

    #[test]
    fn account_info_check_looks_up_the_user_when_validating_by_user_id() {
        let (settings, _, history) = default_mocks(MemorySettings::with(&[
            (PASSWORD_POLICY_ACCOUNT_CHECK, "true"),
            (PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, "false"),
        ]));
        let users = Arc::new(RecordingUserRepository {
            user: Some(UserInfo {
                username: "alice".to_string(),
                ..UserInfo::default()
            }),
            calls: Mutex::new(Vec::new()),
        });
        let manager = manager(settings, users.clone(), history);
        assert!(manager.validate_by_user_id("user-1", "alice-pass").is_err());
        assert_eq!(users.calls.lock().unwrap().as_slice(), ["user-1"]);
    }

    #[test]
    fn invalid_numeric_setting_fails_policy_construction() {
        let (settings, users, history) = default_mocks(MemorySettings::with(&[(
            PASSWORD_POLICY_LEAST_LENGTH,
            "abc",
        )]));
        let result = DefaultPasswordPolicyManager::new(
            users,
            history,
            settings,
            Arc::new(EmptyWeakLib),
            password_matcher(),
        );
        assert!(matches!(result, Err(CoreError::InvalidSetting { .. })));
    }

    #[test]
    fn defaults_enforce_length_and_allow_a_strong_password() {
        let (settings, users, history) = default_mocks(MemorySettings::with(&[]));
        let manager = manager(settings, users, history);
        let user = UserInfo {
            id: Some("user-1".to_string()),
            ..UserInfo::default()
        };
        assert!(manager.validate_for_user(&user, "abc").is_err());
        manager.validate_for_user(&user, "k7m2xq9w").unwrap();
    }
}
