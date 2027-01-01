use std::collections::BTreeMap;
use std::net::SocketAddr;
use std::sync::Arc;

use async_trait::async_trait;
use axum::body::Bytes;
use axum::extract::{ConnectInfo, Request};
use axum::http::{HeaderMap, Method, StatusCode, header};
use axum::response::{IntoResponse, Response};
use brainid_application_saml::SamlProtocolConfig;
use brainid_core::web;
use brainid_protocol_core::unauthorized::is_html_request;
use brainid_protocol_saml::decoder::SamlMessageDecoder;
use brainid_protocol_saml::message::parse_authn_request;
use brainid_protocol_saml::request::SamlHttpRequest;
use brainid_protocol_saml::signature::SamlSignatureValidator;
use brainid_support::i18n::Messages;
use brainid_support::security::savedredirect::{BRAINID_SECURITY_SAVED_REDIRECT, from_request};
use brainid_support::security::web::ClientIpResolver;
use redis::aio::ConnectionManager;

use crate::AppState;
use crate::authentication::auth_login_url;
use crate::cas_hosting::redirect_response;
use crate::error::ApiError;
use crate::oidc_client::{DEFAULT_SESSION_MAX_INACTIVE_SECONDS, SessionToSave};
use crate::protocol::ProtocolEndpointKind;
use crate::session::{ParsedAuthentication, cookies_session_id, session_view};

pub const MAX_PROTOCOL_BODY_BYTES: usize = 256 * 1024;
pub const MAX_PROTOCOL_QUERY_BYTES: usize = 64 * 1024;
const MAX_SAVED_REDIRECT_BYTES: usize = 64 * 1024;
const ANONYMOUS_SESSION_LIMIT: usize = 20;
const ANONYMOUS_SESSION_WINDOW_SECONDS: u64 = 60;
const ANONYMOUS_SESSION_KEY_PREFIX: &str = "brainid:protocol:rate_limit:anonymous_session:v1:";
const ANONYMOUS_SESSION_COUNTER_SCRIPT: &str = "local count = redis.call('INCR', KEYS[1]) if count == 1 or redis.call('TTL', KEYS[1]) < 0 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end return count";

const PROTOCOL_UNAUTHORIZED_MESSAGE: &str =
    "Full authentication is required to access this resource";

pub struct ProtocolRequest {
    pub method: Method,
    pub path: String,
    pub query: Option<String>,
    pub headers: HeaderMap,
    pub body: Bytes,
    pub parameters: BTreeMap<String, Vec<String>>,
    pub client_key: String,
}

pub struct ProtocolUnauthorizedContext<'a> {
    pub method: &'a Method,
    pub path: &'a str,
    pub query: Option<&'a str>,
    pub parameters: &'a BTreeMap<String, Vec<String>>,
    pub client_key: &'a str,
}

#[async_trait]
pub trait AnonymousSessionCounter: Send + Sync {
    async fn increment(&self, key: &str, window_seconds: u64) -> Result<i64, redis::RedisError>;
}

pub struct RedisAnonymousSessionCounter {
    redis: ConnectionManager,
}

impl RedisAnonymousSessionCounter {
    pub fn new(redis: ConnectionManager) -> Self {
        Self { redis }
    }
}

#[async_trait]
impl AnonymousSessionCounter for RedisAnonymousSessionCounter {
    async fn increment(&self, key: &str, window_seconds: u64) -> Result<i64, redis::RedisError> {
        let mut redis = self.redis.clone();
        redis::Script::new(ANONYMOUS_SESSION_COUNTER_SCRIPT)
            .key(key)
            .arg(window_seconds)
            .invoke_async(&mut redis)
            .await
    }
}

pub fn anonymous_session_counter_key(client_key: &str) -> String {
    format!("{ANONYMOUS_SESSION_KEY_PREFIX}{client_key}")
}

pub struct AnonymousSessionLimiter {
    limit: usize,
    window_seconds: u64,
    counter: Arc<dyn AnonymousSessionCounter>,
}

impl AnonymousSessionLimiter {
    pub fn new(redis: ConnectionManager) -> Self {
        Self::with_counter(
            Arc::new(RedisAnonymousSessionCounter::new(redis)),
            ANONYMOUS_SESSION_LIMIT,
            ANONYMOUS_SESSION_WINDOW_SECONDS,
        )
    }

    pub fn with_counter(
        counter: Arc<dyn AnonymousSessionCounter>,
        limit: usize,
        window_seconds: u64,
    ) -> Self {
        Self {
            limit,
            window_seconds,
            counter,
        }
    }

    pub async fn allow(&self, client_key: &str) -> bool {
        let key = anonymous_session_counter_key(client_key);
        match self.counter.increment(&key, self.window_seconds).await {
            Ok(count) => count <= self.limit as i64,
            Err(error) => {
                tracing::warn!(
                    %error,
                    "{}",
                    Messages::get0("log.protocol.anonymous_session_rate_limit.unavailable")
                );
                true
            }
        }
    }
}

pub(crate) fn parse_trusted_proxy_cidrs(raw: &str) -> Vec<String> {
    raw.split(',')
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
        .collect()
}

fn trusted_proxy_cidrs() -> Vec<String> {
    let raw = brainid_support::config::var("brainid.server.trusted-proxy-cidrs")
        .or_else(|_| brainid_support::config::var("BRAINID_SERVER_TRUSTEDPROXYCIDRS"))
        .unwrap_or_default();
    parse_trusted_proxy_cidrs(&raw)
}

fn protocol_ip_resolver() -> ClientIpResolver {
    ClientIpResolver::new(trusted_proxy_cidrs())
        .unwrap_or_else(|_| ClientIpResolver::without_configured_proxies())
}

pub(crate) fn protocol_client_key_with_resolver(
    extensions: &axum::http::Extensions,
    headers: &HeaderMap,
    resolver: &ClientIpResolver,
) -> String {
    let Some(ConnectInfo(address)) = extensions.get::<ConnectInfo<SocketAddr>>() else {
        return "unknown".to_string();
    };
    let forwarded: Vec<String> = headers
        .get_all("x-forwarded-for")
        .iter()
        .filter_map(|value| value.to_str().ok())
        .map(str::to_string)
        .collect();
    let references: Vec<&str> = forwarded.iter().map(String::as_str).collect();
    resolver.resolve(&address.ip().to_string(), &references)
}

pub(crate) fn protocol_client_key(
    extensions: &axum::http::Extensions,
    headers: &HeaderMap,
) -> String {
    protocol_client_key_with_resolver(extensions, headers, &protocol_ip_resolver())
}

impl ProtocolRequest {
    pub async fn from_request(request: Request) -> Result<Self, ApiError> {
        let (parts, body) = request.into_parts();
        let bytes = axum::body::to_bytes(body, MAX_PROTOCOL_BODY_BYTES)
            .await
            .map_err(|_| ApiError::bad_request(Messages::get0("error.support.params.invalid")))?;
        let path = parts.uri.path().to_string();
        let query = parts.uri.query().map(str::to_string);
        if query
            .as_deref()
            .is_some_and(|query| query.len() > MAX_PROTOCOL_QUERY_BYTES)
        {
            return Err(ApiError::bad_request(Messages::get0(
                "error.support.params.invalid",
            )));
        }
        let content_type = header_str(&parts.headers, &header::CONTENT_TYPE);
        let parameters =
            parse_protocol_parameters(&parts.method, query.as_deref(), content_type, &bytes);
        let client_key = protocol_client_key(&parts.extensions, &parts.headers);
        Ok(Self {
            method: parts.method,
            path,
            query,
            headers: parts.headers,
            body: bytes,
            parameters,
            client_key,
        })
    }

