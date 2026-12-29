use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::entity::app::AppEntity;
use brainid_communal::entity::app::query::AppGroupQueryParam;
use brainid_communal::entity::app::row::AppGroupRow;
use brainid_support::constant::FIRST_PARTY_APP_ID_PREFIX;
use brainid_support::repository::page::{Page, PageModel};
use brainid_support::security::userdetails::Application;

use crate::error::ApiError;

use super::model::{
    AppGroupListResult, EmptyTemplateCatalog, GetAppGroupListQuery, GetAppListQuery,
    GetAppListResult, TemplateCatalog, to_app_group_list, to_app_list_page, to_query_param,
};

#[async_trait]
pub trait AppStore: Send + Sync {
    async fn find_by_ids(&self, ids: &[String]) -> Result<Vec<AppEntity>, ApiError>;
    async fn group_list(
        &self,
        subject_ids: &[String],
        query: AppGroupQueryParam,
    ) -> Result<Vec<AppGroupRow>, ApiError>;
}

pub struct AppService {
    store: Arc<dyn AppStore>,
    catalog: Arc<dyn TemplateCatalog>,
    uc_public_base_url: String,
}

impl AppService {
    pub fn new(
        store: Arc<dyn AppStore>,
        catalog: Arc<dyn TemplateCatalog>,
        uc_public_base_url: impl Into<String>,
    ) -> Self {
        Self {
            store,
            catalog,
            uc_public_base_url: uc_public_base_url.into(),
        }
    }

    pub fn default_catalog() -> Arc<dyn TemplateCatalog> {
        Arc::new(EmptyTemplateCatalog)
    }

    pub async fn get_app_list(
        &self,
        applications: &[Application],
        query: GetAppListQuery,
        page_model: PageModel,
    ) -> Result<Page<GetAppListResult>, ApiError> {
        let name_filter = query
            .name
            .as_deref()
            .filter(|value| !value.trim().is_empty())
            .map(str::to_uppercase);
        let filtered: Vec<&Application> = applications
            .iter()
            .filter(|application| !application.id.starts_with(FIRST_PARTY_APP_ID_PREFIX))
            .filter(|application| match &name_filter {
                Some(filter) => application.name.to_uppercase().contains(filter),
                None => true,
            })
            .filter(|application| match query.group_id.as_deref() {
                Some(group_id) => application.groups.iter().any(|group| group.id == group_id),
                None => true,
            })
            .collect();
        let ids: Vec<String> = filtered
            .iter()
            .map(|application| application.id.clone())
            .collect();
        let mut apps = if ids.is_empty() {
            Vec::new()
        } else {
            self.store.find_by_ids(&ids).await?
        };
        if let Some(protocol) = query.protocol {
            apps.retain(|app| app.protocol == Some(protocol));
        }
        Ok(to_app_list_page(
            &apps,
            &page_model,
            self.catalog.as_ref(),
            &self.uc_public_base_url,
        ))
    }

    pub fn get_app_count(applications: &[Application], group_id: Option<&str>) -> i64 {
        let visible = || {
            applications
                .iter()
                .filter(|application| !application.id.starts_with(FIRST_PARTY_APP_ID_PREFIX))
        };
        match group_id.filter(|value| !value.is_empty()) {
            None => visible().count() as i64,
            Some(group_id) => visible()
                .filter(|application| application.groups.iter().any(|group| group.id == group_id))
                .count() as i64,
        }
    }

