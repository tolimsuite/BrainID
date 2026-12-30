use std::collections::BTreeMap;
use std::future::Future;
use std::pin::Pin;
use std::sync::Arc;
use std::time::Instant;

use async_trait::async_trait;
use brainid_communal::constant::account_constants::ROOT_DEPT_ID;
use brainid_communal::entity::account::OrganizationEntity;
use brainid_communal::entity::identitysource::config::StrategyConfig;
use brainid_communal::entity::identitysource::{
    IdentitySourceEntity, IdentitySourceSyncHistoryEntity, IdentitySourceSyncRecordEntity,
};
use brainid_communal::enums::SyncStatus;
use brainid_communal::enums::TriggerType;
use brainid_communal::enums::account::OrganizationType;
use brainid_communal::enums::app::AppPolicySubjectType;
use brainid_communal::enums::identitysource::{IdentitySourceActionType, IdentitySourceObjectType};
use brainid_identity_source_all::brainid_identity_source_core::domain::Dept;
use brainid_identity_source_all::brainid_identity_source_core::processor::IdentitySourceSyncDeptPostProcessor;
use brainid_support::constant::{PATH_SEPARATOR, ROOT_DEPT_NAME, SYSTEM_DEFAULT_USER_NAME};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use chrono::{DateTime, Utc};
use rand::RngExt;
use rand::distr::Alphanumeric;
use uuid::Uuid;

use crate::processor::post_processor_base::IdentitySourcePostProcessorBase;
use crate::repository::{
    AppAccessPolicyRepository, OrganizationMemberRepository, OrganizationRepository,
};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SkipOrganization {
    pub organization: OrganizationEntity,
    pub action_type: IdentitySourceActionType,
    pub reason: String,
}

#[derive(Debug, Clone, Default)]
pub struct Statistics {
    pub create_organizations: Vec<OrganizationEntity>,
    pub update_organizations: Vec<OrganizationEntity>,
    pub delete_organizations: Vec<OrganizationEntity>,
    pub skip_organizations: Vec<SkipOrganization>,
}

#[derive(Debug, Clone)]
pub struct Modal {
    pub current: Option<OrganizationEntity>,
    pub third_party: Dept,
    pub children: Vec<Modal>,
}

impl Modal {
    pub fn is_new(&self) -> bool {
        self.current.is_none()
    }
}

pub struct DefaultIdentitySourceDeptPostProcessor {
    base: IdentitySourcePostProcessorBase,
    organization_repository: Arc<dyn OrganizationRepository>,
    organization_member_repository: Arc<dyn OrganizationMemberRepository>,
    app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
}

impl DefaultIdentitySourceDeptPostProcessor {
    pub fn new(
        base: IdentitySourcePostProcessorBase,
        organization_repository: Arc<dyn OrganizationRepository>,
        organization_member_repository: Arc<dyn OrganizationMemberRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
    ) -> Self {
        Self {
            base,
            organization_repository,
            organization_member_repository,
            app_access_policy_repository,
        }
    }

    async fn process_flow(
        &self,
        batch: &str,
        identity_source_id: &str,
        dept_list: &[Dept],
        start_time: DateTime<Utc>,
        trigger_type: TriggerType,
    ) -> Result<(), BrainIdException> {
        let history = IdentitySourceSyncHistoryEntity {
            base: BaseEntity {
                id: Some(Uuid::new_v4().to_string()),
                ..Default::default()
            },
            batch: Some(batch.to_string()),
            identity_source_id: Some(identity_source_id.to_string()),
            start_time: Some(start_time.with_timezone(&chrono::Local).naive_local()),
            object_type: Some(IdentitySourceObjectType::Organization),
            trigger_type: Some(trigger_type),
            status: Some(SyncStatus::Pending),
            ..Default::default()
        };
        let mut history = self.base.sync_history_repository.save(history).await?;
        let mut transaction = self.base.transaction_manager.begin().await?;
        let result = self
            .apply_changes(&mut history, identity_source_id, dept_list)
            .await;
        match result {
            Ok(()) => match transaction.commit().await {
                Ok(()) => Ok(()),
                Err(error) => {
                    self.log_failure(&error);
                    if let Err(rollback_error) = transaction.rollback().await {
                        self.log_failure(&rollback_error);
                    }
                    self.save_failed_history(history).await?;
                    Ok(())
                }
            },
            Err(error) => {
                self.log_failure(&error);
                transaction.rollback().await?;
                self.save_failed_history(history).await?;
                Ok(())
            }
        }
    }

