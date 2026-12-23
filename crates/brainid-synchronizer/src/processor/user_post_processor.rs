use std::collections::{BTreeMap, BTreeSet};
use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::entity::account::{OrganizationEntity, OrganizationMemberEntity, UserEntity};
use brainid_communal::entity::identitysource::{
    IdentitySourceEntity, IdentitySourceSyncHistoryEntity, IdentitySourceSyncRecordEntity,
};
use brainid_communal::enums::SyncStatus;
use brainid_communal::enums::TriggerType;
use brainid_communal::enums::identitysource::{IdentitySourceActionType, IdentitySourceObjectType};
use brainid_identity_source_all::brainid_identity_source_core::domain::User;
use brainid_identity_source_all::brainid_identity_source_core::processor::IdentitySourceSyncUserPostProcessor;
use brainid_support::constant::SYSTEM_DEFAULT_USER_NAME;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use chrono::{DateTime, Utc};
use uuid::Uuid;

use crate::processor::abstract_post_processor::{AbstractIdentitySourcePostProcessor, is_blank};
use crate::repository::{
    OrganizationMemberRepository, OrganizationRepository, UserDetailRepository,
    UserGroupMemberRepository, UserRepository,
};

#[derive(Debug, Clone)]
pub struct SkipUser {
    pub user: UserEntity,
    pub action_type: IdentitySourceActionType,
    pub status: SyncStatus,
    pub reason: String,
}

#[derive(Debug, Clone, Default)]
struct ProcessDataResult {
    create_users: BTreeMap<String, UserEntity>,
    update_users: BTreeMap<String, UserEntity>,
    skip_users: Vec<SkipUser>,
    delete_users: Vec<UserEntity>,
    create_organization_members: Vec<OrganizationMemberEntity>,
    delete_organization_members: BTreeMap<String, BTreeSet<String>>,
}

#[derive(Debug, Clone)]
struct ThirdPartyUserState {
    user: User,
    organizations: Vec<OrganizationEntity>,
}

#[derive(Debug, Clone)]
struct CurrentUserState {
    user: UserEntity,
    organizations: Vec<OrganizationEntity>,
}

struct InitDataResult {
    third_party_users: Vec<ThirdPartyUserState>,
    current_users: Vec<CurrentUserState>,
}

struct ProcessOutcome {
    process_data: ProcessDataResult,
    email_notify: bool,
}

pub struct DefaultIdentitySourceUserPostProcessor {
    base: AbstractIdentitySourcePostProcessor,
    user_repository: Arc<dyn UserRepository>,
    user_detail_repository: Arc<dyn UserDetailRepository>,
    organization_repository: Arc<dyn OrganizationRepository>,
    organization_member_repository: Arc<dyn OrganizationMemberRepository>,
    user_group_member_repository: Arc<dyn UserGroupMemberRepository>,
}

impl DefaultIdentitySourceUserPostProcessor {
    pub fn new(
        base: AbstractIdentitySourcePostProcessor,
        user_repository: Arc<dyn UserRepository>,
        user_detail_repository: Arc<dyn UserDetailRepository>,
        organization_repository: Arc<dyn OrganizationRepository>,
        organization_member_repository: Arc<dyn OrganizationMemberRepository>,
        user_group_member_repository: Arc<dyn UserGroupMemberRepository>,
    ) -> Self {
        Self {
            base,
            user_repository,
            user_detail_repository,
            organization_repository,
            organization_member_repository,
            user_group_member_repository,
        }
    }

    async fn process_flow(
        &self,
        batch: &str,
        identity_source_id: &str,
        third_party_user_list: &[User],
        start_time: DateTime<Utc>,
        trigger_type: TriggerType,
    ) -> Result<(), BrainIdException> {
        let mut history = build_history(batch, identity_source_id, start_time, trigger_type);
        history = self.base.sync_history_repository.save(history).await?;
        let mut transaction = self.base.transaction_manager.begin().await?;
        let mut process_data: Option<ProcessDataResult> = None;
        let outcome = self
            .apply_changes(
                identity_source_id,
                third_party_user_list,
                &history,
                &mut process_data,
            )
            .await;
        match outcome {
            Ok(outcome) => match transaction.commit().await {
                Ok(()) => {
                    if let Err(error) = self.post_commit(&outcome).await {
                        self.log_failure(&error);
                        self.save_failure(&history, Some(&outcome.process_data))
                            .await?;
                    }
                    Ok(())
                }
                Err(error) => {
                    self.log_failure(&error);
                    if let Err(rollback_error) = transaction.rollback().await {
                        self.log_failure(&rollback_error);
                    }
                    self.save_failure(&history, process_data.as_ref()).await?;
                    Ok(())
                }
            },
            Err(error) => {
                self.log_failure(&error);
                if let Err(rollback_error) = transaction.rollback().await {
                    self.log_failure(&rollback_error);
                }
                self.save_failure(&history, process_data.as_ref()).await?;
                Ok(())
            }
        }
    }

    fn log_failure(&self, error: &BrainIdException) {
        tracing::error!(
            error = %error,
            "{}",
            Messages::get0("log.synchronizer.user.process_failed")
        );
    }

    async fn save_failure(
        &self,
        history: &IdentitySourceSyncHistoryEntity,
        process_data: Option<&ProcessDataResult>,
    ) -> Result<(), BrainIdException> {
        let failed = updated_history(history, process_data, SyncStatus::Fail);
        self.base.sync_history_repository.save(failed).await?;
        Ok(())
    }

