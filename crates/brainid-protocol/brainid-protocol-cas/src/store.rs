use std::time::Duration;

use async_trait::async_trait;

use crate::error::CasError;

#[async_trait]
pub trait CasTicketStore: Send + Sync {
    async fn set(&self, key: &str, value: &str, ttl: Duration) -> Result<(), CasError>;
    async fn get(&self, key: &str) -> Result<Option<String>, CasError>;
    async fn get_and_delete(&self, key: &str) -> Result<Option<String>, CasError>;
    async fn delete(&self, key: &str) -> Result<(), CasError>;
}
