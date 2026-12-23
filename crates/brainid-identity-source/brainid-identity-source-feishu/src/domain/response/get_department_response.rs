use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct GetDepartmentResponse {
    #[serde(default)]
    pub name: Option<String>,
    #[serde(rename = "i18n_name", default)]
    pub i18n_name: Option<I18nName>,
    #[serde(rename = "parent_department_id", default)]
    pub parent_department_id: Option<String>,
    #[serde(rename = "department_id", default)]
    pub department_id: Option<String>,
    #[serde(rename = "open_department_id", default)]
    pub open_department_id: Option<String>,
    #[serde(rename = "leader_user_id", default)]
    pub leader_user_id: Option<String>,
    #[serde(rename = "chat_id", default)]
    pub chat_id: Option<String>,
    #[serde(default)]
    pub order: Option<String>,
    #[serde(rename = "member_count", default)]
    pub member_count: i32,
    #[serde(default)]
    pub status: Option<Status>,
    #[serde(rename = "create_group_chat", default)]
    pub create_group_chat: bool,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct I18nName {
    #[serde(rename = "zh_cn", default)]
    pub zh_cn: Option<String>,
    #[serde(rename = "ja_jp", default)]
    pub ja_jp: Option<String>,
    #[serde(rename = "en_us", default)]
    pub en_us: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct Status {
    #[serde(rename = "is_deleted", default)]
    pub is_deleted: bool,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn deserializes_department_fields() {
        let decoded: GetDepartmentResponse = serde_json::from_str(
            r#"{"name":"Engineering","i18n_name":{"zh_cn":"研发"},"parent_department_id":"0","department_id":"d-1","open_department_id":"od-1","order":"3","member_count":2,"status":{"is_deleted":true}}"#,
        )
        .unwrap();
        assert_eq!(decoded.name.as_deref(), Some("Engineering"));
        assert_eq!(decoded.i18n_name.unwrap().zh_cn.as_deref(), Some("研发"));
        assert_eq!(decoded.open_department_id.as_deref(), Some("od-1"));
        assert_eq!(decoded.order.as_deref(), Some("3"));
        assert_eq!(decoded.member_count, 2);
        assert!(decoded.status.unwrap().is_deleted);
    }
}
