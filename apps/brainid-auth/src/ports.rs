use async_trait::async_trait;
use brainid_communal::entity::account::UserEntity;
use brainid_communal::entity::authn::UserMfaCredentialEntity;
use brainid_communal::enums::MessageNoticeChannel;
use brainid_communal::enums::authn::MfaMethod;
use brainid_support::exception::BrainIdException;
use chrono::NaiveDateTime;
use serde_json::Value;

#[async_trait]
pub trait OtpPort: Send + Sync {
    async fn send_otp(
        &self,
        recipient: &str,
        otp_type: &str,
        channel: MessageNoticeChannel,
    ) -> Result<(), BrainIdException>;

    async fn check_otp(
        &self,
        otp_type: &str,
        channel: MessageNoticeChannel,
        recipient: &str,
        code: &str,
    ) -> Result<bool, BrainIdException>;
}

/// Password hashing abstraction matching Spring Security's delegating encoder.
pub trait PasswordEncoder: Send + Sync {
    fn matches(&self, raw_password: &str, encoded_password: &str) -> bool;
    fn encode(&self, raw_password: &str) -> Result<String, BrainIdException>;
}

#[async_trait]
pub trait PasswordPolicy: Send + Sync {
    async fn validate(&self, user: &UserEntity, password: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait PasswordResetUserRepository: Send + Sync {
    async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, BrainIdException>;
    async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, BrainIdException>;
    async fn find_by_id(&self, user_id: &str) -> Result<Option<UserEntity>, BrainIdException>;

    /// Atomically replaces the password, clears the forced-change flag and records history.
    async fn apply_password_change(
        &self,
        user_id: &str,
        encoded_password: &str,
        change_time: NaiveDateTime,
    ) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait PasswordResetTokenStore: Send + Sync {
    async fn save_token(
        &self,
        session_id: &str,
        token_id: &str,
        user_id: &str,
        ttl_seconds: u64,
    ) -> Result<(), BrainIdException>;
    async fn token_user_id(
        &self,
        session_id: &str,
        token_id: &str,
    ) -> Result<Option<String>, BrainIdException>;
    async fn delete_token(&self, session_id: &str, token_id: &str) -> Result<(), BrainIdException>;
    async fn session_token_id(&self, session_id: &str) -> Result<Option<String>, BrainIdException>;
    async fn set_session_token_id(
        &self,
        session_id: &str,
        token_id: &str,
    ) -> Result<(), BrainIdException>;
    async fn remove_session_token_id(&self, session_id: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait SessionRevocation: Send + Sync {
    /// Sends back-channel logout to every session and expires all except `retained_session_id`.
    async fn revoke_and_expire_sessions(
        &self,
        username: &str,
        retained_session_id: Option<&str>,
    ) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait SessionAttributes: Send + Sync {
    async fn get(&self, session_id: &str, name: &str) -> Result<Option<Value>, BrainIdException>;
    async fn set(&self, session_id: &str, name: &str, value: Value)
    -> Result<(), BrainIdException>;
    async fn remove(&self, session_id: &str, name: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait AttemptCounter: Send + Sync {
    async fn increment(&self, key: &str) -> Result<i64, BrainIdException>;
    async fn expire(&self, key: &str, ttl_seconds: u64) -> Result<(), BrainIdException>;
    async fn set(&self, key: &str, value: &str, ttl_seconds: u64) -> Result<(), BrainIdException>;
    async fn delete(&self, key: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait MfaConfiguration: Send + Sync {
    async fn enabled_methods(&self) -> Result<Vec<MfaMethod>, BrainIdException>;
}

#[async_trait]
pub trait MfaUserRepository: Send + Sync {
    async fn find_by_id(&self, user_id: &str) -> Result<Option<UserEntity>, BrainIdException>;
    async fn find_by_username(
        &self,
        username: &str,
    ) -> Result<Option<UserEntity>, BrainIdException>;
}

#[async_trait]
pub trait MfaCredentialRepository: Send + Sync {
    async fn find_by_user_and_method(
        &self,
        user_id: &str,
        method: MfaMethod,
    ) -> Result<Option<UserMfaCredentialEntity>, BrainIdException>;
    async fn save(&self, credential: &UserMfaCredentialEntity) -> Result<(), BrainIdException>;
    async fn mark_step_used(&self, credential_id: &str, step: i64)
    -> Result<u64, BrainIdException>;
}

#[async_trait]
pub trait SecretCipher: Send + Sync {
    async fn encrypt(&self, plain_text: &str) -> Result<String, BrainIdException>;
    async fn decrypt(&self, cipher_text: &str) -> Result<String, BrainIdException>;
}
