use axum::http::HeaderMap;
use brainid_audit::entity::{Actor, GeoLocation, Target};
use brainid_audit::enums::{EventStatus, TargetType};
use brainid_audit::event::authentication::{Authentication, AuthenticationDetails};
use brainid_audit::event::publish::{AuditEventPublish, AuditEventSink, AuditPublishContext};
use brainid_audit::event::types::EventType;
use brainid_audit::request::{geo_location_for_ip, parse_user_agent};
use brainid_core::security::session_termination::hash_session_id;
use brainid_support::constant::FIRST_PARTY_APP_ID_PREFIX;
use brainid_support::i18n::Messages;
use brainid_support::security::userdetails::UserType;
use brainid_support::trace;

pub const UC_AUDIT_TARGET_TYPE: TargetType = TargetType::Uc;

pub fn user_agent_header(headers: &HeaderMap) -> Option<String> {
    headers
        .get(axum::http::header::USER_AGENT)
        .and_then(|value| value.to_str().ok())
        .map(str::to_string)
}

pub fn uc_target(user_id: &str, username: &str) -> Target {
    Target::new(user_id, username, UC_AUDIT_TARGET_TYPE)
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SessionAuthIdentity {
    pub user_id: String,
    pub username: String,
    pub user_type: UserType,
    pub provider_type: Option<String>,
}

pub fn session_auth_identity(value: &serde_json::Value) -> Option<SessionAuthIdentity> {
    if value
        .get("authenticated")
        .and_then(serde_json::Value::as_bool)
        != Some(true)
    {
        return None;
    }
    let user_id = value.get("userId")?.as_str()?.to_string();
    let username = value.get("username")?.as_str()?.to_string();
    let user_type = match value.get("userType") {
        Some(serde_json::Value::String(text)) => UserType::get_user_type(text),
        Some(serde_json::Value::Object(object)) => object
            .get("type")
            .and_then(serde_json::Value::as_str)
            .map(UserType::get_user_type)
            .unwrap_or_else(UserType::user),
        _ => UserType::user(),
    };
    let provider_type = value
        .get("providerType")
        .and_then(serde_json::Value::as_str)
        .map(str::to_string);
    Some(SessionAuthIdentity {
        user_id,
        username,
        user_type,
        provider_type,
    })
}

pub fn authentication_context(
    user_id: &str,
    username: &str,
    user_type: UserType,
    provider_type: Option<&str>,
    session_id: &str,
    user_agent_header: Option<&str>,
    geo_location: Option<&GeoLocation>,
) -> (Authentication, AuditPublishContext) {
    let user_agent = parse_user_agent(user_agent_header);
    let authentication = Authentication::user_details(
        user_id,
        username,
        user_type,
        Some(AuthenticationDetails {
            authentication_provider_type: provider_type.map(str::to_string),
            user_agent: Some(user_agent.clone()),
            geo_location: geo_location.cloned(),
        }),
    );
    let context = AuditPublishContext {
        request_id: trace::current(),
        session_id: Some(hash_session_id(session_id)),
        authentication: Some(authentication.clone()),
        user_agent: Some(user_agent),
        geo_location: geo_location.cloned(),
    };
    (authentication, context)
}

pub fn request_audit_context(
    session_id: Option<&str>,
    user_agent_header: Option<&str>,
    geo_location: Option<&GeoLocation>,
) -> AuditPublishContext {
    AuditPublishContext {
        request_id: trace::current(),
        session_id: session_id.map(hash_session_id),
        authentication: None,
        user_agent: Some(parse_user_agent(user_agent_header)),
        geo_location: geo_location.cloned(),
    }
}

pub struct AppSsoAudit<'a> {
    pub user_id: &'a str,
    pub username: &'a str,
    pub user_type: UserType,
    pub provider_type: Option<&'a str>,
    pub app_id: &'a str,
    pub app_name: &'a str,
    pub session_id: Option<&'a str>,
    pub headers: &'a HeaderMap,
}

