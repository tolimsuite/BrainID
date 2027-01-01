use std::io::{Read, Write};

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use flate2::Compression;
use flate2::read::DeflateDecoder;
use flate2::write::DeflateEncoder;

use crate::constant::RSA_SHA256_URI;
use crate::credentials::SigningCredentials;
use crate::error::SamlAuthenticationException;
use crate::xml_security::XmlSignatureAlgorithm;

pub struct SamlRedirectBinding;

impl SamlRedirectBinding {
    pub fn encode_signed_redirect(
        endpoint: &str,
        parameter_name: &str,
        xml: &str,
        relay_state: Option<&str>,
        credential: &SigningCredentials,
    ) -> Result<String, SamlAuthenticationException> {
        let encoded_message = deflate_and_base64(xml)
            .map_err(|_| SamlAuthenticationException::redirect_sign_failed())?;
        let mut signed_query = format!("{}={}", parameter_name, form_url_encode(&encoded_message));
        if let Some(relay_state) = relay_state {
            signed_query.push_str("&RelayState=");
            signed_query.push_str(&form_url_encode(relay_state));
        }
        signed_query.push_str("&SigAlg=");
        signed_query.push_str(&form_url_encode(RSA_SHA256_URI));
        let signature = credential
            .sign(XmlSignatureAlgorithm::RsaSha256, signed_query.as_bytes())
            .map_err(|_| SamlAuthenticationException::redirect_sign_failed())?;
        let encoded_signature = form_url_encode(&STANDARD.encode(signature));
        let separator = if endpoint.contains('?') { '&' } else { '?' };
        Ok(format!(
            "{endpoint}{separator}{signed_query}&Signature={encoded_signature}"
        ))
    }
}

pub fn deflate_and_base64(xml: &str) -> Result<String, String> {
    let mut encoder = DeflateEncoder::new(Vec::new(), Compression::default());
    encoder
        .write_all(xml.as_bytes())
        .map_err(|error| error.to_string())?;
    let compressed = encoder.finish().map_err(|error| error.to_string())?;
    Ok(STANDARD.encode(compressed))
}

pub fn inflate_and_base64_decode(encoded: &str, max_bytes: u64) -> Result<String, String> {
    let compressed = STANDARD
        .decode(encoded.trim())
        .map_err(|error| error.to_string())?;
    if compressed.len() as u64 > max_bytes {
        return Err("compressed SAML message exceeds size limit".to_string());
    }
    let decoder = DeflateDecoder::new(compressed.as_slice());
    let mut output = Vec::new();
    decoder
        .take(max_bytes.saturating_add(1))
        .read_to_end(&mut output)
        .map_err(|error| error.to_string())?;
    if output.len() as u64 > max_bytes {
        return Err("decompressed SAML message exceeds size limit".to_string());
    }
    String::from_utf8(output).map_err(|error| error.to_string())
}

pub fn form_url_encode(value: &str) -> String {
    url::form_urlencoded::byte_serialize(value.as_bytes()).collect()
}