    async fn apply_changes(
        &self,
        identity_source_id: &str,
        third_party_user_list: &[User],
        history: &IdentitySourceSyncHistoryEntity,
        process_data_out: &mut Option<ProcessDataResult>,
    ) -> Result<ProcessOutcome, BrainIdException> {
        let identity_source = self.base.get_identity_source(identity_source_id).await?;
        let init_data = self
            .init_data(&identity_source, third_party_user_list)
            .await?;
        let mut process_data = self.process_data(&identity_source, init_data).await?;
        process_data_out.replace(process_data.clone());
        self.validate_data(&mut process_data).await?;
        process_data_out.replace(process_data.clone());
        if !process_data.create_users.is_empty() {
            self.user_repository
                .batch_save(process_data.create_users.values().cloned().collect())
                .await?;
        }
        if !process_data.update_users.is_empty() {
            self.user_repository
                .batch_update(process_data.update_users.values().cloned().collect())
                .await?;
        }
        if !process_data.create_organization_members.is_empty() {
            self.organization_member_repository
                .batch_save(process_data.create_organization_members.clone())
                .await?;
        }
        if !process_data.delete_users.is_empty() {
            let delete_user_ids: Vec<String> = process_data
                .delete_users
                .iter()
                .filter_map(|user| user.base.id.clone())
                .collect();
            self.user_repository
                .delete_all_by_id(delete_user_ids.clone())
                .await?;
            self.user_detail_repository
                .delete_all_by_user_id_in(delete_user_ids.clone())
                .await?;
            self.organization_member_repository
                .delete_all_by_user_id_in(delete_user_ids.clone())
                .await?;
            self.user_group_member_repository
                .delete_all_by_user_id_in(delete_user_ids)
                .await?;
        }
        for (user_id, org_ids) in &process_data.delete_organization_members {
            for org_id in org_ids {
                self.organization_member_repository
                    .delete_by_org_id_and_user_id(org_id, user_id)
                    .await?;
            }
        }
        let success = updated_history(history, Some(&process_data), SyncStatus::Success);
        self.base.sync_history_repository.save(success).await?;
        let history_id = history.base.id.as_deref().unwrap_or_default();
        self.save_sync_history_record(history_id, &process_data)
            .await?;
        let email_notify = identity_source
            .strategy_config
            .as_ref()
            .and_then(|config| config.user.as_ref())
            .and_then(|user| user.email_notify)
            .unwrap_or(false);
        Ok(ProcessOutcome {
            process_data,
            email_notify,
        })
    }

    async fn post_commit(&self, outcome: &ProcessOutcome) -> Result<(), BrainIdException> {
        for user in &outcome.process_data.delete_users {
            self.base
                .terminate_sessions(user.username.as_deref())
                .await?;
        }
        if !outcome.process_data.create_users.is_empty() && outcome.email_notify {
            let users: Vec<UserEntity> = outcome
                .process_data
                .create_users
                .values()
                .cloned()
                .collect();
            self.base.publish_message(&users).await;
        }
        Ok(())
    }

    async fn init_data(
        &self,
        identity_source: &IdentitySourceEntity,
        third_party_user_list: &[User],
    ) -> Result<InitDataResult, BrainIdException> {
        let strategy_config = identity_source.strategy_config.clone().unwrap_or_default();
        let target_id = strategy_config
            .organization
            .as_ref()
            .and_then(|organization| organization.target_id.clone());
        let identity_source_id = identity_source.base.id.as_deref().unwrap_or_default();
        let mut third_party_organizations: Vec<ThirdPartyUserState> = Vec::new();
        let mut current_user_organizations: Vec<CurrentUserState> = Vec::new();
        let mut identity_source_org_list = self
            .organization_repository
            .find_by_identity_source_id(identity_source_id)
            .await?;
        if let Some(target_id) = target_id.as_deref()
            && let Some(root) = self.organization_repository.find_by_id(target_id).await?
            && !identity_source_org_list
                .iter()
                .any(|organization| organization.base.id.as_deref() == Some(target_id))
        {
            identity_source_org_list.push(root);
        }
        let root_external_id = self.base.root_external_id(identity_source)?;
        for third_party_user in third_party_user_list {
            let dept_id_list = &third_party_user.dept_id_list;
            let mut list: Vec<OrganizationEntity> = Vec::new();
            for dept in &identity_source_org_list {
                let root_match = target_id.as_deref().is_some_and(|target| {
                    dept.base.id.as_deref() == Some(target)
                        && dept_id_list.iter().any(|id| id == root_external_id)
                });
                let external_match = dept
                    .external_id
                    .as_deref()
                    .is_some_and(|external| dept_id_list.iter().any(|id| id == external));
                if (root_match || external_match) && !list.contains(dept) {
                    list.push(dept.clone());
                }
            }
            if let Some(existing) = third_party_organizations
                .iter_mut()
                .find(|state| state.user == *third_party_user)
            {
                existing.organizations = list;
            } else {
                third_party_organizations.push(ThirdPartyUserState {
                    user: third_party_user.clone(),
                    organizations: list,
                });
            }
        }
        let users = self
            .user_repository
            .find_all_by_identity_source_id(identity_source_id)
            .await?;
        let mut identity_source_org_map: BTreeMap<String, OrganizationEntity> = BTreeMap::new();
        for organization in &identity_source_org_list {
            if let Some(id) = &organization.base.id {
                identity_source_org_map.insert(id.clone(), organization.clone());
            }
        }
        for user in users {
            let memberships = self
                .organization_member_repository
                .find_all_by_user_id(user.base.id.as_deref().unwrap_or_default())
                .await?;
            let org_id_list: Vec<String> = memberships
                .iter()
                .filter_map(|member| member.org_id.clone())
                .collect();
            let mut organizations: Vec<OrganizationEntity> = Vec::new();
            for org_id in org_id_list {
                let Some(organization) = identity_source_org_map.get(&org_id) else {
                    continue;
                };
                if !organizations.contains(organization) {
                    organizations.push(organization.clone());
                }
            }
            upsert_current_user(
                &mut current_user_organizations,
                CurrentUserState {
                    user: user.clone(),
                    organizations,
                },
            );
        }
        let users_without_org = self
            .user_repository
            .find_all_by_org_id_not_exist_and_identity_source_id(identity_source_id)
            .await?;
        for user in users_without_org {
            upsert_current_user(
                &mut current_user_organizations,
                CurrentUserState {
                    user,
                    organizations: Vec::new(),
                },
            );
        }
        Ok(InitDataResult {
            third_party_users: third_party_organizations,
            current_users: current_user_organizations,
        })
    }

