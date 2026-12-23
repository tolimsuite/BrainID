use serde::{Deserialize, Serialize};

use crate::domain::BaseResponse;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct GetDetailsResponse<T> {
    #[serde(flatten)]
    pub base: BaseResponse,
    #[serde(default)]
    pub data: Option<GetDetailsResponseData<T>>,
}

impl<T> Default for GetDetailsResponse<T> {
    fn default() -> Self {
        Self {
            base: BaseResponse::default(),
            data: None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct GetDetailsResponseData<T> {
    #[serde(default)]
    pub department: Option<T>,
    #[serde(default)]
    pub user: Option<T>,
}

impl<T> Default for GetDetailsResponseData<T> {
    fn default() -> Self {
        Self {
            department: None,
            user: None,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::domain::response::GetUserResponse;

    #[test]
    fn deserializes_user_details_and_failure_responses() {
        let decoded: GetDetailsResponse<GetUserResponse> =
            serde_json::from_str(r#"{"code":0,"msg":"ok","data":{"user":{"user_id":"u-1"}}}"#)
                .unwrap();
        assert!(decoded.base.is_success());
        let data = decoded.data.unwrap();
        assert!(data.department.is_none());
        assert_eq!(data.user.unwrap().user_id.as_deref(), Some("u-1"));
        let failure: GetDetailsResponse<GetUserResponse> =
            serde_json::from_str(r#"{"code":40003,"msg":"invalid"}"#).unwrap();
        assert!(!failure.base.is_success());
        assert!(failure.data.is_none());
    }
}
