use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use cbc::cipher::block_padding::Pkcs7;
use cbc::cipher::{BlockEncryptMut, KeyIvInit};
use chrono::{DateTime, Duration, Utc};
use rand::RngCore;
use rsa::Oaep;
use sha1::Sha1;
use uuid::Uuid;

use brainid_application_saml::SamlProtocolConfig;
use brainid_communal::enums::app::{SamlNameIdFormat, SamlNameIdValueType};

use crate::constant::{
    AES256_CBC_URI, ATTRIBUTE_NAME_FORMAT_BASIC, BEARER_CONFIRMATION, DSIG_NS,
    ENCRYPTED_ELEMENT_TYPE, NO_AUTHN_CONTEXT, RSA_OAEP_URI, SAML_ASSERTION_NS, SAML_PROTOCOL_NS,
    STATUS_SUCCESS, XENC_NS,
};
use crate::credentials::{decode_private_key, load_certificate_der};
use crate::error::SamlAuthenticationException;
use crate::message::{SamlAuthnRequest, SamlResponse, format_instant};
use crate::urls::SamlEndpointUrls;
use crate::user::SamlUser;
use crate::xml_security::{
    certificate_public_key, escape_attribute_value, escape_text_value, sign_enveloped,
};

#[derive(Clone)]
pub struct SamlResponseOptions {
    pub acs_url: String,
    pub sp_entity_id: String,
    pub name_id_format: SamlNameIdFormat,
    pub name_id_value_type: SamlNameIdValueType,
    pub assertion_time_to_live: Duration,
    pub sign_assertion: bool,
    pub encrypt_assertion: bool,
    pub signing_certificate: Option<String>,
    pub signing_private_key: Option<String>,
    pub sp_encryption_certificate: Option<String>,
}

#[derive(Debug, Default, Clone, Copy)]
pub struct SamlResponseGenerator;

impl SamlResponseGenerator {
    pub fn new() -> Self {
        Self
    }

    pub fn generate(
        &self,
        config: &SamlProtocolConfig,
        user: &SamlUser,
        authn_request: &SamlAuthnRequest,
        session_id: &str,
        urls: &SamlEndpointUrls,
    ) -> Result<SamlResponse, SamlAuthenticationException> {
        let options = SamlResponseOptions {
            acs_url: config.acs_url.clone().unwrap_or_default(),
            sp_entity_id: config.sp_entity_id.clone().unwrap_or_default(),
            name_id_format: config
                .name_id_format
                .unwrap_or(SamlNameIdFormat::Unspecified),
            name_id_value_type: config
                .name_id_value_type
                .unwrap_or(SamlNameIdValueType::Username),
            assertion_time_to_live: config.assertion_time_to_live.unwrap_or_else(Duration::zero),
            sign_assertion: config.sign_assertion == Some(true),
            encrypt_assertion: config.encrypt_assertion == Some(true),
            signing_certificate: config.signing_certificate.clone(),
            signing_private_key: config.signing_private_key.clone(),
            sp_encryption_certificate: config.sp_encryption_certificate.clone(),
        };
        self.generate_with_options(
            &options,
            user,
            authn_request,
            session_id,
            &urls.entity_id(&config.app_code),
            Utc::now(),
        )
    }

