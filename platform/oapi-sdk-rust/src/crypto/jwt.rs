use base64::Engine;
use rsa::RsaPublicKey;
use serde_json::{Map, Value};

use crate::crypto::keys::{decode_base64url, verify_rs256};
use crate::error::BrainIDError;

pub const BACKCHANNEL_LOGOUT_EVENT: &str = "http://schemas.openid.net/event/backchannel-logout";

pub(crate) fn is_three_segment_jwt(token: &str) -> bool {
    token.split('.').count() == 3
}

#[derive(Debug, Clone)]
pub(crate) struct ParsedJwt {
    pub header: Map<String, Value>,
    pub payload: Map<String, Value>,
    pub signing_input: String,
    pub signature: Vec<u8>,
}

/// Parse and structurally validate a three-part RS256 JWT without verifying its signature.
pub(crate) fn parse_jwt(token: &str) -> Result<ParsedJwt, BrainIDError> {
    let mut parts = token.split('.');
    let (Some(header_part), Some(payload_part), Some(signature_part), None) =
        (parts.next(), parts.next(), parts.next(), parts.next())
    else {
        return Err(BrainIDError::InvalidToken("malformed JWT".to_string()));
    };
    if header_part.is_empty() || payload_part.is_empty() || signature_part.is_empty() {
        return Err(BrainIDError::InvalidToken("malformed JWT".to_string()));
    }
    let header_value = decode_json_part(header_part)?;
    let payload_value = decode_json_part(payload_part)?;
    let Value::Object(header) = header_value else {
        return Err(BrainIDError::InvalidToken(
            "JWT header is not an object".to_string(),
        ));
    };
    let Value::Object(payload) = payload_value else {
        return Err(BrainIDError::InvalidToken(
            "JWT payload is not an object".to_string(),
        ));
    };
    let header_alg = header.get("alg").and_then(Value::as_str);
    if header_alg != Some("RS256") {
        return Err(BrainIDError::InvalidToken(
            "unsupported JWT algorithm".to_string(),
        ));
    }
    let signature = decode_base64url(signature_part)
        .ok_or_else(|| BrainIDError::InvalidToken("invalid JWT signature encoding".to_string()))?;
    if signature.is_empty() {
        return Err(BrainIDError::InvalidToken(
            "empty JWT signature".to_string(),
        ));
    }
    Ok(ParsedJwt {
        header,
        payload,
        signing_input: format!("{header_part}.{payload_part}"),
        signature,
    })
}

fn decode_json_part(part: &str) -> Result<Value, BrainIDError> {
    let bytes = decode_base64url(part)
        .ok_or_else(|| BrainIDError::InvalidToken("invalid JWT encoding".to_string()))?;
    serde_json::from_slice(&bytes)
        .map_err(|_| BrainIDError::InvalidToken("invalid JWT JSON".to_string()))
}

pub(crate) fn verify_jwt_with_key(parsed: &ParsedJwt, public_key: &RsaPublicKey) -> bool {
    verify_rs256(
        public_key,
        parsed.signing_input.as_bytes(),
        &parsed.signature,
    )
}

/// Encode and sign an RS256 JWT (used by tests/helpers when generating tokens).
#[allow(dead_code)]
pub(crate) fn sign_jwt_rs256(
    private_key: &rsa::RsaPrivateKey,
    header: &Value,
    claims: &Value,
) -> Result<String, String> {
    let header_b64 = base64::engine::general_purpose::URL_SAFE_NO_PAD
        .encode(serde_json::to_vec(header).map_err(|error| error.to_string())?);
    let claims_b64 = base64::engine::general_purpose::URL_SAFE_NO_PAD
        .encode(serde_json::to_vec(claims).map_err(|error| error.to_string())?);
    let signing_input = format!("{header_b64}.{claims_b64}");
    let signature = crate::crypto::keys::sign_rsa_sha256(private_key, signing_input.as_bytes())?;
    Ok(format!(
        "{signing_input}.{}",
        base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(signature)
    ))
}
