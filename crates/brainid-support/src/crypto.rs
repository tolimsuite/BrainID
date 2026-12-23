use aes::{Aes256, cipher::generic_array::GenericArray};
use aes_gcm::aead::{Aead, KeyInit};
use aes_gcm::{Aes256Gcm, Nonce};
use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use cbc::cipher::block_padding::NoPadding;
use cbc::cipher::{BlockDecryptMut, BlockEncryptMut, KeyIvInit};
use chrono::{DateTime, Datelike, Utc};
use hmac::{Hmac, Mac};
use md5::Md5;
use pkcs8::{DecodePrivateKey, DecodePublicKey, EncodePrivateKey, EncodePublicKey};
use rand::RngCore;
use rsa::pkcs1v15::{Pkcs1v15Encrypt, SigningKey};
use rsa::signature::{SignatureEncoding, Signer};
use rsa::{RsaPrivateKey, RsaPublicKey};
use sha1::Sha1;
use sha2::{Digest, Sha256, Sha384, Sha512};
use subtle::ConstantTimeEq;
use x509_parser::certificate::X509Certificate;
use x509_parser::parse_x509_certificate;

use crate::i18n::Messages;

const GCM_IV_BYTES: usize = 12;
const CBC_IV_BYTES: usize = 16;
const SHA256_WITH_RSA_OID: [u8; 9] = [0x2A, 0x86, 0x48, 0x86, 0xF7, 0x0D, 0x01, 0x01, 0x0B];

type Aes256CbcEnc = cbc::Encryptor<Aes256>;
type Aes256CbcDec = cbc::Decryptor<Aes256>;

#[derive(Debug, thiserror::Error)]
pub enum CryptoError {
    #[error("{}", Messages::get0("error.support.crypto.ciphertext_too_short"))]
    CiphertextTooShort,
    #[error("{0}")]
    Base64(String),
    #[error("{0}")]
    Key(String),
    #[error("unexpected key length: {0}")]
    KeyLength(usize),
    #[error("{0}")]
    Encryption(String),
    #[error("{0}")]
    Decryption(String),
    #[error("{0}")]
    Signing(String),
    #[error("{0}")]
    Certificate(String),
    #[error("{0}")]
    Utf8(String),
}

struct ThreadRng;

impl rsa::rand_core::RngCore for ThreadRng {
    fn next_u32(&mut self) -> u32 {
        rand::random()
    }

    fn next_u64(&mut self) -> u64 {
        rand::random()
    }

    fn fill_bytes(&mut self, dest: &mut [u8]) {
        rand::RngCore::fill_bytes(&mut rand::rng(), dest);
    }

    fn try_fill_bytes(&mut self, dest: &mut [u8]) -> Result<(), rsa::rand_core::Error> {
        self.fill_bytes(dest);
        Ok(())
    }
}

impl rsa::rand_core::CryptoRng for ThreadRng {}

pub fn sha256(value: &[u8]) -> [u8; 32] {
    Sha256::digest(value).into()
}

pub fn sha256_hex<S: AsRef<[u8]>>(value: S) -> String {
    encode_hex(&sha256(value.as_ref()))
}

pub fn md5(value: &[u8]) -> [u8; 16] {
    Md5::digest(value).into()
}

pub fn md5_hex(value: &[u8]) -> String {
    encode_hex(&md5(value))
}

pub fn hmac_sha256(key: &[u8], value: &[u8]) -> Result<Vec<u8>, CryptoError> {
    let mut mac = <Hmac<Sha256> as Mac>::new_from_slice(key)
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    mac.update(value);
    Ok(mac.finalize().into_bytes().to_vec())
}

pub fn hmac_sha384(key: &[u8], value: &[u8]) -> Result<Vec<u8>, CryptoError> {
    let mut mac = <Hmac<Sha384> as Mac>::new_from_slice(key)
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    mac.update(value);
    Ok(mac.finalize().into_bytes().to_vec())
}

pub fn hmac_sha512(key: &[u8], value: &[u8]) -> Result<Vec<u8>, CryptoError> {
    let mut mac = <Hmac<Sha512> as Mac>::new_from_slice(key)
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    mac.update(value);
    Ok(mac.finalize().into_bytes().to_vec())
}

