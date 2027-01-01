use std::collections::HashMap;
use std::convert::Infallible;
use std::sync::Arc;

use axum::body::{Body, to_bytes};
use axum::extract::{FromRequestParts, Request, State};
use axum::http::request::Parts;
use axum::http::{HeaderMap, HeaderName, HeaderValue, Method, StatusCode, header};
use axum::response::{IntoResponse, Response};
use axum::routing::any;
use axum::{Router, middleware};
use serde_json::json;

use crate::auth::{BrainIDAuth, resolve_authenticated_session};
use crate::error::BrainIDError;
use crate::model::{AuthResult, SdkRequest, SdkResponse};

const AXIUM_BODY_LIMIT_BYTES: usize = 8 * 1024 * 1024;

/// Axum adapter wrapper around the SDK router.
#[derive(Clone)]
pub struct BrainIDRouter {
    auth: Arc<BrainIDAuth>,
}

impl BrainIDRouter {
    pub fn new(auth: Arc<BrainIDAuth>) -> Self {
        Self { auth }
    }

    pub fn auth(&self) -> &Arc<BrainIDAuth> {
        &self.auth
    }

    pub fn router(&self) -> Router {
        router(self.auth.clone())
    }

    pub fn into_router(self) -> Router {
        router(self.auth)
    }
}

/// Build an `axum::Router` mounting login, callback, logout notification, logout and session check.
pub fn router(auth: Arc<BrainIDAuth>) -> Router {
    let config = auth.config().clone();
    Router::new()
        .route(&config.login_path, any(login_handler))
        .route(&config.callback_path, any(callback_handler))
        .route(
            &config.logout_notification_path(),
            any(logout_notification_handler),
        )
        .route(&config.logout_path, any(logout_handler))
        .route(&config.session_check_path, any(session_check_handler))
        .with_state(auth)
}

async fn login_handler(State(auth): State<Arc<BrainIDAuth>>, req: Request) -> Response {
    if req.method() != Method::GET {
        return method_not_allowed("GET");
    }
    let query = query_map(req.uri().query());
    let redirect_after = query.get("redirect_after").map(String::as_str);
    match auth.start_login(redirect_after).await {
        Ok(start) => {
            let mut response = SdkResponse::new(302);
            response.set_header("Location", &start.url);
            response.set_header("Set-Cookie", &auth.state_cookie_header(&start.state));
            response.set_header("Cache-Control", "no-store");
            sdk_response_to_axum(response)
        }
        Err(error) => error_response(500, "server_error", &error.public_reason()),
    }
}

async fn callback_handler(State(auth): State<Arc<BrainIDAuth>>, req: Request) -> Response {
    let method = req.method().clone();
    if method != Method::GET && method != Method::POST {
        return method_not_allowed("GET, POST");
    }
    let cookie_header = cookie_header(req.headers());
    let login_state_cookie = cookie_header.as_deref().and_then(|header| {
        crate::auth::extract_cookie_value(header, &auth.config().login_state_cookie_name())
    });
    let mut params = query_map(req.uri().query());
    if method == Method::POST {
        let (parts, body) = req.into_parts();
        let content_type = parts
            .headers
            .get(header::CONTENT_TYPE)
            .and_then(|value| value.to_str().ok())
            .unwrap_or("")
            .split(';')
            .next()
            .unwrap_or("")
            .trim()
            .to_ascii_lowercase();
        let body_bytes = match to_bytes(body, AXIUM_BODY_LIMIT_BYTES).await {
            Ok(bytes) => bytes.to_vec(),
            Err(_) => {
                return error_response(400, "invalid_request", "body too large");
            }
        };
        if content_type == "application/x-www-form-urlencoded"
            || (content_type.is_empty() && !body_bytes.is_empty())
        {
            for (key, value) in url::form_urlencoded::parse(&body_bytes) {
                params.insert(key.into_owned(), value.into_owned());
            }
        }
    }
    match auth
        .handle_callback_with_state(&params, login_state_cookie.as_deref())
        .await
    {
        Ok(result) => {
            let location =
                if result.redirect_after.starts_with('/') && !result.redirect_after.starts_with("//")
                {
                    result.redirect_after.clone()
                } else {
                    "/".to_string()
                };
            let mut response = SdkResponse::new(302);
            response.set_header("Location", &location);
            response.set_header(
                "Set-Cookie",
                &auth.session_cookie_header(&result.session.session_id),
            );
            response.add_header("Set-Cookie", &auth.clear_state_cookie_header());
            response.set_header("Cache-Control", "no-store");
            sdk_response_to_axum(response)
        }
        Err(error) => {
            let status = if matches!(
                error,
                BrainIDError::ServerError(_) | BrainIDError::StorageError(_)
            ) {
                500
            } else {
                400
            };
            let code = if status == 500 {
                "server_error"
            } else {
                "invalid_request"
            };
            error_response(status, code, &error.public_reason())
        }
    }
}

