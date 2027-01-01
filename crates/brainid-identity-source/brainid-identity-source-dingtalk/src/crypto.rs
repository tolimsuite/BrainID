use std::collections::HashMap;
use std::fmt;

use base64::Engine;
use base64::engine::general_purpose::{STANDARD, STANDARD_NO_PAD};
use brainid_support::crypto as crypto_facade;
use brainid_support::i18n::Messages;
use chrono::Utc;
use rand::RngExt;
use rand::distr::Alphanumeric;

const AES_ENCODE_KEY_LENGTH: usize = 43;
const RANDOM_LENGTH: usize = 16;
const BLOCK_SIZE: usize = 32;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum DingTalkEncryptException {
    EncryptionPlaintextIllegal,
    EncryptionTimestampIllegal,
    EncryptionNonceIllegal,
    AesKeyIllegal,
    SignatureNotMatch,
    ComputeSignatureError,
    ComputeEncryptTextError,
    ComputeDecryptTextError,
    ComputeDecryptTextLengthError,
    ComputeDecryptTextCorpIdError,
}

impl DingTalkEncryptException {
    pub const SUCCESS: i32 = 0;
    pub const ENCRYPTION_PLAINTEXT_ILLEGAL: i32 = 900001;
    pub const ENCRYPTION_TIMESTAMP_ILLEGAL: i32 = 900002;
    pub const ENCRYPTION_NONCE_ILLEGAL: i32 = 900003;
    pub const AES_KEY_ILLEGAL: i32 = 900004;
    pub const SIGNATURE_NOT_MATCH: i32 = 900005;
    pub const COMPUTE_SIGNATURE_ERROR: i32 = 900006;
    pub const COMPUTE_ENCRYPT_TEXT_ERROR: i32 = 900007;
    pub const COMPUTE_DECRYPT_TEXT_ERROR: i32 = 900008;
    pub const COMPUTE_DECRYPT_TEXT_LENGTH_ERROR: i32 = 900009;
    pub const COMPUTE_DECRYPT_TEXT_CORPID_ERROR: i32 = 900010;

    pub const fn code(self) -> i32 {
        match self {
            Self::EncryptionPlaintextIllegal => Self::ENCRYPTION_PLAINTEXT_ILLEGAL,
            Self::EncryptionTimestampIllegal => Self::ENCRYPTION_TIMESTAMP_ILLEGAL,
            Self::EncryptionNonceIllegal => Self::ENCRYPTION_NONCE_ILLEGAL,
            Self::AesKeyIllegal => Self::AES_KEY_ILLEGAL,
            Self::SignatureNotMatch => Self::SIGNATURE_NOT_MATCH,
            Self::ComputeSignatureError => Self::COMPUTE_SIGNATURE_ERROR,
            Self::ComputeEncryptTextError => Self::COMPUTE_ENCRYPT_TEXT_ERROR,
            Self::ComputeDecryptTextError => Self::COMPUTE_DECRYPT_TEXT_ERROR,
            Self::ComputeDecryptTextLengthError => Self::COMPUTE_DECRYPT_TEXT_LENGTH_ERROR,
            Self::ComputeDecryptTextCorpIdError => Self::COMPUTE_DECRYPT_TEXT_CORPID_ERROR,
        }
    }
}

impl fmt::Display for DingTalkEncryptException {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(
            formatter,
            "{} ({})",
            Messages::get0("error.identity_source.dingtalk.invalid_callback"),
            self.code()
        )
    }
}

impl std::error::Error for DingTalkEncryptException {}

pub struct DingTalkEventCryptoUtils {
    aes_key: Vec<u8>,
    token: String,
    corp_id: String,
}

impl DingTalkEventCryptoUtils {
    pub fn new(
        token: impl Into<String>,
        encoding_aes_key: &str,
        corp_id: impl Into<String>,
    ) -> Result<Self, DingTalkEncryptException> {
        if encoding_aes_key.len() != AES_ENCODE_KEY_LENGTH {
            return Err(DingTalkEncryptException::AesKeyIllegal);
        }
        let decoded = STANDARD
            .decode(format!("{encoding_aes_key}="))
            .map_err(|_| DingTalkEncryptException::AesKeyIllegal)?;
        if decoded.len() != 32 {
            return Err(DingTalkEncryptException::AesKeyIllegal);
        }
        Ok(Self {
            aes_key: decoded,
            token: token.into(),
            corp_id: corp_id.into(),
        })
    }

