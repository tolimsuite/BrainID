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

    fn is_trusted(&self, address: IpAddr) -> bool {
        self.trusted_proxies
            .iter()
            .any(|network| network.contains(&address))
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
}
