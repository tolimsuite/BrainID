use brainid_communal::enums::app::{SamlNameIdFormat, SamlNameIdValueType};
use chrono::Duration;
use serde::{Deserialize, Serialize};

#[derive(Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SamlProtocolConfig {
    pub app_id: String,
    pub app_name: String,
    pub client_id: String,
    pub client_secret: String,
    pub app_code: String,
    pub app_template: String,
    pub sp_entity_id: Option<String>,
    pub acs_url: Option<String>,
    pub name_id_format: Option<SamlNameIdFormat>,
    pub name_id_value_type: Option<SamlNameIdValueType>,
    #[serde(with = "brainid_application_core::duration")]
    pub assertion_time_to_live: Option<Duration>,
    pub sign_assertion: Option<bool>,
    pub slo_url: Option<String>,
    pub sp_signing_certificate: Option<String>,
    pub require_signed_requests: Option<bool>,
    pub encrypt_assertion: Option<bool>,
    pub sp_encryption_certificate: Option<String>,
    pub signing_private_key: Option<String>,
    pub signing_certificate: Option<String>,
    pub configured: Option<bool>,
}

impl std::fmt::Debug for SamlProtocolConfig {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("SamlProtocolConfig")
            .field("app_id", &self.app_id)
            .field("app_code", &self.app_code)
            .field("client_id", &self.client_id)
            .field(
                "client_secret",
                &(!self.client_secret.is_empty()).then_some("[redacted]"),
            )
            .field("sp_entity_id", &self.sp_entity_id)
            .field("acs_url", &self.acs_url)
            .field(
                "signing_private_key",
                &self.signing_private_key.as_ref().map(|_| "[redacted]"),
            )
            .field("configured", &self.configured)
            .finish_non_exhaustive()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_camel_case_fields_and_iso_duration() {
        let config = SamlProtocolConfig {
            app_id: "app-1".to_string(),
            app_name: "SAML app".to_string(),
            client_id: "client".to_string(),
            client_secret: "secret".to_string(),
            app_code: "saml-app".to_string(),
            app_template: "SAML".to_string(),
            sp_entity_id: Some("https://sp.example.com".to_string()),
            acs_url: Some("https://sp.example.com/acs".to_string()),
            name_id_format: Some(SamlNameIdFormat::Email),
            name_id_value_type: Some(SamlNameIdValueType::Email),
            assertion_time_to_live: Some(Duration::seconds(300)),
            sign_assertion: Some(true),
            slo_url: Some("https://sp.example.com/slo".to_string()),
            sp_signing_certificate: Some("signing-cert".to_string()),
            require_signed_requests: Some(false),
            encrypt_assertion: Some(true),
            sp_encryption_certificate: Some("encryption-cert".to_string()),
            signing_private_key: Some("private-key".to_string()),
            signing_certificate: Some("idp-cert".to_string()),
            configured: Some(true),
        };
        let json = serde_json::to_value(&config).expect("saml protocol config serializes");
        assert_eq!(json["appId"], "app-1");
        assert_eq!(json["spEntityId"], "https://sp.example.com");
        assert_eq!(json["nameIdFormat"], "email");
        assert_eq!(json["nameIdValueType"], "email");
        assert_eq!(json["assertionTimeToLive"], "PT5M");
        assert_eq!(json["signingPrivateKey"], "private-key");
        assert_eq!(json["signingCertificate"], "idp-cert");
        let decoded: SamlProtocolConfig =
            serde_json::from_value(json).expect("saml protocol config deserializes");
        assert_eq!(decoded, config);
    }
}
