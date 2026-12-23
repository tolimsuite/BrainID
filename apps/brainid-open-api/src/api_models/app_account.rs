use brainid_communal::validation::ValidationViolation;
use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

use crate::validation::{finish, require_not_blank, require_present};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OapiV1AppAccountQuery {
    pub app_id: Option<String>,
    pub user_id: Option<String>,
    pub username: Option<String>,
    pub account: Option<String>,
    pub app_name: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccountListResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_template: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_protocol: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_type: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub user_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub username: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub account: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub create_time: Option<NaiveDateTime>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccountCreateParam {
    pub app_id: Option<String>,
    pub user_id: Option<String>,
    pub account: Option<String>,
    pub defaulted: Option<bool>,
}

impl AppAccountCreateParam {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_present(
            &mut violations,
            "appId",
            "validation.open_api.application_id.required",
            self.app_id.as_ref(),
        );
        require_present(
            &mut violations,
            "userId",
            "validation.open_api.user_id.required",
            self.user_id.as_ref(),
        );
        require_not_blank(
            &mut violations,
            "account",
            "validation.open_api.account.required",
            self.account.as_deref(),
        );
        finish(violations)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn query_deserialises_camel_case_parameters() {
        let query: OapiV1AppAccountQuery = serde_json::from_value(serde_json::json!({
            "appId": "app-1",
            "userId": "user-1",
            "appName": "Console"
        }))
        .unwrap();
        assert_eq!(query.app_id.as_deref(), Some("app-1"));
        assert_eq!(query.user_id.as_deref(), Some("user-1"));
        assert_eq!(query.app_name.as_deref(), Some("Console"));
    }

    #[test]
    fn create_param_validation_reports_the_legacy_message_keys() {
        let violations = AppAccountCreateParam::default().validate().unwrap_err();
        assert_eq!(violations.len(), 3);
        assert_eq!(
            violations[0].message_key(),
            "validation.open_api.application_id.required"
        );
        assert_eq!(
            violations[1].message_key(),
            "validation.open_api.user_id.required"
        );
        assert_eq!(
            violations[2].message_key(),
            "validation.open_api.account.required"
        );

        let param = AppAccountCreateParam {
            app_id: Some("app-1".to_string()),
            user_id: Some("user-1".to_string()),
            account: Some("alice".to_string()),
            defaulted: None,
        };
        assert!(param.validate().is_ok());
    }

    #[test]
    fn create_param_deserialises_defaulted_flag() {
        let param: AppAccountCreateParam = serde_json::from_value(serde_json::json!({
            "appId": "app-1", "userId": "u", "account": "alice", "defaulted": true
        }))
        .unwrap();
        assert_eq!(param.defaulted, Some(true));
    }
}
