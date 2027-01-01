use std::any::Any;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_application_core::exception::app_not_exist_exception;
use brainid_application_core::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppFormConfigRepository,
    AppGroupAssociationRepository, AppRepository,
};
use brainid_application_core::validation::constraint_violation_exception;
use brainid_application_core::{ApplicationIdentity, ApplicationService, ConfigMap};
use brainid_communal::entity::app::{AppEntity, AppFormConfigEntity};
use brainid_communal::enums::app::{AppProtocol, AppType, AuthorizationType, FormSubmitType};
use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::application_service::FormApplicationService;
use crate::contract::AppFormSaveConfigParam;
use crate::converter::AppFormConfigConverter;
use crate::form_application_service_base::FormApplicationServiceBase;
use crate::icon::BASE64_ICON;
use crate::model::FormProtocolConfig;

pub struct FormStandardApplicationService {
    service: FormApplicationServiceBase,
    uc_public_base_url: String,
}

impl FormStandardApplicationService {
    pub fn new(
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_form_config_repository: Arc<dyn AppFormConfigRepository>,
        app_repository: Arc<dyn AppRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
        uc_public_base_url: impl Into<String>,
    ) -> Self {
        Self {
            service: FormApplicationServiceBase::new(
                app_repository,
                app_group_association_repository,
                app_account_repository,
                app_form_config_repository,
                app_access_policy_repository,
            ),
            uc_public_base_url: uc_public_base_url.into(),
        }
    }

