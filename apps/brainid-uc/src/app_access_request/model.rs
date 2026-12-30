use brainid_communal::enums::app::{
    AppAccessRequestStatus, AppProtocol, AppType, AuthorizationType,
};
use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

use crate::error::{ApiError, FieldViolation, finish, require_not_blank};

pub const MAX_REQUEST_REASON_CHARS: usize = 500;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccessRequestCreateParam {
    pub app_id: Option<String>,
    pub reason: Option<String>,
}

impl AppAccessRequestCreateParam {
    pub fn validate(&self) -> Result<(), ApiError> {
        let mut violations = Vec::new();
        require_not_blank(
            &mut violations,
            "appId",
            "validation.uc.app_id.required",
            self.app_id.as_deref(),
        );
        if self
            .reason
            .as_deref()
            .is_some_and(|reason| reason.chars().count() > MAX_REQUEST_REASON_CHARS)
        {
            violations.push(FieldViolation::new(
                "reason",
                "validation.uc.app_access_request.reason_too_long",
            ));
        }
        finish(violations)
    }

    pub fn normalized_app_id(&self) -> &str {
        self.app_id.as_deref().map(str::trim).unwrap_or_default()
    }

    pub fn normalized_reason(&self) -> Option<String> {
        self.reason
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .map(str::to_string)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccessRequestResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_icon: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_template: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_protocol: Option<AppProtocol>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_type: Option<AppType>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_code: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub user_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub username: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub full_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub avatar: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub reason: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub status: Option<AppAccessRequestStatus>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub review_remark: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub reviewer_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub reviewer_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub reviewed_time: Option<NaiveDateTime>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub create_time: Option<NaiveDateTime>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub update_time: Option<NaiveDateTime>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct RequestableApp {
    pub authorization_type: Option<AuthorizationType>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct AccessRequestOwnership {
    pub user_id: Option<String>,
    pub status: Option<AppAccessRequestStatus>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct NewAppAccessRequest {
    pub id: String,
    pub app_id: String,
    pub user_id: String,
    pub status: AppAccessRequestStatus,
    pub reason: Option<String>,
    pub create_by: String,
    pub update_by: String,
}

#[derive(Debug, Clone, Default, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct MyAccessRequestQuery {
    pub current: Option<i32>,
    pub page_size: Option<i32>,
    pub status: Option<String>,
}

#[cfg(test)]
mod tests {
    use super::*;

    fn violation_fields(error: ApiError) -> Vec<&'static str> {
        match error {
            ApiError::Validation(items) => items.iter().map(|item| item.field).collect(),
            other => panic!("unexpected error: {other:?}"),
        }
    }

    #[test]
    fn validates_app_id_required_and_reason_length() {
        let error = AppAccessRequestCreateParam::default()
            .validate()
            .unwrap_err();
        assert_eq!(violation_fields(error), ["appId"]);
        let at_limit = AppAccessRequestCreateParam {
            app_id: Some("app-1".to_string()),
            reason: Some("a".repeat(MAX_REQUEST_REASON_CHARS)),
        };
        assert!(at_limit.validate().is_ok());
        let error = AppAccessRequestCreateParam {
            app_id: Some("app-1".to_string()),
            reason: Some("a".repeat(MAX_REQUEST_REASON_CHARS + 1)),
        }
        .validate()
        .unwrap_err();
        match error {
            ApiError::Validation(items) => {
                assert_eq!(items.len(), 1);
                assert_eq!(items[0].field, "reason");
                assert_eq!(
                    items[0].message_key,
                    "validation.uc.app_access_request.reason_too_long"
                );
            }
            other => panic!("unexpected error: {other:?}"),
        }
    }

    #[test]
    fn normalizes_blank_reason_and_trims_app_id() {
        let param = AppAccessRequestCreateParam {
            app_id: Some(" app-1 ".to_string()),
            reason: Some("   ".to_string()),
        };
        assert_eq!(param.normalized_app_id(), "app-1");
        assert_eq!(param.normalized_reason(), None);
    }

    #[test]
    fn result_serializes_camel_case_fields() {
        let result = AppAccessRequestResult {
            id: Some("req-1".to_string()),
            app_id: Some("app-1".to_string()),
            app_protocol: Some(AppProtocol::Oidc),
            app_type: Some(AppType::Standard),
            status: Some(AppAccessRequestStatus::Pending),
            reason: Some("need".to_string()),
            ..AppAccessRequestResult::default()
        };
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["id"], "req-1");
        assert_eq!(value["appId"], "app-1");
        assert_eq!(value["appProtocol"], "OIDC");
        assert_eq!(value["appType"], "standard");
        assert_eq!(value["status"], "PENDING");
        assert_eq!(value["reason"], "need");
    }
}
