use serde::{Deserialize, Serialize};

use crate::domain::BaseResponse;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct GetAccessTokenResponse {
    #[serde(flatten)]
    pub base: BaseResponse,
    #[serde(
        rename = "tenant_access_token",
        default,
        skip_serializing_if = "Option::is_none"
    )]
    pub tenant_access_token: Option<String>,
    #[serde(default)]
    pub expire: i64,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn deserializes_token_response() {
        let decoded: GetAccessTokenResponse = serde_json::from_str(
            r#"{"code":0,"msg":"ok","tenant_access_token":"token-1","expire":7200}"#,
        )
        .unwrap();
        assert!(decoded.base.is_success());
        assert_eq!(decoded.tenant_access_token.as_deref(), Some("token-1"));
        assert_eq!(decoded.expire, 7200);
    }
}
