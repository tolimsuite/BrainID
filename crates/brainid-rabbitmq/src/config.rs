use crate::error::RabbitMqError;

pub const ENV_HOST: &str = "BRAINID_RABBITMQ_HOST";
pub const ENV_PORT: &str = "BRAINID_RABBITMQ_PORT";
pub const ENV_USERNAME: &str = "BRAINID_RABBITMQ_USERNAME";
pub const ENV_PASSWORD: &str = "BRAINID_RABBITMQ_PASSWORD";
pub const ENV_VIRTUALHOST: &str = "BRAINID_RABBITMQ_VIRTUALHOST";

const DEFAULT_HOST: &str = "localhost";
const DEFAULT_PORT: u16 = 5672;
const DEFAULT_VIRTUAL_HOST: &str = "/";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RabbitMqConfig {
    pub host: String,
    pub port: u16,
    pub username: String,
    pub password: String,
    pub virtual_host: String,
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
        ]
        .into_iter()
        .any(|name| lookup(name).is_some_and(|value| !value.is_empty()));
        if !configured {
            return Ok(None);
        }
        let port = match lookup(ENV_PORT).filter(|value| !value.is_empty()) {
            Some(value) => value.trim().parse::<u16>().map_err(|_| {
                RabbitMqError::Config(format!("{ENV_PORT} is not a valid port: {value}"))
            })?,
            None => DEFAULT_PORT,
        };
        let host = lookup(ENV_HOST)
            .filter(|value| !value.is_empty())
            .unwrap_or_else(|| DEFAULT_HOST.to_string());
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
        }))
    }

    pub fn amqp_uri(&self) -> String {
        let host = if self.host.contains(':') && !self.host.starts_with('[') {
            format!("[{}]", self.host)
        } else {
            self.host.clone()
        };
        format!(
            "amqp://{}:{}@{}:{}/{}",
            urlencoding::encode(&self.username),
            urlencoding::encode(&self.password),
            host,
            self.port,
            urlencoding::encode(&self.virtual_host)
        )
    }
}

#[cfg(test)]
mod tests {
    use super::{ENV_HOST, ENV_PASSWORD, ENV_PORT, ENV_USERNAME, ENV_VIRTUALHOST, RabbitMqConfig};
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
        };
        assert_eq!(config.amqp_uri(), "amqp://brainid:brainid@[::1]:5672/%2F");
    }
}
