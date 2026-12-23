use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum IdentitySourceEventReceiveType {
    UserAdd,
    UserModify,
    UserLeave,
    UserRemove,
    DeptCreate,
    DeptModify,
    DeptRemove,
}

impl IdentitySourceEventReceiveType {
    pub const fn code(self) -> &'static str {
        match self {
            Self::UserAdd => "USER_ADD",
            Self::UserModify => "USER_MODIFY",
            Self::UserLeave => "USER_LEAVE",
            Self::UserRemove => "USER_REMOVE",
            Self::DeptCreate => "DEPT_CREATE",
            Self::DeptModify => "DEPT_MODIFY",
            Self::DeptRemove => "DEPT_REMOVE",
        }
    }
}

impl std::fmt::Display for IdentitySourceEventReceiveType {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter.write_str(self.code())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_uppercase_event_names() {
        let value = IdentitySourceEventReceiveType::DeptRemove;
        assert_eq!(value.code(), "DEPT_REMOVE");
        assert_eq!(serde_json::to_string(&value).unwrap(), "\"DEPT_REMOVE\"");
        let decoded: IdentitySourceEventReceiveType = serde_json::from_str("\"USER_ADD\"").unwrap();
        assert_eq!(decoded, IdentitySourceEventReceiveType::UserAdd);
    }
}
