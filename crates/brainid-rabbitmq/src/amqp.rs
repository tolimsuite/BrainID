use std::collections::BTreeMap;
use std::sync::mpsc::{self, RecvTimeoutError, SyncSender};
use std::time::Duration;

use lapin::options::{BasicPublishOptions, ConfirmSelectOptions, ExchangeDeclareOptions};
use lapin::types::{AMQPValue, FieldArray, FieldTable, ShortString};
use lapin::{BasicProperties, Confirmation, Connection, ConnectionProperties, ExchangeKind};
use serde_json::Value;

use crate::config::RabbitMqConfig;
use crate::constant::EVENTS_EXCHANGE;
use crate::error::RabbitMqError;
use crate::transport::{
    CONTENT_TYPE_APPLICATION_JSON, DeliveryMode, Message, MessageProperties, RabbitTemplate,
};

const CONNECT_TIMEOUT: Duration = Duration::from_secs(5);
const PUBLISH_TIMEOUT: Duration = Duration::from_secs(5);
const REPLY_TIMEOUT: Duration = Duration::from_secs(15);
const COMMAND_QUEUE_CAPACITY: usize = 64;

type PublishResult = Result<(), RabbitMqError>;

enum Command {
    Publish {
        exchange: String,
        routing_key: String,
        message: Message,
        mandatory: bool,
        reply: SyncSender<PublishResult>,
    },
}

#[derive(Clone)]
pub struct AmqpRabbitTemplate {
    sender: SyncSender<Command>,
}

impl AmqpRabbitTemplate {
    pub fn connect(config: RabbitMqConfig) -> Result<Self, RabbitMqError> {
        let (sender, receiver) = mpsc::sync_channel(COMMAND_QUEUE_CAPACITY);
        let mut async_receiver = bridge_commands(receiver).map_err(|error| {
            RabbitMqError::Transport(format!("rabbitmq command bridge: {error}"))
        })?;
        let runtime = tokio::runtime::Builder::new_current_thread()
            .enable_all()
            .build()
            .map_err(|error| RabbitMqError::Transport(format!("rabbitmq runtime: {error}")))?;
        std::thread::Builder::new()
            .name("brainid-rabbitmq".to_string())
            .spawn(move || {
                runtime.block_on(async move {
                    let mut worker = Worker::new(config);
                    while let Some(command) = async_receiver.recv().await {
                        let Command::Publish {
                            exchange,
                            routing_key,
                            message,
                            mandatory,
                            reply,
                        } = command;
                        let result = worker
                            .publish(&exchange, &routing_key, &message, mandatory)
                            .await;
                        let _ = reply.send(result);
                    }
                });
            })
            .map_err(|error| RabbitMqError::Transport(format!("rabbitmq worker: {error}")))?;
        Ok(Self { sender })
    }

    fn convert_and_send_with_mandatory(
        &self,
        exchange: &str,
        routing_key: &str,
        payload: &str,
        mandatory: bool,
    ) -> Result<(), RabbitMqError> {
        let message = Message::new(
            payload.as_bytes().to_vec(),
            MessageProperties {
                content_type: Some(CONTENT_TYPE_APPLICATION_JSON.to_string()),
                ..MessageProperties::default()
            },
        );
        self.send_with_mandatory(exchange, routing_key, &message, mandatory)
    }

    fn send_with_mandatory(
        &self,
        exchange: &str,
        routing_key: &str,
        message: &Message,
        mandatory: bool,
    ) -> Result<(), RabbitMqError> {
        let (reply, response) = mpsc::sync_channel(1);
        self.sender
            .send(Command::Publish {
                exchange: exchange.to_string(),
                routing_key: routing_key.to_string(),
                message: message.clone(),
                mandatory,
                reply,
            })
            .map_err(|_| RabbitMqError::Transport("rabbitmq worker is unavailable".to_string()))?;
        response
            .recv_timeout(REPLY_TIMEOUT)
            .map_err(|error| match error {
                RecvTimeoutError::Timeout => {
                    RabbitMqError::Transport("rabbitmq publish timed out".to_string())
                }
                RecvTimeoutError::Disconnected => {
                    RabbitMqError::Transport("rabbitmq worker stopped".to_string())
                }
            })?
    }
}

fn bridge_commands(
    receiver: mpsc::Receiver<Command>,
) -> std::io::Result<tokio::sync::mpsc::Receiver<Command>> {
    let (sender, async_receiver) = tokio::sync::mpsc::channel(COMMAND_QUEUE_CAPACITY);
    // Keep blocking channel receives off the lapin runtime so IO and heartbeat tasks run while idle.
    std::thread::Builder::new()
        .name("brainid-rabbitmq-commands".to_string())
        .spawn(move || {
            while let Ok(command) = receiver.recv() {
                if sender.blocking_send(command).is_err() {
                    break;
                }
            }
        })?;
    Ok(async_receiver)
}

impl RabbitTemplate for AmqpRabbitTemplate {
    fn convert_and_send(
        &self,
        exchange: &str,
        routing_key: &str,
        payload: &str,
    ) -> Result<(), RabbitMqError> {
        self.convert_and_send_with_mandatory(exchange, routing_key, payload, true)
    }

