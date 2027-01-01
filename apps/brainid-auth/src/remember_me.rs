use std::time::Duration;

use base64::Engine;
use brainid_core::security::cookie::set_cookie_header;
use brainid_support::constant::REMEMBER_ME_COOKIE_NAME;
use brainid_support::crypto;

pub const TWO_WEEKS_SECONDS: i64 = 1_209_600;
pub const DEFAULT_REMEMBER_ME_VALIDITY_SECONDS: i64 = 604_800;
pub const REMEMBER_ME_PARAMETER: &str = "remember-me";

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum RememberMeTokenError {
    Malformed,
    InvalidExpiry,
    Expired,
    UnknownAlgorithm,
    InvalidSignature,
    MissingKey,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RememberMeToken {
    pub username: String,
    pub expiry_millis: i64,
    pub algorithm: String,
}

fn form_encode(value: &str) -> String {
    let mut encoded = String::with_capacity(value.len());
    for byte in value.as_bytes() {
        match byte {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'.' | b'-' | b'*' | b'_' => {
                encoded.push(*byte as char);
            }
            b' ' => encoded.push('+'),
            _ => encoded.push_str(&format!("%{byte:02X}")),
        }
    }
    encoded
}

fn form_decode(value: &str) -> String {
    let plus_decoded = value.replace('+', " ");
    urlencoding::decode(&plus_decoded)
        .map(|decoded| decoded.into_owned())
        .unwrap_or(plus_decoded)
}

fn hmac_signature(expiry_millis: i64, username: &str, password: &str, key: &str) -> String {
    let payload = format!("{username}:{expiry_millis}:{password}");
    crypto::hmac_sha256(key.as_bytes(), payload.as_bytes())
        .map(|digest| crypto::encode_hex(&digest))
        .unwrap_or_default()
}

fn expected_signature(
    algorithm: &str,
    expiry_millis: i64,
    username: &str,
    password: &str,
    key: &str,
) -> Option<String> {
    match algorithm {
        "SHA256" if !key.trim().is_empty() => {
            Some(hmac_signature(expiry_millis, username, password, key))
        }
        _ => None,
    }
}

pub fn create_token_value(
    username: &str,
    password: &str,
    key: &str,
    now_millis: i64,
    validity_seconds: i64,
) -> (String, i64, i64) {
    let effective_lifetime = if validity_seconds < 0 {
        TWO_WEEKS_SECONDS
    } else {
        validity_seconds
    };
    let expiry_millis = now_millis + 1_000 * effective_lifetime;
    let signature = hmac_signature(expiry_millis, username, password, key);
    let joined = format!(
        "{}:{}:{}:{}",
        form_encode(username),
        form_encode(&expiry_millis.to_string()),
        form_encode("SHA256"),
        form_encode(&signature)
    );
    let encoded = base64::engine::general_purpose::STANDARD.encode(joined.as_bytes());
    let value = encoded.trim_end_matches('=').to_string();
    (value, expiry_millis, validity_seconds)
}

pub fn create_token_cookie_value(
    username: &str,
    password: &str,
    key: &str,
    now_millis: i64,
    validity_seconds: i64,
) -> (String, i64) {
    let (value, _, token_lifetime) =
        create_token_value(username, password, key, now_millis, validity_seconds);
    (value, token_lifetime)
}

pub fn unverified_username_from_cookie(cookie_value: &str) -> Option<String> {
    let tokens = decode_cookie_tokens(cookie_value).ok()?;
    if tokens.len() == 3 || tokens.len() == 4 {
        Some(tokens[0].clone())
    } else {
        None
    }
}

fn decode_cookie_tokens(cookie_value: &str) -> Result<Vec<String>, RememberMeTokenError> {
    let mut padded = cookie_value.to_string();
    let remainder = padded.len() % 4;
    if remainder != 0 {
        for _ in 0..(4 - remainder) {
            padded.push('=');
        }
    }
    let decoded = base64::engine::general_purpose::STANDARD
        .decode(padded.as_bytes())
        .map_err(|_| RememberMeTokenError::Malformed)?;
    let text = String::from_utf8(decoded).map_err(|_| RememberMeTokenError::Malformed)?;
    Ok(text.split(':').map(form_decode).collect())
}

pub fn verify_cookie_value(
    cookie_value: &str,
    password: &str,
    key: &str,
    now_millis: i64,
) -> Result<RememberMeToken, RememberMeTokenError> {
    if cookie_value.is_empty() {
        return Err(RememberMeTokenError::Malformed);
    }
    if key.trim().is_empty() {
        return Err(RememberMeTokenError::MissingKey);
    }
    let tokens = decode_cookie_tokens(cookie_value)?;
    if tokens.len() != 3 && tokens.len() != 4 {
        return Err(RememberMeTokenError::Malformed);
    }
    let username = tokens[0].clone();
    let expiry_millis = tokens[1]
        .parse::<i64>()
        .map_err(|_| RememberMeTokenError::InvalidExpiry)?;
    if expiry_millis < now_millis {
        return Err(RememberMeTokenError::Expired);
    }
    let (algorithm, actual_signature) = if tokens.len() == 4 {
        (tokens[2].clone(), tokens[3].clone())
    } else {
        ("SHA256".to_string(), tokens[2].clone())
    };
    let expected = expected_signature(&algorithm, expiry_millis, &username, password, key)
        .ok_or(RememberMeTokenError::UnknownAlgorithm)?;
    if !crypto::constant_time_equals(expected.as_bytes(), actual_signature.as_bytes()) {
        return Err(RememberMeTokenError::InvalidSignature);
    }
    Ok(RememberMeToken {
        username,
        expiry_millis,
        algorithm,
    })
}

pub fn remember_me_cookie_header(
    value: &str,
    cookie_domain: Option<&str>,
    max_age_seconds: i64,
) -> String {
    if max_age_seconds < 0 {
        let mut header = format!("{REMEMBER_ME_COOKIE_NAME}={value}; Path=/");
        if let Some(domain) = cookie_domain.filter(|domain| !domain.trim().is_empty()) {
            header.push_str("; Domain=");
            header.push_str(domain);
        }
        header.push_str("; Secure; HttpOnly; SameSite=Lax");
        return header;
    }
    set_cookie_header(
        REMEMBER_ME_COOKIE_NAME,
        value,
        cookie_domain,
        Duration::from_secs(max_age_seconds as u64),
        true,
        "Lax",
    )
}

pub fn clear_remember_me_cookie_header(cookie_domain: Option<&str>) -> String {
    set_cookie_header(
        REMEMBER_ME_COOKIE_NAME,
        "",
        cookie_domain,
        Duration::ZERO,
        true,
        "Lax",
    )
}

pub fn issue_remember_me_cookie(
    session_id: &str,
    validity_seconds: i64,
    cookie_domain: Option<&str>,
) -> Option<String> {
    if session_id.trim().is_empty() {
        return None;
    }
    let (effective_lifetime, cookie_max_age) = if validity_seconds < 0 {
        (TWO_WEEKS_SECONDS, -1)
    } else {
        (validity_seconds, validity_seconds)
    };
    if effective_lifetime <= 0 {
        return None;
    }
    Some(remember_me_cookie_header(
        session_id,
        cookie_domain,
        cookie_max_age,
    ))
}

#[cfg(test)]
mod tests {
    use super::*;

    const KEY: &str = "remember-me-key";
    const PASSWORD: &str = "$argon2id$hash";

    #[test]
    fn creates_hmac_sha256_token_and_rejects_tampering_expiry_and_unknown_algorithms() {
        let (value, expiry, _) =
            create_token_value("alice@example.com", PASSWORD, KEY, 1_000_000, 3600);
        assert_eq!(expiry, 1_000_000 + 3_600_000);
        assert!(!value.contains('='));
        let mut padded = value.clone();
        while padded.len() % 4 != 0 {
            padded.push('=');
        }
        let decoded = String::from_utf8(
            base64::engine::general_purpose::STANDARD
                .decode(padded.as_bytes())
                .unwrap(),
        )
        .unwrap();
        let tokens = decoded.split(':').collect::<Vec<_>>();
        assert_eq!(tokens.len(), 4);
        assert_eq!(tokens[0], "alice%40example.com");
        assert_eq!(tokens[1], expiry.to_string());
        assert_eq!(tokens[2], "SHA256");
        assert_eq!(
            tokens[3],
            hmac_signature(expiry, "alice@example.com", PASSWORD, KEY)
        );
        let token = verify_cookie_value(&value, PASSWORD, KEY, 1_001).unwrap();
        assert_eq!(token.username, "alice@example.com");
        assert_eq!(token.algorithm, "SHA256");
        assert_eq!(
            verify_cookie_value(&value, "other", KEY, 1_001),
            Err(RememberMeTokenError::InvalidSignature)
        );
        assert_eq!(
            verify_cookie_value(&value, PASSWORD, KEY, 1_000_000 + 3_600_001),
            Err(RememberMeTokenError::Expired)
        );
        let legacy_suffix =
            crypto::sha256_hex(format!("alice@example.com:{expiry}:{PASSWORD}:{KEY}"));
        let cookie = base64::engine::general_purpose::STANDARD
            .encode(format!("alice:{expiry}:SHA256:{legacy_suffix}"))
            .trim_end_matches('=')
            .to_string();
        assert_eq!(
            verify_cookie_value(&cookie, PASSWORD, KEY, 1_001),
            Err(RememberMeTokenError::InvalidSignature)
        );
        let expiry = 5_000 + 60_000;
        let joined = format!(
            "alice:{expiry}:BOGUS:{}",
            hmac_signature(expiry, "alice", PASSWORD, KEY)
        );
        let bad = base64::engine::general_purpose::STANDARD
            .encode(joined.as_bytes())
            .trim_end_matches('=')
            .to_string();
        assert_eq!(
            verify_cookie_value(&bad, PASSWORD, KEY, 5_001),
            Err(RememberMeTokenError::UnknownAlgorithm)
        );
    }

    #[test]
    fn accepts_three_token_hmac_cookies_and_rejects_md5_or_missing_keys() {
        let expiry = 5_000 + 60_000;
        let signature = hmac_signature(expiry, "bob", PASSWORD, KEY);
        let joined = format!("bob:{expiry}:{signature}");
        let value = base64::engine::general_purpose::STANDARD
            .encode(joined.as_bytes())
            .trim_end_matches('=')
            .to_string();
        let token = verify_cookie_value(&value, PASSWORD, KEY, 5_001).unwrap();
        assert_eq!(token.username, "bob");
        assert_eq!(token.algorithm, "SHA256");
        assert_eq!(
            verify_cookie_value(&value, PASSWORD, "", 5_001),
            Err(RememberMeTokenError::MissingKey)
        );

        let md5 = crypto::md5_hex(format!("bob:{expiry}:{PASSWORD}:{KEY}").as_bytes());
        let joined = format!("bob:{expiry}:MD5:{md5}");
        let value = base64::engine::general_purpose::STANDARD
            .encode(joined.as_bytes())
            .trim_end_matches('=')
            .to_string();
        assert_eq!(
            verify_cookie_value(&value, PASSWORD, KEY, 5_001),
            Err(RememberMeTokenError::UnknownAlgorithm)
        );
    }

    #[test]
    fn extracts_the_unverified_username_for_account_lookup_only() {
        let (value, _) = create_token_cookie_value("alice@example.com", PASSWORD, KEY, 1_000, 60);
        assert_eq!(
            unverified_username_from_cookie(&value).as_deref(),
            Some("alice@example.com")
        );
        assert_eq!(unverified_username_from_cookie("not-base64!!"), None);
    }

    #[test]
    fn handles_special_characters_with_url_encoded_tokens() {
        let (value, _) = create_token_cookie_value("a b+c", PASSWORD, KEY, 1_000, 60);
        let token = verify_cookie_value(&value, PASSWORD, KEY, 1_001).unwrap();
        assert_eq!(token.username, "a b+c");
    }

    #[test]
    fn builds_secure_cookie_headers_with_domain_and_clears_on_logout() {
        let header = remember_me_cookie_header("value", Some(".slainc.cn"), 604800);
        assert_eq!(
            header,
            "__Secure-Remember-Me-3y3nu4gd=value; Path=/; Domain=.slainc.cn; Max-Age=604800; Secure; HttpOnly; SameSite=Lax"
        );
        let host_only = remember_me_cookie_header("value", None, 10);
        assert_eq!(
            host_only,
            "__Secure-Remember-Me-3y3nu4gd=value; Path=/; Max-Age=10; Secure; HttpOnly; SameSite=Lax"
        );
        let cleared = clear_remember_me_cookie_header(Some(".slainc.cn"));
        assert_eq!(
            cleared,
            "__Secure-Remember-Me-3y3nu4gd=; Path=/; Domain=.slainc.cn; Max-Age=0; Secure; HttpOnly; SameSite=Lax"
        );
    }

    #[test]
    fn issues_a_persistent_cookie_with_the_bd_token_session_id() {
        let header = issue_remember_me_cookie("session-abc", 604800, Some(".slainc.cn")).unwrap();
        assert_eq!(
            header,
            "__Secure-Remember-Me-3y3nu4gd=session-abc; Path=/; Domain=.slainc.cn; Max-Age=604800; Secure; HttpOnly; SameSite=Lax"
        );
        assert!(issue_remember_me_cookie("  ", 60, None).is_none());
        assert!(issue_remember_me_cookie("session", 0, None).is_none());
        assert!(
            !issue_remember_me_cookie("session", -1, None)
                .unwrap()
                .contains("Max-Age")
        );
    }

    #[test]
    fn negative_validity_uses_two_week_expiry_and_session_cookie() {
        let (value, expiry, _) = create_token_value("alice", PASSWORD, KEY, 1_000, -1);
        assert_eq!(expiry, 1_000 + TWO_WEEKS_SECONDS * 1_000);
        let (_, max_age) = create_token_cookie_value("alice", PASSWORD, KEY, 1_000, -1);
        assert_eq!(max_age, -1);
        let header = remember_me_cookie_header(&value, None, max_age);
        assert!(!header.contains("Max-Age"));
    }
}