    fn log_failure(&self, error: &BrainIdException) {
        tracing::error!(
            error = %error,
            "{}",
            Messages::get0("log.synchronizer.organization.process_failed")
        );
    }

    async fn save_failed_history(
        &self,
        mut history: IdentitySourceSyncHistoryEntity,
    ) -> Result<(), BrainIdException> {
        history.end_time = Some(chrono::Local::now().naive_local());
        history.status = Some(SyncStatus::Fail);
        self.base.sync_history_repository.save(history).await?;
        Ok(())
    }

    async fn apply_changes(
        &self,
        history: &mut IdentitySourceSyncHistoryEntity,
        identity_source_id: &str,
        dept_list: &[Dept],
    ) -> Result<(), BrainIdException> {
        let stopwatch = Instant::now();
        tracing::info!(
            "{}",
            Messages::get0("log.synchronizer.organization.processing")
        );
        let identity_source = self.base.get_identity_source(identity_source_id).await?;
        let mut strategy_config = self.base.get_strategy_config(identity_source_id).await?;
        let root_external_id = self.base.root_external_id(&identity_source)?;
        let dept_list: Vec<Dept> = dept_list
            .iter()
            .filter(|item| item.dept_id != root_external_id)
            .cloned()
            .collect();
        let mut statistics = Statistics::default();
        self.root_organization_handler(
            &identity_source,
            &dept_list,
            &mut strategy_config,
            &mut statistics,
        )
        .await?;
        self.children_organization_handler(
            &identity_source,
            &dept_list,
            &strategy_config,
            &mut statistics,
        )
        .await?;
        tracing::info!(
            "{}",
            Messages::get(
                "log.synchronizer.organization.process_finished",
                &[stopwatch.elapsed().as_millis().to_string()]
            )
        );
        history.updated_count = Some(statistics.update_organizations.len() as i32);
        history.created_count = Some(statistics.create_organizations.len() as i32);
        history.skipped_count = Some(statistics.skip_organizations.len() as i32);
        history.deleted_count = Some(statistics.delete_organizations.len() as i32);
        history.end_time = Some(chrono::Local::now().naive_local());
        history.status = Some(SyncStatus::Success);
        let saved = self
            .base
            .sync_history_repository
            .save(history.clone())
            .await?;
        *history = saved;
        self.save_sync_history_record(history.base.id.as_deref().unwrap_or_default(), &statistics)
            .await?;
        Ok(())
    }

    async fn root_organization_handler(
        &self,
        identity_source: &IdentitySourceEntity,
        dept_list: &[Dept],
        strategy_config: &mut StrategyConfig,
        statistics: &mut Statistics,
    ) -> Result<(), BrainIdException> {
        let target_id = strategy_config
            .organization
            .as_ref()
            .and_then(|organization| organization.target_id.clone())
            .filter(|target| !target.trim().is_empty());
        let Some(target_id) = target_id else {
            let target_id = Uuid::new_v4().to_string();
            let entity = self
                .create_root_organization(&target_id, identity_source, dept_list.is_empty())
                .await?;
            if !statistics.create_organizations.contains(&entity) {
                statistics.create_organizations.push(entity);
            }
            strategy_config.organization = Some(
                brainid_communal::entity::identitysource::config::Organization {
                    target_id: Some(target_id),
                },
            );
            let json = serde_json::to_string(strategy_config)
                .map_err(|error| BrainIdException::new(error.to_string()))?;
            self.base
                .identity_source_repository
                .update_strategy_config(
                    identity_source.base.id.as_deref().unwrap_or_default(),
                    &json,
                )
                .await?;
            return Ok(());
        };
        let root_external_id = self.base.root_external_id(identity_source)?;
        let existing = self.organization_repository.find_by_id(&target_id).await?;
        let Some(mut entity) = existing else {
            let created = self
                .create_root_organization(&target_id, identity_source, dept_list.is_empty())
                .await?;
            if !statistics.create_organizations.contains(&created) {
                statistics.create_organizations.push(created);
            }
            return Ok(());
        };
        if entity.leaf != Some(dept_list.is_empty())
            || entity.external_id.as_deref() != Some(root_external_id)
        {
            entity.leaf = Some(dept_list.is_empty());
            entity.external_id = Some(root_external_id.to_string());
            if !statistics.update_organizations.contains(&entity) {
                statistics.update_organizations.push(entity.clone());
            }
            self.organization_repository.save(entity).await?;
        }
        Ok(())
    }

