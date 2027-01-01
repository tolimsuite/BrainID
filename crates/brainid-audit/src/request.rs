use std::sync::OnceLock;

use brainid_support::security::web::ClientIpResolver;

use crate::entity::{GeoLocation, GeoLocationProvider, UserAgent};
use crate::event::authentication::Authentication;
use crate::event::publish::AuditPublishContext;

const DEFAULT_PROVIDER: &str = "default";
const DEFAULT_PROVIDER_NAME: &str = "ip2region";

pub fn parse_user_agent(header: Option<&str>) -> UserAgent {
    crate::user_agent::parse(header)
}

pub fn configured_client_ip_resolver() -> &'static ClientIpResolver {
    static RESOLVER: OnceLock<ClientIpResolver> = OnceLock::new();
    RESOLVER.get_or_init(|| {
        let (resolver, invalid) = ClientIpResolver::from_configured();
        if !invalid.is_empty() {
            tracing::error!(
                invalid = ?invalid,
                "{}",
                brainid_support::i18n::Messages::get(
                    "log.support.http.invalid_trusted_proxy_cidr",
                    &[format!("{invalid:?}")]
                )
            );
        }
        resolver
    })
}

pub fn resolve_client_ip(forwarded_for: &[&str], remote_address: Option<&str>) -> String {
    let Some(remote) = remote_address
        .map(str::trim)
        .filter(|value| !value.is_empty())
    else {
        return String::new();
    };
    resolve_client_ip_with(configured_client_ip_resolver(), forwarded_for, remote)
}

pub fn resolve_client_ip_with(
    resolver: &ClientIpResolver,
    forwarded_for: &[&str],
    remote_address: &str,
) -> String {
    resolver.resolve(remote_address, forwarded_for)
}

pub fn is_trusted_proxy(address: &str) -> bool {
    configured_client_ip_resolver().is_trusted_str(address)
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
    fn configured_style_trusted_proxy_cidr_resolves_real_client_ip() {
        let (resolver, invalid) = ClientIpResolver::from_proxy_entries(["10.0.0.0/8"]);
        assert!(invalid.is_empty());
        assert_eq!(
            resolve_client_ip_with(&resolver, &["203.0.113.10, 10.0.0.5"], "10.0.0.5"),
            "203.0.113.10"
        );
    }

    #[test]
    fn untrusted_peer_cannot_spoof_forwarded_for_and_malformed_cidr_never_grants_trust() {
        let (resolver, invalid) =
            ClientIpResolver::from_proxy_entries(["not-a-cidr", "192.168.0.0/16"]);
        assert_eq!(invalid, vec!["not-a-cidr".to_string()]);
        assert_eq!(
            resolve_client_ip_with(&resolver, &["203.0.113.10"], "198.51.100.20"),
            "198.51.100.20"
        );
        let (malformed_only, invalid) = ClientIpResolver::from_proxy_entries(["not-a-cidr"]);
        assert_eq!(invalid, vec!["not-a-cidr".to_string()]);
        assert_eq!(
            resolve_client_ip_with(&malformed_only, &["203.0.113.10"], "203.0.113.10"),
            "203.0.113.10"
        );
        assert_eq!(
            resolve_client_ip_with(&malformed_only, &["192.168.0.5"], "192.168.0.5"),
            "192.168.0.5"
        );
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