    pub fn get_encrypted_map(
        &self,
        plaintext: &str,
    ) -> Result<HashMap<String, String>, DingTalkEncryptException> {
        self.get_encrypted_map_with(
            plaintext,
            Utc::now().timestamp_millis(),
            &random_string(RANDOM_LENGTH),
        )
    }

    pub fn get_encrypted_map_with(
        &self,
        plaintext: &str,
        time_stamp: i64,
        nonce: &str,
    ) -> Result<HashMap<String, String>, DingTalkEncryptException> {
        let encrypt = self.encrypt(&random_string(RANDOM_LENGTH), plaintext)?;
        let signature = self.get_signature(&self.token, &time_stamp.to_string(), nonce, &encrypt);
        let mut result = HashMap::with_capacity(4);
        result.insert("msg_signature".to_string(), signature);
        result.insert("encrypt".to_string(), encrypt);
        result.insert("timeStamp".to_string(), time_stamp.to_string());
        result.insert("nonce".to_string(), nonce.to_string());
        Ok(result)
    }

    pub fn get_decrypt_msg(
        &self,
        msg_signature: &str,
        time_stamp: &str,
        nonce: &str,
        encrypt_msg: &str,
    ) -> Result<String, DingTalkEncryptException> {
        let signature = self.get_signature(&self.token, time_stamp, nonce, encrypt_msg);
        if !crypto_facade::constant_time_equals(signature.as_bytes(), msg_signature.as_bytes()) {
            return Err(DingTalkEncryptException::ComputeSignatureError);
        }
        self.decrypt(encrypt_msg)
    }

    pub fn get_signature(
        &self,
        token: &str,
        timestamp: &str,
        nonce: &str,
        encrypt: &str,
    ) -> String {
        let mut values = [token, timestamp, nonce, encrypt];
        values.sort_unstable();
        crypto_facade::sha1_hex(values.concat().as_bytes())
    }

    // Vendor protocol exception (audited as crypto-8): DingTalk's callback encryption
    // specification defines AES-256-CBC with the IV taken from the first 16 bytes of the decoded
    // AES key, a 32-byte PKCS#7-style padding block, and a SHA-1 message signature. These
    // constraints cannot be changed without breaking interoperability; they are isolated in this
    // module and the AES/HMAC/SHA primitives are routed through the shared crypto facade.
    fn encrypt(&self, random: &str, plaintext: &str) -> Result<String, DingTalkEncryptException> {
        let plaintext_bytes = plaintext.as_bytes();
        let length_bytes = i32::try_from(plaintext_bytes.len())
            .map_err(|_| DingTalkEncryptException::ComputeEncryptTextError)?
            .to_be_bytes();
        let corp_id_bytes = self.corp_id.as_bytes();
        let mut stream = Vec::with_capacity(
            random.len() + 4 + plaintext_bytes.len() + corp_id_bytes.len() + BLOCK_SIZE,
        );
        stream.extend_from_slice(random.as_bytes());
        stream.extend_from_slice(&length_bytes);
        stream.extend_from_slice(plaintext_bytes);
        stream.extend_from_slice(corp_id_bytes);
        stream.extend_from_slice(&get_padding_bytes(stream.len()));
        let encrypted = crypto_facade::aes_cbc_encrypt(&self.aes_key, &self.aes_key[..16], &stream)
            .map_err(|_| DingTalkEncryptException::ComputeEncryptTextError)?;
        Ok(STANDARD.encode(encrypted))
    }

