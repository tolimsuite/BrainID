//! Distributed locks: port of legacy `BrainIdLockException`, `LockAspect` and `RedisLock`.
//!
//! The legacy `@Lock` aspect runs around controller methods. Rust applies the same
//! per-method + argument key from route metadata (`HttpLockSpec`) in an HTTP
//! middleware: the key suffix is `sha256(declaringType + "#" + methodName + argsJson)`
//! with the `brainid:lock:keys:` prefix and an optional namespace. The lease is
//! renewed at one third of its TTL and released with a compare-and-delete script.

use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::Duration;

use axum::body::{Body, to_bytes};
use axum::extract::{MatchedPath, Request};
use brainid_support::crypto::sha256_hex;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use redis::aio::ConnectionManager;
use tokio::task::JoinHandle;
use uuid::Uuid;

pub const LOCK_KEY_PREFIX: &str = "brainid:lock:keys";
pub const DEFAULT_LOCK_CACHE_PREFIX: &str = "brainid";
/// `LockAspect.DEFAULT_LEASE` is used when `time` is not positive.
pub const DEFAULT_LEASE: Duration = Duration::from_secs(30);
pub const DEFAULT_LEASE_SECONDS: u64 = 1800;
// Matches axum's default extractor limit so locked routes keep accepting the same payloads.
pub const LOCK_BODY_LIMIT: usize = 2 * 1024 * 1024;

const RELEASE_SCRIPT: &str = "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";
const RENEW_SCRIPT: &str = "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('pexpire', KEYS[1], ARGV[2]) else return 0 end";

pub fn lock_key_prefix(cache_prefix: &str) -> String {
    format!("{cache_prefix}:lock:keys")
}

pub fn default_suffix(declaring_type: &str, method: &str, args_json: &str) -> String {
    sha256_hex(format!("{declaring_type}#{method}{args_json}"))
}

pub fn lock_key(cache_prefix: &str, namespaces: Option<&str>, suffix: &str) -> String {
    let namespace = match namespaces {
        Some(value) if !value.trim().is_empty() => format!("{value}:"),
        _ => String::new(),
    };
    format!("{}{namespace}{suffix}", lock_key_prefix(cache_prefix))
}

pub fn lock_processing_exception() -> BrainIdException {
    BrainIdException::detailed(
        "unknown_exception",
        Messages::get0("error.support.lock.processing"),
        500,
    )
}

#[derive(Clone)]
pub struct RedisLock {
    redis: ConnectionManager,
}

impl RedisLock {
    pub fn new(redis: ConnectionManager) -> Self {
        Self { redis }
    }

    pub async fn try_lock(
        &self,
        key: &str,
        ttl: Duration,
    ) -> Result<Option<String>, BrainIdException> {
        let token = Uuid::new_v4().to_string();
        let ttl_millis = ttl_millis(ttl);
        let mut connection = self.redis.clone();
        let acquired: Option<String> = redis::cmd("SET")
            .arg(key)
            .arg(&token)
            .arg("NX")
            .arg("PX")
            .arg(ttl_millis)
            .query_async(&mut connection)
            .await
            .map_err(redis_error)?;
        Ok(acquired.map(|_| token))
    }

