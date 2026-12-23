use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AbstractProtocolConfig {
    pub app_id: String,
    pub app_name: String,
    pub client_id: String,
    pub client_secret: String,
    pub app_code: String,
    pub app_template: String,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_protocol_base_fields_in_camel_case() {
        let config = AbstractProtocolConfig {
            app_id: "app-1".to_string(),
            app_name: "Console".to_string(),
            client_id: "client".to_string(),
            client_secret: "secret".to_string(),
            app_code: "console".to_string(),
            app_template: "oidc".to_string(),
        };
        let json = serde_json::to_value(&config).expect("protocol config serializes");
        assert_eq!(json["appId"], "app-1");
        assert_eq!(json["appName"], "Console");
        assert_eq!(json["clientId"], "client");
        assert_eq!(json["clientSecret"], "secret");
        assert_eq!(json["appCode"], "console");
        assert_eq!(json["appTemplate"], "oidc");
        let decoded: AbstractProtocolConfig =
            serde_json::from_value(json).expect("protocol config deserializes");
        assert_eq!(decoded, config);
    }
}
