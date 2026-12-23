use std::sync::Arc;
use std::time::Duration;

use async_trait::async_trait;
use brainid_communal::enums::{MailType, MessageNoticeChannel, SmsType};
use brainid_core::error::CoreError;
use brainid_core::message::{MailPublisher, MessageParameters, SmsPublisher};
use brainid_core::security::otp::{OtpContextHelp, OtpStore};
use brainid_core::security::session_termination::SessionRevokedNotifier;
use brainid_core::setting::SettingRepository;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use redis::aio::ConnectionManager;

use crate::account::service::{MessageGateway, SessionTerminator};
use crate::error::ApiError;

pub struct RedisSessionTerminator {
    redis: ConnectionManager,
    notifier: Option<Arc<dyn SessionRevokedNotifier>>,
}

impl RedisSessionTerminator {
    pub fn new(
        redis: ConnectionManager,
        notifier: Option<Arc<dyn SessionRevokedNotifier>>,
    ) -> Self {
        Self { redis, notifier }
    }
}

#[async_trait]
impl SessionTerminator for RedisSessionTerminator {
    async fn terminate_user_sessions(&self, username: &str) -> Result<(), ApiError> {
        let store = brainid_core::security::session_termination::RedisSessionNamespaceStore::new(
            self.redis.clone(),
        );
        let now = chrono::Utc::now();
        brainid_core::security::session_termination::terminate_indexed_sessions_for_username_with_notifier(
            &store,
            "brainid:auth:session",
            username,
            now,
            self.notifier.as_deref(),
        )
        .await?;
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

#[derive(Debug, Clone, Copy, Default)]
struct EmptySettings;

impl SettingRepository for EmptySettings {
    fn find_by_name(&self, _name: &str) -> Result<Option<String>, CoreError> {
        Ok(None)
    }

    fn save(&self, name: &str, _value: &str) -> Result<(), CoreError> {
        Err(CoreError::Message(format!(
            "settings are not available: {name}"
        )))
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
        Err(CoreError::Message(
            "mail publisher is not wired".to_string(),
        ))
    }

    fn publish_verify_code(
        &self,
        receiver: &str,
        mail_type: MailType,
        verify_code: &str,
    ) -> Result<(), CoreError> {
        let _ = (mail_type, receiver, verify_code);
        Err(CoreError::Message(
            "mail publisher is not wired".to_string(),
        ))
    }
}

impl SmsPublisher for UnavailablePublisher {
    fn publish(
        &self,
        _sms_type: SmsType,
        _receiver: &str,
        _parameters: MessageParameters,
    ) -> Result<(), CoreError> {
        Err(CoreError::Message("sms publisher is not wired".to_string()))
    }

    fn publish_verify_code(
        &self,
        receiver: &str,
        sms_type: SmsType,
        verify_code: &str,
    ) -> Result<(), CoreError> {
        let _ = (sms_type, receiver, verify_code);
        Err(CoreError::Message("sms publisher is not wired".to_string()))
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

#[derive(Debug, Clone, Copy, Default)]
pub struct RedisMessageGateway;

impl RedisMessageGateway {
    pub fn new() -> Self {
        Self
    }

    fn otp_context() -> Arc<OtpContextHelp> {
        Arc::new(OtpContextHelp::new(
            Arc::new(BlockingRedisOtpStore),
            Arc::new(UnavailablePublisher),
            Arc::new(UnavailablePublisher),
            "brainid",
            Arc::new(EmptySettings),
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
        tracing::warn!(
            otp_type,
            channel = channel.code_str(),
            recipient_present = !recipient.is_empty(),
        );
        Err(BrainIdException::new(Messages::get0("error.uc.userdetail.operation_failed")).into())
    }

    async fn check_otp(
        &self,
        otp_type: &str,
        channel: MessageNoticeChannel,
        recipient: &str,
        code: &str,
    ) -> Result<bool, ApiError> {
        let context = Self::otp_context();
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
        tracing::warn!(
            sms_type = sms_type.code_str(),
            recipient_present = !recipient.is_empty(),
            parameter_count = parameters.len(),
        );
        Ok(())
    }
}
