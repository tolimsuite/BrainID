use brainid_support::crypto::md5_hex;

pub fn get_source_bean_name(id: &str) -> String {
    format!("identitySourceBean_{}", md5_hex(id.as_bytes()))
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_support::crypto::md5_hex;

    #[test]
    fn builds_stable_bean_name_from_id() {
        let bean_name = get_source_bean_name("source-id");
        assert!(bean_name.starts_with("identitySourceBean_"));
        assert_eq!(bean_name, get_source_bean_name("source-id"));
        assert_ne!(bean_name, get_source_bean_name("other-id"));
        assert_eq!(
            bean_name,
            format!("identitySourceBean_{}", md5_hex(b"source-id"))
        );
    }
}
