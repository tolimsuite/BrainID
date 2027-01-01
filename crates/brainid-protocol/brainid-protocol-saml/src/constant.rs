pub const SAML_PROTOCOL_CACHE_PREFIX: &str = "protocol:saml:";
pub const NO_AUTHN_CONTEXT: &str = "urn:oasis:names:tc:SAML:2.0:ac:classes:unspecified";
pub const BEARER_CONFIRMATION: &str = "urn:oasis:names:tc:SAML:2.0:cm:bearer";

pub const SAML_PROTOCOL_NS: &str = "urn:oasis:names:tc:SAML:2.0:protocol";
pub const SAML_ASSERTION_NS: &str = "urn:oasis:names:tc:SAML:2.0:assertion";
pub const SAML_METADATA_NS: &str = "urn:oasis:names:tc:SAML:2.0:metadata";
pub const DSIG_NS: &str = "http://www.w3.org/2000/09/xmldsig#";
pub const XENC_NS: &str = "http://www.w3.org/2001/04/xmlenc#";

pub const STATUS_SUCCESS: &str = "urn:oasis:names:tc:SAML:2.0:status:Success";
pub const STATUS_NO_PASSIVE: &str = "urn:oasis:names:tc:SAML:2.0:status:NoPassive";
pub const REDIRECT_BINDING: &str = "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect";
pub const POST_BINDING: &str = "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST";
pub const ATTRIBUTE_NAME_FORMAT_BASIC: &str = "urn:oasis:names:tc:SAML:2.0:attrname-format:basic";

pub const RSA_SHA256_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256";
pub const RSA_SHA384_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha384";
pub const RSA_SHA512_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha512";
pub const ECDSA_SHA256_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha256";
pub const ECDSA_SHA384_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha384";
pub const ECDSA_SHA512_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha512";
pub const SHA256_DIGEST_URI: &str = "http://www.w3.org/2001/04/xmlenc#sha256";
pub const SHA384_DIGEST_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#sha384";
pub const SHA512_DIGEST_URI: &str = "http://www.w3.org/2001/04/xmlenc#sha512";
pub const EXC_C14N_URI: &str = "http://www.w3.org/2001/10/xml-exc-c14n#";
pub const EXC_C14N_WITH_COMMENTS_URI: &str = "http://www.w3.org/2001/10/xml-exc-c14n#WithComments";
pub const ENVELOPED_SIGNATURE_URI: &str = "http://www.w3.org/2000/09/xmldsig#enveloped-signature";
pub const AES256_CBC_URI: &str = "http://www.w3.org/2001/04/xmlenc#aes256-cbc";
pub const RSA_OAEP_URI: &str = "http://www.w3.org/2001/09/xmldsig#rsa-oaep-mgf1p";
pub const ENCRYPTED_ELEMENT_TYPE: &str = "http://www.w3.org/2001/04/xmlenc#Element";

pub const MAX_PAST_SECONDS: i64 = 300;
pub const MAX_FUTURE_SECONDS: i64 = 60;
// A request stamped with the maximum future skew stays acceptable until IssueInstant + MAX_PAST_SECONDS.
pub const REPLAY_TTL_SECONDS: i64 = MAX_PAST_SECONDS + MAX_FUTURE_SECONDS + 60;
// POST bodies are capped at the request body limit; GET redirect messages are capped relative to their encoded size.
pub const MAX_MESSAGE_BYTES: u64 = 256 * 1024;
pub const MIN_REDIRECT_MESSAGE_BYTES: u64 = 64 * 1024;
pub const MAX_REDIRECT_MESSAGE_BYTES: u64 = 256 * 1024;
pub const REDIRECT_INFLATE_SIZE_MULTIPLIER: u64 = 8;

pub const MAX_XML_NODES: u32 = 20_000;
pub const MAX_XML_DEPTH: usize = 64;

/// Upper bound for a deflated redirect message, tied to the encoded request size so a small
/// query cannot expand into a multi-megabyte XML document.
pub fn redirect_message_limit(encoded_len: usize) -> u64 {
    (encoded_len as u64)
        .saturating_mul(REDIRECT_INFLATE_SIZE_MULTIPLIER)
        .clamp(MIN_REDIRECT_MESSAGE_BYTES, MAX_REDIRECT_MESSAGE_BYTES)
}
