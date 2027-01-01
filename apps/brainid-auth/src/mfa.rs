use std::sync::Arc;

use brainid_communal::entity::account::UserEntity;
use brainid_communal::entity::authn::UserMfaCredentialEntity;
use brainid_communal::enums::authn::MfaMethod;
use brainid_communal::enums::{MailType, MessageNoticeChannel, SmsType};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use brainid_support::util::phone::PLUS_SIGN;
use chrono::{DateTime, Duration, Utc};
use serde::{Deserialize, Serialize};
use serde_json::Value;

use crate::error::{bad_request, unauthorized};
use crate::models::{MfaChallengeResult, MfaTotpSetupResult};
use crate::ports::{
    AttemptCounter, MfaConfiguration, MfaCredentialRepository, MfaUserRepository, OtpPort,
    SecretCipher, SessionAttributes,
};
use crate::totp;

pub const CHALLENGE_SESSION_ATTRIBUTE: &str = "brainid.auth.mfa.challenge";
pub const BIND_REDIRECT_ATTRIBUTE: &str = "bind_redirect";
pub const CHALLENGE_TTL_SECONDS: u64 = 300;
pub const MFA_ATTEMPT_TTL_SECONDS: u64 = 900;
pub const MAX_FAILED_ATTEMPTS: i64 = 5;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct MfaAuthenticationSnapshot {
    pub user_id: String,
    pub username: String,

    pub primary_factor_type: Option<String>,
}

impl MfaAuthenticationSnapshot {
    pub fn new(
        user_id: impl Into<String>,
        username: impl Into<String>,
        primary_factor_type: Option<&str>,
    ) -> Self {
        Self {
            user_id: user_id.into(),
            username: username.into(),
            primary_factor_type: primary_factor_type.map(str::to_string),
        }
    }
}

#[derive(Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct MfaChallengeState {
    pub challenge_id: String,
    pub authentication: MfaAuthenticationSnapshot,
    pub remember_me: bool,
    pub expires_at: DateTime<Utc>,
    pub methods: Vec<MfaMethod>,
    pub pending_totp_secret: Option<String>,
}

impl std::fmt::Debug for MfaChallengeState {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("MfaChallengeState")
            .field("challenge_id", &self.challenge_id)
            .field("authentication", &self.authentication)
            .field("remember_me", &self.remember_me)
            .field("expires_at", &self.expires_at)
            .field("methods", &self.methods)
            .field(
                "pending_totp_secret",
                &self.pending_totp_secret.as_ref().map(|_| "<redacted>"),
            )
            .finish()
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct MfaCompletion {
    pub authentication: MfaAuthenticationSnapshot,
    pub remember_me: bool,
}

pub struct MfaChallengeService {
    config: Arc<dyn MfaConfiguration>,
    otp: Arc<dyn OtpPort>,
    users: Arc<dyn MfaUserRepository>,
    credentials: Arc<dyn MfaCredentialRepository>,
    sessions: Arc<dyn SessionAttributes>,
    attempts: Arc<dyn AttemptCounter>,
    cipher: Arc<dyn SecretCipher>,
    key_prefix: String,
}

impl MfaChallengeService {
    #[allow(clippy::too_many_arguments)]
    pub fn new(
        config: Arc<dyn MfaConfiguration>,
        otp: Arc<dyn OtpPort>,
        users: Arc<dyn MfaUserRepository>,
        credentials: Arc<dyn MfaCredentialRepository>,
        sessions: Arc<dyn SessionAttributes>,
        attempts: Arc<dyn AttemptCounter>,
        cipher: Arc<dyn SecretCipher>,
        key_prefix: impl Into<String>,
    ) -> Self {
        Self {
            config,
            otp,
            users,
            credentials,
            sessions,
            attempts,
            cipher,
            key_prefix: key_prefix.into(),
        }
    }

    pub async fn start_challenge(
        &self,
        session_id: &str,
        authentication: &MfaAuthenticationSnapshot,
        remember_me: bool,
        now: DateTime<Utc>,
    ) -> Result<MfaChallengeState, BrainIdException> {
        self.start_challenge_with_allowed_methods(session_id, authentication, remember_me, &[], now)
            .await
    }

    pub async fn start_challenge_with_allowed_methods(
        &self,
        session_id: &str,
        authentication: &MfaAuthenticationSnapshot,
        remember_me: bool,
        allowed_methods: &[MfaMethod],
        now: DateTime<Utc>,
    ) -> Result<MfaChallengeState, BrainIdException> {
        let user = self.find_user(&authentication.user_id).await?;
        let mut enabled = self.config.enabled_methods().await?;
        if !allowed_methods.is_empty() {
            enabled.retain(|method| allowed_methods.contains(method));
        }
        enabled.sort_by_key(mfa_sort_rank);
        enabled.dedup();
        let methods = resolve_methods(
            &enabled,
            &user,
            authentication.primary_factor_type.as_deref(),
        );
        if methods.is_empty() {
            self.clear_challenge(session_id).await?;
            return Err(bad_request("error.auth.mfa.no_available_method"));
        }
        let state = MfaChallengeState {
            challenge_id: uuid::Uuid::new_v4().to_string(),
            authentication: authentication.clone(),
            remember_me,
            expires_at: now + Duration::minutes(5),
            methods,
            pending_totp_secret: None,
        };
        self.save_state(session_id, &state).await?;
        tracing::info!(
            "{}",
            Messages::get(
                "log.auth.mfa.challenge_started",
                std::slice::from_ref(&authentication.username),
            )
        );
        Ok(state)
    }

