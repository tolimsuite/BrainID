use brainid_support::repository::base::BaseEntity;
use brainid_support::security::userdetails::UserType;
use chrono::{NaiveDate, NaiveDateTime};
use serde::{Deserialize, Serialize};

use crate::enums::UserStatus;
use crate::enums::account::{OrganizationType, UserIdType};

pub mod query;
pub mod row;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OrganizationEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub name: Option<String>,
    pub code: Option<String>,
    pub r#type: Option<OrganizationType>,
    pub parent_id: Option<String>,
    pub path: Option<String>,
    pub display_path: Option<String>,
    pub external_id: Option<String>,
    pub data_origin: Option<String>,
    pub identity_source_id: Option<String>,
    pub order: Option<i64>,
    pub leaf: Option<bool>,
    pub enabled: Option<bool>,
    pub custom_fields: Option<serde_json::Map<String, serde_json::Value>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OrganizationMemberEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub org_id: Option<String>,
    pub user_id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct ThirdPartyUserEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub open_id: Option<String>,
    pub union_id: Option<String>,
    pub idp_id: Option<String>,
    pub idp_type: Option<String>,
    pub email: Option<String>,
    pub state_code: Option<String>,
    pub mobile: Option<String>,
    pub nick_name: Option<String>,
    pub avatar_url: Option<String>,
    pub addition_info: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserDetailEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub user_id: Option<String>,
    pub id_type: Option<UserIdType>,
    pub id_card: Option<String>,
    pub website: Option<String>,
    pub address: Option<String>,
}

#[derive(Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub username: Option<String>,
    pub user_type: Option<UserType>,
    pub password: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub phone_area_code: Option<String>,
    pub full_name: Option<String>,
    pub nick_name: Option<String>,
    pub avatar: Option<String>,
    pub status: Option<UserStatus>,
    pub data_origin: Option<String>,
    pub identity_source_id: Option<String>,
    pub email_verified: Option<bool>,
    pub phone_verified: Option<bool>,
    pub auth_total: Option<i64>,
    pub last_auth_ip: Option<String>,
    pub last_auth_time: Option<NaiveDateTime>,
    pub lock_expired_time: Option<NaiveDateTime>,
    pub need_change_password: Option<bool>,
    pub expand: Option<String>,
    pub external_id: Option<String>,
    pub expire_date: Option<NaiveDate>,
    pub last_update_password_time: Option<NaiveDateTime>,
    #[serde(skip)]
    pub password_plain_text: Option<String>,
}

impl std::fmt::Debug for UserEntity {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("UserEntity")
            .field("id", &self.base.id)
            .field("username", &self.username)
            .field("user_type", &self.user_type)
            .field("password", &self.password.as_ref().map(|_| "[redacted]"))
            .field(
                "password_plain_text",
                &self.password_plain_text.as_ref().map(|_| "[redacted]"),
            )
            .field("status", &self.status)
            .field("email", &self.email)
            .field("phone", &self.phone)
            .field("full_name", &self.full_name)
            .finish_non_exhaustive()
    }
}

impl UserEntity {
    pub const USERNAME_FIELD_NAME: &'static str = "username";
    pub const PHONE_FIELD_NAME: &'static str = "phone";
    pub const EMAIL_FIELD_NAME: &'static str = "email";
    pub const USER_TYPE_FIELD_NAME: &'static str = "userType";

    pub fn is_locked(&self) -> bool {
        matches!(
            self.status,
            Some(
                UserStatus::Locked | UserStatus::PasswordExpiredLocked | UserStatus::ExpiredLocked
            )
        )
    }

    pub fn is_disabled(&self) -> bool {
        matches!(self.status, Some(UserStatus::Disabled))
    }
}

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserGroupEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub name: Option<String>,
    pub code: Option<String>,
    pub group_type: String,
    pub filter_rule: Option<serde_json::Value>,
    pub enabled: bool,
    pub last_refresh_time: Option<NaiveDateTime>,
    pub member_count: i64,
}

