use std::sync::Arc;

use brainid_communal::enums::UserStatus;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::identity::{SsoUserDetails, SsoUserLookup};
use crate::password::{DUMMY_PASSWORD_HASH, encode_blocking, matches_blocking};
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
            let _ = matches_blocking(
                self.encoder.clone(),
                password.to_string(),
                DUMMY_PASSWORD_HASH.to_string(),
            )
            .await;
            tracing::info!("{}", Messages::get0("log.uc.userdetail.account_not_found"));
            return Err(login_failed());
        };
        let details = SsoUserDetails::from_user(&user, Vec::new());
        let stored_password = details
            .password
            .as_deref()
            .filter(|value| !value.trim().is_empty());
        let password_matches = match stored_password {
            Some(encoded) => {
                matches_blocking(
                    self.encoder.clone(),
                    password.to_string(),
                    encoded.to_string(),
                )
                .await
            }
            None => {
                let _ = matches_blocking(
                    self.encoder.clone(),
                    password.to_string(),
                    DUMMY_PASSWORD_HASH.to_string(),
                )
                .await;
                false
            }
        };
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
            if let Some(encoded) = stored_password
                && self.encoder.needs_rehash(encoded)
            {
                match encode_blocking(self.encoder.clone(), password.to_string()).await {
                    Ok(new_hash) => {
                        if let Err(error) = self
                            .users
                            .update_password_hash(&details.id, &new_hash)
                            .await
                        {
                            tracing::warn!(
                                %error,
                                "{}",
                                Messages::get0("log.auth.password.rehash_failed")
                            );
                        }
                    }
                    Err(error) => {
                        tracing::warn!(%error, "{}", Messages::get0("log.auth.password.rehash_failed"));
                    }
                }
            }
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
    use std::sync::atomic::{AtomicUsize, Ordering};

    use async_trait::async_trait;
    use brainid_communal::entity::account::UserEntity;
    use brainid_support::repository::base::BaseEntity;

    use super::*;
    use crate::password::Argon2PasswordEncoder;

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

    struct CountingEncoder {
        inner: Box<dyn PasswordEncoder>,
        calls: Arc<AtomicUsize>,
    }

    impl PasswordEncoder for CountingEncoder {
        fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
            self.calls.fetch_add(1, Ordering::SeqCst);
            self.inner.matches(raw_password, encoded_password)
        }

        fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
            self.inner.encode(raw_password)
        }

        fn needs_rehash(&self, encoded_password: &str) -> bool {
            self.inner.needs_rehash(encoded_password)
        }
    }

    #[tokio::test]
    async fn unknown_users_and_empty_hashes_run_the_dummy_argon2_verification() {
        let calls = Arc::new(AtomicUsize::new(0));
        let encoder = Arc::new(CountingEncoder {
            inner: Box::new(Argon2PasswordEncoder),
            calls: calls.clone(),
        });
        let unknown = PasswordLoginService::new(
            Arc::new(Lookup {
                user: Mutex::new(None),
            }),
            encoder.clone(),
        );
        let error = unknown.authenticate("nobody", "secret").await.unwrap_err();
        assert_eq!(error.error_code(), "EX000101");
        assert_eq!(calls.load(Ordering::SeqCst), 1);

        calls.store(0, Ordering::SeqCst);
        let mut empty = user();
        empty.password = None;
        let empty = PasswordLoginService::new(
            Arc::new(Lookup {
                user: Mutex::new(Some(empty)),
            }),
            encoder.clone(),
        );
        let error = empty.authenticate("alice", "secret").await.unwrap_err();
        assert_eq!(error.error_code(), "EX000101");
        assert_eq!(calls.load(Ordering::SeqCst), 1);

        calls.store(0, Ordering::SeqCst);
        let mut impostor = user();
        impostor.password = None;
        let impostor = PasswordLoginService::new(
            Arc::new(Lookup {
                user: Mutex::new(Some(impostor)),
            }),
            encoder,
        );
        assert_eq!(
            impostor
                .authenticate("alice", "brainid-dummy-password")
                .await
                .unwrap_err()
                .error_code(),
            "EX000101"
        );
        assert_eq!(calls.load(Ordering::SeqCst), 1);
    }

    struct UpgradingLookup {
        user: Mutex<Option<UserEntity>>,
        updates: Mutex<Vec<(String, String)>>,
    }

    #[async_trait]
    impl SsoUserLookup for UpgradingLookup {
        async fn find_user(&self, _keyword: &str) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self.user.lock().unwrap().clone())
        }

        async fn update_password_hash(
            &self,
            user_id: &str,
            encoded_password: &str,
        ) -> Result<(), BrainIdException> {
            self.updates
                .lock()
                .unwrap()
                .push((user_id.to_string(), encoded_password.to_string()));
            Ok(())
        }
    }

    struct UpgradeEncoder;

    impl PasswordEncoder for UpgradeEncoder {
        fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
            encoded_password == "legacy-hash" && raw_password == "secret"
        }

        fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
            Ok(format!("new-hash:{raw_password}"))
        }

        fn needs_rehash(&self, encoded_password: &str) -> bool {
            encoded_password != "new-hash:secret"
        }
    }

    #[tokio::test]
    async fn successful_login_upgrades_legacy_password_hashes() {
        let mut legacy = user();
        legacy.password = Some("legacy-hash".into());
        let lookup = Arc::new(UpgradingLookup {
            user: Mutex::new(Some(legacy)),
            updates: Mutex::new(Vec::new()),
        });
        let service = PasswordLoginService::new(lookup.clone(), Arc::new(UpgradeEncoder));
        service.authenticate("alice", "secret").await.unwrap();
        assert_eq!(
            lookup.updates.lock().unwrap().as_slice(),
            [("user-1".to_string(), "new-hash:secret".to_string())]
        );
    }

    #[tokio::test]
    async fn login_rejects_a_disabled_account_only_after_password_verification() {
        let calls = Arc::new(AtomicUsize::new(0));
        let encoder = Arc::new(CountingEncoder {
            inner: Box::new(UpgradeEncoder),
            calls: calls.clone(),
        });
        let mut disabled = user();
        disabled.password = Some("legacy-hash".into());
        disabled.status = Some(UserStatus::Disabled);
        let service = PasswordLoginService::new(
            Arc::new(Lookup {
                user: Mutex::new(Some(disabled)),
            }),
            encoder,
        );
        assert_eq!(
            service
                .authenticate("alice", "wrong")
                .await
                .unwrap_err()
                .error_code(),
            "EX000101"
        );
        assert_eq!(calls.load(Ordering::SeqCst), 1);
    }
}
