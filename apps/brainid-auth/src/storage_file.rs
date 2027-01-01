use std::collections::HashMap;
use std::sync::Arc;

use axum::Router;
use axum::extract::multipart::MultipartError;
use axum::extract::{DefaultBodyLimit, FromRef, FromRequest, Multipart, Query, Request, State};
use axum::http::{HeaderMap, StatusCode, header};
use axum::response::Response;
use axum::routing::{get, post};
use brainid_communal::constant::setting_constants::AES_SECRET;
use brainid_communal::storage::controller::{
    StorageFileController, upload_size_exceeded_body_for_megabytes,
};
use brainid_communal::storage::{Storage, StorageProviderException, storage_from_setting_value};
use brainid_core::setting::storage_provider_setting_constants::STORAGE_PROVIDER_KEY;
use brainid_core::web;
use brainid_support::constant::API_PATH;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use redis::aio::ConnectionManager;
use sqlx::PgPool;

use crate::error::exception_response;
use crate::infra::RedisSessionStore;
use crate::oidc_http::SESSION_AUTHENTICATION_ATTRIBUTE;
use crate::ports::SessionAttributes;

const AUTH_MAX_UPLOAD_FILE_SIZE: usize = 1024 * 1024;
const AUTH_MAX_UPLOAD_BODY_LIMIT: usize = 10 * 1024 * 1024;
const AUTH_MAX_UPLOAD_FILE_SIZE_MEGABYTES: u64 = 1;

#[derive(Debug, Clone)]
pub struct StorageHttpState {
    pub pool: PgPool,
    pub redis: ConnectionManager,
}

impl StorageHttpState {
    pub fn new(pool: PgPool, redis: ConnectionManager) -> Self {
        Self { pool, redis }
    }
}

pub fn router<S>() -> Router<S>
where
    S: Clone + Send + Sync + 'static,
    StorageHttpState: FromRef<S>,
{
    Router::new()
        .route(&format!("{API_PATH}/storage/upload"), post(upload))
        .route(&format!("{API_PATH}/storage/get"), get(get_url))
        .layer(DefaultBodyLimit::max(AUTH_MAX_UPLOAD_BODY_LIMIT))
}

fn session_id_from_headers(headers: &HeaderMap) -> Option<String> {
    let cookie = headers.get(header::COOKIE)?.to_str().ok()?;
    let value = web::cookie_value(cookie, web::SESSION_COOKIE_NAME)?;
    web::parse_session_cookie(&value)
}

async fn is_authenticated(
    state: &StorageHttpState,
    headers: &HeaderMap,
) -> Result<bool, BrainIdException> {
    let Some(session_id) = session_id_from_headers(headers) else {
        return Ok(false);
    };
    let store = RedisSessionStore::new(state.redis.clone());
    let value =
        SessionAttributes::get(&store, &session_id, SESSION_AUTHENTICATION_ATTRIBUTE).await?;
    Ok(value.is_some_and(|value| {
        value
            .get("authenticated")
            .and_then(serde_json::Value::as_bool)
            == Some(true)
    }))
}

async fn resolve_storage(state: &StorageHttpState) -> Result<Arc<dyn Storage>, BrainIdException> {
    let value: Option<Option<String>> = sqlx::query_scalar(
        "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
    )
    .bind(STORAGE_PROVIDER_KEY)
    .fetch_optional(&state.pool)
    .await
    .map_err(|error| {
        tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.auth.storage_setting_read_failed"));
        BrainIdException::new(Messages::get0("error.status.ex900009"))
    })?;
    let aes_secret: Option<String> = sqlx::query_scalar(
        "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
    )
    .bind(AES_SECRET)
    .fetch_optional(&state.pool)
    .await
    .map_err(|_| BrainIdException::new(Messages::get0("error.status.ex900009")))?;
    let storage_value = value.flatten();
    let aes_secret = if storage_value
        .as_deref()
        .is_some_and(|value| !value.trim().is_empty())
    {
        Some(
            brainid_support::crypto::resolve_aes_key(aes_secret.as_deref())
                .map_err(|error| BrainIdException::new(error.to_string()))?,
        )
    } else {
        None
    };
    Ok(storage_from_setting_value(
        storage_value.as_deref(),
        aes_secret.as_deref(),
    ))
}

