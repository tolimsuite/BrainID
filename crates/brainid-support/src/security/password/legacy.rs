use pbkdf2::pbkdf2_hmac;
use sha2::Sha256;

use crate::crypto::constant_time_equals;

const PBKDF2_SALT_LENGTH: usize = 16;
const PBKDF2_HASH_LENGTH: usize = 32;
const PBKDF2_ITERATIONS: u32 = 310_000;

pub fn verify_bcrypt(raw_password: &str, encoded_password: &str) -> bool {
    bcrypt::verify(raw_password, encoded_password).unwrap_or(false)
}

pub fn verify_pbkdf2(raw_password: &str, encoded_password: &str) -> bool {
    let Ok(decoded) = hex::decode(encoded_password) else {
        return false;
    };
    if decoded.len() != PBKDF2_SALT_LENGTH + PBKDF2_HASH_LENGTH {
        return false;
    }
    let (salt, expected) = decoded.split_at(PBKDF2_SALT_LENGTH);
    let mut actual = [0u8; PBKDF2_HASH_LENGTH];
    pbkdf2_hmac::<Sha256>(
        raw_password.as_bytes(),
        salt,
        PBKDF2_ITERATIONS,
        &mut actual,
    );
    constant_time_equals(expected, &actual)
}

#[cfg(test)]
mod tests {
    use bcrypt::Version;

    use super::*;

    #[test]
    fn verifies_legacy_pbkdf2_sha256_defaults_vectors() {
        let salt = "00112233445566778899aabbccddeeff";
        let digest = "c03c3f259d236b79a41e1ab1be2e0c4896e75bf997c0bad685ca85fb135a0a4d";
        let encoded = format!("{salt}{digest}");
        assert!(verify_pbkdf2("Legacy-passphrase", &encoded));
        assert!(!verify_pbkdf2("wrong", &encoded));
        assert!(!verify_pbkdf2("Legacy-passphrase", "zz"));
        assert!(!verify_pbkdf2("Legacy-passphrase", &format!("{encoded}00")));
    }

    #[test]
    fn verifies_legacy_bcrypt_hashes_regardless_of_version_and_cost() {
        let legacy = "$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG"; // nosemgrep: generic.secrets.security.detected-bcrypt-hash.detected-bcrypt-hash
        assert!(verify_bcrypt("password", legacy));
        assert!(!verify_bcrypt("wrong", legacy));
        for version in [Version::TwoA, Version::TwoB, Version::TwoY] {
            let encoded = bcrypt::hash_with_result("Legacy-passphrase", 4)
                .unwrap()
                .format_for_version(version);
            assert!(verify_bcrypt("Legacy-passphrase", &encoded));
            assert!(!verify_bcrypt("wrong", &encoded));
        }
        assert!(!verify_bcrypt("password", "$2a$10$not-a-bcrypt-hash"));
        assert!(!verify_bcrypt("password", "not-a-hash"));
    }
}
