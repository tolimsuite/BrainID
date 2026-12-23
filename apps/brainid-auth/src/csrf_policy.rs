use axum::http::Method;
use brainid_communal::constant::protocol_constants::APP_CODE_VARIABLE;
use brainid_communal::constant::protocol_constants::oidc_endpoint_constants as oidc;
use brainid_core::web::is_api_path;

const IGNORED_ENDPOINTS: &[(&str, &[&str])] = &[
    (oidc::WELL_KNOWN_OPENID_CONFIGURATION, &["GET"]),
    (oidc::JWK_SET_ENDPOINT, &["GET"]),
    (oidc::OIDC_LOGOUT_ENDPOINT, &["GET", "POST"]),
    (oidc::AUTHORIZATION_ENDPOINT, &["GET", "POST"]),
    (oidc::TOKEN_ENDPOINT, &["POST"]),
    (oidc::TOKEN_INTROSPECTION_ENDPOINT, &["POST"]),
    (oidc::TOKEN_REVOCATION_ENDPOINT, &["POST"]),
    (oidc::OIDC_USER_INFO_ENDPOINT, &["GET", "POST"]),
    (oidc::DEVICE_AUTHORIZATION_ENDPOINT, &["POST"]),
    (oidc::DEVICE_VERIFICATION_ENDPOINT, &["GET", "POST"]),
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
    if !is_api_path(path) {
        return true;
    }
    IGNORED_ENDPOINTS
        .iter()
        .any(|(pattern, methods)| methods.contains(&method.as_str()) && path_matches(pattern, path))
}

#[cfg(test)]
mod tests {
    use super::*;

    const BASE: &str = "/apis/brainid.tolim.cn/v1/authorize/app-one";

    #[test]
    fn ignores_app_scoped_oidc_protocol_endpoints() {
        for (method, path) in [
            (Method::GET, format!("{BASE}/oauth2/auth")),
            (Method::POST, format!("{BASE}/oauth2/auth")),
            (Method::POST, format!("{BASE}/oauth2/token")),
            (Method::POST, format!("{BASE}/oauth2/introspect")),
            (Method::POST, format!("{BASE}/oauth2/revoke")),
            (Method::GET, format!("{BASE}/oauth2/userinfo")),
            (Method::POST, format!("{BASE}/oauth2/userinfo")),
            (Method::POST, format!("{BASE}/oauth2/device_authorization")),
            (Method::GET, format!("{BASE}/oauth2/device_verification")),
            (Method::POST, format!("{BASE}/oauth2/device_verification")),
            (
                Method::GET,
                format!("{BASE}/oidc/.well-known/openid-configuration"),
            ),
            (Method::GET, format!("{BASE}/oidc/jwks")),
            (Method::GET, format!("{BASE}/oidc/connect/logout")),
            (Method::POST, format!("{BASE}/oidc/connect/logout")),
        ] {
            assert!(ignored(&method, &path), "{method} {path}");
        }
    }

    #[test]
    fn protects_other_application_routes_and_wrong_methods() {
        for (method, path) in [
            (Method::POST, "/apis/brainid.tolim.cn/v1/logout".to_string()),
            (Method::POST, "/apis/brainid.tolim.cn/v1/login".to_string()),
            (Method::PUT, format!("{BASE}/oauth2/token")),
            (Method::POST, format!("{BASE}/oidc/connect/register")),
            (Method::POST, format!("{BASE}/oidc/unknown")),
            (Method::POST, format!("{BASE}/oauth2/auth/consent")),
            (Method::POST, format!("{BASE}/oauth2/unknown")),
        ] {
            assert!(!ignored(&method, &path), "{method} {path}");
        }
    }

    #[test]
    fn paths_outside_the_business_api_are_left_to_the_other_filter_chains() {
        assert!(ignored(&Method::POST, "/oauth2/token"));
        assert!(ignored(&Method::POST, "/connect/logout"));
    }
}
