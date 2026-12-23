use chrono::{DateTime, Utc};

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct JwtRegisteredClient {
    pub id: String,
    pub code: String,
    pub client_id: String,
    pub client_name: String,
    pub client_id_issued_at: Option<DateTime<Utc>>,
    pub client_secret: Option<String>,
    pub client_secret_expires_at: Option<DateTime<Utc>>,
}
