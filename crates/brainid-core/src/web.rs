use std::sync::OnceLock;

use axum::body::{Body, HttpBody};
use axum::extract::Request;
use axum::http::{HeaderMap, HeaderName, HeaderValue, header};
use axum::middleware::Next;
use axum::response::Response;
use brainid_support::i18n::{Locale, with_locale};
use brainid_support::trace;

pub const REQUEST_ID_HEADER: &str = "request-id";
pub const CSRF_COOKIE_NAME: &str = "__Host-Csrf-Cookie-9gw1t3s3";
pub const VISIT_ID_COOKIE_NAME: &str = "Visit-Id-o8x5anc1";
pub const LOCALE_COOKIE_NAME: &str = "Locale-x122avmn";
pub const SESSION_COOKIE_NAME: &str = "__Secure-Session-Cookie-44wiygwj";
pub const API_PREFIX: &str = "/apis/brainid.tolim.cn/v1";

pub const CSP: &str = "default-src 'self' data:; frame-src 'self' login.dingtalk.com passport.feishu.cn data:; frame-ancestors 'self' data:; script-src 'self' 'unsafe-inline' 'unsafe-eval' https://storage.googleapis.com sf3-cn.feishucdn.com;style-src 'self' https://fonts.googleapis.com https://cdn.jsdelivr.net 'unsafe-inline'; img-src 'self' https://img.alicdn.com https://static-legacy.dingtalk.com  https://joeschmoe.io https://api.multiavatar.com blob: data:; font-src 'self' https://fonts.gstatic.com data:; worker-src 'self' https://storage.googleapis.com blob:;";
pub const PERMISSIONS_POLICY: &str = "camera=(), fullscreen=(self), geolocation=(), gyroscope=(), magnetometer=(), microphone=(), midi=(), payment=(), sync-xhr=()";
pub const VARY_API: &str = "Origin, Access-Control-Request-Method, Access-Control-Request-Headers";
pub const VARY_OPENID: &str =
    "origin,access-control-request-method,access-control-request-headers,accept-encoding";
const VARY_BODY_THRESHOLD: usize = 1024;

#[derive(Debug, Clone)]
pub struct WebOptions {
    pub cookie_secure: bool,
    pub cookie_domain: Option<String>,
    pub cookie_slot: String,
    pub cookie_same_site: String,
    pub openapi_profile: bool,
}

impl Default for WebOptions {
    fn default() -> Self {
        Self {
            cookie_secure: true,
            cookie_domain: None,
            cookie_slot: "auth".to_string(),
            cookie_same_site: "none".to_string(),
            openapi_profile: false,
        }
    }
}

impl WebOptions {
    pub fn for_app(default_slot: &str) -> Self {
        let secure = brainid_support::config::var("BRAINID_SESSION_COOKIE_SECURE")
            .map(|value| !value.eq_ignore_ascii_case("false"))
            .unwrap_or(true);
        let domain = brainid_support::config::var("BRAINID_SESSION_COOKIE_DOMAIN")
            .ok()
            .filter(|value| !value.is_empty());
        let same_site = brainid_support::config::var("BRAINID_SESSION_COOKIE_SAME_SITE")
            .unwrap_or_else(|_| "none".to_string());
        let cookie_slot = brainid_support::config::var("BRAINID_SESSION_COOKIE_SLOT")
            .unwrap_or_else(|_| default_slot.to_string());
        Self {
            cookie_secure: secure,
            cookie_domain: domain,
            cookie_slot,
            cookie_same_site: same_site,
            openapi_profile: default_slot == "openapi",
        }
    }

    pub fn from_env() -> Self {
        Self::for_app("auth")
    }
}

static WEB_OPTIONS: OnceLock<WebOptions> = OnceLock::new();

pub fn init(options: WebOptions) {
    let _ = WEB_OPTIONS.set(options);
}

pub fn options() -> &'static WebOptions {
    WEB_OPTIONS.get_or_init(WebOptions::default)
}

pub fn cookie_value(cookie_header: &str, name: &str) -> Option<String> {
    for part in cookie_header.split(';') {
        let part = part.trim();
        let Some((key, value)) = part.split_once('=') else {
            continue;
        };
        if key.trim() == name {
            return Some(value.trim().to_string());
        }
    }
    None
}

