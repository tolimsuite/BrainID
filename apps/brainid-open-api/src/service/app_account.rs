use async_trait::async_trait;
use brainid_communal::entity::app::AppAccountEntity;
use brainid_communal::entity::app::query::AppAccountQueryParam;
use brainid_communal::entity::app::row::AppAccountRow;
use brainid_communal::enums::app::OpenApiScope;
use brainid_support::repository::page::PageModel;
use brainid_support::security::userdetails::UserType;

use crate::access_context::AccessContext;
use crate::api_models::app_account::{
    AppAccountCreateParam, AppAccountListResult, OapiV1AppAccountQuery,
};
use crate::api_models::page::OpenApiPage;
use crate::converters::{
    app_account_create_param_to_entity, app_account_page_to_result,
    app_account_query_to_query_param,
};
use crate::error::{ServiceError, ServiceResult};
use crate::service::Paged;
use crate::status::OpenApiStatus;

#[async_trait]
pub trait AppAccountStore: Send + Sync {
    async fn list(
        &self,
        query: &AppAccountQueryParam,
        allowed_organization_ids: &[String],
        offset: i64,
        limit: i64,
    ) -> Result<Paged<AppAccountRow>, sqlx::Error>;
    async fn find_by_app_id_and_user_id(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<Vec<AppAccountEntity>, sqlx::Error>;
    async fn find_user_type_by_id(&self, user_id: &str) -> Result<Option<String>, sqlx::Error>;
    async fn save(&self, entity: AppAccountEntity) -> Result<AppAccountEntity, sqlx::Error>;
    async fn find_by_id_and_app_id(
        &self,
        id: &str,
        app_id: &str,
    ) -> Result<Option<AppAccountEntity>, sqlx::Error>;
    async fn delete(&self, id: &str) -> Result<(), sqlx::Error>;
}

pub struct AppAccountService<'a> {
    pub store: &'a dyn AppAccountStore,
    pub access: &'a dyn AccessContext,
}