    async fn children_organization_handler(
        &self,
        identity_source: &IdentitySourceEntity,
        dept_list: &[Dept],
        strategy_config: &StrategyConfig,
        statistics: &mut Statistics,
    ) -> Result<(), BrainIdException> {
        let identity_source_id = identity_source.base.id.as_deref().unwrap_or_default();
        let organization_list = self
            .organization_repository
            .find_by_identity_source_id(identity_source_id)
            .await?;
        let target_id = strategy_config
            .organization
            .as_ref()
            .and_then(|organization| organization.target_id.as_deref());
        let parent = match target_id {
            Some(target) => self.organization_repository.find_by_id(target).await?,
            None => None,
        };
        let Some(parent) = parent else {
            let message = Messages::get0("error.synchronizer.organization.parent_missing");
            tracing::error!("{message}");
            return Err(BrainIdException::new(message));
        };
        let modals = Self::build_modal(dept_list, &organization_list);
        let mut create_set: Vec<OrganizationEntity> = Vec::new();
        let mut update_set: Vec<OrganizationEntity> = Vec::new();
        let mut skip_set: Vec<SkipOrganization> = Vec::new();
        self.build_entity(
            parent.clone(),
            identity_source_id,
            &modals,
            &mut create_set,
            &mut update_set,
            &mut skip_set,
        )
        .await?;
        if !create_set.is_empty() {
            self.organization_repository
                .batch_save(create_set.clone())
                .await?;
            statistics.create_organizations.extend(create_set);
        }
        if !update_set.is_empty() {
            self.organization_repository
                .batch_update(update_set.clone())
                .await?;
            statistics.update_organizations.extend(update_set);
        }
        let third_party_dept_ids = Self::get_dept_ids(dept_list);
        let root_external_id = self.base.root_external_id(identity_source)?;
        let mut delete_organizations: Vec<OrganizationEntity> = Vec::new();
        for organization in &organization_list {
            let external_id = organization.external_id.as_deref();
            let present = external_id
                .is_some_and(|external| third_party_dept_ids.iter().any(|id| id == external));
            if present || external_id == Some(root_external_id) {
                continue;
            }
            if !delete_organizations.contains(organization) {
                delete_organizations.push(organization.clone());
            }
        }
        if !delete_organizations.is_empty() {
            let delete_ids: Vec<String> = delete_organizations
                .iter()
                .filter_map(|organization| organization.base.id.clone())
                .collect();
            self.organization_member_repository
                .delete_all_by_org_id_in(delete_ids.clone())
                .await?;
            self.app_access_policy_repository
                .delete_all_by_subject_id_in_and_subject_type(
                    delete_ids.clone(),
                    AppPolicySubjectType::Organization,
                )
                .await?;
            self.organization_repository
                .delete_all_by_id(delete_ids)
                .await?;
            statistics.delete_organizations.extend(delete_organizations);
        }
        statistics.skip_organizations.extend(skip_set);
        Ok(())
    }

    fn get_dept_ids(dept_list: &[Dept]) -> Vec<String> {
        let mut ids: Vec<String> = Vec::new();
        for dept in dept_list {
            if !ids.contains(&dept.dept_id) {
                ids.push(dept.dept_id.clone());
            }
        }
        for dept in dept_list {
            if !dept.children.is_empty() {
                let children = Self::get_dept_ids(&dept.children);
                for id in children {
                    if !ids.contains(&id) {
                        ids.push(id);
                    }
                }
            }
        }
        ids
    }

