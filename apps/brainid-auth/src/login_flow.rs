use async_trait::async_trait;
use axum::body::Body;
use axum::http::{HeaderMap, StatusCode};
use axum::response::{IntoResponse, Response};
use brainid_core::web::{self, SessionCookie};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use chrono::Utc;
use serde::Serialize;

use crate::error::exception_response;
use crate::identity::SsoUserDetails;

pub const REQUIRE_USER_BIND: &str = "require_user_bind";
pub const PASSWORD_PROVIDER: &str = "username_password";

/// Maps an interactive login provider to the legacy Security `FactorGrantedAuthority` the
/// legacy authentication carries (password provider adds `FACTOR_PASSWORD`; OTP and identity
/// provider authentications prefix the upper-cased type; remember-me uses lower-case
/// `remember_me` exactly like `AuthRememberMeConfiguration`).
pub fn factor_authorities_for_provider(provider_type: Option<&str>) -> Vec<String> {
    let Some(provider_type) = provider_type
        .map(str::trim)
        .filter(|value| !value.is_empty())
    else {
        return Vec::new();
    };
    let factor = if provider_type == "username_password" {
        "FACTOR_PASSWORD".to_string()
    } else if provider_type == "remember_me" {
        "FACTOR_remember_me".to_string()
    } else {
        format!("FACTOR_{}", provider_type.to_ascii_uppercase())
    };
    vec![factor]
}

/// Equivalent of `ServletContextService.isHtmlRequest` (highest-q concrete media type is text/html).
pub fn is_html_request(headers: &HeaderMap) -> bool {
    let Some(accept) = headers
        .get(axum::http::header::ACCEPT)
        .and_then(|value| value.to_str().ok())
        .filter(|value| !value.trim().is_empty())
    else {
        return false;
    };
    let mut selected: Option<(f32, String)> = None;
    for raw in accept.split(',') {
        let mut parts = raw.split(';');
        let media = parts.next().unwrap_or("").trim().to_ascii_lowercase();
        let Some((kind, subtype)) = media.split_once('/') else {
            return false;
        };
        let kind = kind.trim();
        let subtype = subtype.trim();
        if kind == "*" || subtype == "*" {
            continue;
        }
        let mut quality = 1.0_f32;
        for parameter in parts {
            if let Some((name, value)) = parameter.trim().split_once('=')
                && name.trim().eq_ignore_ascii_case("q")
                && let Ok(parsed) = value.trim().parse::<f32>()
            {
                quality = parsed;
            }
        }
        if selected
            .as_ref()
            .is_none_or(|(current, _)| quality > *current)
        {
            selected = Some((quality, media));
        }
    }
    selected.is_some_and(|(_, media)| media == "text/html")
}

fn js_string_escape(value: &str) -> String {
    let mut escaped = String::with_capacity(value.len());
    for character in value.chars() {
        match character {
            '\\' => escaped.push_str("\\\\"),
            '\'' => escaped.push_str("\\'"),
            '"' => escaped.push_str("\\\""),
            '\n' => escaped.push_str("\\n"),
            '\r' => escaped.push_str("\\r"),
            '\t' => escaped.push_str("\\t"),
            '<' => escaped.push_str("\\u003C"),
            '>' => escaped.push_str("\\u003E"),
            '&' => escaped.push_str("\\u0026"),
            other => escaped.push(other),
        }
    }
    escaped
}

/// Renders the legacy `bind_redirect.ftlh` popup page.
pub fn bind_redirect_html(result_json: &str) -> String {
    let nonce = Utc::now().timestamp_millis();
    let escaped = js_string_escape(result_json);
    let mut html = String::new();
    html.push_str("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n");
    html.push_str("    <title>Redirect - BrainID</title>\n");
    html.push_str("    <meta http-equiv=\"X-UA-Compatible\" content=\"IE=edge\"/>\n");
    html.push_str(
        "    <meta name=\"robots\" content=\"noindex, nofollow, nocache, noarchive\"/>\n",
    );
    html.push_str("    <meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=1,minimum-scale=1,user-scalable=no\"/>\n");
    html.push_str("</head>\n<style>\n</style>\n<body>\n<noscript>\n    <p>\n");
    html.push_str("        <strong>Note:</strong> Since your browser does not support JavaScript, you must press the\n");
    html.push_str("        Continue button once to proceed.\n    </p>\n</noscript>\n<div id=\"root\">\n</div>\n");
    html.push_str(&format!(
        "<script type=\"text/javascript\" nonce=\"{nonce}\">\n"
    ));
    html.push_str(&format!(
        "    window.opener.postMessage('{escaped}', '*')\n"
    ));
    html.push_str("    window.close()\n</script>\n</body>\n</html>");
    html
}

