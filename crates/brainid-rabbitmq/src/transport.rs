use std::collections::BTreeMap;

use serde_json::Value;

use crate::error::RabbitMqError;

pub const CONTENT_TYPE_TEXT_PLAIN: &str = "text/plain";
pub const CONTENT_TYPE_APPLICATION_JSON: &str = "application/json";

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq)]
pub enum DeliveryMode {
    #[default]
    Persistent,
    Transient,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct MessageProperties {
    pub content_type: Option<String>,
    pub content_encoding: Option<String>,
    pub delivery_mode: DeliveryMode,
    pub headers: BTreeMap<String, Value>,
    pub delivery_tag: u64,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct Message {
    pub body: Vec<u8>,
    pub properties: MessageProperties,
}

impl Message {
    pub fn new(body: impl Into<Vec<u8>>, properties: MessageProperties) -> Self {
        Self {
            body: body.into(),
            properties,
        }
    }
}

pub trait RabbitTemplate {
    fn convert_and_send(
        &self,
        exchange: &str,
        routing_key: &str,
        payload: &str,
    ) -> Result<(), RabbitMqError>;

    fn convert_and_send_event(
        &self,
        exchange: &str,
        routing_key: &str,
        payload: &str,
    ) -> Result<(), RabbitMqError> {
        self.convert_and_send(exchange, routing_key, payload)
    }

    fn send(
        &self,
        exchange: &str,
        routing_key: &str,
        message: &Message,
    ) -> Result<(), RabbitMqError>;
}
impl<T: RabbitTemplate + ?Sized> RabbitTemplate for &T {
    fn convert_and_send(
        &self,
        exchange: &str,
        routing_key: &str,
        payload: &str,
    ) -> Result<(), RabbitMqError> {
        (**self).convert_and_send(exchange, routing_key, payload)
    }

    fn convert_and_send_event(
        &self,
        exchange: &str,
        routing_key: &str,
        payload: &str,
    ) -> Result<(), RabbitMqError> {
        (**self).convert_and_send_event(exchange, routing_key, payload)
    }

    fn send(
        &self,
        exchange: &str,
        routing_key: &str,
        message: &Message,
    ) -> Result<(), RabbitMqError> {
        (**self).send(exchange, routing_key, message)
    }
}
