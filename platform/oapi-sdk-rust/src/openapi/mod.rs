use std::collections::HashMap;
use std::fmt;
use std::time::Duration;

use reqwest::header::{ACCEPT, AUTHORIZATION, CONTENT_TYPE, HeaderMap, HeaderName, HeaderValue};
use serde_json::{Map, Value, json};
use tokio::sync::Mutex;
use url::Url;

use crate::config::BrainIDConfig;
use crate::error::{BrainIDError, OpenApiError};
use crate::model::{AccessToken, OpenApiAuth, QueryParams};
use crate::store::system_now_seconds;

const ACCESS_TOKEN_HEADER: &str = "x-brainid-access-token";

/// BrainID Open API client with application token cache and automatic 401 refresh.
pub struct BrainIDOpenApiClient {
    base_url: String,
    client_id: String,
    client_secret: String,
    http: reqwest::Client,
    token_cache: Mutex<Option<AccessToken>>,
}

impl fmt::Debug for BrainIDOpenApiClient {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("BrainIDOpenApiClient")
            .field("base_url", &self.base_url)
            .field("client_id", &self.client_id)
            .field("client_secret", &"<redacted>")
            .finish()
    }
}

impl BrainIDOpenApiClient {
    /// Create a client with default 10 second timeout.
    pub fn new(
        base_url: impl Into<String>,
        client_id: impl Into<String>,
        client_secret: impl Into<String>,
    ) -> Result<Self, BrainIDError> {
        Self::with_timeout(base_url, client_id, client_secret, 10)
    }

    pub fn with_timeout(
        base_url: impl Into<String>,
        client_id: impl Into<String>,
        client_secret: impl Into<String>,
        timeout_seconds: u64,
    ) -> Result<Self, BrainIDError> {
        let base_url = base_url.into().trim().trim_end_matches('/').to_string();
        let parsed = Url::parse(&base_url)
            .map_err(|_| BrainIDError::ConfigError("openapi_base_url is not a valid URL".to_string()))?;
        if !matches!(parsed.scheme(), "http" | "https") || parsed.host_str().is_none() {
            return Err(BrainIDError::ConfigError(
                "openapi_base_url must be an http or https URL".to_string(),
            ));
        }
        let client_id = client_id.into();
        let client_secret = client_secret.into();
        if client_id.trim().is_empty() || client_secret.trim().is_empty() {
            return Err(BrainIDError::ConfigError(
                "client_id and client_secret are required".to_string(),
            ));
        }
        let http = reqwest::Client::builder()
            .timeout(Duration::from_secs(timeout_seconds.max(1)))
            .build()
            .map_err(|error| {
                BrainIDError::ConfigError(format!("failed to build HTTP client: {error}"))
            })?;
        Ok(Self {
            base_url,
            client_id,
            client_secret,
            http,
            token_cache: Mutex::new(None),
        })
    }

    /// Create a client from the main SDK configuration.
    pub fn from_config(config: &BrainIDConfig) -> Result<Self, BrainIDError> {
        config.validate()?;
        Self::with_timeout(
            config.openapi_base_url(),
            config.client_id.clone(),
            config.client_secret.clone(),
            config.http_timeout_seconds,
        )
    }

    pub fn base_url(&self) -> &str {
        &self.base_url
    }

    /// Clear the cached application access token.
    pub async fn clear_cache(&self) {
        let mut guard = self.token_cache.lock().await;
        *guard = None;
    }

    /// Get a cached application access token, fetching a new one if expired or forced.
    pub async fn get_access_token(&self, force_refresh: bool) -> Result<AccessToken, BrainIDError> {
        let mut guard = self.token_cache.lock().await;
        let now = system_now_seconds();
        if !force_refresh {
            if let Some(token) = guard.as_ref() {
                if now < token.expires_at_unix {
                    return Ok(token.clone());
                }
            }
        }
        let token = self.fetch_access_token().await?;
        *guard = Some(token.clone());
        Ok(token)
    }

    async fn fetch_access_token(&self) -> Result<AccessToken, BrainIDError> {
        let url = format!("{}/auth/access_token", self.base_url);
        let body = json!({
            "client_id": self.client_id,
            "client_secret": self.client_secret,
        });
        let (status, text) = self.post_json(&url, &body, None).await?;
        parse_access_token_response(status, &text)
    }

