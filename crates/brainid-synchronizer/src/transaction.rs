use async_trait::async_trait;
use brainid_support::exception::BrainIdException;

#[async_trait]
pub trait Transaction: Send + Sync {
    async fn commit(&mut self) -> Result<(), BrainIdException>;

    async fn rollback(&mut self) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait TransactionManager: Send + Sync {
    async fn begin(&self) -> Result<Box<dyn Transaction>, BrainIdException>;
}
