use std::sync::Arc;

use brainid_application_core::AbstractApplicationService;
use brainid_application_core::exception::{
    app_config_not_exist_exception, app_not_exist_exception,
};
use brainid_application_core::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppFormConfigRepository,
    AppGroupAssociationRepository, AppRepository,
};
use brainid_communal::entity::app::po::AppFormConfigPO;
use brainid_support::exception::BrainIdException;

use crate::model::FormProtocolConfig;

pub struct AbstractFormApplicationService {
    core: AbstractApplicationService,
    app_form_config_repository: Arc<dyn AppFormConfigRepository>,
    app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
}

impl AbstractFormApplicationService {
    pub fn new(
        app_repository: Arc<dyn AppRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_form_config_repository: Arc<dyn AppFormConfigRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
    ) -> Self {
        Self {
            core: AbstractApplicationService::new(
                app_account_repository,
                app_group_association_repository,
                app_repository,
            ),
            app_form_config_repository,
            app_access_policy_repository,
        }
    }

    pub fn core(&self) -> &AbstractApplicationService {
        &self.core
    }

    pub fn app_form_config_repository(&self) -> &Arc<dyn AppFormConfigRepository> {
        &self.app_form_config_repository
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
        self.app_form_config_repository
            .delete_by_app_id(app_id)
            .await
    }

    pub async fn get_protocol_config(
        &self,
        app_code: &str,
    ) -> Result<FormProtocolConfig, BrainIdException> {
        let config_po = self
            .app_form_config_repository
            .find_by_app_code(app_code)
            .await?
            .ok_or_else(app_not_exist_exception)?;
        protocol_config_from_po(&config_po)
    }
}

fn required_field(value: Option<String>) -> Result<String, BrainIdException> {
    value.ok_or_else(app_config_not_exist_exception)
}

fn protocol_config_from_po(po: &AppFormConfigPO) -> Result<FormProtocolConfig, BrainIdException> {
    Ok(FormProtocolConfig {
        app_id: required_field(po.entity.app_id.clone())?,
        app_name: required_field(po.app_name.clone())?,
        client_id: required_field(po.client_id.clone())?,
        client_secret: required_field(po.client_secret.clone())?,
        app_code: required_field(po.app_code.clone())?,
        app_template: required_field(po.app_template.clone())?,
        login_url: po.entity.login_url.clone(),
        username_field: po.entity.username_field.clone(),
        password_field: po.entity.password_field.clone(),
        username_encrypt_type: po.entity.username_encrypt_type,
        username_encrypt_key: po.entity.username_encrypt_key.clone(),
        password_encrypt_type: po.entity.password_encrypt_type,
        password_encrypt_key: po.entity.password_encrypt_key.clone(),
        submit_type: po.entity.submit_type,
        other_field: po.entity.other_field.clone(),
        configured: po.configured,
    })
}