    async fn post_json(
        &self,
        url: &str,
        body: &Value,
        app_token: Option<&str>,
    ) -> Result<(u16, String), BrainIDError> {
        let mut headers = HeaderMap::new();
        headers.insert(CONTENT_TYPE, HeaderValue::from_static("application/json"));
        headers.insert(ACCEPT, HeaderValue::from_static("application/json"));
        if let Some(token) = app_token {
            headers.insert(
                HeaderName::from_static(ACCESS_TOKEN_HEADER),
                HeaderValue::from_str(token).map_err(|_| {
                    BrainIDError::OpenApiError(OpenApiError::new(
                        None,
                        None,
                        Some("invalid access token header value".to_string()),
                        None,
                    ))
                })?,
            );
        }
        let body_bytes = serde_json::to_vec(body).map_err(|error| {
            BrainIDError::OpenApiError(OpenApiError::new(
                None,
                None,
                Some(format!("failed to encode request body: {error}")),
                None,
            ))
        })?;
        let response = self
            .http
            .post(url)
            .headers(headers)
            .body(body_bytes)
            .send()
            .await
            .map_err(|error| {
                BrainIDError::OpenApiError(OpenApiError::new(
                    None,
                    None,
                    Some(format!("request failed: {error}")),
                    None,
                ))
            })?;
        let status = response.status().as_u16();
        let text = response.text().await.map_err(|error| {
            BrainIDError::OpenApiError(OpenApiError::new(
                Some(status),
                None,
                Some(format!("failed to read response: {error}")),
                None,
            ))
        })?;
        Ok((status, text))
    }

    fn envelope_error(
        &self,
        status: u16,
        text: &str,
        fallback_msg: &str,
    ) -> BrainIDError {
        let parsed: Option<Value> = serde_json::from_str(text).ok();
        let (code, msg) = code_and_message(parsed.as_ref());
        BrainIDError::OpenApiError(OpenApiError::new(
            Some(status),
            code,
            msg.or_else(|| Some(fallback_msg.to_string())),
            Some(text.to_string()),
        ))
    }

    /// Introspect the current application token (or an explicit token).
    pub async fn introspect_access_token(
        &self,
        token: Option<&str>,
    ) -> Result<Map<String, Value>, BrainIDError> {
        let app_token = self.get_access_token(false).await?;
        let body = match token {
            Some(token) => json!({"token": token}),
            None => json!({}),
        };
        let url = format!("{}/auth/access_token/introspect", self.base_url);
        let (status, text) = self
            .post_json(&url, &body, Some(&app_token.access_token))
            .await?;
        if !(200..300).contains(&status) {
            return Err(self.envelope_error(status, &text, "introspection failed"));
        }
        let parsed: Value = serde_json::from_str(&text).map_err(|_| {
            self.envelope_error(status, &text, "invalid JSON response")
        })?;
        let object = parsed.as_object().ok_or_else(|| {
            self.envelope_error(status, &text, "response is not a JSON object")
        })?;
        if !code_is_ok_object(object) {
            return Err(self.envelope_error(status, &text, "introspection failed"));
        }
        match object.get("result") {
            Some(Value::Object(result)) => Ok(result.clone()),
            _ => Err(self.envelope_error(status, &text, "missing result")),
        }
    }

    /// Revoke the current application token (or an explicit token).
    pub async fn revoke_access_token(&self, token: Option<&str>) -> Result<bool, BrainIDError> {
        let app_token = self.get_access_token(false).await?;
        let body = match token {
            Some(token) => json!({"token": token}),
            None => json!({}),
        };
        let url = format!("{}/auth/access_token/revoke", self.base_url);
        let (status, text) = self
            .post_json(&url, &body, Some(&app_token.access_token))
            .await?;
        if !(200..300).contains(&status) {
            return Err(self.envelope_error(status, &text, "revocation failed"));
        }
        let parsed: Value = serde_json::from_str(&text)
            .map_err(|_| self.envelope_error(status, &text, "invalid JSON response"))?;
        let object = parsed
            .as_object()
            .ok_or_else(|| self.envelope_error(status, &text, "response is not a JSON object"))?;
        if !code_is_ok_object(object) {
            return Err(self.envelope_error(status, &text, "revocation failed"));
        }
        match object.get("result").and_then(Value::as_bool) {
            Some(result) => Ok(result),
            None => Err(self.envelope_error(status, &text, "missing result")),
        }
    }

    /// Rotate the application token and replace the cached value.
    pub async fn renew_access_token(&self) -> Result<AccessToken, BrainIDError> {
        let app_token = self.get_access_token(false).await?;
        let url = format!("{}/auth/access_token/renew", self.base_url);
        let (status, text) = self
            .post_json(&url, &json!({}), Some(&app_token.access_token))
            .await?;
        let token = parse_access_token_response(status, &text)?;
        let mut guard = self.token_cache.lock().await;
        *guard = Some(token.clone());
        Ok(token)
    }