impl UserGroupEntity {
    pub const CODE_FIELD_NAME: &'static str = "code";
    pub const NAME_FIELD_NAME: &'static str = "name";
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserGroupMemberEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub group_id: Option<String>,
    pub user_id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PositionEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub name: Option<String>,
    pub code: Option<String>,
    pub sort: Option<i32>,
    pub enabled: bool,
    pub member_count: i64,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PositionMemberEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub position_id: Option<String>,
    pub user_id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserHistoryPasswordEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub user_id: Option<String>,
    #[serde(skip)]
    pub password: Option<String>,
    pub change_time: Option<NaiveDateTime>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserIdpBindEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub user_id: Option<String>,
    pub third_party_user: Option<ThirdPartyUserEntity>,
    pub bind_time: Option<NaiveDateTime>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn user_entity_serializes_camel_case_fields_and_hides_password_plain_text() {
        let entity = UserEntity {
            base: BaseEntity {
                id: Some("u-1".to_string()),
                create_by: Some("admin".to_string()),
                ..BaseEntity::default()
            },
            username: Some("alice".to_string()),
            user_type: Some(UserType::admin()),
            phone_area_code: Some("86".to_string()),
            status: Some(UserStatus::Enabled),
            email_verified: Some(true),
            auth_total: Some(3),
            last_auth_time: Some(NaiveDateTime::new(
                NaiveDate::from_ymd_opt(2026, 12, 22).expect("valid date"),
                chrono::NaiveTime::from_hms_opt(10, 30, 15).expect("valid time"),
            )),
            expire_date: NaiveDate::from_ymd_opt(2027, 1, 1),
            ..UserEntity::default()
        };
        let mut with_plain_text = entity.clone();
        with_plain_text.password_plain_text = Some("secret".to_string());
        let json = serde_json::to_value(&with_plain_text).expect("user serializes");
        assert_eq!(json["id"], "u-1");
        assert_eq!(json["createBy"], "admin");
        assert_eq!(json["userType"]["type"], "admin");
        assert_eq!(json["phoneAreaCode"], "86");
        assert_eq!(json["emailVerified"], true);
        assert_eq!(json["authTotal"], 3);
        assert_eq!(json["lastAuthTime"], "2026-12-22T10:30:15");
        assert_eq!(json["expireDate"], "2027-01-01");
        assert_eq!(json["status"], "enabled");
        assert!(json.get("passwordPlainText").is_none());
        assert!(json.get("phone_area_code").is_none());
        let decoded: UserEntity = serde_json::from_value(json).expect("user deserializes");
        assert_eq!(decoded, entity);
        assert_eq!(decoded.password_plain_text, None);
    }

    #[test]
    fn user_entity_reports_locked_and_disabled_status() {
        let mut user = UserEntity::default();
        assert!(!user.is_locked());
        assert!(!user.is_disabled());
        user.status = Some(UserStatus::Locked);
        assert!(user.is_locked());
        user.status = Some(UserStatus::PasswordExpiredLocked);
        assert!(user.is_locked());
        user.status = Some(UserStatus::ExpiredLocked);
        assert!(user.is_locked());
        user.status = Some(UserStatus::Disabled);
        assert!(user.is_disabled());
        assert!(!user.is_locked());
    }

    #[test]
    fn organization_entity_serializes_enum_and_audit_fields_in_camel_case() {
        let entity = OrganizationEntity {
            r#type: Some(OrganizationType::Department),
            display_path: Some("/root/child".to_string()),
            identity_source_id: Some("source-1".to_string()),
            base: BaseEntity {
                update_time: NaiveDate::from_ymd_opt(2026, 12, 22)
                    .and_then(|date| date.and_hms_opt(8, 0, 0)),
                ..BaseEntity::default()
            },
            ..OrganizationEntity::default()
        };
        let json = serde_json::to_value(&entity).expect("organization serializes");
        assert_eq!(json["type"], "department");
        assert_eq!(json["displayPath"], "/root/child");
        assert_eq!(json["identitySourceId"], "source-1");
        assert_eq!(json["updateTime"], "2026-12-22T08:00:00");
    }

    #[test]
    fn history_password_and_idp_bind_match_legacy_json_visibility() {
        let history = UserHistoryPasswordEntity {
            user_id: Some("u-1".to_string()),
            password: Some("hash".to_string()),
            change_time: NaiveDate::from_ymd_opt(2026, 2, 3)
                .and_then(|date| date.and_hms_opt(1, 2, 3)),
            ..UserHistoryPasswordEntity::default()
        };
        let json = serde_json::to_value(&history).expect("history serializes");
        assert_eq!(json["userId"], "u-1");
        assert_eq!(json["changeTime"], "2026-02-03T01:02:03");
        assert!(json.get("password").is_none());

        let bind = UserIdpBindEntity {
            user_id: Some("u-1".to_string()),
            third_party_user: Some(ThirdPartyUserEntity {
                open_id: Some("open-1".to_string()),
                addition_info: Some("{}".to_string()),
                ..ThirdPartyUserEntity::default()
            }),
            ..UserIdpBindEntity::default()
        };
        let json = serde_json::to_value(&bind).expect("bind serializes");
        assert_eq!(json["thirdPartyUser"]["openId"], "open-1");
        assert_eq!(json["thirdPartyUser"]["additionInfo"], "{}");
    }

    #[test]
    fn user_entity_exposes_legacy_field_name_constants() {
        assert_eq!(UserEntity::USERNAME_FIELD_NAME, "username");
        assert_eq!(UserEntity::PHONE_FIELD_NAME, "phone");
        assert_eq!(UserEntity::EMAIL_FIELD_NAME, "email");
        assert_eq!(UserEntity::USER_TYPE_FIELD_NAME, "userType");
        assert_eq!(UserGroupEntity::CODE_FIELD_NAME, "code");
        assert_eq!(UserGroupEntity::NAME_FIELD_NAME, "name");
    }

    #[test]
    fn user_entity_debug_output_redacts_password_material() {
        let user = UserEntity {
            username: Some("alice".to_string()),
            password: Some("$argon2id$hash".to_string()),
            password_plain_text: Some("plain-secret".to_string()),
            ..UserEntity::default()
        };
        let debug = format!("{user:?}");
        assert!(debug.contains("alice"));
        assert!(!debug.contains("$argon2id$hash"));
        assert!(!debug.contains("plain-secret"));
        assert!(debug.contains("[redacted]"));
    }
}
