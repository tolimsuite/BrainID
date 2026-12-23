use std::any::Any;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_application_core::exception::app_not_exist_exception;
use brainid_application_core::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppCertRepository,
    AppGroupAssociationRepository, AppRepository, AppSamlConfigRepository,
};
use brainid_application_core::validation::constraint_violation_exception;
use brainid_application_core::{ApplicationIdentity, ApplicationService, ConfigMap};
use brainid_communal::entity::app::{AppEntity, AppSamlConfigEntity};
use brainid_communal::enums::app::{
    AppCertUsingType, AppProtocol, AppType, AuthorizationType, SamlNameIdFormat,
    SamlNameIdValueType,
};
use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::util::cert::load_cert_from_string;
use chrono::Duration;

use crate::abstract_saml_application_service::AbstractSamlApplicationService;
use crate::application_service::SamlApplicationService;
use crate::converter::AppSamlConfigConverter;
use crate::icon::BASE64_ICON;
use crate::model::SamlProtocolConfig;
use crate::pojo::AppSamlSaveConfigParam;

pub struct SamlStandardApplicationServiceImpl {
    service: AbstractSamlApplicationService,
    uc_public_base_url: String,
}

impl SamlStandardApplicationServiceImpl {
    pub fn new(
        app_saml_config_repository: Arc<dyn AppSamlConfigRepository>,
        app_cert_repository: Arc<dyn AppCertRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
        app_repository: Arc<dyn AppRepository>,
        uc_public_base_url: impl Into<String>,
    ) -> Self {
        Self {
            service: AbstractSamlApplicationService::new(
                app_saml_config_repository,
                app_cert_repository,
                app_group_association_repository,
                app_account_repository,
                app_access_policy_repository,
                app_repository,
            ),
            uc_public_base_url: uc_public_base_url.into(),
        }
    }