    pub async fn get_app_group_list(
        &self,
        subject_ids: &[String],
        query: GetAppGroupListQuery,
    ) -> Result<Vec<AppGroupListResult>, ApiError> {
        let param = to_query_param(&query);
        let list = self.store.group_list(subject_ids, param).await?;
        to_app_group_list(&list)
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use brainid_communal::entity::app::AppEntity;
    use brainid_communal::enums::app::AppProtocol;
    use brainid_support::repository::base::BaseEntity;
    use brainid_support::security::userdetails::{Application, ApplicationGroup};

    use super::*;

    struct FakeAppStore {
        apps: Vec<AppEntity>,
        last_subject_ids: Mutex<Vec<String>>,
        last_query: Mutex<Option<AppGroupQueryParam>>,
        groups: Vec<AppGroupRow>,
    }

    #[async_trait]
    impl AppStore for FakeAppStore {
        async fn find_by_ids(&self, ids: &[String]) -> Result<Vec<AppEntity>, ApiError> {
            Ok(self
                .apps
                .iter()
                .filter(|app| {
                    app.base
                        .id
                        .as_deref()
                        .is_some_and(|id| ids.iter().any(|candidate| candidate == id))
                })
                .cloned()
                .collect())
        }

        async fn group_list(
            &self,
            subject_ids: &[String],
            query: AppGroupQueryParam,
        ) -> Result<Vec<AppGroupRow>, ApiError> {
            *self.last_subject_ids.lock().unwrap() = subject_ids.to_vec();
            *self.last_query.lock().unwrap() = Some(query);
            Ok(self.groups.clone())
        }
    }

    fn application(id: &str, name: &str, group_id: Option<&str>) -> Application {
        let groups = group_id
            .map(|group| vec![ApplicationGroup::new(group, "", "")])
            .unwrap_or_default();
        Application::new(id, id, name, groups)
    }

    fn app(id: &str, protocol: AppProtocol) -> AppEntity {
        AppEntity {
            base: BaseEntity {
                id: Some(id.to_string()),
                ..BaseEntity::default()
            },
            name: Some(id.to_string()),
            code: Some(id.to_string()),
            protocol: Some(protocol),
            icon: Some("https://example.com/icon.png".to_string()),
            init_login_url: Some("https://example.com/login".to_string()),
            ..AppEntity::default()
        }
    }

    fn service(apps: Vec<AppEntity>) -> AppService {
        AppService::new(
            Arc::new(FakeAppStore {
                apps,
                last_subject_ids: Mutex::new(Vec::new()),
                last_query: Mutex::new(None),
                groups: Vec::new(),
            }),
            AppService::default_catalog(),
            "https://uc.example.com",
        )
    }

    #[tokio::test]
    async fn filters_by_protocol_before_paging_and_keeps_filtered_total() {
        let service = service(vec![
            app("app-1", AppProtocol::Oidc),
            app("app-2", AppProtocol::Jwt),
            app("app-3", AppProtocol::Oidc),
        ]);
        let applications = vec![
            application("app-1", "app-1", None),
            application("app-2", "app-2", None),
            application("app-3", "app-3", None),
        ];
        let result = service
            .get_app_list(
                &applications,
                GetAppListQuery {
                    protocol: Some(AppProtocol::Oidc),
                    ..GetAppListQuery::default()
                },
                PageModel {
                    current: 1,
                    page_size: 1,
                    ..PageModel::default()
                },
            )
            .await
            .unwrap();
        assert_eq!(result.pagination.total, 2);
        assert_eq!(result.pagination.total_pages, 2);
        assert_eq!(result.list.len(), 1);
        assert_eq!(result.list[0].id.as_deref(), Some("app-1"));
    }

    #[tokio::test]
    async fn hides_first_party_applications_from_the_user_app_list_and_count() {
        let service = service(vec![
            app("first-party-uc", AppProtocol::Oidc),
            app("app-1", AppProtocol::Oidc),
        ]);
        let applications = vec![
            application("first-party-uc", "BrainID UC", None),
            application("first-party-mgt", "BrainID Console", None),
            application("app-1", "App", None),
        ];
        let result = service
            .get_app_list(
                &applications,
                GetAppListQuery::default(),
                PageModel {
                    current: 1,
                    page_size: 10,
                    ..PageModel::default()
                },
            )
            .await
            .unwrap();
        assert_eq!(result.pagination.total, 1);
        assert_eq!(result.list.len(), 1);
        assert_eq!(result.list[0].id.as_deref(), Some("app-1"));
        assert_eq!(AppService::get_app_count(&applications, None), 1);
    }

    #[tokio::test]
    async fn returns_all_protocols_when_protocol_filter_is_absent() {
        let service = service(vec![
            app("app-1", AppProtocol::Oidc),
            app("app-2", AppProtocol::Jwt),
            app("app-3", AppProtocol::Cas),
        ]);
        let applications = vec![
            application("app-1", "app-1", None),
            application("app-2", "app-2", None),
            application("app-3", "app-3", None),
        ];
        let result = service
            .get_app_list(
                &applications,
                GetAppListQuery::default(),
                PageModel::default(),
            )
            .await
            .unwrap();
        assert_eq!(result.pagination.total, 3);
        let ids: Vec<_> = result.list.iter().map(|item| item.id.as_deref()).collect();
        assert_eq!(ids, [Some("app-1"), Some("app-2"), Some("app-3")]);
    }

    #[tokio::test]
    async fn filters_by_name_case_insensitively_and_group_id() {
        let mut first = app("app-1", AppProtocol::Oidc);
        first.name = Some("Console".to_string());
        let mut second = app("app-2", AppProtocol::Oidc);
        second.name = Some("Console Admin".to_string());
        let service = service(vec![first, second]);
        let applications = vec![
            application("app-1", "Console", Some("group-1")),
            application("app-2", "Console Admin", Some("group-2")),
        ];
        let result = service
            .get_app_list(
                &applications,
                GetAppListQuery {
                    name: Some("console".to_string()),
                    group_id: Some("group-1".to_string()),
                    ..GetAppListQuery::default()
                },
                PageModel::default(),
            )
            .await
            .unwrap();
        assert_eq!(result.pagination.total, 1);
        assert_eq!(result.list[0].id.as_deref(), Some("app-1"));
    }

    #[test]
    fn counts_applications_with_optional_group_filter() {
        let applications = vec![
            application("app-1", "Console", Some("group-1")),
            application("app-2", "Admin", Some("group-2")),
            application("app-3", "Loose", None),
        ];
        assert_eq!(AppService::get_app_count(&applications, None), 3);
        assert_eq!(AppService::get_app_count(&applications, Some("")), 3);
        assert_eq!(AppService::get_app_count(&applications, Some("group-1")), 1);
        assert_eq!(AppService::get_app_count(&applications, Some("missing")), 0);
    }

    #[tokio::test]
    async fn group_list_passes_subjects_and_query_to_store() {
        let group = AppGroupRow {
            entity: brainid_communal::entity::app::AppGroupEntity {
                base: BaseEntity {
                    id: Some("group-1".to_string()),
                    ..BaseEntity::default()
                },
                name: Some("Default".to_string()),
                ..Default::default()
            },
            app_count: Some("2".to_string()),
        };
        let store = Arc::new(FakeAppStore {
            apps: Vec::new(),
            last_subject_ids: Mutex::new(Vec::new()),
            last_query: Mutex::new(None),
            groups: vec![group],
        });
        let service = AppService::new(
            store.clone(),
            AppService::default_catalog(),
            "https://uc.example.com",
        );
        let subjects = vec!["group-1".to_string(), "user-1".to_string()];
        let result = service
            .get_app_group_list(
                &subjects,
                GetAppGroupListQuery {
                    name: Some("Def".to_string()),
                    ..GetAppGroupListQuery::default()
                },
            )
            .await
            .unwrap();
        assert_eq!(result[0].app_count, 2);
        assert_eq!(*store.last_subject_ids.lock().unwrap(), subjects);
        assert_eq!(
            store
                .last_query
                .lock()
                .unwrap()
                .as_ref()
                .unwrap()
                .name
                .as_deref(),
            Some("Def")
        );
    }
}