    pub fn unauthorized_context(&self) -> ProtocolUnauthorizedContext<'_> {
        ProtocolUnauthorizedContext {
            method: &self.method,
            path: &self.path,
            query: self.query.as_deref(),
            parameters: &self.parameters,
            client_key: &self.client_key,
        }
    }

    pub fn parameter(&self, name: &str) -> Option<&str> {
        first_parameter(&self.parameters, name)
    }

    pub fn parameter_values(&self, name: &str) -> Vec<String> {
        self.parameters.get(name).cloned().unwrap_or_default()
    }

    pub fn is_html(&self) -> bool {
        is_html_request(header_str(&self.headers, &header::ACCEPT))
    }

    pub fn resume_request(&self) -> crate::consent::ResumeRequest {
        crate::consent::ResumeRequest::from_parts(
            &self.method,
            &self.path,
            self.query.as_deref(),
            header_str(&self.headers, &header::CONTENT_TYPE),
            &self.body,
        )
    }
}

pub fn header_str<'a>(headers: &'a HeaderMap, name: &header::HeaderName) -> Option<&'a str> {
    headers.get(name).and_then(|value| value.to_str().ok())
}

pub fn logout_redirect_response(location: String, had_session: bool) -> Response {
    let mut response = redirect_response(location);
    if had_session {
        response
            .extensions_mut()
            .insert(web::SessionCookie(String::new()));
    }
    response
}

pub fn parse_protocol_parameters(
    method: &Method,
    query: Option<&str>,
    content_type: Option<&str>,
    body: &[u8],
) -> BTreeMap<String, Vec<String>> {
    let mut parameters: BTreeMap<String, Vec<String>> = BTreeMap::new();
    if let Some(query) = query {
        push_form_encoded(&mut parameters, query);
    }
    if *method == Method::POST
        && content_type.is_some_and(is_form_urlencoded)
        && let Ok(text) = std::str::from_utf8(body)
    {
        push_form_encoded(&mut parameters, text);
    }
    parameters
}

fn push_form_encoded(parameters: &mut BTreeMap<String, Vec<String>>, raw: &str) {
    for (key, value) in url::form_urlencoded::parse(raw.as_bytes()) {
        parameters
            .entry(key.into_owned())
            .or_default()
            .push(value.into_owned());
    }
}

fn is_form_urlencoded(content_type: &str) -> bool {
    content_type
        .split(';')
        .next()
        .unwrap_or_default()
        .trim()
        .eq_ignore_ascii_case("application/x-www-form-urlencoded")
}

pub fn first_parameter<'a>(
    parameters: &'a BTreeMap<String, Vec<String>>,
    name: &str,
) -> Option<&'a str> {
    parameters
        .get(name)
        .and_then(|values| values.first())
        .map(String::as_str)
}

pub fn has_text(value: Option<&str>) -> bool {
    value.is_some_and(|text| !text.trim().is_empty())
}

fn unauthorized_base_response(headers: &HeaderMap) -> Response {
    if is_html_request(header_str(headers, &header::ACCEPT)) {
        redirect_response(auth_login_url(&crate::auth_public_base_url()))
    } else {
        web::unauthorized_response_with_message(PROTOCOL_UNAUTHORIZED_MESSAGE)
    }
}

fn protocol_parameter_allowed(path: &str, key: &str) -> bool {
    if path.contains("/saml/") {
        matches!(
            key,
            "SAMLRequest" | "SAMLResponse" | "RelayState" | "SigAlg" | "Signature"
        )
    } else if path.contains("/jwt/") {
        matches!(key, "target_url" | "post_logout_redirect_uri" | "nonce")
    } else if path.contains("/cas/") {
        matches!(
            key,
            "service" | "ticket" | "pgt" | "pgtUrl" | "targetService"
        )
    } else {
        false
    }
}

fn saved_redirect_value(
    context: &ProtocolUnauthorizedContext<'_>,
) -> Result<serde_json::Value, ApiError> {
    let parameters: Vec<(String, Vec<String>)> = context
        .parameters
        .iter()
        .filter(|(key, _)| protocol_parameter_allowed(context.path, key))
        .map(|(key, values)| (key.clone(), values.clone()))
        .collect();
    let mut saved = from_request(context.method.as_str(), context.path, None, &parameters);
    if *context.method == Method::GET
        && let Some(query) = context.query
        && url::form_urlencoded::parse(query.as_bytes())
            .all(|(key, _)| protocol_parameter_allowed(context.path, &key))
    {
        saved.raw_query = Some(query.to_string());
    }
    let value =
        serde_json::to_value(&saved).map_err(|error| ApiError::Internal(Box::new(error)))?;
    let size = serde_json::to_vec(&value)
        .map_err(|error| ApiError::Internal(Box::new(error)))?
        .len();
    if size > MAX_SAVED_REDIRECT_BYTES {
        return Err(ApiError::bad_request(Messages::get0(
            "error.support.params.invalid",
        )));
    }
    Ok(value)
}

pub fn logout_confirmation_response(
    path: &str,
    query: Option<&str>,
    headers: &HeaderMap,
) -> Response {
    let action = query
        .map(|query| format!("{path}?{query}"))
        .unwrap_or_else(|| path.to_string());
    let Some(token) = crate::csrf_policy::csrf_token_from_headers(headers) else {
        return redirect_response(action);
    };
    let encoded = crate::csrf_policy::encode_form_token(&token);
    let title =
        crate::authentication::escape_html(&Messages::get0("display.protocol.logout.confirm"));
    let button = crate::authentication::escape_html(&Messages::get0(
        "display.protocol.logout.confirm_button",
    ));
    html_response(format!(
        "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><title>{title}</title></head><body><form method=\"post\" action=\"{}\"><input type=\"hidden\" name=\"_csrf\" value=\"{}\"/><button type=\"submit\">{button}</button></form></body></html>",
        crate::authentication::escape_html(&action),
        crate::authentication::escape_html(&encoded),
    ))
}

