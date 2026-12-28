use serde::Serialize;

use crate::constant::EVENTS_EXCHANGE;
use crate::error::RabbitMqError;
use crate::transport::RabbitTemplate;

pub trait MessagePublisher {
    fn publish_json(&self, routing_key: &str, payload_json: &str) -> Result<(), RabbitMqError>;

    fn publish_event_json(
        &self,
        routing_key: &str,
        payload_json: &str,
    ) -> Result<(), RabbitMqError> {
        self.publish_json(routing_key, payload_json)
    }
}

impl<T: MessagePublisher + ?Sized> MessagePublisher for &T {
    fn publish_json(&self, routing_key: &str, payload_json: &str) -> Result<(), RabbitMqError> {
        (**self).publish_json(routing_key, payload_json)
    }

    fn publish_event_json(
        &self,
        routing_key: &str,
        payload_json: &str,
    ) -> Result<(), RabbitMqError> {
        (**self).publish_event_json(routing_key, payload_json)
    }
}

pub struct BrainIdRabbitMqPublisher<T> {
    rabbit_template: T,
}

impl<T> BrainIdRabbitMqPublisher<T> {
    pub fn new(rabbit_template: T) -> Self {
        Self { rabbit_template }
    }
}

impl<T: RabbitTemplate> BrainIdRabbitMqPublisher<T> {
    pub fn publish<P: Serialize>(
        &self,
        routing_key: &str,
        payload: &P,
    ) -> Result<(), RabbitMqError> {
        let payload_json = serde_json::to_string(payload)?;
        self.rabbit_template
            .convert_and_send(EVENTS_EXCHANGE, routing_key, &payload_json)
    }
}

impl<T: RabbitTemplate> MessagePublisher for BrainIdRabbitMqPublisher<T> {
    fn publish_json(&self, routing_key: &str, payload_json: &str) -> Result<(), RabbitMqError> {
        self.rabbit_template
            .convert_and_send(EVENTS_EXCHANGE, routing_key, payload_json)
    }

    fn publish_event_json(
        &self,
        routing_key: &str,
        payload_json: &str,
    ) -> Result<(), RabbitMqError> {
        self.rabbit_template
            .convert_and_send_event(EVENTS_EXCHANGE, routing_key, payload_json)
    }
}

#[cfg(test)]
mod tests {
    use std::cell::RefCell;

    use crate::error::RabbitMqError;
    use crate::message::SessionRevokedMessage;
    use crate::transport::{Message, RabbitTemplate};

    use super::{BrainIdRabbitMqPublisher, MessagePublisher};

    #[derive(Default)]
    struct RecordingTemplate {
        conversions: RefCell<Vec<(String, String, String)>>,
        event_conversions: RefCell<Vec<(String, String, String)>>,
    }

    impl RabbitTemplate for RecordingTemplate {
        fn convert_and_send(
            &self,
            exchange: &str,
            routing_key: &str,
            payload: &str,
        ) -> Result<(), RabbitMqError> {
            self.conversions.borrow_mut().push((
                exchange.to_string(),
                routing_key.to_string(),
                payload.to_string(),
            ));
            Ok(())
        }

        fn send(
            &self,
            _exchange: &str,
            _routing_key: &str,
            _message: &Message,
        ) -> Result<(), RabbitMqError> {
            Ok(())
        }

        fn convert_and_send_event(
            &self,
            exchange: &str,
            routing_key: &str,
            payload: &str,
        ) -> Result<(), RabbitMqError> {
            self.event_conversions.borrow_mut().push((
                exchange.to_string(),
                routing_key.to_string(),
                payload.to_string(),
            ));
            Ok(())
        }
    }

    #[test]
    fn publishes_json_payload_to_the_events_exchange() {
        let template = RecordingTemplate::default();
        let publisher = BrainIdRabbitMqPublisher::new(&template);
        publisher
            .publish(
                "brainid.session.revoked",
                &SessionRevokedMessage::new("sid-hash"),
            )
            .unwrap();
        let conversions = template.conversions.borrow();
        assert_eq!(
            conversions.as_slice(),
            &[(
                "brainid.events".to_string(),
                "brainid.session.revoked".to_string(),
                "{\"sid\":\"sid-hash\"}".to_string(),
            )]
        );
    }

    #[test]
    fn publishes_event_json_without_mandatory_routing() {
        let template = RecordingTemplate::default();
        let publisher = BrainIdRabbitMqPublisher::new(&template);
        publisher
            .publish_event_json("brainid.logout.notification", r#"{"appId":"app-1"}"#)
            .unwrap();
        assert!(template.conversions.borrow().is_empty());
        assert_eq!(
            template.event_conversions.borrow().as_slice(),
            &[(
                "brainid.events".to_string(),
                "brainid.logout.notification".to_string(),
                r#"{"appId":"app-1"}"#.to_string(),
            )]
        );
    }
}
