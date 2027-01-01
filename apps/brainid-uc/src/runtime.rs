use std::collections::{HashMap, HashSet};
use std::sync::Arc;
use std::time::Duration;

use async_trait::async_trait;
use brainid_communal::enums::{MailType, MessageNoticeChannel, SmsType};
use brainid_core::error::CoreError;
use brainid_core::message::rabbitmq::RabbitMqPublisherFactory;
use brainid_core::message::{MailPublisher, MessageParameters, SmsPublisher};
use brainid_core::security::otp::{OtpContextHelp, OtpStore};
use brainid_core::security::session_termination::SessionRevokedNotifier;
use brainid_core::setting::SettingRepository;
use brainid_core::setting::message_setting_constants::{
    MESSAGE_PROVIDER_EMAIL, MESSAGE_SMS_PROVIDER,
};
use brainid_core::setting::security_setting_constants::VERIFY_CODE_VALID_TIME;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use redis::aio::ConnectionManager;
use sqlx::PgPool;

use crate::account::service::{MessageGateway, SessionTerminator};
use crate::error::ApiError;

pub struct RedisSessionTerminator {
    redis: ConnectionManager,
    notifier: Option<Arc<dyn SessionRevokedNotifier>>,
    pool: PgPool,
}

impl RedisSessionTerminator {
    pub fn new(
        redis: ConnectionManager,
        notifier: Option<Arc<dyn SessionRevokedNotifier>>,
        pool: PgPool,
    ) -> Self {
        Self {
            redis,
            notifier,
            pool,
        }
    }
}

#[async_trait]
impl SessionTerminator for RedisSessionTerminator {
    async fn terminate_user_sessions(&self, username: &str) -> Result<(), ApiError> {
        let store = brainid_core::security::session_termination::RedisSessionNamespaceStore::new(
            self.redis.clone(),
        );
        let now = chrono::Utc::now();
        let auth_session_ids =
            brainid_core::security::session_termination::find_sessions_for_username(
                &store,
                "brainid:auth:session",
                username,
                now,
            )
            .await?;
        for session_id in &auth_session_ids {
            brainid_core::security::session_termination::expire_session_with_notifier(
                &store,
                "brainid:auth:session",
                username,
                session_id,
                self.notifier.as_deref(),
            )
            .await?;
        }
        let already_notified: HashSet<String> = auth_session_ids.iter().cloned().collect();
        let login_id: Option<String> = sqlx::query_scalar(
            "SELECT id_ FROM brainid_user WHERE username_ = $1 AND COALESCE(is_deleted, false) = false LIMIT 1",
        )
        .bind(username)
        .fetch_optional(&self.pool)
        .await?;
        if let Some(login_id) = login_id {
            let tokens = brainid_bd_token::session::SessionStore::from_redis(self.redis.clone());
            let token_session_ids = tokens
                .active_session_ids(&login_id)
                .await
                .map_err(|error| BrainIdException::new(error.to_string()))?;
            for session_id in &token_session_ids {
                tokens
                    .delete_session(session_id)
                    .await
                    .map_err(|error| BrainIdException::new(error.to_string()))?;
                if !already_notified.contains(session_id) {
                    brainid_core::security::session_termination::notify_session_revoked(
                        self.notifier.as_deref(),
                        session_id,
                    );
                }
            }
            let client_tokens = brainid_bd_token::session::SessionStore::from_redis_for_login_type(
                self.redis.clone(),
                brainid_bd_token::session::CLIENT_LOGIN_TYPE,
            );
            let client_session_ids = client_tokens
                .active_session_ids(&login_id)
                .await
                .map_err(|error| BrainIdException::new(error.to_string()))?;
            for session_id in &client_session_ids {
                client_tokens
                    .delete_session(session_id)
                    .await
                    .map_err(|error| BrainIdException::new(error.to_string()))?;
                if !already_notified.contains(session_id) {
                    brainid_core::security::session_termination::notify_session_revoked(
                        self.notifier.as_deref(),
                        session_id,
                    );
                }
            }
        }
        brainid_core::security::session_termination::terminate_indexed_sessions_for_username(
            &store,
            crate::session::SESSION_NAMESPACE,
            username,
            now,
        )
        .await?;
        Ok(())
    }
}

#[derive(Debug, Clone, Default)]
struct SettingsSnapshot {
    values: HashMap<String, String>,
}

