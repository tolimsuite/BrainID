use std::fmt;

use brainid_support::i18n::Messages;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SamlAuthenticationException {
    code: String,
    message: String,
}

impl SamlAuthenticationException {
    pub fn new(code: impl Into<String>, message: impl Into<String>) -> Self {
        Self {
            code: code.into(),
            message: message.into(),
        }
    }

    fn from_key(code: &str, key: &str) -> Self {
        Self::new(code, Messages::get0(key))
    }

    pub fn code(&self) -> &str {
        &self.code
    }

    pub fn message(&self) -> &str {
        &self.message
    }

    pub fn invalid_request() -> Self {
        Self::from_key("INVALID_REQUEST", "error.protocol.saml.invalid_request")
    }

    pub fn invalid_config() -> Self {
        Self::from_key("INVALID_CONFIG", "error.protocol.saml.invalid_config")
    }

    pub fn request_decode_failed() -> Self {
        Self::from_key(
            "REQUEST_DECODE_FAILED",
            "error.protocol.saml.request_decode_failed",
        )
    }

    pub fn unsupported_method() -> Self {
        Self::from_key("INVALID_REQUEST", "error.protocol.saml.unsupported_method")
    }

    pub fn signature_required() -> Self {
        Self::from_key(
            "SIGNATURE_REQUIRED",
            "error.protocol.saml.signature_required",
        )
    }

    pub fn signing_certificate_missing() -> Self {
        Self::from_key(
            "SIGNING_CERTIFICATE_MISSING",
            "error.protocol.saml.signing_certificate_missing",
        )
    }

    pub fn signing_certificate_invalid() -> Self {
        Self::from_key(
            "SIGNING_CERTIFICATE_INVALID",
            "error.protocol.saml.signing_certificate_invalid",
        )
    }

    pub fn signature_algorithm_invalid() -> Self {
        Self::from_key(
            "SIGNATURE_ALGORITHM_INVALID",
            "error.protocol.saml.signature_algorithm_invalid",
        )
    }

    pub fn signature_invalid() -> Self {
        Self::from_key("SIGNATURE_INVALID", "error.protocol.saml.signature_invalid")
    }

    pub fn request_expired() -> Self {
        Self::from_key("REQUEST_EXPIRED", "error.protocol.saml.request_expired")
    }

    pub fn invalid_issuer() -> Self {
        Self::from_key("INVALID_ISSUER", "error.protocol.saml.invalid_issuer")
    }

    pub fn invalid_destination() -> Self {
        Self::from_key(
            "INVALID_DESTINATION",
            "error.protocol.saml.invalid_destination",
        )
    }

    pub fn invalid_acs() -> Self {
        Self::from_key("INVALID_ACS", "error.protocol.saml.invalid_acs")
    }

    pub fn replayed_request() -> Self {
        Self::from_key("REPLAYED_REQUEST", "error.protocol.saml.replayed_request")
    }

    pub fn name_id_missing() -> Self {
        Self::from_key(
            "NAME_ID_VALUE_MISSING",
            "error.protocol.saml.name_id_missing",
        )
    }

    pub fn slo_not_configured() -> Self {
        Self::from_key(
            "SLO_NOT_CONFIGURED",
            "error.protocol.saml.slo_not_configured",
        )
    }

    pub fn redirect_sign_failed() -> Self {
        Self::from_key(
            "REDIRECT_SIGN_FAILED",
            "error.protocol.saml.redirect_sign_failed",
        )
    }

    pub fn response_generation_failed() -> Self {
        Self::from_key(
            "RESPONSE_GENERATION_FAILED",
            "error.protocol.saml.response_generation_failed",
        )
    }

    pub fn logout_generation_failed() -> Self {
        Self::from_key(
            "LOGOUT_GENERATION_FAILED",
            "error.protocol.saml.logout_generation_failed",
        )
    }

    pub fn metadata_generation_failed() -> Self {
        Self::from_key(
            "METADATA_GENERATION_FAILED",
            "error.protocol.saml.metadata_generation_failed",
        )
    }

    pub fn unauthorized() -> Self {
        Self::from_key("UNAUTHORIZED", "error.protocol.saml.unauthorized")
    }

    pub fn context_unavailable() -> Self {
        Self::from_key(
            "CONTEXT_UNAVAILABLE",
            "error.protocol.saml.context_unavailable",
        )
    }

    pub fn initialization_failed() -> Self {
        Self::from_key(
            "INITIALIZATION_FAILED",
            "error.protocol.saml.initialization_failed",
        )
    }

    pub fn invalid_name_id() -> Self {
        Self::from_key("INVALID_NAME_ID", "error.protocol.saml.invalid_request")
    }
}

impl fmt::Display for SamlAuthenticationException {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(&self.message)
    }
}

impl std::error::Error for SamlAuthenticationException {}
