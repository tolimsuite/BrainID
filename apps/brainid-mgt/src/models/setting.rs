use brainid_communal::entity::setting::config::TemplateConfig;
use brainid_communal::enums::{Language, MessageCategory, SmsType};
use brainid_communal::message::enums::{MailProvider, MailSafetyType, SmsProvider};
use brainid_support::security::password::PasswordComplexityRule;
use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum StorageProvider {
    AliyunOss,
    TencentCos,
    QiniuKodo,
    Minio,
    S3,
}

impl StorageProvider {
    pub const fn code(self) -> &'static str {
        match self {
            Self::AliyunOss => "aliyun_oss",
            Self::TencentCos => "tencent_cos",
            Self::QiniuKodo => "qiniu_kodo",
            Self::Minio => "minio",
            Self::S3 => "s3",
        }
    }

    pub fn from_code(code: &str) -> Option<Self> {
        match code {
            "aliyun_oss" => Some(Self::AliyunOss),
            "tencent_cos" => Some(Self::TencentCos),
            "qiniu_kodo" => Some(Self::QiniuKodo),
            "minio" => Some(Self::Minio),
            "s3" => Some(Self::S3),
            _ => None,
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SecurityBasicConfigResult {
    pub session_valid_time: Option<i32>,
    pub verify_code_valid_time: Option<i32>,
    pub remember_me_valid_time: Option<i32>,
    pub session_maximum: Option<i32>,
}

pub type SecurityBasicSaveParam = SecurityBasicConfigResult;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SecurityDefensePolicyConfigResult {
    pub login_failure_duration: Option<i32>,
    pub login_failure_count: Option<i32>,
    pub auto_unlock_time: Option<i32>,
    pub content_security_policy: Option<String>,
}

pub type SecurityDefensePolicyParam = SecurityDefensePolicyConfigResult;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PasswordPolicyConfigResult {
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

pub type PasswordPolicySaveParam = PasswordPolicyConfigResult;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct WeakPasswordLibListResult {
    pub value: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PasswordPolicyListQuery {
    pub name: Option<String>,
    pub enabled: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdministratorListResult {
    pub id: Option<String>,
    pub username: Option<String>,
    pub full_name: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub avatar: Option<String>,
    pub status: Option<String>,
    pub phone_verified: Option<bool>,
    pub email_verified: Option<bool>,
    pub auth_total: Option<i64>,
    pub last_auth_ip: Option<String>,
    #[serde(default, with = "crate::models::datetime_space::option")]
    pub last_auth_time: Option<NaiveDateTime>,
    #[serde(default, with = "crate::models::datetime_space::option")]
    pub update_time: Option<NaiveDateTime>,
    pub remark: Option<String>,
    pub initialized: Option<bool>,
    pub role_ids: Vec<String>,
    pub roles: Vec<AdministratorRoleSummary>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdministratorRoleSummary {
    pub id: Option<String>,
    pub name: Option<String>,
    pub code: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdministratorResult {
    pub id: Option<String>,
    pub username: Option<String>,
    pub full_name: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub avatar: Option<String>,
    pub status: Option<String>,
    pub phone_verified: Option<bool>,
    pub email_verified: Option<bool>,
    pub auth_total: Option<i64>,
    pub last_auth_ip: Option<String>,
    pub last_auth_time: Option<NaiveDateTime>,
    pub initialized: Option<bool>,
    pub remark: Option<String>,
    pub role_ids: Vec<String>,
    pub roles: Vec<AdministratorRoleSummary>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdministratorListQuery {
    pub username: Option<String>,
    pub full_name: Option<String>,
    pub phone: Option<String>,
    pub email: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdministratorCreateParam {
    pub user_id: Option<String>,
    pub role_ids: Option<Vec<String>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdministratorAssignRolesParam {
    pub user_id: Option<String>,
    pub role_ids: Option<Vec<String>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdministratorResetPasswordParam {
    pub id: Option<String>,
    pub password: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdministratorUpdateParam {
    pub id: Option<String>,
    pub full_name: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub avatar: Option<String>,
    pub remark: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct MailProviderSaveParam {
    pub provider: Option<MailProvider>,
    pub smtp_url: Option<String>,
    pub port: Option<i32>,
    pub safety_type: Option<MailSafetyType>,
    pub username: Option<String>,
    pub secret: Option<String>,
    pub language: Option<Language>,
}

pub use brainid_communal::message::mail::MailProviderConfig;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct EmailProviderConfigResult {
    pub smtp_url: Option<String>,
    pub port: Option<i32>,
    pub safety_type: Option<MailSafetyType>,
    pub username: Option<String>,
    pub secret: Option<String>,
    pub config: Option<String>,
    pub provider: Option<MailProvider>,
    pub desc: Option<String>,
    pub enabled: Option<bool>,
    pub language: Option<Language>,
    pub has_secret: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SmsProviderSaveParam {
    pub provider: Option<SmsProvider>,
    pub config: Option<serde_json::Map<String, serde_json::Value>>,
    pub language: Option<Language>,
    pub templates: Vec<TemplateConfig>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SmsProviderConfigDetail {
    pub provider: Option<SmsProvider>,
    pub access_key_id: Option<String>,
    pub access_key_secret: Option<String>,
    pub sign_name: Option<String>,
    pub access_key: Option<String>,
    pub secret_key: Option<String>,
    pub secret_id: Option<String>,
    pub sdk_app_id: Option<String>,
    pub region: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SmsProviderConfigResult {
    pub provider: Option<SmsProvider>,
    pub config: Option<SmsProviderConfigDetail>,
    pub templates: Option<Vec<TemplateConfig>>,
    pub desc: Option<String>,
    pub enabled: Option<bool>,
    pub language: Option<String>,
    pub has_secret: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct StorageConfigSaveParam {
    pub provider: Option<StorageProvider>,
    pub config: Option<serde_json::Map<String, serde_json::Value>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct StorageConfigDetail {
    pub domain: Option<String>,
    pub location: Option<String>,
    pub access_key_id: Option<String>,
    pub access_key_secret: Option<String>,
    pub endpoint: Option<String>,
    pub bucket: Option<String>,
    pub app_id: Option<String>,
    pub secret_id: Option<String>,
    pub secret_key: Option<String>,
    pub region: Option<String>,
    pub access_key: Option<String>,
    pub secret_access_key: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct StorageProviderConfigResult {
    pub provider: Option<StorageProvider>,
    pub enabled: Option<bool>,
    pub config: Option<StorageConfigDetail>,
    pub has_secret: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct GeoIpProviderSaveParam {
    pub provider: Option<String>,
    pub config: Option<serde_json::Map<String, serde_json::Value>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct MaxmindProviderConfig {
    pub session_key: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct GeoIpProviderResult {
    pub provider: Option<String>,
    pub config: Option<MaxmindProviderConfig>,
    pub enabled: Option<bool>,
    pub has_secret: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct EmailCustomTemplateSaveParam {
    pub sender: Option<String>,
    pub subject: Option<String>,
    pub content: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct EmailTemplateResult {
    pub name: Option<String>,
    pub sender: Option<String>,
    pub subject: Option<String>,
    pub content: Option<String>,
    pub desc: Option<String>,
    pub custom: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct EmailTemplateListResult {
    pub name: Option<String>,
    pub code: Option<String>,
    pub custom: Option<bool>,
    pub description: Option<String>,
    pub content: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SmsTemplateListResult {
    pub name: Option<String>,
    pub r#type: Option<SmsType>,
    pub category: Option<MessageCategory>,
    pub content: Option<String>,
    pub language: Option<Language>,
}
