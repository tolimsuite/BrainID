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

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct LogoutNotificationMessage {
    pub app_id: String,
    pub client_id: String,
    pub token: String,
    pub jwks_uri: String,
}

impl LogoutNotificationMessage {
    pub fn new(
        app_id: impl Into<String>,
        client_id: impl Into<String>,
        token: impl Into<String>,
        jwks_uri: impl Into<String>,
    ) -> Self {
        Self {
            app_id: app_id.into(),
            client_id: client_id.into(),
            token: token.into(),
            jwks_uri: jwks_uri.into(),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::{ConfigRefreshMessage, LogoutNotificationMessage, SessionRevokedMessage};

    #[test]
    fn logout_notification_message_round_trips_the_signed_token() {
        let message = LogoutNotificationMessage::new(
            "app-1",
            "client-1",
            "signed.jwt.token",
            "https://auth.example.com/connect/jwks",
        );
        let json = serde_json::to_string(&message).unwrap();
        assert_eq!(
            json,
            r#"{"appId":"app-1","clientId":"client-1","token":"signed.jwt.token","jwksUri":"https://auth.example.com/connect/jwks"}"#
        );
        let decoded: LogoutNotificationMessage = serde_json::from_str(&json).unwrap();
        assert_eq!(decoded, message);
    }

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
