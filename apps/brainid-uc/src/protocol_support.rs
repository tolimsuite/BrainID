use std::collections::BTreeMap;

use axum::body::Bytes;
use axum::extract::Request;
use axum::http::{HeaderMap, Method, StatusCode, header};
use axum::response::{IntoResponse, Response};
use brainid_core::web;
use brainid_protocol_core::unauthorized::is_html_request;
use brainid_support::i18n::Messages;
use brainid_support::security::savedredirect::{BRAINID_SECURITY_SAVED_REDIRECT, from_request};

use crate::AppState;
use crate::authentication::uc_login_url;
use crate::cas_hosting::redirect_response;
use crate::error::ApiError;
use crate::oidc_client::{DEFAULT_SESSION_MAX_INACTIVE_SECONDS, SessionToSave};
use crate::session::{ParsedAuthentication, cookies_session_id, session_view};

/// Maximum protocol request body accepted by the handlers, matching the ported SAML limit.
pub const MAX_PROTOCOL_BODY_BYTES: usize = 5 * 1024 * 1024;

const PROTOCOL_UNAUTHORIZED_MESSAGE: &str =
    "Full authentication is required to access this resource";

/// Parsed protocol request shared by the form, JWT and SAML endpoint adapters.
pub struct ProtocolRequest {
    pub method: Method,
    pub path: String,
    pub query: Option<String>,
    pub headers: HeaderMap,
    pub body: Bytes,
    pub parameters: BTreeMap<String, Vec<String>>,
}

pub struct ProtocolUnauthorizedContext<'a> {
    pub method: &'a Method,
    pub path: &'a str,
    pub query: Option<&'a str>,
    pub parameters: &'a BTreeMap<String, Vec<String>>,
}

impl ProtocolRequest {
    pub async fn from_request(request: Request) -> Result<Self, ApiError> {
        let (parts, body) = request.into_parts();
        let bytes = axum::body::to_bytes(body, MAX_PROTOCOL_BODY_BYTES)
            .await
            .map_err(|_| ApiError::bad_request(Messages::get0("error.support.params.invalid")))?;
        let path = parts.uri.path().to_string();
        let query = parts.uri.query().map(str::to_string);
        let content_type = header_str(&parts.headers, &header::CONTENT_TYPE);
        let parameters =
            parse_protocol_parameters(&parts.method, query.as_deref(), content_type, &bytes);
        Ok(Self {
            method: parts.method,
            path,
            query,
            headers: parts.headers,
            body: bytes,
            parameters,
        })
    }

    pub fn unauthorized_context(&self) -> ProtocolUnauthorizedContext<'_> {
        ProtocolUnauthorizedContext {
            method: &self.method,
            path: &self.path,
            query: self.query.as_deref(),
            parameters: &self.parameters,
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
}

pub fn header_str<'a>(headers: &'a HeaderMap, name: &header::HeaderName) -> Option<&'a str> {
    headers.get(name).and_then(|value| value.to_str().ok())
}

/// Builds a protocol logout redirect, clearing the UC slot in the shared cookie envelope
/// when a session was invalidated (`SecurityContextLogoutHandler` + legacy Session in legacy).
pub fn logout_redirect_response(location: String, had_session: bool) -> Response {
    let mut response = redirect_response(location);
    if had_session {
        response
            .extensions_mut()
            .insert(web::SessionCookie(String::new()));
    }
    response
}

/// Mirrors servlet `ServletRequest.getParameter` parsing: query parameters plus a
/// form-urlencoded body on POST.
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
        redirect_response(uc_login_url(&crate::uc_public_base_url()))
    } else {
        web::unauthorized_response_with_message(PROTOCOL_UNAUTHORIZED_MESSAGE)
    }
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
    let session_id = existing
        .as_ref()
        .map(|session| session.id.clone())
        .unwrap_or_else(|| uuid::Uuid::new_v4().to_string());
    let now = chrono::Utc::now();
    let mut attributes = existing
        .as_ref()
        .map(|session| session.attributes.clone())
        .unwrap_or_default();
    let parameters: Vec<(String, Vec<String>)> = context
        .parameters
        .iter()
        .map(|(key, values)| (key.clone(), values.clone()))
        .collect();
    let saved = from_request(
        context.method.as_str(),
        context.path,
        context.query,
        &parameters,
    );
    let value =
        serde_json::to_value(&saved).map_err(|error| ApiError::Internal(Box::new(error)))?;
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

/// Unauthorized protocol boundary matching `UnauthorizedAuthenticationEntryPoint`.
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
    use super::*;
    use brainid_support::security::savedredirect::SavedRedirect;

    use crate::oidc_client::OidcClientStore;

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
            "/apis/brainid.tolim.cn/v1/authorize/saml/app/sso",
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
        assert_eq!(
            saved.action.as_deref(),
            Some("/apis/brainid.tolim.cn/v1/authorize/saml/app/sso")
        );
        assert_eq!(saved.method, "POST");
        assert_eq!(
            saved.raw_query.as_deref(),
            Some("SAMLRequest=abc%2Bdef&RelayState=relay")
        );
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
        let state = crate::test_state_with_store(store.clone());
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
            "/apis/brainid.tolim.cn/v1/authorize/cas/app/login",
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
        assert_eq!(
            saved.action.as_deref(),
            Some("/apis/brainid.tolim.cn/v1/authorize/cas/app/login")
        );
        assert_eq!(
            saved.raw_query.as_deref(),
            Some("service=https%3A%2F%2Fapp.example.com")
        );
    }
}
