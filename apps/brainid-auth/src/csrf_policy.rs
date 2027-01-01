use axum::http::Method;
use brainid_communal::constant::protocol_constants::APP_CODE_VARIABLE;
use brainid_communal::constant::protocol_constants::oidc_endpoint_constants as oidc;
use brainid_core::web::is_api_path;

const IGNORED_ENDPOINTS: &[(&str, &[&str])] = &[
    (
        brainid_communal::constant::protocol_constants::CONNECT_LOGIN_PATH,
        &["GET", "POST"],
    ),
    (oidc::WELL_KNOWN_OPENID_CONFIGURATION, &["GET"]),
    (oidc::JWK_SET_ENDPOINT, &["GET"]),
    (oidc::AUTHORIZATION_ENDPOINT, &["GET", "POST"]),
    (oidc::TOKEN_ENDPOINT, &["POST"]),
    (oidc::TOKEN_INTROSPECTION_ENDPOINT, &["POST"]),
    (oidc::TOKEN_REVOCATION_ENDPOINT, &["POST"]),
    (oidc::OIDC_USER_INFO_ENDPOINT, &["GET", "POST"]),
    (oidc::DEVICE_AUTHORIZATION_ENDPOINT, &["POST"]),
    (oidc::DEVICE_VERIFICATION_ENDPOINT, &["GET"]),
];

fn path_matches(pattern: &str, path: &str) -> bool {
    let pattern_segments = pattern.split('/').collect::<Vec<_>>();
    let path_segments = path.split('/').collect::<Vec<_>>();
    pattern_segments.len() == path_segments.len()
        && pattern_segments
            .iter()
            .zip(path_segments.iter())
            .all(|(expected, actual)| *expected == APP_CODE_VARIABLE || expected == actual)
}

pub fn ignored(method: &Method, path: &str) -> bool {
    if !is_api_path(path) && !path.starts_with("/connect/") && path != "/connect" {
        return true;
    }
    IGNORED_ENDPOINTS
        .iter()
        .any(|(pattern, methods)| methods.contains(&method.as_str()) && path_matches(pattern, path))
}

#[cfg(test)]
mod tests {
    use super::*;

    const BASE: &str = "/connect/app-one";

    #[test]
    fn ignores_app_scoped_oidc_protocol_endpoints() {
        for (method, path) in [
            (Method::GET, format!("{BASE}/authorize")),
            (Method::POST, format!("{BASE}/authorize")),
            (Method::POST, format!("{BASE}/token")),
            (Method::POST, format!("{BASE}/introspect")),
            (Method::POST, format!("{BASE}/revoke")),
            (Method::GET, format!("{BASE}/userinfo")),
            (Method::POST, format!("{BASE}/userinfo")),
            (Method::POST, format!("{BASE}/device_authorization")),
            (Method::GET, format!("{BASE}/device_verification")),
            (
                Method::GET,
                format!("{BASE}/.well-known/openid-configuration"),
            ),
            (Method::GET, format!("{BASE}/jwks")),
        ] {
            assert!(ignored(&method, &path), "{method} {path}");
        }
    }

    #[test]
    fn logout_endpoint_is_not_csrf_exempt_for_get_or_post() {
        assert!(!ignored(&Method::GET, "/connect/logout"));
        assert!(!ignored(&Method::POST, "/connect/logout"));
    }

    #[test]
    fn protects_other_application_routes_and_wrong_methods() {
        for (method, path) in [
            (Method::POST, "/apis/brainid.tolim.cn/v1/login".to_string()),
            (Method::PUT, format!("{BASE}/token")),
            (Method::POST, format!("{BASE}/register")),
            (Method::POST, format!("{BASE}/unknown")),
            (Method::POST, format!("{BASE}/authorize/consent")),
            (Method::POST, format!("{BASE}/device_verification")),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/approve".to_string(),
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/deny".to_string(),
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/switch-account".to_string(),
            ),
        ] {
            assert!(!ignored(&method, &path), "{method} {path}");
        }
    }

    #[test]
    fn paths_outside_the_business_api_are_left_to_the_other_filter_chains() {
        assert!(ignored(&Method::POST, "/oauth2/token"));
        assert!(!ignored(&Method::POST, "/connect/logout"));
    }
}
