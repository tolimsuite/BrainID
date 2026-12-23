use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ConfigRefreshMessage {
    pub bean_name: String,
}

impl ConfigRefreshMessage {
    pub fn new(bean_name: impl Into<String>) -> Self {
        Self {
            bean_name: bean_name.into(),
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SessionRevokedMessage {
    pub sid: String,
}

impl SessionRevokedMessage {
    pub fn new(sid: impl Into<String>) -> Self {
        Self { sid: sid.into() }
    }
}

#[cfg(test)]
mod tests {
    use super::{ConfigRefreshMessage, SessionRevokedMessage};

    #[test]
    fn session_revoked_message_round_trips_the_sid_field() {
        let message = SessionRevokedMessage::new("sid-hash");
        let json = serde_json::to_string(&message).unwrap();
        assert_eq!(json, r#"{"sid":"sid-hash"}"#);
        let decoded: SessionRevokedMessage = serde_json::from_str(&json).unwrap();
        assert_eq!(decoded, message);
    }

    #[test]
    fn config_refresh_message_round_trips_the_camel_case_bean_name() {
        let message = ConfigRefreshMessage::new("defaultSecurityFilterChain");
        let json = serde_json::to_string(&message).unwrap();
        assert_eq!(json, r#"{"beanName":"defaultSecurityFilterChain"}"#);
        let decoded: ConfigRefreshMessage = serde_json::from_str(&json).unwrap();
        assert_eq!(decoded, message);
        assert!(serde_json::from_str::<ConfigRefreshMessage>("{}").is_err());
    }
}
