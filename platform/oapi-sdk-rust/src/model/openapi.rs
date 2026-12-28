use serde::{Deserialize, Serialize};
use serde_json::Map;
use serde_json::Value;

pub type QueryParams = Map<String, Value>;

/// Access token returned by the BrainID Open API.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct AccessToken {
    pub access_token: String,
    pub expires_in: u64,
    pub expires_at_unix: u64,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub enum OpenApiAuth {
    #[default]
    App,
    User,
    None,
}

impl OpenApiAuth {
    pub fn parse(value: &str) -> Option<Self> {
        match value.trim().to_ascii_lowercase().as_str() {
            "app" => Some(Self::App),
            "user" => Some(Self::User),
            "none" => Some(Self::None),
            _ => None,
        }
    }
}
