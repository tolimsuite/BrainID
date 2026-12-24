use axum::http::{HeaderMap, Method, header};
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_core::web::{self, is_api_path};
use rand::RngCore;

use crate::protocol::{ProtocolEndpointKind, protocol_endpoint_kind};

pub fn ignored(method: &Method, path: &str) -> bool {
    if !is_api_path(path) {
        return true;
    }
    if matches!(method.as_str(), "GET" | "HEAD" | "TRACE" | "OPTIONS") {
        return true;
    }
    let Some(kind) = protocol_endpoint_kind(method, path) else {
        return false;
    };
    match kind {
        ProtocolEndpointKind::Saml => path.ends_with("/slo"),
        ProtocolEndpointKind::Cas => !path.ends_with("/login") && !path.ends_with("/logout"),
        ProtocolEndpointKind::Form => false,
        ProtocolEndpointKind::Jwt => false,
    }
}

pub fn protocol_sso_post_kind(method: &Method, path: &str) -> Option<ProtocolEndpointKind> {
    if *method != Method::POST {
        return None;
    }
    let kind = protocol_endpoint_kind(method, path)?;
    match kind {
        ProtocolEndpointKind::Form => Some(kind),
        ProtocolEndpointKind::Jwt if !path.ends_with("/slo") => Some(kind),
        ProtocolEndpointKind::Saml if path.ends_with("/sso") => Some(kind),
        ProtocolEndpointKind::Cas if path.ends_with("/login") => Some(kind),
        _ => None,
    }
}

pub fn csrf_token_from_headers(headers: &HeaderMap) -> Option<String> {
    let cookie = headers.get(header::COOKIE)?.to_str().ok()?;
    web::cookie_value(cookie, web::CSRF_COOKIE_NAME).filter(|value| !value.is_empty())
}

pub fn encode_form_token(token: &str) -> String {
    let mut random = vec![0u8; token.len()];
    rand::rng().fill_bytes(&mut random);
    let masked: Vec<u8> = random
        .iter()
        .zip(token.as_bytes())
        .map(|(left, right)| left ^ right)
        .collect();
    let mut combined = random;
    combined.extend(masked);
    URL_SAFE_NO_PAD.encode(combined)
}

pub fn csrf_cookie_header(token: &str) -> String {
    format!(
        "{}={}; Path=/; Secure; SameSite=Lax",
        web::CSRF_COOKIE_NAME,
        token
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn ignores_protocol_posts_protected_by_signatures_or_protocol_tokens() {
        for (method, path) in [
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/cas/app/serviceValidate",
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/cas/app/proxyValidate",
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
    fn protocol_sso_posts_require_session_aware_csrf_policy() {
        for (method, path, expected_kind) in [
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/form/app/sso",
                ProtocolEndpointKind::Form,
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/form/app/initiator",
                ProtocolEndpointKind::Form,
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/jwt/app/sso",
                ProtocolEndpointKind::Jwt,
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/jwt/app/initiator",
                ProtocolEndpointKind::Jwt,
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/cas/app/login",
                ProtocolEndpointKind::Cas,
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/saml/app/sso",
                ProtocolEndpointKind::Saml,
            ),
        ] {
            assert!(!ignored(&method, path), "{method} {path}");
            assert_eq!(
                protocol_sso_post_kind(&method, path),
                Some(expected_kind),
                "{method} {path}"
            );
        }
        assert_eq!(
            protocol_sso_post_kind(
                &Method::GET,
                "/apis/brainid.tolim.cn/v1/authorize/saml/app/sso"
            ),
            None
        );
        assert_eq!(
            protocol_sso_post_kind(
                &Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/saml/app/slo"
            ),
            None
        );
        assert_eq!(
            protocol_sso_post_kind(
                &Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/cas/app/serviceValidate"
            ),
            None
        );
    }

    #[test]
    fn protects_cookie_side_effect_protocol_posts() {
        for (method, path) in [
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/jwt/app/slo",
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/cas/app/logout",
            ),
            (
                Method::POST,
                "/apis/brainid.tolim.cn/v1/authorize/saml/app/slo/init",
            ),
        ] {
            assert!(!ignored(&method, path), "{method} {path}");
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

    #[test]
    fn form_token_round_trips_the_cookie_value() {
        let token = "unit-token";
        let encoded = encode_form_token(token);
        let bytes = URL_SAFE_NO_PAD.decode(encoded).unwrap();
        let (random, masked) = bytes.split_at(token.len());
        let decoded: Vec<u8> = random
            .iter()
            .zip(masked)
            .map(|(left, right)| left ^ right)
            .collect();
        assert_eq!(decoded, token.as_bytes());
    }
}
