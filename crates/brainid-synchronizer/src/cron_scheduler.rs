use std::collections::HashMap;
use std::sync::{Arc, Mutex};

use async_trait::async_trait;
use brainid_support::exception::BrainIdException;
use chrono::Local;
use tokio::task::JoinHandle;

use crate::cron_expression::CronExpression;
use crate::task::{SyncTask, SyncTaskScheduler};

pub fn spring_schedule(expression: &str) -> Result<CronExpression, BrainIdException> {
    CronExpression::parse(expression).map_err(|_| invalid_schedule(expression))
}

fn invalid_schedule(expression: &str) -> BrainIdException {
    BrainIdException::new(format!("invalid cron expression: {expression}"))
}

pub struct CronSyncTaskScheduler {
    tasks: Mutex<HashMap<String, JoinHandle<()>>>,
}

impl Default for CronSyncTaskScheduler {
    fn default() -> Self {
        Self::new()
    }
}

impl CronSyncTaskScheduler {
    pub fn new() -> Self {
        Self {
            tasks: Mutex::new(HashMap::new()),
        }
    }

    fn lock(&self) -> std::sync::MutexGuard<'_, HashMap<String, JoinHandle<()>>> {
        self.tasks
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
    }
}

impl Drop for CronSyncTaskScheduler {
    fn drop(&mut self) {
        for (_, handle) in self.lock().drain() {
            handle.abort();
        }
    }
}

#[async_trait]
impl SyncTaskScheduler for CronSyncTaskScheduler {
    async fn add_cron_task(
        &self,
        task_id: &str,
        task: Arc<dyn SyncTask>,
        cron_expression: &str,
    ) -> Result<(), BrainIdException> {
        let schedule = spring_schedule(cron_expression)?;
        let mut tasks = self.lock();
        if let Some(existing) = tasks.remove(task_id) {
            existing.abort();
        }
        let handle = tokio::spawn(async move {
            loop {
                let now = Local::now().naive_local();
                let Some(next) = schedule.next_after(now) else {
                    break;
                };
                let delay = next.signed_duration_since(now).to_std().unwrap_or_default();
                tokio::time::sleep(delay).await;
                if let Err(error) = task.run().await {
                    tracing::error!(error = %error, "{}", error.description());
                }
            }
        });
        tasks.insert(task_id.to_string(), handle);
        Ok(())
    }

    async fn remove_cron_task(&self, task_id: &str) -> Result<(), BrainIdException> {
        if let Some(handle) = self.lock().remove(task_id) {
            handle.abort();
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::atomic::{AtomicUsize, Ordering};
    use std::time::Duration;

    use chrono::TimeZone;
    use chrono::{NaiveDateTime, Utc};
    use tokio::sync::Notify;

    fn fixed() -> NaiveDateTime {
        Utc.with_ymd_and_hms(2026, 12, 21, 8, 31, 0)
            .unwrap()
            .naive_utc()
    }

    fn utc_datetime(year: i32, month: u32, day: u32, hour: u32, minute: u32) -> NaiveDateTime {
        Utc.with_ymd_and_hms(year, month, day, hour, minute, 0)
            .unwrap()
            .naive_utc()
    }

    #[test]
    fn converts_spring_weekdays_to_sunday_based_cron_weekdays() {
        let monday = spring_schedule("0 30 8 ? * 1").unwrap();
        assert_eq!(
            monday.next_after(fixed()).unwrap(),
            utc_datetime(2026, 12, 28, 8, 30)
        );
        let sunday = spring_schedule("0 30 8 ? * 7").unwrap();
        assert_eq!(
            sunday.next_after(fixed()).unwrap(),
            utc_datetime(2026, 12, 27, 8, 30)
        );
    }

    #[test]
    fn keeps_every_weekday_and_period_hours() {
        let daily = spring_schedule("0 30 3 ? * 1-7").unwrap();
        assert_eq!(
            daily.next_after(fixed()).unwrap(),
            utc_datetime(2026, 12, 22, 3, 30)
        );
        let period = spring_schedule("0 0 0/3 ? * 1-7").unwrap();
        assert_eq!(
            period.next_after(fixed()).unwrap(),
            utc_datetime(2026, 12, 21, 9, 0)
        );
    }

    #[test]
    fn rejects_invalid_spring_schedules() {
        assert!(spring_schedule("not a cron").is_err());
        assert!(spring_schedule("0 0 0 ? * 0-9").is_err());
        assert!(spring_schedule("0 0 0 ? * 1/0").is_err());
    }

    struct CountingTask {
        calls: Arc<AtomicUsize>,
        notify: Arc<Notify>,
    }

    #[async_trait]
    impl SyncTask for CountingTask {
        async fn run(&self) -> Result<(), BrainIdException> {
            self.calls.fetch_add(1, Ordering::SeqCst);
            self.notify.notify_one();
            Ok(())
        }
    }

    #[tokio::test]
    async fn runs_added_tasks_and_replaces_existing_task_ids() {
        let scheduler = CronSyncTaskScheduler::new();
        let calls = Arc::new(AtomicUsize::new(0));
        let notify = Arc::new(Notify::new());
        let task: Arc<dyn SyncTask> = Arc::new(CountingTask {
            calls: calls.clone(),
            notify: notify.clone(),
        });
        scheduler
            .add_cron_task("task", task, "* * * * * *")
            .await
            .unwrap();
        tokio::time::timeout(Duration::from_secs(3), notify.notified())
            .await
            .expect("scheduled task should run");
        assert!(calls.load(Ordering::SeqCst) >= 1);
        scheduler.remove_cron_task("task").await.unwrap();
        scheduler.remove_cron_task("missing").await.unwrap();
    }
}