    /// Send an authenticated Open API request and return parsed JSON or text.
    #[allow(clippy::too_many_arguments)]
    pub async fn request(
        &self,
        method: &str,
        path: &str,
        query: Option<&QueryParams>,
        json_body: Option<&Value>,
        headers: Option<&HashMap<String, String>>,
        auth: OpenApiAuth,
        bearer_token: Option<&str>,
    ) -> Result<Value, BrainIDError> {
        let method = reqwest::Method::from_bytes(method.trim().to_ascii_uppercase().as_bytes())
            .map_err(|_| BrainIDError::InvalidRequest("invalid HTTP method".to_string()))?;
        let url = self.build_url(path, query);
        let body_bytes = match json_body {
            Some(body) => Some(serde_json::to_vec(body).map_err(|error| {
                BrainIDError::InvalidRequest(format!("failed to encode JSON body: {error}"))
            })?),
            None => None,
        };

        let mut user_token: Option<String> = None;
        if auth == OpenApiAuth::User {
            let token = bearer_token
                .map(str::trim)
                .filter(|token| !token.is_empty())
                .ok_or_else(|| {
                    BrainIDError::InvalidRequest(
                        "bearer_token is required when auth is user".to_string(),
                    )
                })?;
            user_token = Some(token.to_string());
        }

        let mut attempt = 0;
        loop {
            let app_token = match auth {
                OpenApiAuth::App => {
                    let token = self.get_access_token(attempt > 0).await?;
                    Some(token.access_token)
                }
                _ => None,
            };
            let mut header_map = HeaderMap::new();
            header_map.insert(ACCEPT, HeaderValue::from_static("application/json"));
            if json_body.is_some() {
                header_map.insert(CONTENT_TYPE, HeaderValue::from_static("application/json"));
            }
            match auth {
                OpenApiAuth::App => {
                    if let Some(token) = app_token.as_deref() {
                        let value = HeaderValue::from_str(token).map_err(|_| {
                            BrainIDError::OpenApiError(OpenApiError::new(
                                None,
                                None,
                                Some("invalid access token header value".to_string()),
                                None,
                            ))
                        })?;
                        header_map.insert(HeaderName::from_static(ACCESS_TOKEN_HEADER), value);
                    }
                }
                OpenApiAuth::User => {
                    if let Some(token) = user_token.as_deref() {
                        let value = HeaderValue::from_str(&format!("Bearer {token}")).map_err(
                            |_| {
                                BrainIDError::InvalidRequest(
                                    "invalid bearer token header value".to_string(),
                                )
                            },
                        )?;
                        header_map.insert(AUTHORIZATION, value);
                    }
                }
                OpenApiAuth::None => {}
            }
            if let Some(custom_headers) = headers {
                for (name, value) in custom_headers {
                    let header_name = HeaderName::from_bytes(name.trim().as_bytes()).map_err(
                        |_| BrainIDError::InvalidRequest(format!("invalid header name: {name}")),
                    )?;
                    let header_value = HeaderValue::from_str(value).map_err(|_| {
                        BrainIDError::InvalidRequest(format!("invalid header value for {name}"))
                    })?;
                    header_map.insert(header_name, header_value);
                }
            }

            let mut builder = self
                .http
                .request(method.clone(), &url)
                .headers(header_map);
            if let Some(bytes) = &body_bytes {
                builder = builder.body(bytes.clone());
            }
            let response = builder.send().await.map_err(|error| {
                BrainIDError::OpenApiError(OpenApiError::new(
                    None,
                    None,
                    Some(format!("request failed: {error}")),
                    None,
                ))
            })?;
            let status = response.status().as_u16();
            let text = response.text().await.map_err(|error| {
                BrainIDError::OpenApiError(OpenApiError::new(
                    Some(status),
                    None,
                    Some(format!("failed to read response: {error}")),
                    None,
                ))
            })?;
            if auth == OpenApiAuth::App && status == 401 && attempt == 0 {
                // The next loop iteration forces a token refresh and retries exactly once.
                attempt = 1;
                continue;
            }
            if !(200..300).contains(&status) {
                return Err(self.envelope_error(status, &text, "request failed"));
            }
            return Ok(parse_response_value(&text));
        }
    }

    fn build_url(&self, path: &str, query: Option<&QueryParams>) -> String {
        let lowercase_path = path.to_ascii_lowercase();
        let mut url = if lowercase_path.starts_with("http://")
            || lowercase_path.starts_with("https://")
        {
            path.to_string()
        } else {
            format!(
                "{}/{}",
                self.base_url.trim_end_matches('/'),
                path.trim_start_matches('/')
            )
        };
        let Some(query) = query else {
            return url;
        };
        let mut serializer = url::form_urlencoded::Serializer::new(String::new());
        for (key, value) in query {
            append_query_value(&mut serializer, key, value);
        }
        let query_string = serializer.finish();
        if !query_string.is_empty() {
            if url.ends_with('?') || url.ends_with('&') {
                // already has a trailing separator
            } else if url.contains('?') {
                url.push('&');
            } else {
                url.push('?');
            }
            url.push_str(&query_string);
        }
        url
    }
}

