use aes::Aes256;
use aes_gcm::aead::{Aead, KeyInit};
use aes_gcm::{Aes256Gcm, Nonce};
use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use cbc::cipher::block_padding::{NoPadding, Pkcs7};
use cbc::cipher::{BlockModeDecrypt, BlockModeEncrypt, KeyIvInit};
use chrono::{DateTime, Datelike, Utc};
use hmac::{Hmac, Mac};
use md5::Md5;
use p256::ecdsa::signature::hazmat::PrehashVerifier as _;
use pkcs8::{DecodePrivateKey, DecodePublicKey, EncodePrivateKey, EncodePublicKey};
use rand::Rng;
use rsa::pkcs1::{DecodeRsaPrivateKey, DecodeRsaPublicKey};
use rsa::pkcs1v15::{Pkcs1v15Encrypt, Signature as RsaSignature, SigningKey, VerifyingKey};
use rsa::signature::{SignatureEncoding, Signer, Verifier};
use rsa::traits::PublicKeyParts;
use rsa::{BigUint, Oaep};
pub use rsa::{RsaPrivateKey, RsaPublicKey};
use sha1::Sha1;
use sha2::{Digest, Sha256, Sha384, Sha512};
use subtle::ConstantTimeEq;
use x509_parser::certificate::X509Certificate;
use x509_parser::parse_x509_certificate;
use zeroize::Zeroizing;

use crate::config;
use crate::i18n::Messages;

const GCM_IV_BYTES: usize = 12;
const CBC_IV_BYTES: usize = 16;
const SHA256_WITH_RSA_OID: [u8; 9] = [0x2A, 0x86, 0x48, 0x86, 0xF7, 0x0D, 0x01, 0x01, 0x0B];

/// Version prefix for AES-256-GCM ciphertext written by the shared facade. The version identifies
/// the ciphertext format and the active master key generation; unprefixed base64 payloads are read
/// as the legacy format and upgraded to the versioned format on the next write or re-encryption.
pub const AES_GCM_VERSION_PREFIX: &str = "v1:";
/// Environment variable (or secret file) that supplies the external master AES key (base64 of 32
/// raw bytes). When present it takes precedence over the legacy `security.aes_secret` DB row.
pub const MASTER_KEY_ENV: &str = "BRAINID_SECURITY_AESMASTERKEY";
/// Legacy `brainid_setting` row name that held the master AES key before external key support.
pub const LEGACY_AES_SECRET_SETTING: &str = "security.aes_secret";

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
    #[error(
        "{}",
        Messages::get0("error.support.crypto.ciphertext_version_unsupported")
    )]
    UnsupportedVersion,
    #[error("{}", Messages::get0("error.support.crypto.master_key_invalid"))]
    MasterKeyInvalid,
    #[error("{}", Messages::get0("error.support.crypto.master_key_missing"))]
    MasterKeyMissing,
    #[error("{0}")]
    Signing(String),
    #[error("{0}")]
    Verification(String),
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
        rand::Rng::fill_bytes(&mut rand::rng(), dest);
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

pub fn sha384(value: &[u8]) -> [u8; 48] {
    Sha384::digest(value).into()
}