    pub async fn get_challenge(
        &self,
        session_id: &str,
        now: DateTime<Utc>,
    ) -> Result<Option<MfaChallengeResult>, BrainIdException> {
        let Some(state) = self.peek_challenge(session_id, now).await? else {
            return Ok(None);
        };
        let totp_bound = self
            .has_totp_credential(&state.authentication.user_id)
            .await?;
        let bind_redirect = self.bind_redirect(session_id).await?;
        Ok(Some(MfaChallengeResult {
            methods: state.methods.clone(),
            totp_bound,
            expires_at: state.expires_at,
            bind_redirect,
        }))
    }

    pub async fn send_code(
        &self,
        session_id: &str,
        method: MfaMethod,
        now: DateTime<Utc>,
    ) -> Result<(), BrainIdException> {
        let state = self.require_challenge(session_id, now).await?;
        if !state.methods.contains(&method) {
            return Err(bad_request("error.auth.mfa.method_not_allowed"));
        }
        let user = self.find_user(&state.authentication.user_id).await?;
        match method {
            MfaMethod::Email => {
                let Some(email) = user
                    .email
                    .as_deref()
                    .filter(|email| has_text(email))
                    .map(str::to_string)
                else {
                    return Err(bad_request("error.auth.mfa.email_missing"));
                };
                self.otp
                    .send_otp(&email, MailType::Mfa.code_str(), MessageNoticeChannel::Mail)
                    .await?;
                Ok(())
            }
            MfaMethod::Sms => {
                let recipient = sms_recipient(&user)?;
                self.otp
                    .send_otp(
                        &recipient,
                        SmsType::Mfa.code_str(),
                        MessageNoticeChannel::Sms,
                    )
                    .await?;
                Ok(())
            }
            _ => Err(bad_request("error.auth.mfa.method_not_allowed")),
        }
    }

    pub async fn setup_totp(
        &self,
        session_id: &str,
        now: DateTime<Utc>,
    ) -> Result<MfaTotpSetupResult, BrainIdException> {
        let mut state = self.require_challenge(session_id, now).await?;
        if !state.methods.contains(&MfaMethod::Otp) {
            return Err(bad_request("error.auth.mfa.method_not_allowed"));
        }
        let credential = self
            .find_totp_credential(&state.authentication.user_id)
            .await?;
        if credential
            .as_ref()
            .is_some_and(|credential| credential.enabled == Some(true))
        {
            return Ok(MfaTotpSetupResult {
                bound: true,
                secret: None,
                otpauth_uri: None,
            });
        }
        if !state.pending_totp_secret.as_deref().is_some_and(has_text) {
            let secret = totp::generate_secret();
            state.pending_totp_secret = Some(self.cipher.encrypt(&secret).await?);
            self.save_state(session_id, &state).await?;
        }
        let stored = state.pending_totp_secret.clone().unwrap_or_default();
        let secret = self.cipher.decrypt(&stored).await?;
        Ok(MfaTotpSetupResult {
            bound: false,
            secret: Some(secret.clone()),
            otpauth_uri: Some(totp::build_otp_auth_uri(
                &state.authentication.username,
                &secret,
            )),
        })
    }

    pub async fn verify(
        &self,
        session_id: &str,
        method: MfaMethod,
        code: Option<&str>,
        now: DateTime<Utc>,
    ) -> Result<MfaCompletion, BrainIdException> {
        let mut state = self.require_challenge(session_id, now).await?;
        if !state.methods.contains(&method) {
            return Err(bad_request("error.auth.mfa.method_not_allowed"));
        }
        self.register_attempt(session_id, &state).await?;
        let code = code.unwrap_or_default();
        if !has_text(code) {
            return Err(bad_request("error.auth.mfa.code_invalid"));
        }
        let valid = match method {
            MfaMethod::Email => {
                let user = self.find_user(&state.authentication.user_id).await?;
                self.otp
                    .check_otp(
                        MailType::Mfa.code_str(),
                        MessageNoticeChannel::Mail,
                        user.email.as_deref().unwrap_or_default(),
                        code,
                    )
                    .await?
            }
            MfaMethod::Sms => {
                let user = self.find_user(&state.authentication.user_id).await?;
                let recipient = sms_recipient(&user)?;
                self.otp
                    .check_otp(
                        SmsType::Mfa.code_str(),
                        MessageNoticeChannel::Sms,
                        &recipient,
                        code,
                    )
                    .await?
            }
            MfaMethod::Otp => self.verify_totp(session_id, &mut state, code, now).await?,
            _ => return Err(bad_request("error.auth.mfa.method_not_allowed")),
        };
        if !valid {
            return Err(bad_request("error.auth.mfa.code_invalid"));
        }
        let fresh = self
            .users
            .find_by_username(&state.authentication.username)
            .await?
            .ok_or_else(|| {
                BrainIdException::new(Messages::get0("error.uc.userdetail.invalid_credentials"))
            })?;
        check_account_status(&fresh)?;
        self.attempts
            .delete(&self.attempt_key(&state.authentication.user_id))
            .await?;
        self.clear_challenge(session_id).await?;
        tracing::info!(
            "{}",
            Messages::get(
                "log.auth.mfa.verified",
                &[
                    state.authentication.user_id.clone(),
                    method.code_str().to_string()
                ]
            )
        );
        Ok(MfaCompletion {
            authentication: state.authentication,
            remember_me: state.remember_me,
        })
    }

