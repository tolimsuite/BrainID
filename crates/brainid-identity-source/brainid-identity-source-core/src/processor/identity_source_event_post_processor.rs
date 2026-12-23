use async_trait::async_trait;
use brainid_support::exception::BrainIdException;

use crate::processor::modal::IdentitySourceEventProcessData;

#[async_trait]
pub trait IdentitySourceEventPostProcessor: Send + Sync {
    async fn process(&self, data: &IdentitySourceEventProcessData) -> Result<(), BrainIdException>;
}