pub fn constant_time_equals(left: &[u8], right: &[u8]) -> bool {
    if left.len() != right.len() {
        return false;
    }
    bool::from(left.ct_eq(right))
}

pub fn encode_hex(value: &[u8]) -> String {
    hex::encode(value)
}

pub fn random_int() -> i32 {
    rand::random()
}

pub fn random_bytes(length: usize) -> Vec<u8> {
    let mut bytes = vec![0u8; length];
    rand::rng().fill_bytes(&mut bytes);
    bytes
}

pub fn generate_aes_key() -> String {
    STANDARD.encode(random_bytes(32))
}

fn aes256_key(
    base64_key: &str,
) -> Result<GenericArray<u8, aes_gcm::aead::consts::U32>, CryptoError> {
    let decoded = STANDARD
        .decode(base64_key)
        .map_err(|error| CryptoError::Base64(error.to_string()))?;
    if decoded.len() != 32 {
        return Err(CryptoError::KeyLength(decoded.len()));
    }
    Ok(*GenericArray::from_slice(&decoded))
}

pub fn aes_gcm_encrypt(plaintext: &str, base64_key: &str) -> Result<String, CryptoError> {
    let key = aes256_key(base64_key)?;
    let cipher = Aes256Gcm::new(&key);
    let iv = random_bytes(GCM_IV_BYTES);
    let ciphertext = cipher
        .encrypt(Nonce::from_slice(&iv), plaintext.as_bytes())
        .map_err(|error| CryptoError::Encryption(error.to_string()))?;
    let mut payload = Vec::with_capacity(iv.len() + ciphertext.len());
    payload.extend_from_slice(&iv);
    payload.extend_from_slice(&ciphertext);
    Ok(STANDARD.encode(payload))
}

pub fn aes_gcm_decrypt(payload: &str, base64_key: &str) -> Result<String, CryptoError> {
    let decoded = STANDARD
        .decode(payload)
        .map_err(|error| CryptoError::Base64(error.to_string()))?;
    if decoded.len() <= GCM_IV_BYTES {
        return Err(CryptoError::CiphertextTooShort);
    }
    let key = aes256_key(base64_key)?;
    let cipher = Aes256Gcm::new(&key);
    let (iv, ciphertext) = decoded.split_at(GCM_IV_BYTES);
    let plaintext = cipher
        .decrypt(Nonce::from_slice(iv), ciphertext)
        .map_err(|error| CryptoError::Decryption(error.to_string()))?;
    Ok(String::from_utf8_lossy(&plaintext).into_owned())
}

pub fn aes_cbc_encrypt(key: &[u8], iv: &[u8], data: &[u8]) -> Result<Vec<u8>, CryptoError> {
    let cipher = Aes256CbcEnc::new_from_slices(key, iv)
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    let mut buffer = vec![0u8; data.len()];
    buffer.copy_from_slice(data);
    let encrypted = cipher
        .encrypt_padded_mut::<NoPadding>(&mut buffer, data.len())
        .map_err(|error| CryptoError::Encryption(error.to_string()))?;
    Ok(encrypted.to_vec())
}

pub fn aes_cbc_decrypt(key: &[u8], iv: &[u8], data: &[u8]) -> Result<Vec<u8>, CryptoError> {
    let cipher = Aes256CbcDec::new_from_slices(key, iv)
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    let mut buffer = vec![0u8; data.len()];
    buffer.copy_from_slice(data);
    let decrypted = cipher
        .decrypt_padded_mut::<NoPadding>(&mut buffer)
        .map_err(|error| CryptoError::Decryption(error.to_string()))?;
    Ok(decrypted.to_vec())
}

pub fn sha1(value: &[u8]) -> [u8; 20] {
    Sha1::digest(value).into()
}

pub fn sha1_hex(value: &[u8]) -> String {
    encode_hex(&sha1(value))
}

pub fn aes_cbc_decrypt_payload(payload: &str, secret: &str) -> Result<String, CryptoError> {
    let decoded = STANDARD
        .decode(payload)
        .map_err(|error| CryptoError::Base64(error.to_string()))?;
    if decoded.len() < CBC_IV_BYTES {
        return Err(CryptoError::CiphertextTooShort);
    }
    let (iv, ciphertext) = decoded.split_at(CBC_IV_BYTES);
    let key = sha256(secret.as_bytes());
    let mut plaintext = aes_cbc_decrypt(&key, iv, ciphertext)?;
    let mut end = plaintext.len();
    while end > 0 && plaintext[end - 1] <= 0x10 {
        end -= 1;
    }
    plaintext.truncate(end);
    Ok(String::from_utf8_lossy(&plaintext).into_owned())
}

