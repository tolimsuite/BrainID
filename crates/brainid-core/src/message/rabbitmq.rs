use std::sync::Arc;

use brainid_communal::entity::setting::config::SmsConfig;
use brainid_communal::enums::{Language, MailType, SmsType};
use brainid_communal::message::mail::MailProviderConfig;
use brainid_rabbitmq::amqp::AmqpRabbitTemplate;
use brainid_rabbitmq::config::RabbitMqConfig;
use brainid_rabbitmq::constant::{
    MAIL_SEND_ROUTING_KEY, SESSION_REVOKED_ROUTING_KEY, SMS_SEND_ROUTING_KEY,
};
use brainid_rabbitmq::consumer::{ConsumerHandler, ConsumerQueue, ConsumerRuntime};
use brainid_rabbitmq::error::RabbitMqError;
use brainid_rabbitmq::listener::{
    ConfigRefreshListenerRunner, ConfigRefreshMessageListener, OidcSessionRegistry,
    SessionRegistry as RabbitSessionRegistry, SessionRevokedMessageListener,
};
use brainid_rabbitmq::message::SessionRevokedMessage;
use brainid_rabbitmq::publisher::{BrainIdRabbitMqPublisher, MessagePublisher};
use brainid_rabbitmq::retry::DeadLetterRetryPublisher;
use brainid_support::i18n::Messages;
use chrono::Local;
use serde::{Deserialize, Serialize};
use serde_json::{Map, Value};

pub use brainid_rabbitmq::listener::{ConfigRefreshCallback, ConfigRefreshRegistry, REFRESH_ALL};

use crate::error::CoreError;
use crate::message::MessageParameters;
use crate::message::mail::{MailMessageDelivery, MailPublisher};
use crate::message::msg_variable::{
    CLIENT_DESCRIPTION, CLIENT_NAME, EXPIRE_TIME_KEY, TIME, USER_EMAIL, VERIFY_CODE,
};
use crate::message::sms::{self, SmsMessageDelivery, SmsParameters, SmsPublisher};
use crate::security::session_termination::{SessionRevokedNotifier, hash_session_id};
use crate::setting::SettingRepository;
use crate::setting::message_setting_constants::{MESSAGE_PROVIDER_EMAIL, MESSAGE_SMS_PROVIDER};

const DATE_TIME_FORMAT: &str = "%Y-%m-%d %H:%M:%S";

pub fn publish_mail_event(
    factory: &RabbitMqPublisherFactory,
    event: &MailMsgEvent,
) -> Result<(), CoreError> {
    let payload = serde_json::to_string(event).map_err(CoreError::dependency)?;
    factory
        .message_publisher()
        .publish_json(MAIL_SEND_ROUTING_KEY, &payload)
        .map_err(CoreError::dependency)
}

pub fn publish_sms_event(
    factory: &RabbitMqPublisherFactory,
    event: &SmsMsgEvent,
) -> Result<(), CoreError> {
    let payload = serde_json::to_string(event).map_err(CoreError::dependency)?;
    factory
        .message_publisher()
        .publish_json(SMS_SEND_ROUTING_KEY, &payload)
        .map_err(CoreError::dependency)
}

pub fn publish_config_refresh(
    factory: &RabbitMqPublisherFactory,
    bean_name: &str,
) -> Result<(), CoreError> {
    let message = brainid_rabbitmq::message::ConfigRefreshMessage::new(bean_name);
    let payload = serde_json::to_string(&message).map_err(CoreError::dependency)?;
    factory
        .message_publisher()
        .publish_json(
            brainid_rabbitmq::constant::CONFIG_REFRESH_ROUTING_KEY,
            &payload,
        )
        .map_err(CoreError::dependency)
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct MailMsgEvent {
    #[serde(rename = "type")]
    pub mail_type: MailType,
    pub receiver: String,
    pub parameter: Map<String, Value>,
    #[serde(
        default = "default_mail_language",
        deserialize_with = "deserialize_mail_language"
    )]
    pub language: Language,
}

fn default_mail_language() -> Language {
    Language::Zh
}

