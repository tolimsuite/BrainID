use async_trait::async_trait;

use crate::error::BdTokenResult;

#[async_trait]
pub trait SloNotifier: Send + Sync {
    async fn notify_logout(&self, logout_url: &str, login_id: &str) -> BdTokenResult<()>;
}

pub struct NoopSloNotifier;

#[async_trait]
impl SloNotifier for NoopSloNotifier {
    async fn notify_logout(&self, _logout_url: &str, _login_id: &str) -> BdTokenResult<()> {
        Ok(())
    }
}

impl std::fmt::Debug for NoopSloNotifier {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("NoopSloNotifier { .. }")
    }
}

#[cfg(feature = "sso-http")]
pub struct HttpSloNotifier {
    client: reqwest::Client,
}

#[cfg(feature = "sso-http")]
impl HttpSloNotifier {
    pub fn new() -> Self {
        Self {
            client: reqwest::Client::new(),
        }
    }
}

#[cfg(feature = "sso-http")]
impl Default for HttpSloNotifier {
    fn default() -> Self {
        Self::new()
    }
}

#[cfg(feature = "sso-http")]
#[async_trait]
impl SloNotifier for HttpSloNotifier {
    async fn notify_logout(&self, logout_url: &str, login_id: &str) -> BdTokenResult<()> {
        let resp = self
            .client
            .post(logout_url)
            .form(&[("loginId", login_id)])
            .send()
            .await
            .map_err(|e| {
                crate::error::BdTokenError::StorageError(format!("SLO notify failed: {e}"))
            })?;
        if resp.status().is_success() {
            Ok(())
        } else {
            Err(crate::error::BdTokenError::StorageError(format!(
                "SLO notify HTTP {}",
                resp.status()
            )))
        }
    }
}

#[cfg(feature = "sso-http")]
pub struct SignedSloNotifier {
    client: reqwest::Client,
    sign: crate::sign::RequestSign,
}

#[cfg(feature = "sso-http")]
impl std::fmt::Debug for SignedSloNotifier {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("SignedSloNotifier { .. }")
    }
}

#[cfg(feature = "sso-http")]
impl SignedSloNotifier {
    pub fn new(secret: impl Into<String>, window_secs: i64) -> Self {
        Self {
            client: reqwest::Client::new(),
            sign: crate::sign::RequestSign::new(secret, window_secs),
        }
    }

    pub fn with_signer(sign: crate::sign::RequestSign) -> Self {
        Self {
            client: reqwest::Client::new(),
            sign,
        }
    }

    pub fn signed_params(
        &self,
        logout_url: &str,
        login_id: &str,
    ) -> BdTokenResult<std::collections::BTreeMap<String, String>> {
        let mut params = std::collections::BTreeMap::new();
        params.insert("loginId".to_string(), login_id.to_string());
        params.insert("logoutUrl".to_string(), logout_url.to_string());
        self.sign.create_signed(params)
    }
}

#[cfg(feature = "sso-http")]
#[async_trait]
impl SloNotifier for SignedSloNotifier {
    async fn notify_logout(&self, logout_url: &str, login_id: &str) -> BdTokenResult<()> {
        let params = self.signed_params(logout_url, login_id)?;
        let response = self
            .client
            .post(logout_url)
            .form(&params)
            .send()
            .await
            .map_err(|error| {
                crate::error::BdTokenError::StorageError(format!("SLO notify failed: {error}"))
            })?;
        if response.status().is_success() {
            Ok(())
        } else {
            Err(crate::error::BdTokenError::StorageError(format!(
                "SLO notify HTTP {}",
                response.status()
            )))
        }
    }
}

#[cfg(all(test, feature = "sso-http"))]
mod signed_tests {
    use super::*;

    #[tokio::test]
    async fn signed_params_verify_and_bind_login_and_url() {
        let notifier = SignedSloNotifier::new("secret", 300);
        let url = "https://app.example/sso/logout?slo=1&service=https%3A%2F%2Fapp.example";
        let params = notifier.signed_params(url, "alice").expect("signed params");
        assert_eq!(params.get("loginId").map(String::as_str), Some("alice"));
        assert_eq!(params.get("logoutUrl").map(String::as_str), Some(url));
        assert!(params.contains_key("timestamp"));
        assert!(params.contains_key("nonce"));
        assert!(params.contains_key("sign"));

        let verifier = crate::sign::RequestSign::new("secret", 300);
        let sign = params.get("sign").expect("sign");
        verifier
            .verify_params(&params, sign)
            .await
            .expect("valid signature");
        let mut tampered = params.clone();
        tampered.insert("loginId".to_string(), "bob".to_string());
        assert!(verifier.verify_params(&tampered, sign).await.is_err());
    }

    #[tokio::test]
    async fn signed_notifier_posts_the_signed_form() {
        use tokio::io::{AsyncReadExt, AsyncWriteExt};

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
        let notifier = SignedSloNotifier::new("secret", 300);
        notifier
            .notify_logout(&format!("http://{address}/sso/logout"), "alice")
            .await
            .expect("notify");
        let request = server.await.expect("server task");
        assert!(request.starts_with("POST /sso/logout"));
        assert!(request.contains("loginId=alice"));
        assert!(request.contains("sign="));
        assert!(request.contains("nonce="));
    }
}
