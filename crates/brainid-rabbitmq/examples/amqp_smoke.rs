use std::time::Duration;

use brainid_rabbitmq::amqp::AmqpRabbitTemplate;
use brainid_rabbitmq::config::RabbitMqConfig;
use brainid_rabbitmq::constant::EVENTS_EXCHANGE;
use brainid_rabbitmq::transport::RabbitTemplate;
use lapin::options::{
    BasicAckOptions, BasicGetOptions, ExchangeDeclareOptions, QueueBindOptions,
    QueueDeclareOptions, QueueDeleteOptions,
};
use lapin::types::{FieldTable, ShortString};
use lapin::{Connection, ConnectionProperties, ExchangeKind};

#[tokio::main(flavor = "current_thread")]
async fn main() {
    let config = RabbitMqConfig::from_env_if_configured()
        .expect("valid RabbitMQ config")
        .expect("BRAINID_RABBITMQ_* is not configured");
    let connection = Connection::connect(&config.amqp_uri(), ConnectionProperties::default())
        .await
        .expect("RabbitMQ connection");
    let channel = connection.create_channel().await.expect("RabbitMQ channel");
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
        .await
        .expect("declare events exchange");
    let routing_key = format!("brainid.smoke.{}", std::process::id());
    let queue_name = format!("brainid.smoke.queue.{}", std::process::id());
    channel
        .queue_declare(
            ShortString::from(queue_name.as_str()),
            QueueDeclareOptions {
                exclusive: true,
                auto_delete: true,
                ..QueueDeclareOptions::default()
            },
            FieldTable::default(),
        )
        .await
        .expect("declare smoke queue");
    channel
        .queue_bind(
            ShortString::from(queue_name.as_str()),
            ShortString::from(EVENTS_EXCHANGE),
            ShortString::from(routing_key.as_str()),
            QueueBindOptions::default(),
            FieldTable::default(),
        )
        .await
        .expect("bind smoke queue");
    let template = AmqpRabbitTemplate::connect(config).expect("RabbitMQ template");
    let payload = serde_json::json!({
        "type": "login",
        "receiver": "smoke@example.com",
        "parameter": {"verify_code": "123456"},
        "language": "zh"
    })
    .to_string();
    template
        .convert_and_send(EVENTS_EXCHANGE, &routing_key, &payload)
        .expect("publish smoke message");
    let delivery = tokio::time::timeout(Duration::from_secs(5), async {
        loop {
            if let Some(message) = channel
                .basic_get(
                    ShortString::from(queue_name.as_str()),
                    BasicGetOptions::default(),
                )
                .await
                .expect("basic_get smoke message")
            {
                break message.delivery;
            }
            tokio::time::sleep(Duration::from_millis(50)).await;
        }
    })
    .await
    .expect("smoke message was not delivered");
    assert_eq!(String::from_utf8_lossy(&delivery.data), payload);
    let content_type = delivery
        .properties
        .content_type()
        .as_ref()
        .map(ToString::to_string);
    assert_eq!(content_type.as_deref(), Some("application/json"));
    assert_eq!(delivery.exchange.to_string(), EVENTS_EXCHANGE);
    assert_eq!(delivery.routing_key.as_str(), routing_key);
    channel
        .basic_ack(delivery.delivery_tag, BasicAckOptions::default())
        .await
        .expect("ack smoke message");
    channel
        .queue_delete(
            ShortString::from(queue_name.as_str()),
            QueueDeleteOptions::default(),
        )
        .await
        .expect("delete smoke queue");
    println!(
        "rabbitmq smoke ok: exchange={EVENTS_EXCHANGE} routing_key={routing_key} content_type=application/json bytes={}",
        payload.len()
    );
}
