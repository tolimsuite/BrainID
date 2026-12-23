use brainid_support::trace;
use serde::{Deserialize, Serialize};

use crate::status::{OpenApiException, OpenApiStatus};

/// Open API response envelope: `{code, msg, result?, requestId?}`.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct OpenApiResponse<T> {
    pub code: String,
    pub msg: String,
    #[serde(skip_serializing_if = "Option::is_none", default)]
    pub result: Option<T>,
    #[serde(skip_serializing_if = "Option::is_none", default)]
    pub request_id: Option<String>,
}

impl<T> OpenApiResponse<T> {
    fn construct(code: String, msg: String, result: Option<T>) -> Self {
        Self {
            code,
            msg,
            result,
            request_id: trace::current(),
        }
    }

    pub fn from_status(status: OpenApiStatus) -> Self {
        Self::construct(status.code().to_string(), status.desc(), None)
    }

    pub fn from_exception(exception: &OpenApiException) -> Self {
        Self::construct(
            exception.status().code().to_string(),
            exception.message(),
            None,
        )
    }

    pub fn error(code: impl Into<String>, msg: impl Into<String>) -> Self {
        Self::construct(code.into(), msg.into(), None)
    }

    pub fn success(result: T) -> Self {
        Self::construct(
            OpenApiStatus::Success.code().to_string(),
            OpenApiStatus::Success.desc(),
            Some(result),
        )
    }

    pub fn success_option(result: Option<T>) -> Self {
        Self::construct(
            OpenApiStatus::Success.code().to_string(),
            OpenApiStatus::Success.desc(),
            result,
        )
    }
}

impl<T> OpenApiResponse<T> {
    pub fn success_empty() -> Self {
        Self::from_status(OpenApiStatus::Success)
    }
}

#[cfg(test)]
mod tests {
    use serde_json::json;

    use super::*;

    #[test]
    fn success_envelope_matches_open_api_shape() {
        let value = serde_json::to_value(OpenApiResponse::success("value")).unwrap();
        assert_eq!(value["code"], "0");
        assert_eq!(value["msg"], "成功");
        assert_eq!(value["result"], "value");
        assert!(value.get("requestId").is_none());

        let mut response = OpenApiResponse::success("value");
        response.request_id = Some("request-1".to_string());
        let value = serde_json::to_value(response).unwrap();
        assert_eq!(value["requestId"], "request-1");
        assert!(value.get("request_id").is_none());
    }

    #[test]
    fn null_result_is_omitted() {
        let value = serde_json::to_value(OpenApiResponse::<String>::success_empty()).unwrap();
        assert_eq!(value, json!({"code":"0","msg":"成功"}));
        let value = serde_json::to_value(OpenApiResponse::<String>::success_option(None)).unwrap();
        assert_eq!(value, json!({"code":"0","msg":"成功"}));
    }

    #[test]
    fn error_envelope_carries_catalogue_code_and_message() {
        let value = serde_json::to_value(OpenApiResponse::<()>::from_exception(
            &OpenApiException::new(OpenApiStatus::InsufficientScope),
        ))
        .unwrap();
        assert_eq!(value["code"], "10006");
        assert_eq!(value["msg"], "当前应用缺少所需的 Open API 权限");
        assert!(value.get("result").is_none());
    }
}