pub fn app_sso_audit_client_ip(headers: &HeaderMap) -> Option<String> {
    let remote_address = headers
        .get("x-real-ip")
        .and_then(|value| value.to_str().ok())
        .map(str::trim)
        .filter(|value| value.parse::<std::net::IpAddr>().is_ok());
    let forwarded: Vec<&str> = headers
        .get_all("x-forwarded-for")
        .iter()
        .filter_map(|value| value.to_str().ok())
        .collect();
    let ip = brainid_audit::request::resolve_client_ip(&forwarded, remote_address);
    (!ip.is_empty()).then_some(ip)
}

pub fn publish_app_sso_success<S: AuditEventSink>(
    publisher: AuditEventPublish<S>,
    audit: &AppSsoAudit<'_>,
) {
    if audit.app_id.trim().is_empty() || audit.app_id.starts_with(FIRST_PARTY_APP_ID_PREFIX) {
        return;
    }
    let user_agent = parse_user_agent(user_agent_header(audit.headers).as_deref());
    let geo_location =
        app_sso_audit_client_ip(audit.headers).and_then(|ip| geo_location_for_ip(&ip));
    let authentication = Authentication::user_details(
        audit.user_id,
        audit.username,
        audit.user_type.clone(),
        Some(AuthenticationDetails {
            authentication_provider_type: audit.provider_type.map(str::to_string),
            user_agent: Some(user_agent.clone()),
            geo_location: geo_location.clone(),
        }),
    );
    let context = AuditPublishContext {
        request_id: trace::current(),
        session_id: audit.session_id.map(hash_session_id),
        authentication: Some(authentication.clone()),
        user_agent: Some(user_agent),
        geo_location,
    };
    publisher.publish_authentication(
        EventType::AppSso,
        &authentication,
        EventStatus::Success,
        Some(vec![Target::new(
            audit.app_id,
            audit.app_name,
            TargetType::Application,
        )]),
        &context,
    );
}

#[allow(clippy::too_many_arguments)]
pub fn publish_login_authentication<S: AuditEventSink>(
    publisher: AuditEventPublish<S>,
    status: EventStatus,
    user_id: &str,
    username: &str,
    user_type: UserType,
    provider_type: Option<&str>,
    session_id: &str,
    user_agent_header: Option<&str>,
    geo_location: Option<&GeoLocation>,
) {
    let (authentication, context) = authentication_context(
        user_id,
        username,
        user_type,
        provider_type,
        session_id,
        user_agent_header,
        geo_location,
    );
    publisher.publish_authentication(
        EventType::LoginUc,
        &authentication,
        status,
        Some(vec![uc_target(user_id, username)]),
        &context,
    );
}

#[allow(clippy::too_many_arguments)]
pub fn publish_login_success<S: AuditEventSink>(
    publisher: AuditEventPublish<S>,
    user_id: &str,
    username: &str,
    user_type: UserType,
    provider_type: Option<&str>,
    session_id: &str,
    user_agent_header: Option<&str>,
    geo_location: Option<&GeoLocation>,
) {
    publish_login_authentication(
        publisher,
        EventStatus::Success,
        user_id,
        username,
        user_type,
        provider_type,
        session_id,
        user_agent_header,
        geo_location,
    );
}

#[allow(clippy::too_many_arguments)]
pub fn publish_login_denied<S: AuditEventSink>(
    publisher: AuditEventPublish<S>,
    user_id: &str,
    username: &str,
    user_type: UserType,
    provider_type: Option<&str>,
    session_id: &str,
    user_agent_header: Option<&str>,
    geo_location: Option<&GeoLocation>,
) {
    publish_login_authentication(
        publisher,
        EventStatus::Fail,
        user_id,
        username,
        user_type,
        provider_type,
        session_id,
        user_agent_header,
        geo_location,
    );
}

pub fn publish_login_failure<S: AuditEventSink>(
    publisher: AuditEventPublish<S>,
    user_id: &str,
    username: &str,
    failure_message_key: &str,
    session_id: Option<&str>,
    user_agent_header: Option<&str>,
    geo_location: Option<&GeoLocation>,
) {
    let content = format!("{}: {}", Messages::get0(failure_message_key), username);
    let actor = Actor::new(user_id, UserType::user(), None);
    let context = request_audit_context(session_id, user_agent_header, geo_location);
    publisher.publish_with_actor(
        EventType::LoginUc,
        &content,
        &actor,
        EventStatus::Fail,
        &context,
    );
}

