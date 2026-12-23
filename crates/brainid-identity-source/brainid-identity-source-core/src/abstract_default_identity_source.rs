use std::collections::HashSet;
use std::sync::Arc;

use brainid_communal::enums::TriggerType;
use brainid_support::exception::BrainIdException;
use chrono::Utc;
use rand::Rng;
use rand::distr::Alphanumeric;

use crate::client::IdentitySourceClient;
use crate::config::IdentitySourceConfig;
use crate::domain::{Dept, User};
use crate::processor::modal::IdentitySourceEventProcessData;
use crate::processor::{
    IdentitySourceEventPostProcessor, IdentitySourceSyncDeptPostProcessor,
    IdentitySourceSyncUserPostProcessor,
};

pub const URL_JOINER: &str = "/";

pub struct AbstractDefaultIdentitySource<C: IdentitySourceConfig> {
    id: String,
    name: String,
    config: C,
    identity_source_client: Arc<dyn IdentitySourceClient>,
    identity_source_sync_user_post_processor: Arc<dyn IdentitySourceSyncUserPostProcessor>,
    identity_source_sync_dept_post_processor: Arc<dyn IdentitySourceSyncDeptPostProcessor>,
    identity_source_event_post_processor: Arc<dyn IdentitySourceEventPostProcessor>,
}

impl<C: IdentitySourceConfig> AbstractDefaultIdentitySource<C> {
    pub fn new(
        id: impl Into<String>,
        name: impl Into<String>,
        config: C,
        identity_source_client: Arc<dyn IdentitySourceClient>,
        identity_source_sync_user_post_processor: Arc<dyn IdentitySourceSyncUserPostProcessor>,
        identity_source_sync_dept_post_processor: Arc<dyn IdentitySourceSyncDeptPostProcessor>,
        identity_source_event_post_processor: Arc<dyn IdentitySourceEventPostProcessor>,
    ) -> Self {
        Self {
            id: id.into(),
            name: name.into(),
            config,
            identity_source_client,
            identity_source_sync_user_post_processor,
            identity_source_sync_dept_post_processor,
            identity_source_event_post_processor,
        }
    }

    pub fn id(&self) -> &str {
        &self.id
    }

    pub fn name(&self) -> &str {
        &self.name
    }

    pub fn config(&self) -> &C {
        &self.config
    }

    pub fn identity_source_client(&self) -> &Arc<dyn IdentitySourceClient> {
        &self.identity_source_client
    }

    pub fn event_post_processor(&self) -> &Arc<dyn IdentitySourceEventPostProcessor> {
        &self.identity_source_event_post_processor
    }

    pub async fn sync(&self, trigger_type: TriggerType) -> Result<(), BrainIdException> {
        let batch: String = rand::rng()
            .sample_iter(Alphanumeric)
            .take(7)
            .map(char::from)
            .collect();
        let dept_list_start_time = Utc::now();
        let dept_list = self.identity_source_client.get_dept_list().await?;
        self.identity_source_sync_dept_post_processor
            .process(
                &batch,
                &self.id,
                &dept_list,
                dept_list_start_time,
                trigger_type,
            )
            .await?;

        let user_list_start_time = Utc::now();
        let mut user_list = Vec::new();
        for dept in &dept_list {
            user_list.extend(
                self.identity_source_client
                    .get_user_list_for_dept(dept)
                    .await?,
            );
        }
        let mut seen = HashSet::new();
        let mut distinct = Vec::with_capacity(user_list.len());
        for user in user_list {
            if seen.insert(user.clone()) {
                distinct.push(user);
            }
        }
        self.identity_source_sync_user_post_processor
            .process(
                &batch,
                &self.id,
                &distinct,
                user_list_start_time,
                trigger_type,
            )
            .await?;
        Ok(())
    }

    pub async fn get_user(&self, id: &str) -> Result<Vec<User>, BrainIdException> {
        Ok(vec![self.identity_source_client.get_user(id).await?])
    }

    pub async fn get_dept(&self, id: &str) -> Result<Vec<Dept>, BrainIdException> {
        Ok(vec![self.identity_source_client.get_dept(id).await?])
    }

    pub fn get_id_list(&self, id: &str) -> Vec<String> {
        vec![id.to_string()]
    }

