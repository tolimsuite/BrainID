use std::collections::BTreeMap;
use std::sync::{Arc, Mutex, MutexGuard};
use std::time::Duration;

use async_trait::async_trait;
use brainid_communal::entity::account::{OrganizationEntity, OrganizationMemberEntity, UserEntity};
use brainid_communal::entity::identitysource::config::{
    Organization, StrategyConfig, User as StrategyUser,
};
use brainid_communal::entity::identitysource::{
    IdentitySourceEntity, IdentitySourceEventRecordEntity, IdentitySourceSyncHistoryEntity,
    IdentitySourceSyncRecordEntity,
};
use brainid_communal::enums::MailType;
use brainid_communal::enums::TriggerType;
use brainid_communal::enums::app::AppPolicySubjectType;
use brainid_communal::enums::identitysource::IdentitySourceProvider;
use brainid_core::error::CoreError;
use brainid_core::message::MessageParameters;
use brainid_core::message::mail::MailPublisher;
use brainid_identity_source_all::brainid_identity_source_core::domain::{Dept, User};
use brainid_identity_source_all::brainid_identity_source_core::event::EventRequest;
use brainid_identity_source_all::brainid_identity_source_core::processor::modal::IdentitySourceEventProcessData;
use brainid_identity_source_all::brainid_identity_source_core::processor::{
    IdentitySourceEventPostProcessor, IdentitySourceSyncDeptPostProcessor,
    IdentitySourceSyncUserPostProcessor,
};
use brainid_support::exception::BrainIdException;
use brainid_support::security::password::PasswordGenerator;
use chrono::{DateTime, Utc};
use serde_json::Value;

use crate::configuration::{IdentitySourceFactory, IdentitySourceHandle};
use crate::password::PasswordEncoder;
use crate::processor::{
    DefaultIdentitySourceDeptPostProcessor, DefaultIdentitySourceEventPostProcessor,
    DefaultIdentitySourceUserPostProcessor, EventProcessorRepositories,
    IdentitySourcePostProcessorBase, ProcessorDependencies,
};
use crate::repository::{
    AppAccessPolicyRepository, IdentitySourceEventRecordRepository, IdentitySourceRepository,
    IdentitySourceSyncHistoryRepository, IdentitySourceSyncRecordRepository,
    OrganizationMemberRepository, OrganizationRepository, UserDetailRepository,
    UserGroupMemberRepository, UserRepository,
};
use crate::session::UserSessionTerminator;
use crate::storage::{AvatarFetcher, DownloadedAvatar, Storage};
use crate::task::{LockLease, SyncLock, SyncTask, SyncTaskScheduler};
use crate::transaction::{Transaction, TransactionManager};

#[derive(Debug, Clone, Default)]
pub(crate) struct StoreState {
    pub identity_sources: Vec<IdentitySourceEntity>,
    pub histories: Vec<IdentitySourceSyncHistoryEntity>,
    pub sync_records: Vec<IdentitySourceSyncRecordEntity>,
    pub event_records: Vec<IdentitySourceEventRecordEntity>,
    pub users: Vec<UserEntity>,
    pub organizations: Vec<OrganizationEntity>,
    pub organization_members: Vec<OrganizationMemberEntity>,
    pub strategy_updates: Vec<(String, String)>,
    pub deleted_user_ids: Vec<Vec<String>>,
    pub deleted_org_ids: Vec<Vec<String>>,
    pub deleted_user_detail_user_ids: Vec<Vec<String>>,
    pub deleted_group_member_user_ids: Vec<Vec<String>>,
    pub deleted_org_member_user_ids: Vec<Vec<String>>,
    pub deleted_org_member_org_ids: Vec<Vec<String>>,
    pub deleted_membership_pairs: Vec<(String, String)>,
    pub access_policy_deletions: Vec<(Vec<String>, AppPolicySubjectType)>,
    pub leaf_updates: Vec<(String, bool)>,
    pub user_save_batches: Vec<Vec<UserEntity>>,
    pub user_update_batches: Vec<Vec<UserEntity>>,
    pub org_save_batches: Vec<Vec<OrganizationEntity>>,
    pub org_update_batches: Vec<Vec<OrganizationEntity>>,
    pub membership_save_batches: Vec<Vec<OrganizationMemberEntity>>,
}

