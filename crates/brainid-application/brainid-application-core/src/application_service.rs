use std::any::Any;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::entity::app::{AppCertEntity, AppEntity, AppGroupAssociationEntity};
use brainid_communal::enums::app::{AppCertUsingType, AppProtocol, AppType, AuthorizationType};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use brainid_support::util::cert::{
    build_x500_principal, encode_pem_private_key, encode_pem_public_key, get_certificate,
};
use brainid_support::util::rsa::get_keys;
use chrono::{Months, Utc};
use num_bigint::BigInt;

use crate::account::AppAccount;
use crate::exception::{app_account_not_exist_exception, app_create_cert_exception};
use crate::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppCertRepository,
    AppGroupAssociationRepository, AppRepository,
};

pub type ConfigMap = serde_json::Map<String, serde_json::Value>;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct ApplicationIdentity<'a> {
    pub code: &'a str,
    pub app_type: AppType,
    pub protocol: AppProtocol,
}

#[async_trait]
pub trait ApplicationService: Send + Sync {
    fn code(&self) -> String;
    fn name(&self) -> String;
    fn description(&self) -> String;
    fn app_type(&self) -> AppType;
    fn protocol(&self) -> AppProtocol;

    fn form_schema(&self) -> Option<serde_json::Value> {
        None
    }

    fn base64_icon(&self) -> String;
    fn as_any(&self) -> &dyn Any;

    async fn create(
        &self,
        name: &str,
        icon: &str,
        remark: &str,
    ) -> Result<String, BrainIdException> {
        self.create_with_groups(name, icon, remark, &[]).await
    }

    async fn create_with_groups(
        &self,
        name: &str,
        icon: &str,
        remark: &str,
        groups: &[String],
    ) -> Result<String, BrainIdException>;

    async fn delete(&self, app_id: &str) -> Result<(), BrainIdException>;

    async fn save_config(&self, app_id: &str, config: ConfigMap) -> Result<(), BrainIdException>;

    async fn get_config(&self, app_id: &str) -> Result<serde_json::Value, BrainIdException>;

    async fn get_default_app_account(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<AppAccount, BrainIdException>;

    async fn create_app(
        &self,
        name: &str,
        icon: &str,
        remark: &str,
        authorization_type: AuthorizationType,
    ) -> Result<AppEntity, BrainIdException> {
        self.create_app_with_groups(name, icon, remark, &[], authorization_type)
            .await
    }

    async fn create_app_with_groups(
        &self,
        name: &str,
        icon: &str,
        remark: &str,
        groups: &[String],
        authorization_type: AuthorizationType,
    ) -> Result<AppEntity, BrainIdException>;
}

pub struct AbstractApplicationService {
    app_account_repository: Arc<dyn AppAccountRepository>,
    app_repository: Arc<dyn AppRepository>,
    app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
}

impl AbstractApplicationService {
    pub fn new(
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_repository: Arc<dyn AppRepository>,
    ) -> Self {
        Self {
            app_account_repository,
            app_repository,
            app_group_association_repository,
        }
    }

    pub fn app_account_repository(&self) -> &Arc<dyn AppAccountRepository> {
        &self.app_account_repository
    }

    pub fn app_repository(&self) -> &Arc<dyn AppRepository> {
        &self.app_repository
    }

    pub fn app_group_association_repository(&self) -> &Arc<dyn AppGroupAssociationRepository> {
        &self.app_group_association_repository
    }

