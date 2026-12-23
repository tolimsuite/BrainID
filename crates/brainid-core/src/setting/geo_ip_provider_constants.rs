pub const IPADDRESS_SETTING_NAME: &str = "geoip.config";

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn geoip_setting_name_matches_legacy() {
        assert_eq!(IPADDRESS_SETTING_NAME, "geoip.config");
    }
}
