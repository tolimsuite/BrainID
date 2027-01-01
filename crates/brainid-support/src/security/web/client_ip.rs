use std::net::IpAddr;

use ipnet::IpNet;

const LOOPBACK_ADDRESSES: [&str; 2] = ["127.0.0.1", "::1"];

#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum ProxyAddressError {
    #[error("invalid trusted proxy address: {0}")]
    InvalidProxyAddress(String),
}

#[derive(Debug, Clone)]
pub struct ClientIpResolver {
    trusted_proxies: Vec<IpNet>,
}

/// Reads the configured trusted proxy entries from the shared configuration.
pub fn configured_trusted_proxy_cidrs() -> Vec<String> {
    let configured = crate::config::var("brainid.server.trusted-proxy-cidrs")
        .or_else(|_| crate::config::var("BRAINID_SERVER_TRUSTEDPROXYCIDRS"))
        .unwrap_or_default();
    configured
        .split(',')
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
        .collect()
}

impl ClientIpResolver {
    pub fn new<I, S>(trusted_proxy_cidrs: I) -> Result<Self, ProxyAddressError>
    where
        I: IntoIterator<Item = S>,
        S: AsRef<str>,
    {
        let mut trusted_proxies = Vec::new();
        for address in LOOPBACK_ADDRESSES {
            trusted_proxies.push(parse_network(address)?);
        }
        for cidr in trusted_proxy_cidrs {
            let cidr = cidr.as_ref().trim();
            if cidr.is_empty() {
                continue;
            }
            trusted_proxies.push(parse_network(cidr)?);
        }
        Ok(Self { trusted_proxies })
    }

    /// Builds a resolver from proxy entries while skipping malformed entries.
    ///
    /// Malformed entries never grant trust; the invalid raw values are returned so
    /// callers can report the misconfiguration instead of silently degrading trust.
    pub fn from_proxy_entries<I, S>(trusted_proxy_cidrs: I) -> (Self, Vec<String>)
    where
        I: IntoIterator<Item = S>,
        S: AsRef<str>,
    {
        let mut trusted_proxies: Vec<IpNet> = LOOPBACK_ADDRESSES
            .iter()
            .filter_map(|address| parse_network(address).ok())
            .collect();
        let mut invalid = Vec::new();
        for cidr in trusted_proxy_cidrs {
            let cidr = cidr.as_ref().trim();
            if cidr.is_empty() {
                continue;
            }
            match parse_network(cidr) {
                Ok(network) => trusted_proxies.push(network),
                Err(_) => invalid.push(cidr.to_string()),
            }
        }
        (Self { trusted_proxies }, invalid)
    }

    /// Builds a resolver from configured trusted proxy entries, skipping malformed values.
    pub fn from_configured() -> (Self, Vec<String>) {
        Self::from_proxy_entries(configured_trusted_proxy_cidrs())
    }

    pub fn without_configured_proxies() -> Self {
        Self {
            trusted_proxies: LOOPBACK_ADDRESSES
                .iter()
                .filter_map(|address| parse_network(address).ok())
                .collect(),
        }
    }

    pub fn resolve(&self, remote_addr: &str, forwarded_for_headers: &[&str]) -> String {
        let Ok(remote_ip) = remote_addr.parse::<IpAddr>() else {
            return remote_addr.to_string();
        };
        if !self.is_trusted(remote_ip) {
            return remote_addr.to_string();
        }
        let mut candidates = Vec::new();
        for header in forwarded_for_headers {
            for part in header.split(',') {
                let candidate = part.trim();
                if !candidate.is_empty() {
                    candidates.push(candidate.to_string());
                }
            }
        }
        for candidate in candidates.iter().rev() {
            let Ok(address) = candidate.parse::<IpAddr>() else {
                continue;
            };
            if self.is_trusted(address) {
                continue;
            }
            return candidate.clone();
        }
        remote_addr.to_string()
    }

    pub fn is_trusted(&self, address: IpAddr) -> bool {
        self.trusted_proxies
            .iter()
            .any(|network| network.contains(&address))
    }

