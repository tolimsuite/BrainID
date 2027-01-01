//! Shared masking helpers for secret fields returned by read-only configuration endpoints.
//!
//! Secrets are write-only from the management API: write endpoints encrypt them at rest,
//! read endpoints return the placeholder below plus a `hasSecret` flag, and saving an empty
//! or masked value keeps the previously stored secret.

/// Placeholder returned in place of stored secrets from read endpoints.
pub const SECRET_MASK: &str = "********";

/// Returns whether an incoming secret value means "keep the stored secret".
pub fn is_unchanged_secret(value: Option<&str>) -> bool {
    value.is_none_or(|raw| {
        let trimmed = raw.trim();
        trimmed.is_empty() || trimmed == SECRET_MASK
    })
}

/// Replaces a stored secret with the mask placeholder when one exists.
///
/// Returns `(masked_value, has_secret)`.
pub fn mask_secret_field(value: Option<&str>) -> (Option<String>, bool) {
    match value.map(str::trim).filter(|raw| !raw.is_empty()) {
        Some(_) => (Some(SECRET_MASK.to_string()), true),
        None => (None, false),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn masks_present_secrets_and_keeps_absent_ones_empty() {
        assert_eq!(
            mask_secret_field(Some("ciphertext")),
            (Some(SECRET_MASK.to_string()), true)
        );
        assert_eq!(mask_secret_field(Some("   ")), (None, false));
        assert_eq!(mask_secret_field(None), (None, false));
    }

    #[test]
    fn empty_and_masked_values_mean_unchanged() {
        assert!(is_unchanged_secret(None));
        assert!(is_unchanged_secret(Some("")));
        assert!(is_unchanged_secret(Some("   ")));
        assert!(is_unchanged_secret(Some(SECRET_MASK)));
        assert!(is_unchanged_secret(Some(&format!(" {SECRET_MASK} "))));
        assert!(!is_unchanged_secret(Some("new-secret")));
    }
}
