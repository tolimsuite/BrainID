pub const SECURITY_PREFIX: &str = "security.";
pub const SECURITY_BASIC_PREFIX: &str = "security.basic.";
pub const SECURITY_BASIC_SESSION_VALID_TIME: &str = "security.basic.session_valid_time";
pub const SECURITY_BASIC_SESSION_VALID_TIME_MIN: i64 = 300;
pub const SECURITY_BASIC_SESSION_VALID_TIME_MAX: i64 = 604_800;
pub const SECURITY_SESSION_MAXIMUM: &str = "security.basic.session_maximum";
pub const VERIFY_CODE_VALID_TIME: &str = "security.basic.verify_code_valid_time";
pub const SECURITY_BASIC_REMEMBER_ME_VALID_TIME: &str = "security.basic.remember_me_valid_time";
pub const SECURITY_MFA_CONFIG: &str = "security.mfa";
pub const SECURITY_DEFENSE_POLICY_PREFIX: &str = "security.defense_strategy.";
pub const SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY: &str =
    "security.defense_strategy.content";
pub const SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION: &str =
    "security.defense_strategy.login_failure_duration";
pub const SECURITY_DEFENSE_POLICY_FAILURE_COUNT: &str =
    "security.defense_strategy.login_failure_count";
pub const SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME: &str =
    "security.defense_strategy.auto_unlock_time";

pub const SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT: &str = concat!(
    "default-src 'self' data:; frame-src 'self' login.dingtalk.com",
    " passport.feishu.cn data:; frame-ancestors 'self' data:;",
    " script-src 'self' 'unsafe-inline' 'unsafe-eval' https://storage.googleapis.com",
    " sf3-cn.feishucdn.com;style-src 'self' https://fonts.googleapis.com",
    " https://cdn.jsdelivr.net 'unsafe-inline'; img-src 'self' https://img.alicdn.com",
    " https://static-legacy.dingtalk.com  https://joeschmoe.io",
    " https://api.multiavatar.com blob: data:; font-src 'self' https://fonts.gstatic.com",
    " data:; worker-src 'self' https://storage.googleapis.com blob:; "
);

pub const SECURITY_BASIC_DEFAULT_SETTINGS: &[(&str, &str)] = &[
    (SECURITY_BASIC_SESSION_VALID_TIME, "18000"),
    (SECURITY_SESSION_MAXIMUM, "-1"),
    (VERIFY_CODE_VALID_TIME, "5"),
    (SECURITY_BASIC_REMEMBER_ME_VALID_TIME, "604800"),
];

pub const SECURITY_BASIC_KEY: &[&str] = &[
    SECURITY_BASIC_SESSION_VALID_TIME,
    SECURITY_SESSION_MAXIMUM,
    SECURITY_BASIC_REMEMBER_ME_VALID_TIME,
    VERIFY_CODE_VALID_TIME,
];

pub const SECURITY_DEFENSE_POLICY_KEY: &[&str] = &[
    SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY,
    SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION,
    SECURITY_DEFENSE_POLICY_FAILURE_COUNT,
    SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME,
];

pub const SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS: &[(&str, &str)] = &[
    (
        SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY,
        SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT,
    ),
    (SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION, "5"),
    (SECURITY_DEFENSE_POLICY_FAILURE_COUNT, "3"),
    (SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME, "3"),
];

pub fn default_value(name: &str) -> Option<&'static str> {
    SECURITY_BASIC_DEFAULT_SETTINGS
        .iter()
        .chain(SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.iter())
        .find(|(key, _)| *key == name)
        .map(|(_, value)| *value)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn security_defaults_match_the_legacy_values() {
        assert_eq!(
            default_value(SECURITY_BASIC_SESSION_VALID_TIME),
            Some("18000")
        );
        assert_eq!(default_value(SECURITY_SESSION_MAXIMUM), Some("-1"));
        assert_eq!(default_value(VERIFY_CODE_VALID_TIME), Some("5"));
        assert_eq!(
            default_value(SECURITY_BASIC_REMEMBER_ME_VALID_TIME),
            Some("604800")
        );
        assert_eq!(
            default_value(SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION),
            Some("5")
        );
        assert_eq!(
            default_value(SECURITY_DEFENSE_POLICY_FAILURE_COUNT),
            Some("3")
        );
        assert_eq!(
            default_value(SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME),
            Some("3")
        );
        assert_eq!(SECURITY_BASIC_SESSION_VALID_TIME_MIN, 300);
        assert_eq!(SECURITY_BASIC_SESSION_VALID_TIME_MAX, 604_800);
    }

    #[test]
    fn default_content_security_policy_matches_the_legacy_bundle() {
        assert!(SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT.starts_with("default-src 'self' data:;"));
        assert!(
            SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT
                .contains("img-src 'self' https://img.alicdn.com")
        );
        assert!(SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT.ends_with("blob:; "));
    }

    #[test]
    fn key_lists_cover_every_defaulted_setting() {
        for (key, _) in SECURITY_BASIC_DEFAULT_SETTINGS {
            assert!(SECURITY_BASIC_KEY.contains(key));
        }
        for (key, _) in SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS {
            assert!(SECURITY_DEFENSE_POLICY_KEY.contains(key));
        }
    }
}
