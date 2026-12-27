use std::collections::BTreeMap;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_bd_token::core::sso::{RequestSign, SignedSloNotifier, SloNotifier, SsoServer};
use brainid_bd_token::core::{BdTokenDao, BdTokenError, BdTokenResult};
use brainid_bd_token::session::SessionStore;
use brainid_support::i18n::Messages;
use redis::aio::ConnectionManager;
use sqlx::PgPool;

pub const SSO_SLO_SECRET_ENV: &str = "BRAINID_SSO_SLO_SECRET";
pub const SSO_SLO_WINDOW_SECONDS_ENV: &str = "BRAINID_SSO_SLO_WINDOW_SECONDS";
pub const SSO_SLO_WINDOW_SECONDS_DEFAULT: i64 = 300;

pub fn sso_slo_secret() -> Option<String> {
    brainid_support::config::var(SSO_SLO_SECRET_ENV)
        .ok()
        .map(|value| value.trim().to_string())
        .filter(|value| !value.is_empty())
}

pub fn sso_slo_window_seconds() -> i64 {
    brainid_support::config::var(SSO_SLO_WINDOW_SECONDS_ENV)
        .ok()
        .and_then(|value| value.trim().parse::<i64>().ok())
        .filter(|value| *value > 0)
        .unwrap_or(SSO_SLO_WINDOW_SECONDS_DEFAULT)
}

pub fn sso_slo_signer(secret: &str, window_seconds: i64, dao: Arc<BdTokenDao>) -> RequestSign {
    RequestSign::new(secret, window_seconds).with_dao(dao)
}

pub async fn verify_signed_slo_request(
    signer: &RequestSign,
    params: &BTreeMap<String, String>,
) -> BdTokenResult<String> {
    let login_id = params
        .get("loginId")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .ok_or(BdTokenError::SignInvalid)?;
    let logout_url = params
        .get("logoutUrl")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .ok_or(BdTokenError::SignInvalid)?;
    let sign = params
        .get("sign")
        .filter(|value| !value.is_empty())
        .ok_or(BdTokenError::SignInvalid)?;
    let _ = logout_url;
    signer.verify_params(params, sign).await?;
    Ok(login_id.to_string())
}

pub fn map_client_logout_url_to_endpoint(logout_url: &str) -> BdTokenResult<String> {
    let parsed = url::Url::parse(logout_url).map_err(|error| {
        BdTokenError::StorageError(format!("invalid SSO SLO logout URL: {error}"))
    })?;
    if !matches!(parsed.scheme(), "http" | "https") || parsed.host_str().is_none() {
        return Err(BdTokenError::StorageError(
            "invalid SSO SLO logout URL origin".to_string(),
        ));
    }
    let origin = parsed.origin().ascii_serialization();
    if origin == "null" {
        return Err(BdTokenError::StorageError(
            "invalid SSO SLO logout URL origin".to_string(),
        ));
    }
    Ok(format!("{}/sso/slo", origin.trim_end_matches('/')))
}

struct OriginSloNotifier {
    inner: SignedSloNotifier,
}

impl OriginSloNotifier {
    fn new(signer: RequestSign) -> Self {
        Self {
            inner: SignedSloNotifier::with_signer(signer),
        }
    }
}

#[async_trait]
impl SloNotifier for OriginSloNotifier {
    async fn notify_logout(&self, logout_url: &str, login_id: &str) -> BdTokenResult<()> {
        let endpoint = map_client_logout_url_to_endpoint(logout_url)?;
        self.inner.notify_logout(&endpoint, login_id).await
    }
}

const SLO_PUSH_TIMEOUT_SECONDS: u64 = 10;

pub async fn notify_slo_clients_after_logout(
    redis: &ConnectionManager,
    login_id: &str,
) -> BdTokenResult<usize> {
    if login_id.trim().is_empty() {
        return Ok(0);
    }
    let Some(secret) = sso_slo_secret() else {
        return Ok(0);
    };
    let signer = RequestSign::new(secret, sso_slo_window_seconds());
    let store = SessionStore::from_redis(redis.clone());
    let server = SsoServer::new(store.manager().clone())
        .with_slo_notifier(Arc::new(OriginSloNotifier::new(signer)));
    match tokio::time::timeout(
        std::time::Duration::from_secs(SLO_PUSH_TIMEOUT_SECONDS),
        server.logout_with_slo(login_id),
    )
    .await
    {
        Ok(Ok(urls)) => Ok(urls.len()),
        Ok(Err(error)) => Err(error),
        Err(_) => Err(BdTokenError::StorageError(
            "signed SSO SLO push timed out".to_string(),
        )),
    }
}

