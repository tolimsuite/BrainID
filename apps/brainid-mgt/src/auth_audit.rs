//! MGT login/logout audit publishers.
//!
//! Ports of `MgtOidcLoginSuccessHandler` (`LOGIN_MGT` SUCCESS),
//! `MgtAuthenticationFailureEventListener` (`LOGIN_MGT` FAIL) and
//! `MgtLogoutSuccessEventListener` (`LOGOUT_MGT` SUCCESS). The interactive MGT OIDC
//! client in `oidc_client` calls the success helpers; the failure helper keeps the
//! listener semantics (legacy's OIDC failure path has no principal and writes no FAIL row).

use axum::http::HeaderMap;
use axum::http::header;
use brainid_audit::entity::{Actor, GeoLocation, Target};
use brainid_audit::enums::{EventStatus, TargetType};
use brainid_audit::event::authentication::{Authentication, AuthenticationDetails};
use brainid_audit::event::publish::{AuditEventPublish, AuditEventSink, AuditPublishContext};
use brainid_audit::event::types::EventType;
use brainid_audit::request::parse_user_agent;
use brainid_support::i18n::Messages;
use brainid_support::security::userdetails::UserType;
use brainid_support::trace;

pub const MGT_AUDIT_TARGET_TYPE: TargetType = TargetType::Mgt;

pub fn user_agent_header(headers: &HeaderMap) -> Option<String> {
    headers
        .get(header::USER_AGENT)
        .and_then(|value| value.to_str().ok())
        .map(str::to_string)
}

pub fn mgt_target(user_id: &str, username: &str) -> Target {
    Target::new(user_id, username, MGT_AUDIT_TARGET_TYPE)
}

#[allow(clippy::too_many_arguments)]
fn authentication_context(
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
        session_id: Some(session_id.to_string()),
        authentication: Some(authentication.clone()),
        user_agent: Some(user_agent),
        geo_location: geo_location.cloned(),
    };
    (authentication, context)
}

/// Publishes `LOGIN_MGT` `SUCCESS` (legacy `MgtOidcLoginSuccessHandler`): the local
/// admin authentication with `auth_type=oidc` and one MGT target.
#[allow(clippy::too_many_arguments)]
pub fn publish_login_success<S: AuditEventSink>(
    publisher: AuditEventPublish<S>,
    user_id: &str,
    username: &str,
    provider_type: Option<&str>,
    session_id: &str,
    user_agent_header: Option<&str>,
    geo_location: Option<&GeoLocation>,
) {
    let (authentication, context) = authentication_context(
        user_id,
        username,
        UserType::admin(),
        provider_type,
        session_id,
        user_agent_header,
        geo_location,
    );
    publisher.publish_authentication(
        EventType::LoginMgt,
        &authentication,
        EventStatus::Success,
        Some(vec![mgt_target(user_id, username)]),
        &context,
    );
}

/// Publishes `LOGIN_MGT` `FAIL` (legacy `MgtAuthenticationFailureEventListener`):
/// content is `<failure message>: <username>`, actor is the resolved administrator and
/// there are no targets.
#[allow(clippy::too_many_arguments)]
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
    let actor = Actor::new(user_id, UserType::admin(), None);
    let context = AuditPublishContext {
        request_id: trace::current(),
        session_id: session_id.map(str::to_string),
        authentication: None,
        user_agent: Some(parse_user_agent(user_agent_header)),
        geo_location: geo_location.cloned(),
    };
    publisher.publish_with_actor(
        EventType::LoginMgt,
        &content,
        &actor,
        EventStatus::Fail,
        &context,
    );
}

