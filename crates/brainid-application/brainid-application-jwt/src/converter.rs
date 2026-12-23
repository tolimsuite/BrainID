use brainid_communal::constant::protocol_constants::{
    APP_CODE_VARIABLE, jwt_endpoint_constants::JWT_SSO_PATH,
};
use brainid_communal::entity::app::AppJwtConfigEntity;
use brainid_communal::entity::app::row::AppJwtConfigRow;
use chrono::Duration;

use crate::contract::{AppJwtConfigGetResult, AppJwtProtocolEndpoint, AppJwtSaveConfigParam};

#[derive(Debug, Clone, Copy, Default)]
pub struct AppJwtConfigConverter;

impl AppJwtConfigConverter {
    pub fn app_jwt_save_config_param_to_entity(
        config: &AppJwtSaveConfigParam,
    ) -> AppJwtConfigEntity {
        AppJwtConfigEntity {
            redirect_url: config.redirect_url.clone(),
            target_link_url: config.target_link_url.clone(),
            binding_type: config.binding_type,
            id_token_subject_type: config.id_token_subject_type,
            id_token_time_to_live: config
                .id_token_time_to_live
                .map(|seconds| Duration::seconds(i64::from(seconds))),
            post_logout_redirect_uri: config.post_logout_redirect_uri.clone(),
            ..AppJwtConfigEntity::default()
        }
    }

    pub fn entity_converter_to_jwt_config_result(
        po: Option<&AppJwtConfigRow>,
        uc_public_base_url: &str,
    ) -> Option<AppJwtConfigGetResult> {
        let po = po?;
        Some(AppJwtConfigGetResult {
            app_id: po.entity.app_id.clone(),
            init_login_url: po.init_login_url.clone(),
            redirect_url: po.entity.redirect_url.clone(),
            target_link_url: po.entity.target_link_url.clone(),
            binding_type: po.entity.binding_type,
            id_token_subject_type: po.entity.id_token_subject_type,
            id_token_time_to_live: po
                .entity
                .id_token_time_to_live
                .map(|duration| duration.num_seconds().to_string()),
            post_logout_redirect_uri: po.entity.post_logout_redirect_uri.clone(),
            protocol_endpoint: Some(AppJwtProtocolEndpoint {
                idp_sso_endpoint: protocol_endpoint(
                    po.app_code.as_deref().unwrap_or_default(),
                    uc_public_base_url,
                ),
            }),
        })
    }
}

pub fn protocol_endpoint(app_code: &str, base_url: &str) -> String {
    format!("{base_url}{JWT_SSO_PATH}").replace(APP_CODE_VARIABLE, app_code)
}

#[cfg(test)]
mod tests {
    use brainid_communal::enums::app::{JwtBindingType, JwtIdTokenSubjectType};

    use super::*;

    #[test]
    fn maps_save_param_to_entity() {
        let param = AppJwtSaveConfigParam {
            redirect_url: Some("https://app.example.com/callback".to_string()),
            target_link_url: Some("https://app.example.com/home".to_string()),
            binding_type: Some(JwtBindingType::Post),
            id_token_subject_type: Some(JwtIdTokenSubjectType::UserId),
            id_token_time_to_live: Some(600),
            post_logout_redirect_uri: Some("https://app.example.com/logout".to_string()),
            ..AppJwtSaveConfigParam::default()
        };
        let entity = AppJwtConfigConverter::app_jwt_save_config_param_to_entity(&param);
        assert_eq!(
            entity.redirect_url.as_deref(),
            Some("https://app.example.com/callback")
        );
        assert_eq!(
            entity.target_link_url.as_deref(),
            Some("https://app.example.com/home")
        );
        assert_eq!(entity.binding_type, Some(JwtBindingType::Post));
        assert_eq!(
            entity.id_token_subject_type,
            Some(JwtIdTokenSubjectType::UserId)
        );
        assert_eq!(entity.id_token_time_to_live, Some(Duration::seconds(600)));
        assert_eq!(
            entity.post_logout_redirect_uri.as_deref(),
            Some("https://app.example.com/logout")
        );
    }

    #[test]
    fn converts_a_stored_config_into_a_get_result() {
        let po = AppJwtConfigRow {
            entity: AppJwtConfigEntity {
                app_id: Some("app-1".to_string()),
                redirect_url: Some("https://app.example.com/callback".to_string()),
                id_token_time_to_live: Some(Duration::seconds(600)),
                binding_type: Some(JwtBindingType::Post),
                ..AppJwtConfigEntity::default()
            },
            app_code: Some("jwt-app".to_string()),
            init_login_url: Some("https://uc.example.com/login".to_string()),
            ..AppJwtConfigRow::default()
        };
        let result = AppJwtConfigConverter::entity_converter_to_jwt_config_result(
            Some(&po),
            "https://uc.example.com",
        )
        .expect("result is produced");
        assert_eq!(result.app_id.as_deref(), Some("app-1"));
        assert_eq!(result.id_token_time_to_live.as_deref(), Some("600"));
        assert_eq!(
            result
                .protocol_endpoint
                .expect("endpoint is set")
                .idp_sso_endpoint,
            "https://uc.example.com/apis/brainid.tolim.cn/v1/authorize/jwt/jwt-app/sso"
        );
    }

    #[test]
    fn missing_stored_config_converts_to_none() {
        assert!(
            AppJwtConfigConverter::entity_converter_to_jwt_config_result(
                None,
                "https://uc.example.com"
            )
            .is_none()
        );
    }
}
