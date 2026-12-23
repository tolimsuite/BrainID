use std::sync::Arc;
use std::time::Duration;

use brainid_communal::enums::{MailType, MessageNoticeChannel, SmsType};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use chrono::{TimeDelta, Utc};
use rand::Rng;

use crate::context;
use crate::error::CoreError;
use crate::message::msg_variable::TIME_TO_LIVE;
use crate::message::{MailPublisher, SmsPublisher};
use crate::setting::SettingRepository;
use crate::setting::security_setting_constants::VERIFY_CODE_VALID_TIME;

pub const OTP_CODE_VALUE_PREFIX: &str = "code";
pub const OTP_CODE_INTERVAL_PREFIX: &str = "interval";
pub const OTP_CODE_CHECK_COUNT_PREFIX: &str = "check";
const FREQUENCY_THRESHOLD: i64 = 3;

pub trait OtpStore: Send + Sync {
    fn set_if_absent(&self, key: &str, value: &str, ttl: Duration) -> Result<bool, CoreError>;
    fn delete(&self, key: &str) -> Result<(), CoreError>;
    fn delete_many(&self, keys: &[String]) -> Result<(), CoreError>;
    fn zset_add(&self, key: &str, member: &str, score: f64) -> Result<bool, CoreError>;
    fn expire(&self, key: &str, ttl: Duration) -> Result<bool, CoreError>;
    fn set(&self, key: &str, value: &str, ttl: Duration) -> Result<(), CoreError>;
    fn has_key(&self, key: &str) -> Result<bool, CoreError>;
    fn increment(&self, key: &str) -> Result<Option<i64>, CoreError>;
    fn remove_range_by_score(&self, key: &str, min: f64, max: f64) -> Result<u64, CoreError>;
    fn zset_score(&self, key: &str, member: &str) -> Result<Option<f64>, CoreError>;
}

pub struct OtpContextHelp {
    redis: Arc<dyn OtpStore>,
    mail_publisher: Arc<dyn MailPublisher>,
    sms_publisher: Arc<dyn SmsPublisher>,
    key_prefix: String,
    setting_repository: Arc<dyn SettingRepository>,
}

impl OtpContextHelp {
    pub fn new(
        redis: Arc<dyn OtpStore>,
        mail_publisher: Arc<dyn MailPublisher>,
        sms_publisher: Arc<dyn SmsPublisher>,
        key_prefix: impl Into<String>,
        setting_repository: Arc<dyn SettingRepository>,
    ) -> Self {
        Self {
            redis,
            mail_publisher,
            sms_publisher,
            key_prefix: key_prefix.into(),
            setting_repository,
        }
    }

    fn redis_key(
        &self,
        prefix: &str,
        recipient: &str,
        r#type: &str,
        channel: MessageNoticeChannel,
    ) -> String {
        format!(
            "{}:otp:{}:{}:{}:{}",
            self.key_prefix,
            prefix,
            channel.code_str(),
            r#type,
            recipient
        )
    }

    fn delete_verify_code(&self, code_key: &str, check_key: &str) -> Result<(), CoreError> {
        self.redis
            .delete_many(&[code_key.to_string(), check_key.to_string()])
    }

