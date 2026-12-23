use crate::crypto::{CryptoError, aes_gcm_decrypt, aes_gcm_encrypt, generate_aes_key};

fn has_text(value: &str) -> bool {
    !value.trim().is_empty()
}

pub fn generate_key() -> String {
    generate_aes_key()
}

pub fn encrypt(content: &str, secret_key: &str) -> Result<Option<String>, CryptoError> {
    if !has_text(content) {
        return Ok(None);
    }
    aes_gcm_encrypt(content, secret_key).map(Some)
}

pub fn decrypt(content: &str, secret_key: &str) -> Result<Option<String>, CryptoError> {
    if !has_text(content) {
        return Ok(None);
    }
    aes_gcm_decrypt(content, secret_key).map(Some)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn encrypts_and_decrypts_text() {
        let key = generate_key();
        let encrypted = encrypt("hello", &key).unwrap().unwrap();
        assert_eq!(decrypt(&encrypted, &key).unwrap().unwrap(), "hello");
    }

    #[test]
    fn skips_blank_content() {
        let key = generate_key();
        assert!(encrypt("", &key).unwrap().is_none());
        assert!(encrypt("   ", &key).unwrap().is_none());
        assert!(decrypt("", &key).unwrap().is_none());
    }
}