    fn identity() -> ApplicationIdentity<'static> {
        ApplicationIdentity {
            code: AppProtocol::Saml.code_str(),
            app_type: AppType::Standard,
            protocol: AppProtocol::Saml,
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
impl SamlApplicationService for SamlStandardApplicationServiceImpl {
    async fn get_protocol_config(
        &self,
        app_code: &str,
    ) -> Result<SamlProtocolConfig, BrainIdException> {
        self.service.get_protocol_config(app_code).await
    }
}

#[async_trait]
impl ApplicationService for SamlStandardApplicationServiceImpl {
    fn code(&self) -> String {
        AppProtocol::Saml.code_str().to_string()
    }

    fn name(&self) -> String {
        AppProtocol::Saml.desc()
    }

    fn description(&self) -> String {
        Messages::get0("application.saml.description")
    }

    fn app_type(&self) -> AppType {
        AppType::Standard
    }

    fn protocol(&self) -> AppProtocol {
        AppProtocol::Saml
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
        let config_entity = AppSamlConfigEntity {
            app_id: app_entity.base.id.clone(),
            name_id_format: Some(SamlNameIdFormat::Unspecified),
            name_id_value_type: Some(SamlNameIdValueType::Username),
            assertion_time_to_live: Some(Duration::seconds(300)),
            sign_assertion: Some(true),
            require_signed_requests: Some(false),
            encrypt_assertion: Some(false),
            ..AppSamlConfigEntity::default()
        };
        self.service
            .app_saml_config_repository()
            .save(config_entity)
            .await?;
        self.service
            .cert()
            .create_certificate(
                app_entity.base.id.as_deref().unwrap_or_default(),
                app_entity.code.as_deref().unwrap_or_default(),
                AppCertUsingType::SamlSigning,
            )
            .await?;
        Ok(app_entity.base.id.unwrap_or_default())
    }

    async fn delete(&self, app_id: &str) -> Result<(), BrainIdException> {
        self.service.delete(app_id).await
    }

    async fn save_config(&self, app_id: &str, config: ConfigMap) -> Result<(), BrainIdException> {
        let model: AppSamlSaveConfigParam =
            serde_json::from_value(serde_json::Value::Object(config))
                .map_err(|error| BrainIdException::new(error.to_string()))?;
        if let Err(violations) = model.validate() {
            return Err(constraint_violation_exception(violations));
        }
        if let Some(cert) = model.sp_signing_certificate.as_deref()
            && !cert.trim().is_empty()
        {
            load_cert_from_string(cert)?;
        }
        if let Some(cert) = model.sp_encryption_certificate.as_deref()
            && !cert.trim().is_empty()
        {
            load_cert_from_string(cert)?;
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
        app_entity.configured = Some(true);
        app_entity.init_login_url = model.init_login_url.clone();
        self.service
            .cert()
            .core()
            .app_repository()
            .save(app_entity)
            .await?;
        let mut entity = self
            .service
            .app_saml_config_repository()
            .find_by_app_id(app_id)
            .await?
            .ok_or_else(|| {
                Self::log_save_failed(app_id);
                app_not_exist_exception()
            })?;
        let converted = AppSamlConfigConverter::app_saml_save_config_param_to_entity(&model);
        if converted.sp_entity_id.is_some() {
            entity.sp_entity_id = converted.sp_entity_id;
        }
        if converted.acs_url.is_some() {
            entity.acs_url = converted.acs_url;
        }
        if converted.name_id_format.is_some() {
            entity.name_id_format = converted.name_id_format;
        }
        if converted.name_id_value_type.is_some() {
            entity.name_id_value_type = converted.name_id_value_type;
        }
        if converted.assertion_time_to_live.is_some() {
            entity.assertion_time_to_live = converted.assertion_time_to_live;
        }
        if converted.sign_assertion.is_some() {
            entity.sign_assertion = converted.sign_assertion;
        }
        if converted.slo_url.is_some() {
            entity.slo_url = converted.slo_url;
        }
        if converted.sp_signing_certificate.is_some() {
            entity.sp_signing_certificate = converted.sp_signing_certificate;
        }
        if converted.require_signed_requests.is_some() {
            entity.require_signed_requests = converted.require_signed_requests;
        }
        if converted.encrypt_assertion.is_some() {
            entity.encrypt_assertion = converted.encrypt_assertion;
        }
        if converted.sp_encryption_certificate.is_some() {
            entity.sp_encryption_certificate = converted.sp_encryption_certificate;
        }
        self.service.app_saml_config_repository().save(entity).await
    }

    async fn get_config(&self, app_id: &str) -> Result<serde_json::Value, BrainIdException> {
        let po = self
            .service
            .app_saml_config_repository()
            .get_by_app_id(app_id)
            .await?;
        let result = AppSamlConfigConverter::entity_converter_to_saml_config_result(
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

    use brainid_communal::entity::app::po::AppSamlConfigPO;
    use brainid_communal::entity::app::{
        AppAccountEntity, AppCertEntity, AppGroupAssociationEntity,
    };
    use brainid_support::i18n::{Locale, with_locale};
    use brainid_support::repository::base::BaseEntity;

    use super::*;

    #[derive(Default)]
    struct FakeRepos {
        apps: Mutex<HashMap<String, AppEntity>>,
        saml_entities: Mutex<HashMap<String, AppSamlConfigEntity>>,
        saml_pos: Mutex<HashMap<String, AppSamlConfigPO>>,
        saml_by_code: Mutex<HashMap<String, AppSamlConfigPO>>,
        certs: Mutex<Vec<AppCertEntity>>,
        next_id: AtomicUsize,
        deleted_apps: Mutex<Vec<String>>,
        deleted_accounts: Mutex<Vec<String>>,
        deleted_policies: Mutex<Vec<String>>,
        deleted_saml: Mutex<Vec<String>>,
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
                    name: Some("SAML app".to_string()),
                    code: Some("saml-app".to_string()),
                    template: Some("SAML".to_string()),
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
                using_type: Some(AppCertUsingType::SamlSigning),
                private_key: Some("private-pem".to_string()),
                cert: Some("cert-pem".to_string()),
                ..AppCertEntity::default()
            });
        }

        fn seed_po(&self, po: AppSamlConfigPO) {
            let app_id = po.entity.app_id.clone().unwrap_or_default();
            let app_code = po.app_code.clone().unwrap_or_default();
            self.saml_pos.lock().unwrap().insert(app_id, po.clone());
            self.saml_by_code.lock().unwrap().insert(app_code, po);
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
    impl AppSamlConfigRepository for FakeRepos {
        async fn find_by_app_code(
            &self,
            app_code: &str,
        ) -> Result<Option<AppSamlConfigPO>, BrainIdException> {
            Ok(self.saml_by_code.lock().unwrap().get(app_code).cloned())
        }

        async fn find_by_app_id(
            &self,
            app_id: &str,
        ) -> Result<Option<AppSamlConfigEntity>, BrainIdException> {
            Ok(self.saml_entities.lock().unwrap().get(app_id).cloned())
        }

        async fn get_by_app_id(
            &self,
            app_id: &str,
        ) -> Result<Option<AppSamlConfigPO>, BrainIdException> {
            Ok(self.saml_pos.lock().unwrap().get(app_id).cloned())
        }

        async fn save(&self, entity: AppSamlConfigEntity) -> Result<(), BrainIdException> {
            self.saml_entities
                .lock()
                .unwrap()
                .insert(entity.app_id.clone().unwrap_or_default(), entity);
            Ok(())
        }

        async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
            self.deleted_saml.lock().unwrap().push(app_id.to_string());
            Ok(())
        }
    }

    fn service(repos: Arc<FakeRepos>) -> SamlStandardApplicationServiceImpl {
        let saml: Arc<dyn AppSamlConfigRepository> = repos.clone();
        let certs: Arc<dyn AppCertRepository> = repos.clone();
        let groups: Arc<dyn AppGroupAssociationRepository> = repos.clone();
        let accounts: Arc<dyn AppAccountRepository> = repos.clone();
        let policies: Arc<dyn AppAccessPolicyRepository> = repos.clone();
        let apps: Arc<dyn AppRepository> = repos;
        SamlStandardApplicationServiceImpl::new(
            saml,
            certs,
            groups,
            accounts,
            policies,
            apps,
            "https://uc.example.com",
        )
    }

    fn full_saml_po() -> AppSamlConfigPO {
        AppSamlConfigPO {
            entity: AppSamlConfigEntity {
                app_id: Some("app-1".to_string()),
                sp_entity_id: Some("https://sp.example.com".to_string()),
                acs_url: Some("https://sp.example.com/acs".to_string()),
                name_id_format: Some(SamlNameIdFormat::Email),
                name_id_value_type: Some(SamlNameIdValueType::UserId),
                assertion_time_to_live: Some(Duration::seconds(300)),
                sign_assertion: Some(true),
                slo_url: Some("https://sp.example.com/slo".to_string()),
                sp_signing_certificate: Some("sp-signing-cert".to_string()),
                require_signed_requests: Some(false),
                encrypt_assertion: Some(false),
                sp_encryption_certificate: None,
                ..AppSamlConfigEntity::default()
            },
            app_code: Some("saml-app".to_string()),
            app_name: Some("SAML app".to_string()),
            app_template: Some("SAML".to_string()),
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
        assert!(english.contains("SAML 2.0"));
        let chinese = with_locale(Locale::ZhCn, async { service.description() }).await;
        assert!(chinese.contains("SAML 2.0 是一种基于 XML 的单点登录标准"));
    }

    #[tokio::test]
    async fn exposes_service_metadata() {
        let service = service(Arc::new(FakeRepos::default()));
        assert_eq!(service.code(), "SAML");
        assert_eq!(service.name(), "SAML");
        assert_eq!(service.app_type(), AppType::Standard);
        assert_eq!(service.protocol(), AppProtocol::Saml);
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
        assert_eq!(*repos.deleted_saml.lock().unwrap(), vec!["app-1"]);
        assert_eq!(*repos.deleted_certs.lock().unwrap(), vec!["app-1"]);
    }

    #[tokio::test]
    async fn returns_protocol_config_with_signing_certificate() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_po(full_saml_po());
        repos.seed_cert("app-1");
        let config = service(repos)
            .get_protocol_config("saml-app")
            .await
            .unwrap();
        assert_eq!(config.app_id, "app-1");
        assert_eq!(
            config.sp_entity_id.as_deref(),
            Some("https://sp.example.com")
        );
        assert_eq!(config.name_id_format, Some(SamlNameIdFormat::Email));
        assert_eq!(config.assertion_time_to_live, Some(Duration::seconds(300)));
        assert_eq!(config.signing_private_key.as_deref(), Some("private-pem"));
        assert_eq!(config.signing_certificate.as_deref(), Some("cert-pem"));
        assert_eq!(config.configured, Some(true));
    }

    #[tokio::test]
    async fn missing_config_or_cert_reports_not_found_errors() {
        let repos = Arc::new(FakeRepos::default());
        let error = service(repos.clone())
            .get_protocol_config("saml-app")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
        repos.seed_po(full_saml_po());
        let error = service(repos)
            .get_protocol_config("saml-app")
            .await
            .unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.application.app.cert_not_found")
        );
    }

    #[tokio::test]
    async fn get_config_serializes_the_converted_result() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_po(full_saml_po());
        let value = service(repos).get_config("app-1").await.unwrap();
        assert_eq!(value["appId"], "app-1");
        assert_eq!(value["assertionTimeToLive"], "300");
        assert_eq!(
            value["protocolEndpoint"]["idpEntityId"],
            "https://uc.example.com/apis/brainid.tolim.cn/v1/authorize/saml/saml-app"
        );
    }

    #[tokio::test]
    async fn save_config_updates_app_and_merges_saml_fields() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_app("app-1");
        repos.saml_entities.lock().unwrap().insert(
            "app-1".to_string(),
            AppSamlConfigEntity {
                base: BaseEntity {
                    id: Some("saml-row-1".to_string()),
                    create_by: Some("admin".to_string()),
                    ..Default::default()
                },
                app_id: Some("app-1".to_string()),
                sp_entity_id: Some("https://old.example.com".to_string()),
                slo_url: Some("https://keep.example.com/slo".to_string()),
                ..AppSamlConfigEntity::default()
            },
        );
        let config = serde_json::json!({
            "initLoginUrl": "https://uc.example.com/login",
            "spEntityId": "https://sp.example.com",
            "acsUrl": "https://sp.example.com/acs",
            "nameIdFormat": "persistent",
            "nameIdValueType": "username",
            "assertionTimeToLive": 600,
            "signAssertion": true,
            "requireSignedRequests": false,
            "encryptAssertion": false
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
        let entities = repos.saml_entities.lock().unwrap();
        let entity = entities.get("app-1").unwrap();
        assert_eq!(entity.base.id.as_deref(), Some("saml-row-1"));
        assert_eq!(entity.base.create_by.as_deref(), Some("admin"));
        assert_eq!(
            entity.sp_entity_id.as_deref(),
            Some("https://sp.example.com")
        );
        assert_eq!(
            entity.acs_url.as_deref(),
            Some("https://sp.example.com/acs")
        );
        assert_eq!(entity.name_id_format, Some(SamlNameIdFormat::Persistent));
        assert_eq!(
            entity.name_id_value_type,
            Some(SamlNameIdValueType::Username)
        );
        assert_eq!(entity.assertion_time_to_live, Some(Duration::seconds(600)));
        assert_eq!(entity.sign_assertion, Some(true));
        assert_eq!(
            entity.slo_url.as_deref(),
            Some("https://keep.example.com/slo")
        );
    }

    #[tokio::test]
    async fn save_config_rejects_invalid_sp_certificates() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_app("app-1");
        let config = serde_json::json!({
            "spEntityId": "https://sp.example.com",
            "acsUrl": "https://sp.example.com/acs",
            "nameIdFormat": "email",
            "nameIdValueType": "user_id",
            "assertionTimeToLive": 300,
            "signAssertion": true,
            "requireSignedRequests": false,
            "encryptAssertion": false,
            "spSigningCertificate": "not a certificate"
        });
        let error = service(repos)
            .save_config("app-1", config.as_object().unwrap().clone())
            .await
            .unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.support.cert.unrecognized")
        );
    }

