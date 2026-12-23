use axum::http::StatusCode;
use brainid_core::web;
use brainid_support::exception::{BrainIdException, DEFAULT_EXCEPTION};
use brainid_support::repository::page::Page;
use brainid_support::result::ApiRestResult;
use serde::Serialize;
use serde_json::{Map, Value};

pub fn strip_nulls(value: Value) -> Value {
    match value {
        Value::Object(map) => {
            let mut cleaned = Map::new();
            for (key, value) in map {
                if !value.is_null() {
                    cleaned.insert(key, strip_nulls(value));
                }
            }
            Value::Object(cleaned)
        }
        Value::Array(items) => Value::Array(items.into_iter().map(strip_nulls).collect()),
        other => other,
    }
}

pub fn ok_response<T: Serialize>(data: T) -> axum::response::Response {
    // legacy's RestResultBuilder replaces the success message with
    // `unknown_exception` whenever a successful endpoint returns Boolean.FALSE.
    let value = if serde_json::to_value(&data).ok() == Some(Value::Bool(false)) {
        serde_json::to_value(ApiRestResult::ok(data).message(DEFAULT_EXCEPTION))
    } else {
        serde_json::to_value(ApiRestResult::ok(data))
    }
    .unwrap_or(Value::Null);
    web::json_response(&strip_nulls(value))
}

/// Mirrors `ApiRestResult.ok(data)`: the static factory keeps the success message
/// even when the payload is `false` (unlike `RestResultBuilder`).
pub fn ok_factory_response<T: Serialize>(data: T) -> axum::response::Response {
    let value = serde_json::to_value(ApiRestResult::ok(data)).unwrap_or(Value::Null);
    web::json_response(&strip_nulls(value))
}

pub fn page_response<T: Serialize>(page: Page<T>) -> axum::response::Response {
    if page.list.is_empty() {
        return ok_response(Value::Object(Map::new()));
    }
    ok_response(page)
}

pub fn empty_ok_response() -> axum::response::Response {
    let value = serde_json::to_value(ApiRestResult::<Value>::ok_empty()).unwrap_or(Value::Null);
    web::json_response(&strip_nulls(value))
}

pub fn error_response(error: &BrainIdException) -> axum::response::Response {
    let status =
        StatusCode::from_u16(error.http_status()).unwrap_or(StatusCode::INTERNAL_SERVER_ERROR);
    let body = ApiRestResult::<Value>::from_exception(error);
    let value = serde_json::to_value(&body).unwrap_or(Value::Null);
    let mut response = web::json_response(&strip_nulls(value));
    *response.status_mut() = status;
    response.extensions_mut().insert(error.clone());
    response
}

#[cfg(test)]
mod tests {
    use serde_json::json;

    use super::*;

    #[test]
    fn strips_only_null_object_members() {
        let value = json!({"a": null, "b": {"c": null, "d": 1}, "e": [null, 2]});
        assert_eq!(strip_nulls(value), json!({"b": {"d": 1}, "e": [null, 2]}));
    }

    #[test]
    fn error_response_keeps_the_http_status_and_envelope() {
        let error = BrainIdException::with_status("bad request", 400);
        let response = error_response(&error);
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(
            response.headers().get("content-type").unwrap(),
            "application/json"
        );
    }

    #[tokio::test]
    async fn ok_response_uses_default_exception_message_for_boolean_false() {
        let response = ok_response(false);
        let bytes = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let json: Value = serde_json::from_slice(&bytes).unwrap();
        assert_eq!(json["success"], true);
        assert_eq!(json["result"], false);
        assert_eq!(json["message"], DEFAULT_EXCEPTION);

        let response = ok_response(true);
        let bytes = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let json: Value = serde_json::from_slice(&bytes).unwrap();
        assert_eq!(json["message"], "操作成功");
    }

    #[tokio::test]
    async fn ok_factory_response_keeps_success_message_for_boolean_false() {
        let response = ok_factory_response(false);
        let bytes = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let json: Value = serde_json::from_slice(&bytes).unwrap();
        assert_eq!(json["success"], true);
        assert_eq!(json["result"], false);
        assert_eq!(json["message"], "操作成功");
    }
}
