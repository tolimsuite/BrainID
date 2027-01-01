use std::fmt;

use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use rsa::traits::{PrivateKeyParts, PublicKeyParts};
use rsa::{BigUint, RsaPrivateKey, RsaPublicKey};
use serde::{Deserialize, Serialize};
use zeroize::Zeroize;

/// Public-only RSA JWK components safe to publish on `/connect/jwks` or log.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RsaPublicJwk {
    pub kty: String,
    pub kid: String,
    pub n: String,
    pub e: String,
}

impl RsaPublicJwk {
    pub fn is_rsa(&self) -> bool {
        self.kty == "RSA"
    }
}

/// Private RSA JWK. The private components are redacted from `Debug` and zeroized on drop.
/// Serialization is retained for encrypted persistence only; never expose serialized values.
#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RsaJwk {
    pub kty: String,
    pub kid: String,
    pub n: String,
    pub e: String,
    pub d: String,
    pub p: String,
    pub q: String,
    pub dp: String,
    pub dq: String,
    pub qi: String,
}

impl fmt::Debug for RsaJwk {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter
            .debug_struct("RsaJwk")
            .field("kty", &self.kty)
            .field("kid", &self.kid)
            .field("n_bytes", &self.n.len())
            .field("e_bytes", &self.e.len())
            .field("private", &"<redacted>")
            .finish()
    }
}

impl Drop for RsaJwk {
    fn drop(&mut self) {
        self.d.zeroize();
        self.p.zeroize();
        self.q.zeroize();
        self.dp.zeroize();
        self.dq.zeroize();
        self.qi.zeroize();
    }
}

impl RsaJwk {
    pub fn from_rsa_keys(
        kid: &str,
        private_key: &RsaPrivateKey,
        public_key: &RsaPublicKey,
    ) -> Option<Self> {
        let primes = private_key.primes();
        if primes.len() < 2 {
            return None;
        }
        let dp = private_key.dp()?;
        let dq = private_key.dq()?;
        let qi = private_key.qinv()?.to_biguint()?;
        Some(Self {
            kty: "RSA".to_string(),
            kid: kid.to_string(),
            n: encode(public_key.n()),
            e: encode(public_key.e()),
            d: encode(private_key.d()),
            p: encode(&primes[0]),
            q: encode(&primes[1]),
            dp: encode(dp),
            dq: encode(dq),
            qi: encode(&qi),
        })
    }

    pub fn is_rsa(&self) -> bool {
        self.kty == "RSA"
    }

    /// Returns the public-only JWK view without private components.
    pub fn public(&self) -> RsaPublicJwk {
        RsaPublicJwk {
            kty: self.kty.clone(),
            kid: self.kid.clone(),
            n: self.n.clone(),
            e: self.e.clone(),
        }
    }
}

impl From<&RsaJwk> for RsaPublicJwk {
    fn from(jwk: &RsaJwk) -> Self {
        jwk.public()
    }
}

fn encode(value: &BigUint) -> String {
    URL_SAFE_NO_PAD.encode(value.to_bytes_be())
}

#[cfg(test)]
mod tests {
    use brainid_support::util::rsa::get_keys;

    use super::*;

    #[test]
    fn builds_a_private_rsa_jwk_from_generated_keys() {
        let keys = get_keys(2048).expect("keys are generated");
        let jwk = RsaJwk::from_rsa_keys("key-1", &keys.private_key, &keys.public_key)
            .expect("jwk is built");
        assert_eq!(jwk.kty, "RSA");
        assert_eq!(jwk.kid, "key-1");
        assert!(jwk.is_rsa());
        for component in [
            &jwk.n, &jwk.e, &jwk.d, &jwk.p, &jwk.q, &jwk.dp, &jwk.dq, &jwk.qi,
        ] {
            assert!(!component.is_empty());
            assert!(!component.contains('='));
            assert!(!component.contains('+'));
            assert!(!component.contains('/'));
        }
        let json = serde_json::to_value(&jwk).expect("jwk serializes");
        assert_eq!(json["kty"], "RSA");
        assert_eq!(json["kid"], "key-1");
        let decoded: RsaJwk = serde_json::from_value(json).expect("jwk deserializes");
        assert_eq!(decoded, jwk);
    }

    #[test]
    fn debug_output_redacts_private_components_and_public_view_omits_them() {
        let keys = get_keys(2048).expect("keys are generated");
        let jwk = RsaJwk::from_rsa_keys("key-1", &keys.private_key, &keys.public_key)
            .expect("jwk is built");
        let debug = format!("{jwk:?}");
        assert!(debug.contains("key-1"));
        assert!(debug.contains("<redacted>"));
        for component in [&jwk.d, &jwk.p, &jwk.q, &jwk.dp, &jwk.dq, &jwk.qi] {
            assert!(!debug.contains(component));
        }
        let public = jwk.public();
        assert_eq!(public.kid, jwk.kid);
        assert_eq!(public.n, jwk.n);
        let public_json = serde_json::to_value(&public).unwrap();
        for private_field in ["d", "p", "q", "dp", "dq", "qi"] {
            assert!(public_json.get(private_field).is_none());
        }
    }
}
