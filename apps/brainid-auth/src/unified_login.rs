use axum::extract::{OriginalUri, Path, RawQuery, Request, State};
use axum::http::{Method, StatusCode, Uri};
use axum::response::{IntoResponse, Response};
use brainid_application_core::exception::{
    app_not_config_exception, app_not_enable_exception, app_not_exist_exception,
};
use brainid_communal::enums::app::AppProtocol;
use brainid_protocol_hosting::protocol::ProtocolEndpointKind;
use brainid_protocol_hosting::protocol_support;
use brainid_protocol_hosting::{cas_hosting, form_hosting, jwt_hosting, saml_hosting};
use brainid_support::i18n::Messages;

use crate::AppState;

const MAX_UNIFIED_LOGIN_BODY_BYTES: usize = 2_097_152;

pub async fn unified_login(
    State(state): State<AppState>,
    Path(app_code): Path<String>,
    request: Request,
) -> Response {
    let method = request.method().clone();
    if method != Method::GET && method != Method::POST {
        return StatusCode::METHOD_NOT_ALLOWED.into_response();
    }
    let row = match sqlx::query_as::<_, (Option<String>, Option<bool>)>(
        "SELECT protocol_, is_enabled FROM brainid_app WHERE code_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
    )
    .bind(&app_code)
    .fetch_optional(&state.pool)
    .await
    {
        Ok(Some(row)) => row,
        Ok(None) => return brainid_auth::error::exception_response(&app_not_exist_exception()),
        Err(error) => {
            tracing::error!(%error, "{}", Messages::get0("log.auth.unified_login.dispatch_failed"));
            return StatusCode::INTERNAL_SERVER_ERROR.into_response();
        }
    };
    if row.1 != Some(true) {
        return brainid_auth::error::exception_response(&app_not_enable_exception());
    }
    let Some(protocol) = row.0.as_deref().and_then(AppProtocol::from_code) else {
        return brainid_auth::error::exception_response(&app_not_config_exception());
    };
    let request = if method == Method::POST {
        match csrf_kind(protocol) {
            Some(kind) => {
                match protocol_support::protocol_sso_post_csrf_gate(&state.protocol, kind, request)
                    .await
                {
                    Ok(request) => request,
                    Err(response) => return response,
                }
            }
            None => request,
        }
    } else {
        request
    };
    let canonical = canonical_path(protocol, &app_code);
    let original_uri = request.uri().clone();
    let (mut parts, body) = request.into_parts();
    let Some(uri) = canonical_uri(&canonical, &parts.uri) else {
        return brainid_auth::error::exception_response(&app_not_config_exception());
    };
    parts.uri = uri.clone();
    match protocol {
        AppProtocol::Oidc => {
            let bytes = match axum::body::to_bytes(body, MAX_UNIFIED_LOGIN_BODY_BYTES).await {
                Ok(bytes) => bytes,
                Err(_) => {
                    return (
                        StatusCode::PAYLOAD_TOO_LARGE,
                        "Failed to buffer the request body: length limit exceeded",
                    )
                        .into_response();
                }
            };
            brainid_auth::oidc_app::authorize_for_app(
                state.app_oidc.clone(),
                app_code,
                parts.method,
                parts.uri,
                parts.headers,
                bytes,
            )
            .await
        }
        AppProtocol::Cas => {
            let headers = parts.headers.clone();
            let raw_query = parts.uri.query().map(str::to_string);
            let request = Request::from_parts(parts, body);
            brainid_protocol_hosting::error::with_request_path(
                canonical.clone(),
                cas_hosting::cas_dispatch(
                    State(state.protocol.clone()),
                    headers,
                    method,
                    Path((app_code, "login".to_string())),
                    RawQuery(raw_query),
                    OriginalUri(original_uri),
                    request,
                ),
            )
            .await
        }
        AppProtocol::Form => {
            let request = Request::from_parts(parts, body);
            brainid_protocol_hosting::error::with_request_path(
                canonical,
                form_hosting::form_dispatch(State(state.protocol.clone()), Path(app_code), request),
            )
            .await
        }
        AppProtocol::Jwt => {
            let request = Request::from_parts(parts, body);
            brainid_protocol_hosting::error::with_request_path(
                canonical,
                jwt_hosting::jwt_sso_dispatch(
                    State(state.protocol.clone()),
                    Path(app_code),
                    request,
                ),
            )
            .await
        }
        AppProtocol::Saml => {
            let request = Request::from_parts(parts, body);
            brainid_protocol_hosting::error::with_request_path(
                canonical,
                saml_hosting::saml_sso_dispatch(
                    State(state.protocol.clone()),
                    Path(app_code),
                    request,
                ),
            )
            .await
        }
    }
}

