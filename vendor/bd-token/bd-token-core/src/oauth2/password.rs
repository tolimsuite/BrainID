use async_trait::async_trait;

use crate::error::BdTokenResult;

#[async_trait]
pub trait PasswordVerifier: Send + Sync {
    async fn verify_password(&self, username: &str, password: &str) -> BdTokenResult<()>;
}
