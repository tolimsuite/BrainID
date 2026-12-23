use serde::{Deserialize, Serialize};

use crate::constants::PAGE_SIZE;
use crate::domain::BaseRequest;

fn default_page_size() -> i32 {
    PAGE_SIZE
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct GetDeptListRequest {
    #[serde(flatten)]
    pub base: BaseRequest,
    #[serde(rename = "fetch_child", default)]
    pub fetch_child: bool,
    #[serde(rename = "page_size", default = "default_page_size")]
    pub page_size: i32,
    #[serde(
        rename = "page_token",
        default,
        skip_serializing_if = "Option::is_none"
    )]
    pub page_token: Option<String>,
}

impl Default for GetDeptListRequest {
    fn default() -> Self {
        Self {
            base: BaseRequest::default(),
            fetch_child: false,
            page_size: PAGE_SIZE,
            page_token: None,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_default_fields() {
        let json = serde_json::to_value(GetDeptListRequest::default()).unwrap();
        assert_eq!(json["user_id_type"], "user_id");
        assert_eq!(json["departmentId_type"], "department_id");
        assert_eq!(json["fetch_child"], false);
        assert_eq!(json["page_size"], 50);
        assert!(json.get("page_token").is_none());
    }

    #[test]
    fn serializes_page_token_and_decodes_defaults() {
        let request = GetDeptListRequest {
            page_token: Some("token-1".to_string()),
            ..Default::default()
        };
        let json = serde_json::to_value(&request).unwrap();
        assert_eq!(json["page_token"], "token-1");
        let decoded: GetDeptListRequest = serde_json::from_value(json).unwrap();
        assert_eq!(decoded, request);
    }
}