    #[tokio::test]
    async fn save_config_reports_validation_and_missing_record_errors() {
        let repos = Arc::new(FakeRepos::default());
        let error = service(repos.clone())
            .save_config("app-1", ConfigMap::new())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "constraint_violation_exception");
        let valid = serde_json::json!({
            "spEntityId": "https://sp.example.com",
            "acsUrl": "https://sp.example.com/acs",
            "nameIdFormat": "email",
            "nameIdValueType": "user_id",
            "assertionTimeToLive": 300,
            "signAssertion": true,
            "requireSignedRequests": false,
            "encryptAssertion": false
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
    async fn create_saves_default_saml_config_and_signing_certificate() {
        let repos = Arc::new(FakeRepos::default());
        let id = service(repos.clone())
            .create("My SAML", "icon", "remark")
            .await
            .unwrap();
        assert_eq!(id, "app-1");
        let apps = repos.apps.lock().unwrap();
        let app = apps.get("app-1").unwrap();
        assert_eq!(app.template.as_deref(), Some("SAML"));
        assert_eq!(app.protocol, Some(AppProtocol::Saml));
        drop(apps);
        let saml = repos.saml_entities.lock().unwrap();
        let entity = saml.get("app-1").unwrap();
        assert_eq!(entity.name_id_format, Some(SamlNameIdFormat::Unspecified));
        assert_eq!(
            entity.name_id_value_type,
            Some(SamlNameIdValueType::Username)
        );
        assert_eq!(entity.assertion_time_to_live, Some(Duration::seconds(300)));
        assert_eq!(entity.sign_assertion, Some(true));
        assert_eq!(entity.require_signed_requests, Some(false));
        assert_eq!(entity.encrypt_assertion, Some(false));
        drop(saml);
        let certs = repos.certs.lock().unwrap();
        assert_eq!(certs.len(), 1);
        assert_eq!(certs[0].using_type, Some(AppCertUsingType::SamlSigning));
        assert_eq!(certs[0].app_id.as_deref(), Some("app-1"));
    }
}
