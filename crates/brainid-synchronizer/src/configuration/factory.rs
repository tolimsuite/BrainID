use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::entity::identitysource::IdentitySourceEntity;
use brainid_communal::enums::TriggerType;
use brainid_communal::enums::identitysource::IdentitySourceProvider;
use brainid_identity_source_all::brainid_identity_source_core::IdentitySource;
use brainid_identity_source_all::brainid_identity_source_core::event::EventRequest;
use brainid_identity_source_all::brainid_identity_source_core::processor::{
    IdentitySourceEventPostProcessor, IdentitySourceSyncDeptPostProcessor,
    IdentitySourceSyncUserPostProcessor,
};
use brainid_identity_source_all::brainid_identity_source_dingtalk::{
    DingTalkConfig, DingTalkIdentitySource, client::DingTalkClient,
};
use brainid_identity_source_all::brainid_identity_source_feishu::{
    FeiShuConfig, FieShuIdentitySource, client::FeiShuClient,
};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde_json::Value;

#[async_trait]
pub trait IdentitySourceHandle: Send + Sync {
    fn id(&self) -> &str;

    fn name(&self) -> &str;

    async fn sync(&self, trigger_type: TriggerType) -> Result<(), BrainIdException>;

    async fn event(&self, request: &EventRequest, body: &str) -> Result<Value, BrainIdException>;
}

#[async_trait]
impl IdentitySourceHandle for DingTalkIdentitySource {
    fn id(&self) -> &str {
        IdentitySource::<DingTalkConfig>::id(self)
    }

    fn name(&self) -> &str {
        IdentitySource::<DingTalkConfig>::name(self)
    }

    async fn sync(&self, trigger_type: TriggerType) -> Result<(), BrainIdException> {
        IdentitySource::<DingTalkConfig>::sync(self, trigger_type).await
    }

    async fn event(&self, request: &EventRequest, body: &str) -> Result<Value, BrainIdException> {
        IdentitySource::<DingTalkConfig>::event(self, request, body).await
    }
}

#[async_trait]
impl IdentitySourceHandle for FieShuIdentitySource {
    fn id(&self) -> &str {
        IdentitySource::<FeiShuConfig>::id(self)
    }

    fn name(&self) -> &str {
        IdentitySource::<FeiShuConfig>::name(self)
    }

    async fn sync(&self, trigger_type: TriggerType) -> Result<(), BrainIdException> {
        IdentitySource::<FeiShuConfig>::sync(self, trigger_type).await
    }

    async fn event(&self, request: &EventRequest, body: &str) -> Result<Value, BrainIdException> {
        IdentitySource::<FeiShuConfig>::event(self, request, body).await
    }
}

pub trait BasicConfigDecoder: Send + Sync {
    fn decode(&self, raw: &str) -> Result<Value, BrainIdException>;
}

#[derive(Debug, Clone, Copy, Default)]
pub struct PlainBasicConfigDecoder;

impl BasicConfigDecoder for PlainBasicConfigDecoder {
    fn decode(&self, raw: &str) -> Result<Value, BrainIdException> {
        serde_json::from_str(raw).map_err(|error| BrainIdException::new(error.to_string()))
    }
}

#[async_trait]
pub trait IdentitySourceFactory: Send + Sync {
    async fn create(
        &self,
        entity: &IdentitySourceEntity,
    ) -> Result<Arc<dyn IdentitySourceHandle>, BrainIdException>;
}

pub struct DefaultIdentitySourceFactory {
    sync_user_post_processor: Arc<dyn IdentitySourceSyncUserPostProcessor>,
    sync_dept_post_processor: Arc<dyn IdentitySourceSyncDeptPostProcessor>,
    event_post_processor: Arc<dyn IdentitySourceEventPostProcessor>,
    config_decoder: Arc<dyn BasicConfigDecoder>,
}

impl DefaultIdentitySourceFactory {
    pub fn new(
        sync_user_post_processor: Arc<dyn IdentitySourceSyncUserPostProcessor>,
        sync_dept_post_processor: Arc<dyn IdentitySourceSyncDeptPostProcessor>,
        event_post_processor: Arc<dyn IdentitySourceEventPostProcessor>,
        config_decoder: Arc<dyn BasicConfigDecoder>,
    ) -> Self {
        Self {
            sync_user_post_processor,
            sync_dept_post_processor,
            event_post_processor,
            config_decoder,
        }
    }

    pub fn plain(
        sync_user_post_processor: Arc<dyn IdentitySourceSyncUserPostProcessor>,
        sync_dept_post_processor: Arc<dyn IdentitySourceSyncDeptPostProcessor>,
        event_post_processor: Arc<dyn IdentitySourceEventPostProcessor>,
    ) -> Self {
        Self::new(
            sync_user_post_processor,
            sync_dept_post_processor,
            event_post_processor,
            Arc::new(PlainBasicConfigDecoder),
        )
    }

