use std::fmt;

use serde::{Deserialize, Serialize};

use crate::enums::BaseEnum;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserType {
    #[serde(rename = "type")]
    pub r#type: String,
    pub name: String,
}

impl Default for UserType {
    fn default() -> Self {
        Self::user()
    }
}

impl UserType {
    pub const USER_TYPE: &'static str = "user";
    pub const ADMIN_TYPE: &'static str = "admin";

    pub fn new(r#type: impl Into<String>, name: impl Into<String>) -> Self {
        Self {
            r#type: r#type.into(),
            name: name.into(),
        }
    }

    pub fn user() -> Self {
        Self::new(Self::USER_TYPE, "User")
    }

    pub fn admin() -> Self {
        Self::new(Self::ADMIN_TYPE, "Administrator")
    }

    pub fn get_user_type(value: &str) -> Self {
        if value == Self::ADMIN_TYPE {
            Self::admin()
        } else {
            Self::user()
        }
    }

    pub fn is_admin(&self) -> bool {
        self.r#type == Self::ADMIN_TYPE
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Application {
    pub id: String,
    pub code: String,
    pub name: String,
    pub groups: Vec<ApplicationGroup>,
}

impl Application {
    pub fn new(
        id: impl Into<String>,
        code: impl Into<String>,
        name: impl Into<String>,
        groups: Vec<ApplicationGroup>,
    ) -> Self {
        Self {
            id: id.into(),
            code: code.into(),
            name: name.into(),
            groups,
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct ApplicationGroup {
    pub id: String,
    pub code: String,
    pub name: String,
}

impl ApplicationGroup {
    pub fn new(id: impl Into<String>, code: impl Into<String>, name: impl Into<String>) -> Self {
        Self {
            id: id.into(),
            code: code.into(),
            name: name.into(),
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum DataOrigin {
    Input,
    DingTalk,
    FeiShu,
}

impl DataOrigin {
    pub fn get_type(&self) -> &'static str {
        match self {
            Self::Input => "input",
            Self::DingTalk => "dingtalk",
            Self::FeiShu => "feishu",
        }
    }
}

impl BaseEnum for DataOrigin {
    fn code(&self) -> String {
        self.get_type().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Input => "Local".to_string(),
            Self::DingTalk => "DingTalk".to_string(),
            Self::FeiShu => "Feishu".to_string(),
        }
    }
}

impl fmt::Display for DataOrigin {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(self.get_type())
    }
}

impl Serialize for DataOrigin {
    fn serialize<S: serde::Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        serializer.serialize_str(self.get_type())
    }
}

impl<'de> Deserialize<'de> for DataOrigin {
    fn deserialize<D: serde::Deserializer<'de>>(deserializer: D) -> Result<Self, D::Error> {
        let value = String::deserialize(deserializer)?;
        match value.as_str() {
            "input" => Ok(Self::Input),
            "dingtalk" => Ok(Self::DingTalk),
            "feishu" => Ok(Self::FeiShu),
            other => Err(serde::de::Error::custom(format!(
                "unknown data origin: {other}"
            ))),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn resolves_user_types() {
        assert_eq!(UserType::get_user_type("admin"), UserType::admin());
        assert_eq!(UserType::get_user_type("user"), UserType::user());
        assert_eq!(UserType::get_user_type("anything"), UserType::user());
        assert!(UserType::admin().is_admin());
        let value = serde_json::to_value(UserType::admin()).unwrap();
        assert_eq!(value["type"], "admin");
        assert_eq!(value["name"], "Administrator");
    }

    #[test]
    fn serializes_applications_and_groups() {
        let application = Application::new(
            "app-1",
            "console",
            "Console",
            vec![ApplicationGroup::new("group-1", "default", "Default")],
        );
        let value = serde_json::to_value(&application).unwrap();
        assert_eq!(value["groups"][0]["id"], "group-1");
        let decoded: Application = serde_json::from_value(value).unwrap();
        assert_eq!(decoded, application);
    }

    #[test]
    fn data_origin_codes_and_descriptions() {
        assert_eq!(DataOrigin::Input.code(), "input");
        assert_eq!(DataOrigin::DingTalk.desc(), "DingTalk");
        assert_eq!(DataOrigin::FeiShu.to_string(), "feishu");
        assert_eq!(
            serde_json::from_str::<DataOrigin>(r#""feishu""#).unwrap(),
            DataOrigin::FeiShu
        );
    }
}
