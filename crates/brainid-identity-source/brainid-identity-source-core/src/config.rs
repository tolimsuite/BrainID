use async_trait::async_trait;
use brainid_support::exception::BrainIdException;
use serde::Serialize;
use serde::de::DeserializeOwned;

pub trait IdentitySourceConfig: Serialize + DeserializeOwned + Send + Sync + 'static {}

#[async_trait]
pub trait IdentitySourceConfigValidator<C: IdentitySourceConfig>: Send + Sync {
    async fn validate(&self, config: &C) -> Result<bool, BrainIdException>;
}