    async fn process_data(
        &self,
        identity_source: &IdentitySourceEntity,
        init_data: InitDataResult,
    ) -> Result<ProcessDataResult, BrainIdException> {
        let InitDataResult {
            third_party_users,
            mut current_users,
        } = init_data;
        let mut result = ProcessDataResult::default();
        let identity_source_id = identity_source.base.id.as_deref().unwrap_or_default();
        let third_party_ids: Vec<&str> = third_party_users
            .iter()
            .map(|state| state.user.user_id.as_str())
            .collect();
        let current_external_ids: Vec<String> = current_users
            .iter()
            .filter_map(|state| state.user.external_id.clone())
            .collect();
        for current_state in current_users.iter_mut() {
            let Some(external_id) = current_state.user.external_id.clone() else {
                continue;
            };
            if !third_party_ids.contains(&external_id.as_str()) {
                continue;
            }
            for third_party_state in &third_party_users {
                if third_party_state.user.user_id != external_id {
                    continue;
                }
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.user.processing",
                        std::slice::from_ref(&third_party_state.user.user_id)
                    )
                );
                if !self.base.equals_user(
                    &third_party_state.user,
                    &current_state.user,
                    identity_source_id,
                ) {
                    self.base
                        .set_update_user(
                            &third_party_state.user,
                            &mut current_state.user,
                            identity_source,
                        )
                        .await;
                    let user_json = serde_json::to_string(&current_state.user)
                        .map_err(|error| BrainIdException::new(error.to_string()))?;
                    tracing::info!(
                        "{}",
                        Messages::get(
                            "log.synchronizer.user.update_detected",
                            &[
                                third_party_state.user.user_id.clone(),
                                current_state
                                    .user
                                    .username
                                    .clone()
                                    .unwrap_or_else(|| "null".to_string()),
                                current_state
                                    .user
                                    .base
                                    .id
                                    .clone()
                                    .unwrap_or_else(|| "null".to_string()),
                                user_json,
                            ]
                        )
                    );
                    let key = current_state.user.username.clone().unwrap_or_default();
                    result
                        .update_users
                        .entry(key)
                        .or_insert_with(|| current_state.user.clone());
                } else {
                    result.skip_users.push(SkipUser {
                        user: current_state.user.clone(),
                        action_type: IdentitySourceActionType::Update,
                        status: SyncStatus::Skip,
                        reason: Messages::get0("error.synchronizer.record.user_consistent"),
                    });
                    tracing::info!(
                        "{}",
                        Messages::get(
                            "log.synchronizer.user.unchanged",
                            &[
                                third_party_state.user.user_id.clone(),
                                current_state
                                    .user
                                    .username
                                    .clone()
                                    .unwrap_or_else(|| "null".to_string()),
                                current_state
                                    .user
                                    .base
                                    .id
                                    .clone()
                                    .unwrap_or_else(|| "null".to_string()),
                            ]
                        )
                    );
                }
                for organization in &third_party_state.organizations {
                    if !current_state.organizations.contains(organization) {
                        self.base.create_organization_member(
                            &mut result.create_organization_members,
                            &current_state.user,
                            organization,
                        );
                        log_membership(
                            "log.synchronizer.user.membership_creating",
                            &third_party_state.user.user_id,
                            &current_state.user,
                            organization,
                        );
                    }
                }
                let current_organizations = current_state.organizations.clone();
                for organization in &current_organizations {
                    if !third_party_state.organizations.contains(organization) {
                        log_membership(
                            "log.synchronizer.user.membership_removing",
                            &third_party_state.user.user_id,
                            &current_state.user,
                            organization,
                        );
                        if let Some(org_id) = &organization.base.id {
                            let user_key = current_state.user.base.id.clone().unwrap_or_default();
                            result
                                .delete_organization_members
                                .entry(user_key)
                                .or_default()
                                .insert(org_id.clone());
                        }
                    }
                }
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.user.finished",
                        std::slice::from_ref(&third_party_state.user.user_id)
                    )
                );
            }
        }
        for third_party_state in &third_party_users {
            if current_external_ids
                .iter()
                .any(|id| id == &third_party_state.user.user_id)
            {
                continue;
            }
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.user.processing",
                    std::slice::from_ref(&third_party_state.user.user_id)
                )
            );
            let user_entity = self
                .base
                .third_party_user_to_user_entity(&third_party_state.user, identity_source)
                .await?;
            let user_json = serde_json::to_string(&user_entity)
                .map_err(|error| BrainIdException::new(error.to_string()))?;
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.user.creating",
                    &[third_party_state.user.user_id.clone(), user_json]
                )
            );
            let key = user_entity.username.clone().unwrap_or_default();
            result
                .create_users
                .entry(key)
                .or_insert_with(|| user_entity.clone());
            for organization in &third_party_state.organizations {
                self.base.create_organization_member(
                    &mut result.create_organization_members,
                    &user_entity,
                    organization,
                );
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.user.membership_creating_for_new",
                        &[
                            third_party_state.user.user_id.clone(),
                            organization
                                .name
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            organization
                                .base
                                .id
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            user_entity
                                .username
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            user_entity
                                .base
                                .id
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                        ]
                    )
                );
            }
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.user.finished",
                    std::slice::from_ref(&third_party_state.user.user_id)
                )
            );
        }
        for current_state in &current_users {
            let external_id = current_state.user.external_id.as_deref();
            if !external_id.is_some_and(|id| third_party_ids.contains(&id)) {
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.user.missing_upstream",
                        &[
                            current_state
                                .user
                                .username
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            current_state
                                .user
                                .base
                                .id
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                        ]
                    )
                );
                if !result.delete_users.contains(&current_state.user) {
                    result.delete_users.push(current_state.user.clone());
                }
            }
        }
        Ok(result)
    }

    async fn validate_data(
        &self,
        process_data: &mut ProcessDataResult,
    ) -> Result<(), BrainIdException> {
        self.validate_create_user_data(process_data).await?;
        self.validate_update_user_data(process_data).await?;
        Ok(())
    }

    async fn validate_create_user_data(
        &self,
        process_data: &mut ProcessDataResult,
    ) -> Result<(), BrainIdException> {
        if process_data.create_users.is_empty() {
            return Ok(());
        }
        let exist_usernames = self
            .query_usernames(process_data.create_users.values())
            .await?;
        let exist_emails = self
            .query_emails(process_data.create_users.values())
            .await?;
        let exist_phones = self
            .query_phones(process_data.create_users.values())
            .await?;
        for existing in &exist_usernames {
            let keys: Vec<String> = process_data
                .create_users
                .iter()
                .filter(|(_, user)| user.username == existing.username)
                .map(|(key, _)| key.clone())
                .collect();
            for key in keys {
                let Some(create_user) = process_data.create_users.get(&key).cloned() else {
                    continue;
                };
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.user.skip_create_username_exists",
                        &[
                            create_user
                                .external_id
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            existing
                                .username
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                        ]
                    )
                );
                let reason = Messages::get(
                    "error.synchronizer.record.username_exists",
                    &[create_user
                        .username
                        .clone()
                        .unwrap_or_else(|| "null".to_string())],
                );
                process_data.skip_users.push(SkipUser {
                    user: create_user.clone(),
                    action_type: IdentitySourceActionType::Insert,
                    status: SyncStatus::Fail,
                    reason,
                });
                process_data.create_users.remove(&key);
                process_data
                    .create_organization_members
                    .retain(|member| member.user_id != create_user.base.id);
            }
        }
        for existing in &exist_emails {
            let keys: Vec<String> = process_data
                .create_users
                .iter()
                .filter(|(_, user)| {
                    user.email.as_deref().is_some_and(|email| !is_blank(email))
                        && user.email == existing.email
                })
                .map(|(key, _)| key.clone())
                .collect();
            for key in keys {
                let Some(create_user) = process_data.create_users.get(&key).cloned() else {
                    continue;
                };
                let email = create_user.email.clone().unwrap_or_default();
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.user.skip_create_email_exists",
                        &[
                            create_user
                                .external_id
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            existing.email.clone().unwrap_or_default(),
                        ]
                    )
                );
                let reason = Messages::get(
                    "error.synchronizer.record.email_exists",
                    std::slice::from_ref(&email),
                );
                process_data.skip_users.push(SkipUser {
                    user: create_user.clone(),
                    action_type: IdentitySourceActionType::Insert,
                    status: SyncStatus::Fail,
                    reason,
                });
                process_data.create_users.remove(&key);
                process_data
                    .create_organization_members
                    .retain(|member| member.user_id != create_user.base.id);
            }
        }
        for existing in &exist_phones {
            let keys: Vec<String> = process_data
                .create_users
                .iter()
                .filter(|(_, user)| {
                    user.phone.as_deref().is_some_and(|phone| !is_blank(phone))
                        && user.phone == existing.phone
                })
                .map(|(key, _)| key.clone())
                .collect();
            for key in keys {
                let Some(create_user) = process_data.create_users.get(&key).cloned() else {
                    continue;
                };
                let phone = create_user.phone.clone().unwrap_or_default();
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.user.skip_create_phone_exists",
                        &[
                            create_user
                                .external_id
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            existing.phone.clone().unwrap_or_default(),
                        ]
                    )
                );
                let reason = Messages::get(
                    "error.synchronizer.record.phone_exists",
                    std::slice::from_ref(&phone),
                );
                process_data.skip_users.push(SkipUser {
                    user: create_user.clone(),
                    action_type: IdentitySourceActionType::Insert,
                    status: SyncStatus::Fail,
                    reason,
                });
                process_data.create_users.remove(&key);
                process_data
                    .create_organization_members
                    .retain(|member| member.user_id != create_user.base.id);
            }
        }
        Ok(())
    }

    async fn validate_update_user_data(
        &self,
        process_data: &mut ProcessDataResult,
    ) -> Result<(), BrainIdException> {
        if process_data.update_users.is_empty() {
            return Ok(());
        }
        let exist_usernames = self
            .query_usernames(process_data.update_users.values())
            .await?;
        let exist_emails = self
            .query_emails(process_data.update_users.values())
            .await?;
        let exist_phones = self
            .query_phones(process_data.update_users.values())
            .await?;
        for existing in &exist_usernames {
            let keys: Vec<String> = process_data
                .update_users
                .iter()
                .filter(|(_, user)| {
                    user.username == existing.username && user.base.id != existing.base.id
                })
                .map(|(key, _)| key.clone())
                .collect();
            for key in keys {
                let Some(update_user) = process_data.update_users.get(&key).cloned() else {
                    continue;
                };
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.user.skip_update_username_exists",
                        &[
                            update_user
                                .external_id
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            existing
                                .username
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                        ]
                    )
                );
                let reason = Messages::get(
                    "error.synchronizer.record.username_exists",
                    &[update_user
                        .username
                        .clone()
                        .unwrap_or_else(|| "null".to_string())],
                );
                process_data.skip_users.push(SkipUser {
                    user: update_user,
                    action_type: IdentitySourceActionType::Update,
                    status: SyncStatus::Fail,
                    reason,
                });
                process_data.update_users.remove(&key);
            }
        }
        for existing in &exist_emails {
            let keys: Vec<String> = process_data
                .update_users
                .iter()
                .filter(|(_, user)| {
                    user.email.as_deref().is_some_and(|email| !is_blank(email))
                        && user.email == existing.email
                        && user.base.id != existing.base.id
                })
                .map(|(key, _)| key.clone())
                .collect();
            for key in keys {
                let Some(update_user) = process_data.update_users.get(&key).cloned() else {
                    continue;
                };
                let email = update_user.email.clone().unwrap_or_default();
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.user.skip_update_email_exists",
                        &[
                            update_user
                                .external_id
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            existing.email.clone().unwrap_or_default(),
                        ]
                    )
                );
                let reason = Messages::get(
                    "error.synchronizer.record.email_exists",
                    std::slice::from_ref(&email),
                );
                process_data.skip_users.push(SkipUser {
                    user: update_user,
                    action_type: IdentitySourceActionType::Update,
                    status: SyncStatus::Fail,
                    reason,
                });
                process_data.update_users.remove(&key);
            }
        }
        for existing in &exist_phones {
            let keys: Vec<String> = process_data
                .update_users
                .iter()
                .filter(|(_, user)| {
                    user.phone.as_deref().is_some_and(|phone| !is_blank(phone))
                        && user.phone == existing.phone
                        && user.base.id != existing.base.id
                })
                .map(|(key, _)| key.clone())
                .collect();
            for key in keys {
                let Some(update_user) = process_data.update_users.get(&key).cloned() else {
                    continue;
                };
                let phone = update_user.phone.clone().unwrap_or_default();
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.user.skip_update_phone_exists",
                        &[
                            update_user
                                .external_id
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            existing.phone.clone().unwrap_or_default(),
                        ]
                    )
                );
                let reason = Messages::get(
                    "error.synchronizer.record.phone_exists",
                    std::slice::from_ref(&phone),
                );
                process_data.skip_users.push(SkipUser {
                    user: update_user,
                    action_type: IdentitySourceActionType::Update,
                    status: SyncStatus::Fail,
                    reason,
                });
                process_data.update_users.remove(&key);
            }
        }
        Ok(())
    }

    async fn query_usernames<'a>(
        &self,
        users: impl Iterator<Item = &'a UserEntity>,
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        let names: Vec<String> = users.filter_map(|user| user.username.clone()).collect();
        self.user_repository.find_all_by_username_in(&names).await
    }

    async fn query_emails<'a>(
        &self,
        users: impl Iterator<Item = &'a UserEntity>,
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        let emails: Vec<String> = users.filter_map(|user| user.email.clone()).collect();
        self.user_repository.find_all_by_email_in(&emails).await
    }

    async fn query_phones<'a>(
        &self,
        users: impl Iterator<Item = &'a UserEntity>,
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        let phones: Vec<String> = users.filter_map(|user| user.phone.clone()).collect();
        self.user_repository.find_all_by_phone_in(&phones).await
    }

    async fn save_sync_history_record(
        &self,
        history_id: &str,
        process_data: &ProcessDataResult,
    ) -> Result<(), BrainIdException> {
        self.save_simple_records(
            history_id,
            process_data.create_users.values(),
            IdentitySourceActionType::Insert,
            SyncStatus::Success,
        )
        .await?;
        self.save_simple_records(
            history_id,
            process_data.update_users.values(),
            IdentitySourceActionType::Update,
            SyncStatus::Success,
        )
        .await?;
        self.save_simple_records(
            history_id,
            process_data.delete_users.iter(),
            IdentitySourceActionType::Delete,
            SyncStatus::Success,
        )
        .await?;
        let skip_records: Vec<IdentitySourceSyncRecordEntity> = process_data
            .skip_users
            .iter()
            .map(|skip| {
                build_record(
                    history_id,
                    &skip.user,
                    skip.action_type,
                    skip.status,
                    Some(skip.reason.clone()),
                )
            })
            .collect();
        self.base
            .sync_record_repository
            .batch_save(skip_records)
            .await?;
        Ok(())
    }

    async fn save_simple_records<'a>(
        &self,
        history_id: &str,
        users: impl Iterator<Item = &'a UserEntity>,
        action_type: IdentitySourceActionType,
        status: SyncStatus,
    ) -> Result<(), BrainIdException> {
        let records: Vec<IdentitySourceSyncRecordEntity> = users
            .map(|user| build_record(history_id, user, action_type, status, None))
            .collect();
        self.base.sync_record_repository.batch_save(records).await?;
        Ok(())
    }
}

