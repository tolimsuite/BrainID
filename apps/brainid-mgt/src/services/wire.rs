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

fn envelope_response(value: Value, message: Option<&str>) -> axum::response::Response {
    let cleaned = strip_nulls(value);
    let mut result = if cleaned.is_null() {
        ApiRestResult::<Value>::ok_empty()
    } else {
        ApiRestResult::ok(cleaned)
    };
    if let Some(message) = message {
        result = result.message(message);
    }
    web::json_response(&result)
}

pub fn ok_response<T: Serialize>(data: T) -> axum::response::Response {
    let value = match serde_json::to_value(&data) {
        Ok(value) => value,
        // Matches the previous fallback when the data itself cannot be serialized.
        Err(_) => return web::json_response(&Value::Null),
    };
    if value == Value::Bool(false) {
        envelope_response(value, Some(DEFAULT_EXCEPTION))
    } else {
        envelope_response(value, None)
    }
}

pub fn ok_factory_response<T: Serialize>(data: T) -> axum::response::Response {
    let value = match serde_json::to_value(&data) {
        Ok(value) => value,
        Err(_) => return web::json_response(&Value::Null),
    };
    envelope_response(value, None)
}

pub fn page_response<T: Serialize>(page: Page<T>) -> axum::response::Response {
    if page.list.is_empty() {
        return ok_response(Value::Object(Map::new()));
    }
    ok_response(page)
}

pub fn empty_ok_response() -> axum::response::Response {
    web::json_response(&ApiRestResult::<Value>::ok_empty())
}

pub fn error_response(error: &BrainIdException) -> axum::response::Response {
    let status =
        StatusCode::from_u16(error.http_status()).unwrap_or(StatusCode::INTERNAL_SERVER_ERROR);
    let body = ApiRestResult::<Value>::from_exception(error);
    let mut response = web::json_response(&body);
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
    async fn ok_response_strips_nested_nulls_and_omits_a_null_result() {
        #[derive(Serialize)]
        struct Data {
            name: &'static str,
            description: Option<&'static str>,
        }
        let response = ok_response(Data {
            name: "alice",
            description: None,
        });
        let bytes = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let json: Value = serde_json::from_slice(&bytes).unwrap();
        assert_eq!(json["success"], true);
        assert_eq!(json["result"], json!({ "name": "alice" }));
        assert!(json["result"].get("description").is_none());

        let response = ok_response(Value::Null);
        let bytes = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let json: Value = serde_json::from_slice(&bytes).unwrap();
        assert!(json.get("result").is_none());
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
