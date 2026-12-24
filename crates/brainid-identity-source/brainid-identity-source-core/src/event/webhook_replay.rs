use std::sync::OnceLock;

use async_trait::async_trait;
use brainid_support::crypto::sha256_hex;
use brainid_support::exception::BrainIdException;
use chrono::{DateTime, Utc};

/// Feishu retries at 15s, 5min, 1h and 6h (ordered events can delay retries
/// even further), so a one-hour window rejects legitimate provider retries.
/// 24h covers the documented retry cycle and matches the replay-dedupe horizon.
pub const WEBHOOK_TIMESTAMP_TOLERANCE_MILLIS: i64 = 24 * 60 * 60 * 1000;
/// Must outlive the acceptance window: an event accepted at the edge of the
/// window is still deduplicated for the whole time it could be replayed.
pub const WEBHOOK_EVENT_REPLAY_TTL_SECONDS: u64 = 25 * 60 * 60;

pub fn now_millis() -> i64 {
    Utc::now().timestamp_millis()
}

pub fn parse_provider_timestamp_millis(value: &str) -> Option<i64> {
    let value = value.trim();
    if let Ok(timestamp) = value.parse::<i64>() {
        return normalize_timestamp(timestamp);
    }
    let timestamp = value.parse::<f64>().ok()?;
    if !timestamp.is_finite() || timestamp < 0.0 {
        return None;
    }
    if timestamp >= 1_000_000_000_000_000.0 {
        Some((timestamp / 1000.0).round() as i64)
    } else if timestamp >= 1_000_000_000_000.0 {
        Some(timestamp.round() as i64)
    } else {
        Some((timestamp * 1000.0).round() as i64)
    }
}

/// Provider timestamps appear as seconds (including fractional values in v1
/// Feishu events), milliseconds, and occasionally microseconds (some Feishu
/// docs/examples). Normalise all three to Unix milliseconds.
fn normalize_timestamp(timestamp: i64) -> Option<i64> {
    if timestamp >= 1_000_000_000_000_000 {
        Some(timestamp / 1000)
    } else if timestamp >= 1_000_000_000_000 {
        Some(timestamp)
    } else {
        timestamp.checked_mul(1000)
    }
}

pub fn is_within_webhook_window(now_millis: i64, timestamp_millis: i64) -> bool {
    now_millis.abs_diff(timestamp_millis) <= WEBHOOK_TIMESTAMP_TOLERANCE_MILLIS as u64
}

pub fn webhook_event_time(timestamp_millis: i64) -> Option<DateTime<Utc>> {
    DateTime::from_timestamp_millis(timestamp_millis)
}

pub fn webhook_replay_key(provider: &str, source_id: &str, event_key: &str) -> String {
    format!(
        "brainid:identity_source:webhook:{provider}:{}",
        sha256_hex(format!("{source_id}:{event_key}")),
    )
}

#[async_trait]
pub trait WebhookEventReplayStore: Send + Sync {
    async fn claim(&self, key: &str, ttl_seconds: u64) -> Result<bool, BrainIdException>;
    async fn release(&self, key: &str) -> Result<(), BrainIdException>;
}

pub struct RedisWebhookEventReplayStore {
    client: OnceLock<redis::Client>,
}

impl RedisWebhookEventReplayStore {
    pub fn from_environment() -> Self {
        Self {
            client: OnceLock::new(),
        }
    }

    fn client(&self) -> Result<&redis::Client, BrainIdException> {
        if let Some(client) = self.client.get() {
            return Ok(client);
        }
        let client = redis::Client::open(brainid_core::config::redis_url())
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let _ = self.client.set(client);
        Ok(self.client.get().expect("redis client was just set"))
    }
}

#[async_trait]
impl WebhookEventReplayStore for RedisWebhookEventReplayStore {
    async fn claim(&self, key: &str, ttl_seconds: u64) -> Result<bool, BrainIdException> {
        let mut connection = self
            .client()?
            .get_multiplexed_async_connection()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let result: Option<String> = redis::cmd("SET")
            .arg(key)
            .arg("1")
            .arg("NX")
            .arg("EX")
            .arg(ttl_seconds)
            .query_async(&mut connection)
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        Ok(result.is_some())
    }

    async fn release(&self, key: &str) -> Result<(), BrainIdException> {
        let mut connection = self
            .client()?
            .get_multiplexed_async_connection()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let _: i64 = redis::cmd("DEL")
            .arg(key)
            .query_async(&mut connection)
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_provider_timestamps_in_seconds_and_millis() {
        assert_eq!(
            parse_provider_timestamp_millis("1700000000"),
            Some(1_700_000_000_000)
        );
        assert_eq!(
            parse_provider_timestamp_millis("1700000000000"),
            Some(1_700_000_000_000)
        );
        assert_eq!(
            parse_provider_timestamp_millis("1700000000.123"),
            Some(1_700_000_000_123)
        );
        assert_eq!(parse_provider_timestamp_millis("not-a-number"), None);
        // Feishu v1 ts may carry a fractional second; v2/most docs use millis;
        // some examples use a 16-digit microsecond value.
        assert_eq!(
            parse_provider_timestamp_millis("1502199207.7171419"),
            Some(1_502_199_207_717)
        );
        assert_eq!(
            parse_provider_timestamp_millis("1603977298000000"),
            Some(1_603_977_298_000)
        );
    }

    #[test]
    fn rejects_timestamps_outside_the_tolerance_window() {
        let now = 1_700_000_000_000;
        assert!(is_within_webhook_window(now, now));
        assert!(is_within_webhook_window(
            now,
            now - WEBHOOK_TIMESTAMP_TOLERANCE_MILLIS
        ));
        assert!(is_within_webhook_window(
            now,
            now + WEBHOOK_TIMESTAMP_TOLERANCE_MILLIS
        ));
        assert!(!is_within_webhook_window(
            now,
            now - WEBHOOK_TIMESTAMP_TOLERANCE_MILLIS - 1
        ));
        assert!(!is_within_webhook_window(
            now,
            now + WEBHOOK_TIMESTAMP_TOLERANCE_MILLIS + 1
        ));
    }

    #[test]
    fn replay_keys_are_stable_namespaced_and_hashed() {
        let key = webhook_replay_key("dingtalk", "source-1", "event-1");
        assert!(key.starts_with("brainid:identity_source:webhook:dingtalk:"));
        assert_eq!(key, webhook_replay_key("dingtalk", "source-1", "event-1"));
        assert_ne!(key, webhook_replay_key("dingtalk", "source-2", "event-1"));
        assert_ne!(key, webhook_replay_key("feishu", "source-1", "event-1"));
        assert!(!key.contains("event-1"));
    }

    #[test]
    fn converts_millis_to_utc() {
        let time = webhook_event_time(1_700_000_000_000).expect("valid timestamp");
        assert_eq!(time.timestamp_millis(), 1_700_000_000_000);
        assert_eq!(webhook_event_time(i64::MAX), None);
    }
}