pub fn is_api_path(path: &str) -> bool {
    path == API_PREFIX
        || path
            .strip_prefix(API_PREFIX)
            .is_some_and(|rest| rest.starts_with('/'))
}

pub fn session_cookie_value(session_id: &str) -> String {
    use base64::Engine;
    let raw = format!("{}={session_id}", options().cookie_slot);
    let encoded = base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(raw.as_bytes());
    format!("v1.{encoded}")
}

fn decode_session_cookie_slots(value: &str) -> Option<Vec<(String, String)>> {
    use base64::Engine;
    let rest = value.strip_prefix("v1.")?;
    let decoded = base64::engine::general_purpose::URL_SAFE_NO_PAD
        .decode(rest)
        .ok()?;
    let text = String::from_utf8(decoded).ok()?;
    let mut slots: Vec<(String, String)> = Vec::new();
    for entry in text.split('&') {
        let (slot, session_id) = entry.split_once('=')?;
        if slot.is_empty() || session_id.is_empty() {
            return None;
        }
        match slots.iter_mut().find(|(name, _)| name == slot) {
            Some(existing) => existing.1 = session_id.to_string(),
            None => slots.push((slot.to_string(), session_id.to_string())),
        }
    }
    Some(slots)
}

fn encode_session_cookie_slots(slots: &[(String, String)]) -> String {
    use base64::Engine;
    let raw = slots
        .iter()
        .map(|(slot, session_id)| format!("{slot}={session_id}"))
        .collect::<Vec<_>>()
        .join("&");
    format!(
        "v1.{}",
        base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(raw.as_bytes())
    )
}

pub fn parse_session_cookie(value: &str) -> Option<String> {
    parse_session_cookie_for_slot(value, &options().cookie_slot)
}

fn parse_session_cookie_for_slot(value: &str, slot: &str) -> Option<String> {
    parse_session_cookie_slot(value, slot).or_else(|| {
        legacy_cookie_slot(slot).and_then(|legacy| parse_session_cookie_slot(value, legacy))
    })
}

fn parse_session_cookie_slot(value: &str, slot: &str) -> Option<String> {
    use base64::Engine;
    let rest = value.strip_prefix("v1.")?;
    let decoded = base64::engine::general_purpose::URL_SAFE_NO_PAD
        .decode(rest)
        .ok()?;
    let text = String::from_utf8(decoded).ok()?;
    for entry in text.split('&') {
        if let Some((entry_slot, session_id)) = entry.split_once('=')
            && entry_slot == slot
            && !session_id.is_empty()
        {
            return Some(session_id.to_string());
        }
    }
    None
}

fn legacy_cookie_slot(slot: &str) -> Option<&'static str> {
    match slot {
        "uc" => Some("portal"),
        _ => None,
    }
}

pub fn append_cookie(headers: &mut HeaderMap, value: String) {
    if let Ok(header_value) = HeaderValue::from_str(&value) {
        headers.append(header::SET_COOKIE, header_value);
    }
}

pub fn csrf_cookie_value() -> String {
    format!(
        "{CSRF_COOKIE_NAME}={}; Path=/; Secure; SameSite=Lax",
        uuid::Uuid::new_v4()
    )
}

pub fn visit_id_cookie_value() -> String {
    let expiration = std::time::SystemTime::now() + std::time::Duration::from_secs(180 * 24 * 3600);
    format!(
        "{VISIT_ID_COOKIE_NAME}={}; Path=/; Max-Age=15552000; Expires={}; Secure; HttpOnly; SameSite=Lax",
        uuid::Uuid::new_v4(),
        httpdate::fmt_http_date(expiration)
    )
}

