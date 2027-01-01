use brainid_application_core::validation::is_http_url;
use brainid_communal::entity::app::OtherField;
use brainid_communal::enums::app::{FormEncryptType, FormSubmitType};
use brainid_communal::validation::ValidationViolation;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppFormSaveConfigParam {
    pub init_login_url: Option<String>,
    pub login_url: Option<String>,
    pub username_field: Option<String>,
    pub password_field: Option<String>,
    pub password_encrypt_type: Option<FormEncryptType>,
    pub password_encrypt_key: Option<String>,
    pub username_encrypt_type: Option<FormEncryptType>,
    pub username_encrypt_key: Option<String>,
    pub submit_type: Option<FormSubmitType>,
    pub other_field: Vec<OtherField>,
}

impl AppFormSaveConfigParam {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_not_blank(
            &mut violations,
            "loginUrl",
            "validation.application.form.login_url.required",
            self.login_url.as_deref(),
        );
        if self
            .login_url
            .as_deref()
            .is_some_and(|value| !value.trim().is_empty())
            && !is_http_url(self.login_url.as_deref().unwrap_or_default())
        {
            violations.push(ValidationViolation::new(
                "loginUrl",
                "validation.application.form.login_url.invalid",
            ));
        }
        require_not_blank(
            &mut violations,
            "usernameField",
            "validation.application.form.username_field.required",
            self.username_field.as_deref(),
        );
        require_not_blank(
            &mut violations,
            "passwordField",
            "validation.application.form.password_field.required",
            self.password_field.as_deref(),
        );
        match self.submit_type {
            None => violations.push(ValidationViolation::new(
                "submitType",
                "validation.application.form.submit_type.required",
            )),
            Some(FormSubmitType::Get) => violations.push(ValidationViolation::new(
                "submitType",
                "validation.application.form.submit_type.get_forbidden",
            )),
            Some(FormSubmitType::Post) => {}
        }
        match self.password_encrypt_type {
            None => violations.push(ValidationViolation::new(
                "passwordEncryptType",
                "validation.application.form.password_encrypt_type.required",
            )),
            // MD5 is kept readable for legacy applications but must not be selected by new or
            // updated configurations.
            Some(FormEncryptType::Md5) => violations.push(ValidationViolation::new(
                "passwordEncryptType",
                "validation.application.form.password_encrypt_type.md5_deprecated",
            )),
            Some(_) => {}
        }
        if self.username_encrypt_type == Some(FormEncryptType::Md5) {
            violations.push(ValidationViolation::new(
                "usernameEncryptType",
                "validation.application.form.username_encrypt_type.md5_deprecated",
            ));
        }
        if violations.is_empty() {
            Ok(())
        } else {
            Err(violations)
        }
    }
}

