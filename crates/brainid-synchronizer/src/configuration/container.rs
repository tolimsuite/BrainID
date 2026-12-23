use std::collections::HashMap;
use std::sync::{Arc, RwLock};

use crate::configuration::IdentitySourceHandle;

pub trait IdentitySourceBeanContainer: Send + Sync {
    fn get(&self, bean_name: &str) -> Option<Arc<dyn IdentitySourceHandle>>;

    fn register(&self, bean_name: &str, source: Arc<dyn IdentitySourceHandle>);

    fn remove(&self, bean_name: &str);
}

#[derive(Default)]
pub struct InMemoryIdentitySourceBeanContainer {
    beans: RwLock<HashMap<String, Arc<dyn IdentitySourceHandle>>>,
}

impl InMemoryIdentitySourceBeanContainer {
    pub fn new() -> Self {
        Self::default()
    }
}

impl IdentitySourceBeanContainer for InMemoryIdentitySourceBeanContainer {
    fn get(&self, bean_name: &str) -> Option<Arc<dyn IdentitySourceHandle>> {
        self.beans
            .read()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .get(bean_name)
            .cloned()
    }

    fn register(&self, bean_name: &str, source: Arc<dyn IdentitySourceHandle>) {
        self.beans
            .write()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .insert(bean_name.to_string(), source);
    }

    fn remove(&self, bean_name: &str) {
        self.beans
            .write()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
            .remove(bean_name);
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_support::RecordingIdentitySource;

    #[test]
    fn registers_replaces_and_removes_sources_by_bean_name() {
        let container = InMemoryIdentitySourceBeanContainer::new();
        let first = Arc::new(RecordingIdentitySource::new("source-id", "Source"));
        let second = Arc::new(RecordingIdentitySource::new("source-id", "Replacement"));
        assert!(container.get("identitySourceBean_one").is_none());
        container.register("identitySourceBean_one", first);
        assert_eq!(
            container.get("identitySourceBean_one").unwrap().name(),
            "Source"
        );
        container.register("identitySourceBean_one", second);
        assert_eq!(
            container.get("identitySourceBean_one").unwrap().name(),
            "Replacement"
        );
        container.remove("identitySourceBean_one");
        assert!(container.get("identitySourceBean_one").is_none());
        container.remove("identitySourceBean_one");
    }
}
