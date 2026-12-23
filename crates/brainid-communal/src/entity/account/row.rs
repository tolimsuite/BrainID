use std::collections::HashMap;

use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

use crate::enums::account::OrganizationType;

use super::UserEntity;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OrganizationMemberRow {
    pub id: Option<String>,
    pub user_id: Option<String>,
    pub org_id: Option<String>,
    pub org_name: Option<String>,
    pub display_path: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OrganizationRow {
    pub id: Option<String>,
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
    pub remark: Option<String>,
    pub primary: Option<bool>,
    pub custom_fields: Option<HashMap<String, serde_json::Value>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserIdpBindRow {
    pub id: Option<String>,
    pub user_id: Option<String>,
    pub user_name: Option<String>,
    pub nick_name: Option<String>,
    pub email: Option<String>,
    pub state_code: Option<String>,
    pub mobile: Option<String>,
    pub avatar_url: Option<String>,
    pub open_id: Option<String>,
    pub union_id: Option<String>,
    pub idp_id: Option<String>,
    pub idp_name: Option<String>,
    pub idp_type: Option<String>,
    pub bind_time: Option<NaiveDateTime>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserRow {
    #[serde(flatten)]
    pub entity: UserEntity,
    pub org_display_path: Option<String>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn user_po_serializes_inherited_and_own_fields_as_flat_camel_case() {
        let po = UserRow {
            entity: UserEntity {
                username: Some("alice".to_string()),
                phone_area_code: Some("86".to_string()),
                ..UserEntity::default()
            },
            org_display_path: Some("/root/team".to_string()),
        };
        let json = serde_json::to_value(&po).expect("user po serializes");
        assert_eq!(json["username"], "alice");
        assert_eq!(json["phoneAreaCode"], "86");
        assert_eq!(json["orgDisplayPath"], "/root/team");
        assert!(json.get("entity").is_none());
        assert!(json.get("org_display_path").is_none());
        let decoded: UserRow = serde_json::from_value(json).expect("user po deserializes");
        assert_eq!(decoded, po);
    }

    #[test]
    fn organization_po_serializes_type_remark_primary_and_custom_fields() {
        let mut custom_fields = HashMap::new();
        custom_fields.insert("region".to_string(), serde_json::json!("cn-east"));
        let po = OrganizationRow {
            id: Some("org-1".to_string()),
            r#type: Some(OrganizationType::Unit),
            primary: Some(true),
            remark: Some("note".to_string()),
            custom_fields: Some(custom_fields),
            identity_source_id: Some("source-1".to_string()),
            ..OrganizationRow::default()
        };
        let json = serde_json::to_value(&po).expect("organization po serializes");
        assert_eq!(json["type"], "unit");
        assert_eq!(json["primary"], true);
        assert_eq!(json["identitySourceId"], "source-1");
        assert_eq!(json["customFields"]["region"], "cn-east");
        assert_eq!(json["id"], "org-1");
        let decoded: OrganizationRow =
            serde_json::from_value(json).expect("organization po deserializes");
        assert_eq!(decoded, po);
    }

    #[test]
    fn user_idp_bind_po_and_organization_member_po_use_camel_case_names() {
        let bind = UserIdpBindRow {
            id: Some("bind-1".to_string()),
            user_name: Some("alice".to_string()),
            state_code: Some("86".to_string()),
            union_id: Some("union-1".to_string()),
            idp_name: Some("DingTalk".to_string()),
            bind_time: Some(NaiveDateTime::new(
                chrono::NaiveDate::from_ymd_opt(2026, 12, 22).expect("valid date"),
                chrono::NaiveTime::from_hms_opt(9, 8, 7).expect("valid time"),
            )),
            ..UserIdpBindRow::default()
        };
        let json = serde_json::to_value(&bind).expect("bind po serializes");
        assert_eq!(json["userName"], "alice");
        assert_eq!(json["stateCode"], "86");
        assert_eq!(json["unionId"], "union-1");
        assert_eq!(json["idpName"], "DingTalk");
        assert_eq!(json["bindTime"], "2026-12-22T09:08:07");

        let member = OrganizationMemberRow {
            id: Some("member-1".to_string()),
            org_name: Some("Root".to_string()),
            display_path: Some("/root".to_string()),
            ..OrganizationMemberRow::default()
        };
        let json = serde_json::to_value(&member).expect("member po serializes");
        assert_eq!(json["orgName"], "Root");
        assert_eq!(json["displayPath"], "/root");
    }
}