    fn decrypt(&self, text: &str) -> Result<String, DingTalkEncryptException> {
        let encrypted = STANDARD
            .decode(text)
            .or_else(|_| STANDARD_NO_PAD.decode(text))
            .map_err(|_| DingTalkEncryptException::ComputeDecryptTextError)?;
        let decrypted =
            crypto_facade::aes_cbc_decrypt(&self.aes_key, &self.aes_key[..16], &encrypted)
                .map_err(|_| DingTalkEncryptException::ComputeDecryptTextError)?;
        let bytes = remove_padding_bytes(&decrypted)
            .ok_or(DingTalkEncryptException::ComputeDecryptTextLengthError)?;
        if bytes.len() < 20 {
            return Err(DingTalkEncryptException::ComputeDecryptTextLengthError);
        }
        let plaintext_length = bytes_to_int(&bytes[16..20]);
        let plaintext_length = usize::try_from(plaintext_length)
            .map_err(|_| DingTalkEncryptException::ComputeDecryptTextLengthError)?;
        let plaintext_end = 20_usize
            .checked_add(plaintext_length)
            .ok_or(DingTalkEncryptException::ComputeDecryptTextLengthError)?;
        if plaintext_end > bytes.len() {
            return Err(DingTalkEncryptException::ComputeDecryptTextLengthError);
        }
        let plaintext = String::from_utf8_lossy(&bytes[20..plaintext_end]).into_owned();
        let from_corp_id = String::from_utf8_lossy(&bytes[plaintext_end..]);
        if from_corp_id != self.corp_id {
            return Err(DingTalkEncryptException::ComputeDecryptTextCorpIdError);
        }
        Ok(plaintext)
    }
}

fn random_string(count: usize) -> String {
    rand::rng()
        .sample_iter(Alphanumeric)
        .take(count)
        .map(char::from)
        .collect()
}

fn get_padding_bytes(count: usize) -> Vec<u8> {
    let mut amount_to_pad = BLOCK_SIZE - count % BLOCK_SIZE;
    if amount_to_pad == 0 {
        amount_to_pad = BLOCK_SIZE;
    }
    vec![amount_to_pad as u8; amount_to_pad]
}

/// Strips the DingTalk 32-byte PKCS#7-style padding, validating that every padding byte matches
/// the pad length instead of accepting arbitrary trailing bytes.
fn remove_padding_bytes(decrypted: &[u8]) -> Option<&[u8]> {
    let last = *decrypted.last()?;
    let pad = usize::from(last);
    if !(1..=BLOCK_SIZE).contains(&pad) || pad > decrypted.len() {
        return None;
    }
    let padding = &decrypted[decrypted.len() - pad..];
    if !padding.iter().all(|byte| usize::from(*byte) == pad) {
        return None;
    }
    Some(&decrypted[..decrypted.len() - pad])
}

fn bytes_to_int(bytes: &[u8]) -> i32 {
    let mut count = 0_i32;
    for value in bytes {
        count = count.rotate_left(8) | i32::from(*value);
    }
    count
}

#[cfg(test)]
mod tests {
    use super::*;

    fn encoding_aes_key(offset: u8) -> String {
        let key: Vec<u8> = (0..32_u8).map(|value| value.wrapping_add(offset)).collect();
        STANDARD_NO_PAD.encode(key)
    }

    fn crypto(offset: u8) -> DingTalkEventCryptoUtils {
        DingTalkEventCryptoUtils::new("token", &encoding_aes_key(offset), "corp-id").unwrap()
    }

    #[test]
    fn encrypts_and_decrypts_event() {
        let utils = crypto(0);
        let timestamp = 1_700_000_000_000_i64;
        let nonce = "nonce";
        let encrypted = utils
            .get_encrypted_map_with("success", timestamp, nonce)
            .unwrap();
        assert_eq!(encrypted.len(), 4);
        assert_eq!(encrypted["timeStamp"], timestamp.to_string());
        assert_eq!(encrypted["nonce"], nonce);
        let decrypted = utils
            .get_decrypt_msg(
                &encrypted["msg_signature"],
                &encrypted["timeStamp"],
                &encrypted["nonce"],
                &encrypted["encrypt"],
            )
            .unwrap();
        assert_eq!(decrypted, "success");
    }

    #[test]
    fn generates_encrypted_map_with_current_timestamp() {
        let utils = crypto(1);
        let encrypted = utils.get_encrypted_map("hello").unwrap();
        assert!(encrypted.contains_key("msg_signature"));
        assert!(encrypted.contains_key("encrypt"));
        assert_eq!(encrypted["nonce"].len(), 16);
        let decrypted = utils
            .get_decrypt_msg(
                &encrypted["msg_signature"],
                &encrypted["timeStamp"],
                &encrypted["nonce"],
                &encrypted["encrypt"],
            )
            .unwrap();
        assert_eq!(decrypted, "hello");
    }

