use brainid_application_core::validation::is_valid_url;
use brainid_communal::enums::app::{SamlNameIdFormat, SamlNameIdValueType};
use brainid_communal::validation::ValidationViolation;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppSamlSaveConfigParam {
    pub init_login_url: Option<String>,
    pub sp_entity_id: Option<String>,
    pub acs_url: Option<String>,
    pub name_id_format: Option<SamlNameIdFormat>,
    pub name_id_value_type: Option<SamlNameIdValueType>,
    #[serde(deserialize_with = "brainid_application_core::numeric::deserialize_optional_i32")]
    pub assertion_time_to_live: Option<i32>,
    pub sign_assertion: Option<bool>,
    pub slo_url: Option<String>,
    pub sp_signing_certificate: Option<String>,
    pub require_signed_requests: Option<bool>,
    pub encrypt_assertion: Option<bool>,
    pub sp_encryption_certificate: Option<String>,
}

impl AppSamlSaveConfigParam {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        if self
            .sp_entity_id
            .as_deref()
            .is_none_or(|value| value.trim().is_empty())
        {
            violations.push(ValidationViolation::new(
                "spEntityId",
                "validation.application.saml.sp_entity_id.required",
            ));
        }
        if self
            .acs_url
            .as_deref()
            .is_none_or(|value| value.trim().is_empty())
        {
            violations.push(ValidationViolation::new(
                "acsUrl",
                "validation.application.saml.acs_url.required",
            ));
        }
        if self
            .acs_url
            .as_deref()
            .is_some_and(|value| !is_valid_url(value))
        {
            violations.push(ValidationViolation::new(
                "acsUrl",
                "validation.application.saml.acs_url.invalid",
            ));
        }
        if self.name_id_format.is_none() {
            violations.push(ValidationViolation::new(
                "nameIdFormat",
                "validation.application.saml.name_id_format.required",
            ));
        }
        if self.name_id_value_type.is_none() {
            violations.push(ValidationViolation::new(
                "nameIdValueType",
                "validation.application.saml.name_id_value_type.required",
            ));
        }
        match self.assertion_time_to_live {
            None => violations.push(ValidationViolation::new(
                "assertionTimeToLive",
                "validation.application.saml.assertion_ttl.required",
            )),
            Some(value) if !(60..=3600).contains(&value) => {
                violations.push(ValidationViolation::new(
                    "assertionTimeToLive",
                    "validation.application.saml.assertion_ttl.range",
                ))
            }
            Some(_) => {}
        }
        if self.sign_assertion.is_none() {
            violations.push(ValidationViolation::new(
                "signAssertion",
                "validation.application.saml.sign_assertion.required",
            ));
        }
        if self
            .slo_url
            .as_deref()
            .is_some_and(|value| !is_valid_url(value))
        {
            violations.push(ValidationViolation::new(
                "sloUrl",
                "validation.application.saml.slo_url.invalid",
            ));
        }
        if self.require_signed_requests == Some(true)
            && self
                .sp_signing_certificate
                .as_deref()
                .is_none_or(|value| value.trim().is_empty())
        {
            violations.push(ValidationViolation::new(
                "signingConfigValid",
                "validation.application.saml.signing_certificate.required",
            ));
        }
        if self.require_signed_requests.is_none() {
            violations.push(ValidationViolation::new(
                "requireSignedRequests",
                "validation.application.saml.require_signed_requests.required",
            ));
        }
        if self.encrypt_assertion.is_none() {
            violations.push(ValidationViolation::new(
                "encryptAssertion",
                "validation.application.saml.encrypt_assertion.required",
            ));
        }
        if self.encrypt_assertion == Some(true)
            && self
                .sp_encryption_certificate
                .as_deref()
                .is_none_or(|value| value.trim().is_empty())
        {
            violations.push(ValidationViolation::new(
                "encryptionConfigValid",
                "validation.application.saml.encryption_certificate.required",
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
pub struct AppSamlConfigGetResult {
    pub app_id: Option<String>,
    pub init_login_url: Option<String>,
    pub sp_entity_id: Option<String>,
    pub acs_url: Option<String>,
    pub name_id_format: Option<SamlNameIdFormat>,
    pub name_id_value_type: Option<SamlNameIdValueType>,
    pub assertion_time_to_live: Option<String>,
    pub sign_assertion: Option<bool>,
    pub slo_url: Option<String>,
    pub sp_signing_certificate: Option<String>,
    pub require_signed_requests: Option<bool>,
    pub encrypt_assertion: Option<bool>,
    pub sp_encryption_certificate: Option<String>,
    pub protocol_endpoint: Option<AppSamlProtocolEndpoint>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppSamlProtocolEndpoint {
    pub idp_entity_id: String,
    pub idp_metadata_endpoint: String,
    pub idp_sso_endpoint: String,
    pub idp_slo_endpoint: String,
}

#[cfg(test)]
mod tests {
    #[test]
    fn accepts_numeric_string_time_to_live_values_from_the_form() {
        let param: AppSamlSaveConfigParam =
            serde_json::from_value(serde_json::json!({"assertionTimeToLive": "300"})).unwrap();
        assert_eq!(param.assertion_time_to_live, Some(300));
    }

    use super::*;

    fn valid_param() -> AppSamlSaveConfigParam {
        AppSamlSaveConfigParam {
            sp_entity_id: Some("https://sp.example.com".to_string()),
            acs_url: Some("https://sp.example.com/acs".to_string()),
            name_id_format: Some(SamlNameIdFormat::Email),
            name_id_value_type: Some(SamlNameIdValueType::UserId),
            assertion_time_to_live: Some(300),
            sign_assertion: Some(true),
            require_signed_requests: Some(false),
            encrypt_assertion: Some(false),
            ..AppSamlSaveConfigParam::default()
        }
    }

    #[test]
    fn deserializes_enum_codes_from_configuration_map() {
        let json = "{\"spEntityId\":\"https://sp.example.com\",\"acsUrl\":\"https://sp.example.com/acs\",\"nameIdFormat\":\"email\",\"nameIdValueType\":\"user_id\",\"assertionTimeToLive\":300,\"signAssertion\":true}";
        let param: AppSamlSaveConfigParam =
            serde_json::from_str(json).expect("saml param deserializes");
        assert_eq!(param.name_id_format, Some(SamlNameIdFormat::Email));
        assert_eq!(param.name_id_value_type, Some(SamlNameIdValueType::UserId));
    }

    #[test]
    fn validates_a_valid_parameter() {
        assert!(valid_param().validate().is_ok());
    }

    #[test]
    fn reports_missing_required_fields() {
        let violations = AppSamlSaveConfigParam::default()
            .validate()
            .expect_err("empty param is rejected");
        let fields: Vec<_> = violations.iter().map(ValidationViolation::field).collect();
        assert_eq!(
            fields,
            vec![
                "spEntityId",
                "acsUrl",
                "nameIdFormat",
                "nameIdValueType",
                "assertionTimeToLive",
                "signAssertion",
                "requireSignedRequests",
                "encryptAssertion",
            ]
        );
    }

    #[test]
    fn rejects_invalid_urls_and_ttl_ranges() {
        let mut param = valid_param();
        param.acs_url = Some("not-a-url".to_string());
        param.slo_url = Some("not-a-url".to_string());
        param.assertion_time_to_live = Some(59);
        let violations = param.validate().expect_err("invalid values are rejected");
        let keys: Vec<_> = violations
            .iter()
            .map(|violation| violation.message_key())
            .collect();
        assert!(keys.contains(&"validation.application.saml.acs_url.invalid"));
        assert!(keys.contains(&"validation.application.saml.slo_url.invalid"));
        assert!(keys.contains(&"validation.application.saml.assertion_ttl.range"));
    }

    #[test]
    fn requires_certificates_for_signed_requests_and_encrypted_assertions() {
        let mut param = valid_param();
        param.require_signed_requests = Some(true);
        param.encrypt_assertion = Some(true);
        let violations = param.validate().expect_err("certificates are required");
        let keys: Vec<_> = violations
            .iter()
            .map(|violation| violation.message_key())
            .collect();
        assert_eq!(
            keys,
            vec![
                "validation.application.saml.signing_certificate.required",
                "validation.application.saml.encryption_certificate.required",
            ]
        );
        param.sp_signing_certificate = Some(" ".to_string());
        assert!(param.validate().is_err());
        param.sp_signing_certificate = Some("cert".to_string());
        param.sp_encryption_certificate = Some("cert".to_string());
        assert!(param.validate().is_ok());
    }
}
