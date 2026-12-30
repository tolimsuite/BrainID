use std::collections::{BTreeMap, BTreeSet};
use std::future::Future;
use std::pin::Pin;
use std::sync::Arc;
use std::time::Instant;

use async_trait::async_trait;
use brainid_communal::entity::account::{OrganizationEntity, OrganizationMemberEntity, UserEntity};
use brainid_communal::entity::identitysource::{
    IdentitySourceEntity, IdentitySourceEventRecordEntity,
};
use brainid_communal::enums::SyncStatus;
use brainid_communal::enums::account::OrganizationType;
use brainid_communal::enums::app::AppPolicySubjectType;
use brainid_communal::enums::identitysource::{
    IdentitySourceActionType, IdentitySourceObjectType, IdentitySourceProvider,
};
use brainid_identity_source_all::brainid_identity_source_core::domain::{Dept, User};
use brainid_identity_source_all::brainid_identity_source_core::enums::IdentitySourceEventReceiveType;
use brainid_identity_source_all::brainid_identity_source_core::processor::IdentitySourceEventPostProcessor;
use brainid_identity_source_all::brainid_identity_source_core::processor::modal::{
    IdentitySourceEventPayload, IdentitySourceEventProcessData,
};
use brainid_support::constant::{PATH_SEPARATOR, SYSTEM_DEFAULT_USER_NAME};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use chrono::{DateTime, Utc};
use rand::RngExt;
use rand::distr::Alphanumeric;
use uuid::Uuid;

use crate::processor::post_processor_base::{
    IdentitySourcePostProcessorBase, is_blank, log_safe_user,
};
use crate::repository::{
    AppAccessPolicyRepository, IdentitySourceEventRecordRepository, OrganizationMemberRepository,
    OrganizationRepository, UserDetailRepository, UserGroupMemberRepository, UserRepository,
};

pub struct EventProcessorRepositories {
    pub user_repository: Arc<dyn UserRepository>,
    pub organization_repository: Arc<dyn OrganizationRepository>,
    pub organization_member_repository: Arc<dyn OrganizationMemberRepository>,
    pub app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
    pub event_record_repository: Arc<dyn IdentitySourceEventRecordRepository>,
    pub user_detail_repository: Arc<dyn UserDetailRepository>,
    pub user_group_member_repository: Arc<dyn UserGroupMemberRepository>,
}

#[derive(Debug, Clone)]
struct EventCurrentUser {
    user: UserEntity,
    organizations: Vec<OrganizationEntity>,
}

#[derive(Debug, Clone)]
struct EventThirdPartyUser {
    user: User,
    organizations: Vec<OrganizationEntity>,
}

pub struct DefaultIdentitySourceEventPostProcessor {
    base: IdentitySourcePostProcessorBase,
    user_repository: Arc<dyn UserRepository>,
    organization_repository: Arc<dyn OrganizationRepository>,
    organization_member_repository: Arc<dyn OrganizationMemberRepository>,
    app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
    event_record_repository: Arc<dyn IdentitySourceEventRecordRepository>,
    user_detail_repository: Arc<dyn UserDetailRepository>,
    user_group_member_repository: Arc<dyn UserGroupMemberRepository>,
}

impl DefaultIdentitySourceEventPostProcessor {
    pub fn new(
        base: IdentitySourcePostProcessorBase,
        repositories: EventProcessorRepositories,
    ) -> Self {
        Self {
            base,
            user_repository: repositories.user_repository,
            organization_repository: repositories.organization_repository,
            organization_member_repository: repositories.organization_member_repository,
            app_access_policy_repository: repositories.app_access_policy_repository,
            event_record_repository: repositories.event_record_repository,
            user_detail_repository: repositories.user_detail_repository,
            user_group_member_repository: repositories.user_group_member_repository,
        }
    }

    async fn process_event(
        &self,
        event_data: &IdentitySourceEventProcessData,
    ) -> Result<(), BrainIdException> {
        let identity_source = self.base.get_identity_source(&event_data.id).await?;
        let event_time = event_data.event_time;
        match event_data.event_type {
            IdentitySourceEventReceiveType::UserAdd => match &event_data.data {
                IdentitySourceEventPayload::Users(users) => {
                    self.create_users(users, event_time, &identity_source)
                        .await?;
                }
                _ => return Err(invalid_provider_callback(event_data.provider)),
            },
            IdentitySourceEventReceiveType::UserModify => match &event_data.data {
                IdentitySourceEventPayload::Users(users) => {
                    self.modify_users(users, event_time, &identity_source)
                        .await?;
                }
                _ => return Err(invalid_provider_callback(event_data.provider)),
            },
            IdentitySourceEventReceiveType::UserLeave => match &event_data.data {
                IdentitySourceEventPayload::Ids(ids) => {
                    self.leave_users(ids, event_time, &identity_source).await?;
                }
                _ => return Err(invalid_provider_callback(event_data.provider)),
            },
            IdentitySourceEventReceiveType::DeptCreate => match &event_data.data {
                IdentitySourceEventPayload::Depts(depts) => {
                    self.create_organizations(depts, event_time, &identity_source)
                        .await?;
                }
                _ => return Err(invalid_provider_callback(event_data.provider)),
            },
            IdentitySourceEventReceiveType::DeptModify => match &event_data.data {
                IdentitySourceEventPayload::Depts(depts) => {
                    self.modify_organizations(depts, event_time, &identity_source)
                        .await?;
                }
                _ => return Err(invalid_provider_callback(event_data.provider)),
            },
            IdentitySourceEventReceiveType::DeptRemove => match &event_data.data {
                IdentitySourceEventPayload::Ids(ids) => {
                    self.remove_organizations(ids, event_time, &identity_source)
                        .await?;
                }
                _ => return Err(invalid_provider_callback(event_data.provider)),
            },
            IdentitySourceEventReceiveType::UserRemove => {
                return Err(invalid_provider_callback(event_data.provider));
            }
        }
        Ok(())
    }

