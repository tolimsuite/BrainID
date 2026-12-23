use brainid_support::repository::base::BaseEntity;
use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

use crate::enums::identitysource::{
    IdentitySourceActionType, IdentitySourceObjectType, IdentitySourceProvider,
};
use crate::enums::{SyncStatus, TriggerType};

use self::config::{JobConfig, StrategyConfig};

pub mod config;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub name: Option<String>,
    pub code: Option<String>,
    pub provider: Option<IdentitySourceProvider>,
    pub basic_config: Option<String>,
    pub strategy_config: Option<StrategyConfig>,
    pub job_config: Option<JobConfig>,
    pub enabled: Option<bool>,
    pub configured: Option<bool>,
}

impl IdentitySourceEntity {
    pub const NAME_FIELD_NAME: &'static str = "name";
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceEventRecordEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub identity_source_id: Option<String>,
    pub action_type: Option<IdentitySourceActionType>,
    pub object_id: Option<String>,
    pub object_name: Option<String>,
    pub object_type: Option<IdentitySourceObjectType>,
    pub event_time: Option<NaiveDateTime>,
    pub status: Option<SyncStatus>,
    pub desc: Option<String>,
}

impl IdentitySourceEventRecordEntity {
    pub const IDENTITY_SOURCE_ID_FIELD_NAME: &'static str = "identitySourceId";
    pub const ACTION_TYPE_FIELD_NAME: &'static str = "actionType";
    pub const OBJECT_TYPE_FIELD_NAME: &'static str = "objectType";
    pub const STATUS_FIELD_NAME: &'static str = "status";
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceSyncHistoryEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub batch: Option<String>,
    pub identity_source_id: Option<String>,
    pub created_count: Option<i32>,
    pub updated_count: Option<i32>,
    pub deleted_count: Option<i32>,
    pub skipped_count: Option<i32>,
    pub start_time: Option<NaiveDateTime>,
    pub end_time: Option<NaiveDateTime>,
    pub object_type: Option<IdentitySourceObjectType>,
    pub trigger_type: Option<TriggerType>,
    pub status: Option<SyncStatus>,
}

impl IdentitySourceSyncHistoryEntity {
    pub const IDENTITY_SOURCE_ID_FIELD_NAME: &'static str = "identitySourceId";
    pub const TRIGGER_TYPE_FIELD_NAME: &'static str = "triggerType";
    pub const OBJECT_TYPE_FIELD_NAME: &'static str = "objectType";
    pub const STATUS_FIELD_NAME: &'static str = "status";
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceSyncRecordEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub sync_history_id: Option<String>,
    pub action_type: Option<IdentitySourceActionType>,
    pub object_id: Option<String>,
    pub object_name: Option<String>,
    pub object_type: Option<IdentitySourceObjectType>,
    pub status: Option<SyncStatus>,
    pub desc: Option<String>,
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::entity::identitysource::config::Mode;

    #[test]
    fn identity_source_entity_serializes_json_config_fields_in_camel_case() {
        let entity = IdentitySourceEntity {
            name: Some("DingTalk".to_string()),
            provider: Some(IdentitySourceProvider::Dingtalk),
            basic_config: Some(r#"{"appKey":"key"}"#.to_string()),
            strategy_config: Some(StrategyConfig {
                organization: None,
                user: None,
            }),
            job_config: Some(JobConfig {
                mode: Some(Mode::Period),
                day_of_week: vec![crate::entity::identitysource::config::DayOfWeek::Monday],
                value: Some("3".to_string()),
            }),
            enabled: Some(true),
            configured: Some(true),
            ..IdentitySourceEntity::default()
        };
        let json = serde_json::to_value(&entity).expect("identity source serializes");
        assert_eq!(json["name"], "DingTalk");
        assert_eq!(json["provider"], "dingtalk");
        assert_eq!(json["basicConfig"], r#"{"appKey":"key"}"#);
        assert!(json["strategyConfig"].is_object());
        assert_eq!(json["jobConfig"]["mode"], "period");
        assert_eq!(json["jobConfig"]["dayOfWeek"][0], "monday");
        assert_eq!(json["jobConfig"]["value"], "3");
        assert_eq!(json["configured"], true);
        let decoded: IdentitySourceEntity =
            serde_json::from_value(json).expect("identity source deserializes");
        assert_eq!(decoded, entity);
    }

    #[test]
    fn identity_source_sync_records_serialize_camel_case_fields() {
        let event = IdentitySourceEventRecordEntity {
            identity_source_id: Some("source-1".to_string()),
            action_type: Some(IdentitySourceActionType::Insert),
            object_id: Some("user-1".to_string()),
            object_name: Some("Alice".to_string()),
            object_type: Some(IdentitySourceObjectType::User),
            status: Some(SyncStatus::Success),
            ..IdentitySourceEventRecordEntity::default()
        };
        let json = serde_json::to_value(&event).expect("event serializes");
        assert_eq!(json["identitySourceId"], "source-1");
        assert_eq!(json["actionType"], "insert");
        assert_eq!(json["objectName"], "Alice");
        assert_eq!(json["objectType"], "user");
        assert_eq!(json["status"], "success");

        let history = IdentitySourceSyncHistoryEntity {
            batch: Some("batch-1".to_string()),
            created_count: Some(1),
            updated_count: Some(2),
            deleted_count: Some(3),
            skipped_count: Some(4),
            trigger_type: Some(TriggerType::Job),
            object_type: Some(IdentitySourceObjectType::Organization),
            status: Some(SyncStatus::Pending),
            ..IdentitySourceSyncHistoryEntity::default()
        };
        let json = serde_json::to_value(&history).expect("history serializes");
        assert_eq!(json["createdCount"], 1);
        assert_eq!(json["updatedCount"], 2);
        assert_eq!(json["deletedCount"], 3);
        assert_eq!(json["skippedCount"], 4);
        assert_eq!(json["triggerType"], "job");
        assert_eq!(json["status"], "pending");

        let record = IdentitySourceSyncRecordEntity {
            sync_history_id: Some("history-1".to_string()),
            action_type: Some(IdentitySourceActionType::Update),
            object_type: Some(IdentitySourceObjectType::User),
            status: Some(SyncStatus::Fail),
            ..IdentitySourceSyncRecordEntity::default()
        };
        let json = serde_json::to_value(&record).expect("record serializes");
        assert_eq!(json["syncHistoryId"], "history-1");
        assert_eq!(json["actionType"], "update");
        assert_eq!(json["status"], "fail");
        assert_eq!(IdentitySourceEntity::NAME_FIELD_NAME, "name");
        assert_eq!(
            IdentitySourceEventRecordEntity::ACTION_TYPE_FIELD_NAME,
            "actionType"
        );
        assert_eq!(
            IdentitySourceSyncHistoryEntity::TRIGGER_TYPE_FIELD_NAME,
            "triggerType"
        );
    }
}
