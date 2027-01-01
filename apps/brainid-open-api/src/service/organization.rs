use async_trait::async_trait;
use brainid_communal::entity::account::OrganizationEntity;
use brainid_communal::enums::account::CustomFieldScope;
use brainid_communal::enums::app::OpenApiScope;
use brainid_communal::validation::ValidationViolation;
use brainid_core::custom_field::{
    CustomFieldDefinition, serialize_custom_fields, validate_and_merge_custom_fields,
};
use brainid_support::repository::page::PageModel;
use uuid::Uuid;

use crate::access_context::AccessContext;
use crate::api_models::organization::{
    OrganizationChildResult, OrganizationCreateParam, OrganizationResult, OrganizationUpdateParam,
};
use crate::api_models::page::{OpenApiPage, pagination};
use crate::converters::{
    org_create_param_to_entity, org_update_param_to_entity, organization_to_result,
    organizations_to_child_results,
};
use crate::error::{ServiceError, ServiceResult};
use crate::service::Paged;
use crate::status::OpenApiStatus;

#[async_trait]
pub trait OrganizationStore: Send + Sync {
    async fn find_by_id(&self, id: &str) -> Result<Option<OrganizationEntity>, sqlx::Error>;
    async fn code_exists(&self, code: &str) -> Result<bool, sqlx::Error>;
    async fn insert(&self, entity: &OrganizationEntity) -> Result<(), sqlx::Error>;
    async fn update(&self, entity: &OrganizationEntity) -> Result<(), sqlx::Error>;
    async fn update_leaf(&self, id: &str, leaf: bool) -> Result<(), sqlx::Error>;
    async fn update_status(&self, id: &str, enabled: bool) -> Result<(), sqlx::Error>;
    async fn delete_by_id(&self, id: &str) -> Result<(), sqlx::Error>;
    async fn find_by_parent_id(
        &self,
        parent_id: &str,
    ) -> Result<Vec<OrganizationEntity>, sqlx::Error>;
    async fn find_by_parent_id_paged(
        &self,
        parent_id: &str,
        offset: i64,
        limit: i64,
    ) -> Result<Paged<OrganizationEntity>, sqlx::Error>;
    async fn count_members_in_subtree(&self, org_id: &str) -> Result<i64, sqlx::Error>;
    async fn find_by_external_id(
        &self,
        external_id: &str,
    ) -> Result<Option<OrganizationEntity>, sqlx::Error>;
    async fn load_custom_field_definitions(
        &self,
        scope: CustomFieldScope,
    ) -> Result<Vec<CustomFieldDefinition>, sqlx::Error>;
}

fn custom_fields_validation_error() -> ServiceError {
    ServiceError::Validation(vec![ValidationViolation::new(
        "customFields",
        "validation.open_api.custom_fields_invalid",
    )])
}

pub struct OrganizationService<'a> {
    pub store: &'a dyn OrganizationStore,
    pub access: &'a dyn AccessContext,
}

