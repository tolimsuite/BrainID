use brainid_communal::enums::app::SamlNameIdValueType;

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct SamlUser {
    pub id: String,
    pub username: String,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub full_name: Option<String>,
    pub nick_name: Option<String>,
}

impl SamlUser {
    pub fn new(id: impl Into<String>, username: impl Into<String>) -> Self {
        Self {
            id: id.into(),
            username: username.into(),
            ..Self::default()
        }
    }

    pub fn with_email(mut self, email: impl Into<String>) -> Self {
        self.email = Some(email.into());
        self
    }

    pub fn with_phone(mut self, phone: impl Into<String>) -> Self {
        self.phone = Some(phone.into());
        self
    }

    pub fn with_full_name(mut self, full_name: impl Into<String>) -> Self {
        self.full_name = Some(full_name.into());
        self
    }

    pub fn with_nick_name(mut self, nick_name: impl Into<String>) -> Self {
        self.nick_name = Some(nick_name.into());
        self
    }

    pub fn name_id_value(&self, value_type: SamlNameIdValueType) -> Option<&str> {
        match value_type {
            SamlNameIdValueType::Username => Some(self.username.as_str()),
            SamlNameIdValueType::Email => self.email.as_deref(),
            SamlNameIdValueType::UserId => Some(self.id.as_str()),
        }
        .filter(|value| !value.trim().is_empty())
    }
}
