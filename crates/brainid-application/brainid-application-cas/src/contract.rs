use brainid_application_core::validation::is_valid_url;
use brainid_communal::validation::ValidationViolation;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppCasSaveConfigParam {
    pub init_login_url: Option<String>,
    pub service_urls: Vec<String>,
    #[serde(deserialize_with = "brainid_application_core::numeric::deserialize_optional_i32")]
    pub ticket_time_to_live: Option<i32>,
    #[serde(deserialize_with = "brainid_application_core::numeric::deserialize_optional_i32")]
    pub pgt_time_to_live: Option<i32>,
}

impl AppCasSaveConfigParam {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        if self.service_urls.is_empty() {
            violations.push(ValidationViolation::new(
                "serviceUrls",
                "validation.application.cas.service_urls.required",
            ));
        }
        for url in &self.service_urls {
            if url.trim().is_empty() {
                violations.push(ValidationViolation::new(
                    "serviceUrls",
                    "validation.application.cas.service_url.required",
                ));
            }
            if !is_valid_url(url) {
                violations.push(ValidationViolation::new(
                    "serviceUrls",
                    "validation.application.cas.service_url.invalid",
                ));
            }
        }
        match self.ticket_time_to_live {
            None => violations.push(ValidationViolation::new(
                "ticketTimeToLive",
                "validation.application.cas.ticket_ttl.required",
            )),
            Some(value) if !(10..=600).contains(&value) => {
                violations.push(ValidationViolation::new(
                    "ticketTimeToLive",
                    "validation.application.cas.ticket_ttl.range",
                ))
            }
            Some(_) => {}
        }
        match self.pgt_time_to_live {
            None => violations.push(ValidationViolation::new(
                "pgtTimeToLive",
                "validation.application.cas.pgt_ttl.required",
            )),
            Some(value) if !(60..=2_592_000).contains(&value) => {
                violations.push(ValidationViolation::new(
                    "pgtTimeToLive",
                    "validation.application.cas.pgt_ttl.range",
                ))
            }
            Some(_) => {}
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
pub struct AppCasConfigGetResult {
    pub app_id: Option<String>,
    pub init_login_url: Option<String>,
    pub service_urls: Vec<String>,
    pub ticket_time_to_live: Option<String>,
    pub pgt_time_to_live: Option<String>,
    pub protocol_endpoint: Option<AppCasProtocolEndpoint>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppCasProtocolEndpoint {
    pub idp_login_endpoint: String,
    pub idp_logout_endpoint: String,
    pub idp_service_validate_endpoint: String,
    pub idp_p3_service_validate_endpoint: String,
    pub idp_validate_endpoint: String,
    pub idp_proxy_endpoint: String,
    pub idp_proxy_validate_endpoint: String,
    pub idp_p3_proxy_validate_endpoint: String,
}

#[cfg(test)]
mod tests {
    #[test]
    fn accepts_numeric_string_time_to_live_values_from_the_form() {
        let param: AppCasSaveConfigParam =
            serde_json::from_value(serde_json::json!({"ticketTimeToLive": "90"})).unwrap();
        assert_eq!(param.ticket_time_to_live, Some(90));
    }

    use super::*;

    fn valid_param() -> AppCasSaveConfigParam {
        AppCasSaveConfigParam {
            init_login_url: Some("https://app.example.com/login".to_string()),
            service_urls: vec!["https://app.example.com/cas".to_string()],
            ticket_time_to_live: Some(90),
            pgt_time_to_live: Some(3600),
        }
    }

    #[test]
    fn validates_a_valid_parameter() {
        assert!(valid_param().validate().is_ok());
    }

    #[test]
    fn requires_service_urls_and_ttls() {
        let param = AppCasSaveConfigParam::default();
        let violations = param.validate().expect_err("empty param is rejected");
        let fields: Vec<_> = violations.iter().map(ValidationViolation::field).collect();
        assert_eq!(
            fields,
            vec!["serviceUrls", "ticketTimeToLive", "pgtTimeToLive"]
        );
        let keys: Vec<_> = violations
            .iter()
            .map(|violation| violation.message_key())
            .collect();
        assert_eq!(
            keys,
            vec![
                "validation.application.cas.service_urls.required",
                "validation.application.cas.ticket_ttl.required",
                "validation.application.cas.pgt_ttl.required",
            ]
        );
    }

    #[test]
    fn rejects_blank_and_invalid_service_urls() {
        let mut param = valid_param();
        param.service_urls = vec![" ".to_string(), "not-a-url".to_string()];
        let violations = param.validate().expect_err("bad urls are rejected");
        let keys: Vec<_> = violations
            .iter()
            .map(|violation| violation.message_key())
            .collect();
        assert!(keys.contains(&"validation.application.cas.service_url.required"));
        assert!(keys.contains(&"validation.application.cas.service_url.invalid"));
    }

    #[test]
    fn enforces_ttl_ranges() {
        let mut param = valid_param();
        param.ticket_time_to_live = Some(9);
        param.pgt_time_to_live = Some(2_592_001);
        let violations = param
            .validate()
            .expect_err("out of range ttls are rejected");
        let keys: Vec<_> = violations
            .iter()
            .map(|violation| violation.message_key())
            .collect();
        assert_eq!(
            keys,
            vec![
                "validation.application.cas.ticket_ttl.range",
                "validation.application.cas.pgt_ttl.range",
            ]
        );
        param.ticket_time_to_live = Some(600);
        param.pgt_time_to_live = Some(60);
        assert!(param.validate().is_ok());
    }

    #[test]
    fn deserializes_unknown_fields_ignored() {
        let json = serde_json::json!({
            "initLoginUrl": "https://app.example.com/login",
            "serviceUrls": ["https://app.example.com/cas"],
            "ticketTimeToLive": 60,
            "pgtTimeToLive": 120,
            "unknown": "ignored"
        });
        let param: AppCasSaveConfigParam =
            serde_json::from_value(json).expect("param deserializes");
        assert_eq!(param.ticket_time_to_live, Some(60));
        assert_eq!(param.service_urls.len(), 1);
    }
}
