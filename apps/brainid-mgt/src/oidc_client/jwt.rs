use std::fmt;

use base64::Engine;
use base64::engine::general_purpose::{URL_SAFE, URL_SAFE_NO_PAD};
use brainid_protocol_oidc::logout::BACK_CHANNEL_LOGOUT_EVENT;
use brainid_support::crypto::constant_time_equals;
use chrono::{DateTime, Duration, Utc};
use rsa::pkcs1v15::{Signature, VerifyingKey};
use rsa::signature::Verifier;
use rsa::{BigUint, RsaPublicKey};
use serde::Deserialize;
use serde_json::Value;
use sha2::Sha256;

const CLOCK_SKEW_SECONDS: i64 = 60;

#[derive(Debug, Clone, Default, Deserialize)]
pub struct JsonWebKeySet {
    #[serde(default)]
    pub keys: Vec<JsonWebKey>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct JsonWebKey {
    pub kty: String,
    #[serde(default)]
    pub kid: Option<String>,
    #[serde(default)]
    pub n: Option<String>,
    #[serde(default)]
    pub e: Option<String>,
    #[serde(default)]
    pub alg: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum JwtVerificationError {
    Format,
    Algorithm,
    Key,
    Signature,
    Claims,
    Expired,
    Issuer,
    Audience,
    Nonce,
    LogoutEvent,
}

impl JwtVerificationError {
    pub fn code(&self) -> &'static str {
        match self {
            Self::Format => "invalid_id_token: malformed",
            Self::Algorithm => "invalid_id_token: unsupported_algorithm",
            Self::Key => "invalid_id_token: unknown_key",
            Self::Signature => "invalid_id_token: invalid_signature",
            Self::Claims => "invalid_id_token: invalid_claims",
            Self::Expired => "invalid_id_token: expired",
            Self::Issuer => "invalid_id_token: invalid_issuer",
            Self::Audience => "invalid_id_token: invalid_audience",
            Self::Nonce => "invalid_id_token: invalid_nonce",
            Self::LogoutEvent => "invalid_logout_token: invalid_event",
        }
    }
}

impl fmt::Display for JwtVerificationError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(self.code())
    }
}

impl std::error::Error for JwtVerificationError {}

#[derive(Debug, Clone)]
pub struct VerifiedJwt {
    pub header: Value,
    pub claims: Value,
}

#[derive(Debug, Clone, PartialEq)]
pub struct IdTokenClaims {
    pub issuer: String,
    pub subject: String,
    pub audiences: Vec<String>,
    pub nonce: String,
    pub session_id: Option<String>,
}

#[derive(Debug, Clone, PartialEq)]
pub struct LogoutTokenClaims {
    pub issuer: String,
    pub audiences: Vec<String>,
    pub subject: Option<String>,
    pub session_id: Option<String>,
}

pub fn verify_jwt(token: &str, jwks: &JsonWebKeySet) -> Result<VerifiedJwt, JwtVerificationError> {
    let mut parts = token.split('.');
    let (Some(header_part), Some(claims_part), Some(signature_part), None) =
        (parts.next(), parts.next(), parts.next(), parts.next())
    else {
        return Err(JwtVerificationError::Format);
    };
    if header_part.is_empty() || claims_part.is_empty() || signature_part.is_empty() {
        return Err(JwtVerificationError::Format);
    }
    let header: Value = decode_json(header_part).ok_or(JwtVerificationError::Format)?;
    if header.get("alg").and_then(Value::as_str) != Some("RS256") {
        return Err(JwtVerificationError::Algorithm);
    }
    let kid = header.get("kid").and_then(Value::as_str);
    let jwk = select_key(jwks, kid).ok_or(JwtVerificationError::Key)?;
    let public_key = public_key_from_jwk(jwk).ok_or(JwtVerificationError::Key)?;
    let signature_bytes =
        decode_base64url(signature_part).map_err(|_| JwtVerificationError::Signature)?;
    let signature = Signature::try_from(signature_bytes.as_slice())
        .map_err(|_| JwtVerificationError::Signature)?;
    let signing_input = format!("{header_part}.{claims_part}");
    let verifying_key = VerifyingKey::<Sha256>::new(public_key);
    verifying_key
        .verify(signing_input.as_bytes(), &signature)
        .map_err(|_| JwtVerificationError::Signature)?;
    let claims: Value = decode_json(claims_part).ok_or(JwtVerificationError::Claims)?;
    if !claims.is_object() {
        return Err(JwtVerificationError::Claims);
    }
    Ok(VerifiedJwt { header, claims })
}

