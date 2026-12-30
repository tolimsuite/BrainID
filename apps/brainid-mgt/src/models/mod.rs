pub mod account;
pub mod admin_role;
pub mod analysis;
pub mod app;
pub mod app_access_request;
pub mod authn;
pub mod custom_field;
pub mod identitysource;
pub mod password_policy;
pub mod position;
pub mod profile;
pub mod setting;
pub mod system_ui_config;

pub const DATE_TIME_PATTERN: &str = "%Y-%m-%d %H:%M:%S";

pub mod datetime_space {
    use chrono::NaiveDateTime;
    use serde::{Deserialize, Deserializer, Serializer};

    use super::DATE_TIME_PATTERN;

    pub fn parse(value: &str) -> Option<NaiveDateTime> {
        if let Ok(parsed) = NaiveDateTime::parse_from_str(value, DATE_TIME_PATTERN) {
            return Some(parsed);
        }
        if let Ok(parsed) = NaiveDateTime::parse_from_str(value, "%Y-%m-%dT%H:%M:%S") {
            return Some(parsed);
        }
        if let Ok(parsed) = chrono::DateTime::parse_from_rfc3339(value) {
            return Some(parsed.naive_utc());
        }
        NaiveDateTime::parse_from_str(value, "%Y-%m-%dT%H:%M:%S%.f").ok()
    }

    pub fn serialize<S>(value: &NaiveDateTime, serializer: S) -> Result<S::Ok, S::Error>
    where
        S: Serializer,
    {
        serializer.serialize_str(&value.format(DATE_TIME_PATTERN).to_string())
    }

    pub fn deserialize<'de, D>(deserializer: D) -> Result<NaiveDateTime, D::Error>
    where
        D: Deserializer<'de>,
    {
        let raw = String::deserialize(deserializer)?;
        parse(&raw).ok_or_else(|| serde::de::Error::custom(format!("invalid datetime: {raw}")))
    }

    pub mod option {
        use chrono::NaiveDateTime;
        use serde::{Deserialize, Deserializer, Serializer};

        pub fn serialize<S>(value: &Option<NaiveDateTime>, serializer: S) -> Result<S::Ok, S::Error>
        where
            S: Serializer,
        {
            match value {
                Some(value) => super::serialize(value, serializer),
                None => serializer.serialize_none(),
            }
        }

        pub fn deserialize<'de, D>(deserializer: D) -> Result<Option<NaiveDateTime>, D::Error>
        where
            D: Deserializer<'de>,
        {
            let raw = Option::<String>::deserialize(deserializer)?;
            raw.map(|value| {
                super::parse(&value)
                    .ok_or_else(|| serde::de::Error::custom(format!("invalid datetime: {value}")))
            })
            .transpose()
        }
    }
}
#[cfg(test)]
mod tests {
    use brainid_communal::enums::MessageNoticeChannel;
    use brainid_communal::enums::account::OrganizationType;
    use brainid_support::enums::BaseEnum;
    use chrono::{NaiveDate, NaiveDateTime};
    use serde_json::json;

    use crate::models::account::{
        OrganizationRootResult, UserCreateParam, UserListResult, UserResult,
    };
    use crate::services::wire::strip_nulls;

    fn datetime() -> NaiveDateTime {
        NaiveDate::from_ymd_opt(2026, 12, 22)
            .unwrap()
            .and_hms_opt(10, 30, 15)
            .unwrap()
    }

    #[test]
    fn user_result_serializes_camel_case_and_legacy_datetime_formats() {
        let result = UserResult {
            id: Some("u1".to_string()),
            username: Some("alice".to_string()),
            full_name: Some("Alice".to_string()),
            last_auth_time: Some(datetime()),
            expire_date: NaiveDate::from_ymd_opt(2027, 1, 1),
            create_time: Some(datetime()),
            ..Default::default()
        };
        let value = strip_nulls(serde_json::to_value(&result).unwrap());
        assert_eq!(value["id"], "u1");
        assert_eq!(value["fullName"], "Alice");
        assert_eq!(value["lastAuthTime"], "2026-12-22 10:30:15");
        assert_eq!(value["expireDate"], "2027-01-01");
        assert_eq!(value["createTime"], "2026-12-22T10:30:15");
        assert!(value.get("email").is_none());
        assert!(value.get("idCard").is_none());
    }

    #[test]
    fn user_result_deserializes_both_datetime_separators() {
        let value = json!({"lastAuthTime": "2026-12-22 10:30:15"});
        let parsed: UserResult = serde_json::from_value(value).unwrap();
        assert_eq!(parsed.last_auth_time, Some(datetime()));
        let value = json!({"lastAuthTime": "2026-12-22T10:30:15"});
        let parsed: UserResult = serde_json::from_value(value).unwrap();
        assert_eq!(parsed.last_auth_time, Some(datetime()));
    }

