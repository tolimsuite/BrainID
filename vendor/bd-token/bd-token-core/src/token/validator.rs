use crate::error::{BdTokenError, BdTokenResult};
use crate::token::TokenInfo;

pub struct TokenValidator;

impl TokenValidator {
    pub fn validate(token_info: &TokenInfo) -> BdTokenResult<()> {
        if token_info.is_expired() {
            return Err(BdTokenError::TokenExpired);
        }

        Ok(())
    }

    pub fn check_format(token: &str) -> BdTokenResult<()> {
        if token.is_empty() {
            return Err(BdTokenError::TokenEmpty);
        }

        if token.len() < 8 {
            return Err(BdTokenError::TokenTooShort);
        }

        Ok(())
    }
}

impl std::fmt::Debug for TokenValidator {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("TokenValidator { .. }")
    }
}
