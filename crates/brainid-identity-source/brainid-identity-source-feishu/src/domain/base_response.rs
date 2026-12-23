use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct BaseResponse {
    #[serde(default)]
    pub code: i32,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub msg: Option<String>,
}

impl BaseResponse {
    pub fn is_success(&self) -> bool {
        self.code == 0
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn success_requires_zero_code() {
        assert!(BaseResponse::default().is_success());
        let failure = BaseResponse {
            code: 10003,
            msg: Some("invalid token".to_string()),
        };
        assert!(!failure.is_success());
        let decoded: BaseResponse = serde_json::from_str(r#"{"code":0,"msg":"ok"}"#).unwrap();
        assert!(decoded.is_success());
        assert_eq!(decoded.msg.as_deref(), Some("ok"));
    }
}
