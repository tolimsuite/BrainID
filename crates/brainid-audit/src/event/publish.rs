use brainid_support::util::string::replace_blank;
use chrono::{Local, NaiveDateTime};
use serde_json::{Map, Value};

use crate::context::AuditContext;
use crate::entity::{Actor, Event, GeoLocation, Target, UserAgent};
use crate::enums::EventStatus;
use crate::event::audit_event::AuditEvent;
use crate::event::authentication::{Authentication, actor_from_authentication};
use crate::event::sanitizer::AuditDataSanitizer;
use crate::event::types::EventType;

pub trait AuditEventSink {
    fn publish(&self, event: AuditEvent);
}

#[derive(Debug, Clone, Default, PartialEq)]
pub struct AuditPublishContext {
    pub request_id: Option<String>,
    pub session_id: Option<String>,
    pub authentication: Option<Authentication>,
    pub user_agent: Option<UserAgent>,
    pub geo_location: Option<GeoLocation>,
}

pub struct AuditEventPublish<S> {
    sink: S,
}

impl<S: AuditEventSink> AuditEventPublish<S> {
    pub fn new(sink: S) -> Self {
        Self { sink }
    }

    pub fn actor_from_context() -> Option<Actor> {
        AuditContext::authentication()
            .map(|authentication| actor_from_authentication(&authentication))
    }

    pub fn publish_content(
        &self,
        event_type: EventType,
        content: &str,
        event_status: EventStatus,
        context: &AuditPublishContext,
    ) {
        let event = Event {
            event_type,
            param: None,
            content: Some(AuditDataSanitizer::sanitize_text(content)),
            result: None,
            time: now(),
            status: event_status,
        };
        let actor = context
            .authentication
            .as_ref()
            .map(actor_from_authentication);
        self.publish_event(
            context,
            actor.as_ref(),
            event,
            context.user_agent.clone(),
            context.geo_location.clone(),
            None,
        );
    }

    pub fn publish_authentication(
        &self,
        event_type: EventType,
        authentication: &Authentication,
        event_status: EventStatus,
        targets: Option<Vec<Target>>,
        context: &AuditPublishContext,
    ) {
        let content = authentication_content(authentication, event_type);
        let event = Event {
            event_type,
            param: None,
            content: Some(AuditDataSanitizer::sanitize_text(&content)),
            result: None,
            time: now(),
            status: event_status,
        };
        let details = authentication.details.as_ref();
        let user_agent = details
            .and_then(|details| details.user_agent.clone())
            .or_else(|| context.user_agent.clone());
        let geo_location = details
            .and_then(|details| details.geo_location.clone())
            .or_else(|| context.geo_location.clone());
        let actor = actor_from_authentication(authentication);
        self.publish_event(
            context,
            Some(&actor),
            event,
            user_agent,
            geo_location,
            targets,
        );
    }

    pub fn publish_with_actor(
        &self,
        event_type: EventType,
        content: &str,
        actor: &Actor,
        event_status: EventStatus,
        context: &AuditPublishContext,
    ) {
        let event = Event {
            event_type,
            param: None,
            content: Some(AuditDataSanitizer::sanitize_text(content)),
            result: None,
            time: now(),
            status: event_status,
        };
        self.publish_event(
            context,
            Some(actor),
            event,
            context.user_agent.clone(),
            context.geo_location.clone(),
            None,
        );
    }

