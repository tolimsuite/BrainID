use brainid_communal::entity::account::query::UserListQuery;
use brainid_communal::enums::{MessageNoticeChannel, UserStatus};
use brainid_communal::validation::ValidationViolation;
use brainid_support::util::email::is_email_validate;
use chrono::{NaiveDate, NaiveDateTime};
use serde::{Deserialize, Serialize};

use crate::validation::{finish, require_not_blank};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OapiV1UserListQuery {
    pub username: Option<String>,
    pub full_name: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub organization_id: Option<String>,
    pub incl_sub_organization: Option<bool>,
    pub status: Option<UserStatus>,
    pub data_origin: Option<String>,
}

impl OapiV1UserListQuery {
    pub fn to_user_list_query(&self) -> UserListQuery {
        UserListQuery {
            username: self.username.clone(),
            full_name: self.full_name.clone(),
            email: self.email.clone(),
            phone: self.phone.clone(),
            organization_id: self.organization_id.clone(),
            incl_sub_organization: self.incl_sub_organization,
            status: self.status,
            data_origin: self.data_origin.clone(),
            ..UserListQuery::default()
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserListQueryParams {
    pub username: Option<String>,
    pub full_name: Option<String>,
    pub keyword: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub organization_id: Option<String>,
    pub incl_sub_organization: Option<bool>,
    #[serde(default, deserialize_with = "deserialize_lenient_status")]
    pub status: Option<UserStatus>,
    pub data_origin: Option<String>,
    pub include_administrator: Option<bool>,
}

fn deserialize_lenient_status<'de, D>(deserializer: D) -> Result<Option<UserStatus>, D::Error>
where
    D: serde::Deserializer<'de>,
{
    let raw = Option::<String>::deserialize(deserializer)?;
    Ok(raw.and_then(|code| UserStatus::from_code(&code)))
}

impl UserListQueryParams {
    pub fn into_user_list_query(self) -> UserListQuery {
        UserListQuery {
            username: self.username,
            full_name: self.full_name,
            keyword: self.keyword,
            email: self.email,
            phone: self.phone,
            organization_id: self.organization_id,
            incl_sub_organization: self.incl_sub_organization,
            status: self.status,
            data_origin: self.data_origin,
            include_administrator: self.include_administrator,
            allowed_organization_ids: Vec::new(),
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserListResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub username: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub full_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub email: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub phone: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub avatar: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub status: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub email_verified: Option<bool>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub phone_verified: Option<bool>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub auth_total: Option<i64>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub data_origin: Option<String>,
    #[serde(
        with = "crate::api_models::date_time_format::optional",
        skip_serializing_if = "Option::is_none",
        default
    )]
    pub last_auth_time: Option<NaiveDateTime>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub org_display_path: Option<String>,
    #[serde(
        with = "crate::api_models::date_time_format::optional",
        skip_serializing_if = "Option::is_none",
        default
    )]
    pub last_update_password_time: Option<NaiveDateTime>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub username: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub email: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub phone: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub avatar: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub status: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub full_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub nick_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id_card: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub address: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub auth_total: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub last_auth_ip: Option<String>,
    #[serde(
        with = "crate::api_models::date_time_format::optional",
        skip_serializing_if = "Option::is_none",
        default
    )]
    pub last_auth_time: Option<NaiveDateTime>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub data_origin: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub phone_verified: Option<bool>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub email_verified: Option<bool>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub external_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub expire_date: Option<NaiveDate>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub create_time: Option<NaiveDateTime>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub update_time: Option<NaiveDateTime>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub remark: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub custom_fields: Option<serde_json::Map<String, serde_json::Value>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PasswordInitializeConfig {
    pub enable_notice: Option<bool>,
    pub notice_channels: Option<Vec<MessageNoticeChannel>>,
}