    #[test]
    fn rejects_signature_mismatch() {
        let utils = crypto(2);
        let encrypted = utils.get_encrypted_map_with("success", 1, "nonce").unwrap();
        let error = utils
            .get_decrypt_msg("bad-signature", "1", "nonce", &encrypted["encrypt"])
            .unwrap_err();
        assert_eq!(error, DingTalkEncryptException::ComputeSignatureError);
        assert_eq!(error.code(), 900006);
    }

    #[test]
    fn rejects_wrong_corp_id() {
        let sender =
            DingTalkEventCryptoUtils::new("token", &encoding_aes_key(3), "other-corp").unwrap();
        let receiver = crypto(3);
        let encrypted = sender
            .get_encrypted_map_with("success", 1, "nonce")
            .unwrap();
        let error = receiver
            .get_decrypt_msg(
                &encrypted["msg_signature"],
                "1",
                "nonce",
                &encrypted["encrypt"],
            )
            .unwrap_err();
        assert_eq!(
            error,
            DingTalkEncryptException::ComputeDecryptTextCorpIdError
        );
        assert_eq!(error.code(), 900010);
    }

    #[test]
    fn rejects_invalid_aes_key() {
        let short = DingTalkEventCryptoUtils::new("token", "short", "corp");
        assert_eq!(short.err(), Some(DingTalkEncryptException::AesKeyIllegal));
        let invalid = "!".repeat(43);
        let bad = DingTalkEventCryptoUtils::new("token", &invalid, "corp");
        assert_eq!(bad.err(), Some(DingTalkEncryptException::AesKeyIllegal));
    }

    #[test]
    fn rejects_corrupted_ciphertext() {
        let utils = crypto(4);
        let error = utils
            .get_decrypt_msg("x", "1", "nonce", "not-base64")
            .unwrap_err();
        assert_eq!(error, DingTalkEncryptException::ComputeSignatureError);
        let signature = utils.get_signature("token", "1", "nonce", "not-base64");
        let error = utils
            .get_decrypt_msg(&signature, "1", "nonce", "not-base64")
            .unwrap_err();
        assert_eq!(error, DingTalkEncryptException::ComputeDecryptTextError);
    }

    #[test]
    fn signature_sorts_all_four_values() {
        let utils = crypto(5);
        assert_eq!(
            utils.get_signature("token", "timestamp", "nonce", "encrypt"),
            crypto_facade::sha1_hex("encryptnoncetimestamptoken".as_bytes())
        );
    }

    #[test]
    fn padding_uses_a_thirty_two_byte_block_multiple() {
        assert_eq!(get_padding_bytes(0).len(), 32);
        assert_eq!(get_padding_bytes(1).len(), 31);
        assert_eq!(get_padding_bytes(31).len(), 1);
        assert_eq!(get_padding_bytes(32).len(), 32);
        let mut data = b"value".to_vec();
        let padding = get_padding_bytes(data.len());
        data.extend_from_slice(&padding);
        assert_eq!(remove_padding_bytes(&data).unwrap(), b"value");
        assert!(remove_padding_bytes(&[]).is_none());
        assert!(remove_padding_bytes(&[1, 2, 99]).is_none());
        // Inconsistent padding bytes and zero padding are rejected.
        assert!(remove_padding_bytes(&[9, 9, 9, 3]).is_none());
        assert!(remove_padding_bytes(&[0]).is_none());
    }

    #[test]
    fn converts_lengths_to_network_byte_order() {
        assert_eq!(bytes_to_int(&0x0102_0304_i32.to_be_bytes()), 0x0102_0304);
        assert_eq!(bytes_to_int(&[0, 0, 0, 5]), 5);
    }

    #[test]
    fn random_string_uses_alphanumeric_characters() {
        let value = random_string(16);
        assert_eq!(value.len(), 16);
        assert!(value.chars().all(|c| c.is_ascii_alphanumeric()));
    }
}
