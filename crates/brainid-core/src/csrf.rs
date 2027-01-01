use axum::body::{Body, to_bytes};
use axum::extract::Request;
use axum::http::{Method, StatusCode, header};
use axum::middleware::Next;
use axum::response::Response;
use base64::Engine;
use chrono::Local;
use serde_json::json;

use crate::web::{self, CSRF_COOKIE_NAME, VARY_API, VARY_OPENID};

pub const CSRF_HEADER_NAME: &str = "brainid-csrf";
pub const CSRF_PARAMETER_NAME: &str = "_csrf";
// Form-encoded bodies only need to cover login/consent forms and protocol
// POSTs (capped at 256 KiB by the protocol hosting layer). Anything larger must
// send the CSRF token in the header instead of forcing a multi-megabyte buffer.
const FORM_BODY_LIMIT: usize = 256 * 1024;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum CsrfFailureMode {
    RedirectHtml,
    Forbidden,
}

#[derive(Debug, Clone, Copy)]
pub struct CsrfRejection {
    pub vary: &'static str,
}

pub async fn enforce(
    request: Request,
    next: Next,
    ignored: fn(&Method, &str) -> bool,
    failure_mode: CsrfFailureMode,
) -> Response {
    enforce_in_scope(request, next, ignored, failure_mode, web::is_api_path).await
}

pub async fn enforce_in_scope(
    mut request: Request,
    next: Next,
    ignored: fn(&Method, &str) -> bool,
    failure_mode: CsrfFailureMode,
    in_scope: fn(&str) -> bool,
) -> Response {
    let method = request.method().clone();
    let path = request.uri().path().to_string();
    if !in_scope(&path) || is_safe_method(&method) || ignored(&method, &path) {
        return next.run(request).await;
    }
    if has_valid_token(&mut request).await {
        return next.run(request).await;
    }
    denied_response(&request, failure_mode)
}

pub async fn has_valid_token(request: &mut Request) -> bool {
    let cookie_header = request
        .headers()
        .get(header::COOKIE)
        .and_then(|value| value.to_str().ok());
    let Some(expected) = cookie_header
        .and_then(|value| web::cookie_value(value, CSRF_COOKIE_NAME))
        .filter(|value| !value.is_empty())
    else {
        return false;
    };
    let actual = resolve_request_token(request, expected.len()).await;
    actual.is_some_and(|value| constant_time_eq(expected.as_bytes(), value.as_bytes()))
}

pub fn forbidden_json_response(path: &str) -> Response {
    json_forbidden(path)
}

fn is_safe_method(method: &Method) -> bool {
    matches!(method.as_str(), "GET" | "HEAD" | "TRACE" | "OPTIONS")
}

fn has_text(value: &str) -> bool {
    value.chars().any(|character| !character.is_whitespace())
}

async fn resolve_request_token(request: &mut Request, expected_len: usize) -> Option<String> {
    if let Some(value) = request.headers().get(CSRF_HEADER_NAME) {
        let header_value = value.to_str().ok()?;
        return has_text(header_value).then(|| header_value.to_string());
    }
    let parameter = match query_parameter(request.uri().query(), CSRF_PARAMETER_NAME) {
        Some(value) => Some(value),
        None => form_body_parameter(request).await,
    };
    parameter.and_then(|value| decode_xor_token(&value, expected_len))
}

async fn form_body_parameter(request: &mut Request) -> Option<String> {
    let content_type = request
        .headers()
        .get(header::CONTENT_TYPE)
        .and_then(|value| value.to_str().ok())?;
    let media_type = content_type.split(';').next().map(str::trim)?;
    if !media_type.eq_ignore_ascii_case("application/x-www-form-urlencoded") {
        return None;
    }
    let placeholder = Request::new(Body::empty());
    let taken = std::mem::replace(request, placeholder);
    let (parts, body) = taken.into_parts();
    let bytes = match to_bytes(body, FORM_BODY_LIMIT).await {
        Ok(bytes) => bytes,
        Err(_) => {
            *request = Request::from_parts(parts, Body::empty());
            return None;
        }
    };
    let parameter = form_parameter(&bytes, CSRF_PARAMETER_NAME);
    *request = Request::from_parts(parts, Body::from(bytes));
    parameter
}

fn query_parameter(query: Option<&str>, name: &str) -> Option<String> {
    form_parameter(query?.as_bytes(), name)
}

