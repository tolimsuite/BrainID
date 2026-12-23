use serde::{Deserialize, Serialize};

use crate::exception::{BrainIdException, DEFAULT_EXCEPTION, ExceptionStatus};
use crate::i18n::Messages;
use crate::trace;

pub const SUCCESS: &str = "200";

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ApiRestResult<T> {
    pub status: String,
    pub message: String,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub result: Option<T>,
    pub success: bool,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub request_id: Option<String>,
}

impl<T> ApiRestResult<T> {
    fn construct(status: String, message: String, result: Option<T>) -> Self {
        let success = status == SUCCESS;
        Self {
            status,
            message,
            result,
            success,
            request_id: trace::current(),
        }
    }

    pub fn ok(data: T) -> Self {
        Self::construct(
            SUCCESS.to_string(),
            Messages::get0("error.support.result.success"),
            Some(data),
        )
    }

    pub fn ok_empty() -> Self {
        Self::construct(
            SUCCESS.to_string(),
            Messages::get0("error.support.result.success"),
            None,
        )
    }

    pub fn err() -> Self {
        Self::construct(
            ExceptionStatus::Ex900001.code().to_string(),
            ExceptionStatus::Ex900001.message(crate::i18n::current_locale()),
            None,
        )
    }

    pub fn err_with_data(data: T) -> Self {
        Self::construct(
            ExceptionStatus::Ex900001.code().to_string(),
            ExceptionStatus::Ex900001.message(crate::i18n::current_locale()),
            Some(data),
        )
    }

    pub fn err_message(message: impl Into<String>, code: impl Into<String>) -> Self {
        Self::construct(code.into(), message.into(), None)
    }

    pub fn from_exception(exception: &BrainIdException) -> Self {
        Self::construct(
            exception.http_status().to_string(),
            exception.description().to_string(),
            None,
        )
    }

    pub fn result(mut self, result: T) -> Self {
        self.result = Some(result);
        self
    }

    pub fn status(mut self, status: impl Into<String>) -> Self {
        self.status = status.into();
        self.success = self.status == SUCCESS;
        self
    }

    pub fn message(mut self, message: impl Into<String>) -> Self {
        self.message = message.into();
        self
    }

    pub fn success(mut self, success: bool) -> Self {
        self.success = success;
        self
    }

    pub fn build(mut self) -> Self {
        if self.status.trim().is_empty() {
            self.status = SUCCESS.to_string();
        }
        if self.status != SUCCESS && self.message.trim().is_empty() {
            self.message = DEFAULT_EXCEPTION.to_string();
        }
        self.success = self.status == SUCCESS;
        self
    }

    pub fn with_request_id(mut self, request_id: Option<String>) -> Self {
        self.request_id = request_id;
        self
    }
}

impl<T: Default> Default for ApiRestResult<T> {
    fn default() -> Self {
        Self::ok(T::default())
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::i18n::Locale;

    #[test]
    fn success_serializes_the_existing_envelope() {
        let value = serde_json::to_value(ApiRestResult::ok(42)).unwrap();
        assert_eq!(value["status"], "200");
        assert_eq!(value["message"], "操作成功");
        assert_eq!(value["result"], 42);
        assert_eq!(value["success"], true);
        assert!(value.get("requestId").is_none());
    }

    #[test]
    fn empty_success_omits_null_result() {
        let value = serde_json::to_value(ApiRestResult::<i32>::ok_empty()).unwrap();
        assert!(value.get("result").is_none());
        assert_eq!(value["success"], true);
    }

    #[test]
    fn default_error_uses_ex900001() {
        let rt = tokio::runtime::Builder::new_current_thread()
            .build()
            .unwrap();
        let value = rt.block_on(async {
            crate::i18n::with_locale(Locale::ZhCn, async {
                serde_json::to_value(ApiRestResult::<()>::err()).unwrap()
            })
            .await
        });
        assert_eq!(value["status"], "EX900001");
        assert_eq!(value["success"], false);
        assert_eq!(value["message"], "系统错误，请稍后重试");
    }
}