fn deserialize_mail_language<'de, D>(deserializer: D) -> Result<Language, D::Error>
where
    D: serde::Deserializer<'de>,
{
    Ok(Option::<Language>::deserialize(deserializer)?.unwrap_or(Language::Zh))
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct SmsMsgEvent {
    #[serde(rename = "type")]
    pub sms_type: SmsType,
    pub parameter: SmsParameters,
}

#[derive(Clone)]
pub struct RabbitMqPublisherFactory {
    publisher: Arc<dyn MessagePublisher + Send + Sync>,
    template: AmqpRabbitTemplate,
    config: RabbitMqConfig,
}

impl RabbitMqPublisherFactory {
    pub fn from_env_if_configured() -> Result<Option<Self>, RabbitMqError> {
        let Some(config) = RabbitMqConfig::from_env_if_configured()? else {
            return Ok(None);
        };
        let template = AmqpRabbitTemplate::connect(config.clone())?;
        Ok(Some(Self {
            publisher: Arc::new(BrainIdRabbitMqPublisher::new(template.clone())),
            template,
            config,
        }))
    }

    pub fn message_publisher(&self) -> Arc<dyn MessagePublisher + Send + Sync> {
        self.publisher.clone()
    }

    pub fn session_revoked_notifier(&self) -> Arc<dyn SessionRevokedNotifier> {
        Arc::new(RabbitMqSessionRevokedNotifier::new(self.publisher.clone()))
    }

    pub fn spawn_consumers(&self, handler: Arc<dyn ConsumerHandler>) -> Result<(), RabbitMqError> {
        let retry_publisher = Arc::new(DeadLetterRetryPublisher::new(self.template.clone()));
        ConsumerRuntime::spawn(self.config.clone(), handler, retry_publisher)
    }

    pub fn mail_publisher(&self, code_valid_time_minutes: Option<i64>) -> Arc<dyn MailPublisher> {
        let publisher = RabbitMqMailPublisher::new(self.publisher.clone());
        let publisher = match code_valid_time_minutes {
            Some(minutes) => publisher.with_code_valid_time_minutes(minutes),
            None => publisher,
        };
        Arc::new(publisher)
    }

    pub fn mail_publisher_with_settings(
        &self,
        code_valid_time_minutes: Option<i64>,
        settings: Arc<dyn SettingRepository>,
    ) -> Arc<dyn MailPublisher> {
        let publisher = RabbitMqMailPublisher::new(self.publisher.clone()).with_settings(settings);
        let publisher = match code_valid_time_minutes {
            Some(minutes) => publisher.with_code_valid_time_minutes(minutes),
            None => publisher,
        };
        Arc::new(publisher)
    }

    pub fn sms_publisher(&self, code_valid_time_minutes: Option<i64>) -> Arc<dyn SmsPublisher> {
        let publisher = RabbitMqSmsPublisher::new(self.publisher.clone());
        let publisher = match code_valid_time_minutes {
            Some(minutes) => publisher.with_code_valid_time_minutes(minutes),
            None => publisher,
        };
        Arc::new(publisher)
    }

    pub fn sms_publisher_with_settings(
        &self,
        code_valid_time_minutes: Option<i64>,
        settings: Arc<dyn SettingRepository>,
    ) -> Arc<dyn SmsPublisher> {
        let publisher = RabbitMqSmsPublisher::new(self.publisher.clone()).with_settings(settings);
        let publisher = match code_valid_time_minutes {
            Some(minutes) => publisher.with_code_valid_time_minutes(minutes),
            None => publisher,
        };
        Arc::new(publisher)
    }
}

pub struct RabbitMqSessionRevokedNotifier {
    publisher: Arc<dyn MessagePublisher + Send + Sync>,
}

impl RabbitMqSessionRevokedNotifier {
    pub fn new(publisher: Arc<dyn MessagePublisher + Send + Sync>) -> Self {
        Self { publisher }
    }
}

impl SessionRevokedNotifier for RabbitMqSessionRevokedNotifier {
    fn publish_session_revoked(&self, session_id: &str) -> Result<(), CoreError> {
        let payload =
            serde_json::to_string(&SessionRevokedMessage::new(hash_session_id(session_id)))
                .map_err(CoreError::dependency)?;
        self.publisher
            .publish_json(SESSION_REVOKED_ROUTING_KEY, &payload)
            .map_err(CoreError::dependency)
    }
}

#[derive(Default)]
pub struct RabbitMqConsumerHandler {
    config_refresh: Option<Arc<dyn ConfigRefreshListenerRunner + Send + Sync>>,
    oidc_session_registry: Option<Arc<dyn OidcSessionRegistry + Send + Sync>>,
    session_registry: Option<Arc<dyn RabbitSessionRegistry + Send + Sync>>,
    mail_delivery: Option<Arc<dyn MailMessageDelivery>>,
    sms_delivery: Option<Arc<dyn SmsMessageDelivery>>,
}

impl RabbitMqConsumerHandler {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn with_config_refresh(
        mut self,
        runner: Arc<dyn ConfigRefreshListenerRunner + Send + Sync>,
    ) -> Self {
        self.config_refresh = Some(runner);
        self
    }

    pub fn with_session_revocation(
        mut self,
        oidc_session_registry: Arc<dyn OidcSessionRegistry + Send + Sync>,
        session_registry: Arc<dyn RabbitSessionRegistry + Send + Sync>,
    ) -> Self {
        self.oidc_session_registry = Some(oidc_session_registry);
        self.session_registry = Some(session_registry);
        self
    }

    pub fn with_mail_delivery(mut self, delivery: Arc<dyn MailMessageDelivery>) -> Self {
        self.mail_delivery = Some(delivery);
        self
    }

    pub fn with_sms_delivery(mut self, delivery: Arc<dyn SmsMessageDelivery>) -> Self {
        self.sms_delivery = Some(delivery);
        self
    }
}

impl ConsumerHandler for RabbitMqConsumerHandler {
    fn handle(&self, queue: ConsumerQueue, payload: &str) -> Result<(), RabbitMqError> {
        match queue {
            ConsumerQueue::ConfigRefresh => match &self.config_refresh {
                Some(runner) => {
                    ConfigRefreshMessageListener::new(runner.as_ref()).on_message(payload)
                }
                None => Err(RabbitMqError::Config(
                    "configuration refresh handler is not registered".to_string(),
                )),
            },
            ConsumerQueue::SessionRevoked => {
                let oidc = self
                    .oidc_session_registry
                    .as_deref()
                    .map(|registry| registry as &dyn OidcSessionRegistry);
                let sessions = self
                    .session_registry
                    .as_deref()
                    .map(|registry| registry as &dyn RabbitSessionRegistry);
                SessionRevokedMessageListener::new(oidc, sessions).on_message(payload)
            }
            ConsumerQueue::MailSend => {
                let event: MailMsgEvent = serde_json::from_str(payload)?;
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.rabbitmq.mail_message_received",
                        &[event.mail_type.code_str().to_string()]
                    )
                );
                match &self.mail_delivery {
                    Some(delivery) => delivery
                        .deliver(event)
                        .map_err(|error| RabbitMqError::Transport(error.to_string())),
                    None => Err(RabbitMqError::Config(
                        "mail delivery handler is not registered".to_string(),
                    )),
                }
            }
            ConsumerQueue::SmsSend => {
                let event: SmsMsgEvent = serde_json::from_str(payload)?;
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.rabbitmq.sms_message_received",
                        &[event.sms_type.code_str().to_string()]
                    )
                );
                match &self.sms_delivery {
                    Some(delivery) => delivery
                        .deliver(event)
                        .map_err(|error| RabbitMqError::Transport(error.to_string())),
                    None => Err(RabbitMqError::Config(
                        "sms delivery handler is not registered".to_string(),
                    )),
                }
            }
            ConsumerQueue::MailDeadLetter
            | ConsumerQueue::SmsDeadLetter
            | ConsumerQueue::SessionRevokedDeadLetter => Err(RabbitMqError::Transport(format!(
                "dead-letter queue {} is handled by the consumer runtime",
                queue.name()
            ))),
        }
    }

    fn handles(&self, queue: ConsumerQueue) -> bool {
        match queue {
            ConsumerQueue::ConfigRefresh => self.config_refresh.is_some(),
            ConsumerQueue::SessionRevoked => {
                self.oidc_session_registry.is_some() && self.session_registry.is_some()
            }
            ConsumerQueue::MailSend => self.mail_delivery.is_some(),
            ConsumerQueue::SmsSend => self.sms_delivery.is_some(),
            ConsumerQueue::MailDeadLetter
            | ConsumerQueue::SmsDeadLetter
            | ConsumerQueue::SessionRevokedDeadLetter => true,
        }
    }
}

