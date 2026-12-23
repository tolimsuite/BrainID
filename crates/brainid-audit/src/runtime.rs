use brainid_support::i18n::Messages;
use chrono::Local;
use sqlx::PgPool;
use tracing::error;

use crate::document::AuditDocumentConverter;
use crate::elasticsearch::ElasticsearchAuditClient;
use crate::event::audit_event::AuditEvent;
use crate::event::listener::AuditEventListenerOutcome;
use crate::event::publish::{AuditEventPublish, AuditEventSink, AuditPublishContext};
use crate::event::sanitizer::AuditDataSanitizer;

#[derive(Clone)]
pub struct AuditRuntime {
    pool: PgPool,
    elasticsearch: ElasticsearchAuditClient,
}

impl AuditRuntime {
    pub fn from_env(pool: PgPool) -> Self {
        Self::new(pool, ElasticsearchAuditClient::from_env())
    }

    pub fn new(pool: PgPool, elasticsearch: ElasticsearchAuditClient) -> Self {
        Self {
            pool,
            elasticsearch,
        }
    }

    pub fn pool(&self) -> &PgPool {
        &self.pool
    }

    pub fn elasticsearch(&self) -> &ElasticsearchAuditClient {
        &self.elasticsearch
    }

    /// Writes the audit record to the relational store and then to the daily
    /// Elasticsearch index, mirroring the legacy `AuditEventListener`.
    pub async fn record(&self, audit_event: &mut AuditEvent) -> AuditEventListenerOutcome {
        let event_type = audit_event.event.event_type;
        let event_type_code = event_type.code_str().to_string();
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

        let id = uuid::Uuid::new_v4().to_string();
        let targets_json = audit_event
            .targets
            .as_ref()
            .map(serde_json::to_string)
            .transpose()
            .unwrap_or_else(|error| {
                error!(%error, "audit targets serialization failed");
                None
            });
        let user_agent_json = audit_event
            .user_agent
            .as_ref()
            .map(serde_json::to_string)
            .transpose()
            .unwrap_or_else(|error| {
                error!(%error, "audit user agent serialization failed");
                None
            });
        let geo_location_json = audit_event
            .geo_location
            .as_ref()
            .map(serde_json::to_string)
            .transpose()
            .unwrap_or_else(|error| {
                error!(%error, "audit geo location serialization failed");
                None
            });
        let actor = audit_event.actor.as_ref();
        let now = Local::now().naive_local();
        let saved = sqlx::query(
            "INSERT INTO brainid_audit (id_, request_id, session_id, event_type, event_param, event_content, event_result, event_time, event_status, actor_id, actor_type, actor_auth_type, target_, user_agent, geo_location, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13::json, $14::json, $15::json, 'SYSTEM', $16, 'SYSTEM', $16, FALSE)",
        )
        .bind(&id)
        .bind(audit_event.request_id.as_deref())
        .bind(audit_event.session_id.as_deref())
        .bind(&event_type_code)
        .bind(event.param.as_deref())
        .bind(event.content.as_deref())
        .bind(event.result.as_deref())
        .bind(event.time)
        .bind(event.status.code_str())
        .bind(actor.map(|actor| actor.id.as_str()))
        .bind(actor.map(|actor| actor.r#type.r#type.as_str()))
        .bind(actor.and_then(|actor| actor.auth_type.as_deref()))
        .bind(targets_json.as_deref())
        .bind(user_agent_json.as_deref())
        .bind(geo_location_json.as_deref())
        .bind(now)
        .execute(&self.pool)
        .await;
        if let Err(save_error) = saved {
            error!(
                error = %save_error,
                "{}",
                Messages::get("log.audit.save_failed", &[event_type_code])
            );
            return AuditEventListenerOutcome::default();
        }

        let document = AuditDocumentConverter::to_document(audit_event, Some(id));
        match self
            .elasticsearch
            .save_document(&document, Local::now().date_naive())
            .await
        {
            Ok(()) => AuditEventListenerOutcome {
                persisted: true,
                indexed: true,
            },
            Err(index_error) => {
                error!(
                    error = %index_error,
                    "{}",
                    Messages::get("log.audit.index_failed", &[event_type_code])
                );
                AuditEventListenerOutcome {
                    persisted: true,
                    indexed: false,
                }
            }
        }
    }

    /// Schedules the same write in the background. The legacy listener runs on the
    /// application event executor; an audit failure never fails the business request.
    pub fn publish(&self, audit_event: AuditEvent) {
        let runtime = self.clone();
        tokio::spawn(async move {
            let mut audit_event = audit_event;
            runtime.record(&mut audit_event).await;
        });
    }

    pub fn event_publish(&self) -> AuditEventPublish<RuntimeAuditSink> {
        AuditEventPublish::new(RuntimeAuditSink {
            runtime: self.clone(),
        })
    }

    #[allow(clippy::too_many_arguments)]
    pub fn publish_parameters(
        &self,
        event_type: crate::event::types::EventType,
        parameters: Option<&serde_json::Map<String, serde_json::Value>>,
        content: Option<&str>,
        targets: Option<Vec<crate::entity::Target>>,
        result: Option<&str>,
        event_status: crate::enums::EventStatus,
        actor: Option<&crate::entity::Actor>,
        context: &AuditPublishContext,
    ) {
        self.event_publish().publish_parameters(
            event_type,
            parameters,
            content,
            targets,
            result,
            event_status,
            actor,
            context,
        );
    }
}

#[derive(Clone)]
pub struct RuntimeAuditSink {
    runtime: AuditRuntime,
}

impl AuditEventSink for RuntimeAuditSink {
    fn publish(&self, event: AuditEvent) {
        self.runtime.publish(event);
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::entity::{Actor, Event, Target};
    use crate::enums::{EventStatus, TargetType};
    use crate::event::audit_event::AuditEvent;
    use crate::event::sanitizer::REDACTED;
    use crate::event::types::EventType;

    #[test]
    fn runtime_sink_is_cloneable_and_runtime_is_cloneable() {
        fn assert_clone<T: Clone>() {}
        assert_clone::<AuditRuntime>();
        assert_clone::<RuntimeAuditSink>();
    }

    #[tokio::test]
    async fn record_fails_without_database_without_panicking() {
        let pool = sqlx::PgPool::connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .expect("lazy pool");
        let runtime = AuditRuntime::new(pool, ElasticsearchAuditClient::new("http://127.0.0.1:1"));
        let mut event = Event::new(
            EventType::LoginUc,
            Local::now().naive_local(),
            EventStatus::Success,
        );
        event.content = Some("password=secret".to_string());
        let mut audit = AuditEvent::new(
            Some("request-1".to_string()),
            Some("session-1".to_string()),
            Some(Actor::new(
                "user-1",
                brainid_support::security::userdetails::UserType::user(),
                None,
            )),
            event,
            None,
            None,
            Some(vec![Target::new("t-1", "target", TargetType::User)]),
        );
        let outcome = runtime.record(&mut audit).await;
        assert!(!outcome.persisted);
        let content = audit.event.content.as_deref().unwrap();
        assert!(content.contains(REDACTED));
        assert!(!content.contains("secret"));
    }
}
