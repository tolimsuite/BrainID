use base64::Engine;
use base64::engine::general_purpose::{URL_SAFE, URL_SAFE_NO_PAD};
use rsa::pkcs1v15::{Signature as RsaSignature, SigningKey, VerifyingKey};
use rsa::signature::{SignatureEncoding, Signer, Verifier};
use rsa::{BigUint, RsaPrivateKey, RsaPublicKey};
use serde_json::Value;
use sha2::Sha256;

use crate::crypto::CryptoError;

/// A prebuilt RS256 signer that owns its private key material once. Reuse one instance across
/// requests instead of rebuilding a `SigningKey` from a cloned `RsaPrivateKey` per signature.
pub struct Rs256Signer {
    signing_key: SigningKey<Sha256>,
}

impl std::fmt::Debug for Rs256Signer {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("Rs256Signer")
            .finish_non_exhaustive()
    }
}

impl Rs256Signer {
    pub fn new(private_key: &RsaPrivateKey) -> Self {
        Self {
            signing_key: SigningKey::<Sha256>::new(private_key.clone()),
        }
    }

    pub fn signing_key(&self) -> &SigningKey<Sha256> {
        &self.signing_key
    }

    /// Signs JSON header and claims as a compact RS256 JWS/JWT.
    pub fn sign_jwt(&self, header: &Value, claims: &Value) -> Result<String, CryptoError> {
        let header = URL_SAFE_NO_PAD.encode(
            serde_json::to_vec(header).map_err(|error| CryptoError::Signing(error.to_string()))?,
        );
        let claims = URL_SAFE_NO_PAD.encode(
            serde_json::to_vec(claims).map_err(|error| CryptoError::Signing(error.to_string()))?,
        );
        Ok(self.sign_encoded(header, claims))
    }

    /// Signs an already base64url-encoded `header.claims` input.
    pub fn sign_encoded(&self, header: String, claims: String) -> String {
        let signing_input = format!("{header}.{claims}");
        let signature = self.signing_key.sign(signing_input.as_bytes()).to_bytes();
        format!("{signing_input}.{}", URL_SAFE_NO_PAD.encode(signature))
    }
}

/// One-shot RS256 signing helper for callers without a cached signer.
pub fn sign_rs256_jwt(
    header: &Value,
    claims: &Value,
    private_key: &RsaPrivateKey,
) -> Result<String, CryptoError> {
    Rs256Signer::new(private_key).sign_jwt(header, claims)
}

/// Verifies a raw RS256 PKCS#1 v1.5 SHA-256 signature over `message`.
pub fn verify_rs256_signature(public_key: &RsaPublicKey, message: &[u8], signature: &[u8]) -> bool {
    let Ok(signature) = RsaSignature::try_from(signature) else {
        return false;
    };
    VerifyingKey::<Sha256>::new(public_key.clone())
        .verify(message, &signature)
        .is_ok()
}

/// Verifies a compact RS256 JWS/JWT signature and returns the decoded header and claims JSON.
pub fn verify_rs256_jwt(
    public_key: &RsaPublicKey,
    token: &str,
) -> Result<(Value, Value), CryptoError> {
    let mut segments = token.split('.');
    let (Some(header), Some(claims), Some(signature), None) = (
        segments.next(),
        segments.next(),
        segments.next(),
        segments.next(),
    ) else {
        return Err(CryptoError::Verification("malformed JWT".to_string()));
    };
    let header_json = decode_jwt_part(header)?;
    let claims_json = decode_jwt_part(claims)?;
    let signature = decode_base64url(signature)
        .map_err(|error| CryptoError::Verification(error.to_string()))?;
    if !verify_rs256_signature(
        public_key,
        format!("{header}.{claims}").as_bytes(),
        &signature,
    ) {
        return Err(CryptoError::Verification("invalid signature".to_string()));
    }
    Ok((header_json, claims_json))
}

/// Builds an RSA public key from base64url JWK `n` and `e` components.
pub fn rsa_public_key_from_jwk_components(
    modulus: &str,
    exponent: &str,
) -> Result<RsaPublicKey, CryptoError> {
    let modulus = decode_base64url(modulus).map_err(|error| CryptoError::Key(error.to_string()))?;
    let exponent =
        decode_base64url(exponent).map_err(|error| CryptoError::Key(error.to_string()))?;
    RsaPublicKey::new(
        BigUint::from_bytes_be(&modulus),
        BigUint::from_bytes_be(&exponent),
    )
    .map_err(|error| CryptoError::Key(error.to_string()))
}

pub fn decode_base64url(value: &str) -> Result<Vec<u8>, String> {
    URL_SAFE_NO_PAD
        .decode(value)
        .or_else(|_| URL_SAFE.decode(value))
        .map_err(|error| error.to_string())
}

fn decode_jwt_part(part: &str) -> Result<Value, CryptoError> {
    let bytes = decode_base64url(part).map_err(CryptoError::Verification)?;
    serde_json::from_slice(&bytes).map_err(|error| CryptoError::Verification(error.to_string()))
}

#[cfg(test)]
mod tests {
    use base64::engine::general_purpose::URL_SAFE_NO_PAD;
    use rsa::traits::PublicKeyParts;
    use serde_json::json;

    use super::*;
    use crate::crypto::generate_rsa_key_pair;

    #[test]
    fn signs_and_verifies_rs256_jwts() {
        let (private_key, public_key) = generate_rsa_key_pair(2048).unwrap();
        let header = json!({"alg": "RS256", "typ": "JWT", "kid": "key-1"});
        let claims = json!({"sub": "alice", "iss": "https://auth.example.com"});
        let signer = Rs256Signer::new(&private_key);
        let token = signer.sign_jwt(&header, &claims).unwrap();
        assert!(!format!("{signer:?}").contains("private"));
        let (verified_header, verified_claims) = verify_rs256_jwt(&public_key, &token).unwrap();
        assert_eq!(verified_header, header);
        assert_eq!(verified_claims, claims);
        let mut tampered = token.clone();
        tampered.push('x');
        assert!(verify_rs256_jwt(&public_key, &tampered).is_err());
    }

    #[test]
    fn builds_public_keys_from_jwk_components_and_verifies_raw_signatures() {
        let (private_key, public_key) = generate_rsa_key_pair(2048).unwrap();
        let modulus = URL_SAFE_NO_PAD.encode(public_key.n().to_bytes_be());
        let exponent = URL_SAFE_NO_PAD.encode(public_key.e().to_bytes_be());
        let rebuilt = rsa_public_key_from_jwk_components(&modulus, &exponent).unwrap();
        assert_eq!(rebuilt, public_key);
        let signature = Rs256Signer::new(&private_key);
        let token = signature
            .sign_jwt(&json!({"alg": "RS256"}), &json!({"sub": "alice"}))
            .unwrap();
        let mut parts = token.split('.');
        let input = format!("{}.{}", parts.next().unwrap(), parts.next().unwrap());
        let raw = decode_base64url(parts.next().unwrap()).unwrap();
        assert!(verify_rs256_signature(&rebuilt, input.as_bytes(), &raw));
        assert!(!verify_rs256_signature(&rebuilt, b"other", &raw));
    }
}
