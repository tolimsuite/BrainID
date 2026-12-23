use async_trait::async_trait;
use brainid_support::exception::BrainIdException;

#[async_trait]
pub trait IdentitySourceEventListener: Send + Sync {
    async fn register(&self, id: &str) -> Result<(), BrainIdException>;

    async fn destroy(&self, id: &str) -> Result<(), BrainIdException>;

    async fn sync(&self, id: &str) -> Result<(), BrainIdException>;
}
