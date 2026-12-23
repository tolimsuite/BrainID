pub const FORM_LOGIN: &str = "/apis/brainid.tolim.cn/v1/login";
pub const LOGOUT_PATH: &str = "/apis/brainid.tolim.cn/v1/logout";
pub const LOGIN_PATH: &str = "/apis/brainid.tolim.cn/v1/login";
pub const REQUIRE_RESET_PASSWORD: &str = "require_reset_password";
pub const REQUIRE_MFA: &str = "require_mfa";

#[cfg(test)]
mod tests {
    use super::*;
    use crate::constant::API_PATH;

    #[test]
    fn paths_derive_from_the_shared_api_prefix() {
        assert_eq!(FORM_LOGIN, format!("{API_PATH}/login"));
        assert_eq!(LOGIN_PATH, FORM_LOGIN);
        assert_eq!(LOGOUT_PATH, format!("{API_PATH}/logout"));
    }
}
