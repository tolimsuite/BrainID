use std::net::IpAddr;

use crate::entity::{GeoLocation, GeoLocationProvider, UserAgent};
use crate::event::authentication::Authentication;
use crate::event::publish::AuditPublishContext;

const DEFAULT_PROVIDER: &str = "default";
const DEFAULT_PROVIDER_NAME: &str = "ip2region";

/// Parses a request `User-Agent` header with the ported browscap ruleset.
pub fn parse_user_agent(header: Option<&str>) -> UserAgent {
    crate::user_agent::parse(header)
}

pub fn resolve_client_ip(forwarded_for: &[&str], remote_address: Option<&str>) -> String {
    let Some(remote) = remote_address
        .map(str::trim)
        .filter(|value| !value.is_empty())
    else {
        return String::new();
    };
    if !is_trusted_proxy(remote) {
        return remote.to_string();
    }
    let mut candidates: Vec<&str> = Vec::new();
    for header in forwarded_for {
        for part in header.split(',') {
            let candidate = part.trim();
            if !candidate.is_empty() {
                candidates.push(candidate);
            }
        }
    }
    for candidate in candidates.into_iter().rev() {
        if candidate.parse::<IpAddr>().is_err() || is_trusted_proxy(candidate) {
            continue;
        }
        return candidate.to_string();
    }
    remote.to_string()
}

pub fn is_trusted_proxy(address: &str) -> bool {
    let Ok(parsed) = address.parse::<IpAddr>() else {
        return false;
    };
    if parsed.is_loopback() {
        return true;
    }
    trusted_proxy_cidrs()
        .iter()
        .any(|cidr| ip_in_cidr(parsed, cidr))
}

fn trusted_proxy_cidrs() -> Vec<String> {
    let configured = brainid_support::config::var("brainid.server.trusted-proxy-cidrs")
        .or_else(|_| brainid_support::config::var("BRAINID_SERVER_TRUSTEDPROXYCIDRS"))
        .unwrap_or_default();
    configured
        .split(',')
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
        .collect()
}

fn ip_in_cidr(address: IpAddr, cidr: &str) -> bool {
    let Some((network, prefix)) = cidr.split_once('/') else {
        return address == cidr.parse::<IpAddr>().unwrap_or(address);
    };
    let Ok(prefix) = prefix.trim().parse::<u32>() else {
        return false;
    };
    match (address, network.trim().parse::<IpAddr>()) {
        (IpAddr::V4(address), Ok(IpAddr::V4(network))) if prefix <= 32 => {
            let mask = if prefix == 0 {
                0
            } else {
                u32::MAX << (32 - prefix)
            };
            (u32::from(address) & mask) == (u32::from(network) & mask)
        }
        (IpAddr::V6(address), Ok(IpAddr::V6(network))) if prefix <= 128 => {
            let mask = if prefix == 0 {
                0
            } else {
                u128::MAX << (128 - prefix)
            };
            (u128::from(address) & mask) == (u128::from(network) & mask)
        }
        _ => false,
    }
}

pub fn geo_location_for_ip(ip: &str) -> Option<GeoLocation> {
    if ip.trim().is_empty() {
        return None;
    }
    if brainid_support::util::ip::is_internal_ip(ip) {
        return Some(GeoLocation {
            ip: Some(ip.to_string()),
            provider: Some(GeoLocationProvider::new(
                DEFAULT_PROVIDER,
                DEFAULT_PROVIDER_NAME,
            )),
            ..GeoLocation::default()
        });
    }
    let location = crate::geo::get_geo_location(ip);
    let object = location.as_object()?;
    let get = |key: &str| {
        object
            .get(key)
            .and_then(|value| value.as_str())
            .map(str::to_string)
    };
    let provider = object
        .get("provider")
        .and_then(|value| value.as_object())
        .map(|provider| {
            GeoLocationProvider::new(
                provider
                    .get("provider")
                    .and_then(|value| value.as_str())
                    .unwrap_or(DEFAULT_PROVIDER),
                provider
                    .get("name")
                    .and_then(|value| value.as_str())
                    .unwrap_or(DEFAULT_PROVIDER_NAME),
            )
        })
        .unwrap_or_else(|| GeoLocationProvider::new(DEFAULT_PROVIDER, DEFAULT_PROVIDER_NAME));
    Some(GeoLocation {
        ip: Some(get("ip").unwrap_or_else(|| ip.to_string())),
        country_name: get("countryName"),
        province_code: get("provinceCode"),
        province_name: get("provinceName"),
        city_code: get("cityCode"),
        city_name: get("cityName"),
        provider: Some(provider),
        ..GeoLocation::default()
    })
}

#[allow(clippy::too_many_arguments)]
pub fn capture_context(
    request_id: Option<String>,
    session_id: Option<String>,
    authentication: Option<Authentication>,
    forwarded_for: &[&str],
    remote_address: Option<&str>,
    user_agent_header: Option<&str>,
) -> AuditPublishContext {
    let ip = resolve_client_ip(forwarded_for, remote_address);
    AuditPublishContext {
        request_id: request_id.or_else(brainid_support::trace::current),
        session_id,
        authentication,
        user_agent: Some(parse_user_agent(user_agent_header)),
        geo_location: geo_location_for_ip(&ip),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn default_user_agent_matches_browscap_fallback_values() {
        let agent = parse_user_agent(Some("node"));
        assert_eq!(agent.browser.as_deref(), Some("Default Browser"));
        assert_eq!(agent.device_type.as_deref(), Some("Unknown"));
        assert_eq!(agent.platform_version.as_deref(), Some("Unknown"));
    }

    #[test]
    fn resolves_forwarded_for_from_right_to_left_skipping_trusted_proxies() {
        assert_eq!(
            resolve_client_ip(&["203.0.113.10, 10.0.0.5"], Some("127.0.0.1")),
            "10.0.0.5"
        );
        assert_eq!(
            resolve_client_ip(&["203.0.113.10, 127.0.0.1"], Some("127.0.0.1")),
            "203.0.113.10"
        );
        assert_eq!(resolve_client_ip(&[], Some("127.0.0.1")), "127.0.0.1");
        assert_eq!(resolve_client_ip(&[], Some("198.51.100.7")), "198.51.100.7");
    }

    #[test]
    fn ignores_forwarded_headers_when_the_peer_address_is_unknown() {
        assert_eq!(resolve_client_ip(&["203.0.113.10"], None), "");
        assert_eq!(resolve_client_ip(&["203.0.113.10"], Some("   ")), "");
        assert!(geo_location_for_ip("").is_none());
    }

    #[test]
    fn internal_ip_keeps_only_ip_and_provider() {
        let location = geo_location_for_ip("10.0.0.5").unwrap();
        assert_eq!(location.ip.as_deref(), Some("10.0.0.5"));
        let provider = location.provider.unwrap();
        assert_eq!(provider.provider.as_deref(), Some("default"));
        assert_eq!(provider.name.as_deref(), Some("ip2region"));
        assert!(location.country_name.is_none());
    }

    #[test]
    fn external_ip_uses_bundled_ip2region_lookup() {
        let location = geo_location_for_ip("110.242.68.66").unwrap();
        assert_eq!(location.ip.as_deref(), Some("110.242.68.66"));
        assert!(location.country_name.is_some());
        assert!(location.province_name.is_some());
    }
}