    pub fn is_trusted_str(&self, address: &str) -> bool {
        address
            .trim()
            .parse::<IpAddr>()
            .is_ok_and(|address| self.is_trusted(address))
    }
}

fn parse_network(value: &str) -> Result<IpNet, ProxyAddressError> {
    if let Ok(network) = value.parse::<IpNet>() {
        return Ok(network);
    }
    value
        .parse::<IpAddr>()
        .map(IpNet::from)
        .map_err(|_| ProxyAddressError::InvalidProxyAddress(value.to_string()))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn resolver() -> ClientIpResolver {
        ClientIpResolver::without_configured_proxies()
    }

    #[test]
    fn resolves_forwarded_client_through_loopback_proxy() {
        let resolved = resolver().resolve("127.0.0.1", &["203.0.113.10, 127.0.0.1"]);
        assert_eq!(resolved, "203.0.113.10");
    }

    #[test]
    fn ignores_forwarded_headers_from_untrusted_peers() {
        let resolved = resolver().resolve("198.51.100.20", &["203.0.113.10"]);
        assert_eq!(resolved, "198.51.100.20");
    }

    #[test]
    fn skips_configured_trusted_proxies_from_right_to_left() {
        let resolver = ClientIpResolver::new(["10.0.0.0/8"]).unwrap();
        let resolved = resolver.resolve("127.0.0.1", &["198.51.100.7, 203.0.113.10, 10.1.2.3"]);
        assert_eq!(resolved, "203.0.113.10");
    }

    #[test]
    fn resolves_raw_remote_address_when_forwarding_is_hidden() {
        let resolved = resolver().resolve("203.0.113.10", &[]);
        assert_eq!(resolved, "203.0.113.10");
    }

    #[test]
    fn supports_multiple_headers_and_skips_invalid_candidates() {
        let resolved = resolver().resolve(
            "::1",
            &["not-an-ip, 203.0.113.10", "198.51.100.7, 127.0.0.1"],
        );
        assert_eq!(resolved, "198.51.100.7");
    }

    #[test]
    fn falls_back_to_remote_address_when_all_candidates_are_trusted() {
        assert_eq!(
            resolver().resolve("127.0.0.1", &["127.0.0.1, ::1"]),
            "127.0.0.1"
        );
    }

    #[test]
    fn rejects_invalid_trusted_proxy_configuration() {
        let error = ClientIpResolver::new(["not-a-network"]).unwrap_err();
        assert_eq!(
            error,
            ProxyAddressError::InvalidProxyAddress("not-a-network".to_string())
        );
    }

    #[test]
    fn malformed_entries_never_grant_trust_but_valid_entries_still_apply() {
        let (resolver, invalid) =
            ClientIpResolver::from_proxy_entries(["not-a-network", "10.0.0.0/8"]);
        assert_eq!(invalid, vec!["not-a-network".to_string()]);
        // The valid entry keeps proxy trust working.
        assert_eq!(
            resolver.resolve("10.1.2.3", &["203.0.113.10, 10.1.2.3"]),
            "203.0.113.10"
        );
        // Arbitrary peers stay untrusted.
        assert_eq!(
            resolver.resolve("198.51.100.20", &["203.0.113.10"]),
            "198.51.100.20"
        );
        // Only malformed entries: only loopback stays trusted.
        let (malformed_only, invalid) = ClientIpResolver::from_proxy_entries(["bogus-cidr"]);
        assert_eq!(invalid, vec!["bogus-cidr".to_string()]);
        assert!(!malformed_only.is_trusted_str("203.0.113.10"));
        assert!(malformed_only.is_trusted_str("127.0.0.1"));
        assert_eq!(
            malformed_only.resolve("203.0.113.10", &["198.51.100.7"]),
            "203.0.113.10"
        );
    }

    #[test]
    fn bare_ip_entries_only_trust_the_exact_address() {
        let (resolver, invalid) = ClientIpResolver::from_proxy_entries(["10.0.0.5"]);
        assert!(invalid.is_empty());
        assert!(resolver.is_trusted_str("10.0.0.5"));
        assert!(!resolver.is_trusted_str("10.0.0.6"));
    }
}
