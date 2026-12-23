use std::cell::RefCell;
use std::future::Future;
use std::sync::Arc;

use serde_json::{Map, Value};

pub trait ApplicationContext: Send + Sync {
    fn app_id(&self) -> &str;
    fn client_id(&self) -> &str;
    fn app_code(&self) -> &str;
    fn app_template(&self) -> &str;
    fn config(&self) -> &Map<String, Value>;
}

tokio::task_local! {
    static HOLDER: RefCell<Option<Arc<dyn ApplicationContext>>>;
}

pub fn current() -> Option<Arc<dyn ApplicationContext>> {
    HOLDER.try_with(|slot| slot.borrow().clone()).ok().flatten()
}

pub fn get_application_context() -> Option<Arc<dyn ApplicationContext>> {
    current()
}

pub async fn with_scope<F: Future>(
    context: Option<Arc<dyn ApplicationContext>>,
    future: F,
) -> F::Output {
    HOLDER.scope(RefCell::new(context), future).await
}

pub fn set_context(context: Option<Arc<dyn ApplicationContext>>) -> bool {
    HOLDER
        .try_with(|slot| {
            *slot.borrow_mut() = context;
        })
        .is_ok()
}

pub fn reset_context() -> bool {
    set_context(None)
}

pub struct ApplicationContextHolder;

impl ApplicationContextHolder {
    pub fn get_application_context() -> Option<Arc<dyn ApplicationContext>> {
        current()
    }

    pub fn set_context(context: Option<Arc<dyn ApplicationContext>>) -> bool {
        set_context(context)
    }

    pub fn reset_context() -> bool {
        reset_context()
    }

    pub async fn with_scope<F: Future>(
        context: Option<Arc<dyn ApplicationContext>>,
        future: F,
    ) -> F::Output {
        with_scope(context, future).await
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    struct TestContext {
        config: Map<String, Value>,
    }

    impl TestContext {
        fn new() -> Self {
            let mut config = Map::new();
            config.insert("enabled".to_string(), Value::Bool(true));
            Self { config }
        }
    }

    impl ApplicationContext for TestContext {
        fn app_id(&self) -> &str {
            "app-1"
        }

        fn client_id(&self) -> &str {
            "client-1"
        }

        fn app_code(&self) -> &str {
            "console"
        }

        fn app_template(&self) -> &str {
            "oidc"
        }

        fn config(&self) -> &Map<String, Value> {
            &self.config
        }
    }

    #[tokio::test]
    async fn scope_exposes_the_context_and_resets_afterwards() {
        assert!(current().is_none());
        let context: Arc<dyn ApplicationContext> = Arc::new(TestContext::new());
        let found = with_scope(Some(context.clone()), async {
            let installed = current().expect("context is installed");
            assert_eq!(installed.app_id(), "app-1");
            assert_eq!(installed.client_id(), "client-1");
            assert_eq!(installed.app_code(), "console");
            assert_eq!(installed.app_template(), "oidc");
            assert_eq!(installed.config()["enabled"], Value::Bool(true));
            reset_context();
            assert!(current().is_none());
            set_context(Some(context.clone()))
        })
        .await;
        assert!(found);
        assert!(current().is_none());
    }

    #[test]
    fn set_context_outside_a_scope_reports_failure() {
        let context: Arc<dyn ApplicationContext> = Arc::new(TestContext::new());
        assert!(!set_context(Some(context)));
        assert!(!reset_context());
        assert!(get_application_context().is_none());
    }
}