    pub fn send_otp(
        &self,
        recipient: &str,
        r#type: &str,
        channel: MessageNoticeChannel,
    ) -> Result<(), BrainIdException> {
        let interval_key = self.redis_key(OTP_CODE_INTERVAL_PREFIX, recipient, r#type, channel);
        let acquired = self
            .redis
            .set_if_absent(
                &interval_key,
                "1",
                Duration::from_secs(TIME_TO_LIVE as u64 * 60),
            )
            .map_err(CoreError::into_brain_id_exception)?;
        if !acquired {
            return Err(BrainIdException::new(Messages::get0(
                "error.core.otp.send_too_frequently",
            )));
        }
        let code = format!("{:06}", rand::rng().random_range(0..1_000_000u32));
        let code_key = self.redis_key(OTP_CODE_VALUE_PREFIX, recipient, r#type, channel);
        let check_key = self.redis_key(OTP_CODE_CHECK_COUNT_PREFIX, recipient, r#type, channel);
        let outcome =
            self.store_and_publish(recipient, r#type, channel, &code, &code_key, &check_key);
        if let Err(error) = outcome {
            let keys = [code_key, check_key, interval_key];
            if let Err(cleanup_error) = self.redis.delete_many(&keys) {
                return Err(cleanup_error.into_brain_id_exception());
            }
            return Err(BrainIdException::detailed(
                "otp_send_error",
                error.to_string(),
                500,
            ));
        }
        Ok(())
    }

    fn store_and_publish(
        &self,
        recipient: &str,
        r#type: &str,
        channel: MessageNoticeChannel,
        code: &str,
        code_key: &str,
        check_key: &str,
    ) -> Result<(), CoreError> {
        self.redis.delete(code_key)?;
        let valid_minutes = context::code_valid_time(self.setting_repository.as_ref())?;
        let delta =
            TimeDelta::try_minutes(valid_minutes).ok_or_else(|| CoreError::InvalidSetting {
                name: VERIFY_CODE_VALID_TIME.to_string(),
                value: valid_minutes.to_string(),
            })?;
        let now = Utc::now();
        let expire_time =
            now.checked_add_signed(delta)
                .ok_or_else(|| CoreError::InvalidSetting {
                    name: VERIFY_CODE_VALID_TIME.to_string(),
                    value: valid_minutes.to_string(),
                })?;
        self.redis
            .zset_add(code_key, code, expire_time.timestamp() as f64)?;
        let ttl = expire_time
            .signed_duration_since(now)
            .to_std()
            .map_err(CoreError::dependency)?;
        self.redis.expire(code_key, ttl)?;
        match channel {
            MessageNoticeChannel::Mail => {
                let mail_type =
                    MailType::from_code(r#type).ok_or_else(|| CoreError::InvalidEnum {
                        enum_name: "MailType",
                        value: r#type.to_string(),
                    })?;
                self.mail_publisher
                    .publish_verify_code(recipient, mail_type, code)?;
            }
            MessageNoticeChannel::Sms => {
                let sms_type =
                    SmsType::from_code(r#type).ok_or_else(|| CoreError::InvalidEnum {
                        enum_name: "SmsType",
                        value: r#type.to_string(),
                    })?;
                self.sms_publisher
                    .publish_verify_code(recipient, sms_type, code)?;
            }
        }
        let remaining_ttl = expire_time
            .signed_duration_since(Utc::now())
            .to_std()
            .map_err(CoreError::dependency)?;
        self.redis.set(check_key, "0", remaining_ttl)?;
        Ok(())
    }

    pub fn check_otp(
        &self,
        r#type: &str,
        channel: MessageNoticeChannel,
        recipient: &str,
        verify_code: &str,
    ) -> Result<bool, BrainIdException> {
        let code_key = self.redis_key(OTP_CODE_VALUE_PREFIX, recipient, r#type, channel);
        let check_key = self.redis_key(OTP_CODE_CHECK_COUNT_PREFIX, recipient, r#type, channel);
        if !self
            .redis
            .has_key(&code_key)
            .map_err(CoreError::into_brain_id_exception)?
        {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.core.otp.code_not_found",
                    &[r#type.to_string(), recipient.to_string()]
                )
            );
            return Ok(false);
        }
        if !self
            .redis
            .has_key(&check_key)
            .map_err(CoreError::into_brain_id_exception)?
        {
            return Ok(false);
        }
        let frequency = self
            .redis
            .increment(&check_key)
            .map_err(CoreError::into_brain_id_exception)?;
        if frequency.is_some_and(|value| value > FREQUENCY_THRESHOLD) {
            self.delete_verify_code(&code_key, &check_key)
                .map_err(CoreError::into_brain_id_exception)?;
            tracing::info!(
                "{}",
                Messages::get(
                    "log.core.otp.verify_limit_reached",
                    &[r#type.to_string(), recipient.to_string()]
                )
            );
            return Ok(false);
        }
        let current_time = Utc::now().timestamp() as f64;
        let removed = self
            .redis
            .remove_range_by_score(&code_key, f64::NEG_INFINITY, current_time)
            .map_err(CoreError::into_brain_id_exception)?;
        tracing::debug!(
            "{}",
            Messages::get("log.core.otp.expired_removed", &[removed.to_string()])
        );
        if self
            .redis
            .zset_score(&code_key, verify_code)
            .map_err(CoreError::into_brain_id_exception)?
            .is_none()
        {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.core.otp.mismatch_or_expired",
                    &[r#type.to_string(), recipient.to_string()]
                )
            );
            return Ok(false);
        }
        self.delete_verify_code(&code_key, &check_key)
            .map_err(CoreError::into_brain_id_exception)?;
        Ok(true)
    }
}

#[cfg(test)]
mod tests {
    use std::collections::VecDeque;
    use std::sync::Mutex;

    use brainid_support::i18n::{Locale, Messages};

    use super::*;
    use crate::message::MessageParameters;

    #[derive(Default)]
    struct EmptySettings;

    impl SettingRepository for EmptySettings {
        fn find_by_name(&self, _name: &str) -> Result<Option<String>, CoreError> {
            Ok(None)
        }

        fn save(&self, _name: &str, _value: &str) -> Result<(), CoreError> {
            Ok(())
        }
    }

    #[derive(Debug, Clone, PartialEq)]
    enum Operation {
        SetIfAbsent(String, String, Duration),
        Delete(String),
        DeleteMany(Vec<String>),
        ZsetAdd(String, String, f64),
        Expire(String, Duration),
        Set(String, String, Duration),
        HasKey(String),
        Increment(String),
        RemoveRangeByScore(String, f64, f64),
        ZsetScore(String, String),
    }

    struct StoreState {
        operations: Vec<Operation>,
        has_key_results: VecDeque<bool>,
        increment_results: VecDeque<Option<i64>>,
        score: Option<f64>,
        set_if_absent_result: bool,
    }

    struct RecordingStore {
        state: Mutex<StoreState>,
    }

    impl RecordingStore {
        fn new() -> Self {
            Self {
                state: Mutex::new(StoreState {
                    operations: Vec::new(),
                    has_key_results: VecDeque::new(),
                    increment_results: VecDeque::new(),
                    score: Some(100.0),
                    set_if_absent_result: false,
                }),
            }
        }

        fn set_if_absent_result(&self, value: bool) {
            self.state.lock().unwrap().set_if_absent_result = value;
        }

        fn push_has_key(&self, value: bool) {
            self.state.lock().unwrap().has_key_results.push_back(value);
        }

        fn push_increment(&self, value: Option<i64>) {
            self.state
                .lock()
                .unwrap()
                .increment_results
                .push_back(value);
        }

        fn set_score(&self, value: Option<f64>) {
            self.state.lock().unwrap().score = value;
        }

        fn operations(&self) -> Vec<Operation> {
            self.state.lock().unwrap().operations.clone()
        }
    }

    impl OtpStore for RecordingStore {
        fn set_if_absent(&self, key: &str, value: &str, ttl: Duration) -> Result<bool, CoreError> {
            let mut state = self.state.lock().unwrap();
            state.operations.push(Operation::SetIfAbsent(
                key.to_string(),
                value.to_string(),
                ttl,
            ));
            Ok(state.set_if_absent_result)
        }

        fn delete(&self, key: &str) -> Result<(), CoreError> {
            self.state
                .lock()
                .unwrap()
                .operations
                .push(Operation::Delete(key.to_string()));
            Ok(())
        }

        fn delete_many(&self, keys: &[String]) -> Result<(), CoreError> {
            self.state
                .lock()
                .unwrap()
                .operations
                .push(Operation::DeleteMany(keys.to_vec()));
            Ok(())
        }

        fn zset_add(&self, key: &str, member: &str, score: f64) -> Result<bool, CoreError> {
            self.state
                .lock()
                .unwrap()
                .operations
                .push(Operation::ZsetAdd(
                    key.to_string(),
                    member.to_string(),
                    score,
                ));
            Ok(true)
        }

        fn expire(&self, key: &str, ttl: Duration) -> Result<bool, CoreError> {
            self.state
                .lock()
                .unwrap()
                .operations
                .push(Operation::Expire(key.to_string(), ttl));
            Ok(true)
        }

        fn set(&self, key: &str, value: &str, ttl: Duration) -> Result<(), CoreError> {
            self.state.lock().unwrap().operations.push(Operation::Set(
                key.to_string(),
                value.to_string(),
                ttl,
            ));
            Ok(())
        }

        fn has_key(&self, key: &str) -> Result<bool, CoreError> {
            let mut state = self.state.lock().unwrap();
            state.operations.push(Operation::HasKey(key.to_string()));
            Ok(state.has_key_results.pop_front().unwrap_or(false))
        }

        fn increment(&self, key: &str) -> Result<Option<i64>, CoreError> {
            let mut state = self.state.lock().unwrap();
            state.operations.push(Operation::Increment(key.to_string()));
            Ok(state.increment_results.pop_front().unwrap_or(Some(1)))
        }

        fn remove_range_by_score(&self, key: &str, min: f64, max: f64) -> Result<u64, CoreError> {
            self.state
                .lock()
                .unwrap()
                .operations
                .push(Operation::RemoveRangeByScore(key.to_string(), min, max));
            Ok(0)
        }

        fn zset_score(&self, key: &str, member: &str) -> Result<Option<f64>, CoreError> {
            let mut state = self.state.lock().unwrap();
            state
                .operations
                .push(Operation::ZsetScore(key.to_string(), member.to_string()));
            Ok(state.score)
        }
    }

    #[derive(Default)]
    struct RecordingMailPublisher {
        verify_calls: Mutex<Vec<(String, MailType, String)>>,
        fail: bool,
    }

    impl MailPublisher for RecordingMailPublisher {
        fn publish(
            &self,
            _mail_type: MailType,
            _receiver: &str,
            _parameters: MessageParameters,
        ) -> Result<(), CoreError> {
            panic!("unexpected mail publish")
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
            if self.fail {
                return Err(CoreError::Message("smtp down".to_string()));
            }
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
            panic!("unexpected sms publish")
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

    fn service(
        store: Arc<RecordingStore>,
        mail: Arc<RecordingMailPublisher>,
        sms: Arc<RecordingSmsPublisher>,
    ) -> OtpContextHelp {
        OtpContextHelp::new(store, mail, sms, "brainid", Arc::new(EmptySettings))
    }

    fn keys(type_name: &str, recipient: &str) -> (String, String, String) {
        (
            format!("brainid:otp:code:mail:{type_name}:{recipient}"),
            format!("brainid:otp:check:mail:{type_name}:{recipient}"),
            format!("brainid:otp:interval:mail:{type_name}:{recipient}"),
        )
    }

    #[test]
    fn accepts_unexpired_verification_code() {
        let store = Arc::new(RecordingStore::new());
        store.push_has_key(true);
        store.push_has_key(true);
        store.push_increment(Some(1));
        let service = service(
            store.clone(),
            Arc::new(RecordingMailPublisher::default()),
            Arc::new(RecordingSmsPublisher::default()),
        );
        let accepted = service
            .check_otp(
                MailType::Login.code_str(),
                MessageNoticeChannel::Mail,
                "user@example.com",
                "123456",
            )
            .unwrap();
        assert!(accepted);
        let (code_key, check_key, _) = keys("login", "user@example.com");
        assert!(
            store
                .operations()
                .contains(&Operation::DeleteMany(vec![code_key, check_key]))
        );
    }

    #[test]
    fn removes_only_expired_codes_before_verifying() {
        let store = Arc::new(RecordingStore::new());
        store.push_has_key(true);
        store.push_has_key(true);
        store.push_increment(Some(1));
        let service = service(
            store.clone(),
            Arc::new(RecordingMailPublisher::default()),
            Arc::new(RecordingSmsPublisher::default()),
        );
        service
            .check_otp(
                MailType::Login.code_str(),
                MessageNoticeChannel::Mail,
                "user@example.com",
                "123456",
            )
            .unwrap();
        let operations = store.operations();
        let removal = operations
            .iter()
            .find_map(|operation| match operation {
                Operation::RemoveRangeByScore(_, min, max) => Some((*min, *max)),
                _ => None,
            })
            .unwrap();
        assert_eq!(removal.0, f64::NEG_INFINITY);
        assert!(removal.1 <= Utc::now().timestamp() as f64);
        assert!(!operations.iter().any(|operation| matches!(
            operation,
            Operation::RemoveRangeByScore(_, _, max) if *max == f64::INFINITY
        )));
    }

    #[test]
    fn rejects_unknown_verification_code() {
        let store = Arc::new(RecordingStore::new());
        store.push_has_key(true);
        store.push_has_key(true);
        store.push_increment(Some(1));
        store.set_score(None);
        let service = service(
            store,
            Arc::new(RecordingMailPublisher::default()),
            Arc::new(RecordingSmsPublisher::default()),
        );
        assert!(
            !service
                .check_otp(
                    MailType::Login.code_str(),
                    MessageNoticeChannel::Mail,
                    "user@example.com",
                    "000000",
                )
                .unwrap()
        );
    }

    #[test]
    fn rejects_verification_code_when_none_was_sent() {
        let store = Arc::new(RecordingStore::new());
        store.push_has_key(false);
        let service = service(
            store.clone(),
            Arc::new(RecordingMailPublisher::default()),
            Arc::new(RecordingSmsPublisher::default()),
        );
        assert!(
            !service
                .check_otp(
                    SmsType::Login.code_str(),
                    MessageNoticeChannel::Sms,
                    "13800138000",
                    "123456",
                )
                .unwrap()
        );
        assert!(
            !store
                .operations()
                .iter()
                .any(|operation| matches!(operation, Operation::Increment(_)))
        );
    }

    #[test]
    fn rejects_verification_code_after_too_many_attempts() {
        let store = Arc::new(RecordingStore::new());
        store.push_has_key(true);
        store.push_has_key(true);
        store.push_increment(Some(4));
        let service = service(
            store.clone(),
            Arc::new(RecordingMailPublisher::default()),
            Arc::new(RecordingSmsPublisher::default()),
        );
        assert!(
            !service
                .check_otp(
                    MailType::Login.code_str(),
                    MessageNoticeChannel::Mail,
                    "user@example.com",
                    "123456",
                )
                .unwrap()
        );
        let operations = store.operations();
        assert!(
            operations
                .iter()
                .any(|operation| matches!(operation, Operation::DeleteMany(_)))
        );
        assert!(
            !operations
                .iter()
                .any(|operation| matches!(operation, Operation::ZsetScore(_, _)))
        );
    }

    #[test]
    fn sends_verification_code_and_stores_it_with_expiry() {
        let store = Arc::new(RecordingStore::new());
        store.set_if_absent_result(true);
        let mail = Arc::new(RecordingMailPublisher::default());
        let sms = Arc::new(RecordingSmsPublisher::default());
        let service = service(store.clone(), mail.clone(), sms.clone());
        service
            .send_otp(
                "user@example.com",
                MailType::Login.code_str(),
                MessageNoticeChannel::Mail,
            )
            .unwrap();
        let operations = store.operations();
        let (code_key, check_key, interval_key) = keys("login", "user@example.com");
        assert!(operations.contains(&Operation::Delete(code_key.clone())));
        let code = operations
            .iter()
            .find_map(|operation| match operation {
                Operation::ZsetAdd(key, member, _) if *key == code_key => Some(member.clone()),
                _ => None,
            })
            .unwrap();
        assert_eq!(code.len(), 6);
        assert!(code.chars().all(|character| character.is_ascii_digit()));
        assert!(
            operations.iter().any(
                |operation| matches!(operation, Operation::Expire(key, _) if *key == code_key)
            )
        );
        assert!(operations
            .iter()
            .any(|operation| matches!(operation, Operation::Set(key, value, _) if *key == check_key && value == "0")));
        let calls = mail.verify_calls.lock().unwrap().clone();
        assert_eq!(
            calls,
            vec![("user@example.com".to_string(), MailType::Login, code)]
        );
        assert!(sms.verify_calls.lock().unwrap().is_empty());
        assert!(operations.contains(&Operation::SetIfAbsent(
            interval_key,
            "1".to_string(),
            Duration::from_secs(60)
        )));
    }

    #[test]
    fn rejects_sending_within_the_interval_window() {
        let store = Arc::new(RecordingStore::new());
        store.set_if_absent_result(false);
        let mail = Arc::new(RecordingMailPublisher::default());
        let service = service(
            store,
            mail.clone(),
            Arc::new(RecordingSmsPublisher::default()),
        );
        let error = service
            .send_otp(
                "user@example.com",
                MailType::Login.code_str(),
                MessageNoticeChannel::Mail,
            )
            .unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get_locale(Locale::ZhCn, "error.core.otp.send_too_frequently", &[])
        );
        assert!(mail.verify_calls.lock().unwrap().is_empty());
    }

    #[test]
    fn fails_when_code_cannot_be_published() {
        let store = Arc::new(RecordingStore::new());
        store.set_if_absent_result(true);
        let mail = Arc::new(RecordingMailPublisher {
            fail: true,
            ..RecordingMailPublisher::default()
        });
        let service = service(
            store.clone(),
            mail,
            Arc::new(RecordingSmsPublisher::default()),
        );
        let error = service
            .send_otp(
                "user@example.com",
                MailType::Login.code_str(),
                MessageNoticeChannel::Mail,
            )
            .unwrap_err();
        assert_eq!(error.error_code(), "otp_send_error");
        assert_eq!(error.description(), "smtp down");
        let operations = store.operations();
        let (code_key, check_key, interval_key) = keys("login", "user@example.com");
        assert!(operations.contains(&Operation::DeleteMany(vec![
            code_key,
            check_key,
            interval_key
        ])));
    }
}
