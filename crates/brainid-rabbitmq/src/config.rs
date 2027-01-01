use crate::error::RabbitMqError;

pub const ENV_HOST: &str = "BRAINID_RABBITMQ_HOST";
pub const ENV_PORT: &str = "BRAINID_RABBITMQ_PORT";
pub const ENV_USERNAME: &str = "BRAINID_RABBITMQ_USERNAME";
pub const ENV_PASSWORD: &str = "BRAINID_RABBITMQ_PASSWORD";
pub const ENV_VIRTUALHOST: &str = "BRAINID_RABBITMQ_VIRTUALHOST";
pub const ENV_TLS: &str = "BRAINID_RABBITMQ_TLS";

const DEFAULT_HOST: &str = "localhost";
const DEFAULT_PORT: u16 = 5672;
const DEFAULT_TLS_PORT: u16 = 5671;
const DEFAULT_VIRTUAL_HOST: &str = "/";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RabbitMqConfig {
    pub host: String,
    pub port: u16,
    pub username: String,
    pub password: String,
    pub virtual_host: String,
    /// When true the broker is reached over `amqps://` with the default rustls client
    /// configuration (system trust store, certificate and hostname verification).
    pub tls: bool,
}

impl RabbitMqConfig {
    pub fn from_env_if_configured() -> Result<Option<Self>, RabbitMqError> {
        Self::from_lookup(|name| brainid_support::config::var(name).ok())
    }

    pub fn from_lookup(
        lookup: impl Fn(&str) -> Option<String>,
    ) -> Result<Option<Self>, RabbitMqError> {
        let configured = [
            ENV_HOST,
            ENV_PORT,
            ENV_USERNAME,
            ENV_PASSWORD,
            ENV_VIRTUALHOST,
            ENV_TLS,
        ]
        .into_iter()
        .any(|name| lookup(name).is_some_and(|value| !value.is_empty()));
        if !configured {
            return Ok(None);
        }
        let tls = match lookup(ENV_TLS).map(|value| value.trim().to_ascii_lowercase()) {
            None => false,
            Some(value) if value.is_empty() => false,
            Some(value) if matches!(value.as_str(), "true" | "1") => true,
            Some(value) if matches!(value.as_str(), "false" | "0") => false,
            Some(value) => {
                return Err(RabbitMqError::Config(format!(
                    "{ENV_TLS} must be true or false, got {value:?}"
                )));
            }
        };
        let port = match lookup(ENV_PORT).filter(|value| !value.trim().is_empty()) {
            Some(value) => {
                let port = value.trim().parse::<u16>().map_err(|_| {
                    RabbitMqError::Config(format!("{ENV_PORT} is not a valid port: {value}"))
                })?;
                if port == 0 {
                    return Err(RabbitMqError::Config(format!(
                        "{ENV_PORT} must be between 1 and 65535"
                    )));
                }
                port
            }
            None if tls => DEFAULT_TLS_PORT,
            None => DEFAULT_PORT,
        };
        let host = lookup(ENV_HOST)
            .filter(|value| !value.trim().is_empty())
            .unwrap_or_else(|| DEFAULT_HOST.to_string());
        let host = normalize_host(&host)?;
        let username = lookup(ENV_USERNAME)
            .filter(|value| !value.is_empty())
            .ok_or_else(|| RabbitMqError::Config(format!("{ENV_USERNAME} must be configured")))?;
        let password = lookup(ENV_PASSWORD)
            .filter(|value| !value.is_empty())
            .ok_or_else(|| RabbitMqError::Config(format!("{ENV_PASSWORD} must be configured")))?;
        let virtual_host = lookup(ENV_VIRTUALHOST)
            .filter(|value| !value.is_empty())
            .unwrap_or_else(|| DEFAULT_VIRTUAL_HOST.to_string());
        Ok(Some(Self {
            host,
            port,
            username,
            password,
            virtual_host,
            tls,
        }))
    }

    pub fn amqp_uri(&self) -> String {
        let scheme = if self.tls { "amqps" } else { "amqp" };
        let host = if self.host.contains(':') && !self.host.starts_with('[') {
            format!("[{}]", self.host)
        } else {
            self.host.clone()
        };
        format!(
            "{scheme}://{}:{}@{}:{}/{}",
            urlencoding::encode(&self.username),
            urlencoding::encode(&self.password),
            host,
            self.port,
            urlencoding::encode(&self.virtual_host)
        )
    }
}

