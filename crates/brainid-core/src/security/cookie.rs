use std::time::Duration;

use crate::setting::has_text;

pub fn set_cookie_header(
    name: &str,
    value: &str,
    domain: Option<&str>,
    max_age: Duration,
    http_only: bool,
    same_site: &str,
) -> String {
    let mut header = format!("{name}={value}; Path=/");
    if let Some(domain) = domain.filter(|domain| has_text(domain)) {
        header.push_str("; Domain=");
        header.push_str(domain);
    }
    header.push_str(&format!("; Max-Age={}", max_age.as_secs()));
    header.push_str("; Secure");
    if http_only {
        header.push_str("; HttpOnly");
    }
    header.push_str("; SameSite=");
    header.push_str(same_site);
    header
}

pub fn has_cookie(cookie_header: &str, name: &str) -> bool {
    for part in cookie_header.split(';') {
        let Some((key, value)) = part.trim().split_once('=') else {
            continue;
        };
        if key.trim() == name && has_text(value) {
            return true;
        }
    }
    false
}

pub fn mask_login_identity(identity: &str) -> String {
    if !has_text(identity) {
        return String::new();
    }
    let value = identity.trim();
    if let Some(separator) = value.find('@') {
        let local = &value[..separator];
        let local_length = local.chars().count();
        let visible_count = if local_length <= 2 { 1 } else { 2 };
        let visible: String = local.chars().take(visible_count).collect();
        return format!("{visible}***{}", &value[separator..]);
    }
    if value.chars().all(|character| character.is_numeric()) && value.chars().count() >= 7 {
        let prefix: String = value.chars().take(3).collect();
        let suffix: String = value
            .chars()
            .rev()
            .take(4)
            .collect::<Vec<_>>()
            .into_iter()
            .rev()
            .collect();
        return format!("{prefix}****{suffix}");
    }
    let length = value.chars().count();
    if length <= 2 {
        return "***".to_string();
    }
    let first = value.chars().next().unwrap_or_default();
    let last = value.chars().last().unwrap_or_default();
    format!("{first}***{last}")
}

pub fn encode_cookie_value(value: &str) -> String {
    let mut encoded = String::new();
    for byte in value.as_bytes() {
        match byte {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'.' | b'-' | b'*' | b'_' => {
                encoded.push(*byte as char);
            }
            b' ' => encoded.push_str("%20"),
            _ => encoded.push_str(&format!("%{byte:02X}")),
        }
    }
    encoded
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn masks_login_identities() {
        assert_eq!(
            mask_login_identity("alice@example.com"),
            "al***@example.com"
        );
        assert_eq!(mask_login_identity("13800138000"), "138****8000");
        assert_eq!(mask_login_identity("parsonbyte"), "p***e");
        assert_eq!(mask_login_identity(""), "");
        assert_eq!(mask_login_identity("   "), "");
        assert_eq!(
            mask_login_identity("  alice@example.com  "),
            "al***@example.com"
        );
    }

    #[test]
    fn masks_short_email_local_parts_without_panicking() {
        assert_eq!(mask_login_identity("@example.com"), "***@example.com");
        assert_eq!(mask_login_identity("a@example.com"), "a***@example.com");
        assert_eq!(mask_login_identity("ab@example.com"), "a***@example.com");
        assert_eq!(mask_login_identity("abc@example.com"), "ab***@example.com");
    }

    #[test]
    fn masks_other_identities_by_prefix_and_suffix() {
        assert_eq!(mask_login_identity("1234567"), "123****4567");
        assert_eq!(mask_login_identity("123456"), "1***6");
        assert_eq!(mask_login_identity("ab"), "***");
        assert_eq!(mask_login_identity("abc"), "a***c");
    }

    #[test]
    fn detects_non_blank_named_cookie() {
        assert!(has_cookie(
            "a=1; Visit-Id-o8x5anc1=abc",
            "Visit-Id-o8x5anc1"
        ));
        assert!(!has_cookie(
            "a=1; Visit-Id-o8x5anc1=  ",
            "Visit-Id-o8x5anc1"
        ));
        assert!(!has_cookie("a=1", "Visit-Id-o8x5anc1"));
        assert!(!has_cookie("", "Visit-Id-o8x5anc1"));
    }

    #[test]
    fn encodes_cookie_values_like_url_encoder() {
        assert_eq!(
            encode_cookie_value("a b+c/中*~"),
            "a%20b%2Bc%2F%E4%B8%AD*%7E"
        );
        assert_eq!(encode_cookie_value("AZaz09.-*_"), "AZaz09.-*_");
    }

    #[test]
    fn builds_secure_set_cookie_header_with_configured_attributes() {
        let header = set_cookie_header(
            "Visit-Id-o8x5anc1",
            "abc",
            Some(".slainc.cn"),
            Duration::from_secs(15_552_000),
            true,
            "Lax",
        );
        assert_eq!(
            header,
            "Visit-Id-o8x5anc1=abc; Path=/; Domain=.slainc.cn; Max-Age=15552000; Secure; HttpOnly; SameSite=Lax"
        );
        let host_only = set_cookie_header("a", "b", None, Duration::from_secs(0), false, "Strict");
        assert_eq!(host_only, "a=b; Path=/; Max-Age=0; Secure; SameSite=Strict");
        let blank_domain =
            set_cookie_header("a", "b", Some(" "), Duration::from_secs(1), true, "Lax");
        assert!(!blank_domain.contains("Domain="));
    }
}
