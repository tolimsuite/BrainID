use std::collections::BTreeMap;

use serde_json::Value;

use crate::constant::{MAX_RETRY_COUNT, RETRY_COUNT_HEADER};
use crate::error::RabbitMqError;
use crate::transport::{DeliveryMode, Message, MessageProperties, RabbitTemplate};

pub trait RetryPublisher {
    fn publish_to_retry_queue(
        &self,
        dead_letter_message: &Message,
        retry_queue_name: &str,
    ) -> Result<bool, RabbitMqError>;
}

impl<T: RetryPublisher + ?Sized> RetryPublisher for &T {
    fn publish_to_retry_queue(
        &self,
        dead_letter_message: &Message,
        retry_queue_name: &str,
    ) -> Result<bool, RabbitMqError> {
        (**self).publish_to_retry_queue(dead_letter_message, retry_queue_name)
    }
}

pub struct DeadLetterRetryPublisher<T> {
    rabbit_template: T,
}

impl<T> DeadLetterRetryPublisher<T> {
    pub fn new(rabbit_template: T) -> Self {
        Self { rabbit_template }
    }
}

impl<T: RabbitTemplate> DeadLetterRetryPublisher<T> {
    pub fn publish_to_retry_queue(
        &self,
        dead_letter_message: &Message,
        retry_queue_name: &str,
    ) -> Result<bool, RabbitMqError> {
        let retry_count = retry_count(dead_letter_message);
        if retry_count >= MAX_RETRY_COUNT {
            return Ok(false);
        }
        let retry_message = create_retry_message(dead_letter_message, retry_count + 1);
        self.rabbit_template
            .send("", retry_queue_name, &retry_message)?;
        Ok(true)
    }
}

impl<T: RabbitTemplate> RetryPublisher for DeadLetterRetryPublisher<T> {
    fn publish_to_retry_queue(
        &self,
        dead_letter_message: &Message,
        retry_queue_name: &str,
    ) -> Result<bool, RabbitMqError> {
        DeadLetterRetryPublisher::publish_to_retry_queue(
            self,
            dead_letter_message,
            retry_queue_name,
        )
    }
}

fn retry_count(message: &Message) -> i32 {
    let Some(header) = message.properties.headers.get(RETRY_COUNT_HEADER) else {
        return 0;
    };
    match header {
        Value::Null => 0,
        Value::Number(number) => {
            if let Some(value) = number.as_i64() {
                clamp_retry_count(value)
            } else if let Some(value) = number.as_u64() {
                value.min(i32::MAX as u64) as i32
            } else if let Some(value) = number.as_f64() {
                value.max(0.0).min(i32::MAX as f64).trunc() as i32
            } else {
                MAX_RETRY_COUNT
            }
        }
        Value::String(value) => value
            .parse::<i32>()
            .map(|count| count.max(0))
            .unwrap_or(MAX_RETRY_COUNT),
        other => other
            .to_string()
            .parse::<i32>()
            .map(|count| count.max(0))
            .unwrap_or(MAX_RETRY_COUNT),
    }
}

fn clamp_retry_count(value: i64) -> i32 {
    value.clamp(0, i64::from(i32::MAX)) as i32
}

fn create_retry_message(dead_letter_message: &Message, retry_count: i32) -> Message {
    let mut headers = BTreeMap::new();
    headers.insert(RETRY_COUNT_HEADER.to_string(), Value::from(retry_count));
    Message {
        body: dead_letter_message.body.clone(),
        properties: MessageProperties {
            content_type: dead_letter_message.properties.content_type.clone(),
            content_encoding: dead_letter_message.properties.content_encoding.clone(),
            delivery_mode: DeliveryMode::Persistent,
            headers,
            delivery_tag: 0,
        },
    }
}

#[cfg(test)]
mod tests {
    use std::cell::RefCell;

    use serde_json::{Value, json};

