use brainid_communal::constant::protocol_constants::APP_CODE;
use brainid_support::i18n::Messages;

use crate::endpoint::EndpointMatch;
use crate::protocol_user::ProtocolUser;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum EndpointAccess {
    Allowed,
    Forbidden { message: String },
}

pub fn check_endpoint_access(
    matched: &EndpointMatch,
    user: Option<&ProtocolUser>,
) -> EndpointAccess {
    if !matched.access {
        return EndpointAccess::Allowed;
    }
    let Some(user) = user else {
        return EndpointAccess::Allowed;
    };
    let granted = matched
        .variable(APP_CODE)
        .is_some_and(|app_code| user.has_application(app_code));
    if granted {
        EndpointAccess::Allowed
    } else {
        EndpointAccess::Forbidden {
            message: Messages::get0("error.communal.app.access_denied"),
        }
    }
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeMap;

    use brainid_support::i18n::Messages;
    use brainid_support::security::userdetails::Application;

    use super::*;

    fn matched(access: bool, app_code: Option<&str>) -> EndpointMatch {
        let mut variables = BTreeMap::new();
        if let Some(app_code) = app_code {
            variables.insert(APP_CODE.to_string(), app_code.to_string());
        }
        EndpointMatch {
            index: 0,
            access,
            variables,
        }
    }

    fn user_with_application(code: &str) -> ProtocolUser {
        ProtocolUser {
            id: "user-id".to_string(),
            username: "alice".to_string(),
            applications: vec![Application::new("app-id", code, "App", Vec::new())],
            ..ProtocolUser::default()
        }
    }

    #[test]
    fn allows_public_or_unauthenticated_requests() {
        let user = ProtocolUser::default();
        assert_eq!(
            check_endpoint_access(&matched(true, Some("app-code")), None),
            EndpointAccess::Allowed
        );
        assert_eq!(
            check_endpoint_access(&matched(false, Some("app-code")), Some(&user)),
            EndpointAccess::Allowed
        );
    }

    #[test]
    fn requires_accessible_endpoint_user_to_hold_application() {
        let user = user_with_application("app-code");
        assert_eq!(
            check_endpoint_access(&matched(true, Some("app-code")), Some(&user)),
            EndpointAccess::Allowed
        );
        assert_eq!(
            check_endpoint_access(&matched(true, Some("other")), Some(&user)),
            EndpointAccess::Forbidden {
                message: Messages::get0("error.communal.app.access_denied"),
            }
        );
        assert!(matches!(
            check_endpoint_access(&matched(true, None), Some(&user)),
            EndpointAccess::Forbidden { .. }
        ));
    }
}