    #[allow(clippy::too_many_arguments)]
    pub fn generate_with_options(
        &self,
        options: &SamlResponseOptions,
        user: &SamlUser,
        authn_request: &SamlAuthnRequest,
        session_id: &str,
        idp_entity_id: &str,
        now: DateTime<Utc>,
    ) -> Result<SamlResponse, SamlAuthenticationException> {
        if options.acs_url.trim().is_empty()
            || options
                .signing_certificate
                .as_deref()
                .is_none_or(|value| value.trim().is_empty())
            || options
                .signing_private_key
                .as_deref()
                .is_none_or(|value| value.trim().is_empty())
            || options.assertion_time_to_live.is_zero()
            || options.assertion_time_to_live < Duration::zero()
        {
            return Err(SamlAuthenticationException::invalid_config());
        }
        if options.encrypt_assertion
            && options
                .sp_encryption_certificate
                .as_deref()
                .is_none_or(|value| value.trim().is_empty())
        {
            return Err(SamlAuthenticationException::invalid_config());
        }
        let signing_certificate = options
            .signing_certificate
            .as_deref()
            .ok_or_else(SamlAuthenticationException::invalid_config)?;
        let signing_private_key = options
            .signing_private_key
            .as_deref()
            .ok_or_else(SamlAuthenticationException::invalid_config)?;
        let certificate_der = load_certificate_der(signing_certificate)
            .map_err(|_| SamlAuthenticationException::invalid_config())?;
        let private_key = decode_private_key(signing_private_key)
            .map_err(|_| SamlAuthenticationException::invalid_config())?;
        let name_id_value = user
            .name_id_value(options.name_id_value_type)
            .ok_or_else(SamlAuthenticationException::name_id_missing)?;
        let expires_at = now + options.assertion_time_to_live;
        let session_index = if session_id.trim().is_empty() {
            Uuid::new_v4().to_string()
        } else {
            session_id.to_string()
        };
        let request_id = authn_request
            .id
            .as_deref()
            .filter(|value| !value.trim().is_empty());
        let assertion_id = format!("_{}", Uuid::new_v4());
        let response_id = format!("_{}", Uuid::new_v4());
        let assertion_xml = build_assertion(
            idp_entity_id,
            &options.sp_entity_id,
            &options.acs_url,
            request_id,
            name_id_value,
            options.name_id_format.uri(),
            &session_index,
            now,
            expires_at,
            user,
            &assertion_id,
        );
        let assertion_content = if options.sign_assertion {
            let signed = sign_enveloped(
                &assertion_xml,
                &assertion_id,
                &certificate_der,
                &private_key,
            )
            .map_err(|_| SamlAuthenticationException::response_generation_failed())?;
            if options.encrypt_assertion {
                encrypt_assertion(&signed, options)
                    .map_err(|_| SamlAuthenticationException::response_generation_failed())?
            } else {
                signed
            }
        } else if options.encrypt_assertion {
            encrypt_assertion(&assertion_xml, options)
                .map_err(|_| SamlAuthenticationException::response_generation_failed())?
        } else {
            assertion_xml
        };
        let response_xml = build_response(
            idp_entity_id,
            &options.acs_url,
            request_id,
            now,
            &response_id,
            &assertion_content,
        );
        let final_xml = if options.sign_assertion {
            response_xml
        } else {
            sign_enveloped(&response_xml, &response_id, &certificate_der, &private_key)
                .map_err(|_| SamlAuthenticationException::response_generation_failed())?
        };
        Ok(SamlResponse {
            saml_response_base64: STANDARD.encode(final_xml.as_bytes()),
            acs_url: options.acs_url.clone(),
            relay_state: authn_request.relay_state.clone(),
        })
    }
}

#[allow(clippy::too_many_arguments)]
fn build_assertion(
    idp_entity_id: &str,
    sp_entity_id: &str,
    acs_url: &str,
    request_id: Option<&str>,
    name_id_value: &str,
    name_id_format: &str,
    session_index: &str,
    now: DateTime<Utc>,
    expires_at: DateTime<Utc>,
    user: &SamlUser,
    assertion_id: &str,
) -> String {
    let in_response_to = request_id
        .map(|value| format!(" InResponseTo=\"{}\"", escape_attribute_value(value)))
        .unwrap_or_default();
    let not_before = format_instant(now - Duration::seconds(30));
    let not_on_or_after = format_instant(expires_at);
    let issue_instant = format_instant(now);
    let mut attributes = Vec::new();
    for (name, value) in [
        ("userId", Some(user.id.as_str())),
        ("username", Some(user.username.as_str())),
        ("email", user.email.as_deref()),
        ("phone", user.phone.as_deref()),
        ("displayName", user.full_name.as_deref()),
        ("nickName", user.nick_name.as_deref()),
    ] {
        if let Some(value) = value.filter(|value| !value.trim().is_empty()) {
            attributes.push(format!(
                "<saml2:Attribute Name=\"{}\" NameFormat=\"{ATTRIBUTE_NAME_FORMAT_BASIC}\"><saml2:AttributeValue>{}</saml2:AttributeValue></saml2:Attribute>",
                escape_attribute_value(name),
                escape_text_value(value),
            ));
        }
    }
    format!(
        "<saml2:Assertion xmlns:saml2=\"{SAML_ASSERTION_NS}\" ID=\"{assertion_id}\" IssueInstant=\"{issue_instant}\" Version=\"2.0\"><saml2:Issuer>{issuer}</saml2:Issuer><saml2:Subject><saml2:NameID Format=\"{name_id_format}\">{name_id}</saml2:NameID><saml2:SubjectConfirmation Method=\"{BEARER_CONFIRMATION}\"><saml2:SubjectConfirmationData Recipient=\"{acs_url}\"{in_response_to} NotOnOrAfter=\"{not_on_or_after}\"></saml2:SubjectConfirmationData></saml2:SubjectConfirmation></saml2:Subject><saml2:Conditions NotBefore=\"{not_before}\" NotOnOrAfter=\"{not_on_or_after}\"><saml2:AudienceRestriction><saml2:Audience>{sp_entity_id}</saml2:Audience></saml2:AudienceRestriction></saml2:Conditions><saml2:AuthnStatement AuthnInstant=\"{issue_instant}\" SessionIndex=\"{session_index}\"><saml2:AuthnContext><saml2:AuthnContextClassRef>{NO_AUTHN_CONTEXT}</saml2:AuthnContextClassRef></saml2:AuthnContext></saml2:AuthnStatement><saml2:AttributeStatement>{attributes}</saml2:AttributeStatement></saml2:Assertion>",
        assertion_id = escape_attribute_value(assertion_id),
        issuer = escape_text_value(idp_entity_id),
        name_id_format = escape_attribute_value(name_id_format),
        name_id = escape_text_value(name_id_value),
        acs_url = escape_attribute_value(acs_url),
        sp_entity_id = escape_text_value(sp_entity_id),
        session_index = escape_attribute_value(session_index),
        attributes = attributes.join(""),
    )
}

