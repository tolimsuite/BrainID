use std::future::Future;
use std::sync::Arc;

use brainid_application_cas::CasProtocolConfig;
use brainid_application_core::context::{self, ApplicationContext};
use serde_json::{Map, Value};

use crate::error::CasError;

pub const CAS_CONFIG_KEY: &str = "cn.tolim.brainid.application.cas.model.CasProtocolConfig";

#[derive(Debug, Clone)]
pub struct CasApplicationContext {
    config: CasProtocolConfig,
    config_map: Map<String, Value>,
}

impl CasApplicationContext {
    pub fn new(config: CasProtocolConfig) -> Self {
        let mut config_map = Map::new();
        if let Ok(value) = serde_json::to_value(&config) {
            config_map.insert(CAS_CONFIG_KEY.to_string(), value);
        }
        Self { config, config_map }
    }

    pub fn into_arc(self) -> Arc<dyn ApplicationContext> {
        Arc::new(self)
    }
}

impl ApplicationContext for CasApplicationContext {
    fn app_id(&self) -> &str {
        &self.config.app_id
    }

    fn client_id(&self) -> &str {
        &self.config.client_id
    }

    fn app_code(&self) -> &str {
        &self.config.app_code
    }

    fn app_template(&self) -> &str {
        &self.config.app_template
    }

    fn config(&self) -> &Map<String, Value> {
        &self.config_map
    }
}

pub fn current_config() -> Result<CasProtocolConfig, CasError> {
    let context = context::current().ok_or(CasError::ContextUnavailable)?;
    let value = context
        .config()
        .get(CAS_CONFIG_KEY)
        .ok_or(CasError::ContextUnavailable)?;
    serde_json::from_value(value.clone()).map_err(|_| CasError::ContextUnavailable)
}

pub async fn with_config<F: Future>(config: CasProtocolConfig, future: F) -> F::Output {
    context::with_scope(Some(Arc::new(CasApplicationContext::new(config))), future).await
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_support::test_config;

    #[tokio::test]
    async fn exposes_config_and_scopes_current_config() {
        let config = test_config("app-id");
        let application_context = CasApplicationContext::new(config.clone());
        assert_eq!(application_context.app_id(), "app-id");
        assert_eq!(application_context.client_id(), "client-id");
        assert_eq!(application_context.app_code(), "app-code");
        assert_eq!(application_context.app_template(), "CAS");
        assert!(application_context.config().contains_key(CAS_CONFIG_KEY));
        assert_eq!(current_config().err(), Some(CasError::ContextUnavailable));

        let observed = with_config(config.clone(), async {
            current_config().expect("config is available")
        })
        .await;
        assert_eq!(observed, config);
        assert_eq!(current_config().err(), Some(CasError::ContextUnavailable));
    }
}
