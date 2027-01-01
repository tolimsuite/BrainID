use std::any::Any;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_application_core::exception::app_not_exist_exception;
use brainid_application_core::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppCertRepository,
    AppGroupAssociationRepository, AppOidcConfigRepository, AppRepository,
};
use brainid_application_core::validation::constraint_violation_exception;
use brainid_application_core::{ApplicationIdentity, ApplicationService, ConfigMap};
use brainid_communal::entity::app::{AppEntity, AppOidcConfigEntity};
use brainid_communal::enums::app::{AppCertUsingType, AppProtocol, AppType, AuthorizationType};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use chrono::Duration;

use crate::application_service::OidcApplicationService;
use crate::contract::AppOidcStandardSaveConfigParam;
use crate::converter::AppOidcStandardConfigConverter;
use crate::icon::BASE64_ICON;
use crate::model::OidcProtocolConfig;
use crate::oidc_application_service_base::OidcApplicationServiceBase;

pub struct OidcStandardApplicationService {
    service: OidcApplicationServiceBase,
    oidc_public_base_url: String,
}

impl OidcStandardApplicationService {
    pub fn new(
        app_cert_repository: Arc<dyn AppCertRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
        app_repository: Arc<dyn AppRepository>,
        app_oidc_config_repository: Arc<dyn AppOidcConfigRepository>,
        oidc_public_base_url: impl Into<String>,
    ) -> Self {
        Self {
            service: OidcApplicationServiceBase::new(
                app_cert_repository,
                app_group_association_repository,
                app_account_repository,
                app_access_policy_repository,
                app_repository,
                app_oidc_config_repository,
            ),
            oidc_public_base_url: oidc_public_base_url.into(),
        }
    }