async fn logout_notification_handler(
    State(auth): State<Arc<BrainIDAuth>>,
    req: Request,
) -> Response {
    let (parts, body) = req.into_parts();
    let method = parts.method.as_str().to_string();
    let content_type = parts
        .headers
        .get(header::CONTENT_TYPE)
        .and_then(|value| value.to_str().ok())
        .map(str::to_string);
    let query = query_map(parts.uri.query());
    if !method.eq_ignore_ascii_case("POST") {
        let request = SdkRequest {
            method,
            content_type,
            query,
            body: Vec::new(),
        };
        return sdk_response_to_axum(auth.handle_logout_notification(request).await);
    }
    let body_bytes = match to_bytes(body, AXIUM_BODY_LIMIT_BYTES).await {
        Ok(bytes) => bytes.to_vec(),
        Err(_) => {
            return sdk_response_to_axum(error_sdk_response(
                400,
                "invalid_request",
                "body too large",
            ));
        }
    };
    if body_bytes.len() > crate::model::MAX_LOGOUT_NOTIFICATION_BODY_BYTES {
        return sdk_response_to_axum(error_sdk_response(
            400,
            "invalid_request",
            "body too large",
        ));
    }
    let request = SdkRequest {
        method,
        content_type,
        query,
        body: body_bytes,
    };
    sdk_response_to_axum(auth.handle_logout_notification(request).await)
}

async fn logout_handler(State(auth): State<Arc<BrainIDAuth>>, req: Request) -> Response {
    if req.method() != Method::GET && req.method() != Method::POST {
        return method_not_allowed("GET, POST");
    }
    let cookie = cookie_header(req.headers());
    let response = auth
        .handle_local_logout_cookie(cookie.as_deref())
        .await;
    sdk_response_to_axum(response)
}

async fn session_check_handler(State(auth): State<Arc<BrainIDAuth>>, req: Request) -> Response {
    let method = req.method().as_str().to_string();
    let cookie = cookie_header(req.headers());
    let authorization = single_header(req.headers(), header::AUTHORIZATION);
    let response = auth
        .handle_session_check_for_method(&method, cookie.as_deref(), authorization.as_deref())
        .await;
    sdk_response_to_axum(response)
}

fn query_map(query: Option<&str>) -> HashMap<String, String> {
    let mut map = HashMap::new();
    if let Some(query) = query {
        for (key, value) in url::form_urlencoded::parse(query.as_bytes()) {
            map.insert(key.into_owned(), value.into_owned());
        }
    }
    map
}

fn cookie_header(headers: &HeaderMap) -> Option<String> {
    let values: Vec<&str> = headers
        .get_all(header::COOKIE)
        .iter()
        .filter_map(|value| value.to_str().ok())
        .collect();
    if values.is_empty() {
        None
    } else {
        Some(values.join("; "))
    }
}

