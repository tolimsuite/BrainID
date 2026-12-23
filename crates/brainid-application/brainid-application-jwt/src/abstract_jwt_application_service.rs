use std::sync::Arc;

use brainid_application_core::AbstractCertApplicationService;
use brainid_application_core::exception::{
    app_cert_not_exist_exception, app_config_not_exist_exception, app_not_exist_exception,
};
use brainid_application_core::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppCertRepository,
    AppGroupAssociationRepository, AppJwtConfigRepository, AppRepository,
};
use brainid_communal::entity::app::po::AppJwtConfigPO;
use brainid_communal::enums::app::AppCertUsingType;
use brainid_support::exception::BrainIdException;

use crate::model::JwtProtocolConfig;

pub struct AbstractJwtApplicationService {
    cert: AbstractCertApplicationService,
    app_jwt_config_repository: Arc<dyn AppJwtConfigRepository>,
}

impl AbstractJwtApplicationService {
    pub fn new(
        app_jwt_config_repository: Arc<dyn AppJwtConfigRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_cert_repository: Arc<dyn AppCertRepository>,
        app_repository: Arc<dyn AppRepository>,
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
    ) -> Self {
        Self {
            cert: AbstractCertApplicationService::new(
                app_cert_repository,
                app_group_association_repository,
                app_account_repository,
                app_access_policy_repository,
                app_repository,
            ),
            app_jwt_config_repository,
        }
    }

    pub fn cert(&self) -> &AbstractCertApplicationService {
        &self.cert
    }

    pub fn app_jwt_config_repository(&self) -> &Arc<dyn AppJwtConfigRepository> {
        &self.app_jwt_config_repository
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
        self.app_jwt_config_repository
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
    ) -> Result<JwtProtocolConfig, BrainIdException> {
        let config_po = self
            .app_jwt_config_repository
            .find_by_app_code(app_code)
            .await?
            .ok_or_else(app_not_exist_exception)?;
        let app_id = required_field(config_po.entity.app_id.clone())?;
        let cert = self
            .cert
            .app_cert_repository()
            .find_by_app_id_and_using_type(&app_id, AppCertUsingType::JwtEncrypt)
            .await?
            .ok_or_else(app_cert_not_exist_exception)?;
        protocol_config_from_po(&config_po, &cert)
    }
}

fn required_field(value: Option<String>) -> Result<String, BrainIdException> {
    value.ok_or_else(app_config_not_exist_exception)
}

fn default_if_blank(primary: Option<&str>, fallback: Option<&str>) -> Option<String> {
    match primary {
        Some(value) if !value.trim().is_empty() => Some(value.to_string()),
        _ => fallback.map(str::to_string),
    }
}

fn protocol_config_from_po(
    po: &AppJwtConfigPO,
    cert: &brainid_communal::entity::app::AppCertEntity,
) -> Result<JwtProtocolConfig, BrainIdException> {
    Ok(JwtProtocolConfig {
        app_id: required_field(po.entity.app_id.clone())?,
        app_name: required_field(po.app_name.clone())?,
        client_id: required_field(po.client_id.clone())?,
        client_secret: required_field(po.client_secret.clone())?,
        app_code: required_field(po.app_code.clone())?,
        app_template: required_field(po.app_template.clone())?,
        redirect_url: po.entity.redirect_url.clone(),
        target_link_url: po.entity.target_link_url.clone(),
        binding_type: po.entity.binding_type,
        id_token_time_to_live: Some(
            po.entity
                .id_token_time_to_live
                .map(|duration| duration.num_seconds().to_string())
                .unwrap_or_default(),
        ),
        jwt_public_key: cert.public_key.clone(),
        jwt_private_key: cert.private_key.clone(),
        id_token_subject_type: po.entity.id_token_subject_type,
        post_logout_redirect_uri: default_if_blank(
            po.entity.post_logout_redirect_uri.as_deref(),
            po.entity.target_link_url.as_deref(),
        ),
        configured: po.configured,
    })
}
