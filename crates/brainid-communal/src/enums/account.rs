use brainid_support::enums::BaseEnum;
use brainid_support::i18n::Messages;

enum_with_code! {
    pub enum OrganizationType {
        Group => "group",
        Company => "company",
        Department => "department",
        Unit => "unit",
    }
}

impl BaseEnum for OrganizationType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!("display.organization_type.{}", self.code_str()))
    }
}

enum_with_code! {
    pub enum UserGender {
        Male => "1",
        Female => "0",
        Unknown => "-1",
    }
}

impl BaseEnum for UserGender {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Male => "Male",
            Self::Female => "Female",
            Self::Unknown => "Unknown",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum UserIdType {
        IdentityCard => "identity_card",
    }
}

impl UserIdType {
    pub fn from_name(name: &str) -> Option<Self> {
        match name {
            "IDENTITY_CARD" => Some(Self::IdentityCard),
            _ => None,
        }
    }
}

impl BaseEnum for UserIdType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        "National ID".to_string()
    }
}

enum_with_code! {
    pub enum CustomFieldScope {
        User => "USER",
        Organization => "ORGANIZATION",
    }
}

impl BaseEnum for CustomFieldScope {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!(
            "display.custom_field.scope.{}",
            self.code_str().to_ascii_lowercase()
        ))
    }
}

enum_with_code! {
    pub enum CustomFieldType {
        Text => "TEXT",
        Number => "NUMBER",
        Date => "DATE",
        Boolean => "BOOLEAN",
        Select => "SELECT",
    }
}

impl BaseEnum for CustomFieldType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!(
            "display.custom_field.type.{}",
            self.code_str().to_ascii_lowercase()
        ))
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::enums::BaseEnum;

    use crate::enums::test_support::{assert_code_round_trip, assert_message_key};

    use super::{CustomFieldScope, CustomFieldType, OrganizationType, UserGender, UserIdType};

    #[test]
    fn organization_type_round_trips_through_its_code() {
        let values = [
            OrganizationType::Group,
            OrganizationType::Company,
            OrganizationType::Department,
            OrganizationType::Unit,
        ];
        assert_code_round_trip(
            &values,
            |value| value.code_str(),
            OrganizationType::from_code,
        );
        assert_eq!(OrganizationType::Department.desc(), "部门");
    }

    #[test]
    fn user_gender_round_trips_through_its_numeric_code() {
        let values = [UserGender::Male, UserGender::Female, UserGender::Unknown];
        assert_code_round_trip(&values, |value| value.code_str(), UserGender::from_code);
        assert_eq!(UserGender::Male.code(), "1");
        assert_eq!(UserGender::Female.code(), "0");
        assert_eq!(UserGender::Unknown.code(), "-1");
        assert_eq!(UserGender::Male.desc(), "Male");
        assert_eq!(UserGender::Unknown.desc(), "Unknown");
    }

    #[test]
    fn user_id_type_round_trips_and_resolves_named_constants() {
        assert_code_round_trip(
            &[UserIdType::IdentityCard],
            |value| value.code_str(),
            UserIdType::from_code,
        );
        assert_eq!(
            UserIdType::from_name("IDENTITY_CARD"),
            Some(UserIdType::IdentityCard)
        );
        assert_eq!(UserIdType::from_name("identity_card"), None);
        assert_eq!(UserIdType::IdentityCard.desc(), "National ID");
    }

    #[test]
    fn organization_type_description_keys_exist_in_both_bundles() {
        for value in [
            OrganizationType::Group,
            OrganizationType::Company,
            OrganizationType::Department,
            OrganizationType::Unit,
        ] {
            assert_message_key(&format!("display.organization_type.{}", value.code_str()));
        }
    }

    #[test]
    fn custom_field_enums_round_trip_and_have_localized_descriptions() {
        let scopes = [CustomFieldScope::User, CustomFieldScope::Organization];
        assert_code_round_trip(
            &scopes,
            |value| value.code_str(),
            CustomFieldScope::from_code,
        );
        let types = [
            CustomFieldType::Text,
            CustomFieldType::Number,
            CustomFieldType::Date,
            CustomFieldType::Boolean,
            CustomFieldType::Select,
        ];
        assert_code_round_trip(&types, |value| value.code_str(), CustomFieldType::from_code);
        assert_eq!(CustomFieldScope::User.desc(), "用户");
        assert_eq!(CustomFieldType::Select.desc(), "下拉选择");
        for value in scopes {
            assert_message_key(&format!(
                "display.custom_field.scope.{}",
                value.code_str().to_ascii_lowercase()
            ));
        }
        for value in types {
            assert_message_key(&format!(
                "display.custom_field.type.{}",
                value.code_str().to_ascii_lowercase()
            ));
        }
    }
}