    fn build_entity<'a>(
        &'a self,
        parent: OrganizationEntity,
        identity_source_id: &'a str,
        modals: &'a [Modal],
        create_set: &'a mut Vec<OrganizationEntity>,
        update_set: &'a mut Vec<OrganizationEntity>,
        skip_set: &'a mut Vec<SkipOrganization>,
    ) -> Pin<Box<dyn Future<Output = Result<(), BrainIdException>> + Send + 'a>> {
        Box::pin(async move {
            for modal in modals {
                let third_party = &modal.third_party;
                let identity_source = self.base.get_identity_source(identity_source_id).await?;
                if modal.is_new() {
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
                        name: third_party.name.clone(),
                        code: Some(random_code()),
                        r#type: Some(OrganizationType::Department),
                        parent_id: parent.base.id.clone(),
                        path: Some(format!(
                            "{}{PATH_SEPARATOR}{}",
                            parent.path.as_deref().unwrap_or("null"),
                            entity_id
                        )),
                        display_path: Some(format!(
                            "{}{PATH_SEPARATOR}{}",
                            parent.display_path.as_deref().unwrap_or("null"),
                            third_party.name.as_deref().unwrap_or("null")
                        )),
                        external_id: Some(third_party.dept_id.clone()),
                        data_origin: Some(
                            self.base
                                .data_origin(&identity_source)?
                                .get_type()
                                .to_string(),
                        ),
                        identity_source_id: Some(identity_source_id.to_string()),
                        order: third_party.order,
                        leaf: Some(modal.children.is_empty()),
                        enabled: Some(true),
                        custom_fields: None,
                    };
                    if !create_set.contains(&entity) {
                        create_set.push(entity.clone());
                    }
                    if !modal.children.is_empty() {
                        self.build_entity(
                            entity,
                            identity_source_id,
                            &modal.children,
                            create_set,
                            update_set,
                            skip_set,
                        )
                        .await?;
                    }
                } else {
                    let Some(mut current) = modal.current.clone() else {
                        continue;
                    };
                    if !self.equals_organization(modal, &parent) {
                        current.name = third_party.name.clone();
                        current.order = third_party.order;
                        current.parent_id = parent.base.id.clone();
                        current.path = Some(format!(
                            "{}{PATH_SEPARATOR}{}",
                            parent.path.as_deref().unwrap_or("null"),
                            current.base.id.as_deref().unwrap_or("null")
                        ));
                        current.display_path = Some(format!(
                            "{}{PATH_SEPARATOR}{}",
                            parent.display_path.as_deref().unwrap_or("null"),
                            third_party.name.as_deref().unwrap_or("null")
                        ));
                        current.external_id = Some(third_party.dept_id.clone());
                        current.leaf = Some(modal.children.is_empty());
                        current.base.update_by = Some(SYSTEM_DEFAULT_USER_NAME.to_string());
                        current.base.update_time = Some(chrono::Local::now().naive_local());
                        if !update_set.contains(&current) {
                            update_set.push(current.clone());
                        }
                    } else {
                        skip_set.push(SkipOrganization {
                            organization: current.clone(),
                            action_type: IdentitySourceActionType::Update,
                            reason: Messages::get0(
                                "error.synchronizer.record.organization_consistent",
                            ),
                        });
                    }
                    if !modal.children.is_empty() {
                        self.build_entity(
                            current,
                            identity_source_id,
                            &modal.children,
                            create_set,
                            update_set,
                            skip_set,
                        )
                        .await?;
                    }
                }
            }
            Ok(())
        })
    }

    fn equals_organization(&self, modal: &Modal, parent: &OrganizationEntity) -> bool {
        let third_party = &modal.third_party;
        let Some(current) = modal.current.as_ref() else {
            return false;
        };
        third_party.name == current.name
            && parent.base.id == current.parent_id
            && Some(format!(
                "{}{PATH_SEPARATOR}{}",
                parent.path.as_deref().unwrap_or("null"),
                current.base.id.as_deref().unwrap_or("null")
            )) == current.path
            && Some(format!(
                "{}{PATH_SEPARATOR}{}",
                parent.display_path.as_deref().unwrap_or("null"),
                third_party.name.as_deref().unwrap_or("null")
            )) == current.display_path
            && Some(modal.children.is_empty()) == current.leaf
            && third_party.order == current.order
    }

    fn build_modal(dept_list: &[Dept], list: &[OrganizationEntity]) -> Vec<Modal> {
        if dept_list.is_empty() {
            return Vec::new();
        }
        let mut map: BTreeMap<String, OrganizationEntity> = BTreeMap::new();
        for organization in list {
            if let Some(external_id) = &organization.external_id {
                map.insert(external_id.clone(), organization.clone());
            }
        }
        let mut modals = Vec::new();
        for dept in dept_list {
            let current = map.get(&dept.dept_id).cloned();
            let children = Self::build_modal(&dept.children, list);
            modals.push(Modal {
                current,
                third_party: dept.clone(),
                children,
            });
        }
        modals
    }

    async fn create_root_organization(
        &self,
        id: &str,
        identity_source: &IdentitySourceEntity,
        is_leaf: bool,
    ) -> Result<OrganizationEntity, BrainIdException> {
        let name = identity_source.name.clone();
        let entity = OrganizationEntity {
            base: BaseEntity {
                id: Some(id.to_string()),
                create_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
                create_time: Some(chrono::Local::now().naive_local()),
                update_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
                update_time: Some(chrono::Local::now().naive_local()),
                ..Default::default()
            },
            name: name.clone(),
            code: Some(random_code()),
            r#type: Some(OrganizationType::Department),
            parent_id: Some(ROOT_DEPT_ID.to_string()),
            path: Some(format!(
                "{PATH_SEPARATOR}{ROOT_DEPT_ID}{PATH_SEPARATOR}{id}"
            )),
            display_path: Some(format!(
                "{PATH_SEPARATOR}{ROOT_DEPT_NAME}{PATH_SEPARATOR}{}",
                name.as_deref().unwrap_or("null")
            )),
            external_id: Some(self.base.root_external_id(identity_source)?.to_string()),
            data_origin: Some(
                self.base
                    .data_origin(identity_source)?
                    .get_type()
                    .to_string(),
            ),
            identity_source_id: identity_source.base.id.clone(),
            order: None,
            leaf: Some(is_leaf),
            enabled: Some(true),
            custom_fields: None,
        };
        self.organization_repository.save(entity).await
    }

    async fn save_sync_history_record(
        &self,
        history_id: &str,
        statistics: &Statistics,
    ) -> Result<(), BrainIdException> {
        self.save_organization_records(
            history_id,
            statistics.create_organizations.iter(),
            IdentitySourceActionType::Insert,
            SyncStatus::Success,
            None,
        )
        .await?;
        self.save_organization_records(
            history_id,
            statistics.update_organizations.iter(),
            IdentitySourceActionType::Update,
            SyncStatus::Success,
            None,
        )
        .await?;
        self.save_organization_records(
            history_id,
            statistics.delete_organizations.iter(),
            IdentitySourceActionType::Delete,
            SyncStatus::Success,
            None,
        )
        .await?;
        let skip_records: Vec<IdentitySourceSyncRecordEntity> = statistics
            .skip_organizations
            .iter()
            .map(|skip| {
                build_record(
                    history_id,
                    &skip.organization,
                    skip.action_type,
                    SyncStatus::Skip,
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

    async fn save_organization_records<'a>(
        &self,
        history_id: &str,
        organizations: impl Iterator<Item = &'a OrganizationEntity>,
        action_type: IdentitySourceActionType,
        status: SyncStatus,
        desc: Option<String>,
    ) -> Result<(), BrainIdException> {
        let records: Vec<IdentitySourceSyncRecordEntity> = organizations
            .map(|organization| {
                build_record(history_id, organization, action_type, status, desc.clone())
            })
            .collect();
        self.base.sync_record_repository.batch_save(records).await?;
        Ok(())
    }
}

#[async_trait]
impl IdentitySourceSyncDeptPostProcessor for DefaultIdentitySourceDeptPostProcessor {
    async fn process(
        &self,
        batch: &str,
        identity_source_id: &str,
        dept_list: &[Dept],
        start_time: DateTime<Utc>,
        trigger_type: TriggerType,
    ) -> Result<(), BrainIdException> {
        self.process_flow(
            batch,
            identity_source_id,
            dept_list,
            start_time,
            trigger_type,
        )
        .await
    }
}

fn random_code() -> String {
    rand::rng()
        .sample_iter(Alphanumeric)
        .take(7)
        .map(char::from)
        .collect()
}

fn build_record(
    history_id: &str,
    organization: &OrganizationEntity,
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
        object_id: organization.base.id.clone(),
        object_name: organization.name.clone(),
        object_type: Some(IdentitySourceObjectType::Organization),
        status: Some(status),
        desc,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_communal::enums::identitysource::IdentitySourceProvider;

    use crate::test_support::{TestServices, TestStore, organization, test_source};

    fn source() -> IdentitySourceEntity {
        let mut source = test_source("source-id", IdentitySourceProvider::Dingtalk);
        source.name = Some("DingTalk".to_string());
        source
    }

    async fn setup(services: &TestServices) -> Arc<TestStore> {
        let store = services.store.clone();
        let mut root = organization("target-id", "1", "DingTalk", true);
        root.identity_source_id = Some("source-id".to_string());
        store.alter(|state| {
            state.identity_sources.push(source());
            state.organizations.push(root);
        });
        store
    }

    fn dept(id: &str, parent_id: &str, name: &str) -> Dept {
        Dept {
            dept_id: id.to_string(),
            parent_id: Some(parent_id.to_string()),
            name: Some(name.to_string()),
            order: Some(2),
            children: Vec::new(),
        }
    }

    #[tokio::test]
    async fn stale_department_cleanup_removes_references_before_organization() {
        let services = TestServices::new(TestStore::new());
        let store = setup(&services).await;
        let mut stale = organization("stale-id", "stale-external", "Stale", true);
        stale.identity_source_id = Some("source-id".to_string());
        store.alter(|state| state.organizations.push(stale));
        let processor = services.dept_processor();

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

        let snapshot = store.snapshot();
        assert_eq!(
            snapshot.deleted_org_member_org_ids,
            vec![vec!["stale-id".to_string()]]
        );
        assert_eq!(
            snapshot.access_policy_deletions,
            vec![(
                vec!["stale-id".to_string()],
                AppPolicySubjectType::Organization
            )]
        );
        assert_eq!(snapshot.deleted_org_ids, vec![vec!["stale-id".to_string()]]);
        assert_eq!(services.transactions.calls(), vec!["commit".to_string()]);
        let history = snapshot.histories.last().unwrap();
        assert_eq!(history.status, Some(SyncStatus::Success));
        assert_eq!(history.deleted_count, Some(1));
    }

    #[tokio::test]
    async fn creates_and_persists_root_organization_when_strategy_has_no_target() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        let mut source = source();
        source.strategy_config.as_mut().unwrap().organization = None;
        store.alter(|state| state.identity_sources.push(source));
        let processor = services.dept_processor();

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

        let snapshot = store.snapshot();
        assert_eq!(snapshot.strategy_updates.len(), 1);
        let updated: StrategyConfig =
            serde_json::from_str(&snapshot.strategy_updates[0].1).unwrap();
        let target_id = updated
            .organization
            .as_ref()
            .unwrap()
            .target_id
            .clone()
            .unwrap();
        assert!(!target_id.is_empty());
        let root = snapshot
            .organizations
            .iter()
            .find(|organization| organization.base.id.as_deref() == Some(target_id.as_str()))
            .unwrap();
        assert_eq!(root.parent_id.as_deref(), Some("root"));
        assert_eq!(root.name.as_deref(), Some("DingTalk"));
        assert_eq!(
            root.path.as_deref(),
            Some(format!("/root/{target_id}").as_str())
        );
        assert_eq!(root.display_path.as_deref(), Some("/BrainID/DingTalk"));
        assert_eq!(root.external_id.as_deref(), Some("1"));
        assert_eq!(root.leaf, Some(true));
        assert_eq!(root.r#type, Some(OrganizationType::Department));
        assert_eq!(root.identity_source_id.as_deref(), Some("source-id"));
        assert_eq!(root.data_origin.as_deref(), Some("dingtalk"));
        assert_eq!(root.enabled, Some(true));
        let history = snapshot.histories.last().unwrap();
        assert_eq!(history.created_count, Some(1));
        assert_eq!(history.status, Some(SyncStatus::Success));
        assert_eq!(services.transactions.calls(), vec!["commit".to_string()]);
    }

    #[tokio::test]
    async fn updates_root_leaf_and_creates_child_departments() {
        let services = TestServices::new(TestStore::new());
        let store = setup(&services).await;
        let processor = services.dept_processor();
        let dept = dept("dept-id", "1", "Engineering");

        processor
            .process(
                "batch-id",
                "source-id",
                std::slice::from_ref(&dept),
                Utc::now(),
                TriggerType::Manual,
            )
            .await
            .unwrap();

        let snapshot = store.snapshot();
        let root = snapshot
            .organizations
            .iter()
            .find(|organization| organization.base.id.as_deref() == Some("target-id"))
            .unwrap();
        assert_eq!(root.leaf, Some(false));
        let created = snapshot
            .organizations
            .iter()
            .find(|organization| organization.external_id.as_deref() == Some("dept-id"))
            .unwrap();
        assert_eq!(created.name.as_deref(), Some("Engineering"));
        assert_eq!(created.parent_id.as_deref(), Some("target-id"));
        assert_eq!(created.order, Some(2));
        assert_eq!(created.leaf, Some(true));
        assert_eq!(created.identity_source_id.as_deref(), Some("source-id"));
        assert_eq!(created.data_origin.as_deref(), Some("dingtalk"));
        assert_eq!(created.display_path.as_deref(), Some("/1/Engineering"));
        let created_id = created.base.id.clone().unwrap();
        assert_eq!(
            created.path.as_deref(),
            Some(format!("/root/target-id/{created_id}").as_str())
        );
        let history = snapshot.histories.last().unwrap();
        assert_eq!(history.updated_count, Some(1));
        assert_eq!(history.created_count, Some(1));
        assert_eq!(snapshot.sync_records.len(), 2);
        assert_eq!(services.transactions.calls(), vec!["commit".to_string()]);
    }

    #[tokio::test]
    async fn skips_consistent_departments_and_updates_changed_children() {
        let services = TestServices::new(TestStore::new());
        let store = setup(&services).await;
        let mut child = organization("child-id", "dept-id", "Engineering", true);
        child.parent_id = Some("target-id".to_string());
        child.path = Some("/root/target-id/child-id".to_string());
        child.display_path = Some("/1/Engineering".to_string());
        child.order = Some(2);
        child.identity_source_id = Some("source-id".to_string());
        store.alter(|state| state.organizations.push(child));
        let processor = services.dept_processor();
        let dept = dept("dept-id", "1", "Engineering");

        processor
            .process(
                "batch-id",
                "source-id",
                std::slice::from_ref(&dept),
                Utc::now(),
                TriggerType::Manual,
            )
            .await
            .unwrap();
        let snapshot = store.snapshot();
        assert_eq!(snapshot.sync_records.len(), 2);
        assert_eq!(
            snapshot
                .sync_records
                .iter()
                .filter(|record| record.status == Some(SyncStatus::Skip))
                .count(),
            1
        );
        assert_eq!(
            snapshot
                .sync_records
                .iter()
                .filter(|record| record.status == Some(SyncStatus::Success))
                .count(),
            1
        );

        let store2 = TestStore::new();
        let services2 = TestServices::new(store2.clone());
        let _ = setup(&services2).await;
        let mut child2 = organization("child-id", "dept-id", "Old Name", true);
        child2.parent_id = Some("target-id".to_string());
        child2.path = Some("/root/target-id/child-id".to_string());
        child2.display_path = Some("/1/Old Name".to_string());
        child2.order = Some(1);
        child2.identity_source_id = Some("source-id".to_string());
        store2.alter(|state| state.organizations.push(child2));
        let processor2 = services2.dept_processor();
        processor2
            .process(
                "batch-id",
                "source-id",
                std::slice::from_ref(&dept),
                Utc::now(),
                TriggerType::Manual,
            )
            .await
            .unwrap();
        let snapshot2 = store2.snapshot();
        let updated = snapshot2
            .organizations
            .iter()
            .find(|organization| organization.base.id.as_deref() == Some("child-id"))
            .unwrap();
        assert_eq!(updated.name.as_deref(), Some("Engineering"));
        assert_eq!(updated.order, Some(2));
        assert_eq!(updated.display_path.as_deref(), Some("/1/Engineering"));
        let history2 = snapshot2.histories.last().unwrap();
        assert_eq!(history2.updated_count, Some(2));
    }

    #[tokio::test]
    async fn failure_rolls_back_and_marks_history_failed() {
        let services = TestServices::new(TestStore::new());
        let store = services.store.clone();
        let processor = services.dept_processor();
        let result = processor
            .process("batch-id", "source-id", &[], Utc::now(), TriggerType::Job)
            .await;
        assert!(result.is_ok());
        let snapshot = store.snapshot();
        assert_eq!(services.transactions.calls(), vec!["rollback".to_string()]);
        let history = snapshot.histories.last().unwrap();
        assert_eq!(history.status, Some(SyncStatus::Fail));
        assert!(history.end_time.is_some());
    }
}
