use std::sync::Arc;
use std::time::Duration;

use chrono::Local;
use chrono::NaiveDateTime;
use tokio::task::JoinHandle;

use crate::cron_expression::CronExpression;
use crate::error::CoreError;
use crate::lock::{
    DEFAULT_LOCK_CACHE_PREFIX, RedisLock, default_suffix, lock_key, lock_processing_exception,
};
use brainid_support::i18n::Messages;

pub const DEFAULT_SCHEDULED_LOCK_LEASE: Duration = Duration::from_secs(1800);

pub type ScheduledTaskFunction = dyn Fn() -> Result<(), CoreError> + Send + Sync;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct ScheduledLock {
    pub declaring_type: &'static str,
    pub method: &'static str,
    pub namespaces: Option<&'static str>,
    pub lease: Duration,
    pub throw_exception: bool,
}

impl ScheduledLock {
    pub const fn new(declaring_type: &'static str, method: &'static str) -> Self {
        Self {
            declaring_type,
            method,
            namespaces: None,
            lease: DEFAULT_SCHEDULED_LOCK_LEASE,
            throw_exception: true,
        }
    }

    pub const fn with_lease(mut self, lease: Duration) -> Self {
        self.lease = lease;
        self
    }

    pub const fn without_exception(mut self) -> Self {
        self.throw_exception = false;
        self
    }

    pub fn key(&self) -> String {
        let suffix = default_suffix(self.declaring_type, self.method, "[]");
        lock_key(DEFAULT_LOCK_CACHE_PREFIX, self.namespaces, &suffix)
    }
}

pub struct ScheduledTask {
    name: &'static str,
    cron_expression: String,
    schedule: CronExpression,
    lock: Option<ScheduledLock>,
    execute: Arc<ScheduledTaskFunction>,
}

impl ScheduledTask {
    pub fn new(
        name: &'static str,
        cron_expression: impl Into<String>,
        lock: Option<ScheduledLock>,
        execute: impl Fn() -> Result<(), CoreError> + Send + Sync + 'static,
    ) -> Self {
        let cron_expression = cron_expression.into();
        let schedule = CronExpression::parse(&cron_expression)
            .unwrap_or_else(|error| panic!("invalid Spring cron expression for {name}: {error}"));
        Self {
            name,
            cron_expression,
            schedule,
            lock,
            execute: Arc::new(execute),
        }
    }

    pub fn name(&self) -> &'static str {
        self.name
    }

    pub fn cron_expression(&self) -> &str {
        &self.cron_expression
    }

    pub fn lock(&self) -> Option<&ScheduledLock> {
        self.lock.as_ref()
    }

    pub fn next_after(&self, now: NaiveDateTime) -> Option<NaiveDateTime> {
        self.schedule.next_after(now)
    }
}

#[derive(Debug)]
pub enum ScheduledRun {
    Completed,
    Failed(CoreError),
    Panicked(String),
    LockedOut,
}

pub async fn execute_once(
    task: &ScheduledTask,
    redis: &redis::aio::ConnectionManager,
) -> ScheduledRun {
    let lease = match &task.lock {
        Some(lock) => {
            let redis_lock = RedisLock::new(redis.clone());
            match redis_lock
                .try_lock_with_renewal(&lock.key(), lock.lease)
                .await
            {
                Ok(Some(lease)) => Some(lease),
                Ok(None) if !lock.throw_exception => return ScheduledRun::LockedOut,
                Ok(None) => {
                    return ScheduledRun::Failed(CoreError::BrainId(lock_processing_exception()));
                }
                Err(error) => return ScheduledRun::Failed(CoreError::BrainId(error)),
            }
        }
        None => None,
    };
    let execute = task.execute.clone();
    let result = tokio::task::spawn_blocking(move || execute()).await;
    if let Some(lease) = lease
        && let Err(error) = lease.release().await
    {
        tracing::warn!(
            key = %lease.key(),
            error = %error,
            "{}",
            Messages::get0("log.support.lock.release_failed")
        );
    }
    match result {
        Ok(Ok(())) => ScheduledRun::Completed,
        Ok(Err(error)) => ScheduledRun::Failed(error),
        Err(error) => ScheduledRun::Panicked(error.to_string()),
    }
}

