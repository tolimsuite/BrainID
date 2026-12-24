pub const DEFAULT_LOGIN_LIMIT: i64 = 20;
pub const DEFAULT_OTP_SEND_LIMIT: i64 = 5;
pub const DEFAULT_OTP_VERIFY_LIMIT: i64 = 30;
pub const RATE_LIMIT_WINDOW_SECONDS: u64 = 60;

pub const ACCOUNT_PATH: &str = "/apis/brainid.tolim.cn/v1/account";
pub const FORGET_PASSWORD: &str = "/forget_password";
pub const FORGET_PASSWORD_CODE: &str = "/forget_password_code";
pub const PREPARE_FORGET_PASSWORD: &str = "/prepare_forget_password";
pub const RESET_PASSWORD: &str = "/reset_password";
pub const FORM_LOGIN: &str = "/apis/brainid.tolim.cn/v1/login";
pub const IDP_BIND_PROCESSING_URI: &str = "/apis/brainid.tolim.cn/v1/login/idp_bind_user";
pub const LOGIN_SMS_SEND: &str = "/apis/brainid.tolim.cn/v1/login/sms/send";
pub const LOGIN_MAIL_SEND: &str = "/apis/brainid.tolim.cn/v1/login/mail/send";
pub const TOKEN_ENDPOINT: &str = "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oauth2/token";
pub const AUTHORIZE_PATH_PREFIX: &str = "/apis/brainid.tolim.cn/v1/authorize/";

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum RateLimitBucket {
    Login,
    OtpSend,
    OtpVerify,
}

