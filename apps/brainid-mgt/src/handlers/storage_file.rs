use std::collections::HashMap;
use std::sync::Arc;

use axum::Router;
use axum::extract::multipart::MultipartError;
use axum::extract::{DefaultBodyLimit, FromRequest, Multipart, Query, Request, State};
use axum::http::StatusCode;
use axum::response::{IntoResponse, Response};
use axum::routing::{get, post};
use brainid_communal::storage::controller::{
    MAX_UPLOAD_BODY_LIMIT, MAX_UPLOAD_FILE_SIZE, StorageFileController, upload_size_exceeded_body,
    validate_upload_content_type,
};
use brainid_communal::storage::factory::cached_storage_from_setting_value;
use brainid_communal::storage::{Storage, StorageProviderException};
use brainid_core::setting::storage_provider_setting_constants::STORAGE_PROVIDER_KEY;
use brainid_core::web;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;

use crate::handlers::ApiError;
use crate::services::wire::error_response;
use crate::state::AppState;

pub fn router() -> Router<AppState> {
    Router::new()
        .route(&format!("{}/storage/upload", web::API_PREFIX), post(upload))
        .route(&format!("{}/storage/get", web::API_PREFIX), get(get_url))
        .layer(DefaultBodyLimit::max(MAX_UPLOAD_BODY_LIMIT))
}

async fn resolve_storage(state: &AppState) -> Result<Arc<dyn Storage>, ApiError> {
    let value: Option<Option<String>> = sqlx::query_scalar(
        "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
    )
    .bind(STORAGE_PROVIDER_KEY)
    .fetch_optional(&state.pool)
    .await?;
    let aes_secret = crate::handlers::db::aes_secret(&state.pool).await?;
    Ok(cached_storage_from_setting_value(
        value.flatten().as_deref(),
        aes_secret.as_deref(),
    ))
}

async fn upload(State(state): State<AppState>, request: Request) -> Response {
    let storage = match resolve_storage(&state).await {
        Ok(storage) => storage,
        Err(error) => return error.into_response(),
    };
    handle_upload(storage, request).await
}