    fn identity() -> ApplicationIdentity<'static> {
        ApplicationIdentity {
            code: "oidc",
            app_type: AppType::Standard,
            protocol: AppProtocol::Oidc,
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
impl OidcApplicationService for OidcStandardApplicationService {
    async fn get_protocol_config(
        &self,
        app_code: &str,
    ) -> Result<OidcProtocolConfig, BrainIdException> {
        self.service.get_protocol_config(app_code).await
    }
}

#[async_trait]
impl ApplicationService for OidcStandardApplicationService {
    fn code(&self) -> String {
        "oidc".to_string()
    }

    fn name(&self) -> String {
        "OIDC".to_string()
    }

    fn description(&self) -> String {
        Messages::get0("application.oidc.description")
    }

    fn app_type(&self) -> AppType {
        AppType::Standard
    }

    fn protocol(&self) -> AppProtocol {
        AppProtocol::Oidc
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
        let app_id = app_entity.base.id.clone();
        self.service
            .cert()
            .create_certificate(
                app_id.as_deref().unwrap_or_default(),
                app_entity.code.as_deref().unwrap_or_default(),
                AppCertUsingType::OidcJwk,
            )
            .await?;
        let entity = AppOidcConfigEntity {
            app_id: app_id.clone(),

            client_auth_methods: vec![
                "client_secret_post".to_string(),
                "client_secret_basic".to_string(),
            ],
            auth_grant_types: vec![
                "refresh_token".to_string(),
                "client_credentials".to_string(),
                "authorization_code".to_string(),
            ],
            response_types: vec![
                "code".to_string(),
                "token".to_string(),
                "id_token".to_string(),
                "token id_token".to_string(),
            ],
            redirect_uris: Vec::new(),
            grant_scopes: vec!["openid".to_string()],
            require_auth_consent: Some(false),
            require_proof_key: Some(true),
            token_endpoint_auth_signing_algorithm: Some("RS256".to_string()),
            authorization_code_time_to_live: Some(Duration::minutes(5)),
            device_code_time_to_live: Some(Duration::minutes(5)),
            refresh_token_time_to_live: Some(Duration::minutes(43200)),
            access_token_time_to_live: Some(Duration::minutes(20)),
            access_token_format: Some("reference".to_string()),
            id_token_time_to_live: Some(Duration::minutes(30)),
            id_token_signature_algorithm: Some("RS256".to_string()),
            reuse_refresh_token: Some(false),
            ..AppOidcConfigEntity::default()
        };
        self.service
            .app_oidc_config_repository()
            .save(entity)
            .await?;
        Ok(app_id.unwrap_or_default())
    }

    async fn delete(&self, app_id: &str) -> Result<(), BrainIdException> {
        self.service.delete(app_id).await
    }

    async fn save_config(&self, app_id: &str, config: ConfigMap) -> Result<(), BrainIdException> {
        let model: AppOidcStandardSaveConfigParam =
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
            .app_oidc_config_repository()
            .find_by_app_id(app_id)
            .await?
            .ok_or_else(|| {
                Self::log_save_failed(app_id);
                app_not_exist_exception()
            })?;
        let converted =
            AppOidcStandardConfigConverter::app_oidc_standard_save_config_param_to_entity(&model);
        entity.client_auth_methods = model.client_auth_methods.clone();
        if let Some(values) = &model.auth_grant_types {
            entity.auth_grant_types = values.clone();
        }
        if let Some(values) = &model.redirect_uris {
            entity.redirect_uris = values.clone();
        }
        entity.post_logout_redirect_uris = model.post_logout_redirect_uris.clone();
        if let Some(values) = &model.grant_scopes {
            entity.grant_scopes = values.clone();
        }
        if converted.require_auth_consent.is_some() {
            entity.require_auth_consent = converted.require_auth_consent;
        }
        if converted.require_proof_key.is_some() {
            entity.require_proof_key = converted.require_proof_key;
        }
        if converted.token_endpoint_auth_signing_algorithm.is_some() {
            entity.token_endpoint_auth_signing_algorithm =
                converted.token_endpoint_auth_signing_algorithm;
        }
        if converted.refresh_token_time_to_live.is_some() {
            entity.refresh_token_time_to_live = converted.refresh_token_time_to_live;
        }
        if converted.authorization_code_time_to_live.is_some() {
            entity.authorization_code_time_to_live = converted.authorization_code_time_to_live;
        }
        if converted.device_code_time_to_live.is_some() {
            entity.device_code_time_to_live = converted.device_code_time_to_live;
        }
        if converted.id_token_time_to_live.is_some() {
            entity.id_token_time_to_live = converted.id_token_time_to_live;
        }
        if converted.access_token_time_to_live.is_some() {
            entity.access_token_time_to_live = converted.access_token_time_to_live;
        }
        if converted.id_token_signature_algorithm.is_some() {
            entity.id_token_signature_algorithm = converted.id_token_signature_algorithm;
        }
        if converted.access_token_format.is_some() {
            entity.access_token_format = converted.access_token_format;
        }
        if converted.reuse_refresh_token.is_some() {
            entity.reuse_refresh_token = converted.reuse_refresh_token;
        }
        self.service.app_oidc_config_repository().save(entity).await
    }

    async fn get_config(&self, app_id: &str) -> Result<serde_json::Value, BrainIdException> {
        let po = self
            .service
            .app_oidc_config_repository()
            .get_by_app_id(app_id)
            .await?;
        let result = AppOidcStandardConfigConverter::entity_converter_to_oidc_config_result(
            po.as_ref(),
            &self.oidc_public_base_url,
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

    use brainid_communal::entity::app::row::AppOidcConfigRow;
    use brainid_communal::entity::app::{
        AppAccountEntity, AppCertEntity, AppGroupAssociationEntity,
    };
    use brainid_support::i18n::{Locale, with_locale};
    use brainid_support::repository::base::BaseEntity;
    use brainid_support::util::cert::{encode_pem_private_key, encode_pem_public_key};
    use brainid_support::util::rsa::get_keys;

    use super::*;

    #[derive(Default)]
    struct FakeRepos {
        apps: Mutex<HashMap<String, AppEntity>>,
        oidc_entities: Mutex<HashMap<String, AppOidcConfigEntity>>,
        oidc_pos: Mutex<HashMap<String, AppOidcConfigRow>>,
        oidc_by_code: Mutex<HashMap<String, AppOidcConfigRow>>,
        certs: Mutex<Vec<AppCertEntity>>,
        next_id: AtomicUsize,
        deleted_apps: Mutex<Vec<String>>,
        deleted_accounts: Mutex<Vec<String>>,
        deleted_policies: Mutex<Vec<String>>,
        deleted_oidc: Mutex<Vec<String>>,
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
                    name: Some("OIDC app".to_string()),
                    code: Some("oidc-app".to_string()),
                    template: Some("oidc".to_string()),
                    ..AppEntity::default()
                },
            );
        }

        fn seed_cert(&self, app_id: &str) {
            let keys = get_keys(2048).expect("keys are generated");
            self.certs.lock().unwrap().push(AppCertEntity {
                base: BaseEntity {
                    id: Some("cert-1".to_string()),
                    ..Default::default()
                },
                app_id: Some(app_id.to_string()),
                using_type: Some(AppCertUsingType::OidcJwk),
                private_key: Some(
                    encode_pem_private_key(&keys.private_key).expect("private key encodes"),
                ),
                public_key: Some(
                    encode_pem_public_key(&keys.public_key).expect("public key encodes"),
                ),
                ..AppCertEntity::default()
            });
        }

        fn seed_po(&self, po: AppOidcConfigRow) {
            let app_id = po.entity.app_id.clone().unwrap_or_default();
            let app_code = po.app_code.clone().unwrap_or_default();
            self.oidc_pos.lock().unwrap().insert(app_id, po.clone());
            self.oidc_by_code.lock().unwrap().insert(app_code, po);
        }
    }

    #[async_trait]
    impl AppRepository for FakeRepos {
        async fn save(&self, mut entity: AppEntity) -> Result<AppEntity, BrainIdException> {
            if entity.base.id.is_none() {
                let next = self.next_id.fetch_add(1, Ordering::SeqCst) + 1;
                entity.base.id = Some(format!("app-{next}"));
            }
            entity.code = Some("generated-code".to_string());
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
    impl AppOidcConfigRepository for FakeRepos {
        async fn find_by_app_code(
            &self,
            app_code: &str,
        ) -> Result<Option<AppOidcConfigRow>, BrainIdException> {
            Ok(self.oidc_by_code.lock().unwrap().get(app_code).cloned())
        }

        async fn find_by_app_id(
            &self,
            app_id: &str,
        ) -> Result<Option<AppOidcConfigEntity>, BrainIdException> {
            Ok(self.oidc_entities.lock().unwrap().get(app_id).cloned())
        }

        async fn get_by_app_id(
            &self,
            app_id: &str,
        ) -> Result<Option<AppOidcConfigRow>, BrainIdException> {
            Ok(self.oidc_pos.lock().unwrap().get(app_id).cloned())
        }

        async fn save(&self, entity: AppOidcConfigEntity) -> Result<(), BrainIdException> {
            self.oidc_entities
                .lock()
                .unwrap()
                .insert(entity.app_id.clone().unwrap_or_default(), entity);
            Ok(())
        }

        async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
            self.deleted_oidc.lock().unwrap().push(app_id.to_string());
            Ok(())
        }
    }

    fn service(repos: Arc<FakeRepos>) -> OidcStandardApplicationService {
        let certs: Arc<dyn AppCertRepository> = repos.clone();
        let groups: Arc<dyn AppGroupAssociationRepository> = repos.clone();
        let accounts: Arc<dyn AppAccountRepository> = repos.clone();
        let policies: Arc<dyn AppAccessPolicyRepository> = repos.clone();
        let apps: Arc<dyn AppRepository> = repos.clone();
        let oidc: Arc<dyn AppOidcConfigRepository> = repos;
        OidcStandardApplicationService::new(
            certs,
            groups,
            accounts,
            policies,
            apps,
            oidc,
            "https://auth.example.com",
        )
    }

    fn full_oidc_po() -> AppOidcConfigRow {
        AppOidcConfigRow {
            entity: AppOidcConfigEntity {
                app_id: Some("app-1".to_string()),
                client_auth_methods: vec!["client_secret_basic".to_string()],
                auth_grant_types: vec!["authorization_code".to_string()],
                response_types: vec!["code".to_string()],
                redirect_uris: vec!["https://app.example.com/callback".to_string()],
                post_logout_redirect_uris: vec!["https://app.example.com/logout".to_string()],
                grant_scopes: vec!["openid".to_string()],
                require_auth_consent: Some(true),
                require_proof_key: Some(true),
                token_endpoint_auth_signing_algorithm: Some("RS256".to_string()),
                refresh_token_time_to_live: Some(Duration::minutes(30)),
                authorization_code_time_to_live: Some(Duration::minutes(5)),
                device_code_time_to_live: Some(Duration::minutes(5)),
                id_token_time_to_live: Some(Duration::minutes(30)),
                access_token_time_to_live: Some(Duration::minutes(20)),
                id_token_signature_algorithm: Some("RS256".to_string()),
                access_token_format: Some("reference".to_string()),
                reuse_refresh_token: Some(false),
                ..AppOidcConfigEntity::default()
            },
            app_code: Some("oidc-app".to_string()),
            app_name: Some("OIDC app".to_string()),
            app_template: Some("oidc".to_string()),
            client_id: Some("client-1".to_string()),
            client_secret: Some("secret-1".to_string()),
            init_login_url: Some("https://auth.example.com/login".to_string()),
            authorization_type: Some(AuthorizationType::Authorization),
            enabled: Some(true),
            configured: Some(true),
        }
    }

    fn valid_config() -> serde_json::Value {
        serde_json::json!({
            "authGrantTypes": ["authorization_code"],
            "redirectUris": ["https://app.example.com/callback"],
            "grantScopes": ["openid"],
            "clientAuthMethods": ["client_secret_basic"],
            "requireProofKey": true,
            "accessTokenTimeToLive": 20,
            "refreshTokenTimeToLive": 30,
            "authorizationCodeTimeToLive": 5,
            "idTokenTimeToLive": 30,
            "idTokenSignatureAlgorithm": "RS256",
            "accessTokenFormat": "reference",
            "reuseRefreshToken": false,
            "requireAuthConsent": true
        })
    }

    #[tokio::test]
    async fn returns_localized_description() {
        let service = service(Arc::new(FakeRepos::default()));
        let english = with_locale(Locale::EnUs, async { service.description() }).await;
        assert!(english.contains("OIDC (OpenID Connect)"));
        let chinese = with_locale(Locale::ZhCn, async { service.description() }).await;
        assert!(chinese.contains("OIDC（OpenID Connect）"));
    }

    #[tokio::test]
    async fn exposes_service_metadata_with_lowercase_code() {
        let service = service(Arc::new(FakeRepos::default()));
        assert_eq!(service.code(), "oidc");
        assert_eq!(service.name(), "OIDC");
        assert_eq!(service.app_type(), AppType::Standard);
        assert_eq!(service.protocol(), AppProtocol::Oidc);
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
        assert_eq!(*repos.deleted_certs.lock().unwrap(), vec!["app-1"]);
        assert_eq!(*repos.deleted_oidc.lock().unwrap(), vec!["app-1"]);
    }

    #[tokio::test]
    async fn returns_protocol_config_with_rsa_jwk() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_po(full_oidc_po());
        repos.seed_cert("app-1");
        let config = service(repos)
            .get_protocol_config("oidc-app")
            .await
            .unwrap();
        assert_eq!(config.app_id, "app-1");
        assert_eq!(config.app_code, "oidc-app");
        assert_eq!(config.client_auth_methods, vec!["client_secret_basic"]);
        assert_eq!(config.require_auth_consent, Some(true));
        assert_eq!(config.require_proof_key, Some(true));
        assert_eq!(
            config.refresh_token_time_to_live,
            Some(Duration::minutes(30))
        );
        assert_eq!(config.jwks.len(), 1);
        assert_eq!(config.jwks[0].kty, "RSA");
        assert_eq!(config.jwks[0].kid, "cert-1");
        assert!(!config.jwks[0].n.is_empty());
        assert!(config.jwks[0].d.len() > 100);
    }

    #[tokio::test]
    async fn missing_config_or_cert_reports_not_found_errors() {
        let repos = Arc::new(FakeRepos::default());
        let error = service(repos.clone())
            .get_protocol_config("oidc-app")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
        repos.seed_po(full_oidc_po());
        let error = service(repos.clone())
            .get_protocol_config("oidc-app")
            .await
            .unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.application.app.cert_not_found")
        );
        repos.certs.lock().unwrap().push(AppCertEntity {
            base: BaseEntity {
                id: Some("bad-cert".to_string()),
                ..Default::default()
            },
            app_id: Some("app-1".to_string()),
            using_type: Some(AppCertUsingType::OidcJwk),
            private_key: Some("not-a-key".to_string()),
            public_key: Some("not-a-key".to_string()),
            ..AppCertEntity::default()
        });
        let error = service(repos)
            .get_protocol_config("oidc-app")
            .await
            .unwrap_err();
        assert!(error.description().starts_with("选择 JWK 失败"));
    }

