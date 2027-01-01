use std::net::{IpAddr, Ipv4Addr, Ipv6Addr, SocketAddr, ToSocketAddrs};

use url::{Host, Url};

use crate::config;

/// Environment switch allowing loopback destinations (including loopback HTTP).
pub const ENV_ALLOW_LOOPBACK: &str = "BRAINID_SECURITY_OUTBOUNDALLOWLOOPBACK";
/// Environment switch allowing RFC1918/ULA shared private destinations.
pub const ENV_ALLOW_PRIVATE: &str = "BRAINID_SECURITY_OUTBOUNDALLOWPRIVATE";

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub struct OutboundPolicy {
    pub allow_loopback: bool,
    pub allow_private: bool,
}

impl OutboundPolicy {
    /// Secure defaults: public HTTPS destinations only.
    pub const fn secure() -> Self {
        Self {
            allow_loopback: false,
            allow_private: false,
        }
    }

    pub fn from_env() -> Self {
        Self {
            allow_loopback: env_flag(ENV_ALLOW_LOOPBACK),
            allow_private: env_flag(ENV_ALLOW_PRIVATE),
        }
    }
}

fn env_flag(name: &str) -> bool {
    config::var(name)
        .map(|value| parse_flag(&value))
        .unwrap_or(false)
}

