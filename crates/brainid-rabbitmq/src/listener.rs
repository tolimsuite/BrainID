use std::collections::HashMap;
use std::sync::{Arc, Mutex};

use brainid_support::i18n::Messages;
use serde::{Deserialize, Serialize};
use tracing::error;

use crate::constant::{CONFIG_REFRESH_ROUTING_KEY, SESSION_REVOKED_RETRY_QUEUE};
use crate::error::RabbitMqError;
use crate::message::{ConfigRefreshMessage, SessionRevokedMessage};
use crate::publisher::MessagePublisher;
use crate::retry::RetryPublisher;
use crate::transport::Message;

pub trait ConfigRefreshListenerRunner {
    fn refresh(&self, bean_name: &str) -> Result<(), RabbitMqError>;
}

pub const REFRESH_ALL: &str = "__REFRESH_ALL__";

pub type ConfigRefreshCallback = Arc<dyn Fn() -> Result<(), RabbitMqError> + Send + Sync>;

#[derive(Default)]
struct ConfigRefreshRegistryState {
    callbacks: Vec<ConfigRefreshCallback>,
    named: HashMap<String, Vec<usize>>,
    all: Vec<usize>,
}

#[derive(Default)]
pub struct ConfigRefreshRegistry {
    state: Mutex<ConfigRefreshRegistryState>,
}

impl ConfigRefreshRegistry {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn register(&self, bean_name: impl Into<String>, callback: ConfigRefreshCallback) {
        self.register_for_names([bean_name.into()], callback);
    }

    pub fn register_for_names<I, S>(&self, bean_names: I, callback: ConfigRefreshCallback)
    where
        I: IntoIterator<Item = S>,
        S: Into<String>,
    {
        let mut state = self.lock_state();
        let index = state.callbacks.len();
        state.callbacks.push(callback);
        for bean_name in bean_names {
            state.named.entry(bean_name.into()).or_default().push(index);
        }
    }

    pub fn register_all(&self, callback: ConfigRefreshCallback) {
        let mut state = self.lock_state();
        let index = state.callbacks.len();
        state.callbacks.push(callback);
        state.all.push(index);
    }

    fn lock_state(&self) -> std::sync::MutexGuard<'_, ConfigRefreshRegistryState> {
        // The registry only holds callbacks/index maps; a poisoned lock can be
        // recovered without violating invariants instead of crashing the consumer.
        self.state
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
    }
}

impl ConfigRefreshListenerRunner for ConfigRefreshRegistry {
    fn refresh(&self, bean_name: &str) -> Result<(), RabbitMqError> {
        tracing::info!("{}", Messages::get0("log.support.config.refresh"));
        let callbacks = {
            let state = self.lock_state();
            let mut indices = if bean_name == REFRESH_ALL {
                let mut indices = state.all.clone();
                for list in state.named.values() {
                    indices.extend(list.iter().copied());
                }
                indices
            } else {
                state.named.get(bean_name).cloned().unwrap_or_default()
            };
            indices.sort_unstable();
            indices.dedup();
            indices
                .into_iter()
                .map(|index| state.callbacks[index].clone())
                .collect::<Vec<_>>()
        };
        for callback in callbacks {
            callback()?;
        }
        Ok(())
    }
}

