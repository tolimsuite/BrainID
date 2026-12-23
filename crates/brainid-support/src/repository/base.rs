use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

pub const CREATE_BY: &str = "createBy";
pub const CREATE_TIME: &str = "createTime";
pub const LAST_MODIFIED_BY: &str = "updateBy";
pub const LAST_MODIFIED_TIME: &str = "updateTime";
pub const IS_DELETED_COLUMN: &str = "is_deleted";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdEntity {
    pub id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct BaseEntity {
    pub id: Option<String>,
    pub create_by: Option<String>,
    pub create_time: Option<NaiveDateTime>,
    pub update_by: Option<String>,
    pub update_time: Option<NaiveDateTime>,
    pub remark: Option<String>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_audit_fields_in_camel_case() {
        let entity = BaseEntity {
            id: Some("1".to_string()),
            create_by: Some("admin".to_string()),
            remark: Some("note".to_string()),
            ..BaseEntity::default()
        };
        let value = serde_json::to_value(&entity).unwrap();
        assert_eq!(value["createBy"], "admin");
        assert_eq!(value["remark"], "note");
        let decoded: BaseEntity = serde_json::from_str(r#"{"id":"1","updateBy":"root"}"#).unwrap();
        assert_eq!(decoded.id.as_deref(), Some("1"));
        assert_eq!(decoded.update_by.as_deref(), Some("root"));
    }

    #[test]
    fn exposes_the_base_entity_column_names() {
        assert_eq!(CREATE_BY, "createBy");
        assert_eq!(LAST_MODIFIED_BY, "updateBy");
        assert_eq!(LAST_MODIFIED_TIME, "updateTime");
        assert_eq!(IS_DELETED_COLUMN, "is_deleted");
    }
}
