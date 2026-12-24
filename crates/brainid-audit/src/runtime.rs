use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::{Arc, OnceLock};
use std::time::Duration;

use brainid_support::i18n::Messages;
use chrono::Local;
use sqlx::PgPool;
use tokio::sync::{mpsc, oneshot};
use tracing::error;

use crate::document::AuditDocumentConverter;
use crate::elasticsearch::ElasticsearchAuditClient;
use crate::event::audit_event::AuditEvent;
use crate::event::listener::AuditEventListenerOutcome;
use crate::event::publish::{AuditEventPublish, AuditEventSink, AuditPublishContext};
use crate::event::sanitizer::AuditDataSanitizer;

const MAX_PERSIST_ATTEMPTS: u32 = 3;
const RETRY_BACKOFF_BASE: Duration = Duration::from_millis(100);

#[derive(Default)]
struct AuditRuntimeMetrics {
    queued: AtomicU64,
    retries: AtomicU64,
    persist_failures: AtomicU64,
    index_failures: AtomicU64,
    enqueue_failures: AtomicU64,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub struct AuditRuntimeMetricsSnapshot {
    pub queued: u64,
    pub retries: u64,
    pub persist_failures: u64,
    pub index_failures: u64,
    pub enqueue_failures: u64,
}

enum AuditQueueItem {
    Event(Box<AuditEvent>),
    Flush(oneshot::Sender<()>),
}

struct WorkerHandle {
    sender: mpsc::UnboundedSender<AuditQueueItem>,
}

struct AuditRuntimeState {
    pool: PgPool,
    elasticsearch: ElasticsearchAuditClient,
    metrics: Arc<AuditRuntimeMetrics>,
    worker: OnceLock<WorkerHandle>,
}

#[derive(Clone)]
pub struct AuditRuntime {
    state: Arc<AuditRuntimeState>,
}

impl AuditRuntime {
    pub fn from_env(pool: PgPool) -> Self {
        Self::new(pool, ElasticsearchAuditClient::from_env())
    }

    pub fn new(pool: PgPool, elasticsearch: ElasticsearchAuditClient) -> Self {
        Self {
            state: Arc::new(AuditRuntimeState {
                pool,
                elasticsearch,
                metrics: Arc::new(AuditRuntimeMetrics::default()),
                worker: OnceLock::new(),
            }),
        }
    }

    pub fn pool(&self) -> &PgPool {
        &self.state.pool
    }

    pub fn elasticsearch(&self) -> &ElasticsearchAuditClient {
        &self.state.elasticsearch
    }

    pub fn metrics(&self) -> AuditRuntimeMetricsSnapshot {
        let metrics = &self.state.metrics;
        AuditRuntimeMetricsSnapshot {
            queued: metrics.queued.load(Ordering::Relaxed),
            retries: metrics.retries.load(Ordering::Relaxed),
            persist_failures: metrics.persist_failures.load(Ordering::Relaxed),
            index_failures: metrics.index_failures.load(Ordering::Relaxed),
            enqueue_failures: metrics.enqueue_failures.load(Ordering::Relaxed),
        }
    }

    fn ensure_worker(&self) -> Option<&WorkerHandle> {
        if let Some(worker) = self.state.worker.get() {
            return Some(worker);
        }
        let runtime = tokio::runtime::Handle::try_current().ok()?;
        let (sender, receiver) = mpsc::unbounded_channel();
        let state = self.state.clone();
        Some(self.state.worker.get_or_init(|| {
            runtime.spawn(run_audit_worker(
                receiver,
                state.pool.clone(),
                state.elasticsearch.clone(),
                state.metrics.clone(),
            ));
            WorkerHandle { sender }
        }))
    }

    /// Writes the audit record to the relational store and then to the daily
    /// Elasticsearch index, mirroring the legacy `AuditEventListener`.
    pub async fn record(&self, audit_event: &mut AuditEvent) -> AuditEventListenerOutcome {
        Self::write_audit_event(&self.state.pool, &self.state.elasticsearch, audit_event).await
    }

