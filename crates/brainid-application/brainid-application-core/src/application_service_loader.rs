use std::collections::HashMap;
use std::sync::{Arc, Mutex};

use brainid_support::exception::BrainIdException;

use crate::application_service::ApplicationService;
use crate::exception::{app_not_exist_exception, app_template_not_exist_exception};
use crate::repository::AppRepository;

pub struct ApplicationServiceLoader {
    services: Vec<Arc<dyn ApplicationService>>,
    app_repository: Arc<dyn AppRepository>,
    cache: Mutex<HashMap<String, Arc<dyn ApplicationService>>>,
}

impl ApplicationServiceLoader {
    pub fn new(
        services: Vec<Arc<dyn ApplicationService>>,
        app_repository: Arc<dyn AppRepository>,
    ) -> Self {
        Self {
            services,
            app_repository,
            cache: Mutex::new(HashMap::new()),
        }
    }

    pub fn get_application_service_list(&self) -> Vec<Arc<dyn ApplicationService>> {
        self.services.clone()
    }

    pub fn get_application_service(
        &self,
        code: &str,
    ) -> Result<Arc<dyn ApplicationService>, BrainIdException> {
        {
            let cache = match self.cache.lock() {
                Ok(cache) => cache,
                Err(poisoned) => poisoned.into_inner(),
            };
            if let Some(service) = cache.get(code) {
                return Ok(service.clone());
            }
        }
        for service in &self.services {
            if service.code() == code {
                let mut cache = match self.cache.lock() {
                    Ok(cache) => cache,
                    Err(poisoned) => poisoned.into_inner(),
                };
                cache.insert(code.to_string(), service.clone());
                return Ok(service.clone());
            }
        }
        Err(app_template_not_exist_exception())
    }

    pub async fn get_application_service_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Arc<dyn ApplicationService>, BrainIdException> {
        let app = self
            .app_repository
            .find_by_id(app_id)
            .await?
            .ok_or_else(app_not_exist_exception)?;
        self.get_application_service(app.template.as_deref().unwrap_or_default())
    }

    pub async fn get_application_service_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Arc<dyn ApplicationService>, BrainIdException> {
        let app = self
            .app_repository
            .find_by_code(app_code)
            .await?
            .ok_or_else(app_not_exist_exception)?;
        self.get_application_service(app.template.as_deref().unwrap_or_default())
    }
}

#[cfg(test)]
mod tests {
    use std::any::Any;

    use async_trait::async_trait;
    use brainid_communal::entity::app::AppEntity;
    use brainid_communal::enums::app::{AppProtocol, AppType, AuthorizationType};

    use super::*;
    use crate::account::AppAccount;
    use crate::application_service::ConfigMap;

    struct StubService {
        code: &'static str,
    }

    #[async_trait]
    impl ApplicationService for StubService {
        fn code(&self) -> String {
            self.code.to_string()
        }

        fn name(&self) -> String {
            self.code.to_string()
        }

        fn description(&self) -> String {
            String::new()
        }

        fn app_type(&self) -> AppType {
            AppType::Standard
        }

        fn protocol(&self) -> AppProtocol {
            AppProtocol::Cas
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
            _config: ConfigMap,
        ) -> Result<(), BrainIdException> {
            Ok(())
        }

        async fn get_config(&self, _app_id: &str) -> Result<serde_json::Value, BrainIdException> {
            Ok(serde_json::Value::Null)
        }

        async fn get_default_app_account(
            &self,
            _app_id: &str,
            _user_id: &str,
        ) -> Result<AppAccount, BrainIdException> {
            Ok(AppAccount::default())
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

    struct StubApps {
        app: Option<AppEntity>,
    }

    #[async_trait]
    impl AppRepository for StubApps {
        async fn save(&self, entity: AppEntity) -> Result<AppEntity, BrainIdException> {
            Ok(entity)
        }

        async fn find_by_id(&self, _app_id: &str) -> Result<Option<AppEntity>, BrainIdException> {
            Ok(self.app.clone())
        }

        async fn find_by_code(
            &self,
            _app_code: &str,
        ) -> Result<Option<AppEntity>, BrainIdException> {
            Ok(self.app.clone())
        }

        async fn delete_by_id(&self, _app_id: &str) -> Result<(), BrainIdException> {
            Ok(())
        }
    }

    fn new_loader(app: Option<AppEntity>) -> ApplicationServiceLoader {
        let services: Vec<Arc<dyn ApplicationService>> = vec![
            Arc::new(StubService { code: "oidc" }),
            Arc::new(StubService { code: "CAS" }),
        ];
        ApplicationServiceLoader::new(services, Arc::new(StubApps { app }))
    }

    #[test]
    fn resolves_service_by_code_and_caches_it() {
        let loader = new_loader(None);
        assert_eq!(loader.get_application_service_list().len(), 2);
        let oidc = loader.get_application_service("oidc").unwrap();
        assert_eq!(oidc.code(), "oidc");
        let cas = loader.get_application_service("CAS").unwrap();
        assert_eq!(cas.code(), "CAS");
        let missing = loader
            .get_application_service("SAML")
            .err()
            .expect("unknown template fails");
        assert_eq!(missing.error_code(), "app_template_not_exist");
        assert_eq!(missing.http_status(), 400);
    }

    fn app_entity(template: Option<&str>) -> AppEntity {
        AppEntity {
            base: Default::default(),
            template: template.map(str::to_string),
            ..AppEntity::default()
        }
    }

    #[tokio::test]
    async fn resolves_service_by_app_id_and_app_code() {
        let loader = new_loader(Some(app_entity(Some("CAS"))));
        assert_eq!(
            loader
                .get_application_service_by_app_id("app-1")
                .await
                .unwrap()
                .code(),
            "CAS"
        );
        assert_eq!(
            loader
                .get_application_service_by_app_code("code-1")
                .await
                .unwrap()
                .code(),
            "CAS"
        );
        let missing = new_loader(Some(app_entity(Some("SAML"))))
            .get_application_service_by_app_id("app-1")
            .await
            .err()
            .expect("unknown template fails");
        assert_eq!(missing.error_code(), "app_template_not_exist");
        let not_found = new_loader(None)
            .get_application_service_by_app_code("code-1")
            .await
            .err()
            .expect("missing app fails");
        assert_eq!(not_found.error_code(), "app_not_exist");
    }
}
