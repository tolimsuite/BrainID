use serde::{Deserialize, Serialize};

use crate::enums::UserStatus;
use crate::validation::{ValidationViolation, finish, require_not_empty};

const GROUP_ID_REQUIRED: &str = "validation.communal.user_group.group_id.required";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserGroupMemberListQuery {
    pub id: Option<String>,
    pub full_name: Option<String>,
}

impl UserGroupMemberListQuery {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_not_empty(&mut violations, "id", GROUP_ID_REQUIRED, self.id.as_deref());
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserListNotInGroupQuery {
    pub id: Option<String>,
    pub keyword: Option<String>,
}

impl UserListNotInGroupQuery {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_not_empty(&mut violations, "id", GROUP_ID_REQUIRED, self.id.as_deref());
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserListQuery {
    pub username: Option<String>,
    pub full_name: Option<String>,
    pub keyword: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub organization_id: Option<String>,
    pub incl_sub_organization: Option<bool>,
    pub status: Option<UserStatus>,
    pub data_origin: Option<String>,
    pub include_administrator: Option<bool>,
    pub allowed_organization_ids: Vec<String>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn user_group_queries_require_a_group_id() {
        for violations in [
            UserGroupMemberListQuery::default()
                .validate()
                .expect_err("missing group id is rejected"),
            UserListNotInGroupQuery {
                id: Some(String::new()),
                ..UserListNotInGroupQuery::default()
            }
            .validate()
            .expect_err("empty group id is rejected"),
        ] {
            assert_eq!(violations.len(), 1);
            assert_eq!(violations[0].field(), "id");
            assert_eq!(
                violations[0].message_key(),
                "validation.communal.user_group.group_id.required"
            );
        }
        assert!(
            UserGroupMemberListQuery {
                id: Some("group-1".to_string()),
                full_name: Some("Alice".to_string()),
            }
            .validate()
            .is_ok()
        );
        assert!(
            UserListNotInGroupQuery {
                id: Some("group-1".to_string()),
                keyword: None,
            }
            .validate()
            .is_ok()
        );
    }

    #[test]
    fn user_list_query_serializes_camel_case_boolean_and_collection_fields() {
        let query = UserListQuery {
            incl_sub_organization: Some(true),
            include_administrator: Some(false),
            status: Some(UserStatus::Enabled),
            allowed_organization_ids: vec!["org-1".to_string(), "org-2".to_string()],
            ..UserListQuery::default()
        };
        let json = serde_json::to_value(&query).expect("query serializes");
        assert_eq!(json["inclSubOrganization"], true);
        assert_eq!(json["includeAdministrator"], false);
        assert_eq!(json["status"], "enabled");
        assert_eq!(json["allowedOrganizationIds"][1], "org-2");
        assert!(json.get("incl_sub_organization").is_none());
        let decoded: UserListQuery = serde_json::from_str(
            r#"{"username":"alice","inclSubOrganization":true,"allowedOrganizationIds":["org-1"]}"#,
        )
        .expect("query deserializes");
        assert_eq!(decoded.username.as_deref(), Some("alice"));
        assert_eq!(decoded.incl_sub_organization, Some(true));
        assert_eq!(decoded.allowed_organization_ids, vec!["org-1".to_string()]);
    }

    #[test]
    fn group_member_query_serializes_full_name_as_camel_case() {
        let query = UserGroupMemberListQuery {
            id: Some("group-1".to_string()),
            full_name: Some("Alice".to_string()),
        };
        let json = serde_json::to_value(&query).expect("query serializes");
        assert_eq!(json["fullName"], "Alice");
        assert_eq!(json["id"], "group-1");
    }
}
