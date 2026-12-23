use std::sync::Arc;
use std::sync::mpsc::{self, RecvTimeoutError};
use std::time::{Duration, Instant};

use brainid_rabbitmq::amqp::AmqpRabbitTemplate;
use brainid_rabbitmq::config::RabbitMqConfig;
use brainid_rabbitmq::constant::{
    CONFIG_REFRESH_ROUTING_KEY, EVENTS_EXCHANGE, SESSION_REVOKED_ROUTING_KEY,
};
use brainid_rabbitmq::consumer::{ConsumerHandler, ConsumerQueue, ConsumerRuntime};
use brainid_rabbitmq::error::RabbitMqError;
use brainid_rabbitmq::retry::DeadLetterRetryPublisher;
use brainid_rabbitmq::transport::RabbitTemplate;

struct RecordingHandler {
    sender: mpsc::SyncSender<(ConsumerQueue, String)>,
}

impl ConsumerHandler for RecordingHandler {
    fn handle(&self, queue: ConsumerQueue, payload: &str) -> Result<(), RabbitMqError> {
        self.sender
            .send((queue, payload.to_string()))
            .map_err(|error| RabbitMqError::Transport(error.to_string()))
    }
}

fn wait_for(
    receiver: &mpsc::Receiver<(ConsumerQueue, String)>,
    template: &AmqpRabbitTemplate,
    routing_key: &str,
    payload: &str,
    expected: ConsumerQueue,
    expected_fragment: &str,
) {
    let deadline = Instant::now() + Duration::from_secs(20);
    while Instant::now() < deadline {
        template
            .convert_and_send(EVENTS_EXCHANGE, routing_key, payload)
            .expect("publish smoke message");
        loop {
            match receiver.recv_timeout(Duration::from_millis(300)) {
                Ok((queue, body)) if queue == expected && body.contains(expected_fragment) => {
                    return;
                }
                Ok(_) => continue,
                Err(RecvTimeoutError::Timeout) => break,
                Err(RecvTimeoutError::Disconnected) => panic!("consumer handler disconnected"),
            }
        }
    }
    panic!("timed out waiting for {expected:?} message");
}

fn main() {
    tracing_subscriber::fmt().with_env_filter("info").init();
    let config = RabbitMqConfig::from_env_if_configured()
        .expect("valid RabbitMQ config")
        .expect("BRAINID_RABBITMQ_* is not configured");
    let (sender, receiver) = mpsc::sync_channel(32);
    let handler = Arc::new(RecordingHandler { sender });
    let template = AmqpRabbitTemplate::connect(config.clone()).expect("RabbitMQ template");
    ConsumerRuntime::spawn(
        config,
        handler,
        Arc::new(DeadLetterRetryPublisher::new(template.clone())),
    )
    .expect("start consumers");
    wait_for(
        &receiver,
        &template,
        CONFIG_REFRESH_ROUTING_KEY,
        r#"{"beanName":"defaultSecurityFilterChain"}"#,
        ConsumerQueue::ConfigRefresh,
        "defaultSecurityFilterChain",
    );
    wait_for(
        &receiver,
        &template,
        SESSION_REVOKED_ROUTING_KEY,
        r#"{"sid":"smoke-sid"}"#,
        ConsumerQueue::SessionRevoked,
        "smoke-sid",
    );
    println!(
        "rabbitmq consumer smoke ok: queue=configRefreshQueue,sessionRevokedQueue routing_key=brainid.config.refresh,brainid.session.revoked"
    );
}
