use std::sync::OnceLock;

use chrono::{Duration, Utc};
use rsa::RsaPrivateKey;

use brainid_support::crypto::{self, CertificateInput};

use crate::credentials::SigningCredentials;

pub struct TestIdentity {
    pub certificate_pem: String,
    pub private_key_pem: String,
    pub certificate_der: Vec<u8>,
    pub private_key: RsaPrivateKey,
}

static IDP: OnceLock<TestIdentity> = OnceLock::new();
static SP: OnceLock<TestIdentity> = OnceLock::new();

pub fn idp() -> &'static TestIdentity {
    IDP.get_or_init(|| generate_identity("idp"))
}

pub fn sp() -> &'static TestIdentity {
    SP.get_or_init(|| generate_identity("sp"))
}

pub fn sp_credentials() -> SigningCredentials {
    SigningCredentials::from_pem(&sp().certificate_pem, &sp().private_key_pem)
        .expect("SP credentials load")
}

fn der_tlv(tag: u8, value: &[u8]) -> Vec<u8> {
    let mut output = vec![tag];
    if value.len() < 0x80 {
        output.push(value.len() as u8);
    } else {
        let bytes = value.len().to_be_bytes();
        let first = bytes
            .iter()
            .position(|byte| *byte != 0)
            .unwrap_or(bytes.len() - 1);
        let significant = &bytes[first..];
        output.push(0x80 | significant.len() as u8);
        output.extend_from_slice(significant);
    }
    output.extend_from_slice(value);
    output
}

fn name_der(common_name: &str) -> Vec<u8> {
    let oid = der_tlv(0x06, &[0x55, 0x04, 0x03]);
    let value = der_tlv(0x0C, common_name.as_bytes());
    let mut attribute = oid;
    attribute.extend_from_slice(&value);
    let attribute = der_tlv(0x30, &attribute);
    let set = der_tlv(0x31, &attribute);
    der_tlv(0x30, &set)
}

fn generate_identity(common_name: &str) -> TestIdentity {
    let (private_key, public_key) =
        crypto::generate_rsa_key_pair(2048).expect("RSA key generation succeeds");
    let name = name_der(common_name);
    let public_key_der = crypto::public_key_der(&public_key).expect("public key DER");
    let input = CertificateInput {
        subject_der: &name,
        issuer_der: &name,
        serial: &[1],
        not_before: Utc::now() - Duration::days(1),
        not_after: Utc::now() + Duration::days(30),
        public_key_der: &public_key_der,
    };
    let certificate_der = crypto::generate_self_signed_certificate(&input, &private_key)
        .expect("certificate generation succeeds");
    let certificate_pem = crypto::pem_encode("CERTIFICATE", &certificate_der);
    let private_key_pem = crypto::pem_encode(
        "PRIVATE KEY",
        &crypto::private_key_der(&private_key).expect("private key DER"),
    );
    TestIdentity {
        certificate_pem,
        private_key_pem,
        certificate_der,
        private_key,
    }
}