pub fn protocol_sso_confirmation_response(request: &ProtocolRequest) -> Response {
    let existing_token = crate::csrf_policy::csrf_token_from_headers(&request.headers);
    let token = existing_token
        .clone()
        .unwrap_or_else(|| uuid::Uuid::new_v4().to_string());
    let encoded = crate::csrf_policy::encode_form_token(&token);
    let title = crate::authentication::escape_html(&Messages::get0("display.protocol.sso.confirm"));
    let button =
        crate::authentication::escape_html(&Messages::get0("display.protocol.sso.confirm_button"));
    let mut html = format!(
        "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><title>{title}</title></head><body><form method=\"post\" action=\"{}\">",
        crate::authentication::escape_html(&request.path),
    );
    for (name, values) in &request.parameters {
        if name == brainid_core::csrf::CSRF_PARAMETER_NAME {
            continue;
        }
        for value in values {
            html.push_str("<input type=\"hidden\" name=\"");
            html.push_str(&crate::authentication::escape_html(name));
            html.push_str("\" value=\"");
            html.push_str(&crate::authentication::escape_html(value));
            html.push_str("\"/>");
        }
    }
    html.push_str("<input type=\"hidden\" name=\"");
    html.push_str(brainid_core::csrf::CSRF_PARAMETER_NAME);
    html.push_str("\" value=\"");
    html.push_str(&crate::authentication::escape_html(&encoded));
    html.push_str("\"/><button type=\"submit\">");
    html.push_str(&button);
    html.push_str("</button></form></body></html>");
    let mut response = html_response(html);
    if existing_token.is_none() {
        web::append_cookie(
            response.headers_mut(),
            crate::csrf_policy::csrf_cookie_header(&token),
        );
    }
    response
}

pub async fn protocol_sso_post_csrf_gate(
    state: &AppState,
    kind: ProtocolEndpointKind,
    mut request: Request,
) -> Result<Request, Response> {
    if !has_authenticated_protocol_session(state, request.headers()).await {
        return Ok(request);
    }
    if brainid_core::csrf::has_valid_token(&mut request).await {
        return Ok(request);
    }
    if kind == ProtocolEndpointKind::Saml {
        match signed_saml_authn_request(state, &mut request).await {
            Ok(true) => return Ok(request),
            Ok(false) => {}
            Err(error) => return Err(error.into_response()),
        }
    }
    if !is_html_request(header_str(request.headers(), &header::ACCEPT)) {
        return Err(brainid_core::csrf::forbidden_json_response(
            request.uri().path(),
        ));
    }
    match ProtocolRequest::from_request(request).await {
        Ok(protocol_request) => Err(protocol_sso_confirmation_response(&protocol_request)),
        Err(error) => Err(error.into_response()),
    }
}

async fn has_authenticated_protocol_session(state: &AppState, headers: &HeaderMap) -> bool {
    let Some(session_id) = cookies_session_id(headers) else {
        return false;
    };
    let Ok(Some(session)) = state.oidc_client.store.load_session(&session_id).await else {
        return false;
    };
    matches!(session_view(&session), Some(ParsedAuthentication::User(_)))
}

async fn take_protocol_body(request: &mut Request) -> Result<Bytes, ApiError> {
    let placeholder = Request::new(axum::body::Body::empty());
    let taken = std::mem::replace(request, placeholder);
    let (parts, body) = taken.into_parts();
    match axum::body::to_bytes(body, MAX_PROTOCOL_BODY_BYTES).await {
        Ok(bytes) => {
            *request = Request::from_parts(parts, axum::body::Body::from(bytes.clone()));
            Ok(bytes)
        }
        Err(_) => Err(ApiError::bad_request(Messages::get0(
            "error.support.params.invalid",
        ))),
    }
}

fn saml_app_code(path: &str) -> Option<&str> {
    let rest = path.strip_prefix("/connect/")?;
    let app_code = rest.split('/').next()?;
    (!app_code.is_empty()).then_some(app_code)
}

async fn signed_saml_authn_request(
    state: &AppState,
    request: &mut Request,
) -> Result<bool, ApiError> {
    let Some(app_code) = saml_app_code(request.uri().path()).map(str::to_string) else {
        return Ok(false);
    };
    let query = request.uri().query().map(str::to_string);
    let content_type = header_str(request.headers(), &header::CONTENT_TYPE).map(str::to_string);
    let bytes = take_protocol_body(request).await?;
    let parameters = parse_protocol_parameters(
        &Method::POST,
        query.as_deref(),
        content_type.as_deref(),
        &bytes,
    );
    let http_request = SamlHttpRequest::from_parts("POST", query.as_deref(), parameters);
    let Ok(Some(config)) = crate::saml_hosting::load_saml_config(&state.pool, &app_code).await
    else {
        return Ok(false);
    };
    let verified = crate::saml_hosting::run_saml_blocking(move || {
        verify_signed_saml_authn_request(&http_request, &config)
    })
    .await;
    Ok(verified.unwrap_or(false))
}

fn verify_signed_saml_authn_request(
    request: &SamlHttpRequest,
    config: &SamlProtocolConfig,
) -> bool {
    let Ok(decoded) = SamlMessageDecoder::new().decode(request) else {
        return false;
    };
    if parse_authn_request(&decoded.xml, None).is_err() {
        return false;
    }
    SamlSignatureValidator::new()
        .validate_message(
            request,
            &decoded.xml,
            config.sp_signing_certificate.as_deref(),
            true,
            true,
        )
        .is_ok()
}

async fn save_protocol_unauthorized_redirect(
    state: &AppState,
    headers: &HeaderMap,
    context: &ProtocolUnauthorizedContext<'_>,
) -> Result<Option<String>, ApiError> {
    let existing = match cookies_session_id(headers) {
        Some(session_id) => state.oidc_client.store.load_session(&session_id).await?,
        None => None,
    };
    let created = existing.is_none();
    if created
        && !state
            .protocol_session_limiter
            .allow(context.client_key)
            .await
    {
        return Err(ApiError::rejection(
            StatusCode::TOO_MANY_REQUESTS,
            Messages::get0("error.protocol.rate_limit.exceeded"),
        ));
    }
    let session_id = existing
        .as_ref()
        .map(|session| session.id.clone())
        .unwrap_or_else(|| uuid::Uuid::new_v4().to_string());
    let now = chrono::Utc::now();
    let mut attributes = existing
        .as_ref()
        .map(|session| session.attributes.clone())
        .unwrap_or_default();
    let value = saved_redirect_value(context)?;
    attributes.insert(BRAINID_SECURITY_SAVED_REDIRECT.to_string(), value);
    let principal_username = existing
        .as_ref()
        .and_then(|session| match session_view(session) {
            Some(ParsedAuthentication::User(view)) => Some(view.username),
            _ => None,
        });
    let session = SessionToSave {
        creation_time: existing
            .as_ref()
            .map(|session| session.creation_time)
            .unwrap_or(now),
        last_accessed_time: now,
        max_inactive_interval_seconds: existing
            .as_ref()
            .map(|session| session.max_inactive_interval_seconds)
            .filter(|value| *value > 0)
            .unwrap_or(DEFAULT_SESSION_MAX_INACTIVE_SECONDS),
        attributes: &attributes,
        principal_username: principal_username.as_deref(),
    };
    state
        .oidc_client
        .store
        .save_session(&session_id, &session)
        .await?;
    Ok(created.then_some(session_id))
}

pub async fn protocol_unauthorized_response(
    state: &AppState,
    headers: &HeaderMap,
    context: &ProtocolUnauthorizedContext<'_>,
) -> Response {
    let created_session = match save_protocol_unauthorized_redirect(state, headers, context).await {
        Ok(session_id) => session_id,
        Err(error) => return error.into_response(),
    };
    let mut response = unauthorized_base_response(headers);
    match created_session {
        Some(session_id) => {
            response
                .extensions_mut()
                .insert(web::SessionCookie(session_id));
        }
        None => {
            response.extensions_mut().remove::<web::SessionCookie>();
        }
    }
    response
}

