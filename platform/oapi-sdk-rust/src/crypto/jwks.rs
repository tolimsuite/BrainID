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
    fetch_lock: Arc<tokio::sync::Mutex<()>>,
    ttl_seconds: u64,
    http: reqwest::Client,
}

impl JwksCache {
    pub fn new(http: reqwest::Client, ttl_seconds: u64) -> Self {
        Self {
            entries: Arc::new(Mutex::new(HashMap::new())),
            fetch_lock: Arc::new(tokio::sync::Mutex::new(())),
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
        let _fetch_guard = self.fetch_lock.lock().await;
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
        None => None,
        Some(Value::String(kid)) if !kid.is_empty() => Some(kid.as_str()),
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

#[cfg(test)]
mod tests {
    use std::sync::atomic::{AtomicUsize, Ordering};
    use std::sync::{Arc, Mutex};
    use std::time::Duration;

    use axum::extract::State;
    use axum::http::header::CONTENT_TYPE;
    use axum::response::{IntoResponse, Response};
    use axum::routing::get;
    use axum::{Router, serve};
    use base64::Engine;
    use base64::engine::general_purpose::URL_SAFE_NO_PAD;
    use rsa::traits::PublicKeyParts;
    use rsa::{RsaPrivateKey, RsaPublicKey};
    use serde_json::json;
    use tokio::net::TcpListener;
    use tokio::sync::{Barrier, Notify, oneshot};
    use tokio::task::JoinHandle;
    use tokio::time::timeout;

    use super::JwksCache;

    struct AbortOnDrop(JoinHandle<()>);

    impl Drop for AbortOnDrop {
        fn drop(&mut self) {
            self.0.abort();
        }
    }

    fn jwk_document(kid: &str) -> String {
        let private = RsaPrivateKey::new(&mut rand::thread_rng(), 2048).expect("generate RSA key");
        let public = RsaPublicKey::from(&private);
        json!({
            "keys": [{
                "kty": "RSA",
                "kid": kid,
                "use": "sig",
                "alg": "RS256",
                "n": URL_SAFE_NO_PAD.encode(public.n().to_bytes_be()),
                "e": URL_SAFE_NO_PAD.encode(public.e().to_bytes_be()),
            }]
        })
        .to_string()
    }

    struct SlowJwksState {
        requests: AtomicUsize,
        first_arrived: Notify,
        second_arrived: Notify,
        release_first: Mutex<Option<oneshot::Receiver<()>>>,
        first_body: String,
        next_body: String,
    }

    async fn slow_jwks_handler(State(state): State<Arc<SlowJwksState>>) -> Response {
        let index = state.requests.fetch_add(1, Ordering::SeqCst);
        if index == 0 {
            state.first_arrived.notify_one();
            let receiver = state
                .release_first
                .lock()
                .expect("release lock")
                .take();
            if let Some(receiver) = receiver {
                let _ = receiver.await;
            }
            (
                [(CONTENT_TYPE, "application/json")],
                state.first_body.clone(),
            )
                .into_response()
        } else {
            state.second_arrived.notify_one();
            (
                [(CONTENT_TYPE, "application/json")],
                state.next_body.clone(),
            )
                .into_response()
        }
    }

    #[tokio::test(flavor = "multi_thread", worker_threads = 4)]
    async fn concurrent_force_refresh_serializes_and_keeps_latest_keys() {
        let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let base_url = format!("http://{}", listener.local_addr().unwrap());
        let (release_tx, release_rx) = oneshot::channel();
        let state = Arc::new(SlowJwksState {
            requests: AtomicUsize::new(0),
            first_arrived: Notify::new(),
            second_arrived: Notify::new(),
            release_first: Mutex::new(Some(release_rx)),
            first_body: jwk_document("old-kid"),
            next_body: jwk_document("new-kid"),
        });
        let app = Router::new()
            .route("/jwks", get(slow_jwks_handler))
            .with_state(state.clone());
        let server_handle = tokio::spawn(async move {
            let _ = serve(listener, app).await;
        });
        let _server_guard = AbortOnDrop(server_handle);

        timeout(Duration::from_secs(15), async {
            let uri = format!("{base_url}/jwks");
            let cache = JwksCache::new(reqwest::Client::new(), 300);
            let first_cache = cache.clone();
            let first_uri = uri.clone();
            let first_task = tokio::spawn(async move {
                first_cache.get_keys(&first_uri, true, 1000).await
            });

            timeout(Duration::from_secs(5), state.first_arrived.notified())
                .await
                .expect("first request reached server");

            let second_cache = cache.clone();
            let second_uri = uri.clone();
            let second_task = tokio::spawn(async move {
                second_cache.get_keys(&second_uri, true, 1000).await
            });

            let early_second = timeout(
                Duration::from_millis(200),
                state.second_arrived.notified(),
            )
            .await
            .is_ok();
            release_tx.send(()).expect("release first response");

            let (first_result, second_result) = timeout(Duration::from_secs(5), async {
                (
                    first_task.await.expect("first task").expect("first fetch"),
                    second_task.await.expect("second task").expect("second fetch"),
                )
            })
            .await
            .expect("both fetches completed");

            assert!(
                !early_second,
                "second JWKS request reached server before first response finished"
            );
            assert_eq!(first_result[0].kid.as_deref(), Some("old-kid"));
            assert_eq!(second_result[0].kid.as_deref(), Some("new-kid"));

            let cached = cache.get_keys(&uri, false, 1000).await.expect("cached keys");
            assert_eq!(cached[0].kid.as_deref(), Some("new-kid"));
            assert_eq!(state.requests.load(Ordering::SeqCst), 2);
        })
        .await
        .expect("test timed out");
    }

    struct CountingJwksState {
        requests: AtomicUsize,
        body: String,
    }

    async fn counting_jwks_handler(State(state): State<Arc<CountingJwksState>>) -> Response {
        state.requests.fetch_add(1, Ordering::SeqCst);
        (
            [(CONTENT_TYPE, "application/json")],
            state.body.clone(),
        )
            .into_response()
    }

    #[tokio::test(flavor = "multi_thread", worker_threads = 4)]
    async fn concurrent_cache_miss_coalesces_under_fetch_lock() {
        let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let base_url = format!("http://{}", listener.local_addr().unwrap());
        let state = Arc::new(CountingJwksState {
            requests: AtomicUsize::new(0),
            body: jwk_document("coalesced-kid"),
        });
        let app = Router::new()
            .route("/jwks", get(counting_jwks_handler))
            .with_state(state.clone());
        let server_handle = tokio::spawn(async move {
            let _ = serve(listener, app).await;
        });
        let _server_guard = AbortOnDrop(server_handle);

        timeout(Duration::from_secs(15), async {
            let uri = format!("{base_url}/jwks");
            let cache = JwksCache::new(reqwest::Client::new(), 300);
            let barrier = Arc::new(Barrier::new(17));
            let mut tasks = Vec::new();
            for _ in 0..16 {
                let task_cache = cache.clone();
                let task_uri = uri.clone();
                let task_barrier = barrier.clone();
                tasks.push(tokio::spawn(async move {
                    task_barrier.wait().await;
                    task_cache.get_keys(&task_uri, false, 1000).await
                }));
            }
            barrier.wait().await;
            for task in tasks {
                let keys = task
                    .await
                    .expect("worker task")
                    .expect("coalesced fetch");
                assert_eq!(keys[0].kid.as_deref(), Some("coalesced-kid"));
            }
            assert_eq!(state.requests.load(Ordering::SeqCst), 1);
        })
        .await
        .expect("test timed out");
    }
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
