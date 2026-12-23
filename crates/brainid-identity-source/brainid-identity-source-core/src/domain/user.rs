use serde::{Deserialize, Serialize};

use crate::domain::UserDetail;

#[derive(Debug, Clone, Default, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct User {
    pub user_id: String,
    pub avatar: Option<String>,
    pub phone_area_code: Option<String>,
    pub phone: Option<String>,
    pub email: Option<String>,
    pub org_email: Option<String>,
    pub dept_id_list: Vec<String>,
    pub active: Option<bool>,
    pub user_detail: Option<UserDetail>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_camel_case_field_names() {
        let user = User {
            user_id: "u-1".to_string(),
            avatar: Some("avatar".to_string()),
            phone_area_code: Some("86".to_string()),
            phone: Some("13800138000".to_string()),
            email: Some("user@example.com".to_string()),
            org_email: None,
            dept_id_list: vec!["1".to_string(), "2".to_string()],
            active: Some(true),
            user_detail: Some(UserDetail {
                name: Some("Name".to_string()),
                nick_name: Some("Nick".to_string()),
            }),
        };
        let json = serde_json::to_value(&user).unwrap();
        assert_eq!(json["userId"], "u-1");
        assert_eq!(json["phoneAreaCode"], "86");
        assert_eq!(json["deptIdList"][1], "2");
        assert_eq!(json["userDetail"]["nickName"], "Nick");
        let decoded: User = serde_json::from_value(json).unwrap();
        assert_eq!(decoded, user);
    }

    #[test]
    fn users_with_equal_fields_are_distinct_only_by_value() {
        let user = User {
            user_id: "u-1".to_string(),
            ..Default::default()
        };
        assert_eq!(user, user.clone());
        let other = User {
            user_id: "u-2".to_string(),
            ..Default::default()
        };
        assert_ne!(user, other);
    }
}
