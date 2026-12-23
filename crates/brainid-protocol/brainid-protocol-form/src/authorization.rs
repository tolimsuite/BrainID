use std::sync::Arc;

use async_trait::async_trait;
use brainid_application_core::{AppAccount, ApplicationServiceLoader};
use brainid_protocol_core::registered_client::RegisteredClient;
use brainid_protocol_core::{LoginAccount, ProtocolUser};
use brainid_support::exception::BrainIdException;
use serde::{Deserialize, Serialize};

use crate::client::FormRegisteredClient;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct FormAuthorization {}

#[async_trait]
pub trait FormAuthorizationService: Send + Sync {
    async fn has_login_permission(
        &self,
        _client: &FormRegisteredClient,
        _user: &ProtocolUser,
    ) -> Option<bool> {
        None
    }

    async fn get_default_login_account(
        &self,
        client: &FormRegisteredClient,
        user: &ProtocolUser,
    ) -> Result<LoginAccount, BrainIdException>;
}

#[derive(Clone)]
pub struct AbstractFormAuthorizationService {
    application_service_loader: Arc<ApplicationServiceLoader>,
}

impl AbstractFormAuthorizationService {
    pub fn new(application_service_loader: Arc<ApplicationServiceLoader>) -> Self {
        Self {
            application_service_loader,
        }
    }

    pub async fn default_login_account(
        &self,
        client: &FormRegisteredClient,
        user: &ProtocolUser,
    ) -> Result<LoginAccount, BrainIdException> {
        let application_service = self
            .application_service_loader
            .get_application_service_by_app_code(client.code())
            .await?;
        let app_account = application_service
            .get_default_app_account(client.id(), user.id.as_str())
            .await?;
        Ok(login_account_from(app_account))
    }
}

#[async_trait]
impl FormAuthorizationService for AbstractFormAuthorizationService {
    async fn get_default_login_account(
        &self,
        client: &FormRegisteredClient,
        user: &ProtocolUser,
    ) -> Result<LoginAccount, BrainIdException> {
        self.default_login_account(client, user).await
    }
}

#[derive(Clone)]
pub struct InMemoryFormAuthorizationService {
    service: AbstractFormAuthorizationService,
}

impl InMemoryFormAuthorizationService {
    pub fn new(application_service_loader: Arc<ApplicationServiceLoader>) -> Self {
        Self {
            service: AbstractFormAuthorizationService::new(application_service_loader),
        }
    }
}

#[async_trait]
impl FormAuthorizationService for InMemoryFormAuthorizationService {
    async fn get_default_login_account(
        &self,
        client: &FormRegisteredClient,
        user: &ProtocolUser,
    ) -> Result<LoginAccount, BrainIdException> {
        self.service.get_default_login_account(client, user).await
    }
}

#[derive(Clone)]
pub struct RedisFormAuthorizationService {
    service: AbstractFormAuthorizationService,
}

impl RedisFormAuthorizationService {
    pub fn new(application_service_loader: Arc<ApplicationServiceLoader>) -> Self {
        Self {
            service: AbstractFormAuthorizationService::new(application_service_loader),
        }
    }
}

#[async_trait]
impl FormAuthorizationService for RedisFormAuthorizationService {
    async fn get_default_login_account(
        &self,
        client: &FormRegisteredClient,
        user: &ProtocolUser,
    ) -> Result<LoginAccount, BrainIdException> {
        self.service.get_default_login_account(client, user).await
    }
}

fn login_account_from(app_account: AppAccount) -> LoginAccount {
    LoginAccount {
        app_id: app_account.app_id,
        user_id: app_account.user_id,
        username: app_account.account,
        password: app_account.password,
        is_default: app_account.defaulted,
    }
}

#[cfg(test)]
mod tests {
    use std::any::Any;
    use std::sync::Mutex;

    use brainid_application_core::ApplicationService;
    use brainid_application_core::repository::AppRepository;
    use brainid_communal::entity::app::AppEntity;
    use brainid_communal::enums::app::{AppProtocol, AppType, AuthorizationType};

    use super::*;

    struct StubService {
        calls: Mutex<Vec<(String, String)>>,
        account: AppAccount,
    }

    #[async_trait]
    impl ApplicationService for StubService {
        fn code(&self) -> String {
            "FORM".to_string()
        }

        fn name(&self) -> String {
            "Form".to_string()
        }

        fn description(&self) -> String {
            String::new()
        }

        fn app_type(&self) -> AppType {
            AppType::Standard
        }

        fn protocol(&self) -> AppProtocol {
            AppProtocol::Form
        }

