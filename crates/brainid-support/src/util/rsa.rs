use rsa::{RsaPrivateKey, RsaPublicKey};

use crate::crypto::{
    self, CryptoError, base64, decode_base64, generate_rsa_key_pair, load_rsa_private_key,
    load_rsa_public_key,
};
use crate::exception::BrainIdException;
use crate::i18n::Messages;

pub const PRIVATE_KEY: &str = "PRIVATE_KEY";
pub const PUBLIC_KEY: &str = "PUBLIC_KEY";
const MIN_KEY_SIZE: usize = 2048;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RsaKeys {
    pub private_key: RsaPrivateKey,
    pub public_key: RsaPublicKey,
}

pub fn get_keys(key_size: usize) -> Result<RsaKeys, BrainIdException> {
    if key_size < MIN_KEY_SIZE {
        return Err(BrainIdException::new(Messages::get0(
            "error.support.rsa.key_size_too_small",
        )));
    }
    let (private_key, public_key) = generate_rsa_key_pair(key_size).map_err(|_| {
        BrainIdException::new(Messages::get0("error.support.rsa.key_generation_failed"))
    })?;
    Ok(RsaKeys {
        private_key,
        public_key,
    })
}

pub fn load_public_key(public_key: &str) -> Result<RsaPublicKey, BrainIdException> {
    load_rsa_public_key(public_key)
        .map_err(|_| BrainIdException::new(Messages::get0("error.support.rsa.public_key_invalid")))
}

pub fn load_private_key(private_key: &str) -> Result<RsaPrivateKey, BrainIdException> {
    load_rsa_private_key(private_key)
        .map_err(|_| BrainIdException::new(Messages::get0("error.support.rsa.private_key_invalid")))
}

pub fn encrypt(
    public_key: &RsaPublicKey,
    plain_text_data: &[u8],
) -> Result<String, BrainIdException> {
    crypto::rsa_encrypt(public_key, plain_text_data).map_err(crypto_failure)
}

pub fn decrypt(
    private_key: &RsaPrivateKey,
    cipher_data: &[u8],
) -> Result<String, BrainIdException> {
    let decrypted = crypto::rsa_decrypt(private_key, cipher_data).map_err(crypto_failure)?;
    Ok(String::from_utf8_lossy(&decrypted).into_owned())
}

pub fn base64_to_str(bytes: &[u8]) -> String {
    base64(bytes)
}

pub fn str_to_base64(value: &str) -> Result<Vec<u8>, BrainIdException> {
    decode_base64(value).map_err(crypto_failure)
}

fn crypto_failure(error: CryptoError) -> BrainIdException {
    BrainIdException::new(error.to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_short_key_sizes() {
        let error = get_keys(1024).unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.support.rsa.key_size_too_small")
        );
    }

    #[test]
    fn generates_and_round_trips_keys() {
        let keys = get_keys(2048).unwrap();
        let public = crypto::base64(&crypto::public_key_der(&keys.public_key).unwrap());
        let private = crypto::base64(&crypto::private_key_der(&keys.private_key).unwrap());
        let loaded_public = load_public_key(&public).unwrap();
        let loaded_private = load_private_key(&private).unwrap();
        assert_eq!(loaded_public, keys.public_key);
        assert_eq!(loaded_private, keys.private_key);

        let encrypted = encrypt(&loaded_public, b"hello").unwrap();
        let cipher = decode_base64(&encrypted).unwrap();
        assert_eq!(decrypt(&loaded_private, &cipher).unwrap(), "hello");
    }

    #[test]
    fn rejects_invalid_encoded_keys() {
        assert_eq!(
            load_public_key("not-a-key").unwrap_err().description(),
            Messages::get0("error.support.rsa.public_key_invalid")
        );
        assert_eq!(
            load_private_key("not-a-key").unwrap_err().description(),
            Messages::get0("error.support.rsa.private_key_invalid")
        );
    }
}
