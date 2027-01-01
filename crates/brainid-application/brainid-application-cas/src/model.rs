use chrono::Duration;
use serde::{Deserialize, Serialize};

#[derive(Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct CasProtocolConfig {
    pub app_id: String,
    pub app_name: String,
    pub client_id: String,
    pub client_secret: String,
    pub app_code: String,
    pub app_template: String,
    pub service_urls: Vec<String>,
    #[serde(with = "brainid_application_core::duration")]
    pub ticket_time_to_live: Option<Duration>,
    #[serde(with = "brainid_application_core::duration")]
    pub pgt_time_to_live: Option<Duration>,
    pub configured: Option<bool>,
}

impl std::fmt::Debug for CasProtocolConfig {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("CasProtocolConfig")
            .field("app_id", &self.app_id)
            .field("app_code", &self.app_code)
            .field("client_id", &self.client_id)
            .field(
                "client_secret",
                &(!self.client_secret.is_empty()).then_some("[redacted]"),
            )
            .field("configured", &self.configured)
            .finish_non_exhaustive()
    }
}

impl CasProtocolConfig {
    pub fn service_urls(&self) -> &[String] {
        &self.service_urls
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_camel_case_and_iso_durations() {
        let config = CasProtocolConfig {
            app_id: "app-1".to_string(),
            app_name: "CAS app".to_string(),
            client_id: "client".to_string(),
            client_secret: "secret".to_string(),
            app_code: "cas-app".to_string(),
            app_template: "CAS".to_string(),
            service_urls: vec!["https://app.example.com/cas".to_string()],
            ticket_time_to_live: Some(Duration::seconds(60)),
            pgt_time_to_live: Some(Duration::seconds(28800)),
            configured: Some(true),
        };
        let json = serde_json::to_value(&config).expect("cas protocol config serializes");
        assert_eq!(json["appId"], "app-1");
        assert_eq!(json["serviceUrls"][0], "https://app.example.com/cas");
        assert_eq!(json["ticketTimeToLive"], "PT1M");
        assert_eq!(json["pgtTimeToLive"], "PT8H");
        assert_eq!(json["configured"], true);
        let decoded: CasProtocolConfig =
            serde_json::from_value(json).expect("cas protocol config deserializes");
        assert_eq!(decoded, config);
    }

    #[test]
    fn defaults_collections_to_empty() {
        let config = CasProtocolConfig::default();
        assert!(config.service_urls().is_empty());
        let json = serde_json::to_value(&config).expect("default config serializes");
        assert_eq!(json["serviceUrls"], serde_json::json!([]));
    }
}
