use std::sync::OnceLock;

use regex::Regex;

fn email_pattern() -> &'static Regex {
    static PATTERN: OnceLock<Regex> = OnceLock::new();
    PATTERN.get_or_init(|| {
        Regex::new(
            r"^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$",
        )
        .unwrap()
    })
}

pub fn is_email_validate(email: &str) -> bool {
    email_pattern().is_match(email)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn validates_email_shapes() {
        assert!(is_email_validate("alice@example.com"));
        assert!(is_email_validate("a.b+c@sub.example.co.uk"));
        assert!(!is_email_validate("alice"));
        assert!(!is_email_validate("alice@example"));
        assert!(!is_email_validate("alice@-example.com"));
        assert!(!is_email_validate(" alice@example.com"));
    }
}
