use brainid_support::i18n::Messages;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct ValidationViolation {
    field: &'static str,
    message_key: &'static str,
}

impl ValidationViolation {
    pub const fn new(field: &'static str, message_key: &'static str) -> Self {
        Self { field, message_key }
    }

    pub const fn field(&self) -> &'static str {
        self.field
    }

    pub const fn message_key(&self) -> &'static str {
        self.message_key
    }

    pub fn message(&self) -> String {
        Messages::get0(self.message_key)
    }
}

pub(crate) fn require_present<T>(
    violations: &mut Vec<ValidationViolation>,
    field: &'static str,
    message_key: &'static str,
    value: Option<&T>,
) {
    if value.is_none() {
        violations.push(ValidationViolation::new(field, message_key));
    }
}

pub(crate) fn require_not_empty(
    violations: &mut Vec<ValidationViolation>,
    field: &'static str,
    message_key: &'static str,
    value: Option<&str>,
) {
    if value.is_none_or(str::is_empty) {
        violations.push(ValidationViolation::new(field, message_key));
    }
}

pub(crate) fn require_non_empty_slice<T>(
    violations: &mut Vec<ValidationViolation>,
    field: &'static str,
    message_key: &'static str,
    value: &[T],
) {
    if value.is_empty() {
        violations.push(ValidationViolation::new(field, message_key));
    }
}

pub(crate) fn finish(violations: Vec<ValidationViolation>) -> Result<(), Vec<ValidationViolation>> {
    if violations.is_empty() {
        Ok(())
    } else {
        Err(violations)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_support::i18n::{Locale, Messages};

    #[test]
    fn violation_resolves_its_localized_message() {
        let violation =
            ValidationViolation::new("id", "validation.communal.user_group.group_id.required");
        assert_eq!(violation.field(), "id");
        assert_eq!(
            violation.message(),
            Messages::get_locale(Locale::ZhCn, violation.message_key(), &[])
        );
        assert_eq!(violation.message(), "用户组 ID 不能为空");
    }
}