    pub async fn try_lock_with_renewal(
        &self,
        key: &str,
        ttl: Duration,
    ) -> Result<Option<LockLease>, BrainIdException> {
        let Some(token) = self.try_lock(key, ttl).await? else {
            return Ok(None);
        };
        let closed = Arc::new(AtomicBool::new(false));
        let delay = std::cmp::max(ttl / 3, Duration::from_millis(1));
        let renewal = {
            let redis = self.redis.clone();
            let key = key.to_string();
            let token = token.clone();
            let closed = closed.clone();
            tokio::spawn(async move {
                let mut interval =
                    tokio::time::interval_at(tokio::time::Instant::now() + delay, delay);
                interval.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay);
                loop {
                    interval.tick().await;
                    if closed.load(Ordering::SeqCst) {
                        break;
                    }
                    let mut connection = redis.clone();
                    let renewed: Result<i64, redis::RedisError> = redis::cmd("EVAL")
                        .arg(RENEW_SCRIPT)
                        .arg(1)
                        .arg(&key)
                        .arg(&token)
                        .arg(ttl_millis(ttl).to_string())
                        .query_async(&mut connection)
                        .await;
                    match renewed {
                        Ok(1) => {}
                        Ok(_) => {
                            closed.store(true, Ordering::SeqCst);
                            break;
                        }
                        Err(error) => {
                            tracing::warn!(
                                error = %error,
                                "{}",
                                Messages::get("log.support.lock.renew_failed", std::slice::from_ref(&key))
                            );
                        }
                    }
                }
            })
        };
        Ok(Some(LockLease {
            redis: self.redis.clone(),
            key: key.to_string(),
            token,
            closed,
            renewal,
        }))
    }

    pub async fn unlock(&self, key: &str, token: &str) -> Result<(), BrainIdException> {
        let mut connection = self.redis.clone();
        let _: i64 = redis::cmd("EVAL")
            .arg(RELEASE_SCRIPT)
            .arg(1)
            .arg(key)
            .arg(token)
            .query_async(&mut connection)
            .await
            .map_err(redis_error)?;
        Ok(())
    }

    pub async fn renew(
        &self,
        key: &str,
        token: &str,
        ttl: Duration,
    ) -> Result<i64, BrainIdException> {
        let mut connection = self.redis.clone();
        redis::cmd("EVAL")
            .arg(RENEW_SCRIPT)
            .arg(1)
            .arg(key)
            .arg(token)
            .arg(ttl_millis(ttl).to_string())
            .query_async(&mut connection)
            .await
            .map_err(redis_error)
    }
}

pub struct LockLease {
    redis: ConnectionManager,
    key: String,
    token: String,
    closed: Arc<AtomicBool>,
    renewal: JoinHandle<()>,
}

impl LockLease {
    pub fn key(&self) -> &str {
        &self.key
    }

    pub async fn release(&self) -> Result<(), BrainIdException> {
        if self.closed.swap(true, Ordering::SeqCst) {
            return Ok(());
        }
        self.renewal.abort();
        let mut connection = self.redis.clone();
        let _: i64 = redis::cmd("EVAL")
            .arg(RELEASE_SCRIPT)
            .arg(1)
            .arg(&self.key)
            .arg(&self.token)
            .query_async(&mut connection)
            .await
            .map_err(redis_error)?;
        Ok(())
    }
}

impl Drop for LockLease {
    fn drop(&mut self) {
        if !self.closed.swap(true, Ordering::SeqCst) {
            self.renewal.abort();
        }
    }
}

fn ttl_millis(ttl: Duration) -> u64 {
    u64::try_from(ttl.as_millis()).unwrap_or(u64::MAX).max(1)
}

fn redis_error(error: redis::RedisError) -> BrainIdException {
    BrainIdException::new(error.to_string())
}

/// One legacy controller method argument, in declaration order.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum LockArg {
    Body,
    Path(&'static str),
    Query(&'static str),
    QueryArray(&'static str),
    QueryObject(&'static [&'static str]),
    Unknown,
}

/// Controller-level `@Lock` metadata.
#[derive(Clone, Copy, Debug)]
pub struct HttpLockSpec {
    pub http_method: &'static str,
    pub path: &'static str,
    pub declaring_type: &'static str,
    pub method: &'static str,
    pub namespaces: Option<&'static str>,
    pub lease_seconds: u64,
    pub throw_exception: bool,
    pub args: &'static [LockArg],
}

pub fn find_lock_spec(
    specs: &'static [HttpLockSpec],
    http_method: &str,
    path: &str,
) -> Option<&'static HttpLockSpec> {
    specs
        .iter()
        .find(|spec| spec.http_method.eq_ignore_ascii_case(http_method) && spec.path == path)
}

