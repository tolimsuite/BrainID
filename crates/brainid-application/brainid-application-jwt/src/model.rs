use brainid_communal::enums::app::{JwtBindingType, JwtIdTokenSubjectType};
use serde::{Deserialize, Serialize};

#[derive(Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct JwtProtocolConfig {
    pub app_id: String,
    pub app_name: String,
    pub client_id: String,
    pub client_secret: String,
    pub app_code: String,
    pub app_template: String,
    pub redirect_url: Option<String>,
    pub target_link_url: Option<String>,
    pub binding_type: Option<JwtBindingType>,
    pub id_token_time_to_live: Option<String>,
    pub jwt_public_key: Option<String>,
    pub jwt_private_key: Option<String>,
    pub id_token_subject_type: Option<JwtIdTokenSubjectType>,
    pub post_logout_redirect_uri: Option<String>,
    pub configured: Option<bool>,
}

impl std::fmt::Debug for JwtProtocolConfig {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("JwtProtocolConfig")
            .field("app_id", &self.app_id)
            .field("app_code", &self.app_code)
            .field("client_id", &self.client_id)
            .field(
                "client_secret",
                &(!self.client_secret.is_empty()).then_some("[redacted]"),
            )
            .field(
                "jwt_private_key",
                &self.jwt_private_key.as_ref().map(|_| "[redacted]"),
            )
            .field("configured", &self.configured)
            .finish_non_exhaustive()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_camel_case_fields_and_enums() {
        let config = JwtProtocolConfig {
            app_id: "app-1".to_string(),
            app_name: "JWT app".to_string(),
            client_id: "client".to_string(),
            client_secret: "secret".to_string(),
            app_code: "jwt-app".to_string(),
            app_template: "JWT".to_string(),
            redirect_url: Some("https://app.example.com/callback".to_string()),
            target_link_url: Some("https://app.example.com/home".to_string()),
            binding_type: Some(JwtBindingType::Post),
            id_token_time_to_live: Some("600".to_string()),
            jwt_public_key: Some("public".to_string()),
            jwt_private_key: Some("private".to_string()),
            id_token_subject_type: Some(JwtIdTokenSubjectType::UserId),
            post_logout_redirect_uri: Some("https://app.example.com/logout".to_string()),
            configured: Some(true),
        };
        let json = serde_json::to_value(&config).expect("jwt protocol config serializes");
        assert_eq!(json["appId"], "app-1");
        assert_eq!(json["bindingType"], "post");
        assert_eq!(json["idTokenSubjectType"], "user_id");
        assert_eq!(json["idTokenTimeToLive"], "600");
        assert_eq!(json["jwtPublicKey"], "public");
        assert_eq!(
            json["postLogoutRedirectUri"],
            "https://app.example.com/logout"
        );
        let decoded: JwtProtocolConfig =
            serde_json::from_value(json).expect("jwt protocol config deserializes");
        assert_eq!(decoded, config);
    }
}