    fn convert_and_send_event(
        &self,
        exchange: &str,
        routing_key: &str,
        payload: &str,
    ) -> Result<(), RabbitMqError> {
        self.convert_and_send_with_mandatory(exchange, routing_key, payload, false)
    }

    fn send(
        &self,
        exchange: &str,
        routing_key: &str,
        message: &Message,
    ) -> Result<(), RabbitMqError> {
        self.send_with_mandatory(exchange, routing_key, message, true)
    }
}

struct Worker {
    config: RabbitMqConfig,
    connection: Option<Connection>,
    channel: Option<lapin::Channel>,
}

impl Worker {
    fn new(config: RabbitMqConfig) -> Self {
        Self {
            config,
            connection: None,
            channel: None,
        }
    }

    fn reset(&mut self) {
        self.connection = None;
        self.channel = None;
    }

    async fn connect(&mut self) -> Result<(), RabbitMqError> {
        let uri = self.config.amqp_uri();
        let connected = tokio::time::timeout(CONNECT_TIMEOUT, async {
            let connection = Connection::connect(&uri, ConnectionProperties::default()).await?;
            let channel = connection.create_channel().await?;
            channel
                .exchange_declare(
                    ShortString::from(EVENTS_EXCHANGE),
                    ExchangeKind::Topic,
                    ExchangeDeclareOptions {
                        durable: true,
                        ..ExchangeDeclareOptions::default()
                    },
                    FieldTable::default(),
                )
                .await?;
            channel
                .confirm_select(ConfirmSelectOptions::default())
                .await?;
            Ok::<_, lapin::Error>((connection, channel))
        })
        .await;
        match connected {
            Ok(Ok((connection, channel))) => {
                self.connection = Some(connection);
                self.channel = Some(channel);
                Ok(())
            }
            Ok(Err(error)) => Err(RabbitMqError::Transport(error.to_string())),
            Err(_) => Err(RabbitMqError::Transport(
                "timed out connecting to RabbitMQ".to_string(),
            )),
        }
    }

    async fn ready_channel(&mut self) -> Result<lapin::Channel, RabbitMqError> {
        let connected = self
            .connection
            .as_ref()
            .is_some_and(|connection| connection.status().connected())
            && self
                .channel
                .as_ref()
                .is_some_and(|channel| channel.status().connected());
        if !connected {
            self.reset();
            self.connect().await?;
        }
        self.channel
            .clone()
            .ok_or_else(|| RabbitMqError::Transport("rabbitmq channel is unavailable".to_string()))
    }

    async fn publish(
        &mut self,
        exchange: &str,
        routing_key: &str,
        message: &Message,
        mandatory: bool,
    ) -> Result<(), RabbitMqError> {
        let channel = self.ready_channel().await?;
        let properties = basic_properties(&message.properties);
        let confirmed = tokio::time::timeout(PUBLISH_TIMEOUT, async {
            let confirm = channel
                .basic_publish(
                    ShortString::from(exchange),
                    ShortString::from(routing_key),
                    publish_options(mandatory),
                    &message.body,
                    properties,
                )
                .await?;
            confirm.await
        })
        .await;
        match confirmed {
            Ok(Ok(Confirmation::Ack(None))) | Ok(Ok(Confirmation::NotRequested)) => Ok(()),
            Ok(Ok(Confirmation::Ack(Some(returned)))) => Err(RabbitMqError::Transport(format!(
                "RabbitMQ message was returned: {} {}",
                returned.reply_code, returned.reply_text
            ))),
            Ok(Ok(Confirmation::Nack(_))) => {
                self.reset();
                Err(RabbitMqError::Transport(
                    "RabbitMQ broker rejected the message".to_string(),
                ))
            }
            Ok(Err(error)) => {
                self.reset();
                Err(RabbitMqError::Transport(error.to_string()))
            }
            Err(_) => {
                self.reset();
                Err(RabbitMqError::Transport(
                    "timed out waiting for RabbitMQ publish confirmation".to_string(),
                ))
            }
        }
    }
}

fn basic_properties(properties: &MessageProperties) -> BasicProperties {
    let mut basic = BasicProperties::default().with_delivery_mode(match properties.delivery_mode {
        DeliveryMode::Persistent => 2,
        DeliveryMode::Transient => 1,
    });
    if let Some(content_type) = &properties.content_type {
        basic = basic.with_content_type(content_type.as_str().into());
    }
    if let Some(content_encoding) = &properties.content_encoding {
        basic = basic.with_content_encoding(content_encoding.as_str().into());
    }
    if !properties.headers.is_empty() {
        basic = basic.with_headers(field_table(&properties.headers));
    }
    basic
}

fn publish_options(mandatory: bool) -> BasicPublishOptions {
    BasicPublishOptions {
        mandatory,
        ..BasicPublishOptions::default()
    }
}

fn field_table(headers: &BTreeMap<String, Value>) -> FieldTable {
    let entries: BTreeMap<ShortString, AMQPValue> = headers
        .iter()
        .map(|(key, value)| (ShortString::from(key.as_str()), amqp_value(value)))
        .collect();
    FieldTable::from(entries)
}

