use brainid_support::repository::base::BaseEntity;
use serde::{Deserialize, Serialize};

use crate::enums::authn::{AuthenticationPolicySubjectType, AuthenticationPolicyUserScope};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PasswordPolicyEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub name: Option<String>,
    pub priority: Option<i32>,
    pub user_scope: Option<AuthenticationPolicyUserScope>,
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
    pub enabled: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PasswordPolicySubjectEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub policy_id: Option<String>,
    pub subject_type: Option<AuthenticationPolicySubjectType>,
    pub subject_id: Option<String>,
    pub excluded: Option<bool>,
}
