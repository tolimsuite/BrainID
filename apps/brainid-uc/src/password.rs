use argon2::password_hash::rand_core::OsRng;
use argon2::password_hash::{PasswordHash, PasswordHasher, PasswordVerifier, SaltString};
use argon2::{Algorithm, Argon2, Params, Version};
use brainid_support::exception::BrainIdException;

const ARGON2_MEMORY_KIB: u32 = 19_456;
const ARGON2_ITERATIONS: u32 = 2;
const ARGON2_PARALLELISM: u32 = 1;
const ARGON2_HASH_LENGTH: usize = 32;

pub trait PasswordEncoder: Send + Sync {
    fn matches(&self, raw_password: &str, encoded_password: &str) -> bool;
    fn encode(&self, raw_password: &str) -> Result<String, BrainIdException>;
}

#[derive(Debug, Clone, Copy, Default)]
pub struct DefaultPasswordEncoder;

impl PasswordEncoder for DefaultPasswordEncoder {
    fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
        let (id, encoded) = match encoded_password.split_once('}') {
            Some((prefix, rest)) if prefix.starts_with('{') => (&prefix[1..], rest),
            _ => ("argon2", encoded_password),
        };
        match id {
            "argon2" => verify_argon2(raw_password, encoded),
            "pbkdf2" => brainid_support::security::password::verify_pbkdf2(raw_password, encoded),
            "bcrypt" => brainid_support::security::password::verify_bcrypt(raw_password, encoded),
            _ => false,
        }
    }

    fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
        encode_argon2(raw_password).map(|encoded| format!("{{argon2}}{encoded}"))
    }
}

pub fn encode_argon2(raw_password: &str) -> Result<String, BrainIdException> {
    let params = Params::new(
        ARGON2_MEMORY_KIB,
        ARGON2_ITERATIONS,
        ARGON2_PARALLELISM,
        Some(ARGON2_HASH_LENGTH),
    )
    .map_err(|error| BrainIdException::new(error.to_string()))?;
    let argon2 = Argon2::new(Algorithm::Argon2id, Version::V0x13, params);
    let salt = SaltString::generate(&mut OsRng);
    let hash = argon2
        .hash_password(raw_password.as_bytes(), &salt)
        .map_err(|error| BrainIdException::new(error.to_string()))?;
    Ok(hash.to_string())
}

pub fn verify_argon2(raw_password: &str, encoded_password: &str) -> bool {
    let parsed = match PasswordHash::new(encoded_password) {
        Ok(parsed) => parsed,
        Err(_) => return false,
    };
    Argon2::default()
        .verify_password(raw_password.as_bytes(), &parsed)
        .is_ok()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn argon2_hashes_use_owasp_parameters_and_round_trip() {
        let encoder = DefaultPasswordEncoder;
        let encoded = encoder.encode("S3cret-passphrase").unwrap();
        assert!(encoded.starts_with("{argon2}$argon2id$v=19$m=19456,t=2,p=1$"));
        assert!(encoder.matches("S3cret-passphrase", &encoded));
        assert!(!encoder.matches("wrong-password", &encoded));
        assert!(!encoder.matches("plain", "{noop}plain"));
    }

    #[test]
    fn argon2_verification_accepts_an_unprefixed_phc_hash() {
        let encoded = encode_argon2("S3cret-passphrase").unwrap();
        assert!(DefaultPasswordEncoder.matches("S3cret-passphrase", &encoded));
    }

    #[test]
    fn pbkdf2_verification_uses_sha256_and_310000_iterations() {
        let salt = "00112233445566778899aabbccddeeff";
        let digest = "c03c3f259d236b79a41e1ab1be2e0c4896e75bf997c0bad685ca85fb135a0a4d";
        let encoded = format!("{salt}{digest}");
        let legacy = format!("{{pbkdf2}}{encoded}");
        assert!(DefaultPasswordEncoder.matches("Legacy-passphrase", &legacy));
        assert!(!DefaultPasswordEncoder.matches("wrong", &legacy));
        assert!(!DefaultPasswordEncoder.matches("Legacy-passphrase", "{pbkdf2}zz"));
    }

    #[test]
    fn bcrypt_verification_accepts_legacy_prefixed_hashes() {
        let legacy = "{bcrypt}$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG"; // nosemgrep: generic.secrets.security.detected-bcrypt-hash.detected-bcrypt-hash
        assert!(DefaultPasswordEncoder.matches("password", legacy));
        assert!(!DefaultPasswordEncoder.matches("wrong", legacy));
    }

    #[test]
    fn unknown_or_malformed_hashes_never_match() {
        assert!(!DefaultPasswordEncoder.matches("x", "{unknown}abc"));
        assert!(!DefaultPasswordEncoder.matches("x", "$argon2id$broken"));
        assert!(!DefaultPasswordEncoder.matches("x", "{bcrypt}$2a$10$invalid"));
    }
}
