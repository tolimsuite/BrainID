use brainid_support::repository::base::BaseEntity;
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};

use crate::enums::authn::{
    AuthenticationPolicyEffect, AuthenticationPolicyRegionScope, AuthenticationPolicySubjectType,
    AuthenticationPolicyTimeScope, AuthenticationPolicyUserScope, MfaMethod,
};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthenticationPolicyEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub name: Option<String>,
    pub priority: Option<i32>,
    pub effect: Option<AuthenticationPolicyEffect>,
    pub user_scope: Option<AuthenticationPolicyUserScope>,
    pub time_scope: Option<AuthenticationPolicyTimeScope>,
    pub start_time: Option<DateTime<Utc>>,
    pub end_time: Option<DateTime<Utc>>,
    pub region_scope: Option<AuthenticationPolicyRegionScope>,
    pub require_mfa: Option<bool>,
    #[serde(default)]
    pub mfa_methods: Vec<MfaMethod>,
    pub enabled: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthenticationPolicyRegionEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub policy_id: Option<String>,
    pub region_code: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthenticationPolicySubjectEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub policy_id: Option<String>,
    pub subject_type: Option<AuthenticationPolicySubjectType>,
    pub subject_id: Option<String>,
    pub excluded: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentityProviderEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub name: Option<String>,
    pub code: Option<String>,
    pub r#type: Option<String>,
    pub category: Option<String>,
    pub config: Option<String>,
    pub enabled: Option<bool>,
    pub displayed: Option<bool>,
}

impl IdentityProviderEntity {
    pub const CATEGORY_FIELD_NAME: &'static str = "category";
    pub const NAME_FIELD_NAME: &'static str = "name";
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserMfaCredentialEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub user_id: Option<String>,
    pub method: Option<MfaMethod>,
    pub secret: Option<String>,
    pub last_used_step: Option<i64>,
    pub enabled: Option<bool>,
}

#[cfg(test)]
mod tests {
    use chrono::TimeZone;

    use super::*;

    #[test]
    fn authentication_policy_entity_serializes_instants_and_enum_fields() {
        let start = Utc
            .with_ymd_and_hms(2026, 12, 22, 2, 30, 15)
            .single()
            .expect("valid instant");
        let entity = AuthenticationPolicyEntity {
            name: Some("Office hours".to_string()),
            priority: Some(10),
            effect: Some(AuthenticationPolicyEffect::Allow),
            user_scope: Some(AuthenticationPolicyUserScope::AllUsers),
            time_scope: Some(AuthenticationPolicyTimeScope::Custom),
            start_time: Some(start),
            region_scope: Some(AuthenticationPolicyRegionScope::Inside),
            require_mfa: Some(true),
            mfa_methods: vec![MfaMethod::Sms, MfaMethod::Otp],
            enabled: Some(true),
            ..AuthenticationPolicyEntity::default()
        };
        let json = serde_json::to_value(&entity).expect("policy serializes");
        assert_eq!(json["effect"], "ALLOW");
        assert_eq!(json["userScope"], "ALL_USERS");
        assert_eq!(json["timeScope"], "CUSTOM");
        assert_eq!(json["regionScope"], "INSIDE");
        assert_eq!(json["startTime"], "2026-12-22T02:30:15Z");
        assert_eq!(json["requireMfa"], true);
        assert_eq!(json["mfaMethods"], serde_json::json!(["SMS", "OTP"]));
        let decoded: AuthenticationPolicyEntity =
            serde_json::from_value(json).expect("policy deserializes");
        assert_eq!(decoded, entity);
    }

    #[test]
    fn policy_subject_and_region_entities_serialize_camel_case_fields() {
        let subject = AuthenticationPolicySubjectEntity {
            policy_id: Some("policy-1".to_string()),
            subject_type: Some(AuthenticationPolicySubjectType::Organization),
            subject_id: Some("org-1".to_string()),
            excluded: Some(true),
            ..AuthenticationPolicySubjectEntity::default()
        };
        let json = serde_json::to_value(&subject).expect("subject serializes");
        assert_eq!(json["policyId"], "policy-1");
        assert_eq!(json["subjectType"], "ORGANIZATION");
        assert_eq!(json["subjectId"], "org-1");
        assert_eq!(json["excluded"], true);

        let region = AuthenticationPolicyRegionEntity {
            policy_id: Some("policy-1".to_string()),
            region_code: Some("CN-44".to_string()),
            ..AuthenticationPolicyRegionEntity::default()
        };
        let json = serde_json::to_value(&region).expect("region serializes");
        assert_eq!(json["policyId"], "policy-1");
        assert_eq!(json["regionCode"], "CN-44");
    }

    #[test]
    fn identity_provider_and_mfa_credential_entities_serialize_camel_case_fields() {
        let provider = IdentityProviderEntity {
            r#type: Some("dingtalk".to_string()),
            category: Some("social".to_string()),
            config: Some("{}".to_string()),
            displayed: Some(true),
            ..IdentityProviderEntity::default()
        };
        let json = serde_json::to_value(&provider).expect("provider serializes");
        assert_eq!(json["type"], "dingtalk");
        assert_eq!(json["category"], "social");
        assert_eq!(json["config"], "{}");
        assert_eq!(json["displayed"], true);
        assert_eq!(IdentityProviderEntity::CATEGORY_FIELD_NAME, "category");
        assert_eq!(IdentityProviderEntity::NAME_FIELD_NAME, "name");

        let credential = UserMfaCredentialEntity {
            user_id: Some("user-1".to_string()),
            method: Some(MfaMethod::Otp),
            last_used_step: Some(123_456),
            enabled: Some(true),
            ..UserMfaCredentialEntity::default()
        };
        let json = serde_json::to_value(&credential).expect("credential serializes");
        assert_eq!(json["userId"], "user-1");
        assert_eq!(json["method"], "OTP");
        assert_eq!(json["lastUsedStep"], 123_456);
        assert_eq!(json["enabled"], true);
    }
}