impl SettingRepository for SettingsSnapshot {
    fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
        Ok(self.values.get(name).cloned())
    }

    fn save(&self, _name: &str, _value: &str) -> Result<(), CoreError> {
        Err(CoreError::Message(
            "settings snapshot is read-only".to_string(),
        ))
    }
}

#[derive(Debug, Clone, Copy, Default)]
struct UnavailablePublisher;

impl MailPublisher for UnavailablePublisher {
    fn publish(
        &self,
        _mail_type: MailType,
        _receiver: &str,
        _parameters: MessageParameters,
    ) -> Result<(), CoreError> {
        Err(CoreError::BrainId(BrainIdException::new(Messages::get0(
            "error.uc.userdetail.operation_failed",
        ))))
    }

    fn publish_verify_code(
        &self,
        receiver: &str,
        mail_type: MailType,
        verify_code: &str,
    ) -> Result<(), CoreError> {
        let _ = (mail_type, receiver, verify_code);
        Err(CoreError::BrainId(BrainIdException::new(Messages::get0(
            "error.uc.userdetail.operation_failed",
        ))))
    }
}

impl SmsPublisher for UnavailablePublisher {
    fn publish(
        &self,
        _sms_type: SmsType,
        _receiver: &str,
        _parameters: MessageParameters,
    ) -> Result<(), CoreError> {
        Err(CoreError::BrainId(BrainIdException::new(Messages::get0(
            "error.uc.userdetail.operation_failed",
        ))))
    }

    fn publish_verify_code(
        &self,
        receiver: &str,
        sms_type: SmsType,
        verify_code: &str,
    ) -> Result<(), CoreError> {
        let _ = (sms_type, receiver, verify_code);
        Err(CoreError::BrainId(BrainIdException::new(Messages::get0(
            "error.uc.userdetail.operation_failed",
        ))))
    }
}

fn redis_error(error: redis::RedisError) -> CoreError {
    CoreError::dependency(error)
}

fn blocking_connection() -> Result<redis::Connection, CoreError> {
    let client = redis::Client::open(brainid_core::config::redis_url()).map_err(redis_error)?;
    client.get_connection().map_err(redis_error)
}

#[derive(Debug, Clone, Copy, Default)]
struct BlockingRedisOtpStore;

impl OtpStore for BlockingRedisOtpStore {
    fn set_if_absent(&self, key: &str, value: &str, ttl: Duration) -> Result<bool, CoreError> {
        let mut connection = blocking_connection()?;
        let result: Option<String> = redis::cmd("SET")
            .arg(key)
            .arg(value)
            .arg("NX")
            .arg("EX")
            .arg(ttl.as_secs().max(1))
            .query(&mut connection)
            .map_err(redis_error)?;
        Ok(result.is_some())
    }

    fn delete(&self, key: &str) -> Result<(), CoreError> {
        let mut connection = blocking_connection()?;
        let _: i64 = redis::cmd("DEL")
            .arg(key)
            .query(&mut connection)
            .map_err(redis_error)?;
        Ok(())
    }

    fn delete_many(&self, keys: &[String]) -> Result<(), CoreError> {
        for key in keys {
            self.delete(key)?;
        }
        Ok(())
    }

    fn zset_add(&self, key: &str, member: &str, score: f64) -> Result<bool, CoreError> {
        let mut connection = blocking_connection()?;
        let result: i64 = redis::cmd("ZADD")
            .arg(key)
            .arg(score)
            .arg(member)
            .query(&mut connection)
            .map_err(redis_error)?;
        Ok(result > 0)
    }

    fn expire(&self, key: &str, ttl: Duration) -> Result<bool, CoreError> {
        let mut connection = blocking_connection()?;
        let result: i64 = redis::cmd("EXPIRE")
            .arg(key)
            .arg(ttl.as_secs().max(1))
            .query(&mut connection)
            .map_err(redis_error)?;
        Ok(result == 1)
    }

    fn set(&self, key: &str, value: &str, ttl: Duration) -> Result<(), CoreError> {
        let mut connection = blocking_connection()?;
        let _: String = redis::cmd("SET")
            .arg(key)
            .arg(value)
            .arg("EX")
            .arg(ttl.as_secs().max(1))
            .query(&mut connection)
            .map_err(redis_error)?;
        Ok(())
    }