    pub async fn get_default_app_account(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<AppAccount, BrainIdException> {
        let entity = self
            .app_account_repository
            .find_by_app_id_and_user_id_and_defaulted_is_true(app_id, user_id)
            .await?
            .ok_or_else(app_account_not_exist_exception)?;
        Ok(AppAccount {
            app_id: entity.app_id,
            password: entity.password,
            account: entity.account,
            ..AppAccount::default()
        })
    }

    pub async fn create_app(
        &self,
        identity: ApplicationIdentity<'_>,
        name: &str,
        icon: &str,
        remark: &str,
        authorization_type: AuthorizationType,
    ) -> Result<AppEntity, BrainIdException> {
        let app_entity = AppEntity {
            base: BaseEntity {
                remark: Some(remark.to_string()),
                ..BaseEntity::default()
            },
            name: Some(name.to_string()),
            icon: Some(icon.to_string()),
            code: Some(random_app_code()),
            template: Some(identity.code.to_string()),
            r#type: Some(identity.app_type),
            enabled: Some(true),
            configured: Some(false),
            protocol: Some(identity.protocol),
            client_id: Some(uuid::Uuid::new_v4().simple().to_string()),
            client_secret: Some(uuid::Uuid::new_v4().simple().to_string()),
            authorization_type: Some(authorization_type),
            ..AppEntity::default()
        };
        self.app_repository.save(app_entity).await
    }

    pub async fn create_app_with_groups(
        &self,
        identity: ApplicationIdentity<'_>,
        name: &str,
        icon: &str,
        remark: &str,
        groups: &[String],
        authorization_type: AuthorizationType,
    ) -> Result<AppEntity, BrainIdException> {
        let app_entity = self
            .create_app(identity, name, icon, remark, authorization_type)
            .await?;
        let list = groups
            .iter()
            .map(|group_id| AppGroupAssociationEntity {
                base: BaseEntity::default(),
                group_id: Some(group_id.clone()),
                app: Some(app_entity.clone()),
            })
            .collect();
        self.app_group_association_repository.save_all(list).await?;
        Ok(app_entity)
    }
}

fn random_app_code() -> String {
    const ALPHABET: &[u8] = b"abcdefghijklmnopqrstuvwxyz0123456789";
    let mut rng = rand::rng();
    (0..32)
        .map(|_| {
            let index = rand::Rng::random_range(&mut rng, 0..ALPHABET.len());
            ALPHABET[index] as char
        })
        .collect()
}

pub struct AbstractCertApplicationService {
    core: AbstractApplicationService,
    app_cert_repository: Arc<dyn AppCertRepository>,
    app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
}

impl AbstractCertApplicationService {
    pub fn new(
        app_cert_repository: Arc<dyn AppCertRepository>,
        app_group_association_repository: Arc<dyn AppGroupAssociationRepository>,
        app_account_repository: Arc<dyn AppAccountRepository>,
        app_access_policy_repository: Arc<dyn AppAccessPolicyRepository>,
        app_repository: Arc<dyn AppRepository>,
    ) -> Self {
        Self {
            core: AbstractApplicationService::new(
                app_account_repository,
                app_group_association_repository,
                app_repository,
            ),
            app_cert_repository,
            app_access_policy_repository,
        }
    }

    pub fn core(&self) -> &AbstractApplicationService {
        &self.core
    }

    pub fn app_cert_repository(&self) -> &Arc<dyn AppCertRepository> {
        &self.app_cert_repository
    }

    pub fn app_access_policy_repository(&self) -> &Arc<dyn AppAccessPolicyRepository> {
        &self.app_access_policy_repository
    }

