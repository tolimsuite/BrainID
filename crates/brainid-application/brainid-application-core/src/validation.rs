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

pub fn is_valid_url(value: &str) -> bool {
    if value.is_empty() {
        return true;
    }
    match url::Url::parse(value) {
        Ok(parsed) => {
            matches!(parsed.scheme(), "http" | "https" | "ftp" | "file") && parsed.host().is_some()
                || parsed.scheme() == "file"
        }
        Err(_) => false,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn accepts_absolute_urls_and_hibernate_empty_values() {
        assert!(is_valid_url("https://app.example.com/callback"));
        assert!(is_valid_url("http://localhost:8080/login"));
        assert!(is_valid_url("ftp://files.example.com/a"));
        assert!(is_valid_url(""));
    }

    #[test]
    fn rejects_relative_unknown_scheme_and_malformed_urls() {
        assert!(!is_valid_url("not-a-url"));
        assert!(!is_valid_url("/callback"));
        assert!(!is_valid_url("https://bad host/callback"));
        assert!(!is_valid_url("javascript:alert(1)"));
        assert!(!is_valid_url("http://"));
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
