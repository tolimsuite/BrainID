use std::sync::Arc;
use std::time::Instant;

use async_trait::async_trait;
use brainid_communal::entity::identitysource::IdentitySourceEntity;
use brainid_communal::entity::identitysource::config::CronType;
use brainid_communal::enums::TriggerType;
use brainid_identity_source_all::brainid_identity_source_core::event::IdentitySourceEventListener;
use brainid_identity_source_all::brainid_identity_source_core::exception::identity_source_not_exist_exception;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::trace;
use uuid::Uuid;

use crate::configuration::bean_utils::get_source_bean_name;
use crate::configuration::container::IdentitySourceBeanContainer;
use crate::configuration::factory::IdentitySourceFactory;
use crate::repository::IdentitySourceRepository;
use crate::task::{
    IdentitySourceSyncTask, LOCK_LEASE, SyncLock, SyncTask, SyncTaskScheduler,
    identity_source_lock_key, run_lease_guarded,
};

pub struct IdentitySourceBeanRegistry {
    repository: Arc<dyn IdentitySourceRepository>,
    factory: Arc<dyn IdentitySourceFactory>,
    container: Arc<dyn IdentitySourceBeanContainer>,
    scheduler: Arc<dyn SyncTaskScheduler>,
    lock: Arc<dyn SyncLock>,
    lock_key_prefix: String,
}

impl IdentitySourceBeanRegistry {
    pub fn new(
        repository: Arc<dyn IdentitySourceRepository>,
        factory: Arc<dyn IdentitySourceFactory>,
        container: Arc<dyn IdentitySourceBeanContainer>,
        scheduler: Arc<dyn SyncTaskScheduler>,
        lock: Arc<dyn SyncLock>,
        lock_key_prefix: impl Into<String>,
    ) -> Self {
        Self {
            repository,
            factory,
            container,
            scheduler,
            lock,
            lock_key_prefix: lock_key_prefix.into(),
        }
    }

    pub async fn start(
        repository: Arc<dyn IdentitySourceRepository>,
        factory: Arc<dyn IdentitySourceFactory>,
        container: Arc<dyn IdentitySourceBeanContainer>,
        scheduler: Arc<dyn SyncTaskScheduler>,
        lock: Arc<dyn SyncLock>,
        lock_key_prefix: impl Into<String>,
    ) -> Result<Self, BrainIdException> {
        let registry = Self::new(
            repository,
            factory,
            container,
            scheduler,
            lock,
            lock_key_prefix,
        );
        registry.initialize().await?;
        Ok(registry)
    }

    pub async fn initialize(&self) -> Result<(), BrainIdException> {
        let list = self.repository.find_by_enabled_is_true().await?;
        for identity in list {
            if !is_registrable(&identity) {
                continue;
            }
            self.register_identity_source_bean(&identity).await?;
            self.register_identity_source_sync_task(&identity).await?;
        }
        Ok(())
    }

    /// Looks up a registered source by identity source id, mirroring the legacy
    /// `ApplicationContext.getBean(IdentitySourceBeanUtils.getSourceBeanName(id))` lookup
    /// used by the event receive endpoint. The registry owns the source instance (and its
    /// client token caches) so event requests reuse it instead of building a new one.
    pub fn source(&self, id: &str) -> Option<Arc<dyn crate::configuration::IdentitySourceHandle>> {
        self.container.get(&get_source_bean_name(id))
    }

    async fn register_identity_source_bean(
        &self,
        entity: &IdentitySourceEntity,
    ) -> Result<(), BrainIdException> {
        let id = entity.base.id.as_deref().unwrap_or_default();
        let bean_name = get_source_bean_name(id);
        if self.container.get(&bean_name).is_some() {
            self.destroy_identity_source_bean(id);
        }
        let source = self.factory.create(entity).await?;
        self.container.register(&bean_name, source);
        Ok(())
    }

    fn destroy_identity_source_bean(&self, id: &str) {
        self.container.remove(&get_source_bean_name(id));
    }