    async fn verify_totp(
        &self,
        session_id: &str,
        state: &mut MfaChallengeState,
        code: &str,
        now: DateTime<Utc>,
    ) -> Result<bool, BrainIdException> {
        let current_step = totp::current_step(now.timestamp());
        let mut credential = self
            .find_totp_credential(&state.authentication.user_id)
            .await?;
        let pending_secret = match state
            .pending_totp_secret
            .clone()
            .filter(|secret| has_text(secret))
        {
            Some(cipher_text) => Some(self.cipher.decrypt(&cipher_text).await?),
            None => None,
        };
        if let Some(pending) = pending_secret.as_deref()
            && !credential
                .as_ref()
                .is_some_and(|credential| credential.enabled == Some(true))
        {
            let Some(matched) = totp::verify(pending, code, current_step) else {
                return Ok(false);
            };
            let mut entity = credential
                .take()
                .unwrap_or_else(|| UserMfaCredentialEntity {
                    base: BaseEntity::default(),
                    user_id: None,
                    method: Some(MfaMethod::Otp),
                    secret: None,
                    last_used_step: None,
                    enabled: Some(true),
                });
            entity.user_id = Some(state.authentication.user_id.clone());
            entity.secret = Some(self.cipher.encrypt(pending).await?);
            entity.last_used_step = Some(matched);
            self.credentials.save(&entity).await?;
            state.pending_totp_secret = None;
            self.save_state(session_id, state).await?;
            return Ok(true);
        }
        let Some(credential) = credential else {
            return Ok(false);
        };
        if credential.enabled != Some(true) {
            return Ok(false);
        }
        let Some(cipher_text) = credential.secret.as_deref().filter(|text| has_text(text)) else {
            return Ok(false);
        };
        let secret = self.cipher.decrypt(cipher_text).await?;
        let Some(step) = totp::verify(&secret, code, current_step) else {
            return Ok(false);
        };
        if credential
            .last_used_step
            .is_some_and(|last_used_step| last_used_step >= step)
        {
            return Ok(false);
        }
        let Some(credential_id) = credential.base.id.as_deref() else {
            return Ok(false);
        };
        let updated = self.credentials.mark_step_used(credential_id, step).await?;
        Ok(updated != 0)
    }

    async fn register_attempt(
        &self,
        session_id: &str,
        state: &MfaChallengeState,
    ) -> Result<(), BrainIdException> {
        let key = self.attempt_key(&state.authentication.user_id);
        let attempts = self.attempts.increment(&key).await?;
        self.attempts.expire(&key, MFA_ATTEMPT_TTL_SECONDS).await?;
        if attempts > MAX_FAILED_ATTEMPTS {
            self.clear_challenge(session_id).await?;
            return Err(BrainIdException::with_status(
                Messages::get0("error.auth.mfa.too_many_attempts"),
                429,
            ));
        }
        Ok(())
    }

    fn attempt_key(&self, user_id: &str) -> String {
        format!("{}:auth:mfa:attempt:{}", self.key_prefix, user_id)
    }

    async fn peek_challenge(
        &self,
        session_id: &str,
        now: DateTime<Utc>,
    ) -> Result<Option<MfaChallengeState>, BrainIdException> {
        let Some(state) = self.load_state(session_id).await? else {
            return Ok(None);
        };
        if state.expires_at <= now || !has_text(&state.challenge_id) {
            self.clear_challenge(session_id).await?;
            tracing::info!("{}", Messages::get0("log.auth.mfa.challenge_expired"));
            return Ok(None);
        }
        Ok(Some(state))
    }

    async fn require_challenge(
        &self,
        session_id: &str,
        now: DateTime<Utc>,
    ) -> Result<MfaChallengeState, BrainIdException> {
        self.peek_challenge(session_id, now)
            .await?
            .ok_or_else(|| unauthorized("error.auth.mfa.challenge_expired"))
    }

    async fn clear_challenge(&self, session_id: &str) -> Result<(), BrainIdException> {
        self.sessions
            .remove(session_id, CHALLENGE_SESSION_ATTRIBUTE)
            .await
    }

    async fn load_state(
        &self,
        session_id: &str,
    ) -> Result<Option<MfaChallengeState>, BrainIdException> {
        let Some(value) = self
            .sessions
            .get(session_id, CHALLENGE_SESSION_ATTRIBUTE)
            .await?
        else {
            return Ok(None);
        };
        Ok(serde_json::from_value::<MfaChallengeState>(value).ok())
    }

    async fn save_state(
        &self,
        session_id: &str,
        state: &MfaChallengeState,
    ) -> Result<(), BrainIdException> {
        let value = serde_json::to_value(state)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        self.sessions
            .set(session_id, CHALLENGE_SESSION_ATTRIBUTE, value)
            .await
    }

    async fn bind_redirect(&self, session_id: &str) -> Result<bool, BrainIdException> {
        Ok(self
            .sessions
            .get(session_id, BIND_REDIRECT_ATTRIBUTE)
            .await?
            == Some(Value::Bool(true)))
    }

    async fn has_totp_credential(&self, user_id: &str) -> Result<bool, BrainIdException> {
        Ok(self
            .find_totp_credential(user_id)
            .await?
            .is_some_and(|credential| credential.enabled == Some(true)))
    }

    async fn find_totp_credential(
        &self,
        user_id: &str,
    ) -> Result<Option<UserMfaCredentialEntity>, BrainIdException> {
        self.credentials
            .find_by_user_and_method(user_id, MfaMethod::Otp)
            .await
    }

