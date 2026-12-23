use chrono::{DateTime, Utc};
use rsa::pkcs1v15::{Signature, VerifyingKey};
use rsa::signature::Verifier;
use rsa::{RsaPrivateKey, RsaPublicKey};
use sha2::Sha256;
use x509_parser::certificate::X509Certificate;

use crate::crypto::{self, CertificateInput, CryptoError, parse_x509, pem_encode};
use crate::exception::BrainIdException;
use crate::i18n::Messages;

pub const BEGIN_CERT: &str = "-----BEGIN CERTIFICATE-----\n";
pub const END_CERT: &str = "-----END CERTIFICATE-----";
pub const BEGIN_KEY: &str = "-----BEGIN RSA PRIVATE KEY-----\n";
pub const END_KEY: &str = "-----END RSA PRIVATE KEY-----";

const OID_COUNTRY: [u8; 3] = [0x55, 0x04, 0x06];
const OID_STATE: [u8; 3] = [0x55, 0x04, 0x08];
const OID_LOCALITY: [u8; 3] = [0x55, 0x04, 0x07];
const OID_ORGANIZATION: [u8; 3] = [0x55, 0x04, 0x0A];
const OID_ORGANIZATIONAL_UNIT: [u8; 3] = [0x55, 0x04, 0x0B];
const OID_COMMON_NAME: [u8; 3] = [0x55, 0x04, 0x03];

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Certificate {
    der: Vec<u8>,
}

impl Certificate {
    pub fn from_der(der: Vec<u8>) -> Result<Self, CryptoError> {
        parse_x509(&der)?;
        Ok(Self { der })
    }

    pub fn from_pem(pem: &str) -> Result<Self, CryptoError> {
        let der = crypto::parse_x509_pem(pem)?;
        Self::from_der(der)
    }

    pub fn der(&self) -> &[u8] {
        &self.der
    }

    pub fn parsed(&self) -> Result<X509Certificate<'_>, CryptoError> {
        parse_x509(&self.der)
    }

    pub fn to_pem(&self) -> String {
        pem_encode("CERTIFICATE", &self.der)
    }

    pub fn subject_common_name(&self) -> Result<Option<String>, CryptoError> {
        let certificate = self.parsed()?;
        Ok(certificate
            .subject()
            .iter_common_name()
            .next()
            .and_then(|attribute| attribute.as_str().ok())
            .map(str::to_string))
    }

    pub fn issuer_common_name(&self) -> Result<Option<String>, CryptoError> {
        let certificate = self.parsed()?;
        Ok(certificate
            .issuer()
            .iter_common_name()
            .next()
            .and_then(|attribute| attribute.as_str().ok())
            .map(str::to_string))
    }

    pub fn subject_name(&self) -> Result<String, CryptoError> {
        Ok(self.parsed()?.subject().to_string())
    }

    pub fn issuer_name(&self) -> Result<String, CryptoError> {
        Ok(self.parsed()?.issuer().to_string())
    }

    pub fn is_root(&self) -> Result<bool, CryptoError> {
        let certificate = self.parsed()?;
        Ok(certificate.subject().as_raw() == certificate.issuer().as_raw())
    }

    pub fn not_before(&self) -> Result<DateTime<Utc>, CryptoError> {
        let certificate = self.parsed()?;
        DateTime::from_timestamp(certificate.validity().not_before.timestamp(), 0)
            .ok_or_else(|| CryptoError::Certificate("validity out of range".to_string()))
    }

    pub fn not_after(&self) -> Result<DateTime<Utc>, CryptoError> {
        let certificate = self.parsed()?;
        DateTime::from_timestamp(certificate.validity().not_after.timestamp(), 0)
            .ok_or_else(|| CryptoError::Certificate("validity out of range".to_string()))
    }

    pub fn pin(&self) -> String {
        crypto::base64(&crypto::sha256(&self.der))
    }

    pub fn verify_signature_by(&self, public_key: &RsaPublicKey) -> Result<(), CryptoError> {
        let certificate = self.parsed()?;
        let verifying_key = VerifyingKey::<Sha256>::new(public_key.clone());
        let signature = Signature::try_from(certificate.signature_value.data.as_ref())
            .map_err(|error| CryptoError::Certificate(error.to_string()))?;
        verifying_key
            .verify(certificate.tbs_certificate.as_ref(), &signature)
            .map_err(|error| CryptoError::Certificate(error.to_string()))
    }
}

pub fn build_x500_principal(
    common_name: &str,
    organization: &str,
    locality: &str,
    state: &str,
    country: &str,
    organizational_unit: &str,
) -> Vec<u8> {
    let entries: [([u8; 3], &str); 6] = [
        (OID_COUNTRY, country),
        (OID_STATE, state),
        (OID_LOCALITY, locality),
        (OID_ORGANIZATION, organization),
        (OID_ORGANIZATIONAL_UNIT, organizational_unit),
        (OID_COMMON_NAME, common_name),
    ];
    let relative_names: Vec<Vec<u8>> = entries
        .iter()
        .map(|(oid, value)| {
            let attribute = crypto::der_sequence(&[
                &crypto::der_oid(oid),
                &crypto::der_tlv(0x0C, value.as_bytes()),
            ]);
            crypto::der_tlv(0x31, &attribute)
        })
        .collect();
    let references: Vec<&[u8]> = relative_names.iter().map(Vec::as_slice).collect();
    crypto::der_sequence(&references)
}

