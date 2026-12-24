use std::time::Duration;

use async_trait::async_trait;
use brainid_support::crypto::sha256_hex;
use redis::aio::ConnectionManager;

pub const ACCESS_TOKEN_WINDOW: Duration = Duration::from_secs(60);
/// The 0.1.7 endpoint had no rate limit, so keep a generous default window and
/// expose it as a setting: 60 attempts per minute per (IP, client_id).
pub const ACCESS_TOKEN_LIMIT: u64 = 60;
pub const FAILURE_THRESHOLD: u64 = 5;
pub const FAILURE_BACKOFF_BASE_SECONDS: u64 = 30;
pub const FAILURE_BACKOFF_MAX_SECONDS: u64 = 300;
const FAILURE_TTL_SECONDS: u64 = 3600;

/// Tunable policy for the /auth/access_token endpoint.
///
/// Zero or unparseable overrides fall back to the defaults; set the limit very
/// high (or the failure threshold very high) to disable one protection.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct AccessTokenRateLimitSettings {
    pub limit: u64,
    pub failure_threshold: u64,
}

impl Default for AccessTokenRateLimitSettings {
    fn default() -> Self {
        Self {
            limit: ACCESS_TOKEN_LIMIT,
            failure_threshold: FAILURE_THRESHOLD,
        }
    }
}

impl AccessTokenRateLimitSettings {
    pub fn from_env() -> Self {
        Self::from_lookup(|name| brainid_support::config::var(name).ok())
    }

    pub fn from_lookup<F>(lookup: F) -> Self
    where
        F: Fn(&str) -> Option<String>,
    {
        let defaults = Self::default();
        Self {
            limit: parse_positive_u64(
                &lookup,
                &[
                    "BRAINID_OPENAPI_ACCESSTOKENRATELIMIT",
                    "brainid.openapi.access-token-rate-limit",
                ],
                defaults.limit,
            ),
            failure_threshold: parse_positive_u64(
                &lookup,
                &[
                    "BRAINID_OPENAPI_ACCESSTOKENFAILURETHRESHOLD",
                    "brainid.openapi.access-token-failure-threshold",
                ],
                defaults.failure_threshold,
            ),
        }
    }

    pub fn backoff_delay(&self, failures: u64) -> u64 {
        if failures < self.failure_threshold {
            return 0;
        }
        let exponent = (failures - self.failure_threshold).min(16) as u32;
        FAILURE_BACKOFF_BASE_SECONDS
            .saturating_mul(1u64 << exponent)
            .min(FAILURE_BACKOFF_MAX_SECONDS)
    }
}

fn parse_positive_u64<F>(lookup: &F, names: &[&str], default: u64) -> u64
where
    F: Fn(&str) -> Option<String>,
{
    names
        .iter()
        .find_map(|name| lookup(name))
        .and_then(|value| value.trim().parse::<u64>().ok())
        .filter(|value| *value > 0)
        .unwrap_or(default)
}

const ADMIT_SCRIPT: &str = "local blocked = redis.call('PTTL', KEYS[2]) if blocked > 0 then return {1, math.ceil(blocked / 1000)} end local now = tonumber(ARGV[1]) local window = tonumber(ARGV[2]) redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', now - window) local count = redis.call('ZCARD', KEYS[1]) if count >= tonumber(ARGV[3]) then local oldest = redis.call('ZRANGE', KEYS[1], 0, 0, 'WITHSCORES') local retry = 1 if #oldest > 0 then retry = math.max(1, math.ceil((tonumber(oldest[2]) + window - now) / 1000)) end return {1, retry} end redis.call('ZADD', KEYS[1], now, ARGV[4]) redis.call('PEXPIRE', KEYS[1], window) return {0, 0}";
const FAILURE_SCRIPT: &str = "local failures = redis.call('INCR', KEYS[1]) redis.call('EXPIRE', KEYS[1], ARGV[1]) return failures";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AccessTokenRateLimitKeys {
    pub window: String,
    pub failures: String,
    pub block: String,
}

