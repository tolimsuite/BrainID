use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use chrono::Local;
use tracing::error;

use crate::document::AuditDocumentConverter;
use crate::entity::AuditEntity;
use crate::event::audit_event::AuditEvent;
use crate::event::sanitizer::AuditDataSanitizer;
use crate::repository::AuditRepository;
use crate::search::AuditIndexManager;

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq)]
pub struct AuditEventListenerOutcome {
    pub persisted: bool,
    pub indexed: bool,
}

pub struct AuditEventListener<R, I> {
    audit_repository: R,
    audit_index_manager: I,
}

impl<R: AuditRepository, I: AuditIndexManager> AuditEventListener<R, I> {
    pub fn new(audit_repository: R, audit_index_manager: I) -> Self {
        Self {
            audit_repository,
            audit_index_manager,
        }
    }

    pub fn on_application_event(&self, audit_event: &mut AuditEvent) -> AuditEventListenerOutcome {
        let event_type = audit_event.event.event_type;
        let event_type_label = event_type.code_str().to_string();
        let event = &mut audit_event.event;
        event.content = event
            .content
            .as_deref()
            .map(AuditDataSanitizer::sanitize_text);
        event.param = event
            .param
            .as_deref()
            .map(AuditDataSanitizer::sanitize_text);
        event.result = event
            .result
            .as_deref()
            .map(AuditDataSanitizer::sanitize_text);
        let actor = audit_event.actor.as_ref();
        let mut entity = AuditEntity {
            base: BaseEntity::default(),
            request_id: audit_event.request_id.clone(),
            session_id: audit_event.session_id.clone(),
            targets: audit_event.targets.clone(),
            user_agent: audit_event.user_agent.clone(),
            geo_location: audit_event.geo_location.clone(),
            event_type: Some(event.event_type),
            event_param: event.param.clone(),
            event_content: event.content.clone(),
            event_result: event.result.clone(),
            event_time: Some(event.time),
            event_status: Some(event.status),
            actor_id: actor.map(|actor| actor.id.clone()),
            actor_type: actor.map(|actor| actor.r#type.clone()),
            actor_auth_type: actor.and_then(|actor| actor.auth_type.clone()),
        };
        if let Err(save_error) = self.audit_repository.save(&mut entity) {
            error!(
                error = %save_error,
                "{}",
                Messages::get("log.audit.save_failed", &[event_type_label])
            );
            return AuditEventListenerOutcome::default();
        }
        let document = AuditDocumentConverter::to_document(audit_event, entity.base.id.clone());
        match self
            .audit_index_manager
            .save(&document, Local::now().date_naive())
        {
            Ok(()) => AuditEventListenerOutcome {
                persisted: true,
                indexed: true,
            },
            Err(index_error) => {
                error!(
                    error = %index_error,
                    "{}",
                    Messages::get(
                        "log.audit.index_failed",
                        &[event_type.code_str().to_string()]
                    )
                );
                AuditEventListenerOutcome {
                    persisted: true,
                    indexed: false,
                }
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use std::cell::RefCell;
    use std::rc::Rc;

    use brainid_support::security::userdetails::UserType;
    use chrono::{NaiveDate, NaiveDateTime};

    use crate::document::AuditDocument;
    use crate::entity::{Actor, AuditEntity, Event};
    use crate::enums::EventStatus;
    use crate::error::AuditError;
    use crate::event::audit_event::AuditEvent;
    use crate::event::listener::AuditEventListener;
    use crate::event::sanitizer::REDACTED;
    use crate::event::types::EventType;
    use crate::repository::AuditRepository;
    use crate::search::AuditIndexManager;

    #[derive(Clone, Default)]
    struct RecordingRepository {
        saved: Rc<RefCell<Vec<AuditEntity>>>,
    }

    impl AuditRepository for RecordingRepository {
        fn save(&self, entity: &mut AuditEntity) -> Result<(), AuditError> {
            entity.base.id = Some("audit-1".to_string());
            self.saved.borrow_mut().push(entity.clone());
            Ok(())
        }
    }

    #[derive(Clone, Default)]
    struct RecordingIndexManager {
        saved: Rc<RefCell<Vec<(AuditDocument, NaiveDate)>>>,
        fail: bool,
    }

    impl AuditIndexManager for RecordingIndexManager {
        fn save(&self, document: &AuditDocument, date: NaiveDate) -> Result<(), AuditError> {
            self.saved.borrow_mut().push((document.clone(), date));
            if self.fail {
                Err(AuditError::Dependency("index unavailable".to_string()))
            } else {
                Ok(())
            }
        }
    }

    fn audit_event() -> AuditEvent {
        let mut event = Event::new(
            EventType::ModifyUserPasswordUc,
            NaiveDateTime::default(),
            EventStatus::Success,
        );
        event.param = Some(
            "{\"password\":\"plain-password\",\"nested\":{\"otp\":\"123456\"},\"accessToken\":\"access-token\"}"
                .to_string(),
        );
        event.content =
            Some("{\"password\":\"plain-password\",\"verifyCode\":\"654321\"}".to_string());
        event.result = Some("Authorization: Bearer secret-token".to_string());
        AuditEvent::new(
            Some("request-1".to_string()),
            Some("session-1".to_string()),
            Some(Actor::new(
                "user-1",
                UserType::user(),
                Some("password".to_string()),
            )),
            event,
            None,
            None,
            None,
        )
    }

    #[test]
    fn persists_only_sanitized_audit_fields() {
        let repository = RecordingRepository::default();
        let index_manager = RecordingIndexManager::default();
        let listener = AuditEventListener::new(repository.clone(), index_manager.clone());
        let mut event = audit_event();

        let outcome = listener.on_application_event(&mut event);

        assert_eq!(
            outcome,
            crate::event::listener::AuditEventListenerOutcome {
                persisted: true,
                indexed: true,
            }
        );
        let saved = repository.saved.borrow();
        let entity = &saved[0];
        let param = entity.event_param.as_deref().unwrap();
        assert!(!param.contains("plain-password"));
        assert!(!param.contains("123456"));
        assert!(!param.contains("access-token"));
        assert!(param.contains(REDACTED));
        let content = entity.event_content.as_deref().unwrap();
        assert!(!content.contains("plain-password"));
        assert!(!content.contains("654321"));
        assert!(content.contains(REDACTED));
        let result = entity.event_result.as_deref().unwrap();
        assert!(!result.contains("secret-token"));
        assert!(result.contains(REDACTED));
        assert_eq!(entity.actor_id.as_deref(), Some("user-1"));
        assert_eq!(entity.actor_auth_type.as_deref(), Some("password"));

        let indexed = index_manager.saved.borrow();
        let (document, _) = &indexed[0];
        let document_event = format!("{:?}", document.event);
        assert!(!document_event.contains("plain-password"));
        assert!(!document_event.contains("123456"));
        assert!(!document_event.contains("access-token"));
        assert!(!document_event.contains("654321"));
        assert!(!document_event.contains("secret-token"));
        assert!(document_event.contains(REDACTED));
        assert_eq!(document.id.as_deref(), Some("audit-1"));
    }

    #[test]
    fn keeps_canonical_audit_record_when_search_indexing_fails() {
        let repository = RecordingRepository::default();
        let index_manager = RecordingIndexManager {
            fail: true,
            ..RecordingIndexManager::default()
        };
        let listener = AuditEventListener::new(repository.clone(), index_manager);
        let mut event = audit_event();

        let outcome = listener.on_application_event(&mut event);

        assert!(outcome.persisted);
        assert!(!outcome.indexed);
        assert_eq!(repository.saved.borrow().len(), 1);
    }
}
