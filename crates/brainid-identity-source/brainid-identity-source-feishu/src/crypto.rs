use brainid_support::crypto::aes_cbc_decrypt_payload;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

pub struct FeiShuEventDecryptUtils;

impl FeiShuEventDecryptUtils {
    pub fn decrypt(key: &str, payload: &str) -> Result<String, BrainIdException> {
        aes_cbc_decrypt_payload(payload, key).map_err(|_| {
            BrainIdException::new(Messages::get0(
                "error.identity_source.feishu.decrypt_failed",
            ))
        })
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_support::crypto::{aes_cbc_encrypt, base64, sha256};

    fn encrypt(plaintext: &str, key: &str) -> String {
        let mut plaintext_bytes = plaintext.as_bytes().to_vec();
        let padding = 16 - plaintext_bytes.len() % 16;
        plaintext_bytes.resize(plaintext_bytes.len() + padding, padding as u8);
        let iv = [0_u8; 16];
        let cipher = aes_cbc_encrypt(&sha256(key.as_bytes()), &iv, &plaintext_bytes).unwrap();
        let mut payload = iv.to_vec();
        payload.extend_from_slice(&cipher);
        base64(&payload)
    }

    #[test]
    fn decrypts_aes_cbc_payload() {
        let payload = encrypt("encrypted-payload", "encrypt-key");
        let decrypted = FeiShuEventDecryptUtils::decrypt("encrypt-key", &payload).unwrap();
        assert_eq!(decrypted, "encrypted-payload");
    }

    #[test]
    fn rejects_invalid_payload_with_localized_error() {
        let error = FeiShuEventDecryptUtils::decrypt("encrypt-key", "not-base64").unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.identity_source.feishu.decrypt_failed")
        );
    }

    #[test]
    fn wrong_key_never_recovers_the_plaintext() {
        let payload = encrypt("encrypted-payload", "encrypt-key");
        let result = FeiShuEventDecryptUtils::decrypt("other-key", &payload);
        assert!(result.map_or(true, |text| text != "encrypted-payload"));
    }
}