        fn base64_icon(&self) -> String {
            String::new()
        }

        fn as_any(&self) -> &dyn Any {
            self
        }

        async fn create_with_groups(
            &self,
            _name: &str,
            _icon: &str,
            _remark: &str,
            _groups: &[String],
        ) -> Result<String, BrainIdException> {
            Ok(String::new())
        }

        async fn delete(&self, _app_id: &str) -> Result<(), BrainIdException> {
            Ok(())
        }

        async fn save_config(
            &self,
            _app_id: &str,
            _config: brainid_application_core::ConfigMap,
        ) -> Result<(), BrainIdException> {
            Ok(())
        }

        async fn get_config(&self, _app_id: &str) -> Result<serde_json::Value, BrainIdException> {
            Ok(serde_json::Value::Null)
        }

        async fn get_default_app_account(
            &self,
            app_id: &str,
            user_id: &str,
        ) -> Result<AppAccount, BrainIdException> {
            self.calls
                .lock()
                .unwrap()
                .push((app_id.to_string(), user_id.to_string()));
            Ok(self.account.clone())
        }

        async fn create_app_with_groups(
            &self,
            _name: &str,
            _icon: &str,
            _remark: &str,
            _groups: &[String],
            _authorization_type: AuthorizationType,
        ) -> Result<AppEntity, BrainIdException> {
            Ok(AppEntity::default())
        }
    }

    struct StubApps;

    #[async_trait]
    impl AppRepository for StubApps {
        async fn save(&self, entity: AppEntity) -> Result<AppEntity, BrainIdException> {
            Ok(entity)
        }

        async fn find_by_id(&self, _app_id: &str) -> Result<Option<AppEntity>, BrainIdException> {
            Ok(None)
        }

        async fn find_by_code(
            &self,
            _app_code: &str,
        ) -> Result<Option<AppEntity>, BrainIdException> {
            Ok(Some(AppEntity {
                template: Some("FORM".to_string()),
                ..AppEntity::default()
            }))
        }

        async fn delete_by_id(&self, _app_id: &str) -> Result<(), BrainIdException> {
            Ok(())
        }
    }

    fn loader(service: Arc<StubService>) -> Arc<ApplicationServiceLoader> {
        let services: Vec<Arc<dyn ApplicationService>> = vec![service];
        Arc::new(ApplicationServiceLoader::new(services, Arc::new(StubApps)))
    }

    fn client() -> FormRegisteredClient {
        FormRegisteredClient::new("app-id", "app-code", "client-id", "App")
    }

    fn user() -> ProtocolUser {
        ProtocolUser {
            id: "user-id".to_string(),
            username: "alice".to_string(),
            ..ProtocolUser::default()
        }
    }

    #[tokio::test]
    async fn maps_default_app_account_to_login_account() {
        let service = Arc::new(StubService {
            calls: Mutex::new(Vec::new()),
            account: AppAccount {
                app_id: Some("app-id".to_string()),
                user_id: Some("user-id".to_string()),
                account: Some("alice".to_string()),
                password: Some("secret".to_string()),
                defaulted: Some(true),
            },
        });
        let authorization = InMemoryFormAuthorizationService::new(loader(service.clone()));
        let account = authorization
            .get_default_login_account(&client(), &user())
            .await
            .unwrap();
        assert_eq!(account.app_id.as_deref(), Some("app-id"));
        assert_eq!(account.user_id.as_deref(), Some("user-id"));
        assert_eq!(account.username.as_deref(), Some("alice"));
        assert_eq!(account.password.as_deref(), Some("secret"));
        assert_eq!(account.is_default, Some(true));
        assert_eq!(
            service.calls.lock().unwrap().as_slice(),
            &[("app-id".to_string(), "user-id".to_string())]
        );
        assert_eq!(
            authorization.has_login_permission(&client(), &user()).await,
            None
        );
    }

    #[tokio::test]
    async fn redis_service_delegates_the_same_account_lookup() {
        let service = Arc::new(StubService {
            calls: Mutex::new(Vec::new()),
            account: AppAccount {
                account: Some("bob".to_string()),
                ..Default::default()
            },
        });
        let authorization = RedisFormAuthorizationService::new(loader(service.clone()));
        let account = authorization
            .get_default_login_account(&client(), &user())
            .await
            .unwrap();
        assert_eq!(account.username.as_deref(), Some("bob"));
        assert_eq!(service.calls.lock().unwrap().len(), 1);
    }

    #[test]
    fn form_authorization_marker_round_trips() {
        let value = serde_json::to_value(FormAuthorization {}).unwrap();
        assert_eq!(value, serde_json::json!({}));
    }
}