pub(crate) struct TestStore {
    state: Mutex<StoreState>,
}

impl TestStore {
    pub fn new() -> Arc<Self> {
        Arc::new(Self {
            state: Mutex::new(StoreState::default()),
        })
    }

    fn lock(&self) -> MutexGuard<'_, StoreState> {
        self.state
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
    }

    pub fn snapshot(&self) -> StoreState {
        self.lock().clone()
    }

    pub fn alter(&self, update: impl FnOnce(&mut StoreState)) {
        update(&mut self.lock());
    }
}

#[async_trait]
impl IdentitySourceRepository for TestStore {
    async fn find_by_enabled_is_true(&self) -> Result<Vec<IdentitySourceEntity>, BrainIdException> {
        Ok(self
            .lock()
            .identity_sources
            .iter()
            .filter(|source| source.enabled == Some(true))
            .cloned()
            .collect())
    }

    async fn find_by_id(&self, id: &str) -> Result<Option<IdentitySourceEntity>, BrainIdException> {
        Ok(self
            .lock()
            .identity_sources
            .iter()
            .find(|source| source.base.id.as_deref() == Some(id))
            .cloned())
    }

    async fn find_by_code(
        &self,
        code: &str,
    ) -> Result<Option<IdentitySourceEntity>, BrainIdException> {
        Ok(self
            .lock()
            .identity_sources
            .iter()
            .find(|source| source.code.as_deref() == Some(code))
            .cloned())
    }

    async fn update_strategy_config(
        &self,
        id: &str,
        strategy_config: &str,
    ) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state
            .strategy_updates
            .push((id.to_string(), strategy_config.to_string()));
        if let Ok(parsed) = serde_json::from_str::<StrategyConfig>(strategy_config)
            && let Some(source) = state
                .identity_sources
                .iter_mut()
                .find(|source| source.base.id.as_deref() == Some(id))
        {
            source.strategy_config = Some(parsed);
        }
        Ok(())
    }
}

#[async_trait]
impl IdentitySourceSyncHistoryRepository for TestStore {
    async fn save(
        &self,
        entity: IdentitySourceSyncHistoryEntity,
    ) -> Result<IdentitySourceSyncHistoryEntity, BrainIdException> {
        let mut state = self.lock();
        let mut saved = entity;
        if saved.base.id.is_none() {
            saved.base.id = Some(uuid::Uuid::new_v4().to_string());
        }
        if let Some(index) = state
            .histories
            .iter()
            .position(|history| history.base.id == saved.base.id)
        {
            state.histories[index] = saved.clone();
        } else {
            state.histories.push(saved.clone());
        }
        Ok(saved)
    }
}

#[async_trait]
impl IdentitySourceSyncRecordRepository for TestStore {
    async fn batch_save(
        &self,
        entities: Vec<IdentitySourceSyncRecordEntity>,
    ) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.sync_records.extend(entities);
        Ok(())
    }
}

#[async_trait]
impl IdentitySourceEventRecordRepository for TestStore {
    async fn batch_save(
        &self,
        entities: Vec<IdentitySourceEventRecordEntity>,
    ) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.event_records.extend(entities);
        Ok(())
    }
}

#[async_trait]
impl UserRepository for TestStore {
    async fn find_all_by_identity_source_id(
        &self,
        identity_source_id: &str,
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        Ok(self
            .lock()
            .users
            .iter()
            .filter(|user| user.identity_source_id.as_deref() == Some(identity_source_id))
            .cloned()
            .collect())
    }

    async fn find_all_by_org_id_not_exist_and_identity_source_id(
        &self,
        identity_source_id: &str,
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        let state = self.lock();
        let member_user_ids: Vec<&str> = state
            .organization_members
            .iter()
            .filter_map(|member| member.user_id.as_deref())
            .collect();
        Ok(state
            .users
            .iter()
            .filter(|user| {
                user.identity_source_id.as_deref() == Some(identity_source_id)
                    && !user
                        .base
                        .id
                        .as_deref()
                        .is_some_and(|id| member_user_ids.contains(&id))
            })
            .cloned()
            .collect())
    }