#[async_trait]
impl IdentitySourceSyncUserPostProcessor for DefaultIdentitySourceUserPostProcessor {
    async fn process(
        &self,
        batch: &str,
        identity_source_id: &str,
        user_list: &[User],
        start_time: DateTime<Utc>,
        trigger_type: TriggerType,
    ) -> Result<(), BrainIdException> {
        self.process_flow(
            batch,
            identity_source_id,
            user_list,
            start_time,
            trigger_type,
        )
        .await
    }
}

fn build_history(
    batch: &str,
    identity_source_id: &str,
    start_time: DateTime<Utc>,
    trigger_type: TriggerType,
) -> IdentitySourceSyncHistoryEntity {
    IdentitySourceSyncHistoryEntity {
        base: BaseEntity {
            id: Some(Uuid::new_v4().to_string()),
            ..Default::default()
        },
        batch: Some(batch.to_string()),
        identity_source_id: Some(identity_source_id.to_string()),
        start_time: Some(start_time.with_timezone(&chrono::Local).naive_local()),
        object_type: Some(IdentitySourceObjectType::User),
        trigger_type: Some(trigger_type),
        status: Some(SyncStatus::Pending),
        ..Default::default()
    }
}

fn updated_history(
    history: &IdentitySourceSyncHistoryEntity,
    process_data: Option<&ProcessDataResult>,
    status: SyncStatus,
) -> IdentitySourceSyncHistoryEntity {
    let mut updated = history.clone();
    if let Some(data) = process_data {
        updated.skipped_count = Some(data.skip_users.len() as i32);
        updated.deleted_count = Some(data.delete_users.len() as i32);
        updated.updated_count = Some(data.update_users.len() as i32);
        updated.created_count = Some(data.create_users.len() as i32);
    }
    updated.end_time = Some(chrono::Local::now().naive_local());
    updated.status = Some(status);
    updated
}