pub struct RabbitMqMailPublisher {
    publisher: Arc<dyn MessagePublisher + Send + Sync>,
    code_valid_time_minutes: Option<i64>,
    language: Language,
    settings: Option<Arc<dyn SettingRepository>>,
}

impl RabbitMqMailPublisher {
    pub fn new(publisher: Arc<dyn MessagePublisher + Send + Sync>) -> Self {
        Self {
            publisher,
            code_valid_time_minutes: None,
            language: Language::Zh,
            settings: None,
        }
    }

    pub fn with_code_valid_time_minutes(mut self, minutes: i64) -> Self {
        self.code_valid_time_minutes = Some(minutes);
        self
    }

    pub fn with_settings(mut self, settings: Arc<dyn SettingRepository>) -> Self {
        self.settings = Some(settings);
        self
    }

    fn publish_parameters(
        &self,
        mail_type: MailType,
        receiver: &str,
        mut parameter: Map<String, Value>,
    ) -> Result<(), CoreError> {
        parameter.insert(
            TIME.to_string(),
            Value::String(Local::now().format(DATE_TIME_FORMAT).to_string()),
        );
        parameter.insert(
            CLIENT_NAME.to_string(),
            Value::String("BrainID".to_string()),
        );
        parameter.insert(
            CLIENT_DESCRIPTION.to_string(),
            Value::String(
                "BrainID enterprise identity and access management platform.".to_string(),
            ),
        );
        parameter.insert(USER_EMAIL.to_string(), Value::String(receiver.to_string()));
        let language = match &self.settings {
            Some(settings) => {
                let raw = settings
                    .find_by_name(MESSAGE_PROVIDER_EMAIL)
                    .map_err(CoreError::dependency)?;
                let Some(raw) = raw.filter(|value| !value.trim().is_empty()) else {
                    return Err(CoreError::BrainId(
                        brainid_support::exception::BrainIdException::new(Messages::get0(
                            "error.core.mail.not_configured",
                        )),
                    ));
                };
                let config: MailProviderConfig =
                    serde_json::from_str(&raw).map_err(CoreError::dependency)?;
                crate::message::mail::resolve_language(None, config.language)
            }
            None => self.language,
        };
        let event = MailMsgEvent {
            mail_type,
            receiver: receiver.to_string(),
            parameter,
            language,
        };
        let payload = serde_json::to_string(&event).map_err(CoreError::dependency)?;
        self.publisher
            .publish_json(MAIL_SEND_ROUTING_KEY, &payload)
            .map_err(CoreError::dependency)
    }
}

impl MailPublisher for RabbitMqMailPublisher {
    fn publish(
        &self,
        mail_type: MailType,
        receiver: &str,
        parameters: MessageParameters,
    ) -> Result<(), CoreError> {
        let parameter = parameters
            .into_iter()
            .map(|(key, value)| (key, Value::String(value)))
            .collect();
        self.publish_parameters(mail_type, receiver, parameter)
    }