pub async fn protocol_password_reset_required_response(
    state: &AppState,
    headers: &HeaderMap,
    context: &ProtocolUnauthorizedContext<'_>,
) -> Response {
    let created_session = match save_protocol_unauthorized_redirect(state, headers, context).await {
        Ok(session_id) => session_id,
        Err(error) => return error.into_response(),
    };
    let mut response = redirect_response(format!(
        "{}/reset-password",
        crate::auth_public_base_url().trim_end_matches('/')
    ));
    match created_session {
        Some(session_id) => {
            response
                .extensions_mut()
                .insert(web::SessionCookie(session_id));
        }
        None => {
            response.extensions_mut().remove::<web::SessionCookie>();
        }
    }
    response
}

pub fn response_with_content_type(
    status: StatusCode,
    content_type: Option<&str>,
    body: String,
) -> Response {
    let mut response = Response::new(axum::body::Body::from(body));
    *response.status_mut() = status;
    if let Some(content_type) = content_type
        && let Ok(value) = header::HeaderValue::from_str(content_type)
    {
        response.headers_mut().insert(header::CONTENT_TYPE, value);
    }
    response
}

pub fn html_response(body: String) -> Response {
    response_with_content_type(StatusCode::OK, Some("text/html;charset=UTF-8"), body)
}

