use crate::exception::BrainIdException;
use crate::i18n::Messages;
use crate::security::password::PasswordValidator;
use crate::security::password::exception::password_invalid;
use crate::util::pinyin::{get_first_spell_pinyin, get_pin_yin_head_char};

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct PasswordIncludeUserInfoValidator {
    enabled: bool,
    full_name: String,
    nick_name: String,
    username: String,
    phone: String,
    email: String,
}

fn is_not_blank(value: &str) -> bool {
    value.chars().any(|character| !character.is_whitespace())
}

impl PasswordIncludeUserInfoValidator {
    pub fn new(enabled: bool) -> Self {
        Self {
            enabled,
            ..Self::default()
        }
    }

    pub fn with_user_info(
        full_name: &str,
        nick_name: &str,
        username: &str,
        phone: &str,
        email: &str,
    ) -> Self {
        Self {
            enabled: true,
            full_name: full_name.to_string(),
            nick_name: nick_name.to_string(),
            username: username.to_string(),
            phone: phone.to_string(),
            email: email.to_string(),
        }
    }

    fn matches_pinyin(password: &str, value: &str) -> bool {
        password.contains(value)
            || password.contains(&get_first_spell_pinyin(value, true))
            || password.contains(&get_first_spell_pinyin(value, false))
            || password.contains(&get_pin_yin_head_char(value))
    }
}

impl PasswordValidator for PasswordIncludeUserInfoValidator {
    fn validate(&self, password: &str) -> Result<(), BrainIdException> {
        if !self.enabled {
            return Ok(());
        }
        if is_not_blank(&self.username) && password.contains(&self.username) {
            return Err(password_invalid(Messages::get0(
                "error.support.password.contains_username",
            )));
        }
        if is_not_blank(&self.phone) && password.contains(&self.phone) {
            return Err(password_invalid(Messages::get0(
                "error.support.password.contains_phone",
            )));
        }
        if is_not_blank(&self.full_name) && Self::matches_pinyin(password, &self.full_name) {
            return Err(password_invalid(Messages::get0(
                "error.support.password.contains_full_name",
            )));
        }
        if is_not_blank(&self.nick_name) && Self::matches_pinyin(password, &self.nick_name) {
            return Err(password_invalid(Messages::get0(
                "error.support.password.contains_nickname",
            )));
        }
        if is_not_blank(&self.email)
            && let Some(separator) = self.email.rfind('@')
            && separator > 0
            && password.contains(&self.email[..separator])
        {
            return Err(password_invalid(Messages::get0(
                "error.support.password.contains_email",
            )));
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn validator() -> PasswordIncludeUserInfoValidator {
        PasswordIncludeUserInfoValidator::with_user_info(
            "张三",
            "小明",
            "alice",
            "13800138000",
            "alice@example.com",
        )
    }

    #[test]
    fn rejects_username_and_account_fields() {
        let validator = validator();
        assert!(validator.validate("pass-alice-1").is_err());
        assert!(validator.validate("pass13800138000").is_err());
        assert!(validator.validate("passalice").is_err());
        assert!(validator.validate("passzhangsan").is_err());
        assert!(validator.validate("passxiaoming").is_err());
    }

    #[test]
    fn allows_passwords_without_user_information() {
        let validator = validator();
        assert!(validator.validate("k7m2xq9w").is_ok());
    }

    #[test]
    fn skips_when_disabled() {
        let validator = PasswordIncludeUserInfoValidator::new(false);
        assert!(validator.validate("alice").is_ok());
    }
}