pub async fn notify_slo_clients_after_logout_best_effort(
    redis: &ConnectionManager,
    login_id: &str,
) {
    if let Err(error) = notify_slo_clients_after_logout(redis, login_id).await {
        tracing::warn!(
            %error,
            "{}",
            Messages::get("log.core.sso_slo.notify_failed", &[error.to_string()])
        );
    }
}

pub async fn notify_slo_clients_for_username(
    pool: &PgPool,
    redis: &ConnectionManager,
    username: &str,
) {
    if username.trim().is_empty() || sso_slo_secret().is_none() {
        return;
    }
    let login_id = match sqlx::query_scalar::<_, String>(
        "SELECT id_::text FROM brainid_user WHERE username_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(username)
    .fetch_optional(pool)
    .await
    {
        Ok(Some(login_id)) => login_id,
        Ok(None) => return,
        Err(error) => {
            tracing::warn!(
                %error,
                "{}",
                Messages::get("log.core.sso_slo.notify_failed", &[error.to_string()])
            );
            return;
        }
    };
    notify_slo_clients_after_logout_best_effort(redis, &login_id).await;
}

pub async fn receive_signed_slo_logout(
    pool: &PgPool,
    redis: &ConnectionManager,
    notifier: Option<&dyn crate::security::session_termination::SessionRevokedNotifier>,
    body: &[u8],
) -> axum::http::StatusCode {
    use axum::http::StatusCode;
    let Some(secret) = sso_slo_secret() else {
        return StatusCode::NOT_FOUND;
    };
    let params: BTreeMap<String, String> = url::form_urlencoded::parse(body).into_owned().collect();
    if params.is_empty() {
        return StatusCode::BAD_REQUEST;
    }
    let store = SessionStore::from_redis(redis.clone());
    let signer = sso_slo_signer(
        &secret,
        sso_slo_window_seconds(),
        store.manager().dao().clone(),
    );
    let login_id = match verify_signed_slo_request(&signer, &params).await {
        Ok(login_id) => login_id,
        Err(_) => return StatusCode::BAD_REQUEST,
    };
    let username = match sqlx::query_scalar::<_, String>(
        "SELECT username_::text FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&login_id)
    .fetch_optional(pool)
    .await
    {
        Ok(Some(username)) => username,
        Ok(None) => return StatusCode::NOT_FOUND,
        Err(error) => {
            tracing::warn!(
                %error,
                "{}",
                Messages::get("log.core.sso_slo.notify_failed", &[error.to_string()])
            );
            return StatusCode::INTERNAL_SERVER_ERROR;
        }
    };
    match crate::logout_notification::terminate_all_sessions_for_username(
        pool, redis, &username, notifier,
    )
    .await
    {
        Ok(_) => StatusCode::OK,
        Err(error) => {
            tracing::warn!(
                %error,
                "{}",
                Messages::get("log.core.sso_slo.notify_failed", &[error.to_string()])
            );
            StatusCode::INTERNAL_SERVER_ERROR
        }
    }
}

#[cfg(test)]
mod slo_sender_tests {
    use super::*;
    use tokio::io::{AsyncReadExt, AsyncWriteExt};

    #[test]
    fn vendor_logout_url_maps_to_service_origin_sso_slo() {
        let vendor = "http://mgt.localhost:8080/login/oauth2/code/mgt/sso/logout?slo=1&service=http%3A%2F%2Fmgt.localhost%3A8080%2Flogin%2Foauth2%2Fcode%2Fmgt";
        assert_eq!(
            map_client_logout_url_to_endpoint(vendor).unwrap(),
            "http://mgt.localhost:8080/sso/slo"
        );
        assert_eq!(
            map_client_logout_url_to_endpoint("https://app.example.com/callback/sso/logout?slo=1")
                .unwrap(),
            "https://app.example.com/sso/slo"
        );
        assert!(map_client_logout_url_to_endpoint("not a url").is_err());
        assert!(map_client_logout_url_to_endpoint("file:///tmp/slo").is_err());
    }

    #[tokio::test]
    async fn origin_notifier_posts_signed_form_to_service_origin_sso_slo() {
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0")
            .await
            .expect("bind");
        let address = listener.local_addr().expect("local addr");
        let server = tokio::spawn(async move {
            let (mut stream, _) = listener.accept().await.expect("accept");
            let mut buffer = vec![0u8; 4096];
            let read = stream.read(&mut buffer).await.expect("read request");
            let request = String::from_utf8_lossy(&buffer[..read]).to_string();
            stream
                .write_all(b"HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n")
                .await
                .expect("write response");
            stream.flush().await.expect("flush");
            request
        });
        let notifier = OriginSloNotifier::new(RequestSign::new("secret", 300));
        let vendor = format!(
            "http://{address}/login/oauth2/code/uc/sso/logout?slo=1&service=http%3A%2F%2Fuc.localhost%3A8080%2Flogin%2Foauth2%2Fcode%2Fuc"
        );
        notifier
            .notify_logout(&vendor, "user-1")
            .await
            .expect("notify");
        let request = server.await.expect("server task");
        assert!(request.starts_with("POST /sso/slo HTTP/1.1"), "{request}");
        let body = request.split("\r\n\r\n").nth(1).expect("form body");
        let params: BTreeMap<String, String> = url::form_urlencoded::parse(body.as_bytes())
            .into_owned()
            .collect();
        assert_eq!(params.get("loginId").map(String::as_str), Some("user-1"));
        assert_eq!(
            params.get("logoutUrl").map(String::as_str),
            Some(format!("http://{address}/sso/slo").as_str())
        );
        let sign = params.get("sign").expect("sign");
        RequestSign::new("secret", 300)
            .verify_params(&params, sign)
            .await
            .expect("valid signature");
    }
}
#[cfg(test)]
mod tests {
    use super::*;
    use bd_token_adapter::storage::BdStorage;
    use bd_token_storage_memory::MemoryStorage;
    use brainid_bd_token::core::BdTokenConfig;

    fn memory_signer(secret: &str, window_seconds: i64) -> RequestSign {
        let storage: Arc<dyn BdStorage> = Arc::new(MemoryStorage::new());
        let config = BdTokenConfig::builder()
            .storage(storage.clone())
            .build_config();
        let dao = Arc::new(BdTokenDao::new(storage, Arc::new(config)));
        sso_slo_signer(secret, window_seconds, dao)
    }

    fn signed_params(signer: &RequestSign, login_id: &str) -> BTreeMap<String, String> {
        let mut params = BTreeMap::new();
        params.insert("loginId".to_string(), login_id.to_string());
        params.insert(
            "logoutUrl".to_string(),
            "https://sso.example.com/sso/slo".to_string(),
        );
        signer.create_signed(params).expect("signed params")
    }

    #[tokio::test]
    async fn signed_request_is_verified_once_and_replay_is_rejected() {
        let signer = memory_signer("test-slo-secret", 300);
        let params = signed_params(&signer, "user-1");
        assert_eq!(
            verify_signed_slo_request(&signer, &params)
                .await
                .expect("valid signature"),
            "user-1"
        );
        assert!(verify_signed_slo_request(&signer, &params).await.is_err());
    }

    #[tokio::test]
    async fn tampered_login_id_and_missing_fields_are_rejected() {
        let signer = memory_signer("test-slo-secret", 300);
        let mut params = signed_params(&signer, "user-1");
        params.insert("loginId".to_string(), "user-2".to_string());
        assert!(verify_signed_slo_request(&signer, &params).await.is_err());

        let signer = memory_signer("test-slo-secret", 300);
        let mut missing = signed_params(&signer, "user-1");
        missing.remove("logoutUrl");
        assert!(verify_signed_slo_request(&signer, &missing).await.is_err());
    }
}