pub fn session_cookie_header(cookie_header: &str, session_id: &str) -> String {
    let options = options();
    let slots = session_cookie_slots(cookie_header, session_id, &options.cookie_slot);
    let cookie_value = if slots.is_empty() {
        String::new()
    } else {
        encode_session_cookie_slots(&slots)
    };
    let mut value = format!("{SESSION_COOKIE_NAME}={cookie_value}; Path=/");
    if slots.is_empty() {
        value.push_str("; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT");
    }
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

fn session_cookie_slots(
    cookie_header: &str,
    session_id: &str,
    cookie_slot: &str,
) -> Vec<(String, String)> {
    let mut slots = match cookie_value(cookie_header, SESSION_COOKIE_NAME) {
        Some(value) if value.starts_with("v1.") => {
            decode_session_cookie_slots(&value).unwrap_or_default()
        }
        Some(value) if !value.is_empty() => vec![(cookie_slot.to_string(), value)],
        _ => Vec::new(),
    };
    if let Some(legacy) = legacy_cookie_slot(cookie_slot) {
        slots.retain(|(slot, _)| slot != legacy);
    }
    if session_id.is_empty() {
        slots.retain(|(slot, _)| slot != cookie_slot);
    } else if let Some(existing) = slots.iter_mut().find(|(slot, _)| slot == cookie_slot) {
        existing.1 = session_id.to_string();
    } else {
        slots.push((cookie_slot.to_string(), session_id.to_string()));
    }
    slots
}

#[derive(Clone, Debug)]
pub struct SessionCookie(pub String);

#[derive(Clone, Debug)]
pub struct ContentSecurityPolicy(pub String);

fn is_actuator(path: &str) -> bool {
    path.starts_with("/actuator")
}

fn add_security_headers(
    headers: &mut HeaderMap,
    path: &str,
    unauthorized: bool,
    body_size: Option<usize>,
    vary_override: Option<&str>,
    content_security_policy: Option<&str>,
) {
    if is_actuator(path) {
        return;
    }
    let mut static_headers: Vec<(&str, &str)> = vec![
        (
            "cache-control",
            "no-cache, no-store, max-age=0, must-revalidate",
        ),
        ("pragma", "no-cache"),
        ("expires", "0"),
        ("x-content-type-options", "nosniff"),
        ("x-xss-protection", "1; mode=block"),
        ("x-frame-options", "DENY"),
        ("referrer-policy", "strict-origin-when-cross-origin"),
        ("permissions-policy", PERMISSIONS_POLICY),
    ];
    if unauthorized {
        static_headers.retain(|(name, _)| {
            *name != "cache-control" && *name != "pragma" && *name != "expires"
        });
        static_headers.push(("cache-control", "no-cache"));
    }
    for (name, value) in static_headers {
        headers.insert(
            HeaderName::from_static(name),
            HeaderValue::from_static(value),
        );
    }
    let content_security_policy = content_security_policy.unwrap_or(CSP);
    if let Ok(value) = HeaderValue::from_str(content_security_policy) {
        headers.insert(HeaderName::from_static("content-security-policy"), value);
    }
    // Legacy switched Vary at 1024 bytes; unknown stream sizes keep the broader Vary.
    let vary = vary_override.unwrap_or(match body_size {
        Some(size) if size < VARY_BODY_THRESHOLD => VARY_API,
        _ => VARY_OPENID,
    });
    if let Ok(value) = HeaderValue::from_str(vary) {
        headers.insert(header::VARY, value);
    }
}

fn add_openapi_headers(headers: &mut HeaderMap, path: &str, unauthorized: bool) {
    if is_actuator(path) {
        return;
    }
    let mut static_headers: Vec<(&str, &str)> = vec![
        (
            "cache-control",
            "no-cache, no-store, max-age=0, must-revalidate",
        ),
        ("pragma", "no-cache"),
        ("expires", "0"),
        ("x-content-type-options", "nosniff"),
        ("x-frame-options", "DENY"),
        ("x-xss-protection", "0"),
    ];
    if unauthorized {
        static_headers.retain(|(name, _)| {
            *name != "cache-control" && *name != "pragma" && *name != "expires"
        });
        static_headers.push(("cache-control", "no-cache"));
    }
    for (name, value) in static_headers {
        headers.insert(
            HeaderName::from_static(name),
            HeaderValue::from_static(value),
        );
    }
}

fn response_sets_csrf_cookie(headers: &HeaderMap) -> bool {
    headers
        .get_all(header::SET_COOKIE)
        .iter()
        .filter_map(|value| value.to_str().ok())
        .any(|value| {
            value
                .split_once('=')
                .is_some_and(|(name, _)| name == CSRF_COOKIE_NAME)
        })
}

pub async fn context_middleware(request: Request, next: Next) -> Response {
    let path = request.uri().path().to_string();
    let content_security_policy = request
        .extensions()
        .get::<ContentSecurityPolicy>()
        .map(|policy| policy.0.clone());
    let trace_id = request
        .headers()
        .get(REQUEST_ID_HEADER)
        .and_then(|value| value.to_str().ok())
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
        .unwrap_or_else(trace::generate);
    let cookie_header = request
        .headers()
        .get(header::COOKIE)
        .and_then(|value| value.to_str().ok())
        .unwrap_or_default()
        .to_string();
    let accept_language = request
        .headers()
        .get(header::ACCEPT_LANGUAGE)
        .and_then(|value| value.to_str().ok())
        .map(str::to_string);
    let locale = Locale::resolve(
        cookie_value(&cookie_header, LOCALE_COOKIE_NAME).as_deref(),
        accept_language.as_deref(),
    );
    let has_visit_id = cookie_value(&cookie_header, VISIT_ID_COOKIE_NAME).is_some();
    let has_csrf =
        cookie_value(&cookie_header, CSRF_COOKIE_NAME).is_some_and(|value| !value.is_empty());
    let csrf = csrf_cookie_value();
    let visit = visit_id_cookie_value();

    let response = trace::scope(trace_id.clone(), with_locale(locale, next.run(request))).await;
    let (parts, body) = response.into_parts();
    let body_size = response_body_size(&parts.headers, &body);
    let mut response = Response::from_parts(parts, body);

    let unauthorized = response.status() == axum::http::StatusCode::UNAUTHORIZED;
    let csrf_rejection = response
        .extensions()
        .get::<crate::csrf::CsrfRejection>()
        .copied();
    let session_cookie = response.extensions().get::<SessionCookie>().cloned();
    let headers = response.headers_mut();
    if let Ok(value) = HeaderValue::from_str(&trace_id) {
        headers.insert(HeaderName::from_static(REQUEST_ID_HEADER), value);
    }
    let openapi_profile = options().openapi_profile;
    if openapi_profile {
        add_openapi_headers(headers, &path, unauthorized);
    } else {
        add_security_headers(
            headers,
            &path,
            unauthorized,
            body_size,
            csrf_rejection.map(|value| value.vary),
            content_security_policy.as_deref(),
        );
    }
    if !is_actuator(&path) && !openapi_profile && !has_csrf && !response_sets_csrf_cookie(headers) {
        append_cookie(headers, csrf);
    }
    let should_visit = should_issue_visit_id(&path);
    if csrf_rejection.is_none() && !unauthorized && should_visit && !has_visit_id {
        append_cookie(headers, visit);
    }
    if let Some(SessionCookie(session_id)) = session_cookie {
        append_cookie(headers, session_cookie_header(&cookie_header, &session_id));
    }
    response
}

fn should_issue_visit_id(path: &str) -> bool {
    let protocol_endpoint = path
        .strip_prefix(API_PREFIX)
        .is_some_and(|rest| rest.starts_with("/authorize/"));
    !protocol_endpoint && (path.starts_with("/apis/") || is_actuator(path))
}

fn response_body_size(headers: &HeaderMap, body: &Body) -> Option<usize> {
    headers
        .get(header::CONTENT_LENGTH)
        .and_then(|value| value.to_str().ok())
        .and_then(|value| value.parse::<usize>().ok())
        .or_else(|| {
            body.size_hint()
                .exact()
                .and_then(|size| usize::try_from(size).ok())
        })
}

pub fn json_response<T: serde::Serialize>(value: &T) -> Response {
    let body = serde_json::to_vec(value).unwrap_or_else(|_| b"{}".to_vec());
    let mut response = Response::new(axum::body::Body::from(body));
    response.headers_mut().insert(
        header::CONTENT_TYPE,
        HeaderValue::from_static("application/json"),
    );
    response
}
pub fn unauthorized_response() -> Response {
    unauthorized_response_with_message("Unauthorized")
}

pub fn unauthorized_response_with_message(message: &str) -> Response {
    let body = serde_json::json!({
        "message": message,
        "requestId": trace::current(),
        "result": serde_json::Value::Null,
        "status": "401",
        "success": false,
    });
    let mut response = json_response(&body);
    *response.status_mut() = axum::http::StatusCode::UNAUTHORIZED;
    response.headers_mut().insert(
        header::CONTENT_TYPE,
        HeaderValue::from_static("application/json;charset=UTF-8"),
    );
    response
        .extensions_mut()
        .insert(SessionCookie(uuid::Uuid::new_v4().to_string()));
    response
}

#[cfg(test)]
mod tests {
    use super::*;

    #[tokio::test]
    async fn context_vary_headers() {
        use axum::Router;
        use axum::routing::get;
        use tower::ServiceExt;

        let app = Router::new()
            .route(
                "/small",
                get(|| async { Response::new(Body::from(vec![b'a'; 1023])) }),
            )
            .route(
                "/large",
                get(|| async { Response::new(Body::from(vec![b'a'; 1024])) }),
            )
            .layer(axum::middleware::from_fn(context_middleware));
        for (path, expected) in [("/small", VARY_API), ("/large", VARY_OPENID)] {
            let response = app
                .clone()
                .oneshot(Request::builder().uri(path).body(Body::empty()).unwrap())
                .await
                .unwrap();
            assert_eq!(response.headers().get(header::VARY).unwrap(), expected);
        }
        let response = app
            .oneshot(
                Request::builder()
                    .uri("/large")
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        let body = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        assert_eq!(body.len(), 1024);
    }

    #[tokio::test]
    async fn context_middleware_honors_content_length_before_body_size_hint() {
        use axum::Router;
        use axum::routing::get;
        use tower::ServiceExt;

        let app = Router::new()
            .route(
                "/",
                get(|| async {
                    let mut response = Response::new(Body::from("ok"));
                    response
                        .headers_mut()
                        .insert(header::CONTENT_LENGTH, HeaderValue::from_static("2048"));
                    response
                }),
            )
            .layer(axum::middleware::from_fn(context_middleware));
        let response = app
            .oneshot(Request::builder().uri("/").body(Body::empty()).unwrap())
            .await
            .unwrap();
        assert_eq!(response.headers().get(header::VARY).unwrap(), VARY_OPENID);
        let body = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        assert_eq!(&body[..], b"ok");
    }

    #[tokio::test]
    async fn context_middleware_does_not_buffer_streaming_bodies() {
        use axum::Router;
        use axum::routing::get;
        use futures::stream;
        use tower::ServiceExt;

        let app = Router::new()
            .route(
                "/",
                get(|| async {
                    Response::new(Body::from_stream(stream::pending::<
                        Result<axum::body::Bytes, std::io::Error>,
                    >()))
                }),
            )
            .layer(axum::middleware::from_fn(context_middleware));
        let response = tokio::time::timeout(
            std::time::Duration::from_secs(1),
            app.oneshot(Request::builder().uri("/").body(Body::empty()).unwrap()),
        )
        .await
        .expect("response headers must not wait for the stream to end")
        .unwrap();
        assert_eq!(response.headers().get(header::VARY).unwrap(), VARY_OPENID);
    }

    #[test]
    fn session_cookie_header_replaces_own_slot_and_keeps_other_applications() {
        let slot = options().cookie_slot.clone();
        let existing = encode_session_cookie_slots(&[
            ("uc".to_string(), "uc-session".to_string()),
            (slot.clone(), "old-session".to_string()),
        ]);
        let header = format!("other=1; {SESSION_COOKIE_NAME}={existing}");
        let cookie = session_cookie_header(&header, "new-session");
        let value = cookie
            .split(';')
            .next()
            .and_then(|pair| pair.split_once('='))
            .map(|(_, value)| value)
            .unwrap();
        assert_eq!(
            decode_session_cookie_slots(value).unwrap(),
            vec![
                ("uc".to_string(), "uc-session".to_string()),
                (slot, "new-session".to_string()),
            ]
        );
        assert!(!cookie.contains("Max-Age=0"));
    }

    #[test]
    fn session_cookie_header_appends_slot_for_a_new_application() {
        let slot = options().cookie_slot.clone();
        let existing = encode_session_cookie_slots(&[("uc".to_string(), "uc-session".to_string())]);
        let header = format!("{SESSION_COOKIE_NAME}={existing}");
        let cookie = session_cookie_header(&header, "sso-session");
        let value = cookie.split(';').next().unwrap().split_once('=').unwrap().1;
        assert_eq!(
            decode_session_cookie_slots(value).unwrap(),
            vec![
                ("uc".to_string(), "uc-session".to_string()),
                (slot, "sso-session".to_string()),
            ]
        );
    }

    #[test]
    fn session_cookie_header_with_empty_session_id_removes_only_own_slot() {
        let slot = options().cookie_slot.clone();
        let existing = encode_session_cookie_slots(&[
            (slot.clone(), "auth-session".to_string()),
            ("uc".to_string(), "uc-session".to_string()),
        ]);
        let header = format!("{SESSION_COOKIE_NAME}={existing}");
        let cookie = session_cookie_header(&header, "");
        assert!(cookie.starts_with(&format!("{SESSION_COOKIE_NAME}=v1.")));
        assert!(!cookie.contains("Max-Age=0"));
        let value = cookie.split(';').next().unwrap().split_once('=').unwrap().1;
        assert_eq!(
            decode_session_cookie_slots(value).unwrap(),
            vec![("uc".to_string(), "uc-session".to_string())]
        );
        assert_eq!(parse_session_cookie(value), None);
    }

    #[test]
    fn session_cookie_header_clears_the_cookie_when_no_slots_remain() {
        let existing = session_cookie_value("only-session");
        let header = format!("{SESSION_COOKIE_NAME}={existing}");
        let cookie = session_cookie_header(&header, "");
        assert!(cookie.starts_with(&format!("{SESSION_COOKIE_NAME}=; Path=/; Max-Age=0")));
        assert!(cookie.contains("HttpOnly"));
    }

    #[test]
    fn parse_session_cookie_reads_the_legacy_uc_portal_slot() {
        let legacy = encode_session_cookie_slots(&[
            ("portal".to_string(), "legacy-session".to_string()),
            ("auth".to_string(), "auth-session".to_string()),
        ]);
        assert_eq!(
            parse_session_cookie_for_slot(&legacy, "uc").as_deref(),
            Some("legacy-session")
        );
        assert_eq!(
            parse_session_cookie_for_slot(&legacy, "auth").as_deref(),
            Some("auth-session")
        );
        assert_eq!(parse_session_cookie_for_slot(&legacy, "mgt"), None);
    }

    #[test]
    fn session_cookie_slots_move_the_legacy_uc_slot_to_uc() {
        let legacy = encode_session_cookie_slots(&[
            ("portal".to_string(), "legacy-session".to_string()),
            ("auth".to_string(), "auth-session".to_string()),
        ]);
        let header = format!("{SESSION_COOKIE_NAME}={legacy}");
        assert_eq!(
            session_cookie_slots(&header, "new-uc", "uc"),
            vec![
                ("auth".to_string(), "auth-session".to_string()),
                ("uc".to_string(), "new-uc".to_string()),
            ]
        );
        assert_eq!(
            session_cookie_slots(&header, "", "uc"),
            vec![("auth".to_string(), "auth-session".to_string())]
        );
        let only_legacy =
            encode_session_cookie_slots(&[("portal".to_string(), "legacy-session".to_string())]);
        let header = format!("{SESSION_COOKIE_NAME}={only_legacy}");
        assert!(session_cookie_slots(&header, "", "uc").is_empty());
    }

    #[test]
    fn visit_id_is_issued_only_for_servlet_handled_api_paths() {
        assert!(should_issue_visit_id(
            "/apis/brainid.tolim.cn/v1/account/change_info"
        ));
        assert!(should_issue_visit_id("/actuator/health"));
        assert!(!should_issue_visit_id(
            "/apis/brainid.tolim.cn/v1/authorize/jwt/app/sso"
        ));
        assert!(!should_issue_visit_id(
            "/apis/brainid.tolim.cn/v1/authorize/cas/app/login"
        ));
        assert!(!should_issue_visit_id("/oauth2/authorization/uc"));
        assert!(!should_issue_visit_id("/login"));
    }

    #[tokio::test]
    async fn context_middleware_uses_injected_content_security_policy() {
        use axum::Router;
        use axum::routing::get;
        use tower::ServiceExt;

        async fn inject(mut request: Request, next: Next) -> Response {
            request
                .extensions_mut()
                .insert(ContentSecurityPolicy("default-src 'none'".to_string()));
            next.run(request).await
        }

        let app = Router::new()
            .route("/", get(|| async { "ok" }))
            .layer(axum::middleware::from_fn(context_middleware))
            .layer(axum::middleware::from_fn(inject));
        let response = app
            .oneshot(
                axum::http::Request::builder()
                    .uri("/")
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(
            response.headers().get("content-security-policy").unwrap(),
            "default-src 'none'"
        );
    }
}
