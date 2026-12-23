use async_trait::async_trait;
use brainid_application_core::ApplicationService;
use brainid_support::exception::BrainIdException;

use crate::model::FormProtocolConfig;

#[async_trait]
pub trait FormApplicationService: ApplicationService {
    async fn get_protocol_config(
        &self,
        app_code: &str,
    ) -> Result<FormProtocolConfig, BrainIdException>;
}
