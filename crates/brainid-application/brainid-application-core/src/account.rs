use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccount {
    pub app_id: Option<String>,
    pub user_id: Option<String>,
    pub account: Option<String>,
    pub password: Option<String>,
    pub defaulted: Option<bool>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_camel_case_and_round_trips() {
        let account = AppAccount {
            app_id: Some("app-1".to_string()),
            user_id: Some("user-1".to_string()),
            account: Some("alice".to_string()),
            password: Some("secret".to_string()),
            defaulted: Some(true),
        };
        let json = serde_json::to_value(&account).expect("account serializes");
        assert_eq!(json["appId"], "app-1");
        assert_eq!(json["userId"], "user-1");
        assert_eq!(json["account"], "alice");
        assert_eq!(json["password"], "secret");
        assert_eq!(json["defaulted"], true);
        let decoded: AppAccount = serde_json::from_value(json).expect("account deserializes");
        assert_eq!(decoded, account);
    }
}