pub fn html_response(html: String) -> Response {
    (
        StatusCode::OK,
        [(axum::http::header::CONTENT_TYPE, "text/html;charset=UTF-8")],
        html,
    )
        .into_response()
}

pub fn bind_redirect_response(result_json: &str) -> Response {
    html_response(bind_redirect_html(result_json))
}

pub fn bind_redirect_ok_html() -> String {
    serde_json::to_string(&ApiRestResult::<()>::ok_empty()).unwrap_or_default()
}

pub fn ex000101_response() -> Response {
    let mut response = filter_json_response(&ApiRestResult::<()>::err_message(
        Messages::get0("error.status.ex000101"),
        "EX000101",
    ));
    *response.status_mut() = StatusCode::BAD_REQUEST;
    response
}

pub fn otp_failure_response() -> Response {
    let mut response = filter_json_response(&ApiRestResult::<()>::err_message(
        Messages::get0("error.status.ex000102"),
        "EX000102",
    ));
    *response.status_mut() = StatusCode::BAD_REQUEST;
    response
}

pub fn require_user_bind_response(is_html: bool) -> Response {
    if is_html {
        return bind_redirect_response(&bind_redirect_ok_html());
    }
    let mut response = filter_json_response(&ApiRestResult::<()>::err_message(
        REQUIRE_USER_BIND,
        REQUIRE_USER_BIND,
    ));
    *response.status_mut() = StatusCode::BAD_REQUEST;
    response
}

pub fn method_not_allowed_response(method: &str) -> Response {
    let mut response = filter_json_response(&ApiRestResult::<()>::err_message(
        Messages::get(
            "error.authentication.filter.method_not_supported",
            &[method.to_string()],
        ),
        "EX900001",
    ));
    *response.status_mut() = StatusCode::BAD_REQUEST;
    response
}

#[derive(Debug, Clone)]
pub struct LoginCompletionRequest {
    pub session_id: String,
    pub details: SsoUserDetails,
    pub provider_type: String,
    pub remember_me: bool,
    pub is_html: bool,
    pub bind_redirect: bool,
    pub bind_after_auth: bool,
    pub client_ip: Option<String>,
    pub user_agent: Option<String>,
}

#[derive(Debug, Clone)]
pub struct LoginClientIp(pub String);

#[async_trait]
pub trait LoginCompleter: Send + Sync {
    async fn complete(&self, request: LoginCompletionRequest) -> Response;
}

pub fn session_id_from_headers(headers: &HeaderMap) -> Option<String> {
    let cookie = headers
        .get(axum::http::header::COOKIE)
        .and_then(|value| value.to_str().ok())?;
    let value = web::cookie_value(cookie, web::SESSION_COOKIE_NAME)?;
    web::parse_session_cookie(&value)
}

pub fn resolve_or_create_session(headers: &HeaderMap) -> (String, bool) {
    match session_id_from_headers(headers) {
        Some(session_id) => (session_id, false),
        None => (uuid::Uuid::new_v4().to_string(), true),
    }
}

pub fn attach_session_cookie(mut response: Response, session_id: &str, created: bool) -> Response {
    if created {
        response
            .extensions_mut()
            .insert(SessionCookie(session_id.to_string()));
    }
    response
}

pub fn form_parameter_map(
    query: Option<&str>,
    body: &[u8],
) -> std::collections::HashMap<String, String> {
    let mut values = std::collections::HashMap::new();
    if let Some(query) = query {
        for (key, value) in url::form_urlencoded::parse(query.as_bytes()) {
            values.entry(key.into_owned()).or_insert(value.into_owned());
        }
    }
    for (key, value) in url::form_urlencoded::parse(body) {
        values.entry(key.into_owned()).or_insert(value.into_owned());
    }
    values
}

