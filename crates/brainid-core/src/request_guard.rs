use std::convert::Infallible;
use std::task::{Context, Poll};
use std::time::Duration;

use axum::Router;
use axum::body::{Body, Bytes};
use axum::http::{HeaderValue, Request, StatusCode, header};
use axum::response::Response;
use axum::routing::get;
use brainid_support::i18n::Messages;
use futures::StreamExt;
use futures::future::Either;
use tokio::task::JoinHandle;
use tower::limit::ConcurrencyLimitLayer;
use tower::{Layer, Service};
use tower_http::catch_panic::CatchPanicLayer;
use tower_http::limit::RequestBodyLimitLayer;
use tower_http::timeout::Timeout;

/// Default request timeout for normal API calls. Uploads and long-running
/// downloads in [`RequestGuardConfig::excluded_timeout_paths`] are exempt.
pub const DEFAULT_REQUEST_TIMEOUT_SECONDS: u64 = 60;
pub const DEFAULT_WORKER_RESTART_DELAY: Duration = Duration::from_secs(1);

const REQUEST_TIMEOUT_ENV: &str = "BRAINID_REQUEST_TIMEOUT_SECONDS";
const REQUEST_CONCURRENCY_ENV: &str = "BRAINID_REQUEST_CONCURRENCY_LIMIT";

/// Request isolation settings applied by [`apply_request_guard`].
#[derive(Debug, Clone, Copy)]
pub struct RequestGuardConfig {
    pub timeout: Duration,
    pub concurrency_limit: usize,
    pub body_limit: usize,
    excluded_timeout_paths: &'static [&'static str],
}

impl RequestGuardConfig {
    pub fn new(
        concurrency_default: usize,
        body_limit: usize,
        excluded_timeout_paths: &'static [&'static str],
    ) -> Self {
        let timeout_seconds = resolve_usize(
            REQUEST_TIMEOUT_ENV,
            DEFAULT_REQUEST_TIMEOUT_SECONDS as usize,
        ) as u64;
        let concurrency_limit = resolve_usize(REQUEST_CONCURRENCY_ENV, concurrency_default);
        Self {
            timeout: Duration::from_secs(timeout_seconds.max(1)),
            concurrency_limit: concurrency_limit.max(1),
            body_limit: body_limit.max(1),
            excluded_timeout_paths,
        }
    }
}

/// Parses a positive integer setting, falling back to `default` for invalid input.
pub fn parse_positive_usize(raw: Option<&str>, default: usize) -> Option<usize> {
    let Some(raw) = raw.map(str::trim).filter(|value| !value.is_empty()) else {
        return Some(default);
    };
    raw.parse::<usize>().ok().filter(|value| *value > 0)
}

fn resolve_usize(name: &str, default: usize) -> usize {
    let raw = brainid_support::config::var(name).ok();
    match parse_positive_usize(raw.as_deref(), default) {
        Some(value) => value,
        None => {
            tracing::warn!(
                setting = name,
                "{}",
                Messages::get(
                    "log.support.request.config_invalid",
                    &[name.to_string(), default.to_string()]
                )
            );
            default
        }
    }
}

/// Applies the shared request-isolation stack to a fully built service router.
///
/// Health probes are routed outside the concurrency limiter so a saturated API
/// cannot block readiness/liveness checks. The layers are ordered so a panic is
/// caught at the outermost boundary, a request timeout returns `408`, oversized
/// bodies are rejected before reaching handlers, and long upload/download routes
/// skip the timeout while keeping every other protection.
pub fn apply_request_guard(app: Router, config: RequestGuardConfig) -> Router {
    let limited = app.layer(ConcurrencyLimitLayer::new(config.concurrency_limit));
    actuator_health_router()
        .fallback_service(limited)
        .layer(RequestBodyLimitLayer::new(config.body_limit))
        .layer(SelectiveTimeoutLayer::new(
            config.timeout,
            config.excluded_timeout_paths,
        ))
        .layer(CatchPanicLayer::new())
}

fn actuator_json(body: serde_json::Value) -> Response {
    let bytes = serde_json::to_vec(&body).unwrap_or_default();
    let mut response = Response::new(Body::from(bytes));
    response.headers_mut().insert(
        header::CONTENT_TYPE,
        HeaderValue::from_static("application/vnd.brainid.actuator.v3+json"),
    );
    response
}

async fn health() -> Response {
    actuator_json(serde_json::json!({ "groups": ["liveness", "readiness"], "status": "UP" }))
}

async fn readiness() -> Response {
    actuator_json(serde_json::json!({ "status": "UP" }))
}

