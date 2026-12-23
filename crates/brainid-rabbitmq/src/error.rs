#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum RabbitMqError {
    #[error("{0}")]
    Json(String),
    #[error("{0}")]
    Transport(String),
    #[error("invalid RabbitMQ configuration: {0}")]
    Config(String),
}

impl From<serde_json::Error> for RabbitMqError {
    fn from(error: serde_json::Error) -> Self {
        Self::Json(error.to_string())
    }
}