    async fn create_users(
        &self,
        third_party_user_list: &[User],
        event_time: DateTime<Utc>,
        identity_source: &IdentitySourceEntity,
    ) -> Result<(), BrainIdException> {
        let mut records = Vec::new();
        let mut create_users: Vec<UserEntity> = Vec::new();
        let mut create_organization_members: Vec<OrganizationMemberEntity> = Vec::new();
        let target_id = identity_source
            .strategy_config
            .as_ref()
            .and_then(|config| config.organization.as_ref())
            .and_then(|organization| organization.target_id.clone());
        let usernames: Vec<String> = third_party_user_list
            .iter()
            .map(|user| user.user_id.clone())
            .collect();
        let emails: Vec<String> = third_party_user_list
            .iter()
            .filter_map(|user| user.email.clone())
            .collect();
        let phones: Vec<String> = third_party_user_list
            .iter()
            .filter_map(|user| user.phone.clone())
            .collect();
        let exist_usernames = self.get_by_usernames(&usernames).await?;
        let exist_emails = self.get_emails(&emails).await?;
        let exist_phones = self.get_phones(&phones).await?;
        let root_external_id = self.base.root_external_id(identity_source)?;
        let source_id = identity_source.base.id.as_deref().unwrap_or_default();
        for third_party_user in third_party_user_list {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.event.user_create_processing",
                    std::slice::from_ref(&third_party_user.user_id)
                )
            );
            let create_user = self
                .base
                .third_party_user_to_user_entity(third_party_user, identity_source)
                .await?;
            let user_json = log_safe_user(&create_user);
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.event.user_creating",
                    &[third_party_user.user_id.clone(), user_json]
                )
            );
            if exist_usernames
                .iter()
                .any(|user| create_user.username == user.username)
            {
                log_skip_create(
                    "log.synchronizer.user.skip_create_username_exists",
                    &create_user,
                    &create_user
                        .username
                        .clone()
                        .unwrap_or_else(|| "null".to_string()),
                );
                let reason = Messages::get(
                    "error.synchronizer.record.username_exists",
                    &[create_user
                        .username
                        .clone()
                        .unwrap_or_else(|| "null".to_string())],
                );
                add_record(
                    event_time,
                    identity_source,
                    create_user.base.id.clone().unwrap_or_default(),
                    create_user.full_name.clone(),
                    &mut records,
                    SyncStatus::Fail,
                    IdentitySourceObjectType::User,
                    IdentitySourceActionType::Insert,
                    reason,
                );
                continue;
            }
            if create_user
                .email
                .as_deref()
                .is_some_and(|email| !is_blank(email))
                && exist_emails
                    .iter()
                    .any(|user| create_user.email == user.email)
            {
                let email = create_user.email.clone().unwrap_or_default();
                log_skip_create(
                    "log.synchronizer.user.skip_create_email_exists",
                    &create_user,
                    &email,
                );
                let reason = Messages::get(
                    "error.synchronizer.record.email_exists",
                    std::slice::from_ref(&email),
                );
                add_record(
                    event_time,
                    identity_source,
                    create_user.base.id.clone().unwrap_or_default(),
                    create_user.full_name.clone(),
                    &mut records,
                    SyncStatus::Fail,
                    IdentitySourceObjectType::User,
                    IdentitySourceActionType::Insert,
                    reason,
                );
                continue;
            }
            if create_user
                .phone
                .as_deref()
                .is_some_and(|phone| !is_blank(phone))
                && exist_phones
                    .iter()
                    .any(|user| create_user.phone == user.phone)
            {
                let phone = create_user.phone.clone().unwrap_or_default();
                log_skip_create(
                    "log.synchronizer.user.skip_create_phone_exists",
                    &create_user,
                    &phone,
                );
                let reason = Messages::get(
                    "error.synchronizer.record.phone_exists",
                    std::slice::from_ref(&phone),
                );
                add_record(
                    event_time,
                    identity_source,
                    create_user.base.id.clone().unwrap_or_default(),
                    create_user.full_name.clone(),
                    &mut records,
                    SyncStatus::Fail,
                    IdentitySourceObjectType::User,
                    IdentitySourceActionType::Insert,
                    reason,
                );
                continue;
            }
            create_users.push(create_user.clone());
            let mut organization_list = self
                .organization_repository
                .find_by_identity_source_id_and_external_id_in(
                    source_id,
                    &third_party_user.dept_id_list,
                )
                .await?;
            if third_party_user
                .dept_id_list
                .iter()
                .any(|dept_id| dept_id == root_external_id)
                && let Some(target_id) = target_id.as_deref()
                && let Some(organization) =
                    self.organization_repository.find_by_id(target_id).await?
            {
                organization_list.push(organization);
            }
            ensure_departments_resolved(third_party_user, &organization_list, root_external_id)?;
            for organization in &organization_list {
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.event.membership_creating",
                        &[
                            third_party_user.user_id.clone(),
                            organization
                                .name
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            organization
                                .base
                                .id
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            create_user
                                .username
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                            create_user
                                .base
                                .id
                                .clone()
                                .unwrap_or_else(|| "null".to_string()),
                        ]
                    )
                );
                self.base.create_organization_member(
                    &mut create_organization_members,
                    &create_user,
                    organization,
                );
            }
            add_record(
                event_time,
                identity_source,
                create_user.base.id.clone().unwrap_or_default(),
                create_user.full_name.clone(),
                &mut records,
                SyncStatus::Success,
                IdentitySourceObjectType::User,
                IdentitySourceActionType::Insert,
                Messages::get0("error.synchronizer.record.created"),
            );
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.event.user_create_finished",
                    std::slice::from_ref(&third_party_user.user_id)
                )
            );
        }
        self.user_repository
            .batch_save(create_users.clone())
            .await?;
        self.organization_member_repository
            .batch_save(create_organization_members)
            .await?;
        self.event_record_repository.batch_save(records).await?;
        let email_notify = identity_source
            .strategy_config
            .as_ref()
            .and_then(|config| config.user.as_ref())
            .and_then(|user| user.email_notify)
            .unwrap_or(false);
        if email_notify {
            self.base.publish_message(&create_users).await;
        }
        Ok(())
    }

    async fn modify_users(
        &self,
        third_party_user_list: &[User],
        event_time: DateTime<Utc>,
        identity_source: &IdentitySourceEntity,
    ) -> Result<(), BrainIdException> {
        let mut records = Vec::new();
        let mut update_users: Vec<UserEntity> = Vec::new();
        let mut create_organization_members: Vec<OrganizationMemberEntity> = Vec::new();
        let mut delete_organization_members: BTreeMap<String, BTreeSet<String>> = BTreeMap::new();
        let mut current_users: Vec<EventCurrentUser> = Vec::new();
        let mut third_party_users: Vec<EventThirdPartyUser> = Vec::new();
        let target_id = identity_source
            .strategy_config
            .as_ref()
            .and_then(|config| config.organization.as_ref())
            .and_then(|organization| organization.target_id.clone());
        let source_id = identity_source.base.id.as_deref().unwrap_or_default();
        let usernames: Vec<String> = third_party_user_list
            .iter()
            .map(|user| user.user_id.clone())
            .collect();
        let emails: Vec<String> = third_party_user_list
            .iter()
            .filter_map(|user| user.email.clone())
            .collect();
        let phones: Vec<String> = third_party_user_list
            .iter()
            .filter_map(|user| user.phone.clone())
            .collect();
        let exist_usernames = self.get_by_usernames(&usernames).await?;
        let exist_emails = self.get_emails(&emails).await?;
        let exist_phones = self.get_phones(&phones).await?;
        let root_external_id = self.base.root_external_id(identity_source)?;
        for third_party_user in third_party_user_list {
            let Some(user) = self
                .user_repository
                .find_by_identity_source_id_and_external_id(source_id, &third_party_user.user_id)
                .await?
            else {
                return Err(BrainIdException::new(Messages::get(
                    "error.synchronizer.record.user_not_exist",
                    std::slice::from_ref(&third_party_user.user_id),
                )));
            };
            let organization_members = self
                .organization_member_repository
                .find_all_by_user_id(user.base.id.as_deref().unwrap_or_default())
                .await?;
            let org_id_list: Vec<String> = organization_members
                .iter()
                .filter_map(|member| member.org_id.clone())
                .collect();
            let mut current_user_org_list = self
                .organization_repository
                .find_by_identity_source_id_and_id_in(source_id, &org_id_list)
                .await?;
            if let Some(target_id) = target_id.as_deref()
                && org_id_list.iter().any(|id| id == target_id)
                && let Some(organization) =
                    self.organization_repository.find_by_id(target_id).await?
            {
                current_user_org_list.push(organization);
            }
            let mut current_organizations: Vec<OrganizationEntity> = Vec::new();
            for organization in current_user_org_list {
                if !current_organizations.contains(&organization) {
                    current_organizations.push(organization);
                }
            }
            upsert_current_user(
                &mut current_users,
                EventCurrentUser {
                    user: user.clone(),
                    organizations: current_organizations,
                },
            );
            let mut organization_list = self
                .organization_repository
                .find_by_identity_source_id_and_external_id_in(
                    source_id,
                    &third_party_user.dept_id_list,
                )
                .await?;
            if third_party_user
                .dept_id_list
                .iter()
                .any(|dept_id| dept_id == root_external_id)
                && let Some(target_id) = target_id.as_deref()
                && let Some(organization) =
                    self.organization_repository.find_by_id(target_id).await?
            {
                organization_list.push(organization);
            }
            ensure_departments_resolved(third_party_user, &organization_list, root_external_id)?;
            let mut third_party_organizations: Vec<OrganizationEntity> = Vec::new();
            for organization in organization_list {
                if !third_party_organizations.contains(&organization) {
                    third_party_organizations.push(organization);
                }
            }
            upsert_third_party_user(
                &mut third_party_users,
                EventThirdPartyUser {
                    user: third_party_user.clone(),
                    organizations: third_party_organizations,
                },
            );
        }
        for third_party_user in &third_party_users {
            for current_state in current_users.iter_mut() {
                let matches = current_state.user.external_id.as_deref()
                    == Some(third_party_user.user.user_id.as_str());
                if matches {
                    tracing::info!(
                        "{}",
                        Messages::get(
                            "log.synchronizer.event.user_update_processing",
                            std::slice::from_ref(&third_party_user.user.user_id)
                        )
                    );
                    let candidate_email = third_party_user
                        .user
                        .email
                        .clone()
                        .filter(|value| !value.is_empty());
                    let candidate_phone = third_party_user
                        .user
                        .phone
                        .clone()
                        .filter(|value| !value.is_empty());
                    let candidate_full_name = match third_party_user.user.user_detail.as_ref() {
                        Some(detail) => detail.name.clone(),
                        None => current_state.user.full_name.clone(),
                    };
                    let current_user_snapshot = current_state.user.clone();
                    let username_conflict = exist_usernames.iter().any(|user| {
                        user.external_id != current_user_snapshot.external_id
                            && current_user_snapshot.username == user.username
                    });
                    if username_conflict {
                        let username = current_user_snapshot
                            .username
                            .clone()
                            .unwrap_or_else(|| "null".to_string());
                        log_skip_create(
                            "log.synchronizer.user.skip_create_username_exists",
                            &current_user_snapshot,
                            &username,
                        );
                        add_record(
                            event_time,
                            identity_source,
                            current_user_snapshot.base.id.clone().unwrap_or_default(),
                            candidate_full_name.clone(),
                            &mut records,
                            SyncStatus::Fail,
                            IdentitySourceObjectType::User,
                            IdentitySourceActionType::Update,
                            Messages::get(
                                "error.synchronizer.record.username_exists",
                                std::slice::from_ref(&username),
                            ),
                        );
                        continue;
                    }
                    let email_conflict = candidate_email.as_deref().is_some_and(|email| {
                        !is_blank(email)
                            && exist_emails.iter().any(|user| {
                                user.external_id != current_user_snapshot.external_id
                                    && Some(email) == user.email.as_deref()
                            })
                    });
                    if email_conflict {
                        let email = candidate_email.clone().unwrap_or_default();
                        log_skip_create(
                            "log.synchronizer.user.skip_create_email_exists",
                            &current_user_snapshot,
                            &email,
                        );
                        add_record(
                            event_time,
                            identity_source,
                            current_user_snapshot.base.id.clone().unwrap_or_default(),
                            candidate_full_name.clone(),
                            &mut records,
                            SyncStatus::Fail,
                            IdentitySourceObjectType::User,
                            IdentitySourceActionType::Update,
                            Messages::get(
                                "error.synchronizer.record.email_exists",
                                std::slice::from_ref(&email),
                            ),
                        );
                        continue;
                    }
                    let phone_conflict = candidate_phone.as_deref().is_some_and(|phone| {
                        !is_blank(phone)
                            && exist_phones.iter().any(|user| {
                                user.external_id != current_user_snapshot.external_id
                                    && Some(phone) == user.phone.as_deref()
                            })
                    });
                    if phone_conflict {
                        let phone = candidate_phone.clone().unwrap_or_default();
                        log_skip_create(
                            "log.synchronizer.user.skip_create_phone_exists",
                            &current_user_snapshot,
                            &phone,
                        );
                        add_record(
                            event_time,
                            identity_source,
                            current_user_snapshot.base.id.clone().unwrap_or_default(),
                            candidate_full_name.clone(),
                            &mut records,
                            SyncStatus::Fail,
                            IdentitySourceObjectType::User,
                            IdentitySourceActionType::Update,
                            Messages::get(
                                "error.synchronizer.record.phone_exists",
                                std::slice::from_ref(&phone),
                            ),
                        );
                        continue;
                    }
                    self.base
                        .set_update_user(
                            &third_party_user.user,
                            &mut current_state.user,
                            identity_source,
                        )
                        .await;
                    let current_user = current_state.user.clone();
                    let user_json = log_safe_user(&current_user);
                    tracing::info!(
                        "{}",
                        Messages::get(
                            "log.synchronizer.event.user_updating",
                            &[
                                third_party_user.user.user_id.clone(),
                                current_user
                                    .username
                                    .clone()
                                    .unwrap_or_else(|| "null".to_string()),
                                current_user
                                    .base
                                    .id
                                    .clone()
                                    .unwrap_or_else(|| "null".to_string()),
                                user_json,
                            ]
                        )
                    );
                    update_users.push(current_user.clone());
                    let third_party_organizations = &third_party_user.organizations;
                    let current_organizations = current_state.organizations.clone();
                    for organization in third_party_organizations {
                        if !current_organizations.contains(organization) {
                            self.base.create_organization_member(
                                &mut create_organization_members,
                                &current_user,
                                organization,
                            );
                            log_event_membership(
                                "log.synchronizer.event.membership_creating_local",
                                &third_party_user.user.user_id,
                                &current_user,
                                organization,
                            );
                        }
                    }
                    for organization in &current_organizations {
                        if !third_party_organizations.contains(organization) {
                            log_event_membership(
                                "log.synchronizer.event.membership_removing_local",
                                &third_party_user.user.user_id,
                                &current_user,
                                organization,
                            );
                            if let Some(org_id) = &organization.base.id {
                                let user_key = current_user.base.id.clone().unwrap_or_default();
                                delete_organization_members
                                    .entry(user_key)
                                    .or_default()
                                    .insert(org_id.clone());
                            }
                        }
                    }
                    add_record(
                        event_time,
                        identity_source,
                        current_user.base.id.clone().unwrap_or_default(),
                        current_user.full_name.clone(),
                        &mut records,
                        SyncStatus::Success,
                        IdentitySourceObjectType::User,
                        IdentitySourceActionType::Update,
                        Messages::get0("error.synchronizer.record.updated"),
                    );
                    tracing::info!(
                        "{}",
                        Messages::get(
                            "log.synchronizer.event.user_update_finished",
                            std::slice::from_ref(&third_party_user.user.user_id)
                        )
                    );
                } else {
                    let detail_name = third_party_user
                        .user
                        .user_detail
                        .as_ref()
                        .and_then(|detail| detail.name.clone());
                    let name_for_reason = match third_party_user.user.user_detail.as_ref() {
                        Some(_) => detail_name.clone().unwrap_or_else(|| "null".to_string()),
                        None => third_party_user.user.user_id.clone(),
                    };
                    add_record(
                        event_time,
                        identity_source,
                        third_party_user.user.user_id.clone(),
                        detail_name,
                        &mut records,
                        SyncStatus::Skip,
                        IdentitySourceObjectType::Organization,
                        IdentitySourceActionType::Update,
                        Messages::get(
                            "error.synchronizer.record.user_not_exist",
                            std::slice::from_ref(&name_for_reason),
                        ),
                    );
                }
            }
        }
        self.user_repository.batch_update(update_users).await?;
        self.organization_member_repository
            .batch_save(create_organization_members)
            .await?;
        for (user_id, org_ids) in &delete_organization_members {
            for org_id in org_ids {
                self.organization_member_repository
                    .delete_by_org_id_and_user_id(org_id, user_id)
                    .await?;
            }
        }
        self.event_record_repository.batch_save(records).await?;
        Ok(())
    }

    async fn leave_users(
        &self,
        user_ids: &[String],
        event_time: DateTime<Utc>,
        identity_source: &IdentitySourceEntity,
    ) -> Result<(), BrainIdException> {
        let mut records = Vec::new();
        let source_id = identity_source.base.id.as_deref().unwrap_or_default();
        let list = self
            .user_repository
            .find_by_identity_source_id_and_external_id_in(source_id, user_ids)
            .await?;
        let mut remove_user_list: Vec<UserEntity> = Vec::new();
        for user in &list {
            let user_json = log_safe_user(user);
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.event.user_leave_processing",
                    std::slice::from_ref(&user_json)
                )
            );
            remove_user_list.push(user.clone());
            add_record(
                event_time,
                identity_source,
                user.base.id.clone().unwrap_or_default(),
                user.full_name.clone(),
                &mut records,
                SyncStatus::Success,
                IdentitySourceObjectType::User,
                IdentitySourceActionType::Delete,
                Messages::get0("error.synchronizer.record.deleted"),
            );
            let user_json = log_safe_user(user);
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.event.user_leave_finished",
                    std::slice::from_ref(&user_json)
                )
            );
        }
        self.event_record_repository.batch_save(records).await?;
        if !remove_user_list.is_empty() {
            let delete_user_ids: Vec<String> = remove_user_list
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
        for user in &remove_user_list {
            self.base
                .terminate_sessions(user.username.as_deref())
                .await?;
        }
        Ok(())
    }

    async fn create_organizations(
        &self,
        organizations: &[Dept],
        event_time: DateTime<Utc>,
        identity_source: &IdentitySourceEntity,
    ) -> Result<(), BrainIdException> {
        let mut records = Vec::new();
        let mut create_organizations: Vec<OrganizationEntity> = Vec::new();
        let source_id = identity_source.base.id.as_deref().unwrap_or_default();
        let root_external_id = self.base.root_external_id(identity_source)?;
        let target_id = identity_source
            .strategy_config
            .as_ref()
            .and_then(|config| config.organization.as_ref())
            .and_then(|organization| organization.target_id.clone());
        let data_origin = self
            .base
            .data_origin(identity_source)?
            .get_type()
            .to_string();
        for third_party_organization in organizations {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.event.dept_create_processing",
                    std::slice::from_ref(&third_party_organization.dept_id)
                )
            );
            let parent_optional = match third_party_organization.parent_id.as_deref() {
                Some(parent_id) if parent_id != root_external_id => {
                    self.organization_repository
                        .find_by_identity_source_id_and_external_id(source_id, parent_id)
                        .await?
                }
                Some(_) => match target_id.as_deref() {
                    Some(target_id) => self.organization_repository.find_by_id(target_id).await?,
                    None => None,
                },
                None => None,
            };
            let Some(parent_organization) = parent_optional else {
                return Err(BrainIdException::new(Messages::get0(
                    "error.synchronizer.organization.parent_missing",
                )));
            };
            if parent_organization.leaf == Some(true) {
                self.organization_repository
                    .update_is_leaf(
                        parent_organization.base.id.as_deref().unwrap_or_default(),
                        false,
                    )
                    .await?;
            }
            let entity_id = Uuid::new_v4().to_string();
            let entity = OrganizationEntity {
                base: BaseEntity {
                    id: Some(entity_id.clone()),
                    create_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
                    create_time: Some(chrono::Local::now().naive_local()),
                    update_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
                    update_time: Some(chrono::Local::now().naive_local()),
                    ..Default::default()
                },
                name: third_party_organization.name.clone(),
                code: Some(random_code()),
                r#type: Some(OrganizationType::Department),
                parent_id: parent_organization.base.id.clone(),
                path: Some(format!(
                    "{}{PATH_SEPARATOR}{}",
                    parent_organization.path.as_deref().unwrap_or("null"),
                    entity_id
                )),
                display_path: Some(format!(
                    "{}{PATH_SEPARATOR}{}",
                    parent_organization
                        .display_path
                        .as_deref()
                        .unwrap_or("null"),
                    third_party_organization.name.as_deref().unwrap_or("null")
                )),
                external_id: Some(third_party_organization.dept_id.clone()),
                order: third_party_organization.order,
                identity_source_id: Some(source_id.to_string()),
                data_origin: Some(data_origin.clone()),
                leaf: Some(true),
                enabled: Some(true),
                custom_fields: None,
            };
            create_organizations.push(entity.clone());
            add_record(
                event_time,
                identity_source,
                entity.base.id.clone().unwrap_or_default(),
                entity.name.clone(),
                &mut records,
                SyncStatus::Success,
                IdentitySourceObjectType::Organization,
                IdentitySourceActionType::Insert,
                Messages::get0("error.synchronizer.record.created"),
            );
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.event.dept_create_finished",
                    std::slice::from_ref(&third_party_organization.dept_id)
                )
            );
        }
        self.organization_repository
            .batch_save(create_organizations)
            .await?;
        self.event_record_repository.batch_save(records).await?;
        Ok(())
    }

    async fn modify_organizations(
        &self,
        organizations: &[Dept],
        event_time: DateTime<Utc>,
        identity_source: &IdentitySourceEntity,
    ) -> Result<(), BrainIdException> {
        let mut records = Vec::new();
        let mut update_organizations: Vec<OrganizationEntity> = Vec::new();
        let source_id = identity_source.base.id.as_deref().unwrap_or_default();
        let root_external_id = self.base.root_external_id(identity_source)?;
        let target_id = identity_source
            .strategy_config
            .as_ref()
            .and_then(|config| config.organization.as_ref())
            .and_then(|organization| organization.target_id.clone());
        let dept_ids: Vec<String> = organizations
            .iter()
            .map(|organization| organization.dept_id.clone())
            .collect();
        let list = self
            .organization_repository
            .find_by_identity_source_id_and_external_id_in(source_id, &dept_ids)
            .await?;
        for mut current in list {
            for three_party in organizations {
                if current.external_id.as_deref() != Some(three_party.dept_id.as_str()) {
                    add_record(
                        event_time,
                        identity_source,
                        current.base.id.clone().unwrap_or_default(),
                        current.name.clone(),
                        &mut records,
                        SyncStatus::Skip,
                        IdentitySourceObjectType::Organization,
                        IdentitySourceActionType::Update,
                        Messages::get(
                            "error.synchronizer.record.department_not_exist",
                            &[three_party
                                .name
                                .clone()
                                .unwrap_or_else(|| "null".to_string())],
                        ),
                    );
                    continue;
                }
                let parent_optional = match three_party.parent_id.as_deref() {
                    Some(parent_id) if parent_id != root_external_id => {
                        self.organization_repository
                            .find_by_identity_source_id_and_external_id(source_id, parent_id)
                            .await?
                    }
                    Some(_) => match target_id.as_deref() {
                        Some(target_id) => {
                            self.organization_repository.find_by_id(target_id).await?
                        }
                        None => None,
                    },
                    None => None,
                };
                let Some(parent_organization) = parent_optional else {
                    return Err(BrainIdException::new(Messages::get0(
                        "error.synchronizer.organization.parent_missing",
                    )));
                };
                if parent_organization.base.id != current.parent_id
                    || current.name != three_party.name
                {
                    current.parent_id = parent_organization.base.id.clone();
                    current.path = Some(format!(
                        "{}{PATH_SEPARATOR}{}",
                        parent_organization.path.as_deref().unwrap_or("null"),
                        current.base.id.as_deref().unwrap_or("null")
                    ));
                    current.display_path = Some(format!(
                        "{}{PATH_SEPARATOR}{}",
                        parent_organization
                            .display_path
                            .as_deref()
                            .unwrap_or("null"),
                        three_party.name.as_deref().unwrap_or("null")
                    ));
                    let sub_organizations = self.process_sub_organizations(&current).await?;
                    update_organizations.extend(sub_organizations);
                    let parent_id = parent_organization.base.id.clone().unwrap_or_default();
                    let sub_organizations = self
                        .organization_repository
                        .find_by_parent_id(&parent_id)
                        .await?;
                    if !sub_organizations
                        .iter()
                        .any(|organization| organization.base.id == current.base.id)
                    {
                        self.organization_repository
                            .update_is_leaf(&parent_id, true)
                            .await?;
                    }
                }
                if parent_organization.leaf == Some(true) {
                    self.organization_repository
                        .update_is_leaf(
                            parent_organization.base.id.as_deref().unwrap_or_default(),
                            false,
                        )
                        .await?;
                }
                current.name = three_party.name.clone();
                current.order = three_party.order;
                update_organizations.push(current.clone());
                add_record(
                    event_time,
                    identity_source,
                    current.base.id.clone().unwrap_or_default(),
                    current.name.clone(),
                    &mut records,
                    SyncStatus::Success,
                    IdentitySourceObjectType::Organization,
                    IdentitySourceActionType::Update,
                    Messages::get0("error.synchronizer.record.updated"),
                );
            }
        }
        self.organization_repository
            .batch_update(update_organizations)
            .await?;
        self.event_record_repository.batch_save(records).await?;
        Ok(())
    }

    async fn remove_organizations(
        &self,
        organization_ids: &[String],
        event_time: DateTime<Utc>,
        identity_source: &IdentitySourceEntity,
    ) -> Result<(), BrainIdException> {
        let mut records = Vec::new();
        let source_id = identity_source.base.id.as_deref().unwrap_or_default();
        let list = self
            .organization_repository
            .find_by_identity_source_id_and_external_id_in(source_id, organization_ids)
            .await?;
        for organization in &list {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.event.dept_delete_processing",
                    &[organization
                        .base
                        .id
                        .clone()
                        .unwrap_or_else(|| "null".to_string())]
                )
            );
            records.push(IdentitySourceEventRecordEntity {
                base: BaseEntity {
                    id: Some(Uuid::new_v4().to_string()),
                    create_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
                    create_time: Some(chrono::Local::now().naive_local()),
                    update_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
                    update_time: Some(chrono::Local::now().naive_local()),
                    ..Default::default()
                },
                identity_source_id: Some(source_id.to_string()),
                action_type: Some(IdentitySourceActionType::Delete),
                object_id: organization.base.id.clone(),
                object_name: organization.name.clone(),
                object_type: Some(IdentitySourceObjectType::Organization),
                event_time: Some(event_time.with_timezone(&chrono::Local).naive_local()),
                status: Some(SyncStatus::Success),
                desc: None,
            });
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.event.dept_delete_finished",
                    &[organization
                        .base
                        .id
                        .clone()
                        .unwrap_or_else(|| "null".to_string())]
                )
            );
        }
        let organization_entity_ids: Vec<String> = list
            .iter()
            .filter_map(|organization| organization.base.id.clone())
            .collect();
        self.delete_organization_references(&organization_entity_ids)
            .await?;
        self.organization_repository
            .delete_all_by_id(organization_entity_ids)
            .await?;
        self.event_record_repository.batch_save(records).await?;
        Ok(())
    }

    fn process_sub_organizations<'a>(
        &'a self,
        parent: &'a OrganizationEntity,
    ) -> Pin<Box<dyn Future<Output = Result<Vec<OrganizationEntity>, BrainIdException>> + Send + 'a>>
    {
        Box::pin(async move {
            let mut list = Vec::new();
            let parent_id = parent.base.id.as_deref().unwrap_or_default();
            let sub_organizations = self
                .organization_repository
                .find_by_parent_id(parent_id)
                .await?;
            for mut sub in sub_organizations {
                sub.parent_id = parent.base.id.clone();
                sub.path = Some(format!(
                    "{}{PATH_SEPARATOR}{}",
                    parent.path.as_deref().unwrap_or("null"),
                    sub.base.id.as_deref().unwrap_or("null")
                ));
                sub.display_path = Some(format!(
                    "{}{PATH_SEPARATOR}{}",
                    parent.display_path.as_deref().unwrap_or("null"),
                    sub.name.as_deref().unwrap_or("null")
                ));
                let children = self.process_sub_organizations(&sub).await?;
                list.push(sub);
                list.extend(children);
            }
            Ok(list)
        })
    }

    async fn delete_organization_references(
        &self,
        organization_entity_ids: &[String],
    ) -> Result<(), BrainIdException> {
        if organization_entity_ids.is_empty() {
            return Ok(());
        }
        self.organization_member_repository
            .delete_all_by_org_id_in(organization_entity_ids.to_vec())
            .await?;
        self.app_access_policy_repository
            .delete_all_by_subject_id_in_and_subject_type(
                organization_entity_ids.to_vec(),
                AppPolicySubjectType::Organization,
            )
            .await?;
        Ok(())
    }

    async fn get_phones(&self, phones: &[String]) -> Result<Vec<UserEntity>, BrainIdException> {
        self.user_repository.find_all_by_phone_in(phones).await
    }
    async fn get_emails(&self, emails: &[String]) -> Result<Vec<UserEntity>, BrainIdException> {
        self.user_repository.find_all_by_email_in(emails).await
    }

    async fn get_by_usernames(
        &self,
        usernames: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException> {
        self.user_repository
            .find_all_by_username_in(usernames)
            .await
    }
}