/// Health router mounted outside the concurrency limit.
pub fn actuator_health_router() -> Router {
    Router::new()
        .route("/actuator/health", get(health))
        .route("/actuator/health/readiness", get(readiness))
        .route("/actuator/health/liveness", get(readiness))
}

/// Timeout layer that skips configured path fragments (uploads, large exports).
#[derive(Debug, Clone, Copy)]
pub struct SelectiveTimeoutLayer {
    timeout: Duration,
    excluded_path_fragments: &'static [&'static str],
}

impl SelectiveTimeoutLayer {
    pub const fn new(timeout: Duration, excluded_path_fragments: &'static [&'static str]) -> Self {
        Self {
            timeout,
            excluded_path_fragments,
        }
    }
}

impl<S> Layer<S> for SelectiveTimeoutLayer
where
    S: Service<Request<Body>, Response = Response, Error = Infallible>
        + Clone
        + Send
        + Sync
        + 'static,
    S::Future: Send + 'static,
{
    type Service = SelectiveTimeout<S>;

    fn layer(&self, inner: S) -> Self::Service {
        SelectiveTimeout {
            direct: inner.clone(),
            timed: Timeout::with_status_code(inner, StatusCode::REQUEST_TIMEOUT, self.timeout),
            excluded_path_fragments: self.excluded_path_fragments,
        }
    }
}

#[derive(Clone)]
pub struct SelectiveTimeout<S> {
    direct: S,
    timed: Timeout<S>,
    excluded_path_fragments: &'static [&'static str],
}

impl<S> Service<Request<Body>> for SelectiveTimeout<S>
where
    S: Service<Request<Body>, Response = Response, Error = Infallible> + Clone,
    S::Future: Send + 'static,
{
    type Response = Response;
    type Error = Infallible;
    type Future = Either<S::Future, <Timeout<S> as Service<Request<Body>>>::Future>;

    fn poll_ready(&mut self, cx: &mut Context<'_>) -> Poll<Result<(), Self::Error>> {
        match self.direct.poll_ready(cx) {
            Poll::Ready(Ok(())) => {}
            other => return other,
        }
        self.timed.poll_ready(cx)
    }

    fn call(&mut self, request: Request<Body>) -> Self::Future {
        if is_timeout_exempt(request.uri().path(), self.excluded_path_fragments) {
            Either::Left(self.direct.call(request))
        } else {
            Either::Right(self.timed.call(request))
        }
    }
}

fn is_timeout_exempt(path: &str, excluded_path_fragments: &[&str]) -> bool {
    excluded_path_fragments
        .iter()
        .any(|fragment| path.contains(fragment))
}

/// Result of buffering a body with a hard memory ceiling.
pub enum BufferedBody {
    Within(Bytes),
    /// The body exceeded the limit and was rebuilt without losing any bytes so the
    /// request/response can still continue (audit middleware only parses small bodies).
    Overflow(Body),
}

impl BufferedBody {
    pub fn into_body(self) -> Body {
        match self {
            Self::Within(bytes) => Body::from(bytes),
            Self::Overflow(body) => body,
        }
    }

    pub fn bytes(&self) -> Option<&Bytes> {
        match self {
            Self::Within(bytes) => Some(bytes),
            Self::Overflow(_) => None,
        }
    }
}

/// Buffers a body up to `limit` bytes. Bytes within the limit are returned once,
/// without copying multiple chunks; when the limit is exceeded, the already-read
/// chunks are re-prefixed onto the remaining stream so the caller keeps the full body.
pub async fn collect_body_limited(body: Body, limit: usize) -> BufferedBody {
    let mut stream = body.into_data_stream();
    let mut chunks: Vec<Bytes> = Vec::new();
    let mut total: usize = 0;
    while let Some(result) = stream.next().await {
        match result {
            Ok(chunk) => {
                if chunk.is_empty() {
                    continue;
                }
                let next_total = total.saturating_add(chunk.len());
                if next_total > limit {
                    chunks.push(chunk);
                    let prefix =
                        futures::stream::iter(chunks.into_iter().map(Ok::<Bytes, axum::Error>));
                    return BufferedBody::Overflow(Body::from_stream(prefix.chain(stream)));
                }
                total = next_total;
                chunks.push(chunk);
            }
            Err(_) => return BufferedBody::Overflow(Body::empty()),
        }
    }
    let bytes = if chunks.len() <= 1 {
        chunks.into_iter().next().unwrap_or_default()
    } else {
        let mut buffer = Vec::with_capacity(total);
        for chunk in chunks {
            buffer.extend_from_slice(&chunk);
        }
        Bytes::from(buffer)
    };
    BufferedBody::Within(bytes)
}

