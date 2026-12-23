use std::fmt;
use std::str::FromStr;

use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde::{Deserialize, Deserializer, Serialize, Serializer};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum FeiShuEventType {
    UrlVerification,
    UserAddOrg,
    UserModifyOrg,
    UserLeaveOrg,
    OrgDeptCreate,
    OrgDeptModify,
    OrgDeptRemove,
}

impl FeiShuEventType {
    pub const ALL: [Self; 7] = [
        Self::UrlVerification,
        Self::UserAddOrg,
        Self::UserModifyOrg,
        Self::UserLeaveOrg,
        Self::OrgDeptCreate,
        Self::OrgDeptModify,
        Self::OrgDeptRemove,
    ];

    pub const fn code_str(self) -> &'static str {
        match self {
            Self::UrlVerification => "url_verification",
            Self::UserAddOrg => "contact.user.created_v3",
            Self::UserModifyOrg => "contact.user.updated_v3",
            Self::UserLeaveOrg => "contact.user.deleted_v3",
            Self::OrgDeptCreate => "contact.department.created_v3",
            Self::OrgDeptModify => "contact.department.updated_v3",
            Self::OrgDeptRemove => "contact.department.deleted_v3",
        }
    }

    pub const fn name(self) -> &'static str {
        match self {
            Self::UrlVerification => "URL verification",
            Self::UserAddOrg => "User created",
            Self::UserModifyOrg => "User updated",
            Self::UserLeaveOrg => "User deleted",
            Self::OrgDeptCreate => "Department created",
            Self::OrgDeptModify => "Department updated",
            Self::OrgDeptRemove => "Department deleted",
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

impl BaseEnum for FeiShuEventType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        String::new()
    }
}

impl fmt::Display for FeiShuEventType {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(self.code_str())
    }
}

impl FromStr for FeiShuEventType {
    type Err = BrainIdException;

    fn from_str(code: &str) -> Result<Self, Self::Err> {
        Self::get_type(code)
    }
}

impl Serialize for FeiShuEventType {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        serializer.serialize_str(self.code_str())
    }
}

impl<'de> Deserialize<'de> for FeiShuEventType {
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
        for value in FeiShuEventType::ALL {
            assert_eq!(FeiShuEventType::get_type(value.code_str()).unwrap(), value);
            assert_eq!(value.to_string(), value.code_str());
            assert_eq!(value.code(), value.code_str());
            assert_eq!(value.desc(), "");
            assert_eq!(
                serde_json::to_string(&value).unwrap(),
                format!("\"{}\"", value.code_str())
            );
        }
    }

    #[test]
    fn rejects_unknown_event_code_with_localized_message() {
        let error = FeiShuEventType::get_type("unknown").unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.identity_source.event_type.not_found")
        );
        assert!(serde_json::from_str::<FeiShuEventType>("\"unknown\"").is_err());
        assert_eq!(
            "contact.department.deleted_v3"
                .parse::<FeiShuEventType>()
                .unwrap(),
            FeiShuEventType::OrgDeptRemove
        );
    }
}
