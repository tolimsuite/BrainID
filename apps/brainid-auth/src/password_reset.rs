use std::sync::Arc;

use brainid_communal::entity::account::UserEntity;
use brainid_communal::enums::{MailType, MessageNoticeChannel, SmsType};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::security::password::exception::password_invalid;
use brainid_support::util::email::is_email_validate;
use brainid_support::util::phone::{get_phone_number, is_phone_validate};
use chrono::{Local, NaiveDateTime};

use crate::ports::{
    OtpPort, PasswordEncoder, PasswordPolicy, PasswordResetTokenStore, PasswordResetUserRepository,
    SessionRevocation,
};

pub const FORGET_PASSWORD_TOKEN_ID: &str = "FORGET_PASSWORD_TOKEN_ID";
pub const RESET_TOKEN_TTL_SECONDS: u64 = 600;

pub struct PasswordResetService {
    pub users: Arc<dyn PasswordResetUserRepository>,
    pub otp: Arc<dyn OtpPort>,
    pub tokens: Arc<dyn PasswordResetTokenStore>,
    pub encoder: Arc<dyn PasswordEncoder>,
    pub policy: Arc<dyn PasswordPolicy>,
    pub sessions: Arc<dyn SessionRevocation>,
}

impl PasswordResetService {
    pub fn new(
        users: Arc<dyn PasswordResetUserRepository>,
        otp: Arc<dyn OtpPort>,
        tokens: Arc<dyn PasswordResetTokenStore>,
        encoder: Arc<dyn PasswordEncoder>,
        policy: Arc<dyn PasswordPolicy>,
        sessions: Arc<dyn SessionRevocation>,
    ) -> Self {
        Self {
            users,
            otp,
            tokens,
            encoder,
            policy,
            sessions,
        }
    }

    pub async fn forget_password_code(&self, recipient: &str) -> Result<bool, BrainIdException> {
        let is_email = is_email_validate(recipient);
        if !is_email && !is_phone_validate(recipient) {
            tracing::info!(
                "{}",
                Messages::get0("log.uc.account.forget_password_invalid_recipient")
            );
            return Err(BrainIdException::new(Messages::get0(
                "error.uc.account.invalid_recipient",
            )));
        }
        if is_email {
            if self.users.find_by_email(recipient).await?.is_some() {
                self.send_otp_ignoring_throttle(
                    recipient,
                    MailType::ForgetPassword.code_str(),
                    MessageNoticeChannel::Mail,
                )
                .await?;
            } else {
                tracing::info!(
                    "{}",
                    Messages::get0("log.uc.account.forget_password_unknown_email")
                );
            }
            return Ok(true);
        }
        let phone = get_phone_number(recipient)?;
        if self.users.find_by_phone(&phone).await?.is_some() {
            self.send_otp_ignoring_throttle(
                recipient,
                SmsType::ForgetPassword.code_str(),
                MessageNoticeChannel::Sms,
            )
            .await?;
        } else {
            tracing::info!(
                "{}",
                Messages::get0("log.uc.account.forget_password_unknown_phone")
            );
        }
        Ok(true)
    }

    async fn send_otp_ignoring_throttle(
        &self,
        recipient: &str,
        otp_type: &str,
        channel: MessageNoticeChannel,
    ) -> Result<(), BrainIdException> {
        match self.otp.send_otp(recipient, otp_type, channel).await {
            Ok(()) => Ok(()),
            Err(exception) if is_otp_too_frequent(&exception) => {
                tracing::debug!("{}", Messages::get0("error.core.otp.send_too_frequently"));
                Ok(())
            }
            Err(exception) => Err(exception),
        }
    }

