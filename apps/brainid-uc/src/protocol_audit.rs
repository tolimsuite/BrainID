use axum::http::{HeaderMap, header};
use brainid_audit::entity::Target;
use brainid_audit::enums::TargetType;
use brainid_audit::event::authentication::{Authentication, AuthenticationDetails};
use brainid_audit::event::publish::AuditPublishContext;
use brainid_audit::request::{geo_location_for_ip, parse_user_agent, resolve_client_ip};
use brainid_core::security::session_termination::hash_session_id;
use brainid_support::security::userdetails::UserType;
use brainid_support::trace;

use crate::AppState;
use crate::cas_hosting::ProtocolSessionUser;

pub(crate) struct ProtocolAuditActor<'a> {
    pub user_id: &'a str,
    pub username: &'a str,
    pub user_type: UserType,
    pub provider_type: Option<&'a str>,
    pub session_id: Option<String>,
}

pub(crate) fn actor_from_session_user(
    session_user: &ProtocolSessionUser,
) -> ProtocolAuditActor<'_> {
    ProtocolAuditActor {
        user_id: &session_user.user.id,
        username: &session_user.user.username,
        user_type: session_user.user_type.clone(),
        provider_type: session_user.authentication_provider.as_deref(),
        session_id: Some(hash_session_id(&session_user.session_id)),
    }
}

pub(crate) fn application_target(app_id: &str, app_name: &str) -> Target {
    Target::new(app_id, app_name, TargetType::Application)
}

pub(crate) fn build_protocol_audit_context(
    headers: &HeaderMap,
    actor: &ProtocolAuditActor<'_>,
    remote_address: Option<&str>,
) -> (Authentication, AuditPublishContext) {
    let user_agent_header = headers
        .get(header::USER_AGENT)
        .and_then(|value| value.to_str().ok());
    let forwarded: Vec<String> = headers
        .get_all("x-forwarded-for")
        .iter()
        .filter_map(|value| value.to_str().ok())
        .map(str::to_string)
        .collect();
    let forwarded_refs: Vec<&str> = forwarded.iter().map(String::as_str).collect();
    let ip = resolve_client_ip(&forwarded_refs, remote_address);
    let user_agent = parse_user_agent(user_agent_header);
    let geo_location = geo_location_for_ip(&ip);
    let authentication = Authentication::user_details(
        actor.user_id,
        actor.username,
        actor.user_type.clone(),
        Some(AuthenticationDetails {
            authentication_provider_type: actor.provider_type.map(str::to_string),
            user_agent: Some(user_agent.clone()),
            geo_location: geo_location.clone(),
        }),
    );
    let context = AuditPublishContext {
        request_id: trace::current(),
        session_id: actor.session_id.clone(),
        authentication: Some(authentication.clone()),
        user_agent: Some(user_agent),
        geo_location,
    };
    (authentication, context)
}

#[allow(clippy::too_many_arguments)]
pub(crate) fn publish_protocol_authentication(
    state: &AppState,
    headers: &HeaderMap,
    event_type: brainid_audit::event::types::EventType,
    status: brainid_audit::enums::EventStatus,
    target: Target,
    actor: &ProtocolAuditActor<'_>,
) {
    publish_protocol_authentication_remote(state, headers, None, event_type, status, target, actor);
}

#[allow(clippy::too_many_arguments)]
pub(crate) fn publish_protocol_authentication_remote(
    state: &AppState,
    headers: &HeaderMap,
    remote_address: Option<&str>,
    event_type: brainid_audit::event::types::EventType,
    status: brainid_audit::enums::EventStatus,
    target: Target,
    actor: &ProtocolAuditActor<'_>,
) {
    let (authentication, context) = build_protocol_audit_context(headers, actor, remote_address);
    state.audit.event_publish().publish_authentication(
        event_type,
        &authentication,
        status,
        Some(vec![target]),
        &context,
    );
}

pub(crate) fn user_type_from_session_attributes(
    attributes: &std::collections::BTreeMap<String, serde_json::Value>,
) -> UserType {
    let Some(value) = attributes.get("BRAINID_SECURITY_CONTEXT") else {
        return UserType::user();
    };
    let value = match value {
        serde_json::Value::String(text) => {
            serde_json::from_str::<serde_json::Value>(text).unwrap_or(serde_json::Value::Null)
        }
        other => other.clone(),
    };
    let user_type = value
        .get("authentication")
        .and_then(|authentication| authentication.get("principal"))
        .and_then(|principal| principal.get("userType"));
    match user_type {
        Some(serde_json::Value::String(text)) => UserType::get_user_type(text),
        Some(serde_json::Value::Object(object)) => object
            .get("type")
            .and_then(serde_json::Value::as_str)
            .map(UserType::get_user_type)
            .unwrap_or_else(UserType::user),
        _ => UserType::user(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_audit::event::authentication::AuthenticationPrincipal;

    #[test]
    fn builds_protocol_audit_actor_and_context_from_session_user() {
        let session_user = ProtocolSessionUser {
            user: brainid_protocol_core::ProtocolUser {
                id: "user-1".to_string(),
                username: "alice".to_string(),
                ..brainid_protocol_core::ProtocolUser::default()
            },
            user_type: UserType::user(),
            session_id: "session-1".to_string(),
            username: "alice".to_string(),
            authentication_provider: Some("oidc".to_string()),
            login_time: None,
        };
        let actor = actor_from_session_user(&session_user);
        let mut headers = HeaderMap::new();
        headers.insert(header::USER_AGENT, header::HeaderValue::from_static("node"));
        headers.insert(
            "x-forwarded-for",
            header::HeaderValue::from_static("203.0.113.10"),
        );
        let (authentication, context) =
            build_protocol_audit_context(&headers, &actor, Some("127.0.0.1"));
        assert_eq!(
            authentication.principal,
            AuthenticationPrincipal::UserDetails {
                id: "user-1".to_string(),
                username: "alice".to_string(),
                user_type: UserType::user(),
            }
        );
        assert_eq!(
            authentication
                .details
                .as_ref()
                .and_then(|details| details.authentication_provider_type.as_deref()),
            Some("oidc")
        );
        assert_eq!(
            context.session_id.as_deref(),
            Some(hash_session_id("session-1").as_str())
        );
        assert_ne!(context.session_id.as_deref(), Some("session-1"));
        assert!(context.authentication.is_some());
        assert!(context.user_agent.is_some());
        assert!(context.geo_location.is_some());
    }

    #[test]
    fn protocol_audit_context_ignores_forwarded_for_without_a_peer_address() {
        let session_user = ProtocolSessionUser {
            user: brainid_protocol_core::ProtocolUser {
                id: "user-1".to_string(),
                username: "alice".to_string(),
                ..brainid_protocol_core::ProtocolUser::default()
            },
            user_type: UserType::user(),
            session_id: "session-1".to_string(),
            username: "alice".to_string(),
            authentication_provider: None,
            login_time: None,
        };
        let actor = actor_from_session_user(&session_user);
        let mut headers = HeaderMap::new();
        headers.insert(
            "x-forwarded-for",
            header::HeaderValue::from_static("203.0.113.10"),
        );
        let (_, context) = build_protocol_audit_context(&headers, &actor, None);
        assert!(context.geo_location.is_none());
    }

    #[test]
    fn application_target_uses_the_application_target_type() {
        let target = application_target("app-1", "App");
        assert_eq!(target.id, "app-1");
        assert_eq!(target.name.as_deref(), Some("App"));
        assert_eq!(target.r#type, TargetType::Application);
    }
}
