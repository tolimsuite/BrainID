pub const STORAGE_BEAN_NAME: &str = "storage";
pub const STORAGE_SETTING_PREFIX: &str = "storage.";
pub const STORAGE_PROVIDER_KEY: &str = "storage.provider";

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn storage_setting_names_match_legacy() {
        assert_eq!(STORAGE_BEAN_NAME, "storage");
        assert_eq!(STORAGE_PROVIDER_KEY, "storage.provider");
    }
}
