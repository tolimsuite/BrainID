use crate::exception::BrainIdException;
use crate::i18n::Messages;
use crate::security::password::PasswordValidator;
use crate::security::password::exception::password_invalid;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct PasswordLengthValidator {
    min_length: usize,
    max_length: usize,
}

impl PasswordLengthValidator {
    pub fn new(min_length: usize, max_length: usize) -> Self {
        Self {
            min_length,
            max_length,
        }
    }
}

impl PasswordValidator for PasswordLengthValidator {
    fn validate(&self, password: &str) -> Result<(), BrainIdException> {
        let length = password.chars().count();
        if length < self.min_length || length > self.max_length {
            return Err(password_invalid(Messages::get(
                "error.support.password.length",
                &[self.min_length.to_string(), self.max_length.to_string()],
            )));
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::security::password::exception::PASSWORD_INVALID;

    #[test]
    fn enforces_length_range() {
        let validator = PasswordLengthValidator::new(6, 20);
        assert!(validator.validate("abc123").is_ok());
        let error = validator.validate("abc").unwrap_err();
        assert_eq!(error.error_code(), PASSWORD_INVALID);
        assert_eq!(error.http_status(), 400);
        assert!(validator.validate("abcdefghijklmnopqrstu").is_err());
    }

    #[test]
    fn counts_unicode_code_points() {
        let validator = PasswordLengthValidator::new(3, 3);
        assert!(validator.validate("密码字").is_ok());
        assert!(validator.validate("😀😀😀").is_ok());
    }
}
