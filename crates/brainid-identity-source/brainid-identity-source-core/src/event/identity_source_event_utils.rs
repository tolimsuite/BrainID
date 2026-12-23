use async_trait::async_trait;
use brainid_support::exception::BrainIdException;

use crate::event::{IdentitySourceEvent, IdentitySourceEventType};

pub struct RedisIdentitySourceEventPublisher {
    client: redis::Client,
}

impl RedisIdentitySourceEventPublisher {
    pub fn new(redis_url: &str) -> Result<Self, BrainIdException> {
        let client = redis::Client::open(redis_url)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        Ok(Self { client })
    }

    pub fn from_environment() -> Result<Self, BrainIdException> {
        Self::new(&brainid_core::config::redis_url())
    }
}

#[async_trait]
impl IdentitySourceEventPublisher for RedisIdentitySourceEventPublisher {
    async fn publish(&self, channel: &str, payload: &str) -> Result<(), BrainIdException> {
        let mut connection = self
            .client
            .get_multiplexed_async_connection()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let _: i64 = redis::cmd("PUBLISH")
            .arg(channel)
            .arg(payload)
            .query_async(&mut connection)
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        Ok(())
    }
}

pub const IDENTITY_SOURCE_EVENT: &str = "brainid-identity-source-event";

#[async_trait]
pub trait IdentitySourceEventPublisher: Send + Sync {
    async fn publish(&self, channel: &str, payload: &str) -> Result<(), BrainIdException>;
}

pub struct IdentitySourceEventUtils;

impl IdentitySourceEventUtils {
    pub const IDENTITY_SOURCE_EVENT: &'static str = IDENTITY_SOURCE_EVENT;

    pub async fn destroy(
        publisher: &dyn IdentitySourceEventPublisher,
        id: &str,
    ) -> Result<(), BrainIdException> {
        Self::publish(
            publisher,
            &IdentitySourceEvent::new(id, IdentitySourceEventType::Destroy),
        )
        .await
    }

    pub async fn register(
        publisher: &dyn IdentitySourceEventPublisher,
        id: &str,
    ) -> Result<(), BrainIdException> {
        Self::publish(
            publisher,
            &IdentitySourceEvent::new(id, IdentitySourceEventType::Register),
        )
        .await
    }

    pub async fn sync(
        publisher: &dyn IdentitySourceEventPublisher,
        id: &str,
    ) -> Result<(), BrainIdException> {
        Self::publish(
            publisher,
            &IdentitySourceEvent::new(id, IdentitySourceEventType::Sync),
        )
        .await
    }

    pub async fn publish_event(
        publisher: &dyn IdentitySourceEventPublisher,
        event: &IdentitySourceEvent,
    ) -> Result<(), BrainIdException> {
        let payload = serde_json::to_string(event)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        publisher.publish(IDENTITY_SOURCE_EVENT, &payload).await
    }

    async fn publish(
        publisher: &dyn IdentitySourceEventPublisher,
        event: &IdentitySourceEvent,
    ) -> Result<(), BrainIdException> {
        Self::publish_event(publisher, event).await
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::Mutex;

    #[derive(Default)]
    struct RecordingPublisher {
        messages: Mutex<Vec<(String, String)>>,
    }

    #[async_trait]
    impl IdentitySourceEventPublisher for RecordingPublisher {
        async fn publish(&self, channel: &str, payload: &str) -> Result<(), BrainIdException> {
            self.messages
                .lock()
                .unwrap()
                .push((channel.to_string(), payload.to_string()));
            Ok(())
        }
    }

    #[tokio::test]
    async fn publishes_register_destroy_and_sync_events() {
        let publisher = RecordingPublisher::default();
        IdentitySourceEventUtils::register(&publisher, "source-1")
            .await
            .unwrap();
        IdentitySourceEventUtils::destroy(&publisher, "source-2")
            .await
            .unwrap();
        IdentitySourceEventUtils::sync(&publisher, "source-3")
            .await
            .unwrap();
        assert_eq!(
            IdentitySourceEventUtils::IDENTITY_SOURCE_EVENT,
            "brainid-identity-source-event"
        );
        let messages = publisher.messages.lock().unwrap();
        assert_eq!(messages.len(), 3);
        assert_eq!(messages[0].0, IDENTITY_SOURCE_EVENT);
        let register: IdentitySourceEvent = serde_json::from_str(&messages[0].1).unwrap();
        assert_eq!(
            register.identity_source_event_type,
            Some(IdentitySourceEventType::Register)
        );
        let destroy: IdentitySourceEvent = serde_json::from_str(&messages[1].1).unwrap();
        assert_eq!(destroy.id.as_deref(), Some("source-2"));
        assert_eq!(
            destroy.identity_source_event_type,
            Some(IdentitySourceEventType::Destroy)
        );
        let sync: IdentitySourceEvent = serde_json::from_str(&messages[2].1).unwrap();
        assert_eq!(
            sync.identity_source_event_type,
            Some(IdentitySourceEventType::Sync)
        );
    }
}