pub fn generate_rsa_key_pair(
    key_size: usize,
) -> Result<(RsaPrivateKey, RsaPublicKey), CryptoError> {
    let private_key = RsaPrivateKey::new(&mut ThreadRng, key_size)
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    let public_key = private_key.to_public_key();
    Ok((private_key, public_key))
}

pub fn load_rsa_public_key(base64_key: &str) -> Result<RsaPublicKey, CryptoError> {
    let der = decode_base64(base64_key)?;
    RsaPublicKey::from_public_key_der(&der).map_err(|error| CryptoError::Key(error.to_string()))
}

pub fn load_rsa_private_key(base64_key: &str) -> Result<RsaPrivateKey, CryptoError> {
    let der = decode_base64(base64_key)?;
    RsaPrivateKey::from_pkcs8_der(&der).map_err(|error| CryptoError::Key(error.to_string()))
}

pub fn rsa_encrypt(public_key: &RsaPublicKey, data: &[u8]) -> Result<String, CryptoError> {
    let encrypted = public_key
        .encrypt(&mut ThreadRng, Pkcs1v15Encrypt, data)
        .map_err(|error| CryptoError::Encryption(error.to_string()))?;
    Ok(STANDARD.encode(encrypted))
}

pub fn rsa_decrypt(private_key: &RsaPrivateKey, data: &[u8]) -> Result<Vec<u8>, CryptoError> {
    private_key
        .decrypt_blinded(&mut ThreadRng, Pkcs1v15Encrypt, data)
        .map_err(|error| CryptoError::Decryption(error.to_string()))
}

pub fn base64(data: &[u8]) -> String {
    STANDARD.encode(data)
}

pub fn decode_base64(data: &str) -> Result<Vec<u8>, CryptoError> {
    let filtered: String = data
        .chars()
        .filter(|character| {
            character.is_ascii_alphanumeric()
                || *character == '+'
                || *character == '/'
                || *character == '='
        })
        .collect();
    STANDARD
        .decode(filtered)
        .map_err(|error| CryptoError::Base64(error.to_string()))
}

pub fn pem_encode(kind: &str, data: &[u8]) -> String {
    let encoded = STANDARD.encode(data);
    let lines: Vec<&str> = encoded
        .as_bytes()
        .chunks(64)
        .map(|chunk| std::str::from_utf8(chunk).unwrap_or_default())
        .collect();
    format!(
        "-----BEGIN {kind}-----\n{}\n-----END {kind}-----",
        lines.join("\n")
    )
}

pub fn parse_x509(der: &[u8]) -> Result<X509Certificate<'_>, CryptoError> {
    let (_, certificate) =
        parse_x509_certificate(der).map_err(|error| CryptoError::Certificate(error.to_string()))?;
    Ok(certificate)
}

pub fn parse_x509_pem(pem: &str) -> Result<Vec<u8>, CryptoError> {
    let body = strip_pem_armor(pem);
    decode_base64(&body)
}

pub fn strip_pem_armor(pem: &str) -> String {
    let mut output = String::with_capacity(pem.len());
    let mut rest = pem;
    loop {
        let begin = rest.find("-----BEGIN ");
        let end = rest.find("-----END ");
        let position = match (begin, end) {
            (Some(begin), Some(end)) => Some(begin.min(end)),
            (Some(begin), None) => Some(begin),
            (None, Some(end)) => Some(end),
            (None, None) => None,
        };
        let Some(position) = position else {
            break;
        };
        output.push_str(&rest[..position]);
        let marker = &rest[position..];
        let Some(close) = marker[5..].find("-----").map(|offset| offset + 5) else {
            output.push_str(marker);
            rest = "";
            break;
        };
        rest = &marker[close + 5..];
    }
    output.push_str(rest);
    output
}