    fn publish_verify_code(
        &self,
        receiver: &str,
        mail_type: MailType,
        verify_code: &str,
    ) -> Result<(), CoreError> {
        let mut parameter = Map::new();
        parameter.insert(
            VERIFY_CODE.to_string(),
            Value::String(verify_code.to_string()),
        );
        if let Some(minutes) = self.code_valid_time_minutes {
            parameter.insert(EXPIRE_TIME_KEY.to_string(), Value::from(minutes));
        }
        self.publish_parameters(mail_type, receiver, parameter)
    }
}

pub struct RabbitMqSmsPublisher {
    publisher: Arc<dyn MessagePublisher + Send + Sync>,
    code_valid_time_minutes: Option<i64>,
    settings: Option<Arc<dyn SettingRepository>>,
}

impl RabbitMqSmsPublisher {
    pub fn new(publisher: Arc<dyn MessagePublisher + Send + Sync>) -> Self {
        Self {
            publisher,
            code_valid_time_minutes: None,
            settings: None,
        }
    }

    pub fn with_code_valid_time_minutes(mut self, minutes: i64) -> Self {
        self.code_valid_time_minutes = Some(minutes);
        self
    }

    pub fn with_settings(mut self, settings: Arc<dyn SettingRepository>) -> Self {
        self.settings = Some(settings);
        self
    }

    fn send_event(&self, event: &SmsMsgEvent) -> Result<(), CoreError> {
        let payload = serde_json::to_string(event).map_err(CoreError::dependency)?;
        self.publisher
            .publish_json(SMS_SEND_ROUTING_KEY, &payload)
            .map_err(CoreError::dependency)
    }

    fn publish_event(
        &self,
        sms_type: SmsType,
        receiver: &str,
        parameters: SmsParameters,
    ) -> Result<(), CoreError> {
        if let Some(settings) = &self.settings {
            let raw = settings
                .find_by_name(MESSAGE_SMS_PROVIDER)
                .map_err(CoreError::dependency)?;
            let config: SmsConfig = match raw.filter(|value| !value.trim().is_empty()) {
                Some(raw) => serde_json::from_str(&raw).map_err(CoreError::dependency)?,
                None => SmsConfig::default(),
            };
            let Some(event) =
                crate::message::sms::build_sms_event(&config, sms_type, receiver, parameters)?
            else {
                return Ok(());
            };
            return self.send_event(&event);
        }
        if receiver.trim().is_empty() {
            tracing::warn!(
                "{}",
                Messages::get(
                    "log.core.sms.skipped_empty_phone",
                    &[sms_type.code_str().to_string()]
                )
            );
            return Ok(());
        }
        let mut parameters = parameters;
        parameters.insert(sms::PHONE.to_string(), receiver);
        self.send_event(&SmsMsgEvent {
            sms_type,
            parameter: parameters,
        })
    }
}

impl SmsPublisher for RabbitMqSmsPublisher {
    fn publish(
        &self,
        sms_type: SmsType,
        receiver: &str,
        parameters: MessageParameters,
    ) -> Result<(), CoreError> {
        self.publish_event(sms_type, receiver, SmsParameters::from(parameters))
    }

    fn publish_verify_code(
        &self,
        receiver: &str,
        sms_type: SmsType,
        verify_code: &str,
    ) -> Result<(), CoreError> {
        let mut parameters = SmsParameters::new();
        parameters.insert(VERIFY_CODE.to_string(), verify_code.to_string());
        if let Some(minutes) = self.code_valid_time_minutes {
            parameters.insert(EXPIRE_TIME_KEY.to_string(), minutes.to_string());
        }
        self.publish_event(sms_type, receiver, parameters)
    }
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeMap;
    use std::sync::{Arc, Mutex};

    use brainid_communal::enums::{MailType, SmsType};
    use brainid_rabbitmq::consumer::{ConsumerHandler, ConsumerQueue};
    use brainid_rabbitmq::error::RabbitMqError;
    use brainid_rabbitmq::publisher::{BrainIdRabbitMqPublisher, MessagePublisher};
    use brainid_rabbitmq::transport::{Message, RabbitTemplate};
    use brainid_support::enums::BaseEnum;
    use brainid_support::i18n::Messages;
    use serde_json::{Value, json};

    use crate::message::mail::MailPublisher;
    use crate::message::sms::SmsPublisher;
    use crate::setting::message_setting_constants::{MESSAGE_PROVIDER_EMAIL, MESSAGE_SMS_PROVIDER};

    use super::{MailMsgEvent, RabbitMqMailPublisher, RabbitMqSmsPublisher, SmsMsgEvent};

    type Conversions = Arc<Mutex<Vec<(String, String, String)>>>;
    type TestPublisher = Arc<dyn MessagePublisher + Send + Sync>;

    #[derive(Clone)]
    struct RecordingTemplate {
        conversions: Conversions,
    }