pub fn sha512(value: &[u8]) -> [u8; 64] {
    Sha512::digest(value).into()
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

fn version_prefix(payload: &str) -> Option<&str> {
    let (prefix, _) = payload.split_once(':')?;
    if prefix.len() > 1
        && prefix.starts_with('v')
        && prefix[1..].bytes().all(|byte| byte.is_ascii_digit())
    {
        Some(prefix)
    } else {
        None
    }
}

fn strip_gcm_version(payload: &str) -> Result<&str, CryptoError> {
    match version_prefix(payload) {
        Some(prefix) if prefix == AES_GCM_VERSION_PREFIX.trim_end_matches(':') => {
            Ok(&payload[prefix.len() + 1..])
        }
        Some(_) => Err(CryptoError::UnsupportedVersion),
        None => Ok(payload),
    }
}

fn aes256_key(base64_key: &str) -> Result<Zeroizing<[u8; 32]>, CryptoError> {
    let decoded = Zeroizing::new(
        STANDARD
            .decode(base64_key.trim())
            .map_err(|error| CryptoError::Base64(error.to_string()))?,
    );
    if decoded.len() != 32 {
        return Err(CryptoError::KeyLength(decoded.len()));
    }
    let mut key = Zeroizing::new([0u8; 32]);
    key.copy_from_slice(&decoded);
    Ok(key)
}

/// Validates a base64-encoded 256-bit master key without retaining it.
pub fn validate_master_key(base64_key: &str) -> Result<(), CryptoError> {
    aes256_key(base64_key)
        .map(|_| ())
        .map_err(|_| CryptoError::MasterKeyInvalid)
}

/// Reads the external master AES key from `BRAINID_SECURITY_AESMASTERKEY` (or its `_FILE`
/// variant). An unset/empty variable yields `Ok(None)`; a configured but malformed key yields an
/// error so callers never silently fall back to the legacy database row.
pub fn external_master_key() -> Result<Option<String>, CryptoError> {
    match config::lookup(MASTER_KEY_ENV) {
        Ok(Some(value)) if !value.trim().is_empty() => {
            let value = value.trim().to_string();
            validate_master_key(&value)?;
            Ok(Some(value))
        }
        Ok(_) => Ok(None),
        Err(_) => Err(CryptoError::MasterKeyInvalid),
    }
}

/// Resolves the effective AES key from already-loaded external and legacy database values.
/// The external key always wins when present; the legacy row is only consulted when it is absent.
pub fn resolve_aes_key_from(
    external: Option<&str>,
    db_key: Option<&str>,
) -> Result<String, CryptoError> {
    if let Some(external) = external.map(str::trim).filter(|value| !value.is_empty()) {
        validate_master_key(external)?;
        return Ok(external.to_string());
    }
    if let Some(db_key) = db_key.map(str::trim).filter(|value| !value.is_empty()) {
        aes256_key(db_key)?;
        return Ok(db_key.to_string());
    }
    Err(CryptoError::MasterKeyMissing)
}

/// Resolves the effective AES key with the external master key taking precedence over the legacy
/// `security.aes_secret` database value.
pub fn resolve_aes_key(db_key: Option<&str>) -> Result<String, CryptoError> {
    let external = external_master_key()?;
    resolve_aes_key_from(external.as_deref(), db_key)
}

/// Version prefix for the self-describing application client-secret envelope. The envelope packs
/// an Argon2id verification hash and an AES-256-GCM encrypted copy (needed for `client_secret_jwt`
/// HMAC assertions) into the single legacy `client_secret` column.
pub const CLIENT_SECRET_ENVELOPE_PREFIX: &str = "bcs1|";

pub fn encode_client_secret_envelope(hash: &str, encrypted_secret: &str) -> String {
    format!("{CLIENT_SECRET_ENVELOPE_PREFIX}{hash}|{encrypted_secret}")
}

pub fn parse_client_secret_envelope(stored: &str) -> Option<(&str, &str)> {
    let body = stored.strip_prefix(CLIENT_SECRET_ENVELOPE_PREFIX)?;
    let (hash, encrypted) = body.split_once('|')?;
    if hash.trim().is_empty() || encrypted.trim().is_empty() {
        return None;
    }
    Some((hash, encrypted))
}

pub fn is_client_secret_envelope(stored: &str) -> bool {
    stored.starts_with(CLIENT_SECRET_ENVELOPE_PREFIX)
}

/// Whether the payload uses the current versioned AES-GCM envelope.
pub fn is_versioned_aes_gcm(payload: &str) -> bool {
    version_prefix(payload) == Some(AES_GCM_VERSION_PREFIX.trim_end_matches(':'))
}

/// Whether the payload carries any recognized ciphertext version prefix (current or unknown).
pub fn has_aes_gcm_version_prefix(payload: &str) -> bool {
    version_prefix(payload).is_some()
}

/// Whether a stored ciphertext predates the versioned envelope and should be re-encrypted.
pub fn needs_aes_gcm_upgrade(payload: &str) -> bool {
    !payload.trim().is_empty() && !is_versioned_aes_gcm(payload)
}

pub fn aes_gcm_encrypt(plaintext: &str, base64_key: &str) -> Result<String, CryptoError> {
    let key = aes256_key(base64_key)?;
    let cipher = Aes256Gcm::new_from_slice(key.as_ref())
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    let iv = random_bytes(GCM_IV_BYTES);
    let ciphertext = cipher
        .encrypt(Nonce::from_slice(&iv), plaintext.as_bytes())
        .map_err(|error| CryptoError::Encryption(error.to_string()))?;
    let mut payload = Vec::with_capacity(iv.len() + ciphertext.len());
    payload.extend_from_slice(&iv);
    payload.extend_from_slice(&ciphertext);
    let encoded = STANDARD.encode(payload);
    Ok(format!("{AES_GCM_VERSION_PREFIX}{encoded}"))
}

pub fn aes_gcm_decrypt(payload: &str, base64_key: &str) -> Result<String, CryptoError> {
    let encoded = strip_gcm_version(payload)?;
    let decoded = Zeroizing::new(
        STANDARD
            .decode(encoded)
            .map_err(|error| CryptoError::Base64(error.to_string()))?,
    );
    if decoded.len() <= GCM_IV_BYTES {
        return Err(CryptoError::CiphertextTooShort);
    }
    let key = aes256_key(base64_key)?;
    let cipher = Aes256Gcm::new_from_slice(key.as_ref())
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    let (iv, ciphertext) = decoded.split_at(GCM_IV_BYTES);
    let plaintext = Zeroizing::new(
        cipher
            .decrypt(Nonce::from_slice(iv), ciphertext)
            .map_err(|error| CryptoError::Decryption(error.to_string()))?,
    );
    Ok(String::from_utf8_lossy(&plaintext).into_owned())
}

/// Encrypts using the effective master key (external key first, legacy database key fallback).
pub fn encrypt_at_rest(plaintext: &str, db_key: Option<&str>) -> Result<String, CryptoError> {
    let key = Zeroizing::new(resolve_aes_key(db_key)?);
    aes_gcm_encrypt(plaintext, &key)
}

/// Decrypts a versioned or legacy payload using the effective master key.
pub fn decrypt_at_rest(payload: &str, db_key: Option<&str>) -> Result<String, CryptoError> {
    let key = Zeroizing::new(resolve_aes_key(db_key)?);
    aes_gcm_decrypt(payload, &key)
}

/// Decrypts a single stored secret value. Versioned payloads are fail-closed: they require the
/// effective master key and must authenticate successfully. Unprefixed payloads are tried as
/// legacy ciphertext when a key is available, and otherwise tolerated as legacy plaintext.
pub fn decrypt_stored_secret(value: &str, db_key: Option<&str>) -> Result<String, CryptoError> {
    if value.trim().is_empty() {
        return Ok(String::new());
    }
    if has_aes_gcm_version_prefix(value) {
        let key = Zeroizing::new(resolve_aes_key(db_key)?);
        return aes_gcm_decrypt(value, &key);
    }
    match resolve_aes_key(db_key) {
        Ok(key) => {
            let key = Zeroizing::new(key);
            match aes_gcm_decrypt(value, &key) {
                Ok(plain) => Ok(plain),
                Err(CryptoError::UnsupportedVersion) => Err(CryptoError::UnsupportedVersion),
                Err(_) => Ok(value.to_string()),
            }
        }
        Err(_) => Ok(value.to_string()),
    }
}

/// Re-encrypts a legacy unprefixed AES-GCM payload into the versioned format. Returns `Ok(None)`
/// when the payload is already versioned or blank.
pub fn reencrypt_at_rest(
    payload: &str,
    db_key: Option<&str>,
) -> Result<Option<String>, CryptoError> {
    if !needs_aes_gcm_upgrade(payload) {
        return Ok(None);
    }
    let key = Zeroizing::new(resolve_aes_key(db_key)?);
    let plaintext = Zeroizing::new(aes_gcm_decrypt(payload, &key)?);
    aes_gcm_encrypt(&plaintext, &key).map(Some)
}

/// Encrypts a certificate private key PEM for storage. Already-versioned values are returned
/// unchanged so repeated saves never double-encrypt.
pub fn encrypt_private_key_at_rest(pem: &str, db_key: Option<&str>) -> Result<String, CryptoError> {
    if is_versioned_aes_gcm(pem) {
        return Ok(pem.to_string());
    }
    encrypt_at_rest(pem, db_key)
}

/// Decrypts a certificate private key PEM stored with the versioned envelope, falling back to the
/// legacy plaintext PEM format (any non-version payload) for existing deployments.
pub fn decrypt_private_key_at_rest(
    stored: &str,
    db_key: Option<&str>,
) -> Result<String, CryptoError> {
    if stored.trim().is_empty() {
        return Ok(String::new());
    }
    if version_prefix(stored).is_some() {
        let key = Zeroizing::new(resolve_aes_key(db_key)?);
        return aes_gcm_decrypt(stored, &key);
    }
    Ok(stored.to_string())
}

/// Legacy plaintext certificate private keys should be re-encrypted by the loader when possible.
pub fn private_key_needs_upgrade(stored: &str) -> bool {
    !stored.trim().is_empty() && version_prefix(stored).is_none()
}

pub fn aes_cbc_encrypt(key: &[u8], iv: &[u8], data: &[u8]) -> Result<Vec<u8>, CryptoError> {
    let cipher = Aes256CbcEnc::new_from_slices(key, iv)
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    let mut buffer = vec![0u8; data.len()];
    buffer.copy_from_slice(data);
    let encrypted = cipher
        .encrypt_padded::<NoPadding>(&mut buffer, data.len())
        .map_err(|error| CryptoError::Encryption(error.to_string()))?;
    Ok(encrypted.to_vec())
}

pub fn aes_cbc_decrypt(key: &[u8], iv: &[u8], data: &[u8]) -> Result<Vec<u8>, CryptoError> {
    let cipher = Aes256CbcDec::new_from_slices(key, iv)
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    let mut buffer = vec![0u8; data.len()];
    buffer.copy_from_slice(data);
    let decrypted = cipher
        .decrypt_padded::<NoPadding>(&mut buffer)
        .map_err(|error| CryptoError::Decryption(error.to_string()))?;
    Ok(decrypted.to_vec())
}

pub fn aes256_cbc_pkcs7_encrypt(
    key: &[u8],
    iv: &[u8],
    data: &[u8],
) -> Result<Vec<u8>, CryptoError> {
    let cipher = Aes256CbcEnc::new_from_slices(key, iv)
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    Ok(cipher.encrypt_padded_vec::<Pkcs7>(data))
}

pub fn aes256_cbc_pkcs7_decrypt(
    key: &[u8],
    iv: &[u8],
    data: &[u8],
) -> Result<Vec<u8>, CryptoError> {
    let cipher = Aes256CbcDec::new_from_slices(key, iv)
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    cipher
        .decrypt_padded_vec::<Pkcs7>(data)
        .map_err(|error| CryptoError::Decryption(error.to_string()))
}

pub fn hmac_sha1(key: &[u8], value: &[u8]) -> Result<Vec<u8>, CryptoError> {
    let mut mac = <Hmac<Sha1> as Mac>::new_from_slice(key)
        .map_err(|error| CryptoError::Key(error.to_string()))?;
    mac.update(value);
    Ok(mac.finalize().into_bytes().to_vec())
}

pub fn sha1(value: &[u8]) -> [u8; 20] {
    Sha1::digest(value).into()
}

pub fn sha1_hex(value: &[u8]) -> String {
    encode_hex(&sha1(value))
}

/// Decrypts a legacy Feishu/Lark AES-256-CBC payload with strict PKCS#7 padding validation.
/// The key is `SHA-256(secret)` and the payload is base64(16-byte IV || ciphertext).
pub fn aes_cbc_decrypt_payload(payload: &str, secret: &str) -> Result<String, CryptoError> {
    let decoded = Zeroizing::new(
        STANDARD
            .decode(payload)
            .map_err(|error| CryptoError::Base64(error.to_string()))?,
    );
    if decoded.len() < CBC_IV_BYTES {
        return Err(CryptoError::CiphertextTooShort);
    }
    let (iv, ciphertext) = decoded.split_at(CBC_IV_BYTES);
    if ciphertext.is_empty() || ciphertext.len() % 16 != 0 {
        return Err(CryptoError::Decryption(
            "invalid AES-CBC ciphertext length".to_string(),
        ));
    }
    let key = Zeroizing::new(sha256(secret.as_bytes()));
    let plaintext = Zeroizing::new(aes256_cbc_pkcs7_decrypt(&key[..], iv, ciphertext)?);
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

pub fn rsa_private_key_from_der(der: &[u8]) -> Result<RsaPrivateKey, CryptoError> {
    RsaPrivateKey::from_pkcs8_der(der)
        .or_else(|_| RsaPrivateKey::from_pkcs1_der(der))
        .map_err(|error| CryptoError::Key(error.to_string()))
}

pub fn rsa_public_key_from_der(der: &[u8]) -> Result<RsaPublicKey, CryptoError> {
    RsaPublicKey::from_public_key_der(der)
        .or_else(|_| RsaPublicKey::from_pkcs1_der(der))
        .map_err(|error| CryptoError::Key(error.to_string()))
}

pub fn rsa_public_key_from_certificate(
    certificate_der: &[u8],
) -> Result<RsaPublicKey, CryptoError> {
    let certificate = parse_x509(certificate_der)?;
    RsaPublicKey::from_public_key_der(certificate.public_key().raw)
        .map_err(|error| CryptoError::Key(error.to_string()))
}

pub fn rsa_public_key_from_components(
    modulus_be: &[u8],
    exponent_be: &[u8],
) -> Result<RsaPublicKey, CryptoError> {
    RsaPublicKey::new(
        BigUint::from_bytes_be(modulus_be),
        BigUint::from_bytes_be(exponent_be),
    )
    .map_err(|error| CryptoError::Key(error.to_string()))
}

pub fn rsa_public_key_modulus_bytes(public_key: &RsaPublicKey) -> Vec<u8> {
    public_key.n().to_bytes_be()
}

pub fn rsa_public_key_exponent_bytes(public_key: &RsaPublicKey) -> Vec<u8> {
    public_key.e().to_bytes_be()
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

pub fn rsa_oaep_sha1_encrypt(
    public_key: &RsaPublicKey,
    data: &[u8],
) -> Result<String, CryptoError> {
    let encrypted = public_key
        .encrypt(&mut ThreadRng, Oaep::new::<Sha1>(), data)
        .map_err(|error| CryptoError::Encryption(error.to_string()))?;
    Ok(STANDARD.encode(encrypted))
}

pub fn rsa_oaep_sha1_decrypt(
    private_key: &RsaPrivateKey,
    data: &[u8],
) -> Result<Vec<u8>, CryptoError> {
    private_key
        .decrypt_blinded(&mut ThreadRng, Oaep::new::<Sha1>(), data)
        .map_err(|error| CryptoError::Decryption(error.to_string()))
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RsaSignatureDigest {
    Sha256,
    Sha384,
    Sha512,
}

pub fn rsa_sign(
    digest: RsaSignatureDigest,
    private_key: &RsaPrivateKey,
    data: &[u8],
) -> Result<Vec<u8>, CryptoError> {
    let signature = match digest {
        RsaSignatureDigest::Sha256 => SigningKey::<Sha256>::new(private_key.clone())
            .sign(data)
            .to_bytes()
            .to_vec(),
        RsaSignatureDigest::Sha384 => SigningKey::<Sha384>::new(private_key.clone())
            .sign(data)
            .to_bytes()
            .to_vec(),
        RsaSignatureDigest::Sha512 => SigningKey::<Sha512>::new(private_key.clone())
            .sign(data)
            .to_bytes()
            .to_vec(),
    };
    Ok(signature)
}

pub fn rsa_verify(
    digest: RsaSignatureDigest,
    public_key: &RsaPublicKey,
    data: &[u8],
    signature: &[u8],
) -> Result<bool, CryptoError> {
    let signature = RsaSignature::try_from(signature)
        .map_err(|error| CryptoError::Verification(error.to_string()))?;
    let result = match digest {
        RsaSignatureDigest::Sha256 => {
            VerifyingKey::<Sha256>::new(public_key.clone()).verify(data, &signature)
        }
        RsaSignatureDigest::Sha384 => {
            VerifyingKey::<Sha384>::new(public_key.clone()).verify(data, &signature)
        }
        RsaSignatureDigest::Sha512 => {
            VerifyingKey::<Sha512>::new(public_key.clone()).verify(data, &signature)
        }
    };
    Ok(result.is_ok())
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum EcdsaSignatureDigest {
    Sha256,
    Sha384,
    Sha512,
}

pub fn ecdsa_verify_certificate(
    digest: EcdsaSignatureDigest,
    certificate_der: &[u8],
    data: &[u8],
    signature: &[u8],
) -> Result<bool, CryptoError> {
    let certificate = parse_x509(certificate_der)?;
    let prehash = match digest {
        EcdsaSignatureDigest::Sha256 => sha256(data).to_vec(),
        EcdsaSignatureDigest::Sha384 => sha384(data).to_vec(),
        EcdsaSignatureDigest::Sha512 => sha512(data).to_vec(),
    };
    let point = certificate.public_key().subject_public_key.data.as_ref();
    verify_ecdsa_public_key(point, &prehash, signature)
}

fn verify_ecdsa_public_key(
    encoded_point: &[u8],
    prehash: &[u8],
    signature: &[u8],
) -> Result<bool, CryptoError> {
    if let Ok(key) = p256::ecdsa::VerifyingKey::from_sec1_bytes(encoded_point) {
        return Ok(verify_p256_prehash(&key, prehash, signature));
    }
    if let Ok(key) = p384::ecdsa::VerifyingKey::from_sec1_bytes(encoded_point) {
        return Ok(verify_p384_prehash(&key, prehash, signature));
    }
    if let Ok(key) = p521::ecdsa::VerifyingKey::from_sec1_bytes(encoded_point) {
        return Ok(verify_p521_prehash(&key, prehash, signature));
    }
    Err(CryptoError::Key("unsupported ECDSA public key".to_string()))
}

fn p256_signature(signature: &[u8]) -> Option<p256::ecdsa::Signature> {
    p256::ecdsa::Signature::from_der(signature)
        .or_else(|_| p256::ecdsa::Signature::from_slice(signature))
        .ok()
}

fn p384_signature(signature: &[u8]) -> Option<p384::ecdsa::Signature> {
    p384::ecdsa::Signature::from_der(signature)
        .or_else(|_| p384::ecdsa::Signature::from_slice(signature))
        .ok()
}

fn p521_signature(signature: &[u8]) -> Option<p521::ecdsa::Signature> {
    p521::ecdsa::Signature::from_der(signature)
        .or_else(|_| p521::ecdsa::Signature::from_slice(signature))
        .ok()
}

fn verify_p256_prehash(key: &p256::ecdsa::VerifyingKey, prehash: &[u8], signature: &[u8]) -> bool {
    p256_signature(signature)
        .is_some_and(|signature| key.verify_prehash(prehash, &signature).is_ok())
}

fn verify_p384_prehash(key: &p384::ecdsa::VerifyingKey, prehash: &[u8], signature: &[u8]) -> bool {
    p384_signature(signature)
        .is_some_and(|signature| key.verify_prehash(prehash, &signature).is_ok())
}

fn verify_p521_prehash(key: &p521::ecdsa::VerifyingKey, prehash: &[u8], signature: &[u8]) -> bool {
    p521_signature(signature)
        .is_some_and(|signature| key.verify_prehash(prehash, &signature).is_ok())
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
        assert!(payload.starts_with(AES_GCM_VERSION_PREFIX));
        assert_ne!(payload, "hello");
        assert_eq!(aes_gcm_decrypt(&payload, &key).unwrap(), "hello");
    }

    fn legacy_aes_gcm_encrypt(plaintext: &str, base64_key: &str) -> String {
        let key = aes256_key(base64_key).unwrap();
        let cipher = Aes256Gcm::new_from_slice(key.as_ref()).unwrap();
        let iv = random_bytes(GCM_IV_BYTES);
        let ciphertext = cipher
            .encrypt(Nonce::from_slice(&iv), plaintext.as_bytes())
            .unwrap();
        let mut payload = iv;
        payload.extend_from_slice(&ciphertext);
        STANDARD.encode(payload)
    }

    #[test]
    fn decrypts_legacy_unversioned_aes_gcm_payloads() {
        let key = generate_aes_key();
        let legacy = legacy_aes_gcm_encrypt("legacy-secret", &key);
        assert!(!legacy.starts_with(AES_GCM_VERSION_PREFIX));
        assert!(needs_aes_gcm_upgrade(&legacy));
        assert_eq!(aes_gcm_decrypt(&legacy, &key).unwrap(), "legacy-secret");
        let upgraded = reencrypt_at_rest(&legacy, Some(&key)).unwrap().unwrap();
        assert!(upgraded.starts_with(AES_GCM_VERSION_PREFIX));
        assert_eq!(aes_gcm_decrypt(&upgraded, &key).unwrap(), "legacy-secret");
        assert!(reencrypt_at_rest(&upgraded, Some(&key)).unwrap().is_none());
    }

    #[test]
    fn rejects_unknown_ciphertext_versions_and_wrong_keys() {
        let key = generate_aes_key();
        let payload = aes_gcm_encrypt("hello", &key).unwrap();
        let body = payload.strip_prefix(AES_GCM_VERSION_PREFIX).unwrap();
        assert!(matches!(
            aes_gcm_decrypt(&format!("v9:{body}"), &key),
            Err(CryptoError::UnsupportedVersion)
        ));
        assert!(matches!(
            aes_gcm_decrypt(&payload, &generate_aes_key()),
            Err(CryptoError::Decryption(_))
        ));
    }

    #[test]
    fn external_master_key_takes_precedence_and_never_falls_back_when_invalid() {
        let external = generate_aes_key();
        let database = generate_aes_key();
        assert_eq!(
            resolve_aes_key_from(Some(&external), Some(&database)).unwrap(),
            external
        );
        assert_eq!(
            resolve_aes_key_from(None, Some(&database)).unwrap(),
            database
        );
        assert_eq!(
            resolve_aes_key_from(Some("  "), Some(&database)).unwrap(),
            database
        );
        assert!(matches!(
            resolve_aes_key_from(None, None),
            Err(CryptoError::MasterKeyMissing)
        ));
        assert!(matches!(
            resolve_aes_key_from(Some("not-a-valid-key"), Some(&database)),
            Err(CryptoError::MasterKeyInvalid)
        ));
        assert!(matches!(
            validate_master_key(&STANDARD.encode([0u8; 16])),
            Err(CryptoError::MasterKeyInvalid)
        ));
        validate_master_key(&external).unwrap();
    }

    #[test]
    fn client_secret_envelope_round_trips_hash_and_encrypted_copy() {
        let key = generate_aes_key();
        let hash = "{argon2}$argon2id$v=19$m=19456,t=2,p=1$c2FsdA$hash";
        let encrypted = aes_gcm_encrypt("client-secret", &key).unwrap();
        let envelope = encode_client_secret_envelope(hash, &encrypted);
        assert!(is_client_secret_envelope(&envelope));
        let (parsed_hash, parsed_encrypted) = parse_client_secret_envelope(&envelope).unwrap();
        assert_eq!(parsed_hash, hash);
        assert_eq!(
            aes_gcm_decrypt(parsed_encrypted, &key).unwrap(),
            "client-secret"
        );
        assert!(parse_client_secret_envelope("plain-secret").is_none());
        assert!(parse_client_secret_envelope("bcs1||x").is_none());
    }

    #[test]
    fn encrypts_and_decrypts_at_rest_with_versioned_envelope() {
        let key = generate_aes_key();
        let ciphertext = encrypt_at_rest("secret", Some(&key)).unwrap();
        assert!(ciphertext.starts_with(AES_GCM_VERSION_PREFIX));
        assert_eq!(decrypt_at_rest(&ciphertext, Some(&key)).unwrap(), "secret");
        assert!(matches!(
            decrypt_at_rest(&ciphertext, Some(&generate_aes_key())),
            Err(CryptoError::Decryption(_))
        ));
    }

    #[test]
    fn encrypts_and_decrypts_private_key_material_with_legacy_fallback() {
        let key = generate_aes_key();
        let pem = "-----BEGIN PRIVATE KEY-----\nlegacy\n-----END PRIVATE KEY-----";
        assert!(private_key_needs_upgrade(pem));
        assert_eq!(decrypt_private_key_at_rest(pem, Some(&key)).unwrap(), pem);
        let encrypted = encrypt_private_key_at_rest(pem, Some(&key)).unwrap();
        assert!(encrypted.starts_with(AES_GCM_VERSION_PREFIX));
        assert_ne!(encrypted, pem);
        assert!(!private_key_needs_upgrade(&encrypted));
        assert_eq!(
            decrypt_private_key_at_rest(&encrypted, Some(&key)).unwrap(),
            pem
        );
        assert_eq!(
            encrypt_private_key_at_rest(&encrypted, Some(&key)).unwrap(),
            encrypted
        );
        assert!(matches!(
            decrypt_private_key_at_rest(&encrypted, Some(&generate_aes_key())),
            Err(CryptoError::Decryption(_))
        ));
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
        let encrypted = cipher.encrypt_padded_vec::<NoPadding>(&padded);
        let mut payload = iv.clone();
        payload.extend_from_slice(&encrypted);
        assert_eq!(
            aes_cbc_decrypt_payload(&base64(&payload), secret).unwrap(),
            "hello"
        );
    }

    #[test]
    fn rejects_aes_cbc_payloads_with_invalid_pkcs7_padding() {
        let secret = "feishu-secret";
        let iv = random_bytes(16);
        let key = sha256(secret.as_bytes());
        // Valid ciphertext without PKCS#7 padding: decrypts to garbage padding bytes.
        let unpadded = b"hello".to_vec();
        let cipher = Aes256CbcEnc::new_from_slices(&key, &iv).unwrap();
        let mut block_data = [0u8; 16];
        block_data[..unpadded.len()].copy_from_slice(&unpadded);
        let encrypted = cipher.encrypt_padded_vec::<NoPadding>(&block_data);
        let mut payload = iv.clone();
        payload.extend_from_slice(&encrypted);
        assert!(matches!(
            aes_cbc_decrypt_payload(&base64(&payload), secret),
            Err(CryptoError::Decryption(_))
        ));
        // Encrypting with another key produces invalid padding or a wrong plaintext.
        let other_key = sha256(b"other-secret");
        let mut padded = b"hello".to_vec();
        padded.resize(16, 11);
        let wrong_encrypted = Aes256CbcEnc::new_from_slices(&other_key, &iv)
            .unwrap()
            .encrypt_padded_vec::<NoPadding>(&padded);
        let mut wrong_payload = iv;
        wrong_payload.extend_from_slice(&wrong_encrypted);
        assert!(matches!(
            aes_cbc_decrypt_payload(&base64(&wrong_payload), secret),
            Err(CryptoError::Decryption(_))
        ));
        // Truncated ciphertext is rejected.
        let short_payload = base64(&[0u8; 20]);
        assert!(aes_cbc_decrypt_payload(&short_payload, secret).is_err());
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
    fn aes256_cbc_pkcs7_matches_previous_wire_format() {
        let key = random_bytes(32);
        let iv = random_bytes(16);
        let plaintext = b"saml assertion payload";
        let encrypted = aes256_cbc_pkcs7_encrypt(&key, &iv, plaintext).unwrap();
        let previous = Aes256CbcEnc::new_from_slices(&key, &iv)
            .unwrap()
            .encrypt_padded_vec::<Pkcs7>(plaintext);
        assert_eq!(encrypted, previous);
        assert_eq!(encrypted.len() % 16, 0);
        let raw_decrypted = Aes256CbcDec::new_from_slices(&key, &iv)
            .unwrap()
            .decrypt_padded_vec::<Pkcs7>(&encrypted)
            .unwrap();
        assert_eq!(raw_decrypted, plaintext);
        assert_eq!(
            aes256_cbc_pkcs7_decrypt(&key, &iv, &previous).unwrap(),
            plaintext
        );
    }

    #[test]
    fn rsa_oaep_sha1_matches_previous_wire_format() {
        let (private_key, public_key) = generate_rsa_key_pair(2048).unwrap();
        let envelope_key = random_bytes(32);
        let encrypted = rsa_oaep_sha1_encrypt(&public_key, &envelope_key).unwrap();
        let raw_ciphertext = STANDARD.decode(&encrypted).unwrap();
        assert_eq!(raw_ciphertext.len(), 256);
        let raw_decrypted = private_key
            .decrypt_blinded(&mut ThreadRng, Oaep::new::<Sha1>(), &raw_ciphertext)
            .unwrap();
        assert_eq!(raw_decrypted, envelope_key);
        let raw_encrypted = public_key
            .encrypt(&mut ThreadRng, Oaep::new::<Sha1>(), &envelope_key)
            .unwrap();
        assert_eq!(
            rsa_oaep_sha1_decrypt(&private_key, &raw_encrypted).unwrap(),
            envelope_key
        );
    }

    #[test]
    fn rsa_pkcs1v15_signatures_match_previous_wire_format() {
        let (private_key, public_key) = generate_rsa_key_pair(2048).unwrap();
        let data = b"header.claims";
        for digest in [
            RsaSignatureDigest::Sha256,
            RsaSignatureDigest::Sha384,
            RsaSignatureDigest::Sha512,
        ] {
            let signature = rsa_sign(digest, &private_key, data).unwrap();
            let previous = match digest {
                RsaSignatureDigest::Sha256 => SigningKey::<Sha256>::new(private_key.clone())
                    .sign(data)
                    .to_bytes()
                    .to_vec(),
                RsaSignatureDigest::Sha384 => SigningKey::<Sha384>::new(private_key.clone())
                    .sign(data)
                    .to_bytes()
                    .to_vec(),
                RsaSignatureDigest::Sha512 => SigningKey::<Sha512>::new(private_key.clone())
                    .sign(data)
                    .to_bytes()
                    .to_vec(),
            };
            assert_eq!(signature, previous);
            assert!(rsa_verify(digest, &public_key, data, &previous).unwrap());
            assert!(!rsa_verify(digest, &public_key, b"other", &previous).unwrap());
            let malformed = rsa_verify(digest, &public_key, data, &previous[..previous.len() - 1]);
            assert!(matches!(
                malformed,
                Ok(false) | Err(CryptoError::Verification(_))
            ));
        }
    }

    #[test]
    fn parses_rsa_keys_from_der_and_public_components() {
        let (private_key, public_key) = generate_rsa_key_pair(2048).unwrap();
        let private_der = private_key_der(&private_key).unwrap();
        let public_der = public_key_der(&public_key).unwrap();
        assert_eq!(rsa_private_key_from_der(&private_der).unwrap(), private_key);
        assert_eq!(rsa_public_key_from_der(&public_der).unwrap(), public_key);
        let modulus = rsa_public_key_modulus_bytes(&public_key);
        let exponent = rsa_public_key_exponent_bytes(&public_key);
        assert_eq!(
            rsa_public_key_from_components(&modulus, &exponent).unwrap(),
            public_key
        );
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

    #[test]
    fn ecdsa_verifies_signature_with_certificate() {
        let certificate = STANDARD
            .decode("MIIBFDCBvAIJAP37fZ/66zvoMAoGCCqGSM49BAMCMBMxETAPBgNVBAMMCGlkcC1wMjU2MB4XDTI2MTIyNDAzMTk1MloXDTM2MTIyMTAzMTk1MlowEzERMA8GA1UEAwwIaWRwLXAyNTYwWTATBgcqhkjOPQIBBggqhkjOPQMBBwNCAAS6L2ybFi5fuvD4a5TpWac+ksmq9kVo4ZTAjHxr+2jrSCleug3Q6DTZ8FXHkLBTQRkbAPsXuZmBQdH55p/V2THeMAoGCCqGSM49BAMCA0cAMEQCIFMkcWMvKB1xkU9/jAkunj4Qb8ai2GlixphoiRY/Nz0EAiBrPjQX5GVL1gJi8oFK1Vl/a1Iuu4Cx4ww9Lb59YQq/MQ==")
            .unwrap();
        let signature = STANDARD
            .decode("MEUCIQC0oXsLEajFWmzJRVQJRQ8KEX2tuWlImiczNhrT0wSCQwIgOxtWVhoLUVJVZMvOEWzAB88DCf49zDkASNkJSzgHjpg=")
            .unwrap();
        let data = "<ds:SignedInfo xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\"><ds:CanonicalizationMethod Algorithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\"></ds:CanonicalizationMethod><ds:SignatureMethod Algorithm=\"http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha256\"></ds:SignatureMethod><ds:Reference URI=\"#_req1\"><ds:Transforms><ds:Transform Algorithm=\"http://www.w3.org/2000/09/xmldsig#enveloped-signature\"></ds:Transform><ds:Transform Algorithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\"></ds:Transform></ds:Transforms><ds:DigestMethod Algorithm=\"http://www.w3.org/2001/04/xmlenc#sha256\"></ds:DigestMethod><ds:DigestValue>XXOzpRHOjjxKnSQk4mcxUIB28uc2vxmErmPYxy+LJTI=</ds:DigestValue></ds:Reference></ds:SignedInfo>";
        assert!(
            ecdsa_verify_certificate(
                EcdsaSignatureDigest::Sha256,
                &certificate,
                data.as_bytes(),
                &signature,
            )
            .unwrap()
        );
        let mut tampered = data.as_bytes().to_vec();
        tampered[0] = b'x';
        assert!(
            !ecdsa_verify_certificate(
                EcdsaSignatureDigest::Sha256,
                &certificate,
                &tampered,
                &signature,
            )
            .unwrap()
        );
    }
}