pub fn lock_key_for_request(
    spec: &HttpLockSpec,
    cache_prefix: &str,
    actual_path: &str,
    raw_query: &str,
    body: &[u8],
) -> String {
    let args_json = args_json(spec, actual_path, raw_query, body);
    let suffix = default_suffix(spec.declaring_type, spec.method, &args_json);
    lock_key(cache_prefix, spec.namespaces, &suffix)
}

pub fn args_json(spec: &HttpLockSpec, actual_path: &str, raw_query: &str, body: &[u8]) -> String {
    let pairs: Vec<(String, String)> = url::form_urlencoded::parse(raw_query.as_bytes())
        .into_owned()
        .collect();
    let mut values = Vec::with_capacity(spec.args.len());
    for arg in spec.args {
        let value = match arg {
            LockArg::Body => {
                if body.is_empty() {
                    serde_json::Value::Null
                } else {
                    serde_json::from_slice(body).unwrap_or_else(|_| {
                        serde_json::Value::String(String::from_utf8_lossy(body).into_owned())
                    })
                }
            }
            LockArg::Path(name) => serde_json::Value::String(
                path_parameter(spec.path, actual_path, name).unwrap_or_default(),
            ),
            LockArg::Query(name) => first_query_value(&pairs, name)
                .map(serde_json::Value::String)
                .unwrap_or(serde_json::Value::Null),
            LockArg::QueryArray(name) => {
                let mut collected: Vec<String> = pairs
                    .iter()
                    .filter(|(key, _)| key == name)
                    .map(|(_, value)| value.clone())
                    .collect();
                if collected.len() == 1 && collected[0].contains(',') {
                    collected = collected[0].split(',').map(str::to_string).collect();
                }
                if collected.is_empty() {
                    serde_json::Value::Null
                } else {
                    serde_json::Value::Array(
                        collected
                            .into_iter()
                            .map(serde_json::Value::String)
                            .collect(),
                    )
                }
            }
            LockArg::QueryObject(fields) => {
                let mut object = serde_json::Map::new();
                for field in *fields {
                    let value = first_query_value(&pairs, field)
                        .map(serde_json::Value::String)
                        .unwrap_or(serde_json::Value::Null);
                    object.insert((*field).to_string(), value);
                }
                serde_json::Value::Object(object)
            }
            LockArg::Unknown => serde_json::Value::String("<request>".to_string()),
        };
        values.push(value);
    }
    serde_json::to_string(&serde_json::Value::Array(values)).unwrap_or_else(|_| "[]".to_string())
}

fn first_query_value(pairs: &[(String, String)], name: &str) -> Option<String> {
    pairs
        .iter()
        .find(|(key, _)| key == name)
        .map(|(_, value)| value.clone())
}

fn path_parameter(template: &str, actual_path: &str, name: &str) -> Option<String> {
    let template_segments: Vec<&str> = template.split('/').collect();
    let actual_segments: Vec<&str> = actual_path.split('/').collect();
    if template_segments.len() != actual_segments.len() {
        return None;
    }
    let placeholder = format!("{{{name}}}");
    for (expected, actual) in template_segments.iter().zip(actual_segments.iter()) {
        if *expected == placeholder {
            return Some(percent_decode(actual));
        }
    }
    None
}

fn percent_decode(segment: &str) -> String {
    let bytes = segment.as_bytes();
    let mut decoded = Vec::with_capacity(bytes.len());
    let mut index = 0;
    while index < bytes.len() {
        if bytes[index] == b'%' && index + 2 < bytes.len() {
            let hex = std::str::from_utf8(&bytes[index + 1..index + 3]).ok();
            if let Some(value) = hex.and_then(|hex| u8::from_str_radix(hex, 16).ok()) {
                decoded.push(value);
                index += 3;
                continue;
            }
        }
        decoded.push(bytes[index]);
        index += 1;
    }
    String::from_utf8(decoded).unwrap_or_else(|_| segment.to_string())
}