pub fn get_certificate(
    subject_der: &[u8],
    issuer_der: &[u8],
    serial: &[u8],
    not_before: DateTime<Utc>,
    not_after: DateTime<Utc>,
    public_key: &RsaPublicKey,
    private_key: &RsaPrivateKey,
) -> Result<String, BrainIdException> {
    let public_key_der = crypto::public_key_der(public_key)
        .map_err(|_| cert_exception("error.support.cert.generate_failed"))?;
    let input = CertificateInput {
        subject_der,
        issuer_der,
        serial,
        not_before,
        not_after,
        public_key_der: &public_key_der,
    };
    let der = crypto::generate_self_signed_certificate(&input, private_key)
        .map_err(|_| cert_exception("error.support.cert.generate_failed"))?;
    Ok(pem_encode("CERTIFICATE", &der))
}

pub fn read_private_key(
    private_key: &str,
    _password: &str,
) -> Result<RsaPrivateKey, BrainIdException> {
    let body = crypto::strip_pem_armor(private_key);
    crypto::load_rsa_private_key(&body)
        .map_err(|_| cert_exception("error.support.cert.read_private_key_failed"))
}

pub fn read_public_key(
    public_key: &str,
    _password: &str,
) -> Result<RsaPublicKey, BrainIdException> {
    let body = crypto::strip_pem_armor(public_key);
    crypto::load_rsa_public_key(&body)
        .map_err(|_| cert_exception("error.support.cert.read_public_key_failed"))
}

pub fn encode_pem_private_key(private_key: &RsaPrivateKey) -> Result<String, BrainIdException> {
    let der = crypto::private_key_der(private_key)
        .map_err(|_| cert_exception("error.support.cert.encode_failed"))?;
    Ok(pem_encode("PRIVATE KEY", &der))
}

pub fn encode_pem_public_key(public_key: &RsaPublicKey) -> Result<String, BrainIdException> {
    let der = crypto::public_key_der(public_key)
        .map_err(|_| cert_exception("error.support.cert.encode_failed"))?;
    Ok(pem_encode("PUBLIC KEY", &der))
}

pub fn key_cleanup(pem: &str) -> String {
    pem.replace(BEGIN_CERT, "")
        .replace(END_CERT, "")
        .replace(BEGIN_KEY, "")
        .replace(END_KEY, "")
        .replace('\n', "")
        .trim()
        .to_string()
}

pub fn load_cert_from_string(pem: &str) -> Result<Certificate, BrainIdException> {
    Certificate::from_pem(pem).map_err(|_| cert_exception("error.support.cert.unrecognized"))
}

pub fn load_cert_from_der(der: &[u8]) -> Result<Certificate, BrainIdException> {
    Certificate::from_der(der.to_vec())
        .map_err(|_| cert_exception("error.support.cert.unrecognized"))
}

pub fn get_subject_dn(certificate: &Certificate) -> Result<String, BrainIdException> {
    match certificate.subject_common_name() {
        Ok(Some(value)) => Ok(value),
        _ => Err(cert_exception("error.support.cert.unrecognized")),
    }
}

pub fn get_issuer_dn(certificate: &Certificate) -> Result<String, BrainIdException> {
    match certificate.issuer_common_name() {
        Ok(Some(value)) => Ok(value),
        _ => Err(cert_exception("error.support.cert.unrecognized")),
    }
}

pub fn get_not_after(certificate: &Certificate) -> Result<String, BrainIdException> {
    let value = certificate
        .not_after()
        .map_err(|error| BrainIdException::new(error.to_string()))?;
    Ok(value.to_rfc3339())
}

pub fn get_pin(certificate: &Certificate) -> String {
    certificate.pin()
}

pub fn is_root(certificate: &Certificate) -> Result<bool, BrainIdException> {
    certificate
        .is_root()
        .map_err(|error| BrainIdException::new(error.to_string()))
}

fn cert_exception(key: &str) -> BrainIdException {
    BrainIdException::new(Messages::get0(key))
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::crypto::{generate_rsa_key_pair, sha256};
    use chrono::Duration;

    #[test]
    fn generates_verifiable_self_signed_certificate() {
        let (private_key, public_key) = generate_rsa_key_pair(2048).unwrap();
        let name =
            build_x500_principal("app_test", "BrainID", "Jinan", "Shandong", "CN", "Identity");
        let not_before = Utc::now();
        let not_after = not_before + Duration::hours(24);
        let pem = get_certificate(
            &name,
            &name,
            &[1],
            not_before,
            not_after,
            &public_key,
            &private_key,
        )
        .unwrap();
        let certificate = load_cert_from_string(&pem).unwrap();
        certificate.verify_signature_by(&public_key).unwrap();
        assert_eq!(
            read_private_key(&encode_pem_private_key(&private_key).unwrap(), "").unwrap(),
            private_key
        );
        assert_eq!(
            read_public_key(&encode_pem_public_key(&public_key).unwrap(), "").unwrap(),
            public_key
        );
        assert_eq!(
            certificate.subject_name().unwrap(),
            certificate.issuer_name().unwrap()
        );
        assert!(certificate.subject_name().unwrap().contains("CN=app_test"));
        assert!(certificate.not_after().unwrap() > certificate.not_before().unwrap());
        assert!(is_root(&certificate).unwrap());
        assert_eq!(get_subject_dn(&certificate).unwrap(), "app_test");
        assert_eq!(get_issuer_dn(&certificate).unwrap(), "app_test");
        assert_eq!(
            certificate.pin(),
            crypto::base64(&sha256(certificate.der()))
        );
    }

    #[test]
    fn cleans_pem_armor() {
        let cleaned = key_cleanup("-----BEGIN CERTIFICATE-----\nabc\n-----END CERTIFICATE-----");
        assert_eq!(cleaned, "abc");
    }

    #[test]
    fn rejects_unrecognized_certificates() {
        let error = load_cert_from_string("not a certificate").unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.support.cert.unrecognized")
        );
    }
}
