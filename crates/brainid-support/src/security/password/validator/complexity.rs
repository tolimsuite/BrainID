use std::sync::OnceLock;

use crate::exception::BrainIdException;
use crate::security::password::PasswordValidator;
use crate::security::password::enums::PasswordComplexityRule;
use crate::security::password::exception::password_invalid;

const UPPERCASE: &str = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
const LOWERCASE: &str = "abcdefghijklmnopqrstuvwxyz";
const DIGIT: &str = "0123456789";

fn push_range(characters: &mut String, start: u32, end: u32) {
    for code in start..=end {
        if let Some(character) = char::from_u32(code) {
            characters.push(character);
        }
    }
}

fn special_characters() -> &'static str {
    static SPECIAL: OnceLock<String> = OnceLock::new();
    SPECIAL.get_or_init(|| {
        let mut characters = String::from("!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~");
        push_range(&mut characters, 0x2013, 0x2015);
        push_range(&mut characters, 0x2017, 0x201E);
        for code in [
            0x2020, 0x2021, 0x2022, 0x2026, 0x2030, 0x2032, 0x2033, 0x2039, 0x203A, 0x203C, 0x203E,
            0x2044, 0x204A,
        ] {
            if let Some(character) = char::from_u32(code) {
                characters.push(character);
            }
        }
        push_range(&mut characters, 0x20A0, 0x20BE);
        push_range(&mut characters, 0x00A1, 0x00BF);
        push_range(&mut characters, 0x00D7, 0x00D7);
        push_range(&mut characters, 0x00F7, 0x00F7);
        characters
    })
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct PasswordComplexityRuleValidator {
    rule: PasswordComplexityRule,
}

impl PasswordComplexityRuleValidator {
    pub fn new(rule: PasswordComplexityRule) -> Self {
        Self { rule }
    }

    pub fn rule(&self) -> PasswordComplexityRule {
        self.rule
    }
}

fn count(password: &str, characters: &str) -> usize {
    password
        .chars()
        .filter(|character| characters.contains(*character))
        .count()
}

fn alphabetic_count(password: &str) -> usize {
    count(password, UPPERCASE) + count(password, LOWERCASE)
}

fn satisfies(password: &str, rule: PasswordComplexityRule) -> bool {
    match rule {
        PasswordComplexityRule::None => true,
        PasswordComplexityRule::MustNumbersAndLetters => {
            count(password, DIGIT) >= 1 && alphabetic_count(password) >= 1
        }
        PasswordComplexityRule::MustNumbersAndCapitalLetters => {
            count(password, DIGIT) >= 1 && count(password, UPPERCASE) >= 1
        }
        PasswordComplexityRule::MustContainNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters => {
            count(password, DIGIT) >= 1
                && count(password, UPPERCASE) >= 1
                && count(password, LOWERCASE) >= 1
                && count(password, special_characters()) >= 1
        }
        PasswordComplexityRule::ContainAtLeastTwoOfNumbersLettersAndSpecialCharacters => {
            letter_classes_present(password) >= 2
        }
        PasswordComplexityRule::ContainAtLeastThreeOfNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters => {
            classes_present(password) >= 3
        }
    }
}

fn classes_present(password: &str) -> usize {
    [
        count(password, DIGIT) > 0,
        count(password, special_characters()) > 0,
        count(password, LOWERCASE) > 0,
        count(password, UPPERCASE) > 0,
    ]
    .into_iter()
    .filter(|present| *present)
    .count()
}

fn letter_classes_present(password: &str) -> usize {
    [
        count(password, DIGIT) > 0,
        alphabetic_count(password) > 0,
        count(password, special_characters()) > 0,
    ]
    .into_iter()
    .filter(|present| *present)
    .count()
}

impl PasswordValidator for PasswordComplexityRuleValidator {
    fn validate(&self, password: &str) -> Result<(), BrainIdException> {
        if self.rule == PasswordComplexityRule::None || satisfies(password, self.rule) {
            return Ok(());
        }
        Err(password_invalid(self.rule.description()))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn enforces_numbers_and_letters() {
        let validator =
            PasswordComplexityRuleValidator::new(PasswordComplexityRule::MustNumbersAndLetters);
        assert!(validator.validate("abc123").is_ok());
        assert!(validator.validate("abcdef").is_err());
        assert!(validator.validate("123456").is_err());
    }

    #[test]
    fn enforces_numbers_and_capital_letters() {
        let validator = PasswordComplexityRuleValidator::new(
            PasswordComplexityRule::MustNumbersAndCapitalLetters,
        );
        assert!(validator.validate("Abc1").is_ok());
        assert!(validator.validate("abc1").is_err());
        assert!(validator.validate("ABC").is_err());
    }

    #[test]
    fn enforces_alphabetical_digit_and_special() {
        let validator = PasswordComplexityRuleValidator::new(
            PasswordComplexityRule::MustContainNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters,
        );
        assert!(validator.validate("Abc1!").is_ok());
        assert!(validator.validate("abc1!").is_err());
        assert!(validator.validate("ABC1!").is_err());
        assert!(validator.validate("abc1").is_err());
        assert!(validator.validate("abc!").is_err());
    }

    #[test]
    fn enforces_character_class_characteristics() {
        let two = PasswordComplexityRuleValidator::new(
            PasswordComplexityRule::ContainAtLeastTwoOfNumbersLettersAndSpecialCharacters,
        );
        assert!(two.validate("abc123").is_ok());
        assert!(two.validate("abc!").is_ok());
        assert!(two.validate("123!").is_ok());
        assert!(two.validate("aA").is_err());
        assert!(two.validate("ABC").is_err());
        assert!(two.validate("abcdef").is_err());
        let three = PasswordComplexityRuleValidator::new(
            PasswordComplexityRule::ContainAtLeastThreeOfNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters,
        );
        assert!(three.validate("Abc1!").is_ok());
        assert!(three.validate("abc1!").is_ok());
        assert!(three.validate("ABC1").is_err());
        assert!(three.validate("aA").is_err());
        assert!(three.validate("abc1").is_err());
    }

    #[test]
    fn accepts_every_password_for_none() {
        let validator = PasswordComplexityRuleValidator::new(PasswordComplexityRule::None);
        assert!(validator.validate("").is_ok());
        assert!(validator.validate("a").is_ok());
    }
}
