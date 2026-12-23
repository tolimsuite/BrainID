use crate::exception::BrainIdException;

pub const PASSWORD_INVALID: &str = "password_invalid";
pub const BAD_REQUEST_STATUS: u16 = 400;

pub type PasswordInvalidException = BrainIdException;

pub fn password_invalid(message: impl Into<String>) -> BrainIdException {
    BrainIdException::detailed(PASSWORD_INVALID, message, BAD_REQUEST_STATUS)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builds_a_bad_request_with_the_password_invalid_code() {
        let error = password_invalid("invalid");
        assert_eq!(error.error_code(), PASSWORD_INVALID);
        assert_eq!(error.http_status(), BAD_REQUEST_STATUS);
        assert_eq!(error.description(), "invalid");
    }
}
