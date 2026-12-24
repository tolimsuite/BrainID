use std::collections::HashMap;
use std::sync::Arc;
use std::time::Duration;

use brainid_communal::enums::{MailType, SmsType};
use brainid_core::error::CoreError;
use brainid_core::message::{MailPublisher, MessageParameters, SmsPublisher};
use brainid_core::security::otp::{OtpContextHelp, OtpStore};
use brainid_core::setting::SettingRepository;
use brainid_core::setting::security_setting_constants::VERIFY_CODE_VALID_TIME;
use brainid_support::exception::BrainIdException;

pub struct SnapshotSettings {
    values: HashMap<String, String>,
}

impl SnapshotSettings {
    pub fn new(values: HashMap<String, String>) -> Self {
        Self { values }
    }
}

impl SettingRepository for SnapshotSettings {
    fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
        Ok(self.values.get(name).cloned())
    }

    fn save(&self, _name: &str, _value: &str) -> Result<(), CoreError> {
        Ok(())
    }
}

#[derive(Debug, Clone, Copy, Default)]
pub struct LoggingMailPublisher;

impl MailPublisher for LoggingMailPublisher {
    fn publish(
        &self,
        mail_type: MailType,
        _receiver: &str,
        _parameters: MessageParameters,
    ) -> Result<(), CoreError> {
        tracing::warn!(
            mail_type = mail_type.code_str(),
            "{}",
            brainid_support::i18n::Messages::get0("log.mgt.otp.mail_not_wired")
        );
        Ok(())
    }

    fn publish_verify_code(
        &self,
        _receiver: &str,
        mail_type: MailType,
        _verify_code: &str,
    ) -> Result<(), CoreError> {
        tracing::warn!(
            mail_type = mail_type.code_str(),
            "{}",
            brainid_support::i18n::Messages::get0("log.mgt.otp.mail_verification_code_not_wired")
        );
        Ok(())
    }
}

#[derive(Debug, Clone, Copy, Default)]
pub struct LoggingSmsPublisher;

impl SmsPublisher for LoggingSmsPublisher {
    fn publish(
        &self,
        sms_type: SmsType,
        _receiver: &str,
        _parameters: MessageParameters,
    ) -> Result<(), CoreError> {
        tracing::warn!(
            sms_type = sms_type.code_str(),
            "{}",
            brainid_support::i18n::Messages::get0("log.mgt.otp.sms_not_wired")
        );
        Ok(())
    }

    fn publish_verify_code(
        &self,
        _receiver: &str,
        sms_type: SmsType,
        _verify_code: &str,
    ) -> Result<(), CoreError> {
        tracing::warn!(
            sms_type = sms_type.code_str(),
            "{}",
            brainid_support::i18n::Messages::get0("log.mgt.otp.sms_verification_code_not_wired")
        );
        Ok(())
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
pub struct BlockingRedisOtpStore;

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

pub fn build_otp_context(
    valid_time_seconds: Option<&str>,
    rabbitmq: Option<&brainid_core::message::rabbitmq::RabbitMqPublisherFactory>,
) -> OtpContextHelp {
    let mut values = HashMap::new();
    if let Some(value) = valid_time_seconds {
        values.insert(VERIFY_CODE_VALID_TIME.to_string(), value.to_string());
    }
    let settings = Arc::new(SnapshotSettings::new(values));
    let (mail_publisher, sms_publisher): (Arc<dyn MailPublisher>, Arc<dyn SmsPublisher>) =
        match rabbitmq {
            Some(factory) => {
                let minutes = brainid_core::context::code_valid_time(settings.as_ref()).ok();
                (
                    factory.mail_publisher(minutes),
                    factory.sms_publisher(minutes),
                )
            }
            None => (
                Arc::new(LoggingMailPublisher),
                Arc::new(LoggingSmsPublisher),
            ),
        };
    OtpContextHelp::new(
        Arc::new(BlockingRedisOtpStore),
        mail_publisher,
        sms_publisher,
        "brainid",
        settings,
    )
}

pub async fn send_otp_via_redis(
    pool: &sqlx::PgPool,
    rabbitmq: Option<&brainid_core::message::rabbitmq::RabbitMqPublisherFactory>,
    recipient: &str,
    otp_type: &str,
    channel: brainid_communal::enums::MessageNoticeChannel,
) -> Result<(), BrainIdException> {
    let valid_time: Option<String> = sqlx::query_scalar(
        "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
    )
    .bind(VERIFY_CODE_VALID_TIME)
    .fetch_optional(pool)
    .await
    .map_err(|error| BrainIdException::new(error.to_string()))?;
    let context = build_otp_context(valid_time.as_deref(), rabbitmq);
    context.send_otp(recipient, otp_type, channel)
}

pub async fn check_otp_via_redis(
    pool: &sqlx::PgPool,
    otp_type: &str,
    channel: brainid_communal::enums::MessageNoticeChannel,
    recipient: &str,
    code: &str,
) -> Result<bool, BrainIdException> {
    let valid_time: Option<String> = sqlx::query_scalar(
        "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
    )
    .bind(VERIFY_CODE_VALID_TIME)
    .fetch_optional(pool)
    .await
    .map_err(|error| BrainIdException::new(error.to_string()))?;
    let context = build_otp_context(valid_time.as_deref(), None);
    context.check_otp(otp_type, channel, recipient, code)
}
