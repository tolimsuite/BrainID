use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use brainid_application_saml::SamlProtocolConfig;
use rsa::RsaPrivateKey;
use rsa::pkcs1::DecodeRsaPrivateKey;
use rsa::pkcs8::DecodePrivateKey;

use crate::error::SamlAuthenticationException;
use crate::xml_security::{XmlSignatureAlgorithm, certificate_public_key};
use rsa::RsaPublicKey;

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
    let der =
        brainid_support::crypto::parse_x509_pem(certificate).map_err(|error| error.to_string())?;
    brainid_support::crypto::parse_x509(&der).map_err(|error| error.to_string())?;
    Ok(der)
}

pub(crate) fn decode_private_key(pem: &str) -> Result<RsaPrivateKey, String> {
    let stripped = brainid_support::crypto::strip_pem_armor(pem);
    let bytes =
        brainid_support::crypto::decode_base64(&stripped).map_err(|error| error.to_string())?;
    RsaPrivateKey::from_pkcs8_der(&bytes)
        .or_else(|_| RsaPrivateKey::from_pkcs1_der(&bytes))
        .map_err(|error| error.to_string())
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
}