pub fn response_ok_json() -> Response {
    filter_json_response(&ApiRestResult::<()>::ok_empty())
}

/// Mirrors `HttpResponseUtils.flushResponseJson`: legacy serializes `ApiRestResult` with Jackson's
/// default mapper (a null `result` stays present) and replies with `application/json;charset=UTF-8`.
pub fn filter_json_response<T: Serialize>(result: &ApiRestResult<T>) -> Response {
    let mut value = serde_json::to_value(result).unwrap_or_else(|_| serde_json::json!({}));
    if let Some(object) = value.as_object_mut() {
        object
            .entry("result".to_string())
            .or_insert(serde_json::Value::Null);
    }
    let mut response = Response::new(Body::from(
        serde_json::to_vec(&value).unwrap_or_else(|_| b"{}".to_vec()),
    ));
    response.headers_mut().insert(
        axum::http::header::CONTENT_TYPE,
        axum::http::HeaderValue::from_static("application/json;charset=UTF-8"),
    );
    response
}

pub fn csrf_clear_cookie_header() -> String {
    format!(
        "{}=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Secure; SameSite=Lax",
        web::CSRF_COOKIE_NAME
    )
}

/// legacy Security's CsrfAuthenticationStrategy clears the previous token and issues a new one
/// after a successful interactive login.
pub fn append_csrf_rotation(response: &mut Response) {
    web::append_cookie(response.headers_mut(), csrf_clear_cookie_header());
    web::append_cookie(response.headers_mut(), web::csrf_cookie_value());
}

pub fn clear_session_cookie_header() -> String {
    let options = web::options();
    let mut value = format!(
        "{}=; Path=/; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT",
        web::SESSION_COOKIE_NAME
    );
    if let Some(domain) = &options.cookie_domain {
        value.push_str(&format!("; Domain={domain}"));
    }
    if options.cookie_secure {
        value.push_str("; Secure");
    }
    value.push_str(&format!(
        "; HttpOnly; SameSite={}",
        options.cookie_same_site
    ));
    value
}

pub fn empty_response() -> Response {
    Response::new(Body::empty())
}