fn require_not_blank(
    violations: &mut Vec<ValidationViolation>,
    field: &'static str,
    message_key: &'static str,
    value: Option<&str>,
) {
    if value.is_none_or(|text| text.trim().is_empty()) {
        violations.push(ValidationViolation::new(field, message_key));
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppFormConfigGetResult {
    pub app_id: Option<String>,
    pub init_login_url: Option<String>,
    pub login_url: Option<String>,
    pub username_field: Option<String>,
    pub password_field: Option<String>,
    pub password_encrypt_type: Option<FormEncryptType>,
    pub password_encrypt_key: Option<String>,
    pub username_encrypt_type: Option<FormEncryptType>,
    pub username_encrypt_key: Option<String>,
    pub submit_type: Option<FormSubmitType>,
    pub other_field: Vec<OtherField>,
    pub protocol_endpoint: Option<AppFormProtocolEndpoint>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppFormProtocolEndpoint {
    pub idp_sso_endpoint: String,
}

#[cfg(test)]
mod tests {
    use super::*;

    fn valid_param() -> AppFormSaveConfigParam {
        AppFormSaveConfigParam {
            login_url: Some("https://login.example.com".to_string()),
            username_field: Some("username".to_string()),
            password_field: Some("password".to_string()),
            submit_type: Some(FormSubmitType::Post),
            password_encrypt_type: Some(FormEncryptType::Aes),
            ..AppFormSaveConfigParam::default()
        }
    }

    #[test]
    fn validates_a_valid_parameter() {
        assert!(valid_param().validate().is_ok());
    }

    #[test]
    fn requires_login_fields_and_submit_type() {
        let violations = AppFormSaveConfigParam::default()
            .validate()
            .expect_err("empty param is rejected");
        let fields: Vec<_> = violations.iter().map(ValidationViolation::field).collect();
        assert_eq!(
            fields,
            vec![
                "loginUrl",
                "usernameField",
                "passwordField",
                "submitType",
                "passwordEncryptType"
            ]
        );
    }

    #[test]
    fn rejects_get_submission_and_plaintext_credentials_and_invalid_login_urls() {
        let mut param = valid_param();
        param.submit_type = Some(FormSubmitType::Get);
        let violations = param.validate().expect_err("GET submission is rejected");
        assert_eq!(
            violations[0].message_key(),
            "validation.application.form.submit_type.get_forbidden"
        );
        let mut param = valid_param();
        param.password_encrypt_type = None;
        let violations = param
            .validate()
            .expect_err("plaintext password is rejected");
        assert_eq!(
            violations[0].message_key(),
            "validation.application.form.password_encrypt_type.required"
        );
        let mut param = valid_param();
        param.login_url = Some("javascript:alert(1)".to_string());
        let violations = param
            .validate()
            .expect_err("non-http login url is rejected");
        assert_eq!(
            violations[0].message_key(),
            "validation.application.form.login_url.invalid"
        );
        param.login_url = Some("https://user:pass@login.example.com".to_string());
        assert!(param.validate().is_err());
    }

    #[test]
    fn rejects_md5_credential_encodings_for_new_and_updated_configurations() {
        let mut param = valid_param();
        param.password_encrypt_type = Some(FormEncryptType::Md5);
        param.username_encrypt_type = Some(FormEncryptType::Md5);
        let violations = param.validate().expect_err("MD5 is deprecated");
        let fields: Vec<_> = violations.iter().map(ValidationViolation::field).collect();
        assert_eq!(fields, vec!["passwordEncryptType", "usernameEncryptType"]);
        assert_eq!(
            violations[0].message_key(),
            "validation.application.form.password_encrypt_type.md5_deprecated"
        );
        assert_eq!(
            violations[1].message_key(),
            "validation.application.form.username_encrypt_type.md5_deprecated"
        );
    }

    #[test]
    fn rejects_blank_login_fields() {
        let mut param = valid_param();
        param.login_url = Some("   ".to_string());
        let violations = param.validate().expect_err("blank login url is rejected");
        assert_eq!(violations.len(), 1);
        assert_eq!(
            violations[0].message_key(),
            "validation.application.form.login_url.required"
        );
    }

    #[test]
    fn deserializes_configuration_maps_with_unknown_fields() {
        let json = serde_json::json!({
            "loginUrl": "https://login.example.com",
            "usernameField": "username",
            "passwordField": "password",
            "submitType": "post",
            "passwordEncryptType": "md5",
            "otherField": [{"fieldName": "tenant", "fieldValue": "brainid"}],
            "unknown": true
        });
        let param: AppFormSaveConfigParam =
            serde_json::from_value(json).expect("form param deserializes");
        assert_eq!(param.submit_type, Some(FormSubmitType::Post));
        assert_eq!(param.password_encrypt_type, Some(FormEncryptType::Md5));
        assert_eq!(param.other_field.len(), 1);
        let violations = param.validate().expect_err("legacy MD5 cannot be saved");
        assert_eq!(
            violations[0].message_key(),
            "validation.application.form.password_encrypt_type.md5_deprecated"
        );
    }
}