#[allow(clippy::too_many_arguments)]
pub fn publish_logout_success<S: AuditEventSink>(
    publisher: AuditEventPublish<S>,
    user_id: &str,
    username: &str,
    user_type: UserType,
    provider_type: Option<&str>,
    session_id: &str,
    user_agent_header: Option<&str>,
    geo_location: Option<&GeoLocation>,
) {
    let (authentication, context) = authentication_context(
        user_id,
        username,
        user_type,
        provider_type,
        session_id,
        user_agent_header,
        geo_location,
    );
    publisher.publish_authentication(
        EventType::LogoutUcUc,
        &authentication,
        EventStatus::Success,
        Some(vec![uc_target(user_id, username)]),
        &context,
    );
}

#[cfg(test)]
mod tests {
    use std::cell::RefCell;
    use std::rc::Rc;

    use brainid_audit::event::audit_event::AuditEvent;
    use serde_json::json;

    use super::*;

    struct RecordingSink {
        events: Rc<RefCell<Vec<AuditEvent>>>,
    }

    impl AuditEventSink for RecordingSink {
        fn publish(&self, event: AuditEvent) {
            self.events.borrow_mut().push(event);
        }
    }

    fn publisher() -> (
        AuditEventPublish<RecordingSink>,
        Rc<RefCell<Vec<AuditEvent>>>,
    ) {
        let events = Rc::new(RefCell::new(Vec::new()));
        (
            AuditEventPublish::new(RecordingSink {
                events: events.clone(),
            }),
            events,
        )
    }