async fn run_schedule(task: Arc<ScheduledTask>, redis: redis::aio::ConnectionManager) {
    loop {
        let now = Local::now().naive_local();
        let Some(next) = task.next_after(now) else {
            break;
        };
        let delay = next.signed_duration_since(now).to_std().unwrap_or_default();
        tokio::time::sleep(delay).await;
        match execute_once(&task, &redis).await {
            ScheduledRun::Completed | ScheduledRun::LockedOut => {}
            ScheduledRun::Failed(error) => {
                tracing::error!(
                    task = task.name(),
                    error = %error,
                    "{}",
                    Messages::get(
                        "log.core.task.scheduled.failed",
                        &[task.name().to_string()]
                    )
                );
            }
            ScheduledRun::Panicked(message) => {
                tracing::error!(
                    task = task.name(),
                    error = %message,
                    "{}",
                    Messages::get(
                        "log.core.task.scheduled.failed",
                        &[task.name().to_string()]
                    )
                );
            }
        }
    }
}

pub struct ScheduledTaskRuntime {
    handles: Vec<JoinHandle<()>>,
}

impl ScheduledTaskRuntime {
    pub fn spawn(tasks: Vec<ScheduledTask>, redis: redis::aio::ConnectionManager) -> Self {
        let handles = tasks
            .into_iter()
            .map(|task| {
                let task = Arc::new(task);
                tokio::spawn(run_schedule(task, redis.clone()))
            })
            .collect();
        Self { handles }
    }

    pub fn abort(&mut self) {
        for handle in self.handles.drain(..) {
            handle.abort();
        }
    }
}

