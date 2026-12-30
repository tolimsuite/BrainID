use brainid_communal::enums::authn::{
    AuthenticationPolicySubjectType, AuthenticationPolicyUserScope,
};
use brainid_support::security::password::PasswordComplexityRule;
use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PasswordPolicySubjectResult {
    pub subject_type: Option<AuthenticationPolicySubjectType>,
    pub subject_id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PasswordPolicySubjectParam {
    pub subject_type: Option<AuthenticationPolicySubjectType>,
    pub subject_id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PasswordPolicyResult {
    pub id: Option<String>,
    pub name: Option<String>,
    pub description: Option<String>,
    pub priority: Option<i32>,
    pub user_scope: Option<AuthenticationPolicyUserScope>,
    #[serde(default)]
    pub subjects: Vec<PasswordPolicySubjectResult>,
    #[serde(default)]
    pub excluded_user_ids: Vec<String>,
    pub enabled: Option<bool>,
    pub create_time: Option<NaiveDateTime>,
    pub update_time: Option<NaiveDateTime>,
    pub password_biggest_length: Option<i32>,
    pub password_least_length: Option<i32>,
    pub password_complexity: Option<PasswordComplexityRule>,
    pub custom_weak_password: Option<String>,
    pub weak_password_check: Option<bool>,
    pub include_account_check: Option<bool>,
    pub not_same_chars: Option<i32>,
    pub history_password_check: Option<bool>,
    pub history_password_check_count: Option<i32>,
    pub illegal_sequence_check: Option<bool>,
    pub password_valid_days: Option<i32>,
    pub password_valid_warn_before_days: Option<i32>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PasswordPolicySaveParam {
    pub name: Option<String>,
    pub description: Option<String>,
    pub priority: Option<i32>,
    pub user_scope: Option<AuthenticationPolicyUserScope>,
    pub subjects: Option<Vec<PasswordPolicySubjectParam>>,
    pub excluded_user_ids: Option<Vec<String>>,
    pub password_biggest_length: Option<i32>,
    pub password_least_length: Option<i32>,
    pub password_complexity: Option<String>,
    pub custom_weak_password: Option<String>,
    pub weak_password_check: Option<bool>,
    pub include_account_check: Option<bool>,
    pub not_same_chars: Option<i32>,
    pub history_password_check: Option<bool>,
    pub history_password_check_count: Option<i32>,
    pub illegal_sequence_check: Option<bool>,
    pub password_valid_days: Option<i32>,
    pub password_valid_warn_before_days: Option<i32>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PasswordPolicyListQuery {
    pub name: Option<String>,
    pub enabled: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PasswordPolicySortParam {
    #[serde(default)]
    pub ids: Vec<String>,
}
