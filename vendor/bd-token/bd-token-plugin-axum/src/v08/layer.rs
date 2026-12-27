use bd_token_core::{router::PathAuthConfig, router::run_auth_flow};
use bd_token_plugin_common::{
    BdTokenHttpStatus, BdTokenState, CONTENT_TYPE_JSON, apply_to_typed_extensions,
    service_unavailable_json, unauthorized_json, write_json_body,
};
use http::{Request, Response};
use std::pin::Pin;
use std::task::{Context, Poll};
use tower::{Layer, Service};
use tower_08 as tower;

use crate::shared::adapter::AxumRequestSnapshot;

#[derive(Clone)]
pub struct BdTokenLayer {
    state: BdTokenState,
    path_config: Option<PathAuthConfig>,
}

impl BdTokenLayer {
    pub fn new(state: BdTokenState) -> Self {
        Self {
            state,
            path_config: None,
        }
    }

    pub fn with_path_auth(state: BdTokenState, config: PathAuthConfig) -> Self {
        Self {
            state,
            path_config: Some(config),
        }
    }
}

impl<S> Layer<S> for BdTokenLayer {
    type Service = BdTokenMiddleware<S>;

    fn layer(&self, inner: S) -> Self::Service {
        BdTokenMiddleware {
            inner,
            state: self.state.clone(),
            path_config: self.path_config.clone(),
        }
    }
}

#[derive(Clone)]
pub struct BdTokenMiddleware<S> {
    pub(crate) inner: S,
    pub(crate) state: BdTokenState,
    pub(crate) path_config: Option<PathAuthConfig>,
}

impl<S, ReqBody, ResBody> Service<Request<ReqBody>> for BdTokenMiddleware<S>
where
    S: Service<Request<ReqBody>, Response = Response<ResBody>> + Clone + Send + 'static,
    S::Future: Send + 'static,
    ReqBody: Send + 'static,
    ResBody: http_body::Body + From<Vec<u8>> + Default + Send + 'static,
{
    type Response = S::Response;
    type Error = S::Error;
    type Future = Pin<Box<dyn Future<Output = Result<Self::Response, Self::Error>> + Send>>;

    fn poll_ready(&mut self, cx: &mut Context<'_>) -> Poll<Result<(), Self::Error>> {
        self.inner.poll_ready(cx)
    }

    fn call(&mut self, mut request: Request<ReqBody>) -> Self::Future {
        let mut inner = self.inner.clone();
        let state = self.state.clone();
        let path_config = self.path_config.clone();

        Box::pin(async move {
            let snapshot = AxumRequestSnapshot::capture(&request);
            let flow = run_auth_flow(&snapshot, &state.manager, path_config.as_ref()).await;

            if flow.should_service_unavailable() {
                let body_bytes = write_json_body(&service_unavailable_json());
                let mut response = Response::new(ResBody::from(body_bytes));
                *response.status_mut() = http::StatusCode::SERVICE_UNAVAILABLE;
                response.headers_mut().insert(
                    http::header::CONTENT_TYPE,
                    http::HeaderValue::from_static(CONTENT_TYPE_JSON),
                );
                return Ok(response);
            }
            if flow.should_reject() {
                let body_bytes = write_json_body(&unauthorized_json());
                let mut response = Response::new(ResBody::from(body_bytes));
                *response.status_mut() =
                    http::StatusCode::from_u16(BdTokenHttpStatus::Unauthorized as u16)
                        .unwrap_or(http::StatusCode::UNAUTHORIZED);
                response.headers_mut().insert(
                    http::header::CONTENT_TYPE,
                    http::HeaderValue::from_static(CONTENT_TYPE_JSON),
                );
                return Ok(response);
            }

            apply_to_typed_extensions(request.extensions_mut(), &flow);

            flow.run(inner.call(request)).await
        })
    }
}
