use std::sync::Arc;

use brainid_application_core::AbstractApplicationService;
use brainid_application_core::exception::{
    app_config_not_exist_exception, app_not_exist_exception,
};
use brainid_application_core::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppCasConfigRepository,
    AppGroupAssociationRepository, AppRepository,
};
use brainid_communal::entity::app::po::AppCasConfigPO;
use brainid_support::exception::BrainIdException;

use crate::model::CasProtocolConfig;

pub struct AbstractCasApplicationService {
    core: AbstractApplicationService,
    app_cas_config_repository: Arc<dyn AppCasConfigRepository>,
    app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
}

impl AbstractCasApplicationService {
    pub fn new(
        app_cas_config_repository: Arc<dyn AppCasConfigRepository>,
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_repository: Arc<dyn AppRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
    ) -> Self {
        Self {
            core: AbstractApplicationService::new(
                app_account_repository,
                app_group_association_repository,
                app_repository,
            ),
            app_cas_config_repository,
            app_access_policy_repository,
        }
    }

    pub fn core(&self) -> &AbstractApplicationService {
        &self.core
    }

    pub fn app_cas_config_repository(&self) -> &Arc<dyn AppCasConfigRepository> {
        &self.app_cas_config_repository
    }

    pub fn app_access_policy_repository(&self) -> &Arc<dyn AppAccessPolicyRepository> {
        &self.app_access_policy_repository
    }

    pub async fn delete(&self, app_id: &str) -> Result<(), BrainIdException> {
        self.core.app_repository().delete_by_id(app_id).await?;
        self.core
            .app_account_repository()
            .delete_all_by_app_id(app_id)
            .await?;
        self.app_access_policy_repository
            .delete_all_by_app_id(app_id)
            .await?;
        self.app_cas_config_repository
            .delete_by_app_id(app_id)
            .await
    }

    pub async fn get_protocol_config(
        &self,
        app_code: &str,
    ) -> Result<CasProtocolConfig, BrainIdException> {
        let config_po = self
            .app_cas_config_repository
            .find_by_app_code(app_code)
            .await?
            .ok_or_else(app_not_exist_exception)?;
        protocol_config_from_po(&config_po)
    }
}

fn required_field(value: Option<String>) -> Result<String, BrainIdException> {
    value.ok_or_else(app_config_not_exist_exception)
}

fn protocol_config_from_po(po: &AppCasConfigPO) -> Result<CasProtocolConfig, BrainIdException> {
    Ok(CasProtocolConfig {
        app_id: required_field(po.entity.app_id.clone())?,
        app_name: required_field(po.app_name.clone())?,
        client_id: required_field(po.client_id.clone())?,
        client_secret: required_field(po.client_secret.clone())?,
        app_code: required_field(po.app_code.clone())?,
        app_template: required_field(po.app_template.clone())?,
        service_urls: po.entity.service_urls.clone(),
        ticket_time_to_live: po.entity.ticket_time_to_live,
        pgt_time_to_live: po.entity.pgt_time_to_live,
        configured: po.configured,
    })
}