pub fn validate_id_token(
    token: &str,
    jwks: &JsonWebKeySet,
    expected_issuer: &str,
    client_id: &str,
    expected_nonce: &str,
    now: DateTime<Utc>,
) -> Result<IdTokenClaims, JwtVerificationError> {
    let verified = verify_jwt(token, jwks)?;
    let claims = &verified.claims;
    let issuer = claims
        .get("iss")
        .and_then(Value::as_str)
        .ok_or(JwtVerificationError::Claims)?;
    if issuer.trim_end_matches('/') != expected_issuer.trim_end_matches('/') {
        return Err(JwtVerificationError::Issuer);
    }
    let audiences = audience_claims(claims).ok_or(JwtVerificationError::Claims)?;
    if !audiences.iter().any(|audience| audience == client_id) {
        return Err(JwtVerificationError::Audience);
    }
    if let Some(azp) = claims.get("azp").and_then(Value::as_str)
        && azp != client_id
    {
        return Err(JwtVerificationError::Audience);
    }
    let expires_at = claim_timestamp(claims, "exp").ok_or(JwtVerificationError::Claims)?;
    if expires_at + Duration::seconds(CLOCK_SKEW_SECONDS) < now {
        return Err(JwtVerificationError::Expired);
    }
    let issued_at = claim_timestamp(claims, "iat").ok_or(JwtVerificationError::Claims)?;
    if issued_at > now + Duration::seconds(CLOCK_SKEW_SECONDS) {
        return Err(JwtVerificationError::Claims);
    }
    if let Some(not_before) = claim_timestamp(claims, "nbf")
        && not_before > now + Duration::seconds(CLOCK_SKEW_SECONDS)
    {
        return Err(JwtVerificationError::Claims);
    }
    let nonce = claims
        .get("nonce")
        .and_then(Value::as_str)
        .ok_or(JwtVerificationError::Nonce)?;
    if !constant_time_equals(nonce.as_bytes(), expected_nonce.as_bytes()) {
        return Err(JwtVerificationError::Nonce);
    }
    let subject = claims
        .get("sub")
        .and_then(Value::as_str)
        .filter(|subject| !subject.trim().is_empty())
        .ok_or(JwtVerificationError::Claims)?;
    Ok(IdTokenClaims {
        issuer: issuer.to_string(),
        subject: subject.to_string(),
        audiences,
        nonce: nonce.to_string(),
        session_id: claims
            .get("sid")
            .and_then(Value::as_str)
            .filter(|sid| !sid.trim().is_empty())
            .map(str::to_string),
    })
}

