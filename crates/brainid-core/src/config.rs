#[derive(Debug, Clone)]
pub struct DataSourceConfig {
    pub url: String,
    pub username: String,
    pub password: String,
}

impl DataSourceConfig {
    pub fn from_env() -> Self {
        let jdbc = brainid_support::config::var("BRAINID_DATASOURCE_URL")
            .unwrap_or_else(|_| "jdbc:postgresql://localhost:5432/brainid".to_string());
        Self {
            url: jdbc_to_postgres_url(&jdbc),
            username: brainid_support::config::var("BRAINID_DATASOURCE_USERNAME")
                .unwrap_or_else(|_| "brainid".to_string()),
            password: brainid_support::config::var("BRAINID_DATASOURCE_PASSWORD")
                .unwrap_or_else(|_| "brainid".to_string()),
        }
    }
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