pub struct CertificateInput<'a> {
    pub subject_der: &'a [u8],
    pub issuer_der: &'a [u8],
    pub serial: &'a [u8],
    pub not_before: DateTime<Utc>,
    pub not_after: DateTime<Utc>,
    pub public_key_der: &'a [u8],
}

pub fn generate_self_signed_certificate(
    input: &CertificateInput<'_>,
    private_key: &RsaPrivateKey,
) -> Result<Vec<u8>, CryptoError> {
    let algorithm = der_sequence(&[&der_oid(&SHA256_WITH_RSA_OID), &[0x05, 0x00]]);
    let version = der_explicit(0, &der_integer(&[2]));
    let serial = der_integer(input.serial);
    let validity = der_sequence(&[&der_time(input.not_before), &der_time(input.not_after)]);
    let tbs = der_sequence(&[
        &version,
        &serial,
        &algorithm,
        input.issuer_der,
        &validity,
        input.subject_der,
        input.public_key_der,
    ]);
    let signing_key = SigningKey::<Sha256>::new(private_key.clone());
    let signature = signing_key.sign(&tbs).to_bytes();
    let tbs_signed = der_sequence(&[&tbs, &algorithm, &der_bit_string(&signature)]);
    Ok(tbs_signed)
}

pub fn public_key_der(public_key: &RsaPublicKey) -> Result<Vec<u8>, CryptoError> {
    public_key
        .to_public_key_der()
        .map(|document| document.as_bytes().to_vec())
        .map_err(|error| CryptoError::Key(error.to_string()))
}

pub fn private_key_der(private_key: &RsaPrivateKey) -> Result<Vec<u8>, CryptoError> {
    private_key
        .to_pkcs8_der()
        .map(|document| document.as_bytes().to_vec())
        .map_err(|error| CryptoError::Key(error.to_string()))
}

pub(crate) fn der_tlv(tag: u8, value: &[u8]) -> Vec<u8> {
    let mut encoded = Vec::with_capacity(value.len() + 6);
    encoded.push(tag);
    der_push_length(&mut encoded, value.len());
    encoded.extend_from_slice(value);
    encoded
}

fn der_push_length(out: &mut Vec<u8>, length: usize) {
    if length < 0x80 {
        out.push(length as u8);
        return;
    }
    let bytes = length.to_be_bytes();
    let first = bytes
        .iter()
        .position(|byte| *byte != 0)
        .unwrap_or(bytes.len() - 1);
    let significant = &bytes[first..];
    out.push(0x80 | significant.len() as u8);
    out.extend_from_slice(significant);
}

pub(crate) fn der_sequence(parts: &[&[u8]]) -> Vec<u8> {
    let mut value = Vec::new();
    for part in parts {
        value.extend_from_slice(part);
    }
    der_tlv(0x30, &value)
}

fn der_explicit(tag: u8, value: &[u8]) -> Vec<u8> {
    der_tlv(0xA0 | tag, value)
}

fn der_integer(value: &[u8]) -> Vec<u8> {
    let mut start = 0;
    while start + 1 < value.len() && value[start] == 0 {
        start += 1;
    }
    let magnitude = if value.is_empty() {
        &[0u8][..]
    } else {
        &value[start..]
    };
    let mut encoded = Vec::with_capacity(magnitude.len() + 1);
    if magnitude[0] & 0x80 != 0 {
        encoded.push(0);
    }
    encoded.extend_from_slice(magnitude);
    der_tlv(0x02, &encoded)
}

pub(crate) fn der_oid(value: &[u8]) -> Vec<u8> {
    der_tlv(0x06, value)
}

fn der_bit_string(value: &[u8]) -> Vec<u8> {
    let mut content = Vec::with_capacity(value.len() + 1);
    content.push(0);
    content.extend_from_slice(value);
    der_tlv(0x03, &content)
}