fn append_query_value(
    serializer: &mut url::form_urlencoded::Serializer<'_, String>,
    key: &str,
    value: &Value,
) {
    match value {
        Value::Null => {}
        Value::String(text) => {
            serializer.append_pair(key, text);
        }
        Value::Bool(flag) => {
            serializer.append_pair(key, if *flag { "true" } else { "false" });
        }
        Value::Number(number) => {
            serializer.append_pair(key, &number.to_string());
        }
        Value::Array(items) => {
            for item in items {
                if item.is_null() {
                    continue;
                }
                match item {
                    Value::String(text) => {
                        serializer.append_pair(key, text);
                    }
                    Value::Bool(flag) => {
                        serializer.append_pair(key, if *flag { "true" } else { "false" });
                    }
                    Value::Number(number) => {
                        serializer.append_pair(key, &number.to_string());
                    }
                    other => {
                        serializer.append_pair(key, &other.to_string());
                    }
                }
            }
        }
        Value::Object(_) => {
            serializer.append_pair(key, &value.to_string());
        }
    }
}

fn parse_response_value(text: &str) -> Value {
    serde_json::from_str(text).unwrap_or_else(|_| Value::String(text.to_string()))
}

fn code_and_message(value: Option<&Value>) -> (Option<String>, Option<String>) {
    let Some(Value::Object(object)) = value else {
        return (None, None);
    };
    let code = object.get("code").and_then(|code| match code {
        Value::String(text) => Some(text.clone()),
        Value::Number(number) => Some(number.to_string()),
        _ => None,
    });
    let msg = object.get("msg").and_then(|msg| match msg {
        Value::String(text) => Some(text.clone()),
        Value::Number(number) => Some(number.to_string()),
        _ => None,
    });
    (code, msg)
}

fn code_is_ok_object(object: &Map<String, Value>) -> bool {
    match object.get("code") {
        None | Some(Value::Null) => true,
        Some(Value::String(text)) => text == "0",
        Some(Value::Number(number)) => {
            number.as_i64() == Some(0) || number.as_u64() == Some(0)
        }
        _ => false,
    }
}

fn access_token_code_is_ok(object: &Map<String, Value>) -> bool {
    match object.get("code") {
        None | Some(Value::Null) => true,
        Some(Value::String(text)) => text.is_empty() || text == "0",
        Some(Value::Number(number)) => {
            number.as_i64() == Some(0) || number.as_u64() == Some(0)
        }
        _ => false,
    }
}

fn parse_u64(value: Option<&Value>) -> Option<u64> {
    match value? {
        Value::Number(number) => {
            if let Some(value) = number.as_u64() {
                Some(value)
            } else {
                u64::try_from(number.as_i64()?).ok()
            }
        }
        Value::String(text) => text.trim().parse::<u64>().ok(),
        _ => None,
    }
}

fn parse_access_token_response(status: u16, text: &str) -> Result<AccessToken, BrainIDError> {
    let parsed: Option<Value> = serde_json::from_str(text).ok();
    let (code, msg) = code_and_message(parsed.as_ref());
    if !(200..300).contains(&status) {
        return Err(OpenApiError::new(
            Some(status),
            code,
            msg.or_else(|| Some(format!("HTTP {status}"))),
            Some(text.to_string()),
        )
        .into());
    }
    let Some(Value::Object(object)) = parsed else {
        return Err(OpenApiError::new(
            Some(status),
            None,
            Some("invalid JSON response".to_string()),
            Some(text.to_string()),
        )
        .into());
    };
    if !access_token_code_is_ok(&object) {
        return Err(OpenApiError::new(
            Some(status),
            code,
            msg,
            Some(text.to_string()),
        )
        .into());
    }
    let access_token = match object.get("access_token") {
        Some(Value::String(token)) if !token.trim().is_empty() => token.clone(),
        _ => {
            return Err(OpenApiError::new(
                Some(status),
                code,
                msg.or_else(|| Some("missing access_token".to_string())),
                Some(text.to_string()),
            )
            .into());
        }
    };
    let expires_in = match parse_u64(object.get("expires_in")) {
        Some(value) => value,
        None => {
            return Err(OpenApiError::new(
                Some(status),
                code,
                msg.or_else(|| Some("invalid expires_in".to_string())),
                Some(text.to_string()),
            )
            .into());
        }
    };
    let now = system_now_seconds();
    let expires_at_unix = if expires_in > 60 {
        now.saturating_add(expires_in - 60)
    } else {
        now.saturating_add(expires_in)
    };
    Ok(AccessToken {
        access_token,
        expires_in,
        expires_at_unix,
    })
}
