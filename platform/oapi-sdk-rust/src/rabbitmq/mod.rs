use std::sync::Arc;

use futures_util::StreamExt;
use lapin::options::{
    BasicAckOptions, BasicConsumeOptions, BasicNackOptions, BasicQosOptions, ExchangeDeclareOptions,
    QueueBindOptions, QueueDeclareOptions,
};
use lapin::types::{FieldTable, ShortString};
use lapin::{Channel, Connection, ConnectionProperties, ExchangeKind};

use crate::auth::BrainIDAuth;
use crate::error::BrainIDError;
use crate::model::LogoutOutcome;

/// Action to take for a consumed RabbitMQ delivery.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum DeliveryAction {
    Ack,
    NackRequeue,
}

/// Ack ignored/successful/permanently-invalid messages to avoid poison loops;
/// nack and requeue only transport-class failures (JWKS/network/storage).
pub fn delivery_action_for_result(result: &Result<LogoutOutcome, BrainIDError>) -> DeliveryAction {
    match result {
        Ok(_) => DeliveryAction::Ack,
        Err(BrainIDError::ServerError(_)) | Err(BrainIDError::StorageError(_)) => {
            DeliveryAction::NackRequeue
        }
        Err(_) => DeliveryAction::Ack,
    }
}

/// Declare the durable topic exchange, durable queue and binding for logout notifications.
pub async fn declare_logout_topology(
    channel: &Channel,
    auth: &BrainIDAuth,
) -> Result<(), BrainIDError> {
    let config = auth.config();
    let exchange = config.rabbitmq_exchange.clone();
    let routing_key = config.rabbitmq_routing_key.clone();
    let queue = config.rabbitmq_queue();
    channel
        .exchange_declare(
            ShortString::from(exchange.as_str()),
            ExchangeKind::Topic,
            ExchangeDeclareOptions {
                durable: true,
                passive: false,
                auto_delete: false,
                internal: false,
                nowait: false,
            },
            FieldTable::default(),
        )
        .await
        .map_err(|error| {
            BrainIDError::ServerError(format!("failed to declare RabbitMQ exchange: {error}"))
        })?;
    channel
        .queue_declare(
            ShortString::from(queue.as_str()),
            QueueDeclareOptions {
                durable: true,
                passive: false,
                exclusive: false,
                auto_delete: false,
                nowait: false,
            },
            FieldTable::default(),
        )
        .await
        .map_err(|error| {
            BrainIDError::ServerError(format!("failed to declare RabbitMQ queue: {error}"))
        })?;
    channel
        .queue_bind(
            ShortString::from(queue.as_str()),
            ShortString::from(exchange.as_str()),
            ShortString::from(routing_key.as_str()),
            QueueBindOptions::default(),
            FieldTable::default(),
        )
        .await
        .map_err(|error| {
            BrainIDError::ServerError(format!("failed to bind RabbitMQ queue: {error}"))
        })?;
    Ok(())
}

/// RabbitMQ logout notification consumer (manual ack).
#[derive(Clone)]
pub struct RabbitMqLogoutConsumer {
    auth: Arc<BrainIDAuth>,
}

impl RabbitMqLogoutConsumer {
    pub fn new(auth: Arc<BrainIDAuth>) -> Self {
        Self { auth }
    }

    pub fn auth(&self) -> &Arc<BrainIDAuth> {
        &self.auth
    }

    /// Connect to `rabbitmq_url` and consume logout notifications until the stream ends.
    pub async fn run(&self) -> Result<(), BrainIDError> {
        let rabbitmq_url = self.auth.config().rabbitmq_url.trim().to_string();
        if rabbitmq_url.is_empty() {
            return Err(BrainIDError::ConfigError(
                "rabbitmq_url is not configured".to_string(),
            ));
        }
        let connection = Connection::connect(&rabbitmq_url, ConnectionProperties::default())
            .await
            .map_err(|error| {
                BrainIDError::ServerError(format!("failed to connect to RabbitMQ: {error}"))
            })?;
        let channel = connection.create_channel().await.map_err(|error| {
            BrainIDError::ServerError(format!("failed to open RabbitMQ channel: {error}"))
        })?;
        self.consume_on_channel(channel).await
    }

    /// Declare topology and consume on an existing channel (useful for custom connection setup).
    pub async fn consume_on_channel(&self, channel: Channel) -> Result<(), BrainIDError> {
        declare_logout_topology(&channel, &self.auth).await?;
        channel
            .basic_qos(1, BasicQosOptions::default())
            .await
            .map_err(|error| {
                BrainIDError::ServerError(format!("failed to set RabbitMQ QoS: {error}"))
            })?;
        let queue = self.auth.config().rabbitmq_queue();
        let consumer = channel
            .basic_consume(
                ShortString::from(queue.as_str()),
                ShortString::from("brainid-oapi-sdk-logout"),
                BasicConsumeOptions {
                    no_local: false,
                    no_ack: false,
                    exclusive: false,
                    nowait: false,
                },
                FieldTable::default(),
            )
            .await
            .map_err(|error| {
                BrainIDError::ServerError(format!("failed to consume RabbitMQ queue: {error}"))
            })?;
        let mut stream = consumer;
        while let Some(delivery) = stream.next().await {
            let delivery = delivery.map_err(|error| {
                BrainIDError::ServerError(format!("RabbitMQ delivery failed: {error}"))
            })?;
            let result = match std::str::from_utf8(&delivery.data) {
                Ok(payload) => self.auth.handle_logout_message(payload).await,
                Err(_) => Err(BrainIDError::InvalidMessage(
                    "message is not valid UTF-8".to_string(),
                )),
            };
            match delivery_action_for_result(&result) {
                DeliveryAction::Ack => {
                    delivery
                        .ack(BasicAckOptions::default())
                        .await
                        .map_err(|error| {
                            BrainIDError::ServerError(format!(
                                "failed to ack RabbitMQ delivery: {error}"
                            ))
                        })?;
                }
                DeliveryAction::NackRequeue => {
                    delivery
                        .nack(BasicNackOptions {
                            multiple: false,
                            requeue: true,
                        })
                        .await
                        .map_err(|error| {
                            BrainIDError::ServerError(format!(
                                "failed to nack RabbitMQ delivery: {error}"
                            ))
                        })?;
                }
            }
        }
        Err(BrainIDError::ServerError(
            "RabbitMQ consumer stream ended".to_string(),
        ))
    }
}

/// Spawn the consumer on the current Tokio runtime.
pub fn spawn_logout_consumer(auth: Arc<BrainIDAuth>) -> tokio::task::JoinHandle<()> {
    tokio::spawn(async move {
        let _ = RabbitMqLogoutConsumer::new(auth).run().await;
    })
}