    #[test]
    fn app_sso_success_publishes_application_target_and_hashed_session() {
        let (publisher, events) = publisher();
        let mut headers = HeaderMap::new();
        headers.insert(
            axum::http::header::USER_AGENT,
            axum::http::HeaderValue::from_static("node"),
        );
        headers.insert(
            "x-real-ip",
            axum::http::HeaderValue::from_static("127.0.0.1"),
        );
        headers.insert(
            "x-forwarded-for",
            axum::http::HeaderValue::from_static("10.0.0.5, 127.0.0.1"),
        );
        publish_app_sso_success(
            publisher,
            &AppSsoAudit {
                user_id: "user-1",
                username: "alice",
                user_type: UserType::user(),
                provider_type: Some("username_password"),
                app_id: "app-1",
                app_name: "App One",
                session_id: Some("session-1"),
                headers: &headers,
            },
        );
        let events = events.borrow();
        assert_eq!(events.len(), 1);
        let audit = &events[0];
        assert_eq!(audit.event.event_type, EventType::AppSso);
        assert_eq!(audit.event.status, EventStatus::Success);
        assert_eq!(
            audit.session_id.as_deref(),
            Some(hash_session_id("session-1").as_str())
        );
        let content: serde_json::Value =
            serde_json::from_str(audit.event.content.as_deref().unwrap()).unwrap();
        assert_eq!(content["auth_type"], "username_password");
        assert_eq!(content["desc"], "alice: Single sign-on");
        let actor = audit.actor.as_ref().unwrap();
        assert_eq!(actor.id, "user-1");
        assert_eq!(actor.r#type, UserType::user());
        assert_eq!(actor.auth_type.as_deref(), Some("username_password"));
        let targets = audit.targets.as_ref().unwrap();
        assert_eq!(targets.len(), 1);
        assert_eq!(targets[0].id, "app-1");
        assert_eq!(targets[0].name.as_deref(), Some("App One"));
        assert_eq!(targets[0].r#type, TargetType::Application);
        assert_eq!(
            audit
                .geo_location
                .as_ref()
                .and_then(|geo| geo.ip.as_deref()),
            Some("10.0.0.5")
        );
        assert!(audit.user_agent.is_some());
    }

    #[test]
    fn app_sso_client_ip_rejects_forwarded_for_from_untrusted_or_missing_peer() {
        let mut headers = HeaderMap::new();
        headers.insert(
            "x-real-ip",
            axum::http::HeaderValue::from_static("198.51.100.9"),
        );
        headers.insert(
            "x-forwarded-for",
            axum::http::HeaderValue::from_static("203.0.113.99"),
        );
        assert_eq!(
            app_sso_audit_client_ip(&headers).as_deref(),
            Some("198.51.100.9")
        );

        let mut forwarded_only = HeaderMap::new();
        forwarded_only.insert(
            "x-forwarded-for",
            axum::http::HeaderValue::from_static("203.0.113.99"),
        );
        assert_eq!(app_sso_audit_client_ip(&forwarded_only), None);
    }

    #[test]
    fn app_sso_audit_skips_first_party_applications() {
        let (publisher, events) = publisher();
        let headers = HeaderMap::new();
        publish_app_sso_success(
            publisher,
            &AppSsoAudit {
                user_id: "user-1",
                username: "alice",
                user_type: UserType::user(),
                provider_type: Some("oidc"),
                app_id: "first-party-uc",
                app_name: "BrainID User Center",
                session_id: Some("session-1"),
                headers: &headers,
            },
        );
        assert!(events.borrow().is_empty());
    }

    #[test]
    fn login_success_publishes_legacy_authentication_content_actor_and_uc_target() {
        let (publisher, events) = publisher();
        let geo: GeoLocation = serde_json::from_value(json!({
            "ip": "110.242.68.66",
            "provider": {"provider": "default", "name": "ip2region"}
        }))
        .unwrap();
        publish_login_success(
            publisher,
            "user-1",
            "alice",
            UserType::user(),
            Some("username_password"),
            "session-1",
            Some("node"),
            Some(&geo),
        );
        let events = events.borrow();
        assert_eq!(events.len(), 1);
        let audit = &events[0];
        assert_eq!(audit.event.event_type, EventType::LoginUc);
        assert_eq!(audit.event.status, EventStatus::Success);
        assert_eq!(
            audit.session_id.as_deref(),
            Some(hash_session_id("session-1").as_str())
        );
        assert_ne!(audit.session_id.as_deref(), Some("session-1"));
        let content: serde_json::Value =
            serde_json::from_str(audit.event.content.as_deref().unwrap()).unwrap();
        assert_eq!(content["auth_type"], "username_password");
        assert_eq!(content["desc"], "alice: Sign in to User Center");
        let actor = audit.actor.as_ref().unwrap();
        assert_eq!(actor.id, "user-1");
        assert_eq!(actor.r#type, UserType::user());
        assert_eq!(actor.auth_type.as_deref(), Some("username_password"));
        assert_eq!(audit.geo_location.as_ref(), Some(&geo));
        let targets = audit.targets.as_ref().unwrap();
        assert_eq!(targets.len(), 1);
        assert_eq!(targets[0].id, "user-1");
        assert_eq!(targets[0].name.as_deref(), Some("alice"));
        assert_eq!(targets[0].r#type, TargetType::Uc);
    }

    #[test]
    fn policy_denial_publishes_login_uc_fail_with_the_same_actor_shape() {
        let (publisher, events) = publisher();
        publish_login_denied(
            publisher,
            "user-1",
            "alice",
            UserType::user(),
            Some("mail"),
            "session-1",
            None,
            None,
        );
        let events = events.borrow();
        assert_eq!(events.len(), 1);
        assert_eq!(events[0].event.event_type, EventType::LoginUc);
        assert_eq!(events[0].event.status, EventStatus::Fail);
        assert_eq!(
            events[0].actor.as_ref().unwrap().auth_type.as_deref(),
            Some("mail")
        );
        assert_eq!(events[0].targets.as_ref().unwrap().len(), 1);
    }

    #[test]
    fn login_failure_publishes_message_plus_username_actor_without_auth_type_or_targets() {
        let (publisher, events) = publisher();
        publish_login_failure(
            publisher,
            "user-1",
            "alice",
            "error.core.authentication.invalid_password",
            Some("session-1"),
            Some("node"),
            None,
        );
        let events = events.borrow();
        assert_eq!(events.len(), 1);
        let audit = &events[0];
        assert_eq!(audit.event.event_type, EventType::LoginUc);
        assert_eq!(audit.event.status, EventStatus::Fail);
        assert_eq!(
            audit.event.content.as_deref(),
            Some(
                format!(
                    "{}: alice",
                    Messages::get0("error.core.authentication.invalid_password")
                )
                .as_str()
            )
        );
        let actor = audit.actor.as_ref().unwrap();
        assert_eq!(actor.id, "user-1");
        assert_eq!(actor.r#type, UserType::user());
        assert_eq!(actor.auth_type, None);
        assert!(audit.targets.is_none());
        assert_eq!(
            audit.session_id.as_deref(),
            Some(hash_session_id("session-1").as_str())
        );
        assert_ne!(audit.session_id.as_deref(), Some("session-1"));
    }

    #[test]
    fn logout_success_publishes_logout_uc_uc_with_uc_target() {
        let (publisher, events) = publisher();
        publish_logout_success(
            publisher,
            "user-1",
            "alice",
            UserType::user(),
            Some("username_password"),
            "session-1",
            None,
            None,
        );
        let events = events.borrow();
        assert_eq!(events.len(), 1);
        let audit = &events[0];
        assert_eq!(audit.event.event_type, EventType::LogoutUcUc);
        assert_eq!(audit.event.status, EventStatus::Success);
        let content: serde_json::Value =
            serde_json::from_str(audit.event.content.as_deref().unwrap()).unwrap();
        assert_eq!(content["desc"], "alice: Sign out of User Center");
        assert_eq!(audit.targets.as_ref().unwrap()[0].r#type, TargetType::Uc);
        assert_eq!(
            audit.session_id.as_deref(),
            Some(hash_session_id("session-1").as_str())
        );
    }

    #[test]
    fn login_and_logout_events_share_a_hashed_session_correlation_id() {
        let (publisher, events) = publisher();
        publish_login_success(
            publisher,
            "user-1",
            "alice",
            UserType::user(),
            Some("username_password"),
            "session-secret",
            None,
            None,
        );
        let publisher = AuditEventPublish::new(RecordingSink {
            events: events.clone(),
        });
        publish_logout_success(
            publisher,
            "user-1",
            "alice",
            UserType::user(),
            Some("username_password"),
            "session-secret",
            None,
            None,
        );
        let events = events.borrow();
        assert_eq!(events.len(), 2);
        let expected = hash_session_id("session-secret");
        assert_eq!(events[0].session_id.as_deref(), Some(expected.as_str()));
        assert_eq!(events[1].session_id.as_deref(), Some(expected.as_str()));
        assert!(
            events
                .iter()
                .all(|event| event.session_id.as_deref() != Some("session-secret"))
        );
    }
}

#[cfg(test)]
mod session_identity_tests {
    use brainid_support::security::userdetails::UserType;
    use serde_json::json;

    use super::session_auth_identity;

    #[test]
    fn reads_user_type_provider_and_identity_from_session_authentication() {
        let identity = session_auth_identity(&json!({
            "authenticated": true,
            "userId": "user-1",
            "username": "alice",
            "userType": {"type": "admin", "name": "Administrator"},
            "providerType": "username_password"
        }))
        .unwrap();
        assert_eq!(identity.user_id, "user-1");
        assert_eq!(identity.username, "alice");
        assert_eq!(identity.user_type, UserType::admin());
        assert_eq!(identity.provider_type.as_deref(), Some("username_password"));
    }

    #[test]
    fn defaults_user_type_when_legacy_session_json_has_none() {
        let identity = session_auth_identity(&json!({
            "authenticated": true,
            "userId": "user-1",
            "username": "alice"
        }))
        .unwrap();
        assert_eq!(identity.user_type, UserType::user());
        assert_eq!(identity.provider_type, None);
        assert!(session_auth_identity(&json!({"authenticated": false})).is_none());
        assert!(session_auth_identity(&json!({"authenticated": true})).is_none());
    }
}