    async fn find_user(&self, user_id: &str) -> Result<UserEntity, BrainIdException> {
        self.users.find_by_id(user_id).await?.ok_or_else(|| {
            BrainIdException::with_status(Messages::get0("error.auth.mfa.user_not_found"), 401)
        })
    }
}

pub fn mfa_sort_rank(method: &MfaMethod) -> u8 {
    match method {
        MfaMethod::Sms => 0,
        MfaMethod::Email => 1,
        MfaMethod::Otp => 2,
        MfaMethod::Face => 3,
        MfaMethod::Fingerprint => 4,
    }
}

pub fn resolve_methods(
    enabled: &[MfaMethod],
    user: &UserEntity,
    primary_factor_type: Option<&str>,
) -> Vec<MfaMethod> {
    let mut methods = Vec::new();
    for method in enabled {
        let offered = match method {
            MfaMethod::Email => {
                user.email.as_deref().is_some_and(has_text)
                    && !primary_factor_type
                        .is_some_and(|primary| primary.eq_ignore_ascii_case("mail"))
            }
            MfaMethod::Sms => {
                user.phone.as_deref().is_some_and(has_text)
                    && user.phone_area_code.as_deref().is_some_and(has_text)
                    && !primary_factor_type
                        .is_some_and(|primary| primary.eq_ignore_ascii_case("sms"))
            }
            MfaMethod::Otp => true,
            MfaMethod::Face | MfaMethod::Fingerprint => false,
        };
        if offered && !methods.contains(method) {
            methods.push(*method);
        }
    }
    methods.sort_by_key(mfa_sort_rank);
    methods
}

pub fn sms_recipient(user: &UserEntity) -> Result<String, BrainIdException> {
    let phone = user.phone.as_deref().unwrap_or_default();
    let area_code = user.phone_area_code.as_deref().unwrap_or_default();
    if !has_text(phone) || !has_text(area_code) {
        return Err(bad_request("error.auth.mfa.phone_missing"));
    }
    let mut area_code = area_code.trim().to_string();
    if !area_code.starts_with(PLUS_SIGN) {
        area_code = format!("{PLUS_SIGN}{area_code}");
    }
    Ok(format!("{area_code}{}", phone.trim()))
}

pub fn check_account_status(user: &UserEntity) -> Result<(), BrainIdException> {
    use brainid_communal::enums::UserStatus;
    match user.status {
        Some(UserStatus::Disabled) => Err(BrainIdException::with_status(
            Messages::get0("error.core.authentication.account_disabled"),
            401,
        )),
        Some(UserStatus::Locked | UserStatus::ExpiredLocked) => Err(BrainIdException::with_status(
            Messages::get0("error.core.authentication.account_locked"),
            401,
        )),
        Some(UserStatus::PasswordExpiredLocked) => Err(BrainIdException::with_status(
            Messages::get0("error.core.authentication.password_expired"),
            401,
        )),
        _ => Ok(()),
    }
}

fn has_text(value: &str) -> bool {
    !value.trim().is_empty()
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use brainid_communal::entity::authn::UserMfaCredentialEntity;
    use brainid_support::repository::base::BaseEntity;
    use chrono::TimeZone;
    use serde_json::json;

    use super::*;

    fn now() -> DateTime<Utc> {
        Utc.with_ymd_and_hms(2026, 1, 1, 0, 0, 0).unwrap()
    }

    fn test_secret() -> String {
        data_encoding::BASE32_NOPAD.encode(b"12345678901234567890")
    }

    fn user() -> UserEntity {
        UserEntity {
            base: BaseEntity {
                id: Some("user-1".into()),
                ..Default::default()
            },
            username: Some("alice".into()),
            email: Some("alice@example.com".into()),
            phone: Some("13800138000".into()),
            phone_area_code: Some("86".into()),
            ..UserEntity::default()
        }
    }

    #[derive(Default)]
    struct FakeConfig {
        methods: Mutex<Vec<MfaMethod>>,
    }

    #[async_trait::async_trait]
    impl MfaConfiguration for FakeConfig {
        async fn enabled_methods(&self) -> Result<Vec<MfaMethod>, BrainIdException> {
            Ok(self.methods.lock().unwrap().clone())
        }
    }

    #[derive(Default)]
    struct FakeOtp {
        sends: Mutex<Vec<(String, String, MessageNoticeChannel)>>,
        checks: Mutex<Vec<(String, MessageNoticeChannel, String, String)>>,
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
    struct FakeUsers {
        users: Mutex<HashMap<String, UserEntity>>,
    }

    #[async_trait::async_trait]
    impl MfaUserRepository for FakeUsers {
        async fn find_by_id(&self, user_id: &str) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self.users.lock().unwrap().get(user_id).cloned())
        }

        async fn find_by_username(
            &self,
            username: &str,
        ) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self
                .users
                .lock()
                .unwrap()
                .values()
                .find(|user| user.username.as_deref() == Some(username))
                .cloned())
        }
    }

    #[derive(Default)]
    struct FakeCredentials {
        credentials: Mutex<HashMap<(String, MfaMethod), UserMfaCredentialEntity>>,
        saved: Mutex<Vec<UserMfaCredentialEntity>>,
        mark_results: Mutex<Vec<u64>>,
        marks: Mutex<Vec<(String, i64)>>,
    }

    #[async_trait::async_trait]
    impl MfaCredentialRepository for FakeCredentials {
        async fn find_by_user_and_method(
            &self,
            user_id: &str,
            method: MfaMethod,
        ) -> Result<Option<UserMfaCredentialEntity>, BrainIdException> {
            Ok(self
                .credentials
                .lock()
                .unwrap()
                .get(&(user_id.to_string(), method))
                .cloned())
        }

        async fn save(&self, credential: &UserMfaCredentialEntity) -> Result<(), BrainIdException> {
            self.saved.lock().unwrap().push(credential.clone());
            if let (Some(user_id), Some(method)) = (credential.user_id.clone(), credential.method) {
                self.credentials
                    .lock()
                    .unwrap()
                    .insert((user_id, method), credential.clone());
            }
            Ok(())
        }

        async fn mark_step_used(
            &self,
            credential_id: &str,
            step: i64,
        ) -> Result<u64, BrainIdException> {
            self.marks
                .lock()
                .unwrap()
                .push((credential_id.to_string(), step));
            Ok(self.mark_results.lock().unwrap().remove(0))
        }
    }

    #[derive(Default)]
    struct FakeSessions {
        attributes: Mutex<HashMap<(String, String), Value>>,
    }

    #[async_trait::async_trait]
    impl SessionAttributes for FakeSessions {
        async fn get(
            &self,
            session_id: &str,
            name: &str,
        ) -> Result<Option<Value>, BrainIdException> {
            Ok(self
                .attributes
                .lock()
                .unwrap()
                .get(&(session_id.to_string(), name.to_string()))
                .cloned())
        }

        async fn set(
            &self,
            session_id: &str,
            name: &str,
            value: Value,
        ) -> Result<(), BrainIdException> {
            self.attributes
                .lock()
                .unwrap()
                .insert((session_id.to_string(), name.to_string()), value);
            Ok(())
        }

        async fn remove(&self, session_id: &str, name: &str) -> Result<(), BrainIdException> {
            self.attributes
                .lock()
                .unwrap()
                .remove(&(session_id.to_string(), name.to_string()));
            Ok(())
        }
    }

    #[derive(Default)]
    struct FakeAttempts {
        counts: Mutex<HashMap<String, i64>>,
        increments: Mutex<Vec<String>>,
        expires: Mutex<Vec<(String, u64)>>,
        sets: Mutex<Vec<(String, String, u64)>>,
        deletes: Mutex<Vec<String>>,
    }

    #[async_trait::async_trait]
    impl AttemptCounter for FakeAttempts {
        async fn increment(&self, key: &str) -> Result<i64, BrainIdException> {
            self.increments.lock().unwrap().push(key.to_string());
            let count = {
                let mut counts = self.counts.lock().unwrap();
                let count = counts.entry(key.to_string()).or_insert(0);
                *count += 1;
                *count
            };
            tokio::task::yield_now().await;
            Ok(count)
        }
        async fn expire(&self, key: &str, ttl_seconds: u64) -> Result<(), BrainIdException> {
            self.expires
                .lock()
                .unwrap()
                .push((key.to_string(), ttl_seconds));
            Ok(())
        }
        async fn set(
            &self,
            key: &str,
            value: &str,
            ttl_seconds: u64,
        ) -> Result<(), BrainIdException> {
            self.sets
                .lock()
                .unwrap()
                .push((key.to_string(), value.to_string(), ttl_seconds));
            Ok(())
        }
        async fn delete(&self, key: &str) -> Result<(), BrainIdException> {
            self.deletes.lock().unwrap().push(key.to_string());
            self.counts.lock().unwrap().remove(key);
            Ok(())
        }
    }

    #[derive(Default)]
    struct FakeCipher;

    #[async_trait::async_trait]
    impl SecretCipher for FakeCipher {
        async fn encrypt(&self, plain_text: &str) -> Result<String, BrainIdException> {
            Ok(format!("enc({plain_text})"))
        }
        async fn decrypt(&self, cipher_text: &str) -> Result<String, BrainIdException> {
            Ok(cipher_text
                .strip_prefix("enc(")
                .and_then(|text| text.strip_suffix(')'))
                .unwrap_or(cipher_text)
                .to_string())
        }
    }

    struct Fixture {
        config: Arc<FakeConfig>,
        otp: Arc<FakeOtp>,
        credentials: Arc<FakeCredentials>,
        sessions: Arc<FakeSessions>,
        attempts: Arc<FakeAttempts>,
        service: MfaChallengeService,
    }

    impl Fixture {
        async fn state(&self, session: &str) -> Option<MfaChallengeState> {
            self.sessions
                .get(session, CHALLENGE_SESSION_ATTRIBUTE)
                .await
                .unwrap()
                .and_then(|value| serde_json::from_value(value).ok())
        }
    }

    fn fixture() -> Fixture {
        let config = Arc::new(FakeConfig::default());
        *config.methods.lock().unwrap() = vec![MfaMethod::Otp, MfaMethod::Sms, MfaMethod::Email];
        let otp = Arc::new(FakeOtp::default());
        let users = Arc::new(FakeUsers::default());
        users.users.lock().unwrap().insert("user-1".into(), user());
        let credentials = Arc::new(FakeCredentials::default());
        let sessions = Arc::new(FakeSessions::default());
        let attempts = Arc::new(FakeAttempts::default());
        let service = MfaChallengeService::new(
            config.clone(),
            otp.clone(),
            users.clone(),
            credentials.clone(),
            sessions.clone(),
            attempts.clone(),
            Arc::new(FakeCipher),
            "brainid",
        );
        Fixture {
            config,
            otp,
            credentials,
            sessions,
            attempts,
            service,
        }
    }

    fn password_authentication() -> MfaAuthenticationSnapshot {
        MfaAuthenticationSnapshot::new("user-1", "alice", None)
    }

    #[tokio::test]
    async fn starts_a_challenge_with_all_enabled_factors_for_password_login() {
        let fixture = fixture();
        let state = fixture
            .service
            .start_challenge("session-1", &password_authentication(), true, now())
            .await
            .unwrap();
        assert_eq!(
            state.methods,
            vec![MfaMethod::Sms, MfaMethod::Email, MfaMethod::Otp]
        );
        assert!(state.remember_me);
        assert_eq!(state.expires_at, now() + Duration::minutes(5));
        assert!(fixture.state("session-1").await.is_some());
    }

    #[tokio::test]
    async fn restricts_challenge_methods_to_the_global_and_policy_intersection() {
        let fixture = fixture();
        let state = fixture
            .service
            .start_challenge_with_allowed_methods(
                "session-1",
                &password_authentication(),
                false,
                &[MfaMethod::Email, MfaMethod::Otp],
                now(),
            )
            .await
            .unwrap();
        assert_eq!(state.methods, vec![MfaMethod::Email, MfaMethod::Otp]);
        let result = fixture
            .service
            .get_challenge("session-1", now())
            .await
            .unwrap()
            .unwrap();
        assert_eq!(result.methods, vec![MfaMethod::Email, MfaMethod::Otp]);
    }

    #[tokio::test]
    async fn empty_policy_methods_keep_every_globally_enabled_method_available() {
        let fixture = fixture();
        let state = fixture
            .service
            .start_challenge_with_allowed_methods(
                "session-1",
                &password_authentication(),
                false,
                &[],
                now(),
            )
            .await
            .unwrap();
        assert_eq!(
            state.methods,
            vec![MfaMethod::Sms, MfaMethod::Email, MfaMethod::Otp]
        );
    }

    #[tokio::test]
    async fn fails_closed_when_no_enabled_method_matches_the_policy() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        *fixture.config.methods.lock().unwrap() = vec![MfaMethod::Sms];
        let error = fixture
            .service
            .start_challenge_with_allowed_methods(
                "session-1",
                &password_authentication(),
                false,
                &[MfaMethod::Email],
                now(),
            )
            .await
            .unwrap_err();
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.description(),
            &Messages::get0("error.auth.mfa.no_available_method")
        );
        assert!(fixture.state("session-1").await.is_none());
    }

    #[tokio::test]
    async fn fails_closed_when_the_allowed_method_is_unavailable_to_the_user() {
        let fixture = fixture();
        let error = fixture
            .service
            .start_challenge_with_allowed_methods(
                "session-1",
                &MfaAuthenticationSnapshot::new("user-1", "alice", Some("mail")),
                false,
                &[MfaMethod::Email],
                now(),
            )
            .await
            .unwrap_err();
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.description(),
            &Messages::get0("error.auth.mfa.no_available_method")
        );
        assert!(fixture.state("session-1").await.is_none());
    }

    #[tokio::test]
    async fn rejects_verification_with_a_method_excluded_by_the_matched_policy() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge_with_allowed_methods(
                "session-1",
                &password_authentication(),
                false,
                &[MfaMethod::Email],
                now(),
            )
            .await
            .unwrap();
        let error = fixture
            .service
            .verify("session-1", MfaMethod::Sms, Some("123456"), now())
            .await
            .unwrap_err();
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.description(),
            &Messages::get0("error.auth.mfa.method_not_allowed")
        );
        assert!(fixture.otp.checks.lock().unwrap().is_empty());
        assert!(fixture.attempts.increments.lock().unwrap().is_empty());
        assert!(fixture.state("session-1").await.is_some());
    }

    #[tokio::test]
    async fn rejects_sending_a_code_for_a_method_excluded_by_the_matched_policy() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge_with_allowed_methods(
                "session-1",
                &password_authentication(),
                false,
                &[MfaMethod::Email],
                now(),
            )
            .await
            .unwrap();
        let error = fixture
            .service
            .send_code("session-1", MfaMethod::Sms, now())
            .await
            .unwrap_err();
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.description(),
            &Messages::get0("error.auth.mfa.method_not_allowed")
        );
        assert!(fixture.otp.sends.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn rejects_totp_setup_when_the_matched_policy_excludes_otp() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge_with_allowed_methods(
                "session-1",
                &password_authentication(),
                false,
                &[MfaMethod::Sms],
                now(),
            )
            .await
            .unwrap();
        let error = fixture
            .service
            .setup_totp("session-1", now())
            .await
            .unwrap_err();
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.description(),
            &Messages::get0("error.auth.mfa.method_not_allowed")
        );
    }

    #[tokio::test]
    async fn does_not_offer_the_same_email_channel_as_the_primary_email_otp_factor() {
        let fixture = fixture();
        let state = fixture
            .service
            .start_challenge(
                "session-1",
                &MfaAuthenticationSnapshot::new("user-1", "alice", Some("mail")),
                false,
                now(),
            )
            .await
            .unwrap();
        assert_eq!(state.methods, vec![MfaMethod::Sms, MfaMethod::Otp]);
    }

    #[tokio::test]
    async fn sends_an_mfa_code_to_the_server_side_email_with_its_own_purpose() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        fixture
            .service
            .send_code("session-1", MfaMethod::Email, now())
            .await
            .unwrap();
        assert_eq!(
            fixture.otp.sends.lock().unwrap().as_slice(),
            &[(
                "alice@example.com".to_string(),
                MailType::Mfa.code_str().to_string(),
                MessageNoticeChannel::Mail
            )]
        );
    }

    #[tokio::test]
    async fn verifies_the_email_code_and_consumes_the_pending_challenge() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), true, now())
            .await
            .unwrap();
        *fixture.otp.check_result.lock().unwrap() = true;
        let completion = fixture
            .service
            .verify("session-1", MfaMethod::Email, Some("123456"), now())
            .await
            .unwrap();
        assert_eq!(completion.authentication, password_authentication());
        assert!(completion.remember_me);
        assert!(fixture.state("session-1").await.is_none());
        assert_eq!(
            fixture.otp.checks.lock().unwrap().as_slice(),
            &[(
                MailType::Mfa.code_str().to_string(),
                MessageNoticeChannel::Mail,
                "alice@example.com".to_string(),
                "123456".to_string()
            )]
        );
    }

    #[tokio::test]
    async fn counts_a_failed_verification_atomically_and_keeps_the_challenge() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        assert!(
            fixture
                .service
                .verify("session-1", MfaMethod::Email, Some("000000"), now())
                .await
                .is_err()
        );
        let key = "brainid:auth:mfa:attempt:user-1".to_string();
        assert_eq!(
            fixture.attempts.increments.lock().unwrap().as_slice(),
            std::slice::from_ref(&key)
        );
        assert_eq!(
            fixture.attempts.expires.lock().unwrap().as_slice(),
            &[(key, MFA_ATTEMPT_TTL_SECONDS)]
        );
        assert!(fixture.state("session-1").await.is_some());
    }

    #[tokio::test]
    async fn rejects_the_sixth_attempt_and_consumes_the_challenge() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        let key = "brainid:auth:mfa:attempt:user-1".to_string();
        fixture
            .attempts
            .counts
            .lock()
            .unwrap()
            .insert(key.clone(), 5);
        let error = fixture
            .service
            .verify("session-1", MfaMethod::Email, Some("123456"), now())
            .await
            .unwrap_err();
        assert_eq!(error.http_status(), 429);
        assert!(fixture.state("session-1").await.is_none());
        assert_eq!(fixture.attempts.counts.lock().unwrap().get(&key), Some(&6));
        assert_eq!(
            fixture.attempts.expires.lock().unwrap().as_slice(),
            &[(key, MFA_ATTEMPT_TTL_SECONDS)]
        );
        assert!(fixture.attempts.sets.lock().unwrap().is_empty());
        assert!(fixture.otp.checks.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn a_new_challenge_keeps_the_users_failed_attempts() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        for _ in 0..MAX_FAILED_ATTEMPTS {
            let error = fixture
                .service
                .verify("session-1", MfaMethod::Email, Some("000000"), now())
                .await
                .unwrap_err();
            assert_eq!(error.http_status(), 400);
        }
        let error = fixture
            .service
            .verify("session-1", MfaMethod::Email, Some("000000"), now())
            .await
            .unwrap_err();
        assert_eq!(error.http_status(), 429);
        assert!(fixture.state("session-1").await.is_none());

        fixture
            .service
            .start_challenge("session-2", &password_authentication(), false, now())
            .await
            .unwrap();
        *fixture.otp.check_result.lock().unwrap() = true;
        let checks = fixture.otp.checks.lock().unwrap().len();
        let error = fixture
            .service
            .verify("session-2", MfaMethod::Email, Some("123456"), now())
            .await
            .unwrap_err();
        assert_eq!(error.http_status(), 429);
        assert_eq!(fixture.otp.checks.lock().unwrap().len(), checks);
    }

    #[tokio::test]
    async fn a_successful_verification_clears_the_users_failed_attempts() {
        let fixture = fixture();
        let key = "brainid:auth:mfa:attempt:user-1";
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        assert!(
            fixture
                .service
                .verify("session-1", MfaMethod::Email, Some("000000"), now())
                .await
                .is_err()
        );
        assert_eq!(fixture.attempts.counts.lock().unwrap().get(key), Some(&1));
        *fixture.otp.check_result.lock().unwrap() = true;
        fixture
            .service
            .verify("session-1", MfaMethod::Email, Some("123456"), now())
            .await
            .unwrap();
        assert!(!fixture.attempts.counts.lock().unwrap().contains_key(key));
        assert_eq!(fixture.attempts.deletes.lock().unwrap().as_slice(), [key]);

        fixture
            .service
            .start_challenge("session-2", &password_authentication(), false, now())
            .await
            .unwrap();
        *fixture.otp.check_result.lock().unwrap() = false;
        let error = fixture
            .service
            .verify("session-2", MfaMethod::Email, Some("000000"), now())
            .await
            .unwrap_err();
        assert_eq!(error.http_status(), 400);
        assert_eq!(fixture.attempts.counts.lock().unwrap().get(key), Some(&1));
    }

    #[tokio::test]
    async fn concurrent_verifications_cannot_exceed_the_failed_attempt_limit() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        let service = Arc::new(fixture.service);
        let mut tasks = tokio::task::JoinSet::new();
        for _ in 0..12 {
            let service = service.clone();
            tasks.spawn(async move {
                service
                    .verify("session-1", MfaMethod::Email, Some("000000"), now())
                    .await
                    .map_err(|error| error.http_status())
            });
        }
        let mut statuses = Vec::new();
        while let Some(result) = tasks.join_next().await {
            statuses.push(result.unwrap().unwrap_err());
        }
        assert_eq!(
            statuses.iter().filter(|status| **status == 400).count(),
            MAX_FAILED_ATTEMPTS as usize
        );
        assert_eq!(
            statuses.iter().filter(|status| **status == 429).count(),
            12 - MAX_FAILED_ATTEMPTS as usize
        );
        assert_eq!(
            fixture.otp.checks.lock().unwrap().len(),
            MAX_FAILED_ATTEMPTS as usize
        );
    }

    #[tokio::test]
    async fn reports_the_bind_redirect_marker_to_the_popup_spa() {
        let fixture = fixture();
        fixture.sessions.attributes.lock().unwrap().insert(
            ("session-1".into(), BIND_REDIRECT_ATTRIBUTE.into()),
            json!(true),
        );
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        let result = fixture
            .service
            .get_challenge("session-1", now())
            .await
            .unwrap()
            .unwrap();
        assert!(result.bind_redirect);
    }

    #[tokio::test]
    async fn issues_a_stable_enrollment_secret_without_client_choice() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        let first = fixture
            .service
            .setup_totp("session-1", now())
            .await
            .unwrap();
        let second = fixture
            .service
            .setup_totp("session-1", now())
            .await
            .unwrap();
        assert!(!first.bound);
        let secret = first.secret.unwrap();
        assert_eq!(secret.len(), 32);
        assert_eq!(second.secret.as_deref(), Some(secret.as_str()));
        assert!(first.otpauth_uri.unwrap().contains("algorithm=SHA256"));
    }

    #[tokio::test]
    async fn stores_the_pending_totp_secret_encrypted_and_redacts_debug_output() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        let setup = fixture
            .service
            .setup_totp("session-1", now())
            .await
            .unwrap();
        let secret = setup.secret.unwrap();
        let raw = fixture
            .sessions
            .get("session-1", CHALLENGE_SESSION_ATTRIBUTE)
            .await
            .unwrap()
            .expect("challenge state stored");
        assert_ne!(
            raw.get("pendingTotpSecret").and_then(Value::as_str),
            Some(secret.as_str())
        );
        let stored = fixture.state("session-1").await.unwrap();
        assert_eq!(stored.pending_totp_secret, Some(format!("enc({secret})")));
        let debug = format!("{stored:?}");
        assert!(!debug.contains(&secret), "{debug}");
        assert!(debug.contains("<redacted>"), "{debug}");
        let repeated = fixture
            .service
            .setup_totp("session-1", now())
            .await
            .unwrap();
        assert_eq!(repeated.secret.as_deref(), Some(secret.as_str()));
    }

    #[tokio::test]
    async fn binds_a_totp_credential_on_first_verification_with_an_encrypted_secret() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        let setup = fixture
            .service
            .setup_totp("session-1", now())
            .await
            .unwrap();
        let secret = setup.secret.unwrap();
        let code =
            totp::generate_code_for_step(&secret, totp::current_step(now().timestamp())).unwrap();
        let completion = fixture
            .service
            .verify("session-1", MfaMethod::Otp, Some(&code), now())
            .await
            .unwrap();
        assert_eq!(completion.authentication, password_authentication());
        {
            let saved = fixture.credentials.saved.lock().unwrap();
            assert_eq!(saved.len(), 1);
            assert_eq!(saved[0].user_id.as_deref(), Some("user-1"));
            assert_eq!(saved[0].method, Some(MfaMethod::Otp));
            let expected_secret = format!("enc({secret})");
            assert_eq!(saved[0].secret.as_deref(), Some(expected_secret.as_str()));
            assert_eq!(saved[0].enabled, Some(true));
        }
        assert!(fixture.state("session-1").await.is_none());
    }

    #[tokio::test]
    async fn rejects_a_replayed_totp_step_without_consuming_the_challenge() {
        let fixture = fixture();
        let secret = test_secret();
        fixture.credentials.credentials.lock().unwrap().insert(
            ("user-1".into(), MfaMethod::Otp),
            UserMfaCredentialEntity {
                base: BaseEntity {
                    id: Some("credential-1".into()),
                    ..Default::default()
                },
                user_id: Some("user-1".into()),
                method: Some(MfaMethod::Otp),
                secret: Some(format!("enc({secret})")),
                last_used_step: Some(5),
                enabled: Some(true),
            },
        );
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        let code = totp::generate_code_for_step(&secret, 5).unwrap();
        let at_step = DateTime::from_timestamp(150, 0).unwrap();
        assert!(
            fixture
                .service
                .verify("session-1", MfaMethod::Otp, Some(&code), at_step)
                .await
                .is_err()
        );
        assert!(fixture.credentials.marks.lock().unwrap().is_empty());
        assert!(fixture.state("session-1").await.is_some());
    }

    #[tokio::test]
    async fn rejects_a_matching_totp_step_when_another_request_already_consumed_it() {
        let fixture = fixture();
        let secret = test_secret();
        fixture.credentials.credentials.lock().unwrap().insert(
            ("user-1".into(), MfaMethod::Otp),
            UserMfaCredentialEntity {
                base: BaseEntity {
                    id: Some("credential-1".into()),
                    ..Default::default()
                },
                user_id: Some("user-1".into()),
                method: Some(MfaMethod::Otp),
                secret: Some(format!("enc({secret})")),
                last_used_step: None,
                enabled: Some(true),
            },
        );
        fixture.credentials.mark_results.lock().unwrap().push(0);
        fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        let code = totp::generate_code_for_step(&secret, 5).unwrap();
        let at_step = DateTime::from_timestamp(150, 0).unwrap();
        assert!(
            fixture
                .service
                .verify("session-1", MfaMethod::Otp, Some(&code), at_step)
                .await
                .is_err()
        );
    }

    #[tokio::test]
    async fn expires_the_challenge_without_touching_the_user_attempt_counter() {
        let fixture = fixture();
        let mut state = fixture
            .service
            .start_challenge("session-1", &password_authentication(), false, now())
            .await
            .unwrap();
        state.expires_at = now() - Duration::seconds(1);
        fixture
            .sessions
            .set(
                "session-1",
                CHALLENGE_SESSION_ATTRIBUTE,
                serde_json::to_value(&state).unwrap(),
            )
            .await
            .unwrap();
        assert!(
            fixture
                .service
                .get_challenge("session-1", now())
                .await
                .unwrap()
                .is_none()
        );
        assert!(fixture.state("session-1").await.is_none());
        assert!(fixture.attempts.sets.lock().unwrap().is_empty());
        assert!(fixture.attempts.deletes.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn rejects_an_email_method_that_was_not_offered_for_an_email_primary_factor() {
        let fixture = fixture();
        fixture
            .service
            .start_challenge(
                "session-1",
                &MfaAuthenticationSnapshot::new("user-1", "alice", Some("mail")),
                false,
                now(),
            )
            .await
            .unwrap();
        assert!(
            fixture
                .service
                .send_code("session-1", MfaMethod::Email, now())
                .await
                .is_err()
        );
    }

    #[test]
    fn formats_sms_recipient_from_area_code_and_phone() {
        let recipient = sms_recipient(&user()).unwrap();
        assert_eq!(recipient, "+8613800138000");
        let mut missing = user();
        missing.phone_area_code = None;
        assert!(sms_recipient(&missing).is_err());
    }

    #[tokio::test]
    async fn mfa_completion_keeps_the_original_authentication_without_reevaluating_policy() {
        let fixture = fixture();
        let original = MfaAuthenticationSnapshot::new("user-1", "alice", Some("username_password"));
        fixture
            .service
            .start_challenge("session-1", &original, true, now())
            .await
            .unwrap();
        *fixture.otp.check_result.lock().unwrap() = true;
        let completion = fixture
            .service
            .verify("session-1", MfaMethod::Email, Some("123456"), now())
            .await
            .unwrap();
        assert_eq!(completion.authentication, original);
        assert!(completion.remember_me);
    }
}