    #[allow(clippy::too_many_arguments)]
    pub fn publish_parameters(
        &self,
        event_type: EventType,
        parameters: Option<&Map<String, Value>>,
        content: Option<&str>,
        targets: Option<Vec<Target>>,
        result: Option<&str>,
        event_status: EventStatus,
        actor: Option<&Actor>,
        context: &AuditPublishContext,
    ) {
        let param = parameters.map(|parameters| {
            let sanitized = AuditDataSanitizer::sanitize_parameters(parameters);
            replace_blank(&Value::Object(sanitized).to_string())
        });
        let content = content
            .filter(|content| !content.trim().is_empty())
            .map(AuditDataSanitizer::sanitize_text);
        let result = result
            .filter(|result| !result.trim().is_empty())
            .map(AuditDataSanitizer::sanitize_text);
        let event = Event {
            event_type,
            param,
            content,
            result,
            time: now(),
            status: event_status,
        };
        let resolved_actor = actor.cloned().or_else(|| {
            context
                .authentication
                .as_ref()
                .map(actor_from_authentication)
        });
        self.publish_event(
            context,
            resolved_actor.as_ref(),
            event,
            context.user_agent.clone(),
            context.geo_location.clone(),
            targets,
        );
    }

    pub fn publish_result(
        &self,
        event_type: EventType,
        targets: Option<Vec<Target>>,
        result: Option<&str>,
        event_status: EventStatus,
        context: &AuditPublishContext,
    ) {
        let event = Event {
            event_type,
            param: None,
            content: None,
            result: result.map(AuditDataSanitizer::sanitize_text),
            time: now(),
            status: event_status,
        };
        let actor = context
            .authentication
            .as_ref()
            .map(actor_from_authentication);
        self.publish_event(
            context,
            actor.as_ref(),
            event,
            context.user_agent.clone(),
            context.geo_location.clone(),
            targets,
        );
    }

    fn publish_event(
        &self,
        context: &AuditPublishContext,
        actor: Option<&Actor>,
        event: Event,
        user_agent: Option<UserAgent>,
        geo_location: Option<GeoLocation>,
        targets: Option<Vec<Target>>,
    ) {
        let actor = actor.cloned().or_else(|| {
            context
                .authentication
                .as_ref()
                .map(actor_from_authentication)
        });
        self.sink.publish(AuditEvent::new(
            context.request_id.clone(),
            context.session_id.clone(),
            actor,
            event,
            user_agent,
            geo_location,
            targets,
        ));
    }
}

fn now() -> NaiveDateTime {
    Local::now().naive_local()
}

fn authentication_content(authentication: &Authentication, event_type: EventType) -> String {
    let mut content = Map::new();
    if let Some(auth_type) = authentication
        .details
        .as_ref()
        .and_then(|details| details.authentication_provider_type.as_deref())
    {
        content.insert(
            "auth_type".to_string(),
            Value::String(auth_type.to_string()),
        );
    }
    let desc = format!(
        "{}: {}",
        authentication.principal.username(),
        event_type.name()
    );
    content.insert("desc".to_string(), Value::String(desc));
    Value::Object(content).to_string()
}

#[cfg(test)]
mod tests {
    use std::cell::RefCell;
    use std::rc::Rc;

    use brainid_support::security::userdetails::UserType;
    use serde_json::json;

    use crate::entity::Target;
    use crate::enums::{EventStatus, TargetType};
    use crate::event::audit_event::AuditEvent;
    use crate::event::authentication::{Authentication, actor_from_authentication};
    use crate::event::publish::{AuditEventPublish, AuditEventSink, AuditPublishContext};
    use crate::event::sanitizer::REDACTED;
    use crate::event::types::EventType;

    struct RecordingSink {
        events: Rc<RefCell<Vec<AuditEvent>>>,
    }

    impl AuditEventSink for RecordingSink {
        fn publish(&self, event: AuditEvent) {
            self.events.borrow_mut().push(event);
        }
    }

    fn publish_with_sink() -> (
        AuditEventPublish<RecordingSink>,
        Rc<RefCell<Vec<AuditEvent>>>,
    ) {
        let events = Rc::new(RefCell::new(Vec::new()));
        let publisher = AuditEventPublish::new(RecordingSink {
            events: events.clone(),
        });
        (publisher, events)
    }