fn normalize_host(host: &str) -> Result<String, RabbitMqError> {
    let trimmed = host.trim();
    if trimmed.is_empty()
        || trimmed
            .chars()
            .any(|c| c.is_whitespace() || matches!(c, '/' | '@' | '?' | '#' | '\\'))
    {
        return Err(RabbitMqError::Config(format!(
            "{ENV_HOST} must be a bare hostname or IP address, got {host:?}"
        )));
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
            return Err(RabbitMqError::Config(format!(
                "{ENV_HOST} contains an invalid IPv6 literal: {host:?}"
            )));
        }
        return Ok(trimmed.to_string());
    }
    if trimmed.contains(':') {
        if !trimmed
            .chars()
            .all(|c| c.is_ascii_hexdigit() || c == ':' || c == '.')
        {
            return Err(RabbitMqError::Config(format!(
                "{ENV_HOST} must not include a scheme or port: {host:?}"
            )));
        }
        return Ok(format!("[{trimmed}]"));
    }
    if !trimmed
        .chars()
        .all(|c| c.is_ascii_alphanumeric() || matches!(c, '.' | '-' | '_'))
    {
        return Err(RabbitMqError::Config(format!(
            "{ENV_HOST} must be a bare hostname or IP address, got {host:?}"
        )));
    }
    Ok(trimmed.to_string())
}

#[cfg(test)]
mod tests {
    use super::{
        ENV_HOST, ENV_PASSWORD, ENV_PORT, ENV_TLS, ENV_USERNAME, ENV_VIRTUALHOST, RabbitMqConfig,
    };
    use crate::error::RabbitMqError;

    fn lookup(entries: Vec<(&str, &str)>) -> impl Fn(&str) -> Option<String> {
        move |name| {
            entries
                .iter()
                .find(|(entry, _)| *entry == name)
                .map(|(_, value)| (*value).to_string())
        }
    }

    #[test]
    fn missing_environment_keeps_the_publisher_disabled() {
        assert_eq!(RabbitMqConfig::from_lookup(|_| None).unwrap(), None);
        assert_eq!(
            RabbitMqConfig::from_lookup(lookup(vec![(ENV_HOST, ""), (ENV_PORT, "")])).unwrap(),
            None
        );
    }

    #[test]
    fn explicit_host_defaults_only_non_secret_connection_settings() {
        let config = RabbitMqConfig::from_lookup(lookup(vec![
            (ENV_HOST, "broker"),
            (ENV_USERNAME, "app"),
            (ENV_PASSWORD, "secret"),
        ]))
        .unwrap()
        .unwrap();
        assert_eq!(config.host, "broker");
        assert_eq!(config.port, 5672);
        assert_eq!(config.username, "app");
        assert_eq!(config.password, "secret");
        assert_eq!(config.virtual_host, "/");
    }

    #[test]
    fn configured_rabbitmq_requires_an_explicit_username_and_password() {
        for entries in [
            vec![(ENV_HOST, "broker")],
            vec![(ENV_HOST, "broker"), (ENV_PASSWORD, "secret")],
            vec![
                (ENV_HOST, "broker"),
                (ENV_USERNAME, ""),
                (ENV_PASSWORD, "secret"),
            ],
        ] {
            let error = RabbitMqConfig::from_lookup(lookup(entries)).unwrap_err();
            assert!(
                matches!(&error, RabbitMqError::Config(message) if message.contains(ENV_USERNAME)),
                "{error}"
            );
        }
        for entries in [
            vec![(ENV_HOST, "broker"), (ENV_USERNAME, "app")],
            vec![
                (ENV_HOST, "broker"),
                (ENV_USERNAME, "app"),
                (ENV_PASSWORD, ""),
            ],
        ] {
            let error = RabbitMqConfig::from_lookup(lookup(entries)).unwrap_err();
            assert!(
                matches!(&error, RabbitMqError::Config(message) if message.contains(ENV_PASSWORD)),
                "{error}"
            );
        }
    }

    #[test]
    fn reads_all_standard_legacy_rabbitmq_settings() {
        let config = RabbitMqConfig::from_lookup(lookup(vec![
            (ENV_HOST, "rabbitmq.internal"),
            (ENV_PORT, "5673"),
            (ENV_USERNAME, "app"),
            (ENV_PASSWORD, "secret"),
            (ENV_VIRTUALHOST, "brainid"),
        ]))
        .unwrap()
        .unwrap();
        assert_eq!(config.host, "rabbitmq.internal");
        assert_eq!(config.port, 5673);
        assert_eq!(config.username, "app");
        assert_eq!(config.password, "secret");
        assert_eq!(config.virtual_host, "brainid");
    }

    #[test]
    fn rejects_a_non_numeric_port() {
        let error = RabbitMqConfig::from_lookup(lookup(vec![
            (ENV_HOST, "broker"),
            (ENV_PORT, "abc"),
            (ENV_USERNAME, "app"),
            (ENV_PASSWORD, "secret"),
        ]))
        .unwrap_err();
        assert!(matches!(error, RabbitMqError::Config(message) if message.contains("abc")));
    }