fn der_time(value: DateTime<Utc>) -> Vec<u8> {
    let year = value.year();
    if (1950..=2049).contains(&year) {
        let formatted = value.format("%y%m%d%H%M%SZ").to_string();
        der_tlv(0x17, formatted.as_bytes())
    } else {
        let formatted = value.format("%Y%m%d%H%M%SZ").to_string();
        der_tlv(0x18, formatted.as_bytes())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn hashes_with_sha256() {
        assert_eq!(
            sha256_hex("abc"),
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        );
        assert_eq!(
            sha256_hex(b"abc".as_slice()),
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        );
    }

    #[test]
    fn encrypts_and_decrypts_aes_gcm() {
        let key = generate_aes_key();
        let payload = aes_gcm_encrypt("hello", &key).unwrap();
        assert_ne!(payload, "hello");
        assert_eq!(aes_gcm_decrypt(&payload, &key).unwrap(), "hello");
    }

    #[test]
    fn rejects_wrong_aes_key() {
        let payload = aes_gcm_encrypt("hello", &generate_aes_key()).unwrap();
        let other_key = generate_aes_key();
        assert!(matches!(
            aes_gcm_decrypt(&payload, &other_key),
            Err(CryptoError::Decryption(_))
        ));
    }

    #[test]
    fn reports_short_ciphertext() {
        assert!(matches!(
            aes_gcm_decrypt(&base64(&[0u8; 8]), &generate_aes_key()),
            Err(CryptoError::CiphertextTooShort)
        ));
    }

    #[test]
    fn decrypts_aes_cbc_no_padding() {
        let secret = "feishu-secret";
        let iv = random_bytes(16);
        let key = sha256(secret.as_bytes());
        let plaintext = b"hello";
        let padding = 16 - plaintext.len() % 16;
        let mut padded = plaintext.to_vec();
        padded.resize(plaintext.len() + padding, padding as u8);
        let cipher = Aes256CbcEnc::new_from_slices(&key, &iv).unwrap();
        let encrypted = cipher.encrypt_padded_vec_mut::<NoPadding>(&padded);
        let mut payload = iv.clone();
        payload.extend_from_slice(&encrypted);
        assert_eq!(
            aes_cbc_decrypt_payload(&base64(&payload), secret).unwrap(),
            "hello"
        );
    }

    #[test]
    fn encrypts_and_decrypts_rsa() {
        let (private_key, public_key) = generate_rsa_key_pair(2048).unwrap();
        let encrypted = rsa_encrypt(&public_key, b"hello").unwrap();
        let decoded = STANDARD.decode(encrypted).unwrap();
        let decrypted = rsa_decrypt(&private_key, &decoded).unwrap();
        assert_eq!(String::from_utf8(decrypted).unwrap(), "hello");
    }

    #[test]
    fn loads_rsa_keys_from_pem_style_base64() {
        let (private_key, public_key) = generate_rsa_key_pair(2048).unwrap();
        let public_der = public_key_der(&public_key).unwrap();
        let private_der = private_key_der(&private_key).unwrap();
        let loaded_public = load_rsa_public_key(&encode_hex(&public_der)).err();
        assert!(loaded_public.is_some());
        let wrapped_public = pem_encode("PUBLIC KEY", &public_der);
        let loaded_public = load_rsa_public_key(&strip_pem_armor(&wrapped_public)).unwrap();
        assert_eq!(loaded_public, public_key);
        let wrapped_private = pem_encode("PRIVATE KEY", &private_der);
        let loaded_private = load_rsa_private_key(&strip_pem_armor(&wrapped_private)).unwrap();
        assert_eq!(loaded_private, private_key);
    }

    #[test]
    fn strips_single_line_pem_armor() {
        let (private_key, public_key) = generate_rsa_key_pair(2048).unwrap();
        let public_der = public_key_der(&public_key).unwrap();
        let single_line = format!(
            "-----BEGIN PUBLIC KEY-----{}-----END PUBLIC KEY-----",
            STANDARD.encode(&public_der)
        );
        assert_eq!(strip_pem_armor(&single_line), STANDARD.encode(&public_der));
        assert_eq!(
            load_rsa_public_key(&strip_pem_armor(&single_line)).unwrap(),
            public_key
        );

        let private_der = private_key_der(&private_key).unwrap();
        let wrapped = pem_encode("PRIVATE KEY", &private_der);
        assert_eq!(
            load_rsa_private_key(&strip_pem_armor(&wrapped)).unwrap(),
            private_key
        );
    }

    #[test]
    fn hmac_and_constant_time_comparison() {
        let digest = hmac_sha256(b"key", b"value").unwrap();
        assert_eq!(digest.len(), 32);
        assert!(constant_time_equals(&digest, &digest));
        assert!(!constant_time_equals(&digest, &digest[..31]));
    }
}
