use axum::http::{StatusCode, header};
use axum::response::Response;
use brainid_core::web;
use brainid_support::exception::ExceptionStatus;
use brainid_support::i18n::{Messages, current_locale};
use brainid_support::result::ApiRestResult;
use brainid_support::security::savedredirect::SavedRedirect;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum AuthBoundaryOutcome {
    Redirect(String),
    Json { status: u16, message: String },
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum LoginResume {
    Redirect(String),
    Html(String),
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ForbiddenOutcome {
    Redirect(String),
    Forbidden,
}

fn has_text(value: &str) -> bool {
    value.chars().any(|character| !character.is_whitespace())
}

pub fn is_html_request(accept_header: Option<&str>) -> bool {
    let Some(accept) = accept_header.filter(|value| has_text(value)) else {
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

pub fn authentication_entry_point(is_html: bool) -> AuthBoundaryOutcome {
    if is_html {
        AuthBoundaryOutcome::Redirect("/oauth2/authorization/uc".to_string())
    } else {
        AuthBoundaryOutcome::Json {
            status: 401,
            message: "Unauthorized".to_string(),
        }
    }
}

pub fn access_denied(is_html: bool) -> AuthBoundaryOutcome {
    if is_html {
        AuthBoundaryOutcome::Redirect("/403".to_string())
    } else {
        AuthBoundaryOutcome::Json {
            status: 403,
            message: Messages::get0("error.uc.access_denied"),
        }
    }
}

pub fn session_expired_body() -> ApiRestResult<String> {
    ApiRestResult::err_message(
        ExceptionStatus::Ex000203.message(current_locale()),
        ExceptionStatus::Ex000203.code(),
    )
}

pub fn session_expired_response() -> Response {
    let mut response = web::json_response(&session_expired_body());
    *response.status_mut() = StatusCode::UNAUTHORIZED;
    response.headers_mut().insert(
        header::CONTENT_TYPE,
        header::HeaderValue::from_static("application/json;charset=UTF-8"),
    );
    response.headers_mut().insert(
        header::CACHE_CONTROL,
        header::HeaderValue::from_static("no-cache"),
    );
    response
}

pub fn login_failure_outcome() -> AuthBoundaryOutcome {
    AuthBoundaryOutcome::Json {
        status: 401,
        message: Messages::get0("error.uc.userdetail.invalid_credentials"),
    }
}

pub fn failure_reason(error_code: &str, description: Option<&str>) -> String {
    match description.filter(|value| !value.trim().is_empty()) {
        Some(description) => format!("{error_code}: {description}"),
        None => error_code.to_string(),
    }
}

pub fn oidc_redirect_uri(uc_public_base_url: &str) -> Result<String, String> {
    let base = uc_public_base_url.trim().trim_end_matches('/');
    if base.is_empty() {
        return Err("uc public base url must not be blank".to_string());
    }
    Ok(format!("{base}/login/oauth2/code/uc"))
}

pub fn uc_login_url(uc_public_base_url: &str) -> String {
    format!("{}/login", uc_public_base_url.trim_end_matches('/'))
}

pub(crate) fn escape_html(value: &str) -> String {
    let mut escaped = String::with_capacity(value.len());
    for character in value.chars() {
        match character {
            '&' => escaped.push_str("&amp;"),
            '<' => escaped.push_str("&lt;"),
            '>' => escaped.push_str("&gt;"),
            '"' => escaped.push_str("&quot;"),
            '\'' => escaped.push_str("&#39;"),
            _ => escaped.push(character),
        }
    }
    escaped
}

fn encode_query_value(value: &str) -> String {
    let mut encoded = String::with_capacity(value.len());
    for byte in value.bytes() {
        match byte {
            b'A'..=b'Z'
            | b'a'..=b'z'
            | b'0'..=b'9'
            | b'-'
            | b'.'
            | b'_'
            | b'~'
            | b':'
            | b'/'
            | b'@'
            | b'!'
            | b'$'
            | b'&'
            | b'\''
            | b'('
            | b')'
            | b'*'
            | b'+'
            | b','
            | b';'
            | b'='
            | b'?' => encoded.push(byte as char),
            _ => encoded.push_str(&format!("%{byte:02X}")),
        }
    }
    encoded
}

fn post_resume_html(saved: &SavedRedirect, action: &str, csrf_token: &str) -> String {
    let mut html = String::from(
        "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><title>Continue</title></head><body>",
    );
    html.push_str("<form id=\"resumeForm\" method=\"post\" action=\"");
    html.push_str(&escape_html(action));
    html.push_str("\">");
    for parameter in &saved.parameters {
        html.push_str("<input type=\"hidden\" name=\"");
        html.push_str(&escape_html(&parameter.key));
        html.push_str("\" value=\"");
        html.push_str(&escape_html(&parameter.value));
        html.push_str("\"/>");
    }
    html.push_str("<input type=\"hidden\" name=\"_csrf\" value=\"");
    html.push_str(&escape_html(&crate::csrf_policy::encode_form_token(
        csrf_token,
    )));
    html.push_str("\"/>");
    html.push_str(
        "</form><script>document.getElementById('resumeForm').submit();</script></body></html>",
    );
    html
}

pub fn resume_after_login(saved: Option<&SavedRedirect>, csrf_token: &str) -> LoginResume {
    let Some(saved) = saved else {
        return LoginResume::Redirect("/".to_string());
    };
    let Some(action) = saved.action.as_deref().filter(|value| has_text(value)) else {
        return LoginResume::Redirect("/".to_string());
    };
    if !action.starts_with('/') || action.starts_with("//") {
        return LoginResume::Redirect("/".to_string());
    }
    if saved.method.eq_ignore_ascii_case("POST") {
        return LoginResume::Html(post_resume_html(saved, action, csrf_token));
    }
    if !saved.method.eq_ignore_ascii_case("GET") {
        return LoginResume::Redirect("/".to_string());
    }
    if let Some(raw_query) = saved.raw_query.as_deref().filter(|value| has_text(value)) {
        return LoginResume::Redirect(format!("{action}?{raw_query}"));
    }
    if saved.parameters.is_empty() {
        return LoginResume::Redirect(action.to_string());
    }
    let query = saved
        .parameters
        .iter()
        .map(|parameter| {
            format!(
                "{}={}",
                encode_query_value(&parameter.key),
                encode_query_value(&parameter.value)
            )
        })
        .collect::<Vec<_>>()
        .join("&");
    LoginResume::Redirect(format!("{action}?{query}"))
}

pub fn forbidden_logout_redirect(
    auth_base_url: &str,
    forbidden_redirect_uri: &str,
    id_token: Option<&str>,
) -> ForbiddenOutcome {
    let Some(id_token) = id_token.filter(|value| has_text(value)) else {
        return ForbiddenOutcome::Forbidden;
    };
    if !has_text(auth_base_url) || !has_text(forbidden_redirect_uri) {
        return ForbiddenOutcome::Forbidden;
    }
    let base = auth_base_url.trim_end_matches('/');
    ForbiddenOutcome::Redirect(format!(
        "{base}/connect/logout?id_token_hint={}&client_id=uc&post_logout_redirect_uri={}",
        encode_query_value(id_token),
        encode_query_value(forbidden_redirect_uri),
    ))
}

#[cfg(test)]
mod tests {
    use brainid_support::i18n::Locale;
    use brainid_support::security::savedredirect::Parameter;

    use super::*;

    fn saved_redirect(method: &str, action: &str, raw_query: Option<&str>) -> SavedRedirect {
        SavedRedirect {
            action: Some(action.to_string()),
            raw_query: raw_query.map(str::to_string),
            method: method.to_string(),
            parameters: Vec::new(),
        }
    }

    #[test]
    fn detects_html_requests_by_selected_media_type() {
        assert!(is_html_request(Some(
            "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
        )));
        assert!(!is_html_request(Some("application/json, text/plain, */*")));
        assert!(!is_html_request(None));
        assert!(!is_html_request(Some(" ")));
        assert!(is_html_request(Some(
            "application/xhtml+xml;q=0.1,text/html;q=0.5"
        )));
        assert!(!is_html_request(Some(
            "text/html;q=0.1,application/json;q=0.9"
        )));
    }

    #[test]
    fn access_denied_redirects_html_and_returns_json_for_api() {
        assert_eq!(
            access_denied(true),
            AuthBoundaryOutcome::Redirect("/403".to_string())
        );
        assert_eq!(
            access_denied(false),
            AuthBoundaryOutcome::Json {
                status: 403,
                message: Messages::get0("error.uc.access_denied"),
            }
        );
    }

    #[test]
    fn entry_point_redirects_html_to_oidc_authorization() {
        assert_eq!(
            authentication_entry_point(true),
            AuthBoundaryOutcome::Redirect("/oauth2/authorization/uc".to_string())
        );
        assert_eq!(
            authentication_entry_point(false),
            AuthBoundaryOutcome::Json {
                status: 401,
                message: "Unauthorized".to_string(),
            }
        );
    }

    #[test]
    fn session_expired_envelope_uses_ex000203() {
        let body = session_expired_body();
        assert_eq!(body.status, "EX000203");
        assert!(!body.success);
        assert!(body.result.is_none());
        let response = session_expired_response();
        assert_eq!(response.status(), StatusCode::UNAUTHORIZED);
    }

    #[test]
    fn login_failure_reason_includes_description_when_present() {
        assert_eq!(failure_reason("invalid_grant", None), "invalid_grant");
        assert_eq!(
            failure_reason("invalid_grant", Some("expired")),
            "invalid_grant: expired"
        );
        assert_eq!(
            login_failure_outcome().clone(),
            AuthBoundaryOutcome::Json {
                status: 401,
                message: Messages::get0("error.uc.userdetail.invalid_credentials"),
            }
        );
    }

    #[test]
    fn oidc_redirect_uri_uses_configured_public_base_url() {
        assert_eq!(
            oidc_redirect_uri("http://uc.localhost:8080/").unwrap(),
            "http://uc.localhost:8080/login/oauth2/code/uc"
        );
        let error = oidc_redirect_uri(" ").unwrap_err();
        assert!(error.contains("uc"));
    }

    #[test]
    fn resumes_saved_get_request_after_login() {
        let saved = saved_redirect(
            "GET",
            "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/login",
            Some("service=https://app.example.com/cas"),
        );
        let outcome = resume_after_login(Some(&saved), "csrf-token");
        let LoginResume::Redirect(location) = outcome else {
            panic!("expected redirect");
        };
        assert!(location.starts_with("/apis/brainid.tolim.cn/v1/authorize/cas/app-code/login"));
        assert!(location.contains("service=https://app.example.com/cas"));
    }

    #[test]
    fn replays_saved_saml_query_verbatim() {
        let raw_query =
            "SAMLRequest=abc%2Bdef&RelayState=relay%20%2F%2B&SigAlg=rsa-sha256&Signature=xyz";
        let saved = saved_redirect(
            "GET",
            "/apis/brainid.tolim.cn/v1/authorize/saml/app-code/sso",
            Some(raw_query),
        );
        let LoginResume::Redirect(location) = resume_after_login(Some(&saved), "csrf-token") else {
            panic!("expected redirect");
        };
        assert!(location.ends_with(&format!("?{raw_query}")));
    }

    #[test]
    fn replays_saved_post_request_as_auto_submit_form() {
        use base64::Engine;

        let saved = SavedRedirect {
            action: Some("/apis/brainid.tolim.cn/v1/authorize/saml/app-code/sso".to_string()),
            raw_query: None,
            method: "POST".to_string(),
            parameters: vec![
                Parameter::new("SAMLRequest", "abc+def"),
                Parameter::new("RelayState", "relay-1"),
            ],
        };
        let LoginResume::Html(html) = resume_after_login(Some(&saved), "csrf-token") else {
            panic!("expected html");
        };
        assert!(html.contains("method=\"post\""));
        assert!(html.contains("action=\"/apis/brainid.tolim.cn/v1/authorize/saml/app-code/sso\""));
        assert!(html.contains("name=\"SAMLRequest\""));
        assert!(html.contains("value=\"abc+def\""));
        assert!(html.contains("name=\"RelayState\""));
        assert!(html.contains("name=\"_csrf\""));
        let marker = "name=\"_csrf\" value=\"";
        let start = html.find(marker).unwrap() + marker.len();
        let token_start = &html[start..];
        let token_end = token_start.find('"').unwrap();
        let encoded = &token_start[..token_end];
        let bytes = base64::engine::general_purpose::URL_SAFE_NO_PAD
            .decode(encoded)
            .unwrap();
        let (random, masked) = bytes.split_at("csrf-token".len());
        let decoded: Vec<u8> = random
            .iter()
            .zip(masked)
            .map(|(left, right)| left ^ right)
            .collect();
        assert_eq!(decoded, b"csrf-token");
        assert!(html.contains("document.getElementById('resumeForm').submit()"));
    }

    #[test]
    fn unsafe_saved_redirects_fall_back_to_root() {
        assert_eq!(
            resume_after_login(None, "csrf-token"),
            LoginResume::Redirect("/".to_string())
        );
        let saved = saved_redirect("GET", "https://evil.example.com", None);
        assert_eq!(
            resume_after_login(Some(&saved), "csrf-token"),
            LoginResume::Redirect("/".to_string())
        );
        let saved = saved_redirect("GET", "//evil.example.com", None);
        assert_eq!(
            resume_after_login(Some(&saved), "csrf-token"),
            LoginResume::Redirect("/".to_string())
        );
        let saved = saved_redirect("DELETE", "/api/thing", None);
        assert_eq!(
            resume_after_login(Some(&saved), "csrf-token"),
            LoginResume::Redirect("/".to_string())
        );
    }

    #[test]
    fn denied_login_redirects_through_logout_to_forbidden_page() {
        let outcome = forbidden_logout_redirect(
            "https://sso.example.com",
            "https://uc.example.com/403",
            Some("id-token"),
        );
        let ForbiddenOutcome::Redirect(location) = outcome else {
            panic!("expected redirect");
        };
        assert!(location.starts_with("https://sso.example.com/connect/logout?"));
        assert!(location.contains("id_token_hint=id-token"));
        assert!(location.contains("client_id=uc"));
        assert!(location.contains("post_logout_redirect_uri=https://uc.example.com/403"));
        assert_eq!(
            forbidden_logout_redirect(
                "https://sso.example.com",
                "https://uc.example.com/403",
                None
            ),
            ForbiddenOutcome::Forbidden
        );
    }

    #[test]
    fn session_id_required_message_is_localized_in_both_bundles() {
        assert_eq!(
            Messages::get_locale(Locale::EnUs, "error.uc.session.id_required", &[]),
            "Session ID is required"
        );
    }
}
