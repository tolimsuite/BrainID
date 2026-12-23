use std::future::Future;
use std::sync::Arc;

use brainid_application_core::context::{self, ApplicationContext};
use brainid_application_form::FormProtocolConfig;
use serde_json::{Map, Value};

pub const FORM_CONFIG_KEY: &str = "cn.tolim.brainid.application.form.model.FormProtocolConfig";

#[derive(Debug, Clone)]
pub struct FormApplicationContext {
    config: FormProtocolConfig,
    config_map: Map<String, Value>,
}

impl FormApplicationContext {
    pub fn new(config: FormProtocolConfig) -> Self {
        let mut config_map = Map::new();
        if let Ok(value) = serde_json::to_value(&config) {
            config_map.insert(FORM_CONFIG_KEY.to_string(), value);
        }
        Self { config, config_map }
    }

    pub fn into_arc(self) -> Arc<dyn ApplicationContext> {
        Arc::new(self)
    }
}

impl ApplicationContext for FormApplicationContext {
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

pub fn current_config() -> Option<FormProtocolConfig> {
    let context = context::current()?;
    let value = context.config().get(FORM_CONFIG_KEY)?;
    serde_json::from_value(value.clone()).ok()
}

pub async fn with_config<F: Future>(config: FormProtocolConfig, future: F) -> F::Output {
    context::with_scope(Some(Arc::new(FormApplicationContext::new(config))), future).await
}

#[cfg(test)]
mod tests {
    use super::*;

    fn form_config() -> FormProtocolConfig {
        FormProtocolConfig {
            app_id: "app-id".to_string(),
            app_name: "App".to_string(),
            client_id: "client-id".to_string(),
            client_secret: "client-secret".to_string(),
            app_code: "app-code".to_string(),
            app_template: "form".to_string(),
            ..Default::default()
        }
    }

    #[tokio::test]
    async fn exposes_config_and_scopes_current_config() {
        let config = form_config();
        let application_context = FormApplicationContext::new(config.clone());
        assert_eq!(application_context.app_id(), "app-id");
        assert_eq!(application_context.client_id(), "client-id");
        assert_eq!(application_context.app_code(), "app-code");
        assert_eq!(application_context.app_template(), "form");
        assert!(application_context.config().contains_key(FORM_CONFIG_KEY));
        assert_eq!(current_config(), None);

        let observed = with_config(config.clone(), async {
            current_config().expect("config is available")
        })
        .await;
        assert_eq!(observed, config);
        assert_eq!(current_config(), None);
    }
}