pub fn html_content_type(base: &str) -> String {
    if base.to_ascii_lowercase().contains("charset=") {
        base.to_string()
    } else {
        format!("{base};charset=UTF-8")
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use super::*;
    use base64::Engine;
    use base64::engine::general_purpose::{STANDARD, URL_SAFE_NO_PAD};
    use brainid_support::security::savedredirect::SavedRedirect;

    use crate::oidc_client::OidcClientStore;

    struct FakeCounter {
        entries: Mutex<HashMap<String, i64>>,
        calls: Mutex<Vec<(String, u64)>>,
        fail: bool,
    }

    impl FakeCounter {
        fn new() -> Self {
            Self {
                entries: Mutex::new(HashMap::new()),
                calls: Mutex::new(Vec::new()),
                fail: false,
            }
        }

        fn failing() -> Self {
            Self {
                fail: true,
                ..Self::new()
            }
        }

        fn calls(&self) -> Vec<(String, u64)> {
            self.calls.lock().unwrap().clone()
        }
    }

    #[async_trait]
    impl AnonymousSessionCounter for FakeCounter {
        async fn increment(
            &self,
            key: &str,
            window_seconds: u64,
        ) -> Result<i64, redis::RedisError> {
            self.calls
                .lock()
                .unwrap()
                .push((key.to_string(), window_seconds));
            if self.fail {
                return Err(redis::RedisError::from((
                    redis::ErrorKind::Extension,
                    "unavailable",
                )));
            }
            let mut entries = self.entries.lock().unwrap();
            let count = entries.entry(key.to_string()).or_insert(0);
            *count += 1;
            Ok(*count)
        }
    }

    async fn seed_authenticated_session(store: &crate::oidc_client::MemoryOidcClientStore) {
        let now = chrono::Utc::now();
        let attributes = BTreeMap::from([(
            "brainid.auth.authentication".to_string(),
            serde_json::json!({
                "authenticated": true,
                "userId": "user-id",
                "username": "alice",
                "needChangePassword": false,
                "providerType": "oidc",
                "authenticationTime": "2026-12-24T12:00:00Z"
            }),
        )]);
        store
            .save_session(
                "authenticated-session",
                &SessionToSave {
                    creation_time: now,
                    last_accessed_time: now,
                    max_inactive_interval_seconds: 1800,
                    attributes: &attributes,
                    principal_username: Some("alice"),
                },
            )
            .await
            .unwrap();
    }

    fn authenticated_cookie(extra: Option<&str>) -> String {
        let mut cookie = format!("{}={}", web::SESSION_COOKIE_NAME, "authenticated-session");
        if let Some(extra) = extra {
            cookie.push_str("; ");
            cookie.push_str(extra);
        }
        cookie
    }

    #[test]
    fn parses_query_and_form_body_parameters_with_duplicates() {
        let parameters = parse_protocol_parameters(
            &Method::POST,
            Some("target_url=a&target_url=b&empty="),
            Some("application/x-www-form-urlencoded;charset=UTF-8"),
            b"post_logout_redirect_uri=https%3A%2F%2Fapp.example.com%2Fout&x=1",
        );
        assert_eq!(
            parameters.get("target_url").map(Vec::as_slice),
            Some(["a".to_string(), "b".to_string()].as_slice())
        );
        assert_eq!(
            first_parameter(&parameters, "post_logout_redirect_uri"),
            Some("https://app.example.com/out")
        );
        assert_eq!(first_parameter(&parameters, "empty"), Some(""));
        assert!(first_parameter(&parameters, "missing").is_none());
    }

    #[tokio::test]
    async fn protocol_request_resume_preserves_method_path_query_and_form_fields() {
        use axum::body::Body;

        let request = Request::builder()
            .method(Method::POST)
            .uri("/connect/app/saml/sso?RelayState=query")
            .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
            .body(Body::from(
                "SAMLRequest=abc%2Bdef&RelayState=body&_csrf=old-token",
            ))
            .unwrap();
        let protocol_request = ProtocolRequest::from_request(request).await.unwrap();
        let resume = protocol_request.resume_request();
        assert_eq!(resume.method, "POST");
        assert_eq!(resume.path, "/connect/app/saml/sso");
        assert_eq!(resume.query.as_deref(), Some("RelayState=query"));
        assert_eq!(
            resume.fields,
            vec![
                crate::consent::FormField::new("SAMLRequest", "abc+def"),
                crate::consent::FormField::new("RelayState", "body"),
            ]
        );
        let get_request = Request::builder()
            .uri("/connect/app/cas/login?service=https%3A%2F%2Fapp")
            .body(Body::empty())
            .unwrap();
        let protocol_request = ProtocolRequest::from_request(get_request).await.unwrap();
        let resume = protocol_request.resume_request();
        assert_eq!(resume.method, "GET");
        assert_eq!(resume.query.as_deref(), Some("service=https%3A%2F%2Fapp"));
        assert!(resume.fields.is_empty());
    }

    #[test]
    fn ignores_post_body_unless_content_type_is_form_urlencoded() {
        let parameters = parse_protocol_parameters(
            &Method::POST,
            None,
            Some("application/json"),
            b"SAMLRequest=ignored",
        );
        assert!(parameters.is_empty());
        let get_parameters = parse_protocol_parameters(
            &Method::GET,
            Some("SAMLRequest=abc"),
            Some("application/x-www-form-urlencoded"),
            b"SAMLRequest=body",
        );
        assert_eq!(
            get_parameters.get("SAMLRequest").map(Vec::as_slice),
            Some(["abc".to_string()].as_slice())
        );
    }

    #[test]
    fn formats_html_content_types_only_once() {
        assert_eq!(html_content_type("text/html"), "text/html;charset=UTF-8");
        assert_eq!(
            html_content_type("text/html;charset=UTF-8"),
            "text/html;charset=UTF-8"
        );
    }

    #[tokio::test]
    async fn builds_expected_redirect_or_json_unauthorized_response() {
        let mut html_headers = HeaderMap::new();
        html_headers.insert(
            header::ACCEPT,
            header::HeaderValue::from_static("text/html"),
        );
        assert_eq!(
            unauthorized_base_response(&html_headers).status(),
            StatusCode::FOUND
        );
        let json = unauthorized_base_response(&HeaderMap::new());
        assert_eq!(json.status(), StatusCode::UNAUTHORIZED);
        assert_eq!(
            header_str(json.headers(), &header::CONTENT_TYPE),
            Some("application/json;charset=UTF-8")
        );
        let body = axum::body::to_bytes(json.into_body(), usize::MAX)
            .await
            .unwrap();
        let value: serde_json::Value = serde_json::from_slice(&body).unwrap();
        assert_eq!(
            value["message"],
            "Full authentication is required to access this resource"
        );
        assert_eq!(value["status"], "401");
        assert_eq!(value["success"], false);
    }

    #[tokio::test]
    async fn password_reset_required_saves_request_on_existing_session_and_redirects() {
        let store = std::sync::Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        seed_authenticated_session(&store).await;
        let state = crate::test_state_with_store(store.clone());
        let path = "/connect/app/cas/login";
        let query = "service=https%3A%2F%2Fapp.example.com%2Fcas";
        let parameters = BTreeMap::from([(
            "service".to_string(),
            vec!["https://app.example.com/cas".to_string()],
        )]);
        let method = Method::GET;
        let context = ProtocolUnauthorizedContext {
            method: &method,
            path,
            query: Some(query),
            parameters: &parameters,
            client_key: "test-client",
        };
        let mut headers = HeaderMap::new();
        headers.insert(
            header::COOKIE,
            header::HeaderValue::from_static(
                "__Secure-Session-Cookie-44wiygwj=authenticated-session",
            ),
        );
        let response = protocol_password_reset_required_response(&state, &headers, &context).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let expected_location = format!("{}/reset-password", crate::auth_public_base_url());
        assert_eq!(
            response
                .headers()
                .get(header::LOCATION)
                .and_then(|value| value.to_str().ok()),
            Some(expected_location.as_str())
        );
        assert!(response.extensions().get::<web::SessionCookie>().is_none());
        let session = store
            .load_session("authenticated-session")
            .await
            .unwrap()
            .unwrap();
        assert!(
            session
                .attributes
                .contains_key("brainid.auth.authentication")
        );
        let saved: SavedRedirect = serde_json::from_value(
            session
                .attributes
                .get(BRAINID_SECURITY_SAVED_REDIRECT)
                .unwrap()
                .clone(),
        )
        .unwrap();
        assert_eq!(saved.action.as_deref(), Some(path));
        assert_eq!(saved.raw_query.as_deref(), Some(query));
        assert_eq!(saved.method, "GET");
    }

    fn unauthorized_context<'a>(
        method: &'a Method,
        path: &'a str,
        query: Option<&'a str>,
        parameters: &'a BTreeMap<String, Vec<String>>,
    ) -> ProtocolUnauthorizedContext<'a> {
        ProtocolUnauthorizedContext {
            method,
            path,
            query,
            parameters,
            client_key: "test-client",
        }
    }

    #[tokio::test]
    async fn unauthorized_protocol_request_persists_saved_redirect_in_anonymous_session() {
        let store = std::sync::Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        let state = crate::test_state_with_store(store.clone());
        let parameters = BTreeMap::from([
            (
                "SAMLRequest".to_string(),
                vec!["abc+def".to_string(), "second".to_string()],
            ),
            ("blank".to_string(), vec![" ".to_string()]),
        ]);
        let method = Method::POST;
        let context = unauthorized_context(
            &method,
            "/connect/app/saml/sso",
            Some("SAMLRequest=abc%2Bdef&RelayState=relay"),
            &parameters,
        );
        let response = protocol_unauthorized_response(&state, &HeaderMap::new(), &context).await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        let session_id = response
            .extensions()
            .get::<web::SessionCookie>()
            .map(|cookie| cookie.0.clone())
            .expect("anonymous session cookie");
        let session = store.load_session(&session_id).await.unwrap().unwrap();
        let saved: SavedRedirect = serde_json::from_value(
            session
                .attributes
                .get(BRAINID_SECURITY_SAVED_REDIRECT)
                .expect("saved redirect attribute")
                .clone(),
        )
        .unwrap();
        assert_eq!(saved.action.as_deref(), Some("/connect/app/saml/sso"));
        assert_eq!(saved.method, "POST");
        assert!(saved.raw_query.is_none());
        assert_eq!(
            saved.parameters,
            vec![brainid_support::security::savedredirect::Parameter::new(
                "SAMLRequest",
                "abc+def"
            )]
        );
        let value = session
            .attributes
            .get(BRAINID_SECURITY_SAVED_REDIRECT)
            .unwrap()
            .clone();
        assert_eq!(value["method"], "POST");
        assert_eq!(value["parameters"][0]["key"], "SAMLRequest");
        assert!(value["parameters"].is_array());
    }

    #[tokio::test]
    async fn unauthorized_protocol_request_reuses_an_existing_anonymous_session() {
        let store = std::sync::Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        let counter = Arc::new(FakeCounter::new());
        let mut state = crate::test_state_with_store(store.clone());
        state.protocol_session_limiter = Arc::new(AnonymousSessionLimiter::with_counter(
            counter.clone(),
            0,
            60,
        ));
        let existing_id = "existing-anonymous-session";
        let now = chrono::Utc::now();
        let attributes = BTreeMap::new();
        store
            .save_session(
                existing_id,
                &SessionToSave {
                    creation_time: now,
                    last_accessed_time: now,
                    max_inactive_interval_seconds: 1800,
                    attributes: &attributes,
                    principal_username: None,
                },
            )
            .await
            .unwrap();
        let mut headers = HeaderMap::new();
        headers.insert(
            header::COOKIE,
            header::HeaderValue::from_str(&format!("{}={existing_id}", web::SESSION_COOKIE_NAME))
                .unwrap(),
        );
        headers.insert(
            header::ACCEPT,
            header::HeaderValue::from_static("text/html"),
        );
        let parameters = BTreeMap::new();
        let method = Method::GET;
        let context = unauthorized_context(
            &method,
            "/connect/app/cas/login",
            Some("service=https%3A%2F%2Fapp.example.com"),
            &parameters,
        );
        let response = protocol_unauthorized_response(&state, &headers, &context).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert!(response.extensions().get::<web::SessionCookie>().is_none());
        assert_eq!(store.session_count(), 1);
        let session = store.load_session(existing_id).await.unwrap().unwrap();
        assert_eq!(session.max_inactive_interval_seconds, 1800);
        let saved: SavedRedirect = serde_json::from_value(
            session
                .attributes
                .get(BRAINID_SECURITY_SAVED_REDIRECT)
                .unwrap()
                .clone(),
        )
        .unwrap();
        assert_eq!(saved.action.as_deref(), Some("/connect/app/cas/login"));
        assert_eq!(
            saved.raw_query.as_deref(),
            Some("service=https%3A%2F%2Fapp.example.com")
        );
        assert!(counter.calls().is_empty());
    }

    #[tokio::test]
    async fn unauthorized_request_filters_unknown_parameters_and_query() {
        let store = std::sync::Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        let state = crate::test_state_with_store(store.clone());
        let parameters = BTreeMap::from([
            ("SAMLRequest".to_string(), vec!["abc".to_string()]),
            ("padding".to_string(), vec!["ignored".to_string()]),
        ]);
        let method = Method::GET;
        let context = unauthorized_context(
            &method,
            "/connect/app/saml/sso",
            Some("SAMLRequest=abc&padding=ignored"),
            &parameters,
        );
        let response = protocol_unauthorized_response(&state, &HeaderMap::new(), &context).await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        let session_id = response
            .extensions()
            .get::<web::SessionCookie>()
            .map(|cookie| cookie.0.clone())
            .expect("anonymous session cookie");
        let session = store.load_session(&session_id).await.unwrap().unwrap();
        let saved: SavedRedirect = serde_json::from_value(
            session
                .attributes
                .get(BRAINID_SECURITY_SAVED_REDIRECT)
                .unwrap()
                .clone(),
        )
        .unwrap();
        assert!(saved.raw_query.is_none());
        assert_eq!(
            saved.parameters,
            vec![brainid_support::security::savedredirect::Parameter::new(
                "SAMLRequest",
                "abc"
            )]
        );
    }

    #[tokio::test]
    async fn unauthorized_jwt_request_preserves_nonce_for_login_resume() {
        let store = std::sync::Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        let state = crate::test_state_with_store(store.clone());
        let query = "target_url=https%3A%2F%2Fapp.example.com&nonce=nonce-123";
        let parameters = BTreeMap::from([
            (
                "target_url".to_string(),
                vec!["https://app.example.com".to_string()],
            ),
            ("nonce".to_string(), vec!["nonce-123".to_string()]),
        ]);
        let method = Method::GET;
        let context =
            unauthorized_context(&method, "/connect/app/jwt/sso", Some(query), &parameters);
        let response = protocol_unauthorized_response(&state, &HeaderMap::new(), &context).await;
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
        let session_id = response
            .extensions()
            .get::<web::SessionCookie>()
            .map(|cookie| cookie.0.clone())
            .expect("anonymous session cookie");
        let session = store.load_session(&session_id).await.unwrap().unwrap();
        let saved: brainid_support::security::savedredirect::SavedRedirect =
            serde_json::from_value(
                session
                    .attributes
                    .get(brainid_support::security::savedredirect::BRAINID_SECURITY_SAVED_REDIRECT)
                    .unwrap()
                    .clone(),
            )
            .unwrap();
        assert_eq!(saved.raw_query.as_deref(), Some(query));
        assert!(
            saved
                .parameters
                .iter()
                .any(|parameter| parameter.key == "nonce" && parameter.value == "nonce-123")
        );
    }

    #[tokio::test]
    async fn oversized_saved_redirect_is_rejected_without_creating_a_session() {
        let store = std::sync::Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        let state = crate::test_state_with_store(store.clone());
        let parameters = BTreeMap::from([(
            "SAMLRequest".to_string(),
            vec!["A".repeat(MAX_SAVED_REDIRECT_BYTES)],
        )]);
        let method = Method::POST;
        let context = unauthorized_context(&method, "/connect/app/saml/sso", None, &parameters);
        let response = protocol_unauthorized_response(&state, &HeaderMap::new(), &context).await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(store.session_count(), 0);
    }

    #[tokio::test]
    async fn anonymous_session_creation_is_rate_limited_per_client() {
        let store = std::sync::Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        let counter = Arc::new(FakeCounter::new());
        let mut state = crate::test_state_with_store(store.clone());
        state.protocol_session_limiter = Arc::new(AnonymousSessionLimiter::with_counter(
            counter.clone(),
            1,
            60,
        ));
        let parameters = BTreeMap::new();
        let method = Method::GET;
        let context = unauthorized_context(
            &method,
            "/connect/app/cas/login",
            Some("service=https%3A%2F%2Fapp.example.com"),
            &parameters,
        );
        let first = protocol_unauthorized_response(&state, &HeaderMap::new(), &context).await;
        assert_eq!(first.status(), StatusCode::UNAUTHORIZED);
        let second = protocol_unauthorized_response(&state, &HeaderMap::new(), &context).await;
        assert_eq!(second.status(), StatusCode::TOO_MANY_REQUESTS);
        assert_eq!(store.session_count(), 1);
        assert_eq!(
            counter.calls(),
            vec![
                (anonymous_session_counter_key("test-client"), 60),
                (anonymous_session_counter_key("test-client"), 60),
            ]
        );
    }

    #[tokio::test]
    async fn limiter_tracks_each_client_separately() {
        let counter = Arc::new(FakeCounter::new());
        let limiter = AnonymousSessionLimiter::with_counter(counter, 2, 60);
        assert!(limiter.allow("one").await);
        assert!(limiter.allow("one").await);
        assert!(!limiter.allow("one").await);
        assert!(limiter.allow("two").await);
    }

    #[tokio::test]
    async fn limiter_shares_its_fixed_window_counter_across_instances() {
        let counter = Arc::new(FakeCounter::new());
        let first = AnonymousSessionLimiter::with_counter(counter.clone(), 2, 60);
        let second = AnonymousSessionLimiter::with_counter(counter.clone(), 2, 60);
        assert!(first.allow("one").await);
        assert!(second.allow("one").await);
        assert!(!first.allow("one").await);
        assert!(!second.allow("one").await);
        let calls = counter.calls();
        assert_eq!(
            calls,
            vec![
                (anonymous_session_counter_key("one"), 60),
                (anonymous_session_counter_key("one"), 60),
                (anonymous_session_counter_key("one"), 60),
                (anonymous_session_counter_key("one"), 60),
            ]
        );
        assert_eq!(
            anonymous_session_counter_key("203.0.113.10"),
            "brainid:protocol:rate_limit:anonymous_session:v1:203.0.113.10"
        );
    }

    #[tokio::test]
    async fn limiter_fails_open_when_redis_counter_is_unavailable() {
        let counter = Arc::new(FakeCounter::failing());
        let limiter = AnonymousSessionLimiter::with_counter(counter.clone(), 0, 60);
        assert!(limiter.allow("one").await);
        assert_eq!(counter.calls().len(), 1);
    }

    #[tokio::test]
    async fn logout_confirmation_page_requires_a_post_with_the_csrf_token() {
        let mut headers = HeaderMap::new();
        headers.insert(
            header::COOKIE,
            header::HeaderValue::from_static("__Host-Csrf-Cookie-9gw1t3s3=unit-token"),
        );
        let response = logout_confirmation_response(
            "/connect/app/jwt/slo",
            Some("post_logout_redirect_uri=https%3A%2F%2Fapp.example.com"),
            &headers,
        );
        assert_eq!(response.status(), StatusCode::OK);
        let body = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let html = String::from_utf8(body.to_vec()).unwrap();
        assert!(html.contains("method=\"post\""));
        assert!(html.contains("name=\"_csrf\""));
        assert!(html.contains("post_logout_redirect_uri=https%3A%2F%2Fapp.example.com"));
        let missing_cookie = logout_confirmation_response(
            "/connect/app/jwt/slo",
            Some("post_logout_redirect_uri=https%3A%2F%2Fapp.example.com"),
            &HeaderMap::new(),
        );
        assert_eq!(missing_cookie.status(), StatusCode::FOUND);
    }

    #[tokio::test]
    async fn protocol_request_rejects_oversized_body() {
        let body = vec![b'a'; MAX_PROTOCOL_BODY_BYTES + 1];
        let request = Request::builder()
            .method(Method::POST)
            .uri("/connect/app/saml/sso")
            .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
            .body(axum::body::Body::from(body))
            .unwrap();
        assert!(ProtocolRequest::from_request(request).await.is_err());
    }

    #[test]
    fn protocol_client_key_resolves_through_two_configured_trusted_proxies() {
        let resolver = ClientIpResolver::new(["10.0.0.0/8", "172.16.0.0/12"]).unwrap();
        let mut extensions = axum::http::Extensions::new();
        extensions.insert(ConnectInfo("172.16.0.9:443".parse::<SocketAddr>().unwrap()));
        let mut headers = HeaderMap::new();
        headers.insert(
            "x-forwarded-for",
            header::HeaderValue::from_static("203.0.113.10, 10.0.0.5"),
        );
        assert_eq!(
            protocol_client_key_with_resolver(&extensions, &headers, &resolver),
            "203.0.113.10"
        );
        let mut untrusted = axum::http::Extensions::new();
        untrusted.insert(ConnectInfo(
            "198.51.100.20:443".parse::<SocketAddr>().unwrap(),
        ));
        assert_eq!(
            protocol_client_key_with_resolver(&untrusted, &headers, &resolver),
            "198.51.100.20"
        );
    }

    #[test]
    fn parses_configured_trusted_proxy_cidrs() {
        assert_eq!(
            parse_trusted_proxy_cidrs(" 10.0.0.0/8 , ,172.16.0.0/12 "),
            vec!["10.0.0.0/8".to_string(), "172.16.0.0/12".to_string()]
        );
    }

    #[tokio::test]
    async fn protocol_sso_csrf_gate_passes_unauthenticated_requests_to_the_original_flow() {
        let store = Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        let state = crate::test_state_with_store(store);
        let request = Request::builder()
            .method(Method::POST)
            .uri("/connect/app-code/form/sso")
            .header(header::ACCEPT, "text/html")
            .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
            .body(axum::body::Body::from("username=alice&password=secret"))
            .unwrap();
        let returned = protocol_sso_post_csrf_gate(&state, ProtocolEndpointKind::Form, request)
            .await
            .expect("unauthenticated SSO POST must reach the login redirect flow");
        let (parts, body) = returned.into_parts();
        assert_eq!(parts.uri.path(), "/connect/app-code/form/sso");
        let body = axum::body::to_bytes(body, usize::MAX).await.unwrap();
        assert_eq!(&body[..], b"username=alice&password=secret");
    }

    #[tokio::test]
    async fn unauthenticated_html_protocol_post_redirects_to_login_and_saves_request() {
        let store = Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        let state = crate::test_state_with_store(store.clone());
        let parameters = BTreeMap::from([("SAMLRequest".to_string(), vec!["abc+def".to_string()])]);
        let method = Method::POST;
        let context =
            unauthorized_context(&method, "/connect/app-code/saml/sso", None, &parameters);
        let mut headers = HeaderMap::new();
        headers.insert(
            header::ACCEPT,
            header::HeaderValue::from_static("text/html"),
        );
        let response = protocol_unauthorized_response(&state, &headers, &context).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            response
                .headers()
                .get(header::LOCATION)
                .unwrap()
                .to_str()
                .unwrap(),
            auth_login_url(&crate::auth_public_base_url())
        );
        let session_id = response
            .extensions()
            .get::<web::SessionCookie>()
            .expect("anonymous session cookie")
            .0
            .clone();
        let session = store.load_session(&session_id).await.unwrap().unwrap();
        assert!(
            session
                .attributes
                .contains_key(BRAINID_SECURITY_SAVED_REDIRECT)
        );
    }

    #[tokio::test]
    async fn protocol_sso_csrf_gate_renders_escaped_confirmation_and_issues_csrf_cookie() {
        let store = Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        seed_authenticated_session(&store).await;
        let state = crate::test_state_with_store(store);
        let path = "/connect/app-code/form/sso";
        let uri = format!("{path}?RelayState=query%3Crelay%3E&extra=1");
        let body = url::form_urlencoded::Serializer::new(String::new())
            .append_pair("username", "<x>&\"y")
            .append_pair("RelayState", "body-relay")
            .append_pair("_csrf", "old-token")
            .finish();
        let request = Request::builder()
            .method(Method::POST)
            .uri(&uri)
            .header(header::COOKIE, authenticated_cookie(None))
            .header(header::ACCEPT, "text/html")
            .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
            .body(axum::body::Body::from(body.clone()))
            .unwrap();
        let response = protocol_sso_post_csrf_gate(&state, ProtocolEndpointKind::Form, request)
            .await
            .expect_err("confirmation page required");
        assert_eq!(response.status(), StatusCode::OK);
        assert_eq!(
            header_str(response.headers(), &header::CONTENT_TYPE),
            Some("text/html;charset=UTF-8")
        );
        let csrf_cookie = response
            .headers()
            .get_all(header::SET_COOKIE)
            .iter()
            .filter_map(|value| value.to_str().ok())
            .find(|value| value.starts_with(&format!("{}=", web::CSRF_COOKIE_NAME)))
            .expect("missing CSRF cookie is issued")
            .to_string();
        assert!(csrf_cookie.contains("Path=/; Secure; SameSite=Lax"));
        let token = csrf_cookie
            .split(';')
            .next()
            .unwrap()
            .split_once('=')
            .unwrap()
            .1
            .to_string();
        let html = String::from_utf8(
            axum::body::to_bytes(response.into_body(), usize::MAX)
                .await
                .unwrap()
                .to_vec(),
        )
        .unwrap();
        assert!(html.contains(&format!("action=\"{path}\"")));
        assert!(html.contains("name=\"username\" value=\"&lt;x&gt;&amp;&quot;y\""));
        assert!(html.contains("name=\"RelayState\" value=\"query&lt;relay&gt;\""));
        assert!(html.contains("name=\"RelayState\" value=\"body-relay\""));
        assert!(html.contains("name=\"extra\" value=\"1\""));
        assert!(!html.contains("old-token"));
        assert_eq!(html.matches("name=\"_csrf\"").count(), 1);
        assert_eq!(html.matches("name=\"RelayState\"").count(), 2);
        let marker = "name=\"_csrf\" value=\"";
        let start = html.find(marker).expect("csrf field") + marker.len();
        let end = html[start..].find('"').expect("csrf value end") + start;
        let bytes = URL_SAFE_NO_PAD
            .decode(&html[start..end])
            .expect("csrf token");
        let (random, masked) = bytes.split_at(token.len());
        let decoded: Vec<u8> = random
            .iter()
            .zip(masked)
            .map(|(left, right)| left ^ right)
            .collect();
        assert_eq!(decoded, token.as_bytes());

        let cookie = format!("{}={}", web::CSRF_COOKIE_NAME, "existing-token");
        let request = Request::builder()
            .method(Method::POST)
            .uri(&uri)
            .header(header::COOKIE, authenticated_cookie(Some(&cookie)))
            .header(header::ACCEPT, "text/html")
            .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
            .body(axum::body::Body::from(body))
            .unwrap();
        let response = protocol_sso_post_csrf_gate(&state, ProtocolEndpointKind::Form, request)
            .await
            .expect_err("confirmation page required");
        assert!(
            response
                .headers()
                .get_all(header::SET_COOKIE)
                .iter()
                .filter_map(|value| value.to_str().ok())
                .all(|value| !value.starts_with(&format!("{}=", web::CSRF_COOKIE_NAME)))
        );
        let html = String::from_utf8(
            axum::body::to_bytes(response.into_body(), usize::MAX)
                .await
                .unwrap()
                .to_vec(),
        )
        .unwrap();
        let start = html.find(marker).expect("csrf field") + marker.len();
        let end = html[start..].find('"').expect("csrf value end") + start;
        let bytes = URL_SAFE_NO_PAD
            .decode(&html[start..end])
            .expect("csrf token");
        let (random, masked) = bytes.split_at("existing-token".len());
        let decoded: Vec<u8> = random
            .iter()
            .zip(masked)
            .map(|(left, right)| left ^ right)
            .collect();
        assert_eq!(decoded, b"existing-token");
    }

    #[tokio::test]
    async fn protocol_sso_csrf_gate_accepts_confirmed_form_with_matching_token() {
        let store = Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        seed_authenticated_session(&store).await;
        let state = crate::test_state_with_store(store);
        let token = "unit-token";
        let encoded = crate::csrf_policy::encode_form_token(token);
        let body = format!("SAMLRequest=abc%2Bdef&RelayState=relay-1&_csrf={encoded}");
        let csrf_cookie = format!("{}={token}", web::CSRF_COOKIE_NAME);
        let request = Request::builder()
            .method(Method::POST)
            .uri("/connect/app-code/saml/sso")
            .header(header::COOKIE, authenticated_cookie(Some(&csrf_cookie)))
            .header(header::ACCEPT, "text/html")
            .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
            .body(axum::body::Body::from(body.clone()))
            .unwrap();
        let returned = protocol_sso_post_csrf_gate(&state, ProtocolEndpointKind::Saml, request)
            .await
            .expect("confirmed form passes");
        let (_, returned_body) = returned.into_parts();
        let returned_body = axum::body::to_bytes(returned_body, usize::MAX)
            .await
            .unwrap();
        assert_eq!(std::str::from_utf8(&returned_body).unwrap(), body);
    }

    #[tokio::test]
    async fn protocol_sso_csrf_gate_rejects_authenticated_non_html_requests_without_token() {
        let store = Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        seed_authenticated_session(&store).await;
        let state = crate::test_state_with_store(store);
        let request = Request::builder()
            .method(Method::POST)
            .uri("/connect/app-code/form/initiator")
            .header(header::COOKIE, authenticated_cookie(None))
            .header(header::ACCEPT, "application/json")
            .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
            .body(axum::body::Body::from("username=alice"))
            .unwrap();
        let response = protocol_sso_post_csrf_gate(&state, ProtocolEndpointKind::Form, request)
            .await
            .expect_err("non-HTML requests get 403");
        assert_eq!(response.status(), StatusCode::FORBIDDEN);
        assert_eq!(
            header_str(response.headers(), &header::CONTENT_TYPE),
            Some("application/json")
        );
        let body = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let value: serde_json::Value = serde_json::from_slice(&body).unwrap();
        assert_eq!(value["status"], 403);
        assert_eq!(value["error"], "Forbidden");
    }

    #[tokio::test]
    async fn protocol_sso_csrf_gate_rejects_unsigned_and_fake_saml_signatures() {
        let store = Arc::new(crate::oidc_client::MemoryOidcClientStore::new());
        seed_authenticated_session(&store).await;
        let state = crate::test_state_with_store(store);
        let build_request = |path: &str, xml: &str| {
            let encoded = STANDARD.encode(xml.as_bytes());
            let body = url::form_urlencoded::Serializer::new(String::new())
                .append_pair("SAMLRequest", &encoded)
                .append_pair("RelayState", "relay-1")
                .finish();
            Request::builder()
                .method(Method::POST)
                .uri(path)
                .header(header::COOKIE, authenticated_cookie(None))
                .header(header::ACCEPT, "text/html")
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(axum::body::Body::from(body))
                .unwrap()
        };
        let unsigned = "<saml2p:AuthnRequest xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\" ID=\"_req1\" Version=\"2.0\"><saml2:Issuer xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\">https://sp.example.com</saml2:Issuer></saml2p:AuthnRequest>";
        let empty_signature = "<saml2p:AuthnRequest xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\" xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\" ID=\"_req1\" Version=\"2.0\"><ds:Signature></ds:Signature></saml2p:AuthnRequest>";
        let fake_signature = "<saml2p:AuthnRequest xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\" xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\" ID=\"_req1\" Version=\"2.0\"><ds:Signature><ds:SignedInfo><ds:CanonicalizationMethod Algorithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\"/><ds:SignatureMethod Algorithm=\"http://www.w3.org/2001/04/xmldsig-more#rsa-sha256\"/><ds:Reference URI=\"#_req1\"><ds:DigestMethod Algorithm=\"http://www.w3.org/2001/04/xmlenc#sha256\"/><ds:DigestValue>AAAA</ds:DigestValue></ds:Reference></ds:SignedInfo><ds:SignatureValue>AAAA</ds:SignatureValue></ds:Signature></saml2p:AuthnRequest>";
        for (path, xml) in [
            ("/connect/app-code/saml/sso", unsigned),
            ("/connect/app-code/saml/sso", empty_signature),
            ("/connect/app-code/saml/sso", fake_signature),
            ("/connect/app-code/login", empty_signature),
            ("/connect/app-code/login", fake_signature),
        ] {
            let response = protocol_sso_post_csrf_gate(
                &state,
                ProtocolEndpointKind::Saml,
                build_request(path, xml),
            )
            .await
            .expect_err("unsigned or fake signature requires confirmation");
            assert_eq!(response.status(), StatusCode::OK, "{path}");
            assert_eq!(
                header_str(response.headers(), &header::CONTENT_TYPE),
                Some("text/html;charset=UTF-8"),
                "{path}"
            );
            let body = axum::body::to_bytes(response.into_body(), usize::MAX)
                .await
                .unwrap();
            let html = String::from_utf8(body.to_vec()).unwrap();
            assert!(html.contains("name=\"SAMLRequest\""), "{path}");
            assert!(html.contains("name=\"_csrf\""), "{path}");
        }
    }
}