impl OrganizationService<'_> {
    pub async fn create_org(&self, param: &OrganizationCreateParam) -> ServiceResult<()> {
        self.access
            .require_scope(OpenApiScope::OrganizationWrite)
            .await?;
        let definitions = self
            .store
            .load_custom_field_definitions(CustomFieldScope::Organization)
            .await?;
        let custom_fields = validate_and_merge_custom_fields(
            None,
            param.custom_fields.as_ref(),
            &definitions,
            true,
        )
        .map_err(|_| custom_fields_validation_error())?;
        let mut entity = org_create_param_to_entity(param);
        entity.custom_fields = Some(custom_fields);
        let parent_id = param.parent_id.clone().unwrap_or_default();
        let parent = self
            .store
            .find_by_id(&parent_id)
            .await?
            .ok_or(OpenApiStatus::DepartmentNotExist)?;
        let parent_key = parent
            .base
            .id
            .as_deref()
            .filter(|value| !value.is_empty())
            .unwrap_or(&parent_id)
            .to_string();
        self.access
            .require_organization_allowed(&parent_key)
            .await?;
        let id = Uuid::new_v4().to_string();
        entity.base.id = Some(id.clone());
        let name = entity.name.clone().unwrap_or_default();
        let parent_path = parent.path.as_deref().unwrap_or_default();
        let parent_display_path = parent.display_path.as_deref().unwrap_or_default();
        entity.display_path = Some(if parent_path.is_empty() {
            format!("/{name}")
        } else {
            format!("{parent_display_path}/{name}")
        });
        entity.path = Some(if parent_path.is_empty() {
            format!("/{id}")
        } else {
            format!("{parent_path}/{id}")
        });
        let normalized_code = param
            .code
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .map(str::to_string)
            .unwrap_or_else(|| Uuid::new_v4().simple().to_string());
        entity.code = Some(normalized_code.clone());
        if self.store.code_exists(&normalized_code).await? {
            return Err(OpenApiStatus::InvalidParameter.into());
        }
        if let Err(error) = self.store.insert(&entity).await {
            if let sqlx::Error::Database(db_error) = &error
                && db_error.is_unique_violation()
            {
                return Err(OpenApiStatus::InvalidParameter.into());
            }
            return Err(error.into());
        }
        if parent.leaf == Some(true) {
            self.store.update_leaf(&parent_key, false).await?;
        }
        Ok(())
    }

    pub async fn update_org(&self, param: &OrganizationUpdateParam) -> ServiceResult<()> {
        self.access
            .require_scope(OpenApiScope::OrganizationWrite)
            .await?;
        let organization = org_update_param_to_entity(param);
        let id = param.id.clone().unwrap_or_default();
        let Some(mut entity) = self.store.find_by_id(&id).await? else {
            return Err(OpenApiStatus::DepartmentNotExist.into());
        };
        let entity_id = entity
            .base
            .id
            .clone()
            .filter(|value| !value.is_empty())
            .unwrap_or_else(|| id.clone());
        self.access.require_organization_allowed(&entity_id).await?;
        if param.custom_fields.is_some() {
            let definitions = self
                .store
                .load_custom_field_definitions(CustomFieldScope::Organization)
                .await?;
            let existing_raw = entity.custom_fields.as_ref().map(serialize_custom_fields);
            let merged = validate_and_merge_custom_fields(
                existing_raw.as_deref(),
                param.custom_fields.as_ref(),
                &definitions,
                true,
            )
            .map_err(|_| custom_fields_validation_error())?;
            entity.custom_fields = Some(merged);
        }
        let name = param.name.clone().unwrap_or_default();
        if entity.name.as_deref() != Some(name.as_str()) {
            entity.display_path = Some(get_new_display_path(
                &id,
                &name,
                entity.path.as_deref().unwrap_or_default(),
                entity.display_path.as_deref().unwrap_or_default(),
            ));
            if entity.leaf != Some(true) {
                self.recursive_update_display_path(&entity_id, &id, &name)
                    .await?;
            }
        }
        if organization.name.is_some() {
            entity.name = organization.name;
        }
        if organization.r#type.is_some() {
            entity.r#type = organization.r#type;
        }
        if organization.order.is_some() {
            entity.order = organization.order;
        }
        if organization.enabled.is_some() {
            entity.enabled = organization.enabled;
        }
        if organization.base.remark.is_some() {
            entity.base.remark = organization.base.remark;
        }
        self.store.update(&entity).await?;
        Ok(())
    }

    async fn recursive_update_display_path(
        &self,
        parent_id: &str,
        id: &str,
        name: &str,
    ) -> ServiceResult<()> {
        let mut stack = vec![parent_id.to_string()];
        while let Some(current_parent) = stack.pop() {
            let children = self.store.find_by_parent_id(&current_parent).await?;
            for mut child in children {
                child.display_path = Some(get_new_display_path(
                    id,
                    name,
                    child.path.as_deref().unwrap_or_default(),
                    child.display_path.as_deref().unwrap_or_default(),
                ));
                let child_id = child.base.id.clone().unwrap_or_default();
                let is_leaf = child.leaf == Some(true);
                self.store.update(&child).await?;
                if !is_leaf {
                    stack.push(child_id);
                }
            }
        }
        Ok(())
    }

    pub async fn update_status(&self, id: &str, enabled: bool) -> ServiceResult<()> {
        self.access
            .require_scope(OpenApiScope::OrganizationWrite)
            .await?;
        self.store
            .find_by_id(id)
            .await?
            .ok_or(OpenApiStatus::DepartmentNotExist)?;
        self.access.require_organization_allowed(id).await?;
        self.store.update_status(id, enabled).await?;
        Ok(())
    }

    pub async fn delete_org(&self, id: &str) -> ServiceResult<()> {
        self.access
            .require_scope(OpenApiScope::OrganizationWrite)
            .await?;
        let Some(entity) = self.store.find_by_id(id).await? else {
            return Err(OpenApiStatus::DepartmentNotExist.into());
        };
        self.access.require_organization_allowed(id).await?;
        let children = self.store.find_by_parent_id(id).await?;
        if !children.is_empty() {
            return Err(OpenApiStatus::DepartmentHasSubDepartment.into());
        }
        if self.store.count_members_in_subtree(id).await? > 0 {
            return Err(OpenApiStatus::DepartmentHasUser.into());
        }
        self.store.delete_by_id(id).await?;
        if let Some(parent_id) = entity.parent_id.as_deref() {
            let siblings = self.store.find_by_parent_id(parent_id).await?;
            if siblings.is_empty() && parent_id != brainid_support::constant::ROOT_NODE {
                self.store.update_leaf(parent_id, true).await?;
            }
        }
        Ok(())
    }

    pub async fn get_organization_by_id(&self, id: &str) -> ServiceResult<OrganizationResult> {
        self.access
            .require_scope(OpenApiScope::OrganizationRead)
            .await?;
        let entity = self
            .store
            .find_by_id(id)
            .await?
            .ok_or(OpenApiStatus::DepartmentNotExist)?;
        self.access.require_organization_allowed(id).await?;
        Ok(organization_to_result(&entity))
    }

    pub async fn get_child_organization(
        &self,
        parent_id: &str,
        page: &PageModel,
    ) -> ServiceResult<OpenApiPage<OrganizationChildResult>> {
        self.access
            .require_scope(OpenApiScope::OrganizationRead)
            .await?;
        self.store
            .find_by_id(parent_id)
            .await?
            .ok_or(OpenApiStatus::DepartmentNotExist)?;
        self.access.require_organization_allowed(parent_id).await?;
        let offset = i64::from(page.current_index()) * i64::from(page.page_size);
        let paged = self
            .store
            .find_by_parent_id_paged(parent_id, offset, i64::from(page.page_size))
            .await?;
        let list = organizations_to_child_results(&paged.items);
        Ok(OpenApiPage::of(
            list,
            pagination(paged.total, page.current, page.page_size),
        ))
    }

    pub async fn get_organization_id_by_external_id(
        &self,
        external_id: &str,
    ) -> ServiceResult<String> {
        self.access
            .require_scope(OpenApiScope::OrganizationRead)
            .await?;
        let organization = self
            .store
            .find_by_external_id(external_id)
            .await?
            .ok_or(OpenApiStatus::DepartmentNotExist)?;
        let id = organization.base.id.clone().unwrap_or_default();
        self.access.require_organization_allowed(&id).await?;
        Ok(id)
    }
}