    pub async fn get_default_app_account(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<AppAccount, BrainIdException> {
        self.core.get_default_app_account(app_id, user_id).await
    }

    pub async fn create_app(
        &self,
        identity: ApplicationIdentity<'_>,
        name: &str,
        icon: &str,
        remark: &str,
        authorization_type: AuthorizationType,
    ) -> Result<AppEntity, BrainIdException> {
        self.core
            .create_app(identity, name, icon, remark, authorization_type)
            .await
    }

    pub async fn create_app_with_groups(
        &self,
        identity: ApplicationIdentity<'_>,
        name: &str,
        icon: &str,
        remark: &str,
        groups: &[String],
        authorization_type: AuthorizationType,
    ) -> Result<AppEntity, BrainIdException> {
        self.core
            .create_app_with_groups(identity, name, icon, remark, groups, authorization_type)
            .await
    }

    pub async fn create_certificate(
        &self,
        app_id: &str,
        app_code: &str,
        using_type: AppCertUsingType,
    ) -> Result<(), BrainIdException> {
        let result = self
            .create_certificate_inner(app_id, app_code, using_type)
            .await;
        if result.is_err() {
            tracing::error!("{}", Messages::get0("log.application.cert.create_failed"));
            return Err(app_create_cert_exception());
        }
        Ok(())
    }

    async fn create_certificate_inner(
        &self,
        app_id: &str,
        app_code: &str,
        using_type: AppCertUsingType,
    ) -> Result<(), BrainIdException> {
        let now = Utc::now();
        let not_after = now.checked_add_months(Months::new(120)).ok_or_else(|| {
            BrainIdException::new(Messages::get0("error.support.cert.generate_failed"))
        })?;
        let keys = get_keys(2048)?;
        let common_name = format!("app_{app_code}");
        let name_der = build_x500_principal(
            &common_name,
            "BrainID",
            "Jinan",
            "Shandong",
            "CN",
            "Identity",
        );
        let x500_name = format!(
            "CN={},OU=Identity,O=BrainID,L=Jinan,ST=Shandong,C=CN",
            escape_rfc2253(&common_name)
        );
        let serial = BigInt::from(now.timestamp_millis());
        let certificate = get_certificate(
            &name_der,
            &name_der,
            &serial.to_signed_bytes_be(),
            now,
            not_after,
            &keys.public_key,
            &keys.private_key,
        )?;
        let entity = AppCertEntity {
            base: BaseEntity::default(),
            app_id: Some(app_id.to_string()),
            serial: Some(serial),
            subject: Some(x500_name.clone()),
            issuer: Some(x500_name),
            begin_date: Some(now.naive_utc()),
            end_date: Some(not_after.naive_utc()),
            validity: Some(((not_after - now).num_seconds() / 3600 / 24) as i32),
            sign_algo: Some("SHA256WITHRSA".to_string()),
            key_long: Some(2048),
            private_key: Some(encode_pem_private_key(&keys.private_key)?),
            public_key: Some(encode_pem_public_key(&keys.public_key)?),
            cert: Some(certificate),
            using_type: Some(using_type),
        };
        self.app_cert_repository.save(entity).await
    }
}

fn escape_rfc2253(value: &str) -> String {
    let mut escaped = String::with_capacity(value.len());
    for character in value.chars() {
        if matches!(character, '\\' | ',' | '+' | '"' | '<' | '>' | ';' | '=') {
            escaped.push('\\');
        }
        escaped.push(character);
    }
    escaped
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use brainid_communal::entity::app::AppAccountEntity;

    use super::*;

    #[derive(Default)]
    struct FakeAccounts {
        default: Option<AppAccountEntity>,
        deleted: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl AppAccountRepository for FakeAccounts {
        async fn find_by_app_id_and_user_id_and_defaulted_is_true(
            &self,
            _app_id: &str,
            _user_id: &str,
        ) -> Result<Option<AppAccountEntity>, BrainIdException> {
            Ok(self.default.clone())
        }

        async fn delete_all_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
            self.deleted.lock().unwrap().push(app_id.to_string());
            Ok(())
        }
    }

    #[derive(Default)]
    struct FakeGroups {
        saved: Mutex<Vec<AppGroupAssociationEntity>>,
    }

    #[async_trait]
    impl AppGroupAssociationRepository for FakeGroups {
        async fn save_all(
            &self,
            entities: Vec<AppGroupAssociationEntity>,
        ) -> Result<(), BrainIdException> {
            self.saved.lock().unwrap().extend(entities);
            Ok(())
        }
    }

    #[derive(Default)]
    struct FakeApps {
        stored: Mutex<HashMap<String, AppEntity>>,
        deleted: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl AppRepository for FakeApps {
        async fn save(&self, mut entity: AppEntity) -> Result<AppEntity, BrainIdException> {
            if entity.base.id.is_none() {
                entity.base.id = Some(format!("app-{}", self.stored.lock().unwrap().len() + 1));
            }
            self.stored
                .lock()
                .unwrap()
                .insert(entity.base.id.clone().unwrap(), entity.clone());
            Ok(entity)
        }

        async fn find_by_id(&self, app_id: &str) -> Result<Option<AppEntity>, BrainIdException> {
            Ok(self.stored.lock().unwrap().get(app_id).cloned())
        }

        async fn find_by_code(
            &self,
            app_code: &str,
        ) -> Result<Option<AppEntity>, BrainIdException> {
            Ok(self
                .stored
                .lock()
                .unwrap()
                .values()
                .find(|entity| entity.code.as_deref() == Some(app_code))
                .cloned())
        }

        async fn delete_by_id(&self, app_id: &str) -> Result<(), BrainIdException> {
            self.deleted.lock().unwrap().push(app_id.to_string());
            Ok(())
        }
    }

    struct FakeCerts {
        saved: Mutex<Vec<AppCertEntity>>,
    }

    #[async_trait]
    impl AppCertRepository for FakeCerts {
        async fn save(&self, entity: AppCertEntity) -> Result<(), BrainIdException> {
            self.saved.lock().unwrap().push(entity);
            Ok(())
        }

        async fn find_by_app_id_and_using_type(
            &self,
            _app_id: &str,
            _using_type: AppCertUsingType,
        ) -> Result<Option<AppCertEntity>, BrainIdException> {
            Ok(None)
        }

        async fn delete_by_app_id(&self, _app_id: &str) -> Result<(), BrainIdException> {
            Ok(())
        }
    }

    struct FakePolicies;

    #[async_trait]
    impl AppAccessPolicyRepository for FakePolicies {
        async fn delete_all_by_app_id(&self, _app_id: &str) -> Result<(), BrainIdException> {
            Ok(())
        }
    }

    fn identity() -> ApplicationIdentity<'static> {
        ApplicationIdentity {
            code: "CAS",
            app_type: AppType::Standard,
            protocol: AppProtocol::Cas,
        }
    }

    #[tokio::test]
    async fn returns_the_default_app_account_fields() {
        let accounts = Arc::new(FakeAccounts {
            default: Some(AppAccountEntity {
                app_id: Some("app-1".to_string()),
                user_id: Some("user-1".to_string()),
                account: Some("alice".to_string()),
                password: Some("secret".to_string()),
                defaulted: Some(true),
                ..AppAccountEntity::default()
            }),
            ..FakeAccounts::default()
        });
        let service = AbstractApplicationService::new(
            accounts,
            Arc::new(FakeGroups::default()),
            Arc::new(FakeApps::default()),
        );
        let account = service
            .get_default_app_account("app-1", "user-1")
            .await
            .unwrap();
        assert_eq!(account.app_id.as_deref(), Some("app-1"));
        assert_eq!(account.account.as_deref(), Some("alice"));
        assert_eq!(account.password.as_deref(), Some("secret"));
        assert_eq!(account.user_id, None);
        assert_eq!(account.defaulted, None);
    }

    #[tokio::test]
    async fn missing_default_app_account_raises_not_found() {
        let service = AbstractApplicationService::new(
            Arc::new(FakeAccounts::default()),
            Arc::new(FakeGroups::default()),
            Arc::new(FakeApps::default()),
        );
        let error = service
            .get_default_app_account("app-1", "user-1")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "app_account_not_exist");
        assert_eq!(error.http_status(), 404);
    }