/// Computes the legacy-compatible lock key, reads the request body only when a lock argument
/// needs it, and acquires the lease for annotated routes. The returned request keeps its body.
pub async fn acquire_request_lock(
    redis: &ConnectionManager,
    specs: &'static [HttpLockSpec],
    request: Request,
) -> Result<(Request, Option<LockLease>), BrainIdException> {
    let Some(matched) = request
        .extensions()
        .get::<MatchedPath>()
        .map(|value| value.as_str().to_string())
    else {
        return Ok((request, None));
    };
    let http_method = request.method().as_str().to_string();
    let Some(spec) = find_lock_spec(specs, &http_method, &matched) else {
        return Ok((request, None));
    };
    let actual_path = request.uri().path().to_string();
    let raw_query = request.uri().query().unwrap_or_default().to_string();
    if !spec.args.contains(&LockArg::Body) {
        let lease = acquire_for_spec(redis, spec, &actual_path, &raw_query, &[]).await?;
        return Ok((request, lease));
    }
    let (parts, body) = request.into_parts();
    let bytes = to_bytes(body, LOCK_BODY_LIMIT)
        .await
        .map_err(|_| request_body_too_large())?;
    let lease = acquire_for_spec(redis, spec, &actual_path, &raw_query, &bytes).await?;
    let request = Request::from_parts(parts, Body::from(bytes));
    Ok((request, lease))
}

fn request_body_too_large() -> BrainIdException {
    BrainIdException::detailed(
        "request_body_too_large",
        Messages::get0("error.core.request.body_too_large"),
        413,
    )
}

