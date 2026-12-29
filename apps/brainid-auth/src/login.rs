use std::sync::Arc;

use brainid_communal::enums::UserStatus;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::identity::{SsoUserDetails, SsoUserLookup};
use crate::ports::PasswordEncoder;

pub fn login_failed() -> BrainIdException {
    BrainIdException::detailed("EX000101", Messages::get0("error.status.ex000101"), 400)
}

pub struct PasswordLoginService {
    users: Arc<dyn SsoUserLookup>,
    encoder: Arc<dyn PasswordEncoder>,
}

impl PasswordLoginService {
    pub fn new(users: Arc<dyn SsoUserLookup>, encoder: Arc<dyn PasswordEncoder>) -> Self {
        Self { users, encoder }
    }

    pub async fn authenticate(
        &self,
        keyword: &str,
        password: &str,
    ) -> Result<SsoUserDetails, BrainIdException> {
        let Some(user) = self.users.find_user(keyword).await? else {
            tracing::info!("{}", Messages::get0("log.uc.userdetail.account_not_found"));
            return Err(login_failed());
        };
        let details = SsoUserDetails::from_user(&user, Vec::new());
        let password_matches = self
            .encoder
            .matches(password, details.password.as_deref().unwrap_or_default());
        if password_matches && !details.enabled {
            return Err(BrainIdException::detailed(
                "EX000104",
                Messages::get0("error.status.ex000104"),
                400,
            ));
        }
        if password_matches && !details.account_non_locked {
            return Err(BrainIdException::detailed(
                "EX000103",
                Messages::get0("error.status.ex000103"),
                400,
            ));
        }
        if password_matches && details.account_non_expired && details.credentials_non_expired {
            return Ok(details);
        }
        tracing::warn!("{}", Messages::get0("log.uc.authentication.failed"));
        Err(login_failed())
    }

    pub fn status_error(user_status: Option<UserStatus>) -> Option<BrainIdException> {
        match user_status {
            Some(UserStatus::Disabled) => Some(BrainIdException::with_status(
                Messages::get0("error.core.authentication.account_disabled"),
                401,
            )),
            Some(UserStatus::Locked | UserStatus::ExpiredLocked) => {
                Some(BrainIdException::with_status(
                    Messages::get0("error.core.authentication.account_locked"),
                    401,
                ))
            }
            Some(UserStatus::PasswordExpiredLocked) => Some(BrainIdException::with_status(
                Messages::get0("error.core.authentication.password_expired"),
                401,
            )),
            _ => None,
        }
    }
}

pub fn decrypt_submitted_password(submitted: &str, secret: &str) -> Option<String> {
    brainid_support::crypto::aes_gcm_decrypt(submitted, secret).ok()
}
#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use async_trait::async_trait;
    use brainid_communal::entity::account::UserEntity;
    use brainid_support::repository::base::BaseEntity;

    use super::*;

    struct Lookup {
        user: Mutex<Option<UserEntity>>,
    }

    #[async_trait]
    impl SsoUserLookup for Lookup {
        async fn find_user(&self, keyword: &str) -> Result<Option<UserEntity>, BrainIdException> {
            let user = self.user.lock().unwrap().clone();
            Ok(user.filter(|user| {
                user.username.as_deref() == Some(keyword)
                    || user.email.as_deref() == Some(keyword)
                    || user.phone.as_deref() == Some(keyword)
            }))
        }
    }

    struct Encoder;

    impl PasswordEncoder for Encoder {
        fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
            encoded_password == format!("encoded:{raw_password}")
        }
        fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
            Ok(format!("encoded:{raw_password}"))
        }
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
            password: Some("encoded:secret".into()),
            status: Some(UserStatus::Enabled),
            ..Default::default()
        }
    }

    fn service(user: Option<UserEntity>) -> PasswordLoginService {
        PasswordLoginService::new(
            Arc::new(Lookup {
                user: Mutex::new(user),
            }),
            Arc::new(Encoder),
        )
    }

    #[tokio::test]
    async fn authenticates_by_username_phone_or_email_with_the_right_password() {
        for keyword in ["alice", "alice@example.com", "13800138000"] {
            let service = service(Some(user()));
            let details = service.authenticate(keyword, "secret").await.unwrap();
            assert_eq!(details.id, "user-1");
            assert!(details.enabled);
            assert!(details.account_non_locked);
        }
    }

    #[tokio::test]
    async fn returns_the_generic_login_failure_for_unknown_or_wrong_passwords() {
        let unknown = service(None);
        let error = unknown.authenticate("nobody", "secret").await.unwrap_err();
        assert_eq!(error.error_code(), "EX000101");
        assert_eq!(error.http_status(), 400);
        let wrong = service(Some(user()));
        assert_eq!(
            wrong
                .authenticate("alice", "wrong")
                .await
                .unwrap_err()
                .error_code(),
            "EX000101"
        );
        let mut locked = user();
        locked.status = Some(UserStatus::Locked);
        let locked = service(Some(locked));
        assert_eq!(
            locked
                .authenticate("alice", "wrong")
                .await
                .unwrap_err()
                .error_code(),
            "EX000101"
        );
    }

    #[tokio::test]
    async fn reports_locked_or_disabled_only_after_the_password_matches() {
        let mut locked = user();
        locked.status = Some(UserStatus::Locked);
        let locked = service(Some(locked));
        let error = locked.authenticate("alice", "secret").await.unwrap_err();
        assert_eq!(error.error_code(), "EX000103");
        assert_eq!(error.description(), Messages::get0("error.status.ex000103"));

        let mut disabled = user();
        disabled.status = Some(UserStatus::Disabled);
        let disabled = service(Some(disabled));
        let error = disabled.authenticate("alice", "secret").await.unwrap_err();
        assert_eq!(error.error_code(), "EX000104");
        assert_eq!(error.description(), Messages::get0("error.status.ex000104"));
    }

    #[test]
    fn account_status_messages_match_the_shared_keys() {
        assert!(PasswordLoginService::status_error(Some(UserStatus::Disabled)).is_some());
        assert!(PasswordLoginService::status_error(Some(UserStatus::Locked)).is_some());
        assert!(PasswordLoginService::status_error(Some(UserStatus::Enabled)).is_none());
        let error = login_failed();
        assert_eq!(error.description(), Messages::get0("error.status.ex000101"));
    }

    #[test]
    fn decrypts_the_login_secret_payload_and_rejects_bad_ciphertext() {
        let key = brainid_support::crypto::generate_aes_key();
        let encrypted = brainid_support::crypto::aes_gcm_encrypt("secret", &key).unwrap();
        assert_eq!(
            decrypt_submitted_password(&encrypted, &key).as_deref(),
            Some("secret")
        );
        assert!(decrypt_submitted_password(&encrypted, "bad-key").is_none());
    }
}
