use std::any::Any;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_application_core::exception::app_not_exist_exception;
use brainid_application_core::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppCasConfigRepository,
    AppGroupAssociationRepository, AppRepository,
};
use brainid_application_core::validation::constraint_violation_exception;
use brainid_application_core::{ApplicationIdentity, ApplicationService, ConfigMap};
use brainid_communal::entity::app::{AppCasConfigEntity, AppEntity};
use brainid_communal::enums::app::{AppProtocol, AppType, AuthorizationType};
use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use chrono::Duration;

use crate::abstract_cas_application_service::AbstractCasApplicationService;
use crate::application_service::CasApplicationService;
use crate::converter::AppCasConfigConverter;
use crate::icon::BASE64_ICON;
use crate::model::CasProtocolConfig;
use crate::pojo::AppCasSaveConfigParam;

pub struct CasStandardApplicationServiceImpl {
    service: AbstractCasApplicationService,
    uc_public_base_url: String,
}

impl CasStandardApplicationServiceImpl {
    pub fn new(
        app_cas_config_repository: Arc<dyn AppCasConfigRepository>,
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_repository: Arc<dyn AppRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
        uc_public_base_url: impl Into<String>,
    ) -> Self {
        Self {
            service: AbstractCasApplicationService::new(
                app_cas_config_repository,
                app_account_repository,
                app_group_association_repository,
                app_repository,
                app_access_policy_repository,
            ),
            uc_public_base_url: uc_public_base_url.into(),
        }
    }

    fn identity() -> ApplicationIdentity<'static> {
        ApplicationIdentity {
            code: AppProtocol::Cas.code_str(),
            app_type: AppType::Standard,
            protocol: AppProtocol::Cas,
        }
    }

    fn log_save_failed(app_id: &str) {
        tracing::error!(
            "{}",
            Messages::get("log.application.config.save_failed", &[app_id.to_string()])
        );
    }
}

#[async_trait]
impl CasApplicationService for CasStandardApplicationServiceImpl {
    async fn get_protocol_config(
        &self,
        app_code: &str,
    ) -> Result<CasProtocolConfig, BrainIdException> {
        self.service.get_protocol_config(app_code).await
    }
}

#[async_trait]
impl ApplicationService for CasStandardApplicationServiceImpl {
    fn code(&self) -> String {
        AppProtocol::Cas.code_str().to_string()
    }

    fn name(&self) -> String {
        AppProtocol::Cas.desc()
    }

    fn description(&self) -> String {
        Messages::get0("application.cas.description")
    }

    fn app_type(&self) -> AppType {
        AppType::Standard
    }

    fn protocol(&self) -> AppProtocol {
        AppProtocol::Cas
    }

    fn base64_icon(&self) -> String {
        BASE64_ICON.to_string()
    }

    fn as_any(&self) -> &dyn Any {
        self
    }

    async fn create_with_groups(
        &self,
        name: &str,
        icon: &str,
        remark: &str,
        groups: &[String],
    ) -> Result<String, BrainIdException> {
        let app_entity = self
            .service
            .core()
            .create_app_with_groups(
                Self::identity(),
                name,
                icon,
                remark,
                groups,
                AuthorizationType::Authorization,
            )
            .await?;
        let config_entity = AppCasConfigEntity {
            app_id: app_entity.base.id.clone(),
            service_urls: Vec::new(),
            ticket_time_to_live: Some(Duration::seconds(60)),
            pgt_time_to_live: Some(Duration::seconds(28800)),
            ..AppCasConfigEntity::default()
        };
        self.service
            .app_cas_config_repository()
            .save(config_entity)
            .await?;
        Ok(app_entity.base.id.unwrap_or_default())
    }

    async fn delete(&self, app_id: &str) -> Result<(), BrainIdException> {
        self.service.delete(app_id).await
    }

