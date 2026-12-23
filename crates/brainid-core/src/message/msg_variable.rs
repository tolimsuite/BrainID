pub const CLIENT_NAME: &str = "client_name";
pub const TIME: &str = "time";
pub const CLIENT_DESCRIPTION: &str = "client_description";
pub const USER_EMAIL: &str = "user_email";
pub const VERIFY_CODE: &str = "verify_code";
pub const EXPIRE_DAYS: &str = "expire_days";
pub const PASSWORD: &str = "password";
pub const TEST: &str = "test";
pub const EXPIRE_TIME_KEY: &str = "expire_time";
pub const TIME_TO_LIVE: i64 = 1;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn message_variable_names_match_legacy() {
        assert_eq!(CLIENT_NAME, "client_name");
        assert_eq!(TIME, "time");
        assert_eq!(CLIENT_DESCRIPTION, "client_description");
        assert_eq!(USER_EMAIL, "user_email");
        assert_eq!(VERIFY_CODE, "verify_code");
        assert_eq!(EXPIRE_DAYS, "expire_days");
        assert_eq!(PASSWORD, "password");
        assert_eq!(TEST, "test");
        assert_eq!(EXPIRE_TIME_KEY, "expire_time");
        assert_eq!(TIME_TO_LIVE, 1);
    }
}