#[async_trait]
impl IdentitySourceEventPostProcessor for DefaultIdentitySourceEventPostProcessor {
    async fn process(&self, data: &IdentitySourceEventProcessData) -> Result<(), BrainIdException> {
        let event_json = serde_json::json!({
            "id": data.id,
            "provider": data.provider,
            "eventType": data.event_type,
            "eventTime": data.event_time,
        })
        .to_string();
        tracing::info!(
            "{}",
            Messages::get(
                "log.synchronizer.event.processing",
                std::slice::from_ref(&event_json)
            )
        );
        let stopwatch = Instant::now();
        let mut transaction = self.base.transaction_manager.begin().await?;
        match self.process_event(data).await {
            Ok(()) => {
                transaction.commit().await?;
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.event.finished",
                        &[stopwatch.elapsed().as_millis().to_string()]
                    )
                );
                Ok(())
            }
            Err(error) => {
                transaction.rollback().await?;
                Err(error)
            }
        }
    }
}

fn invalid_provider_callback(provider: IdentitySourceProvider) -> BrainIdException {
    BrainIdException::new(Messages::get(
        "error.synchronizer.event.invalid_provider_callback",
        &[provider.name()],
    ))
}

fn ensure_departments_resolved(
    third_party_user: &User,
    organization_list: &[OrganizationEntity],
    root_external_id: &str,
) -> Result<(), BrainIdException> {
    let missing = third_party_user.dept_id_list.iter().find(|dept_id| {
        dept_id.as_str() != root_external_id
            && !organization_list
                .iter()
                .any(|organization| organization.external_id.as_deref() == Some(dept_id.as_str()))
    });
    match missing {
        Some(dept_id) => Err(BrainIdException::new(Messages::get(
            "error.synchronizer.record.department_not_exist",
            std::slice::from_ref(dept_id),
        ))),
        None => Ok(()),
    }
}

