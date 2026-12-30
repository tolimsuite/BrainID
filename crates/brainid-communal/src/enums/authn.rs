use brainid_support::enums::BaseEnum;
use brainid_support::i18n::Messages;

use super::EnumParseError;

enum_with_code! {
    pub enum AuthenticationPolicyEffect {
        Allow => "ALLOW",
        Deny => "DENY",
    }
}

impl BaseEnum for AuthenticationPolicyEffect {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!(
            "display.authn.policy.effect.{}",
            self.code_str().to_ascii_lowercase()
        ))
    }
}

enum_with_code! {
    pub enum AuthenticationPolicyRegionScope {
        Unlimited => "UNLIMITED",
        Inside => "INSIDE",
        Outside => "OUTSIDE",
    }
}

impl BaseEnum for AuthenticationPolicyRegionScope {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!(
            "display.authn.policy.region_scope.{}",
            self.code_str().to_ascii_lowercase()
        ))
    }
}

enum_with_code! {
    pub enum AuthenticationPolicySubjectType {
        User => "USER",
        UserGroup => "USER_GROUP",
        Organization => "ORGANIZATION",
        Position => "POSITION",
    }
}

impl BaseEnum for AuthenticationPolicySubjectType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!(
            "display.authn.policy.subject_type.{}",
            self.code_str().to_ascii_lowercase()
        ))
    }
}

enum_with_code! {
    pub enum AuthenticationPolicyTimeScope {
        Unlimited => "UNLIMITED",
        Custom => "CUSTOM",
    }
}

impl BaseEnum for AuthenticationPolicyTimeScope {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!(
            "display.authn.policy.time_scope.{}",
            self.code_str().to_ascii_lowercase()
        ))
    }
}

enum_with_code! {
    pub enum AuthenticationPolicyUserScope {
        AllUsers => "ALL_USERS",
        Custom => "CUSTOM",
    }
}

impl BaseEnum for AuthenticationPolicyUserScope {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!(
            "display.authn.policy.user_scope.{}",
            self.code_str().to_ascii_lowercase()
        ))
    }
}

enum_with_code! {
    pub enum MfaMethod {
        Sms => "SMS",
        Email => "EMAIL",
        Otp => "OTP",
        Face => "FACE",
        Fingerprint => "FINGERPRINT",
    }
}

impl BaseEnum for MfaMethod {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!(
            "display.authn.mfa.method.{}",
            self.code_str().to_ascii_lowercase()
        ))
    }
}

impl MfaMethod {
    pub fn parse_storage_list(value: Option<&str>) -> Result<Vec<MfaMethod>, EnumParseError> {
        let Some(value) = value else {
            return Ok(Vec::new());
        };
        let mut methods = Vec::new();
        for token in value.split(',') {
            let token = token.trim();
            if token.is_empty() {
                continue;
            }
            let method = token.parse::<MfaMethod>()?;
            if !methods.contains(&method) {
                methods.push(method);
            }
        }
        Ok(methods)
    }