    async fn write_audit_event(
        pool: &PgPool,
        elasticsearch: &ElasticsearchAuditClient,
        audit_event: &mut AuditEvent,
    ) -> AuditEventListenerOutcome {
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
                error!(%error, "{}", Messages::get0("log.audit.serialize.targets_failed"));
                None
            });
        let user_agent_json = audit_event
            .user_agent
            .as_ref()
            .map(serde_json::to_string)
            .transpose()
            .unwrap_or_else(|error| {
                error!(%error, "{}", Messages::get0("log.audit.serialize.user_agent_failed"));
                None
            });
        let geo_location_json = audit_event
            .geo_location
            .as_ref()
            .map(serde_json::to_string)
            .transpose()
            .unwrap_or_else(|error| {
                error!(%error, "{}", Messages::get0("log.audit.serialize.geo_location_failed"));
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
        .execute(pool)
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
        match elasticsearch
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
        let Some(worker) = self.ensure_worker() else {
            self.state
                .metrics
                .enqueue_failures
                .fetch_add(1, Ordering::Relaxed);
            error!("{}", Messages::get0("log.audit.queue_unavailable"));
            return;
        };
        self.state.metrics.queued.fetch_add(1, Ordering::Relaxed);
        if worker
            .sender
            .send(AuditQueueItem::Event(Box::new(audit_event)))
            .is_err()
        {
            self.state
                .metrics
                .enqueue_failures
                .fetch_add(1, Ordering::Relaxed);
            error!("{}", Messages::get0("log.audit.queue_unavailable"));
        }
    }

    pub async fn drain(&self) {
        let Some(worker) = self.state.worker.get() else {
            return;
        };
        let (sender, receiver) = oneshot::channel();
        if worker.sender.send(AuditQueueItem::Flush(sender)).is_ok() {
            let _ = receiver.await;
        }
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

async fn run_audit_worker(
    mut receiver: mpsc::UnboundedReceiver<AuditQueueItem>,
    pool: PgPool,
    elasticsearch: ElasticsearchAuditClient,
    metrics: Arc<AuditRuntimeMetrics>,
) {
    while let Some(item) = receiver.recv().await {
        match item {
            AuditQueueItem::Event(event) => {
                process_audit_event(&pool, &elasticsearch, &metrics, *event).await;
            }
            AuditQueueItem::Flush(done) => {
                let _ = done.send(());
            }
        }
    }
}

async fn process_audit_event(
    pool: &PgPool,
    elasticsearch: &ElasticsearchAuditClient,
    metrics: &AuditRuntimeMetrics,
    mut audit_event: AuditEvent,
) {
    let event_type_code = audit_event.event.event_type.code_str().to_string();
    for attempt in 1..=MAX_PERSIST_ATTEMPTS {
        let outcome = AuditRuntime::write_audit_event(pool, elasticsearch, &mut audit_event).await;
        if outcome.persisted {
            if !outcome.indexed {
                metrics.index_failures.fetch_add(1, Ordering::Relaxed);
            }
            return;
        }
        if attempt < MAX_PERSIST_ATTEMPTS {
            metrics.retries.fetch_add(1, Ordering::Relaxed);
            tracing::warn!(
                attempt,
                event_type = %event_type_code,
                "{}",
                Messages::get(
                    "log.audit.retry_scheduled",
                    &[event_type_code.clone(), attempt.to_string()]
                )
            );
            let multiplier = 1u32 << (attempt - 1);
            tokio::time::sleep(RETRY_BACKOFF_BASE * multiplier).await;
        } else {
            metrics.persist_failures.fetch_add(1, Ordering::Relaxed);
            error!(
                event_type = %event_type_code,
                "{}",
                Messages::get("log.audit.save_retry_exhausted", std::slice::from_ref(&event_type_code))
            );
        }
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

    #[tokio::test]
    async fn publish_retries_bounded_persistence_failures_and_tracks_metrics() {
        let pool = sqlx::postgres::PgPoolOptions::new()
            .acquire_timeout(Duration::from_millis(200))
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .expect("lazy pool");
        let runtime = AuditRuntime::new(pool, ElasticsearchAuditClient::new("http://127.0.0.1:1"));
        let audit = AuditEvent::new(
            Some("request-1".to_string()),
            None,
            None,
            Event::new(
                EventType::LoginUc,
                Local::now().naive_local(),
                EventStatus::Success,
            ),
            None,
            None,
            None,
        );
        runtime.publish(audit);
        runtime.drain().await;
        let metrics = runtime.metrics();
        assert_eq!(metrics.queued, 1);
        assert_eq!(metrics.retries, 2);
        assert_eq!(metrics.persist_failures, 1);
        assert_eq!(metrics.enqueue_failures, 0);
    }
}
