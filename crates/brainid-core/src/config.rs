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
    let host = brainid_support::config::var("BRAINID_REDIS_HOST")
        .unwrap_or_else(|_| "localhost".to_string());
    let port =
        brainid_support::config::var("BRAINID_REDIS_PORT").unwrap_or_else(|_| "6379".to_string());
    let database =
        brainid_support::config::var("BRAINID_REDIS_DATABASE").unwrap_or_else(|_| "9".to_string());
    let password = brainid_support::config::var("BRAINID_REDIS_PASSWORD").unwrap_or_default();
    if password.is_empty() {
        format!("redis://{host}:{port}/{database}")
    } else {
        format!(
            "redis://:{}@{host}:{port}/{database}",
            encode_redis_password(&password)
        )
    }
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
}