async fn get_url(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> Response {
    let storage = match resolve_storage(&state).await {
        Ok(storage) => storage,
        Err(error) => return error.into_response(),
    };
    let path = query.get("path").map(String::as_str).unwrap_or_default();
    handle_get(storage, path).await
}

async fn handle_upload(storage: Arc<dyn Storage>, request: Request) -> Response {
    let mut multipart = match Multipart::from_request(request, &()).await {
        Ok(multipart) => multipart,
        Err(_) => return invalid_parameters_response(),
    };
    let mut uploaded = None;
    loop {
        let field = match multipart.next_field().await {
            Ok(Some(field)) => field,
            Ok(None) => break,
            Err(error) => return multipart_error_response(error),
        };
        let mut field = field;
        if field.name() != Some("file") {
            while let Ok(Some(_)) = field.chunk().await {}
            continue;
        }
        let file_name = field.file_name().unwrap_or_default().to_string();
        let content_type = field.content_type().map(str::to_string);
        // Reject disallowed media types before reading the file into memory.
        if let Err(error) = validate_upload_content_type(content_type.as_deref()) {
            return storage_error_response(error);
        }
        let mut data = Vec::new();
        loop {
            match field.chunk().await {
                Ok(Some(chunk)) => {
                    if data.len().saturating_add(chunk.len()) > MAX_UPLOAD_FILE_SIZE {
                        return web::json_response(&upload_size_exceeded_body());
                    }
                    data.extend_from_slice(&chunk);
                }
                Ok(None) => break,
                Err(error) => return multipart_error_response(error),
            }
        }
        uploaded = Some((file_name, content_type, data));
        break;
    }
    let Some((file_name, content_type, data)) = uploaded else {
        return invalid_parameters_response();
    };
    let controller = StorageFileController::new(storage);
    match controller
        .upload_file_owned(&file_name, content_type.as_deref(), data)
        .await
    {
        Ok(url) => web::json_response(&ApiRestResult::ok(url)),
        Err(error) => storage_error_response(error),
    }
}

async fn handle_get(storage: Arc<dyn Storage>, path: &str) -> Response {
    let controller = StorageFileController::new(storage);
    match controller.get_url(path).await {
        Ok(url) => web::json_response(&ApiRestResult::ok(url)),
        Err(error) => storage_error_response(error),
    }
}

fn storage_error_response(error: StorageProviderException) -> Response {
    error_response(&error.into_brain_id_exception())
}

fn invalid_parameters_response() -> Response {
    error_response(&BrainIdException::with_status(
        Messages::get0("error.support.params.invalid"),
        400,
    ))
}

fn multipart_error_response(error: MultipartError) -> Response {
    if error.status() == StatusCode::PAYLOAD_TOO_LARGE {
        web::json_response(&upload_size_exceeded_body())
    } else {
        invalid_parameters_response()
    }
}

#[cfg(test)]
mod tests {
    use async_trait::async_trait;
    use axum::body::Body;
    use axum::http::Request as HttpRequest;
    use axum::middleware;
    use serde_json::Value;
    use sqlx::postgres::PgPoolOptions;
    use tower::ServiceExt;

    use super::*;
    use crate::admin_guard::require_admin;

    struct MockStorage {
        uploads: std::sync::Mutex<Vec<(String, Vec<u8>)>>,
        downloads: std::sync::Mutex<Vec<String>>,
    }

    impl MockStorage {
        fn new() -> Arc<Self> {
            Arc::new(Self {
                uploads: std::sync::Mutex::new(Vec::new()),
                downloads: std::sync::Mutex::new(Vec::new()),
            })
        }
    }

    #[async_trait]
    impl Storage for MockStorage {
        async fn upload(
            &self,
            file_name: &str,
            data: &[u8],
        ) -> Result<String, StorageProviderException> {
            self.uploads
                .lock()
                .unwrap()
                .push((file_name.to_string(), data.to_vec()));
            Ok("https://cdn.example.com/uploaded.png".to_string())
        }

        async fn download(&self, path: &str) -> Result<String, StorageProviderException> {
            self.downloads.lock().unwrap().push(path.to_string());
            Ok("https://cdn.example.com/downloaded.png".to_string())
        }
    }

    fn lazy_state() -> AppState {
        let pool = PgPoolOptions::new()
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .expect("lazy pool");
        let client = redis::Client::open("redis://127.0.0.1:1").expect("redis client");
        let redis = client
            .get_connection_manager_lazy(redis::aio::ConnectionManagerConfig::new())
            .expect("lazy connection manager");
        let audit = brainid_audit::runtime::AuditRuntime::from_env(pool.clone());
        let oidc_client =
            crate::oidc_client::OidcClientState::production(pool.clone(), redis.clone());
        AppState {
            pool,
            redis,
            rabbitmq: None,
            audit,
            identity_sources: std::sync::Arc::new(std::sync::OnceLock::new()),
            oidc_client,
        }
    }

    fn multipart_request(filename: &str, content_type: &str, data: &[u8]) -> Request {
        let boundary = "brainid-boundary";
        let mut body = Vec::new();
        body.extend_from_slice(
            format!(
                "--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{filename}\"\r\nContent-Type: {content_type}\r\n\r\n"
            )
            .as_bytes(),
        );
        body.extend_from_slice(data);
        body.extend_from_slice(format!("\r\n--{boundary}--\r\n").as_bytes());
        HttpRequest::builder()
            .method("POST")
            .uri("/apis/brainid.tolim.cn/v1/storage/upload")
            .header(
                "content-type",
                format!("multipart/form-data; boundary={boundary}"),
            )
            .body(Body::from(body))
            .unwrap()
    }

    async fn response_json(response: Response) -> Value {
        let bytes = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        serde_json::from_slice(&bytes).unwrap()
    }

    #[tokio::test]
    async fn upload_reads_the_multipart_file_and_returns_the_storage_url() {
        let storage = MockStorage::new();
        let response = handle_upload(
            storage.clone(),
            multipart_request("logo.png", "image/png", b"abc"),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let json = response_json(response).await;
        assert_eq!(json["result"], "https://cdn.example.com/uploaded.png");
        assert_eq!(json["success"], true);
        let uploads = storage.uploads.lock().unwrap();
        assert_eq!(uploads.len(), 1);
        assert_eq!(uploads[0].0, "logo.png");
        assert_eq!(uploads[0].1, b"abc");
    }

    #[tokio::test]
    async fn upload_rejects_unsupported_content_types_and_missing_files() {
        let storage = MockStorage::new();
        let response = handle_upload(
            storage.clone(),
            multipart_request("notes.txt", "text/plain", b"abc"),
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let json = response_json(response).await;
        assert_eq!(
            json["message"],
            Messages::get0("error.communal.storage.file.unsupported_type")
        );
        assert!(storage.uploads.lock().unwrap().is_empty());

        let request = HttpRequest::builder()
            .method("POST")
            .uri("/apis/brainid.tolim.cn/v1/storage/upload")
            .header("content-type", "multipart/form-data; boundary=empty")
            .body(Body::from("--empty--\r\n"))
            .unwrap();
        let response = handle_upload(storage, request).await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    }

    #[tokio::test]
    async fn get_url_downloads_only_safe_paths() {
        let storage = MockStorage::new();
        let response = handle_get(storage.clone(), "BrainID/file.png").await;
        assert_eq!(response.status(), StatusCode::OK);
        let json = response_json(response).await;
        assert_eq!(json["result"], "https://cdn.example.com/downloaded.png");
        assert_eq!(
            storage.downloads.lock().unwrap().as_slice(),
            ["BrainID/file.png"]
        );

        let response = handle_get(storage.clone(), "../secret").await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert!(storage.downloads.lock().unwrap().len() == 1);
    }

    #[tokio::test]
    async fn storage_routes_require_an_admin_session_and_expose_their_methods() {
        let state = lazy_state();
        let unprotected = router().with_state(state.clone());
        for (method, uri) in [
            (
                axum::http::Method::GET,
                "/apis/brainid.tolim.cn/v1/storage/upload",
            ),
            (
                axum::http::Method::POST,
                "/apis/brainid.tolim.cn/v1/storage/get?path=BrainID/file.png",
            ),
        ] {
            let response = unprotected
                .clone()
                .oneshot(
                    HttpRequest::builder()
                        .method(method)
                        .uri(uri)
                        .body(Body::empty())
                        .unwrap(),
                )
                .await
                .unwrap();
            assert_eq!(response.status(), StatusCode::METHOD_NOT_ALLOWED, "{uri}");
        }

        let protected = crate::handlers::router()
            .layer(middleware::from_fn_with_state(state.clone(), require_admin))
            .with_state(state);
        for (method, uri) in [
            (
                axum::http::Method::POST,
                "/apis/brainid.tolim.cn/v1/storage/upload",
            ),
            (
                axum::http::Method::GET,
                "/apis/brainid.tolim.cn/v1/storage/get?path=BrainID/file.png",
            ),
        ] {
            let response = protected
                .clone()
                .oneshot(
                    HttpRequest::builder()
                        .method(method)
                        .uri(uri)
                        .body(Body::empty())
                        .unwrap(),
                )
                .await
                .unwrap();
            assert_eq!(response.status(), StatusCode::UNAUTHORIZED, "{uri}");
        }
    }
}