pub fn exception_to_response(error: &BrainIdException) -> Response {
    exception_response(error)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn detects_html_requests_by_highest_quality_concrete_media_type() {
        let mut headers = HeaderMap::new();
        assert!(!is_html_request(&headers));
        headers.insert(
            "accept",
            "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
                .parse()
                .unwrap(),
        );
        assert!(is_html_request(&headers));
        headers.insert(
            "accept",
            "application/json, text/plain;q=0.9, text/html;q=0.5"
                .parse()
                .unwrap(),
        );
        assert!(!is_html_request(&headers));
        headers.insert(
            "accept",
            "text/html;q=0.8, application/json;q=0.7".parse().unwrap(),
        );
        assert!(is_html_request(&headers));
        headers.insert("accept", "*/*".parse().unwrap());
        assert!(!is_html_request(&headers));
        headers.insert("accept", "not a media type".parse().unwrap());
        assert!(!is_html_request(&headers));
    }

    #[test]
    fn renders_the_popup_template_with_escaped_result_json_and_nonce() {
        let html = bind_redirect_html(r#"{"status":"login_denied","message":"a'b"}"#);
        assert!(html.starts_with("<!DOCTYPE html>"));
        assert!(html.contains("window.opener.postMessage('"));
        assert!(html.contains("window.close()"));
        assert!(html.contains("<script type=\"text/javascript\" nonce=\""));
        assert!(html.contains("\\u0026") || !html.contains('&'));
        assert!(!html.contains("a'b"));
    }

    #[test]
    fn requires_user_bind_response_is_json_or_popup_html() {
        let json = require_user_bind_response(false);
        assert_eq!(json.status(), StatusCode::BAD_REQUEST);
        let html = require_user_bind_response(true);
        assert_eq!(html.status(), StatusCode::OK);
        assert!(
            html.headers()
                .get("content-type")
                .unwrap()
                .to_str()
                .unwrap()
                .contains("text/html")
        );
    }

    #[test]
    fn merges_query_and_body_form_parameters_with_query_precedence() {
        let values = form_parameter_map(Some("recipient=a%40b.com&x=1"), b"x=2&code=123456");
        assert_eq!(values.get("recipient").map(String::as_str), Some("a@b.com"));
        assert_eq!(values.get("x").map(String::as_str), Some("1"));
        assert_eq!(values.get("code").map(String::as_str), Some("123456"));
    }

    #[tokio::test]
    async fn filter_json_response_keeps_null_result_and_legacy_content_type() {
        let response = filter_json_response(&ApiRestResult::<()>::ok_empty());
        assert_eq!(response.status(), StatusCode::OK);
        assert_eq!(
            response
                .headers()
                .get("content-type")
                .unwrap()
                .to_str()
                .unwrap(),
            "application/json;charset=UTF-8"
        );
        let bytes = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let body: serde_json::Value = serde_json::from_slice(&bytes).unwrap();
        assert!(body.as_object().unwrap().contains_key("result"));
        assert!(body["result"].is_null());
        assert_eq!(body["success"], true);
        assert_eq!(body["status"], "200");

        let failure = filter_json_response(&ApiRestResult::<()>::err_message("bad", "EX000101"));
        let bytes = axum::body::to_bytes(failure.into_body(), usize::MAX)
            .await
            .unwrap();
        let body: serde_json::Value = serde_json::from_slice(&bytes).unwrap();
        assert!(body["result"].is_null());
        assert_eq!(body["status"], "EX000101");
        assert_eq!(body["success"], false);
    }

    #[test]
    fn login_rotates_the_csrf_cookie_and_can_clear_the_session_cookie() {
        let clear = csrf_clear_cookie_header();
        assert!(clear.starts_with("__Host-Csrf-Cookie-9gw1t3s3=;"));
        assert!(clear.contains("Expires=Thu, 01 Jan 1970 00:00:00 GMT"));
        assert!(clear.contains("Path=/; Secure; SameSite=Lax"));

        let mut response = Response::new(Body::empty());
        append_csrf_rotation(&mut response);
        let cookies: Vec<&str> = response
            .headers()
            .get_all("set-cookie")
            .iter()
            .map(|value| value.to_str().unwrap())
            .collect();
        assert_eq!(cookies.len(), 2);
        assert_eq!(cookies[0], clear);
        assert!(cookies[1].starts_with("__Host-Csrf-Cookie-9gw1t3s3="));
        assert!(cookies[1].contains("Path=/; Secure; SameSite=Lax"));

        let session_clear = clear_session_cookie_header();
        assert!(session_clear.starts_with("__Secure-Session-Cookie-44wiygwj=; Path=/;"));
        assert!(session_clear.contains("Max-Age=0"));
        assert!(session_clear.contains("HttpOnly"));
    }
}

#[cfg(test)]
mod factor_authority_tests {
    use super::factor_authorities_for_provider;

    #[test]
    fn maps_interactive_providers_to_legacy_factor_authority_strings() {
        assert_eq!(
            factor_authorities_for_provider(Some("username_password")),
            vec!["FACTOR_PASSWORD"]
        );
        assert_eq!(
            factor_authorities_for_provider(Some("mail")),
            vec!["FACTOR_MAIL"]
        );
        assert_eq!(
            factor_authorities_for_provider(Some("sms")),
            vec!["FACTOR_SMS"]
        );
        assert_eq!(
            factor_authorities_for_provider(Some("dingtalk_oauth")),
            vec!["FACTOR_DINGTALK_OAUTH"]
        );
        assert_eq!(
            factor_authorities_for_provider(Some("feishu_oauth")),
            vec!["FACTOR_FEISHU_OAUTH"]
        );
        assert_eq!(
            factor_authorities_for_provider(Some("remember_me")),
            vec!["FACTOR_remember_me"]
        );
        assert!(factor_authorities_for_provider(None).is_empty());
        assert!(factor_authorities_for_provider(Some("   ")).is_empty());
    }
}
