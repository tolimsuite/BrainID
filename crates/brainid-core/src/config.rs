#[derive(Debug, Clone)]
pub struct DataSourceConfig {
    pub url: String,
    pub username: String,
    pub password: String,
}

impl DataSourceConfig {
    pub fn from_env() -> Self {
        Self::from_lookup(|name| brainid_support::config::var(name).ok())
            .unwrap_or_else(|error| panic!("{error}"))
    }

    fn from_lookup(lookup: impl Fn(&str) -> Option<String>) -> Result<Self, String> {
        let jdbc = lookup("BRAINID_DATASOURCE_URL")
            .filter(|value| !value.is_empty())
            .unwrap_or_else(|| "jdbc:postgresql://localhost:5432/brainid".to_string());
        let username = required(&lookup, "BRAINID_DATASOURCE_USERNAME")?;
        let password = required(&lookup, "BRAINID_DATASOURCE_PASSWORD")?;
        Ok(Self {
            url: jdbc_to_postgres_url(&jdbc),
            username,
            password,
        })
    }
}

fn required(lookup: &impl Fn(&str) -> Option<String>, name: &str) -> Result<String, String> {
    lookup(name)
        .filter(|value| !value.is_empty())
        .ok_or_else(|| format!("{name} must be configured"))
}

pub fn jdbc_to_postgres_url(value: &str) -> String {
    value.strip_prefix("jdbc:").unwrap_or(value).to_string()
}

pub fn redis_url() -> String {
    redis_url_from_lookup(|name| brainid_support::config::var(name).ok())
        .unwrap_or_else(|error| panic!("{error}"))
}

fn redis_url_from_lookup(lookup: impl Fn(&str) -> Option<String>) -> Result<String, String> {
    let tls = parse_bool(&lookup, "BRAINID_REDIS_TLS")?.unwrap_or(false);
    let scheme = if tls { "rediss" } else { "redis" };
    let host = lookup("BRAINID_REDIS_HOST")
        .filter(|value| !value.trim().is_empty())
        .unwrap_or_else(|| "localhost".to_string());
    let host = normalize_redis_host(&host)?;
    let port = parse_redis_port(&lookup)?;
    let database = parse_redis_database(&lookup)?;
    let password = lookup("BRAINID_REDIS_PASSWORD").unwrap_or_default();
    let url = if password.is_empty() {
        format!("{scheme}://{host}:{port}/{database}")
    } else {
        format!(
            "{scheme}://:{}@{host}:{port}/{database}",
            encode_redis_password(&password)
        )
    };
    validate_redis_url(&url, scheme, &host, port)?;
    Ok(url)
}

fn parse_bool(
    lookup: &impl Fn(&str) -> Option<String>,
    name: &str,
) -> Result<Option<bool>, String> {
    match lookup(name).map(|value| value.trim().to_ascii_lowercase()) {
        None => Ok(None),
        Some(value) if value.is_empty() => Ok(None),
        Some(value) if matches!(value.as_str(), "true" | "1") => Ok(Some(true)),
        Some(value) if matches!(value.as_str(), "false" | "0") => Ok(Some(false)),
        Some(value) => Err(format!("{name} must be true or false, got {value:?}")),
    }
}

fn normalize_redis_host(host: &str) -> Result<String, String> {
    let trimmed = host.trim();
    if trimmed.is_empty()
        || trimmed
            .chars()
            .any(|c| c.is_whitespace() || matches!(c, '/' | '@' | '?' | '#' | '\\'))
    {
        return Err(format!(
            "BRAINID_REDIS_HOST must be a bare hostname or IP address, got {host:?}"
        ));
    }
    if let Some(inner) = trimmed
        .strip_prefix('[')
        .and_then(|value| value.strip_suffix(']'))
    {
        if inner.is_empty()
            || !inner
                .chars()
                .all(|c| c.is_ascii_hexdigit() || c == ':' || c == '.')
        {
            return Err(format!(
                "BRAINID_REDIS_HOST contains an invalid IPv6 literal: {host:?}"
            ));
        }
        return Ok(trimmed.to_string());
    }
    if trimmed.contains(':') {
        if !trimmed
            .chars()
            .all(|c| c.is_ascii_hexdigit() || c == ':' || c == '.')
        {
            return Err(format!(
                "BRAINID_REDIS_HOST must not include a scheme or port: {host:?}"
            ));
        }
        return Ok(format!("[{trimmed}]"));
    }
    if !trimmed
        .chars()
        .all(|c| c.is_ascii_alphanumeric() || matches!(c, '.' | '-' | '_'))
    {
        return Err(format!(
            "BRAINID_REDIS_HOST must be a bare hostname or IP address, got {host:?}"
        ));
    }
    Ok(trimmed.to_string())
}

