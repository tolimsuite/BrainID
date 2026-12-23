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
        format!("redis://:{password}@{host}:{port}/{database}")
    }
}

pub fn listen_port(default: u16) -> u16 {
    brainid_support::config::var("PORT")
        .ok()
        .and_then(|value| value.parse().ok())
        .unwrap_or(default)
}
