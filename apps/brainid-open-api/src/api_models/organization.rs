use brainid_communal::enums::account::OrganizationType;
use brainid_communal::validation::ValidationViolation;
use serde::{Deserialize, Serialize};

use crate::validation::{finish, require_not_blank, require_not_empty, require_present};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OrganizationChildResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub parent_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub display_path: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub code: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub external_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub r#type: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub data_origin: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub order: Option<i32>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub enabled: Option<bool>,
    #[serde(rename = "isLeaf", skip_serializing_if = "Option::is_none")]
    pub leaf: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OrganizationMember {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub user_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub org_id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OrganizationResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub display_path: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub code: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub order: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub r#type: Option<OrganizationType>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub remark: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub custom_fields: Option<serde_json::Map<String, serde_json::Value>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OrganizationCreateParam {
    pub code: Option<String>,
    pub parent_id: Option<String>,
    pub name: Option<String>,
    pub r#type: Option<OrganizationType>,
    pub external_id: Option<String>,
    pub area: Option<String>,
    pub desc: Option<String>,
    pub order: Option<String>,
    pub enabled: Option<bool>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub custom_fields: Option<serde_json::Map<String, serde_json::Value>>,
}

impl OrganizationCreateParam {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "parentId",
            "validation.open_api.parent_id.required",
            self.parent_id.as_deref(),
        );
        require_not_blank(
            &mut violations,
            "name",
            "validation.open_api.org_create.name.required",
            self.name.as_deref(),
        );
        require_present(
            &mut violations,
            "type",
            "validation.open_api.organization_type.required",
            self.r#type.as_ref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OrganizationUpdateParam {
    pub id: Option<String>,
    pub name: Option<String>,
    pub r#type: Option<OrganizationType>,
    pub desc: Option<String>,
    pub order: Option<String>,
    pub enabled: Option<bool>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub custom_fields: Option<serde_json::Map<String, serde_json::Value>>,
}

impl OrganizationUpdateParam {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_not_blank(
            &mut violations,
            "id",
            "validation.open_api.org_update.id.required",
            self.id.as_deref(),
        );
        require_not_blank(
            &mut violations,
            "name",
            "validation.open_api.org_update.name.required",
            self.name.as_deref(),
        );
        require_present(
            &mut violations,
            "type",
            "validation.open_api.organization_type.required",
            self.r#type.as_ref(),
        );
        finish(violations)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn create_validation_reports_required_fields() {
        let violations = OrganizationCreateParam::default().validate().unwrap_err();
        assert_eq!(violations.len(), 3);
        assert_eq!(
            violations[0].message_key(),
            "validation.open_api.parent_id.required"
        );
        assert_eq!(
            violations[1].message_key(),
            "validation.open_api.org_create.name.required"
        );
        assert_eq!(
            violations[2].message_key(),
            "validation.open_api.organization_type.required"
        );
    }

    #[test]
    fn create_deserialises_organization_type_code() {
        let param: OrganizationCreateParam = serde_json::from_value(serde_json::json!({
            "parentId": "root", "name": "Team", "type": "department", "desc": "remark"
        }))
        .unwrap();
        assert_eq!(param.r#type, Some(OrganizationType::Department));
        assert_eq!(param.desc.as_deref(), Some("remark"));
        assert!(param.validate().is_ok());
    }

    #[test]
    fn update_validation_reports_required_fields() {
        let violations = OrganizationUpdateParam::default().validate().unwrap_err();
        assert_eq!(violations.len(), 3);
        assert_eq!(
            violations[0].message_key(),
            "validation.open_api.org_update.id.required"
        );
        assert_eq!(
            violations[1].message_key(),
            "validation.open_api.org_update.name.required"
        );
        assert_eq!(
            violations[2].message_key(),
            "validation.open_api.organization_type.required"
        );
    }

    #[test]
    fn child_result_serialises_leaf_as_is_leaf() {
        let result = OrganizationChildResult {
            leaf: Some(true),
            order: Some(10),
            ..OrganizationChildResult::default()
        };
        let value = serde_json::to_value(result).unwrap();
        assert_eq!(value["isLeaf"], true);
        assert_eq!(value["order"], 10);
        assert!(value.get("leaf").is_none());
    }
}