fn form_parameter(form: &[u8], name: &str) -> Option<String> {
    url::form_urlencoded::parse(form)
        .find(|(key, _)| key == name)
        .map(|(_, value)| value.into_owned())
}

fn decode_xor_token(value: &str, expected_len: usize) -> Option<String> {
    let encoded = value.trim_end_matches('=');
    let bytes = base64::engine::general_purpose::URL_SAFE_NO_PAD
        .decode(encoded)
        .ok()?;
    if expected_len == 0 || bytes.len() != expected_len * 2 {
        return None;
    }
    let (random, masked) = bytes.split_at(expected_len);
    let decoded: Vec<u8> = random
        .iter()
        .zip(masked)
        .map(|(left, right)| left ^ right)
        .collect();
    String::from_utf8(decoded).ok()
}

fn constant_time_eq(expected: &[u8], actual: &[u8]) -> bool {
    if expected.len() != actual.len() {
        return false;
    }
    expected
        .iter()
        .zip(actual)
        .fold(0u8, |acc, (left, right)| acc | (left ^ right))
        == 0
}

fn denied_response(request: &Request, failure_mode: CsrfFailureMode) -> Response {
    let accept = request
        .headers()
        .get(header::ACCEPT)
        .and_then(|value| value.to_str().ok());
    let html = is_html_request(accept);
    match (failure_mode, html) {
        (CsrfFailureMode::RedirectHtml, true) => redirect_forbidden(),
        (CsrfFailureMode::Forbidden, true) => whitelabel_forbidden(),
        _ => json_forbidden(request.uri().path()),
    }
}

fn json_forbidden(path: &str) -> Response {
    let body = json!({
        "timestamp": Local::now().format("%Y-%m-%d %H:%M:%S").to_string(),
        "status": 403,
        "error": "Forbidden",
        "path": path,
    });
    let mut response = web::json_response(&body);
    *response.status_mut() = StatusCode::FORBIDDEN;
    response
        .extensions_mut()
        .insert(CsrfRejection { vary: VARY_OPENID });
    response
}

fn redirect_forbidden() -> Response {
    let mut response = Response::new(Body::empty());
    *response.status_mut() = StatusCode::FOUND;
    response.headers_mut().insert(
        header::LOCATION,
        axum::http::HeaderValue::from_static("/403"),
    );
    response
        .extensions_mut()
        .insert(CsrfRejection { vary: VARY_API });
    response
}

fn whitelabel_forbidden() -> Response {
    let now = Local::now();
    let created = now.format("%a %b %d %H:%M:%S %Z %Y").to_string();
    let body = format!(
        "<html><body><h1>Whitelabel Error Page</h1><p>This application has no explicit mapping for /error, so you are seeing this as a fallback.</p><div id='created'>{created}</div><div>There was an unexpected error (type=Forbidden, status=403).</div></body></html>"
    );
    let mut response = Response::new(Body::from(body));
    *response.status_mut() = StatusCode::FORBIDDEN;
    response.headers_mut().insert(
        header::CONTENT_TYPE,
        axum::http::HeaderValue::from_static("text/html;charset=UTF-8"),
    );
    let language = match brainid_support::i18n::current_locale() {
        brainid_support::i18n::Locale::ZhCn => "zh-CN",
        brainid_support::i18n::Locale::EnUs => "en-US",
    };
    response.headers_mut().insert(
        header::CONTENT_LANGUAGE,
        axum::http::HeaderValue::from_static(language),
    );
    response
        .extensions_mut()
        .insert(CsrfRejection { vary: VARY_API });
    response
}

fn is_html_request(accept: Option<&str>) -> bool {
    let Some(accept) = accept.filter(|value| has_text(value)) else {
        return false;
    };
    let mut selected: Option<(&str, &str, f64)> = None;
    for entry in accept.split(',') {
        let mut parts = entry.split(';');
        let Some(media_type) = parts.next().map(str::trim) else {
            continue;
        };
        let Some((media_type, subtype)) = media_type.split_once('/') else {
            continue;
        };
        if media_type == "*" || subtype == "*" {
            continue;
        }
        let mut quality = 1.0;
        for parameter in parts {
            if let Some(value) = parameter.trim().strip_prefix("q=") {
                quality = value.trim().parse::<f64>().unwrap_or(0.0);
            }
        }
        if selected.is_none_or(|(_, _, current)| quality > current) {
            selected = Some((media_type.trim(), subtype.trim(), quality));
        }
    }
    selected.is_some_and(|(media_type, subtype, _)| {
        media_type.eq_ignore_ascii_case("text") && subtype.eq_ignore_ascii_case("html")
    })
}

