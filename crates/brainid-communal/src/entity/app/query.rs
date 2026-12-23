use serde::{Deserialize, Serialize};

use crate::enums::app::{AppGroupType, AppPolicySubjectType};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccessPolicyQueryParam {
    pub app_id: Option<String>,
    pub subject_name: Option<String>,
    pub subject_id: Option<String>,
    pub subject_type: Option<AppPolicySubjectType>,
    pub app_name: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccountQueryParam {
    pub app_id: Option<String>,
    pub user_id: Option<String>,
    pub username: Option<String>,
    pub account: Option<String>,
    pub app_name: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppGroupAssociationListQueryParam {
    pub id: Option<String>,
    pub app_name: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppGroupQueryParam {
    pub name: Option<String>,
    pub app_name: Option<String>,
    pub code: Option<String>,
    pub r#type: Option<AppGroupType>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct GetAppListQueryParam {
    pub name: Option<String>,
    pub group_id: Option<String>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn app_query_params_serialize_camel_case_fields() {
        let policy = AppAccessPolicyQueryParam {
            app_id: Some("app-1".to_string()),
            subject_name: Some("Administrators".to_string()),
            subject_type: Some(AppPolicySubjectType::UserGroup),
            ..AppAccessPolicyQueryParam::default()
        };
        let json = serde_json::to_value(&policy).expect("policy query serializes");
        assert_eq!(json["appId"], "app-1");
        assert_eq!(json["subjectName"], "Administrators");
        assert_eq!(json["subjectType"], "USER_GROUP");

        let account = AppAccountQueryParam {
            user_id: Some("user-1".to_string()),
            app_name: Some("Console".to_string()),
            ..AppAccountQueryParam::default()
        };
        let json = serde_json::to_value(&account).expect("account query serializes");
        assert_eq!(json["userId"], "user-1");
        assert_eq!(json["appName"], "Console");

        let group = AppGroupQueryParam {
            r#type: Some(AppGroupType::Default),
            ..AppGroupQueryParam::default()
        };
        let json = serde_json::to_value(&group).expect("group query serializes");
        assert_eq!(json["type"], "default");

        let list = GetAppListQueryParam {
            group_id: Some("group-1".to_string()),
            ..GetAppListQueryParam::default()
        };
        let json = serde_json::to_value(&list).expect("app list query serializes");
        assert_eq!(json["groupId"], "group-1");

        let association = AppGroupAssociationListQueryParam {
            app_name: Some("Console".to_string()),
            ..AppGroupAssociationListQueryParam::default()
        };
        let json = serde_json::to_value(&association).expect("association query serializes");
        assert_eq!(json["appName"], "Console");
    }
}
