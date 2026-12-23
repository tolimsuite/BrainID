use crate::exception::BrainIdException;
use crate::i18n::Messages;
use crate::security::password::PasswordValidator;
use crate::security::password::exception::password_invalid;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct PasswordContinuousSameCharValidator {
    repeats: usize,
}

impl PasswordContinuousSameCharValidator {
    pub fn new(repeats: usize) -> Self {
        Self { repeats }
    }

    pub fn repeats(&self) -> usize {
        self.repeats
    }
}

fn has_repeated_run(password: &str, repeats: usize) -> bool {
    if repeats == 0 {
        return !password.is_empty();
    }
    let mut previous: Option<char> = None;
    let mut run = 0usize;
    for character in password.chars() {
        if Some(character) == previous {
            run += 1;
        } else {
            previous = Some(character);
            run = 1;
        }
        if run >= repeats {
            return true;
        }
    }
    false
}

impl PasswordValidator for PasswordContinuousSameCharValidator {
    fn validate(&self, password: &str) -> Result<(), BrainIdException> {
        if has_repeated_run(password, self.repeats) {
            return Err(password_invalid(Messages::get(
                "error.support.password.repeated_characters",
                &[self.repeats.to_string()],
            )));
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_repeated_characters() {
        let validator = PasswordContinuousSameCharValidator::new(3);
        assert!(validator.validate("aaab").is_err());
        assert!(validator.validate("aabb").is_ok());
        assert!(validator.validate("Abc123!").is_ok());
    }

    #[test]
    fn counts_unicode_characters() {
        let validator = PasswordContinuousSameCharValidator::new(2);
        assert!(validator.validate("密码码").is_err());
        assert!(validator.validate("密码").is_ok());
    }
}
