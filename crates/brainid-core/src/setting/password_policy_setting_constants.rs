pub const PASSWORD_POLICY_PREFIX: &str = "password.policy.";
pub const PASSWORD_POLICY_BIGGEST_LENGTH: &str = "password.policy.password_biggest_length";
pub const PASSWORD_POLICY_LEAST_LENGTH: &str = "password.policy.password_least_length";
pub const PASSWORD_POLICY_COMPLEXITY: &str = "password.policy.password_complexity";
pub const PASSWORD_POLICY_WEAK_PASSWORD_CHECK: &str = "password.policy.weak_password_check";
pub const PASSWORD_POLICY_ACCOUNT_CHECK: &str = "password.policy.account_info_check";
pub const PASSWORD_POLICY_NOT_SAME_CHARS: &str = "password.policy.not_same_chars";
pub const PASSWORD_POLICY_HISTORY_PASSWORD_CHECK: &str = "password.policy.history_password_check";
pub const PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT: &str =
    "password.policy.history_password_check_count";
pub const PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK: &str = "password.policy.illegal_sequence_check";
pub const PASSWORD_POLICY_VALID_DAYS: &str = "password.policy.password_valid_days";
pub const PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS: &str =
    "password.policy.password_valid_warn_before_days";
pub const PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD: &str = "password.policy.custom_weak_password_lib";

pub const PASSWORD_POLICY_KEYS: &[&str] = &[
    PASSWORD_POLICY_BIGGEST_LENGTH,
    PASSWORD_POLICY_LEAST_LENGTH,
    PASSWORD_POLICY_COMPLEXITY,
    PASSWORD_POLICY_WEAK_PASSWORD_CHECK,
    PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD,
    PASSWORD_POLICY_ACCOUNT_CHECK,
    PASSWORD_POLICY_NOT_SAME_CHARS,
    PASSWORD_POLICY_HISTORY_PASSWORD_CHECK,
    PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
    PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK,
    PASSWORD_POLICY_VALID_DAYS,
    PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS,
];

pub const PASSWORD_POLICY_DEFAULT_SETTINGS: &[(&str, &str)] = &[
    (PASSWORD_POLICY_BIGGEST_LENGTH, "20"),
    (PASSWORD_POLICY_LEAST_LENGTH, "6"),
    (PASSWORD_POLICY_COMPLEXITY, "0"),
    (PASSWORD_POLICY_WEAK_PASSWORD_CHECK, "false"),
    (PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD, ""),
    (PASSWORD_POLICY_ACCOUNT_CHECK, "false"),
    (PASSWORD_POLICY_NOT_SAME_CHARS, "3"),
    (PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, "true"),
    (PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT, "5"),
    (PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK, "false"),
    (PASSWORD_POLICY_VALID_DAYS, "120"),
    (PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS, "7"),
];

pub fn default_value(name: &str) -> Option<&'static str> {
    PASSWORD_POLICY_DEFAULT_SETTINGS
        .iter()
        .find(|(key, _)| *key == name)
        .map(|(_, value)| *value)
}

#[cfg(test)]
mod tests {
    use brainid_support::security::password::PasswordComplexityRule;

    use super::*;

    #[test]
    fn policy_key_list_covers_every_defaulted_setting() {
        for (key, _) in PASSWORD_POLICY_DEFAULT_SETTINGS {
            assert!(PASSWORD_POLICY_KEYS.contains(key), "missing {key}");
        }
        assert!(PASSWORD_POLICY_KEYS.contains(&PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT));
        assert!(PASSWORD_POLICY_KEYS.contains(&PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK));
        assert_eq!(
            default_value(PASSWORD_POLICY_COMPLEXITY),
            Some(PasswordComplexityRule::None.code())
        );
    }

    #[test]
    fn password_policy_defaults_match_the_legacy_values() {
        assert_eq!(default_value(PASSWORD_POLICY_BIGGEST_LENGTH), Some("20"));
        assert_eq!(default_value(PASSWORD_POLICY_LEAST_LENGTH), Some("6"));
        assert_eq!(default_value(PASSWORD_POLICY_NOT_SAME_CHARS), Some("3"));
        assert_eq!(
            default_value(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK),
            Some("true")
        );
        assert_eq!(
            default_value(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT),
            Some("5")
        );
        assert_eq!(default_value(PASSWORD_POLICY_VALID_DAYS), Some("120"));
        assert_eq!(
            default_value(PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS),
            Some("7")
        );
        assert_eq!(
            default_value(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD),
            Some("")
        );
    }
}
