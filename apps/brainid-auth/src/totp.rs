use brainid_support::crypto;
use chrono::{DateTime, Utc};

pub const SECRET_BYTES: usize = 20;
pub const DIGITS: u32 = 6;
pub const PERIOD_SECONDS: i64 = 30;
pub const ISSUER: &str = "BrainID";
pub const VERIFY_WINDOW: i64 = 1;

/// Generates a 20-byte Base32 secret (32 characters, no padding).
pub fn generate_secret() -> String {
    let bytes = crypto::random_bytes(SECRET_BYTES);
    data_encoding::BASE32_NOPAD.encode(&bytes)
}

/// Builds the `otpauth://` enrollment URI with SHA-256, 6 digits and 30 second period.
pub fn build_otp_auth_uri(username: &str, secret: &str) -> String {
    let label = encode_component(&format!("{ISSUER}:{username}"));
    format!(
        "otpauth://totp/{label}?secret={}&issuer={}&algorithm=SHA256&digits={DIGITS}&period={PERIOD_SECONDS}",
        encode_component(secret),
        encode_component(ISSUER),
    )
}

pub fn current_step(epoch_second: i64) -> i64 {
    epoch_second.div_euclid(PERIOD_SECONDS)
}

/// Verifies a six digit TOTP against the previous, current and next step.
pub fn verify(secret: &str, code: &str, current_step: i64) -> Option<i64> {
    if secret.trim().is_empty() || !is_six_digits(code) {
        return None;
    }
    let key = data_encoding::BASE32_NOPAD
        .decode(secret.trim().to_ascii_uppercase().as_bytes())
        .ok()?;
    let supplied = code.as_bytes();
    for offset in -VERIFY_WINDOW..=VERIFY_WINDOW {
        let step = current_step + offset;
        if step < 0 {
            continue;
        }
        let expected = generate_code(&key, step);
        if crypto::constant_time_equals(expected.as_bytes(), supplied) {
            return Some(step);
        }
    }
    None
}

pub fn verify_at(secret: &str, code: &str, now: DateTime<Utc>) -> Option<i64> {
    verify(secret, code, current_step(now.timestamp()))
}

/// Exposes the deterministic code generator for tests and enrollment verification.
pub fn generate_code_for_step(secret: &str, step: i64) -> Option<String> {
    let key = data_encoding::BASE32_NOPAD
        .decode(secret.trim().to_ascii_uppercase().as_bytes())
        .ok()?;
    Some(generate_code(&key, step))
}

fn is_six_digits(code: &str) -> bool {
    code.len() == DIGITS as usize && code.bytes().all(|byte| byte.is_ascii_digit())
}

fn generate_code(key: &[u8], step: i64) -> String {
    let counter = step.to_be_bytes();
    let digest = crypto::hmac_sha256(key, &counter).unwrap_or_default();
    if digest.len() < 20 {
        return String::new();
    }
    let offset = (digest[digest.len() - 1] & 0x0f) as usize;
    let binary = (((digest[offset] & 0x7f) as u32) << 24)
        | ((digest[offset + 1] as u32) << 16)
        | ((digest[offset + 2] as u32) << 8)
        | (digest[offset + 3] as u32);
    format!("{:06}", binary % 1_000_000)
}

fn encode_component(value: &str) -> String {
    let mut encoded = String::new();
    for byte in value.as_bytes() {
        match byte {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'.' | b'-' | b'_' | b'*' => {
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

    const RFC_SECRET: &str = "12345678901234567890123456789012";

    fn base32_secret() -> String {
        data_encoding::BASE32_NOPAD.encode(RFC_SECRET.as_bytes())
    }

    #[test]
    fn matches_rfc6238_sha256_vectors() {
        let secret = base32_secret();
        assert_eq!(
            secret,
            "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZA"
        );
        assert_eq!(verify(&secret, "119246", 59 / 30), Some(1));
        assert_eq!(
            verify(&secret, "084774", 1_111_111_109 / 30),
            Some(1_111_111_109 / 30)
        );
        assert_eq!(
            verify(&secret, "819424", 1_234_567_890 / 30),
            Some(1_234_567_890 / 30)
        );
    }

    #[test]
    fn rejects_codes_outside_the_allowed_window_and_malformed_codes() {
        let secret = base32_secret();
        assert_eq!(verify(&secret, "119246", 3), None);
        assert_eq!(verify(&secret, "11924a", 1), None);
        assert_eq!(verify(&secret, "1192467", 1), None);
        assert_eq!(verify(&secret, "", 1), None);
        assert_eq!(verify("not base32!", "119246", 1), None);
    }

    #[test]
    fn generates_base32_secrets_and_an_otpauth_uri() {
        let secret = generate_secret();
        assert_eq!(secret.len(), 32);
        assert!(
            secret
                .bytes()
                .all(|byte| matches!(byte, b'A'..=b'Z' | b'2'..=b'7'))
        );
        let uri = build_otp_auth_uri("alice", &secret);
        assert!(uri.starts_with("otpauth://totp/BrainID%3Aalice?"));
        assert!(uri.contains(&format!("secret={secret}")));
        assert!(uri.contains("issuer=BrainID"));
        assert!(uri.contains("algorithm=SHA256"));
        assert!(uri.contains("digits=6"));
        assert!(uri.contains("period=30"));
    }

    #[test]
    fn encodes_spaces_and_special_characters_like_legacy_url_encoder() {
        assert_eq!(encode_component("a b+c"), "a%20b%2Bc");
        let uri = build_otp_auth_uri("alice@example.com", "SECRET");
        assert!(uri.contains("BrainID%3Aalice%40example.com"));
    }
}