impl AppAccountService<'_> {
    pub async fn get_app_account_list(
        &self,
        page: &PageModel,
        mut query: OapiV1AppAccountQuery,
    ) -> ServiceResult<OpenApiPage<AppAccountListResult>> {
        self.access
            .require_scope(OpenApiScope::AppAccountRead)
            .await?;
        let app = self.access.current_app().await?;
        let app_id = app.base.id.clone().unwrap_or_default();
        if query
            .app_id
            .as_deref()
            .is_some_and(|value| !value.trim().is_empty())
            && query.app_id.as_deref() != Some(app_id.as_str())
        {
            return Err(OpenApiStatus::ClientUnauthorized.into());
        }
        query.app_id = Some(app_id);
        let param = app_account_query_to_query_param(&query);
        let allowed_organization_ids: Vec<String> = self
            .access
            .allowed_organization_ids()
            .await?
            .into_iter()
            .collect();
        let offset = i64::from(page.current_index()) * i64::from(page.page_size);
        let paged = self
            .store
            .list(
                &param,
                &allowed_organization_ids,
                offset,
                i64::from(page.page_size),
            )
            .await?;
        Ok(app_account_page_to_result(paged, page))
    }

    pub async fn create_app_account(&self, param: &AppAccountCreateParam) -> ServiceResult<bool> {
        self.access
            .require_scope(OpenApiScope::AppAccountWrite)
            .await?;
        let app = self.access.current_app().await?;
        let app_id = app.base.id.clone().unwrap_or_default();
        if param.app_id.as_deref() != Some(app_id.as_str()) {
            return Err(OpenApiStatus::ClientUnauthorized.into());
        }
        let user_id = param.user_id.as_deref().unwrap_or_default();
        let Some(user_type) = self.store.find_user_type_by_id(user_id).await? else {
            return Err(OpenApiStatus::UserNotExist.into());
        };
        if UserType::get_user_type(&user_type).is_admin() {
            return Err(OpenApiStatus::UserNotExist.into());
        }
        if !self.access.is_user_allowed(user_id).await? {
            return Err(OpenApiStatus::UserNotAllowed.into());
        }
        let accounts = self
            .store
            .find_by_app_id_and_user_id(&app_id, user_id)
            .await?;
        if !accounts.is_empty() {
            if accounts
                .iter()
                .any(|account| account.account.as_deref() == param.account.as_deref())
            {
                return Err(ServiceError::AppAccountExist);
            }
            if param.defaulted == Some(true)
                && accounts
                    .iter()
                    .any(|account| account.defaulted == Some(true))
            {
                return Err(ServiceError::AppDefaultAccountExist);
            }
        }
        let entity = app_account_create_param_to_entity(param);
        self.store.save(entity).await?;
        Ok(true)
    }

    pub async fn delete_app_account(&self, id: &str) -> ServiceResult<bool> {
        self.access
            .require_scope(OpenApiScope::AppAccountWrite)
            .await?;
        let app = self.access.current_app().await?;
        let app_id = app.base.id.clone().unwrap_or_default();
        let account = self
            .store
            .find_by_id_and_app_id(id, &app_id)
            .await?
            .ok_or(ServiceError::AppAccountNotExist)?;
        let account_id = account
            .base
            .id
            .as_deref()
            .filter(|value| !value.is_empty())
            .unwrap_or(id);
        self.store.delete(account_id).await?;
        Ok(true)
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use brainid_communal::entity::app::AppEntity;

    use super::*;
    use crate::access_context::StaticAccessContext;

    fn app(scopes: &[&str]) -> AppEntity {
        AppEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some("app-1".to_string()),
                ..Default::default()
            },
            client_id: Some("client-1".to_string()),
            open_api_scopes: scopes.iter().map(|value| (*value).to_string()).collect(),
            open_api_organization_ids: vec!["org-1".to_string()],
            ..AppEntity::default()
        }
    }

    fn scoped() -> StaticAccessContext {
        StaticAccessContext::authenticated(app(&["app_account:read", "app_account:write"]))
            .with_allowed(&["org-1"])
            .with_user_organizations("target-user", &["org-1"])
    }

    #[derive(Default)]
    struct FakeStore {
        accounts: Mutex<Vec<AppAccountEntity>>,
        queries: Mutex<Vec<AppAccountQueryParam>>,
        allowed_organization_ids: Mutex<Vec<Vec<String>>>,
        saves: Mutex<Vec<AppAccountEntity>>,
        deletes: Mutex<Vec<String>>,
        list_result: Mutex<Option<Paged<AppAccountRow>>>,
        admin_users: Mutex<Vec<String>>,
        missing_users: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl AppAccountStore for FakeStore {
        async fn list(
            &self,
            query: &AppAccountQueryParam,
            allowed_organization_ids: &[String],
            _offset: i64,
            _limit: i64,
        ) -> Result<Paged<AppAccountRow>, sqlx::Error> {
            self.queries.lock().unwrap().push(query.clone());
            self.allowed_organization_ids
                .lock()
                .unwrap()
                .push(allowed_organization_ids.to_vec());
            Ok(self
                .list_result
                .lock()
                .unwrap()
                .clone()
                .unwrap_or_else(|| Paged {
                    items: Vec::new(),
                    total: 0,
                }))
        }

        async fn find_by_app_id_and_user_id(
            &self,
            app_id: &str,
            user_id: &str,
        ) -> Result<Vec<AppAccountEntity>, sqlx::Error> {
            Ok(self
                .accounts
                .lock()
                .unwrap()
                .iter()
                .filter(|account| {
                    account.app_id.as_deref() == Some(app_id)
                        && account.user_id.as_deref() == Some(user_id)
                })
                .cloned()
                .collect())
        }

        async fn find_user_type_by_id(&self, user_id: &str) -> Result<Option<String>, sqlx::Error> {
            if self
                .missing_users
                .lock()
                .unwrap()
                .iter()
                .any(|id| id == user_id)
            {
                return Ok(None);
            }
            let user_type = if self
                .admin_users
                .lock()
                .unwrap()
                .iter()
                .any(|id| id == user_id)
            {
                "admin"
            } else {
                "user"
            };
            Ok(Some(user_type.to_string()))
        }

        async fn save(
            &self,
            mut entity: AppAccountEntity,
        ) -> Result<AppAccountEntity, sqlx::Error> {
            if entity.base.id.is_none() {
                entity.base.id = Some("account-1".to_string());
            }
            self.saves.lock().unwrap().push(entity.clone());
            self.accounts.lock().unwrap().push(entity.clone());
            Ok(entity)
        }

        async fn find_by_id_and_app_id(
            &self,
            id: &str,
            app_id: &str,
        ) -> Result<Option<AppAccountEntity>, sqlx::Error> {
            Ok(self
                .accounts
                .lock()
                .unwrap()
                .iter()
                .find(|account| {
                    account.base.id.as_deref() == Some(id)
                        && account.app_id.as_deref() == Some(app_id)
                })
                .cloned())
        }

        async fn delete(&self, id: &str) -> Result<(), sqlx::Error> {
            self.deletes.lock().unwrap().push(id.to_string());
            Ok(())
        }
    }

    fn create_param(app_id: &str, user_id: &str, account: &str) -> AppAccountCreateParam {
        AppAccountCreateParam {
            app_id: Some(app_id.to_string()),
            user_id: Some(user_id.to_string()),
            account: Some(account.to_string()),
            defaulted: None,
        }
    }

    #[tokio::test]
    async fn checks_duplicates_for_target_user() {
        let store = FakeStore::default();
        store.accounts.lock().unwrap().push(AppAccountEntity {
            app_id: Some("app-1".to_string()),
            user_id: Some("target-user".to_string()),
            account: Some("alice".to_string()),
            ..AppAccountEntity::default()
        });
        let access = scoped();
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let error = service
            .create_app_account(&create_param("app-1", "target-user", "alice"))
            .await
            .unwrap_err();
        assert!(matches!(error, ServiceError::AppAccountExist));
        assert!(store.saves.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn rejects_a_second_default_account_for_the_same_user() {
        let store = FakeStore::default();
        store.accounts.lock().unwrap().push(AppAccountEntity {
            app_id: Some("app-1".to_string()),
            user_id: Some("target-user".to_string()),
            account: Some("bob".to_string()),
            defaulted: Some(true),
            ..AppAccountEntity::default()
        });
        let access = scoped();
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let mut param = create_param("app-1", "target-user", "alice");
        param.defaulted = Some(true);
        let error = service.create_app_account(&param).await.unwrap_err();
        assert!(matches!(error, ServiceError::AppDefaultAccountExist));
        assert!(store.saves.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn requires_app_account_read_scope_for_list() {
        let store = FakeStore::default();
        let access = StaticAccessContext::authenticated(app(&["user:read"]));
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let error = service
            .get_app_account_list(&PageModel::default(), OapiV1AppAccountQuery::default())
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::InsufficientScope
        ));
        assert!(store.queries.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn requires_app_account_write_scope_for_create_and_delete() {
        let store = FakeStore::default();
        let access = StaticAccessContext::authenticated(app(&["app_account:read"]));
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let error = service
            .create_app_account(&create_param("app-1", "target-user", "alice"))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::InsufficientScope
        ));
        let error = service.delete_app_account("account-1").await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::InsufficientScope
        ));
        assert!(store.saves.lock().unwrap().is_empty());
        assert!(store.deletes.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn creates_account_for_target_user() {
        let store = FakeStore::default();
        let access = scoped();
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let result = service
            .create_app_account(&create_param("app-1", "target-user", "alice"))
            .await
            .unwrap();
        assert!(result);
        let saves = store.saves.lock().unwrap();
        assert_eq!(saves.len(), 1);
        assert_eq!(saves[0].app_id.as_deref(), Some("app-1"));
        assert_eq!(saves[0].user_id.as_deref(), Some("target-user"));
    }

    #[tokio::test]
    async fn creates_account_when_default_flag_is_omitted() {
        let store = FakeStore::default();
        store.accounts.lock().unwrap().push(AppAccountEntity {
            app_id: Some("app-1".to_string()),
            user_id: Some("target-user".to_string()),
            account: Some("bob".to_string()),
            ..AppAccountEntity::default()
        });
        let access = scoped();
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        assert!(
            service
                .create_app_account(&create_param("app-1", "target-user", "alice"))
                .await
                .unwrap()
        );
    }

    #[tokio::test]
    async fn rejects_creating_account_for_unknown_user() {
        let store = FakeStore::default();
        store
            .missing_users
            .lock()
            .unwrap()
            .push("target-user".to_string());
        let access = scoped();
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let error = service
            .create_app_account(&create_param("app-1", "target-user", "alice"))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotExist
        ));
        assert!(store.saves.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn rejects_creating_account_for_administrator() {
        let store = FakeStore::default();
        store
            .admin_users
            .lock()
            .unwrap()
            .push("target-user".to_string());
        let access = scoped();
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let error = service
            .create_app_account(&create_param("app-1", "target-user", "alice"))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotExist
        ));
        assert!(store.saves.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn rejects_creating_account_for_user_outside_allowed_organizations() {
        let store = FakeStore::default();
        let access =
            StaticAccessContext::authenticated(app(&["app_account:read", "app_account:write"]))
                .with_allowed(&["org-1"]);
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let error = service
            .create_app_account(&create_param("app-1", "target-user", "alice"))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotAllowed
        ));
        assert!(store.saves.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn app_account_client_without_organization_scope_cannot_create() {
        let store = FakeStore::default();
        let mut app = app(&["app_account:write"]);
        app.open_api_organization_ids.clear();
        let access = StaticAccessContext::authenticated(app);
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let error = service
            .create_app_account(&create_param("app-1", "target-user", "alice"))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::OrganizationNotAllowed
        ));
        assert!(store.saves.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn rejects_creating_account_for_another_application() {
        let store = FakeStore::default();
        let access = scoped();
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let error = service
            .create_app_account(&create_param("app-2", "target-user", "alice"))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::ClientUnauthorized
        ));
        assert!(store.saves.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn rejects_listing_another_applications_accounts() {
        let store = FakeStore::default();
        let access = scoped();
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let query = OapiV1AppAccountQuery {
            app_id: Some("app-2".to_string()),
            ..OapiV1AppAccountQuery::default()
        };
        let error = service
            .get_app_account_list(&PageModel::default(), query)
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::ClientUnauthorized
        ));
        assert!(store.queries.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn forces_authenticated_application_for_list() {
        let store = FakeStore::default();
        let access = scoped();
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        service
            .get_app_account_list(&PageModel::default(), OapiV1AppAccountQuery::default())
            .await
            .unwrap();
        let queries = store.queries.lock().unwrap();
        assert_eq!(queries.len(), 1);
        assert_eq!(queries[0].app_id.as_deref(), Some("app-1"));
        assert_eq!(
            store.allowed_organization_ids.lock().unwrap().as_slice(),
            &[vec!["org-1".to_string()]]
        );
    }

    #[tokio::test]
    async fn rejects_list_without_organization_scope() {
        let store = FakeStore::default();
        let mut app = app(&["app_account:read"]);
        app.open_api_organization_ids.clear();
        let access = StaticAccessContext::authenticated(app);
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let error = service
            .get_app_account_list(&PageModel::default(), OapiV1AppAccountQuery::default())
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::OrganizationNotAllowed
        ));
        assert!(store.queries.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn refuses_to_delete_another_applications_account() {
        let store = FakeStore::default();
        let access = scoped();
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        let error = service.delete_app_account("account-1").await.unwrap_err();
        assert!(matches!(error, ServiceError::AppAccountNotExist));
        assert!(store.deletes.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn deletes_owned_account() {
        let store = FakeStore::default();
        store.accounts.lock().unwrap().push(AppAccountEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some("account-1".to_string()),
                ..Default::default()
            },
            app_id: Some("app-1".to_string()),
            ..AppAccountEntity::default()
        });
        let access = scoped();
        let service = AppAccountService {
            store: &store,
            access: &access,
        };
        assert!(service.delete_app_account("account-1").await.unwrap());
        assert_eq!(store.deletes.lock().unwrap().as_slice(), &["account-1"]);
    }
}