/// Supervises a long-lived background worker: it awaits the worker handle, logs
/// panic/cancellation instead of dropping the handle silently, and restarts the
/// worker after a short delay.
pub fn supervise_worker<F>(name: &'static str, spawn: F) -> JoinHandle<()>
where
    F: Fn() -> JoinHandle<()> + Send + 'static,
{
    supervise_worker_with_delay(name, DEFAULT_WORKER_RESTART_DELAY, spawn)
}

pub fn supervise_worker_with_delay<F>(
    name: &'static str,
    restart_delay: Duration,
    spawn: F,
) -> JoinHandle<()>
where
    F: Fn() -> JoinHandle<()> + Send + 'static,
{
    tokio::spawn(async move {
        loop {
            match spawn().await {
                Ok(()) => {
                    tracing::warn!(
                        worker = name,
                        "{}",
                        Messages::get("log.support.worker.exited", &[name.to_string()])
                    );
                    break;
                }
                Err(error) if error.is_panic() => {
                    tracing::error!(
                        worker = name,
                        "{}",
                        Messages::get("log.support.worker.panicked", &[name.to_string()])
                    );
                    tokio::time::sleep(restart_delay).await;
                }
                Err(_) => {
                    tracing::error!(
                        worker = name,
                        "{}",
                        Messages::get("log.support.worker.cancelled", &[name.to_string()])
                    );
                    tokio::time::sleep(restart_delay).await;
                }
            }
        }
    })
}

#[cfg(test)]
mod tests {
    use std::sync::Arc;
    use std::sync::atomic::{AtomicUsize, Ordering};

    use axum::body::to_bytes;
    use axum::http::Request as HttpRequest;
    use axum::routing::get;
    use tokio::sync::Notify;
    use tower::ServiceExt;

    use super::*;

    #[test]
    fn parses_positive_concurrency_settings_and_rejects_zero_or_garbage() {
        assert_eq!(parse_positive_usize(None, 128), Some(128));
        assert_eq!(parse_positive_usize(Some("  "), 128), Some(128));
        assert_eq!(parse_positive_usize(Some(" 64 "), 128), Some(64));
        assert_eq!(parse_positive_usize(Some("0"), 128), None);
        assert_eq!(parse_positive_usize(Some("-5"), 128), None);
        assert_eq!(parse_positive_usize(Some("many"), 128), None);
    }

    fn test_config(timeout: Duration, concurrency: usize) -> RequestGuardConfig {
        RequestGuardConfig {
            timeout,
            concurrency_limit: concurrency,
            body_limit: 1024,
            excluded_timeout_paths: &["/storage/upload"],
        }
    }

    #[tokio::test]
    async fn caught_panics_return_500_instead_of_dropping_the_connection() {
        let app = Router::new().route(
            "/panic",
            get(|| async {
                panic!("handler panic should be contained");
            }),
        );
        let app = apply_request_guard(app, test_config(Duration::from_secs(5), 8));
        let response = app
            .oneshot(HttpRequest::get("/panic").body(Body::empty()).unwrap())
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::INTERNAL_SERVER_ERROR);
    }

    #[tokio::test]
    async fn request_body_limit_rejects_oversized_bodies_before_the_handler() {
        use axum::routing::post;

        let called = Arc::new(AtomicUsize::new(0));
        let handler = {
            let called = called.clone();
            move || {
                let called = called.clone();
                async move {
                    called.fetch_add(1, Ordering::SeqCst);
                    "handled"
                }
            }
        };
        let app = apply_request_guard(
            Router::new().route("/echo", post(handler)),
            RequestGuardConfig {
                timeout: Duration::from_secs(5),
                concurrency_limit: 4,
                body_limit: 8,
                excluded_timeout_paths: &[],
            },
        );
        let response = app
            .oneshot(
                HttpRequest::post("/echo")
                    .header(header::CONTENT_LENGTH, "16")
                    .body(Body::from("0123456789abcdef"))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::PAYLOAD_TOO_LARGE);
        assert_eq!(called.load(Ordering::SeqCst), 0);
    }

    #[tokio::test]
    async fn timeout_layer_rejects_slow_requests_but_exempts_upload_paths() {
        let app = Router::new()
            .route(
                "/slow",
                get(|| async {
                    tokio::time::sleep(Duration::from_millis(80)).await;
                    "ok"
                }),
            )
            .route(
                "/storage/upload",
                get(|| async {
                    tokio::time::sleep(Duration::from_millis(40)).await;
                    "uploaded"
                }),
            );
        let app = apply_request_guard(app, test_config(Duration::from_millis(15), 8));
        let timed_out = app
            .clone()
            .oneshot(HttpRequest::get("/slow").body(Body::empty()).unwrap())
            .await
            .unwrap();
        assert_eq!(timed_out.status(), StatusCode::REQUEST_TIMEOUT);
        let upload = app
            .oneshot(
                HttpRequest::get("/storage/upload")
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(upload.status(), StatusCode::OK);
    }

    #[tokio::test]
    async fn health_endpoints_bypass_a_saturated_concurrency_limit() {
        let started = Arc::new(Notify::new());
        let release = Arc::new(Notify::new());
        let handler = {
            let started = started.clone();
            let release = release.clone();
            move || {
                let started = started.clone();
                let release = release.clone();
                async move {
                    started.notify_one();
                    release.notified().await;
                    "done"
                }
            }
        };
        let app = apply_request_guard(
            Router::new().route("/slow", get(handler)),
            test_config(Duration::from_secs(5), 1),
        );
        let in_flight = tokio::spawn({
            let app = app.clone();
            async move {
                app.oneshot(HttpRequest::get("/slow").body(Body::empty()).unwrap())
                    .await
            }
        });
        tokio::time::timeout(Duration::from_secs(1), started.notified())
            .await
            .expect("slow request acquired the only slot");
        let health = tokio::time::timeout(
            Duration::from_millis(200),
            app.clone().oneshot(
                HttpRequest::get("/actuator/health")
                    .body(Body::empty())
                    .unwrap(),
            ),
        )
        .await
        .expect("health check must not block behind the concurrency limit")
        .unwrap();
        assert_eq!(health.status(), StatusCode::OK);
        release.notify_one();
        let slow = tokio::time::timeout(Duration::from_secs(1), in_flight)
            .await
            .expect("slow request completes")
            .unwrap()
            .unwrap();
        assert_eq!(slow.status(), StatusCode::OK);
    }

    #[tokio::test]
    async fn nested_routes_keep_their_matched_path_through_the_outer_guard() {
        use axum::extract::MatchedPath;

        let app = apply_request_guard(
            Router::new().route(
                "/apis/brainid.tolim.cn/v1/widget/{id}",
                get(|matched: MatchedPath| async move { matched.as_str().to_string() }),
            ),
            test_config(Duration::from_secs(5), 4),
        );
        let response = app
            .oneshot(
                HttpRequest::get("/apis/brainid.tolim.cn/v1/widget/42")
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        let bytes = to_bytes(response.into_body(), usize::MAX).await.unwrap();
        assert_eq!(
            std::str::from_utf8(&bytes).unwrap(),
            "/apis/brainid.tolim.cn/v1/widget/{id}"
        );
    }

    #[tokio::test]
    async fn collect_body_limited_returns_small_bodies_without_copying_chunks() {
        let body = Body::from("hello");
        let buffered = collect_body_limited(body, 16).await;
        assert_eq!(
            buffered.bytes().map(|bytes| bytes.as_ref()),
            Some(&b"hello"[..])
        );
    }

    #[tokio::test]
    async fn collect_body_limited_preserves_oversized_bodies_for_downstream() {
        let stream = futures::stream::iter([
            Ok::<Bytes, axum::Error>(Bytes::from_static(b"0123")),
            Ok(Bytes::from_static(b"456789")),
        ]);
        let buffered = collect_body_limited(Body::from_stream(stream), 4).await;
        let BufferedBody::Overflow(body) = buffered else {
            panic!("body larger than the limit must report overflow");
        };
        let bytes = to_bytes(body, usize::MAX).await.unwrap();
        assert_eq!(&bytes[..], b"0123456789");
    }

    #[tokio::test]
    async fn supervise_worker_restarts_a_panicked_worker() {
        let attempts = Arc::new(AtomicUsize::new(0));
        let finished = Arc::new(Notify::new());
        let counter = attempts.clone();
        let done = finished.clone();
        let supervisor =
            supervise_worker_with_delay("test-worker", Duration::from_millis(5), move || {
                let attempt = counter.fetch_add(1, Ordering::SeqCst);
                let done = done.clone();
                tokio::spawn(async move {
                    if attempt == 0 {
                        panic!("first worker attempt panics");
                    }
                    done.notify_one();
                })
            });
        tokio::time::timeout(Duration::from_secs(2), finished.notified())
            .await
            .expect("worker is restarted after a panic");
        assert_eq!(attempts.load(Ordering::SeqCst), 2);
        supervisor.abort();
    }
}
