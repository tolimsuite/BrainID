use serde::{Deserialize, Serialize};

use crate::domain::BaseResponse;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct GetListResponse<T> {
    #[serde(flatten)]
    pub base: BaseResponse,
    #[serde(default)]
    pub data: Option<GetListResponseData<T>>,
}

impl<T> Default for GetListResponse<T> {
    fn default() -> Self {
        Self {
            base: BaseResponse::default(),
            data: None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct GetListResponseData<T> {
    #[serde(rename = "has_more", default)]
    pub has_more: bool,
    #[serde(rename = "page_token", default)]
    pub page_token: Option<String>,
    #[serde(default)]
    pub items: Vec<T>,
}

impl<T> Default for GetListResponseData<T> {
    fn default() -> Self {
        Self {
            has_more: false,
            page_token: None,
            items: Vec::new(),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::domain::response::GetDepartmentResponse;

    #[test]
    fn deserializes_paginated_list_and_failure() {
        let decoded: GetListResponse<GetDepartmentResponse> = serde_json::from_str(
            r#"{"code":0,"msg":"ok","data":{"has_more":true,"page_token":"next","items":[{"open_department_id":"od-1"}]}}"#,
        )
        .unwrap();
        assert!(decoded.base.is_success());
        let data = decoded.data.unwrap();
        assert!(data.has_more);
        assert_eq!(data.page_token.as_deref(), Some("next"));
        assert_eq!(data.items.len(), 1);
        let failure: GetListResponse<GetDepartmentResponse> =
            serde_json::from_str(r#"{"code":40003,"msg":"invalid"}"#).unwrap();
        assert!(!failure.base.is_success());
        assert!(failure.data.is_none());
    }
}
