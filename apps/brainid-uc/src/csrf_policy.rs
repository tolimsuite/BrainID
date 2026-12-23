use axum::http::Method;
use brainid_core::web::is_api_path;

use crate::protocol::is_protocol_endpoint;

pub fn ignored(method: &Method, path: &str) -> bool {
    if !is_api_path(path) {
        return true;
    }
    is_protocol_endpoint(method, path)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn ignores_protocol_endpoint_matchers() {
        for (method, path) in [
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/form/app/sso",
            ),
            (
                Method::GET,
                "/apis/brainid.tolim.cn/v1/authorize/form/app/initiator",
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/jwt/app/sso",
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/jwt/app/slo",
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/cas/app/login",
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/cas/app/serviceValidate",
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/saml/app/sso",
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/saml/app/slo",
            ),
        ] {
            assert!(ignored(&method, path), "{method} {path}");
        }
    }

    #[test]
    fn protects_application_and_non_protocol_methods() {
        for (method, path) in [
            (Method::PUT, "/apis/brainid.tolim.cn/v1/account/change_info"),
            (Method::POST, "/apis/brainid.tolim.cn/v1/app/account/create"),
            (Method::POST, "/apis/brainid.tolim.cn/v1/storage/upload"),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/form/app/sso/extra",
            ),
            (
                Method::PUT,
                "/apis/brainid.tolim.cn/v1/authorize/form/app/sso",
            ),
        ] {
            assert!(!ignored(&method, path), "{method} {path}");
        }
    }

    #[test]
    fn leaves_non_api_paths_to_other_filter_chains() {
        assert!(ignored(&Method::POST, "/logout/connect/back-channel/uc"));
        assert!(ignored(&Method::POST, "/oauth2/authorization/uc"));
    }
}