    #[test]
    fn builds_actor_for_authentication_without_web_authentication_details() {
        let authentication = Authentication::name("client-id");
        let actor = actor_from_authentication(&authentication);
        assert_eq!(actor.id, "client-id");
        assert_eq!(actor.r#type, UserType::user());
        assert_eq!(actor.auth_type, None);
    }

    #[test]
    fn builds_actor_from_user_details_and_provider_type() {
        let authentication = Authentication::user_details(
            "user-1",
            "alice",
            UserType::admin(),
            Some(crate::event::authentication::AuthenticationDetails::new(
                Some("password".to_string()),
            )),
        );
        let actor = actor_from_authentication(&authentication);
        assert_eq!(actor.id, "user-1");
        assert_eq!(actor.r#type, UserType::admin());
        assert_eq!(actor.auth_type.as_deref(), Some("password"));
    }

    #[test]
    fn publish_parameters_sanitizes_and_publishes() {
        let (publisher, events) = publish_with_sink();
        let context = AuditPublishContext {
            request_id: Some("request-1".to_string()),
            session_id: Some("session-1".to_string()),
            ..AuditPublishContext::default()
        };
        let parameters = json!({"password": "secret", "account": "alice"});
        let targets = vec![Target::new("app-1", "Application", TargetType::Application)];
        publisher.publish_parameters(
            EventType::ModifyUserPasswordUc,
            parameters.as_object(),
            Some("content"),
            Some(targets),
            Some("Authorization: Bearer token-value"),
            EventStatus::Success,
            None,
            &context,
        );
        let published = events.borrow();
        assert_eq!(published.len(), 1);
        let event = &published[0];
        assert_eq!(event.request_id.as_deref(), Some("request-1"));
        assert_eq!(event.session_id.as_deref(), Some("session-1"));
        assert_eq!(event.event.event_type, EventType::ModifyUserPasswordUc);
        assert_eq!(event.event.status, EventStatus::Success);
        let param = event.event.param.as_deref().unwrap();
        assert!(!param.contains("secret"));
        assert!(param.contains(REDACTED));
        assert!(param.contains("alice"));
        assert_eq!(event.event.content.as_deref(), Some("content"));
        assert!(
            !event
                .event
                .result
                .as_deref()
                .unwrap()
                .contains("token-value")
        );
        assert_eq!(event.targets.as_ref().unwrap().len(), 1);
        assert!(event.actor.is_none());
    }

    #[test]
    fn publish_authentication_uses_principal_and_provider() {
        let (publisher, events) = publish_with_sink();
        let auth = Authentication::user_details(
            "user-1",
            "alice",
            UserType::user(),
            Some(crate::event::authentication::AuthenticationDetails::new(
                Some("password".to_string()),
            )),
        );
        let context = AuditPublishContext {
            authentication: Some(auth.clone()),
            ..AuditPublishContext::default()
        };
        publisher.publish_authentication(
            EventType::LoginUc,
            &auth,
            EventStatus::Success,
            None,
            &context,
        );
        let published = events.borrow();
        let event = &published[0];
        let actor = event.actor.as_ref().unwrap();
        assert_eq!(actor.id, "user-1");
        assert_eq!(actor.auth_type.as_deref(), Some("password"));
        let content = event.event.content.as_deref().unwrap();
        assert!(content.contains("auth_type"));
        assert!(content.contains("alice: Sign in to User Center"));
    }

    #[test]
    fn publish_content_and_result_sanitize_text() {
        let (publisher, events) = publish_with_sink();
        let context = AuditPublishContext::default();
        publisher.publish_content(
            EventType::LoginUc,
            "password=secret",
            EventStatus::Fail,
            &context,
        );
        publisher.publish_result(
            EventType::LoginUc,
            None,
            Some("token=abc"),
            EventStatus::Success,
            &context,
        );
        let published = events.borrow();
        assert_eq!(published.len(), 2);
        assert!(
            !published[0]
                .event
                .content
                .as_deref()
                .unwrap()
                .contains("secret")
        );
        assert!(
            !published[1]
                .event
                .result
                .as_deref()
                .unwrap()
                .contains("abc")
        );
        assert_eq!(published[1].event.content, None);
    }
}
