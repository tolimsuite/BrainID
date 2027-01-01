use brainid_communal::entity::app::OtherField;
use brainid_communal::enums::app::{FormEncryptType, FormSubmitType};
use serde::{Deserialize, Serialize};

#[derive(Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct FormProtocolConfig {
    pub app_id: String,
    pub app_name: String,
    pub client_id: String,
    pub client_secret: String,
    pub app_code: String,
    pub app_template: String,
    pub login_url: Option<String>,
    pub username_field: Option<String>,
    pub password_field: Option<String>,
    pub username_encrypt_type: Option<FormEncryptType>,
    pub username_encrypt_key: Option<String>,
    pub password_encrypt_type: Option<FormEncryptType>,
    pub password_encrypt_key: Option<String>,
    pub submit_type: Option<FormSubmitType>,
    pub other_field: Vec<OtherField>,
    pub configured: Option<bool>,
}

impl std::fmt::Debug for FormProtocolConfig {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("FormProtocolConfig")
            .field("app_id", &self.app_id)
            .field("app_code", &self.app_code)
            .field("client_id", &self.client_id)
            .field(
                "client_secret",
                &(!self.client_secret.is_empty()).then_some("[redacted]"),
            )
            .field("login_url", &self.login_url)
            .field(
                "password_encrypt_key",
                &self.password_encrypt_key.as_ref().map(|_| "[redacted]"),
            )
            .field(
                "username_encrypt_key",
                &self.username_encrypt_key.as_ref().map(|_| "[redacted]"),
            )
            .field("configured", &self.configured)
            .finish_non_exhaustive()
    }
}

impl FormProtocolConfig {
    pub fn other_field(&self) -> &[OtherField] {
        &self.other_field
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_camel_case_enums_and_other_fields() {
        let config = FormProtocolConfig {
            app_id: "app-1".to_string(),
            app_name: "Form app".to_string(),
            client_id: "client".to_string(),
            client_secret: "secret".to_string(),
            app_code: "form-app".to_string(),
            app_template: "FORM".to_string(),
            login_url: Some("https://login.example.com".to_string()),
            username_field: Some("username".to_string()),
            password_field: Some("password".to_string()),
            username_encrypt_type: Some(FormEncryptType::Aes),
            username_encrypt_key: Some("username-key".to_string()),
            password_encrypt_type: Some(FormEncryptType::Md5),
            password_encrypt_key: Some("password-key".to_string()),
            submit_type: Some(FormSubmitType::Post),
            other_field: vec![OtherField {
                field_name: Some("tenant".to_string()),
                field_value: Some("brainid".to_string()),
            }],
            configured: Some(true),
        };
        let json = serde_json::to_value(&config).expect("form protocol config serializes");
        assert_eq!(json["appId"], "app-1");
        assert_eq!(json["usernameEncryptType"], "aes");
        assert_eq!(json["passwordEncryptType"], "md5");
        assert_eq!(json["submitType"], "post");
        assert_eq!(json["otherField"][0]["fieldName"], "tenant");
        let decoded: FormProtocolConfig =
            serde_json::from_value(json).expect("form protocol config deserializes");
        assert_eq!(decoded, config);
    }

    #[test]
    fn defaults_other_fields_to_empty() {
        let config = FormProtocolConfig::default();
        assert!(config.other_field().is_empty());
    }
}