pub fn validate_logout_token(
    token: &str,
    jwks: &JsonWebKeySet,
    expected_issuer: &str,
    client_id: &str,
    now: DateTime<Utc>,
) -> Result<LogoutTokenClaims, JwtVerificationError> {
    let verified = verify_jwt(token, jwks)?;
    if verified
        .header
        .get("typ")
        .and_then(Value::as_str)
        .is_some_and(|typ| typ != "logout+jwt")
    {
        return Err(JwtVerificationError::Claims);
    }
    let claims = &verified.claims;
    let issuer = claims
        .get("iss")
        .and_then(Value::as_str)
        .ok_or(JwtVerificationError::Claims)?;
    if issuer.trim_end_matches('/') != expected_issuer.trim_end_matches('/') {
        return Err(JwtVerificationError::Issuer);
    }
    let audiences = audience_claims(claims).ok_or(JwtVerificationError::Claims)?;
    if !audiences.iter().any(|audience| audience == client_id) {
        return Err(JwtVerificationError::Audience);
    }
    let issued_at = claim_timestamp(claims, "iat").ok_or(JwtVerificationError::Claims)?;
    if issued_at > now + Duration::seconds(CLOCK_SKEW_SECONDS) {
        return Err(JwtVerificationError::Claims);
    }
    if let Some(expires_at) = claim_timestamp(claims, "exp")
        && expires_at + Duration::seconds(CLOCK_SKEW_SECONDS) < now
    {
        return Err(JwtVerificationError::Expired);
    }
    if claims
        .get("jti")
        .and_then(Value::as_str)
        .is_none_or(|jti| jti.trim().is_empty())
    {
        return Err(JwtVerificationError::Claims);
    }
    if claims.get("nonce").is_some() {
        return Err(JwtVerificationError::Claims);
    }
    let events = claims
        .get("events")
        .and_then(Value::as_object)
        .and_then(|events| events.get(BACK_CHANNEL_LOGOUT_EVENT))
        .and_then(Value::as_object);
    if events.is_none() {
        return Err(JwtVerificationError::LogoutEvent);
    }
    let subject = claims
        .get("sub")
        .and_then(Value::as_str)
        .filter(|subject| !subject.trim().is_empty())
        .map(str::to_string);
    let session_id = claims
        .get("sid")
        .and_then(Value::as_str)
        .filter(|sid| !sid.trim().is_empty())
        .map(str::to_string);
    if subject.is_none() && session_id.is_none() {
        return Err(JwtVerificationError::Claims);
    }
    Ok(LogoutTokenClaims {
        issuer: issuer.to_string(),
        audiences,
        subject,
        session_id,
    })
}

fn select_key<'a>(jwks: &'a JsonWebKeySet, kid: Option<&str>) -> Option<&'a JsonWebKey> {
    match kid {
        Some(kid) => jwks
            .keys
            .iter()
            .find(|key| key.kty == "RSA" && key.kid.as_deref() == Some(kid)),
        None => {
            let mut rsa_keys = jwks.keys.iter().filter(|key| key.kty == "RSA");
            let first = rsa_keys.next()?;
            if rsa_keys.next().is_some() {
                None
            } else {
                Some(first)
            }
        }
    }
}

fn public_key_from_jwk(jwk: &JsonWebKey) -> Option<RsaPublicKey> {
    if jwk.kty != "RSA" {
        return None;
    }
    if jwk
        .alg
        .as_deref()
        .is_some_and(|algorithm| algorithm != "RS256")
    {
        return None;
    }
    let modulus = jwk
        .n
        .as_deref()
        .and_then(|value| decode_biguint(value).ok())?;
    let exponent = jwk
        .e
        .as_deref()
        .and_then(|value| decode_biguint(value).ok())?;
    RsaPublicKey::new(modulus, exponent).ok()
}

fn decode_biguint(value: &str) -> Result<BigUint, String> {
    let bytes = decode_base64url(value)?;
    Ok(BigUint::from_bytes_be(&bytes))
}

fn decode_base64url(value: &str) -> Result<Vec<u8>, String> {
    URL_SAFE_NO_PAD
        .decode(value)
        .or_else(|_| URL_SAFE.decode(value))
        .map_err(|error| error.to_string())
}

fn decode_json(value: &str) -> Option<Value> {
    let bytes = decode_base64url(value).ok()?;
    serde_json::from_slice(&bytes).ok()
}

fn audience_claims(claims: &Value) -> Option<Vec<String>> {
    match claims.get("aud")? {
        Value::String(audience) => Some(vec![audience.clone()]),
        Value::Array(audiences) => audiences
            .iter()
            .map(|audience| audience.as_str().map(str::to_string))
            .collect(),
        _ => None,
    }
}

fn claim_timestamp(claims: &Value, name: &str) -> Option<DateTime<Utc>> {
    let seconds = claims.get(name)?.as_i64()?;
    DateTime::from_timestamp(seconds, 0)
}
