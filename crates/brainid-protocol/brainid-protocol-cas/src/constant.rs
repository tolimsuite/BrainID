pub const CAS_PROTOCOL_CACHE_PREFIX: &str = "protocol:cas:";

pub const SERVICE: &str = "service";
pub const TICKET: &str = "ticket";
pub const PGT_URL: &str = "pgtUrl";
pub const TARGET_SERVICE: &str = "targetService";
pub const PROXY_GRANTING_TICKET: &str = "pgt";
pub const TICKET_PREFIX: &str = "ST-";
pub const PROXY_TICKET_PREFIX: &str = "PT-";
pub const PROXY_GRANTING_TICKET_PREFIX: &str = "PGT-";
pub const PROXY_GRANTING_TICKET_IOU_PREFIX: &str = "PGTIOU-";

pub(crate) const TICKET_KEY_PREFIX: &str = "protocol:cas:ticket:";
pub(crate) const PGT_KEY_PREFIX: &str = "protocol:cas:pgt:";

#[cfg(test)]
mod tests {
    use brainid_protocol_core::constant::PROTOCOL_CACHE_PREFIX;

    use super::*;

    #[test]
    fn derives_cache_prefix_from_protocol_prefix() {
        assert_eq!(CAS_PROTOCOL_CACHE_PREFIX, "protocol:cas:");
        assert_eq!(
            CAS_PROTOCOL_CACHE_PREFIX,
            format!("{PROTOCOL_CACHE_PREFIX}cas:")
        );
        assert_eq!(
            TICKET_KEY_PREFIX,
            format!("{CAS_PROTOCOL_CACHE_PREFIX}ticket:")
        );
        assert_eq!(PGT_KEY_PREFIX, format!("{CAS_PROTOCOL_CACHE_PREFIX}pgt:"));
    }
}
