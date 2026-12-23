use serde::{Deserialize, Serialize};

fn default_user_id_type() -> String {
    "user_id".to_string()
}

fn default_department_id_type() -> String {
    "department_id".to_string()
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct BaseRequest {
    #[serde(rename = "user_id_type", default = "default_user_id_type")]
    pub user_id_type: String,
    #[serde(rename = "departmentId_type", default = "default_department_id_type")]
    pub department_id_type: String,
}

impl Default for BaseRequest {
    fn default() -> Self {
        Self {
            user_id_type: default_user_id_type(),
            department_id_type: default_department_id_type(),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_feishu_query_names() {
        let json = serde_json::to_value(BaseRequest::default()).unwrap();
        assert_eq!(json["user_id_type"], "user_id");
        assert_eq!(json["departmentId_type"], "department_id");
        let decoded: BaseRequest = serde_json::from_value(serde_json::json!({})).unwrap();
        assert_eq!(decoded, BaseRequest::default());
    }
}