/// Acquires the lease for one annotated route once its arguments are known.
pub async fn acquire_for_spec(
    redis: &ConnectionManager,
    spec: &HttpLockSpec,
    actual_path: &str,
    raw_query: &str,
    body: &[u8],
) -> Result<Option<LockLease>, BrainIdException> {
    let key = lock_key_for_request(
        spec,
        DEFAULT_LOCK_CACHE_PREFIX,
        actual_path,
        raw_query,
        body,
    );
    let lease_seconds = if spec.lease_seconds == 0 {
        DEFAULT_LEASE.as_secs()
    } else {
        spec.lease_seconds
    };
    let lease = RedisLock::new(redis.clone())
        .try_lock_with_renewal(&key, Duration::from_secs(lease_seconds))
        .await?;
    match lease {
        Some(lease) => Ok(Some(lease)),
        None if !spec.throw_exception => Ok(None),
        None => Err(lock_processing_exception()),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::lock::test_support::{connection_manager, spawn_fake_redis};
    use axum::extract::State;
    use axum::middleware::Next;
    use axum::response::{IntoResponse, Response};

    const SPECS: &[HttpLockSpec] = &[
        HttpLockSpec {
            http_method: "POST",
            path: "/apis/brainid.tolim.cn/v1/example/create",
            declaring_type: "com.example.ExampleController",
            method: "create",
            namespaces: None,
            lease_seconds: 1800,
            throw_exception: true,
            args: &[LockArg::Body],
        },
        HttpLockSpec {
            http_method: "DELETE",
            path: "/apis/brainid.tolim.cn/v1/example/delete/{id}",
            declaring_type: "com.example.ExampleController",
            method: "delete",
            namespaces: Some("otp"),
            lease_seconds: 0,
            throw_exception: false,
            args: &[LockArg::Path("id")],
        },
    ];

    #[test]
    fn default_suffix_is_sha256_of_type_method_and_jackson_arguments() {
        // legacy: LockAspect.defaultSuffix -> CryptoFacade.sha256Hex(declaringType + "#" + method + argsJson).
        let suffix = default_suffix("com.example.ExampleController", "delete", "[\"abc\"]");
        assert_eq!(
            suffix,
            sha256_hex("com.example.ExampleController#delete[\"abc\"]")
        );
        assert_eq!(suffix.len(), 64);
    }

    #[test]
    fn lock_key_matches_legacy_layout_with_optional_namespace() {
        assert_eq!(lock_key("brainid", None, "abc"), "brainid:lock:keysabc");
        assert_eq!(
            lock_key("brainid", Some("otp"), "abc"),
            "brainid:lock:keysotp:abc"
        );
        assert_eq!(
            lock_key("brainid", Some("  "), "abc"),
            "brainid:lock:keysabc"
        );
    }

    #[test]
    fn args_json_mirrors_method_parameter_order_and_values() {
        let body_spec = &SPECS[0];
        assert_eq!(
            args_json(body_spec, body_spec.path, "", br#"{"b":1,"a":[true]}"#),
            r#"[{"a":[true],"b":1}]"#
        );
        assert_eq!(args_json(body_spec, body_spec.path, "", b""), "[null]");

        let path_spec = &SPECS[1];
        let encrypted = path_parameter(
            path_spec.path,
            "/apis/brainid.tolim.cn/v1/example/delete/a%2Fb%20c",
            "id",
        );
        assert_eq!(encrypted.as_deref(), Some("a/b c"));
        assert_eq!(
            args_json(
                path_spec,
                "/apis/brainid.tolim.cn/v1/example/delete/id-1",
                "",
                b""
            ),
            "[\"id-1\"]"
        );
    }

    #[test]
    fn query_arguments_support_scalars_arrays_and_model_attributes() {
        let array_spec = HttpLockSpec {
            http_method: "DELETE",
            path: "/p",
            declaring_type: "C",
            method: "m",
            namespaces: None,
            lease_seconds: 1800,
            throw_exception: true,
            args: &[LockArg::QueryArray("ids"), LockArg::Query("name")],
        };
        assert_eq!(
            args_json(&array_spec, "/p", "ids=a,b&name=x", b""),
            r#"[["a","b"],"x"]"#
        );
        assert_eq!(
            args_json(&array_spec, "/p", "ids=a&ids=b", b""),
            r#"[["a","b"],null]"#
        );
        let model_spec = HttpLockSpec {
            http_method: "POST",
            path: "/p",
            declaring_type: "C",
            method: "m",
            namespaces: None,
            lease_seconds: 1800,
            throw_exception: true,
            args: &[LockArg::QueryObject(&["type", "channel", "target"])],
        };
        assert_eq!(
            args_json(
                &model_spec,
                "/p",
                "type=code&channel=mail&target=a%40b",
                b""
            ),
            r#"[{"channel":"mail","target":"a@b","type":"code"}]"#
        );
    }

    #[test]
    fn route_lookup_is_scoped_by_http_method_and_exact_path() {
        assert!(
            find_lock_spec(SPECS, "POST", "/apis/brainid.tolim.cn/v1/example/create").is_some()
        );
        assert!(find_lock_spec(SPECS, "PUT", "/apis/brainid.tolim.cn/v1/example/create").is_none());
        assert!(
            find_lock_spec(SPECS, "POST", "/apis/brainid.tolim.cn/v1/example/create/").is_none()
        );
    }

    #[tokio::test]
    async fn lock_lease_renews_and_releases_compare_and_delete() {
        let (url, state) = spawn_fake_redis().await;
        let redis = connection_manager(&url).await;
        let lock = RedisLock::new(redis);
        let lease = lock
            .try_lock_with_renewal("brainid:lock:keys:test", Duration::from_millis(90))
            .await
            .unwrap()
            .expect("first lock succeeds");
        assert!(
            lock.try_lock_with_renewal("brainid:lock:keys:test", Duration::from_millis(90))
                .await
                .unwrap()
                .is_none()
        );
        tokio::time::sleep(Duration::from_millis(120)).await;
        let renewals = state
            .lock()
            .unwrap()
            .commands
            .iter()
            .filter(|command| {
                command.first().map(String::as_str) == Some("EVAL")
                    && command
                        .get(1)
                        .is_some_and(|script| script.contains("pexpire"))
            })
            .count();
        assert!(renewals >= 1, "expected renewal EVAL, got {renewals}");
        lease.release().await.unwrap();
        assert!(
            !state
                .lock()
                .unwrap()
                .values
                .contains_key("brainid:lock:keys:test")
        );
        let _again = lock
            .try_lock_with_renewal("brainid:lock:keys:test", Duration::from_millis(90))
            .await
            .unwrap()
            .expect("released key can be acquired again");
    }

    #[tokio::test]
    async fn acquire_for_spec_blocks_same_method_and_arguments_only() {
        let (url, _state) = spawn_fake_redis().await;
        let redis = connection_manager(&url).await;
        let spec = &SPECS[0];
        let path = "/apis/brainid.tolim.cn/v1/example/create";
        let lease = acquire_for_spec(&redis, spec, path, "", br#"{"name":"a"}"#)
            .await
            .unwrap()
            .unwrap();
        let conflict = match acquire_for_spec(&redis, spec, path, "", br#"{"name":"a"}"#).await {
            Ok(_) => panic!("expected lock conflict"),
            Err(error) => error,
        };
        assert_eq!(
            conflict.description(),
            Messages::get0("error.support.lock.processing")
        );
        assert_eq!(conflict.http_status(), 500);
        assert!(
            acquire_for_spec(&redis, spec, path, "", br#"{"name":"b"}"#)
                .await
                .unwrap()
                .is_some()
        );
        lease.release().await.unwrap();
        assert!(
            acquire_for_spec(&redis, spec, path, "", br#"{"name":"a"}"#)
                .await
                .unwrap()
                .is_some()
        );
    }

    #[tokio::test]
    async fn throw_exception_false_runs_without_a_lease_and_default_lease_applies() {
        let (url, state) = spawn_fake_redis().await;
        let redis = connection_manager(&url).await;
        let spec = &SPECS[1];
        let path = "/apis/brainid.tolim.cn/v1/example/delete/x";
        let first = acquire_for_spec(&redis, spec, path, "", b"").await.unwrap();
        assert!(first.is_some());
        let second = acquire_for_spec(&redis, spec, path, "", b"").await.unwrap();
        assert!(second.is_none(), "throwException=false should proceed");
        let guard = state.lock().unwrap();
        let set = guard
            .commands
            .iter()
            .find(|command| command.first().map(String::as_str) == Some("SET"))
            .expect("SET command recorded");
        assert!(set[1].starts_with("brainid:lock:keysotp:"), "{set:?}");
        assert!(set.contains(&"PX".to_string()));
        assert!(
            set.contains(&"30000".to_string()),
            "time=0 -> legacy DEFAULT_LEASE 30s: {set:?}"
        );
    }

    async fn test_lock_middleware(
        State(redis): State<ConnectionManager>,
        request: Request,
        next: Next,
    ) -> Response {
        match acquire_request_lock(&redis, SPECS, request).await {
            Ok((request, lease)) => {
                let response = next.run(request).await;
                if let Some(lease) = lease {
                    lease.release().await.unwrap();
                }
                response
            }
            Err(error) => (
                axum::http::StatusCode::from_u16(error.http_status())
                    .unwrap_or(axum::http::StatusCode::INTERNAL_SERVER_ERROR),
                error.description().to_string(),
            )
                .into_response(),
        }
    }

    #[tokio::test]
    async fn routed_requests_use_the_matched_path_and_keep_the_body() {
        use axum::Router;
        use axum::routing::post;
        use tower::ServiceExt;

        let (url, state) = spawn_fake_redis().await;
        let redis = connection_manager(&url).await;
        let app = Router::new()
            .route(
                "/apis/brainid.tolim.cn/v1/example/create",
                post(|body: String| async move { body }),
            )
            .layer(axum::middleware::from_fn_with_state(
                redis.clone(),
                test_lock_middleware,
            ));
        let response = app
            .oneshot(
                Request::builder()
                    .method("POST")
                    .uri("/apis/brainid.tolim.cn/v1/example/create")
                    .body(Body::from(r#"{"name":"a"}"#))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), 200);
        let body = to_bytes(response.into_body(), usize::MAX).await.unwrap();
        assert_eq!(&body[..], br#"{"name":"a"}"#);
        let guard = state.lock().unwrap();
        assert!(
            guard
                .commands
                .iter()
                .any(|command| command.first().map(String::as_str) == Some("SET"))
        );
        assert!(
            guard
                .commands
                .iter()
                .any(
                    |command| command.first().map(String::as_str) == Some("EVAL")
                        && command.get(1).is_some_and(|script| script.contains("del"))
                )
        );
        assert!(guard.values.is_empty(), "lock released after the response");
    }

    #[tokio::test]
    async fn oversized_body_on_body_lock_route_is_rejected_before_acquiring_a_lock() {
        use axum::Router;
        use axum::routing::post;
        use tower::ServiceExt;

        let (url, state) = spawn_fake_redis().await;
        let redis = connection_manager(&url).await;
        let app = Router::new()
            .route(
                "/apis/brainid.tolim.cn/v1/example/create",
                post(|_: Request| async { "handled" }),
            )
            .layer(axum::middleware::from_fn_with_state(
                redis.clone(),
                test_lock_middleware,
            ));
        let response = app
            .oneshot(
                Request::builder()
                    .method("POST")
                    .uri("/apis/brainid.tolim.cn/v1/example/create")
                    .body(Body::from(vec![b'x'; LOCK_BODY_LIMIT + 1]))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), axum::http::StatusCode::PAYLOAD_TOO_LARGE);
        let body = to_bytes(response.into_body(), usize::MAX).await.unwrap();
        assert_eq!(
            std::str::from_utf8(&body).unwrap(),
            Messages::get0("error.core.request.body_too_large")
        );
        let guard = state.lock().unwrap();
        assert!(
            guard
                .commands
                .iter()
                .all(|command| command.first().map(String::as_str) != Some("SET")),
            "an oversized body must not acquire the Redis lock"
        );
    }

    #[tokio::test]
    async fn path_only_lock_routes_do_not_read_the_request_body() {
        use axum::Router;
        use axum::routing::delete;
        use tower::ServiceExt;

        let (url, state) = spawn_fake_redis().await;
        let redis = connection_manager(&url).await;
        let app = Router::new()
            .route(
                "/apis/brainid.tolim.cn/v1/example/delete/{id}",
                delete(|body: Body| async move {
                    let bytes = to_bytes(body, usize::MAX).await.unwrap();
                    bytes.len().to_string()
                }),
            )
            .layer(axum::middleware::from_fn_with_state(
                redis.clone(),
                test_lock_middleware,
            ));
        let payload_length = LOCK_BODY_LIMIT + 1024;
        let response = app
            .oneshot(
                Request::builder()
                    .method("DELETE")
                    .uri("/apis/brainid.tolim.cn/v1/example/delete/id-1")
                    .body(Body::from(vec![b'x'; payload_length]))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), 200);
        let body = to_bytes(response.into_body(), usize::MAX).await.unwrap();
        assert_eq!(
            std::str::from_utf8(&body).unwrap(),
            payload_length.to_string()
        );
        assert!(
            state
                .lock()
                .unwrap()
                .commands
                .iter()
                .any(|command| command.first().map(String::as_str) == Some("SET"))
        );
    }
}

#[cfg(test)]
pub(crate) mod test_support {
    use std::collections::HashMap;
    use std::sync::{Arc, Mutex};

    use tokio::io::{AsyncReadExt, AsyncWriteExt};
    use tokio::net::TcpListener;

    use super::ConnectionManager;

    #[derive(Default)]
    pub(crate) struct FakeRedisState {
        pub(crate) values: HashMap<String, String>,
        pub(crate) commands: Vec<Vec<String>>,
    }

    pub(crate) async fn spawn_fake_redis() -> (String, Arc<Mutex<FakeRedisState>>) {
        let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let address = listener.local_addr().unwrap();
        let state = Arc::new(Mutex::new(FakeRedisState::default()));
        let shared = state.clone();
        tokio::spawn(async move {
            loop {
                let Ok((stream, _)) = listener.accept().await else {
                    break;
                };
                let shared = shared.clone();
                tokio::spawn(async move {
                    serve_redis(stream, shared).await;
                });
            }
        });
        (format!("redis://{address}"), state)
    }

    async fn serve_redis(mut stream: tokio::net::TcpStream, state: Arc<Mutex<FakeRedisState>>) {
        let mut buffer: Vec<u8> = Vec::new();
        let mut chunk = [0u8; 1024];
        loop {
            let read = match stream.read(&mut chunk).await {
                Ok(0) | Err(_) => break,
                Ok(read) => read,
            };
            buffer.extend_from_slice(&chunk[..read]);
            while let Some((command, consumed)) = parse_command(&buffer) {
                buffer.drain(..consumed);
                let reply = handle_command(&command, &state);
                if stream.write_all(reply.as_bytes()).await.is_err() {
                    return;
                }
            }
        }
    }

    fn parse_command(buffer: &[u8]) -> Option<(Vec<String>, usize)> {
        let text = std::str::from_utf8(buffer).ok()?;
        if !text.starts_with('*') {
            return None;
        }
        let count_line_end = text.find("\r\n")?;
        let count: usize = text[1..count_line_end].parse().ok()?;
        let mut offset = count_line_end + 2;
        let mut args = Vec::with_capacity(count);
        for _ in 0..count {
            let rest = &text[offset..];
            if !rest.starts_with('$') {
                return None;
            }
            let len_end = rest.find("\r\n")?;
            let len: usize = rest[1..len_end].parse().ok()?;
            let start = offset + len_end + 2;
            let end = start + len;
            if end + 2 > buffer.len() {
                return None;
            }
            args.push(String::from_utf8_lossy(&buffer[start..end]).into_owned());
            offset = end + 2;
        }
        Some((args, offset))
    }

    fn handle_command(command: &[String], state: &Arc<Mutex<FakeRedisState>>) -> String {
        let name = command.first().map(String::as_str).unwrap_or("");
        let mut guard = state.lock().unwrap();
        guard.commands.push(command.to_vec());
        match name.to_uppercase().as_str() {
            "SET" => {
                let key = command.get(1).cloned().unwrap_or_default();
                let value = command.get(2).cloned().unwrap_or_default();
                let nx = command.iter().any(|arg| arg.eq_ignore_ascii_case("NX"));
                if nx && guard.values.contains_key(&key) {
                    "$-1\r\n".to_string()
                } else {
                    guard.values.insert(key, value);
                    "+OK\r\n".to_string()
                }
            }
            "EVAL" => {
                let script = command.get(1).map(String::as_str).unwrap_or("");
                let key = command.get(3).cloned().unwrap_or_default();
                let token = command.get(4).cloned().unwrap_or_default();
                let matches = guard.values.get(&key) == Some(&token);
                if script.contains("del") {
                    if matches {
                        guard.values.remove(&key);
                        ":1\r\n".to_string()
                    } else {
                        ":0\r\n".to_string()
                    }
                } else if matches {
                    ":1\r\n".to_string()
                } else {
                    ":0\r\n".to_string()
                }
            }
            "PING" => "+PONG\r\n".to_string(),
            "HELLO" => "-ERR unknown command 'HELLO'\r\n".to_string(),
            _ => "+OK\r\n".to_string(),
        }
    }

    pub(crate) async fn connection_manager(url: &str) -> ConnectionManager {
        let client = redis::Client::open(url).unwrap();
        client.get_connection_manager().await.unwrap()
    }
}
