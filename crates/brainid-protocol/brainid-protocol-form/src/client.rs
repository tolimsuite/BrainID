use brainid_protocol_core::registered_client::{RegisteredClient, RegisteredClientRepository};
use chrono::{DateTime, Utc};

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct FormRegisteredClient {
    pub id: String,
    pub code: String,
    pub client_id: String,
    pub client_name: String,
    pub client_id_issued_at: Option<DateTime<Utc>>,
    pub client_secret: Option<String>,
    pub client_secret_expires_at: Option<DateTime<Utc>>,
}

impl FormRegisteredClient {
    pub fn new(
        id: impl Into<String>,
        code: impl Into<String>,
        client_id: impl Into<String>,
        client_name: impl Into<String>,
    ) -> Self {
        Self {
            id: id.into(),
            code: code.into(),
            client_id: client_id.into(),
            client_name: client_name.into(),
            client_id_issued_at: None,
            client_secret: None,
            client_secret_expires_at: None,
        }
    }
}

impl RegisteredClient for FormRegisteredClient {
    fn id(&self) -> &str {
        &self.id
    }

    fn code(&self) -> &str {
        &self.code
    }

    fn client_id(&self) -> &str {
        &self.client_id
    }

    fn client_name(&self) -> &str {
        &self.client_name
    }

    fn client_id_issued_at(&self) -> Option<DateTime<Utc>> {
        self.client_id_issued_at
    }

    fn client_secret(&self) -> Option<&str> {
        self.client_secret.as_deref()
    }

    fn client_secret_expires_at(&self) -> Option<DateTime<Utc>> {
        self.client_secret_expires_at
    }
}

pub trait FormRegisteredClientRepository: RegisteredClientRepository<FormRegisteredClient> {}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn exposes_registered_client_fields() {
        let client = FormRegisteredClient::new("app-id", "app-code", "client-id", "App");
        assert_eq!(client.id(), "app-id");
        assert_eq!(client.code(), "app-code");
        assert_eq!(client.client_id(), "client-id");
        assert_eq!(client.client_name(), "App");
        assert!(client.client_secret().is_none());
    }
}
