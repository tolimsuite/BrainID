use chrono::{DateTime, Utc};
use serde::{Deserialize, Deserializer, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct CasTicket {
    pub ticket_type: Option<String>,
    pub app_id: Option<String>,
    pub user_id: Option<String>,
    pub username: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub full_name: Option<String>,
    pub nick_name: Option<String>,
    pub service_url: Option<String>,
    pub issued_at: Option<DateTime<Utc>>,
    pub expires_at: Option<DateTime<Utc>>,
    #[serde(default, deserialize_with = "deserialize_proxies")]
    pub proxies: Vec<String>,
}

impl CasTicket {
    pub fn is_expired_at(&self, now: DateTime<Utc>) -> bool {
        match self.expires_at {
            Some(expires_at) => expires_at < now,
            None => true,
        }
    }
}

fn deserialize_proxies<'de, D>(deserializer: D) -> Result<Vec<String>, D::Error>
where
    D: Deserializer<'de>,
{
    Option::<Vec<String>>::deserialize(deserializer).map(Option::unwrap_or_default)
}

#[cfg(test)]
mod tests {
    use chrono::TimeZone;

    use super::*;

    #[test]
    fn serializes_legacy_camel_case_ticket_fields() {
        let issued_at = Utc.with_ymd_and_hms(2026, 12, 22, 10, 0, 0).unwrap();
        let ticket = CasTicket {
            ticket_type: Some("ST".to_string()),
            app_id: Some("app-id".to_string()),
            user_id: Some("user-id".to_string()),
            username: Some("alice".to_string()),
            service_url: Some("https://app.example.com/cas".to_string()),
            issued_at: Some(issued_at),
            expires_at: Some(issued_at + chrono::Duration::seconds(60)),
            proxies: vec!["https://proxy.example.com/cas".to_string()],
            ..Default::default()
        };
        let value = serde_json::to_value(&ticket).unwrap();
        assert_eq!(value["ticketType"], "ST");
        assert_eq!(value["userId"], "user-id");
        assert_eq!(value["serviceUrl"], "https://app.example.com/cas");
        assert_eq!(value["proxies"][0], "https://proxy.example.com/cas");
        assert!(value["issuedAt"].is_string());
        let decoded: CasTicket = serde_json::from_value(value).unwrap();
        assert_eq!(decoded, ticket);
    }

    #[test]
    fn defaults_null_proxies_to_empty_list() {
        let decoded: CasTicket =
            serde_json::from_str(r#"{"ticketType":"ST","proxies":null,"expiresAt":null}"#).unwrap();
        assert!(decoded.proxies.is_empty());
        assert!(decoded.expires_at.is_none());
        assert!(decoded.is_expired_at(Utc::now()));
    }
}
