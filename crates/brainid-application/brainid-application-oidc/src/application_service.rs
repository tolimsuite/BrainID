use async_trait::async_trait;
use brainid_application_core::ApplicationService;
use brainid_support::exception::BrainIdException;

use crate::model::OidcProtocolConfig;

#[async_trait]
pub trait OidcApplicationService: ApplicationService {
    async fn get_protocol_config(
        &self,
        app_code: &str,
    ) -> Result<OidcProtocolConfig, BrainIdException>;
}