    async fn register_identity_source_sync_task(
        &self,
        entity: &IdentitySourceEntity,
    ) -> Result<(), BrainIdException> {
        let id = entity.base.id.clone().unwrap_or_default();
        let bean_name = get_source_bean_name(&id);
        let identity_source = self
            .container
            .get(&bean_name)
            .ok_or_else(identity_source_not_exist_exception)?;
        let cron_expression = entity
            .job_config
            .clone()
            .unwrap_or_default()
            .get_cron_expression(CronType::Extended)?;
        self.destroy_identity_source_sync_task(&id).await?;
        let task: Arc<dyn SyncTask> = Arc::new(IdentitySourceSyncTask::with_lock_key_prefix(
            id,
            entity.name.clone().unwrap_or_default(),
            self.lock.clone(),
            identity_source,
            self.lock_key_prefix.clone(),
        ));
        self.scheduler
            .add_cron_task(&bean_name, task, &cron_expression)
            .await
    }

    async fn destroy_identity_source_sync_task(&self, id: &str) -> Result<(), BrainIdException> {
        self.scheduler
            .remove_cron_task(&get_source_bean_name(id))
            .await
    }
}

fn is_registrable(identity: &IdentitySourceEntity) -> bool {
    identity.configured == Some(true)
        && identity.enabled == Some(true)
        && identity
            .basic_config
            .as_deref()
            .is_some_and(|config| !config.trim().is_empty())
}

#[async_trait]
impl IdentitySourceEventListener for IdentitySourceBeanRegistry {
    async fn register(&self, id: &str) -> Result<(), BrainIdException> {
        let Some(identity) = self.repository.find_by_id(id).await? else {
            return Ok(());
        };
        if !is_registrable(&identity) {
            return Ok(());
        }
        tracing::info!(
            "{}",
            Messages::get("log.synchronizer.registry.registering", &[id.to_string()])
        );
        self.register_identity_source_bean(&identity).await?;
        tracing::info!(
            "{}",
            Messages::get(
                "log.synchronizer.registry.registering_task",
                &[id.to_string()]
            )
        );
        self.register_identity_source_sync_task(&identity).await
    }

    async fn destroy(&self, id: &str) -> Result<(), BrainIdException> {
        tracing::info!(
            "{}",
            Messages::get("log.synchronizer.registry.destroying", &[id.to_string()])
        );
        self.destroy_identity_source_bean(id);
        tracing::info!(
            "{}",
            Messages::get(
                "log.synchronizer.registry.destroying_task",
                &[id.to_string()]
            )
        );
        self.destroy_identity_source_sync_task(id).await
    }