    async fn find_by_identity_source_id_and_external_id(
        &self,
        identity_source_id: &str,
        external_id: &str,
    ) -> Result<Option<UserEntity>, BrainIdException> {
        Ok(self
            .lock()
            .users
            .iter()
            .find(|user| {
                user.identity_source_id.as_deref() == Some(identity_source_id)
                    && user.external_id.as_deref() == Some(external_id)
            })
            .cloned())
    }

    async fn find_by_identity_source_id_and_external_id_in(
        &self,
        identity_source_id: &str,
        external_ids: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        Ok(self
            .lock()
            .users
            .iter()
            .filter(|user| {
                user.identity_source_id.as_deref() == Some(identity_source_id)
                    && user
                        .external_id
                        .as_deref()
                        .is_some_and(|external| external_ids.iter().any(|id| id == external))
            })
            .cloned()
            .collect())
    }

    async fn find_all_by_username_in(
        &self,
        usernames: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        Ok(self
            .lock()
            .users
            .iter()
            .filter(|user| {
                user.username
                    .as_deref()
                    .is_some_and(|name| usernames.iter().any(|value| value == name))
            })
            .cloned()
            .collect())
    }

    async fn find_all_by_email_in(
        &self,
        emails: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        Ok(self
            .lock()
            .users
            .iter()
            .filter(|user| {
                user.email
                    .as_deref()
                    .is_some_and(|email| emails.iter().any(|value| value == email))
            })
            .cloned()
            .collect())
    }

    async fn find_all_by_phone_in(
        &self,
        phones: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        Ok(self
            .lock()
            .users
            .iter()
            .filter(|user| {
                user.phone
                    .as_deref()
                    .is_some_and(|phone| phones.iter().any(|value| value == phone))
            })
            .cloned()
            .collect())
    }

    async fn batch_save(&self, users: Vec<UserEntity>) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.user_save_batches.push(users.clone());
        state.users.extend(users);
        Ok(())
    }

    async fn batch_update(&self, users: Vec<UserEntity>) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.user_update_batches.push(users.clone());
        for user in users {
            if let Some(index) = state
                .users
                .iter()
                .position(|existing| existing.base.id == user.base.id)
            {
                state.users[index] = user;
            } else {
                state.users.push(user);
            }
        }
        Ok(())
    }

    async fn delete_all_by_id(&self, ids: Vec<String>) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.deleted_user_ids.push(ids.clone());
        state.users.retain(|user| {
            !user
                .base
                .id
                .as_deref()
                .is_some_and(|id| ids.iter().any(|value| value == id))
        });
        Ok(())
    }
}

#[async_trait]
impl UserDetailRepository for TestStore {
    async fn delete_all_by_user_id_in(
        &self,
        user_ids: Vec<String>,
    ) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.deleted_user_detail_user_ids.push(user_ids);
        Ok(())
    }
}

#[async_trait]
impl OrganizationRepository for TestStore {
    async fn find_by_id(&self, id: &str) -> Result<Option<OrganizationEntity>, BrainIdException> {
        Ok(self
            .lock()
            .organizations
            .iter()
            .find(|organization| organization.base.id.as_deref() == Some(id))
            .cloned())
    }

    async fn find_by_identity_source_id(
        &self,
        identity_source_id: &str,
    ) -> Result<Vec<OrganizationEntity>, BrainIdException> {
        Ok(self
            .lock()
            .organizations
            .iter()
            .filter(|organization| {
                organization.identity_source_id.as_deref() == Some(identity_source_id)
            })
            .cloned()
            .collect())
    }

    async fn find_by_identity_source_id_and_external_id(
        &self,
        identity_source_id: &str,
        external_id: &str,
    ) -> Result<Option<OrganizationEntity>, BrainIdException> {
        Ok(self
            .lock()
            .organizations
            .iter()
            .find(|organization| {
                organization.identity_source_id.as_deref() == Some(identity_source_id)
                    && organization.external_id.as_deref() == Some(external_id)
            })
            .cloned())
    }