#[cfg(test)]
mod tests {
    use axum::Router;
    use axum::body::Body;
    use axum::http::{Request as HttpRequest, header};
    use axum::middleware;
    use axum::routing::post;
    use base64::Engine;
    use tower::ServiceExt;

    use super::*;

    const API_PATH: &str = "/apis/brainid.tolim.cn/v1/resource";

    fn never_ignored(_method: &Method, _path: &str) -> bool {
        false
    }

    async fn test_middleware(request: Request, next: Next) -> Response {
        enforce(request, next, never_ignored, CsrfFailureMode::RedirectHtml).await
    }

    async fn auth_middleware(request: Request, next: Next) -> Response {
        enforce(request, next, never_ignored, CsrfFailureMode::Forbidden).await
    }

    async fn echo(request: Request) -> Response {
        let (parts, body) = request.into_parts();
        let bytes = to_bytes(body, usize::MAX).await.unwrap_or_default();
        let mut response = Response::new(Body::from(bytes));
        *response.status_mut() = StatusCode::OK;
        let _ = parts;
        response
    }

    fn app() -> Router {
        Router::new()
            .route(API_PATH, post(echo))
            .layer(middleware::from_fn(test_middleware))
    }

    fn auth_app() -> Router {
        Router::new()
            .route(API_PATH, post(echo))
            .layer(middleware::from_fn(auth_middleware))
    }

    fn xor(value: &str, random: &[u8]) -> String {
        let mut combined = random.to_vec();
        combined.extend(
            value
                .as_bytes()
                .iter()
                .zip(random)
                .map(|(left, right)| left ^ right),
        );
        base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(combined)
    }

    fn post_request(path: &str) -> axum::http::request::Builder {
        HttpRequest::builder().method(Method::POST).uri(path)
    }

