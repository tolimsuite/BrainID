use brainid_communal::validation::ValidationViolation;
use brainid_support::exception::{BrainIdException, CONSTRAINT_VIOLATION_EXCEPTION};

pub fn constraint_violation_exception(violations: Vec<ValidationViolation>) -> BrainIdException {
    let description = violations
        .iter()
        .map(|violation| format!("{}:{}", violation.field(), violation.message()))
        .collect::<Vec<_>>()
        .join(",");
    BrainIdException::detailed(CONSTRAINT_VIOLATION_EXCEPTION, description, 400)
}

pub const MAX_URL_LENGTH: usize = 2048;

/// Validates an absolute http/https URL with a host and no embedded credentials.
pub fn is_http_url(value: &str) -> bool {
    let trimmed = value.trim();
    if trimmed.is_empty() || trimmed.chars().count() > MAX_URL_LENGTH {
        return false;
    }
    let Ok(parsed) = url::Url::parse(trimmed) else {
        return false;
    };
    let scheme_ok = matches!(parsed.scheme(), "http" | "https");
    let host_ok = parsed.host_str().is_some_and(|host| !host.is_empty());
    let no_credentials = parsed.username().is_empty() && parsed.password().is_none();
    scheme_ok && host_ok && no_credentials
}

/// Protocol URL validation. Empty values are accepted for optional fields.
pub fn is_valid_url(value: &str) -> bool {
    if value.is_empty() {
        return true;
    }
    is_http_url(value)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn accepts_absolute_http_urls_and_hibernate_empty_values() {
        assert!(is_valid_url("https://app.example.com/callback"));
        assert!(is_valid_url("http://localhost:8080/login"));
        assert!(is_valid_url(""));
    }

    #[test]
    fn rejects_relative_unknown_scheme_and_malformed_urls() {
        assert!(!is_valid_url("not-a-url"));
        assert!(!is_valid_url("/callback"));
        assert!(!is_valid_url("https://bad host/callback"));
        assert!(!is_valid_url("javascript:alert(1)"));
        assert!(!is_valid_url("data:text/html,<script>alert(1)</script>"));
        assert!(!is_valid_url("http://"));
    }

    #[test]
    fn rejects_non_http_schemes_credentials_and_oversized_urls() {
        assert!(!is_valid_url("ftp://files.example.com/a"));
        assert!(!is_valid_url("file:///etc/passwd"));
        assert!(!is_valid_url("file://files.example.com/a"));
        assert!(!is_valid_url("https://user:pass@app.example.com/callback"));
        assert!(!is_valid_url("https://user@app.example.com/callback"));
        let too_long = format!("https://app.example.com/{}", "a".repeat(MAX_URL_LENGTH));
        assert!(!is_valid_url(&too_long));
        assert!(!is_http_url("   "));
        assert!(is_http_url("  https://app.example.com/login  "));
    }

    #[test]
    fn builds_a_constraint_violation_exception() {
        let exception = constraint_violation_exception(vec![ValidationViolation::new(
            "serviceUrls",
            "validation.application.cas.service_urls.required",
        )]);
        assert_eq!(exception.error_code(), "constraint_violation_exception");
        assert_eq!(exception.http_status(), 400);
        assert_eq!(
            exception.description(),
            format!(
                "serviceUrls:{}",
                brainid_support::i18n::Messages::get0(
                    "validation.application.cas.service_urls.required"
                )
            )
        );
    }
}
