use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::entity::app::query::AppGroupQueryParam;
use brainid_communal::entity::app::row::AppGroupRow;
use brainid_support::constant::FIRST_PARTY_APP_ID_PREFIX;
use brainid_support::repository::page::{Page, PageModel};
use brainid_support::security::userdetails::Application;

use crate::error::ApiError;

use super::model::{
    AppGroupListResult, AppLoginState, CatalogApp, EmptyTemplateCatalog, GetAppGroupListQuery,
    GetAppListQuery, GetAppListResult, TemplateCatalog, to_app_group_list,
    to_catalog_app_list_page, to_query_param,
};

#[async_trait]
pub trait AppStore: Send + Sync {
    async fn catalog_apps(
        &self,
        user_id: &str,
        subject_ids: &[String],
    ) -> Result<Vec<CatalogApp>, ApiError>;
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
        user_id: &str,
        subject_ids: &[String],
        query: GetAppListQuery,
        page_model: PageModel,
    ) -> Result<Page<GetAppListResult>, ApiError> {
        self.get_app_list_with_login_state(
            user_id,
            subject_ids,
            query,
            AppLoginState::All,
            page_model,
        )
        .await
    }

    pub async fn get_app_list_with_login_state(
        &self,
        user_id: &str,
        subject_ids: &[String],
        query: GetAppListQuery,
        login_state: AppLoginState,
        page_model: PageModel,
    ) -> Result<Page<GetAppListResult>, ApiError> {
        let name_filter = query
            .name
            .as_deref()
            .filter(|value| !value.trim().is_empty())
            .map(str::to_uppercase);
        let mut apps = self.store.catalog_apps(user_id, subject_ids).await?;
        apps.retain(|app| {
            name_filter.as_ref().is_none_or(|filter| {
                app.entity
                    .name
                    .as_deref()
                    .unwrap_or_default()
                    .to_uppercase()
                    .contains(filter)
            })
        });
        if let Some(group_id) = query.group_id.as_deref() {
            apps.retain(|app| app.group_ids.iter().any(|id| id == group_id));
        }
        if let Some(protocol) = query.protocol {
            apps.retain(|app| app.entity.protocol == Some(protocol));
        }
        match login_state {
            AppLoginState::All => {}
            AppLoginState::LoggedIn => apps.retain(|app| app.login_count > 0),
            AppLoginState::NeverLoggedIn => apps.retain(|app| app.login_count == 0),
        }
        Ok(to_catalog_app_list_page(
            &apps,
            &page_model,
            self.catalog.as_ref(),
            &self.uc_public_base_url,
        ))
    }

    pub async fn get_catalog_app_count(
        &self,
        user_id: &str,
        subject_ids: &[String],
        group_id: Option<&str>,
    ) -> Result<i64, ApiError> {
        let apps = self.store.catalog_apps(user_id, subject_ids).await?;
        Ok(count_catalog_apps(&apps, group_id))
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

pub fn count_catalog_apps(apps: &[CatalogApp], group_id: Option<&str>) -> i64 {
    match group_id.filter(|value| !value.is_empty()) {
        None => apps.len() as i64,
        Some(group_id) => apps
            .iter()
            .filter(|app| app.group_ids.iter().any(|id| id == group_id))
            .count() as i64,
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use brainid_communal::entity::app::AppEntity;
    use brainid_communal::enums::app::{AppAccessRequestStatus, AppProtocol, AuthorizationType};
    use brainid_support::repository::base::BaseEntity;
    use brainid_support::security::userdetails::{Application, ApplicationGroup};

    use super::*;
    use crate::app::model::{AppAccessRequestSummary, AppAccessStatus, access_status_for};

    struct FakeAppStore {
        apps: Vec<CatalogApp>,
        last_user_id: Mutex<Option<String>>,
        last_subject_ids: Mutex<Vec<String>>,
        last_query: Mutex<Option<AppGroupQueryParam>>,
        groups: Vec<AppGroupRow>,
    }

    #[async_trait]
    impl AppStore for FakeAppStore {
        async fn catalog_apps(
            &self,
            user_id: &str,
            subject_ids: &[String],
        ) -> Result<Vec<CatalogApp>, ApiError> {
            *self.last_user_id.lock().unwrap() = Some(user_id.to_string());
            *self.last_subject_ids.lock().unwrap() = subject_ids.to_vec();
            Ok(self.apps.clone())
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

    fn catalog_app(
        id: &str,
        protocol: AppProtocol,
        authorization_type: AuthorizationType,
        authorized: bool,
        group_id: Option<&str>,
    ) -> CatalogApp {
        let mut entity = app(id, protocol);
        entity.authorization_type = Some(authorization_type);
        CatalogApp {
            entity,
            group_ids: group_id
                .map(|group| vec![group.to_string()])
                .unwrap_or_default(),
            authorized,
            latest_request: None,
            login_count: 0,
        }
    }

    fn catalog_app_with_logins(id: &str, protocol: AppProtocol, login_count: i64) -> CatalogApp {
        let mut item = catalog_app(id, protocol, AuthorizationType::AllAccess, true, None);
        item.login_count = login_count;
        item
    }

    fn service(apps: Vec<CatalogApp>) -> AppService {
        AppService::new(
            Arc::new(FakeAppStore {
                apps,
                last_user_id: Mutex::new(None),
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
            catalog_app(
                "app-1",
                AppProtocol::Oidc,
                AuthorizationType::AllAccess,
                true,
                None,
            ),
            catalog_app(
                "app-2",
                AppProtocol::Jwt,
                AuthorizationType::AllAccess,
                true,
                None,
            ),
            catalog_app(
                "app-3",
                AppProtocol::Oidc,
                AuthorizationType::AllAccess,
                true,
                None,
            ),
        ]);
        let result = service
            .get_app_list(
                "user-1",
                &["user-1".to_string()],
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
    async fn includes_approval_apps_with_status_and_latest_request_fields() {
        let mut pending = catalog_app(
            "app-pending",
            AppProtocol::Oidc,
            AuthorizationType::Approval,
            false,
            Some("group-1"),
        );
        pending.latest_request = Some(AppAccessRequestSummary {
            id: Some("req-1".to_string()),
            status: Some(AppAccessRequestStatus::Pending),
            reason: Some("need access".to_string()),
            review_remark: None,
            reviewed_time: None,
        });
        let mut rejected = catalog_app(
            "app-rejected",
            AppProtocol::Jwt,
            AuthorizationType::Approval,
            false,
            None,
        );
        rejected.latest_request = Some(AppAccessRequestSummary {
            id: Some("req-2".to_string()),
            status: Some(AppAccessRequestStatus::Rejected),
            reason: Some("again".to_string()),
            review_remark: Some("denied".to_string()),
            reviewed_time: Some(
                chrono::NaiveDate::from_ymd_opt(2026, 12, 30)
                    .unwrap()
                    .and_hms_opt(10, 30, 0)
                    .unwrap(),
            ),
        });
        let apply = catalog_app(
            "app-apply",
            AppProtocol::Oidc,
            AuthorizationType::Approval,
            false,
            None,
        );
        let authorized = catalog_app(
            "app-authorized",
            AppProtocol::Oidc,
            AuthorizationType::Approval,
            true,
            None,
        );
        let service = service(vec![pending, rejected, apply, authorized]);
        let result = service
            .get_app_list(
                "user-1",
                &["user-1".to_string(), "group-1".to_string()],
                GetAppListQuery::default(),
                PageModel::default(),
            )
            .await
            .unwrap();
        assert_eq!(result.pagination.total, 4);
        let by_id = |id: &str| {
            result
                .list
                .iter()
                .find(|item| item.id.as_deref() == Some(id))
                .unwrap()
        };
        let pending_item = by_id("app-pending");
        assert_eq!(
            pending_item.authorization_type,
            Some(AuthorizationType::Approval)
        );
        assert_eq!(pending_item.access_status, Some(AppAccessStatus::Pending));
        assert_eq!(pending_item.request_id.as_deref(), Some("req-1"));
        assert_eq!(pending_item.request_reason.as_deref(), Some("need access"));
        assert_eq!(
            by_id("app-rejected").access_status,
            Some(AppAccessStatus::Rejected)
        );
        assert_eq!(
            by_id("app-rejected").review_remark.as_deref(),
            Some("denied")
        );
        assert!(by_id("app-rejected").reviewed_time.is_some());
        assert_eq!(
            by_id("app-apply").access_status,
            Some(AppAccessStatus::Apply)
        );
        assert_eq!(
            by_id("app-authorized").access_status,
            Some(AppAccessStatus::Authorized)
        );
    }

    #[test]
    fn maps_access_status_with_authorization_priority_and_latest_request() {
        assert_eq!(
            access_status_for(
                true,
                Some(AuthorizationType::Approval),
                Some(AppAccessRequestStatus::Pending)
            ),
            AppAccessStatus::Authorized
        );
        assert_eq!(
            access_status_for(
                false,
                Some(AuthorizationType::Approval),
                Some(AppAccessRequestStatus::Pending)
            ),
            AppAccessStatus::Pending
        );
        assert_eq!(
            access_status_for(
                false,
                Some(AuthorizationType::Approval),
                Some(AppAccessRequestStatus::Rejected)
            ),
            AppAccessStatus::Rejected
        );
        for status in [
            None,
            Some(AppAccessRequestStatus::Approved),
            Some(AppAccessRequestStatus::Cancelled),
        ] {
            assert_eq!(
                access_status_for(false, Some(AuthorizationType::Approval), status),
                AppAccessStatus::Apply
            );
        }
        assert_eq!(
            access_status_for(
                false,
                Some(AuthorizationType::Authorization),
                Some(AppAccessRequestStatus::Pending)
            ),
            AppAccessStatus::Apply
        );
    }

    #[tokio::test]
    async fn filters_by_name_case_insensitively_and_group_id() {
        let mut first = catalog_app(
            "app-1",
            AppProtocol::Oidc,
            AuthorizationType::Approval,
            false,
            Some("group-1"),
        );
        first.entity.name = Some("Console".to_string());
        let mut second = catalog_app(
            "app-2",
            AppProtocol::Oidc,
            AuthorizationType::Approval,
            false,
            Some("group-2"),
        );
        second.entity.name = Some("Console Admin".to_string());
        let service = service(vec![first, second]);
        let result = service
            .get_app_list(
                "user-1",
                &["user-1".to_string()],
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

    #[tokio::test]
    async fn filters_by_login_state_before_paging_and_keeps_filtered_total() {
        let service = service(vec![
            catalog_app_with_logins("app-logged", AppProtocol::Oidc, 2),
            catalog_app_with_logins("app-never", AppProtocol::Oidc, 0),
            catalog_app_with_logins("app-logged-2", AppProtocol::Oidc, 1),
        ]);
        let page_model = PageModel {
            current: 1,
            page_size: 1,
            ..PageModel::default()
        };
        let logged_in = service
            .get_app_list_with_login_state(
                "user-1",
                &["user-1".to_string()],
                GetAppListQuery::default(),
                AppLoginState::LoggedIn,
                page_model.clone(),
            )
            .await
            .unwrap();
        assert_eq!(logged_in.pagination.total, 2);
        assert_eq!(logged_in.pagination.total_pages, 2);
        assert_eq!(logged_in.list.len(), 1);
        assert_eq!(logged_in.list[0].id.as_deref(), Some("app-logged"));
        assert_eq!(logged_in.list[0].login_count, 2);

        let never = service
            .get_app_list_with_login_state(
                "user-1",
                &["user-1".to_string()],
                GetAppListQuery::default(),
                AppLoginState::NeverLoggedIn,
                page_model,
            )
            .await
            .unwrap();
        assert_eq!(never.pagination.total, 1);
        assert_eq!(never.list[0].id.as_deref(), Some("app-never"));
        assert_eq!(never.list[0].login_count, 0);
    }

    #[tokio::test]
    async fn counts_catalog_apps_including_approval_apps_with_group_filter() {
        let service = service(vec![
            catalog_app(
                "app-1",
                AppProtocol::Oidc,
                AuthorizationType::Approval,
                false,
                Some("group-1"),
            ),
            catalog_app(
                "app-2",
                AppProtocol::Oidc,
                AuthorizationType::AllAccess,
                true,
                Some("group-2"),
            ),
            catalog_app(
                "app-3",
                AppProtocol::Oidc,
                AuthorizationType::Authorization,
                true,
                None,
            ),
        ]);
        let subjects = vec!["user-1".to_string(), "group-1".to_string()];
        assert_eq!(
            service
                .get_catalog_app_count("user-1", &subjects, None)
                .await
                .unwrap(),
            3
        );
        assert_eq!(
            service
                .get_catalog_app_count("user-1", &subjects, Some(""))
                .await
                .unwrap(),
            3
        );
        assert_eq!(
            service
                .get_catalog_app_count("user-1", &subjects, Some("group-1"))
                .await
                .unwrap(),
            1
        );
        assert_eq!(
            service
                .get_catalog_app_count("user-1", &subjects, Some("missing"))
                .await
                .unwrap(),
            0
        );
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
            last_user_id: Mutex::new(None),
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