    #[test]
    fn user_create_param_parses_nested_channel_enums() {
        let param: UserCreateParam = serde_json::from_value(json!({
            "organizationId": "org-1",
            "username": "alice",
            "password": "secret",
            "fullName": "Alice",
            "expireDate": "2027-01-01",
            "passwordInitializeConfig": {
                "enableNotice": true,
                "noticeChannels": ["mail", "sms"]
            }
        }))
        .unwrap();
        assert_eq!(param.organization_id.as_deref(), Some("org-1"));
        let config = param.password_initialize_config.unwrap();
        assert_eq!(config.enable_notice, Some(true));
        assert_eq!(
            config.notice_channels,
            vec![MessageNoticeChannel::Mail, MessageNoticeChannel::Sms]
        );
    }

    #[test]
    fn organization_root_result_uses_is_leaf_name() {
        let value = serde_json::to_value(OrganizationRootResult {
            is_leaf: Some(true),
            r#type: Some(OrganizationType::Department.desc()),
            ..Default::default()
        })
        .unwrap();
        assert_eq!(value["isLeaf"], true);
        assert_eq!(value["type"], OrganizationType::Department.desc());
    }

    #[test]
    fn user_list_result_renders_numeric_auth_total() {
        let value = serde_json::to_value(UserListResult {
            auth_total: Some(7),
            last_update_password_time: Some(datetime()),
            ..Default::default()
        })
        .unwrap();
        assert_eq!(value["authTotal"], 7);
        assert_eq!(value["lastUpdatePasswordTime"], "2026-12-22T10:30:15");
    }

    #[test]
    fn authentication_policy_result_serializes_quoted_enum_codes_and_instants() {
        use crate::models::authn::AuthenticationPolicyResult;
        use brainid_communal::enums::authn::{
            AuthenticationPolicyEffect, AuthenticationPolicyRegionScope,
            AuthenticationPolicyTimeScope, AuthenticationPolicyUserScope,
        };
        let instant = chrono::DateTime::parse_from_rfc3339("2026-12-22T02:30:15Z")
            .unwrap()
            .with_timezone(&chrono::Utc);
        let result = AuthenticationPolicyResult {
            id: Some("p-1".to_string()),
            name: Some("Office".to_string()),
            effect: Some(AuthenticationPolicyEffect::Allow),
            user_scope: Some(AuthenticationPolicyUserScope::AllUsers),
            time_scope: Some(AuthenticationPolicyTimeScope::Custom),
            start_time: Some(instant),
            region_scope: Some(AuthenticationPolicyRegionScope::Inside),
            require_mfa: Some(true),
            mfa_methods: vec![
                brainid_communal::enums::authn::MfaMethod::Sms,
                brainid_communal::enums::authn::MfaMethod::Otp,
            ],
            enabled: Some(true),
            ..Default::default()
        };
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["effect"], "ALLOW");
        assert_eq!(value["userScope"], "ALL_USERS");
        assert_eq!(value["timeScope"], "CUSTOM");
        assert_eq!(value["regionScope"], "INSIDE");
        assert_eq!(value["startTime"], "2026-12-22T02:30:15Z");
        assert_eq!(value["requireMfa"], true);
        assert_eq!(value["mfaMethods"], json!(["SMS", "OTP"]));
        assert_eq!(value["subjects"], json!([]));

        let param: crate::models::authn::AuthenticationPolicySaveParam =
            serde_json::from_value(json!({
                "name": "Office",
                "mfaMethods": ["EMAIL", "OTP"]
            }))
            .unwrap();
        assert_eq!(
            param.mfa_methods,
            vec![
                brainid_communal::enums::authn::MfaMethod::Email,
                brainid_communal::enums::authn::MfaMethod::Otp
            ]
        );
    }

    #[test]
    fn app_get_result_serializes_group_ids_and_scope_sets() {
        use crate::models::app::AppGetResult;
        use std::collections::BTreeSet;
        let mut scopes = BTreeSet::new();
        scopes.insert("user:read".to_string());
        let result = AppGetResult {
            id: Some("app-1".to_string()),
            group_ids: Some(vec!["g1".to_string()]),
            open_api_scopes: Some(scopes),
            ..Default::default()
        };
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["groupIds"], json!(["g1"]));
        assert_eq!(value["openApiScopes"], json!(["user:read"]));
    }
}
