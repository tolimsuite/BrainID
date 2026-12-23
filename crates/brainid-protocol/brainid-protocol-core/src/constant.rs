pub const PROTOCOL_CACHE_PREFIX: &str = "protocol:";

#[cfg(test)]
mod tests {
    use brainid_support::constant::COLON;

    use super::*;

    #[test]
    fn protocol_cache_prefix_uses_colon_separator() {
        assert_eq!(PROTOCOL_CACHE_PREFIX, format!("protocol{COLON}"));
    }
}