    pub async fn prepare_forget_password(
        &self,
        recipient: &str,
        code: &str,
        session_id: &str,
    ) -> Result<bool, BrainIdException> {
        let mut check_otp = false;
        let mut user: Option<UserEntity> = None;
        if is_email_validate(recipient) {
            user = self.users.find_by_email(recipient).await?;
            if user.is_some() {
                check_otp = self
                    .otp
                    .check_otp(
                        MailType::ForgetPassword.code_str(),
                        MessageNoticeChannel::Mail,
                        recipient,
                        code,
                    )
                    .await?;
            }
        } else if is_phone_validate(recipient) {
            let phone = get_phone_number(recipient)?;
            user = self.users.find_by_phone(&phone).await?;
            if user.is_some() {
                check_otp = self
                    .otp
                    .check_otp(
                        SmsType::ForgetPassword.code_str(),
                        MessageNoticeChannel::Sms,
                        recipient,
                        code,
                    )
                    .await?;
            }
        }
        if !check_otp {
            return Err(BrainIdException::new(Messages::get0(
                "error.status.ex000102",
            )));
        }
        let token_id = uuid::Uuid::new_v4().to_string();
        let user_id = user
            .and_then(|user| user.base.id)
            .filter(|id| !id.is_empty())
            .ok_or_else(|| {
                BrainIdException::new(Messages::get0("error.uc.userdetail.operation_failed"))
            })?;
        self.tokens
            .save_token(session_id, &token_id, &user_id, RESET_TOKEN_TTL_SECONDS)
            .await?;
        self.tokens
            .set_session_token_id(session_id, &token_id)
            .await?;
        Ok(true)
    }

    pub async fn forget_password(
        &self,
        new_password: &str,
        session_id: &str,
    ) -> Result<bool, BrainIdException> {
        let Some(token_id) = self.tokens.session_token_id(session_id).await? else {
            self.tokens.remove_session_token_id(session_id).await?;
            return Ok(false);
        };
        let user_id = match self.tokens.token_user_id(session_id, &token_id).await? {
            Some(user_id) => user_id,
            None => {
                self.tokens.remove_session_token_id(session_id).await?;
                return Ok(false);
            }
        };
        let Some(user) = self.users.find_by_id(&user_id).await? else {
            return Ok(false);
        };
        let current_password = user.password.clone().unwrap_or_default();
        if crate::password::matches_blocking(
            self.encoder.clone(),
            new_password.to_string(),
            current_password.clone(),
        )
        .await
        {
            return Err(password_invalid(Messages::get0(
                "error.uc.password.same_as_current",
            )));
        }
        self.policy.validate(&user, new_password).await?;
        let change_time: NaiveDateTime = Local::now().naive_local();
        let encoded =
            crate::password::encode_blocking(self.encoder.clone(), new_password.to_string())
                .await?;
        self.users
            .apply_password_change(&user_id, &encoded, change_time)
            .await?;
        tracing::info!(
            "{}",
            Messages::get(
                "log.uc.account.forget_password_changed",
                &[user_id.clone(), user.username.clone().unwrap_or_default()]
            )
        );
        self.sessions
            .revoke_and_expire_sessions(user.username.as_deref().unwrap_or_default(), None)
            .await?;
        self.tokens.delete_token(session_id, &token_id).await?;
        Ok(true)
    }

    pub async fn reset_password(
        &self,
        old_password: &str,
        new_password: &str,
        user_id: &str,
        current_session_id: Option<&str>,
    ) -> Result<bool, BrainIdException> {
        let Some(user) = self.users.find_by_id(user_id).await? else {
            tracing::error!(
                "{}",
                Messages::get("log.uc.account.user_not_found", &[user_id.to_string()])
            );
            return Err(BrainIdException::detailed(
                "user_not_found_error",
                Messages::get0("error.communal.user.not_found"),
                401,
            ));
        };
        let current_password = user.password.clone().unwrap_or_default();
        if !crate::password::matches_blocking(
            self.encoder.clone(),
            old_password.to_string(),
            current_password.clone(),
        )
        .await
        {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.uc.account.password_reset_failed",
                    &[user_id.to_string()]
                )
            );
            return Err(password_invalid(Messages::get0(
                "error.uc.password.incorrect_current",
            )));
        }
        if crate::password::matches_blocking(
            self.encoder.clone(),
            new_password.to_string(),
            current_password,
        )
        .await
        {
            return Err(password_invalid(Messages::get0(
                "error.uc.password.same_as_current",
            )));
        }
        self.policy.validate(&user, new_password).await?;
        let change_time: NaiveDateTime = Local::now().naive_local();
        let encoded =
            crate::password::encode_blocking(self.encoder.clone(), new_password.to_string())
                .await?;
        self.users
            .apply_password_change(user_id, &encoded, change_time)
            .await?;
        tracing::info!(
            "{}",
            Messages::get("log.uc.account.password_reset", &[user_id.to_string()])
        );
        self.sessions
            .revoke_and_expire_sessions(
                user.username.as_deref().unwrap_or_default(),
                current_session_id,
            )
            .await?;
        Ok(true)
    }
}

