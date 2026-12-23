use std::fmt;
use std::str::FromStr;

use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde::{Deserialize, Deserializer, Serialize, Serializer};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum DingTalkEventType {
    CheckUrl,
    UserAddOrg,
    UserModifyOrg,
    UserLeaveOrg,
    UserActiveOrg,
    OrgDeptCreate,
    OrgDeptModify,
    OrgDeptRemove,
}

impl DingTalkEventType {
    pub const ALL: [Self; 8] = [
        Self::CheckUrl,
        Self::UserAddOrg,
        Self::UserModifyOrg,
        Self::UserLeaveOrg,
        Self::UserActiveOrg,
        Self::OrgDeptCreate,
        Self::OrgDeptModify,
        Self::OrgDeptRemove,
    ];

    pub const fn code_str(self) -> &'static str {
        match self {
            Self::CheckUrl => "check_url",
            Self::UserAddOrg => "user_add_org",
            Self::UserModifyOrg => "user_modify_org",
            Self::UserLeaveOrg => "user_leave_org",
            Self::UserActiveOrg => "user_active_org",
            Self::OrgDeptCreate => "org_dept_create",
            Self::OrgDeptModify => "org_dept_modify",
            Self::OrgDeptRemove => "org_dept_remove",
        }
    }

    pub const fn name(self) -> &'static str {
        match self {
            Self::CheckUrl => "URL verification",
            Self::UserAddOrg => "User added to organization",
            Self::UserModifyOrg => "User updated",
            Self::UserLeaveOrg => "User left organization",
            Self::UserActiveOrg => "User activated in organization",
            Self::OrgDeptCreate => "Department created",
            Self::OrgDeptModify => "Department updated",
            Self::OrgDeptRemove => "Department removed",
        }
    }

    pub fn from_code(code: &str) -> Option<Self> {
        Self::ALL.into_iter().find(|value| value.code_str() == code)
    }

    pub fn get_type(code: &str) -> Result<Self, BrainIdException> {
        Self::from_code(code).ok_or_else(|| {
            BrainIdException::new(Messages::get0("error.identity_source.event_type.not_found"))
        })
    }
}

impl BaseEnum for DingTalkEventType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        self.name().to_string()
    }
}

impl fmt::Display for DingTalkEventType {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(self.code_str())
    }
}

impl FromStr for DingTalkEventType {
    type Err = BrainIdException;

    fn from_str(code: &str) -> Result<Self, Self::Err> {
        Self::get_type(code)
    }
}

impl Serialize for DingTalkEventType {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        serializer.serialize_str(self.code_str())
    }
}

impl<'de> Deserialize<'de> for DingTalkEventType {
    fn deserialize<D: Deserializer<'de>>(deserializer: D) -> Result<Self, D::Error> {
        let code = String::deserialize(deserializer)?;
        Self::from_code(&code).ok_or_else(|| {
            serde::de::Error::custom(Messages::get0("error.identity_source.event_type.not_found"))
        })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_every_event_code() {
        for value in DingTalkEventType::ALL {
            assert_eq!(
                DingTalkEventType::get_type(value.code_str()).unwrap(),
                value
            );
            assert_eq!(value.to_string(), value.code_str());
            assert_eq!(value.code(), value.code_str());
            assert_eq!(value.desc(), value.name());
            assert_eq!(
                serde_json::to_string(&value).unwrap(),
                format!("\"{}\"", value.code_str())
            );
        }
    }

    #[test]
    fn rejects_unknown_event_code_with_localized_message() {
        let error = DingTalkEventType::get_type("unknown").unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.identity_source.event_type.not_found")
        );
        assert!(serde_json::from_str::<DingTalkEventType>("\"unknown\"").is_err());
        assert_eq!(
            "user_leave_org".parse::<DingTalkEventType>().unwrap(),
            DingTalkEventType::UserLeaveOrg
        );
    }
}
