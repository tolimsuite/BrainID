use brainid_communal::entity::identitysource::config::{JobConfig, StrategyConfig};
use brainid_communal::enums::identitysource::{
    IdentitySourceActionType, IdentitySourceObjectType, IdentitySourceProvider,
};
use brainid_communal::enums::{SyncStatus, TriggerType};
use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceConfigGetResult {
    pub id: Option<String>,
    pub configured: Option<bool>,
    pub basic_config: Option<serde_json::Value>,
    pub strategy_config: Option<StrategyConfig>,
    pub job_config: Option<JobConfig>,
    pub has_secret: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceGetResult {
    pub id: Option<String>,
    pub name: Option<String>,
    pub code: Option<String>,
    pub create_time: Option<NaiveDateTime>,
    pub provider: Option<IdentitySourceProvider>,
    pub enabled: Option<bool>,
    pub configured: Option<bool>,
    pub remark: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceListResult {
    pub id: Option<String>,
    pub name: Option<String>,
    pub icon: Option<String>,
    pub desc: Option<String>,
    pub provider: Option<String>,
    pub remark: Option<String>,
    pub enabled: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceEventRecordListResult {
    pub id: Option<String>,
    pub action_type: Option<IdentitySourceActionType>,
    pub object_id: Option<String>,
    pub object_name: Option<String>,
    pub object_type: Option<IdentitySourceObjectType>,
    pub event_time: Option<NaiveDateTime>,
    pub status: Option<SyncStatus>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceSyncHistoryListResult {
    pub id: Option<String>,
    pub batch: Option<String>,
    pub identity_source_id: Option<String>,
    pub created_count: Option<String>,
    pub updated_count: Option<String>,
    pub deleted_count: Option<String>,
    pub skipped_count: Option<String>,
    pub start_time: Option<NaiveDateTime>,
    pub end_time: Option<NaiveDateTime>,
    pub spend_time: Option<String>,
    pub object_type: Option<IdentitySourceObjectType>,
    pub trigger_type: Option<TriggerType>,
    pub status: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceSyncRecordListResult {
    pub id: Option<String>,
    pub action_type: Option<IdentitySourceActionType>,
    pub object_id: Option<String>,
    pub object_name: Option<String>,
    pub object_type: Option<IdentitySourceObjectType>,
    pub status: Option<String>,
    pub desc: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceCreateParam {
    pub name: Option<String>,
    pub provider: Option<IdentitySourceProvider>,
    pub remark: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceCreateResult {
    pub id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceUpdateParam {
    pub id: Option<String>,
    pub name: Option<String>,
    pub remark: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceConfigSaveParam {
    pub id: Option<String>,
    pub basic_config: Option<serde_json::Map<String, serde_json::Value>>,
    pub strategy_config: Option<StrategyConfig>,
    pub job_config: Option<JobConfig>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceConfigValidatorParam {
    pub provider: Option<IdentitySourceProvider>,
    pub config: Option<serde_json::Map<String, serde_json::Value>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceListQuery {
    pub name: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceEventRecordListQuery {
    pub identity_source_id: Option<String>,
    pub action_type: Option<IdentitySourceActionType>,
    pub object_type: Option<IdentitySourceObjectType>,
    pub status: Option<SyncStatus>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceSyncHistoryListQuery {
    pub identity_source_id: Option<String>,
    pub object_type: Option<IdentitySourceObjectType>,
    pub trigger_type: Option<TriggerType>,
    pub status: Option<SyncStatus>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceSyncRecordListQuery {
    pub sync_history_id: Option<String>,
    pub object_type: Option<IdentitySourceObjectType>,
    pub action_type: Option<IdentitySourceActionType>,
    pub status: Option<SyncStatus>,
}
