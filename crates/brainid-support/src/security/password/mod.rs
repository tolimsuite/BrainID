pub mod enums;
pub mod exception;
pub mod generator;
pub mod legacy;
pub mod validator;
pub mod weak;

use crate::exception::BrainIdException;

pub trait PasswordValidator {
    fn validate(&self, password: &str) -> Result<(), BrainIdException>;
}

pub trait PasswordGenerator {
    fn generate_password(&self) -> String;
}

pub use enums::PasswordComplexityRule;
pub use generator::DefaultPasswordGenerator;
pub use legacy::{verify_bcrypt, verify_pbkdf2};
pub use validator::{
    HistoryPasswordValidator, PasswordComplexityRuleValidator, PasswordContinuousSameCharValidator,
    PasswordIllegalSequenceValidator, PasswordIncludeUserInfoValidator, PasswordLengthValidator,
    PasswordMatcher, WeakPasswordValidator,
};
pub use weak::{DefaultPasswordWeakLib, PasswordWeakLib};
