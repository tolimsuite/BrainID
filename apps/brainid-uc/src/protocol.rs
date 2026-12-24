use std::collections::BTreeSet;

use brainid_communal::constant::protocol_constants::APP_CODE;
use brainid_communal::constant::protocol_constants::jwt_endpoint_constants::{
    IDP_JWT_SSO_INITIATOR, JWT_SLO_PATH, JWT_SSO_PATH,
};
use brainid_communal::constant::protocol_constants::saml_endpoint_constants::{
    SAML_METADATA_PATH, SAML_SLO_INIT_PATH, SAML_SLO_PATH, SAML_SSO_PATH,
};
use brainid_communal::entity::app::AppCasConfigEntity;
use brainid_protocol_core::access::{EndpointAccess, check_endpoint_access};
use brainid_protocol_core::endpoint::{EndpointMatch, EndpointMatcher, match_endpoint};
use brainid_protocol_core::protocol_user::ProtocolUser;
use http::Method;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ProtocolEndpointKind {
    Form,
    Jwt,
    Cas,
    Saml,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ProtocolDecision {
    NotProtocol,
    Unauthorized,
    Forbidden(String),
    Allowed {
        kind: ProtocolEndpointKind,
        app_code: Option<String>,
    },
}

pub fn allowed_service_urls(configs: &[AppCasConfigEntity]) -> BTreeSet<String> {
    let mut urls = BTreeSet::new();
    for config in configs {
        for url in &config.service_urls {
            if !url.is_empty() {
                urls.insert(url.clone());
            }
        }
    }
    urls
}

pub fn cas_service_registry(allowed: BTreeSet<String>) -> impl Fn(&str) -> bool + Send + Sync {
    move |service_url: &str| !service_url.is_empty() && allowed.contains(service_url)
}

pub fn protocol_endpoint_matchers() -> Vec<(ProtocolEndpointKind, EndpointMatcher)> {
    let mut matchers = Vec::new();
    for matcher in brainid_protocol_form::endpoint_matchers() {
        matchers.push((ProtocolEndpointKind::Form, matcher));
    }
    matchers.push((
        ProtocolEndpointKind::Jwt,
        EndpointMatcher::get_post(IDP_JWT_SSO_INITIATOR, true),
    ));
    matchers.push((
        ProtocolEndpointKind::Jwt,
        EndpointMatcher::get_post(JWT_SSO_PATH, true),
    ));
    matchers.push((
        ProtocolEndpointKind::Jwt,
        EndpointMatcher::get_post(JWT_SLO_PATH, false),
    ));
    for matcher in brainid_protocol_cas::endpoint_matchers() {
        matchers.push((ProtocolEndpointKind::Cas, matcher));
    }
    matchers.push((
        ProtocolEndpointKind::Saml,
        EndpointMatcher::get(SAML_METADATA_PATH, false),
    ));
    matchers.push((
        ProtocolEndpointKind::Saml,
        EndpointMatcher::get_post(SAML_SSO_PATH, true),
    ));
    matchers.push((
        ProtocolEndpointKind::Saml,
        EndpointMatcher::get_post(SAML_SLO_PATH, false),
    ));
    matchers.push((
        ProtocolEndpointKind::Saml,
        EndpointMatcher::get_post(SAML_SLO_INIT_PATH, true),
    ));
    matchers
}

fn matched(method: &Method, path: &str) -> Option<(ProtocolEndpointKind, EndpointMatch)> {
    let matchers = protocol_endpoint_matchers();
    for kind in [
        ProtocolEndpointKind::Form,
        ProtocolEndpointKind::Jwt,
        ProtocolEndpointKind::Cas,
        ProtocolEndpointKind::Saml,
    ] {
        let list: Vec<EndpointMatcher> = matchers
            .iter()
            .filter(|(candidate, _)| *candidate == kind)
            .map(|(_, matcher)| matcher.clone())
            .collect();
        if let Some(found) = match_endpoint(&list, method, path) {
            return Some((kind, found));
        }
    }
    None
}

pub fn is_protocol_endpoint(method: &Method, path: &str) -> bool {
    matched(method, path).is_some()
}

pub(crate) fn protocol_endpoint_kind(method: &Method, path: &str) -> Option<ProtocolEndpointKind> {
    matched(method, path).map(|(kind, _)| kind)
}

fn requires_authentication(kind: ProtocolEndpointKind, path: &str) -> bool {
    match kind {
        ProtocolEndpointKind::Form => true,
        // The legacy JWT logout filter is installed before LogoutFilter and responds without
        // delegating to AuthorizationFilter, so anonymous SLO requests are handled too.
        ProtocolEndpointKind::Jwt => !path.ends_with("/slo"),
        ProtocolEndpointKind::Cas => path.ends_with("/login"),
        ProtocolEndpointKind::Saml => !(path.ends_with("/metadata") || path.ends_with("/slo")),
    }
}

pub fn decide_protocol_request(
    method: &Method,
    path: &str,
    user: Option<&ProtocolUser>,
) -> ProtocolDecision {
    let Some((kind, found)) = matched(method, path) else {
        return ProtocolDecision::NotProtocol;
    };
    if requires_authentication(kind, path) && user.is_none() {
        return ProtocolDecision::Unauthorized;
    }
    match check_endpoint_access(&found, user) {
        EndpointAccess::Forbidden { message } => ProtocolDecision::Forbidden(message),
        EndpointAccess::Allowed => ProtocolDecision::Allowed {
            kind,
            app_code: found.variable(APP_CODE).map(str::to_string),
        },
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::security::userdetails::Application;

    use super::*;

    fn cas_config(urls: &[&str]) -> AppCasConfigEntity {
        AppCasConfigEntity {
            service_urls: urls.iter().map(|url| (*url).to_string()).collect(),
            ..AppCasConfigEntity::default()
        }
    }

    #[test]
    fn cas_service_url_cache_collects_non_blank_urls_from_all_configs() {
        let configs = vec![
            cas_config(&["https://one.example.com", "https://two.example.com"]),
            cas_config(&[]),
            cas_config(&["https://three.example.com", ""]),
        ];
        let urls = allowed_service_urls(&configs);
        assert_eq!(urls.len(), 3);
        assert!(urls.contains("https://one.example.com"));
        assert!(urls.contains("https://three.example.com"));
        let registry = cas_service_registry(urls);
        assert!(registry("https://one.example.com"));
        assert!(!registry("https://missing.example.com"));
        assert!(!registry(""));
    }

    fn user_with_app(code: &str) -> ProtocolUser {
        ProtocolUser {
            id: "user-1".to_string(),
            username: "alice".to_string(),
            applications: vec![Application::new("app-1", code, "App", Vec::new())],
            ..ProtocolUser::default()
        }
    }

    #[test]
    fn ignores_unrelated_routes() {
        assert_eq!(
            decide_protocol_request(&Method::GET, "/apis/brainid.tolim.cn/v1/app/list", None),
            ProtocolDecision::NotProtocol
        );
    }

    #[test]
    fn form_login_requires_authentication_and_application_access() {
        let path = "/apis/brainid.tolim.cn/v1/authorize/form/app-code/initiator";
        assert_eq!(
            decide_protocol_request(&Method::GET, path, None),
            ProtocolDecision::Unauthorized
        );
        let stranger = ProtocolUser {
            id: "user-1".to_string(),
            username: "alice".to_string(),
            ..ProtocolUser::default()
        };
        assert!(matches!(
            decide_protocol_request(&Method::GET, path, Some(&stranger)),
            ProtocolDecision::Forbidden(_)
        ));
        assert_eq!(
            decide_protocol_request(&Method::GET, path, Some(&user_with_app("app-code"))),
            ProtocolDecision::Allowed {
                kind: ProtocolEndpointKind::Form,
                app_code: Some("app-code".to_string()),
            }
        );
    }

    #[test]
    fn cas_validation_is_public_but_cas_login_requires_a_session() {
        let validate = "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/serviceValidate";
        assert_eq!(
            decide_protocol_request(&Method::GET, validate, None),
            ProtocolDecision::Allowed {
                kind: ProtocolEndpointKind::Cas,
                app_code: Some("app-code".to_string()),
            }
        );
        let login = "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/login";
        assert_eq!(
            decide_protocol_request(&Method::GET, login, None),
            ProtocolDecision::Unauthorized
        );
    }

    #[test]
    fn saml_metadata_is_public_while_sso_requires_access() {
        let metadata = "/apis/brainid.tolim.cn/v1/authorize/saml/app-code/metadata";
        assert_eq!(
            decide_protocol_request(&Method::GET, metadata, None),
            ProtocolDecision::Allowed {
                kind: ProtocolEndpointKind::Saml,
                app_code: Some("app-code".to_string()),
            }
        );
        let sso = "/apis/brainid.tolim.cn/v1/authorize/saml/app-code/sso";
        assert_eq!(
            decide_protocol_request(&Method::GET, sso, None),
            ProtocolDecision::Unauthorized
        );
        assert!(matches!(
            decide_protocol_request(&Method::GET, sso, Some(&user_with_app("app-code"))),
            ProtocolDecision::Allowed {
                kind: ProtocolEndpointKind::Saml,
                ..
            }
        ));
    }

    #[test]
    fn jwt_logout_allows_anonymous_but_not_application_access() {
        let logout = "/apis/brainid.tolim.cn/v1/authorize/jwt/app-code/slo";
        assert_eq!(
            decide_protocol_request(&Method::GET, logout, None),
            ProtocolDecision::Allowed {
                kind: ProtocolEndpointKind::Jwt,
                app_code: Some("app-code".to_string()),
            }
        );
        let stranger = ProtocolUser {
            id: "user-1".to_string(),
            username: "alice".to_string(),
            ..ProtocolUser::default()
        };
        assert_eq!(
            decide_protocol_request(&Method::GET, logout, Some(&stranger)),
            ProtocolDecision::Allowed {
                kind: ProtocolEndpointKind::Jwt,
                app_code: Some("app-code".to_string()),
            }
        );
    }
}