pub async fn upload(State(state): State<StorageHttpState>, request: Request) -> Response {
    match is_authenticated(&state, request.headers()).await {
        Ok(true) => {}
        Ok(false) => return web::unauthorized_response(),
        Err(error) => return exception_response(&error),
    }
    let storage = match resolve_storage(&state).await {
        Ok(storage) => storage,
        Err(error) => return exception_response(&error),
    };
    handle_upload(storage, request).await
}

pub async fn get_url(
    State(state): State<StorageHttpState>,
    headers: HeaderMap,
    Query(query): Query<HashMap<String, String>>,
) -> Response {
    match is_authenticated(&state, &headers).await {
        Ok(true) => {}
        Ok(false) => return web::unauthorized_response(),
        Err(error) => return exception_response(&error),
    }
    let storage = match resolve_storage(&state).await {
        Ok(storage) => storage,
        Err(error) => return exception_response(&error),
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
        let mut data = Vec::new();
        loop {
            match field.chunk().await {
                Ok(Some(chunk)) => {
                    if data.len().saturating_add(chunk.len()) > AUTH_MAX_UPLOAD_FILE_SIZE {
                        return web::json_response(&upload_size_exceeded_body_for_megabytes(
                            AUTH_MAX_UPLOAD_FILE_SIZE_MEGABYTES,
                        ));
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
        .upload_file(&file_name, content_type.as_deref(), &data)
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
    exception_response(&error.into_brain_id_exception())
}

fn invalid_parameters_response() -> Response {
    exception_response(&BrainIdException::with_status(
        Messages::get0("error.support.params.invalid"),
        400,
    ))
}

fn multipart_error_response(error: MultipartError) -> Response {
    if error.status() == StatusCode::PAYLOAD_TOO_LARGE {
        web::json_response(&upload_size_exceeded_body_for_megabytes(
            AUTH_MAX_UPLOAD_FILE_SIZE_MEGABYTES,
        ))
    } else {
        invalid_parameters_response()
    }
}

#[cfg(test)]
mod tests {
    use async_trait::async_trait;
    use axum::body::Body;
    use axum::http::Request as HttpRequest;
    use serde_json::Value;
    use sqlx::postgres::PgPoolOptions;
    use tower::ServiceExt;

    use super::*;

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

    fn lazy_storage_state() -> StorageHttpState {
        let pool = PgPoolOptions::new()
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .expect("lazy pool");
        let client = redis::Client::open("redis://127.0.0.1:1").expect("redis client");
        let redis = client
            .get_connection_manager_lazy(redis::aio::ConnectionManagerConfig::new())
            .expect("lazy connection manager");
        StorageHttpState::new(pool, redis)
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
    async fn upload_rejects_unsupported_content_types() {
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
    async fn storage_routes_require_an_authenticated_session_and_expose_their_methods() {
        let app = router::<StorageHttpState>().with_state(lazy_storage_state());
        for (method, uri, expected) in [
            (
                axum::http::Method::POST,
                "/apis/brainid.tolim.cn/v1/storage/upload",
                StatusCode::UNAUTHORIZED,
            ),
            (
                axum::http::Method::GET,
                "/apis/brainid.tolim.cn/v1/storage/get?path=BrainID/file.png",
                StatusCode::UNAUTHORIZED,
            ),
            (
                axum::http::Method::GET,
                "/apis/brainid.tolim.cn/v1/storage/upload",
                StatusCode::METHOD_NOT_ALLOWED,
            ),
            (
                axum::http::Method::POST,
                "/apis/brainid.tolim.cn/v1/storage/get?path=BrainID/file.png",
                StatusCode::METHOD_NOT_ALLOWED,
            ),
        ] {
            let response = app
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
            assert_eq!(response.status(), expected, "{uri}");
        }
    }
}
