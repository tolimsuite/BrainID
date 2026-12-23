use serde::{Deserialize, Serialize};

use crate::constants::PAGE_SIZE;
use crate::domain::BaseRequest;

fn default_page_size() -> i32 {
    PAGE_SIZE
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct GetUserListRequest {
    #[serde(flatten)]
    pub base: BaseRequest,
    #[serde(
        rename = "department_id",
        default,
        skip_serializing_if = "Option::is_none"
    )]
    pub department_id: Option<String>,
    #[serde(rename = "page_size", default = "default_page_size")]
    pub page_size: i32,
    #[serde(
        rename = "page_token",
        default,
        skip_serializing_if = "Option::is_none"
    )]
    pub page_token: Option<String>,
}

impl Default for GetUserListRequest {
    fn default() -> Self {
        Self {
            base: BaseRequest::default(),
            department_id: None,
            page_size: PAGE_SIZE,
            page_token: None,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_department_and_page_fields() {
        let request = GetUserListRequest {
            department_id: Some("dept-1".to_string()),
            page_token: Some("token-1".to_string()),
            ..Default::default()
        };
        let json = serde_json::to_value(&request).unwrap();
        assert_eq!(json["department_id"], "dept-1");
        assert_eq!(json["page_token"], "token-1");
        assert_eq!(json["page_size"], 50);
        assert_eq!(json["user_id_type"], "user_id");
        assert_eq!(json["departmentId_type"], "department_id");
        let decoded: GetUserListRequest = serde_json::from_value(json).unwrap();
        assert_eq!(decoded, request);
    }
}