pub fn rate_limit_keys(ip: &str, client_id: &str) -> AccessTokenRateLimitKeys {
    let digest = sha256_hex(format!("{ip}|{}", client_id.trim().to_lowercase()));
    let prefix = format!("brainid:openapi:rate_limit:access_token:{digest}");
    AccessTokenRateLimitKeys {
        window: format!("{prefix}:window"),
        failures: format!("{prefix}:failures"),
        block: format!("{prefix}:block"),
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AccessTokenRateLimitDecision {
    Allowed,
    Limited { retry_after_seconds: u64 },
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum AccessTokenRateLimitError {
    Limited { retry_after_seconds: u64 },
    Unavailable(String),
}

#[derive(Debug, Clone)]
pub struct AccessTokenAttempt {
    keys: AccessTokenRateLimitKeys,
}

pub fn backoff_delay(failures: u64) -> u64 {
    AccessTokenRateLimitSettings::default().backoff_delay(failures)
}

#[async_trait]
pub trait AccessTokenRateLimitStore: Send + Sync {
    async fn admit(
        &self,
        keys: &AccessTokenRateLimitKeys,
        member: &str,
        limit: u64,
        window: Duration,
    ) -> Result<AccessTokenRateLimitDecision, String>;
    async fn record_failure(&self, keys: &AccessTokenRateLimitKeys) -> Result<u64, String>;
    async fn block(&self, keys: &AccessTokenRateLimitKeys, seconds: u64) -> Result<(), String>;
    async fn clear_failures(&self, keys: &AccessTokenRateLimitKeys) -> Result<(), String>;
}

pub struct RedisAccessTokenRateLimitStore {
    redis: ConnectionManager,
}

impl RedisAccessTokenRateLimitStore {
    pub fn new(redis: ConnectionManager) -> Self {
        Self { redis }
    }
}

#[async_trait]
impl AccessTokenRateLimitStore for RedisAccessTokenRateLimitStore {
    async fn admit(
        &self,
        keys: &AccessTokenRateLimitKeys,
        member: &str,
        limit: u64,
        window: Duration,
    ) -> Result<AccessTokenRateLimitDecision, String> {
        let mut connection = self.redis.clone();
        let now = chrono::Utc::now().timestamp_millis();
        let window_millis = u64::try_from(window.as_millis()).unwrap_or(u64::MAX);
        let values: Vec<i64> = redis::Script::new(ADMIT_SCRIPT)
            .key(&keys.window)
            .key(&keys.block)
            .arg(now)
            .arg(window_millis)
            .arg(limit)
            .arg(member)
            .invoke_async(&mut connection)
            .await
            .map_err(|error| error.to_string())?;
        match values.as_slice() {
            [0, ..] => Ok(AccessTokenRateLimitDecision::Allowed),
            [1, retry_after_seconds, ..] => Ok(AccessTokenRateLimitDecision::Limited {
                retry_after_seconds: u64::try_from(*retry_after_seconds).unwrap_or(1).max(1),
            }),
            _ => Err("invalid access token rate limit response".to_string()),
        }
    }

    async fn record_failure(&self, keys: &AccessTokenRateLimitKeys) -> Result<u64, String> {
        let mut connection = self.redis.clone();
        let failures: i64 = redis::Script::new(FAILURE_SCRIPT)
            .key(&keys.failures)
            .arg(FAILURE_TTL_SECONDS)
            .invoke_async(&mut connection)
            .await
            .map_err(|error| error.to_string())?;
        Ok(u64::try_from(failures).unwrap_or(0))
    }

    async fn block(&self, keys: &AccessTokenRateLimitKeys, seconds: u64) -> Result<(), String> {
        let mut connection = self.redis.clone();
        let _: String = redis::cmd("SET")
            .arg(&keys.block)
            .arg(1)
            .arg("EX")
            .arg(seconds.max(1))
            .query_async(&mut connection)
            .await
            .map_err(|error| error.to_string())?;
        Ok(())
    }

    async fn clear_failures(&self, keys: &AccessTokenRateLimitKeys) -> Result<(), String> {
        let mut connection = self.redis.clone();
        let _: i64 = redis::cmd("DEL")
            .arg(&keys.failures)
            .arg(&keys.block)
            .query_async(&mut connection)
            .await
            .map_err(|error| error.to_string())?;
        Ok(())
    }
}

pub async fn begin_access_token_attempt(
    store: &dyn AccessTokenRateLimitStore,
    settings: &AccessTokenRateLimitSettings,
    ip: &str,
    client_id: &str,
) -> Result<AccessTokenAttempt, AccessTokenRateLimitError> {
    let keys = rate_limit_keys(ip, client_id);
    let member = uuid::Uuid::new_v4().to_string();
    match store
        .admit(&keys, &member, settings.limit, ACCESS_TOKEN_WINDOW)
        .await
    {
        Ok(AccessTokenRateLimitDecision::Allowed) => Ok(AccessTokenAttempt { keys }),
        Ok(AccessTokenRateLimitDecision::Limited {
            retry_after_seconds,
        }) => Err(AccessTokenRateLimitError::Limited {
            retry_after_seconds,
        }),
        Err(message) => Err(AccessTokenRateLimitError::Unavailable(message)),
    }
}

pub async fn record_access_token_failure(
    store: &dyn AccessTokenRateLimitStore,
    settings: &AccessTokenRateLimitSettings,
    attempt: &AccessTokenAttempt,
) -> Result<u64, String> {
    let failures = store.record_failure(&attempt.keys).await?;
    let delay = settings.backoff_delay(failures);
    if delay > 0 {
        store.block(&attempt.keys, delay).await?;
    }
    Ok(delay)
}

pub async fn clear_access_token_failures(
    store: &dyn AccessTokenRateLimitStore,
    attempt: &AccessTokenAttempt,
) -> Result<(), String> {
    store.clear_failures(&attempt.keys).await
}

#[cfg(test)]
mod tests {
    use std::collections::VecDeque;
    use std::sync::Mutex;

    use super::*;

    #[test]
    fn rate_limit_keys_are_scoped_by_peer_and_client_without_revealing_client_id() {
        let first = rate_limit_keys("203.0.113.10", "client-secret-id");
        let other_ip = rate_limit_keys("203.0.113.11", "client-secret-id");
        let other_client = rate_limit_keys("203.0.113.10", "other-client");
        assert_ne!(first.window, other_ip.window);
        assert_ne!(first.window, other_client.window);
        assert!(!first.window.contains("client-secret-id"));
        assert_eq!(
            first.window,
            rate_limit_keys("203.0.113.10", "client-secret-id").window
        );
        assert_eq!(
            first.window,
            rate_limit_keys("203.0.113.10", " Client-Secret-ID ").window
        );
        assert_eq!(
            first.failures,
            rate_limit_keys("203.0.113.10", "CLIENT-SECRET-ID").failures
        );
    }

    #[test]
    fn failure_backoff_doubles_after_threshold_and_is_capped() {
        assert_eq!(backoff_delay(0), 0);
        assert_eq!(backoff_delay(FAILURE_THRESHOLD - 1), 0);
        assert_eq!(backoff_delay(FAILURE_THRESHOLD), 30);
        assert_eq!(backoff_delay(FAILURE_THRESHOLD + 1), 60);
        assert_eq!(backoff_delay(FAILURE_THRESHOLD + 2), 120);
        assert_eq!(
            backoff_delay(FAILURE_THRESHOLD + 10),
            FAILURE_BACKOFF_MAX_SECONDS
        );
    }

    #[test]
    fn settings_read_limits_from_environment_names() {
        let settings = AccessTokenRateLimitSettings::from_lookup(|name| match name {
            "BRAINID_OPENAPI_ACCESSTOKENRATELIMIT" => Some("120".to_string()),
            "brainid.openapi.access-token-failure-threshold" => Some("2".to_string()),
            _ => None,
        });
        assert_eq!(settings.limit, 120);
        assert_eq!(settings.failure_threshold, 2);
        assert_eq!(settings.backoff_delay(1), 0);
        assert_eq!(settings.backoff_delay(2), 30);

        let defaults = AccessTokenRateLimitSettings::from_lookup(|_| None);
        assert_eq!(defaults, AccessTokenRateLimitSettings::default());
        let invalid = AccessTokenRateLimitSettings::from_lookup(|_| Some("0".to_string()));
        assert_eq!(invalid, AccessTokenRateLimitSettings::default());
    }

    #[derive(Default)]
    struct MemoryState {
        recent: VecDeque<u64>,
        failures: u64,
        blocked_until: u64,
    }

    struct MemoryStore {
        state: Mutex<MemoryState>,
        unavailable: bool,
    }

    impl MemoryStore {
        fn new() -> Self {
            Self {
                state: Mutex::new(MemoryState::default()),
                unavailable: false,
            }
        }
    }

    #[async_trait]
    impl AccessTokenRateLimitStore for MemoryStore {
        async fn admit(
            &self,
            _keys: &AccessTokenRateLimitKeys,
            _member: &str,
            limit: u64,
            _window: Duration,
        ) -> Result<AccessTokenRateLimitDecision, String> {
            if self.unavailable {
                return Err("redis unavailable".to_string());
            }
            let mut state = self.state.lock().unwrap();
            let now = 1_800_000_000u64;
            if state.blocked_until > now {
                return Ok(AccessTokenRateLimitDecision::Limited {
                    retry_after_seconds: state.blocked_until - now,
                });
            }
            state.recent.push_back(now);
            if state.recent.len() > limit as usize {
                return Ok(AccessTokenRateLimitDecision::Limited {
                    retry_after_seconds: 60,
                });
            }
            Ok(AccessTokenRateLimitDecision::Allowed)
        }

        async fn record_failure(&self, _keys: &AccessTokenRateLimitKeys) -> Result<u64, String> {
            let mut state = self.state.lock().unwrap();
            state.failures += 1;
            Ok(state.failures)
        }

        async fn block(
            &self,
            _keys: &AccessTokenRateLimitKeys,
            seconds: u64,
        ) -> Result<(), String> {
            let mut state = self.state.lock().unwrap();
            state.blocked_until = 1_800_000_000 + seconds;
            Ok(())
        }

        async fn clear_failures(&self, _keys: &AccessTokenRateLimitKeys) -> Result<(), String> {
            let mut state = self.state.lock().unwrap();
            state.failures = 0;
            state.blocked_until = 0;
            Ok(())
        }
    }

    #[tokio::test]
    async fn limits_attempts_after_threshold_failures_and_clears_after_success() {
        let store = MemoryStore::new();
        let settings = AccessTokenRateLimitSettings::default();
        for attempt in 1..=settings.failure_threshold {
            let started =
                begin_access_token_attempt(&store, &settings, "203.0.113.10", "client-secret-id")
                    .await
                    .unwrap();
            assert_eq!(
                record_access_token_failure(&store, &settings, &started)
                    .await
                    .unwrap(),
                if attempt < settings.failure_threshold {
                    0
                } else {
                    30
                }
            );
        }
        assert!(matches!(
            begin_access_token_attempt(&store, &settings, "203.0.113.10", "client-secret-id").await,
            Err(AccessTokenRateLimitError::Limited {
                retry_after_seconds: 30
            })
        ));
        let keys = rate_limit_keys("203.0.113.10", "client-secret-id");
        store.clear_failures(&keys).await.unwrap();
        let started =
            begin_access_token_attempt(&store, &settings, "203.0.113.10", "client-secret-id")
                .await
                .unwrap();
        clear_access_token_failures(&store, &started).await.unwrap();
        assert_eq!(store.state.lock().unwrap().failures, 0);
    }

    #[tokio::test]
    async fn honors_configured_attempt_limit() {
        let store = MemoryStore::new();
        let settings = AccessTokenRateLimitSettings {
            limit: 2,
            ..Default::default()
        };
        for _ in 0..2 {
            begin_access_token_attempt(&store, &settings, "203.0.113.10", "client")
                .await
                .unwrap();
        }
        assert!(matches!(
            begin_access_token_attempt(&store, &settings, "203.0.113.10", "client").await,
            Err(AccessTokenRateLimitError::Limited { .. })
        ));
    }

    #[tokio::test]
    async fn reports_unavailable_when_the_rate_limit_store_fails() {
        let store = MemoryStore {
            state: Mutex::new(MemoryState::default()),
            unavailable: true,
        };
        let settings = AccessTokenRateLimitSettings::default();
        let error = begin_access_token_attempt(&store, &settings, "203.0.113.10", "client")
            .await
            .unwrap_err();
        assert_eq!(
            error,
            AccessTokenRateLimitError::Unavailable("redis unavailable".to_string())
        );
    }
}