impl Drop for ScheduledTaskRuntime {
    fn drop(&mut self) {
        self.abort();
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Arc;
    use std::sync::atomic::{AtomicUsize, Ordering};
    use std::time::Duration;

    use tokio::sync::Notify;

    use super::*;
    use crate::lock::test_support::{connection_manager, spawn_fake_redis};

    #[test]
    fn scheduled_lock_keys_match_java_lock_aspect_for_zero_argument_methods() {
        let unlock = ScheduledLock::new(
            "cn.tolim.brainid.core.security.task.UserUnlockTask",
            "execute",
        );
        assert_eq!(
            unlock.key(),
            "brainid:lock:keys0253302bbfcbb64c8dec63177631317bc6a6cea0eaa853c2df5e733a4b3d60f6"
        );
        let expire = ScheduledLock::new(
            "cn.tolim.brainid.core.security.task.UserExpireLockTask",
            "execute",
        );
        assert_eq!(
            expire.key(),
            "brainid:lock:keys7b98da80ea5f962e08d30ffa055898a5e5d3aaabac62db26074efe67ec2dfaaa"
        );
        let password_lock = ScheduledLock::new(
            "cn.tolim.brainid.core.security.password.task.impl.PasswordExpireLockTask",
            "execute",
        );
        assert_eq!(
            password_lock.key(),
            "brainid:lock:keys6a85126a364c76f15af98b14023b18f75c9e57716a3bd00989191ba5e9dacd87"
        );
        let password_warn = ScheduledLock::new(
            "cn.tolim.brainid.core.security.password.task.impl.PasswordExpireWarnTask",
            "execute",
        );
        assert_eq!(
            password_warn.key(),
            "brainid:lock:keys5562d9c958c830c8c19608458f25f28ba15b332d56dd08da4172d93112bc63ee"
        );
    }

    #[test]
    fn scheduled_lock_lease_defaults_to_the_java_annotation_default_and_can_be_overridden() {
        let lock = ScheduledLock::new("C", "m");
        assert_eq!(lock.lease, Duration::from_secs(1800));
        assert!(lock.throw_exception);
        let lock = lock.with_lease(Duration::from_secs(50)).without_exception();
        assert_eq!(lock.lease, Duration::from_secs(50));
        assert!(!lock.throw_exception);
    }

    #[test]
    fn next_run_uses_the_spring_cron_semantics() {
        let task = ScheduledTask::new("unlock", "0 */1 * * * ?", None, || Ok(()));
        assert_eq!(task.cron_expression(), "0 */1 * * * ?");
        let now = chrono::NaiveDate::from_ymd_opt(2026, 12, 21)
            .unwrap()
            .and_hms_opt(8, 31, 1)
            .unwrap();
        assert_eq!(
            task.next_after(now).unwrap(),
            chrono::NaiveDate::from_ymd_opt(2026, 12, 21)
                .unwrap()
                .and_hms_opt(8, 32, 0)
                .unwrap()
        );
    }

    struct RecordingTask {
        calls: Arc<AtomicUsize>,
        notify: Arc<Notify>,
        fail_until: usize,
    }

    impl RecordingTask {
        fn new(calls: Arc<AtomicUsize>, notify: Arc<Notify>, fail_until: usize) -> Self {
            Self {
                calls,
                notify,
                fail_until,
            }
        }
    }

    impl Clone for RecordingTask {
        fn clone(&self) -> Self {
            Self {
                calls: self.calls.clone(),
                notify: self.notify.clone(),
                fail_until: self.fail_until,
            }
        }
    }

    impl RecordingTask {
        fn call(&self) -> Result<(), CoreError> {
            let call = self.calls.fetch_add(1, Ordering::SeqCst) + 1;
            if call <= self.fail_until {
                return Err(CoreError::Message("scheduled failure".to_string()));
            }
            self.notify.notify_waiters();
            Ok(())
        }
    }

    #[tokio::test]
    async fn runtime_runs_matching_tasks_and_keeps_scheduling_after_errors() {
        let calls = Arc::new(AtomicUsize::new(0));
        let notify = Arc::new(Notify::new());
        let recording = RecordingTask::new(calls.clone(), notify.clone(), 1);
        let task = ScheduledTask::new("failing-then-ok", "* * * * * *", None, move || {
            recording.call()
        });
        let (url, _state) = spawn_fake_redis().await;
        let redis = connection_manager(&url).await;
        let mut runtime = ScheduledTaskRuntime::spawn(vec![task], redis);
        tokio::time::timeout(Duration::from_secs(4), notify.notified())
            .await
            .expect("scheduled task should run again after an error");
        assert!(calls.load(Ordering::SeqCst) >= 2);
        runtime.abort();
    }

    #[tokio::test]
    async fn locked_task_is_skipped_without_throwing_and_lock_is_released_after_a_run() {
        let (url, state) = spawn_fake_redis().await;
        let redis = connection_manager(&url).await;
        let lock = ScheduledLock::new("C", "execute").without_exception();
        let key = lock.key();
        {
            let mut guard = state.lock().unwrap();
            guard
                .values
                .insert(key.clone(), "foreign-holder".to_string());
        }
        let calls = Arc::new(AtomicUsize::new(0));
        let notify = Arc::new(Notify::new());
        let recording = RecordingTask::new(calls.clone(), notify.clone(), 0);
        let task = ScheduledTask::new("locked", "* * * * * *", Some(lock), move || {
            recording.call()
        });
        let outcome = execute_once(&task, &redis).await;
        assert!(matches!(outcome, ScheduledRun::LockedOut));
        assert_eq!(calls.load(Ordering::SeqCst), 0);
        assert_eq!(
            state.lock().unwrap().values.get(&key).map(String::as_str),
            Some("foreign-holder")
        );
        state.lock().unwrap().values.remove(&key);
        let outcome = execute_once(&task, &redis).await;
        assert!(matches!(outcome, ScheduledRun::Completed));
        assert_eq!(calls.load(Ordering::SeqCst), 1);
        assert!(!state.lock().unwrap().values.contains_key(&key));
    }

    #[tokio::test]
    async fn task_without_a_lock_executes_and_reports_errors() {
        let (url, _state) = spawn_fake_redis().await;
        let redis = connection_manager(&url).await;
        let failing = ScheduledTask::new("failing", "* * * * * *", None, || {
            Err(CoreError::Message("boom".to_string()))
        });
        let outcome = execute_once(&failing, &redis).await;
        assert!(matches!(outcome, ScheduledRun::Failed(_)));
        let calls = Arc::new(AtomicUsize::new(0));
        let notify = Arc::new(Notify::new());
        let recording = RecordingTask::new(calls.clone(), notify, 0);
        let passing = ScheduledTask::new("passing", "* * * * * *", None, move || recording.call());
        let outcome = execute_once(&passing, &redis).await;
        assert!(matches!(outcome, ScheduledRun::Completed));
        assert_eq!(calls.load(Ordering::SeqCst), 1);
    }
}