impl PasswordInitializeConfig {
    pub fn notice_enabled(&self) -> bool {
        self.enable_notice == Some(true)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserCreateParam {
    pub organization_id: Option<String>,
    pub username: Option<String>,
    pub password: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub full_name: Option<String>,
    pub nick_name: Option<String>,
    pub remark: Option<String>,
    pub expire_date: Option<NaiveDate>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub custom_fields: Option<serde_json::Map<String, serde_json::Value>>,
    pub password_initialize_config: Option<PasswordInitializeConfig>,
}

impl UserCreateParam {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_not_blank(
            &mut violations,
            "organizationId",
            "validation.open_api.organization_id.required",
            self.organization_id.as_deref(),
        );
        require_not_blank(
            &mut violations,
            "username",
            "validation.open_api.username.required",
            self.username.as_deref(),
        );
        require_not_blank(
            &mut violations,
            "password",
            "validation.open_api.password.required",
            self.password.as_deref(),
        );
        require_not_blank(
            &mut violations,
            "fullName",
            "validation.open_api.full_name.required",
            self.full_name.as_deref(),
        );
        if let Some(email) = self.email.as_deref()
            && !email.is_empty()
            && !is_email_validate(email)
        {
            violations.push(ValidationViolation::new(
                "email",
                "validation.mgt.email.invalid",
            ));
        }
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserUpdateParam {
    pub id: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub avatar: Option<String>,
    pub full_name: Option<String>,
    pub nick_name: Option<String>,
    pub id_card: Option<String>,
    pub address: Option<String>,
    pub remark: Option<String>,
    pub expire_date: Option<NaiveDate>,
    pub status: Option<UserStatus>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub custom_fields: Option<serde_json::Map<String, serde_json::Value>>,
}

impl UserUpdateParam {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_not_blank(
            &mut violations,
            "id",
            "validation.open_api.user_id.required",
            self.id.as_deref(),
        );
        require_not_blank(
            &mut violations,
            "fullName",
            "validation.open_api.full_name.required",
            self.full_name.as_deref(),
        );
        finish(violations)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn notice_channels_deserialise_from_codes() {
        let param: UserCreateParam = serde_json::from_str(
            r#"{"username":"alice","password":"secret","passwordInitializeConfig":{"noticeChannels":["mail","sms"]}}"#,
        )
        .unwrap();
        assert_eq!(
            param.password_initialize_config.unwrap().notice_channels,
            Some(vec![MessageNoticeChannel::Mail, MessageNoticeChannel::Sms])
        );
    }

    #[test]
    fn create_validation_reports_required_fields_and_email_format() {
        let violations = UserCreateParam::default().validate().unwrap_err();
        assert_eq!(violations.len(), 4);
        let param = UserCreateParam {
            organization_id: Some("org-1".to_string()),
            username: Some("alice".to_string()),
            password: Some("secret".to_string()),
            email: Some("not-an-email".to_string()),
            full_name: Some("Alice".to_string()),
            ..UserCreateParam::default()
        };
        let violations = param.validate().unwrap_err();
        assert_eq!(violations.len(), 1);
        assert_eq!(violations[0].field(), "email");
    }

    #[test]
    fn update_validation_requires_id_and_full_name() {
        let violations = UserUpdateParam::default().validate().unwrap_err();
        assert_eq!(violations.len(), 2);
        assert_eq!(
            violations[0].message_key(),
            "validation.open_api.user_id.required"
        );
        assert_eq!(
            violations[1].message_key(),
            "validation.open_api.full_name.required"
        );
    }

    #[test]
    fn update_param_deserialises_date_and_status() {
        let param: UserUpdateParam = serde_json::from_value(serde_json::json!({
            "id": "u-1", "fullName": "Alice", "expireDate": "2027-01-02", "status": "disabled"
        }))
        .unwrap();
        assert_eq!(param.expire_date, NaiveDate::from_ymd_opt(2027, 1, 2));
        assert_eq!(param.status, Some(UserStatus::Disabled));
    }

    #[test]
    fn list_query_ignores_an_unknown_status_code_like_the_legacy_enum_converter() {
        let unknown: UserListQueryParams =
            serde_urlencoded::from_str("status=banana&current=1").unwrap();
        assert_eq!(unknown.status, None);
        let known: UserListQueryParams = serde_urlencoded::from_str("status=enabled").unwrap();
        assert_eq!(known.status, Some(UserStatus::Enabled));
    }

    #[test]
    fn list_query_params_convert_to_the_shared_query_model() {
        let query = UserListQueryParams {
            username: Some("alice".to_string()),
            include_administrator: Some(true),
            ..UserListQueryParams::default()
        }
        .into_user_list_query();
        assert_eq!(query.username.as_deref(), Some("alice"));
        assert_eq!(query.include_administrator, Some(true));
    }
}