fn parse_redis_port(lookup: &impl Fn(&str) -> Option<String>) -> Result<u16, String> {
    let Some(value) = lookup("BRAINID_REDIS_PORT").filter(|value| !value.trim().is_empty()) else {
        return Ok(6379);
    };
    let port = value
        .trim()
        .parse::<u16>()
        .map_err(|_| format!("BRAINID_REDIS_PORT is not a valid TCP port: {value}"))?;
    if port == 0 {
        return Err("BRAINID_REDIS_PORT must be between 1 and 65535".to_string());
    }
    Ok(port)
}

fn parse_redis_database(lookup: &impl Fn(&str) -> Option<String>) -> Result<u32, String> {
    let Some(value) = lookup("BRAINID_REDIS_DATABASE").filter(|value| !value.trim().is_empty())
    else {
        return Ok(9);
    };
    value
        .trim()
        .parse::<u32>()
        .map_err(|_| format!("BRAINID_REDIS_DATABASE must be a non-negative integer: {value}"))
}

fn validate_redis_url(
    url: &str,
    scheme: &str,
    expected_host: &str,
    expected_port: u16,
) -> Result<(), String> {
    let parsed =
        url::Url::parse(url).map_err(|error| format!("invalid Redis connection URL: {error}"))?;
    if parsed.scheme() != scheme {
        return Err(format!(
            "Redis connection URL must use the {scheme}:// scheme, got {}://",
            parsed.scheme()
        ));
    }
    if parsed.host_str() != Some(expected_host) {
        return Err(format!(
            "Redis connection URL has an invalid host: {}",
            parsed.host_str().unwrap_or("<none>")
        ));
    }
    if parsed.port() != Some(expected_port) {
        return Err(format!(
            "Redis connection URL has an invalid port: {:?}",
            parsed.port()
        ));
    }
    Ok(())
}

fn encode_redis_password(password: &str) -> String {
    let mut encoded = String::with_capacity(password.len());
    for byte in password.bytes() {
        if byte.is_ascii_alphanumeric() || matches!(byte, b'-' | b'.' | b'_' | b'~') {
            encoded.push(byte as char);
        } else {
            encoded.push('%');
            encoded.push_str(&format!("{byte:02X}"));
        }
    }
    encoded
}

