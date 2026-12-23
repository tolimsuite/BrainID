use crate::exception::BrainIdException;
use crate::i18n::Messages;
use crate::security::password::PasswordValidator;
use crate::security::password::exception::password_invalid;

pub trait PasswordMatcher: Send + Sync {
    fn matches(&self, raw_password: &str, encoded_password: &str) -> bool;
}

impl<F> PasswordMatcher for F
where
    F: Fn(&str, &str) -> bool + Send + Sync,
{
    fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
        self(raw_password, encoded_password)
    }
}

pub struct HistoryPasswordValidator {
    enabled: bool,
    history_passwords: Vec<String>,
    matcher: Option<Box<dyn PasswordMatcher>>,
}

impl HistoryPasswordValidator {
    pub fn new(enabled: bool) -> Self {
        Self {
            enabled,
            history_passwords: Vec::new(),
            matcher: None,
        }
    }

    pub fn with_history<M: PasswordMatcher + 'static>(
        history_passwords: Vec<String>,
        matcher: M,
    ) -> Self {
        Self {
            enabled: true,
            history_passwords,
            matcher: Some(Box::new(matcher)),
        }
    }
}

impl PasswordValidator for HistoryPasswordValidator {
    fn validate(&self, password: &str) -> Result<(), BrainIdException> {
        if !self.enabled {
            return Ok(());
        }
        let Some(matcher) = &self.matcher else {
            return Ok(());
        };
        for history_password in &self.history_passwords {
            if matcher.matches(password, history_password) {
                return Err(password_invalid(Messages::get0(
                    "error.support.password.history_matched",
                )));
            }
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_a_password_matching_history() {
        let matcher = |raw: &str, encoded: &str| encoded == format!("encoded:{raw}");
        let validator = HistoryPasswordValidator::with_history(
            vec!["encoded:old-password".to_string()],
            matcher,
        );
        assert!(validator.validate("old-password").is_err());
        assert!(validator.validate("new-password").is_ok());
    }

    #[test]
    fn skips_when_disabled_or_without_history() {
        let matcher = |_: &str, _: &str| true;
        assert!(HistoryPasswordValidator::new(false).validate("old").is_ok());
        let validator = HistoryPasswordValidator::with_history(Vec::new(), matcher);
        assert!(validator.validate("old").is_ok());
    }
}
