use std::any::Any;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_application_core::exception::app_not_exist_exception;
use brainid_application_core::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppCertRepository,
    AppGroupAssociationRepository, AppJwtConfigRepository, AppRepository,
};
use brainid_application_core::validation::constraint_violation_exception;
use brainid_application_core::{ApplicationIdentity, ApplicationService, ConfigMap};
use brainid_communal::entity::app::{AppEntity, AppJwtConfigEntity};
use brainid_communal::enums::app::{
    AppCertUsingType, AppProtocol, AppType, AuthorizationType, JwtBindingType,
    JwtIdTokenSubjectType,
};
use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use chrono::Duration;

use crate::abstract_jwt_application_service::AbstractJwtApplicationService;
use crate::application_service::JwtApplicationService;
use crate::converter::AppJwtConfigConverter;
use crate::icon::BASE64_ICON;
use crate::model::JwtProtocolConfig;
use crate::pojo::AppJwtSaveConfigParam;

pub struct JwtStandardApplicationServiceImpl {
    service: AbstractJwtApplicationService,
    uc_public_base_url: String,
}

impl JwtStandardApplicationServiceImpl {
    pub fn new(
        app_jwt_config_repository: Arc<dyn AppJwtConfigRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_cert_repository: Arc<dyn AppCertRepository>,
        app_repository: Arc<dyn AppRepository>,
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
        uc_public_base_url: impl Into<String>,
    ) -> Self {
        Self {
            service: AbstractJwtApplicationService::new(
                app_jwt_config_repository,
                app_group_association_repository,
                app_cert_repository,
                app_repository,
                app_account_repository,
                app_access_policy_repository,
            ),
            uc_public_base_url: uc_public_base_url.into(),
        }
    }

