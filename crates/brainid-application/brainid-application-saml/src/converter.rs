use brainid_communal::constant::protocol_constants::{
    APP_CODE_VARIABLE,
    saml_endpoint_constants::{
        SAML_AUTHORIZE_BASE_PATH, SAML_METADATA_PATH, SAML_SLO_PATH, SAML_SSO_PATH,
    },
};
use brainid_communal::entity::app::AppSamlConfigEntity;
use brainid_communal::entity::app::row::AppSamlConfigRow;
use chrono::Duration;

use crate::contract::{AppSamlConfigGetResult, AppSamlProtocolEndpoint, AppSamlSaveConfigParam};

#[derive(Debug, Clone, Copy, Default)]
pub struct AppSamlConfigConverter;

impl AppSamlConfigConverter {
    pub fn app_saml_save_config_param_to_entity(
        config: &AppSamlSaveConfigParam,
    ) -> AppSamlConfigEntity {
        AppSamlConfigEntity {
            sp_entity_id: config.sp_entity_id.clone(),
            acs_url: config.acs_url.clone(),
            name_id_format: config.name_id_format,
            name_id_value_type: config.name_id_value_type,
            assertion_time_to_live: config
                .assertion_time_to_live
                .map(|seconds| Duration::seconds(i64::from(seconds))),
            sign_assertion: config.sign_assertion,
            slo_url: config.slo_url.clone(),
            sp_signing_certificate: config.sp_signing_certificate.clone(),
            require_signed_requests: config.require_signed_requests,
            encrypt_assertion: config.encrypt_assertion,
            sp_encryption_certificate: config.sp_encryption_certificate.clone(),
            ..AppSamlConfigEntity::default()
        }
    }

    pub fn entity_converter_to_saml_config_result(
        po: Option<&AppSamlConfigRow>,
        uc_public_base_url: &str,
    ) -> Option<AppSamlConfigGetResult> {
        let po = po?;
        Some(AppSamlConfigGetResult {
            app_id: po.entity.app_id.clone(),
            init_login_url: po.init_login_url.clone(),
            sp_entity_id: po.entity.sp_entity_id.clone(),
            acs_url: po.entity.acs_url.clone(),
            name_id_format: po.entity.name_id_format,
            name_id_value_type: po.entity.name_id_value_type,
            assertion_time_to_live: po
                .entity
                .assertion_time_to_live
                .map(|duration| duration.num_seconds().to_string()),
            sign_assertion: po.entity.sign_assertion,
            slo_url: po.entity.slo_url.clone(),
            sp_signing_certificate: po.entity.sp_signing_certificate.clone(),
            require_signed_requests: po.entity.require_signed_requests,
            encrypt_assertion: po.entity.encrypt_assertion,
            sp_encryption_certificate: po.entity.sp_encryption_certificate.clone(),
            protocol_endpoint: Some(protocol_endpoint(
                po.app_code.as_deref().unwrap_or_default(),
                uc_public_base_url,
            )),
        })
    }
}

pub fn protocol_endpoint(app_code: &str, base_url: &str) -> AppSamlProtocolEndpoint {
    let replace = |path: &str| format!("{base_url}{path}").replace(APP_CODE_VARIABLE, app_code);
    AppSamlProtocolEndpoint {
        idp_entity_id: replace(SAML_AUTHORIZE_BASE_PATH),
        idp_metadata_endpoint: replace(SAML_METADATA_PATH),
        idp_sso_endpoint: replace(SAML_SSO_PATH),
        idp_slo_endpoint: replace(SAML_SLO_PATH),
    }
}

#[cfg(test)]
mod tests {
    use brainid_communal::enums::app::{SamlNameIdFormat, SamlNameIdValueType};

    use super::*;

    #[test]
    fn maps_save_param_to_entity() {
        let param = AppSamlSaveConfigParam {
            sp_entity_id: Some("https://sp.example.com".to_string()),
            acs_url: Some("https://sp.example.com/acs".to_string()),
            name_id_format: Some(SamlNameIdFormat::Email),
            name_id_value_type: Some(SamlNameIdValueType::Email),
            assertion_time_to_live: Some(600),
            sign_assertion: Some(true),
            ..AppSamlSaveConfigParam::default()
        };
        let entity = AppSamlConfigConverter::app_saml_save_config_param_to_entity(&param);
        assert_eq!(
            entity.sp_entity_id.as_deref(),
            Some("https://sp.example.com")
        );
        assert_eq!(
            entity.acs_url.as_deref(),
            Some("https://sp.example.com/acs")
        );
        assert_eq!(entity.name_id_format, Some(SamlNameIdFormat::Email));
        assert_eq!(entity.name_id_value_type, Some(SamlNameIdValueType::Email));
        assert_eq!(entity.assertion_time_to_live, Some(Duration::seconds(600)));
        assert_eq!(entity.sign_assertion, Some(true));
    }

    #[test]
    fn converts_a_stored_config_into_a_get_result() {
        let po = AppSamlConfigRow {
            entity: AppSamlConfigEntity {
                app_id: Some("app-1".to_string()),
                sp_entity_id: Some("https://sp.example.com".to_string()),
                acs_url: Some("https://sp.example.com/acs".to_string()),
                assertion_time_to_live: Some(Duration::seconds(300)),
                sign_assertion: Some(true),
                ..AppSamlConfigEntity::default()
            },
            app_code: Some("saml-app".to_string()),
            init_login_url: Some("https://uc.example.com/login".to_string()),
            ..AppSamlConfigRow::default()
        };
        let result = AppSamlConfigConverter::entity_converter_to_saml_config_result(
            Some(&po),
            "https://uc.example.com",
        )
        .expect("result is produced");
        assert_eq!(result.app_id.as_deref(), Some("app-1"));
        assert_eq!(result.assertion_time_to_live.as_deref(), Some("300"));
        let endpoint = result.protocol_endpoint.expect("endpoint is set");
        assert_eq!(
            endpoint.idp_entity_id,
            "https://uc.example.com/apis/brainid.tolim.cn/v1/authorize/saml/saml-app"
        );
        assert_eq!(
            endpoint.idp_metadata_endpoint,
            "https://uc.example.com/apis/brainid.tolim.cn/v1/authorize/saml/saml-app/metadata"
        );
        assert_eq!(
            endpoint.idp_sso_endpoint,
            "https://uc.example.com/apis/brainid.tolim.cn/v1/authorize/saml/saml-app/sso"
        );
        assert_eq!(
            endpoint.idp_slo_endpoint,
            "https://uc.example.com/apis/brainid.tolim.cn/v1/authorize/saml/saml-app/slo"
        );
    }

    #[test]
    fn missing_stored_config_converts_to_none() {
        assert!(
            AppSamlConfigConverter::entity_converter_to_saml_config_result(
                None,
                "https://uc.example.com"
            )
            .is_none()
        );
    }
}
