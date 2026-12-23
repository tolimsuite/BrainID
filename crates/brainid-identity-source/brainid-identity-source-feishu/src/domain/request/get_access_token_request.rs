use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct GetAccessTokenRequest {
    #[serde(rename = "app_id")]
    pub app_id: String,
    #[serde(rename = "app_secret")]
    pub app_secret: String,
}

impl GetAccessTokenRequest {
    pub fn new(app_id: impl Into<String>, app_secret: impl Into<String>) -> Self {
        Self {
            app_id: app_id.into(),
            app_secret: app_secret.into(),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_feishu_field_names() {
        let json =
            serde_json::to_string(&GetAccessTokenRequest::new("app-id", "app-secret")).unwrap();
        assert!(json.contains(r#""app_id":"app-id""#));
        assert!(json.contains(r#""app_secret":"app-secret""#));
        let decoded: GetAccessTokenRequest =
            serde_json::from_str(r#"{"app_id":"app-id","app_secret":"app-secret"}"#).unwrap();
        assert_eq!(decoded, GetAccessTokenRequest::new("app-id", "app-secret"));
    }
}
