use std::collections::BTreeMap;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::entity::account::UserEntity;
use brainid_communal::entity::account::row::UserIdpBindRow;
use brainid_communal::entity::authn::IdentityProviderEntity;
use brainid_communal::enums::{MailType, MessageNoticeChannel, SmsType};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::util::phone::{get_phone_area_code, get_phone_number};
use chrono::{Local, NaiveDateTime};

use crate::error::ApiError;
use crate::password::PasswordEncoder;

use super::model::{
    BoundIdpListResult, ChangeEmailRequest, ChangePasswordRequest, ChangePhoneRequest,
    PrepareChangeEmailRequest, PrepareChangePasswordRequest, PrepareChangePhoneRequest,
    ResetPasswordRequest, UpdateUserInfoRequest, to_bound_idp_list,
};

#[async_trait]
pub trait AccountStore: Send + Sync {
    async fn find_user_by_id(&self, id: &str) -> Result<Option<UserEntity>, ApiError>;
    async fn find_user_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, ApiError>;
    async fn find_user_by_email(&self, email: &str) -> Result<Option<UserEntity>, ApiError>;
    async fn update_profile(
        &self,
        id: &str,
        full_name: Option<&str>,
        nick_name: Option<&str>,
        avatar: Option<&str>,
        actor: &str,
    ) -> Result<(), ApiError>;
    async fn ensure_user_detail(&self, user_id: &str, actor: &str) -> Result<(), ApiError>;
    async fn persist_password_change(
        &self,
        user_id: &str,
        encoded_password: &str,
        change_time: NaiveDateTime,
        actor: &str,
    ) -> Result<(), ApiError>;
    async fn update_phone(
        &self,
        id: &str,
        phone: &str,
        area_code: &str,
        actor: &str,
    ) -> Result<(), ApiError>;
    async fn update_email(&self, id: &str, email: &str, actor: &str) -> Result<(), ApiError>;
    async fn list_enabled_displayed_identity_providers(
        &self,
    ) -> Result<Vec<IdentityProviderEntity>, ApiError>;
    async fn list_user_idp_bindings(&self, user_id: &str) -> Result<Vec<UserIdpBindRow>, ApiError>;
    async fn delete_user_idp_binding(&self, id: &str, user_id: &str) -> Result<bool, ApiError>;
}

#[async_trait]
pub trait PasswordPolicy: Send + Sync {
    async fn validate(&self, user: &UserEntity, password: &str) -> Result<(), ApiError>;
}

#[async_trait]
pub trait MessageGateway: Send + Sync {
    async fn send_otp(
        &self,
        recipient: &str,
        otp_type: &str,
        channel: MessageNoticeChannel,
    ) -> Result<(), ApiError>;
    async fn check_otp(
        &self,
        otp_type: &str,
        channel: MessageNoticeChannel,
        recipient: &str,
        code: &str,
    ) -> Result<bool, ApiError>;
    async fn publish_sms(
        &self,
        sms_type: SmsType,
        recipient: &str,
        parameters: &BTreeMap<String, String>,
    ) -> Result<(), ApiError>;
}

#[async_trait]
pub trait SessionTerminator: Send + Sync {
    async fn terminate_user_sessions(&self, username: &str) -> Result<(), ApiError>;
}

pub fn password_invalid(message: String) -> BrainIdException {
    BrainIdException::detailed("password_invalid", message, 400)
}

pub fn info_validity_fail() -> BrainIdException {
    BrainIdException::new(Messages::get0("error.status.ex000102"))
}

pub fn user_not_found() -> BrainIdException {
    BrainIdException::detailed(
        "user_not_found_error",
        Messages::get0("error.communal.user.not_found"),
        401,
    )
}

fn is_not_blank(value: Option<&str>) -> bool {
    value.is_some_and(|text| text.chars().any(|character| !character.is_whitespace()))
}

fn update_password_otp_type(channel: MessageNoticeChannel) -> &'static str {
    match channel {
        MessageNoticeChannel::Sms => SmsType::UpdatePassword.code_str(),
        MessageNoticeChannel::Mail => MailType::UpdatePassword.code_str(),
    }
}

