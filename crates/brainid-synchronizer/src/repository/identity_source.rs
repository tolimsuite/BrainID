use async_trait::async_trait;
use brainid_communal::entity::identitysource::{
    IdentitySourceEntity, IdentitySourceEventRecordEntity, IdentitySourceSyncHistoryEntity,
    IdentitySourceSyncRecordEntity,
};
use brainid_support::exception::BrainIdException;

#[async_trait]
pub trait IdentitySourceRepository: Send + Sync {
    async fn find_by_enabled_is_true(&self) -> Result<Vec<IdentitySourceEntity>, BrainIdException>;

    async fn find_by_id(&self, id: &str) -> Result<Option<IdentitySourceEntity>, BrainIdException>;

    async fn find_by_code(
        &self,
        code: &str,
    ) -> Result<Option<IdentitySourceEntity>, BrainIdException>;

    async fn update_strategy_config(
        &self,
        id: &str,
        strategy_config: &str,
    ) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait IdentitySourceSyncHistoryRepository: Send + Sync {
    async fn save(
        &self,
        entity: IdentitySourceSyncHistoryEntity,
    ) -> Result<IdentitySourceSyncHistoryEntity, BrainIdException>;
}

#[async_trait]
pub trait IdentitySourceSyncRecordRepository: Send + Sync {
    async fn batch_save(
        &self,
        entities: Vec<IdentitySourceSyncRecordEntity>,
    ) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait IdentitySourceEventRecordRepository: Send + Sync {
    async fn batch_save(
        &self,
        entities: Vec<IdentitySourceEventRecordEntity>,
    ) -> Result<(), BrainIdException>;
}