/// Publishes `LOGOUT_MGT` `SUCCESS` (legacy `MgtLogoutSuccessEventListener`): the
/// authentication content with one MGT target.
#[allow(clippy::too_many_arguments)]
pub fn publish_logout_success<S: AuditEventSink>(
    publisher: AuditEventPublish<S>,
    user_id: &str,
    username: &str,
    provider_type: Option<&str>,
    session_id: &str,
    user_agent_header: Option<&str>,
    geo_location: Option<&GeoLocation>,
) {
    let (authentication, context) = authentication_context(
        user_id,
        username,
        UserType::admin(),
        provider_type,
        session_id,
        user_agent_header,
        geo_location,
    );
    publisher.publish_authentication(
        EventType::LogoutMgt,
        &authentication,
        EventStatus::Success,
        Some(vec![mgt_target(user_id, username)]),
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
    fn login_success_publishes_login_mgt_with_admin_actor_and_mgt_target() {
        let (publisher, events) = publisher();
        let geo: GeoLocation = serde_json::from_value(json!({
            "ip": "110.242.68.66",
            "provider": {"provider": "default", "name": "ip2region"}
        }))
        .unwrap();
        publish_login_success(
            publisher,
            "admin-1",
            "alice",
            Some("oidc"),
            "session-1",
            Some("node"),
            Some(&geo),
        );
        let events = events.borrow();
        assert_eq!(events.len(), 1);
        let audit = &events[0];
        assert_eq!(audit.event.event_type, EventType::LoginMgt);
        assert_eq!(audit.event.status, EventStatus::Success);
        assert_eq!(audit.session_id.as_deref(), Some("session-1"));
        let content: serde_json::Value =
            serde_json::from_str(audit.event.content.as_deref().unwrap()).unwrap();
        assert_eq!(content["auth_type"], "oidc");
        assert_eq!(content["desc"], "alice: Sign in to MGT");
        let actor = audit.actor.as_ref().unwrap();
        assert_eq!(actor.id, "admin-1");
        assert_eq!(actor.r#type, UserType::admin());
        assert_eq!(actor.auth_type.as_deref(), Some("oidc"));
        assert_eq!(audit.geo_location.as_ref(), Some(&geo));
        let targets = audit.targets.as_ref().unwrap();
        assert_eq!(targets.len(), 1);
        assert_eq!(targets[0].id, "admin-1");
        assert_eq!(targets[0].name.as_deref(), Some("alice"));
        assert_eq!(targets[0].r#type, TargetType::Mgt);
    }

    #[test]
    fn login_failure_publishes_message_plus_username_with_admin_actor_and_no_targets() {
        let (publisher, events) = publisher();
        publish_login_failure(
            publisher,
            "admin-1",
            "alice",
            "error.core.authentication.invalid_password",
            Some("session-1"),
            Some("node"),
            None,
        );
        let events = events.borrow();
        assert_eq!(events.len(), 1);
        let audit = &events[0];
        assert_eq!(audit.event.event_type, EventType::LoginMgt);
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
        assert_eq!(actor.id, "admin-1");
        assert_eq!(actor.r#type, UserType::admin());
        assert_eq!(actor.auth_type, None);
        assert!(audit.targets.is_none());
        assert_eq!(audit.session_id.as_deref(), Some("session-1"));
    }

    #[test]
    fn logout_success_publishes_logout_mgt_with_mgt_target() {
        let (publisher, events) = publisher();
        publish_logout_success(
            publisher,
            "admin-1",
            "alice",
            Some("oidc"),
            "session-1",
            None,
            None,
        );
        let events = events.borrow();
        assert_eq!(events.len(), 1);
        let audit = &events[0];
        assert_eq!(audit.event.event_type, EventType::LogoutMgt);
        assert_eq!(audit.event.status, EventStatus::Success);
        let content: serde_json::Value =
            serde_json::from_str(audit.event.content.as_deref().unwrap()).unwrap();
        assert_eq!(content["desc"], "alice: Sign out of MGT");
        let targets = audit.targets.as_ref().unwrap();
        assert_eq!(targets[0].r#type, TargetType::Mgt);
        assert_eq!(targets[0].id, "admin-1");
    }

    #[test]
    fn header_helper_reads_the_user_agent() {
        let mut headers = HeaderMap::new();
        headers.insert(header::USER_AGENT, "agent/1.0".parse().unwrap());
        assert_eq!(user_agent_header(&headers).as_deref(), Some("agent/1.0"));
        assert_eq!(user_agent_header(&HeaderMap::new()), None);
    }
}