fn build_record(
    history_id: &str,
    user: &UserEntity,
    action_type: IdentitySourceActionType,
    status: SyncStatus,
    desc: Option<String>,
) -> IdentitySourceSyncRecordEntity {
    IdentitySourceSyncRecordEntity {
        base: BaseEntity {
            id: Some(Uuid::new_v4().to_string()),
            create_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
            create_time: Some(chrono::Local::now().naive_local()),
            update_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
            update_time: Some(chrono::Local::now().naive_local()),
            ..Default::default()
        },
        sync_history_id: Some(history_id.to_string()),
        action_type: Some(action_type),
        object_id: user.base.id.clone(),
        object_name: user.full_name.clone(),
        object_type: Some(IdentitySourceObjectType::User),
        status: Some(status),
        desc,
    }
}

fn upsert_current_user(states: &mut Vec<CurrentUserState>, state: CurrentUserState) {
    if let Some(existing) = states
        .iter_mut()
        .find(|existing| existing.user == state.user)
    {
        existing.organizations = state.organizations;
    } else {
        states.push(state);
    }
}

fn log_membership(
    key: &str,
    third_party_user_id: &str,
    user: &UserEntity,
    organization: &OrganizationEntity,
) {
    tracing::info!(
        "{}",
        Messages::get(
            key,
            &[
                third_party_user_id.to_string(),
                user.username.clone().unwrap_or_else(|| "null".to_string()),
                user.base.id.clone().unwrap_or_else(|| "null".to_string()),
                organization
                    .name
                    .clone()
                    .unwrap_or_else(|| "null".to_string()),
                organization
                    .base
                    .id
                    .clone()
                    .unwrap_or_else(|| "null".to_string()),
                user.username.clone().unwrap_or_else(|| "null".to_string()),
                user.base.id.clone().unwrap_or_else(|| "null".to_string()),
            ]
        )
    );
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_communal::enums::UserStatus;
    use brainid_communal::enums::identitysource::IdentitySourceProvider;
    use brainid_identity_source_all::brainid_identity_source_core::domain::UserDetail;

    use crate::test_support::{
        TestServices, TestStore, organization, test_source, third_party_user, user_entity,
    };

    async fn process_empty(processor: &DefaultIdentitySourceUserPostProcessor) {
        processor
            .process(
                "batch-id",
                "source-id",
                &[],
                Utc::now(),
                TriggerType::Manual,
            )
            .await
            .unwrap();
    }

    async fn setup_store(services: &TestServices) -> Arc<TestStore> {
        let store = services.store.clone();
        let source = test_source("source-id", IdentitySourceProvider::Dingtalk);
        let root = test_source_root();
        store.alter(|state| {
            state.identity_sources.push(source);
            state.organizations.push(root);
        });
        store
    }

    fn test_source_root() -> OrganizationEntity {
        let mut root = organization("target-id", "1", "Root", true);
        root.identity_source_id = Some("source-id".to_string());
        root
    }

    #[tokio::test]
    async fn existing_target_organization_is_not_added_twice() {
        let services = TestServices::new(TestStore::new());
        let store = setup_store(&services).await;
        let processor = services.user_processor();

        process_empty(&processor).await;

        assert_eq!(services.transactions.calls(), vec!["commit".to_string()]);
        let snapshot = store.snapshot();
        assert_eq!(snapshot.organizations.len(), 1);
        let history = snapshot.histories.last().unwrap();
        assert_eq!(history.status, Some(SyncStatus::Success));
        assert_eq!(history.created_count, Some(0));
        assert_eq!(history.updated_count, Some(0));
        assert_eq!(history.deleted_count, Some(0));
        assert_eq!(history.skipped_count, Some(0));
        assert!(history.base.id.is_some());
    }

    #[tokio::test]
    async fn deleting_a_user_missing_upstream_terminates_their_sessions() {
        let services = TestServices::new(TestStore::new());
        let store = setup_store(&services).await;
        let mut user = user_entity("user-id", "external-user", "alice");
        user.identity_source_id = Some("source-id".to_string());
        store.alter(|state| state.users.push(user));
        let processor = services.user_processor();

        process_empty(&processor).await;

        let snapshot = store.snapshot();
        assert_eq!(snapshot.deleted_user_ids, vec![vec!["user-id".to_string()]]);
        assert_eq!(
            snapshot.deleted_user_detail_user_ids,
            vec![vec!["user-id".to_string()]]
        );
        assert_eq!(
            snapshot.deleted_org_member_user_ids,
            vec![vec!["user-id".to_string()]]
        );
        assert_eq!(
            snapshot.deleted_group_member_user_ids,
            vec![vec!["user-id".to_string()]]
        );
        assert_eq!(
            services.sessions.usernames.lock().unwrap().clone(),
            vec!["alice".to_string()]
        );
        assert_eq!(services.transactions.calls(), vec!["commit".to_string()]);
        assert!(snapshot.users.is_empty());
    }

    #[tokio::test]
    async fn memberships_outside_the_identity_source_are_ignored() {
        let services = TestServices::new(TestStore::new());
        let store = setup_store(&services).await;
        let mut user = user_entity("user-id", "external-user", "external-user");
        user.identity_source_id = Some("source-id".to_string());
        let foreign_membership = OrganizationMemberEntity {
            base: BaseEntity {
                id: Some("membership-id".to_string()),
                ..Default::default()
            },
            org_id: Some("manual-organization".to_string()),
            user_id: Some("user-id".to_string()),
        };
        store.alter(|state| {
            state.users.push(user);
            state.organization_members.push(foreign_membership);
        });
        let processor = services.user_processor();

        process_empty(&processor).await;

        let snapshot = store.snapshot();
        assert_eq!(services.transactions.calls(), vec!["commit".to_string()]);
        assert!(
            !snapshot
                .deleted_membership_pairs
                .iter()
                .any(|(org, _)| org == "manual-organization")
        );
    }

    #[tokio::test]
    async fn updates_existing_users_and_diffs_their_memberships() {
        let services = TestServices::new(TestStore::new());
        let store = setup_store(&services).await;
        let mut dept = organization("dept-id", "dept-1", "Engineering", true);
        dept.identity_source_id = Some("source-id".to_string());
        let mut current = user_entity("user-id", "external-1", "external-1");
        current.identity_source_id = Some("source-id".to_string());
        current.full_name = Some("Old Name".to_string());
        current.nick_name = Some("old".to_string());
        current.email = Some("old@example.com".to_string());
        current.status = Some(UserStatus::Enabled);
        let membership = OrganizationMemberEntity {
            base: BaseEntity {
                id: Some("member-root".to_string()),
                ..Default::default()
            },
            org_id: Some("target-id".to_string()),
            user_id: Some("user-id".to_string()),
        };
        store.alter(|state| {
            state.organizations.push(dept);
            state.users.push(current);
            state.organization_members.push(membership);
        });
        let processor = services.user_processor();
        let mut third_party = third_party_user("external-1");
        third_party.email = Some("new@example.com".to_string());
        third_party.dept_id_list = vec!["dept-1".to_string()];
        third_party.user_detail = Some(UserDetail {
            name: Some("New Name".to_string()),
            nick_name: Some("new".to_string()),
        });

        processor
            .process(
                "batch-id",
                "source-id",
                &[third_party],
                Utc::now(),
                TriggerType::Manual,
            )
            .await
            .unwrap();

        let snapshot = store.snapshot();
        let updated = snapshot
            .users
            .iter()
            .find(|user| user.base.id.as_deref() == Some("user-id"))
            .unwrap();
        assert_eq!(updated.email.as_deref(), Some("new@example.com"));
        assert_eq!(updated.full_name.as_deref(), Some("New Name"));
        assert_eq!(updated.email_verified, Some(true));
        assert_eq!(
            snapshot.deleted_membership_pairs,
            vec![("target-id".to_string(), "user-id".to_string())]
        );
        assert!(snapshot.organization_members.iter().any(|member| {
            member.org_id.as_deref() == Some("dept-id")
                && member.user_id.as_deref() == Some("user-id")
        }));
        let history = snapshot.histories.last().unwrap();
        assert_eq!(history.updated_count, Some(1));
        assert_eq!(history.created_count, Some(0));
        assert_eq!(history.deleted_count, Some(0));
        assert_eq!(services.transactions.calls(), vec!["commit".to_string()]);
        let records = snapshot.sync_records;
        assert!(
            records
                .iter()
                .any(|record| record.object_id.as_deref() == Some("user-id")
                    && record.action_type == Some(IdentitySourceActionType::Update)
                    && record.status == Some(SyncStatus::Success))
        );
    }

    #[tokio::test]
    async fn conflicting_email_skips_new_user_and_its_memberships() {
        let services = TestServices::new(TestStore::new());
        let store = setup_store(&services).await;
        let mut dept = organization("dept-id", "dept-1", "Engineering", true);
        dept.identity_source_id = Some("source-id".to_string());
        let mut other = user_entity("other-id", "other-external", "other");
        other.identity_source_id = Some("other-source".to_string());
        other.email = Some("existing@example.com".to_string());
        store.alter(|state| {
            state.organizations.push(dept);
            state.users.push(other);
        });
        let processor = services.user_processor();
        let mut third_party = third_party_user("external-new");
        third_party.email = Some("existing@example.com".to_string());
        third_party.dept_id_list = vec!["dept-1".to_string()];

        processor
            .process(
                "batch-id",
                "source-id",
                &[third_party],
                Utc::now(),
                TriggerType::Manual,
            )
            .await
            .unwrap();

        let snapshot = store.snapshot();
        assert_eq!(snapshot.users.len(), 1);
        assert!(snapshot.organization_members.is_empty());
        let history = snapshot.histories.last().unwrap();
        assert_eq!(history.created_count, Some(0));
        assert_eq!(history.skipped_count, Some(1));
        let skip_record = snapshot
            .sync_records
            .iter()
            .find(|record| record.status == Some(SyncStatus::Fail))
            .unwrap();
        assert_eq!(
            skip_record.action_type,
            Some(IdentitySourceActionType::Insert)
        );
        assert_eq!(
            skip_record.desc.as_deref(),
            Some(
                Messages::get(
                    "error.synchronizer.record.email_exists",
                    &["existing@example.com".to_string()]
                )
                .as_str()
            )
        );
        assert_eq!(services.transactions.calls(), vec!["commit".to_string()]);
    }

    #[tokio::test]
    async fn creates_new_users_with_memberships_and_welcome_mail_when_enabled() {
        let services = TestServices::new(TestStore::new());
        let store = setup_store(&services).await;
        let mut dept = organization("dept-id", "dept-1", "Engineering", true);
        dept.identity_source_id = Some("source-id".to_string());
        store.alter(|state| {
            state.organizations.push(dept);
            for source in &mut state.identity_sources {
                if let Some(user) = source
                    .strategy_config
                    .as_mut()
                    .and_then(|config| config.user.as_mut())
                {
                    user.email_notify = Some(true);
                }
            }
        });
        let processor = services.user_processor();
        let mut third_party = third_party_user("external-new");
        third_party.email = Some("new@example.com".to_string());
        third_party.dept_id_list = vec!["dept-1".to_string()];

        processor
            .process(
                "batch-id",
                "source-id",
                &[third_party],
                Utc::now(),
                TriggerType::Manual,
            )
            .await
            .unwrap();

        let snapshot = store.snapshot();
        assert_eq!(snapshot.users.len(), 1);
        let created = &snapshot.users[0];
        assert_eq!(created.username.as_deref(), Some("external-new"));
        assert_eq!(created.email_verified, Some(true));
        assert_eq!(created.password_plain_text.as_deref(), Some("welcome"));
        assert_eq!(snapshot.organization_members.len(), 1);
        assert_eq!(
            snapshot.organization_members[0].org_id.as_deref(),
            Some("dept-id")
        );
        let history = snapshot.histories.last().unwrap();
        assert_eq!(history.created_count, Some(1));
        let messages = services.mail.messages.lock().unwrap();
        assert_eq!(messages.len(), 1);
        assert_eq!(messages[0].1, "new@example.com");
        assert_eq!(
            messages[0]
                .2
                .get(brainid_core::message::msg_variable::PASSWORD)
                .map(String::as_str),
            Some("welcome")
        );
        assert_eq!(services.transactions.calls(), vec!["commit".to_string()]);
    }

    #[tokio::test]
    async fn missing_identity_source_marks_history_failed_and_rolls_back() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        let processor = services.user_processor();

        processor
            .process(
                "batch-id",
                "source-id",
                &[],
                Utc::now(),
                TriggerType::Manual,
            )
            .await
            .unwrap();

        assert_eq!(services.transactions.calls(), vec!["rollback".to_string()]);
        let snapshot = store.snapshot();
        let history = snapshot.histories.last().unwrap();
        assert_eq!(history.status, Some(SyncStatus::Fail));
        assert!(history.end_time.is_some());
    }
}