pub struct AccountService {
    store: Arc<dyn AccountStore>,
    encoder: Arc<dyn PasswordEncoder>,
    policy: Arc<dyn PasswordPolicy>,
    messages: Arc<dyn MessageGateway>,
    sessions: Arc<dyn SessionTerminator>,
    idp_auth_base_url: String,
}

impl AccountService {
    pub fn new(
        store: Arc<dyn AccountStore>,
        encoder: Arc<dyn PasswordEncoder>,
        policy: Arc<dyn PasswordPolicy>,
        messages: Arc<dyn MessageGateway>,
        sessions: Arc<dyn SessionTerminator>,
        idp_auth_base_url: impl Into<String>,
    ) -> Self {
        Self {
            store,
            encoder,
            policy,
            messages,
            sessions,
            idp_auth_base_url: idp_auth_base_url.into(),
        }
    }

    async fn get_current_user(&self, user_id: &str) -> Result<UserEntity, ApiError> {
        match self.store.find_user_by_id(user_id).await? {
            Some(user) => Ok(user),
            None => {
                tracing::error!(
                    "{}",
                    Messages::get("log.uc.account.user_not_found", &[user_id.to_string()])
                );
                Err(user_not_found().into())
            }
        }
    }

    async fn validated_password(
        &self,
        user_id: &str,
        password: &str,
    ) -> Result<UserEntity, ApiError> {
        let user = self.get_current_user(user_id).await?;
        let matches = self
            .encoder
            .matches(password, user.password.as_deref().unwrap_or_default());
        if !matches {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.uc.account.password_mismatch",
                    &[user.base.id.clone().unwrap_or_default()],
                )
            );
            return Err(
                password_invalid(Messages::get0("error.uc.password.incorrect_current")).into(),
            );
        }
        Ok(user)
    }

    pub async fn change_info(
        &self,
        user_id: &str,
        request: UpdateUserInfoRequest,
    ) -> Result<bool, ApiError> {
        let user = self.get_current_user(user_id).await?;
        self.store
            .update_profile(
                user.base.id.as_deref().unwrap_or_default(),
                request.full_name.as_deref(),
                request.nick_name.as_deref(),
                request.avatar.as_deref(),
                user_id,
            )
            .await?;
        self.store.ensure_user_detail(user_id, user_id).await?;
        Ok(true)
    }

    pub async fn change_password(
        &self,
        user_id: &str,
        request: ChangePasswordRequest,
    ) -> Result<bool, ApiError> {
        let channel = request.channel.unwrap_or(MessageNoticeChannel::Sms);
        let user = self.get_current_user(user_id).await?;
        let recipient = match channel {
            MessageNoticeChannel::Sms => user.phone.clone().unwrap_or_default(),
            MessageNoticeChannel::Mail => user.email.clone().unwrap_or_default(),
        };
        let verified = self
            .messages
            .check_otp(
                update_password_otp_type(channel),
                channel,
                &recipient,
                request.verify_code.as_deref().unwrap_or_default(),
            )
            .await?;
        if !verified {
            return Err(info_validity_fail().into());
        }
        let new_password = request.new_password.as_deref().unwrap_or_default();
        if self
            .encoder
            .matches(new_password, user.password.as_deref().unwrap_or_default())
        {
            return Err(
                password_invalid(Messages::get0("error.uc.password.same_as_current")).into(),
            );
        }
        self.policy.validate(&user, new_password).await?;
        let change_time = Local::now().naive_local();
        let encoded = self.encoder.encode(new_password)?;
        let id = user.base.id.clone().unwrap_or_default();
        self.store
            .persist_password_change(&id, &encoded, change_time, user_id)
            .await?;
        tracing::info!(
            "{}",
            Messages::get("log.uc.account.password_changed", std::slice::from_ref(&id),)
        );
        self.sessions
            .terminate_user_sessions(user.username.as_deref().unwrap_or_default())
            .await?;
        Ok(true)
    }

    pub async fn reset_password(
        &self,
        user_id: &str,
        request: ResetPasswordRequest,
    ) -> Result<bool, ApiError> {
        let user = self.get_current_user(user_id).await?;
        let id = user.base.id.clone().unwrap_or_default();
        let old_password = request.old_password.as_deref().unwrap_or_default();
        if !self
            .encoder
            .matches(old_password, user.password.as_deref().unwrap_or_default())
        {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.uc.account.password_reset_failed",
                    std::slice::from_ref(&id),
                )
            );
            return Err(
                password_invalid(Messages::get0("error.uc.password.incorrect_current")).into(),
            );
        }
        let new_password = request.new_password.as_deref().unwrap_or_default();
        if self
            .encoder
            .matches(new_password, user.password.as_deref().unwrap_or_default())
        {
            return Err(
                password_invalid(Messages::get0("error.uc.password.same_as_current")).into(),
            );
        }
        self.policy.validate(&user, new_password).await?;
        let change_time = Local::now().naive_local();
        let encoded = self.encoder.encode(new_password)?;
        self.store
            .persist_password_change(&id, &encoded, change_time, user_id)
            .await?;
        tracing::info!("{}", Messages::get("log.uc.account.password_reset", &[id]));
        self.sessions
            .terminate_user_sessions(user.username.as_deref().unwrap_or_default())
            .await?;
        Ok(true)
    }

    pub async fn prepare_change_password(
        &self,
        user_id: &str,
        request: PrepareChangePasswordRequest,
    ) -> Result<bool, ApiError> {
        let channel = request.channel.unwrap_or(MessageNoticeChannel::Sms);
        let user = self.get_current_user(user_id).await?;
        let recipient = match channel {
            MessageNoticeChannel::Sms => user.phone.unwrap_or_default(),
            MessageNoticeChannel::Mail => user.email.unwrap_or_default(),
        };
        self.messages
            .send_otp(&recipient, update_password_otp_type(channel), channel)
            .await?;
        Ok(true)
    }

    pub async fn prepare_change_phone(
        &self,
        user_id: &str,
        request: PrepareChangePhoneRequest,
    ) -> Result<bool, ApiError> {
        let user = self
            .validated_password(user_id, request.password.as_deref().unwrap_or_default())
            .await?;
        let otp_type = if is_not_blank(user.phone.as_deref()) {
            SmsType::UpdatePhone.code_str()
        } else {
            SmsType::BindPhone.code_str()
        };
        self.messages
            .send_otp(
                request.phone.as_deref().unwrap_or_default(),
                otp_type,
                MessageNoticeChannel::Sms,
            )
            .await?;
        Ok(true)
    }

    pub async fn change_phone(
        &self,
        user_id: &str,
        request: ChangePhoneRequest,
    ) -> Result<bool, ApiError> {
        let user = self.get_current_user(user_id).await?;
        let phone = request.phone.clone().unwrap_or_default();
        let otp_type = if is_not_blank(user.phone.as_deref()) {
            SmsType::UpdatePhone.code_str()
        } else {
            SmsType::BindPhone.code_str()
        };
        let verified = self
            .messages
            .check_otp(
                otp_type,
                MessageNoticeChannel::Sms,
                &phone,
                request.otp.as_deref().unwrap_or_default(),
            )
            .await?;
        if !verified {
            return Err(info_validity_fail().into());
        }
        let phone_number = get_phone_number(&phone)?;
        let phone_area_code = get_phone_area_code(&phone)?;
        if let Some(existing) = self.store.find_user_by_phone(&phone_number).await? {
            let same_user = existing.base.id == user.base.id;
            if !same_user {
                return Err(BrainIdException::new(Messages::get(
                    "error.uc.account.phone_in_use",
                    std::slice::from_ref(&phone),
                ))
                .into());
            }
        }
        let id = user.base.id.clone().unwrap_or_default();
        self.store
            .update_phone(&id, &phone_number, &phone_area_code, user_id)
            .await?;
        let mut parameters = BTreeMap::new();
        parameters.insert(
            "username".to_string(),
            user.username.clone().unwrap_or_default(),
        );
        self.messages
            .publish_sms(SmsType::BindPhoneSuccess, &phone, &parameters)
            .await?;
        Ok(true)
    }

    pub async fn prepare_change_email(
        &self,
        user_id: &str,
        request: PrepareChangeEmailRequest,
    ) -> Result<bool, ApiError> {
        let user = self
            .validated_password(user_id, request.password.as_deref().unwrap_or_default())
            .await?;
        let otp_type = if is_not_blank(user.email.as_deref()) {
            MailType::UpdateBindMail.code_str()
        } else {
            MailType::BindEmail.code_str()
        };
        self.messages
            .send_otp(
                request.email.as_deref().unwrap_or_default(),
                otp_type,
                MessageNoticeChannel::Mail,
            )
            .await?;
        Ok(true)
    }

    pub async fn change_email(
        &self,
        user_id: &str,
        request: ChangeEmailRequest,
    ) -> Result<bool, ApiError> {
        let user = self.get_current_user(user_id).await?;
        let email = request.email.clone().unwrap_or_default();
        let otp_type = if is_not_blank(user.email.as_deref()) {
            MailType::UpdateBindMail.code_str()
        } else {
            MailType::BindEmail.code_str()
        };
        let verified = self
            .messages
            .check_otp(
                otp_type,
                MessageNoticeChannel::Mail,
                &email,
                request.otp.as_deref().unwrap_or_default(),
            )
            .await?;
        if !verified {
            return Err(info_validity_fail().into());
        }
        if let Some(existing) = self.store.find_user_by_email(&email).await? {
            let same_user = existing.base.id == user.base.id;
            if !same_user {
                return Err(BrainIdException::new(Messages::get(
                    "error.uc.account.email_in_use",
                    std::slice::from_ref(&email),
                ))
                .into());
            }
        }
        let id = user.base.id.clone().unwrap_or_default();
        self.store.update_email(&id, &email, user_id).await?;
        Ok(true)
    }

    pub async fn get_bound_idp_list(
        &self,
        user_id: &str,
    ) -> Result<Vec<BoundIdpListResult>, ApiError> {
        let providers = self
            .store
            .list_enabled_displayed_identity_providers()
            .await?;
        let bindings = self.store.list_user_idp_bindings(user_id).await?;
        Ok(to_bound_idp_list(
            &providers,
            &bindings,
            &self.idp_auth_base_url,
        )?)
    }

    pub async fn unbind_idp(&self, user_id: &str, id: &str) -> Result<bool, ApiError> {
        let _ = self.get_current_user(user_id).await?;
        let deleted = self.store.delete_user_idp_binding(id, user_id).await?;
        if !deleted {
            return Err(BrainIdException::with_status(
                Messages::get0("error.uc.idp.user_not_bound"),
                404,
            )
            .into());
        }
        Ok(true)
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use brainid_support::repository::base::BaseEntity;

    use super::*;

    type PasswordChange = (String, String);
    type PhoneUpdate = (String, String, String);
    type EmailUpdate = (String, String);
    type ProfileUpdate = (Option<String>, Option<String>, Option<String>);
    type SentOtp = (String, String, MessageNoticeChannel);
    type CheckedOtp = (String, Option<MessageNoticeChannel>, String, String);
    type PublishedSms = (SmsType, String, BTreeMap<String, String>);

    #[derive(Default)]
    struct FakeStore {
        user: Mutex<Option<UserEntity>>,
        phone_match: Mutex<Option<UserEntity>>,
        email_match: Mutex<Option<UserEntity>>,
        password_change: Mutex<Option<PasswordChange>>,
        phone_update: Mutex<Option<PhoneUpdate>>,
        email_update: Mutex<Option<EmailUpdate>>,
        profile_update: Mutex<Option<ProfileUpdate>>,
        detail_ensured: Mutex<bool>,
        providers: Vec<IdentityProviderEntity>,
        bindings: Mutex<Vec<UserIdpBindRow>>,
        deleted_binding: Mutex<Option<String>>,
    }

    #[async_trait]
    impl AccountStore for FakeStore {
        async fn find_user_by_id(&self, _id: &str) -> Result<Option<UserEntity>, ApiError> {
            Ok(self.user.lock().unwrap().clone())
        }

        async fn find_user_by_phone(&self, _phone: &str) -> Result<Option<UserEntity>, ApiError> {
            Ok(self.phone_match.lock().unwrap().clone())
        }

        async fn find_user_by_email(&self, _email: &str) -> Result<Option<UserEntity>, ApiError> {
            Ok(self.email_match.lock().unwrap().clone())
        }

        async fn update_profile(
            &self,
            _id: &str,
            full_name: Option<&str>,
            nick_name: Option<&str>,
            avatar: Option<&str>,
            _actor: &str,
        ) -> Result<(), ApiError> {
            *self.profile_update.lock().unwrap() = Some((
                full_name.map(str::to_string),
                nick_name.map(str::to_string),
                avatar.map(str::to_string),
            ));
            Ok(())
        }

        async fn ensure_user_detail(&self, _user_id: &str, _actor: &str) -> Result<(), ApiError> {
            *self.detail_ensured.lock().unwrap() = true;
            Ok(())
        }

        async fn persist_password_change(
            &self,
            user_id: &str,
            encoded_password: &str,
            _change_time: NaiveDateTime,
            _actor: &str,
        ) -> Result<(), ApiError> {
            *self.password_change.lock().unwrap() =
                Some((user_id.to_string(), encoded_password.to_string()));
            Ok(())
        }

        async fn update_phone(
            &self,
            id: &str,
            phone: &str,
            area_code: &str,
            _actor: &str,
        ) -> Result<(), ApiError> {
            *self.phone_update.lock().unwrap() =
                Some((id.to_string(), phone.to_string(), area_code.to_string()));
            Ok(())
        }

        async fn update_email(&self, id: &str, email: &str, _actor: &str) -> Result<(), ApiError> {
            *self.email_update.lock().unwrap() = Some((id.to_string(), email.to_string()));
            Ok(())
        }

        async fn list_enabled_displayed_identity_providers(
            &self,
        ) -> Result<Vec<IdentityProviderEntity>, ApiError> {
            Ok(self.providers.clone())
        }

        async fn list_user_idp_bindings(
            &self,
            _user_id: &str,
        ) -> Result<Vec<UserIdpBindRow>, ApiError> {
            Ok(self.bindings.lock().unwrap().clone())
        }

        async fn delete_user_idp_binding(
            &self,
            id: &str,
            _user_id: &str,
        ) -> Result<bool, ApiError> {
            *self.deleted_binding.lock().unwrap() = Some(id.to_string());
            Ok(self
                .bindings
                .lock()
                .unwrap()
                .iter()
                .any(|binding| binding.id.as_deref() == Some(id)))
        }
    }

    struct PlainEncoder;

    impl PasswordEncoder for PlainEncoder {
        fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
            raw_password == encoded_password
        }

        fn encode(&self, _raw_password: &str) -> Result<String, BrainIdException> {
            Ok("encoded-password".to_string())
        }
    }

    #[derive(Default)]
    struct RecordingPolicy {
        validated: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl PasswordPolicy for RecordingPolicy {
        async fn validate(&self, _user: &UserEntity, password: &str) -> Result<(), ApiError> {
            self.validated.lock().unwrap().push(password.to_string());
            Ok(())
        }
    }

    #[derive(Default)]
    struct FakeMessages {
        sent: Mutex<Vec<SentOtp>>,
        checked: Mutex<Vec<CheckedOtp>>,
        sms_published: Mutex<Vec<PublishedSms>>,
        otp_valid: Mutex<bool>,
    }

    #[async_trait]
    impl MessageGateway for FakeMessages {
        async fn send_otp(
            &self,
            recipient: &str,
            otp_type: &str,
            channel: MessageNoticeChannel,
        ) -> Result<(), ApiError> {
            self.sent
                .lock()
                .unwrap()
                .push((recipient.to_string(), otp_type.to_string(), channel));
            Ok(())
        }

        async fn check_otp(
            &self,
            otp_type: &str,
            channel: MessageNoticeChannel,
            recipient: &str,
            code: &str,
        ) -> Result<bool, ApiError> {
            self.checked.lock().unwrap().push((
                otp_type.to_string(),
                Some(channel),
                recipient.to_string(),
                code.to_string(),
            ));
            Ok(*self.otp_valid.lock().unwrap())
        }

        async fn publish_sms(
            &self,
            sms_type: SmsType,
            recipient: &str,
            parameters: &BTreeMap<String, String>,
        ) -> Result<(), ApiError> {
            self.sms_published.lock().unwrap().push((
                sms_type,
                recipient.to_string(),
                parameters.clone(),
            ));
            Ok(())
        }
    }

    #[derive(Default)]
    struct FakeSessions {
        terminated: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl SessionTerminator for FakeSessions {
        async fn terminate_user_sessions(&self, username: &str) -> Result<(), ApiError> {
            self.terminated.lock().unwrap().push(username.to_string());
            Ok(())
        }
    }

    fn user() -> UserEntity {
        UserEntity {
            base: BaseEntity {
                id: Some("user-1".to_string()),
                ..BaseEntity::default()
            },
            username: Some("alice".to_string()),
            phone: Some("13800000000".to_string()),
            email: Some("alice@example.com".to_string()),
            password: Some("old-password".to_string()),
            ..UserEntity::default()
        }
    }

    struct Harness {
        store: Arc<FakeStore>,
        policy: Arc<RecordingPolicy>,
        messages: Arc<FakeMessages>,
        sessions: Arc<FakeSessions>,
        service: AccountService,
    }

    fn harness() -> Harness {
        let store = Arc::new(FakeStore {
            user: Mutex::new(Some(user())),
            ..FakeStore::default()
        });
        let policy = Arc::new(RecordingPolicy::default());
        let messages = Arc::new(FakeMessages {
            otp_valid: Mutex::new(true),
            ..FakeMessages::default()
        });
        let sessions = Arc::new(FakeSessions::default());
        let service = AccountService::new(
            store.clone(),
            Arc::new(PlainEncoder),
            policy.clone(),
            messages.clone(),
            sessions.clone(),
            "https://sso.example.com",
        );
        Harness {
            store,
            policy,
            messages,
            sessions,
            service,
        }
    }

    #[tokio::test]
    async fn change_password_records_history_and_terminates_sessions() {
        let h = harness();
        let changed = h
            .service
            .change_password(
                "user-1",
                ChangePasswordRequest {
                    new_password: Some("new-password".to_string()),
                    verify_code: Some("123456".to_string()),
                    channel: Some(MessageNoticeChannel::Sms),
                },
            )
            .await
            .unwrap();
        assert!(changed);
        assert_eq!(
            h.store.password_change.lock().unwrap().as_ref().unwrap(),
            &("user-1".to_string(), "encoded-password".to_string())
        );
        assert_eq!(
            h.policy.validated.lock().unwrap().as_slice(),
            ["new-password"]
        );
        assert_eq!(h.sessions.terminated.lock().unwrap().as_slice(), ["alice"]);
    }

    #[tokio::test]
    async fn change_password_rejects_the_current_password() {
        let h = harness();
        let error = h
            .service
            .change_password(
                "user-1",
                ChangePasswordRequest {
                    new_password: Some("old-password".to_string()),
                    verify_code: Some("123456".to_string()),
                    channel: Some(MessageNoticeChannel::Sms),
                },
            )
            .await
            .unwrap_err();
        match error {
            ApiError::BrainId(exception) => {
                assert_eq!(exception.error_code(), "password_invalid");
                assert_eq!(exception.http_status(), 400);
                assert_eq!(
                    exception.description(),
                    Messages::get0("error.uc.password.same_as_current")
                );
            }
            other => panic!("unexpected error: {other:?}"),
        }
        assert!(h.store.password_change.lock().unwrap().is_none());
        assert!(h.policy.validated.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn change_password_requires_a_valid_otp() {
        let h = harness();
        *h.messages.otp_valid.lock().unwrap() = false;
        let error = h
            .service
            .change_password(
                "user-1",
                ChangePasswordRequest {
                    new_password: Some("new-password".to_string()),
                    verify_code: Some("000000".to_string()),
                    channel: Some(MessageNoticeChannel::Mail),
                },
            )
            .await
            .unwrap_err();
        match error {
            ApiError::BrainId(exception) => {
                assert_eq!(
                    exception.description(),
                    Messages::get0("error.status.ex000102")
                );
            }
            other => panic!("unexpected error: {other:?}"),
        }
        let checked = h.messages.checked.lock().unwrap();
        assert_eq!(checked.len(), 1);
        assert_eq!(checked[0].0, MailType::UpdatePassword.code_str());
        assert_eq!(checked[0].2, "alice@example.com");
    }

    #[tokio::test]
    async fn reset_password_checks_old_password_and_records_history() {
        let h = harness();
        let reset = h
            .service
            .reset_password(
                "user-1",
                ResetPasswordRequest {
                    old_password: Some("old-password".to_string()),
                    new_password: Some("new-password".to_string()),
                },
            )
            .await
            .unwrap();
        assert!(reset);
        assert_eq!(
            h.store.password_change.lock().unwrap().as_ref().unwrap(),
            &("user-1".to_string(), "encoded-password".to_string())
        );
    }

    #[tokio::test]
    async fn reset_password_rejects_an_incorrect_current_password() {
        let h = harness();
        let error = h
            .service
            .reset_password(
                "user-1",
                ResetPasswordRequest {
                    old_password: Some("wrong".to_string()),
                    new_password: Some("new-password".to_string()),
                },
            )
            .await
            .unwrap_err();
        match error {
            ApiError::BrainId(exception) => {
                assert_eq!(exception.error_code(), "password_invalid");
                assert_eq!(
                    exception.description(),
                    Messages::get0("error.uc.password.incorrect_current")
                );
            }
            other => panic!("unexpected error: {other:?}"),
        }
    }

    #[tokio::test]
    async fn phone_change_normalizes_phone_and_area_code() {
        let h = harness();
        let changed = h
            .service
            .change_phone(
                "user-1",
                ChangePhoneRequest {
                    phone: Some("+8613900000000".to_string()),
                    otp: Some("123456".to_string()),
                },
            )
            .await
            .unwrap();
        assert!(changed);
        assert_eq!(
            h.store.phone_update.lock().unwrap().as_ref().unwrap(),
            &(
                "user-1".to_string(),
                "13900000000".to_string(),
                "86".to_string()
            )
        );
        let checked = h.messages.checked.lock().unwrap();
        assert_eq!(checked[0].0, SmsType::UpdatePhone.code_str());
        assert_eq!(checked[0].2, "+8613900000000");
        let published = h.messages.sms_published.lock().unwrap();
        assert_eq!(published[0].0, SmsType::BindPhoneSuccess);
        assert_eq!(
            published[0].2.get("username").map(String::as_str),
            Some("alice")
        );
    }

    #[tokio::test]
    async fn phone_change_rejects_phone_owned_by_another_user() {
        let h = harness();
        let mut other = user();
        other.base.id = Some("user-2".to_string());
        *h.store.phone_match.lock().unwrap() = Some(other);
        let error = h
            .service
            .change_phone(
                "user-1",
                ChangePhoneRequest {
                    phone: Some("+8613900000000".to_string()),
                    otp: Some("123456".to_string()),
                },
            )
            .await
            .unwrap_err();
        match error {
            ApiError::BrainId(exception) => {
                assert_eq!(
                    exception.description(),
                    Messages::get(
                        "error.uc.account.phone_in_use",
                        &["+8613900000000".to_string()]
                    )
                );
            }
            other => panic!("unexpected error: {other:?}"),
        }
        assert!(h.store.phone_update.lock().unwrap().is_none());
    }

    #[tokio::test]
    async fn email_change_rejects_email_owned_by_another_user() {
        let h = harness();
        let mut other = user();
        other.base.id = Some("user-2".to_string());
        *h.store.email_match.lock().unwrap() = Some(other);
        let error = h
            .service
            .change_email(
                "user-1",
                ChangeEmailRequest {
                    email: Some("bob@example.com".to_string()),
                    otp: Some("123456".to_string()),
                },
            )
            .await
            .unwrap_err();
        match error {
            ApiError::BrainId(exception) => {
                assert_eq!(
                    exception.description(),
                    Messages::get(
                        "error.uc.account.email_in_use",
                        &["bob@example.com".to_string()]
                    )
                );
            }
            other => panic!("unexpected error: {other:?}"),
        }
        assert!(h.store.email_update.lock().unwrap().is_none());
    }

    #[tokio::test]
    async fn prepare_phone_change_selects_update_or_bind_template() {
        let h = harness();
        h.service
            .prepare_change_phone(
                "user-1",
                PrepareChangePhoneRequest {
                    phone: Some("+8613900000000".to_string()),
                    phone_region: Some("86".to_string()),
                    password: Some("old-password".to_string()),
                },
            )
            .await
            .unwrap();
        assert_eq!(
            h.messages.sent.lock().unwrap()[0].1,
            SmsType::UpdatePhone.code_str()
        );
        let mut user_without_phone = user();
        user_without_phone.phone = None;
        *h.store.user.lock().unwrap() = Some(user_without_phone);
        h.service
            .prepare_change_phone(
                "user-1",
                PrepareChangePhoneRequest {
                    phone: Some("+8613900000000".to_string()),
                    phone_region: Some("86".to_string()),
                    password: Some("old-password".to_string()),
                },
            )
            .await
            .unwrap();
        assert_eq!(
            h.messages.sent.lock().unwrap()[1].1,
            SmsType::BindPhone.code_str()
        );
    }

    #[tokio::test]
    async fn prepare_email_change_requires_the_current_password() {
        let h = harness();
        let error = h
            .service
            .prepare_change_email(
                "user-1",
                PrepareChangeEmailRequest {
                    email: Some("new@example.com".to_string()),
                    password: Some("wrong".to_string()),
                },
            )
            .await
            .unwrap_err();
        match error {
            ApiError::BrainId(exception) => assert_eq!(exception.error_code(), "password_invalid"),
            other => panic!("unexpected error: {other:?}"),
        }
    }

    #[tokio::test]
    async fn unbinds_only_the_current_users_identity_provider_binding() {
        let h = harness();
        let result = h.service.unbind_idp("user-1", "bind-1").await;
        assert!(result.is_err());
    }

    #[tokio::test]
    async fn unbind_deletes_owned_binding() {
        let store = Arc::new(FakeStore {
            user: Mutex::new(Some(user())),
            bindings: Mutex::new(vec![UserIdpBindRow {
                id: Some("bind-1".to_string()),
                user_id: Some("user-1".to_string()),
                idp_id: Some("idp-1".to_string()),
                ..UserIdpBindRow::default()
            }]),
            ..FakeStore::default()
        });
        let service = AccountService::new(
            store.clone(),
            Arc::new(PlainEncoder),
            Arc::new(RecordingPolicy::default()),
            Arc::new(FakeMessages::default()),
            Arc::new(FakeSessions::default()),
            "https://sso.example.com",
        );
        assert!(service.unbind_idp("user-1", "bind-1").await.unwrap());
        assert_eq!(
            store.deleted_binding.lock().unwrap().as_deref(),
            Some("bind-1")
        );
    }

    #[tokio::test]
    async fn change_info_updates_profile_and_ensures_user_detail() {
        let h = harness();
        h.service
            .change_info(
                "user-1",
                UpdateUserInfoRequest {
                    full_name: Some("Alice Doe".to_string()),
                    nick_name: None,
                    avatar: None,
                },
            )
            .await
            .unwrap();
        assert_eq!(
            h.store.profile_update.lock().unwrap().as_ref().unwrap(),
            &(Some("Alice Doe".to_string()), None, None)
        );
        assert!(*h.store.detail_ensured.lock().unwrap());
    }
}