    fn has_key(&self, key: &str) -> Result<bool, CoreError> {
        let mut connection = blocking_connection()?;
        let result: i64 = redis::cmd("EXISTS")
            .arg(key)
            .query(&mut connection)
            .map_err(redis_error)?;
        Ok(result > 0)
    }

    fn increment(&self, key: &str) -> Result<Option<i64>, CoreError> {
        let mut connection = blocking_connection()?;
        let result: i64 = redis::cmd("INCR")
            .arg(key)
            .query(&mut connection)
            .map_err(redis_error)?;
        Ok(Some(result))
    }

    fn remove_range_by_score(&self, key: &str, min: f64, max: f64) -> Result<u64, CoreError> {
        let mut connection = blocking_connection()?;
        let result: i64 = redis::cmd("ZREMRANGEBYSCORE")
            .arg(key)
            .arg(min)
            .arg(max)
            .query(&mut connection)
            .map_err(redis_error)?;
        Ok(result.max(0) as u64)
    }

    fn zset_score(&self, key: &str, member: &str) -> Result<Option<f64>, CoreError> {
        let mut connection = blocking_connection()?;
        let result: Option<String> = redis::cmd("ZSCORE")
            .arg(key)
            .arg(member)
            .query(&mut connection)
            .map_err(redis_error)?;
        Ok(result.and_then(|value| value.parse::<f64>().ok()))
    }
}

#[derive(Clone)]
pub struct RedisMessageGateway {
    pool: PgPool,
    rabbitmq: Option<RabbitMqPublisherFactory>,
    #[cfg(test)]
    context_override: Option<Arc<OtpContextHelp>>,
}

impl RedisMessageGateway {
    pub fn new(pool: PgPool, rabbitmq: Option<RabbitMqPublisherFactory>) -> Self {
        Self {
            pool,
            rabbitmq,
            #[cfg(test)]
            context_override: None,
        }
    }

    async fn load_settings(&self) -> Result<SettingsSnapshot, ApiError> {
        let names = [
            VERIFY_CODE_VALID_TIME,
            MESSAGE_PROVIDER_EMAIL,
            MESSAGE_SMS_PROVIDER,
        ];
        let rows: Vec<(String, Option<String>)> = sqlx::query_as(
            "SELECT name_, value_ FROM brainid_setting WHERE name_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(&names[..])
        .fetch_all(&self.pool)
        .await?;
        Ok(SettingsSnapshot {
            values: rows
                .into_iter()
                .filter_map(|(name, value)| value.map(|value| (name, value)))
                .collect(),
        })
    }

    fn otp_context(&self, settings: Arc<dyn SettingRepository>) -> Arc<OtpContextHelp> {
        #[cfg(test)]
        if let Some(context) = &self.context_override {
            return context.clone();
        }
        let (mail_publisher, sms_publisher): (Arc<dyn MailPublisher>, Arc<dyn SmsPublisher>) =
            match &self.rabbitmq {
                Some(factory) => {
                    let minutes = brainid_core::context::code_valid_time(settings.as_ref()).ok();
                    (
                        factory.mail_publisher_with_settings(minutes, settings.clone()),
                        factory.sms_publisher_with_settings(minutes, settings.clone()),
                    )
                }
                None => (
                    Arc::new(UnavailablePublisher),
                    Arc::new(UnavailablePublisher),
                ),
            };
        Arc::new(OtpContextHelp::new(
            Arc::new(BlockingRedisOtpStore),
            mail_publisher,
            sms_publisher,
            "brainid",
            settings,
        ))
    }
}

#[async_trait]
impl MessageGateway for RedisMessageGateway {
    async fn send_otp(
        &self,
        recipient: &str,
        otp_type: &str,
        channel: MessageNoticeChannel,
    ) -> Result<(), ApiError> {
        #[cfg(test)]
        let context = match &self.context_override {
            Some(context) => context.clone(),
            None => {
                if self.rabbitmq.is_none() {
                    return Err(BrainIdException::new(Messages::get0(
                        "error.uc.userdetail.operation_failed",
                    ))
                    .into());
                }
                let settings = self.load_settings().await?;
                self.otp_context(Arc::new(settings))
            }
        };
        #[cfg(not(test))]
        let context = {
            if self.rabbitmq.is_none() {
                return Err(BrainIdException::new(Messages::get0(
                    "error.uc.userdetail.operation_failed",
                ))
                .into());
            }
            let settings = self.load_settings().await?;
            self.otp_context(Arc::new(settings))
        };
        let recipient = recipient.to_string();
        let otp_type = otp_type.to_string();
        tokio::task::spawn_blocking(move || context.send_otp(&recipient, &otp_type, channel))
            .await
            .map_err(|error| ApiError::Internal(Box::new(error)))?
            .map_err(ApiError::from)
    }