    async fn save_config(&self, app_id: &str, config: ConfigMap) -> Result<(), BrainIdException> {
        let model: AppCasSaveConfigParam =
            serde_json::from_value(serde_json::Value::Object(config))
                .map_err(|error| BrainIdException::new(error.to_string()))?;
        if let Err(violations) = model.validate() {
            return Err(constraint_violation_exception(violations));
        }
        let mut app_entity = self
            .service
            .core()
            .app_repository()
            .find_by_id(app_id)
            .await?
            .ok_or_else(|| {
                Self::log_save_failed(app_id);
                app_not_exist_exception()
            })?;
        app_entity.configured = Some(true);
        app_entity.init_login_url = model.init_login_url.clone();
        self.service
            .core()
            .app_repository()
            .save(app_entity)
            .await?;
        let mut entity = self
            .service
            .app_cas_config_repository()
            .find_by_app_id(app_id)
            .await?
            .ok_or_else(|| {
                Self::log_save_failed(app_id);
                app_not_exist_exception()
            })?;
        let converted = AppCasConfigConverter::app_cas_save_config_param_to_entity(&model);
        entity.service_urls = converted.service_urls;
        if converted.ticket_time_to_live.is_some() {
            entity.ticket_time_to_live = converted.ticket_time_to_live;
        }
        if converted.pgt_time_to_live.is_some() {
            entity.pgt_time_to_live = converted.pgt_time_to_live;
        }
        self.service.app_cas_config_repository().save(entity).await
    }

    async fn get_config(&self, app_id: &str) -> Result<serde_json::Value, BrainIdException> {
        let po = self
            .service
            .app_cas_config_repository()
            .get_by_app_id(app_id)
            .await?;
        let result = AppCasConfigConverter::entity_converter_to_cas_config_result(
            po.as_ref(),
            &self.uc_public_base_url,
        );
        serde_json::to_value(result).map_err(|error| BrainIdException::new(error.to_string()))
    }

    async fn get_default_app_account(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<brainid_application_core::AppAccount, BrainIdException> {
        self.service
            .core()
            .get_default_app_account(app_id, user_id)
            .await
    }

    async fn create_app_with_groups(
        &self,
        name: &str,
        icon: &str,
        remark: &str,
        groups: &[String],
        authorization_type: AuthorizationType,
    ) -> Result<AppEntity, BrainIdException> {
        self.service
            .core()
            .create_app_with_groups(
                Self::identity(),
                name,
                icon,
                remark,
                groups,
                authorization_type,
            )
            .await
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;
    use std::sync::atomic::{AtomicUsize, Ordering};

    use brainid_communal::entity::app::po::AppCasConfigPO;
    use brainid_communal::entity::app::{AppAccountEntity, AppGroupAssociationEntity};
    use brainid_support::i18n::{Locale, with_locale};

    use super::*;

    #[derive(Default)]
    struct FakeRepos {
        apps: Mutex<HashMap<String, AppEntity>>,
        cas_entities: Mutex<HashMap<String, AppCasConfigEntity>>,
        cas_pos: Mutex<HashMap<String, AppCasConfigPO>>,
        cas_by_code: Mutex<HashMap<String, AppCasConfigPO>>,
        next_id: AtomicUsize,
        deleted_apps: Mutex<Vec<String>>,
        deleted_accounts: Mutex<Vec<String>>,
        deleted_policies: Mutex<Vec<String>>,
        deleted_cas: Mutex<Vec<String>>,
        saved_groups: Mutex<Vec<AppGroupAssociationEntity>>,
    }

    impl FakeRepos {
        fn seed_app(&self, id: &str, template: &str) {
            self.apps.lock().unwrap().insert(
                id.to_string(),
                AppEntity {
                    base: brainid_support::repository::base::BaseEntity {
                        id: Some(id.to_string()),
                        ..Default::default()
                    },
                    name: Some("CAS app".to_string()),
                    code: Some("cas-app".to_string()),
                    template: Some(template.to_string()),
                    ..AppEntity::default()
                },
            );
        }

        fn seed_cas_entity(&self, app_id: &str, entity: AppCasConfigEntity) {
            self.cas_entities
                .lock()
                .unwrap()
                .insert(app_id.to_string(), entity);
        }

        fn seed_cas_po(&self, po: AppCasConfigPO) {
            let app_id = po.entity.app_id.clone().unwrap_or_default();
            let app_code = po.app_code.clone().unwrap_or_default();
            self.cas_pos.lock().unwrap().insert(app_id, po.clone());
            self.cas_by_code.lock().unwrap().insert(app_code, po);
        }
    }

    #[async_trait]
    impl AppRepository for FakeRepos {
        async fn save(&self, mut entity: AppEntity) -> Result<AppEntity, BrainIdException> {
            if entity.base.id.is_none() {
                let next = self.next_id.fetch_add(1, Ordering::SeqCst) + 1;
                entity.base.id = Some(format!("app-{next}"));
            }
            self.apps
                .lock()
                .unwrap()
                .insert(entity.base.id.clone().unwrap(), entity.clone());
            Ok(entity)
        }

        async fn find_by_id(&self, app_id: &str) -> Result<Option<AppEntity>, BrainIdException> {
            Ok(self.apps.lock().unwrap().get(app_id).cloned())
        }

        async fn find_by_code(
            &self,
            app_code: &str,
        ) -> Result<Option<AppEntity>, BrainIdException> {
            Ok(self
                .apps
                .lock()
                .unwrap()
                .values()
                .find(|entity| entity.code.as_deref() == Some(app_code))
                .cloned())
        }

        async fn delete_by_id(&self, app_id: &str) -> Result<(), BrainIdException> {
            self.deleted_apps.lock().unwrap().push(app_id.to_string());
            self.apps.lock().unwrap().remove(app_id);
            Ok(())
        }
    }

    #[async_trait]
    impl AppAccountRepository for FakeRepos {
        async fn find_by_app_id_and_user_id_and_defaulted_is_true(
            &self,
            _app_id: &str,
            _user_id: &str,
        ) -> Result<Option<AppAccountEntity>, BrainIdException> {
            Ok(None)
        }

        async fn delete_all_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
            self.deleted_accounts
                .lock()
                .unwrap()
                .push(app_id.to_string());
            Ok(())
        }
    }

    #[async_trait]
    impl AppGroupAssociationRepository for FakeRepos {
        async fn save_all(
            &self,
            entities: Vec<AppGroupAssociationEntity>,
        ) -> Result<(), BrainIdException> {
            self.saved_groups.lock().unwrap().extend(entities);
            Ok(())
        }
    }

    #[async_trait]
    impl AppAccessPolicyRepository for FakeRepos {
        async fn delete_all_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
            self.deleted_policies
                .lock()
                .unwrap()
                .push(app_id.to_string());
            Ok(())
        }
    }