pub fn is_otp_too_frequent(exception: &BrainIdException) -> bool {
    exception.description() == Messages::get0("error.core.otp.send_too_frequently")
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use brainid_communal::entity::account::UserEntity;
    use brainid_communal::enums::{MailType, MessageNoticeChannel, SmsType};
    use brainid_support::exception::BrainIdException;
    use brainid_support::i18n::Messages;
    use chrono::NaiveDateTime;

    use super::*;

    #[derive(Default)]
    struct MemoryUsers {
        users: Mutex<HashMap<String, UserEntity>>,
        changes: Mutex<Vec<(String, String, NaiveDateTime)>>,
    }

    impl MemoryUsers {
        fn seed(&self, user: UserEntity) {
            self.users
                .lock()
                .unwrap()
                .insert(user.base.id.clone().unwrap(), user);
        }
        fn by_email(&self, email: &str) -> Option<UserEntity> {
            self.users
                .lock()
                .unwrap()
                .values()
                .find(|user| user.email.as_deref() == Some(email))
                .cloned()
        }
    }

    #[async_trait::async_trait]
    impl PasswordResetUserRepository for MemoryUsers {
        async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self.by_email(email))
        }
        async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self
                .users
                .lock()
                .unwrap()
                .values()
                .find(|user| user.phone.as_deref() == Some(phone))
                .cloned())
        }
        async fn find_by_id(&self, user_id: &str) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self.users.lock().unwrap().get(user_id).cloned())
        }
        async fn apply_password_change(
            &self,
            user_id: &str,
            encoded_password: &str,
            change_time: NaiveDateTime,
        ) -> Result<(), BrainIdException> {
            self.changes.lock().unwrap().push((
                user_id.to_string(),
                encoded_password.to_string(),
                change_time,
            ));
            if let Some(user) = self.users.lock().unwrap().get_mut(user_id) {
                user.password = Some(encoded_password.to_string());
                user.need_change_password = Some(false);
                user.last_update_password_time = Some(change_time);
            }
            Ok(())
        }
    }

    #[derive(Default)]
    struct FakeOtp {
        sends: Mutex<Vec<(String, String, MessageNoticeChannel)>>,
        checks: Mutex<Vec<(String, MessageNoticeChannel, String, String)>>,
        send_error: Mutex<Option<BrainIdException>>,
        check_result: Mutex<bool>,
    }

    #[async_trait::async_trait]
    impl OtpPort for FakeOtp {
        async fn send_otp(
            &self,
            recipient: &str,
            otp_type: &str,
            channel: MessageNoticeChannel,
        ) -> Result<(), BrainIdException> {
            self.sends
                .lock()
                .unwrap()
                .push((recipient.to_string(), otp_type.to_string(), channel));
            if let Some(error) = self.send_error.lock().unwrap().clone() {
                return Err(error);
            }
            Ok(())
        }
        async fn check_otp(
            &self,
            otp_type: &str,
            channel: MessageNoticeChannel,
            recipient: &str,
            code: &str,
        ) -> Result<bool, BrainIdException> {
            self.checks.lock().unwrap().push((
                otp_type.to_string(),
                channel,
                recipient.to_string(),
                code.to_string(),
            ));
            Ok(*self.check_result.lock().unwrap())
        }
    }

    #[derive(Default)]
    struct MemoryTokens {
        tokens: Mutex<HashMap<(String, String), String>>,
        session_tokens: Mutex<HashMap<String, String>>,
        ttl: Mutex<Option<u64>>,
    }

    #[async_trait::async_trait]
    impl PasswordResetTokenStore for MemoryTokens {
        async fn save_token(
            &self,
            session_id: &str,
            token_id: &str,
            user_id: &str,
            ttl_seconds: u64,
        ) -> Result<(), BrainIdException> {
            *self.ttl.lock().unwrap() = Some(ttl_seconds);
            self.tokens.lock().unwrap().insert(
                (session_id.to_string(), token_id.to_string()),
                user_id.to_string(),
            );
            Ok(())
        }
        async fn token_user_id(
            &self,
            session_id: &str,
            token_id: &str,
        ) -> Result<Option<String>, BrainIdException> {
            Ok(self
                .tokens
                .lock()
                .unwrap()
                .get(&(session_id.to_string(), token_id.to_string()))
                .cloned())
        }
        async fn delete_token(
            &self,
            session_id: &str,
            token_id: &str,
        ) -> Result<(), BrainIdException> {
            self.tokens
                .lock()
                .unwrap()
                .remove(&(session_id.to_string(), token_id.to_string()));
            Ok(())
        }
        async fn session_token_id(
            &self,
            session_id: &str,
        ) -> Result<Option<String>, BrainIdException> {
            Ok(self.session_tokens.lock().unwrap().get(session_id).cloned())
        }
        async fn set_session_token_id(
            &self,
            session_id: &str,
            token_id: &str,
        ) -> Result<(), BrainIdException> {
            self.session_tokens
                .lock()
                .unwrap()
                .insert(session_id.to_string(), token_id.to_string());
            Ok(())
        }
        async fn remove_session_token_id(&self, session_id: &str) -> Result<(), BrainIdException> {
            self.session_tokens.lock().unwrap().remove(session_id);
            Ok(())
        }
    }

    #[derive(Default)]
    struct FakeEncoder {
        matches: Mutex<HashMap<(String, String), bool>>,
        encoded: Mutex<String>,
        encode_calls: Mutex<u32>,
    }

    impl PasswordEncoder for FakeEncoder {
        fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
            *self
                .matches
                .lock()
                .unwrap()
                .get(&(raw_password.to_string(), encoded_password.to_string()))
                .unwrap_or(&false)
        }
        fn encode(&self, _raw_password: &str) -> Result<String, BrainIdException> {
            *self.encode_calls.lock().unwrap() += 1;
            Ok(self.encoded.lock().unwrap().clone())
        }
    }

    #[derive(Default)]
    struct FakePolicy {
        calls: Mutex<u32>,
        error: Mutex<Option<BrainIdException>>,
    }

    #[async_trait::async_trait]
    impl PasswordPolicy for FakePolicy {
        async fn validate(
            &self,
            _user: &UserEntity,
            _password: &str,
        ) -> Result<(), BrainIdException> {
            *self.calls.lock().unwrap() += 1;
            if let Some(error) = self.error.lock().unwrap().clone() {
                return Err(error);
            }
            Ok(())
        }
    }

    #[derive(Default)]
    struct FakeSessions {
        calls: Mutex<Vec<(String, Option<String>)>>,
    }

    #[async_trait::async_trait]
    impl SessionRevocation for FakeSessions {
        async fn revoke_and_expire_sessions(
            &self,
            username: &str,
            retained_session_id: Option<&str>,
        ) -> Result<(), BrainIdException> {
            self.calls.lock().unwrap().push((
                username.to_string(),
                retained_session_id.map(str::to_string),
            ));
            Ok(())
        }
    }

    struct Fixture {
        users: Arc<MemoryUsers>,
        otp: Arc<FakeOtp>,
        tokens: Arc<MemoryTokens>,
        encoder: Arc<FakeEncoder>,
        policy: Arc<FakePolicy>,
        sessions: Arc<FakeSessions>,
        service: PasswordResetService,
    }

    fn user(email: &str, phone: &str) -> UserEntity {
        UserEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some("user-1".into()),
                ..Default::default()
            },
            username: Some("alice".into()),
            password: Some("old-hash".into()),
            email: Some(email.into()),
            phone: Some(phone.into()),
            need_change_password: Some(true),
            ..UserEntity::default()
        }
    }

    fn fixture() -> Fixture {
        let users = Arc::new(MemoryUsers::default());
        let otp = Arc::new(FakeOtp::default());
        let tokens = Arc::new(MemoryTokens::default());
        let encoder = Arc::new(FakeEncoder::default());
        *encoder.encoded.lock().unwrap() = "new-hash".into();
        encoder
            .matches
            .lock()
            .unwrap()
            .insert(("new-password".into(), "old-hash".into()), false);
        encoder
            .matches
            .lock()
            .unwrap()
            .insert(("old-password".into(), "old-hash".into()), true);
        let policy = Arc::new(FakePolicy::default());
        let sessions = Arc::new(FakeSessions::default());
        let service = PasswordResetService::new(
            users.clone(),
            otp.clone(),
            tokens.clone(),
            encoder.clone(),
            policy.clone(),
            sessions.clone(),
        );
        Fixture {
            users,
            otp,
            tokens,
            encoder,
            policy,
            sessions,
            service,
        }
    }

    #[tokio::test]
    async fn returns_success_for_unknown_email_without_sending_otp() {
        let fixture = fixture();
        assert!(
            fixture
                .service
                .forget_password_code("unknown@example.com")
                .await
                .unwrap()
        );
        assert!(fixture.otp.sends.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn returns_the_same_success_when_email_or_phone_send_is_throttled() {
        let fixture = fixture();
        fixture.users.seed(user("user@example.com", "13800138000"));
        *fixture.otp.send_error.lock().unwrap() = Some(BrainIdException::new(Messages::get0(
            "error.core.otp.send_too_frequently",
        )));
        assert!(
            fixture
                .service
                .forget_password_code("user@example.com")
                .await
                .unwrap()
        );
        assert!(
            fixture
                .service
                .forget_password_code("13800138000")
                .await
                .unwrap()
        );
        assert_eq!(fixture.otp.sends.lock().unwrap().len(), 2);
    }

    #[tokio::test]
    async fn propagates_reset_otp_send_failures_other_than_throttling() {
        let fixture = fixture();
        fixture.users.seed(user("user@example.com", "13800138000"));
        *fixture.otp.send_error.lock().unwrap() = Some(BrainIdException::new("smtp down"));
        assert!(
            fixture
                .service
                .forget_password_code("user@example.com")
                .await
                .is_err()
        );
    }

    #[tokio::test]
    async fn sends_otp_for_known_email_and_phone() {
        let fixture = fixture();
        fixture.users.seed(user("user@example.com", "13800138000"));
        assert!(
            fixture
                .service
                .forget_password_code("user@example.com")
                .await
                .unwrap()
        );
        assert!(
            fixture
                .service
                .forget_password_code("13800138000")
                .await
                .unwrap()
        );
        let sends = fixture.otp.sends.lock().unwrap();
        assert_eq!(
            sends[0],
            (
                "user@example.com".into(),
                MailType::ForgetPassword.code_str().into(),
                MessageNoticeChannel::Mail
            )
        );
        assert_eq!(
            sends[1],
            (
                "13800138000".into(),
                SmsType::ForgetPassword.code_str().into(),
                MessageNoticeChannel::Sms
            )
        );
    }

    #[tokio::test]
    async fn rejects_a_recipient_that_is_neither_email_nor_phone() {
        let fixture = fixture();
        assert!(
            fixture
                .service
                .forget_password_code("not-a-recipient")
                .await
                .is_err()
        );
        assert!(fixture.otp.sends.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn prepare_forget_password_rejects_a_bad_code_and_accepts_a_valid_one() {
        let fixture = fixture();
        fixture.users.seed(user("user@example.com", "13800138000"));
        assert!(
            fixture
                .service
                .prepare_forget_password("user@example.com", "000000", "session-1")
                .await
                .is_err()
        );
        *fixture.otp.check_result.lock().unwrap() = true;
        assert!(
            fixture
                .service
                .prepare_forget_password("user@example.com", "123456", "session-1")
                .await
                .unwrap()
        );
        assert_eq!(
            *fixture.tokens.ttl.lock().unwrap(),
            Some(RESET_TOKEN_TTL_SECONDS)
        );
        assert!(
            fixture
                .tokens
                .session_token_id("session-1")
                .await
                .unwrap()
                .is_some()
        );
    }

    fn seed_ready_forget(fixture: &Fixture) {
        fixture.users.seed(user("user@example.com", "13800138000"));
        let session = "session-1";
        fixture
            .tokens
            .tokens
            .lock()
            .unwrap()
            .insert((session.into(), "token-id".into()), "user-1".into());
        fixture
            .tokens
            .session_tokens
            .lock()
            .unwrap()
            .insert(session.into(), "token-id".into());
    }

    #[tokio::test]
    async fn forgot_password_rejects_current_password_reuse_and_policy_violations() {
        let fixture = fixture();
        seed_ready_forget(&fixture);
        fixture
            .encoder
            .matches
            .lock()
            .unwrap()
            .insert(("new-password".into(), "old-hash".into()), true);
        let error = fixture
            .service
            .forget_password("new-password", "session-1")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "password_invalid");
        assert_eq!(*fixture.policy.calls.lock().unwrap(), 0);
        assert!(fixture.users.changes.lock().unwrap().is_empty());

        fixture
            .encoder
            .matches
            .lock()
            .unwrap()
            .insert(("new-password".into(), "old-hash".into()), false);
        *fixture.policy.error.lock().unwrap() =
            Some(brainid_support::security::password::exception::password_invalid("weak"));
        assert!(
            fixture
                .service
                .forget_password("new-password", "session-1")
                .await
                .is_err()
        );
        assert!(fixture.users.changes.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn forgot_password_records_history_and_clears_forced_password_change() {
        let fixture = fixture();
        seed_ready_forget(&fixture);
        assert!(
            fixture
                .service
                .forget_password("new-password", "session-1")
                .await
                .unwrap()
        );
        {
            let changes = fixture.users.changes.lock().unwrap();
            assert_eq!(changes.len(), 1);
            assert_eq!(changes[0].0, "user-1");
            assert_eq!(changes[0].1, "new-hash");
        }
        let stored = fixture.users.by_email("user@example.com").unwrap();
        assert_eq!(stored.password.as_deref(), Some("new-hash"));
        assert_eq!(stored.need_change_password, Some(false));
        assert_eq!(
            fixture.sessions.calls.lock().unwrap().as_slice(),
            &[("alice".to_string(), None)]
        );
        assert!(
            fixture
                .tokens
                .token_user_id("session-1", "token-id")
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn forgot_password_returns_false_when_the_token_is_gone() {
        let fixture = fixture();
        fixture.users.seed(user("user@example.com", "13800138000"));
        assert!(
            !fixture
                .service
                .forget_password("new-password", "session-1")
                .await
                .unwrap()
        );
    }

    #[tokio::test]
    async fn authenticated_reset_revokes_sessions_but_retains_the_current_http_session() {
        let fixture = fixture();
        fixture.users.seed(user("user@example.com", "13800138000"));
        assert!(
            fixture
                .service
                .reset_password(
                    "old-password",
                    "new-password",
                    "user-1",
                    Some("current-session")
                )
                .await
                .unwrap()
        );
        assert_eq!(
            fixture.sessions.calls.lock().unwrap().as_slice(),
            &[("alice".to_string(), Some("current-session".to_string()))]
        );
        assert_eq!(fixture.users.changes.lock().unwrap().len(), 1);
    }

    #[tokio::test]
    async fn reset_password_rejects_an_incorrect_old_password() {
        let fixture = fixture();
        fixture.users.seed(user("user@example.com", "13800138000"));
        let error = fixture
            .service
            .reset_password("wrong", "new-password", "user-1", None)
            .await
            .unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.uc.password.incorrect_current")
        );
        assert!(fixture.users.changes.lock().unwrap().is_empty());
    }
}
