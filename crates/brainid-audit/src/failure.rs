//! Failure result text stored by legacy's `AuditAspect`.
//!
//! When an audited controller throws, the legacy aspect stores
//! `JsonUtils.writeValueAsString(exception)` (or the message of a
//! `ConstraintViolationException`) instead of the HTTP response body. The
//! helpers render the same Jackson shape for the exceptions this port throws.

use std::collections::BTreeMap;

use serde_json::{Map, Value};

/// Jackson serialization of a legacy `BrainIdException` (and its subclasses).
pub fn brain_id_exception(
    error_code: &str,
    description: &str,
    http_status: u16,
    additional: &BTreeMap<String, String>,
) -> String {
    let additional_value = if additional.is_empty() {
        Value::Null
    } else {
        let mut values = Map::new();
        for (key, value) in additional {
            values.insert(key.clone(), Value::String(value.clone()));
        }
        Value::Object(values)
    };
    let summary = summary(error_code, description, additional);
    let mut value = Map::new();
    value.insert("additionalInformation".to_string(), additional_value);
    value.insert("cause".to_string(), Value::Null);
    value.insert(
        "errorCode".to_string(),
        Value::String(error_code.to_string()),
    );
    value.insert(
        "httpStatus".to_string(),
        Value::String(http_status_name(http_status)),
    );
    value.insert(
        "localizedMessage".to_string(),
        Value::String(description.to_string()),
    );
    value.insert(
        "message".to_string(),
        Value::String(description.to_string()),
    );
    value.insert("stackTrace".to_string(), Value::Array(Vec::new()));
    value.insert("summary".to_string(), Value::String(summary));
    value.insert("suppressed".to_string(), Value::Array(Vec::new()));
    Value::Object(value).to_string()
}

fn summary(error_code: &str, description: &str, additional: &BTreeMap<String, String>) -> String {
    let mut builder = String::new();
    builder.push_str("error=\"");
    builder.push_str(error_code);
    builder.push('"');
    builder.push_str(", error_description=\"");
    builder.push_str(description);
    builder.push('"');
    for (key, value) in additional {
        builder.push_str(", ");
        builder.push_str(key);
        builder.push_str("=\"");
        builder.push_str(value);
        builder.push('"');
    }
    builder
}

/// Jackson serialization of a legacy `OpenApiException`.
pub fn open_api_exception(code: &str, message: &str) -> String {
    let mut value = Map::new();
    value.insert("cause".to_string(), Value::Null);
    value.insert("code".to_string(), Value::String(code.to_string()));
    value.insert(
        "localizedMessage".to_string(),
        Value::String(message.to_string()),
    );
    value.insert("message".to_string(), Value::String(message.to_string()));
    value.insert("stackTrace".to_string(), Value::Array(Vec::new()));
    value.insert("suppressed".to_string(), Value::Array(Vec::new()));
    Value::Object(value).to_string()
}

/// `HttpStatus.toString()` from legacy: value, a space and the enum name.
pub fn http_status_name(status: u16) -> String {
    let name = match status {
        200 => "OK",
        201 => "CREATED",
        202 => "ACCEPTED",
        204 => "NO_CONTENT",
        301 => "MOVED_PERMANENTLY",
        302 => "FOUND",
        304 => "NOT_MODIFIED",
        307 => "TEMPORARY_REDIRECT",
        308 => "PERMANENT_REDIRECT",
        400 => "BAD_REQUEST",
        401 => "UNAUTHORIZED",
        402 => "PAYMENT_REQUIRED",
        403 => "FORBIDDEN",
        404 => "NOT_FOUND",
        405 => "METHOD_NOT_ALLOWED",
        406 => "NOT_ACCEPTABLE",
        408 => "REQUEST_TIMEOUT",
        409 => "CONFLICT",
        410 => "GONE",
        412 => "PRECONDITION_FAILED",
        413 => "CONTENT_TOO_LARGE",
        414 => "URI_TOO_LONG",
        415 => "UNSUPPORTED_MEDIA_TYPE",
        422 => "UNPROCESSABLE_CONTENT",
        429 => "TOO_MANY_REQUESTS",
        500 => "INTERNAL_SERVER_ERROR",
        501 => "NOT_IMPLEMENTED",
        502 => "BAD_GATEWAY",
        503 => "SERVICE_UNAVAILABLE",
        504 => "GATEWAY_TIMEOUT",
        _ => "",
    };
    if name.is_empty() {
        status.to_string()
    } else {
        format!("{status} {name}")
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::Value;

    #[test]
    fn brain_id_exception_renders_the_legacy_throwable_shape() {
        let value: Value = serde_json::from_str(&brain_id_exception(
            "user_group_not_exist",
            "无法删除用户组，因为该用户组不存在",
            400,
            &BTreeMap::new(),
        ))
        .unwrap();
        assert_eq!(value["additionalInformation"], Value::Null);
        assert_eq!(value["cause"], Value::Null);
        assert_eq!(value["errorCode"], "user_group_not_exist");
        assert_eq!(value["httpStatus"], "400 BAD_REQUEST");
        assert_eq!(
            value["localizedMessage"],
            "无法删除用户组，因为该用户组不存在"
        );
        assert_eq!(value["message"], "无法删除用户组，因为该用户组不存在");
        assert_eq!(value["stackTrace"], serde_json::json!([]));
        assert_eq!(
            value["summary"],
            "error=\"user_group_not_exist\", error_description=\"无法删除用户组，因为该用户组不存在\""
        );
        assert_eq!(value["suppressed"], serde_json::json!([]));
    }

    #[test]
    fn brain_id_exception_serializes_additional_information_sorted() {
        let mut additional = BTreeMap::new();
        additional.insert("b".to_string(), "2".to_string());
        additional.insert("a".to_string(), "1".to_string());
        let value: Value = serde_json::from_str(&brain_id_exception(
            "unknown_exception",
            "msg",
            500,
            &additional,
        ))
        .unwrap();
        assert_eq!(value["additionalInformation"]["a"], "1");
        assert_eq!(value["additionalInformation"]["b"], "2");
        assert_eq!(
            value["summary"],
            "error=\"unknown_exception\", error_description=\"msg\", a=\"1\", b=\"2\""
        );
        assert_eq!(value["httpStatus"], "500 INTERNAL_SERVER_ERROR");
    }

    #[test]
    fn open_api_exception_renders_the_legacy_runtime_exception_shape() {
        let value: Value =
            serde_json::from_str(&open_api_exception("20001", "用户不存在")).unwrap();
        assert_eq!(value["code"], "20001");
        assert_eq!(value["message"], "用户不存在");
        assert_eq!(value["localizedMessage"], "用户不存在");
        assert_eq!(value["cause"], Value::Null);
        assert_eq!(value["stackTrace"], serde_json::json!([]));
        assert_eq!(value["suppressed"], serde_json::json!([]));
        assert!(value.get("errorCode").is_none());
    }

    #[test]
    fn http_status_name_mirrors_legacy_enum_to_string() {
        assert_eq!(http_status_name(400), "400 BAD_REQUEST");
        assert_eq!(http_status_name(500), "500 INTERNAL_SERVER_ERROR");
        assert_eq!(http_status_name(404), "404 NOT_FOUND");
        assert_eq!(http_status_name(299), "299");
    }
}
