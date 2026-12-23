use brainid_support::repository::base::BaseEntity;
use serde::{Deserialize, Serialize};

use crate::enums::MailType;

pub mod config;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct MailTemplateEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub r#type: Option<MailType>,
    pub sender: Option<String>,
    pub subject: Option<String>,
    pub content: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SettingEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub name: Option<String>,
    pub value: Option<String>,
    pub desc: Option<String>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn mail_template_and_setting_entities_serialize_camel_case_fields() {
        let template = MailTemplateEntity {
            r#type: Some(MailType::Login),
            sender: Some("System account".to_string()),
            subject: Some("Login code".to_string()),
            ..MailTemplateEntity::default()
        };
        let json = serde_json::to_value(&template).expect("template serializes");
        assert_eq!(json["type"], "login");
        assert_eq!(json["sender"], "System account");
        assert_eq!(json["subject"], "Login code");

        let setting = SettingEntity {
            name: Some("site.name".to_string()),
            value: Some("BrainID".to_string()),
            desc: Some("Site name".to_string()),
            ..SettingEntity::default()
        };
        let json = serde_json::to_value(&setting).expect("setting serializes");
        assert_eq!(json["name"], "site.name");
        assert_eq!(json["value"], "BrainID");
        assert_eq!(json["desc"], "Site name");
    }
}