    async fn create_source(
        &self,
        entity: &IdentitySourceEntity,
    ) -> Result<Arc<dyn IdentitySourceHandle>, BrainIdException> {
        let id = entity.base.id.clone().unwrap_or_default();
        let name = entity.name.clone().unwrap_or_default();
        let provider = match entity.provider {
            Some(provider) => provider,
            None => {
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.synchronizer.registry.provider_not_implemented",
                        &["null".to_string()]
                    )
                );
                return Err(BrainIdException::new(Messages::get0(
                    "error.communal.identity_source.provider_not_supported",
                )));
            }
        };
        let raw_config = entity.basic_config.as_deref().unwrap_or_default();
        let decoded = self.config_decoder.decode(raw_config)?;
        match provider {
            IdentitySourceProvider::Dingtalk => {
                let config: DingTalkConfig = serde_json::from_value(decoded)
                    .map_err(|error| BrainIdException::new(error.to_string()))?;
                let client = DingTalkClient::new(config.clone());
                let source = DingTalkIdentitySource::new(
                    id,
                    name,
                    config,
                    Arc::new(client),
                    self.sync_user_post_processor.clone(),
                    self.sync_dept_post_processor.clone(),
                    self.event_post_processor.clone(),
                );
                Ok(Arc::new(source))
            }
            IdentitySourceProvider::Feishu => {
                let config: FeiShuConfig = serde_json::from_value(decoded)
                    .map_err(|error| BrainIdException::new(error.to_string()))?;
                let client = FeiShuClient::new(config.clone());
                let source = FieShuIdentitySource::new(
                    id,
                    name,
                    config,
                    Arc::new(client),
                    self.sync_user_post_processor.clone(),
                    self.sync_dept_post_processor.clone(),
                    self.event_post_processor.clone(),
                );
                Ok(Arc::new(source))
            }
        }
    }
}

#[async_trait]
impl IdentitySourceFactory for DefaultIdentitySourceFactory {
    async fn create(
        &self,
        entity: &IdentitySourceEntity,
    ) -> Result<Arc<dyn IdentitySourceHandle>, BrainIdException> {
        match self.create_source(entity).await {
            Ok(source) => Ok(source),
            Err(error) => {
                tracing::error!(
                    error = %error,
                    "{}",
                    Messages::get0("log.synchronizer.registry.bean_definition_failed")
                );
                Err(BrainIdException::new(error.description().to_string()))
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::Mutex;

    use crate::test_support::{
        NoopDeptPostProcessor, NoopEventPostProcessor, NoopUserPostProcessor, test_source,
    };

    fn factory() -> DefaultIdentitySourceFactory {
        DefaultIdentitySourceFactory::plain(
            Arc::new(NoopUserPostProcessor),
            Arc::new(NoopDeptPostProcessor),
            Arc::new(NoopEventPostProcessor),
        )
    }

    #[tokio::test]
    async fn creates_dingtalk_and_feishu_sources_from_their_config() {
        let factory = factory();
        let dingtalk = test_source("ding-id", IdentitySourceProvider::Dingtalk);
        let source = factory.create(&dingtalk).await.unwrap();
        assert_eq!(source.id(), "ding-id");
        assert_eq!(source.name(), "Source");

        let mut feishu = test_source("feishu-id", IdentitySourceProvider::Feishu);
        feishu.name = Some("Feishu".to_string());
        feishu.basic_config = Some(r#"{"appId":"app"}"#.to_string());
        let source = factory.create(&feishu).await.unwrap();
        assert_eq!(source.id(), "feishu-id");
        assert_eq!(source.name(), "Feishu");
    }

    #[tokio::test]
    async fn rejects_missing_provider_and_invalid_config() {
        let factory = factory();
        let mut entity = test_source("source-id", IdentitySourceProvider::Dingtalk);
        entity.provider = None;
        let error = factory.create(&entity).await.err().unwrap();
        assert_eq!(error.error_code(), "unknown_exception");
        assert_eq!(
            error.description(),
            Messages::get0("error.communal.identity_source.provider_not_supported")
        );

        let mut entity = test_source("source-id", IdentitySourceProvider::Dingtalk);
        entity.basic_config = Some("not-json".to_string());
        let error = factory.create(&entity).await.err().unwrap();
        assert_eq!(error.error_code(), "unknown_exception");
        assert!(!error.description().is_empty());
    }

    struct FailingDecoder {
        calls: Mutex<usize>,
    }

    impl BasicConfigDecoder for FailingDecoder {
        fn decode(&self, _raw: &str) -> Result<Value, BrainIdException> {
            *self.calls.lock().unwrap() += 1;
            Err(BrainIdException::detailed(
                "custom_decode",
                "decryption failed",
                400,
            ))
        }
    }

    #[tokio::test]
    async fn wraps_config_decoder_failures_as_internal_errors() {
        let decoder = Arc::new(FailingDecoder {
            calls: Mutex::new(0),
        });
        let factory = DefaultIdentitySourceFactory::new(
            Arc::new(NoopUserPostProcessor),
            Arc::new(NoopDeptPostProcessor),
            Arc::new(NoopEventPostProcessor),
            decoder.clone(),
        );
        let entity = test_source("source-id", IdentitySourceProvider::Dingtalk);
        let error = factory.create(&entity).await.err().unwrap();
        assert_eq!(error.error_code(), "unknown_exception");
        assert_eq!(error.description(), "decryption failed");
        assert_eq!(*decoder.calls.lock().unwrap(), 1);
    }

    #[test]
    fn plain_decoder_parses_json() {
        let decoder = PlainBasicConfigDecoder;
        assert_eq!(
            decoder.decode(r#"{"appKey":"key"}"#).unwrap()["appKey"],
            "key"
        );
        assert!(decoder.decode("bad").is_err());
    }
}
