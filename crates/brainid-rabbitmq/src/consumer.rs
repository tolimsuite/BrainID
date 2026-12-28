use std::collections::BTreeMap;
use std::sync::Arc;
use std::time::Duration;

use brainid_support::i18n::Messages;
use futures::StreamExt;
use futures::stream::SelectAll;
use lapin::message::Delivery;
use lapin::options::{
    BasicAckOptions, BasicConsumeOptions, BasicNackOptions, BasicQosOptions,
    ExchangeDeclareOptions, QueueBindOptions, QueueDeclareOptions,
};
use lapin::types::{AMQPValue, FieldTable, ShortString};
use lapin::{Channel, Connection, ConnectionProperties, ExchangeKind};
use serde_json::{Map, Value};
use tracing::error;

use crate::config::RabbitMqConfig;
use crate::constant::{
    CONFIG_REFRESH_DEAD_LETTER_QUEUE, CONFIG_REFRESH_QUEUE, CONFIG_REFRESH_RETRY_QUEUE,
    MAIL_DEAD_LETTER_QUEUE, MAIL_SEND_QUEUE, MAIL_SEND_RETRY_QUEUE,
    SESSION_REVOKED_DEAD_LETTER_QUEUE, SESSION_REVOKED_QUEUE, SESSION_REVOKED_RETRY_QUEUE,
    SMS_DEAD_LETTER_QUEUE, SMS_SEND_QUEUE, SMS_SEND_RETRY_QUEUE,
};
use crate::error::RabbitMqError;
use crate::retry::RetryPublisher;
use crate::topology::{
    ArgumentValue, Binding, Exchange, ExchangeType, Queue, RabbitMqTopologyConfiguration,
};
use crate::transport::{DeliveryMode, Message, MessageProperties};

const CONNECT_TIMEOUT: Duration = Duration::from_secs(5);
const RECONNECT_DELAY: Duration = Duration::from_secs(5);
const PREFETCH_COUNT: u16 = 1;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ConsumerQueue {
    ConfigRefresh,
    SessionRevoked,
    MailSend,
    SmsSend,
    MailDeadLetter,
    SmsDeadLetter,
    SessionRevokedDeadLetter,
}

impl ConsumerQueue {
    pub fn name(self) -> &'static str {
        match self {
            Self::ConfigRefresh => CONFIG_REFRESH_QUEUE,
            Self::SessionRevoked => SESSION_REVOKED_QUEUE,
            Self::MailSend => MAIL_SEND_QUEUE,
            Self::SmsSend => SMS_SEND_QUEUE,
            Self::MailDeadLetter => MAIL_DEAD_LETTER_QUEUE,
            Self::SmsDeadLetter => SMS_DEAD_LETTER_QUEUE,
            Self::SessionRevokedDeadLetter => SESSION_REVOKED_DEAD_LETTER_QUEUE,
        }
    }

    pub fn dead_letter_retry_queue(self) -> Option<&'static str> {
        match self {
            Self::MailDeadLetter => Some(MAIL_SEND_RETRY_QUEUE),
            Self::SmsDeadLetter => Some(SMS_SEND_RETRY_QUEUE),
            Self::SessionRevokedDeadLetter => Some(SESSION_REVOKED_RETRY_QUEUE),
            Self::ConfigRefresh | Self::SessionRevoked | Self::MailSend | Self::SmsSend => None,
        }
    }
}

pub trait ConsumerHandler: Send + Sync {
    fn handle(&self, queue: ConsumerQueue, payload: &str) -> Result<(), RabbitMqError>;

