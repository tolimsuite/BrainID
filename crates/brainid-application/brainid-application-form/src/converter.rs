use brainid_communal::constant::protocol_constants::{
    APP_CODE_VARIABLE, form_endpoint_constants::FORM_SSO_PATH,
};
use brainid_communal::entity::app::AppFormConfigEntity;
use brainid_communal::entity::app::row::AppFormConfigRow;

use crate::contract::{AppFormConfigGetResult, AppFormProtocolEndpoint, AppFormSaveConfigParam};

#[derive(Debug, Clone, Copy, Default)]
pub struct AppFormConfigConverter;

impl AppFormConfigConverter {
    pub fn app_form_save_config_param_to_entity(
        config: &AppFormSaveConfigParam,
    ) -> AppFormConfigEntity {
        AppFormConfigEntity {
            login_url: config.login_url.clone(),
            username_field: config.username_field.clone(),
            password_field: config.password_field.clone(),
            password_encrypt_type: config.password_encrypt_type,
            password_encrypt_key: config.password_encrypt_key.clone(),
            username_encrypt_type: config.username_encrypt_type,
            username_encrypt_key: config.username_encrypt_key.clone(),
            submit_type: config.submit_type,
            other_field: config.other_field.clone(),
            ..AppFormConfigEntity::default()
        }
    }

    pub fn entity_converter_to_form_config_result(
        po: Option<&AppFormConfigRow>,
        uc_public_base_url: &str,
    ) -> Option<AppFormConfigGetResult> {
        let po = po?;
        Some(AppFormConfigGetResult {
            app_id: po.entity.app_id.clone(),
            init_login_url: po.init_login_url.clone(),
            login_url: po.entity.login_url.clone(),
            username_field: po.entity.username_field.clone(),
            password_field: po.entity.password_field.clone(),
            password_encrypt_type: po.entity.password_encrypt_type,
            password_encrypt_key: po.entity.password_encrypt_key.clone(),
            username_encrypt_type: po.entity.username_encrypt_type,
            username_encrypt_key: po.entity.username_encrypt_key.clone(),
            submit_type: po.entity.submit_type,
            other_field: po.entity.other_field.clone(),
            protocol_endpoint: Some(AppFormProtocolEndpoint {
                idp_sso_endpoint: protocol_endpoint(
                    po.app_code.as_deref().unwrap_or_default(),
                    uc_public_base_url,
                ),
            }),
        })
    }
}

pub fn protocol_endpoint(app_code: &str, base_url: &str) -> String {
    format!("{base_url}{FORM_SSO_PATH}").replace(APP_CODE_VARIABLE, app_code)
}

#[cfg(test)]
mod tests {
    use brainid_communal::entity::app::OtherField;
    use brainid_communal::enums::app::{FormEncryptType, FormSubmitType};

    use super::*;

    #[test]
    fn maps_save_param_to_entity() {
        let other_field = OtherField {
            field_name: Some("tenant".to_string()),
            field_value: Some("brainid".to_string()),
        };
        let param = AppFormSaveConfigParam {
            login_url: Some("https://login.example.com".to_string()),
            username_field: Some("username".to_string()),
            password_field: Some("password".to_string()),
            username_encrypt_type: Some(FormEncryptType::Aes),
            username_encrypt_key: Some("username-key".to_string()),
            password_encrypt_type: Some(FormEncryptType::Md5),
            password_encrypt_key: Some("password-key".to_string()),
            submit_type: Some(FormSubmitType::Post),
            other_field: vec![other_field.clone()],
            ..AppFormSaveConfigParam::default()
        };
        let entity = AppFormConfigConverter::app_form_save_config_param_to_entity(&param);
        assert_eq!(
            entity.login_url.as_deref(),
            Some("https://login.example.com")
        );
        assert_eq!(entity.username_field.as_deref(), Some("username"));
        assert_eq!(entity.password_field.as_deref(), Some("password"));
        assert_eq!(entity.username_encrypt_type, Some(FormEncryptType::Aes));
        assert_eq!(entity.username_encrypt_key.as_deref(), Some("username-key"));
        assert_eq!(entity.password_encrypt_type, Some(FormEncryptType::Md5));
        assert_eq!(entity.password_encrypt_key.as_deref(), Some("password-key"));
        assert_eq!(entity.submit_type, Some(FormSubmitType::Post));
        assert_eq!(entity.other_field, vec![other_field]);
    }

    #[test]
    fn converts_a_stored_config_into_a_get_result() {
        let po = AppFormConfigRow {
            entity: AppFormConfigEntity {
                app_id: Some("app-1".to_string()),
                login_url: Some("https://login.example.com".to_string()),
                username_field: Some("username".to_string()),
                password_field: Some("password".to_string()),
                ..AppFormConfigEntity::default()
            },
            app_code: Some("form-app".to_string()),
            init_login_url: Some("https://uc.example.com/login".to_string()),
            ..AppFormConfigRow::default()
        };
        let result = AppFormConfigConverter::entity_converter_to_form_config_result(
            Some(&po),
            "https://uc.example.com",
        )
        .expect("result is produced");
        assert_eq!(result.app_id.as_deref(), Some("app-1"));
        assert_eq!(
            result.login_url.as_deref(),
            Some("https://login.example.com")
        );
        assert_eq!(
            result
                .protocol_endpoint
                .expect("endpoint is set")
                .idp_sso_endpoint,
            "https://uc.example.com/apis/brainid.tolim.cn/v1/authorize/form/form-app/sso"
        );
    }

    #[test]
    fn missing_stored_config_converts_to_none() {
        assert!(
            AppFormConfigConverter::entity_converter_to_form_config_result(
                None,
                "https://uc.example.com"
            )
            .is_none()
        );
    }
}