    #[async_trait]
    impl AppCasConfigRepository for FakeRepos {
        async fn find_by_app_code(
            &self,
            app_code: &str,
        ) -> Result<Option<AppCasConfigPO>, BrainIdException> {
            Ok(self.cas_by_code.lock().unwrap().get(app_code).cloned())
        }

        async fn find_by_app_id(
            &self,
            app_id: &str,
        ) -> Result<Option<AppCasConfigEntity>, BrainIdException> {
            Ok(self.cas_entities.lock().unwrap().get(app_id).cloned())
        }

        async fn get_by_app_id(
            &self,
            app_id: &str,
        ) -> Result<Option<AppCasConfigPO>, BrainIdException> {
            Ok(self.cas_pos.lock().unwrap().get(app_id).cloned())
        }

        async fn save(&self, entity: AppCasConfigEntity) -> Result<(), BrainIdException> {
            self.cas_entities
                .lock()
                .unwrap()
                .insert(entity.app_id.clone().unwrap_or_default(), entity);
            Ok(())
        }

        async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
            self.deleted_cas.lock().unwrap().push(app_id.to_string());
            Ok(())
        }
    }

    fn service(repos: Arc<FakeRepos>) -> CasStandardApplicationServiceImpl {
        let cas: Arc<dyn AppCasConfigRepository> = repos.clone();
        let accounts: Arc<dyn AppAccountRepository> = repos.clone();
        let groups: Arc<dyn AppGroupAssociationRepository> = repos.clone();
        let apps: Arc<dyn AppRepository> = repos.clone();
        let policies: Arc<dyn AppAccessPolicyRepository> = repos;
        CasStandardApplicationServiceImpl::new(
            cas,
            accounts,
            groups,
            apps,
            policies,
            "https://uc.example.com",
        )
    }

    fn full_cas_po() -> AppCasConfigPO {
        AppCasConfigPO {
            entity: AppCasConfigEntity {
                app_id: Some("app-1".to_string()),
                service_urls: vec!["https://app.example.com/cas".to_string()],
                ticket_time_to_live: Some(Duration::seconds(90)),
                pgt_time_to_live: Some(Duration::seconds(3600)),
                ..AppCasConfigEntity::default()
            },
            app_code: Some("cas-app".to_string()),
            app_name: Some("CAS app".to_string()),
            app_template: Some("CAS".to_string()),
            client_id: Some("client-1".to_string()),
            client_secret: Some("secret-1".to_string()),
            init_login_url: Some("https://uc.example.com/login".to_string()),
            authorization_type: Some(AuthorizationType::Authorization),
            enabled: Some(true),
            configured: Some(true),
        }
    }

    #[tokio::test]
    async fn returns_localized_description() {
        let service = service(Arc::new(FakeRepos::default()));
        let english = with_locale(Locale::EnUs, async { service.description() }).await;
        assert!(english.contains("CAS (Central Authentication Service)"));
        let chinese = with_locale(Locale::ZhCn, async { service.description() }).await;
        assert!(chinese.contains("CAS（Central Authentication Service）"));
    }

    #[tokio::test]
    async fn exposes_service_metadata() {
        let service = service(Arc::new(FakeRepos::default()));
        assert_eq!(service.code(), "CAS");
        assert_eq!(service.name(), "CAS");
        assert_eq!(service.app_type(), AppType::Standard);
        assert_eq!(service.protocol(), AppProtocol::Cas);
        assert!(
            service
                .base64_icon()
                .starts_with("data:image/svg+xml;base64,")
        );
        assert!(service.form_schema().is_none());
    }

    #[tokio::test]
    async fn deleting_an_application_removes_its_access_policies() {
        let repos = Arc::new(FakeRepos::default());
        service(repos.clone()).delete("app-1").await.unwrap();
        assert_eq!(*repos.deleted_policies.lock().unwrap(), vec!["app-1"]);
        assert_eq!(*repos.deleted_accounts.lock().unwrap(), vec!["app-1"]);
        assert_eq!(*repos.deleted_apps.lock().unwrap(), vec!["app-1"]);
        assert_eq!(*repos.deleted_cas.lock().unwrap(), vec!["app-1"]);
    }

    #[tokio::test]
    async fn returns_protocol_config_from_stored_po() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_cas_po(full_cas_po());
        let config = service(repos).get_protocol_config("cas-app").await.unwrap();
        assert_eq!(config.app_id, "app-1");
        assert_eq!(config.app_name, "CAS app");
        assert_eq!(config.client_id, "client-1");
        assert_eq!(config.client_secret, "secret-1");
        assert_eq!(config.app_code, "cas-app");
        assert_eq!(config.app_template, "CAS");
        assert_eq!(config.service_urls, vec!["https://app.example.com/cas"]);
        assert_eq!(config.ticket_time_to_live, Some(Duration::seconds(90)));
        assert_eq!(config.pgt_time_to_live, Some(Duration::seconds(3600)));
        assert_eq!(config.configured, Some(true));
    }

    #[tokio::test]
    async fn missing_protocol_config_raises_app_not_exist() {
        let error = service(Arc::new(FakeRepos::default()))
            .get_protocol_config("missing")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
    }

    #[tokio::test]
    async fn get_config_serializes_the_converted_result() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_cas_po(full_cas_po());
        let value = service(repos).get_config("app-1").await.unwrap();
        assert_eq!(value["appId"], "app-1");
        assert_eq!(value["ticketTimeToLive"], "90");
        assert_eq!(
            value["protocolEndpoint"]["idpLoginEndpoint"],
            "https://uc.example.com/apis/brainid.tolim.cn/v1/authorize/cas/cas-app/login"
        );
    }

    #[tokio::test]
    async fn get_config_for_missing_po_returns_null_value() {
        let value = service(Arc::new(FakeRepos::default()))
            .get_config("missing")
            .await
            .unwrap();
        assert_eq!(value, serde_json::Value::Null);
    }

    #[tokio::test]
    async fn save_config_updates_app_and_merges_cas_fields() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_app("app-1", "CAS");
        repos.seed_cas_entity(
            "app-1",
            AppCasConfigEntity {
                base: brainid_support::repository::base::BaseEntity {
                    id: Some("cas-row-1".to_string()),
                    create_by: Some("admin".to_string()),
                    remark: Some("keep me".to_string()),
                    ..Default::default()
                },
                app_id: Some("app-1".to_string()),
                service_urls: vec!["https://old.example.com".to_string()],
                ticket_time_to_live: Some(Duration::seconds(30)),
                pgt_time_to_live: Some(Duration::seconds(100)),
            },
        );
        let config = serde_json::json!({
            "initLoginUrl": "https://uc.example.com/login",
            "serviceUrls": ["https://new.example.com/cas"],
            "ticketTimeToLive": 120,
            "pgtTimeToLive": 7200,
            "unknownField": "ignored"
        });
        service(repos.clone())
            .save_config("app-1", config.as_object().unwrap().clone())
            .await
            .unwrap();
        let apps = repos.apps.lock().unwrap();
        let app = apps.get("app-1").unwrap();
        assert_eq!(app.configured, Some(true));
        assert_eq!(
            app.init_login_url.as_deref(),
            Some("https://uc.example.com/login")
        );
        drop(apps);
        let entities = repos.cas_entities.lock().unwrap();
        let entity = entities.get("app-1").unwrap();
        assert_eq!(entity.base.id.as_deref(), Some("cas-row-1"));
        assert_eq!(entity.base.create_by.as_deref(), Some("admin"));
        assert_eq!(entity.base.remark.as_deref(), Some("keep me"));
        assert_eq!(entity.service_urls, vec!["https://new.example.com/cas"]);
        assert_eq!(entity.ticket_time_to_live, Some(Duration::seconds(120)));
        assert_eq!(entity.pgt_time_to_live, Some(Duration::seconds(7200)));
    }

    #[tokio::test]
    async fn save_config_rejects_validation_errors_before_lookup() {
        let repos = Arc::new(FakeRepos::default());
        let error = service(repos.clone())
            .save_config("app-1", ConfigMap::new())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "constraint_violation_exception");
        assert_eq!(error.http_status(), 400);
        assert!(repos.deleted_apps.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn save_config_rejects_malformed_payloads() {
        let mut config = ConfigMap::new();
        config.insert(
            "ticketTimeToLive".to_string(),
            serde_json::Value::String("x".to_string()),
        );
        let error = service(Arc::new(FakeRepos::default()))
            .save_config("app-1", config)
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "unknown_exception");
    }

    fn valid_config() -> ConfigMap {
        serde_json::json!({
            "serviceUrls": ["https://app.example.com/cas"],
            "ticketTimeToLive": 60,
            "pgtTimeToLive": 600
        })
        .as_object()
        .unwrap()
        .clone()
    }

    #[tokio::test]
    async fn save_config_requires_an_existing_app() {
        let error = service(Arc::new(FakeRepos::default()))
            .save_config("missing", valid_config())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
    }

    #[tokio::test]
    async fn save_config_requires_an_existing_cas_config() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_app("app-1", "CAS");
        let error = service(repos.clone())
            .save_config("app-1", valid_config())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
        assert!(repos.apps.lock().unwrap().get("app-1").unwrap().configured == Some(true));
    }

    #[tokio::test]
    async fn create_saves_the_default_cas_config() {
        let repos = Arc::new(FakeRepos::default());
        let id = service(repos.clone())
            .create("My CAS", "icon", "remark")
            .await
            .unwrap();
        assert_eq!(id, "app-1");
        let apps = repos.apps.lock().unwrap();
        let app = apps.get("app-1").unwrap();
        assert_eq!(app.name.as_deref(), Some("My CAS"));
        assert_eq!(app.template.as_deref(), Some("CAS"));
        assert_eq!(app.protocol, Some(AppProtocol::Cas));
        assert_eq!(
            app.authorization_type,
            Some(AuthorizationType::Authorization)
        );
        drop(apps);
        let entities = repos.cas_entities.lock().unwrap();
        let entity = entities.get("app-1").unwrap();
        assert!(entity.service_urls.is_empty());
        assert_eq!(entity.ticket_time_to_live, Some(Duration::seconds(60)));
        assert_eq!(entity.pgt_time_to_live, Some(Duration::seconds(28800)));
    }

    #[tokio::test]
    async fn get_default_app_account_without_account_is_not_found() {
        let error = service(Arc::new(FakeRepos::default()))
            .get_default_app_account("app-1", "user-1")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_account_not_exist");
    }
}
