use std::sync::Arc;

use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::event::{
    HIGHEST_PRECEDENCE, IdentitySourceEvent, IdentitySourceEventListener, IdentitySourceEventType,
};

pub struct IdentitySourceEventListenerRunner<L: IdentitySourceEventListener> {
    listener: Arc<L>,
}

impl<L: IdentitySourceEventListener + 'static> IdentitySourceEventListenerRunner<L> {
    pub fn new(listener: Arc<L>) -> Self {
        Self { listener }
    }

    pub const fn order(&self) -> i32 {
        HIGHEST_PRECEDENCE
    }

    pub async fn dispatch(&self, body: &str) -> Result<(), BrainIdException> {
        let event: IdentitySourceEvent =
            serde_json::from_str(body).map_err(|error| BrainIdException::new(error.to_string()))?;
        let Some(event_type) = event.identity_source_event_type else {
            return Ok(());
        };
        let Some(id) = event.id.as_deref() else {
            return Ok(());
        };
        match event_type {
            IdentitySourceEventType::Register => self.listener.register(id).await,
            IdentitySourceEventType::Destroy => self.listener.destroy(id).await,
            IdentitySourceEventType::Sync => self.listener.sync(id).await,
        }
    }

    pub async fn handle(&self, body: &str) {
        if let Err(error) = self.dispatch(body).await {
            tracing::error!(
                error = %error,
                "{}",
                Messages::get0("log.identity_source.event.process_failed")
            );
        }
    }

    /// Matches legacy Data Redis's `RedisMessageListenerContainer`, which dispatches
    /// each channel message to its task executor instead of running the listener
    /// callback inline. A slow manual sync must not delay later REGISTER/DESTROY/SYNC
    /// messages.
    pub fn dispatch_detached(self: &Arc<Self>, body: String) {
        let runner = Arc::clone(self);
        tokio::spawn(async move { runner.handle(&body).await });
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::Mutex;
    use tokio::sync::Notify;

    #[derive(Default)]
    struct RecordingListener {
        calls: Mutex<Vec<String>>,
        fail_sync: bool,
    }

    #[async_trait::async_trait]
    impl IdentitySourceEventListener for RecordingListener {
        async fn register(&self, id: &str) -> Result<(), BrainIdException> {
            self.calls.lock().unwrap().push(format!("register:{id}"));
            Ok(())
        }

        async fn destroy(&self, id: &str) -> Result<(), BrainIdException> {
            self.calls.lock().unwrap().push(format!("destroy:{id}"));
            Ok(())
        }

        async fn sync(&self, id: &str) -> Result<(), BrainIdException> {
            self.calls.lock().unwrap().push(format!("sync:{id}"));
            if self.fail_sync {
                return Err(BrainIdException::new("sync failed"));
            }
            Ok(())
        }
    }

    #[tokio::test]
    async fn dispatches_each_event_type_to_the_listener() {
        let listener = Arc::new(RecordingListener::default());
        let runner = IdentitySourceEventListenerRunner::new(listener.clone());
        runner
            .dispatch("{\"id\":\"a\",\"identitySourceEventType\":\"REGISTER\"}")
            .await
            .unwrap();
        runner
            .dispatch("{\"id\":\"b\",\"identitySourceEventType\":\"DESTROY\"}")
            .await
            .unwrap();
        runner
            .dispatch("{\"id\":\"c\",\"identitySourceEventType\":\"SYNC\"}")
            .await
            .unwrap();
        assert_eq!(
            *listener.calls.lock().unwrap(),
            vec![
                "register:a".to_string(),
                "destroy:b".to_string(),
                "sync:c".to_string()
            ]
        );
    }

    #[tokio::test]
    async fn ignores_events_without_a_type() {
        let listener = Arc::new(RecordingListener::default());
        let runner = IdentitySourceEventListenerRunner::new(listener.clone());
        runner.dispatch("{\"id\":\"a\"}").await.unwrap();
        runner.dispatch("{}").await.unwrap();
        assert!(listener.calls.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn reports_invalid_payloads_and_listener_failures() {
        let listener = Arc::new(RecordingListener {
            calls: Mutex::new(Vec::new()),
            fail_sync: true,
        });
        let runner = IdentitySourceEventListenerRunner::new(listener.clone());
        assert!(runner.dispatch("not-json").await.is_err());
        assert!(
            runner
                .dispatch("{\"id\":\"c\",\"identitySourceEventType\":\"SYNC\"}")
                .await
                .is_err()
        );
        runner.handle("not-json").await;
        assert_eq!(*listener.calls.lock().unwrap(), vec!["sync:c".to_string()]);
        assert_eq!(runner.order(), HIGHEST_PRECEDENCE);
    }

    struct BlockingSyncListener {
        started: Arc<Notify>,
        release: Arc<Notify>,
        finished: Arc<Notify>,
        calls: Mutex<Vec<String>>,
    }

    #[async_trait::async_trait]
    impl IdentitySourceEventListener for BlockingSyncListener {
        async fn register(&self, id: &str) -> Result<(), BrainIdException> {
            self.calls.lock().unwrap().push(format!("register:{id}"));
            Ok(())
        }

        async fn destroy(&self, id: &str) -> Result<(), BrainIdException> {
            self.calls.lock().unwrap().push(format!("destroy:{id}"));
            Ok(())
        }

        async fn sync(&self, id: &str) -> Result<(), BrainIdException> {
            self.calls.lock().unwrap().push(format!("sync:{id}"));
            self.started.notify_one();
            self.release.notified().await;
            self.finished.notify_one();
            Ok(())
        }
    }

    #[tokio::test]
    async fn detached_dispatch_does_not_block_later_events_behind_a_slow_sync() {
        let started = Arc::new(Notify::new());
        let release = Arc::new(Notify::new());
        let finished = Arc::new(Notify::new());
        let listener = Arc::new(BlockingSyncListener {
            started: started.clone(),
            release: release.clone(),
            finished: finished.clone(),
            calls: Mutex::new(Vec::new()),
        });
        let runner = Arc::new(IdentitySourceEventListenerRunner::new(listener.clone()));
        runner.dispatch_detached(r#"{"id":"slow","identitySourceEventType":"SYNC"}"#.to_string());
        started.notified().await;
        runner.dispatch_detached(
            r#"{"id":"later","identitySourceEventType":"REGISTER"}"#.to_string(),
        );
        tokio::time::timeout(std::time::Duration::from_secs(5), async {
            loop {
                if listener
                    .calls
                    .lock()
                    .unwrap()
                    .iter()
                    .any(|call| call == "register:later")
                {
                    break;
                }
                tokio::task::yield_now().await;
            }
        })
        .await
        .expect("REGISTER must not wait for the blocked sync");
        release.notify_one();
        tokio::time::timeout(std::time::Duration::from_secs(5), finished.notified())
            .await
            .expect("slow sync completes after release");
    }
}
