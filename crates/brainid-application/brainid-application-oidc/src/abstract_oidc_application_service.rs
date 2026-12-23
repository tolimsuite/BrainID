use std::sync::Arc;

use brainid_application_core::AbstractCertApplicationService;
use brainid_application_core::exception::{
    app_cert_not_exist_exception, app_config_not_exist_exception, app_not_exist_exception,
};
use brainid_application_core::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppCertRepository,
    AppGroupAssociationRepository, AppOidcConfigRepository, AppRepository,
};
use brainid_communal::entity::app::AppCertEntity;
use brainid_communal::entity::app::po::AppOidcConfigPO;
use brainid_communal::enums::app::AppCertUsingType;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::util::cert::{read_private_key, read_public_key};
use rsa::traits::PrivateKeyParts;

use crate::jwk::RsaJwk;
use crate::model::OidcProtocolConfig;

pub struct AbstractOidcApplicationService {
    cert: AbstractCertApplicationService,
    app_oidc_config_repository: Arc<dyn AppOidcConfigRepository>,
}

impl AbstractOidcApplicationService {
    pub fn new(
        app_cert_repository: Arc<dyn AppCertRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
        app_repository: Arc<dyn AppRepository>,
        app_oidc_config_repository: Arc<dyn AppOidcConfigRepository>,
    ) -> Self {
        Self {
            cert: AbstractCertApplicationService::new(
                app_cert_repository,
                app_group_association_repository,
                app_account_repository,
                app_access_policy_repository,
                app_repository,
            ),
            app_oidc_config_repository,
        }
    }

    pub fn cert(&self) -> &AbstractCertApplicationService {
        &self.cert
    }

    pub fn app_oidc_config_repository(&self) -> &Arc<dyn AppOidcConfigRepository> {
        &self.app_oidc_config_repository
    }

    pub async fn delete(&self, app_id: &str) -> Result<(), BrainIdException> {
        let core = self.cert.core();
        core.app_repository().delete_by_id(app_id).await?;
        self.cert
            .app_cert_repository()
            .delete_by_app_id(app_id)
            .await?;
        core.app_account_repository()
            .delete_all_by_app_id(app_id)
            .await?;
        self.cert
            .app_access_policy_repository()
            .delete_all_by_app_id(app_id)
            .await?;
        self.app_oidc_config_repository
            .delete_by_app_id(app_id)
            .await
    }

    pub async fn get_protocol_config(
        &self,
        app_code: &str,
    ) -> Result<OidcProtocolConfig, BrainIdException> {
        let config_po = self
            .app_oidc_config_repository
            .find_by_app_code(app_code)
            .await?
            .ok_or_else(app_not_exist_exception)?;
        let app_id = required_field(config_po.entity.app_id.clone())?;
        let cert = self
            .cert
            .app_cert_repository()
            .find_by_app_id_and_using_type(&app_id, AppCertUsingType::OidcJwk)
            .await?
            .ok_or_else(app_cert_not_exist_exception)?;
        let jwk = match jwk_from_cert(&cert) {
            Ok(jwk) => jwk,
            Err(error) => return Err(jwk_select_failed(error.description())),
        };
        protocol_config_from_po(&config_po, jwk)
    }
}

fn jwk_select_failed(cause: &str) -> BrainIdException {
    BrainIdException::new(Messages::get(
        "error.application.oidc.jwk_select_failed",
        &[cause.to_string()],
    ))
}

fn jwk_from_cert(cert: &AppCertEntity) -> Result<RsaJwk, BrainIdException> {
    let mut private_key = read_private_key(cert.private_key.as_deref().unwrap_or_default(), "")?;
    let public_key = read_public_key(cert.public_key.as_deref().unwrap_or_default(), "")?;
    if private_key.dp().is_none() {
        private_key
            .precompute()
            .map_err(|error| BrainIdException::new(error.to_string()))?;
    }
    let kid = cert.base.id.clone().unwrap_or_default();
    RsaJwk::from_rsa_keys(&kid, &private_key, &public_key)
        .ok_or_else(|| BrainIdException::new("missing RSA private key components"))
}

fn required_field(value: Option<String>) -> Result<String, BrainIdException> {
    value.ok_or_else(app_config_not_exist_exception)
}

fn protocol_config_from_po(
    po: &AppOidcConfigPO,
    jwk: RsaJwk,
) -> Result<OidcProtocolConfig, BrainIdException> {
    Ok(OidcProtocolConfig {
        app_id: required_field(po.entity.app_id.clone())?,
        app_name: required_field(po.app_name.clone())?,
        client_id: required_field(po.client_id.clone())?,
        client_secret: required_field(po.client_secret.clone())?,
        app_code: required_field(po.app_code.clone())?,
        app_template: required_field(po.app_template.clone())?,
        client_auth_methods: po.entity.client_auth_methods.clone(),
        auth_grant_types: po.entity.auth_grant_types.clone(),
        response_types: po.entity.response_types.clone(),
        redirect_uris: po.entity.redirect_uris.clone(),
        post_logout_redirect_uris: po.entity.post_logout_redirect_uris.clone(),
        grant_scopes: po.entity.grant_scopes.clone(),
        require_auth_consent: po.entity.require_auth_consent,
        require_proof_key: po.entity.require_proof_key,
        token_endpoint_auth_signing_algorithm: po
            .entity
            .token_endpoint_auth_signing_algorithm
            .clone(),
        authorization_code_time_to_live: po.entity.authorization_code_time_to_live,
        device_code_time_to_live: po.entity.device_code_time_to_live,
        refresh_token_time_to_live: po.entity.refresh_token_time_to_live,
        id_token_time_to_live: po.entity.id_token_time_to_live,
        access_token_time_to_live: po.entity.access_token_time_to_live,
        id_token_signature_algorithm: po.entity.id_token_signature_algorithm.clone(),
        access_token_format: po.entity.access_token_format.clone(),
        reuse_refresh_token: po.entity.reuse_refresh_token,
        jwks: vec![jwk],
        configured: po.configured,
    })
}
