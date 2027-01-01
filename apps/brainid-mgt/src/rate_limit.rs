//! Per-IP OTP rate limiting and client-IP resolution shared by MGT and Open-API public routes.
//!
//! The counter uses the same Redis key layout and default limits as the Authentication Center
//! so forget-password OTP endpoints across services share one bucket per client IP.

use std::net::SocketAddr;

use axum::extract::{ConnectInfo, Request};
use axum::http::HeaderMap;
use axum::middleware::Next;
use axum::response::Response;
use brainid_support::i18n::Messages;

pub const DEFAULT_OTP_SEND_LIMIT: i64 = 5;
pub const RATE_LIMIT_WINDOW_SECONDS: u64 = 60;
pub const OTP_SEND_COUNTER_PREFIX: &str = "brainid:rate_limit:otp_send";
pub const WEBHOOK_IP_LIMIT_PER_MINUTE: i64 = 60;
pub const WEBHOOK_CODE_LIMIT_PER_MINUTE: i64 = 30;

/// Client IP resolved from `ConnectInfo` and `X-Forwarded-For` using the shared trusted-proxy
/// configuration. Inserted into request extensions by [`resolve_client_ip_middleware`].
#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct ResolvedClientIp(pub String);

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum OtpSendRateLimitOutcome {
    Allowed,
    Limited { retry_after_seconds: u64 },
    Unavailable,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum BucketRateLimitOutcome {
    Allowed { count: i64 },
    Limited { retry_after_seconds: u64 },
    Unavailable,
}

pub fn otp_send_limit_from_lookup<F>(lookup: F) -> i64
where
    F: Fn(&str) -> Option<String>,
{
    [
        "brainid.security.rate-limit-otp-send",
        "BRAINID_SECURITY_RATELIMITOTPSEND",
        "BRAINID_SECURITY_RATE_LIMIT_OTP_SEND",
    ]
    .iter()
    .find_map(|name| lookup(name))
    .and_then(|value| value.trim().parse::<i64>().ok())
    .filter(|value| *value > 0)
    .unwrap_or(DEFAULT_OTP_SEND_LIMIT)
}

pub fn otp_send_limit() -> i64 {
    otp_send_limit_from_lookup(|key| brainid_support::config::var(key).ok())
}

pub fn otp_send_counter_key(ip: &str) -> String {
    format!("{OTP_SEND_COUNTER_PREFIX}:{}", ip.trim())
}

pub fn webhook_ip_counter_key(ip: &str) -> String {
    format!(
        "brainid:rate_limit:identity_source_webhook:ip:{}",
        ip.trim()
    )
}

pub fn webhook_code_counter_key(code: &str) -> String {
    let digest = brainid_support::crypto::sha256_hex(code.trim().as_bytes());
    format!("brainid:rate_limit:identity_source_webhook:code:{digest}")
}

async fn increment_counter(
    redis: &redis::aio::ConnectionManager,
    key: &str,
) -> Result<i64, redis::RedisError> {
    let mut connection = redis.clone();
    let script = redis::Script::new(
        "local count = redis.call('INCR', KEYS[1]) if count == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end return count",
    );
    script
        .key(key)
        .arg(RATE_LIMIT_WINDOW_SECONDS)
        .invoke_async(&mut connection)
        .await
}

/// Counts one forget-password OTP send request for `ip`.
pub async fn check_otp_send_rate_limit(
    redis: &redis::aio::ConnectionManager,
    ip: &str,
) -> OtpSendRateLimitOutcome {
    let key = otp_send_counter_key(ip);
    match increment_counter(redis, &key).await {
        Ok(count) if count <= otp_send_limit() => OtpSendRateLimitOutcome::Allowed,
        Ok(_) => OtpSendRateLimitOutcome::Limited {
            retry_after_seconds: RATE_LIMIT_WINDOW_SECONDS,
        },
        Err(error) => {
            tracing::error!(
                %error,
                "{}",
                Messages::get0("log.mgt.rate_limit.counter_unavailable")
            );
            OtpSendRateLimitOutcome::Unavailable
        }
    }
}

/// Counts one request against an arbitrary fixed-window bucket.
pub async fn check_bucket_rate_limit(
    redis: &redis::aio::ConnectionManager,
    key: &str,
    limit: i64,
) -> BucketRateLimitOutcome {
    match increment_counter(redis, key).await {
        Ok(count) if count <= limit => BucketRateLimitOutcome::Allowed { count },
        Ok(_) => BucketRateLimitOutcome::Limited {
            retry_after_seconds: RATE_LIMIT_WINDOW_SECONDS,
        },
        Err(error) => {
            tracing::error!(
                %error,
                "{}",
                Messages::get0("log.mgt.rate_limit.counter_unavailable")
            );
            BucketRateLimitOutcome::Unavailable
        }
    }
}

pub fn client_ip_from_parts(headers: &HeaderMap, remote: Option<SocketAddr>) -> String {
    let forwarded: Vec<String> = headers
        .get_all("x-forwarded-for")
        .iter()
        .filter_map(|value| value.to_str().ok())
        .map(str::to_string)
        .collect();
    let references: Vec<&str> = forwarded.iter().map(String::as_str).collect();
    let remote = remote.map(|address| address.ip().to_string());
    brainid_audit::request::resolve_client_ip(&references, remote.as_deref())
}

pub async fn resolve_client_ip_middleware(mut request: Request, next: Next) -> Response {
    let remote = request
        .extensions()
        .get::<ConnectInfo<SocketAddr>>()
        .map(|connect| connect.0);
    let ip = client_ip_from_parts(request.headers(), remote);
    request.extensions_mut().insert(ResolvedClientIp(ip));
    next.run(request).await
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn otp_send_limit_matches_auth_defaults_and_overrides() {
        assert_eq!(otp_send_limit_from_lookup(|_| None), 5);
        assert_eq!(
            otp_send_limit_from_lookup(|name| match name {
                "BRAINID_SECURITY_RATELIMITOTPSEND" => Some("9".to_string()),
                _ => None,
            }),
            9
        );
        assert_eq!(
            otp_send_limit_from_lookup(|_| Some("not-a-number".to_string())),
            5
        );
        assert_eq!(otp_send_limit_from_lookup(|_| Some("0".to_string())), 5);
    }

    #[test]
    fn counter_keys_use_the_shared_auth_bucket_and_hash_webhook_codes() {
        assert_eq!(
            otp_send_counter_key("203.0.113.10"),
            "brainid:rate_limit:otp_send:203.0.113.10"
        );
        let key = webhook_code_counter_key("identity-source-code");
        assert!(key.starts_with("brainid:rate_limit:identity_source_webhook:code:"));
        assert!(!key.contains("identity-source-code"));
    }

    #[test]
    fn resolved_ip_prefers_configured_proxy_forwarding() {
        let mut headers = HeaderMap::new();
        headers.insert("x-forwarded-for", "203.0.113.10".parse().unwrap());
        let remote: SocketAddr = "127.0.0.1:43123".parse().unwrap();
        assert_eq!(client_ip_from_parts(&headers, Some(remote)), "203.0.113.10");
        let untrusted: SocketAddr = "198.51.100.20:43123".parse().unwrap();
        assert_eq!(
            client_ip_from_parts(&headers, Some(untrusted)),
            "198.51.100.20"
        );
    }
}