    async fn check_otp(
        &self,
        otp_type: &str,
        channel: MessageNoticeChannel,
        recipient: &str,
        code: &str,
    ) -> Result<bool, ApiError> {
        #[cfg(test)]
        let context = match &self.context_override {
            Some(context) => context.clone(),
            None => {
                let settings = self.load_settings().await?;
                self.otp_context(Arc::new(settings))
            }
        };
        #[cfg(not(test))]
        let context = {
            let settings = self.load_settings().await?;
            self.otp_context(Arc::new(settings))
        };
        let otp_type = otp_type.to_string();
        let recipient = recipient.to_string();
        let code = code.to_string();
        let result = tokio::task::spawn_blocking(move || {
            context.check_otp(&otp_type, channel, &recipient, &code)
        })
        .await
        .map_err(|error| ApiError::Internal(Box::new(error)))?;
        Ok(result?)
    }

    async fn publish_sms(
        &self,
        sms_type: SmsType,
        recipient: &str,
        parameters: &std::collections::BTreeMap<String, String>,
    ) -> Result<(), ApiError> {
        let Some(factory) = self.rabbitmq.as_ref() else {
            tracing::warn!(
                sms_type = sms_type.code_str(),
                recipient_present = !recipient.is_empty(),
                parameter_count = parameters.len(),
                "{}",
                brainid_support::i18n::Messages::get0("log.uc.message.sms_not_configured")
            );
            return Ok(());
        };
        let settings = Arc::new(self.load_settings().await?);
        let minutes = brainid_core::context::code_valid_time(settings.as_ref()).ok();
        let publisher = factory.sms_publisher_with_settings(minutes, settings);
        publisher
            .publish(sms_type, recipient, parameters.clone())
            .map_err(ApiError::from)
    }
}

#[cfg(test)]
mod tests {
    use std::collections::VecDeque;
    use std::sync::Mutex;

    use brainid_core::setting::SettingRepository;
    use sqlx::postgres::PgPoolOptions;

    use super::*;

    struct RecordingOtpStore {
        state: Mutex<RecordingState>,
    }

    #[derive(Default)]
    struct RecordingState {
        codes: Vec<String>,
        has_key: VecDeque<bool>,
        increment: VecDeque<Option<i64>>,
        score: Option<f64>,
    }

    impl RecordingOtpStore {
        fn new() -> Self {
            Self {
                state: Mutex::new(RecordingState {
                    score: None,
                    ..Default::default()
                }),
            }
        }

        fn code(&self) -> Option<String> {
            self.state.lock().unwrap().codes.first().cloned()
        }
    }

    impl OtpStore for RecordingOtpStore {
        fn set_if_absent(
            &self,
            _key: &str,
            _value: &str,
            _ttl: Duration,
        ) -> Result<bool, CoreError> {
            Ok(true)
        }

        fn delete(&self, _key: &str) -> Result<(), CoreError> {
            Ok(())
        }

        fn delete_many(&self, _keys: &[String]) -> Result<(), CoreError> {
            Ok(())
        }

        fn zset_add(&self, _key: &str, member: &str, _score: f64) -> Result<bool, CoreError> {
            self.state.lock().unwrap().codes.push(member.to_string());
            Ok(true)
        }

        fn expire(&self, _key: &str, _ttl: Duration) -> Result<bool, CoreError> {
            Ok(true)
        }

        fn set(&self, _key: &str, _value: &str, _ttl: Duration) -> Result<(), CoreError> {
            Ok(())
        }

        fn has_key(&self, _key: &str) -> Result<bool, CoreError> {
            Ok(self
                .state
                .lock()
                .unwrap()
                .has_key
                .pop_front()
                .unwrap_or(false))
        }

        fn increment(&self, _key: &str) -> Result<Option<i64>, CoreError> {
            Ok(self
                .state
                .lock()
                .unwrap()
                .increment
                .pop_front()
                .unwrap_or(Some(1)))
        }

        fn remove_range_by_score(
            &self,
            _key: &str,
            _min: f64,
            _max: f64,
        ) -> Result<u64, CoreError> {
            Ok(0)
        }