    fn handles(&self, _queue: ConsumerQueue) -> bool {
        true
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum DeliveryAction {
    Ack,
    Reject,
    Requeue,
}

pub fn handle_delivery(
    queue: ConsumerQueue,
    message: &Message,
    handler: &dyn ConsumerHandler,
    retry_publisher: &dyn RetryPublisher,
) -> DeliveryAction {
    if let Some(retry_queue) = queue.dead_letter_retry_queue() {
        let (publish_failed_key, exhausted_key) = match queue {
            ConsumerQueue::MailDeadLetter => (
                "log.core.mail.dead_letter_retry_publish_failed",
                "log.core.mail.dead_letter_retry_exhausted",
            ),
            ConsumerQueue::SmsDeadLetter => (
                "log.core.sms.dead_letter_retry_publish_failed",
                "log.core.sms.dead_letter_retry_exhausted",
            ),
            ConsumerQueue::SessionRevokedDeadLetter => (
                "log.rabbitmq.session_revoke_retry_publish_failed",
                "log.rabbitmq.session_revoke_retry_exhausted",
            ),
            _ => unreachable!("only dead-letter queues have a retry queue"),
        };
        return handle_dead_letter_retry(
            retry_queue,
            publish_failed_key,
            exhausted_key,
            message,
            retry_publisher,
        );
    }
    let payload = match std::str::from_utf8(&message.body) {
        Ok(payload) => payload,
        Err(error) => {
            error!(
                error = %error,
                "{}",
                Messages::get0("log.rabbitmq.message_processing_failed")
            );
            return DeliveryAction::Reject;
        }
    };
    match handler.handle(queue, payload) {
        Ok(()) => DeliveryAction::Ack,
        Err(error) => {
            error!(
                error = %error,
                "{}",
                Messages::get0("log.rabbitmq.message_processing_failed")
            );
            DeliveryAction::Reject
        }
    }
}

fn handle_dead_letter_retry(
    retry_queue: &'static str,
    publish_failed_key: &'static str,
    exhausted_key: &'static str,
    message: &Message,
    retry_publisher: &dyn RetryPublisher,
) -> DeliveryAction {
    match retry_publisher.publish_to_retry_queue(message, retry_queue) {
        Ok(true) => DeliveryAction::Ack,
        Ok(false) => {
            error!("{}", Messages::get0(exhausted_key));
            DeliveryAction::Ack
        }
        Err(error) => {
            error!(error = %error, "{}", Messages::get0(publish_failed_key));
            DeliveryAction::Requeue
        }
    }
}

pub struct ConsumerRuntime;

impl ConsumerRuntime {
    pub fn spawn(
        config: RabbitMqConfig,
        handler: Arc<dyn ConsumerHandler>,
        retry_publisher: Arc<dyn RetryPublisher + Send + Sync>,
    ) -> Result<(), RabbitMqError> {
        let runtime = tokio::runtime::Builder::new_current_thread()
            .enable_all()
            .build()
            .map_err(|error| {
                RabbitMqError::Transport(format!("rabbitmq consumer runtime: {error}"))
            })?;
        let consumer_id = format!(
            "{}-{}",
            std::process::id(),
            brainid_support::crypto::encode_hex(&brainid_support::crypto::random_bytes(16))
        );
        std::thread::Builder::new()
            .name("brainid-rabbitmq-consumer".to_string())
            .spawn(move || {
                runtime.block_on(async move {
                    loop {
                        if let Err(failure) = run_session(
                            &config,
                            handler.as_ref(),
                            retry_publisher.as_ref(),
                            &consumer_id,
                        )
                        .await
                        {
                            error!(
                                error = %failure,
                                "{}",
                                Messages::get0("log.rabbitmq.consumer_failed")
                            );
                        }
                        tokio::time::sleep(RECONNECT_DELAY).await;
                    }
                });
            })
            .map_err(|error| {
                RabbitMqError::Transport(format!("rabbitmq consumer thread: {error}"))
            })?;
        Ok(())
    }
}

struct DeclaredTopology {
    config_refresh_queue: Option<String>,
    session_revoked_queue: Option<String>,
}

struct ConsumerSpec {
    target: ConsumerTarget,
    queue_name: String,
    consumer_tag: &'static str,
}

#[derive(Clone, Copy)]
enum ConsumerTarget {
    Queue(ConsumerQueue),
    ConfigRefreshDeadLetter,
}

fn transport_error(error: impl std::fmt::Display) -> RabbitMqError {
    RabbitMqError::Transport(error.to_string())
}

fn argument_amqp_value(value: &ArgumentValue) -> AMQPValue {
    match value {
        ArgumentValue::Bool(value) => AMQPValue::Boolean(*value),
        ArgumentValue::Unsigned(value) => match i32::try_from(*value) {
            Ok(value) => AMQPValue::LongInt(value),
            Err(_) => AMQPValue::LongLongInt(*value as i64),
        },
        ArgumentValue::Text(value) => AMQPValue::LongString((*value).into()),
    }
}

fn field_table(arguments: &BTreeMap<&'static str, ArgumentValue>) -> FieldTable {
    let entries: BTreeMap<ShortString, AMQPValue> = arguments
        .iter()
        .map(|(key, value)| (ShortString::from(*key), argument_amqp_value(value)))
        .collect();
    FieldTable::from(entries)
}

async fn declare_exchange(channel: &Channel, exchange: &Exchange) -> Result<(), RabbitMqError> {
    let kind = match exchange.exchange_type {
        ExchangeType::Topic => ExchangeKind::Topic,
        ExchangeType::Direct => ExchangeKind::Direct,
    };
    channel
        .exchange_declare(
            ShortString::from(exchange.name),
            kind,
            ExchangeDeclareOptions {
                passive: false,
                durable: exchange.durable,
                auto_delete: exchange.auto_delete,
                internal: exchange.internal,
                nowait: false,
            },
            FieldTable::default(),
        )
        .await
        .map_err(transport_error)?;
    Ok(())
}

async fn declare_queue(channel: &Channel, queue: &Queue) -> Result<String, RabbitMqError> {
    let declared = channel
        .queue_declare(
            ShortString::from(queue.name.as_deref().unwrap_or("")),
            QueueDeclareOptions {
                passive: false,
                durable: queue.durable,
                exclusive: queue.exclusive,
                auto_delete: queue.auto_delete,
                nowait: false,
            },
            field_table(&queue.arguments),
        )
        .await
        .map_err(transport_error)?;
    Ok(declared.name().to_string())
}

async fn declare_binding(channel: &Channel, binding: &Binding) -> Result<(), RabbitMqError> {
    let destination = binding.destination.as_deref().ok_or_else(|| {
        RabbitMqError::Config(format!(
            "binding to {} has no destination queue name",
            binding.routing_key
        ))
    })?;
    channel
        .queue_bind(
            ShortString::from(destination),
            ShortString::from(binding.exchange),
            ShortString::from(binding.routing_key),
            QueueBindOptions::default(),
            FieldTable::default(),
        )
        .await
        .map_err(transport_error)?;
    Ok(())
}

async fn declare_topology(
    channel: &Channel,
    consumer_id: &str,
    handler: &dyn ConsumerHandler,
) -> Result<DeclaredTopology, RabbitMqError> {
    let topology = RabbitMqTopologyConfiguration::new();
    let events = topology.events_exchange();
    let dead_letter = topology.dead_letter_exchange();
    declare_exchange(channel, &events).await?;
    declare_exchange(channel, &dead_letter).await?;
    let mail_send = topology.mail_send_queue();
    let sms_send = topology.sms_send_queue();
    let mail_dead_letter = topology.mail_dead_letter_queue();
    let sms_dead_letter = topology.sms_dead_letter_queue();
    let mail_retry = topology.mail_send_retry_queue();
    let sms_retry = topology.sms_send_retry_queue();
    let session_dead_letter = topology.session_revoked_dead_letter_queue();
    let session_retry = topology.session_revoked_retry_queue();
    let config_dead_letter = topology.config_refresh_dead_letter_queue();
    let config_retry = topology.config_refresh_retry_queue();
    for queue in [
        &mail_send,
        &sms_send,
        &mail_dead_letter,
        &sms_dead_letter,
        &mail_retry,
        &sms_retry,
        &session_dead_letter,
        &session_retry,
        &config_dead_letter,
        &config_retry,
    ] {
        declare_queue(channel, queue).await?;
    }
    for binding in [
        topology.mail_send_binding(&mail_send, &events),
        topology.sms_send_binding(&sms_send, &events),
        topology.mail_dead_letter_binding(&mail_dead_letter, &dead_letter),
        topology.sms_dead_letter_binding(&sms_dead_letter, &dead_letter),
        topology.session_revoked_dead_letter_binding(&session_dead_letter, &dead_letter),
        topology.config_refresh_dead_letter_binding(&config_dead_letter, &dead_letter),
    ] {
        declare_binding(channel, &binding).await?;
    }
    let config_refresh_queue = if handler.handles(ConsumerQueue::ConfigRefresh) {
        let queue = topology.config_refresh_queue(consumer_id);
        let name = declare_queue(channel, &queue).await?;
        declare_binding(channel, &topology.config_refresh_binding(&queue, &events)).await?;
        Some(name)
    } else {
        None
    };
    let session_revoked_queue = if handler.handles(ConsumerQueue::SessionRevoked) {
        let queue = topology.session_revoked_queue(consumer_id);
        let name = declare_queue(channel, &queue).await?;
        declare_binding(channel, &topology.session_revoked_binding(&queue, &events)).await?;
        Some(name)
    } else {
        None
    };
    Ok(DeclaredTopology {
        config_refresh_queue,
        session_revoked_queue,
    })
}

fn amqp_value_to_json(value: &AMQPValue) -> Value {
    match value {
        AMQPValue::Boolean(value) => Value::Bool(*value),
        AMQPValue::ShortShortInt(value) => Value::from(*value),
        AMQPValue::ShortShortUInt(value) => Value::from(*value),
        AMQPValue::ShortInt(value) => Value::from(*value),
        AMQPValue::ShortUInt(value) => Value::from(*value),
        AMQPValue::LongInt(value) => Value::from(*value),
        AMQPValue::LongUInt(value) => Value::from(*value),
        AMQPValue::LongLongInt(value) => Value::from(*value),
        AMQPValue::Float(value) => Value::from(*value as f64),
        AMQPValue::Double(value) => Value::from(*value),
        AMQPValue::ShortString(value) => Value::String(value.to_string()),
        AMQPValue::LongString(value) => Value::String(value.to_string()),
        AMQPValue::FieldArray(value) => {
            Value::Array(value.as_slice().iter().map(amqp_value_to_json).collect())
        }
        AMQPValue::FieldTable(value) => {
            let entries: Map<String, Value> = value
                .inner()
                .iter()
                .map(|(key, value)| (key.to_string(), amqp_value_to_json(value)))
                .collect();
            Value::Object(entries)
        }
        AMQPValue::Timestamp(value) => Value::from(*value),
        AMQPValue::Void => Value::Null,
        AMQPValue::DecimalValue(value) => Value::String(format!("{value:?}")),
        AMQPValue::ByteArray(value) => Value::Array(
            value
                .as_slice()
                .iter()
                .map(|byte| Value::from(*byte))
                .collect(),
        ),
    }
}

fn message_from_delivery(delivery: &Delivery) -> Message {
    message_from_parts(
        delivery.data.clone(),
        &delivery.properties,
        delivery.delivery_tag,
    )
}

fn message_from_parts(
    data: Vec<u8>,
    properties: &lapin::BasicProperties,
    delivery_tag: u64,
) -> Message {
    let mut headers = BTreeMap::new();
    if let Some(table) = properties.headers().as_ref() {
        for (key, value) in table.inner() {
            headers.insert(key.to_string(), amqp_value_to_json(value));
        }
    }
    let delivery_mode = if properties.delivery_mode().unwrap_or(1) == 2 {
        DeliveryMode::Persistent
    } else {
        DeliveryMode::Transient
    };
    Message::new(
        data,
        MessageProperties {
            content_type: properties.content_type().as_ref().map(ToString::to_string),
            content_encoding: properties
                .content_encoding()
                .as_ref()
                .map(ToString::to_string),
            delivery_mode,
            headers,
            delivery_tag,
        },
    )
}

fn consumer_specs(declared: DeclaredTopology, handler: &dyn ConsumerHandler) -> Vec<ConsumerSpec> {
    let mut specs = Vec::new();
    if let Some(queue_name) = declared.config_refresh_queue
        && handler.handles(ConsumerQueue::ConfigRefresh)
    {
        specs.push(ConsumerSpec {
            target: ConsumerTarget::Queue(ConsumerQueue::ConfigRefresh),
            queue_name,
            consumer_tag: "brainid-config-refresh",
        });
        specs.push(ConsumerSpec {
            target: ConsumerTarget::ConfigRefreshDeadLetter,
            queue_name: CONFIG_REFRESH_DEAD_LETTER_QUEUE.to_string(),
            consumer_tag: "brainid-config-refresh-dead-letter",
        });
    }
    if let Some(queue_name) = declared.session_revoked_queue
        && handler.handles(ConsumerQueue::SessionRevoked)
    {
        specs.push(ConsumerSpec {
            target: ConsumerTarget::Queue(ConsumerQueue::SessionRevoked),
            queue_name,
            consumer_tag: "brainid-session-revoked",
        });
        specs.push(ConsumerSpec {
            target: ConsumerTarget::Queue(ConsumerQueue::SessionRevokedDeadLetter),
            queue_name: SESSION_REVOKED_DEAD_LETTER_QUEUE.to_string(),
            consumer_tag: "brainid-session-revoked-dead-letter",
        });
    }
    if handler.handles(ConsumerQueue::MailSend) {
        specs.push(ConsumerSpec {
            target: ConsumerTarget::Queue(ConsumerQueue::MailSend),
            queue_name: MAIL_SEND_QUEUE.to_string(),
            consumer_tag: "brainid-mail-send",
        });
        specs.push(ConsumerSpec {
            target: ConsumerTarget::Queue(ConsumerQueue::MailDeadLetter),
            queue_name: MAIL_DEAD_LETTER_QUEUE.to_string(),
            consumer_tag: "brainid-mail-dead-letter",
        });
    }
    if handler.handles(ConsumerQueue::SmsSend) {
        specs.push(ConsumerSpec {
            target: ConsumerTarget::Queue(ConsumerQueue::SmsSend),
            queue_name: SMS_SEND_QUEUE.to_string(),
            consumer_tag: "brainid-sms-send",
        });
        specs.push(ConsumerSpec {
            target: ConsumerTarget::Queue(ConsumerQueue::SmsDeadLetter),
            queue_name: SMS_DEAD_LETTER_QUEUE.to_string(),
            consumer_tag: "brainid-sms-dead-letter",
        });
    }
    specs
}

async fn run_session(
    config: &RabbitMqConfig,
    handler: &dyn ConsumerHandler,
    retry_publisher: &dyn RetryPublisher,
    consumer_id: &str,
) -> Result<(), RabbitMqError> {
    let connected = tokio::time::timeout(CONNECT_TIMEOUT, async {
        let connection =
            Connection::connect(&config.amqp_uri(), ConnectionProperties::default()).await?;
        let channel = connection.create_channel().await?;
        Ok::<_, lapin::Error>((connection, channel))
    })
    .await;
    let (_connection, channel) = match connected {
        Ok(Ok(connected)) => connected,
        Ok(Err(error)) => return Err(transport_error(error)),
        Err(_) => {
            return Err(RabbitMqError::Transport(
                "timed out connecting to RabbitMQ".to_string(),
            ));
        }
    };
    let declared = declare_topology(&channel, consumer_id, handler).await?;
    channel
        .basic_qos(PREFETCH_COUNT, BasicQosOptions::default())
        .await
        .map_err(transport_error)?;
    let mut streams: SelectAll<_> = SelectAll::new();
    for spec in consumer_specs(declared, handler) {
        let consumer = channel
            .basic_consume(
                ShortString::from(spec.queue_name.as_str()),
                ShortString::from(spec.consumer_tag),
                BasicConsumeOptions::default(),
                FieldTable::default(),
            )
            .await
            .map_err(transport_error)?;
        let target = spec.target;
        streams.push(Box::pin(consumer.map(move |delivery| (target, delivery))));
    }
    while let Some((target, delivery)) = streams.next().await {
        let delivery = delivery.map_err(transport_error)?;
        let message = message_from_delivery(&delivery);
        let action = match target {
            ConsumerTarget::Queue(queue) => {
                handle_delivery(queue, &message, handler, retry_publisher)
            }
            ConsumerTarget::ConfigRefreshDeadLetter => handle_dead_letter_retry(
                CONFIG_REFRESH_RETRY_QUEUE,
                "log.rabbitmq.config_refresh_retry_publish_failed",
                "log.rabbitmq.config_refresh_retry_exhausted",
                &message,
                retry_publisher,
            ),
        };
        match action {
            DeliveryAction::Ack => {
                delivery
                    .ack(BasicAckOptions::default())
                    .await
                    .map_err(transport_error)?;
            }
            DeliveryAction::Reject => {
                delivery
                    .nack(BasicNackOptions {
                        multiple: false,
                        requeue: false,
                    })
                    .await
                    .map_err(transport_error)?;
            }
            DeliveryAction::Requeue => {
                delivery
                    .nack(BasicNackOptions {
                        multiple: false,
                        requeue: true,
                    })
                    .await
                    .map_err(transport_error)?;
            }
        }
    }
    Err(RabbitMqError::Transport(
        "RabbitMQ consumer stream ended".to_string(),
    ))
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use super::{
        ConsumerHandler, ConsumerQueue, ConsumerTarget, DeclaredTopology, DeliveryAction,
        argument_amqp_value, consumer_specs, field_table, handle_dead_letter_retry,
        handle_delivery,
    };
    use crate::constant::{
        CONFIG_REFRESH_DEAD_LETTER_QUEUE, CONFIG_REFRESH_RETRY_QUEUE, MAIL_DEAD_LETTER_QUEUE,
        MAIL_SEND_QUEUE, MAIL_SEND_RETRY_QUEUE, SESSION_REVOKED_DEAD_LETTER_QUEUE,
        SESSION_REVOKED_RETRY_QUEUE, SMS_DEAD_LETTER_QUEUE, SMS_SEND_QUEUE, SMS_SEND_RETRY_QUEUE,
    };
    use crate::error::RabbitMqError;
    use crate::retry::RetryPublisher;
    use crate::topology::{ArgumentValue, RabbitMqTopologyConfiguration};
    use crate::transport::{Message, MessageProperties};
    use lapin::types::AMQPValue;
    use serde_json::json;

    #[derive(Default)]
    struct RecordingHandler {
        calls: Mutex<Vec<(ConsumerQueue, String)>>,
        fail: bool,
    }

    impl ConsumerHandler for RecordingHandler {
        fn handle(&self, queue: ConsumerQueue, payload: &str) -> Result<(), RabbitMqError> {
            self.calls
                .lock()
                .unwrap()
                .push((queue, payload.to_string()));
            if self.fail {
                return Err(RabbitMqError::Transport("handler failed".to_string()));
            }
            Ok(())
        }
    }

    #[derive(Default)]
    struct RecordingRetryPublisher {
        calls: Mutex<Vec<(String, Message)>>,
        result: Option<Result<bool, RabbitMqError>>,
    }

    impl RetryPublisher for RecordingRetryPublisher {
        fn publish_to_retry_queue(
            &self,
            message: &Message,
            retry_queue_name: &str,
        ) -> Result<bool, RabbitMqError> {
            self.calls
                .lock()
                .unwrap()
                .push((retry_queue_name.to_string(), message.clone()));
            self.result.clone().unwrap_or(Ok(true))
        }
    }

    fn message(body: &str) -> Message {
        Message::new(body.as_bytes().to_vec(), MessageProperties::default())
    }

    #[test]
    fn acknowledged_config_refresh_message_is_passed_to_the_handler() {
        let handler = RecordingHandler::default();
        let retry = RecordingRetryPublisher::default();
        let action = handle_delivery(
            ConsumerQueue::ConfigRefresh,
            &message(r#"{"beanName":"geoLocation"}"#),
            &handler,
            &retry,
        );
        assert_eq!(action, DeliveryAction::Ack);
        assert_eq!(
            handler.calls.lock().unwrap().as_slice(),
            &[(
                ConsumerQueue::ConfigRefresh,
                r#"{"beanName":"geoLocation"}"#.to_string(),
            )]
        );
        assert!(retry.calls.lock().unwrap().is_empty());
    }

    struct SelectiveHandler {
        supported: Vec<ConsumerQueue>,
    }

    impl ConsumerHandler for SelectiveHandler {
        fn handle(&self, _queue: ConsumerQueue, _payload: &str) -> Result<(), RabbitMqError> {
            Ok(())
        }

        fn handles(&self, queue: ConsumerQueue) -> bool {
            self.supported.contains(&queue)
        }
    }

    #[test]
    fn consumer_specs_subscribe_only_to_handled_queues() {
        let declared = DeclaredTopology {
            config_refresh_queue: Some("brainid.config.refresh.instance-a".to_string()),
            session_revoked_queue: Some("brainid.session.revoked.instance-a".to_string()),
        };
        let handler = SelectiveHandler {
            supported: vec![ConsumerQueue::ConfigRefresh, ConsumerQueue::MailSend],
        };
        let specs = consumer_specs(declared, &handler);
        let names: Vec<&str> = specs.iter().map(|spec| spec.queue_name.as_str()).collect();
        assert!(names.contains(&"brainid.config.refresh.instance-a"));
        assert!(names.contains(&CONFIG_REFRESH_DEAD_LETTER_QUEUE));
        assert!(names.contains(&MAIL_SEND_QUEUE));
        assert!(names.contains(&MAIL_DEAD_LETTER_QUEUE));
        assert!(!names.contains(&"brainid.session.revoked.instance-a"));
        assert!(!names.contains(&SESSION_REVOKED_DEAD_LETTER_QUEUE));
        assert!(!names.contains(&SMS_SEND_QUEUE));
        assert!(!names.contains(&SMS_DEAD_LETTER_QUEUE));
        assert_eq!(
            specs
                .iter()
                .filter(|spec| matches!(
                    spec.target,
                    ConsumerTarget::Queue(ConsumerQueue::ConfigRefresh)
                ))
                .count(),
            1
        );
    }

    #[test]
    fn consumer_specs_use_the_declared_per_instance_broadcast_queues() {
        let handler = RecordingHandler::default();
        let specs = consumer_specs(
            DeclaredTopology {
                config_refresh_queue: Some("brainid.config.refresh.instance-a".to_string()),
                session_revoked_queue: Some("brainid.session.revoked.instance-a".to_string()),
            },
            &handler,
        );
        let config = specs
            .iter()
            .find(|spec| {
                matches!(
                    spec.target,
                    ConsumerTarget::Queue(ConsumerQueue::ConfigRefresh)
                )
            })
            .expect("config refresh consumer");
        assert_eq!(config.queue_name, "brainid.config.refresh.instance-a");
        let session = specs
            .iter()
            .find(|spec| {
                matches!(
                    spec.target,
                    ConsumerTarget::Queue(ConsumerQueue::SessionRevoked)
                )
            })
            .expect("session revoked consumer");
        assert_eq!(session.queue_name, "brainid.session.revoked.instance-a");
    }

    #[test]
    fn listener_failure_rejects_without_requeue_like_legacy_default_requeue_rejected_false() {
        let handler = RecordingHandler {
            fail: true,
            ..RecordingHandler::default()
        };
        let retry = RecordingRetryPublisher::default();
        let action = handle_delivery(
            ConsumerQueue::SessionRevoked,
            &message(r#"{"sid":"sid-hash"}"#),
            &handler,
            &retry,
        );
        assert_eq!(action, DeliveryAction::Reject);
    }

    #[test]
    fn malformed_utf8_payload_is_rejected_without_requeue() {
        let handler = RecordingHandler::default();
        let retry = RecordingRetryPublisher::default();
        let message = Message::new(vec![0xff, 0xfe], MessageProperties::default());
        let action = handle_delivery(ConsumerQueue::MailSend, &message, &handler, &retry);
        assert_eq!(action, DeliveryAction::Reject);
        assert!(handler.calls.lock().unwrap().is_empty());
    }

    #[test]
    fn dead_letter_mail_message_is_republished_to_the_mail_retry_queue_and_acked() {
        let handler = RecordingHandler::default();
        let retry = RecordingRetryPublisher::default();
        let dead_letter = message(r#"{"type":"login"}"#);
        let action = handle_delivery(
            ConsumerQueue::MailDeadLetter,
            &dead_letter,
            &handler,
            &retry,
        );
        assert_eq!(action, DeliveryAction::Ack);
        let calls = retry.calls.lock().unwrap();
        assert_eq!(calls.len(), 1);
        assert_eq!(calls[0].0, MAIL_SEND_RETRY_QUEUE);
        assert_eq!(calls[0].1, dead_letter);
        assert!(handler.calls.lock().unwrap().is_empty());
    }

    #[test]
    fn dead_letter_sms_and_session_messages_use_their_retry_queues() {
        let handler = RecordingHandler::default();
        let sms_retry = RecordingRetryPublisher::default();
        assert_eq!(
            handle_delivery(
                ConsumerQueue::SmsDeadLetter,
                &message("{}"),
                &handler,
                &sms_retry
            ),
            DeliveryAction::Ack
        );
        assert_eq!(sms_retry.calls.lock().unwrap()[0].0, SMS_SEND_RETRY_QUEUE);
        let session_retry = RecordingRetryPublisher::default();
        assert_eq!(
            handle_delivery(
                ConsumerQueue::SessionRevokedDeadLetter,
                &message("{}"),
                &handler,
                &session_retry
            ),
            DeliveryAction::Ack
        );
        assert_eq!(
            session_retry.calls.lock().unwrap()[0].0,
            SESSION_REVOKED_RETRY_QUEUE
        );
        let config_retry = RecordingRetryPublisher::default();
        assert_eq!(
            handle_dead_letter_retry(
                CONFIG_REFRESH_RETRY_QUEUE,
                "log.rabbitmq.config_refresh_retry_publish_failed",
                "log.rabbitmq.config_refresh_retry_exhausted",
                &message("{}"),
                &config_retry,
            ),
            DeliveryAction::Ack
        );
        assert_eq!(
            config_retry.calls.lock().unwrap()[0].0,
            CONFIG_REFRESH_RETRY_QUEUE
        );
    }

    #[test]
    fn dead_letter_retry_publish_failure_requeues_the_message() {
        let handler = RecordingHandler::default();
        let retry = RecordingRetryPublisher {
            result: Some(Err(RabbitMqError::Transport("publish failed".to_string()))),
            ..RecordingRetryPublisher::default()
        };
        assert_eq!(
            handle_delivery(
                ConsumerQueue::MailDeadLetter,
                &message("{}"),
                &handler,
                &retry
            ),
            DeliveryAction::Requeue
        );
    }

    #[test]
    fn exhausted_dead_letter_retries_are_dropped_with_an_ack() {
        let handler = RecordingHandler::default();
        let retry = RecordingRetryPublisher {
            result: Some(Ok(false)),
            ..RecordingRetryPublisher::default()
        };
        assert_eq!(
            handle_delivery(
                ConsumerQueue::SessionRevokedDeadLetter,
                &message("{}"),
                &handler,
                &retry
            ),
            DeliveryAction::Ack
        );
    }

    #[test]
    fn queue_arguments_match_the_legacy_amqp_types() {
        let configuration = RabbitMqTopologyConfiguration::new();
        let table = field_table(&configuration.mail_send_queue().arguments);
        let inner = table.inner();
        assert_eq!(
            inner.get("x-message-ttl"),
            Some(&AMQPValue::LongInt(600_000))
        );
        assert_eq!(
            inner.get("x-single-active-consumer"),
            Some(&AMQPValue::Boolean(true))
        );
        assert_eq!(
            argument_amqp_value(&ArgumentValue::Unsigned(30_000)),
            AMQPValue::LongInt(30_000)
        );
        assert_eq!(
            argument_amqp_value(&ArgumentValue::Unsigned(u64::from(u32::MAX) + 1)),
            AMQPValue::LongLongInt(i64::from(u32::MAX) + 1)
        );
    }

    #[test]
    fn lapin_properties_convert_into_transport_message() {
        let mut properties = lapin::BasicProperties::default()
            .with_content_type("application/json".into())
            .with_content_encoding("utf-8".into())
            .with_delivery_mode(2);
        let mut headers = std::collections::BTreeMap::new();
        headers.insert(
            lapin::types::ShortString::from("brainid-retry-count"),
            AMQPValue::LongInt(2),
        );
        properties = properties.with_headers(lapin::types::FieldTable::from(headers));
        let message = super::message_from_parts(br#"{"type":"mail"}"#.to_vec(), &properties, 7);
        assert_eq!(message.body, br#"{"type":"mail"}"#);
        assert_eq!(
            message.properties.content_type.as_deref(),
            Some("application/json")
        );
        assert_eq!(
            message.properties.content_encoding.as_deref(),
            Some("utf-8")
        );
        assert_eq!(
            message.properties.delivery_mode,
            crate::transport::DeliveryMode::Persistent
        );
        assert_eq!(message.properties.delivery_tag, 7);
        assert_eq!(
            message.properties.headers.get("brainid-retry-count"),
            Some(&json!(2))
        );
    }
}
