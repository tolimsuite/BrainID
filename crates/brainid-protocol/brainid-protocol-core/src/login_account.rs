use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct LoginAccount {
    pub app_id: Option<String>,
    pub user_id: Option<String>,
    pub username: Option<String>,
    pub password: Option<String>,
    pub is_default: Option<bool>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_login_account_with_legacy_field_names() {
        let account = LoginAccount {
            app_id: Some("app-id".to_string()),
            user_id: Some("user-id".to_string()),
            username: Some("alice".to_string()),
            password: Some("secret".to_string()),
            is_default: Some(true),
        };

        let value = serde_json::to_value(&account).unwrap();
        assert_eq!(value["appId"], "app-id");
        assert_eq!(value["userId"], "user-id");
        assert_eq!(value["username"], "alice");
        assert_eq!(value["password"], "secret");
        assert_eq!(value["isDefault"], true);
        let decoded: LoginAccount = serde_json::from_value(value).unwrap();
        assert_eq!(decoded, account);
    }

    #[test]
    fn defaults_all_optional_fields() {
        let account: LoginAccount = serde_json::from_str("{}").unwrap();
        assert_eq!(account, LoginAccount::default());
        assert!(account.is_default.is_none());
    }
}