    #[tokio::test]
    async fn get_config_serializes_the_converted_result() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_po(full_oidc_po());
        let value = service(repos).get_config("app-1").await.unwrap();
        assert_eq!(value["initLoginUrl"], "https://auth.example.com/login");
        assert_eq!(value["authorizationType"], "authorization");
        assert_eq!(value["accessTokenTimeToLive"], "20");
        assert_eq!(value["requireAuthConsent"], true);
        assert_eq!(
            value["protocolEndpoint"]["issuer"],
            "https://auth.example.com/connect/oidc-app"
        );
    }

    #[tokio::test]
    async fn get_config_for_missing_po_returns_empty_result_object() {
        let value = service(Arc::new(FakeRepos::default()))
            .get_config("missing")
            .await
            .unwrap();
        assert!(value.is_object());
        assert!(value["initLoginUrl"].is_null());
        assert!(value["redirectUris"].is_null());
        assert!(value["clientAuthMethods"].is_null());
        assert!(value["protocolEndpoint"].is_null());
    }

    #[tokio::test]
    async fn save_config_merges_fields_without_enabling_public_client_auth() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_app("app-1");
        repos.oidc_entities.lock().unwrap().insert(
            "app-1".to_string(),
            AppOidcConfigEntity {
                base: BaseEntity {
                    id: Some("oidc-row-1".to_string()),
                    create_by: Some("admin".to_string()),
                    ..Default::default()
                },
                app_id: Some("app-1".to_string()),
                client_auth_methods: vec!["client_secret_basic".to_string()],
                response_types: vec!["code".to_string()],
                device_code_time_to_live: Some(Duration::minutes(7)),
                ..AppOidcConfigEntity::default()
            },
        );
        let mut config = valid_config();
        config["initLoginUrl"] = serde_json::json!("https://auth.example.com/login");
        config["unknownField"] = serde_json::json!(1);
        service(repos.clone())
            .save_config("app-1", config.as_object().unwrap().clone())
            .await
            .unwrap();
        {
            let apps = repos.apps.lock().unwrap();
            let app = apps.get("app-1").unwrap();
            assert_eq!(app.configured, Some(true));
            assert_eq!(
                app.init_login_url.as_deref(),
                Some("https://auth.example.com/login")
            );
        }
        {
            let entities = repos.oidc_entities.lock().unwrap();
            let entity = entities.get("app-1").unwrap();
            assert_eq!(entity.base.id.as_deref(), Some("oidc-row-1"));
            assert_eq!(entity.base.create_by.as_deref(), Some("admin"));
            assert_eq!(entity.response_types, vec!["code"]);
            assert_eq!(entity.device_code_time_to_live, Some(Duration::minutes(7)));
            assert_eq!(entity.auth_grant_types, vec!["authorization_code"]);
            assert_eq!(
                entity.redirect_uris,
                vec!["https://app.example.com/callback"]
            );
            assert_eq!(entity.grant_scopes, vec!["openid"]);
            assert_eq!(entity.require_proof_key, Some(true));
            assert_eq!(entity.client_auth_methods, vec!["client_secret_basic"]);
            assert_eq!(
                entity.refresh_token_time_to_live,
                Some(Duration::minutes(30))
            );
            assert_eq!(
                entity.access_token_time_to_live,
                Some(Duration::minutes(20))
            );
            assert_eq!(entity.token_endpoint_auth_signing_algorithm, None);
            assert_eq!(entity.reuse_refresh_token, Some(false));
        }
        let mut disabled = valid_config();
        disabled["requireProofKey"] = serde_json::json!(false);
        service(repos.clone())
            .save_config("app-1", disabled.as_object().unwrap().clone())
            .await
            .unwrap();
        let entities = repos.oidc_entities.lock().unwrap();
        assert_eq!(
            entities.get("app-1").unwrap().client_auth_methods,
            vec!["client_secret_basic"]
        );
    }

    #[tokio::test]
    async fn save_config_can_clear_allowlists() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_app("app-1");
        repos
            .oidc_entities
            .lock()
            .unwrap()
            .insert("app-1".to_string(), full_oidc_po().entity);
        let mut config = valid_config();
        config["redirectUris"] = serde_json::json!([]);
        config["postLogoutRedirectUris"] = serde_json::json!([]);
        config["authGrantTypes"] = serde_json::json!([]);
        config["clientAuthMethods"] = serde_json::json!([]);
        config["grantScopes"] = serde_json::json!([]);
        config["requireProofKey"] = serde_json::json!(false);
        service(repos.clone())
            .save_config("app-1", config.as_object().unwrap().clone())
            .await
            .unwrap();
        let entities = repos.oidc_entities.lock().unwrap();
        let entity = entities.get("app-1").unwrap();
        assert!(entity.redirect_uris.is_empty());
        assert!(entity.post_logout_redirect_uris.is_empty());
        assert!(entity.auth_grant_types.is_empty());
        assert!(entity.client_auth_methods.is_empty());
        assert!(entity.grant_scopes.is_empty());
    }

    #[tokio::test]
    async fn save_config_rejects_validation_and_missing_records() {
        let repos = Arc::new(FakeRepos::default());
        let error = service(repos.clone())
            .save_config("app-1", ConfigMap::new())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "constraint_violation_exception");
        assert_eq!(error.http_status(), 400);
        let mut malformed = ConfigMap::new();
        malformed.insert("accessTokenTimeToLive".to_string(), serde_json::json!("x"));
        let error = service(repos.clone())
            .save_config("app-1", malformed)
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "unknown_exception");
        let error = service(repos.clone())
            .save_config("missing", valid_config().as_object().unwrap().clone())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
        repos.seed_app("app-1");
        let error = service(repos.clone())
            .save_config("app-1", valid_config().as_object().unwrap().clone())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_not_exist");
        assert_eq!(
            repos.apps.lock().unwrap().get("app-1").unwrap().configured,
            Some(true)
        );
    }

    #[tokio::test]
    async fn save_config_defaults_omitted_require_proof_key_to_true() {
        let repos = Arc::new(FakeRepos::default());
        repos.seed_app("app-1");
        let mut entity = full_oidc_po().entity;
        entity.require_proof_key = Some(false);
        repos
            .oidc_entities
            .lock()
            .unwrap()
            .insert("app-1".to_string(), entity);
        let mut config = valid_config();
        config.as_object_mut().unwrap().remove("requireProofKey");
        service(repos.clone())
            .save_config("app-1", config.as_object().unwrap().clone())
            .await
            .unwrap();
        let entities = repos.oidc_entities.lock().unwrap();
        assert_eq!(entities.get("app-1").unwrap().require_proof_key, Some(true));
    }

    #[tokio::test]
    async fn create_saves_defaults_and_oidc_jwk_certificate() {
        let repos = Arc::new(FakeRepos::default());
        let id = service(repos.clone())
            .create("My OIDC", "icon", "remark")
            .await
            .unwrap();
        assert_eq!(id, "app-1");
        let apps = repos.apps.lock().unwrap();
        let app = apps.get("app-1").unwrap();
        assert_eq!(app.name.as_deref(), Some("My OIDC"));
        assert_eq!(app.template.as_deref(), Some("oidc"));
        assert_eq!(app.protocol, Some(AppProtocol::Oidc));
        assert_eq!(
            app.authorization_type,
            Some(AuthorizationType::Authorization)
        );
        drop(apps);
        let entity = repos
            .oidc_entities
            .lock()
            .unwrap()
            .get("app-1")
            .unwrap()
            .clone();
        assert_eq!(
            entity.client_auth_methods,
            vec!["client_secret_post", "client_secret_basic"]
        );
        assert_eq!(
            entity.auth_grant_types,
            vec!["refresh_token", "client_credentials", "authorization_code"]
        );
        assert_eq!(
            entity.response_types,
            vec!["code", "token", "id_token", "token id_token"]
        );
        assert_eq!(entity.grant_scopes, vec!["openid"]);
        assert_eq!(entity.require_auth_consent, Some(false));
        assert_eq!(entity.require_proof_key, Some(true));
        assert_eq!(
            entity.token_endpoint_auth_signing_algorithm.as_deref(),
            Some("RS256")
        );
        assert_eq!(
            entity.authorization_code_time_to_live,
            Some(Duration::minutes(5))
        );
        assert_eq!(entity.device_code_time_to_live, Some(Duration::minutes(5)));
        assert_eq!(
            entity.refresh_token_time_to_live,
            Some(Duration::minutes(43200))
        );
        assert_eq!(
            entity.access_token_time_to_live,
            Some(Duration::minutes(20))
        );
        assert_eq!(entity.access_token_format.as_deref(), Some("reference"));
        assert_eq!(entity.id_token_time_to_live, Some(Duration::minutes(30)));
        assert_eq!(
            entity.id_token_signature_algorithm.as_deref(),
            Some("RS256")
        );
        assert_eq!(entity.reuse_refresh_token, Some(false));
        let certs = repos.certs.lock().unwrap();
        assert_eq!(certs.len(), 1);
        assert_eq!(certs[0].using_type, Some(AppCertUsingType::OidcJwk));
        assert_eq!(certs[0].app_id.as_deref(), Some("app-1"));
    }
}
