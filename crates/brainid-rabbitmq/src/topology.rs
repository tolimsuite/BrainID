use std::collections::BTreeMap;

use crate::constant::{
    CONFIG_REFRESH_DEAD_LETTER_QUEUE, CONFIG_REFRESH_DEAD_LETTER_ROUTING_KEY, CONFIG_REFRESH_QUEUE,
    CONFIG_REFRESH_RETRY_QUEUE, CONFIG_REFRESH_ROUTING_KEY, DEAD_LETTER_EXCHANGE, EVENTS_EXCHANGE,
    MAIL_DEAD_LETTER_QUEUE, MAIL_DEAD_LETTER_ROUTING_KEY, MAIL_SEND_QUEUE, MAIL_SEND_RETRY_QUEUE,
    MAIL_SEND_ROUTING_KEY, OUTBOUND_MESSAGE_TTL_MILLIS, RETRY_DELAY_MILLIS,
    SESSION_REVOKED_DEAD_LETTER_QUEUE, SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY,
    SESSION_REVOKED_QUEUE, SESSION_REVOKED_RETRY_QUEUE, SESSION_REVOKED_ROUTING_KEY,
    SMS_DEAD_LETTER_QUEUE, SMS_DEAD_LETTER_ROUTING_KEY, SMS_SEND_QUEUE, SMS_SEND_RETRY_QUEUE,
    SMS_SEND_ROUTING_KEY,
};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ExchangeType {
    Topic,
    Direct,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Exchange {
    pub name: &'static str,
    pub exchange_type: ExchangeType,
    pub durable: bool,
    pub auto_delete: bool,
    pub internal: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ArgumentValue {
    Bool(bool),
    Unsigned(u64),
    Text(&'static str),
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Queue {
    pub name: Option<&'static str>,
    pub durable: bool,
    pub exclusive: bool,
    pub auto_delete: bool,
    pub arguments: BTreeMap<&'static str, ArgumentValue>,
}

impl Queue {
    pub fn argument(&self, key: &str) -> Option<&ArgumentValue> {
        self.arguments.get(key)
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Binding {
    pub destination: Option<&'static str>,
    pub exchange: &'static str,
    pub routing_key: &'static str,
}

#[derive(Debug, Clone, Copy, Default)]
pub struct RabbitMqTopologyConfiguration;

impl RabbitMqTopologyConfiguration {
    pub fn new() -> Self {
        Self
    }

    pub fn events_exchange(&self) -> Exchange {
        Exchange {
            name: EVENTS_EXCHANGE,
            exchange_type: ExchangeType::Topic,
            durable: true,
            auto_delete: false,
            internal: false,
        }
    }

    pub fn dead_letter_exchange(&self) -> Exchange {
        Exchange {
            name: DEAD_LETTER_EXCHANGE,
            exchange_type: ExchangeType::Direct,
            durable: true,
            auto_delete: false,
            internal: false,
        }
    }

    pub fn mail_send_queue(&self) -> Queue {
        outbound_queue(MAIL_SEND_QUEUE, MAIL_DEAD_LETTER_ROUTING_KEY)
    }

    pub fn sms_send_queue(&self) -> Queue {
        outbound_queue(SMS_SEND_QUEUE, SMS_DEAD_LETTER_ROUTING_KEY)
    }

    pub fn mail_dead_letter_queue(&self) -> Queue {
        durable_queue(MAIL_DEAD_LETTER_QUEUE)
    }

    pub fn sms_dead_letter_queue(&self) -> Queue {
        durable_queue(SMS_DEAD_LETTER_QUEUE)
    }

    pub fn mail_send_retry_queue(&self) -> Queue {
        retry_queue(MAIL_SEND_RETRY_QUEUE, MAIL_SEND_QUEUE)
    }

    pub fn sms_send_retry_queue(&self) -> Queue {
        retry_queue(SMS_SEND_RETRY_QUEUE, SMS_SEND_QUEUE)
    }

    pub fn mail_send_binding(&self, queue: &Queue, exchange: &Exchange) -> Binding {
        Binding {
            destination: queue.name,
            exchange: exchange.name,
            routing_key: MAIL_SEND_ROUTING_KEY,
        }
    }

    pub fn sms_send_binding(&self, queue: &Queue, exchange: &Exchange) -> Binding {
        Binding {
            destination: queue.name,
            exchange: exchange.name,
            routing_key: SMS_SEND_ROUTING_KEY,
        }
    }

    pub fn mail_dead_letter_binding(&self, queue: &Queue, exchange: &Exchange) -> Binding {
        Binding {
            destination: queue.name,
            exchange: exchange.name,
            routing_key: MAIL_DEAD_LETTER_ROUTING_KEY,
        }
    }

    pub fn sms_dead_letter_binding(&self, queue: &Queue, exchange: &Exchange) -> Binding {
        Binding {
            destination: queue.name,
            exchange: exchange.name,
            routing_key: SMS_DEAD_LETTER_ROUTING_KEY,
        }
    }

    pub fn config_refresh_queue(&self) -> Queue {
        let mut arguments = BTreeMap::new();
        arguments.insert(
            "x-dead-letter-exchange",
            ArgumentValue::Text(DEAD_LETTER_EXCHANGE),
        );
        arguments.insert(
            "x-dead-letter-routing-key",
            ArgumentValue::Text(CONFIG_REFRESH_DEAD_LETTER_ROUTING_KEY),
        );
        durable_queue_with_arguments(CONFIG_REFRESH_QUEUE, arguments)
    }

    pub fn config_refresh_binding(&self, queue: &Queue, exchange: &Exchange) -> Binding {
        Binding {
            destination: queue.name,
            exchange: exchange.name,
            routing_key: CONFIG_REFRESH_ROUTING_KEY,
        }
    }

    pub fn config_refresh_dead_letter_queue(&self) -> Queue {
        durable_queue(CONFIG_REFRESH_DEAD_LETTER_QUEUE)
    }

    pub fn config_refresh_dead_letter_binding(
        &self,
        queue: &Queue,
        exchange: &Exchange,
    ) -> Binding {
        Binding {
            destination: queue.name,
            exchange: exchange.name,
            routing_key: CONFIG_REFRESH_DEAD_LETTER_ROUTING_KEY,
        }
    }

    pub fn config_refresh_retry_queue(&self) -> Queue {
        retry_queue(CONFIG_REFRESH_RETRY_QUEUE, CONFIG_REFRESH_QUEUE)
    }

    pub fn session_revoked_queue(&self) -> Queue {
        let mut arguments = BTreeMap::new();
        arguments.insert(
            "x-dead-letter-exchange",
            ArgumentValue::Text(DEAD_LETTER_EXCHANGE),
        );
        arguments.insert(
            "x-dead-letter-routing-key",
            ArgumentValue::Text(SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY),
        );
        durable_queue_with_arguments(SESSION_REVOKED_QUEUE, arguments)
    }

    pub fn session_revoked_binding(&self, queue: &Queue, exchange: &Exchange) -> Binding {
        Binding {
            destination: queue.name,
            exchange: exchange.name,
            routing_key: SESSION_REVOKED_ROUTING_KEY,
        }
    }

    pub fn session_revoked_dead_letter_queue(&self) -> Queue {
        durable_queue(SESSION_REVOKED_DEAD_LETTER_QUEUE)
    }

    pub fn session_revoked_dead_letter_binding(
        &self,
        queue: &Queue,
        exchange: &Exchange,
    ) -> Binding {
        Binding {
            destination: queue.name,
            exchange: exchange.name,
            routing_key: SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY,
        }
    }

    pub fn session_revoked_retry_queue(&self) -> Queue {
        let mut arguments = BTreeMap::new();
        arguments.insert("x-message-ttl", ArgumentValue::Unsigned(RETRY_DELAY_MILLIS));
        arguments.insert(
            "x-dead-letter-exchange",
            ArgumentValue::Text(EVENTS_EXCHANGE),
        );
        arguments.insert(
            "x-dead-letter-routing-key",
            ArgumentValue::Text(SESSION_REVOKED_ROUTING_KEY),
        );
        durable_queue_with_arguments(SESSION_REVOKED_RETRY_QUEUE, arguments)
    }
}

fn outbound_queue(queue_name: &'static str, dead_letter_routing_key: &'static str) -> Queue {
    let mut arguments = BTreeMap::new();
    arguments.insert("x-single-active-consumer", ArgumentValue::Bool(true));
    arguments.insert(
        "x-message-ttl",
        ArgumentValue::Unsigned(OUTBOUND_MESSAGE_TTL_MILLIS),
    );
    arguments.insert(
        "x-dead-letter-exchange",
        ArgumentValue::Text(DEAD_LETTER_EXCHANGE),
    );
    arguments.insert(
        "x-dead-letter-routing-key",
        ArgumentValue::Text(dead_letter_routing_key),
    );
    durable_queue_with_arguments(queue_name, arguments)
}

fn retry_queue(queue_name: &'static str, main_queue_name: &'static str) -> Queue {
    let mut arguments = BTreeMap::new();
    arguments.insert("x-message-ttl", ArgumentValue::Unsigned(RETRY_DELAY_MILLIS));
    arguments.insert("x-dead-letter-exchange", ArgumentValue::Text(""));
    arguments.insert(
        "x-dead-letter-routing-key",
        ArgumentValue::Text(main_queue_name),
    );
    durable_queue_with_arguments(queue_name, arguments)
}

fn durable_queue(queue_name: &'static str) -> Queue {
    durable_queue_with_arguments(queue_name, BTreeMap::new())
}

fn durable_queue_with_arguments(
    queue_name: &'static str,
    arguments: BTreeMap<&'static str, ArgumentValue>,
) -> Queue {
    Queue {
        name: Some(queue_name),
        durable: true,
        exclusive: false,
        auto_delete: false,
        arguments,
    }
}

#[cfg(test)]
mod tests {
    use crate::constant::{
        CONFIG_REFRESH_DEAD_LETTER_QUEUE, CONFIG_REFRESH_DEAD_LETTER_ROUTING_KEY,
        CONFIG_REFRESH_QUEUE, CONFIG_REFRESH_RETRY_QUEUE, CONFIG_REFRESH_ROUTING_KEY,
        DEAD_LETTER_EXCHANGE, EVENTS_EXCHANGE, MAIL_DEAD_LETTER_ROUTING_KEY, MAIL_SEND_QUEUE,
        MAIL_SEND_RETRY_QUEUE, MAIL_SEND_ROUTING_KEY, OUTBOUND_MESSAGE_TTL_MILLIS,
        RETRY_DELAY_MILLIS, SESSION_REVOKED_DEAD_LETTER_QUEUE,
        SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY, SESSION_REVOKED_QUEUE,
        SESSION_REVOKED_RETRY_QUEUE, SESSION_REVOKED_ROUTING_KEY, SMS_SEND_QUEUE,
        SMS_SEND_RETRY_QUEUE, SMS_SEND_ROUTING_KEY,
    };

    use super::{ArgumentValue, ExchangeType, RabbitMqTopologyConfiguration};

    fn assert_argument(queue: &super::Queue, key: &str, expected: ArgumentValue) {
        assert_eq!(queue.argument(key), Some(&expected));
    }

    #[test]
    fn outbound_queues_are_durable_paced_and_dead_lettered() {
        let configuration = RabbitMqTopologyConfiguration::new();
        let mail = configuration.mail_send_queue();
        let sms = configuration.sms_send_queue();
        assert_eq!(mail.name, Some(MAIL_SEND_QUEUE));
        assert!(mail.durable);
        assert_argument(&mail, "x-single-active-consumer", ArgumentValue::Bool(true));
        assert_argument(
            &mail,
            "x-message-ttl",
            ArgumentValue::Unsigned(OUTBOUND_MESSAGE_TTL_MILLIS),
        );
        assert_argument(
            &mail,
            "x-dead-letter-exchange",
            ArgumentValue::Text(DEAD_LETTER_EXCHANGE),
        );
        assert_argument(
            &mail,
            "x-dead-letter-routing-key",
            ArgumentValue::Text(MAIL_DEAD_LETTER_ROUTING_KEY),
        );
        assert_eq!(sms.name, Some(SMS_SEND_QUEUE));
        assert!(sms.durable);
    }

    #[test]
    fn outbound_retry_queues_are_durable_and_dead_letter_back_to_main_queues() {
        let configuration = RabbitMqTopologyConfiguration::new();
        let mail_retry = configuration.mail_send_retry_queue();
        let sms_retry = configuration.sms_send_retry_queue();
        assert_eq!(mail_retry.name, Some(MAIL_SEND_RETRY_QUEUE));
        assert!(mail_retry.durable);
        assert_argument(
            &mail_retry,
            "x-message-ttl",
            ArgumentValue::Unsigned(RETRY_DELAY_MILLIS),
        );
        assert_argument(
            &mail_retry,
            "x-dead-letter-exchange",
            ArgumentValue::Text(""),
        );
        assert_argument(
            &mail_retry,
            "x-dead-letter-routing-key",
            ArgumentValue::Text(MAIL_SEND_QUEUE),
        );
        assert_eq!(sms_retry.name, Some(SMS_SEND_RETRY_QUEUE));
        assert!(sms_retry.durable);
        assert_argument(
            &sms_retry,
            "x-dead-letter-routing-key",
            ArgumentValue::Text(SMS_SEND_QUEUE),
        );
    }

    #[test]
    fn session_revocation_queue_dead_letters_to_bound_dlq_and_retry_broadcasts_after_delay() {
        let configuration = RabbitMqTopologyConfiguration::new();
        let source = configuration.session_revoked_queue();
        let dead_letter = configuration.session_revoked_dead_letter_queue();
        let retry = configuration.session_revoked_retry_queue();
        assert_eq!(source.name, Some(SESSION_REVOKED_QUEUE));
        assert!(source.durable);
        assert!(!source.exclusive);
        assert!(!source.auto_delete);
        assert_argument(
            &source,
            "x-dead-letter-exchange",
            ArgumentValue::Text(DEAD_LETTER_EXCHANGE),
        );
        assert_argument(
            &source,
            "x-dead-letter-routing-key",
            ArgumentValue::Text(SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY),
        );
        assert_eq!(dead_letter.name, Some(SESSION_REVOKED_DEAD_LETTER_QUEUE));
        assert!(dead_letter.durable);
        assert_eq!(
            configuration
                .session_revoked_dead_letter_binding(
                    &dead_letter,
                    &configuration.dead_letter_exchange()
                )
                .routing_key,
            SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY
        );
        assert_eq!(retry.name, Some(SESSION_REVOKED_RETRY_QUEUE));
        assert!(retry.durable);
        assert_argument(
            &retry,
            "x-message-ttl",
            ArgumentValue::Unsigned(RETRY_DELAY_MILLIS),
        );
        assert_argument(
            &retry,
            "x-dead-letter-exchange",
            ArgumentValue::Text(EVENTS_EXCHANGE),
        );
        assert_argument(
            &retry,
            "x-dead-letter-routing-key",
            ArgumentValue::Text(SESSION_REVOKED_ROUTING_KEY),
        );
    }

    #[test]
    fn config_refresh_queue_is_durable_named_and_retries_through_dead_letter_queue() {
        let configuration = RabbitMqTopologyConfiguration::new();
        let queue = configuration.config_refresh_queue();
        assert_eq!(queue.name, Some(CONFIG_REFRESH_QUEUE));
        assert!(queue.durable);
        assert!(!queue.exclusive);
        assert!(!queue.auto_delete);
        assert_argument(
            &queue,
            "x-dead-letter-exchange",
            ArgumentValue::Text(DEAD_LETTER_EXCHANGE),
        );
        assert_argument(
            &queue,
            "x-dead-letter-routing-key",
            ArgumentValue::Text(CONFIG_REFRESH_DEAD_LETTER_ROUTING_KEY),
        );
        let dead_letter = configuration.config_refresh_dead_letter_queue();
        assert_eq!(dead_letter.name, Some(CONFIG_REFRESH_DEAD_LETTER_QUEUE));
        assert!(dead_letter.durable);
        assert_eq!(
            configuration
                .config_refresh_dead_letter_binding(
                    &dead_letter,
                    &configuration.dead_letter_exchange()
                )
                .routing_key,
            CONFIG_REFRESH_DEAD_LETTER_ROUTING_KEY
        );
        let retry = configuration.config_refresh_retry_queue();
        assert_eq!(retry.name, Some(CONFIG_REFRESH_RETRY_QUEUE));
        assert!(retry.durable);
        assert_argument(
            &retry,
            "x-message-ttl",
            ArgumentValue::Unsigned(RETRY_DELAY_MILLIS),
        );
        assert_argument(&retry, "x-dead-letter-exchange", ArgumentValue::Text(""));
        assert_argument(
            &retry,
            "x-dead-letter-routing-key",
            ArgumentValue::Text(CONFIG_REFRESH_QUEUE),
        );
    }

    #[test]
    fn outbound_queues_use_their_routing_keys() {
        let configuration = RabbitMqTopologyConfiguration::new();
        let exchange = configuration.events_exchange();
        assert_eq!(exchange.name, EVENTS_EXCHANGE);
        assert_eq!(exchange.exchange_type, ExchangeType::Topic);
        assert!(exchange.durable);
        assert!(!exchange.auto_delete);
        assert_eq!(
            configuration
                .mail_send_binding(&configuration.mail_send_queue(), &exchange)
                .routing_key,
            MAIL_SEND_ROUTING_KEY
        );
        assert_eq!(
            configuration
                .sms_send_binding(&configuration.sms_send_queue(), &exchange)
                .routing_key,
            SMS_SEND_ROUTING_KEY
        );
        assert_eq!(
            configuration
                .config_refresh_binding(&configuration.config_refresh_queue(), &exchange)
                .routing_key,
            CONFIG_REFRESH_ROUTING_KEY
        );
        assert_eq!(
            configuration
                .session_revoked_binding(&configuration.session_revoked_queue(), &exchange)
                .routing_key,
            SESSION_REVOKED_ROUTING_KEY
        );
        let dead_letter = configuration.dead_letter_exchange();
        assert_eq!(dead_letter.name, DEAD_LETTER_EXCHANGE);
        assert_eq!(dead_letter.exchange_type, ExchangeType::Direct);
        assert!(dead_letter.durable);
    }
}