    #[tokio::test]
    async fn matching_header_token_passes() {
        let response = app()
            .oneshot(
                post_request(API_PATH)
                    .header(header::COOKIE, "__Host-Csrf-Cookie-9gw1t3s3=token-1")
                    .header(CSRF_HEADER_NAME, "token-1")
                    .body(Body::from("payload"))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        let bytes = to_bytes(response.into_body(), usize::MAX).await.unwrap();
        assert_eq!(&bytes[..], b"payload");
    }

    #[tokio::test]
    async fn wrong_or_missing_header_is_rejected() {
        for headers in [vec![], vec![(CSRF_HEADER_NAME, "wrong")]] {
            let mut builder = post_request(API_PATH)
                .header(header::COOKIE, "__Host-Csrf-Cookie-9gw1t3s3=token-1");
            for (name, value) in headers {
                builder = builder.header(name, value);
            }
            let response = app()
                .oneshot(builder.body(Body::empty()).unwrap())
                .await
                .unwrap();
            assert_eq!(response.status(), StatusCode::FORBIDDEN);
            let rejection = response
                .extensions()
                .get::<CsrfRejection>()
                .copied()
                .unwrap();
            assert_eq!(rejection.vary, VARY_OPENID);
            assert_eq!(
                response.headers().get(header::CONTENT_TYPE).unwrap(),
                "application/json"
            );
            let bytes = to_bytes(response.into_body(), usize::MAX).await.unwrap();
            let value: serde_json::Value = serde_json::from_slice(&bytes).unwrap();
            assert_eq!(value["status"], 403);
            assert_eq!(value["error"], "Forbidden");
            assert_eq!(value["path"], API_PATH);
        }
    }

    #[tokio::test]
    async fn missing_or_empty_cookie_is_rejected() {
        for cookie in [None, Some("__Host-Csrf-Cookie-9gw1t3s3=")] {
            let mut builder = post_request(API_PATH).header(CSRF_HEADER_NAME, "token-1");
            if let Some(cookie) = cookie {
                builder = builder.header(header::COOKIE, cookie);
            }
            let response = app()
                .oneshot(builder.body(Body::empty()).unwrap())
                .await
                .unwrap();
            assert_eq!(response.status(), StatusCode::FORBIDDEN);
        }
    }

    #[tokio::test]
    async fn safe_methods_and_out_of_scope_paths_skip_validation() {
        let get = HttpRequest::builder()
            .method(Method::GET)
            .uri(API_PATH)
            .body(Body::empty())
            .unwrap();
        assert_eq!(
            Router::new()
                .route(API_PATH, axum::routing::get(echo))
                .layer(middleware::from_fn(test_middleware))
                .oneshot(get)
                .await
                .unwrap()
                .status(),
            StatusCode::OK
        );
        let outside = Router::new()
            .route("/other", post(echo))
            .layer(middleware::from_fn(test_middleware));
        let response = outside
            .oneshot(post_request("/other").body(Body::empty()).unwrap())
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
    }

    #[tokio::test]
    async fn xor_query_and_form_tokens_are_decoded() {
        let token = "token-1";
        let random = [7u8; 7];
        let encoded = xor(token, &random);
        let query = format!("{API_PATH}?_csrf={encoded}");
        let response = app()
            .oneshot(
                post_request(&query)
                    .header(header::COOKIE, "__Host-Csrf-Cookie-9gw1t3s3=token-1")
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);

        let body = format!("_csrf={encoded}");
        let response = app()
            .oneshot(
                post_request(API_PATH)
                    .header(header::COOKIE, "__Host-Csrf-Cookie-9gw1t3s3=token-1")
                    .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                    .body(Body::from(body.clone()))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        let bytes = to_bytes(response.into_body(), usize::MAX).await.unwrap();
        assert_eq!(&bytes[..], body.as_bytes());
    }

    #[tokio::test]
    async fn oversized_form_bodies_are_rejected_without_buffering_them() {
        let token = "token-1";
        let encoded = xor(token, &[3u8; 7]);
        let mut body = format!("_csrf={encoded}&padding=");
        body.push_str(&"x".repeat(FORM_BODY_LIMIT));
        let response = app()
            .oneshot(
                post_request(API_PATH)
                    .header(header::COOKIE, "__Host-Csrf-Cookie-9gw1t3s3=token-1")
                    .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                    .body(Body::from(body))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::FORBIDDEN);
    }

    #[tokio::test]
    async fn raw_parameter_and_blank_header_are_rejected() {
        let response = app()
            .oneshot(
                post_request(&format!("{API_PATH}?_csrf=token-1"))
                    .header(header::COOKIE, "__Host-Csrf-Cookie-9gw1t3s3=token-1")
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::FORBIDDEN);
        let token = "token-1";
        let encoded = xor(token, &[2u8; 7]);
        let body = format!("_csrf={encoded}");
        let response = app()
            .oneshot(
                post_request(API_PATH)
                    .header(header::COOKIE, "__Host-Csrf-Cookie-9gw1t3s3=token-1")
                    .header(CSRF_HEADER_NAME, "   ")
                    .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                    .body(Body::from(body))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::FORBIDDEN);
    }

    #[tokio::test]
    async fn html_rejection_redirects_or_renders_whitelabel() {
        let response = app()
            .oneshot(
                post_request(API_PATH)
                    .header(header::ACCEPT, "text/html")
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(response.headers().get(header::LOCATION).unwrap(), "/403");
        assert_eq!(
            response
                .extensions()
                .get::<CsrfRejection>()
                .copied()
                .unwrap()
                .vary,
            VARY_API
        );
        let response = auth_app()
            .oneshot(
                post_request(API_PATH)
                    .header(header::ACCEPT, "text/html")
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::FORBIDDEN);
        assert_eq!(
            response.headers().get(header::CONTENT_TYPE).unwrap(),
            "text/html;charset=UTF-8"
        );
        let bytes = to_bytes(response.into_body(), usize::MAX).await.unwrap();
        let body = String::from_utf8(bytes.to_vec()).unwrap();
        assert!(body.contains("Whitelabel Error Page"));
        assert!(body.contains("status=403"));
    }

    #[tokio::test]
    async fn ignored_matcher_skips_validation() {
        async fn ignored(_request: Request, next: Next) -> Response {
            fn skip(_method: &Method, _path: &str) -> bool {
                true
            }
            enforce(_request, next, skip, CsrfFailureMode::RedirectHtml).await
        }
        let response = Router::new()
            .route(API_PATH, post(echo))
            .layer(middleware::from_fn(ignored))
            .oneshot(post_request(API_PATH).body(Body::empty()).unwrap())
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
    }
}
