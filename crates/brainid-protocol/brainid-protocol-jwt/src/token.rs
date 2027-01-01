use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use chrono::{DateTime, Duration, Utc};
use serde::Deserialize;
use serde_json::{Map, Value, json};

use brainid_support::crypto::{self, RsaPrivateKey, RsaPublicKey};
use brainid_support::i18n::Messages;

use crate::error::JwtAuthenticationException;

const RS256: &str = "RS256";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct IdToken {
    pub token_value: String,
    pub issued_at: DateTime<Utc>,
    pub expires_at: DateTime<Utc>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct IdTokenContext {
    pub issuer: String,
    pub subject: String,
    pub audience: String,
    pub session_id: String,
    pub id_token_time_to_live: Duration,
    pub private_key: String,
    pub nonce: Option<String>,
}

/// Mirrors `brainid_core::security::session_termination::hash_session_id` so the JWT `sid`
/// claim equals the logout notification `sid` value.
pub fn hash_session_id(session_id: &str) -> String {
    let bytes: Vec<u8> = session_id
        .chars()
        .map(|character| {
            if character.is_ascii() {
                character as u8
            } else {
                b'?'
            }
        })
        .collect();
    URL_SAFE_NO_PAD.encode(crypto::sha256(&bytes))
}

pub trait IdTokenGenerator: Send + Sync {
    fn generate(&self, context: &IdTokenContext) -> Result<IdToken, JwtAuthenticationException>;
}

#[derive(Debug, Default, Clone, Copy)]
pub struct JwtIdTokenGenerator;

impl IdTokenGenerator for JwtIdTokenGenerator {
    fn generate(&self, context: &IdTokenContext) -> Result<IdToken, JwtAuthenticationException> {
        let issued_at = Utc::now();
        let expires_at = issued_at
            .checked_add_signed(context.id_token_time_to_live)
            .ok_or_else(JwtAuthenticationException::generate_id_token)?;
        let private_key = decode_private_key(&context.private_key)
            .map_err(|_| JwtAuthenticationException::generate_id_token())?;
        let mut claims = json!({
            "iss": context.issuer,
            "sub": context.subject,
            "aud": context.audience,
            "iat": issued_at.timestamp(),
            "exp": expires_at.timestamp(),
            "jti": uuid::Uuid::new_v4().to_string(),
        });
        if !context.session_id.trim().is_empty()
            && let Some(claims) = claims.as_object_mut()
        {
            claims.insert(
                "sid".to_string(),
                Value::String(hash_session_id(&context.session_id)),
            );
        }
        if let Some(nonce) = context
            .nonce
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
            && let Some(claims) = claims.as_object_mut()
        {
            claims.insert("nonce".to_string(), Value::String(nonce.to_string()));
        }
        let header = URL_SAFE_NO_PAD.encode(
            serde_json::to_vec(&json!({ "alg": RS256 }))
                .map_err(|_| JwtAuthenticationException::generate_id_token())?,
        );
        let claims = URL_SAFE_NO_PAD.encode(
            serde_json::to_vec(&claims)
                .map_err(|_| JwtAuthenticationException::generate_id_token())?,
        );
        let signing_input = format!("{header}.{claims}");
        let signature = crypto::rsa_sign(
            crypto::RsaSignatureDigest::Sha256,
            &private_key,
            signing_input.as_bytes(),
        )
        .map_err(|_| JwtAuthenticationException::generate_id_token())?;
        let token_value = format!("{signing_input}.{}", URL_SAFE_NO_PAD.encode(signature));
        Ok(IdToken {
            token_value,
            issued_at,
            expires_at,
        })
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JwtClaims {
    issuer: Option<String>,
    subject: Option<String>,
    audience: Vec<String>,
    issued_at: Option<i64>,
    expiration_at: Option<i64>,
    additional: Map<String, Value>,
}

impl JwtClaims {
    pub fn issuer(&self) -> Option<&str> {
        self.issuer.as_deref()
    }

    pub fn subject(&self) -> Option<&str> {
        self.subject.as_deref()
    }

    pub fn audience(&self) -> &[String] {
        &self.audience
    }

    pub fn issue_time(&self) -> Option<DateTime<Utc>> {
        self.issued_at
            .and_then(|seconds| DateTime::from_timestamp(seconds, 0))
    }

    pub fn expiration_time(&self) -> Option<DateTime<Utc>> {
        self.expiration_at
            .and_then(|seconds| DateTime::from_timestamp(seconds, 0))
    }

    pub fn additional_claims(&self) -> &Map<String, Value> {
        &self.additional
    }
}

#[derive(Debug, Deserialize)]
#[serde(untagged)]
enum AudienceField {
    Single(String),
    Multiple(Vec<String>),
}

#[derive(Debug, Deserialize)]
struct RawJwtClaims {
    #[serde(default)]
    iss: Option<String>,
    #[serde(default)]
    sub: Option<String>,
    #[serde(default)]
    aud: Option<AudienceField>,
    #[serde(default)]
    iat: Option<i64>,
    #[serde(default)]
    exp: Option<i64>,
    #[serde(flatten)]
    additional: Map<String, Value>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum JwtTokenErrorKind {
    InvalidFormat,
    InvalidAlgorithm,
    InvalidKey,
    InvalidSignature,
    InvalidClaims,
    Expired,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JwtTokenError {
    kind: JwtTokenErrorKind,
    message: String,
}

impl JwtTokenError {
    fn new(kind: JwtTokenErrorKind) -> Self {
        tracing::info!("{}", Messages::get0("log.protocol.jwt.validation_failed"));
        Self {
            kind,
            message: Messages::get0("error.protocol.jwt.invalid_token"),
        }
    }

    pub fn kind(&self) -> JwtTokenErrorKind {
        self.kind
    }

    pub fn message(&self) -> &str {
        &self.message
    }
}

impl std::fmt::Display for JwtTokenError {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter.write_str(&self.message)
    }
}

impl std::error::Error for JwtTokenError {}

pub struct JwtUtils;

impl JwtUtils {
    pub fn parser_token(token: &str, public_key: &str) -> Result<JwtClaims, JwtTokenError> {
        let key = decode_public_key(public_key)
            .map_err(|_| JwtTokenError::new(JwtTokenErrorKind::InvalidKey))?;
        let mut parts = token.split('.');
        let Some(header_part) = parts.next() else {
            return Err(JwtTokenError::new(JwtTokenErrorKind::InvalidFormat));
        };
        let Some(claims_part) = parts.next() else {
            return Err(JwtTokenError::new(JwtTokenErrorKind::InvalidFormat));
        };
        let Some(signature_part) = parts.next() else {
            return Err(JwtTokenError::new(JwtTokenErrorKind::InvalidFormat));
        };
        if parts.next().is_some()
            || header_part.is_empty()
            || claims_part.is_empty()
            || signature_part.is_empty()
        {
            return Err(JwtTokenError::new(JwtTokenErrorKind::InvalidFormat));
        }
        let header: Value = decode_json_part(header_part)
            .map_err(|_| JwtTokenError::new(JwtTokenErrorKind::InvalidFormat))?;
        if header.get("alg").and_then(Value::as_str) != Some(RS256) {
            return Err(JwtTokenError::new(JwtTokenErrorKind::InvalidAlgorithm));
        }
        let signature_bytes = URL_SAFE_NO_PAD
            .decode(signature_part)
            .map_err(|_| JwtTokenError::new(JwtTokenErrorKind::InvalidSignature))?;
        let signing_input = format!("{header_part}.{claims_part}");
        let valid = crypto::rsa_verify(
            crypto::RsaSignatureDigest::Sha256,
            &key,
            signing_input.as_bytes(),
            &signature_bytes,
        )
        .map_err(|_| JwtTokenError::new(JwtTokenErrorKind::InvalidSignature))?;
        if !valid {
            return Err(JwtTokenError::new(JwtTokenErrorKind::InvalidSignature));
        }
        let raw: RawJwtClaims = decode_json_part(claims_part)
            .map_err(|_| JwtTokenError::new(JwtTokenErrorKind::InvalidClaims))?;
        let audience = match raw.aud {
            Some(AudienceField::Single(value)) => vec![value],
            Some(AudienceField::Multiple(values)) => values,
            None => Vec::new(),
        };
        let claims = JwtClaims {
            issuer: raw.iss,
            subject: raw.sub,
            audience,
            issued_at: raw.iat,
            expiration_at: raw.exp,
            additional: raw.additional,
        };
        if raw.exp.is_some() && claims.expiration_time().is_none() {
            return Err(JwtTokenError::new(JwtTokenErrorKind::InvalidClaims));
        }
        if let Some(expires_at) = claims.expiration_time()
            && expires_at < Utc::now()
        {
            return Err(JwtTokenError::new(JwtTokenErrorKind::Expired));
        }
        Ok(claims)
    }
}

fn decode_json_part<T: for<'de> Deserialize<'de>>(part: &str) -> Result<T, String> {
    let bytes = URL_SAFE_NO_PAD
        .decode(part)
        .map_err(|error| error.to_string())?;
    serde_json::from_slice(&bytes).map_err(|error| error.to_string())
}

fn decode_key_bytes(pem: &str) -> Result<Vec<u8>, String> {
    let stripped = brainid_support::crypto::strip_pem_armor(pem);
    brainid_support::crypto::decode_base64(&stripped).map_err(|error| error.to_string())
}

pub(crate) fn decode_private_key(pem: &str) -> Result<RsaPrivateKey, String> {
    let bytes = decode_key_bytes(pem)?;
    crypto::rsa_private_key_from_der(&bytes).map_err(|error| error.to_string())
}

pub(crate) fn decode_public_key(pem: &str) -> Result<RsaPublicKey, String> {
    let bytes = decode_key_bytes(pem)?;
    crypto::rsa_public_key_from_der(&bytes).map_err(|error| error.to_string())
}
