use std::net::IpAddr;

pub fn is_internal_ip(ip: &str) -> bool {
    let Ok(address) = ip.parse::<IpAddr>() else {
        return false;
    };
    let internal = match address {
        IpAddr::V4(address) => {
            let octets = address.octets();
            match octets[0] {
                10 => true,
                172 => (16..=31).contains(&octets[1]) || octets[1] == 168,
                192 => octets[1] == 168,
                _ => false,
            }
        }
        IpAddr::V6(_) => false,
    };
    internal || ip.starts_with("127")
}

pub fn get_host_name() -> String {
    whoami::fallible::hostname().unwrap_or_else(|_| "Unknown".to_string())
}

pub fn get_host_ip() -> String {
    local_ip_address::local_ip()
        .map(|address| address.to_string())
        .unwrap_or_else(|_| "127.0.0.1".to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn treats_an_invalid_ip_as_external_instead_of_panicking() {
        assert!(!is_internal_ip("unknown"));
    }

    #[test]
    fn recognizes_private_address_ranges() {
        assert!(is_internal_ip("10.0.0.1"));
        assert!(is_internal_ip("172.16.1.1"));
        assert!(is_internal_ip("192.168.1.1"));
        assert!(is_internal_ip("127.0.0.1"));
        assert!(!is_internal_ip("203.0.113.10"));
        assert!(!is_internal_ip("::1"));
    }
}
