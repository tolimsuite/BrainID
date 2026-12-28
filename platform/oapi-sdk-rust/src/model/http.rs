use std::collections::HashMap;

use serde_json::Value;

pub const MAX_LOGOUT_NOTIFICATION_BODY_BYTES: usize = 128 * 1024;

/// Framework-independent request abstraction for logout notification endpoints.
#[derive(Debug, Clone)]
pub struct SdkRequest {
    pub method: String,
    pub content_type: Option<String>,
    pub query: HashMap<String, String>,
    pub body: Vec<u8>,
}

impl SdkRequest {
    pub fn new(
        method: impl Into<String>,
        content_type: Option<&str>,
        query: HashMap<String, String>,
        body: Vec<u8>,
    ) -> Self {
        Self {
            method: method.into(),
            content_type: content_type.map(str::to_string),
            query,
            body,
        }
    }
}

/// Framework-independent response produced by the SDK.
#[derive(Debug, Clone)]
pub struct SdkResponse {
    pub status: u16,
    pub headers: Vec<(String, String)>,
    pub body: Vec<u8>,
}

impl SdkResponse {
    pub fn new(status: u16) -> Self {
        Self {
            status,
            headers: Vec::new(),
            body: Vec::new(),
        }
    }

    /// Compact JSON response with `Content-Type: application/json` and `Cache-Control: no-store`.
    pub fn json(status: u16, value: &Value) -> Self {
        let body = serde_json::to_vec(value).unwrap_or_else(|_| b"{}".to_vec());
        let mut response = Self::new(status);
        response.set_header("Content-Type", "application/json");
        response.set_header("Cache-Control", "no-store");
        response.body = body;
        response
    }

    pub fn set_header(&mut self, name: &str, value: &str) {
        self.headers
            .retain(|(existing, _)| !existing.eq_ignore_ascii_case(name));
        self.headers.push((name.to_string(), value.to_string()));
    }

    pub fn add_header(&mut self, name: &str, value: &str) {
        self.headers.push((name.to_string(), value.to_string()));
    }

    pub fn header(&self, name: &str) -> Option<&str> {
        self.headers
            .iter()
            .find(|(existing, _)| existing.eq_ignore_ascii_case(name))
            .map(|(_, value)| value.as_str())
    }

    pub fn body_text(&self) -> String {
        String::from_utf8_lossy(&self.body).into_owned()
    }

    pub fn json_body(&self) -> Option<Value> {
        serde_json::from_slice(&self.body).ok()
    }
}