        fn zset_score(&self, _key: &str, _member: &str) -> Result<Option<f64>, CoreError> {
            Ok(self.state.lock().unwrap().score)
        }
    }

    #[derive(Default)]
    struct RecordingMailPublisher {
        verify_calls: Mutex<Vec<(String, MailType, String)>>,
    }

    impl MailPublisher for RecordingMailPublisher {
        fn publish(
            &self,
            _mail_type: MailType,
            _receiver: &str,
            _parameters: MessageParameters,
        ) -> Result<(), CoreError> {
            panic!("unexpected mail publish");
        }

        fn publish_verify_code(
            &self,
            receiver: &str,
            mail_type: MailType,
            verify_code: &str,
        ) -> Result<(), CoreError> {
            self.verify_calls.lock().unwrap().push((
                receiver.to_string(),
                mail_type,
                verify_code.to_string(),
            ));
            Ok(())
        }
    }

    #[derive(Default)]
    struct RecordingSmsPublisher {
        verify_calls: Mutex<Vec<(String, SmsType, String)>>,
    }

    impl SmsPublisher for RecordingSmsPublisher {
        fn publish(
            &self,
            _sms_type: SmsType,
            _receiver: &str,
            _parameters: MessageParameters,
        ) -> Result<(), CoreError> {
            panic!("unexpected sms publish");
        }

        fn publish_verify_code(
            &self,
            receiver: &str,
            sms_type: SmsType,
            verify_code: &str,
        ) -> Result<(), CoreError> {
            self.verify_calls.lock().unwrap().push((
                receiver.to_string(),
                sms_type,
                verify_code.to_string(),
            ));
            Ok(())
        }
    }

    fn lazy_pool() -> PgPool {
        PgPoolOptions::new()
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .expect("lazy pool")
    }

    fn gateway_with_recording_context(
        store: Arc<RecordingOtpStore>,
        mail: Arc<RecordingMailPublisher>,
        sms: Arc<RecordingSmsPublisher>,
    ) -> RedisMessageGateway {
        let context = OtpContextHelp::new(
            store,
            mail,
            sms,
            "brainid",
            Arc::new(SettingsSnapshot::default()),
        );
        RedisMessageGateway {
            pool: lazy_pool(),
            rabbitmq: None,
            context_override: Some(Arc::new(context)),
        }
    }

    #[tokio::test]
    async fn send_otp_delivers_verification_code_through_the_mail_publisher() {
        let store = Arc::new(RecordingOtpStore::new());
        let mail = Arc::new(RecordingMailPublisher::default());
        let sms = Arc::new(RecordingSmsPublisher::default());
        let gateway = gateway_with_recording_context(store.clone(), mail.clone(), sms.clone());
        gateway
            .send_otp(
                "alice@example.com",
                MailType::UpdatePassword.code_str(),
                MessageNoticeChannel::Mail,
            )
            .await
            .expect("otp sent");
        let stored = store.code().expect("verification code digest stored");
        assert_eq!(stored.len(), 64);
        let calls = mail.verify_calls.lock().unwrap().clone();
        assert_eq!(calls.len(), 1);
        let code = calls[0].2.clone();
        assert_eq!(code.len(), 6);
        assert_ne!(stored, code);
        assert_eq!(
            calls,
            vec![(
                "alice@example.com".to_string(),
                MailType::UpdatePassword,
                code
            )]
        );
        assert!(sms.verify_calls.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn send_otp_without_rabbitmq_reports_the_localized_failure() {
        let gateway = RedisMessageGateway::new(lazy_pool(), None);
        let error = gateway
            .send_otp(
                "alice@example.com",
                MailType::UpdatePassword.code_str(),
                MessageNoticeChannel::Mail,
            )
            .await
            .expect_err("otp send must fail without a transport");
        let ApiError::BrainId(exception) = error else {
            panic!("expected domain error");
        };
        assert_eq!(
            exception.description(),
            Messages::get0("error.uc.userdetail.operation_failed")
        );
    }

    #[test]
    fn settings_snapshot_returns_stored_values() {
        let mut snapshot = SettingsSnapshot::default();
        snapshot
            .values
            .insert("key".to_string(), "value".to_string());
        assert_eq!(
            snapshot.find_by_name("key").unwrap().as_deref(),
            Some("value")
        );
        assert_eq!(snapshot.find_by_name("missing").unwrap(), None);
    }
}
