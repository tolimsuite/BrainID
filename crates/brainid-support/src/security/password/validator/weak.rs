use std::collections::HashSet;

use crate::exception::BrainIdException;
use crate::i18n::Messages;
use crate::security::password::PasswordValidator;
use crate::security::password::exception::password_invalid;

#[derive(Debug, Clone, Default)]
pub struct WeakPasswordValidator {
    enabled: bool,
    weak_passwords: HashSet<String>,
}

impl WeakPasswordValidator {
    pub fn new(enabled: bool) -> Self {
        Self {
            enabled,
            weak_passwords: HashSet::new(),
        }
    }

    pub fn with_passwords<I, S>(weak_passwords: I) -> Self
    where
        I: IntoIterator<Item = S>,
        S: Into<String>,
    {
        Self {
            enabled: true,
            weak_passwords: weak_passwords.into_iter().map(Into::into).collect(),
        }
    }
}

impl PasswordValidator for WeakPasswordValidator {
    fn validate(&self, password: &str) -> Result<(), BrainIdException> {
        if self.enabled && self.weak_passwords.contains(password) {
            return Err(password_invalid(Messages::get0(
                "error.support.password.too_weak",
            )));
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_weak_password() {
        let validator = WeakPasswordValidator::with_passwords(["password"]);
        assert!(validator.validate("password").is_err());
        assert!(validator.validate("Stronger#42").is_ok());
    }

    #[test]
    fn skips_when_disabled() {
        let validator = WeakPasswordValidator::new(false);
        assert!(validator.validate("password").is_ok());
    }

    #[test]
    fn accepts_any_password_when_the_list_is_empty() {
        let validator = WeakPasswordValidator::with_passwords(Vec::<String>::new());
        assert!(validator.validate("password").is_ok());
    }
}