impl<T: ConfigRefreshListenerRunner + ?Sized> ConfigRefreshListenerRunner for &T {
    fn refresh(&self, bean_name: &str) -> Result<(), RabbitMqError> {
        (**self).refresh(bean_name)
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ConfigRefreshRequest {
    pub bean_name: String,
}

impl ConfigRefreshRequest {
    pub fn new(bean_name: impl Into<String>) -> Self {
        Self {
            bean_name: bean_name.into(),
        }
    }
}

pub struct ConfigRefreshRequestEventListener<P> {
    publisher: P,
}

impl<P: MessagePublisher> ConfigRefreshRequestEventListener<P> {
    pub fn new(publisher: P) -> Self {
        Self { publisher }
    }

    pub fn on_config_refresh_request(
        &self,
        request: &ConfigRefreshRequest,
    ) -> Result<(), RabbitMqError> {
        let message = ConfigRefreshMessage::new(request.bean_name.clone());
        let payload = serde_json::to_string(&message)?;
        self.publisher
            .publish_json(CONFIG_REFRESH_ROUTING_KEY, &payload)
    }
}

pub struct ConfigRefreshMessageListener<R> {
    runner: R,
}

impl<R: ConfigRefreshListenerRunner> ConfigRefreshMessageListener<R> {
    pub fn new(runner: R) -> Self {
        Self { runner }
    }

    pub fn on_message(&self, payload: &str) -> Result<(), RabbitMqError> {
        let message: ConfigRefreshMessage = serde_json::from_str(payload)?;
        self.runner.refresh(&message.bean_name)
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct OidcSessionInformation {
    pub session_id: String,
}

impl OidcSessionInformation {
    pub fn new(session_id: impl Into<String>) -> Self {
        Self {
            session_id: session_id.into(),
        }
    }
}

pub trait OidcSessionRegistry {
    fn remove_by_provider_session_id(
        &self,
        sid: &str,
    ) -> Result<Vec<OidcSessionInformation>, RabbitMqError>;
}

impl<T: OidcSessionRegistry + ?Sized> OidcSessionRegistry for &T {
    fn remove_by_provider_session_id(
        &self,
        sid: &str,
    ) -> Result<Vec<OidcSessionInformation>, RabbitMqError> {
        (**self).remove_by_provider_session_id(sid)
    }
}

pub trait SessionRegistry {
    fn remove_session_information(&self, session_id: &str) -> Result<(), RabbitMqError>;
}

impl<T: SessionRegistry + ?Sized> SessionRegistry for &T {
    fn remove_session_information(&self, session_id: &str) -> Result<(), RabbitMqError> {
        (**self).remove_session_information(session_id)
    }
}

pub struct SessionRevokedMessageListener<'a> {
    oidc_session_registry: Option<&'a dyn OidcSessionRegistry>,
    session_registry: Option<&'a dyn SessionRegistry>,
}

impl<'a> SessionRevokedMessageListener<'a> {
    pub fn new(
        oidc_session_registry: Option<&'a dyn OidcSessionRegistry>,
        session_registry: Option<&'a dyn SessionRegistry>,
    ) -> Self {
        Self {
            oidc_session_registry,
            session_registry,
        }
    }

    pub fn on_message(&self, payload: &str) -> Result<(), RabbitMqError> {
        let message: SessionRevokedMessage = serde_json::from_str(payload)?;
        let (Some(oidc_session_registry), Some(session_registry)) =
            (self.oidc_session_registry, self.session_registry)
        else {
            return Err(RabbitMqError::Config(
                "session revocation registries are not configured".to_string(),
            ));
        };
        let removed = match oidc_session_registry.remove_by_provider_session_id(&message.sid) {
            Ok(removed) => removed,
            Err(error) => {
                error!(
                    error = %error,
                    "{}",
                    Messages::get0("log.rabbitmq.session_revoke_failed")
                );
                return Err(error);
            }
        };
        for session in removed {
            session_registry.remove_session_information(&session.session_id)?;
        }
        Ok(())
    }
}

pub trait DeliveryChannel {
    fn basic_ack(&self, delivery_tag: u64, multiple: bool) -> Result<(), RabbitMqError>;

    fn basic_nack(
        &self,
        delivery_tag: u64,
        multiple: bool,
        requeue: bool,
    ) -> Result<(), RabbitMqError>;
}

pub struct SessionRevokedDeadLetterQueueListener<R> {
    dead_letter_retry_publisher: R,
}

impl<R: RetryPublisher> SessionRevokedDeadLetterQueueListener<R> {
    pub fn new(dead_letter_retry_publisher: R) -> Self {
        Self {
            dead_letter_retry_publisher,
        }
    }

    pub fn on_message(
        &self,
        message: &Message,
        channel: &dyn DeliveryChannel,
    ) -> Result<(), RabbitMqError> {
        let delivery_tag = message.properties.delivery_tag;
        let retried = match self
            .dead_letter_retry_publisher
            .publish_to_retry_queue(message, SESSION_REVOKED_RETRY_QUEUE)
        {
            Ok(retried) => retried,
            Err(error) => {
                error!(
                    error = %error,
                    "{}",
                    Messages::get0("log.rabbitmq.session_revoke_retry_publish_failed")
                );
                channel.basic_nack(delivery_tag, false, true)?;
                return Ok(());
            }
        };
        if !retried {
            error!(
                "{}",
                Messages::get0("log.rabbitmq.session_revoke_retry_exhausted")
            );
        }
        channel.basic_ack(delivery_tag, false)?;
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use std::cell::RefCell;

    use crate::constant::{
        CONFIG_REFRESH_ROUTING_KEY, MAX_RETRY_COUNT, RETRY_COUNT_HEADER,
        SESSION_REVOKED_RETRY_QUEUE,
    };
    use crate::error::RabbitMqError;
    use crate::message::ConfigRefreshMessage;
    use crate::publisher::MessagePublisher;
    use crate::retry::DeadLetterRetryPublisher;
    use crate::transport::{
        CONTENT_TYPE_TEXT_PLAIN, DeliveryMode, Message, MessageProperties, RabbitTemplate,
    };

    use super::{
        ConfigRefreshListenerRunner, ConfigRefreshMessageListener, ConfigRefreshRegistry,
        ConfigRefreshRequest, ConfigRefreshRequestEventListener, DeliveryChannel,
        OidcSessionInformation, OidcSessionRegistry, REFRESH_ALL, SessionRegistry,
        SessionRevokedDeadLetterQueueListener, SessionRevokedMessageListener,
    };

    #[derive(Default)]
    struct RecordingPublisher {
        calls: RefCell<Vec<(String, String)>>,
    }

    impl MessagePublisher for RecordingPublisher {
        fn publish_json(&self, routing_key: &str, payload_json: &str) -> Result<(), RabbitMqError> {
            self.calls
                .borrow_mut()
                .push((routing_key.to_string(), payload_json.to_string()));
            Ok(())
        }
    }

    #[test]
    fn publishes_config_refresh_requests_to_rabbitmq() {
        let publisher = RecordingPublisher::default();
        let listener = ConfigRefreshRequestEventListener::new(&publisher);
        listener
            .on_config_refresh_request(&ConfigRefreshRequest::new("defaultSecurityFilterChain"))
            .unwrap();
        let calls = publisher.calls.borrow();
        assert_eq!(
            calls.as_slice(),
            &[(
                CONFIG_REFRESH_ROUTING_KEY.to_string(),
                serde_json::to_string(&ConfigRefreshMessage::new("defaultSecurityFilterChain"))
                    .unwrap(),
            )]
        );
        assert_eq!(calls[0].1, r#"{"beanName":"defaultSecurityFilterChain"}"#);
    }

    #[derive(Default)]
    struct RecordingRunner {
        bean_names: RefCell<Vec<String>>,
    }

    impl ConfigRefreshListenerRunner for RecordingRunner {
        fn refresh(&self, bean_name: &str) -> Result<(), RabbitMqError> {
            self.bean_names.borrow_mut().push(bean_name.to_string());
            Ok(())
        }
    }

    #[test]
    fn refreshes_the_configured_bean_when_a_content_message_arrives() {
        let runner = RecordingRunner::default();
        let listener = ConfigRefreshMessageListener::new(&runner);
        listener
            .on_message(r#"{"beanName":"defaultSecurityFilterChain"}"#)
            .unwrap();
        assert_eq!(
            runner.bean_names.borrow().as_slice(),
            &["defaultSecurityFilterChain".to_string()]
        );
        assert!(listener.on_message("not-json").is_err());
    }

    #[test]
    fn refresh_registry_dispatches_named_and_all_callbacks_once_per_registration() {
        let registry = ConfigRefreshRegistry::new();
        let calls = std::sync::Arc::new(std::sync::Mutex::new(Vec::new()));
        let named = {
            let calls = calls.clone();
            std::sync::Arc::new(move || {
                calls.lock().unwrap().push("named");
                Ok(())
            })
        };
        registry.register_for_names(["defaultSecurityFilterChain", "geoLocation"], named);
        let mail = {
            let calls = calls.clone();
            std::sync::Arc::new(move || {
                calls.lock().unwrap().push("mail");
                Ok(())
            })
        };
        registry.register("mailProviderSend", mail);
        let all = {
            let calls = calls.clone();
            std::sync::Arc::new(move || {
                calls.lock().unwrap().push("all");
                Ok(())
            })
        };
        registry.register_all(all);

        registry.refresh("defaultSecurityFilterChain").unwrap();
        assert_eq!(calls.lock().unwrap().as_slice(), &["named"]);
        calls.lock().unwrap().clear();

        registry.refresh(REFRESH_ALL).unwrap();
        let mut called = calls.lock().unwrap().clone();
        called.sort_unstable();
        assert_eq!(called, vec!["all", "mail", "named"]);
        calls.lock().unwrap().clear();

        registry.refresh("unknownBean").unwrap();
        assert!(calls.lock().unwrap().is_empty());
    }

    #[test]
    fn refresh_registry_recovers_from_a_poisoned_lock() {
        let registry = std::sync::Arc::new(ConfigRefreshRegistry::new());
        let poisoned = registry.clone();
        let _ = std::thread::spawn(move || {
            let _guard = poisoned
                .state
                .lock()
                .unwrap_or_else(|poisoned| poisoned.into_inner());
            panic!("poison config refresh registry lock");
        })
        .join();
        assert!(registry.state.is_poisoned());
        let called = std::sync::Arc::new(std::sync::atomic::AtomicBool::new(false));
        let flag = called.clone();
        registry.register(
            "mail",
            std::sync::Arc::new(move || {
                flag.store(true, std::sync::atomic::Ordering::SeqCst);
                Ok(())
            }),
        );
        registry.refresh("mail").unwrap();
        assert!(called.load(std::sync::atomic::Ordering::SeqCst));
    }

    #[test]
    fn refresh_registry_propagates_callback_failures() {
        let registry = ConfigRefreshRegistry::new();
        registry.register(
            "geoLocation",
            std::sync::Arc::new(|| Err(RabbitMqError::Transport("reload failed".to_string()))),
        );
        assert_eq!(
            registry.refresh("geoLocation").unwrap_err(),
            RabbitMqError::Transport("reload failed".to_string())
        );
    }

    #[derive(Default)]
    struct FakeOidcRegistry {
        sessions: Vec<OidcSessionInformation>,
        failure: Option<RabbitMqError>,
        requested_sid: RefCell<Option<String>>,
    }

    impl OidcSessionRegistry for FakeOidcRegistry {
        fn remove_by_provider_session_id(
            &self,
            sid: &str,
        ) -> Result<Vec<OidcSessionInformation>, RabbitMqError> {
            *self.requested_sid.borrow_mut() = Some(sid.to_string());
            if let Some(failure) = &self.failure {
                return Err(failure.clone());
            }
            Ok(self.sessions.clone())
        }
    }

    #[derive(Default)]
    struct FakeSessionRegistry {
        removed: RefCell<Vec<String>>,
    }

    impl SessionRegistry for FakeSessionRegistry {
        fn remove_session_information(&self, session_id: &str) -> Result<(), RabbitMqError> {
            self.removed.borrow_mut().push(session_id.to_string());
            Ok(())
        }
    }

    #[test]
    fn removes_local_sessions_for_a_revoked_provider_session() {
        let oidc_registry = FakeOidcRegistry {
            sessions: vec![OidcSessionInformation::new("client-session-1")],
            ..FakeOidcRegistry::default()
        };
        let session_registry = FakeSessionRegistry::default();
        let listener =
            SessionRevokedMessageListener::new(Some(&oidc_registry), Some(&session_registry));
        listener.on_message(r#"{"sid":"sid-hash"}"#).unwrap();
        assert_eq!(
            oidc_registry.requested_sid.borrow().as_deref(),
            Some("sid-hash")
        );
        assert_eq!(
            session_registry.removed.borrow().as_slice(),
            &["client-session-1".to_string()]
        );
    }

    #[test]
    fn rejects_session_revocation_when_the_app_has_no_oidc_session_registry() {
        let session_registry = FakeSessionRegistry::default();
        let listener = SessionRevokedMessageListener::new(None, Some(&session_registry));
        assert_eq!(
            listener.on_message(r#"{"sid":"sid-hash"}"#).unwrap_err(),
            RabbitMqError::Config("session revocation registries are not configured".to_string())
        );
        assert!(session_registry.removed.borrow().is_empty());
    }

    #[test]
    fn rejects_session_revocation_when_the_app_has_no_local_session_registry() {
        let oidc_registry = FakeOidcRegistry {
            sessions: vec![OidcSessionInformation::new("client-session-1")],
            ..FakeOidcRegistry::default()
        };
        let listener = SessionRevokedMessageListener::new(Some(&oidc_registry), None);
        assert!(listener.on_message(r#"{"sid":"sid-hash"}"#).is_err());
        assert!(oidc_registry.requested_sid.borrow().is_none());
    }

    #[test]
    fn propagates_session_revocation_failure_for_redelivery() {
        let oidc_registry = FakeOidcRegistry {
            failure: Some(RabbitMqError::Transport("redis unavailable".to_string())),
            ..FakeOidcRegistry::default()
        };
        let session_registry = FakeSessionRegistry::default();
        let listener =
            SessionRevokedMessageListener::new(Some(&oidc_registry), Some(&session_registry));
        let error = listener.on_message(r#"{"sid":"sid-hash"}"#).unwrap_err();
        assert_eq!(
            error,
            RabbitMqError::Transport("redis unavailable".to_string())
        );
    }

    #[test]
    fn propagates_local_session_removal_failure_for_redelivery() {
        struct FailingSessionRegistry;

        impl SessionRegistry for FailingSessionRegistry {
            fn remove_session_information(&self, _session_id: &str) -> Result<(), RabbitMqError> {
                Err(RabbitMqError::Transport(
                    "session delete failed".to_string(),
                ))
            }
        }

        let oidc_registry = FakeOidcRegistry {
            sessions: vec![OidcSessionInformation::new("client-session-1")],
            ..FakeOidcRegistry::default()
        };
        let session_registry = FailingSessionRegistry;
        let listener =
            SessionRevokedMessageListener::new(Some(&oidc_registry), Some(&session_registry));
        assert_eq!(
            listener.on_message(r#"{"sid":"sid-hash"}"#).unwrap_err(),
            RabbitMqError::Transport("session delete failed".to_string())
        );
    }

    const PAYLOAD: &str = r#"{"sid":"sid-hash"}"#;
    const DELIVERY_TAG: u64 = 23;

    #[derive(Default)]
    struct RecordingTemplate {
        sends: RefCell<Vec<(String, String, Message)>>,
        fail_send: bool,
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
            if self.fail_send {
                return Err(RabbitMqError::Transport("broker unavailable".to_string()));
            }
            self.sends.borrow_mut().push((
                exchange.to_string(),
                routing_key.to_string(),
                message.clone(),
            ));
            Ok(())
        }
    }

    #[derive(Default)]
    struct RecordingChannel {
        acks: RefCell<Vec<(u64, bool)>>,
        nacks: RefCell<Vec<(u64, bool, bool)>>,
    }

    impl DeliveryChannel for RecordingChannel {
        fn basic_ack(&self, delivery_tag: u64, multiple: bool) -> Result<(), RabbitMqError> {
            self.acks.borrow_mut().push((delivery_tag, multiple));
            Ok(())
        }

        fn basic_nack(
            &self,
            delivery_tag: u64,
            multiple: bool,
            requeue: bool,
        ) -> Result<(), RabbitMqError> {
            self.nacks
                .borrow_mut()
                .push((delivery_tag, multiple, requeue));
            Ok(())
        }
    }

    fn dead_letter_message(retry_count: Option<i32>) -> Message {
        let mut properties = MessageProperties {
            content_type: Some(CONTENT_TYPE_TEXT_PLAIN.to_string()),
            delivery_mode: DeliveryMode::Persistent,
            delivery_tag: DELIVERY_TAG,
            ..MessageProperties::default()
        };
        if let Some(retry_count) = retry_count {
            properties.headers.insert(
                RETRY_COUNT_HEADER.to_string(),
                serde_json::json!(retry_count),
            );
        }
        Message::new(PAYLOAD.as_bytes().to_vec(), properties)
    }

    #[test]
    fn retries_dead_letter_message_and_acknowledges_it() {
        let template = RecordingTemplate::default();
        let listener =
            SessionRevokedDeadLetterQueueListener::new(DeadLetterRetryPublisher::new(&template));
        let channel = RecordingChannel::default();
        listener
            .on_message(&dead_letter_message(None), &channel)
            .unwrap();
        let sends = template.sends.borrow();
        assert_eq!(sends.len(), 1);
        assert_eq!(sends[0].0, "");
        assert_eq!(sends[0].1, SESSION_REVOKED_RETRY_QUEUE);
        assert_eq!(
            sends[0].2.properties.headers.get(RETRY_COUNT_HEADER),
            Some(&serde_json::json!(1))
        );
        assert_eq!(sends[0].2.body, PAYLOAD.as_bytes());
        assert_eq!(channel.acks.borrow().as_slice(), &[(DELIVERY_TAG, false)]);
    }

    #[test]
    fn acknowledges_and_drops_message_when_retries_are_exhausted() {
        let template = RecordingTemplate::default();
        let listener =
            SessionRevokedDeadLetterQueueListener::new(DeadLetterRetryPublisher::new(&template));
        let channel = RecordingChannel::default();
        listener
            .on_message(&dead_letter_message(Some(MAX_RETRY_COUNT)), &channel)
            .unwrap();
        assert!(template.sends.borrow().is_empty());
        assert_eq!(channel.acks.borrow().as_slice(), &[(DELIVERY_TAG, false)]);
    }

    #[test]
    fn requeues_message_when_retry_publish_fails() {
        let template = RecordingTemplate {
            fail_send: true,
            ..RecordingTemplate::default()
        };
        let listener =
            SessionRevokedDeadLetterQueueListener::new(DeadLetterRetryPublisher::new(&template));
        let channel = RecordingChannel::default();
        listener
            .on_message(&dead_letter_message(None), &channel)
            .unwrap();
        assert_eq!(
            channel.nacks.borrow().as_slice(),
            &[(DELIVERY_TAG, false, true)]
        );
        assert!(channel.acks.borrow().is_empty());
    }
}
