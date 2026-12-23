use argon2::Algorithm;
use argon2::Argon2;
use argon2::Params;
use argon2::Version;
use argon2::password_hash::{PasswordHash, PasswordHasher, PasswordVerifier, SaltString};
use brainid_support::crypto;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::ports::PasswordEncoder;

/// legacy Security's default Argon2PasswordEncoder parameters.
pub const ARGON2_MEMORY_KIB: u32 = 1 << 14;
pub const ARGON2_ITERATIONS: u32 = 2;
pub const ARGON2_PARALLELISM: u32 = 1;
pub const ARGON2_HASH_LENGTH: usize = 32;
pub const ARGON2_SALT_LENGTH: usize = 16;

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
        if let Some(noop) = encoded_password.strip_prefix("{noop}") {
            return crypto::constant_time_equals(noop.as_bytes(), raw_password.as_bytes());
        }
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
        Self::argon2()
            .verify_password(raw_password.as_bytes(), &parsed)
            .is_ok()
    }

    fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
        let salt_bytes = crypto::random_bytes(ARGON2_SALT_LENGTH);
        let salt = SaltString::encode_b64(&salt_bytes)
            .map_err(|_| Self::error("error.uc.userdetail.operation_failed"))?;
        let hash = Self::argon2()
            .hash_password(raw_password.as_bytes(), &salt)
            .map_err(|_| Self::error("error.uc.userdetail.operation_failed"))?;
        Ok(format!("{{argon2}}{hash}"))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn encodes_with_legacy_argon2id_parameters_and_verifies() {
        let encoder = Argon2PasswordEncoder;
        let encoded = encoder.encode("correct horse battery staple").unwrap();
        assert!(encoded.starts_with("{argon2}$argon2id$v=19$m=16384,t=2,p=1$"));
        assert!(encoder.matches("correct horse battery staple", &encoded));
        assert!(!encoder.matches("wrong", &encoded));
        let without_prefix = encoded.strip_prefix("{argon2}").unwrap();
        assert!(encoder.matches("correct horse battery staple", without_prefix));
        assert!(!encoder.matches("anything", "{bcrypt}$2a$10$not-supported"));
        assert!(encoder.matches("plain", "{noop}plain"));
        assert!(!encoder.matches("plain", "not-a-hash"));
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
}
