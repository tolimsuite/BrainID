use aes::Aes256;
use base64::Engine;
use base64::engine::general_purpose::{STANDARD, URL_SAFE, URL_SAFE_NO_PAD};
use cbc::cipher::block_padding::Pkcs7;
use cbc::cipher::{BlockDecryptMut, KeyIvInit};
use rsa::pkcs1::{DecodeRsaPrivateKey, DecodeRsaPublicKey};
use rsa::pkcs1v15::{Signature, SigningKey, VerifyingKey};
use rsa::pkcs8::{DecodePrivateKey, DecodePublicKey};
use rsa::signature::{SignatureEncoding, Signer, Verifier};
use rsa::{Oaep, RsaPrivateKey, RsaPublicKey};
use sha1::Sha1;
use sha2::{Sha256, Sha384, Sha512};
use x509_parser::parse_x509_certificate;

type Aes256CbcDec = cbc::Decryptor<Aes256>;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub(crate) enum RsaDigest {
    Sha256,
    Sha384,
    Sha512,
}

pub(crate) fn decode_base64url(input: &str) -> Option<Vec<u8>> {
    URL_SAFE_NO_PAD
        .decode(input.trim_end_matches('='))
        .or_else(|_| URL_SAFE.decode(input))
        .ok()
}

pub(crate) fn decode_base64_loose(input: &str) -> Result<Vec<u8>, String> {
    let filtered: String = input
        .chars()
        .filter(|character| !character.is_whitespace())
        .collect();
    if filtered.is_empty() {
        return Err("empty base64 input".to_string());
    }
    STANDARD
        .decode(filtered.as_bytes())
        .map_err(|error| error.to_string())
}

fn pem_body(input: &str) -> Option<String> {
    let begin = input.find("-----BEGIN ")?;
    let after_begin = &input[begin..];
    let line_end = after_begin.find('\n')?;
    let rest = &after_begin[line_end + 1..];
    let end = rest.find("-----END ")?;
    let body: String = rest[..end]
        .chars()
        .filter(|character| !character.is_whitespace())
        .collect();
    if body.is_empty() {
        None
    } else {
        Some(body)
    }
}

pub(crate) fn load_certificate_der(input: &str) -> Result<Vec<u8>, String> {
    let trimmed = input.trim();
    if trimmed.is_empty() {
        return Err("empty certificate".to_string());
    }
    let der = if trimmed.contains("-----BEGIN CERTIFICATE-----") {
        let body = pem_body(trimmed).ok_or_else(|| "invalid PEM certificate".to_string())?;
        STANDARD.decode(body).map_err(|error| error.to_string())?
    } else {
        decode_base64_loose(trimmed)?
    };
    parse_x509_certificate(&der).map_err(|error| error.to_string())?;
    Ok(der)
}

pub(crate) fn certificate_public_key(certificate_der: &[u8]) -> Result<RsaPublicKey, String> {
    let (_, certificate) =
        parse_x509_certificate(certificate_der).map_err(|error| error.to_string())?;
    RsaPublicKey::from_public_key_der(certificate.public_key().raw)
        .map_err(|error| error.to_string())
}

pub(crate) fn load_private_key_pem(input: &str) -> Result<RsaPrivateKey, String> {
    let trimmed = input.trim();
    if trimmed.is_empty() {
        return Err("empty private key".to_string());
    }
    if trimmed.contains("-----BEGIN ") {
        if let Ok(key) = RsaPrivateKey::from_pkcs8_pem(trimmed) {
            return Ok(key);
        }
        if let Ok(key) = RsaPrivateKey::from_pkcs1_pem(trimmed) {
            return Ok(key);
        }
        if let Some(body) = pem_body(trimmed) {
            let der = STANDARD
                .decode(body)
                .map_err(|error| error.to_string())?;
            return RsaPrivateKey::from_pkcs8_der(&der)
                .or_else(|_| RsaPrivateKey::from_pkcs1_der(&der))
                .map_err(|error| error.to_string());
        }
        return Err("invalid RSA private key PEM".to_string());
    }
    let der = decode_base64_loose(trimmed)?;
    RsaPrivateKey::from_pkcs8_der(&der)
        .or_else(|_| RsaPrivateKey::from_pkcs1_der(&der))
        .map_err(|error| error.to_string())
}

