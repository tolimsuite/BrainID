use chrono::{DateTime, Utc};

pub trait RegisteredClient {
    fn id(&self) -> &str;
    fn code(&self) -> &str;
    fn client_id(&self) -> &str;
    fn client_name(&self) -> &str;
    fn client_id_issued_at(&self) -> Option<DateTime<Utc>>;
    fn client_secret(&self) -> Option<&str>;
    fn client_secret_expires_at(&self) -> Option<DateTime<Utc>>;
}

pub trait RegisteredClientRepository<T: RegisteredClient> {
    fn save(&mut self, client: T);
    fn find_by_id(&self, id: &str) -> Option<T>;
    fn find_by_client_id(&self, client_id: &str) -> Option<T>;
}