    async fn find_by_identity_source_id_and_external_id_in(
        &self,
        identity_source_id: &str,
        external_ids: &[String],
    ) -> Result<Vec<OrganizationEntity>, BrainIdException> {
        Ok(self
            .lock()
            .organizations
            .iter()
            .filter(|organization| {
                organization.identity_source_id.as_deref() == Some(identity_source_id)
                    && organization
                        .external_id
                        .as_deref()
                        .is_some_and(|external| external_ids.iter().any(|id| id == external))
            })
            .cloned()
            .collect())
    }

    async fn find_by_identity_source_id_and_id_in(
        &self,
        identity_source_id: &str,
        ids: &[String],
    ) -> Result<Vec<OrganizationEntity>, BrainIdException> {
        Ok(self
            .lock()
            .organizations
            .iter()
            .filter(|organization| {
                organization.identity_source_id.as_deref() == Some(identity_source_id)
                    && organization
                        .base
                        .id
                        .as_deref()
                        .is_some_and(|id| ids.iter().any(|value| value == id))
            })
            .cloned()
            .collect())
    }

    async fn find_by_parent_id(
        &self,
        parent_id: &str,
    ) -> Result<Vec<OrganizationEntity>, BrainIdException> {
        Ok(self
            .lock()
            .organizations
            .iter()
            .filter(|organization| organization.parent_id.as_deref() == Some(parent_id))
            .cloned()
            .collect())
    }

    async fn save(
        &self,
        entity: OrganizationEntity,
    ) -> Result<OrganizationEntity, BrainIdException> {
        let mut state = self.lock();
        if let Some(index) = state
            .organizations
            .iter()
            .position(|existing| existing.base.id == entity.base.id)
        {
            state.organizations[index] = entity.clone();
        } else {
            state.organizations.push(entity.clone());
        }
        Ok(entity)
    }

    async fn batch_save(&self, entities: Vec<OrganizationEntity>) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.org_save_batches.push(entities.clone());
        state.organizations.extend(entities);
        Ok(())
    }

    async fn batch_update(
        &self,
        entities: Vec<OrganizationEntity>,
    ) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.org_update_batches.push(entities.clone());
        for entity in entities {
            if let Some(index) = state
                .organizations
                .iter()
                .position(|existing| existing.base.id == entity.base.id)
            {
                state.organizations[index] = entity;
            } else {
                state.organizations.push(entity);
            }
        }
        Ok(())
    }

    async fn delete_all_by_id(&self, ids: Vec<String>) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.deleted_org_ids.push(ids.clone());
        state.organizations.retain(|organization| {
            !organization
                .base
                .id
                .as_deref()
                .is_some_and(|id| ids.iter().any(|value| value == id))
        });
        Ok(())
    }

    async fn update_is_leaf(&self, id: &str, leaf: bool) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.leaf_updates.push((id.to_string(), leaf));
        if let Some(organization) = state
            .organizations
            .iter_mut()
            .find(|organization| organization.base.id.as_deref() == Some(id))
        {
            organization.leaf = Some(leaf);
        }
        Ok(())
    }
}

#[async_trait]
impl OrganizationMemberRepository for TestStore {
    async fn find_all_by_user_id(
        &self,
        user_id: &str,
    ) -> Result<Vec<OrganizationMemberEntity>, BrainIdException> {
        Ok(self
            .lock()
            .organization_members
            .iter()
            .filter(|member| member.user_id.as_deref() == Some(user_id))
            .cloned()
            .collect())
    }

    async fn batch_save(
        &self,
        entities: Vec<OrganizationMemberEntity>,
    ) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.membership_save_batches.push(entities.clone());
        state.organization_members.extend(entities);
        Ok(())
    }

    async fn delete_all_by_user_id_in(
        &self,
        user_ids: Vec<String>,
    ) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.deleted_org_member_user_ids.push(user_ids.clone());
        state.organization_members.retain(|member| {
            !member
                .user_id
                .as_deref()
                .is_some_and(|id| user_ids.iter().any(|value| value == id))
        });
        Ok(())
    }

    async fn delete_all_by_org_id_in(&self, org_ids: Vec<String>) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state.deleted_org_member_org_ids.push(org_ids.clone());
        state.organization_members.retain(|member| {
            !member
                .org_id
                .as_deref()
                .is_some_and(|id| org_ids.iter().any(|value| value == id))
        });
        Ok(())
    }

    async fn delete_by_org_id_and_user_id(
        &self,
        org_id: &str,
        user_id: &str,
    ) -> Result<(), BrainIdException> {
        let mut state = self.lock();
        state
            .deleted_membership_pairs
            .push((org_id.to_string(), user_id.to_string()));
        state.organization_members.retain(|member| {
            !(member.org_id.as_deref() == Some(org_id)
                && member.user_id.as_deref() == Some(user_id))
        });
        Ok(())
    }
}