    fn identity() -> ApplicationIdentity<'static> {
        ApplicationIdentity {
            code: AppProtocol::Jwt.code_str(),
            app_type: AppType::Standard,
            protocol: AppProtocol::Jwt,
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
impl JwtApplicationService for JwtStandardApplicationServiceImpl {
    async fn get_protocol_config(
        &self,
        app_code: &str,
    ) -> Result<JwtProtocolConfig, BrainIdException> {
        self.service.get_protocol_config(app_code).await
    }
}

#[async_trait]
impl ApplicationService for JwtStandardApplicationServiceImpl {
    fn code(&self) -> String {
        AppProtocol::Jwt.code_str().to_string()
    }

    fn name(&self) -> String {
        AppProtocol::Jwt.desc()
    }

    fn description(&self) -> String {
        Messages::get0("application.jwt.description")
    }

    fn app_type(&self) -> AppType {
        AppType::Standard
    }

    fn protocol(&self) -> AppProtocol {
        AppProtocol::Jwt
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
            .cert()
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
        let config_entity = AppJwtConfigEntity {
            app_id: app_entity.base.id.clone(),
            binding_type: Some(JwtBindingType::Post),
            id_token_subject_type: Some(JwtIdTokenSubjectType::UserId),
            id_token_time_to_live: Some(Duration::seconds(600)),
            ..AppJwtConfigEntity::default()
        };
        self.service
            .app_jwt_config_repository()
            .save(config_entity)
            .await?;
        self.service
            .cert()
            .create_certificate(
                app_entity.base.id.as_deref().unwrap_or_default(),
                app_entity.code.as_deref().unwrap_or_default(),
                AppCertUsingType::JwtEncrypt,
            )
            .await?;
        Ok(app_entity.base.id.unwrap_or_default())
    }

    async fn delete(&self, app_id: &str) -> Result<(), BrainIdException> {
        self.service.delete(app_id).await
    }

    async fn save_config(&self, app_id: &str, config: ConfigMap) -> Result<(), BrainIdException> {
        let model: AppJwtSaveConfigParam =
            serde_json::from_value(serde_json::Value::Object(config))
                .map_err(|error| BrainIdException::new(error.to_string()))?;
        if let Err(violations) = model.validate() {
            return Err(constraint_violation_exception(violations));
        }
        let mut app_entity = self
            .service
            .cert()
            .core()
            .app_repository()
            .find_by_id(app_id)
            .await?
            .ok_or_else(|| {
                Self::log_save_failed(app_id);
                app_not_exist_exception()
            })?;
        app_entity.init_login_url = model.init_login_url.clone();
        app_entity.configured = Some(true);
        self.service
            .cert()
            .core()
            .app_repository()
            .save(app_entity)
            .await?;
        let mut entity = self
            .service
            .app_jwt_config_repository()
            .find_by_app_id(app_id)
            .await?
            .ok_or_else(|| {
                Self::log_save_failed(app_id);
                app_not_exist_exception()
            })?;
        let converted = AppJwtConfigConverter::app_jwt_save_config_param_to_entity(&model);
        if converted.redirect_url.is_some() {
            entity.redirect_url = converted.redirect_url;
        }
        if converted.target_link_url.is_some() {
            entity.target_link_url = converted.target_link_url;
        }
        if converted.binding_type.is_some() {
            entity.binding_type = converted.binding_type;
        }
        if converted.id_token_subject_type.is_some() {
            entity.id_token_subject_type = converted.id_token_subject_type;
        }
        if converted.id_token_time_to_live.is_some() {
            entity.id_token_time_to_live = converted.id_token_time_to_live;
        }
        if converted.post_logout_redirect_uri.is_some() {
            entity.post_logout_redirect_uri = converted.post_logout_redirect_uri;
        }
        self.service.app_jwt_config_repository().save(entity).await
    }

    async fn get_config(&self, app_id: &str) -> Result<serde_json::Value, BrainIdException> {
        let po = self
            .service
            .app_jwt_config_repository()
            .get_by_app_id(app_id)
            .await?;
        let result = AppJwtConfigConverter::entity_converter_to_jwt_config_result(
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
            .cert()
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
            .cert()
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

    use brainid_communal::entity::app::po::AppJwtConfigPO;
    use brainid_communal::entity::app::{
        AppAccountEntity, AppCertEntity, AppGroupAssociationEntity,
    };
    use brainid_support::i18n::{Locale, with_locale};
    use brainid_support::repository::base::BaseEntity;

    use super::*;

    #[derive(Default)]
    struct FakeRepos {
        apps: Mutex<HashMap<String, AppEntity>>,
        jwt_entities: Mutex<HashMap<String, AppJwtConfigEntity>>,
        jwt_pos: Mutex<HashMap<String, AppJwtConfigPO>>,
        jwt_by_code: Mutex<HashMap<String, AppJwtConfigPO>>,
        certs: Mutex<Vec<AppCertEntity>>,
        next_id: AtomicUsize,
        deleted_apps: Mutex<Vec<String>>,
        deleted_accounts: Mutex<Vec<String>>,
        deleted_policies: Mutex<Vec<String>>,
        deleted_jwt: Mutex<Vec<String>>,
        deleted_certs: Mutex<Vec<String>>,
        saved_groups: Mutex<Vec<AppGroupAssociationEntity>>,
    }

    impl FakeRepos {
        fn seed_app(&self, id: &str) {
            self.apps.lock().unwrap().insert(
                id.to_string(),
                AppEntity {
                    base: BaseEntity {
                        id: Some(id.to_string()),
                        ..Default::default()
                    },
                    name: Some("JWT app".to_string()),
                    code: Some("jwt-app".to_string()),
                    template: Some("JWT".to_string()),
                    ..AppEntity::default()
                },
            );
        }

        fn seed_cert(&self, app_id: &str) {
            self.certs.lock().unwrap().push(AppCertEntity {
                base: BaseEntity {
                    id: Some("cert-1".to_string()),
                    ..Default::default()
                },
                app_id: Some(app_id.to_string()),
                using_type: Some(AppCertUsingType::JwtEncrypt),
                private_key: Some("private-pem".to_string()),
                public_key: Some("public-pem".to_string()),
                ..AppCertEntity::default()
            });
        }

        fn seed_po(&self, po: AppJwtConfigPO) {
            let app_id = po.entity.app_id.clone().unwrap_or_default();
            let app_code = po.app_code.clone().unwrap_or_default();
            self.jwt_pos.lock().unwrap().insert(app_id, po.clone());
            self.jwt_by_code.lock().unwrap().insert(app_code, po);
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
    impl AppCertRepository for FakeRepos {
        async fn save(&self, entity: AppCertEntity) -> Result<(), BrainIdException> {
            self.certs.lock().unwrap().push(entity);
            Ok(())
        }

        async fn find_by_app_id_and_using_type(
            &self,
            app_id: &str,
            using_type: AppCertUsingType,
        ) -> Result<Option<AppCertEntity>, BrainIdException> {
            Ok(self
                .certs
                .lock()
                .unwrap()
                .iter()
                .find(|cert| {
                    cert.app_id.as_deref() == Some(app_id) && cert.using_type == Some(using_type)
                })
                .cloned())
        }

        async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
            self.deleted_certs.lock().unwrap().push(app_id.to_string());
            Ok(())
        }
    }

    #[async_trait]
    impl AppJwtConfigRepository for FakeRepos {
        async fn find_by_app_code(
            &self,
            app_code: &str,
        ) -> Result<Option<AppJwtConfigPO>, BrainIdException> {
            Ok(self.jwt_by_code.lock().unwrap().get(app_code).cloned())
        }

        async fn find_by_app_id(
            &self,
            app_id: &str,
        ) -> Result<Option<AppJwtConfigEntity>, BrainIdException> {
            Ok(self.jwt_entities.lock().unwrap().get(app_id).cloned())
        }

        async fn get_by_app_id(
            &self,
            app_id: &str,
        ) -> Result<Option<AppJwtConfigPO>, BrainIdException> {
            Ok(self.jwt_pos.lock().unwrap().get(app_id).cloned())
        }

        async fn save(&self, entity: AppJwtConfigEntity) -> Result<(), BrainIdException> {
            self.jwt_entities
                .lock()
                .unwrap()
                .insert(entity.app_id.clone().unwrap_or_default(), entity);
            Ok(())
        }

        async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
            self.deleted_jwt.lock().unwrap().push(app_id.to_string());
            Ok(())
        }
    }

    fn service(repos: Arc<FakeRepos>) -> JwtStandardApplicationServiceImpl {
        let jwt: Arc<dyn AppJwtConfigRepository> = repos.clone();
        let groups: Arc<dyn AppGroupAssociationRepository> = repos.clone();
        let certs: Arc<dyn AppCertRepository> = repos.clone();
        let apps: Arc<dyn AppRepository> = repos.clone();
        let accounts: Arc<dyn AppAccountRepository> = repos.clone();
        let policies: Arc<dyn AppAccessPolicyRepository> = repos;
        JwtStandardApplicationServiceImpl::new(
            jwt,
            groups,
            certs,
            apps,
            accounts,
            policies,
            "https://uc.example.com",
        )
    }

    fn full_jwt_po() -> AppJwtConfigPO {
        AppJwtConfigPO {
            entity: AppJwtConfigEntity {
                app_id: Some("app-1".to_string()),
                redirect_url: Some("https://app.example.com/callback".to_string()),
                target_link_url: Some("https://app.example.com/home".to_string()),
                binding_type: Some(JwtBindingType::Post),
                id_token_subject_type: Some(JwtIdTokenSubjectType::UserId),
                id_token_time_to_live: Some(Duration::seconds(600)),
                post_logout_redirect_uri: None,
                ..AppJwtConfigEntity::default()
            },
            app_code: Some("jwt-app".to_string()),
            app_name: Some("JWT app".to_string()),
            app_template: Some("JWT".to_string()),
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
        assert!(english.contains("JWT (JSON Web Token)"));
        let chinese = with_locale(Locale::ZhCn, async { service.description() }).await;
        assert!(chinese.contains("JWT（JSON Web Token）"));
    }

    #[tokio::test]
    async fn exposes_service_metadata() {
        let service = service(Arc::new(FakeRepos::default()));
        assert_eq!(service.code(), "JWT");
        assert_eq!(service.name(), "JWT");
        assert_eq!(service.app_type(), AppType::Standard);
        assert_eq!(service.protocol(), AppProtocol::Jwt);
        assert!(
            service
                .base64_icon()
                .starts_with("data:image/svg+xml;base64,")
        );
    }

    #[tokio::test]
    async fn deleting_an_application_removes_its_access_policies() {
        let repos = Arc::new(FakeRepos::default());
        service(repos.clone()).delete("app-1").await.unwrap();
        assert_eq!(*repos.deleted_policies.lock().unwrap(), vec!["app-1"]);
        assert_eq!(*repos.deleted_accounts.lock().unwrap(), vec!["app-1"]);
        assert_eq!(*repos.deleted_apps.lock().unwrap(), vec!["app-1"]);
        assert_eq!(*repos.deleted_jwt.lock().unwrap(), vec!["app-1"]);
        assert_eq!(*repos.deleted_certs.lock().unwrap(), vec!["app-1"]);
    }

    #[tokio::test]
    async fn returns_protocol_config_with_keys_and_default_logout_uri() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_po(full_jwt_po());
        repos.seed_cert("app-1");
        let config = service(repos).get_protocol_config("jwt-app").await.unwrap();
        assert_eq!(config.app_id, "app-1");
        assert_eq!(config.client_id, "client-1");
        assert_eq!(config.binding_type, Some(JwtBindingType::Post));
        assert_eq!(
            config.id_token_subject_type,
            Some(JwtIdTokenSubjectType::UserId)
        );
        assert_eq!(config.id_token_time_to_live.as_deref(), Some("600"));
        assert_eq!(config.jwt_private_key.as_deref(), Some("private-pem"));
        assert_eq!(config.jwt_public_key.as_deref(), Some("public-pem"));
        assert_eq!(
            config.post_logout_redirect_uri.as_deref(),
            Some("https://app.example.com/home")
        );
        assert_eq!(config.configured, Some(true));
    }

    #[tokio::test]
    async fn keeps_a_non_blank_post_logout_redirect_uri() {
        let repos = Arc::new(FakeRepos::default());
        let mut po = full_jwt_po();
        po.entity.post_logout_redirect_uri = Some("https://app.example.com/logout".to_string());
        repos.seed_po(po);
        repos.seed_cert("app-1");
        let config = service(repos).get_protocol_config("jwt-app").await.unwrap();
        assert_eq!(
            config.post_logout_redirect_uri.as_deref(),
            Some("https://app.example.com/logout")
        );
    }

    #[tokio::test]
    async fn missing_config_or_cert_reports_not_found_errors() {
        let repos = Arc::new(FakeRepos::default());
        let error = service(repos.clone())
            .get_protocol_config("jwt-app")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
        repos.seed_po(full_jwt_po());
        let error = service(repos)
            .get_protocol_config("jwt-app")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "unknown_exception");
        assert_eq!(
            error.description(),
            Messages::get0("error.application.app.cert_not_found")
        );
    }

    #[tokio::test]
    async fn get_config_serializes_the_converted_result() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_po(full_jwt_po());
        let value = service(repos).get_config("app-1").await.unwrap();
        assert_eq!(value["appId"], "app-1");
        assert_eq!(value["idTokenTimeToLive"], "600");
        assert_eq!(
            value["protocolEndpoint"]["idpSsoEndpoint"],
            "https://uc.example.com/apis/brainid.tolim.cn/v1/authorize/jwt/jwt-app/sso"
        );
    }

    #[tokio::test]
    async fn save_config_updates_app_and_merges_jwt_fields() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_app("app-1");
        repos.jwt_entities.lock().unwrap().insert(
            "app-1".to_string(),
            AppJwtConfigEntity {
                base: BaseEntity {
                    id: Some("jwt-row-1".to_string()),
                    create_by: Some("admin".to_string()),
                    ..Default::default()
                },
                app_id: Some("app-1".to_string()),
                redirect_url: Some("https://old.example.com/callback".to_string()),
                target_link_url: Some("https://keep.example.com/home".to_string()),
                ..AppJwtConfigEntity::default()
            },
        );
        let config = serde_json::json!({
            "initLoginUrl": "https://uc.example.com/login",
            "redirectUrl": "https://new.example.com/callback",
            "idTokenSubjectType": "app_user",
            "idTokenTimeToLive": 300,
            "bindingType": "get"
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
        let entities = repos.jwt_entities.lock().unwrap();
        let entity = entities.get("app-1").unwrap();
        assert_eq!(entity.base.id.as_deref(), Some("jwt-row-1"));
        assert_eq!(entity.base.create_by.as_deref(), Some("admin"));
        assert_eq!(
            entity.redirect_url.as_deref(),
            Some("https://new.example.com/callback")
        );
        assert_eq!(
            entity.target_link_url.as_deref(),
            Some("https://keep.example.com/home")
        );
        assert_eq!(entity.binding_type, Some(JwtBindingType::Redirect));
        assert_eq!(
            entity.id_token_subject_type,
            Some(JwtIdTokenSubjectType::AppUser)
        );
        assert_eq!(entity.id_token_time_to_live, Some(Duration::seconds(300)));
    }

    #[tokio::test]
    async fn save_config_rejects_validation_errors_and_missing_records() {
        let repos = Arc::new(FakeRepos::default());
        let error = service(repos.clone())
            .save_config("app-1", ConfigMap::new())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "constraint_violation_exception");
        let valid = serde_json::json!({
            "redirectUrl": "https://app.example.com/callback",
            "idTokenSubjectType": "user_id",
            "idTokenTimeToLive": 600,
            "bindingType": "post"
        });
        let error = service(repos.clone())
            .save_config("missing", valid.as_object().unwrap().clone())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
        repos.seed_app("app-1");
        let error = service(repos)
            .save_config("app-1", valid.as_object().unwrap().clone())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
    }

    #[tokio::test]
    async fn create_saves_default_jwt_config_and_certificate() {
        let repos = Arc::new(FakeRepos::default());
        let id = service(repos.clone())
            .create("My JWT", "icon", "remark")
            .await
            .unwrap();
        assert_eq!(id, "app-1");
        let apps = repos.apps.lock().unwrap();
        let app = apps.get("app-1").unwrap();
        assert_eq!(app.template.as_deref(), Some("JWT"));
        assert_eq!(app.protocol, Some(AppProtocol::Jwt));
        drop(apps);
        let jwt = repos.jwt_entities.lock().unwrap();
        let entity = jwt.get("app-1").unwrap();
        assert_eq!(entity.binding_type, Some(JwtBindingType::Post));
        assert_eq!(
            entity.id_token_subject_type,
            Some(JwtIdTokenSubjectType::UserId)
        );
        assert_eq!(entity.id_token_time_to_live, Some(Duration::seconds(600)));
        drop(jwt);
        let certs = repos.certs.lock().unwrap();
        assert_eq!(certs.len(), 1);
        assert_eq!(certs[0].using_type, Some(AppCertUsingType::JwtEncrypt));
        assert_eq!(certs[0].app_id.as_deref(), Some("app-1"));
    }
}
