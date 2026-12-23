use std::sync::Arc;

use brainid_application_core::AbstractCertApplicationService;
use brainid_application_core::exception::{
    app_cert_not_exist_exception, app_config_not_exist_exception, app_not_exist_exception,
};
use brainid_application_core::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppCertRepository,
    AppGroupAssociationRepository, AppRepository, AppSamlConfigRepository,
};
use brainid_communal::entity::app::AppCertEntity;
use brainid_communal::entity::app::po::AppSamlConfigPO;
use brainid_communal::enums::app::AppCertUsingType;
use brainid_support::exception::BrainIdException;

use crate::model::SamlProtocolConfig;

pub struct AbstractSamlApplicationService {
    cert: AbstractCertApplicationService,
    app_saml_config_repository: Arc<dyn AppSamlConfigRepository>,
}

impl AbstractSamlApplicationService {
    pub fn new(
        app_saml_config_repository: Arc<dyn AppSamlConfigRepository>,
        app_cert_repository: Arc<dyn AppCertRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
        app_repository: Arc<dyn AppRepository>,
    ) -> Self {
        Self {
            cert: AbstractCertApplicationService::new(
                app_cert_repository,
                app_group_association_repository,
                app_account_repository,
                app_access_policy_repository,
                app_repository,
            ),
            app_saml_config_repository,
        }
    }

    pub fn cert(&self) -> &AbstractCertApplicationService {
        &self.cert
    }

    pub fn app_saml_config_repository(&self) -> &Arc<dyn AppSamlConfigRepository> {
        &self.app_saml_config_repository
    }

    pub async fn delete(&self, app_id: &str) -> Result<(), BrainIdException> {
        let core = self.cert.core();
        core.app_repository().delete_by_id(app_id).await?;
        core.app_account_repository()
            .delete_all_by_app_id(app_id)
            .await?;
        self.cert
            .app_access_policy_repository()
            .delete_all_by_app_id(app_id)
            .await?;
        self.app_saml_config_repository
            .delete_by_app_id(app_id)
            .await?;
        self.cert
            .app_cert_repository()
            .delete_by_app_id(app_id)
            .await
    }

    pub async fn get_protocol_config(
        &self,
        app_code: &str,
    ) -> Result<SamlProtocolConfig, BrainIdException> {
        let config_po = self
            .app_saml_config_repository
            .find_by_app_code(app_code)
            .await?
            .ok_or_else(app_not_exist_exception)?;
        let app_id = required_field(config_po.entity.app_id.clone())?;
        let signing_cert = self
            .cert
            .app_cert_repository()
            .find_by_app_id_and_using_type(&app_id, AppCertUsingType::SamlSigning)
            .await?
            .ok_or_else(app_cert_not_exist_exception)?;
        protocol_config_from_po(&config_po, &signing_cert)
    }
}

fn required_field(value: Option<String>) -> Result<String, BrainIdException> {
    value.ok_or_else(app_config_not_exist_exception)
}

fn protocol_config_from_po(
    po: &AppSamlConfigPO,
    signing_cert: &AppCertEntity,
) -> Result<SamlProtocolConfig, BrainIdException> {
    Ok(SamlProtocolConfig {
        app_id: required_field(po.entity.app_id.clone())?,
        client_id: required_field(po.client_id.clone())?,
        app_name: required_field(po.app_name.clone())?,
        client_secret: required_field(po.client_secret.clone())?,
        app_code: required_field(po.app_code.clone())?,
        app_template: required_field(po.app_template.clone())?,
        sp_entity_id: po.entity.sp_entity_id.clone(),
        acs_url: po.entity.acs_url.clone(),
        name_id_format: po.entity.name_id_format,
        name_id_value_type: po.entity.name_id_value_type,
        assertion_time_to_live: po.entity.assertion_time_to_live,
        sign_assertion: po.entity.sign_assertion,
        slo_url: po.entity.slo_url.clone(),
        sp_signing_certificate: po.entity.sp_signing_certificate.clone(),
        require_signed_requests: po.entity.require_signed_requests,
        encrypt_assertion: po.entity.encrypt_assertion,
        sp_encryption_certificate: po.entity.sp_encryption_certificate.clone(),
        signing_private_key: signing_cert.private_key.clone(),
        signing_certificate: signing_cert.cert.clone(),
        configured: po.configured,
    })
}