#[async_trait]
impl UserGroupMemberRepository for TestStore {
    async fn delete_all_by_user_id_in(
        &self,
        user_ids: Vec<String>,
    ) -> Result<(), BrainIdException> {
        self.lock().deleted_group_member_user_ids.push(user_ids);
        Ok(())
    }
}

#[async_trait]
impl AppAccessPolicyRepository for TestStore {
    async fn delete_all_by_subject_id_in_and_subject_type(
        &self,
        subject_ids: Vec<String>,
        subject_type: AppPolicySubjectType,
    ) -> Result<(), BrainIdException> {
        self.lock()
            .access_policy_deletions
            .push((subject_ids, subject_type));
        Ok(())
    }
}

pub(crate) struct RecordingPasswordEncoder {
    pub passwords: Mutex<Vec<String>>,
}

impl RecordingPasswordEncoder {
    pub fn new() -> Self {
        Self {
            passwords: Mutex::new(Vec::new()),
        }
    }
}

impl PasswordEncoder for RecordingPasswordEncoder {
    fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
        self.passwords
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push(raw_password.to_string());
        Ok(format!("encoded:{raw_password}"))
    }
}

pub(crate) struct FixedPasswordGenerator(pub String);

impl PasswordGenerator for FixedPasswordGenerator {
    fn generate_password(&self) -> String {
        self.0.clone()
    }
}

#[derive(Default)]
pub(crate) struct RecordingMailPublisher {
    pub messages: Mutex<Vec<(MailType, String, MessageParameters)>>,
}

impl MailPublisher for RecordingMailPublisher {
    fn publish(
        &self,
        mail_type: MailType,
        receiver: &str,
        parameters: MessageParameters,
    ) -> Result<(), CoreError> {
        self.messages
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push((mail_type, receiver.to_string(), parameters));
        Ok(())
    }

    fn publish_verify_code(
        &self,
        receiver: &str,
        mail_type: MailType,
        verify_code: &str,
    ) -> Result<(), CoreError> {
        let mut parameters = MessageParameters::new();
        parameters.insert("verify_code".to_string(), verify_code.to_string());
        self.publish(mail_type, receiver, parameters)
    }
}

#[derive(Default)]
pub(crate) struct RecordingStorage {
    pub uploads: Mutex<Vec<(String, Vec<u8>)>>,
}

#[async_trait]
impl Storage for RecordingStorage {
    async fn upload(&self, file_name: &str, content: &[u8]) -> Result<String, BrainIdException> {
        self.uploads
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push((file_name.to_string(), content.to_vec()));
        Ok(format!("stored/{file_name}"))
    }
}

pub(crate) struct FixedAvatarFetcher {
    pub download: DownloadedAvatar,
}

#[async_trait]
impl AvatarFetcher for FixedAvatarFetcher {
    async fn fetch(&self, _url: &str) -> Result<DownloadedAvatar, BrainIdException> {
        Ok(self.download.clone())
    }
}

pub(crate) struct FailingAvatarFetcher;

#[async_trait]
impl AvatarFetcher for FailingAvatarFetcher {
    async fn fetch(&self, _url: &str) -> Result<DownloadedAvatar, BrainIdException> {
        Err(BrainIdException::new("avatar download failed"))
    }
}

#[derive(Default)]
pub(crate) struct RecordingSessionTerminator {
    pub usernames: Mutex<Vec<String>>,
}

#[async_trait]
impl UserSessionTerminator for RecordingSessionTerminator {
    async fn terminate_user_sessions(&self, username: &str) -> Result<(), BrainIdException> {
        self.usernames
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push(username.to_string());
        Ok(())
    }
}

