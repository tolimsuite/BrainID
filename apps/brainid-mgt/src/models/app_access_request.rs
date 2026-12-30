use brainid_communal::enums::app::{AppAccessRequestStatus, AppProtocol, AppType};
use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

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

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccessRequestReviewParam {
    pub id: Option<String>,
    pub remark: Option<String>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn review_param_deserializes_camel_case_and_result_serializes_fields() {
        let param: AppAccessRequestReviewParam =
            serde_json::from_value(serde_json::json!({"id": "req-1", "remark": "ok"})).unwrap();
        assert_eq!(param.id.as_deref(), Some("req-1"));
        assert_eq!(param.remark.as_deref(), Some("ok"));
        let result = AppAccessRequestResult {
            id: Some("req-1".to_string()),
            app_id: Some("app-1".to_string()),
            app_protocol: Some(AppProtocol::Oidc),
            app_type: Some(AppType::Standard),
            status: Some(AppAccessRequestStatus::Approved),
            ..AppAccessRequestResult::default()
        };
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["id"], "req-1");
        assert_eq!(value["appId"], "app-1");
        assert_eq!(value["appProtocol"], "OIDC");
        assert_eq!(value["appType"], "standard");
        assert_eq!(value["status"], "APPROVED");
    }
}
