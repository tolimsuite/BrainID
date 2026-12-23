use std::fmt;

use serde::de::{Error as DeserializeError, Visitor};
use serde::{Deserialize, Deserializer, Serialize, Serializer};

use crate::enums::BaseEnum;
use crate::exception::BrainIdException;
use crate::i18n::Messages;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum PasswordComplexityRule {
    None,
    MustNumbersAndLetters,
    MustNumbersAndCapitalLetters,
    MustContainNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters,
    ContainAtLeastTwoOfNumbersLettersAndSpecialCharacters,
    ContainAtLeastThreeOfNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters,
}

impl PasswordComplexityRule {
    pub fn code(&self) -> &'static str {
        match self {
            Self::None => "0",
            Self::MustNumbersAndLetters => "1",
            Self::MustNumbersAndCapitalLetters => "2",
            Self::MustContainNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters => "3",
            Self::ContainAtLeastTwoOfNumbersLettersAndSpecialCharacters => "4",
            Self::ContainAtLeastThreeOfNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters => "5",
        }
    }

    pub fn message_key(&self) -> &'static str {
        match self {
            Self::None => "error.support.password.complexity.none",
            Self::MustNumbersAndLetters => "error.support.password.complexity.numbers_and_letters",
            Self::MustNumbersAndCapitalLetters => "error.support.password.complexity.numbers_and_capital_letters",
            Self::MustContainNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters => {
                "error.support.password.complexity.numbers_upper_lower_and_special"
            }
            Self::ContainAtLeastTwoOfNumbersLettersAndSpecialCharacters => {
                "error.support.password.complexity.at_least_two"
            }
            Self::ContainAtLeastThreeOfNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters => {
                "error.support.password.complexity.at_least_three"
            }
        }
    }

    pub fn description(&self) -> String {
        Messages::get0(self.message_key())
    }

    pub fn from_code(code: &str) -> Result<Self, BrainIdException> {
        match code {
            "0" => Ok(Self::None),
            "1" => Ok(Self::MustNumbersAndLetters),
            "2" => Ok(Self::MustNumbersAndCapitalLetters),
            "3" => Ok(Self::MustContainNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters),
            "4" => Ok(Self::ContainAtLeastTwoOfNumbersLettersAndSpecialCharacters),
            "5" => Ok(Self::ContainAtLeastThreeOfNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters),
            other => Err(BrainIdException::new(Messages::get(
                "error.support.password.complexity.unknown",
                &[other.to_string()],
            ))),
        }
    }
}

impl BaseEnum for PasswordComplexityRule {
    fn code(&self) -> String {
        PasswordComplexityRule::code(self).to_string()
    }

    fn desc(&self) -> String {
        self.description()
    }
}

impl fmt::Display for PasswordComplexityRule {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(PasswordComplexityRule::code(self))
    }
}

impl Serialize for PasswordComplexityRule {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        serializer.serialize_str(PasswordComplexityRule::code(self))
    }
}

impl<'de> Deserialize<'de> for PasswordComplexityRule {
    fn deserialize<D: Deserializer<'de>>(deserializer: D) -> Result<Self, D::Error> {
        struct RuleVisitor;

        impl Visitor<'_> for RuleVisitor {
            type Value = PasswordComplexityRule;

            fn expecting(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
                formatter.write_str("a password complexity rule code")
            }

            fn visit_str<E: DeserializeError>(self, value: &str) -> Result<Self::Value, E> {
                PasswordComplexityRule::from_code(value).map_err(E::custom)
            }
        }

        deserializer.deserialize_str(RuleVisitor)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::i18n::Locale;

    #[test]
    fn resolves_complexity_codes() {
        assert_eq!(
            PasswordComplexityRule::from_code("0").unwrap(),
            PasswordComplexityRule::None
        );
        assert_eq!(
            PasswordComplexityRule::from_code("5").unwrap(),
            PasswordComplexityRule::ContainAtLeastThreeOfNumbersUppercaseLettersLowercaseLettersAndSpecialCharacters
        );
        assert!(PasswordComplexityRule::from_code("9").is_err());
    }

    #[test]
    fn exposes_codes_descriptions_and_serialization() {
        let rule = PasswordComplexityRule::MustNumbersAndLetters;
        assert_eq!(rule.code(), "1");
        assert_eq!(rule.to_string(), "1");
        assert_eq!(
            rule.description(),
            Messages::get_locale(Locale::ZhCn, rule.message_key(), &[])
        );
        assert_eq!(serde_json::to_string(&rule).unwrap(), r#""1""#);
        assert_eq!(
            serde_json::from_str::<PasswordComplexityRule>(r#""1""#).unwrap(),
            rule
        );
        assert!(serde_json::from_str::<PasswordComplexityRule>(r#""9""#).is_err());
    }
}
