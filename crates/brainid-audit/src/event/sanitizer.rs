use std::sync::OnceLock;

use regex::{Captures, Regex};
use serde_json::{Map, Value};

pub const REDACTED: &str = "[REDACTED]";

const SENSITIVE_KEY_PARTS: &[&str] = &[
    "password",
    "passwd",
    "otp",
    "code",
    "token",
    "secret",
    "credential",
    "authorization",
    "cookie",
    "session",
];

pub struct AuditDataSanitizer;

impl AuditDataSanitizer {
    pub fn sanitize_parameters(parameters: &Map<String, Value>) -> Map<String, Value> {
        if parameters.is_empty() {
            return Map::new();
        }
        parameters
            .iter()
            .map(|(key, value)| (key.clone(), sanitize_value(Some(key), value)))
            .collect()
    }

    pub fn sanitize_text(text: &str) -> String {
        if text.trim().is_empty() {
            return text.to_string();
        }
        if may_be_json_container(text)
            && let Ok(decoded) = serde_json::from_str::<Value>(text)
            && !decoded.is_null()
            && !decoded.is_string()
        {
            return sanitize_value(None, &decoded).to_string();
        }
        sanitize_plain_text(text)
    }
}

/// Only JSON objects/arrays can contain sensitive keys; everything else skips the
/// JSON parse attempt and goes straight to the plain-text patterns.
fn may_be_json_container(text: &str) -> bool {
    let trimmed = text.trim_start();
    trimmed.starts_with('{') || trimmed.starts_with('[')
}

fn sanitize_value(key: Option<&str>, value: &Value) -> Value {
    if key.is_some_and(is_sensitive_key) {
        return Value::String(REDACTED.to_string());
    }
    match value {
        Value::String(text) => Value::String(AuditDataSanitizer::sanitize_text(text)),
        Value::Object(map) => {
            let sanitized = map
                .iter()
                .map(|(nested_key, nested_value)| {
                    (
                        nested_key.clone(),
                        sanitize_value(Some(nested_key), nested_value),
                    )
                })
                .collect();
            Value::Object(sanitized)
        }
        Value::Array(items) => Value::Array(
            items
                .iter()
                .map(|item| sanitize_value(None, item))
                .collect(),
        ),
        other => other.clone(),
    }
}

fn sanitize_plain_text(text: &str) -> String {
    // Every built-in pattern requires one of the sensitive key parts; skipping
    // the three regex passes when none is present avoids work on plain values.
    let lowercased = text.to_ascii_lowercase();
    if !SENSITIVE_KEY_PARTS
        .iter()
        .any(|part| lowercased.contains(part))
    {
        return text.to_string();
    }
    let json_sanitized = json_field_pattern()
        .replace_all(text, |captures: &Captures| {
            format!("{}\"{REDACTED}\"", &captures[1])
        })
        .into_owned();
    let assignment_sanitized = assignment_pattern()
        .replace_all(&json_sanitized, |captures: &Captures| {
            format!("{}{}\"{REDACTED}\"", &captures[1], &captures[2])
        })
        .into_owned();
    colon_pattern()
        .replace_all(&assignment_sanitized, |captures: &Captures| {
            format!("{}: {REDACTED}", &captures[1])
        })
        .into_owned()
}

fn is_sensitive_key(key: &str) -> bool {
    if key.trim().is_empty() {
        return false;
    }
    let normalized: String = key
        .to_lowercase()
        .chars()
        .filter(|character| character.is_ascii_alphanumeric())
        .collect();
    SENSITIVE_KEY_PARTS
        .iter()
        .any(|part| normalized.contains(part))
}

fn json_field_pattern() -> &'static Regex {
    static PATTERN: OnceLock<Regex> = OnceLock::new();
    PATTERN.get_or_init(|| {
        Regex::new(
            r#"(?i)("[^"]*(?:password|passwd|otp|code|token|secret|credential|authorization|cookie|session)[^"]*"\s*:\s*)("(?:\\.|[^"\\])*"|\{(?:[^{}]|\{[^{}]*\})*\}|\[[^\]]*\]|[^,}\]]+)"#,
        )
        .expect("audit JSON field sanitizer pattern is valid")
    })
}

