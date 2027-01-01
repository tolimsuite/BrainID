use brainid_communal::enums::authn::{
    AuthenticationPolicyEffect, AuthenticationPolicyRegionScope, AuthenticationPolicySubjectType,
    AuthenticationPolicyTimeScope, AuthenticationPolicyUserScope, MfaMethod,
};
use chrono::{DateTime, NaiveDateTime, Utc};
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthenticationPolicySubjectResult {
    pub subject_type: Option<AuthenticationPolicySubjectType>,
    pub subject_id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthenticationPolicyResult {
    pub id: Option<String>,
    pub name: Option<String>,
    pub description: Option<String>,
    pub priority: Option<i32>,
    pub effect: Option<AuthenticationPolicyEffect>,
    pub user_scope: Option<AuthenticationPolicyUserScope>,
    #[serde(default)]
    pub subjects: Vec<AuthenticationPolicySubjectResult>,
    #[serde(default)]
    pub excluded_user_ids: Vec<String>,
    pub time_scope: Option<AuthenticationPolicyTimeScope>,
    pub start_time: Option<DateTime<Utc>>,
    pub end_time: Option<DateTime<Utc>>,
    pub region_scope: Option<AuthenticationPolicyRegionScope>,
    #[serde(default)]
    pub region_codes: Vec<String>,
    pub require_mfa: Option<bool>,
    #[serde(default)]
    pub mfa_methods: Vec<MfaMethod>,
    pub enabled: Option<bool>,
    pub create_time: Option<NaiveDateTime>,
    pub update_time: Option<NaiveDateTime>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthenticationPolicySubjectParam {
    pub subject_type: Option<AuthenticationPolicySubjectType>,
    pub subject_id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthenticationPolicySaveParam {
    pub name: Option<String>,
    pub description: Option<String>,
    pub priority: Option<i32>,
    pub effect: Option<AuthenticationPolicyEffect>,
    pub user_scope: Option<AuthenticationPolicyUserScope>,
    pub subjects: Option<Vec<AuthenticationPolicySubjectParam>>,
    pub excluded_user_ids: Option<Vec<String>>,
    pub time_scope: Option<AuthenticationPolicyTimeScope>,
    pub start_time: Option<DateTime<Utc>>,
    pub end_time: Option<DateTime<Utc>>,
    pub region_scope: Option<AuthenticationPolicyRegionScope>,
    pub region_codes: Option<Vec<String>>,
    pub require_mfa: Option<bool>,
    #[serde(default)]
    pub mfa_methods: Vec<MfaMethod>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthenticationPolicyListQuery {
    pub name: Option<String>,
    pub enabled: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct RegionOptionResult {
    pub code: Option<String>,
    pub name: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct MfaConfigurationResult {
    #[serde(default)]
    pub enabled_methods: Vec<MfaMethod>,
    #[serde(default)]
    pub supported_methods: Vec<MfaMethod>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct MfaConfigurationSaveParam {
    #[serde(default)]
    pub enabled_methods: Vec<MfaMethod>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentityProviderListQuery {
    pub name: Option<String>,
    pub category: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentityProviderListResult {
    pub id: Option<String>,
    pub name: Option<String>,
    pub r#type: Option<String>,
    pub enabled: Option<bool>,
    pub desc: Option<String>,
    pub remark: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentityProviderConfig {
    pub app_id: Option<String>,
    pub app_key: Option<String>,
    pub app_secret: Option<String>,
    pub corp_id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentityProviderResult {
    pub id: Option<String>,
    pub name: Option<String>,
    pub r#type: Option<String>,
    pub config: Option<IdentityProviderConfig>,
    pub displayed: Option<bool>,
    pub remark: Option<String>,
    pub redirect_uri: Option<String>,
    pub has_secret: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentityProviderCreateResult {
    pub id: Option<String>,
    pub r#type: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentityProviderCreateParam {
    pub name: Option<String>,
    pub r#type: Option<String>,
    pub category: Option<String>,
    pub config: Option<serde_json::Map<String, serde_json::Value>>,
    pub displayed: Option<bool>,
    pub remark: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdpUpdateParam {
    pub id: Option<String>,
    pub name: Option<String>,
    pub r#type: Option<String>,
    pub config: Option<serde_json::Map<String, serde_json::Value>>,
    pub remark: Option<String>,
    pub displayed: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct InitializeAdminSaveParam {
    pub username: Option<String>,
    pub password: Option<String>,
    pub confirm_password: Option<String>,
    pub email: Option<String>,
}
