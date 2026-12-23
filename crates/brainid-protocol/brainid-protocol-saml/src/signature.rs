use base64::Engine;
use base64::engine::general_purpose::STANDARD;

use brainid_application_saml::SamlProtocolConfig;

use crate::constant::MAX_MESSAGE_BYTES;
use crate::credentials::load_certificate_der;
use crate::error::SamlAuthenticationException;
use crate::request::SamlHttpRequest;
use crate::xml_security::{
    XmlSignatureAlgorithm, XmlSignatureError, certificate_public_key, has_xml_signature,
    validate_xml_signature, verify_signature_bytes,
};

fn has_text(value: Option<&str>) -> bool {
    value.is_some_and(|text| !text.trim().is_empty())
}

#[derive(Debug, Default, Clone, Copy)]
pub struct SamlSignatureValidator;

impl SamlSignatureValidator {
    pub fn new() -> Self {
        Self
    }

    pub fn validate_message(
        &self,
        request: &SamlHttpRequest,
        message_xml: &str,
        sp_signing_certificate: Option<&str>,
        require_signed_requests: bool,
        require_signature: bool,
    ) -> Result<(), SamlAuthenticationException> {
        let get_binding = request.method() == "GET";
        let signature_present = if get_binding {
            has_text(request.parameter("Signature")) || has_text(request.parameter("SigAlg"))
        } else {
            has_xml_signature(message_xml)
        };
        if !signature_present {
            if require_signature || require_signed_requests {
                return Err(SamlAuthenticationException::signature_required());
            }
            return Ok(());
        }
        let certificate = sp_signing_certificate
            .filter(|value| !value.trim().is_empty())
            .ok_or_else(SamlAuthenticationException::signing_certificate_missing)?;
        let certificate_der = load_certificate_der(certificate)
            .map_err(|_| SamlAuthenticationException::signing_certificate_invalid())?;
        if get_binding {
            self.validate_redirect_signature(request, &certificate_der)
        } else {
            self.validate_xml_signature(message_xml, &certificate_der)
        }
    }

    pub fn validate(
        &self,
        request: &SamlHttpRequest,
        message_xml: &str,
        config: &SamlProtocolConfig,
        require_signature: bool,
    ) -> Result<(), SamlAuthenticationException> {
        self.validate_message(
            request,
            message_xml,
            config.sp_signing_certificate.as_deref(),
            config.require_signed_requests == Some(true),
            require_signature,
        )
    }

    fn validate_redirect_signature(
        &self,
        request: &SamlHttpRequest,
        certificate_der: &[u8],
    ) -> Result<(), SamlAuthenticationException> {
        let signature_parameter = request.parameter("Signature");
        let signature_algorithm = request.parameter("SigAlg");
        if !has_text(signature_parameter) || !has_text(signature_algorithm) {
            return Err(SamlAuthenticationException::signature_invalid());
        }
        let signature_parameter = signature_parameter.unwrap_or_default();
        let signature_algorithm = signature_algorithm.unwrap_or_default();
        let algorithm = XmlSignatureAlgorithm::from_uri(signature_algorithm)
            .ok_or_else(SamlAuthenticationException::signature_algorithm_invalid)?;
        let signed_content = signed_query_content(request.query_string())?;
        let signature_bytes = STANDARD
            .decode(signature_parameter.trim())
            .map_err(|_| SamlAuthenticationException::signature_invalid())?;
        if signature_bytes.len() > MAX_MESSAGE_BYTES as usize {
            return Err(SamlAuthenticationException::signature_invalid());
        }
        let public_key = certificate_public_key(certificate_der)
            .map_err(|_| SamlAuthenticationException::signing_certificate_invalid())?;
        let valid = verify_signature_bytes(
            algorithm,
            &public_key,
            signed_content.as_bytes(),
            &signature_bytes,
        )
        .map_err(|_| SamlAuthenticationException::signature_invalid())?;
        if valid {
            Ok(())
        } else {
            Err(SamlAuthenticationException::signature_invalid())
        }
    }

    fn validate_xml_signature(
        &self,
        message_xml: &str,
        certificate_der: &[u8],
    ) -> Result<(), SamlAuthenticationException> {
        validate_xml_signature(message_xml, certificate_der).map_err(|error| match error {
            XmlSignatureError::AlgorithmInvalid => {
                SamlAuthenticationException::signature_algorithm_invalid()
            }
            XmlSignatureError::Missing
            | XmlSignatureError::Malformed
            | XmlSignatureError::SignatureInvalid => {
                SamlAuthenticationException::signature_invalid()
            }
        })
    }
}

fn signed_query_content(query: Option<&str>) -> Result<String, SamlAuthenticationException> {
    let query = query
        .filter(|value| !value.trim().is_empty())
        .ok_or_else(SamlAuthenticationException::signature_invalid)?;
    let mut retained = Vec::new();
    let mut removed = false;
    for part in query.split('&') {
        if part.starts_with("Signature=") {
            removed = true;
            continue;
        }
        retained.push(part);
    }
    if !removed {
        return Err(SamlAuthenticationException::signature_invalid());
    }
    Ok(retained.join("&"))
}
