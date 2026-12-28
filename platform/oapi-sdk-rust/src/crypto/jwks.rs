use std::collections::HashMap;
use std::sync::{Arc, Mutex};

use reqwest::header::ACCEPT;
use rsa::{BigUint, RsaPublicKey};
use serde_json::Value;

use crate::crypto::jwt::ParsedJwt;
use crate::crypto::keys::{decode_base64url, verify_rs256};
use crate::error::BrainIDError;

#[derive(Debug, Clone)]
pub(crate) struct RsaJwk {
    pub kid: Option<String>,
    pub key: RsaPublicKey,
}

/// Parse a JWKS document (`{"keys":[...]}`) or a single JWK object.
/// Only RSA keys are accepted.
pub(crate) fn parse_jwks(value: &Value) -> Vec<RsaJwk> {
    let entries: Vec<&Value> = match value.get("keys") {
        Some(Value::Array(items)) => items.iter().collect(),
        Some(_) => Vec::new(),
        None => vec![value],
    };
    entries.into_iter().filter_map(parse_jwk).collect()
}

fn parse_jwk(value: &Value) -> Option<RsaJwk> {
    let object = value.as_object()?;
    if object.get("kty").and_then(Value::as_str) != Some("RSA") {
        return None;
    }
    if let Some(alg) = object.get("alg").and_then(Value::as_str) {
        if alg != "RS256" {
            return None;
        }
    }
    let kid = match object.get("kid") {
        None | Some(Value::Null) => None,
        Some(Value::String(kid)) => Some(kid.clone()),
        Some(_) => return None,
    };
    let modulus = object
        .get("n")
        .and_then(Value::as_str)
        .and_then(decode_base64url)?;
    let exponent = object
        .get("e")
        .and_then(Value::as_str)
        .and_then(decode_base64url)?;
    if modulus.is_empty() || exponent.is_empty() {
        return None;
    }
    let key = RsaPublicKey::new(
        BigUint::from_bytes_be(&modulus),
        BigUint::from_bytes_be(&exponent),
    )
    .ok()?;
    Some(RsaJwk { kid, key })
}

struct CachedJwks {
    fetched_at: u64,
    keys: Vec<RsaJwk>,
}

/// Thread-safe JWKS cache keyed by JWKS URI.
#[derive(Clone)]
pub(crate) struct JwksCache {
    entries: Arc<Mutex<HashMap<String, CachedJwks>>>,
    ttl_seconds: u64,
    http: reqwest::Client,
}

impl JwksCache {
    pub fn new(http: reqwest::Client, ttl_seconds: u64) -> Self {
        Self {
            entries: Arc::new(Mutex::new(HashMap::new())),
            ttl_seconds,
            http,
        }
    }

    fn cached_keys(&self, jwks_uri: &str, now: u64) -> Result<Option<Vec<RsaJwk>>, BrainIDError> {
        let guard = self
            .entries
            .lock()
            .map_err(|_| BrainIDError::ServerError("JWKS cache lock poisoned".to_string()))?;
        let Some(entry) = guard.get(jwks_uri) else {
            return Ok(None);
        };
        let fresh = now < entry.fetched_at.saturating_add(self.ttl_seconds);
        let fresh = fresh || now < entry.fetched_at;
        if fresh {
            Ok(Some(entry.keys.clone()))
        } else {
            Ok(None)
        }
    }

    fn store_keys(&self, jwks_uri: &str, now: u64, keys: Vec<RsaJwk>) -> Result<(), BrainIDError> {
        let mut guard = self
            .entries
            .lock()
            .map_err(|_| BrainIDError::ServerError("JWKS cache lock poisoned".to_string()))?;
        guard.insert(
            jwks_uri.to_string(),
            CachedJwks {
                fetched_at: now,
                keys,
            },
        );
        Ok(())
    }

    pub async fn get_keys(
        &self,
        jwks_uri: &str,
        force_refresh: bool,
        now: u64,
    ) -> Result<Vec<RsaJwk>, BrainIDError> {
        if !force_refresh {
            if let Some(keys) = self.cached_keys(jwks_uri, now)? {
                return Ok(keys);
            }
        }
        let keys = self.fetch_keys(jwks_uri).await?;
        self.store_keys(jwks_uri, now, keys.clone())?;
        Ok(keys)
    }

    async fn fetch_keys(&self, jwks_uri: &str) -> Result<Vec<RsaJwk>, BrainIDError> {
        let response = self
            .http
            .get(jwks_uri)
            .header(ACCEPT, "application/json")
            .send()
            .await
            .map_err(|error| {
                BrainIDError::ServerError(format!("JWKS request failed: {error}"))
            })?;
        let status = response.status();
        if !status.is_success() {
            return Err(BrainIDError::ServerError(format!(
                "JWKS endpoint returned HTTP {}",
                status.as_u16()
            )));
        }
        let body = response
            .bytes()
            .await
            .map_err(|error| BrainIDError::ServerError(format!("JWKS read failed: {error}")))?;
        let value: Value = serde_json::from_slice(&body)
            .map_err(|_| BrainIDError::ServerError("JWKS response is not valid JSON".to_string()))?;
        Ok(parse_jwks(&value))
    }
}

/// Verify a parsed JWT using a cached JWKS; refreshes the JWKS once on kid/signature mismatch.
pub(crate) async fn verify_jwt_signature_cached(
    cache: &JwksCache,
    jwks_uri: &str,
    parsed: &ParsedJwt,
    now: u64,
) -> Result<(), BrainIDError> {
    let kid = match parsed.header.get("kid") {
        None | Some(Value::Null) => None,
        Some(Value::String(kid)) => Some(kid.as_str()),
        Some(_) => {
            return Err(BrainIDError::InvalidToken(
                "invalid kid header".to_string(),
            ));
        }
    };
    for attempt in 0..2 {
        let keys = cache.get_keys(jwks_uri, attempt > 0, now).await?;
        if keys_verify(&keys, kid, parsed) {
            return Ok(());
        }
    }
    Err(BrainIDError::InvalidToken(
        "invalid token signature".to_string(),
    ))
}

fn keys_verify(keys: &[RsaJwk], kid: Option<&str>, parsed: &ParsedJwt) -> bool {
    match kid {
        Some(kid) => keys
            .iter()
            .filter(|jwk| jwk.kid.as_deref() == Some(kid))
            .any(|jwk| verify_rs256(&jwk.key, parsed.signing_input.as_bytes(), &parsed.signature)),
        None => keys
            .iter()
            .any(|jwk| verify_rs256(&jwk.key, parsed.signing_input.as_bytes(), &parsed.signature)),
    }
}
