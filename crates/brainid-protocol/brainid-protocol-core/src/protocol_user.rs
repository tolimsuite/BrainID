use brainid_support::security::userdetails::Application;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct ProtocolUser {
    pub id: String,
    pub username: String,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub full_name: Option<String>,
    pub nick_name: Option<String>,
    pub applications: Vec<Application>,
}

impl ProtocolUser {
    pub fn has_application(&self, app_code: &str) -> bool {
        self.applications
            .iter()
            .any(|application| application.code == app_code)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct ProtocolPrincipal {
    pub authenticated: bool,
    pub user: Option<ProtocolUser>,
}

impl ProtocolPrincipal {
    pub fn authenticated(user: ProtocolUser) -> Self {
        Self {
            authenticated: true,
            user: Some(user),
        }
    }

    pub fn anonymous() -> Self {
        Self::default()
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::security::userdetails::Application;

    use super::*;

    #[test]
    fn reports_application_membership_by_code() {
        let user = ProtocolUser {
            id: "user-id".to_string(),
            username: "alice".to_string(),
            applications: vec![Application::new("app-id", "app-code", "App", Vec::new())],
            ..ProtocolUser::default()
        };
        assert!(user.has_application("app-code"));
        assert!(!user.has_application("other"));
    }
}
