use std::sync::{Arc, OnceLock};

use argon2::Algorithm;
use argon2::Argon2;
use argon2::Params;
use argon2::Version;
use argon2::password_hash::{PasswordHash, PasswordHasher, PasswordVerifier, SaltString};
use brainid_support::crypto;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use tokio::sync::Semaphore;

use crate::ports::PasswordEncoder;

pub const ARGON2_MEMORY_KIB: u32 = 19_456;
pub const ARGON2_ITERATIONS: u32 = 2;
pub const ARGON2_PARALLELISM: u32 = 1;
pub const ARGON2_HASH_LENGTH: usize = 32;
pub const ARGON2_SALT_LENGTH: usize = 16;
const CURRENT_HASH_PREFIX: &str = "{argon2}$argon2id$v=19$m=19456,t=2,p=1$";
const MAX_ARGON2_CONCURRENCY: usize = 16;
pub const DUMMY_PASSWORD_HASH: &str = "{argon2}$argon2id$v=19$m=16384,t=2,p=1$e/9WsFzHoWKGXLSVeqDZLw$ox1mAkXY+cBQ+47MHO6KG5FiI5IjJEjF/rAJGtmcqtk";

static ARGON2_SEMAPHORE: OnceLock<Arc<Semaphore>> = OnceLock::new();

fn argon2_concurrency_limit() -> usize {
    std::thread::available_parallelism()
        .map(|count| count.get().saturating_mul(2))
        .unwrap_or(2)
        .clamp(2, MAX_ARGON2_CONCURRENCY)
}

fn argon2_semaphore() -> &'static Arc<Semaphore> {
    ARGON2_SEMAPHORE.get_or_init(|| Arc::new(Semaphore::new(argon2_concurrency_limit())))
}

pub async fn run_password_hashing<F, T>(operation: F) -> Result<T, BrainIdException>
where
    F: FnOnce() -> T + Send + 'static,
    T: Send + 'static,
{
    let permit = argon2_semaphore()
        .clone()
        .acquire_owned()
        .await
        .map_err(|_| {
            BrainIdException::new(Messages::get0("error.uc.userdetail.operation_failed"))
        })?;
    tokio::task::spawn_blocking(move || {
        let _permit = permit;
        operation()
    })
    .await
    .map_err(|_| BrainIdException::new(Messages::get0("error.uc.userdetail.operation_failed")))
}

pub async fn matches_blocking(
    encoder: Arc<dyn PasswordEncoder>,
    raw_password: String,
    encoded_password: String,
) -> bool {
    run_password_hashing(move || encoder.matches(&raw_password, &encoded_password))
        .await
        .unwrap_or(false)
}

pub async fn encode_blocking(
    encoder: Arc<dyn PasswordEncoder>,
    raw_password: String,
) -> Result<String, BrainIdException> {
    run_password_hashing(move || encoder.encode(&raw_password)).await?
}

#[derive(Debug, Default, Clone, Copy)]
pub struct Argon2PasswordEncoder;

impl Argon2PasswordEncoder {
    fn argon2() -> Argon2<'static> {
        let params = Params::new(
            ARGON2_MEMORY_KIB,
            ARGON2_ITERATIONS,
            ARGON2_PARALLELISM,
            Some(ARGON2_HASH_LENGTH),
        )
        .expect("static Argon2 parameters are valid");
        Argon2::new(Algorithm::Argon2id, Version::V0x13, params)
    }

    fn error(message_key: &str) -> BrainIdException {
        BrainIdException::new(Messages::get0(message_key))
    }
}