    fn identity() -> ApplicationIdentity<'static> {
        ApplicationIdentity {
            code: AppProtocol::Form.code_str(),
            app_type: AppType::Standard,
            protocol: AppProtocol::Form,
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
impl FormApplicationService for FormStandardApplicationService {
    async fn get_protocol_config(
        &self,
        app_code: &str,
    ) -> Result<FormProtocolConfig, BrainIdException> {
        self.service.get_protocol_config(app_code).await
    }
}

#[async_trait]
impl ApplicationService for FormStandardApplicationService {
    fn code(&self) -> String {
        AppProtocol::Form.code_str().to_string()
    }

    fn name(&self) -> String {
        AppProtocol::Form.desc()
    }

    fn description(&self) -> String {
        Messages::get0("application.form.description")
    }

    fn app_type(&self) -> AppType {
        AppType::Standard
    }

    fn protocol(&self) -> AppProtocol {
        AppProtocol::Form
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
        let config_entity = AppFormConfigEntity {
            app_id: app_entity.base.id.clone(),
            submit_type: Some(FormSubmitType::Post),
            ..AppFormConfigEntity::default()
        };
        self.service
            .app_form_config_repository()
            .save(config_entity)
            .await?;
        Ok(app_entity.base.id.unwrap_or_default())
    }

    async fn delete(&self, app_id: &str) -> Result<(), BrainIdException> {
        self.service.delete(app_id).await
    }

    async fn save_config(&self, app_id: &str, config: ConfigMap) -> Result<(), BrainIdException> {
        let model: AppFormSaveConfigParam =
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
        let entity = self
            .service
            .app_form_config_repository()
            .find_by_app_id(app_id)
            .await?
            .ok_or_else(|| {
                Self::log_save_failed(app_id);
                app_not_exist_exception()
            })?;
        let mut form_config = AppFormConfigConverter::app_form_save_config_param_to_entity(&model);
        form_config.base.id = entity.base.id;
        form_config.app_id = entity.app_id;
        form_config.base.remark = entity.base.remark;
        form_config.base.create_by = entity.base.create_by;
        form_config.base.create_time = entity.base.create_time;
        self.service
            .app_form_config_repository()
            .save(form_config)
            .await
    }

    async fn get_config(&self, app_id: &str) -> Result<serde_json::Value, BrainIdException> {
        let po = self
            .service
            .app_form_config_repository()
            .get_by_app_id(app_id)
            .await?;
        let result = AppFormConfigConverter::entity_converter_to_form_config_result(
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

    use brainid_communal::entity::app::row::AppFormConfigRow;
    use brainid_communal::entity::app::{AppAccountEntity, AppGroupAssociationEntity, OtherField};
    use brainid_communal::enums::app::FormEncryptType;
    use brainid_support::i18n::{Locale, with_locale};
    use brainid_support::repository::base::BaseEntity;

    use super::*;

    #[derive(Default)]
    struct FakeRepos {
        apps: Mutex<HashMap<String, AppEntity>>,
        form_entities: Mutex<HashMap<String, AppFormConfigEntity>>,
        form_pos: Mutex<HashMap<String, AppFormConfigRow>>,
        form_by_code: Mutex<HashMap<String, AppFormConfigRow>>,
        next_id: AtomicUsize,
        deleted_apps: Mutex<Vec<String>>,
        deleted_accounts: Mutex<Vec<String>>,
        deleted_policies: Mutex<Vec<String>>,
        deleted_form: Mutex<Vec<String>>,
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
                    name: Some("Form app".to_string()),
                    code: Some("form-app".to_string()),
                    template: Some("FORM".to_string()),
                    ..AppEntity::default()
                },
            );
        }

        fn seed_po(&self, po: AppFormConfigRow) {
            let app_id = po.entity.app_id.clone().unwrap_or_default();
            let app_code = po.app_code.clone().unwrap_or_default();
            self.form_pos.lock().unwrap().insert(app_id, po.clone());
            self.form_by_code.lock().unwrap().insert(app_code, po);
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
    impl AppFormConfigRepository for FakeRepos {
        async fn find_by_app_code(
            &self,
            app_code: &str,
        ) -> Result<Option<AppFormConfigRow>, BrainIdException> {
            Ok(self.form_by_code.lock().unwrap().get(app_code).cloned())
        }

        async fn find_by_app_id(
            &self,
            app_id: &str,
        ) -> Result<Option<AppFormConfigEntity>, BrainIdException> {
            Ok(self.form_entities.lock().unwrap().get(app_id).cloned())
        }

        async fn get_by_app_id(
            &self,
            app_id: &str,
        ) -> Result<Option<AppFormConfigRow>, BrainIdException> {
            Ok(self.form_pos.lock().unwrap().get(app_id).cloned())
        }

        async fn save(&self, entity: AppFormConfigEntity) -> Result<(), BrainIdException> {
            self.form_entities
                .lock()
                .unwrap()
                .insert(entity.app_id.clone().unwrap_or_default(), entity);
            Ok(())
        }

        async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
            self.deleted_form.lock().unwrap().push(app_id.to_string());
            Ok(())
        }
    }

    fn service(repos: Arc<FakeRepos>) -> FormStandardApplicationService {
        let accounts: Arc<dyn AppAccountRepository> = repos.clone();
        let groups: Arc<dyn AppGroupAssociationRepository> = repos.clone();
        let form: Arc<dyn AppFormConfigRepository> = repos.clone();
        let apps: Arc<dyn AppRepository> = repos.clone();
        let policies: Arc<dyn AppAccessPolicyRepository> = repos;
        FormStandardApplicationService::new(
            accounts,
            groups,
            form,
            apps,
            policies,
            "https://uc.example.com",
        )
    }

    fn full_form_po() -> AppFormConfigRow {
        AppFormConfigRow {
            entity: AppFormConfigEntity {
                app_id: Some("app-1".to_string()),
                login_url: Some("https://login.example.com".to_string()),
                username_field: Some("username".to_string()),
                password_field: Some("password".to_string()),
                username_encrypt_type: Some(FormEncryptType::Aes),
                username_encrypt_key: Some("username-key".to_string()),
                password_encrypt_type: Some(FormEncryptType::Md5),
                password_encrypt_key: Some("password-key".to_string()),
                submit_type: Some(FormSubmitType::Post),
                other_field: vec![OtherField {
                    field_name: Some("tenant".to_string()),
                    field_value: Some("brainid".to_string()),
                }],
                ..AppFormConfigEntity::default()
            },
            app_code: Some("form-app".to_string()),
            app_name: Some("Form app".to_string()),
            app_template: Some("FORM".to_string()),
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
        assert!(english.contains("Form fill"));
        let chinese = with_locale(Locale::ZhCn, async { service.description() }).await;
        assert!(chinese.contains("表单代填"));
    }

    #[tokio::test]
    async fn returns_localized_name() {
        let service = service(Arc::new(FakeRepos::default()));
        assert_eq!(
            with_locale(Locale::EnUs, async { service.name() }).await,
            "Form fill"
        );
        assert_eq!(
            with_locale(Locale::ZhCn, async { service.name() }).await,
            "表单代填"
        );
    }

    #[tokio::test]
    async fn exposes_service_metadata() {
        let service = service(Arc::new(FakeRepos::default()));
        assert_eq!(service.code(), "FORM");
        assert_eq!(service.app_type(), AppType::Standard);
        assert_eq!(service.protocol(), AppProtocol::Form);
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
        assert_eq!(*repos.deleted_form.lock().unwrap(), vec!["app-1"]);
    }

    #[tokio::test]
    async fn returns_protocol_config_from_stored_po() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_po(full_form_po());
        let config = service(repos)
            .get_protocol_config("form-app")
            .await
            .unwrap();
        assert_eq!(config.app_id, "app-1");
        assert_eq!(
            config.login_url.as_deref(),
            Some("https://login.example.com")
        );
        assert_eq!(config.username_encrypt_type, Some(FormEncryptType::Aes));
        assert_eq!(config.submit_type, Some(FormSubmitType::Post));
        assert_eq!(config.other_field.len(), 1);
        assert_eq!(config.other_field[0].field_name.as_deref(), Some("tenant"));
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
        repos.seed_po(full_form_po());
        let value = service(repos).get_config("app-1").await.unwrap();
        assert_eq!(value["appId"], "app-1");
        assert_eq!(value["loginUrl"], "https://login.example.com");
        assert_eq!(
            value["protocolEndpoint"]["idpSsoEndpoint"],
            "https://uc.example.com/connect/form-app/form/sso"
        );
    }

    #[tokio::test]
    async fn save_config_replaces_the_form_config_and_keeps_identity_fields() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_app("app-1");
        repos.form_entities.lock().unwrap().insert(
            "app-1".to_string(),
            AppFormConfigEntity {
                base: BaseEntity {
                    id: Some("form-row-1".to_string()),
                    create_by: Some("admin".to_string()),
                    create_time: Some(
                        chrono::NaiveDate::from_ymd_opt(2026, 1, 1)
                            .unwrap()
                            .and_hms_opt(0, 0, 0)
                            .unwrap(),
                    ),
                    remark: Some("keep me".to_string()),
                    update_by: Some("old".to_string()),
                    ..Default::default()
                },
                app_id: Some("app-1".to_string()),
                login_url: Some("https://old.example.com".to_string()),
                ..AppFormConfigEntity::default()
            },
        );
        let config = serde_json::json!({
            "initLoginUrl": "https://uc.example.com/login",
            "loginUrl": "https://new.example.com/login",
            "usernameField": "user",
            "passwordField": "pass",
            "usernameEncryptType": "aes",
            "passwordEncryptType": "aes",
            "submitType": "post",
            "otherField": [{"fieldName": "tenant", "fieldValue": "brainid"}]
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
        let entities = repos.form_entities.lock().unwrap();
        let entity = entities.get("app-1").unwrap();
        assert_eq!(entity.base.id.as_deref(), Some("form-row-1"));
        assert_eq!(entity.app_id.as_deref(), Some("app-1"));
        assert_eq!(entity.base.create_by.as_deref(), Some("admin"));
        assert_eq!(entity.base.remark.as_deref(), Some("keep me"));
        assert!(entity.base.create_time.is_some());
        assert_eq!(entity.base.update_by, None);
        assert_eq!(
            entity.login_url.as_deref(),
            Some("https://new.example.com/login")
        );
        assert_eq!(entity.username_field.as_deref(), Some("user"));
        assert_eq!(entity.password_field.as_deref(), Some("pass"));
        assert_eq!(entity.username_encrypt_type, Some(FormEncryptType::Aes));
        assert_eq!(entity.password_encrypt_type, Some(FormEncryptType::Aes));
        assert_eq!(entity.other_field.len(), 1);
    }

    #[tokio::test]
    async fn save_config_rejects_validation_errors() {
        let repositories = Arc::new(FakeRepos::default());
        let error = service(repositories.clone())
            .save_config("app-1", ConfigMap::new())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "constraint_violation_exception");
        assert_eq!(error.http_status(), 400);
        assert!(repositories.apps.lock().unwrap().is_empty());
    }

    fn valid_config() -> ConfigMap {
        serde_json::json!({
            "loginUrl": "https://login.example.com",
            "usernameField": "username",
            "passwordField": "password",
            "passwordEncryptType": "aes",
            "passwordEncryptKey": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa=",
            "submitType": "post"
        })
        .as_object()
        .unwrap()
        .clone()
    }

    #[tokio::test]
    async fn save_config_rejects_get_submission_and_plaintext_passwords() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_app("app-1");
        repos.form_entities.lock().unwrap().insert(
            "app-1".to_string(),
            AppFormConfigEntity {
                app_id: Some("app-1".to_string()),
                ..AppFormConfigEntity::default()
            },
        );
        let mut get_config = valid_config();
        get_config.insert("submitType".to_string(), serde_json::json!("get"));
        let error = service(repos.clone())
            .save_config("app-1", get_config)
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "constraint_violation_exception");
        assert_eq!(error.http_status(), 400);
        let mut plaintext = valid_config();
        plaintext.remove("passwordEncryptType");
        let error = service(repos.clone())
            .save_config("app-1", plaintext)
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "constraint_violation_exception");
        assert_eq!(error.http_status(), 400);
        let mut javascript = valid_config();
        javascript.insert(
            "loginUrl".to_string(),
            serde_json::json!("javascript:alert(1)"),
        );
        let error = service(repos)
            .save_config("app-1", javascript)
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "constraint_violation_exception");
    }

    #[tokio::test]
    async fn save_config_requires_existing_app_and_config() {
        let error = service(Arc::new(FakeRepos::default()))
            .save_config("missing", valid_config())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
        let repos = Arc::new(FakeRepos::default());
        repos.seed_app("app-1");
        let error = service(repos.clone())
            .save_config("app-1", valid_config())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
        assert_eq!(
            repos.apps.lock().unwrap().get("app-1").unwrap().configured,
            Some(true)
        );
    }

    #[tokio::test]
    async fn create_saves_the_default_form_config() {
        let repos = Arc::new(FakeRepos::default());
        let id = service(repos.clone())
            .create("My Form", "icon", "remark")
            .await
            .unwrap();
        assert_eq!(id, "app-1");
        let apps = repos.apps.lock().unwrap();
        let app = apps.get("app-1").unwrap();
        assert_eq!(app.name.as_deref(), Some("My Form"));
        assert_eq!(app.template.as_deref(), Some("FORM"));
        assert_eq!(app.protocol, Some(AppProtocol::Form));
        assert_eq!(
            app.authorization_type,
            Some(AuthorizationType::Authorization)
        );
        drop(apps);
        let entities = repos.form_entities.lock().unwrap();
        assert_eq!(
            entities.get("app-1").unwrap().submit_type,
            Some(FormSubmitType::Post)
        );
    }
}