    pub async fn process_event(
        &self,
        data: &IdentitySourceEventProcessData,
    ) -> Result<(), BrainIdException> {
        self.identity_source_event_post_processor
            .process(data)
            .await
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::Mutex;

    use async_trait::async_trait;
    use brainid_communal::enums::TriggerType;
    use chrono::DateTime;

    use crate::processor::modal::IdentitySourceEventPayload;

    #[derive(Debug, Clone, PartialEq, Eq, serde::Serialize, serde::Deserialize)]
    struct TestConfig(u32);

    impl IdentitySourceConfig for TestConfig {}

    struct FakeClient {
        dept_list: Result<Vec<Dept>, BrainIdException>,
        users: Vec<User>,
    }

    #[async_trait]
    impl IdentitySourceClient for FakeClient {
        async fn get_dept(&self, id: &str) -> Result<Dept, BrainIdException> {
            Ok(Dept {
                dept_id: id.to_string(),
                ..Default::default()
            })
        }

        async fn get_dept_list_by_id(&self, _id: &str) -> Result<Vec<Dept>, BrainIdException> {
            Ok(Vec::new())
        }

        async fn get_dept_list(&self) -> Result<Vec<Dept>, BrainIdException> {
            self.dept_list.clone()
        }

        async fn get_user(&self, id: &str) -> Result<User, BrainIdException> {
            Ok(User {
                user_id: id.to_string(),
                ..Default::default()
            })
        }

        async fn get_user_list_by_dept_id(
            &self,
            _dept_id: &str,
        ) -> Result<Vec<User>, BrainIdException> {
            Ok(self.users.clone())
        }

        async fn get_user_list(&self) -> Result<Vec<User>, BrainIdException> {
            Ok(self.users.clone())
        }
    }

    type UserCalls = Mutex<Vec<(String, String, Vec<User>, TriggerType)>>;

    #[derive(Default)]
    struct RecordingUserProcessor {
        calls: UserCalls,
    }

    #[async_trait]
    impl IdentitySourceSyncUserPostProcessor for RecordingUserProcessor {
        async fn process(
            &self,
            batch: &str,
            identity_source_id: &str,
            user_list: &[User],
            _start_time: DateTime<Utc>,
            trigger_type: TriggerType,
        ) -> Result<(), BrainIdException> {
            self.calls.lock().unwrap().push((
                batch.to_string(),
                identity_source_id.to_string(),
                user_list.to_vec(),
                trigger_type,
            ));
            Ok(())
        }
    }

    #[derive(Default)]
    struct RecordingDeptProcessor {
        calls: Mutex<Vec<(String, Vec<Dept>)>>,
    }

    #[async_trait]
    impl IdentitySourceSyncDeptPostProcessor for RecordingDeptProcessor {
        async fn process(
            &self,
            batch: &str,
            _identity_source_id: &str,
            dept_list: &[Dept],
            _start_time: DateTime<Utc>,
            _trigger_type: TriggerType,
        ) -> Result<(), BrainIdException> {
            self.calls
                .lock()
                .unwrap()
                .push((batch.to_string(), dept_list.to_vec()));
            Ok(())
        }
    }

    #[derive(Default)]
    struct RecordingEventProcessor {
        calls: Mutex<Vec<IdentitySourceEventProcessData>>,
    }

    #[async_trait]
    impl IdentitySourceEventPostProcessor for RecordingEventProcessor {
        async fn process(
            &self,
            data: &IdentitySourceEventProcessData,
        ) -> Result<(), BrainIdException> {
            self.calls.lock().unwrap().push(data.clone());
            Ok(())
        }
    }

    fn source(
        client: Arc<dyn IdentitySourceClient>,
        users: Arc<RecordingUserProcessor>,
        depts: Arc<RecordingDeptProcessor>,
        events: Arc<RecordingEventProcessor>,
    ) -> AbstractDefaultIdentitySource<TestConfig> {
        AbstractDefaultIdentitySource::new(
            "source-id",
            "Source",
            TestConfig(1),
            client,
            users,
            depts,
            events,
        )
    }

    #[tokio::test]
    async fn sync_processes_departments_then_distinct_users() {
        let dept_list = vec![
            Dept {
                dept_id: "root".to_string(),
                children: vec![Dept {
                    dept_id: "child".to_string(),
                    ..Default::default()
                }],
                ..Default::default()
            },
            Dept {
                dept_id: "second".to_string(),
                ..Default::default()
            },
        ];
        let user_a = User {
            user_id: "a".to_string(),
            ..Default::default()
        };
        let user_b = User {
            user_id: "b".to_string(),
            ..Default::default()
        };
        let client = Arc::new(FakeClient {
            dept_list: Ok(dept_list.clone()),
            users: vec![user_a.clone(), user_b.clone(), user_a.clone()],
        });
        let users = Arc::new(RecordingUserProcessor::default());
        let depts = Arc::new(RecordingDeptProcessor::default());
        let events = Arc::new(RecordingEventProcessor::default());
        let source = source(client, users.clone(), depts.clone(), events.clone());
        source.sync(TriggerType::Manual).await.unwrap();

        assert_eq!(source.id(), "source-id");
        assert_eq!(source.name(), "Source");
        assert_eq!(*source.config(), TestConfig(1));
        let dept_calls = depts.calls.lock().unwrap();
        assert_eq!(dept_calls.len(), 1);
        assert_eq!(dept_calls[0].1, dept_list);
        let batch = dept_calls[0].0.clone();
        assert_eq!(batch.len(), 7);
        assert!(batch.chars().all(|c| c.is_ascii_alphanumeric()));
        let user_calls = users.calls.lock().unwrap();
        assert_eq!(user_calls.len(), 1);
        assert_eq!(user_calls[0].0, batch);
        assert_eq!(user_calls[0].1, "source-id");
        assert_eq!(user_calls[0].3, TriggerType::Manual);
        assert_eq!(user_calls[0].2, vec![user_a, user_b]);
        assert!(events.calls.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn sync_skips_user_processing_when_department_sync_fails() {
        struct FailingDept;
        #[async_trait]
        impl IdentitySourceSyncDeptPostProcessor for FailingDept {
            async fn process(
                &self,
                _batch: &str,
                _identity_source_id: &str,
                _dept_list: &[Dept],
                _start_time: DateTime<Utc>,
                _trigger_type: TriggerType,
            ) -> Result<(), BrainIdException> {
                Err(BrainIdException::new("dept failure"))
            }
        }
        let client = Arc::new(FakeClient {
            dept_list: Ok(Vec::new()),
            users: Vec::new(),
        });
        let users = Arc::new(RecordingUserProcessor::default());
        let events = Arc::new(RecordingEventProcessor::default());
        let source = AbstractDefaultIdentitySource::new(
            "id",
            "name",
            TestConfig(1),
            client,
            users.clone(),
            Arc::new(FailingDept),
            events,
        );
        let error = source.sync(TriggerType::Job).await.unwrap_err();
        assert_eq!(error.description(), "dept failure");
        assert!(users.calls.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn helpers_wrap_single_records() {
        let client = Arc::new(FakeClient {
            dept_list: Ok(Vec::new()),
            users: Vec::new(),
        });
        let source = source(
            client,
            Arc::new(RecordingUserProcessor::default()),
            Arc::new(RecordingDeptProcessor::default()),
            Arc::new(RecordingEventProcessor::default()),
        );
        let users = source.get_user("u-1").await.unwrap();
        assert_eq!(users[0].user_id, "u-1");
        let depts = source.get_dept("d-1").await.unwrap();
        assert_eq!(depts[0].dept_id, "d-1");
        assert_eq!(source.get_id_list("u-1"), vec!["u-1".to_string()]);
        let data = IdentitySourceEventProcessData {
            id: "source-id".to_string(),
            data: IdentitySourceEventPayload::Ids(vec!["u-1".to_string()]),
            provider: brainid_communal::enums::identitysource::IdentitySourceProvider::Feishu,
            event_time: Utc::now(),
            event_type: crate::enums::IdentitySourceEventReceiveType::UserLeave,
        };
        source.process_event(&data).await.unwrap();
    }

    #[tokio::test]
    async fn propagates_client_failures() {
        let client = Arc::new(FakeClient {
            dept_list: Err(BrainIdException::new("provider down")),
            users: Vec::new(),
        });
        let source = source(
            client,
            Arc::new(RecordingUserProcessor::default()),
            Arc::new(RecordingDeptProcessor::default()),
            Arc::new(RecordingEventProcessor::default()),
        );
        assert_eq!(
            source
                .sync(TriggerType::Manual)
                .await
                .unwrap_err()
                .description(),
            "provider down"
        );
    }
}
