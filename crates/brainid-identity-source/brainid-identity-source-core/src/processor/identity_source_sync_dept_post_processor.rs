use async_trait::async_trait;
use brainid_communal::enums::TriggerType;
use brainid_support::exception::BrainIdException;
use chrono::{DateTime, Utc};

use crate::domain::Dept;

#[async_trait]
pub trait IdentitySourceSyncDeptPostProcessor: Send + Sync {
    async fn process(
        &self,
        batch: &str,
        identity_source_id: &str,
        dept_list: &[Dept],
        start_time: DateTime<Utc>,
        trigger_type: TriggerType,
    ) -> Result<(), BrainIdException>;
}
