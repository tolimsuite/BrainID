use axum::http::{HeaderMap, Method, header};
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_core::web::{self, is_api_path};
use rand::RngCore;

pub fn ignored(method: &Method, path: &str) -> bool {
    if !is_api_path(path) {
        return true;
    }
    matches!(method.as_str(), "GET" | "HEAD" | "TRACE" | "OPTIONS")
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
    fn protects_unsafe_api_requests() {
        for (method, path) in [
            (Method::PUT, "/apis/brainid.tolim.cn/v1/account/change_info"),
            (Method::POST, "/apis/brainid.tolim.cn/v1/app/account/create"),
            (Method::POST, "/apis/brainid.tolim.cn/v1/storage/upload"),
        ] {
            assert!(!ignored(&method, path), "{method} {path}");
        }
    }

    #[test]
    fn skips_safe_methods_and_non_api_paths() {
        assert!(ignored(&Method::POST, "/logout/connect/back-channel/uc"));
        assert!(ignored(&Method::POST, "/oauth2/authorization/uc"));
        assert!(ignored(
            &Method::GET,
            "/apis/brainid.tolim.cn/v1/account/change_info"
        ));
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