    async fn sync(&self, id: &str) -> Result<(), BrainIdException> {
        let identity_source = self
            .container
            .get(&get_source_bean_name(id))
            .ok_or_else(identity_source_not_exist_exception)?;
        let stopwatch = Instant::now();
        let name = identity_source.name().to_string();
        tracing::info!(
            "{}",
            Messages::get(
                "log.synchronizer.task.manual_starting",
                std::slice::from_ref(&name)
            )
        );
        let trace_id = Uuid::new_v4().to_string();
        let lock_key = identity_source_lock_key(&self.lock_key_prefix, id);
        let result = trace::scope(trace_id, async {
            let lease = match self.lock.try_lock_with_renewal(&lock_key, LOCK_LEASE).await {
                Ok(Some(lease)) => lease,
                Ok(None) => return Ok(()),
                Err(error) => return Err(error),
            };
            run_lease_guarded(lease, identity_source.sync(TriggerType::Manual)).await
        })
        .await;
        tracing::info!(
            "{}",
            Messages::get(
                "log.synchronizer.task.manual_finished",
                &[name, stopwatch.elapsed().as_millis().to_string()]
            )
        );
        result
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_communal::entity::identitysource::config::{DayOfWeek, JobConfig, Mode};

    use crate::configuration::InMemoryIdentitySourceBeanContainer;
    use crate::test_support::{
        RecordingIdentitySource, RecordingLock, RecordingScheduler, StubIdentitySourceFactory,
        TestStore, test_source,
    };

    fn job_config() -> JobConfig {
        JobConfig {
            mode: Some(Mode::Timed),
            day_of_week: vec![DayOfWeek::Monday],
            value: Some("8:30:00".to_string()),
        }
    }

    fn registry(
        store: Arc<TestStore>,
        factory: Arc<StubIdentitySourceFactory>,
        container: Arc<InMemoryIdentitySourceBeanContainer>,
        scheduler: Arc<RecordingScheduler>,
        lock: Arc<RecordingLock>,
    ) -> IdentitySourceBeanRegistry {
        IdentitySourceBeanRegistry::new(store, factory, container, scheduler, lock, "brainid")
    }

    #[tokio::test]
    async fn initialize_registers_only_configured_enabled_sources_with_tasks() {
        let store = TestStore::new();
        let mut valid = test_source(
            "source-id",
            brainid_communal::enums::identitysource::IdentitySourceProvider::Dingtalk,
        );
        valid.job_config = Some(job_config());
        let mut disabled = test_source(
            "disabled-id",
            brainid_communal::enums::identitysource::IdentitySourceProvider::Dingtalk,
        );
        disabled.enabled = Some(false);
        let mut unconfigured = test_source(
            "unconfigured-id",
            brainid_communal::enums::identitysource::IdentitySourceProvider::Dingtalk,
        );
        unconfigured.configured = Some(false);
        let mut blank = test_source(
            "blank-id",
            brainid_communal::enums::identitysource::IdentitySourceProvider::Dingtalk,
        );
        blank.basic_config = Some("   ".to_string());
        store.alter(|state| {
            state.identity_sources = vec![valid, disabled, unconfigured, blank];
        });
        let factory = Arc::new(StubIdentitySourceFactory::new());
        let container = Arc::new(InMemoryIdentitySourceBeanContainer::new());
        let scheduler = Arc::new(RecordingScheduler::default());
        let lock = Arc::new(RecordingLock::new(true));
        let registry = registry(
            store.clone(),
            factory.clone(),
            container.clone(),
            scheduler.clone(),
            lock,
        );

        registry.initialize().await.unwrap();

        assert_eq!(
            *factory.created.lock().unwrap(),
            vec!["source-id".to_string()]
        );
        let bean_name = get_source_bean_name("source-id");
        assert_eq!(container.get(&bean_name).unwrap().id(), "source-id");
        assert!(
            container
                .get(&get_source_bean_name("unconfigured-id"))
                .is_none()
        );
        assert_eq!(scheduler.task_ids(), vec![bean_name.clone()]);
        assert_eq!(
            scheduler.cron_for(&bean_name).as_deref(),
            Some("0 30 8 ? * 1")
        );
        let calls = scheduler.calls();
        let expected_remove = format!("remove:{bean_name}");
        assert_eq!(
            calls.first().map(String::as_str),
            Some(expected_remove.as_str())
        );
        assert!(
            calls
                .iter()
                .any(|call| call == &format!("add:{bean_name}:0 30 8 ? * 1"))
        );
    }

    #[tokio::test]
    async fn register_skips_missing_and_unavailable_sources() {
        let store = TestStore::new();
        let factory = Arc::new(StubIdentitySourceFactory::new());
        let container = Arc::new(InMemoryIdentitySourceBeanContainer::new());
        let scheduler = Arc::new(RecordingScheduler::default());
        let registry = registry(
            store.clone(),
            factory.clone(),
            container,
            scheduler.clone(),
            Arc::new(RecordingLock::new(true)),
        );
        registry.register("missing").await.unwrap();
        let mut disabled = test_source(
            "disabled-id",
            brainid_communal::enums::identitysource::IdentitySourceProvider::Dingtalk,
        );
        disabled.enabled = Some(false);
        store.alter(|state| state.identity_sources.push(disabled));
        registry.register("disabled-id").await.unwrap();
        assert!(factory.created.lock().unwrap().is_empty());
        assert!(scheduler.calls().is_empty());
    }

    #[tokio::test]
    async fn register_replaces_existing_source_and_destroy_removes_it() {
        let store = TestStore::new();
        let mut source = test_source(
            "source-id",
            brainid_communal::enums::identitysource::IdentitySourceProvider::Dingtalk,
        );
        source.job_config = Some(job_config());
        store.alter(|state| state.identity_sources.push(source));
        let factory = Arc::new(StubIdentitySourceFactory::new());
        let container = Arc::new(InMemoryIdentitySourceBeanContainer::new());
        let scheduler = Arc::new(RecordingScheduler::default());
        let registry = registry(
            store,
            factory.clone(),
            container.clone(),
            scheduler.clone(),
            Arc::new(RecordingLock::new(true)),
        );
        let bean_name = get_source_bean_name("source-id");
        let old = Arc::new(RecordingIdentitySource::new("source-id", "Old"));
        container.register(&bean_name, old);

        registry.register("source-id").await.unwrap();
        assert_eq!(container.get(&bean_name).unwrap().name(), "Source");
        assert_eq!(
            *factory.created.lock().unwrap(),
            vec!["source-id".to_string()]
        );

        registry.destroy("source-id").await.unwrap();
        assert!(container.get(&bean_name).is_none());
        assert!(
            scheduler
                .calls()
                .iter()
                .any(|call| call == &format!("remove:{bean_name}"))
        );
        assert!(scheduler.task_ids().is_empty());
    }

    #[tokio::test]
    async fn manual_sync_uses_the_lock_and_manual_trigger() {
        let store = TestStore::new();
        let factory = Arc::new(StubIdentitySourceFactory::new());
        let container = Arc::new(InMemoryIdentitySourceBeanContainer::new());
        let scheduler = Arc::new(RecordingScheduler::default());
        let lock = Arc::new(RecordingLock::new(true));
        let registry = registry(store, factory, container.clone(), scheduler, lock.clone());
        let source = Arc::new(RecordingIdentitySource::new("source-id", "Source"));
        container.register(&get_source_bean_name("source-id"), source.clone());

        registry.sync("source-id").await.unwrap();

        assert_eq!(source.sync_calls(), vec![TriggerType::Manual]);
        let requests = lock.requests();
        assert_eq!(requests.len(), 1);
        assert_eq!(requests[0].0, "brainid:lock:keys:source-id");
        assert_eq!(requests[0].1, LOCK_LEASE);
        assert_eq!(lock.release_count(), 1);
    }

    #[tokio::test]
    async fn manual_sync_skips_while_lock_is_held_and_reports_missing_sources() {
        let store = TestStore::new();
        let factories = Arc::new(StubIdentitySourceFactory::new());
        let container = Arc::new(InMemoryIdentitySourceBeanContainer::new());
        let scheduler = Arc::new(RecordingScheduler::default());
        let lock = Arc::new(RecordingLock::new(false));
        let registry = registry(store, factories, container.clone(), scheduler, lock.clone());
        let source = Arc::new(RecordingIdentitySource::new("source-id", "Source"));
        container.register(&get_source_bean_name("source-id"), source.clone());
        registry.sync("source-id").await.unwrap();
        assert!(source.sync_calls().is_empty());
        assert_eq!(lock.release_count(), 0);

        let error = registry.sync("missing").await.unwrap_err();
        assert_eq!(error.error_code(), "identity_source_not_exist");
    }

    #[tokio::test]
    async fn source_lookup_returns_the_registered_bean_and_none_when_absent() {
        let store = TestStore::new();
        let factory = Arc::new(StubIdentitySourceFactory::new());
        let container = Arc::new(InMemoryIdentitySourceBeanContainer::new());
        let scheduler = Arc::new(RecordingScheduler::default());
        let registry = registry(
            store,
            factory,
            container.clone(),
            scheduler,
            Arc::new(RecordingLock::new(true)),
        );
        assert!(registry.source("source-id").is_none());
        let source = Arc::new(RecordingIdentitySource::new("source-id", "Source"));
        container.register(&get_source_bean_name("source-id"), source.clone());
        let found = registry.source("source-id").unwrap();
        assert_eq!(found.id(), "source-id");
        assert_eq!(found.name(), "Source");
        assert!(registry.source("other-id").is_none());
    }
}