fn assignment_pattern() -> &'static Regex {
    static PATTERN: OnceLock<Regex> = OnceLock::new();
    PATTERN.get_or_init(|| {
        Regex::new(
            r#"(?i)\b([A-Za-z0-9_.-]*(?:password|passwd|otp|code|token|secret|credential|authorization|cookie|session)[A-Za-z0-9_.-]*)(\s*=\s*)("(?:\\.|[^"\\])*"|'[^']*'|[^\s,&;]+)"#,
        )
        .expect("audit assignment sanitizer pattern is valid")
    })
}

fn colon_pattern() -> &'static Regex {
    static PATTERN: OnceLock<Regex> = OnceLock::new();
    PATTERN.get_or_init(|| {
        Regex::new(
            r#"(?i)\b([A-Za-z0-9_.-]*(?:password|passwd|otp|code|token|secret|credential|authorization|cookie|session)[A-Za-z0-9_.-]*)\s*:\s*("[^"]*"|'[^']*'|[^\r\n,;]+)"#,
        )
        .expect("audit colon sanitizer pattern is valid")
    })
}

#[cfg(test)]
mod tests {
    use serde_json::json;

    use super::{AuditDataSanitizer, REDACTED};

    #[test]
    fn redacts_sensitive_fields_recursively() {
        let parameters = json!({
            "password": "plain-password",
            "nested": {
                "otp": "123456",
                "token": "access-token",
                "profile": {"fullName": "Alice"}
            },
            "values": [{"sessionId": "session-1", "account": "alice"}]
        });
        let sanitized = AuditDataSanitizer::sanitize_parameters(
            parameters.as_object().expect("parameters are an object"),
        );
        let text = serde_json::Value::Object(sanitized).to_string();
        assert!(!text.contains("plain-password"));
        assert!(!text.contains("123456"));
        assert!(!text.contains("access-token"));
        assert!(!text.contains("session-1"));
        assert!(text.contains(REDACTED));
        assert!(text.contains("Alice"));
        assert!(text.contains("alice"));
    }

    #[test]
    fn redacts_sensitive_fields_embedded_in_text() {
        let text = concat!(
            "{\"password\":\"plain-password\",\"nested\":{\"verifyCode\":\"654321\"},",
            "\"authorization\":\"Bearer token-value\",\"account\":\"alice\"}"
        );
        let sanitized = AuditDataSanitizer::sanitize_text(text);
        assert!(!sanitized.contains("plain-password"));
        assert!(!sanitized.contains("654321"));
        assert!(!sanitized.contains("token-value"));
        assert!(sanitized.contains(REDACTED));
        assert!(sanitized.contains("alice"));
    }

    #[test]
    fn redacts_assignment_and_header_forms() {
        let text = "password=plain-password\notp: 123456\nAuthorization: Bearer secret-token\naccount=alice";
        let sanitized = AuditDataSanitizer::sanitize_text(text);
        assert!(!sanitized.contains("plain-password"));
        assert!(!sanitized.contains("123456"));
        assert!(!sanitized.contains("secret-token"));
        assert!(sanitized.contains(REDACTED));
        assert!(sanitized.contains("account=alice"));
    }

    #[test]
    fn sanitizes_nested_json_strings_without_misclassifying_plain_values() {
        let nested =
            "{\"payload\":\"{\\\"token\\\":\\\"secret-token\\\",\\\"name\\\":\\\"Alice\\\"}\"}";
        let sanitized = AuditDataSanitizer::sanitize_text(nested);
        assert!(!sanitized.contains("secret-token"));
        assert!(sanitized.contains("Alice"));
        assert_eq!(
            AuditDataSanitizer::sanitize_text("\"quoted password=secret\""),
            "\"quoted password=\"[REDACTED]\""
        );
        assert_eq!(AuditDataSanitizer::sanitize_text("42"), "42");
        assert_eq!(AuditDataSanitizer::sanitize_text("true"), "true");
        assert_eq!(AuditDataSanitizer::sanitize_text("{not json"), "{not json");
    }

    #[test]
    fn keeps_blank_and_non_sensitive_text_unchanged() {
        assert_eq!(AuditDataSanitizer::sanitize_text("  "), "  ");
        assert_eq!(
            AuditDataSanitizer::sanitize_text("account=alice"),
            "account=alice"
        );
        assert_eq!(
            AuditDataSanitizer::sanitize_text("{\"fullName\":\"Alice\"}"),
            "{\"fullName\":\"Alice\"}"
        );
        assert!(AuditDataSanitizer::sanitize_parameters(&serde_json::Map::new()).is_empty());
    }
}
