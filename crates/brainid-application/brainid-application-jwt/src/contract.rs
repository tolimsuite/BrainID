use brainid_communal::enums::app::{JwtBindingType, JwtIdTokenSubjectType};
use brainid_communal::validation::ValidationViolation;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppJwtSaveConfigParam {
    pub init_login_url: Option<String>,
    pub redirect_url: Option<String>,
    pub target_link_url: Option<String>,
    pub id_token_subject_type: Option<JwtIdTokenSubjectType>,
    #[serde(deserialize_with = "brainid_application_core::numeric::deserialize_optional_i32")]
    pub id_token_time_to_live: Option<i32>,
    pub binding_type: Option<JwtBindingType>,
    pub post_logout_redirect_uri: Option<String>,
}

impl AppJwtSaveConfigParam {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        if self
            .redirect_url
            .as_deref()
            .is_none_or(|value| value.trim().is_empty())
        {
            violations.push(ValidationViolation::new(
                "redirectUrl",
                "validation.application.jwt.redirect_uri.required",
            ));
        }
        if self.id_token_subject_type.is_none() {
            violations.push(ValidationViolation::new(
                "idTokenSubjectType",
                "validation.application.jwt.id_token_subject_type.required",
            ));
        }
        match self.id_token_time_to_live {
            None => violations.push(ValidationViolation::new(
                "idTokenTimeToLive",
                "validation.application.id_token_ttl.required",
            )),
            Some(value) if !(1..=84_600).contains(&value) => {
                violations.push(ValidationViolation::new(
                    "idTokenTimeToLive",
                    "validation.application.id_token_ttl.required",
                ));
            }
            Some(_) => {}
        }
        if self.binding_type.is_none() {
            violations.push(ValidationViolation::new(
                "bindingType",
                "validation.application.jwt.binding_type.required",
            ));
        }
        if violations.is_empty() {
            Ok(())
        } else {
            Err(violations)
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppJwtConfigGetResult {
    pub app_id: Option<String>,
    pub init_login_url: Option<String>,
    pub redirect_url: Option<String>,
    pub target_link_url: Option<String>,
    pub binding_type: Option<JwtBindingType>,
    pub id_token_subject_type: Option<JwtIdTokenSubjectType>,
    pub id_token_time_to_live: Option<String>,
    pub post_logout_redirect_uri: Option<String>,
    pub protocol_endpoint: Option<AppJwtProtocolEndpoint>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppJwtProtocolEndpoint {
    pub idp_sso_endpoint: String,
}

#[cfg(test)]
mod tests {
    #[test]
    fn accepts_numeric_string_time_to_live_values_from_the_form() {
        let param: AppJwtSaveConfigParam =
            serde_json::from_value(serde_json::json!({"idTokenTimeToLive": "600"})).unwrap();
        assert_eq!(param.id_token_time_to_live, Some(600));
    }

    use super::*;

    fn valid_param() -> AppJwtSaveConfigParam {
        AppJwtSaveConfigParam {
            redirect_url: Some("https://app.example.com/callback".to_string()),
            id_token_subject_type: Some(JwtIdTokenSubjectType::UserId),
            id_token_time_to_live: Some(600),
            binding_type: Some(JwtBindingType::Post),
            ..AppJwtSaveConfigParam::default()
        }
    }

    #[test]
    fn validates_a_valid_parameter() {
        assert!(valid_param().validate().is_ok());
    }

    #[test]
    fn reports_all_missing_required_fields() {
        let violations = AppJwtSaveConfigParam::default()
            .validate()
            .expect_err("empty param is rejected");
        let fields: Vec<_> = violations.iter().map(ValidationViolation::field).collect();
        assert_eq!(
            fields,
            vec![
                "redirectUrl",
                "idTokenSubjectType",
                "idTokenTimeToLive",
                "bindingType"
            ]
        );
    }

    #[test]
    fn enforces_the_id_token_ttl_bounds() {
        let mut param = valid_param();
        param.id_token_time_to_live = Some(0);
        assert!(param.validate().is_err());
        param.id_token_time_to_live = Some(84_601);
        assert!(param.validate().is_err());
        param.id_token_time_to_live = Some(84_600);
        assert!(param.validate().is_ok());
        param.id_token_time_to_live = Some(1);
        assert!(param.validate().is_ok());
    }

    #[test]
    fn deserializes_enum_codes_from_configuration_maps() {
        let json = serde_json::json!({
            "redirectUrl": "https://app.example.com/callback",
            "idTokenSubjectType": "user_id",
            "idTokenTimeToLive": 600,
            "bindingType": "post",
            "unknown": 1
        });
        let param: AppJwtSaveConfigParam =
            serde_json::from_value(json).expect("jwt param deserializes");
        assert_eq!(
            param.id_token_subject_type,
            Some(JwtIdTokenSubjectType::UserId)
        );
        assert_eq!(param.binding_type, Some(JwtBindingType::Post));
    }
}