    pub fn format_storage_list(methods: &[MfaMethod]) -> Option<String> {
        let mut codes = Vec::new();
        for method in methods {
            let code = method.code_str();
            if !codes.contains(&code) {
                codes.push(code);
            }
        }
        if codes.is_empty() {
            None
        } else {
            Some(codes.join(","))
        }
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::enums::BaseEnum;
    use brainid_support::i18n::{Locale, Messages};

    use crate::enums::test_support::{assert_code_round_trip, assert_message_key};

    use super::*;

    #[test]
    fn authentication_policy_effect_round_trips_through_its_code() {
        let values = [
            AuthenticationPolicyEffect::Allow,
            AuthenticationPolicyEffect::Deny,
        ];
        assert_code_round_trip(
            &values,
            |value| value.code_str(),
            AuthenticationPolicyEffect::from_code,
        );
        assert_eq!(AuthenticationPolicyEffect::Allow.desc(), "允许");
        assert_eq!(AuthenticationPolicyEffect::Deny.desc(), "拒绝");
    }

    #[test]
    fn authentication_policy_region_scope_round_trips_through_its_code() {
        let values = [
            AuthenticationPolicyRegionScope::Unlimited,
            AuthenticationPolicyRegionScope::Inside,
            AuthenticationPolicyRegionScope::Outside,
        ];
        assert_code_round_trip(
            &values,
            |value| value.code_str(),
            AuthenticationPolicyRegionScope::from_code,
        );
        assert_eq!(AuthenticationPolicyRegionScope::Inside.desc(), "在该区域内");
    }

    #[test]
    fn authentication_policy_subject_type_round_trips_through_its_code() {
        let values = [
            AuthenticationPolicySubjectType::User,
            AuthenticationPolicySubjectType::UserGroup,
            AuthenticationPolicySubjectType::Organization,
            AuthenticationPolicySubjectType::Position,
        ];
        assert_code_round_trip(
            &values,
            |value| value.code_str(),
            AuthenticationPolicySubjectType::from_code,
        );
        assert_eq!(AuthenticationPolicySubjectType::UserGroup.desc(), "用户组");
        assert_eq!(AuthenticationPolicySubjectType::Position.desc(), "岗位");
    }

    #[test]
    fn authentication_policy_time_scope_round_trips_through_its_code() {
        let values = [
            AuthenticationPolicyTimeScope::Unlimited,
            AuthenticationPolicyTimeScope::Custom,
        ];
        assert_code_round_trip(
            &values,
            |value| value.code_str(),
            AuthenticationPolicyTimeScope::from_code,
        );
        assert_eq!(AuthenticationPolicyTimeScope::Unlimited.desc(), "无限制");
    }

    #[test]
    fn authentication_policy_user_scope_round_trips_through_its_code() {
        let values = [
            AuthenticationPolicyUserScope::AllUsers,
            AuthenticationPolicyUserScope::Custom,
        ];
        assert_code_round_trip(
            &values,
            |value| value.code_str(),
            AuthenticationPolicyUserScope::from_code,
        );
        assert_eq!(AuthenticationPolicyUserScope::AllUsers.desc(), "所有用户");
    }

    #[test]
    fn mfa_method_round_trips_through_its_code() {
        let values = [
            MfaMethod::Sms,
            MfaMethod::Email,
            MfaMethod::Otp,
            MfaMethod::Face,
            MfaMethod::Fingerprint,
        ];
        assert_code_round_trip(&values, |value| value.code_str(), MfaMethod::from_code);
        assert_eq!(MfaMethod::Otp.desc(), "OTP 口令");
        assert_eq!(MfaMethod::Face.desc(), "人脸识别");
    }

    #[test]
    fn authentication_policy_description_keys_exist_in_both_bundles() {
        for value in [
            AuthenticationPolicyEffect::Allow,
            AuthenticationPolicyEffect::Deny,
        ] {
            assert_message_key(&format!(
                "display.authn.policy.effect.{}",
                value.code_str().to_ascii_lowercase()
            ));
        }
        for value in [
            AuthenticationPolicyRegionScope::Unlimited,
            AuthenticationPolicyRegionScope::Inside,
            AuthenticationPolicyRegionScope::Outside,
        ] {
            assert_message_key(&format!(
                "display.authn.policy.region_scope.{}",
                value.code_str().to_ascii_lowercase()
            ));
        }
        for value in [
            AuthenticationPolicySubjectType::User,
            AuthenticationPolicySubjectType::UserGroup,
            AuthenticationPolicySubjectType::Organization,
            AuthenticationPolicySubjectType::Position,
        ] {
            assert_message_key(&format!(
                "display.authn.policy.subject_type.{}",
                value.code_str().to_ascii_lowercase()
            ));
        }
        for value in [
            AuthenticationPolicyTimeScope::Unlimited,
            AuthenticationPolicyTimeScope::Custom,
        ] {
            assert_message_key(&format!(
                "display.authn.policy.time_scope.{}",
                value.code_str().to_ascii_lowercase()
            ));
        }
        for value in [
            AuthenticationPolicyUserScope::AllUsers,
            AuthenticationPolicyUserScope::Custom,
        ] {
            assert_message_key(&format!(
                "display.authn.policy.user_scope.{}",
                value.code_str().to_ascii_lowercase()
            ));
        }
        for value in [
            MfaMethod::Sms,
            MfaMethod::Email,
            MfaMethod::Otp,
            MfaMethod::Face,
            MfaMethod::Fingerprint,
        ] {
            assert_message_key(&format!(
                "display.authn.mfa.method.{}",
                value.code_str().to_ascii_lowercase()
            ));
        }
    }

    #[test]
    fn mfa_method_storage_list_round_trips_codes_and_rejects_unknown_tokens() {
        assert_eq!(MfaMethod::parse_storage_list(None).unwrap(), Vec::new());
        assert_eq!(
            MfaMethod::parse_storage_list(Some(" SMS, OTP,SMS , ")).unwrap(),
            vec![MfaMethod::Sms, MfaMethod::Otp]
        );
        assert_eq!(
            MfaMethod::parse_storage_list(Some("FACE")).unwrap(),
            vec![MfaMethod::Face]
        );
        assert!(MfaMethod::parse_storage_list(Some("SMS,BOGUS")).is_err());
        assert_eq!(MfaMethod::format_storage_list(&[]), None);
        assert_eq!(
            MfaMethod::format_storage_list(&[MfaMethod::Sms, MfaMethod::Otp, MfaMethod::Sms]),
            Some("SMS,OTP".to_string())
        );
    }

    #[test]
    fn mfa_method_localizes_english_descriptions() {
        assert_eq!(
            Messages::get_locale(Locale::EnUs, "display.authn.mfa.method.sms", &[]),
            "SMS verification code"
        );
        assert_eq!(
            Messages::get_locale(Locale::EnUs, "display.authn.policy.effect.allow", &[]),
            "Allow"
        );
    }
}
