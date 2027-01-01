use std::collections::HashMap;
use std::sync::{Arc, Mutex, OnceLock};

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use brainid_application_saml::SamlProtocolConfig;
use brainid_support::crypto::{self, RsaPrivateKey, RsaPublicKey};

use crate::error::SamlAuthenticationException;
use crate::xml_security::{XmlSignatureAlgorithm, certificate_public_key};

#[derive(Clone)]
pub struct SigningCredentials {
    certificate_der: Vec<u8>,
    private_key: RsaPrivateKey,
}

impl std::fmt::Debug for SigningCredentials {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("SigningCredentials")
            .field("certificate_der", &self.certificate_der.len())
            .finish_non_exhaustive()
    }
}

impl SigningCredentials {
    pub fn from_pem(
        certificate: &str,
        private_key: &str,
    ) -> Result<Self, SamlAuthenticationException> {
        let certificate_der = load_certificate_der(certificate)
            .map_err(|_| SamlAuthenticationException::invalid_config())?;
        let private_key = decode_private_key(private_key)
            .map_err(|_| SamlAuthenticationException::invalid_config())?;
        Ok(Self {
            certificate_der,
            private_key,
        })
    }

    pub fn certificate_der(&self) -> &[u8] {
        &self.certificate_der
    }

    pub fn certificate_base64(&self) -> String {
        STANDARD.encode(&self.certificate_der)
    }

    pub fn private_key(&self) -> &RsaPrivateKey {
        &self.private_key
    }

    pub fn public_key(&self) -> Result<RsaPublicKey, String> {
        certificate_public_key(&self.certificate_der)
    }

    pub fn sign(&self, algorithm: XmlSignatureAlgorithm, data: &[u8]) -> Result<Vec<u8>, String> {
        crate::xml_security::sign_bytes_for(algorithm, &self.private_key, data)
    }
}

pub fn load_certificate_der(certificate: &str) -> Result<Vec<u8>, String> {
    let der = crypto::parse_x509_pem(certificate).map_err(|error| error.to_string())?;
    crypto::parse_x509(&der).map_err(|error| error.to_string())?;
    Ok(der)
}

pub(crate) fn decode_private_key(pem: &str) -> Result<RsaPrivateKey, String> {
    let stripped = crypto::strip_pem_armor(pem);
    let bytes = crypto::decode_base64(&stripped).map_err(|error| error.to_string())?;
    crypto::rsa_private_key_from_der(&bytes).map_err(|error| error.to_string())
}

pub struct SamlSigningCredentials;

impl SamlSigningCredentials {
    pub fn create(
        config: &SamlProtocolConfig,
    ) -> Result<SigningCredentials, SamlAuthenticationException> {
        let certificate = config
            .signing_certificate
            .as_deref()
            .filter(|value| !value.trim().is_empty());
        let private_key = config
            .signing_private_key
            .as_deref()
            .filter(|value| !value.trim().is_empty());
        match (certificate, private_key) {
            (Some(certificate), Some(private_key)) => {
                SigningCredentials::from_pem(certificate, private_key)
            }
            _ => Err(SamlAuthenticationException::invalid_config()),
        }
    }

    pub fn create_from_pem(
        certificate: &str,
        private_key: &str,
    ) -> Result<SigningCredentials, SamlAuthenticationException> {
        if certificate.trim().is_empty() || private_key.trim().is_empty() {
            return Err(SamlAuthenticationException::invalid_config());
        }
        SigningCredentials::from_pem(certificate, private_key)
    }

    /// Returns cached signing credentials shared across requests for the same certificate and key
    /// PEM pair, avoiding repeated PEM parsing and RSA CRT precomputation.
    pub fn create_cached(
        config: &SamlProtocolConfig,
    ) -> Result<Arc<SigningCredentials>, SamlAuthenticationException> {
        let certificate = config
            .signing_certificate
            .as_deref()
            .filter(|value| !value.trim().is_empty())
            .ok_or_else(SamlAuthenticationException::invalid_config)?;
        let private_key = config
            .signing_private_key
            .as_deref()
            .filter(|value| !value.trim().is_empty())
            .ok_or_else(SamlAuthenticationException::invalid_config)?;
        cached_signing_credentials(certificate, private_key)
    }
}

static CREDENTIAL_CACHE: OnceLock<Mutex<HashMap<String, Arc<SigningCredentials>>>> =
    OnceLock::new();
const MAX_CACHED_CREDENTIALS: usize = 64;

fn credential_cache() -> &'static Mutex<HashMap<String, Arc<SigningCredentials>>> {
    CREDENTIAL_CACHE.get_or_init(|| Mutex::new(HashMap::new()))
}

fn credential_cache_key(certificate: &str, private_key: &str) -> String {
    let mut material = String::with_capacity(certificate.len() + private_key.len() + 1);
    material.push_str(certificate);
    material.push('\u{0}');
    material.push_str(private_key);
    crypto::sha256_hex(material.as_bytes())
}

/// Parses and caches signing credentials for the given PEM pair. Callers share the returned `Arc`
/// so RSA key parsing and CRT precomputation happen once per certificate version.
pub fn cached_signing_credentials(
    certificate: &str,
    private_key: &str,
) -> Result<Arc<SigningCredentials>, SamlAuthenticationException> {
    if certificate.trim().is_empty() || private_key.trim().is_empty() {
        return Err(SamlAuthenticationException::invalid_config());
    }
    let key = credential_cache_key(certificate, private_key);
    {
        let cache = credential_cache()
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner());
        if let Some(cached) = cache.get(&key) {
            return Ok(cached.clone());
        }
    }
    let credentials = Arc::new(SigningCredentials::from_pem(certificate, private_key)?);
    let mut cache = credential_cache()
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    // Another request may have parsed the same PEM pair while this thread was parsing; share
    // that cached instance instead of replacing it so all callers keep the same Arc.
    if let Some(existing) = cache.get(&key) {
        return Ok(existing.clone());
    }
    if cache.len() >= MAX_CACHED_CREDENTIALS {
        cache.clear();
    }
    cache.insert(key, credentials.clone());
    Ok(credentials)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn caches_signing_credentials_for_the_same_pem_pair_and_rejects_blank_inputs() {
        let identity = crate::test_support::idp();
        let first =
            cached_signing_credentials(&identity.certificate_pem, &identity.private_key_pem)
                .unwrap();
        let second =
            cached_signing_credentials(&identity.certificate_pem, &identity.private_key_pem)
                .unwrap();
        assert!(Arc::ptr_eq(&first, &second));
        assert!(cached_signing_credentials("", &identity.private_key_pem).is_err());
        let config = SamlProtocolConfig {
            signing_certificate: Some(identity.certificate_pem.clone()),
            signing_private_key: Some(identity.private_key_pem.clone()),
            ..SamlProtocolConfig::default()
        };
        let cached = SamlSigningCredentials::create_cached(&config).unwrap();
        assert!(Arc::ptr_eq(&first, &cached));
    }
}
