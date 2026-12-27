use std::task::{Context, Poll};

use bd_token_plugin_common::{
    BdLoginId, CONTENT_TYPE_JSON, forbidden_json, unauthorized_json, write_json_body,
};
use http::{Request, Response, StatusCode};
use tower::{Layer, Service};
use tower_08 as tower;

#[derive(Clone)]
pub struct BdCheckLoginLayer;

impl Default for BdCheckLoginLayer {
    fn default() -> Self {
        Self::new()
    }
}

impl BdCheckLoginLayer {
    pub fn new() -> Self {
        Self
    }
}

impl<S> Layer<S> for BdCheckLoginLayer {
    type Service = BdCheckLoginMiddleware<S>;

    fn layer(&self, inner: S) -> Self::Service {
        BdCheckLoginMiddleware { inner }
    }
}

#[derive(Clone)]
pub struct BdCheckLoginMiddleware<S> {
    inner: S,
}

#[derive(Clone)]
pub struct BdCheckPermissionLayer {
    permission: String,
}

impl BdCheckPermissionLayer {
    pub fn new(permission: impl Into<String>) -> Self {
        Self {
            permission: permission.into(),
        }
    }
}

impl<S> Layer<S> for BdCheckPermissionLayer {
    type Service = BdCheckPermissionMiddleware<S>;

    fn layer(&self, inner: S) -> Self::Service {
        BdCheckPermissionMiddleware {
            inner,
            permission: self.permission.clone(),
        }
    }
}

#[derive(Clone)]
pub struct BdCheckPermissionMiddleware<S> {
    inner: S,
    permission: String,
}

impl<S, ReqBody, ResBody> Service<Request<ReqBody>> for BdCheckLoginMiddleware<S>
where
    S: Service<Request<ReqBody>, Response = Response<ResBody>> + Clone + Send + 'static,
    S::Future: Send + 'static,
    ReqBody: Send + 'static,
    ResBody: http_body::Body + From<Vec<u8>> + Default + Send + 'static,
{
    type Response = S::Response;
    type Error = S::Error;
    type Future =
        std::pin::Pin<Box<dyn Future<Output = Result<Self::Response, Self::Error>> + Send>>;

    fn poll_ready(&mut self, cx: &mut Context<'_>) -> Poll<Result<(), Self::Error>> {
        self.inner.poll_ready(cx)
    }

    fn call(&mut self, request: Request<ReqBody>) -> Self::Future {
        let mut inner = self.inner.clone();

        Box::pin(async move {
            if request.extensions().get::<BdLoginId>().is_none() {
                let body_bytes = write_json_body(&unauthorized_json());
                let mut response = Response::new(ResBody::from(body_bytes));
                *response.status_mut() = StatusCode::UNAUTHORIZED;
                response.headers_mut().insert(
                    http::header::CONTENT_TYPE,
                    http::HeaderValue::from_static(CONTENT_TYPE_JSON),
                );
                return Ok(response);
            }

            inner.call(request).await
        })
    }
}

impl<S, ReqBody, ResBody> Service<Request<ReqBody>> for BdCheckPermissionMiddleware<S>
where
    S: Service<Request<ReqBody>, Response = Response<ResBody>> + Clone + Send + 'static,
    S::Future: Send + 'static,
    ReqBody: Send + 'static,
    ResBody: http_body::Body + From<Vec<u8>> + Default + Send + 'static,
{
    type Response = S::Response;
    type Error = S::Error;
    type Future =
        std::pin::Pin<Box<dyn Future<Output = Result<Self::Response, Self::Error>> + Send>>;

    fn poll_ready(&mut self, cx: &mut Context<'_>) -> Poll<Result<(), Self::Error>> {
        self.inner.poll_ready(cx)
    }

    fn call(&mut self, request: Request<ReqBody>) -> Self::Future {
        let mut inner = self.inner.clone();
        let permission = self.permission.clone();

        Box::pin(async move {
            if let Some(bd_login_id) = request.extensions().get::<BdLoginId>()
                && bd_token_core::StpUtil::has_permission(bd_login_id.as_str(), &permission).await
            {
                return inner.call(request).await;
            }

            let body_bytes = write_json_body(&forbidden_json(None));
            let mut response = Response::new(ResBody::from(body_bytes));
            *response.status_mut() = StatusCode::FORBIDDEN;
            response.headers_mut().insert(
                http::header::CONTENT_TYPE,
                http::HeaderValue::from_static(CONTENT_TYPE_JSON),
            );

            Ok(response)
        })
    }
}