fn legacy_split_path(value: &str) -> Vec<&str> {
    if value.is_empty() {
        return vec![""];
    }
    let mut parts: Vec<&str> = value.split('/').collect();
    while parts.len() > 1 && parts.last() == Some(&"") {
        parts.pop();
    }
    parts
}

pub fn get_new_display_path(id: &str, name: &str, path: &str, display_path: &str) -> String {
    let path_ids = legacy_split_path(path);
    let path_names = legacy_split_path(display_path);
    let mut entries: Vec<(String, String)> = Vec::new();
    if path_ids.len() == path_names.len() {
        for index in 1..path_names.len() {
            let key = path_ids[index].to_string();
            let value = path_names[index].to_string();
            if let Some(entry) = entries.iter_mut().find(|(existing, _)| *existing == key) {
                entry.1 = value;
            } else {
                entries.push((key, value));
            }
        }
    }
    if let Some(entry) = entries.iter_mut().find(|(existing, _)| existing == id) {
        entry.1 = name.to_string();
    } else {
        entries.push((id.to_string(), name.to_string()));
    }
    let mut display = String::new();
    for (_, value) in entries {
        display.push('/');
        display.push_str(&value);
    }
    display
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use brainid_communal::entity::app::AppEntity;
    use brainid_support::repository::base::BaseEntity;

    use super::*;
    use crate::access_context::StaticAccessContext;
    use brainid_communal::enums::account::OrganizationType;

    fn app(scopes: &[&str]) -> AppEntity {
        AppEntity {
            base: BaseEntity {
                id: Some("app-1".to_string()),
                ..BaseEntity::default()
            },
            client_id: Some("client-1".to_string()),
            open_api_scopes: scopes.iter().map(|value| (*value).to_string()).collect(),
            open_api_organization_ids: vec!["org-1".to_string()],
            ..AppEntity::default()
        }
    }

    fn read_write(app_scopes: &[&str], allowed: &[&str]) -> StaticAccessContext {
        StaticAccessContext::authenticated(app(app_scopes)).with_allowed(allowed)
    }

    #[derive(Default)]
    struct FakeStore {
        organizations: Mutex<Vec<OrganizationEntity>>,
        inserted: Mutex<Vec<OrganizationEntity>>,
        updated: Mutex<Vec<OrganizationEntity>>,
        deleted: Mutex<Vec<String>>,
        leaf_updates: Mutex<Vec<(String, bool)>>,
        status_updates: Mutex<Vec<(String, bool)>>,
        parent_find_calls: Mutex<Vec<String>>,
        paged_result: Mutex<Option<Paged<OrganizationEntity>>>,
        paged_calls: Mutex<Vec<(String, i64, i64)>>,
        member_count: Mutex<i64>,
        find_calls: Mutex<Vec<String>>,
        custom_field_definitions: Mutex<Vec<CustomFieldDefinition>>,
    }

    #[async_trait]
    impl OrganizationStore for FakeStore {
        async fn find_by_id(&self, id: &str) -> Result<Option<OrganizationEntity>, sqlx::Error> {
            self.find_calls.lock().unwrap().push(id.to_string());
            Ok(self
                .organizations
                .lock()
                .unwrap()
                .iter()
                .find(|organization| organization.base.id.as_deref() == Some(id))
                .cloned())
        }

        async fn code_exists(&self, code: &str) -> Result<bool, sqlx::Error> {
            Ok(self
                .organizations
                .lock()
                .unwrap()
                .iter()
                .any(|organization| {
                    organization
                        .code
                        .as_deref()
                        .is_some_and(|existing| existing.eq_ignore_ascii_case(code))
                }))
        }

        async fn insert(&self, entity: &OrganizationEntity) -> Result<(), sqlx::Error> {
            self.inserted.lock().unwrap().push(entity.clone());
            self.organizations.lock().unwrap().push(entity.clone());
            Ok(())
        }

        async fn update(&self, entity: &OrganizationEntity) -> Result<(), sqlx::Error> {
            self.updated.lock().unwrap().push(entity.clone());
            let mut organizations = self.organizations.lock().unwrap();
            if let Some(existing) = organizations
                .iter_mut()
                .find(|organization| organization.base.id == entity.base.id)
            {
                *existing = entity.clone();
            }
            Ok(())
        }

        async fn update_leaf(&self, id: &str, leaf: bool) -> Result<(), sqlx::Error> {
            self.leaf_updates
                .lock()
                .unwrap()
                .push((id.to_string(), leaf));
            if let Some(entity) = self
                .organizations
                .lock()
                .unwrap()
                .iter_mut()
                .find(|organization| organization.base.id.as_deref() == Some(id))
            {
                entity.leaf = Some(leaf);
            }
            Ok(())
        }

        async fn update_status(&self, id: &str, enabled: bool) -> Result<(), sqlx::Error> {
            self.status_updates
                .lock()
                .unwrap()
                .push((id.to_string(), enabled));
            Ok(())
        }

        async fn delete_by_id(&self, id: &str) -> Result<(), sqlx::Error> {
            self.deleted.lock().unwrap().push(id.to_string());
            self.organizations
                .lock()
                .unwrap()
                .retain(|organization| organization.base.id.as_deref() != Some(id));
            Ok(())
        }

        async fn find_by_parent_id(
            &self,
            parent_id: &str,
        ) -> Result<Vec<OrganizationEntity>, sqlx::Error> {
            self.parent_find_calls
                .lock()
                .unwrap()
                .push(parent_id.to_string());
            Ok(self
                .organizations
                .lock()
                .unwrap()
                .iter()
                .filter(|organization| organization.parent_id.as_deref() == Some(parent_id))
                .cloned()
                .collect())
        }

        async fn find_by_parent_id_paged(
            &self,
            parent_id: &str,
            offset: i64,
            limit: i64,
        ) -> Result<Paged<OrganizationEntity>, sqlx::Error> {
            self.paged_calls
                .lock()
                .unwrap()
                .push((parent_id.to_string(), offset, limit));
            if let Some(result) = self.paged_result.lock().unwrap().clone() {
                return Ok(result);
            }
            let all: Vec<OrganizationEntity> = self
                .organizations
                .lock()
                .unwrap()
                .iter()
                .filter(|organization| organization.parent_id.as_deref() == Some(parent_id))
                .cloned()
                .collect();
            let total = all.len() as i64;
            let items = all
                .into_iter()
                .skip(offset as usize)
                .take(limit as usize)
                .collect();
            Ok(Paged { items, total })
        }

        async fn count_members_in_subtree(&self, _org_id: &str) -> Result<i64, sqlx::Error> {
            Ok(*self.member_count.lock().unwrap())
        }

        async fn find_by_external_id(
            &self,
            external_id: &str,
        ) -> Result<Option<OrganizationEntity>, sqlx::Error> {
            Ok(self
                .organizations
                .lock()
                .unwrap()
                .iter()
                .find(|organization| organization.external_id.as_deref() == Some(external_id))
                .cloned())
        }

        async fn load_custom_field_definitions(
            &self,
            _scope: CustomFieldScope,
        ) -> Result<Vec<CustomFieldDefinition>, sqlx::Error> {
            Ok(self.custom_field_definitions.lock().unwrap().clone())
        }
    }

    fn organization(id: &str, name: &str, leaf: bool) -> OrganizationEntity {
        OrganizationEntity {
            base: BaseEntity {
                id: Some(id.to_string()),
                ..BaseEntity::default()
            },
            name: Some(name.to_string()),
            r#type: Some(OrganizationType::Department),
            leaf: Some(leaf),
            path: Some(format!("/{id}")),
            display_path: Some(format!("/{name}")),
            ..OrganizationEntity::default()
        }
    }

    fn create_param(parent_id: &str, name: &str) -> OrganizationCreateParam {
        OrganizationCreateParam {
            parent_id: Some(parent_id.to_string()),
            name: Some(name.to_string()),
            r#type: Some(OrganizationType::Department),
            ..OrganizationCreateParam::default()
        }
    }

    fn update_param(id: &str, name: &str) -> OrganizationUpdateParam {
        OrganizationUpdateParam {
            id: Some(id.to_string()),
            name: Some(name.to_string()),
            r#type: Some(OrganizationType::Department),
            ..OrganizationUpdateParam::default()
        }
    }

    #[tokio::test]
    async fn create_rejects_missing_parent_organization() {
        let store = FakeStore::default();
        let access = read_write(&["organization:write", "organization:read"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        let error = service
            .create_org(&create_param("missing-parent", "Child"))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::DepartmentNotExist
        ));
        assert!(store.inserted.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn create_rejects_parent_outside_allowed_organization_scope() {
        let store = FakeStore::default();
        store
            .organizations
            .lock()
            .unwrap()
            .push(OrganizationEntity {
                parent_id: None,
                leaf: Some(false),
                ..organization("parent-1", "Parent", false)
            });
        let access = read_write(&["organization:write", "organization:read"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        let error = service
            .create_org(&create_param("parent-1", "Child"))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::OrganizationNotAllowed
        ));
        assert!(store.inserted.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn create_sets_paths_and_marks_parent_non_leaf() {
        let store = FakeStore::default();
        let mut parent = organization("org-1", "Root", true);
        parent.path = Some(String::new());
        parent.display_path = Some(String::new());
        store.organizations.lock().unwrap().push(parent);
        let access = read_write(&["organization:write", "organization:read"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        service
            .create_org(&create_param("org-1", "Child"))
            .await
            .unwrap();
        let inserted = store.inserted.lock().unwrap();
        assert_eq!(inserted.len(), 1);
        let entity = &inserted[0];
        let id = entity.base.id.as_deref().unwrap();
        assert_eq!(entity.display_path.as_deref(), Some("/Child"));
        assert_eq!(entity.path.as_deref(), Some(format!("/{id}").as_str()));
        assert_eq!(
            store.leaf_updates.lock().unwrap().as_slice(),
            &[("org-1".to_string(), false)]
        );
    }

    #[tokio::test]
    async fn get_organization_requires_organization_read_scope() {
        let store = FakeStore::default();
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        let error = service.get_organization_by_id("org-1").await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::InsufficientScope
        ));
        assert!(store.find_calls.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn get_organization_rejects_organization_outside_allowed_scope() {
        let store = FakeStore::default();
        store
            .organizations
            .lock()
            .unwrap()
            .push(organization("org-1", "Team", true));
        let access = read_write(&["organization:read"], &["another-org"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        let error = service.get_organization_by_id("org-1").await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::OrganizationNotAllowed
        ));
    }

    #[tokio::test]
    async fn get_child_organization_returns_paged_children_with_total() {
        let store = FakeStore::default();
        store
            .organizations
            .lock()
            .unwrap()
            .push(organization("parent-1", "Parent", false));
        *store.paged_result.lock().unwrap() = Some(Paged {
            items: vec![organization("child", "Child", true)],
            total: 5,
        });
        let access = read_write(&["organization:read"], &["parent-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        let page = PageModel {
            page_size: 2,
            ..PageModel::default()
        };
        let result = service
            .get_child_organization("parent-1", &page)
            .await
            .unwrap();
        let list = result.list.unwrap();
        assert_eq!(list.len(), 1);
        assert_eq!(list[0].r#type.as_deref(), Some("部门"));
        let pagination = result.pagination.unwrap();
        assert_eq!(pagination.total, 5);
        assert_eq!(pagination.total_pages, 3);
        assert_eq!(pagination.current, 1);
    }

    #[tokio::test]
    async fn get_child_organization_rejects_parent_outside_allowed_scope() {
        let store = FakeStore::default();
        store
            .organizations
            .lock()
            .unwrap()
            .push(organization("parent-1", "Parent", false));
        let access = read_write(&["organization:read"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        let error = service
            .get_child_organization("parent-1", &PageModel::default())
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::OrganizationNotAllowed
        ));
        assert!(store.paged_calls.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn update_returns_after_saving_existing_organization() {
        let store = FakeStore::default();
        store
            .organizations
            .lock()
            .unwrap()
            .push(organization("org-1", "Old", true));
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        service
            .update_org(&update_param("org-1", "New"))
            .await
            .unwrap();
        let updated = store.updated.lock().unwrap();
        assert_eq!(updated.len(), 1);
        assert_eq!(updated[0].name.as_deref(), Some("New"));
        assert_eq!(updated[0].display_path.as_deref(), Some("/New"));
    }

    #[tokio::test]
    async fn update_fails_when_organization_does_not_exist() {
        let store = FakeStore::default();
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        let error = service
            .update_org(&update_param("missing", "New"))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::DepartmentNotExist
        ));
        assert!(store.updated.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn update_recursively_updates_descendant_display_paths() {
        let store = FakeStore::default();
        {
            let mut organizations = store.organizations.lock().unwrap();
            let mut parent = organization("org-1", "Old", false);
            parent.path = Some("/root/org-1".to_string());
            parent.display_path = Some("/Root/Old".to_string());
            organizations.push(parent);
            let mut child = organization("child", "Child", true);
            child.parent_id = Some("org-1".to_string());
            child.path = Some("/root/org-1/child".to_string());
            child.display_path = Some("/Root/Old/Child".to_string());
            organizations.push(child);
        }
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        service
            .update_org(&update_param("org-1", "New"))
            .await
            .unwrap();
        let updated = store.updated.lock().unwrap();
        let parent = updated
            .iter()
            .find(|organization| organization.base.id.as_deref() == Some("org-1"))
            .unwrap();
        assert_eq!(parent.display_path.as_deref(), Some("/Root/New"));
        let child = updated
            .iter()
            .find(|organization| organization.base.id.as_deref() == Some("child"))
            .unwrap();
        assert_eq!(child.display_path.as_deref(), Some("/Root/New/Child"));
    }

    #[tokio::test]
    async fn delete_returns_after_deleting_childless_organization() {
        let store = FakeStore::default();
        let mut existing = organization("org-1", "Team", true);
        existing.parent_id = Some("parent-1".to_string());
        store.organizations.lock().unwrap().push(existing);
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        service.delete_org("org-1").await.unwrap();
        assert_eq!(store.deleted.lock().unwrap().as_slice(), &["org-1"]);
        assert!(
            store
                .leaf_updates
                .lock()
                .unwrap()
                .iter()
                .any(|(id, leaf)| id == "parent-1" && *leaf)
        );
    }

    #[tokio::test]
    async fn delete_rejects_organization_with_children() {
        let store = FakeStore::default();
        store
            .organizations
            .lock()
            .unwrap()
            .push(organization("org-1", "Team", false));
        let mut child = organization("child", "Child", true);
        child.parent_id = Some("org-1".to_string());
        store.organizations.lock().unwrap().push(child);
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        let error = service.delete_org("org-1").await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::DepartmentHasSubDepartment
        ));
        assert!(store.deleted.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn delete_rejects_organization_with_members() {
        let store = FakeStore::default();
        store
            .organizations
            .lock()
            .unwrap()
            .push(organization("org-1", "Team", true));
        *store.member_count.lock().unwrap() = 1;
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        let error = service.delete_org("org-1").await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::DepartmentHasUser
        ));
        assert!(store.deleted.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn delete_fails_when_organization_does_not_exist() {
        let store = FakeStore::default();
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        let error = service.delete_org("missing").await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::DepartmentNotExist
        ));
    }

    #[tokio::test]
    async fn create_and_update_validate_and_persist_custom_fields() {
        let store = FakeStore::default();
        store
            .organizations
            .lock()
            .unwrap()
            .push(organization("org-1", "Root", true));
        *store.custom_field_definitions.lock().unwrap() = vec![CustomFieldDefinition {
            key: "level".to_string(),
            label: "Level".to_string(),
            field_type: brainid_communal::enums::account::CustomFieldType::Number,
            required: true,
            options: Vec::new(),
            enabled: true,
        }];
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };
        let mut param = create_param("org-1", "Child");
        param.custom_fields = Some(
            serde_json::json!({"level": "3"})
                .as_object()
                .unwrap()
                .clone(),
        );
        service.create_org(&param).await.unwrap();
        let inserted = store.inserted.lock().unwrap().clone();
        assert_eq!(
            inserted[0]
                .custom_fields
                .as_ref()
                .and_then(|fields| fields.get("level")),
            Some(&serde_json::json!(3))
        );

        let mut invalid = create_param("org-1", "Other");
        invalid.custom_fields = Some(
            serde_json::json!({"unknown": 1})
                .as_object()
                .unwrap()
                .clone(),
        );
        let error = service.create_org(&invalid).await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::Validation(violations)
                if violations.len() == 1
                    && violations[0].message_key() == "validation.open_api.custom_fields_invalid"
        ));

        let mut existing = organization("org-1", "Root", true);
        existing.custom_fields = Some(serde_json::json!({"level": 3}).as_object().unwrap().clone());
        *store.organizations.lock().unwrap() = vec![existing];
        let mut update = update_param("org-1", "Root");
        update.custom_fields = Some(serde_json::json!({"level": 4}).as_object().unwrap().clone());
        service.update_org(&update).await.unwrap();
        let updated = store.updated.lock().unwrap().clone();
        assert_eq!(
            updated
                .last()
                .and_then(|entity| entity.custom_fields.as_ref())
                .and_then(|fields| fields.get("level")),
            Some(&serde_json::json!(4))
        );
    }

    #[test]
    fn new_display_path_replaces_the_renamed_node_in_place() {
        assert_eq!(
            get_new_display_path("org-1", "New", "/root/org-1", "/Root/Old"),
            "/Root/New"
        );
        assert_eq!(
            get_new_display_path("org-1", "New", "/root/org-1/child", "/Root/Old/Child"),
            "/Root/New/Child"
        );
        assert_eq!(
            get_new_display_path("missing", "Name", "/root/x", "/Root/X"),
            "/Root/X/Name"
        );
        assert_eq!(
            get_new_display_path("id", "Name", "/different/length", "/OnlyTwo"),
            "/Name"
        );
    }

    #[tokio::test]
    async fn create_generates_non_empty_code_when_code_missing_or_blank() {
        let store = FakeStore::default();
        store
            .organizations
            .lock()
            .unwrap()
            .push(organization("org-1", "Root", true));
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };

        service
            .create_org(&create_param("org-1", "NoCode"))
            .await
            .unwrap();
        let mut blank_code = create_param("org-1", "BlankCode");
        blank_code.code = Some("   ".to_string());
        service.create_org(&blank_code).await.unwrap();

        let inserted = store.inserted.lock().unwrap();
        assert_eq!(inserted.len(), 2);
        for entity in inserted.iter() {
            let code = entity.code.as_deref().expect("code persisted");
            assert_eq!(code.len(), 32);
            assert!(code.chars().all(|c| c.is_ascii_hexdigit()));
        }
        assert_ne!(inserted[0].code, inserted[1].code);
    }

    #[tokio::test]
    async fn create_rejects_duplicate_code_before_insert() {
        let store = FakeStore::default();
        {
            let mut organizations = store.organizations.lock().unwrap();
            organizations.push(organization("org-1", "Root", true));
            organizations.push(OrganizationEntity {
                code: Some("existing-code".to_string()),
                ..organization("other-1", "Existing", true)
            });
        }
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };

        let mut duplicate = create_param("org-1", "Duplicate");
        duplicate.code = Some(" existing-code ".to_string());
        let error = service.create_org(&duplicate).await.unwrap_err();
        assert!(matches!(
            &error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::InvalidParameter
        ));
        if let ServiceError::OpenApi(exception) = &error {
            assert_eq!(exception.code(), "10001");
        }

        duplicate.code = Some("EXISTING-CODE".to_string());
        let case_error = service.create_org(&duplicate).await.unwrap_err();
        assert!(matches!(
            case_error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::InvalidParameter
        ));
        assert!(store.inserted.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn create_accepts_new_explicit_code_and_trims_it() {
        let store = FakeStore::default();
        store
            .organizations
            .lock()
            .unwrap()
            .push(organization("org-1", "Root", true));
        let access = read_write(&["organization:write"], &["org-1"]);
        let service = OrganizationService {
            store: &store,
            access: &access,
        };

        let mut param = create_param("org-1", "WithCode");
        param.code = Some(" brand-new-code ".to_string());
        service.create_org(&param).await.unwrap();

        let inserted = store.inserted.lock().unwrap();
        assert_eq!(inserted.len(), 1);
        assert_eq!(inserted[0].code.as_deref(), Some("brand-new-code"));
    }
}
