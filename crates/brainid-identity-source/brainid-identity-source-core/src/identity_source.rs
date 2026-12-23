use async_trait::async_trait;
use brainid_communal::enums::TriggerType;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde_json::Value;

use crate::config::IdentitySourceConfig;
use crate::event::EventRequest;

#[async_trait]
pub trait IdentitySource<C: IdentitySourceConfig>: Send + Sync {
    fn id(&self) -> &str;

    fn name(&self) -> &str;

    fn config(&self) -> &C;

    async fn sync(&self, trigger_type: TriggerType) -> Result<(), BrainIdException>;

    async fn event(&self, _request: &EventRequest, _body: &str) -> Result<Value, BrainIdException> {
        Err(BrainIdException::new(Messages::get0(
            "error.identity_source.not_implemented",
        )))
    }
}
