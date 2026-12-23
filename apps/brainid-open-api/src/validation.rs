use brainid_communal::validation::ValidationViolation;

pub fn require_present<T>(
    violations: &mut Vec<ValidationViolation>,
    field: &'static str,
    message_key: &'static str,
    value: Option<&T>,
) {
    if value.is_none() {
        violations.push(ValidationViolation::new(field, message_key));
    }
}

pub fn require_not_blank(
    violations: &mut Vec<ValidationViolation>,
    field: &'static str,
    message_key: &'static str,
    value: Option<&str>,
) {
    if value.is_none_or(|text| text.trim().is_empty()) {
        violations.push(ValidationViolation::new(field, message_key));
    }
}

pub fn require_not_empty(
    violations: &mut Vec<ValidationViolation>,
    field: &'static str,
    message_key: &'static str,
    value: Option<&str>,
) {
    if value.is_none_or(str::is_empty) {
        violations.push(ValidationViolation::new(field, message_key));
    }
}

pub fn finish(violations: Vec<ValidationViolation>) -> Result<(), Vec<ValidationViolation>> {
    if violations.is_empty() {
        Ok(())
    } else {
        Err(violations)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn blank_helpers_match_jakarta_validation_semantics() {
        let mut violations = Vec::new();
        require_not_blank(
            &mut violations,
            "name",
            "validation.open_api.full_name.required",
            Some("  "),
        );
        assert_eq!(violations.len(), 1);
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "parentId",
            "validation.open_api.parent_id.required",
            Some(" "),
        );
        assert!(violations.is_empty());
        let mut violations = Vec::new();
        require_present(
            &mut violations,
            "appId",
            "validation.open_api.application_id.required",
            None::<&String>,
        );
        assert_eq!(violations.len(), 1);
    }
}