fn log_skip_create(key: &str, user: &UserEntity, value: &str) {
    tracing::info!(
        "{}",
        Messages::get(
            key,
            &[
                user.external_id
                    .clone()
                    .unwrap_or_else(|| "null".to_string()),
                value.to_string(),
            ]
        )
    );
}

fn log_event_membership(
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

#[allow(clippy::too_many_arguments)]
fn add_record(
    event_time: DateTime<Utc>,
    identity_source: &IdentitySourceEntity,
    id: String,
    name: Option<String>,
    records: &mut Vec<IdentitySourceEventRecordEntity>,
    status: SyncStatus,
    object_type: IdentitySourceObjectType,
    action_type: IdentitySourceActionType,
    desc: String,
) {
    records.push(IdentitySourceEventRecordEntity {
        base: BaseEntity {
            id: Some(Uuid::new_v4().to_string()),
            create_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
            create_time: Some(chrono::Local::now().naive_local()),
            update_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
            update_time: Some(chrono::Local::now().naive_local()),
            ..Default::default()
        },
        identity_source_id: identity_source.base.id.clone(),
        action_type: Some(action_type),
        object_id: Some(id),
        object_name: name,
        object_type: Some(object_type),
        event_time: Some(event_time.with_timezone(&chrono::Local).naive_local()),
        status: Some(status),
        desc: Some(desc),
    });
}

fn upsert_current_user(states: &mut Vec<EventCurrentUser>, state: EventCurrentUser) {
    if let Some(existing) = states
        .iter_mut()
        .find(|existing| existing.user == state.user)
    {
        existing.organizations = state.organizations;
    } else {
        states.push(state);
    }
}

fn upsert_third_party_user(states: &mut Vec<EventThirdPartyUser>, state: EventThirdPartyUser) {
    if let Some(existing) = states
        .iter_mut()
        .find(|existing| existing.user == state.user)
    {
        existing.organizations = state.organizations;
    } else {
        states.push(state);
    }
}

fn random_code() -> String {
    rand::rng()
        .sample_iter(Alphanumeric)
        .take(7)
        .map(char::from)
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_communal::enums::UserStatus;
    use brainid_identity_source_all::brainid_identity_source_core::domain::UserDetail;

    use crate::test_support::{
        TestServices, TestStore, organization, test_source, third_party_user, user_entity,
    };

    fn source() -> IdentitySourceEntity {
        test_source("source-id", IdentitySourceProvider::Dingtalk)
    }

    fn event(
        event_type: IdentitySourceEventReceiveType,
        data: IdentitySourceEventPayload,
    ) -> IdentitySourceEventProcessData {
        IdentitySourceEventProcessData {
            id: "source-id".to_string(),
            data,
            provider: IdentitySourceProvider::Dingtalk,
            event_time: Utc::now(),
            event_type,
        }
    }

    #[tokio::test]
    async fn leave_only_deletes_users_from_the_event_identity_source() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        let mut source_user = user_entity("source-user", "shared-external-id", "alice");
        source_user.identity_source_id = Some("source-id".to_string());
        let mut other_user = user_entity("other-user", "shared-external-id", "bob");
        other_user.identity_source_id = Some("other-source".to_string());
        store.alter(|state| state.users = vec![source_user, other_user]);
        let processor = services.event_processor();

        processor
            .leave_users(&["shared-external-id".to_string()], Utc::now(), &source())
            .await
            .unwrap();

        let snapshot = store.snapshot();
        assert_eq!(
            snapshot.deleted_user_ids,
            vec![vec!["source-user".to_string()]]
        );
        assert_eq!(snapshot.users.len(), 1);
        assert_eq!(snapshot.users[0].base.id.as_deref(), Some("other-user"));
        assert_eq!(snapshot.event_records.len(), 1);
        assert_eq!(snapshot.event_records[0].status, Some(SyncStatus::Success));
        assert_eq!(
            snapshot.event_records[0].action_type,
            Some(IdentitySourceActionType::Delete)
        );
    }

    #[tokio::test]
    async fn leave_terminates_sessions_of_deleted_users() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        let mut source_user = user_entity("source-user", "shared-external-id", "alice");
        source_user.identity_source_id = Some("source-id".to_string());
        store.alter(|state| state.users.push(source_user));
        let processor = services.event_processor();

        processor
            .leave_users(&["shared-external-id".to_string()], Utc::now(), &source())
            .await
            .unwrap();

        assert_eq!(
            services.sessions.usernames.lock().unwrap().clone(),
            vec!["alice".to_string()]
        );
    }

    #[tokio::test]
    async fn department_creation_resolves_parent_within_the_same_identity_source() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        let mut parent = organization("parent-id", "parent-external", "Parent", false);
        parent.identity_source_id = Some("source-id".to_string());
        let mut foreign = organization("foreign-id", "parent-external", "Foreign", false);
        foreign.identity_source_id = Some("other-source".to_string());
        store.alter(|state| state.organizations = vec![parent, foreign]);
        let processor = services.event_processor();
        let dept = Dept {
            dept_id: "child-external".to_string(),
            parent_id: Some("parent-external".to_string()),
            name: Some("Child".to_string()),
            order: Some(1),
            children: Vec::new(),
        };

        processor
            .create_organizations(&[dept], Utc::now(), &source())
            .await
            .unwrap();

        let snapshot = store.snapshot();
        let created = snapshot
            .organizations
            .iter()
            .find(|organization| organization.external_id.as_deref() == Some("child-external"))
            .unwrap();
        assert_eq!(created.parent_id.as_deref(), Some("parent-id"));
        assert_eq!(created.leaf, Some(true));
        assert_eq!(
            created.display_path.as_deref(),
            Some("/parent-external/Child")
        );
        assert_eq!(snapshot.event_records.len(), 1);
        assert_eq!(
            snapshot.event_records[0].action_type,
            Some(IdentitySourceActionType::Insert)
        );
    }

    #[tokio::test]
    async fn conflicting_email_leaves_the_managed_user_untouched() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        let mut current = user_entity("user-1", "external-1", "external-1");
        current.identity_source_id = Some("source-id".to_string());
        current.email = Some("old@example.com".to_string());
        current.status = Some(UserStatus::Enabled);
        let mut other = user_entity("other-user", "other-external", "other");
        other.email = Some("new@example.com".to_string());
        store.alter(|state| state.users = vec![current, other]);
        let processor = services.event_processor();
        let mut third_party = third_party_user("external-1");
        third_party.email = Some("new@example.com".to_string());
        third_party.user_detail = Some(UserDetail {
            name: Some("Updated Name".to_string()),
            nick_name: Some("updated".to_string()),
        });

        processor
            .modify_users(&[third_party], Utc::now(), &source())
            .await
            .unwrap();

        let snapshot = store.snapshot();
        let current = snapshot
            .users
            .iter()
            .find(|user| user.base.id.as_deref() == Some("user-1"))
            .unwrap();
        assert_eq!(current.email.as_deref(), Some("old@example.com"));
        assert_ne!(current.full_name.as_deref(), Some("Updated Name"));
        assert_eq!(snapshot.user_update_batches, vec![Vec::<UserEntity>::new()]);
        assert_eq!(snapshot.event_records.len(), 1);
        assert_eq!(snapshot.event_records[0].status, Some(SyncStatus::Fail));
        assert_eq!(
            snapshot.event_records[0].object_id.as_deref(),
            Some("user-1")
        );
    }

    #[tokio::test]
    async fn department_removal_cleans_memberships_and_access_policies() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        let mut organization = organization(
            "organization-id",
            "department-external",
            "Department",
            false,
        );
        organization.identity_source_id = Some("source-id".to_string());
        store.alter(|state| state.organizations.push(organization));
        let processor = services.event_processor();

        processor
            .remove_organizations(&["department-external".to_string()], Utc::now(), &source())
            .await
            .unwrap();

        let snapshot = store.snapshot();
        assert_eq!(
            snapshot.deleted_org_member_org_ids,
            vec![vec!["organization-id".to_string()]]
        );
        assert_eq!(
            snapshot.access_policy_deletions,
            vec![(
                vec!["organization-id".to_string()],
                AppPolicySubjectType::Organization
            )]
        );
        assert_eq!(
            snapshot.deleted_org_ids,
            vec![vec!["organization-id".to_string()]]
        );
        assert!(snapshot.organizations.is_empty());
    }

    #[tokio::test]
    async fn processes_typed_events_in_a_transaction() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        let mut user = user_entity("user-1", "external-1", "alice");
        user.identity_source_id = Some("source-id".to_string());
        store.alter(|state| {
            state.identity_sources.push(source());
            state.users.push(user);
        });
        let processor = services.event_processor();
        let leave = event(
            IdentitySourceEventReceiveType::UserLeave,
            IdentitySourceEventPayload::Ids(vec!["external-1".to_string()]),
        );

        IdentitySourceEventPostProcessor::process(&processor, &leave)
            .await
            .unwrap();
        assert_eq!(services.transactions.calls(), vec!["commit".to_string()]);
        assert!(store.snapshot().users.is_empty());

        let invalid = event(
            IdentitySourceEventReceiveType::UserRemove,
            IdentitySourceEventPayload::Ids(vec!["external-1".to_string()]),
        );
        let error = IdentitySourceEventPostProcessor::process(&processor, &invalid)
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "unknown_exception");
        assert_eq!(
            error.description(),
            Messages::get(
                "error.synchronizer.event.invalid_provider_callback",
                &[IdentitySourceProvider::Dingtalk.name()]
            )
        );
        assert_eq!(
            services.transactions.calls(),
            vec!["commit".to_string(), "rollback".to_string()]
        );
        let mismatch = event(
            IdentitySourceEventReceiveType::UserAdd,
            IdentitySourceEventPayload::Ids(vec!["external-1".to_string()]),
        );
        assert!(
            IdentitySourceEventPostProcessor::process(&processor, &mismatch)
                .await
                .is_err()
        );
    }

    #[tokio::test]
    async fn creates_users_with_memberships_and_records_for_user_add_events() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        let mut root = organization("target-id", "1", "DingTalk", false);
        root.identity_source_id = Some("source-id".to_string());
        let mut dept = organization("dept-id", "dept-1", "Engineering", true);
        dept.identity_source_id = Some("source-id".to_string());
        store.alter(|state| {
            state.identity_sources.push(source());
            state.organizations = vec![root, dept];
        });
        let processor = services.event_processor();
        let mut third_party = third_party_user("external-new");
        third_party.email = Some("new@example.com".to_string());
        third_party.dept_id_list = vec!["dept-1".to_string()];
        let add = event(
            IdentitySourceEventReceiveType::UserAdd,
            IdentitySourceEventPayload::Users(vec![third_party]),
        );

        IdentitySourceEventPostProcessor::process(&processor, &add)
            .await
            .unwrap();

        let snapshot = store.snapshot();
        assert_eq!(snapshot.users.len(), 1);
        assert_eq!(snapshot.users[0].username.as_deref(), Some("external-new"));
        assert_eq!(snapshot.users[0].email_verified, Some(true));
        assert_eq!(
            snapshot.organization_members[0].org_id.as_deref(),
            Some("dept-id")
        );
        assert_eq!(snapshot.event_records.len(), 1);
        assert_eq!(snapshot.event_records[0].status, Some(SyncStatus::Success));
        assert_eq!(
            snapshot.event_records[0].object_type,
            Some(IdentitySourceObjectType::User)
        );
        assert_eq!(
            snapshot.event_records[0].action_type,
            Some(IdentitySourceActionType::Insert)
        );
        assert_eq!(services.transactions.calls(), vec!["commit".to_string()]);
    }

    #[tokio::test]
    async fn unknown_user_update_fails_and_succeeds_after_dependency_arrives() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        store.alter(|state| state.identity_sources.push(source()));
        let processor = services.event_processor();
        let mut third_party = third_party_user("external-1");
        third_party.user_detail = Some(UserDetail {
            name: Some("Updated Name".to_string()),
            nick_name: Some("updated".to_string()),
        });
        let modify = event(
            IdentitySourceEventReceiveType::UserModify,
            IdentitySourceEventPayload::Users(vec![third_party.clone()]),
        );

        let error = IdentitySourceEventPostProcessor::process(&processor, &modify)
            .await
            .unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get(
                "error.synchronizer.record.user_not_exist",
                &["external-1".to_string()]
            )
        );
        assert!(store.snapshot().users.is_empty());
        assert!(store.snapshot().event_records.is_empty());
        assert_eq!(services.transactions.calls(), vec!["rollback".to_string()]);

        let mut existing = user_entity("user-1", "external-1", "external-1");
        existing.identity_source_id = Some("source-id".to_string());
        store.alter(|state| state.users.push(existing));

        IdentitySourceEventPostProcessor::process(&processor, &modify)
            .await
            .unwrap();
        let snapshot = store.snapshot();
        assert_eq!(snapshot.users[0].full_name.as_deref(), Some("Updated Name"));
        assert_eq!(snapshot.event_records.len(), 1);
        assert_eq!(snapshot.event_records[0].status, Some(SyncStatus::Success));
        assert_eq!(
            services.transactions.calls(),
            vec!["rollback".to_string(), "commit".to_string()]
        );
    }

    #[tokio::test]
    async fn unknown_parent_department_fails_and_succeeds_after_dependency_arrives() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        store.alter(|state| state.identity_sources.push(source()));
        let processor = services.event_processor();
        let dept = Dept {
            dept_id: "child-external".to_string(),
            parent_id: Some("missing-parent".to_string()),
            name: Some("Child".to_string()),
            order: Some(1),
            children: Vec::new(),
        };
        let create = event(
            IdentitySourceEventReceiveType::DeptCreate,
            IdentitySourceEventPayload::Depts(vec![dept]),
        );

        let error = IdentitySourceEventPostProcessor::process(&processor, &create)
            .await
            .unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.synchronizer.organization.parent_missing")
        );
        assert!(store.snapshot().organizations.is_empty());
        assert!(store.snapshot().event_records.is_empty());
        assert_eq!(services.transactions.calls(), vec!["rollback".to_string()]);

        let mut parent = organization("parent-id", "missing-parent", "Parent", false);
        parent.identity_source_id = Some("source-id".to_string());
        store.alter(|state| state.organizations.push(parent));

        IdentitySourceEventPostProcessor::process(&processor, &create)
            .await
            .unwrap();
        let snapshot = store.snapshot();
        assert_eq!(snapshot.organizations.len(), 2);
        let child = snapshot
            .organizations
            .iter()
            .find(|organization| organization.external_id.as_deref() == Some("child-external"))
            .unwrap();
        assert_eq!(child.parent_id.as_deref(), Some("parent-id"));
        assert_eq!(snapshot.event_records.len(), 1);
        assert_eq!(
            services.transactions.calls(),
            vec!["rollback".to_string(), "commit".to_string()]
        );
    }

    #[tokio::test]
    async fn user_add_waiting_for_department_fails_and_succeeds_after_dependency_arrives() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        let mut root = organization("target-id", "1", "DingTalk", false);
        root.identity_source_id = Some("source-id".to_string());
        store.alter(|state| {
            state.identity_sources.push(source());
            state.organizations.push(root);
        });
        let processor = services.event_processor();
        let mut third_party = third_party_user("external-new");
        third_party.dept_id_list = vec!["missing-dept".to_string()];
        let add = event(
            IdentitySourceEventReceiveType::UserAdd,
            IdentitySourceEventPayload::Users(vec![third_party]),
        );

        let error = IdentitySourceEventPostProcessor::process(&processor, &add)
            .await
            .unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get(
                "error.synchronizer.record.department_not_exist",
                &["missing-dept".to_string()]
            )
        );
        assert!(store.snapshot().users.is_empty());
        assert!(store.snapshot().event_records.is_empty());

        let mut dept = organization("dept-id", "missing-dept", "Engineering", true);
        dept.identity_source_id = Some("source-id".to_string());
        store.alter(|state| state.organizations.push(dept));

        IdentitySourceEventPostProcessor::process(&processor, &add)
            .await
            .unwrap();
        let snapshot = store.snapshot();
        assert_eq!(snapshot.users.len(), 1);
        assert_eq!(snapshot.users[0].username.as_deref(), Some("external-new"));
        assert_eq!(
            snapshot.organization_members[0].org_id.as_deref(),
            Some("dept-id")
        );
        assert_eq!(
            services.transactions.calls(),
            vec!["rollback".to_string(), "commit".to_string()]
        );
    }
}