    impl RabbitTemplate for RecordingTemplate {
        fn convert_and_send(
            &self,
            exchange: &str,
            routing_key: &str,
            payload: &str,
        ) -> Result<(), RabbitMqError> {
            self.conversions.lock().unwrap().push((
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
    }

    struct FailingTemplate;

    impl RabbitTemplate for FailingTemplate {
        fn convert_and_send(
            &self,
            _exchange: &str,
            _routing_key: &str,
            _payload: &str,
        ) -> Result<(), RabbitMqError> {
            Err(RabbitMqError::Transport("broker unavailable".to_string()))
        }

        fn send(
            &self,
            _exchange: &str,
            _routing_key: &str,
            _message: &Message,
        ) -> Result<(), RabbitMqError> {
            Ok(())
        }
    }

    fn recording_publisher() -> (Conversions, TestPublisher) {
        let conversions = Arc::new(Mutex::new(Vec::new()));
        let template = RecordingTemplate {
            conversions: conversions.clone(),
        };
        let publisher: Arc<dyn MessagePublisher + Send + Sync> =
            Arc::new(BrainIdRabbitMqPublisher::new(template));
        (conversions, publisher)
    }

    struct MemorySettings(BTreeMap<String, String>);

    impl crate::setting::SettingRepository for MemorySettings {
        fn find_by_name(&self, name: &str) -> Result<Option<String>, crate::error::CoreError> {
            Ok(self.0.get(name).cloned())
        }

        fn save(&self, _name: &str, _value: &str) -> Result<(), crate::error::CoreError> {
            Ok(())
        }
    }

    #[test]
    fn mail_publisher_requires_provider_config_and_resolves_configured_language() {
        let (conversions, publisher) = recording_publisher();
        let settings = Arc::new(MemorySettings(BTreeMap::new()));
        let mail = RabbitMqMailPublisher::new(publisher.clone()).with_settings(settings);
        let error = mail
            .publish_verify_code("alice@example.com", MailType::Login, "123456")
            .unwrap_err();
        assert!(
            error
                .to_string()
                .contains(&Messages::get0("error.core.mail.not_configured"))
        );
        assert!(conversions.lock().unwrap().is_empty());

        let config = json!({
            "provider": "customize",
            "smtpUrl": "smtp.example.com",
            "port": 25,
            "safetyType": "none",
            "username": "noreply@example.com",
            "secret": "secret",
            "language": "en"
        })
        .to_string();
        let settings = Arc::new(MemorySettings(BTreeMap::from([(
            MESSAGE_PROVIDER_EMAIL.to_string(),
            config,
        )])));
        let mail = RabbitMqMailPublisher::new(publisher).with_settings(settings);
        mail.publish_verify_code("alice@example.com", MailType::Login, "123456")
            .unwrap();
        let conversions = conversions.lock().unwrap();
        let value: Value = serde_json::from_str(&conversions[0].2).unwrap();
        assert_eq!(value["language"], "en");
    }

    #[test]
    fn sms_publisher_enriches_template_code_and_content_from_settings() {
        let (conversions, publisher) = recording_publisher();
        let config = json!({
            "provider": "aliyun",
            "config": {"provider": "aliyun", "accessKeyId": "ak", "accessKeySecret": "sk", "signName": "BrainID"},
            "templates": [{"type": "login", "code": "SMS_123"}]
        })
        .to_string();
        let settings = Arc::new(MemorySettings(BTreeMap::from([(
            MESSAGE_SMS_PROVIDER.to_string(),
            config,
        )])));
        let sms = RabbitMqSmsPublisher::new(publisher.clone())
            .with_code_valid_time_minutes(5)
            .with_settings(settings);
        sms.publish_verify_code("13800138000", SmsType::Login, "123456")
            .unwrap();
        let conversions = conversions.lock().unwrap();
        let value: Value = serde_json::from_str(&conversions[0].2).unwrap();
        assert_eq!(value["parameter"]["template_code"], "SMS_123");
        assert_eq!(value["parameter"]["phone"], "13800138000");
        let content: Value =
            serde_json::from_str(value["parameter"]["content"].as_str().unwrap()).unwrap();
        assert_eq!(content["verify_code"], "123456");
        assert_eq!(content["template_code"], "SMS_123");
        assert_eq!(content["phone"], "13800138000");

        let empty_settings = Arc::new(MemorySettings(BTreeMap::new()));
        let sms = RabbitMqSmsPublisher::new(publisher).with_settings(empty_settings);
        let error = sms
            .publish_verify_code("13800138000", SmsType::Login, "123456")
            .unwrap_err();
        assert!(
            error.to_string().contains(
                &Messages::get0("error.core.sms.template_not_configured")
                    .replace("{0}", &SmsType::Login.desc())
            )
        );
    }

    #[test]
    fn mail_verify_code_publishes_the_legacy_event_json_to_mail_send_key() {
        let (conversions, publisher) = recording_publisher();
        let mail = RabbitMqMailPublisher::new(publisher).with_code_valid_time_minutes(5);
        mail.publish_verify_code("alice@example.com", MailType::Login, "123456")
            .unwrap();
        let conversions = conversions.lock().unwrap();
        assert_eq!(conversions.len(), 1);
        let (exchange, routing_key, payload) = &conversions[0];
        assert_eq!(exchange, "brainid.events");
        assert_eq!(routing_key, "brainid.mail.send");
        let value: Value = serde_json::from_str(payload).unwrap();
        let object = value.as_object().unwrap();
        assert_eq!(object.len(), 4);
        assert_eq!(value["type"], "login");
        assert_eq!(value["receiver"], "alice@example.com");
        assert_eq!(value["language"], "zh");
        let parameter = value["parameter"].as_object().unwrap();
        assert_eq!(parameter["verify_code"], "123456");
        assert_eq!(parameter["expire_time"], 5);
        assert_eq!(parameter["user_email"], "alice@example.com");
        assert_eq!(parameter["client_name"], "BrainID");
        assert_eq!(
            parameter["client_description"],
            "BrainID enterprise identity and access management platform."
        );
        assert_eq!(
            parameter["time"].as_str().unwrap().len(),
            "2026-12-22 12:34:56".len()
        );
        let decoded: MailMsgEvent = serde_json::from_str(payload).unwrap();
        assert_eq!(decoded.mail_type, MailType::Login);
        assert_eq!(decoded.receiver, "alice@example.com");
    }

    #[test]
    fn mail_publish_keeps_caller_parameters() {
        let (conversions, publisher) = recording_publisher();
        let mail = RabbitMqMailPublisher::new(publisher);
        let mut parameters = BTreeMap::new();
        parameters.insert("expire_days".to_string(), "3".to_string());
        mail.publish(
            MailType::PasswordSoonExpiredRemind,
            "bob@example.com",
            parameters,
        )
        .unwrap();
        let conversions = conversions.lock().unwrap();
        let value: Value = serde_json::from_str(&conversions[0].2).unwrap();
        assert_eq!(value["type"], "password_soon_expired_remind");
        assert_eq!(value["parameter"]["expire_days"], "3");
        assert!(value["parameter"].get("verify_code").is_none());
        assert!(value["parameter"].get("expire_time").is_none());
    }

    #[test]
    fn sms_verify_code_publishes_phone_and_expire_time_to_sms_send_key() {
        let (conversions, publisher) = recording_publisher();
        let sms = RabbitMqSmsPublisher::new(publisher).with_code_valid_time_minutes(5);
        sms.publish_verify_code("13800138000", SmsType::Login, "123456")
            .unwrap();
        let conversions = conversions.lock().unwrap();
        assert_eq!(conversions.len(), 1);
        let (exchange, routing_key, payload) = &conversions[0];
        assert_eq!(exchange, "brainid.events");
        assert_eq!(routing_key, "brainid.sms.send");
        let value: Value = serde_json::from_str(payload).unwrap();
        let object = value.as_object().unwrap();
        assert_eq!(object.len(), 2);
        assert_eq!(value["type"], "login");
        assert_eq!(value["parameter"]["verify_code"], "123456");
        assert_eq!(value["parameter"]["expire_time"], "5");
        assert_eq!(value["parameter"]["phone"], "13800138000");
        let decoded: SmsMsgEvent = serde_json::from_str(payload).unwrap();
        assert_eq!(decoded.sms_type, SmsType::Login);
        assert_eq!(decoded.parameter.get("phone").unwrap(), "13800138000");
        let verify_index = payload.find("\"verify_code\"").unwrap();
        let expire_index = payload.find("\"expire_time\"").unwrap();
        let phone_index = payload.find("\"phone\"").unwrap();
        assert!(verify_index < expire_index);
        assert!(expire_index < phone_index);
    }

    #[test]
    fn sms_publish_keeps_caller_parameters_and_adds_phone() {
        let (conversions, publisher) = recording_publisher();
        let sms = RabbitMqSmsPublisher::new(publisher);
        let mut parameters = BTreeMap::new();
        parameters.insert("expire_days".to_string(), "3".to_string());
        sms.publish(
            SmsType::PasswordSoonExpiredRemind,
            "13800138000",
            parameters,
        )
        .unwrap();
        let conversions = conversions.lock().unwrap();
        let value: Value = serde_json::from_str(&conversions[0].2).unwrap();
        assert_eq!(value["type"], "password_soon_expired_remind");
        assert_eq!(value["parameter"]["expire_days"], "3");
        assert_eq!(value["parameter"]["phone"], "13800138000");
        assert!(value["parameter"].get("verify_code").is_none());
    }

    #[test]
    fn transport_errors_are_propagated_to_mail_and_sms_publishers() {
        let publisher: Arc<dyn MessagePublisher + Send + Sync> =
            Arc::new(BrainIdRabbitMqPublisher::new(FailingTemplate));
        let mail = RabbitMqMailPublisher::new(publisher.clone());
        let error = mail
            .publish_verify_code("alice@example.com", MailType::Login, "123456")
            .unwrap_err();
        assert!(error.to_string().contains("broker unavailable"));
        let sms = RabbitMqSmsPublisher::new(publisher);
        let error = sms
            .publish_verify_code("13800138000", SmsType::Login, "123456")
            .unwrap_err();
        assert!(error.to_string().contains("broker unavailable"));
    }

    #[test]
    fn mail_event_serialization_matches_the_legacy_shape() {
        let event = MailMsgEvent {
            mail_type: MailType::Login,
            receiver: "alice@example.com".to_string(),
            parameter: json!({"verify_code": "123456", "expire_time": 5})
                .as_object()
                .unwrap()
                .clone(),
            language: brainid_communal::enums::Language::Zh,
        };
        let value = serde_json::to_value(&event).unwrap();
        assert_eq!(value["type"], "login");
        assert_eq!(value["language"], "zh");
        assert_eq!(
            serde_json::from_value::<MailMsgEvent>(value).unwrap(),
            event
        );
    }

    #[test]
    fn mail_event_language_defaults_to_chinese_when_absent_or_null() {
        let absent: MailMsgEvent = serde_json::from_str(
            r#"{"type":"login","receiver":"alice@example.com","parameter":{}}"#,
        )
        .unwrap();
        assert_eq!(absent.language, brainid_communal::enums::Language::Zh);
        let null: MailMsgEvent = serde_json::from_str(
            r#"{"type":"login","receiver":"alice@example.com","parameter":{},"language":null}"#,
        )
        .unwrap();
        assert_eq!(null.language, brainid_communal::enums::Language::Zh);
    }

    #[derive(Default)]
    struct RecordingRefreshRunner {
        bean_names: Mutex<Vec<String>>,
    }

    impl brainid_rabbitmq::listener::ConfigRefreshListenerRunner for RecordingRefreshRunner {
        fn refresh(&self, bean_name: &str) -> Result<(), RabbitMqError> {
            self.bean_names.lock().unwrap().push(bean_name.to_string());
            Ok(())
        }
    }

    #[test]
    fn consumer_handler_refreshes_config_through_the_registered_runner() {
        let runner = Arc::new(RecordingRefreshRunner::default());
        let handler = super::RabbitMqConsumerHandler::new().with_config_refresh(runner.clone());
        ConsumerHandler::handle(
            &handler,
            ConsumerQueue::ConfigRefresh,
            r#"{"beanName":"defaultSecurityFilterChain"}"#,
        )
        .unwrap();
        assert_eq!(
            runner.bean_names.lock().unwrap().as_slice(),
            &["defaultSecurityFilterChain".to_string()]
        );
        assert!(
            brainid_rabbitmq::consumer::ConsumerHandler::handle(
                &handler,
                ConsumerQueue::ConfigRefresh,
                "not-json"
            )
            .is_err()
        );
    }

    #[derive(Default)]
    struct RecordingOidcRegistry {
        removed: Mutex<Vec<String>>,
    }

    impl brainid_rabbitmq::listener::OidcSessionRegistry for RecordingOidcRegistry {
        fn remove_by_provider_session_id(
            &self,
            sid: &str,
        ) -> Result<Vec<brainid_rabbitmq::listener::OidcSessionInformation>, RabbitMqError>
        {
            self.removed.lock().unwrap().push(sid.to_string());
            Ok(vec![
                brainid_rabbitmq::listener::OidcSessionInformation::new("client-session-1"),
            ])
        }
    }

    #[derive(Default)]
    struct RecordingSessionRegistry {
        removed: Mutex<Vec<String>>,
    }

    impl brainid_rabbitmq::listener::SessionRegistry for RecordingSessionRegistry {
        fn remove_session_information(&self, session_id: &str) -> Result<(), RabbitMqError> {
            self.removed.lock().unwrap().push(session_id.to_string());
            Ok(())
        }
    }

    #[test]
    fn consumer_handler_dispatches_session_revocation_to_registries() {
        let oidc = Arc::new(RecordingOidcRegistry::default());
        let sessions = Arc::new(RecordingSessionRegistry::default());
        let handler = super::RabbitMqConsumerHandler::new()
            .with_session_revocation(oidc.clone(), sessions.clone());
        assert!(handler.handles(ConsumerQueue::SessionRevoked));
        ConsumerHandler::handle(
            &handler,
            ConsumerQueue::SessionRevoked,
            r#"{"sid":"sid-hash"}"#,
        )
        .unwrap();
        assert_eq!(oidc.removed.lock().unwrap().as_slice(), &["sid-hash"]);
        assert_eq!(
            sessions.removed.lock().unwrap().as_slice(),
            &["client-session-1"]
        );
    }

    #[test]
    fn consumer_handler_reports_missing_handlers_instead_of_acknowledging_messages() {
        let handler = super::RabbitMqConsumerHandler::new();
        assert!(!handler.handles(ConsumerQueue::ConfigRefresh));
        assert!(!handler.handles(ConsumerQueue::SessionRevoked));
        assert!(!handler.handles(ConsumerQueue::MailSend));
        assert!(!handler.handles(ConsumerQueue::SmsSend));
        assert!(
            ConsumerHandler::handle(
                &handler,
                ConsumerQueue::ConfigRefresh,
                r#"{"beanName":"geoLocation"}"#,
            )
            .is_err()
        );
        assert!(
            ConsumerHandler::handle(
                &handler,
                ConsumerQueue::SessionRevoked,
                r#"{"sid":"sid-hash"}"#,
            )
            .is_err()
        );
        assert!(
            ConsumerHandler::handle(
                &handler,
                ConsumerQueue::MailSend,
                r#"{"type":"login","receiver":"alice@example.com","parameter":{},"language":"zh"}"#,
            )
            .is_err()
        );
        assert!(
            ConsumerHandler::handle(
                &handler,
                ConsumerQueue::SmsSend,
                r#"{"type":"login","parameter":{"phone":"13800138000"}}"#,
            )
            .is_err()
        );
        assert!(ConsumerHandler::handle(&handler, ConsumerQueue::MailSend, "not-json",).is_err());
        assert!(ConsumerHandler::handle(&handler, ConsumerQueue::MailDeadLetter, "{}",).is_err());
    }

    #[test]
    fn consumer_handler_advertises_only_configured_queues() {
        let handler = super::RabbitMqConsumerHandler::new()
            .with_config_refresh(Arc::new(RecordingRefreshRunner::default()));
        assert!(handler.handles(ConsumerQueue::ConfigRefresh));
        assert!(!handler.handles(ConsumerQueue::SessionRevoked));
        assert!(!handler.handles(ConsumerQueue::MailSend));
        assert!(!handler.handles(ConsumerQueue::SmsSend));
    }

    struct RecordingMailDelivery {
        delivered: Mutex<Vec<MailMsgEvent>>,
        fail: bool,
    }

    impl crate::message::mail::MailMessageDelivery for RecordingMailDelivery {
        fn deliver(&self, event: MailMsgEvent) -> Result<(), crate::error::CoreError> {
            self.delivered.lock().unwrap().push(event);
            if self.fail {
                return Err(crate::error::CoreError::Message(
                    "smtp unavailable".to_string(),
                ));
            }
            Ok(())
        }
    }

    #[test]
    fn consumer_handler_delivers_mail_events_through_the_registered_delivery() {
        let delivery = Arc::new(RecordingMailDelivery {
            delivered: Mutex::new(Vec::new()),
            fail: false,
        });
        let handler = super::RabbitMqConsumerHandler::new().with_mail_delivery(delivery.clone());
        ConsumerHandler::handle(
            &handler,
            ConsumerQueue::MailSend,
            r#"{"type":"login","receiver":"alice@example.com","parameter":{"verify_code":"123456"},"language":"zh"}"#,
        )
        .unwrap();
        let delivered = delivery.delivered.lock().unwrap();
        assert_eq!(delivered.len(), 1);
        assert_eq!(delivered[0].receiver, "alice@example.com");
        assert_eq!(delivered[0].parameter["verify_code"], "123456");
    }

    #[test]
    fn consumer_handler_reports_mail_delivery_failures_for_dead_lettering() {
        let handler = super::RabbitMqConsumerHandler::new().with_mail_delivery(Arc::new(
            RecordingMailDelivery {
                delivered: Mutex::new(Vec::new()),
                fail: true,
            },
        ));
        let failure = ConsumerHandler::handle(
            &handler,
            ConsumerQueue::MailSend,
            r#"{"type":"login","receiver":"alice@example.com","parameter":{},"language":"zh"}"#,
        )
        .unwrap_err();
        assert!(failure.to_string().contains("smtp unavailable"));
    }

    struct RecordingSmsDelivery {
        delivered: Mutex<Vec<SmsMsgEvent>>,
        fail: bool,
    }

    impl crate::message::sms::SmsMessageDelivery for RecordingSmsDelivery {
        fn deliver(&self, event: SmsMsgEvent) -> Result<(), crate::error::CoreError> {
            self.delivered.lock().unwrap().push(event);
            if self.fail {
                return Err(crate::error::CoreError::Message(
                    "sms provider unavailable".to_string(),
                ));
            }
            Ok(())
        }
    }

    #[test]
    fn consumer_handler_delivers_sms_events_through_the_registered_delivery() {
        let delivery = Arc::new(RecordingSmsDelivery {
            delivered: Mutex::new(Vec::new()),
            fail: false,
        });
        let handler = super::RabbitMqConsumerHandler::new().with_sms_delivery(delivery.clone());
        ConsumerHandler::handle(
            &handler,
            ConsumerQueue::SmsSend,
            r#"{"type":"login","parameter":{"phone":"13800138000","verify_code":"123456"}}"#,
        )
        .unwrap();
        let delivered = delivery.delivered.lock().unwrap();
        assert_eq!(delivered.len(), 1);
        assert_eq!(delivered[0].sms_type, SmsType::Login);
        assert_eq!(
            delivered[0].parameter.get("phone").map(String::as_str),
            Some("13800138000")
        );
    }

    #[test]
    fn consumer_handler_reports_sms_delivery_failures_for_dead_lettering() {
        let handler = super::RabbitMqConsumerHandler::new().with_sms_delivery(Arc::new(
            RecordingSmsDelivery {
                delivered: Mutex::new(Vec::new()),
                fail: true,
            },
        ));
        let failure = ConsumerHandler::handle(
            &handler,
            ConsumerQueue::SmsSend,
            r#"{"type":"login","parameter":{"phone":"13800138000"}}"#,
        )
        .unwrap_err();
        assert!(failure.to_string().contains("sms provider unavailable"));
    }

    #[test]
    fn session_revoked_notifier_publishes_the_hash_to_the_events_exchange() {
        let (conversions, publisher) = recording_publisher();
        let notifier = super::RabbitMqSessionRevokedNotifier::new(publisher);
        crate::security::session_termination::SessionRevokedNotifier::publish_session_revoked(
            &notifier,
            "session-1",
        )
        .unwrap();
        let conversions = conversions.lock().unwrap();
        assert_eq!(conversions.len(), 1);
        assert_eq!(conversions[0].0, "brainid.events");
        assert_eq!(conversions[0].1, "brainid.session.revoked");
        let payload: Value = serde_json::from_str(&conversions[0].2).unwrap();
        assert_eq!(
            payload["sid"],
            crate::security::session_termination::hash_session_id("session-1")
        );
    }
}
