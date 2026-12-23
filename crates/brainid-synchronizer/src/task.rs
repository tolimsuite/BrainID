use std::sync::Arc;
use std::time::{Duration, Instant};

use async_trait::async_trait;
use brainid_communal::enums::TriggerType;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::trace;
use uuid::Uuid;

use crate::configuration::IdentitySourceHandle;

pub const DEFAULT_LOCK_KEY_PREFIX: &str = "brainid";
pub const LOCK_LEASE: Duration = Duration::from_secs(30);

pub fn identity_source_lock_key(key_prefix: &str, id: &str) -> String {
    format!("{key_prefix}:lock:keys:{id}")
}

#[async_trait]
pub trait LockLease: Send + Sync {
    async fn release(&self) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait SyncLock: Send + Sync {
    async fn try_lock_with_renewal(
        &self,
        key: &str,
        lease: Duration,
    ) -> Result<Option<Box<dyn LockLease>>, BrainIdException>;
}

#[async_trait]
pub trait SyncTask: Send + Sync {
    async fn run(&self) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait SyncTaskScheduler: Send + Sync {
    async fn add_cron_task(
        &self,
        task_id: &str,
        task: Arc<dyn SyncTask>,
        cron_expression: &str,
    ) -> Result<(), BrainIdException>;

    async fn remove_cron_task(&self, task_id: &str) -> Result<(), BrainIdException>;
}

pub struct IdentitySourceSyncTask {
    id: String,
    name: String,
    lock: Arc<dyn SyncLock>,
    identity_source: Arc<dyn IdentitySourceHandle>,
    lock_key_prefix: String,
}

impl IdentitySourceSyncTask {
    pub fn new(
        id: impl Into<String>,
        name: impl Into<String>,
        lock: Arc<dyn SyncLock>,
        identity_source: Arc<dyn IdentitySourceHandle>,
    ) -> Self {
        Self::with_lock_key_prefix(id, name, lock, identity_source, DEFAULT_LOCK_KEY_PREFIX)
    }

    pub fn with_lock_key_prefix(
        id: impl Into<String>,
        name: impl Into<String>,
        lock: Arc<dyn SyncLock>,
        identity_source: Arc<dyn IdentitySourceHandle>,
        lock_key_prefix: impl Into<String>,
    ) -> Self {
        Self {
            id: id.into(),
            name: name.into(),
            lock,
            identity_source,
            lock_key_prefix: lock_key_prefix.into(),
        }
    }

    pub async fn run(&self) -> Result<(), BrainIdException> {
        let stopwatch = Instant::now();
        let name = self.name.clone();
        tracing::info!(
            "{}",
            Messages::get(
                "log.synchronizer.task.starting",
                std::slice::from_ref(&name)
            )
        );
        let trace_id = Uuid::new_v4().to_string();
        let lock_key = identity_source_lock_key(&self.lock_key_prefix, &self.id);
        let result = trace::scope(trace_id, async {
            let lease = match self.lock.try_lock_with_renewal(&lock_key, LOCK_LEASE).await {
                Ok(Some(lease)) => lease,
                Ok(None) => return Ok(()),
                Err(error) => return Err(error),
            };
            let sync_result = self.identity_source.sync(TriggerType::Job).await;
            let release_result = lease.release().await;
            combine_results(sync_result, release_result)
        })
        .await;
        tracing::info!(
            "{}",
            Messages::get(
                "log.synchronizer.task.finished",
                &[name, stopwatch.elapsed().as_millis().to_string()]
            )
        );
        result
    }
}

#[async_trait]
impl SyncTask for IdentitySourceSyncTask {
    async fn run(&self) -> Result<(), BrainIdException> {
        IdentitySourceSyncTask::run(self).await
    }
}

pub(crate) fn combine_results(
    sync_result: Result<(), BrainIdException>,
    release_result: Result<(), BrainIdException>,
) -> Result<(), BrainIdException> {
    match (sync_result, release_result) {
        (Err(error), _) => Err(error),
        (Ok(()), Err(error)) => Err(error),
        (Ok(()), Ok(())) => Ok(()),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_support::{RecordingIdentitySource, RecordingLock};

    fn source(fail_sync: bool) -> (Arc<RecordingIdentitySource>, Arc<dyn IdentitySourceHandle>) {
        let mut source = RecordingIdentitySource::new("source-id", "source-name");
        source.fail_sync = fail_sync;
        let source = Arc::new(source);
        let handle: Arc<dyn IdentitySourceHandle> = source.clone();
        (source, handle)
    }

    #[tokio::test]
    async fn synchronizes_source_when_lock_is_acquired() {
        let lock = Arc::new(RecordingLock::new(true));
        let (source, handle) = source(false);
        let task = IdentitySourceSyncTask::new("source-id", "source-name", lock.clone(), handle);

        task.run().await.unwrap();

        assert_eq!(source.sync_calls(), vec![TriggerType::Job]);
        let requests = lock.requests();
        assert_eq!(requests.len(), 1);
        assert_eq!(requests[0].0, "brainid:lock:keys:source-id");
        assert_eq!(requests[0].1, LOCK_LEASE);
        assert_eq!(lock.release_count(), 1);
    }

    #[tokio::test]
    async fn skips_synchronization_when_lock_is_held() {
        let lock = Arc::new(RecordingLock::new(false));
        let (source, handle) = source(false);
        let task = IdentitySourceSyncTask::new("source-id", "source-name", lock.clone(), handle);

        task.run().await.unwrap();

        assert!(source.sync_calls().is_empty());
        assert_eq!(lock.release_count(), 0);
    }

    #[tokio::test]
    async fn releases_lease_and_propagates_sync_failures() {
        let lock = Arc::new(RecordingLock::new(true));
        let (source, handle) = source(true);
        let task = IdentitySourceSyncTask::new("source-id", "source-name", lock.clone(), handle);

        let error = task.run().await.unwrap_err();
        assert_eq!(error.description(), "sync failed");
        assert_eq!(source.sync_calls(), vec![TriggerType::Job]);
        assert_eq!(lock.release_count(), 1);
    }

    #[tokio::test]
    async fn uses_configured_lock_key_prefix() {
        let lock = Arc::new(RecordingLock::new(true));
        let (_source, handle) = source(false);
        let task = IdentitySourceSyncTask::with_lock_key_prefix(
            "source-id",
            "source-name",
            lock.clone(),
            handle,
            "custom",
        );
        task.run().await.unwrap();
        assert_eq!(lock.requests()[0].0, "custom:lock:keys:source-id");
    }
}
