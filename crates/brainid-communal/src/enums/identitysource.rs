use brainid_support::enums::BaseEnum;
use brainid_support::i18n::Messages;

enum_with_code! {
    pub enum IdentitySourceActionType {
        Insert => "insert",
        Update => "update",
        Delete => "delete",
    }
}

impl BaseEnum for IdentitySourceActionType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Insert => "Insert",
            Self::Update => "Update",
            Self::Delete => "Delete",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum IdentitySourceObjectType {
        User => "user",
        Organization => "organization",
    }
}

impl BaseEnum for IdentitySourceObjectType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::User => "User",
            Self::Organization => "Organization",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum IdentitySourceProvider {
        Dingtalk => "dingtalk",
        Feishu => "feishu",
    }
}

impl IdentitySourceProvider {
    pub fn name(&self) -> String {
        Messages::get0(&format!(
            "display.identity_source_provider.{}.name",
            self.code_str()
        ))
    }
}

impl BaseEnum for IdentitySourceProvider {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!(
            "display.identity_source_provider.{}.desc",
            self.code_str()
        ))
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::enums::BaseEnum;

    use crate::enums::test_support::{assert_code_round_trip, assert_message_key};

    use super::{IdentitySourceActionType, IdentitySourceObjectType, IdentitySourceProvider};

    #[test]
    fn identity_source_action_type_round_trips_through_its_code() {
        let values = [
            IdentitySourceActionType::Insert,
            IdentitySourceActionType::Update,
            IdentitySourceActionType::Delete,
        ];
        assert_code_round_trip(
            &values,
            |value| value.code_str(),
            IdentitySourceActionType::from_code,
        );
        assert_eq!(IdentitySourceActionType::Insert.desc(), "Insert");
        assert_eq!(IdentitySourceActionType::Delete.desc(), "Delete");
    }

    #[test]
    fn identity_source_object_type_round_trips_through_its_code() {
        let values = [
            IdentitySourceObjectType::User,
            IdentitySourceObjectType::Organization,
        ];
        assert_code_round_trip(
            &values,
            |value| value.code_str(),
            IdentitySourceObjectType::from_code,
        );
        assert_eq!(
            IdentitySourceObjectType::Organization.desc(),
            "Organization"
        );
    }

    #[test]
    fn identity_source_provider_round_trips_through_its_code() {
        let values = [
            IdentitySourceProvider::Dingtalk,
            IdentitySourceProvider::Feishu,
        ];
        assert_code_round_trip(
            &values,
            |value| value.code_str(),
            IdentitySourceProvider::from_code,
        );
        assert_eq!(IdentitySourceProvider::Dingtalk.name(), "钉钉");
        assert_eq!(
            IdentitySourceProvider::Dingtalk.desc(),
            "钉钉是由阿里巴巴集团打造的企业协同办公平台。"
        );
        assert!(IdentitySourceProvider::Feishu.desc().contains("字节跳动"));
    }

    #[test]
    fn identity_source_provider_description_keys_exist_in_both_bundles() {
        for value in [
            IdentitySourceProvider::Dingtalk,
            IdentitySourceProvider::Feishu,
        ] {
            assert_message_key(&format!(
                "display.identity_source_provider.{}.name",
                value.code_str()
            ));
            assert_message_key(&format!(
                "display.identity_source_provider.{}.desc",
                value.code_str()
            ));
        }
    }
}