fn single_header(headers: &HeaderMap, name: HeaderName) -> Option<String> {
    headers
        .get(name)
        .and_then(|value| value.to_str().ok())
        .map(str::to_string)
}

fn method_not_allowed(allow: &str) -> Response {
    let mut response = SdkResponse::json(405, &json!({"error": "method_not_allowed"}));
    response.set_header("Allow", allow);
    sdk_response_to_axum(response)
}

fn error_sdk_response(status: u16, error: &str, description: &str) -> SdkResponse {
    SdkResponse::json(
        status,
        &json!({"error": error, "error_description": description}),
    )
}

fn error_response(status: u16, error: &str, description: &str) -> Response {
    sdk_response_to_axum(error_sdk_response(status, error, description))
}

/// Convert an SDK response into an axum response.
pub fn sdk_response_to_axum(response: SdkResponse) -> Response {
    let status = StatusCode::from_u16(response.status).unwrap_or(StatusCode::INTERNAL_SERVER_ERROR);
    let mut builder = Response::builder().status(status);
    for (name, value) in &response.headers {
        if let (Ok(name), Ok(value)) = (
            HeaderName::from_bytes(name.as_bytes()),
            HeaderValue::from_str(value),
        ) {
            builder = builder.header(name, value);
        }
    }
    builder
        .body(Body::from(response.body))
        .unwrap_or_else(|_| StatusCode::INTERNAL_SERVER_ERROR.into_response())
}

impl SdkResponse {
    pub fn into_axum_response(self) -> Response {
        sdk_response_to_axum(self)
    }
}

/// Optional authentication extractor (requires router state `Arc<BrainIDAuth>`).
#[derive(Debug, Clone)]
pub struct AuthSession(pub Option<AuthResult>);

/// Authenticated extractor that rejects unauthenticated requests with 401 JSON.
#[derive(Debug, Clone)]
pub struct RequireAuth(pub AuthResult);

impl FromRequestParts<Arc<BrainIDAuth>> for AuthSession {
    type Rejection = Infallible;

    async fn from_request_parts(
        parts: &mut Parts,
        state: &Arc<BrainIDAuth>,
    ) -> Result<Self, Self::Rejection> {
        let result = authenticate_request_headers(state, &parts.headers).await;
        Ok(AuthSession(result))
    }
}

impl FromRequestParts<Arc<BrainIDAuth>> for RequireAuth {
    type Rejection = Response;

    async fn from_request_parts(
        parts: &mut Parts,
        state: &Arc<BrainIDAuth>,
    ) -> Result<Self, Self::Rejection> {
        match authenticate_request_headers(state, &parts.headers).await {
            Some(result) => Ok(RequireAuth(result)),
            None => Err(sdk_response_to_axum(SdkResponse::json(
                401,
                &json!({"authenticated": false}),
            ))),
        }
    }
}

/// Authenticate a request from its `Cookie` / `Authorization` headers.
pub async fn authenticate_request_headers(
    auth: &BrainIDAuth,
    headers: &HeaderMap,
) -> Option<AuthResult> {
    let cookie = cookie_header(headers);
    let authorization = single_header(headers, header::AUTHORIZATION);
    resolve_authenticated_session(auth, cookie.as_deref(), authorization.as_deref()).await
}

/// Middleware that resolves the current principal and stores it in request extensions.
pub async fn auth_middleware(
    State(auth): State<Arc<BrainIDAuth>>,
    mut request: Request,
    next: middleware::Next,
) -> Response {
    if let Some(result) = authenticate_request_headers(&auth, request.headers()).await {
        request.extensions_mut().insert(result);
    }
    next.run(request).await
}

/// Attach the authentication extension middleware to an existing router.
pub fn attach_auth_layer(router: Router, auth: Arc<BrainIDAuth>) -> Router {
    router.layer(middleware::from_fn_with_state(auth, auth_middleware))
}