/// Load an RSA public key from a PEM certificate, PEM public key or RSA JWK/JWKS JSON.
pub(crate) fn load_public_key(input: &str) -> Result<RsaPublicKey, String> {
    let trimmed = input.trim();
    if trimmed.is_empty() {
        return Err("empty public key".to_string());
    }
    if trimmed.starts_with('{') {
        let value: serde_json::Value =
            serde_json::from_str(trimmed).map_err(|error| error.to_string())?;
        let keys = crate::crypto::jwks::parse_jwks(&value);
        return keys
            .into_iter()
            .next()
            .map(|jwk| jwk.key)
            .ok_or_else(|| "no RSA key found in JWK JSON".to_string());
    }
    if trimmed.contains("-----BEGIN CERTIFICATE-----") {
        let der = load_certificate_der(trimmed)?;
        return certificate_public_key(&der);
    }
    if trimmed.contains("-----BEGIN RSA PUBLIC KEY-----") {
        if let Ok(key) = RsaPublicKey::from_pkcs1_pem(trimmed) {
            return Ok(key);
        }
    }
    if trimmed.contains("-----BEGIN PUBLIC KEY-----") {
        if let Ok(key) = RsaPublicKey::from_public_key_pem(trimmed) {
            return Ok(key);
        }
    }
    if trimmed.contains("-----BEGIN ") {
        if let Some(body) = pem_body(trimmed) {
            let der = STANDARD
                .decode(body)
                .map_err(|error| error.to_string())?;
            return RsaPublicKey::from_public_key_der(&der)
                .or_else(|_| RsaPublicKey::from_pkcs1_der(&der))
                .map_err(|error| error.to_string());
        }
    }
    let der = decode_base64_loose(trimmed)?;
    RsaPublicKey::from_public_key_der(&der)
        .or_else(|_| RsaPublicKey::from_pkcs1_der(&der))
        .map_err(|error| error.to_string())
}

pub(crate) fn sign_rsa_sha256(
    private_key: &RsaPrivateKey,
    data: &[u8],
) -> Result<Vec<u8>, String> {
    let signing_key = SigningKey::<Sha256>::new(private_key.clone());
    Ok(signing_key.sign(data).to_bytes().to_vec())
}

pub(crate) fn verify_rs256(
    public_key: &RsaPublicKey,
    data: &[u8],
    signature: &[u8],
) -> bool {
    verify_rsa_signature(RsaDigest::Sha256, public_key, data, signature)
}

pub(crate) fn verify_rsa_signature(
    digest: RsaDigest,
    public_key: &RsaPublicKey,
    data: &[u8],
    signature: &[u8],
) -> bool {
    let Ok(signature) = Signature::try_from(signature) else {
        return false;
    };
    match digest {
        RsaDigest::Sha256 => VerifyingKey::<Sha256>::new(public_key.clone())
            .verify(data, &signature)
            .is_ok(),
        RsaDigest::Sha384 => VerifyingKey::<Sha384>::new(public_key.clone())
            .verify(data, &signature)
            .is_ok(),
        RsaDigest::Sha512 => VerifyingKey::<Sha512>::new(public_key.clone())
            .verify(data, &signature)
            .is_ok(),
    }
}

pub(crate) fn rsa_oaep_sha1_decrypt(
    private_key: &RsaPrivateKey,
    ciphertext: &[u8],
) -> Result<Vec<u8>, String> {
    private_key
        .decrypt(Oaep::new::<Sha1>(), ciphertext)
        .map_err(|error| error.to_string())
}

pub(crate) fn aes256_cbc_pkcs7_decrypt(
    key: &[u8],
    iv: &[u8],
    ciphertext: &[u8],
) -> Result<Vec<u8>, String> {
    let cipher = Aes256CbcDec::new_from_slices(key, iv).map_err(|error| error.to_string())?;
    cipher
        .decrypt_padded_vec_mut::<Pkcs7>(ciphertext)
        .map_err(|error| error.to_string())
}
