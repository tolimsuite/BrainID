use brainid_support::repository::base::BaseEntity;
use serde::{Deserialize, Serialize};

use crate::enums::account::{CustomFieldScope, CustomFieldType};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct CustomFieldEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub scope: Option<CustomFieldScope>,
    pub key: Option<String>,
    pub label: Option<String>,
    pub field_type: Option<CustomFieldType>,
    pub required: bool,
    pub options: Vec<String>,
    pub enabled: bool,
    pub sort: i32,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn custom_field_entity_serializes_definition_fields() {
        let entity = CustomFieldEntity {
            base: BaseEntity {
                id: Some("field-1".to_string()),
                ..BaseEntity::default()
            },
            scope: Some(CustomFieldScope::User),
            key: Some("employee_no".to_string()),
            label: Some("Employee number".to_string()),
            field_type: Some(CustomFieldType::Text),
            required: true,
            options: vec!["A".to_string(), "B".to_string()],
            enabled: true,
            sort: 10,
        };
        let json = serde_json::to_value(&entity).expect("custom field serializes");
        assert_eq!(json["scope"], "USER");
        assert_eq!(json["key"], "employee_no");
        assert_eq!(json["label"], "Employee number");
        assert_eq!(json["fieldType"], "TEXT");
        assert_eq!(json["required"], true);
        assert_eq!(json["options"], serde_json::json!(["A", "B"]));
        assert_eq!(json["enabled"], true);
        assert_eq!(json["sort"], 10);
        let decoded: CustomFieldEntity =
            serde_json::from_value(json).expect("custom field deserializes");
        assert_eq!(decoded, entity);
    }
}