pub(crate) fn parse_flag(value: &str) -> bool {
    matches!(
        value.trim().to_ascii_lowercase().as_str(),
        "1" | "true" | "yes" | "on"
    )
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum IpScope {
    Public,
    Loopback,
    Private,
    Shared,
    LinkLocal,
    Multicast,
    Unspecified,
    Reserved,
}

#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum OutboundUrlError {
    #[error("invalid outbound URL")]
    InvalidUrl,
    #[error("unsupported outbound URL scheme")]
    UnsupportedScheme,
    #[error("outbound URL must not contain credentials")]
    EmbeddedCredentials,
    #[error("outbound URL is missing a host")]
    MissingHost,
    #[error("non-loopback outbound URLs must use HTTPS")]
    InsecureScheme,
    #[error("loopback outbound destination is not allowed")]
    LoopbackNotAllowed,
    #[error("private outbound destination is not allowed")]
    PrivateNotAllowed,
    #[error("outbound destination address is not allowed")]
    AddressNotAllowed,
    #[error("outbound hostname could not be resolved")]
    DnsResolutionFailed,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ValidatedOutboundUrl {
    pub url: Url,
    pub host: String,
    pub addresses: Vec<SocketAddr>,
}

pub fn classify_ip(ip: IpAddr) -> IpScope {
    match ip {
        IpAddr::V4(addr) => classify_ipv4(addr),
        IpAddr::V6(addr) => {
            if let Some(embedded) = embedded_ipv4(addr) {
                return classify_ipv4(embedded);
            }
            classify_ipv6(addr)
        }
    }
}

fn classify_ipv4(ip: Ipv4Addr) -> IpScope {
    let octets = ip.octets();
    if ip == Ipv4Addr::UNSPECIFIED {
        return IpScope::Unspecified;
    }
    if octets[0] == 127 {
        return IpScope::Loopback;
    }
    if octets[0] == 10
        || (octets[0] == 172 && (octets[1] & 0xF0) == 16)
        || (octets[0] == 192 && octets[1] == 168)
    {
        return IpScope::Private;
    }
    if octets[0] == 169 && octets[1] == 254 {
        return IpScope::LinkLocal;
    }
    if (224..=239).contains(&octets[0]) {
        return IpScope::Multicast;
    }
    if octets[0] == 100 && (octets[1] & 0xC0) == 64 {
        return IpScope::Shared;
    }
    if octets[0] == 0
        || (octets[0] == 192 && octets[1] == 0 && (octets[2] == 0 || octets[2] == 2))
        || (octets[0] == 192 && octets[1] == 88 && octets[2] == 99)
        || (octets[0] == 198 && (octets[1] == 18 || octets[1] == 19))
        || (octets[0] == 198 && octets[1] == 51 && octets[2] == 100)
        || (octets[0] == 203 && octets[1] == 0 && octets[2] == 113)
        || octets[0] >= 240
    {
        return IpScope::Reserved;
    }
    IpScope::Public
}

fn embedded_ipv4(ip: Ipv6Addr) -> Option<Ipv4Addr> {
    if let Some(mapped) = ip.to_ipv4_mapped() {
        return Some(mapped);
    }
    if ip == Ipv6Addr::UNSPECIFIED || ip == Ipv6Addr::LOCALHOST {
        return None;
    }
    let segments = ip.segments();
    let compatible = segments[..6].iter().all(|value| *value == 0);
    let translated =
        segments[..4].iter().all(|value| *value == 0) && segments[4] == 0xFFFF && segments[5] == 0;
    if compatible || translated {
        let high = segments[6];
        let low = segments[7];
        return Some(Ipv4Addr::new(
            (high >> 8) as u8,
            high as u8,
            (low >> 8) as u8,
            low as u8,
        ));
    }
    None
}

fn classify_ipv6(ip: Ipv6Addr) -> IpScope {
    let segments = ip.segments();
    if ip == Ipv6Addr::UNSPECIFIED {
        return IpScope::Unspecified;
    }
    if ip == Ipv6Addr::LOCALHOST {
        return IpScope::Loopback;
    }
    if (segments[0] & 0xFF00) == 0xFF00 {
        return IpScope::Multicast;
    }
    if (segments[0] & 0xFE00) == 0xFC00 {
        return IpScope::Private;
    }
    if (segments[0] & 0xFFC0) == 0xFE80 {
        return IpScope::LinkLocal;
    }
    if (segments[0] & 0xFFC0) == 0xFEC0 {
        return IpScope::Reserved;
    }
    if (segments[0] == 0x2001 && segments[1] == 0x0DB8)
        || (segments[0] == 0x2001 && segments[1] == 0x0000)
        || segments[0] == 0x2002
        || (segments[0] == 0x0064 && segments[1] == 0xFF9B)
    {
        return IpScope::Reserved;
    }
    IpScope::Public
}

fn scope_allowed(scope: IpScope, policy: OutboundPolicy) -> bool {
    match scope {
        IpScope::Public => true,
        IpScope::Loopback => policy.allow_loopback,
        IpScope::Private | IpScope::Shared => policy.allow_private,
        IpScope::LinkLocal | IpScope::Multicast | IpScope::Unspecified | IpScope::Reserved => false,
    }
}

enum HostKind {
    Domain(String),
    Ipv4(Ipv4Addr),
    Ipv6(Ipv6Addr),
}

struct ParsedTarget {
    url: Url,
    host: HostKind,
    port: u16,
    local_hostname: bool,
}

fn parse_target(raw: &str, policy: OutboundPolicy) -> Result<ParsedTarget, OutboundUrlError> {
    let url = Url::parse(raw.trim()).map_err(|_| OutboundUrlError::InvalidUrl)?;
    if !url.username().is_empty() || url.password().is_some() {
        return Err(OutboundUrlError::EmbeddedCredentials);
    }
    if !matches!(url.scheme(), "http" | "https") {
        return Err(OutboundUrlError::UnsupportedScheme);
    }
    let host = match url.host() {
        Some(Host::Domain(domain)) => HostKind::Domain(domain.to_string()),
        Some(Host::Ipv4(address)) => HostKind::Ipv4(address),
        Some(Host::Ipv6(address)) => HostKind::Ipv6(address),
        None => return Err(OutboundUrlError::MissingHost),
    };
    let port = url
        .port_or_known_default()
        .unwrap_or(if url.scheme() == "https" { 443 } else { 80 });
    let local_hostname = match &host {
        HostKind::Domain(domain) => is_local_hostname(domain),
        HostKind::Ipv4(address) => classify_ip(IpAddr::V4(*address)) == IpScope::Loopback,
        HostKind::Ipv6(address) => classify_ip(IpAddr::V6(*address)) == IpScope::Loopback,
    };
    if local_hostname && !policy.allow_loopback {
        return Err(OutboundUrlError::LoopbackNotAllowed);
    }
    if url.scheme() == "http" && !local_hostname {
        return Err(OutboundUrlError::InsecureScheme);
    }
    Ok(ParsedTarget {
        url,
        host,
        port,
        local_hostname,
    })
}

fn normalize_domain(domain: &str) -> String {
    domain.trim().trim_end_matches('.').to_ascii_lowercase()
}

fn is_local_hostname(domain: &str) -> bool {
    let normalized = normalize_domain(domain);
    if normalized == "localhost" {
        return true;
    }
    normalized
        .strip_suffix(".localhost")
        .is_some_and(|label| !label.is_empty())
}

fn local_fallback_addresses(port: u16) -> Vec<SocketAddr> {
    vec![SocketAddr::new(IpAddr::V4(Ipv4Addr::LOCALHOST), port)]
}

fn select_loopback_addresses(
    resolved: Vec<SocketAddr>,
    port: u16,
    policy: OutboundPolicy,
) -> Result<Vec<SocketAddr>, OutboundUrlError> {
    if !policy.allow_loopback {
        return Err(OutboundUrlError::LoopbackNotAllowed);
    }
    let loopback: Vec<SocketAddr> = resolved
        .into_iter()
        .filter(|address| classify_ip(address.ip()) == IpScope::Loopback)
        .collect();
    Ok(if loopback.is_empty() {
        local_fallback_addresses(port)
    } else {
        loopback
    })
}

fn resolve_blocking(
    parsed: &ParsedTarget,
    policy: OutboundPolicy,
) -> Result<Vec<SocketAddr>, OutboundUrlError> {
    match &parsed.host {
        HostKind::Ipv4(address) => Ok(vec![SocketAddr::new(IpAddr::V4(*address), parsed.port)]),
        HostKind::Ipv6(address) => Ok(vec![SocketAddr::new(IpAddr::V6(*address), parsed.port)]),
        HostKind::Domain(domain) => {
            let domain = normalize_domain(domain);
            let resolved: Vec<SocketAddr> = (domain.as_str(), parsed.port)
                .to_socket_addrs()
                .map(|addresses| addresses.collect())
                .unwrap_or_default();
            if parsed.local_hostname {
                return select_loopback_addresses(resolved, parsed.port, policy);
            }
            if resolved.is_empty() {
                return Err(OutboundUrlError::DnsResolutionFailed);
            }
            Ok(resolved)
        }
    }
}

async fn resolve_async(
    parsed: &ParsedTarget,
    policy: OutboundPolicy,
) -> Result<Vec<SocketAddr>, OutboundUrlError> {
    match &parsed.host {
        HostKind::Ipv4(address) => Ok(vec![SocketAddr::new(IpAddr::V4(*address), parsed.port)]),
        HostKind::Ipv6(address) => Ok(vec![SocketAddr::new(IpAddr::V6(*address), parsed.port)]),
        HostKind::Domain(domain) => {
            let domain = normalize_domain(domain);
            let resolved: Vec<SocketAddr> =
                match tokio::net::lookup_host((domain.as_str(), parsed.port)).await {
                    Ok(addresses) => addresses.collect(),
                    Err(_) => Vec::new(),
                };
            if parsed.local_hostname {
                return select_loopback_addresses(resolved, parsed.port, policy);
            }
            if resolved.is_empty() {
                return Err(OutboundUrlError::DnsResolutionFailed);
            }
            Ok(resolved)
        }
    }
}

fn finalize(
    parsed: ParsedTarget,
    addresses: Vec<SocketAddr>,
    policy: OutboundPolicy,
) -> Result<ValidatedOutboundUrl, OutboundUrlError> {
    if addresses.is_empty() {
        return Err(OutboundUrlError::DnsResolutionFailed);
    }
    let insecure_http = parsed.url.scheme() == "http";
    for address in &addresses {
        let scope = classify_ip(address.ip());
        if !scope_allowed(scope, policy) {
            return Err(match scope {
                IpScope::Loopback => OutboundUrlError::LoopbackNotAllowed,
                IpScope::Private | IpScope::Shared => OutboundUrlError::PrivateNotAllowed,
                _ => OutboundUrlError::AddressNotAllowed,
            });
        }
        if insecure_http && scope != IpScope::Loopback {
            return Err(OutboundUrlError::InsecureScheme);
        }
    }
    let host = match &parsed.host {
        HostKind::Domain(domain) => normalize_domain(domain),
        HostKind::Ipv4(address) => address.to_string(),
        HostKind::Ipv6(address) => address.to_string(),
    };
    Ok(ValidatedOutboundUrl {
        url: parsed.url,
        host,
        addresses,
    })
}

/// Validates an outbound URL using blocking DNS resolution.
///
/// Prefer [`validate_outbound_url`] in async code; this variant exists for synchronous config
/// validators that keep a synchronous signature.
pub fn validate_outbound_url_blocking(
    raw: &str,
    policy: OutboundPolicy,
) -> Result<ValidatedOutboundUrl, OutboundUrlError> {
    let parsed = parse_target(raw, policy)?;
    let addresses = resolve_blocking(&parsed, policy)?;
    finalize(parsed, addresses, policy)
}

/// Parses and validates an outbound URL, resolving its hostname and rejecting loopback,
/// private, link-local, shared, multicast, unspecified and reserved destinations according to
/// the policy. The returned addresses are the only ones that may be used to connect.
pub async fn validate_outbound_url(
    raw: &str,
    policy: OutboundPolicy,
) -> Result<ValidatedOutboundUrl, OutboundUrlError> {
    let parsed = parse_target(raw, policy)?;
    let addresses = resolve_async(&parsed, policy).await?;
    finalize(parsed, addresses, policy)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn loopback_policy() -> OutboundPolicy {
        OutboundPolicy {
            allow_loopback: true,
            allow_private: false,
        }
    }

    fn private_policy() -> OutboundPolicy {
        OutboundPolicy {
            allow_loopback: false,
            allow_private: true,
        }
    }

    #[test]
    fn classifies_ipv4_and_ipv6_address_ranges() {
        assert_eq!(classify_ip("1.1.1.1".parse().unwrap()), IpScope::Public);
        assert_eq!(classify_ip("127.0.0.1".parse().unwrap()), IpScope::Loopback);
        assert_eq!(
            classify_ip("127.255.255.254".parse().unwrap()),
            IpScope::Loopback
        );
        assert_eq!(classify_ip("10.0.0.1".parse().unwrap()), IpScope::Private);
        assert_eq!(classify_ip("172.16.0.1".parse().unwrap()), IpScope::Private);
        assert_eq!(
            classify_ip("172.31.255.254".parse().unwrap()),
            IpScope::Private
        );
        assert_eq!(classify_ip("172.32.0.1".parse().unwrap()), IpScope::Public);
        assert_eq!(
            classify_ip("192.168.1.1".parse().unwrap()),
            IpScope::Private
        );
        assert_eq!(
            classify_ip("169.254.169.254".parse().unwrap()),
            IpScope::LinkLocal
        );
        assert_eq!(classify_ip("100.64.0.1".parse().unwrap()), IpScope::Shared);
        assert_eq!(classify_ip("100.128.0.1".parse().unwrap()), IpScope::Public);
        assert_eq!(
            classify_ip("224.0.0.1".parse().unwrap()),
            IpScope::Multicast
        );
        assert_eq!(
            classify_ip("0.0.0.0".parse().unwrap()),
            IpScope::Unspecified
        );
        assert_eq!(classify_ip("240.0.0.1".parse().unwrap()), IpScope::Reserved);
        assert_eq!(
            classify_ip("255.255.255.255".parse().unwrap()),
            IpScope::Reserved
        );
        assert_eq!(classify_ip("::1".parse().unwrap()), IpScope::Loopback);
        assert_eq!(classify_ip("::".parse().unwrap()), IpScope::Unspecified);
        assert_eq!(classify_ip("fd00::1".parse().unwrap()), IpScope::Private);
        assert_eq!(classify_ip("fe80::1".parse().unwrap()), IpScope::LinkLocal);
        assert_eq!(classify_ip("ff02::1".parse().unwrap()), IpScope::Multicast);
        assert_eq!(
            classify_ip("2001:db8::1".parse().unwrap()),
            IpScope::Reserved
        );
        assert_eq!(
            classify_ip("::ffff:127.0.0.1".parse().unwrap()),
            IpScope::Loopback
        );
        assert_eq!(
            classify_ip("::ffff:10.1.2.3".parse().unwrap()),
            IpScope::Private
        );
        assert_eq!(
            classify_ip("::ffff:169.254.169.254".parse().unwrap()),
            IpScope::LinkLocal
        );
        assert_eq!(
            classify_ip("::127.0.0.1".parse().unwrap()),
            IpScope::Loopback
        );
        assert_eq!(
            classify_ip("::ffff:0:127.0.0.1".parse().unwrap()),
            IpScope::Loopback
        );
        assert_eq!(
            classify_ip("::ffff:0:10.0.0.1".parse().unwrap()),
            IpScope::Private
        );
        assert_eq!(
            classify_ip("64:ff9b::8.8.8.8".parse().unwrap()),
            IpScope::Reserved
        );
        assert_eq!(
            classify_ip("2606:4700:4700::1111".parse().unwrap()),
            IpScope::Public
        );
    }

    #[tokio::test]
    async fn default_policy_rejects_internal_and_insecure_destinations() {
        let policy = OutboundPolicy::secure();
        let cases = [
            (
                "https://127.0.0.1/hook",
                OutboundUrlError::LoopbackNotAllowed,
            ),
            ("https://10.0.0.1/hook", OutboundUrlError::PrivateNotAllowed),
            (
                "https://172.16.5.4/hook",
                OutboundUrlError::PrivateNotAllowed,
            ),
            (
                "https://192.168.1.10/hook",
                OutboundUrlError::PrivateNotAllowed,
            ),
            (
                "https://100.64.0.1/hook",
                OutboundUrlError::PrivateNotAllowed,
            ),
            (
                "https://169.254.169.254/latest/meta-data",
                OutboundUrlError::AddressNotAllowed,
            ),
            (
                "https://224.0.0.1/hook",
                OutboundUrlError::AddressNotAllowed,
            ),
            ("https://0.0.0.0/hook", OutboundUrlError::AddressNotAllowed),
            (
                "https://240.0.0.1/hook",
                OutboundUrlError::AddressNotAllowed,
            ),
            ("https://[::1]/hook", OutboundUrlError::LoopbackNotAllowed),
            (
                "https://[::ffff:127.0.0.1]/hook",
                OutboundUrlError::LoopbackNotAllowed,
            ),
            (
                "https://[::ffff:10.0.0.1]/hook",
                OutboundUrlError::PrivateNotAllowed,
            ),
            (
                "https://[fd00::1]/hook",
                OutboundUrlError::PrivateNotAllowed,
            ),
            (
                "https://[fe80::1]/hook",
                OutboundUrlError::AddressNotAllowed,
            ),
            (
                "http://localhost/hook",
                OutboundUrlError::LoopbackNotAllowed,
            ),
            (
                "http://127.0.0.1/hook",
                OutboundUrlError::LoopbackNotAllowed,
            ),
            ("http://1.1.1.1/hook", OutboundUrlError::InsecureScheme),
            (
                "https://user:pass@1.1.1.1/hook",
                OutboundUrlError::EmbeddedCredentials,
            ),
            ("ftp://1.1.1.1/hook", OutboundUrlError::UnsupportedScheme),
            ("not-a-url", OutboundUrlError::InvalidUrl),
        ];
        for (value, expected) in cases {
            let error = validate_outbound_url(value, policy).await.unwrap_err();
            assert_eq!(error, expected, "{value}");
        }
    }

    #[tokio::test]
    async fn public_https_destination_passes_default_policy() {
        let policy = OutboundPolicy::secure();
        let validated = validate_outbound_url("https://1.1.1.1/hook", policy)
            .await
            .unwrap();
        assert_eq!(validated.host, "1.1.1.1");
        assert_eq!(
            validated.addresses,
            vec!["1.1.1.1:443".parse::<SocketAddr>().unwrap()]
        );
        assert!(
            validate_outbound_url("https://[2606:4700:4700::1111]/hook", policy)
                .await
                .is_ok()
        );
    }

    #[tokio::test]
    async fn loopback_opt_in_allows_only_loopback_destinations() {
        let policy = loopback_policy();
        assert!(
            validate_outbound_url("http://127.0.0.1:8080/hook", policy)
                .await
                .is_ok()
        );
        assert!(
            validate_outbound_url("http://localhost:3000/hook", policy)
                .await
                .is_ok()
        );
        assert!(
            validate_outbound_url("http://mgt.localhost:8080/hook", policy)
                .await
                .is_ok()
        );
        assert!(
            validate_outbound_url("https://127.0.0.1/hook", policy)
                .await
                .is_ok()
        );
        assert_eq!(
            validate_outbound_url("https://10.0.0.1/hook", policy)
                .await
                .unwrap_err(),
            OutboundUrlError::PrivateNotAllowed
        );
        assert_eq!(
            validate_outbound_url("https://169.254.169.254/latest/meta-data", policy)
                .await
                .unwrap_err(),
            OutboundUrlError::AddressNotAllowed
        );
        assert_eq!(
            validate_outbound_url("http://1.1.1.1/hook", policy)
                .await
                .unwrap_err(),
            OutboundUrlError::InsecureScheme
        );
    }

    #[tokio::test]
    async fn private_opt_in_allows_private_https_without_loopback_or_metadata() {
        let policy = private_policy();
        assert!(
            validate_outbound_url("https://10.0.0.5/hook", policy)
                .await
                .is_ok()
        );
        assert!(
            validate_outbound_url("https://192.168.1.5:8443/hook", policy)
                .await
                .is_ok()
        );
        assert!(
            validate_outbound_url("https://[fd00::1]/hook", policy)
                .await
                .is_ok()
        );
        assert_eq!(
            validate_outbound_url("http://10.0.0.5/hook", policy)
                .await
                .unwrap_err(),
            OutboundUrlError::InsecureScheme
        );
        assert_eq!(
            validate_outbound_url("https://127.0.0.1/hook", policy)
                .await
                .unwrap_err(),
            OutboundUrlError::LoopbackNotAllowed
        );
        assert_eq!(
            validate_outbound_url("https://169.254.169.254/latest/meta-data", policy)
                .await
                .unwrap_err(),
            OutboundUrlError::AddressNotAllowed
        );
        assert_eq!(
            validate_outbound_url("https://224.0.0.1/hook", policy)
                .await
                .unwrap_err(),
            OutboundUrlError::AddressNotAllowed
        );
    }

    #[test]
    fn blocking_validator_applies_the_same_policy() {
        let default_policy = OutboundPolicy::secure();
        assert!(validate_outbound_url_blocking("https://1.1.1.1/hook", default_policy).is_ok());
        assert_eq!(
            validate_outbound_url_blocking("http://127.0.0.1/hook", default_policy).unwrap_err(),
            OutboundUrlError::LoopbackNotAllowed
        );
        assert_eq!(
            validate_outbound_url_blocking("https://10.0.0.1/hook", default_policy).unwrap_err(),
            OutboundUrlError::PrivateNotAllowed
        );
        let allowed =
            validate_outbound_url_blocking("http://localhost:3000/hook", loopback_policy())
                .unwrap();
        assert_eq!(allowed.host, "localhost");
        assert!(
            allowed
                .addresses
                .iter()
                .all(|address| address.ip().is_loopback())
        );
    }

    #[test]
    fn parses_boolean_env_values() {
        for value in ["1", "true", "TRUE", "yes", "on", " On "] {
            assert!(parse_flag(value), "{value}");
        }
        for value in ["", "0", "false", "no", "off", "random"] {
            assert!(!parse_flag(value), "{value}");
        }
    }
}