impl RateLimitBucket {
    pub fn name(self) -> &'static str {
        match self {
            Self::Login => "login",
            Self::OtpSend => "otp_send",
            Self::OtpVerify => "otp_verify",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct RateLimitSettings {
    pub login: i64,
    pub otp_send: i64,
    pub otp_verify: i64,
}

impl Default for RateLimitSettings {
    fn default() -> Self {
        Self {
            login: DEFAULT_LOGIN_LIMIT,
            otp_send: DEFAULT_OTP_SEND_LIMIT,
            otp_verify: DEFAULT_OTP_VERIFY_LIMIT,
        }
    }
}

impl RateLimitSettings {
    pub fn from_env() -> Self {
        Self::from_lookup(|key| brainid_support::config::var(key).ok())
    }

    pub fn from_lookup<F>(lookup: F) -> Self
    where
        F: Fn(&str) -> Option<String>,
    {
        let defaults = Self::default();
        Self {
            login: parse_limit(
                &lookup,
                &[
                    "brainid.security.rate-limit-login",
                    "BRAINID_SECURITY_RATELIMITLOGIN",
                    "BRAINID_SECURITY_RATE_LIMIT_LOGIN",
                ],
                defaults.login,
            ),
            otp_send: parse_limit(
                &lookup,
                &[
                    "brainid.security.rate-limit-otp-send",
                    "BRAINID_SECURITY_RATELIMITOTPSEND",
                    "BRAINID_SECURITY_RATE_LIMIT_OTP_SEND",
                ],
                defaults.otp_send,
            ),
            otp_verify: parse_limit(
                &lookup,
                &[
                    "brainid.security.rate-limit-otp-verify",
                    "BRAINID_SECURITY_RATELIMITOTPVERIFY",
                    "BRAINID_SECURITY_RATE_LIMIT_OTP_VERIFY",
                ],
                defaults.otp_verify,
            ),
        }
    }

    pub fn limit(&self, bucket: RateLimitBucket) -> i64 {
        match bucket {
            RateLimitBucket::Login => self.login,
            RateLimitBucket::OtpSend => self.otp_send,
            RateLimitBucket::OtpVerify => self.otp_verify,
        }
    }

    pub fn allows(&self, bucket: RateLimitBucket, count: i64) -> bool {
        count <= self.limit(bucket)
    }
}

fn parse_limit<F>(lookup: &F, names: &[&str], default: i64) -> i64
where
    F: Fn(&str) -> Option<String>,
{
    names
        .iter()
        .find_map(|name| lookup(name))
        .and_then(|value| value.trim().parse::<i64>().ok())
        .unwrap_or(default)
}

pub fn classify_rate_limit(
    method: &str,
    path: &str,
    grant_type: Option<&str>,
) -> Option<RateLimitBucket> {
    let reset_password_path = format!("{ACCOUNT_PATH}{RESET_PASSWORD}");
    if (method.eq_ignore_ascii_case("POST") && path == FORM_LOGIN)
        || (method.eq_ignore_ascii_case("PUT") && path == reset_password_path)
        || (method.eq_ignore_ascii_case("POST") && path == IDP_BIND_PROCESSING_URI)
    {
        return Some(RateLimitBucket::Login);
    }
    if method.eq_ignore_ascii_case("POST")
        && grant_type == Some("password")
        && is_token_endpoint(path)
    {
        return Some(RateLimitBucket::Login);
    }
    let otp_send = [
        ("POST", LOGIN_SMS_SEND),
        ("POST", LOGIN_MAIL_SEND),
        ("POST", "/apis/brainid.tolim.cn/v1/login/mfa/send"),
        (
            "GET",
            "/apis/brainid.tolim.cn/v1/account/forget_password_code",
        ),
    ];
    if otp_send.iter().any(|(expected_method, expected_path)| {
        method.eq_ignore_ascii_case(expected_method) && path == *expected_path
    }) {
        return Some(RateLimitBucket::OtpSend);
    }
    if method.eq_ignore_ascii_case("POST")
        && path.starts_with("/apis/brainid.tolim.cn/v1/login/otp/")
    {
        return Some(RateLimitBucket::OtpVerify);
    }
    let otp_verify = [
        ("POST", "/apis/brainid.tolim.cn/v1/login/mfa/verify"),
        (
            "POST",
            "/apis/brainid.tolim.cn/v1/account/prepare_forget_password",
        ),
        ("PUT", "/apis/brainid.tolim.cn/v1/account/forget_password"),
    ];
    if otp_verify.iter().any(|(expected_method, expected_path)| {
        method.eq_ignore_ascii_case(expected_method) && path == *expected_path
    }) {
        return Some(RateLimitBucket::OtpVerify);
    }
    None
}

pub fn is_token_endpoint(path: &str) -> bool {
    if path == "/oauth2/token" {
        return true;
    }
    let Some(rest) = path.strip_prefix(AUTHORIZE_PATH_PREFIX) else {
        return false;
    };
    let Some(app_code) = rest.strip_suffix("/oauth2/token") else {
        return false;
    };
    !app_code.is_empty() && !app_code.contains('/')
}

pub fn counter_key(key_prefix: &str, bucket: RateLimitBucket, ip: &str) -> String {
    let prefix = key_prefix.trim_end_matches(':');
    let base = if prefix.is_empty() {
        format!("rate_limit:{}", bucket.name())
    } else {
        format!("{prefix}:rate_limit:{}", bucket.name())
    };
    format!("{base}:{ip}")
}

#[cfg(test)]
mod tests {
    use super::*;

    const IP: &str = "10.0.0.1";

    fn login_path() -> String {
        FORM_LOGIN.to_string()
    }

    fn classify(method: &str, path: &str) -> Option<RateLimitBucket> {
        classify_rate_limit(method, path, None)
    }

    #[test]
    fn classifies_login_endpoints_into_the_login_bucket() {
        assert_eq!(
            classify("POST", &login_path()),
            Some(RateLimitBucket::Login)
        );
        assert_eq!(
            classify("PUT", &format!("{ACCOUNT_PATH}{RESET_PASSWORD}")),
            Some(RateLimitBucket::Login)
        );
        assert_eq!(
            classify("POST", IDP_BIND_PROCESSING_URI),
            Some(RateLimitBucket::Login)
        );
        let token_path = TOKEN_ENDPOINT.replace("{appCode}", "sample-app");
        assert_eq!(
            classify_rate_limit("POST", &token_path, Some("password")),
            Some(RateLimitBucket::Login)
        );
        assert_eq!(
            classify_rate_limit("POST", &token_path, Some("refresh_token")),
            None
        );
        assert_eq!(
            classify_rate_limit("POST", "/oauth2/token", Some("password")),
            Some(RateLimitBucket::Login)
        );
        assert_eq!(
            classify_rate_limit("POST", "/oauth2/token", Some("refresh_token")),
            None
        );
    }

    #[test]
    fn classifies_otp_send_endpoints() {
        assert_eq!(
            classify("POST", LOGIN_SMS_SEND),
            Some(RateLimitBucket::OtpSend)
        );
        assert_eq!(
            classify("POST", LOGIN_MAIL_SEND),
            Some(RateLimitBucket::OtpSend)
        );
        assert_eq!(
            classify("POST", "/apis/brainid.tolim.cn/v1/login/mfa/send"),
            Some(RateLimitBucket::OtpSend)
        );
        assert_eq!(
            classify("GET", &format!("{ACCOUNT_PATH}{FORGET_PASSWORD_CODE}")),
            Some(RateLimitBucket::OtpSend)
        );
    }

    #[test]
    fn classifies_otp_verify_endpoints() {
        assert_eq!(
            classify("POST", "/apis/brainid.tolim.cn/v1/login/otp/mail"),
            Some(RateLimitBucket::OtpVerify)
        );
        assert_eq!(
            classify("POST", "/apis/brainid.tolim.cn/v1/login/mfa/verify"),
            Some(RateLimitBucket::OtpVerify)
        );
        assert_eq!(
            classify("POST", &format!("{ACCOUNT_PATH}{PREPARE_FORGET_PASSWORD}")),
            Some(RateLimitBucket::OtpVerify)
        );
        assert_eq!(
            classify("PUT", &format!("{ACCOUNT_PATH}{FORGET_PASSWORD}")),
            Some(RateLimitBucket::OtpVerify)
        );
    }

    #[test]
    fn ignores_requests_outside_the_authentication_endpoints() {
        assert_eq!(classify("GET", "/apis/brainid.tolim.cn"), None);
        assert_eq!(classify("GET", "/apis/brainid.tolim.cn/v1/login"), None);
    }

    #[test]
    fn builds_counter_keys_from_prefix_bucket_and_ip() {
        assert_eq!(
            counter_key("brainid", RateLimitBucket::Login, IP),
            "brainid:rate_limit:login:10.0.0.1"
        );
        assert_eq!(
            counter_key("brainid", RateLimitBucket::OtpSend, IP),
            "brainid:rate_limit:otp_send:10.0.0.1"
        );
        assert_eq!(
            counter_key("brainid", RateLimitBucket::OtpVerify, IP),
            "brainid:rate_limit:otp_verify:10.0.0.1"
        );
    }

    #[test]
    fn honors_configured_limits() {
        let settings = RateLimitSettings {
            login: 1,
            otp_send: 2,
            otp_verify: 3,
        };
        assert!(settings.allows(RateLimitBucket::Login, 1));
        assert!(!settings.allows(RateLimitBucket::Login, 2));
        assert!(!settings.allows(RateLimitBucket::OtpSend, 6));
        let from_env = RateLimitSettings::from_lookup(|key| {
            (key == "BRAINID_SECURITY_RATELIMITOTPSEND").then(|| "9".to_string())
        });
        assert_eq!(from_env.otp_send, 9);
    }

    #[test]
    fn default_limits_match_the_documented_values() {
        assert_eq!(RateLimitSettings::default().login, 20);
        assert_eq!(RateLimitSettings::default().otp_send, 5);
        assert_eq!(RateLimitSettings::default().otp_verify, 30);
        assert_eq!(RATE_LIMIT_WINDOW_SECONDS, 60);
    }
}
