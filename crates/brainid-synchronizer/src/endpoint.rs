use std::sync::Arc;

use brainid_identity_source_all::brainid_identity_source_core::event::EventRequest;
use brainid_identity_source_all::brainid_identity_source_core::exception::identity_source_not_exist_exception;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde_json::Value;

use crate::configuration::{IdentitySourceBeanContainer, get_source_bean_name};
use crate::repository::IdentitySourceRepository;

pub struct IdentitySourceEventReceiveEndpoint {
    container: Arc<dyn IdentitySourceBeanContainer>,
    identity_source_repository: Arc<dyn IdentitySourceRepository>,
}

impl IdentitySourceEventReceiveEndpoint {
    pub fn new(
        container: Arc<dyn IdentitySourceBeanContainer>,
        identity_source_repository: Arc<dyn IdentitySourceRepository>,
    ) -> Self {
        Self {
            container,
            identity_source_repository,
        }
    }

    pub async fn receive(
        &self,
        request: &EventRequest,
        code: &str,
        body: &str,
    ) -> Result<Value, BrainIdException> {
        let Some(entity) = self.identity_source_repository.find_by_code(code).await? else {
            return Err(BrainIdException::detailed(
                "identity_source_not_found",
                Messages::get0("error.identity_source.not_found"),
                404,
            ));
        };
        if entity.enabled != Some(true) || entity.configured != Some(true) {
            return Err(BrainIdException::detailed(
                "identity_source_unavailable",
                Messages::get0("error.synchronizer.event.source_unavailable"),
                503,
            ));
        }
        let id = entity.base.id.as_deref().unwrap_or_default();
        let bean_name = get_source_bean_name(id);
        let identity_source = self
            .container
            .get(&bean_name)
            .ok_or_else(identity_source_not_exist_exception)?;
        identity_source.event(request, body).await
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::configuration::{IdentitySourceBeanContainer, InMemoryIdentitySourceBeanContainer};
    use crate::test_support::{RecordingIdentitySource, TestStore, test_source};

    fn endpoint(
        store: Arc<TestStore>,
    ) -> (
        IdentitySourceEventReceiveEndpoint,
        Arc<InMemoryIdentitySourceBeanContainer>,
    ) {
        let container = Arc::new(InMemoryIdentitySourceBeanContainer::new());
        (
            IdentitySourceEventReceiveEndpoint::new(container.clone(), store),
            container,
        )
    }

    #[tokio::test]
    async fn delegates_event_for_enabled_source() {
        let store = TestStore::new();
        let mut entity = test_source(
            "source-id",
            brainid_communal::enums::identitysource::IdentitySourceProvider::Dingtalk,
        );
        entity.code = Some("source-code".to_string());
        store.alter(|state| state.identity_sources.push(entity));
        let (endpoint, container) = endpoint(store);
        let mut source = RecordingIdentitySource::new("source-id", "Source");
        source.event_result = serde_json::json!({"event": "accepted"});
        let source = Arc::new(source);
        container.register(&get_source_bean_name("source-id"), source.clone());
        let request = EventRequest::from_pairs([("msg_signature", "sig")]);

        let response = endpoint
            .receive(&request, "source-code", "body")
            .await
            .unwrap();

        assert_eq!(response, serde_json::json!({"event": "accepted"}));
        let calls = source.event_calls();
        assert_eq!(calls.len(), 1);
        assert_eq!(calls[0].0, request);
        assert_eq!(calls[0].1, "body");
    }

    #[tokio::test]
    async fn rejects_unknown_source() {
        let store = TestStore::new();
        let (endpoint, _container) = endpoint(store);
        let error = endpoint
            .receive(&EventRequest::default(), "unknown", "body")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "identity_source_not_found");
        assert_eq!(error.http_status(), 404);
        assert_eq!(
            error.description(),
            Messages::get0("error.identity_source.not_found")
        );
    }

    #[tokio::test]
    async fn rejects_disabled_or_unconfigured_sources() {
        for (enabled, configured) in [(false, true), (true, false), (true, true)] {
            let store = TestStore::new();
            let mut entity = test_source(
                "source-id",
                brainid_communal::enums::identitysource::IdentitySourceProvider::Dingtalk,
            );
            entity.code = Some("source-code".to_string());
            entity.enabled = Some(enabled);
            entity.configured = Some(configured);
            store.alter(|state| state.identity_sources.push(entity));
            let (endpoint, container) = endpoint(store);
            let source = Arc::new(RecordingIdentitySource::new("source-id", "Source"));
            container.register(&get_source_bean_name("source-id"), source);
            let result = endpoint
                .receive(&EventRequest::default(), "source-code", "body")
                .await;
            if enabled && configured {
                assert!(result.is_ok());
            } else {
                let error = result.unwrap_err();
                assert_eq!(error.error_code(), "identity_source_unavailable");
                assert_eq!(error.http_status(), 503);
                assert_eq!(
                    error.description(),
                    Messages::get0("error.synchronizer.event.source_unavailable")
                );
            }
        }
    }

    #[tokio::test]
    async fn rejects_enabled_source_without_registered_bean() {
        let store = TestStore::new();
        let mut entity = test_source(
            "source-id",
            brainid_communal::enums::identitysource::IdentitySourceProvider::Dingtalk,
        );
        entity.code = Some("source-code".to_string());
        store.alter(|state| state.identity_sources.push(entity));
        let (endpoint, _container) = endpoint(store);
        let error = endpoint
            .receive(&EventRequest::default(), "source-code", "body")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "identity_source_not_exist");
        assert_eq!(error.http_status(), 500);
    }
}