    #[tokio::test]
    async fn create_app_generates_identifiers_and_saves() {
        let apps = Arc::new(FakeApps::default());
        let groups = Arc::new(FakeGroups::default());
        let service = AbstractApplicationService::new(
            Arc::new(FakeAccounts::default()),
            groups.clone(),
            apps.clone(),
        );
        let app = service
            .create_app(
                identity(),
                "Console",
                "icon",
                "remark",
                AuthorizationType::Authorization,
            )
            .await
            .unwrap();
        assert_eq!(app.name.as_deref(), Some("Console"));
        assert_eq!(app.icon.as_deref(), Some("icon"));
        assert_eq!(app.base.remark.as_deref(), Some("remark"));
        assert_eq!(app.template.as_deref(), Some("CAS"));
        assert_eq!(app.protocol, Some(AppProtocol::Cas));
        assert_eq!(app.r#type, Some(AppType::Standard));
        assert_eq!(app.enabled, Some(true));
        assert_eq!(app.configured, Some(false));
        assert_eq!(
            app.authorization_type,
            Some(AuthorizationType::Authorization)
        );
        let code = app.code.as_deref().unwrap();
        assert_eq!(code.len(), 32);
        assert!(
            code.chars()
                .all(|c| c.is_ascii_lowercase() || c.is_ascii_digit())
        );
        assert_eq!(app.client_id.as_deref().unwrap().len(), 32);
        assert_eq!(app.client_secret.as_deref().unwrap().len(), 32);
        assert_ne!(app.client_id, app.client_secret);
        assert!(groups.saved.lock().unwrap().is_empty());
        assert_eq!(apps.stored.lock().unwrap().len(), 1);
    }

    #[tokio::test]
    async fn create_app_with_groups_saves_associations() {
        let groups = Arc::new(FakeGroups::default());
        let service = AbstractApplicationService::new(
            Arc::new(FakeAccounts::default()),
            groups.clone(),
            Arc::new(FakeApps::default()),
        );
        let app = service
            .create_app_with_groups(
                identity(),
                "Console",
                "icon",
                "remark",
                &["group-1".to_string(), "group-2".to_string()],
                AuthorizationType::AllAccess,
            )
            .await
            .unwrap();
        let saved = groups.saved.lock().unwrap();
        assert_eq!(saved.len(), 2);
        assert_eq!(saved[0].group_id.as_deref(), Some("group-1"));
        assert_eq!(saved[1].group_id.as_deref(), Some("group-2"));
        assert_eq!(saved[0].app.as_ref().unwrap().base.id, app.base.id);
    }

    #[tokio::test]
    async fn create_certificate_stores_a_verifiable_certificate() {
        let certs = Arc::new(FakeCerts {
            saved: Mutex::new(Vec::new()),
        });
        let cert_service = AbstractCertApplicationService::new(
            certs.clone(),
            Arc::new(FakeGroups::default()),
            Arc::new(FakeAccounts::default()),
            Arc::new(FakePolicies),
            Arc::new(FakeApps::default()),
        );
        cert_service
            .create_certificate("app-1", "console", AppCertUsingType::JwtEncrypt)
            .await
            .unwrap();
        let saved = certs.saved.lock().unwrap();
        assert_eq!(saved.len(), 1);
        let cert = &saved[0];
        assert_eq!(cert.app_id.as_deref(), Some("app-1"));
        assert_eq!(cert.key_long, Some(2048));
        assert_eq!(cert.sign_algo.as_deref(), Some("SHA256WITHRSA"));
        assert_eq!(cert.using_type, Some(AppCertUsingType::JwtEncrypt));
        assert!(
            cert.issuer
                .as_deref()
                .unwrap()
                .starts_with("CN=app_console")
        );
        assert_eq!(cert.issuer, cert.subject);
        assert!(cert.validity.unwrap() > 3600);
        let cert_pem = cert.cert.as_deref().unwrap();
        let private_key = cert.private_key.as_deref().unwrap();
        let public_key = cert.public_key.as_deref().unwrap();
        let parsed = brainid_support::util::cert::load_cert_from_string(cert_pem).unwrap();
        let public = brainid_support::util::cert::read_public_key(public_key, "").unwrap();
        assert!(parsed.verify_signature_by(&public).is_ok());
        assert!(brainid_support::util::cert::read_private_key(private_key, "").is_ok());
    }
}