pub(crate) struct RecordingTransactionManager {
    pub calls: Arc<Mutex<Vec<String>>>,
}

impl RecordingTransactionManager {
    pub fn new() -> Self {
        Self {
            calls: Arc::new(Mutex::new(Vec::new())),
        }
    }

    pub fn calls(&self) -> Vec<String> {
        self.calls
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .clone()
    }
}

struct RecordingTransaction {
    calls: Arc<Mutex<Vec<String>>>,
}

#[async_trait]
impl Transaction for RecordingTransaction {
    async fn commit(&mut self) -> Result<(), BrainIdException> {
        self.calls
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push("commit".to_string());
        Ok(())
    }

    async fn rollback(&mut self) -> Result<(), BrainIdException> {
        self.calls
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push("rollback".to_string());
        Ok(())
    }
}

#[async_trait]
impl TransactionManager for RecordingTransactionManager {
    async fn begin(&self) -> Result<Box<dyn Transaction>, BrainIdException> {
        Ok(Box::new(RecordingTransaction {
            calls: self.calls.clone(),
        }))
    }
}

pub(crate) struct RecordingIdentitySource {
    pub id: String,
    pub name: String,
    pub sync_calls: Mutex<Vec<TriggerType>>,
    pub event_calls: Mutex<Vec<(EventRequest, String)>>,
    pub event_result: Value,
    pub fail_sync: bool,
}

impl RecordingIdentitySource {
    pub fn new(id: &str, name: &str) -> Self {
        Self {
            id: id.to_string(),
            name: name.to_string(),
            sync_calls: Mutex::new(Vec::new()),
            event_calls: Mutex::new(Vec::new()),
            event_result: Value::Object(Default::default()),
            fail_sync: false,
        }
    }

    pub fn sync_calls(&self) -> Vec<TriggerType> {
        self.sync_calls
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .clone()
    }

    pub fn event_calls(&self) -> Vec<(EventRequest, String)> {
        self.event_calls
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .clone()
    }
}

#[async_trait]
impl IdentitySourceHandle for RecordingIdentitySource {
    fn id(&self) -> &str {
        &self.id
    }

    fn name(&self) -> &str {
        &self.name
    }

    async fn sync(&self, trigger_type: TriggerType) -> Result<(), BrainIdException> {
        self.sync_calls
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push(trigger_type);
        if self.fail_sync {
            return Err(BrainIdException::new("sync failed"));
        }
        Ok(())
    }

    async fn event(&self, request: &EventRequest, body: &str) -> Result<Value, BrainIdException> {
        self.event_calls
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push((request.clone(), body.to_string()));
        Ok(self.event_result.clone())
    }
}

pub(crate) struct RecordingLock {
    pub available: bool,
    pub requests: Mutex<Vec<(String, Duration)>>,
    pub releases: Arc<Mutex<usize>>,
}

impl RecordingLock {
    pub fn new(available: bool) -> Self {
        Self {
            available,
            requests: Mutex::new(Vec::new()),
            releases: Arc::new(Mutex::new(0)),
        }
    }

    pub fn requests(&self) -> Vec<(String, Duration)> {
        self.requests
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .clone()
    }

    pub fn release_count(&self) -> usize {
        *self
            .releases
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
    }
}

struct RecordingLease {
    releases: Arc<Mutex<usize>>,
}

#[async_trait]
impl LockLease for RecordingLease {
    async fn release(&self) -> Result<(), BrainIdException> {
        *self
            .releases
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner()) += 1;
        Ok(())
    }

    async fn wait_until_lost(&self) {
        std::future::pending::<()>().await
    }
}

#[async_trait]
impl SyncLock for RecordingLock {
    async fn try_lock_with_renewal(
        &self,
        key: &str,
        lease: Duration,
    ) -> Result<Option<Box<dyn LockLease>>, BrainIdException> {
        self.requests
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push((key.to_string(), lease));
        if self.available {
            Ok(Some(Box::new(RecordingLease {
                releases: self.releases.clone(),
            })))
        } else {
            Ok(None)
        }
    }
}

type ScheduledTask = (Arc<dyn SyncTask>, String);

