use serde::{Deserialize, Serialize};

/// Access token persisted in Redis and returned by the token endpoint.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub struct AccessToken {
    pub client_id: String,
    pub value: String,
    pub expires_in: i32,
}

impl AccessToken {
    pub fn new(client_id: impl Into<String>, value: impl Into<String>, expires_in: i32) -> Self {
        Self {
            client_id: client_id.into(),
            value: value.into(),
            expires_in,
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct GetAccessTokenRequest {
    pub client_id: Option<String>,
    pub client_secret: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct GetAccessTokenResponse {
    #[serde(skip_serializing_if = "Option::is_none", default)]
    pub access_token: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none", default)]
    pub expires_in: Option<i32>,
    #[serde(default)]
    pub code: String,
    #[serde(default)]
    pub msg: String,
}

#[cfg(test)]
mod tests {
    use serde_json::json;

    use super::*;

    #[test]
    fn access_token_uses_snake_case_property_names() {
        let token = AccessToken::new("client-id", "token-value", 7200);
        let value = serde_json::to_value(&token).unwrap();
        assert_eq!(value["client_id"], "client-id");
        assert_eq!(value["value"], "token-value");
        assert_eq!(value["expires_in"], 7200);
        assert_eq!(serde_json::from_value::<AccessToken>(value).unwrap(), token);
    }

    #[test]
    fn token_response_omits_absent_fields() {
        let response = GetAccessTokenResponse {
            access_token: None,
            expires_in: None,
            code: "10003".to_string(),
            msg: "invalid".to_string(),
        };
        assert_eq!(
            serde_json::to_value(response).unwrap(),
            json!({"code": "10003", "msg": "invalid"})
        );
    }

    #[test]
    fn request_deserialises_snake_case_fields() {
        let request: GetAccessTokenRequest =
            serde_json::from_value(json!({"client_id": "c", "client_secret": "s"})).unwrap();
        assert_eq!(request.client_id.as_deref(), Some("c"));
        assert_eq!(request.client_secret.as_deref(), Some("s"));
    }
}