pub fn listen_port(default: u16) -> u16 {
    brainid_support::config::var("PORT")
        .ok()
        .and_then(|value| value.parse().ok())
        .unwrap_or(default)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn lookup(entries: Vec<(&str, &str)>) -> impl Fn(&str) -> Option<String> {
        move |name| {
            entries
                .iter()
                .find(|(entry, _)| *entry == name)
                .map(|(_, value)| (*value).to_string())
        }
    }

    #[test]
    fn datasource_requires_an_explicit_username_and_password() {
        let missing_username =
            DataSourceConfig::from_lookup(lookup(vec![("BRAINID_DATASOURCE_PASSWORD", "secret")]))
                .unwrap_err();
        assert!(missing_username.contains("BRAINID_DATASOURCE_USERNAME"));
        let missing_password =
            DataSourceConfig::from_lookup(lookup(vec![("BRAINID_DATASOURCE_USERNAME", "brainid")]))
                .unwrap_err();
        assert!(missing_password.contains("BRAINID_DATASOURCE_PASSWORD"));
        let empty_password = DataSourceConfig::from_lookup(lookup(vec![
            ("BRAINID_DATASOURCE_USERNAME", "brainid"),
            ("BRAINID_DATASOURCE_PASSWORD", ""),
        ]))
        .unwrap_err();
        assert!(empty_password.contains("BRAINID_DATASOURCE_PASSWORD"));
    }

    #[test]
    fn datasource_defaults_only_the_local_url_and_normalizes_jdbc() {
        let config = DataSourceConfig::from_lookup(lookup(vec![
            ("BRAINID_DATASOURCE_USERNAME", "app"),
            ("BRAINID_DATASOURCE_PASSWORD", "secret"),
        ]))
        .unwrap();
        assert_eq!(config.url, "postgresql://localhost:5432/brainid");
        assert_eq!(config.username, "app");
        assert_eq!(config.password, "secret");
        let explicit = DataSourceConfig::from_lookup(lookup(vec![
            ("BRAINID_DATASOURCE_URL", "jdbc:postgresql://db:5433/name"),
            ("BRAINID_DATASOURCE_USERNAME", "app"),
            ("BRAINID_DATASOURCE_PASSWORD", "secret"),
        ]))
        .unwrap();
        assert_eq!(explicit.url, "postgresql://db:5433/name");
    }

    #[test]
    fn redis_url_percent_encodes_reserved_password_characters() {
        let encoded = encode_redis_password("p@ss:/#?% word");
        assert_eq!(encoded, "p%40ss%3A%2F%23%3F%25%20word");
        let url = format!("redis://:{encoded}@redis.example.com:6380/9");
        let parsed = url::Url::parse(&url).unwrap();
        assert_eq!(parsed.host_str(), Some("redis.example.com"));
        assert_eq!(parsed.port(), Some(6380));
        assert_eq!(parsed.password(), Some(encoded.as_str()));
    }

    #[test]
    fn redis_url_keeps_unreserved_password_characters() {
        assert_eq!(encode_redis_password("Az09-._~"), "Az09-._~");
    }

    #[test]
    fn redis_url_defaults_to_plaintext_localhost() {
        let url = redis_url_from_lookup(lookup(vec![])).unwrap();
        assert_eq!(url, "redis://localhost:6379/9");
    }

    #[test]
    fn redis_url_uses_rediss_when_tls_is_enabled() {
        for tls in ["true", "TRUE", "1"] {
            let url = redis_url_from_lookup(lookup(vec![
                ("BRAINID_REDIS_HOST", "redis.example.com"),
                ("BRAINID_REDIS_PORT", "6380"),
                ("BRAINID_REDIS_DATABASE", "2"),
                ("BRAINID_REDIS_PASSWORD", "p@ss:/#?% word"),
                ("BRAINID_REDIS_TLS", tls),
            ]))
            .unwrap();
            assert!(url.starts_with("rediss://"), "{url}");
            let parsed = url::Url::parse(&url).unwrap();
            assert_eq!(parsed.scheme(), "rediss");
            assert_eq!(parsed.host_str(), Some("redis.example.com"));
            assert_eq!(parsed.port(), Some(6380));
            assert_eq!(parsed.path(), "/2");
            assert_eq!(parsed.password(), Some("p%40ss%3A%2F%23%3F%25%20word"));
        }
    }

    #[test]
    fn redis_url_keeps_plaintext_when_tls_is_explicitly_disabled() {
        let url = redis_url_from_lookup(lookup(vec![
            ("BRAINID_REDIS_HOST", "redis.internal"),
            ("BRAINID_REDIS_TLS", "false"),
            ("BRAINID_REDIS_PASSWORD", "secret"),
        ]))
        .unwrap();
        assert_eq!(url, "redis://:secret@redis.internal:6379/9");
    }

    #[test]
    fn redis_url_accepts_an_ipv6_host() {
        let url = redis_url_from_lookup(lookup(vec![("BRAINID_REDIS_HOST", "::1")])).unwrap();
        assert_eq!(url, "redis://[::1]:6379/9");
        let bracketed =
            redis_url_from_lookup(lookup(vec![("BRAINID_REDIS_HOST", "[::1]")])).unwrap();
        assert_eq!(bracketed, "redis://[::1]:6379/9");
    }

    #[test]
    fn redis_url_rejects_invalid_settings() {
        for (name, value, expected) in [
            ("BRAINID_REDIS_HOST", "redis://broker", "BRAINID_REDIS_HOST"),
            ("BRAINID_REDIS_HOST", "host name", "BRAINID_REDIS_HOST"),
            ("BRAINID_REDIS_HOST", "redis:6379", "BRAINID_REDIS_HOST"),
            ("BRAINID_REDIS_HOST", "[zz]", "BRAINID_REDIS_HOST"),
            ("BRAINID_REDIS_PORT", "abc", "BRAINID_REDIS_PORT"),
            ("BRAINID_REDIS_PORT", "0", "BRAINID_REDIS_PORT"),
            ("BRAINID_REDIS_PORT", "70000", "BRAINID_REDIS_PORT"),
            ("BRAINID_REDIS_DATABASE", "-1", "BRAINID_REDIS_DATABASE"),
            ("BRAINID_REDIS_DATABASE", "db", "BRAINID_REDIS_DATABASE"),
            ("BRAINID_REDIS_TLS", "maybe", "BRAINID_REDIS_TLS"),
        ] {
            let error = redis_url_from_lookup(lookup(vec![(name, value)])).unwrap_err();
            assert!(error.contains(expected), "{name}={value}: {error}");
        }
    }
}