    #[test]
    fn amqp_uri_percent_encodes_credentials_and_the_default_virtual_host() {
        let config = RabbitMqConfig {
            host: "localhost".to_string(),
            port: 5672,
            username: "user@example".to_string(),
            password: "p@ss/w:d".to_string(),
            virtual_host: "/".to_string(),
            tls: false,
        };
        assert_eq!(
            config.amqp_uri(),
            "amqp://user%40example:p%40ss%2Fw%3Ad@localhost:5672/%2F"
        );
        let team = RabbitMqConfig {
            virtual_host: "/team a".to_string(),
            ..config
        };
        assert_eq!(
            team.amqp_uri(),
            "amqp://user%40example:p%40ss%2Fw%3Ad@localhost:5672/%2Fteam%20a"
        );
    }

    #[test]
    fn amqp_uri_brackets_an_ipv6_host() {
        let config = RabbitMqConfig {
            host: "::1".to_string(),
            port: 5672,
            username: "brainid".to_string(),
            password: "brainid".to_string(),
            virtual_host: "/".to_string(),
            tls: false,
        };
        assert_eq!(config.amqp_uri(), "amqp://brainid:brainid@[::1]:5672/%2F");
    }

    #[test]
    fn tls_enabled_uses_amqps_and_the_default_tls_port() {
        let config = RabbitMqConfig::from_lookup(lookup(vec![
            (ENV_HOST, "broker.example.com"),
            (ENV_USERNAME, "app"),
            (ENV_PASSWORD, "secret"),
            (ENV_TLS, "true"),
        ]))
        .unwrap()
        .unwrap();
        assert!(config.tls);
        assert_eq!(config.port, 5671);
        assert_eq!(
            config.amqp_uri(),
            "amqps://app:secret@broker.example.com:5671/%2F"
        );
    }

    #[test]
    fn tls_enabled_respects_an_explicit_port() {
        for tls in ["TRUE", "1"] {
            let config = RabbitMqConfig::from_lookup(lookup(vec![
                (ENV_HOST, "broker"),
                (ENV_PORT, "5673"),
                (ENV_USERNAME, "app"),
                (ENV_PASSWORD, "secret"),
                (ENV_TLS, tls),
            ]))
            .unwrap()
            .unwrap();
            assert!(config.tls);
            assert_eq!(config.port, 5673);
            assert!(
                config
                    .amqp_uri()
                    .starts_with("amqps://app:secret@broker:5673/")
            );
        }
    }

    #[test]
    fn tls_can_be_disabled_explicitly_and_invalid_values_are_rejected() {
        let config = RabbitMqConfig::from_lookup(lookup(vec![
            (ENV_HOST, "broker"),
            (ENV_USERNAME, "app"),
            (ENV_PASSWORD, "secret"),
            (ENV_TLS, "false"),
        ]))
        .unwrap()
        .unwrap();
        assert!(!config.tls);
        assert_eq!(config.port, 5672);
        assert!(config.amqp_uri().starts_with("amqp://"));

        for invalid in ["maybe", "yes"] {
            let error = RabbitMqConfig::from_lookup(lookup(vec![
                (ENV_HOST, "broker"),
                (ENV_USERNAME, "app"),
                (ENV_PASSWORD, "secret"),
                (ENV_TLS, invalid),
            ]))
            .unwrap_err();
            assert!(
                matches!(&error, RabbitMqError::Config(message) if message.contains(ENV_TLS)),
                "{error}"
            );
        }
    }

    #[test]
    fn rejects_invalid_host_and_port_values() {
        for host in ["amqp://broker", "broker:5672", "broker name", "[zz]"] {
            let error = RabbitMqConfig::from_lookup(lookup(vec![
                (ENV_HOST, host),
                (ENV_USERNAME, "app"),
                (ENV_PASSWORD, "secret"),
            ]))
            .unwrap_err();
            assert!(
                matches!(&error, RabbitMqError::Config(message) if message.contains(ENV_HOST)),
                "{host}: {error}"
            );
        }
        for port in ["0", "70000"] {
            let error = RabbitMqConfig::from_lookup(lookup(vec![
                (ENV_HOST, "broker"),
                (ENV_PORT, port),
                (ENV_USERNAME, "app"),
                (ENV_PASSWORD, "secret"),
            ]))
            .unwrap_err();
            assert!(
                matches!(&error, RabbitMqError::Config(message) if message.contains(ENV_PORT)),
                "{port}: {error}"
            );
        }
    }

    #[test]
    fn ipv6_hosts_are_validated_and_bracketed() {
        for host in ["::1", "[::1]", "2001:db8::1"] {
            let config = RabbitMqConfig::from_lookup(lookup(vec![
                (ENV_HOST, host),
                (ENV_USERNAME, "app"),
                (ENV_PASSWORD, "secret"),
            ]))
            .unwrap()
            .unwrap();
            assert!(
                config.amqp_uri().contains("@["),
                "{host}: {}",
                config.amqp_uri()
            );
        }
    }
}