#[derive(Default)]
pub(crate) struct RecordingScheduler {
    pub calls: Mutex<Vec<String>>,
    pub tasks: Mutex<BTreeMap<String, ScheduledTask>>,
}

impl RecordingScheduler {
    pub fn calls(&self) -> Vec<String> {
        self.calls
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .clone()
    }

    pub fn task_ids(&self) -> Vec<String> {
        self.tasks
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .keys()
            .cloned()
            .collect()
    }

    pub fn cron_for(&self, task_id: &str) -> Option<String> {
        self.tasks
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .get(task_id)
            .map(|(_, cron)| cron.clone())
    }
}

#[async_trait]
impl SyncTaskScheduler for RecordingScheduler {
    async fn add_cron_task(
        &self,
        task_id: &str,
        task: Arc<dyn SyncTask>,
        cron_expression: &str,
    ) -> Result<(), BrainIdException> {
        self.calls
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push(format!("add:{task_id}:{cron_expression}"));
        self.tasks
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .insert(task_id.to_string(), (task, cron_expression.to_string()));
        Ok(())
    }

    async fn remove_cron_task(&self, task_id: &str) -> Result<(), BrainIdException> {
        self.calls
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push(format!("remove:{task_id}"));
        self.tasks
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .remove(task_id);
        Ok(())
    }
}

pub(crate) struct StubIdentitySourceFactory {
    pub created: Mutex<Vec<String>>,
}

impl StubIdentitySourceFactory {
    pub fn new() -> Self {
        Self {
            created: Mutex::new(Vec::new()),
        }
    }
}

#[async_trait]
impl IdentitySourceFactory for StubIdentitySourceFactory {
    async fn create(
        &self,
        entity: &IdentitySourceEntity,
    ) -> Result<Arc<dyn IdentitySourceHandle>, BrainIdException> {
        let id = entity.base.id.clone().unwrap_or_default();
        self.created
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .push(id.clone());
        let mut source =
            RecordingIdentitySource::new(&id, entity.name.as_deref().unwrap_or_default());
        if entity.provider.is_none() {
            return Err(BrainIdException::new("provider is required"));
        }
        source.event_result = serde_json::json!({"received": id});
        Ok(Arc::new(source))
    }
}

pub(crate) fn test_source(id: &str, provider: IdentitySourceProvider) -> IdentitySourceEntity {
    IdentitySourceEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: Some(id.to_string()),
            ..Default::default()
        },
        name: Some("Source".to_string()),
        provider: Some(provider),
        basic_config: Some("{\"appKey\":\"key\"}".to_string()),
        strategy_config: Some(StrategyConfig {
            organization: Some(Organization {
                target_id: Some("target-id".to_string()),
            }),
            user: Some(StrategyUser {
                default_password: Some("welcome".to_string()),
                enabled: Some(true),
                email_notify: Some(false),
            }),
        }),
        enabled: Some(true),
        configured: Some(true),
        ..Default::default()
    }
}

pub(crate) fn organization(
    id: &str,
    external_id: &str,
    name: &str,
    leaf: bool,
) -> OrganizationEntity {
    OrganizationEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: Some(id.to_string()),
            ..Default::default()
        },
        name: Some(name.to_string()),
        external_id: Some(external_id.to_string()),
        path: Some(format!("/root/{id}")),
        display_path: Some(format!("/{external_id}")),
        leaf: Some(leaf),
        ..Default::default()
    }
}

pub(crate) fn user_entity(id: &str, external_id: &str, username: &str) -> UserEntity {
    UserEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: Some(id.to_string()),
            ..Default::default()
        },
        external_id: Some(external_id.to_string()),
        username: Some(username.to_string()),
        ..Default::default()
    }
}

pub(crate) fn third_party_user(id: &str) -> User {
    User {
        user_id: id.to_string(),
        active: Some(true),
        user_detail: Some(
            brainid_identity_source_all::brainid_identity_source_core::domain::UserDetail {
                name: Some("Name".to_string()),
                nick_name: Some("Nick".to_string()),
            },
        ),
        ..Default::default()
    }
}
pub(crate) struct TestServices {
    pub store: Arc<TestStore>,
    pub encoder: Arc<RecordingPasswordEncoder>,
    pub generator: Arc<FixedPasswordGenerator>,
    pub mail: Arc<RecordingMailPublisher>,
    pub storage: Arc<RecordingStorage>,
    pub transactions: Arc<RecordingTransactionManager>,
    pub sessions: Arc<RecordingSessionTerminator>,
    pub avatar: Arc<dyn AvatarFetcher>,
}