    use crate::constant::{MAIL_SEND_RETRY_QUEUE, MAX_RETRY_COUNT, RETRY_COUNT_HEADER};
    use crate::error::RabbitMqError;
    use crate::transport::{
        CONTENT_TYPE_TEXT_PLAIN, DeliveryMode, Message, MessageProperties, RabbitTemplate,
    };

    use super::DeadLetterRetryPublisher;

    const PAYLOAD: &str = "{\"sid\":\"abc\"}";

    #[derive(Default)]
    struct RecordingTemplate {
        sends: RefCell<Vec<(String, String, Message)>>,
    }

    impl RabbitTemplate for RecordingTemplate {
        fn convert_and_send(
            &self,
            _exchange: &str,
            _routing_key: &str,
            _payload: &str,
        ) -> Result<(), RabbitMqError> {
            Ok(())
        }

        fn send(
            &self,
            exchange: &str,
            routing_key: &str,
            message: &Message,
        ) -> Result<(), RabbitMqError> {
            self.sends.borrow_mut().push((
                exchange.to_string(),
                routing_key.to_string(),
                message.clone(),
            ));
            Ok(())
        }
    }

    fn message(retry_count: Option<Value>) -> Message {
        let mut properties = MessageProperties {
            content_type: Some(CONTENT_TYPE_TEXT_PLAIN.to_string()),
            ..MessageProperties::default()
        };
        if let Some(retry_count) = retry_count {
            properties
                .headers
                .insert(RETRY_COUNT_HEADER.to_string(), retry_count);
        }
        Message::new(PAYLOAD.as_bytes().to_vec(), properties)
    }

    #[test]
    fn writes_payload_to_retry_queue_with_incremented_retry_count() {
        let template = RecordingTemplate::default();
        let publisher = DeadLetterRetryPublisher::new(&template);
        let source = message(None);
        let retried = publisher
            .publish_to_retry_queue(&source, MAIL_SEND_RETRY_QUEUE)
            .unwrap();
        assert!(retried);
        let sends = template.sends.borrow();
        assert_eq!(sends.len(), 1);
        let (exchange, queue, retried_message) = &sends[0];
        assert_eq!(exchange, "");
        assert_eq!(queue, MAIL_SEND_RETRY_QUEUE);
        assert_eq!(retried_message.body, source.body);
        assert_eq!(
            retried_message.properties.content_type.as_deref(),
            Some(CONTENT_TYPE_TEXT_PLAIN)
        );
        assert_eq!(
            retried_message.properties.delivery_mode,
            DeliveryMode::Persistent
        );
        assert_eq!(
            retried_message.properties.headers.get(RETRY_COUNT_HEADER),
            Some(&json!(1))
        );
    }

    #[test]
    fn reads_numeric_retry_count_from_header() {
        let template = RecordingTemplate::default();
        let publisher = DeadLetterRetryPublisher::new(&template);
        let source = message(Some(json!(2)));
        publisher
            .publish_to_retry_queue(&source, MAIL_SEND_RETRY_QUEUE)
            .unwrap();
        let sends = template.sends.borrow();
        assert_eq!(
            sends[0].2.properties.headers.get(RETRY_COUNT_HEADER),
            Some(&json!(3))
        );
    }

    #[test]
    fn stops_retrying_when_retry_count_reaches_limit() {
        let template = RecordingTemplate::default();
        let publisher = DeadLetterRetryPublisher::new(&template);
        let retried = publisher
            .publish_to_retry_queue(
                &message(Some(json!(MAX_RETRY_COUNT))),
                MAIL_SEND_RETRY_QUEUE,
            )
            .unwrap();
        assert!(!retried);
        assert!(template.sends.borrow().is_empty());
    }

    #[test]
    fn treats_unparseable_retry_count_as_exhausted() {
        let template = RecordingTemplate::default();
        let publisher = DeadLetterRetryPublisher::new(&template);
        let retried = publisher
            .publish_to_retry_queue(&message(Some(json!("not-a-number"))), MAIL_SEND_RETRY_QUEUE)
            .unwrap();
        assert!(!retried);
        assert!(template.sends.borrow().is_empty());
    }
}