fn csrf_kind(protocol: AppProtocol) -> Option<ProtocolEndpointKind> {
    match protocol {
        AppProtocol::Form => Some(ProtocolEndpointKind::Form),
        AppProtocol::Jwt => Some(ProtocolEndpointKind::Jwt),
        AppProtocol::Cas => Some(ProtocolEndpointKind::Cas),
        AppProtocol::Saml => Some(ProtocolEndpointKind::Saml),
        AppProtocol::Oidc => None,
    }
}

fn canonical_path(protocol: AppProtocol, app_code: &str) -> String {
    match protocol {
        AppProtocol::Oidc => format!("/connect/{app_code}/authorize"),
        AppProtocol::Saml => format!("/connect/{app_code}/saml/sso"),
        AppProtocol::Cas => format!("/connect/{app_code}/cas/login"),
        AppProtocol::Jwt => format!("/connect/{app_code}/jwt/sso"),
        AppProtocol::Form => format!("/connect/{app_code}/form/sso"),
    }
}

fn canonical_uri(canonical: &str, original: &Uri) -> Option<Uri> {
    let query = original
        .query()
        .map(|value| format!("?{value}"))
        .unwrap_or_default();
    format!("{canonical}{query}").parse().ok()
}

#[cfg(test)]
mod tests {
    use super::*;
    use axum::Router;
    use axum::body::Body;
    use axum::http::Request as HttpRequest;
    use axum::routing::get;
    use tower::ServiceExt;

    #[test]
    fn maps_each_protocol_to_its_canonical_login_endpoint() {
        assert_eq!(
            canonical_path(AppProtocol::Oidc, "app"),
            "/connect/app/authorize"
        );
        assert_eq!(
            canonical_path(AppProtocol::Saml, "app"),
            "/connect/app/saml/sso"
        );
        assert_eq!(
            canonical_path(AppProtocol::Cas, "app"),
            "/connect/app/cas/login"
        );
        assert_eq!(
            canonical_path(AppProtocol::Jwt, "app"),
            "/connect/app/jwt/sso"
        );
        assert_eq!(
            canonical_path(AppProtocol::Form, "app"),
            "/connect/app/form/sso"
        );
    }

    #[test]
    fn preserves_protocol_query_parameters() {
        let original: Uri = "/connect/app/login?client_id=c&state=s".parse().unwrap();
        let rewritten = canonical_uri("/connect/app/authorize", &original).unwrap();
        assert_eq!(rewritten.path(), "/connect/app/authorize");
        assert_eq!(rewritten.query(), Some("client_id=c&state=s"));
    }

    #[test]
    fn csrf_awareness_covers_browser_post_protocols() {
        assert_eq!(
            csrf_kind(AppProtocol::Form),
            Some(ProtocolEndpointKind::Form)
        );
        assert_eq!(csrf_kind(AppProtocol::Jwt), Some(ProtocolEndpointKind::Jwt));
        assert_eq!(csrf_kind(AppProtocol::Cas), Some(ProtocolEndpointKind::Cas));
        assert_eq!(
            csrf_kind(AppProtocol::Saml),
            Some(ProtocolEndpointKind::Saml)
        );
        assert_eq!(csrf_kind(AppProtocol::Oidc), None);
    }

    #[tokio::test]
    async fn canonical_endpoint_accepts_the_single_rewritten_app_code() {
        let app = Router::new().route(
            "/connect/{appCode}/authorize",
            get(|Path(app_code): Path<String>| async move { app_code }),
        );
        let response = app
            .oneshot(
                HttpRequest::builder()
                    .uri("/connect/app/authorize")
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
    }
}
