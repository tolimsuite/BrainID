use brainid_communal::constant::protocol_constants::{
    APP_CODE_VARIABLE,
    cas_endpoint_constants::{
        CAS_LOGIN_PATH, CAS_LOGOUT_PATH, CAS_P3_PROXY_VALIDATE_PATH, CAS_P3_SERVICE_VALIDATE_PATH,
        CAS_PROXY_PATH, CAS_PROXY_VALIDATE_PATH, CAS_SERVICE_VALIDATE_PATH, CAS_VALIDATE_PATH,
    },
};
use brainid_communal::entity::app::AppCasConfigEntity;
use brainid_communal::entity::app::row::AppCasConfigRow;
use chrono::Duration;

use crate::contract::{AppCasConfigGetResult, AppCasProtocolEndpoint, AppCasSaveConfigParam};

#[derive(Debug, Clone, Copy, Default)]
pub struct AppCasConfigConverter;

impl AppCasConfigConverter {
    pub fn app_cas_save_config_param_to_entity(
        config: &AppCasSaveConfigParam,
    ) -> AppCasConfigEntity {
        AppCasConfigEntity {
            service_urls: config.service_urls.clone(),
            ticket_time_to_live: config
                .ticket_time_to_live
                .map(|seconds| Duration::seconds(i64::from(seconds))),
            pgt_time_to_live: config
                .pgt_time_to_live
                .map(|seconds| Duration::seconds(i64::from(seconds))),
            ..AppCasConfigEntity::default()
        }
    }

    pub fn entity_converter_to_cas_config_result(
        po: Option<&AppCasConfigRow>,
        uc_public_base_url: &str,
    ) -> Option<AppCasConfigGetResult> {
        let po = po?;
        Some(AppCasConfigGetResult {
            app_id: po.entity.app_id.clone(),
            init_login_url: po.init_login_url.clone(),
            service_urls: po.entity.service_urls.clone(),
            ticket_time_to_live: po
                .entity
                .ticket_time_to_live
                .map(|duration| duration.num_seconds().to_string()),
            pgt_time_to_live: po
                .entity
                .pgt_time_to_live
                .map(|duration| duration.num_seconds().to_string()),
            protocol_endpoint: Some(protocol_endpoint(
                po.app_code.as_deref().unwrap_or_default(),
                uc_public_base_url,
            )),
        })
    }
}

pub fn protocol_endpoint(app_code: &str, base_url: &str) -> AppCasProtocolEndpoint {
    let replace = |path: &str| format!("{base_url}{path}").replace(APP_CODE_VARIABLE, app_code);
    AppCasProtocolEndpoint {
        idp_login_endpoint: replace(CAS_LOGIN_PATH),
        idp_logout_endpoint: replace(CAS_LOGOUT_PATH),
        idp_service_validate_endpoint: replace(CAS_SERVICE_VALIDATE_PATH),
        idp_p3_service_validate_endpoint: replace(CAS_P3_SERVICE_VALIDATE_PATH),
        idp_validate_endpoint: replace(CAS_VALIDATE_PATH),
        idp_proxy_endpoint: replace(CAS_PROXY_PATH),
        idp_proxy_validate_endpoint: replace(CAS_PROXY_VALIDATE_PATH),
        idp_p3_proxy_validate_endpoint: replace(CAS_P3_PROXY_VALIDATE_PATH),
    }
}

#[cfg(test)]
mod tests {
    use brainid_communal::enums::app::AuthorizationType;

    use super::*;

    #[test]
    fn maps_save_param_to_entity() {
        let param = AppCasSaveConfigParam {
            init_login_url: None,
            service_urls: vec!["https://app.example.com/cas".to_string()],
            ticket_time_to_live: Some(90),
            pgt_time_to_live: Some(3600),
        };
        let entity = AppCasConfigConverter::app_cas_save_config_param_to_entity(&param);
        assert_eq!(entity.service_urls, vec!["https://app.example.com/cas"]);
        assert_eq!(entity.ticket_time_to_live, Some(Duration::seconds(90)));
        assert_eq!(entity.pgt_time_to_live, Some(Duration::seconds(3600)));
        assert!(entity.app_id.is_none());
    }

    #[test]
    fn converts_a_stored_config_into_a_get_result() {
        let po = AppCasConfigRow {
            entity: AppCasConfigEntity {
                app_id: Some("app-1".to_string()),
                service_urls: vec!["https://app.example.com/cas".to_string()],
                ticket_time_to_live: Some(Duration::seconds(90)),
                pgt_time_to_live: Some(Duration::seconds(3600)),
                ..AppCasConfigEntity::default()
            },
            app_code: Some("cas-app".to_string()),
            init_login_url: Some("https://uc.example.com/login".to_string()),
            authorization_type: Some(AuthorizationType::Authorization),
            ..AppCasConfigRow::default()
        };
        let result = AppCasConfigConverter::entity_converter_to_cas_config_result(
            Some(&po),
            "https://uc.example.com",
        )
        .expect("result is produced");
        assert_eq!(result.app_id.as_deref(), Some("app-1"));
        assert_eq!(
            result.init_login_url.as_deref(),
            Some("https://uc.example.com/login")
        );
        assert_eq!(result.service_urls, vec!["https://app.example.com/cas"]);
        assert_eq!(result.ticket_time_to_live.as_deref(), Some("90"));
        assert_eq!(result.pgt_time_to_live.as_deref(), Some("3600"));
        let endpoint = result.protocol_endpoint.expect("endpoint is set");
        assert_eq!(
            endpoint.idp_login_endpoint,
            "https://uc.example.com/apis/brainid.tolim.cn/v1/authorize/cas/cas-app/login"
        );
        assert_eq!(
            endpoint.idp_p3_proxy_validate_endpoint,
            "https://uc.example.com/apis/brainid.tolim.cn/v1/authorize/cas/cas-app/p3/proxyValidate"
        );
    }

    #[test]
    fn missing_stored_config_converts_to_none() {
        assert!(
            AppCasConfigConverter::entity_converter_to_cas_config_result(
                None,
                "https://uc.example.com"
            )
            .is_none()
        );
    }
}