impl PasswordEncoder for Argon2PasswordEncoder {
    fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
        let stripped = encoded_password
            .strip_prefix("{argon2}")
            .unwrap_or(encoded_password);
        if let Some(hash) = stripped.strip_prefix("{bcrypt}") {
            return brainid_support::security::password::verify_bcrypt(raw_password, hash);
        }
        if let Some(hash) = stripped.strip_prefix("{pbkdf2}") {
            return brainid_support::security::password::verify_pbkdf2(raw_password, hash);
        }
        let Ok(parsed) = PasswordHash::new(stripped) else {
            return false;
        };
        let password_bytes = zeroize::Zeroizing::new(raw_password.as_bytes().to_vec());
        Self::argon2()
            .verify_password(password_bytes.as_ref(), &parsed)
            .is_ok()
    }

    fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
        let salt_bytes = crypto::random_bytes(ARGON2_SALT_LENGTH);
        let salt = SaltString::encode_b64(&salt_bytes)
            .map_err(|_| Self::error("error.uc.userdetail.operation_failed"))?;
        let password_bytes = zeroize::Zeroizing::new(raw_password.as_bytes().to_vec());
        let hash = Self::argon2()
            .hash_password(password_bytes.as_ref(), &salt)
            .map_err(|_| Self::error("error.uc.userdetail.operation_failed"))?;
        Ok(format!("{{argon2}}{hash}"))
    }

    fn needs_rehash(&self, encoded_password: &str) -> bool {
        !encoded_password.starts_with(CURRENT_HASH_PREFIX)
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use super::*;

    #[test]
    fn encodes_with_owasp_argon2id_parameters_and_verifies() {
        let encoder = Argon2PasswordEncoder;
        let encoded = encoder.encode("correct horse battery staple").unwrap();
        assert!(encoded.starts_with("{argon2}$argon2id$v=19$m=19456,t=2,p=1$"));
        assert!(encoder.matches("correct horse battery staple", &encoded));
        assert!(!encoder.matches("wrong", &encoded));
        let without_prefix = encoded.strip_prefix("{argon2}").unwrap();
        assert!(encoder.matches("correct horse battery staple", without_prefix));
        assert!(!encoder.matches("anything", "{bcrypt}$2a$10$not-supported"));
        assert!(!encoder.matches("plain", "{noop}plain"));
        assert!(!encoder.matches("plain", "not-a-hash"));
    }

    #[test]
    fn detects_legacy_and_lower_parameter_hashes_for_upgrade() {
        let encoder = Argon2PasswordEncoder;
        let encoded = encoder.encode("secret").unwrap();
        assert!(!encoder.needs_rehash(&encoded));
        assert!(encoder.needs_rehash(
            "{argon2}$argon2id$v=19$m=16384,t=2,p=1$e/9WsFzHoWKGXLSVeqDZLw$ox1mAkXY+cBQ+47MHO6KG5FiI5IjJEjF/rAJGtmcqtk"
        ));
        assert!(encoder.needs_rehash("{bcrypt}$2a$10$not-used"));
        assert!(encoder.needs_rehash("{pbkdf2}abc"));
        assert!(encoder.needs_rehash("{noop}plain"));
    }

    #[test]
    fn verifies_legacy_bcrypt_and_pbkdf2_prefixed_hashes() {
        let encoder = Argon2PasswordEncoder;
        let bcrypt = "{bcrypt}$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG"; // nosemgrep: generic.secrets.security.detected-bcrypt-hash.detected-bcrypt-hash
        assert!(encoder.matches("password", bcrypt));
        assert!(!encoder.matches("wrong", bcrypt));
        let pbkdf2 = "{pbkdf2}00112233445566778899aabbccddeeffc03c3f259d236b79a41e1ab1be2e0c4896e75bf997c0bad685ca85fb135a0a4d";
        assert!(encoder.matches("Legacy-passphrase", pbkdf2));
        assert!(!encoder.matches("wrong", pbkdf2));
        assert!(!encoder.matches("Legacy-passphrase", "{pbkdf2}zz"));
    }

    #[test]
    fn argon2_concurrency_limit_is_bounded() {
        let limit = argon2_concurrency_limit();
        assert!((2..=MAX_ARGON2_CONCURRENCY).contains(&limit));
    }

    struct ThreadRecordingEncoder {
        observed: Mutex<Option<std::thread::ThreadId>>,
    }

    impl PasswordEncoder for ThreadRecordingEncoder {
        fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
            *self.observed.lock().unwrap() = Some(std::thread::current().id());
            raw_password == encoded_password
        }

        fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
            *self.observed.lock().unwrap() = Some(std::thread::current().id());
            Ok(raw_password.to_string())
        }
    }

    #[tokio::test(flavor = "current_thread")]
    async fn blocking_helpers_run_hashing_off_the_async_worker_thread() {
        let caller = std::thread::current().id();
        let encoder = Arc::new(ThreadRecordingEncoder {
            observed: Mutex::new(None),
        });
        let encoder_trait: Arc<dyn PasswordEncoder> = encoder.clone();
        assert!(matches_blocking(encoder_trait.clone(), "a".into(), "a".into()).await);
        let first = encoder.observed.lock().unwrap().take().unwrap();
        assert_ne!(first, caller);
        let encoded = encode_blocking(encoder_trait, "hash".into()).await.unwrap();
        assert_eq!(encoded, "hash");
        let second = encoder.observed.lock().unwrap().take().unwrap();
        assert_ne!(second, caller);
    }

    struct FailingEncoder;

    impl PasswordEncoder for FailingEncoder {
        fn matches(&self, _raw_password: &str, _encoded_password: &str) -> bool {
            panic!("encoder panicked");
        }

        fn encode(&self, _raw_password: &str) -> Result<String, BrainIdException> {
            panic!("encoder panicked");
        }
    }

    #[tokio::test]
    async fn panicking_encoder_fails_closed_off_worker() {
        let encoder: Arc<dyn PasswordEncoder> = Arc::new(FailingEncoder);
        assert!(!matches_blocking(encoder.clone(), "a".into(), "b".into()).await);
        assert!(encode_blocking(encoder, "a".into()).await.is_err());
    }
}
