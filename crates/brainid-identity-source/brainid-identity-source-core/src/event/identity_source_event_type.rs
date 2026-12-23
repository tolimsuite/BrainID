use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "UPPERCASE")]
pub enum IdentitySourceEventType {
    Register,
    Destroy,
    Sync,
}

impl IdentitySourceEventType {
    pub const fn code(self) -> &'static str {
        match self {
            Self::Register => "REGISTER",
            Self::Destroy => "DESTROY",
            Self::Sync => "SYNC",
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_legacy_enum_names() {
        assert_eq!(
            serde_json::to_string(&IdentitySourceEventType::Destroy).unwrap(),
            "\"DESTROY\""
        );
        let decoded: IdentitySourceEventType = serde_json::from_str("\"SYNC\"").unwrap();
        assert_eq!(decoded, IdentitySourceEventType::Sync);
        assert_eq!(decoded.code(), "SYNC");
    }
}