fn amqp_value(value: &Value) -> AMQPValue {
    match value {
        Value::Null => AMQPValue::Void,
        Value::Bool(boolean) => AMQPValue::Boolean(*boolean),
        Value::Number(number) => {
            if let Some(value) = number.as_i64() {
                AMQPValue::LongLongInt(value)
            } else if let Some(value) = number.as_u64() {
                match i64::try_from(value) {
                    Ok(value) => AMQPValue::LongLongInt(value),
                    Err(_) => AMQPValue::Double(value as f64),
                }
            } else if let Some(value) = number.as_f64() {
                AMQPValue::Double(value)
            } else {
                AMQPValue::Void
            }
        }
        Value::String(text) => AMQPValue::LongString(text.as_str().into()),
        Value::Array(items) => AMQPValue::FieldArray(FieldArray::from(
            items.iter().map(amqp_value).collect::<Vec<_>>(),
        )),
        Value::Object(object) => {
            let entries: BTreeMap<ShortString, AMQPValue> = object
                .iter()
                .map(|(key, value)| (ShortString::from(key.as_str()), amqp_value(value)))
                .collect();
            AMQPValue::FieldTable(FieldTable::from(entries))
        }
    }
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeMap;

    use serde_json::json;

    use super::{amqp_value, basic_properties, bridge_commands, publish_options};
    use crate::transport::{CONTENT_TYPE_APPLICATION_JSON, DeliveryMode, MessageProperties};
    use lapin::types::AMQPValue;

    #[test]
    fn json_publish_properties_are_persistent_and_declare_the_content_type() {
        let properties = MessageProperties {
            content_type: Some(CONTENT_TYPE_APPLICATION_JSON.to_string()),
            content_encoding: Some("utf-8".to_string()),
            ..MessageProperties::default()
        };
        let basic = basic_properties(&properties);
        assert_eq!(
            basic.content_type().as_ref().map(|value| value.to_string()),
            Some("application/json".to_string())
        );
        assert_eq!(
            basic
                .content_encoding()
                .as_ref()
                .map(|value| value.to_string()),
            Some("utf-8".to_string())
        );
        assert_eq!(basic.delivery_mode(), &Some(2));
    }

    #[test]
    fn transient_messages_use_delivery_mode_one() {
        let properties = MessageProperties {
            delivery_mode: DeliveryMode::Transient,
            ..MessageProperties::default()
        };
        assert_eq!(basic_properties(&properties).delivery_mode(), &Some(1));
    }

    #[test]
    fn internal_publishes_require_mandatory_routing() {
        assert!(publish_options(true).mandatory);
    }

    #[test]
    fn event_publishes_allow_unroutable_messages() {
        assert!(!publish_options(false).mandatory);
    }

    #[test]
    fn command_bridge_does_not_block_the_worker_runtime_when_idle() {
        let (sender, receiver) = std::sync::mpsc::sync_channel(1);
        let mut async_receiver = bridge_commands(receiver).expect("command bridge");
        let runtime = tokio::runtime::Builder::new_current_thread()
            .enable_all()
            .build()
            .expect("runtime");
        runtime.block_on(async move {
            let (ready, ready_receiver) = tokio::sync::oneshot::channel();
            tokio::spawn(async move {
                tokio::task::yield_now().await;
                let _ = ready.send(());
            });
            tokio::select! {
                command = async_receiver.recv() => panic!("unexpected command: {}", command.is_some()),
                result = ready_receiver => result.expect("runtime task should run"),
            }
        });
        drop(sender);
    }

    #[test]
    fn headers_convert_json_values_to_amqp_values() {
        let mut headers = BTreeMap::new();
        headers.insert("retry".to_string(), json!(3));
        headers.insert("flag".to_string(), json!(true));
        headers.insert("text".to_string(), json!("value"));
        headers.insert("nothing".to_string(), json!(null));
        headers.insert("list".to_string(), json!(["a", 1]));
        headers.insert("map".to_string(), json!({"inner": "value"}));
        let properties = MessageProperties {
            headers,
            ..MessageProperties::default()
        };
        let basic = basic_properties(&properties);
        let headers = basic.headers().as_ref().expect("headers are set");
        let inner = headers.inner();
        assert_eq!(inner.get("retry"), Some(&AMQPValue::LongLongInt(3)));
        assert_eq!(inner.get("flag"), Some(&AMQPValue::Boolean(true)));
        assert_eq!(
            inner.get("text"),
            Some(&AMQPValue::LongString("value".into()))
        );
        assert_eq!(inner.get("nothing"), Some(&AMQPValue::Void));
        assert!(matches!(inner.get("list"), Some(AMQPValue::FieldArray(_))));
        assert!(matches!(inner.get("map"), Some(AMQPValue::FieldTable(_))));
    }

    #[test]
    fn unsigned_values_that_do_not_fit_an_i64_use_a_double() {
        let value = amqp_value(&json!(u64::MAX));
        assert!(matches!(value, AMQPValue::Double(_)));
    }
}