impl TestServices {
    pub fn new(store: Arc<TestStore>) -> Self {
        Self {
            store,
            encoder: Arc::new(RecordingPasswordEncoder::new()),
            generator: Arc::new(FixedPasswordGenerator("generated-password".to_string())),
            mail: Arc::new(RecordingMailPublisher::default()),
            storage: Arc::new(RecordingStorage::default()),
            transactions: Arc::new(RecordingTransactionManager::new()),
            sessions: Arc::new(RecordingSessionTerminator::default()),
            avatar: Arc::new(FixedAvatarFetcher {
                download: DownloadedAvatar {
                    content_type: "image/png".to_string(),
                    content: b"avatar".to_vec(),
                },
            }),
        }
    }

    pub fn with_avatar(mut self, avatar: Arc<dyn AvatarFetcher>) -> Self {
        self.avatar = avatar;
        self
    }

    pub fn base(&self) -> IdentitySourcePostProcessorBase {
        let terminator: Arc<dyn UserSessionTerminator> = self.sessions.clone();
        IdentitySourcePostProcessorBase::new(ProcessorDependencies {
            mail_publisher: self.mail.clone(),
            password_encoder: self.encoder.clone(),
            password_generator: self.generator.clone(),
            transaction_manager: self.transactions.clone(),
            identity_source_repository: self.store.clone(),
            sync_history_repository: self.store.clone(),
            sync_record_repository: self.store.clone(),
            storage: self.storage.clone(),
            avatar_fetcher: self.avatar.clone(),
            session_terminators: vec![terminator],
        })
    }

    pub fn user_processor(&self) -> DefaultIdentitySourceUserPostProcessor {
        DefaultIdentitySourceUserPostProcessor::new(
            self.base(),
            self.store.clone(),
            self.store.clone(),
            self.store.clone(),
            self.store.clone(),
            self.store.clone(),
        )
    }

    pub fn dept_processor(&self) -> DefaultIdentitySourceDeptPostProcessor {
        DefaultIdentitySourceDeptPostProcessor::new(
            self.base(),
            self.store.clone(),
            self.store.clone(),
            self.store.clone(),
        )
    }

    pub fn event_processor(&self) -> DefaultIdentitySourceEventPostProcessor {
        let repositories = EventProcessorRepositories {
            user_repository: self.store.clone(),
            organization_repository: self.store.clone(),
            organization_member_repository: self.store.clone(),
            app_access_policy_repository: self.store.clone(),
            event_record_repository: self.store.clone(),
            user_detail_repository: self.store.clone(),
            user_group_member_repository: self.store.clone(),
        };
        DefaultIdentitySourceEventPostProcessor::new(self.base(), repositories)
    }
}
pub(crate) struct NoopUserPostProcessor;

#[async_trait]
impl IdentitySourceSyncUserPostProcessor for NoopUserPostProcessor {
    async fn process(
        &self,
        _batch: &str,
        _identity_source_id: &str,
        _user_list: &[User],
        _start_time: DateTime<Utc>,
        _trigger_type: TriggerType,
    ) -> Result<(), BrainIdException> {
        Ok(())
    }
}

pub(crate) struct NoopDeptPostProcessor;

#[async_trait]
impl IdentitySourceSyncDeptPostProcessor for NoopDeptPostProcessor {
    async fn process(
        &self,
        _batch: &str,
        _identity_source_id: &str,
        _dept_list: &[Dept],
        _start_time: DateTime<Utc>,
        _trigger_type: TriggerType,
    ) -> Result<(), BrainIdException> {
        Ok(())
    }
}

pub(crate) struct NoopEventPostProcessor;

#[async_trait]
impl IdentitySourceEventPostProcessor for NoopEventPostProcessor {
    async fn process(
        &self,
        _data: &IdentitySourceEventProcessData,
    ) -> Result<(), BrainIdException> {
        Ok(())
    }
}
