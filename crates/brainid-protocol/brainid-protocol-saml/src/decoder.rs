use std::sync::Arc;

use base64::Engine;
use base64::engine::general_purpose::STANDARD;

use brainid_application_saml::SamlProtocolConfig;

use crate::constant::{
    MAX_FUTURE_SECONDS, MAX_MESSAGE_BYTES, MAX_PAST_SECONDS, redirect_message_limit,
};
use crate::error::SamlAuthenticationException;
use crate::message::{
    SamlAuthnRequest, SamlLogoutRequest, SamlLogoutResponse, parse_authn_request,
    parse_logout_request, parse_logout_response,
};
use crate::redirect::inflate_and_base64_decode;
use crate::replay::SamlReplayCache;
use crate::request::SamlHttpRequest;
use crate::signature::SamlSignatureValidator;
use crate::urls::SamlEndpointUrls;

fn has_text(value: Option<&str>) -> bool {
    value.is_some_and(|text| !text.trim().is_empty())
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DecodedSamlMessage {
    pub xml: String,
    pub relay_state: Option<String>,
}

#[derive(Debug, Default, Clone, Copy)]
pub struct SamlMessageDecoder;

impl SamlMessageDecoder {
    pub fn new() -> Self {
        Self
    }

    pub fn decode(
        &self,
        request: &SamlHttpRequest,
    ) -> Result<DecodedSamlMessage, SamlAuthenticationException> {
        let method = request.method();
        if method != "GET" && method != "POST" {
            return Err(SamlAuthenticationException::unsupported_method());
        }
        let encoded = request
            .parameter("SAMLRequest")
            .filter(|value| !value.trim().is_empty())
            .or_else(|| {
                request
                    .parameter("SAMLResponse")
                    .filter(|value| !value.trim().is_empty())
            })
            .ok_or_else(SamlAuthenticationException::request_decode_failed)?;
        let xml = if method == "GET" {
            inflate_and_base64_decode(encoded, redirect_message_limit(encoded.len()))
        } else {
            decode_post_body(encoded)
        }
        .map_err(|_| SamlAuthenticationException::request_decode_failed())?;
        let relay_state = request
            .parameter("RelayState")
            .filter(|value| !value.is_empty())
            .map(str::to_string);
        Ok(DecodedSamlMessage { xml, relay_state })
    }
}

fn decode_post_body(encoded: &str) -> Result<String, String> {
    let encoded = encoded.trim();
    let max_encoded_bytes = MAX_MESSAGE_BYTES
        .saturating_mul(4)
        .saturating_div(3)
        .saturating_add(8);
    if encoded.len() as u64 > max_encoded_bytes {
        return Err("encoded SAML message exceeds size limit".to_string());
    }
    let bytes = STANDARD
        .decode(encoded)
        .map_err(|error| error.to_string())?;
    if bytes.len() as u64 > MAX_MESSAGE_BYTES {
        return Err("decoded SAML message exceeds size limit".to_string());
    }
    String::from_utf8(bytes).map_err(|error| error.to_string())
}

pub struct SamlAuthnRequestDecoder {
    message_decoder: SamlMessageDecoder,
    signature_validator: SamlSignatureValidator,
}

impl Default for SamlAuthnRequestDecoder {
    fn default() -> Self {
        Self::new()
    }
}

impl SamlAuthnRequestDecoder {
    pub fn new() -> Self {
        Self {
            message_decoder: SamlMessageDecoder::new(),
            signature_validator: SamlSignatureValidator::new(),
        }
    }

    pub fn decode(
        &self,
        request: &SamlHttpRequest,
        config: &SamlProtocolConfig,
    ) -> Result<SamlAuthnRequest, SamlAuthenticationException> {
        self.decode_with_policy(
            request,
            config.sp_signing_certificate.as_deref(),
            config.require_signed_requests == Some(true),
        )
    }

    pub fn decode_with_policy(
        &self,
        request: &SamlHttpRequest,
        sp_signing_certificate: Option<&str>,
        require_signed_requests: bool,
    ) -> Result<SamlAuthnRequest, SamlAuthenticationException> {
        let decoded = self.message_decoder.decode(request)?;
        let authn_request = parse_authn_request(&decoded.xml, decoded.relay_state)?;
        self.signature_validator.validate_message(
            request,
            &decoded.xml,
            sp_signing_certificate,
            require_signed_requests,
            false,
        )?;
        Ok(authn_request)
    }
}

pub struct SamlLogoutMessageDecoder {
    message_decoder: SamlMessageDecoder,
    signature_validator: SamlSignatureValidator,
    replay_cache: Arc<dyn SamlReplayCache>,
}

impl SamlLogoutMessageDecoder {
    pub fn new(replay_cache: Arc<dyn SamlReplayCache>) -> Self {
        Self {
            message_decoder: SamlMessageDecoder::new(),
            signature_validator: SamlSignatureValidator::new(),
            replay_cache,
        }
    }

    #[allow(clippy::too_many_arguments)]
    pub fn decode_logout_request(
        &self,
        request: &SamlHttpRequest,
        config: &SamlProtocolConfig,
        urls: &SamlEndpointUrls,
    ) -> Result<SamlLogoutRequest, SamlAuthenticationException> {
        self.decode_logout_request_with_policy(
            request,
            &config.app_id,
            config.sp_entity_id.as_deref().unwrap_or_default(),
            &urls.slo_url(&config.app_code),
            config.sp_signing_certificate.as_deref(),
            config.require_signed_requests == Some(true),
        )
    }

    #[allow(clippy::too_many_arguments)]
    pub fn decode_logout_request_with_policy(
        &self,
        request: &SamlHttpRequest,
        app_id: &str,
        sp_entity_id: &str,
        expected_destination: &str,
        sp_signing_certificate: Option<&str>,
        require_signed_requests: bool,
    ) -> Result<SamlLogoutRequest, SamlAuthenticationException> {
        let decoded = self.message_decoder.decode(request)?;
        let parsed = parse_logout_request(&decoded.xml)?;
        validate_basics(
            parsed.id.as_deref(),
            parsed.issuer.as_deref(),
            parsed.issue_instant,
            parsed.destination.as_deref(),
            sp_entity_id,
            expected_destination,
        )?;
        self.signature_validator.validate_message(
            request,
            &decoded.xml,
            sp_signing_certificate,
            require_signed_requests,
            true,
        )?;
        let id = parsed.id.unwrap_or_default();
        if !self
            .replay_cache
            .mark_processed(app_id, &format!("logout:{id}"))
        {
            return Err(SamlAuthenticationException::replayed_request());
        }
        Ok(SamlLogoutRequest {
            id,
            issuer: parsed.issuer.unwrap_or_default(),
            name_id: parsed.name_id,
            relay_state: decoded.relay_state,
            issue_instant: parsed
                .issue_instant
                .ok_or_else(SamlAuthenticationException::invalid_request)?,
        })
    }

    pub fn decode_logout_response(
        &self,
        request: &SamlHttpRequest,
        config: &SamlProtocolConfig,
        urls: &SamlEndpointUrls,
    ) -> Result<SamlLogoutResponse, SamlAuthenticationException> {
        self.decode_logout_response_with_policy(
            request,
            config.sp_entity_id.as_deref().unwrap_or_default(),
            &urls.slo_url(&config.app_code),
            config.sp_signing_certificate.as_deref(),
            config.require_signed_requests == Some(true),
        )
    }

    pub fn decode_logout_response_with_policy(
        &self,
        request: &SamlHttpRequest,
        sp_entity_id: &str,
        expected_destination: &str,
        sp_signing_certificate: Option<&str>,
        require_signed_requests: bool,
    ) -> Result<SamlLogoutResponse, SamlAuthenticationException> {
        let decoded = self.message_decoder.decode(request)?;
        let parsed = parse_logout_response(&decoded.xml)?;
        validate_basics(
            parsed.id.as_deref(),
            parsed.issuer.as_deref(),
            parsed.issue_instant,
            parsed.destination.as_deref(),
            sp_entity_id,
            expected_destination,
        )?;
        self.signature_validator.validate_message(
            request,
            &decoded.xml,
            sp_signing_certificate,
            require_signed_requests,
            false,
        )?;
        Ok(SamlLogoutResponse {
            id: parsed.id.unwrap_or_default(),
            issuer: parsed.issuer.unwrap_or_default(),
            relay_state: decoded.relay_state,
            issue_instant: parsed
                .issue_instant
                .ok_or_else(SamlAuthenticationException::invalid_request)?,
        })
    }
}

fn validate_basics(
    id: Option<&str>,
    issuer: Option<&str>,
    issue_instant: Option<chrono::DateTime<chrono::Utc>>,
    destination: Option<&str>,
    sp_entity_id: &str,
    expected_destination: &str,
) -> Result<(), SamlAuthenticationException> {
    let issue_instant = issue_instant.ok_or_else(SamlAuthenticationException::invalid_request)?;
    if !has_text(id) || !has_text(issuer) || issuer != Some(sp_entity_id) {
        return Err(SamlAuthenticationException::invalid_request());
    }
    let now = chrono::Utc::now();
    if issue_instant < now - chrono::Duration::seconds(MAX_PAST_SECONDS)
        || issue_instant > now + chrono::Duration::seconds(MAX_FUTURE_SECONDS)
    {
        return Err(SamlAuthenticationException::request_expired());
    }
    if has_text(destination)
        && has_text(Some(expected_destination))
        && destination != Some(expected_destination)
    {
        return Err(SamlAuthenticationException::invalid_destination());
    }
    Ok(())
}