fn build_response(
    idp_entity_id: &str,
    acs_url: &str,
    request_id: Option<&str>,
    now: DateTime<Utc>,
    response_id: &str,
    assertion_content: &str,
) -> String {
    let in_response_to = request_id
        .map(|value| format!(" InResponseTo=\"{}\"", escape_attribute_value(value)))
        .unwrap_or_default();
    format!(
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?><saml2p:Response xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" xmlns:saml2=\"{SAML_ASSERTION_NS}\" ID=\"{response_id}\" Version=\"2.0\" IssueInstant=\"{issue_instant}\" Destination=\"{acs_url}\"{in_response_to}><saml2:Issuer>{issuer}</saml2:Issuer><saml2p:Status><saml2p:StatusCode Value=\"{STATUS_SUCCESS}\"></saml2p:StatusCode></saml2p:Status>{assertion_content}</saml2p:Response>",
        response_id = escape_attribute_value(response_id),
        issue_instant = format_instant(now),
        acs_url = escape_attribute_value(acs_url),
        issuer = escape_text_value(idp_entity_id),
    )
}

fn encrypt_assertion(assertion_xml: &str, options: &SamlResponseOptions) -> Result<String, String> {
    let certificate = options
        .sp_encryption_certificate
        .as_deref()
        .ok_or_else(|| "missing encryption certificate".to_string())?;
    let certificate_der = load_certificate_der(certificate)?;
    let public_key = certificate_public_key(&certificate_der)?;
    let mut key = [0u8; 32];
    let mut iv = [0u8; 16];
    let mut rng = rand::rng();
    rng.fill_bytes(&mut key);
    rng.fill_bytes(&mut iv);
    let encrypted = cbc::Encryptor::<aes::Aes256>::new_from_slices(&key, &iv)
        .map_err(|error| error.to_string())?
        .encrypt_padded_vec_mut::<Pkcs7>(assertion_xml.as_bytes());
    let mut payload = iv.to_vec();
    payload.extend_from_slice(&encrypted);
    let encrypted_key = public_key
        .encrypt(&mut RsaRng, Oaep::new::<Sha1>(), &key)
        .map_err(|error| error.to_string())?;
    let certificate_base64 = STANDARD.encode(&certificate_der);
    Ok(format!(
        "<saml2:EncryptedAssertion xmlns:saml2=\"{SAML_ASSERTION_NS}\"><xenc:EncryptedData xmlns:xenc=\"{XENC_NS}\" Type=\"{ENCRYPTED_ELEMENT_TYPE}\"><xenc:EncryptionMethod Algorithm=\"{AES256_CBC_URI}\"></xenc:EncryptionMethod><ds:KeyInfo xmlns:ds=\"{DSIG_NS}\"><xenc:EncryptedKey><xenc:EncryptionMethod Algorithm=\"{RSA_OAEP_URI}\"></xenc:EncryptionMethod><ds:KeyInfo><ds:X509Data><ds:X509Certificate>{certificate_base64}</ds:X509Certificate></ds:X509Data></ds:KeyInfo><xenc:CipherData><xenc:CipherValue>{encrypted_key}</xenc:CipherValue></xenc:CipherData></xenc:EncryptedKey></ds:KeyInfo><xenc:CipherData><xenc:CipherValue>{ciphertext}</xenc:CipherValue></xenc:CipherData></xenc:EncryptedData></saml2:EncryptedAssertion>",
        encrypted_key = STANDARD.encode(encrypted_key),
        ciphertext = STANDARD.encode(payload),
    ))
}

struct RsaRng;

impl rsa::rand_core::RngCore for RsaRng {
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

impl rsa::rand_core::CryptoRng for RsaRng {}
