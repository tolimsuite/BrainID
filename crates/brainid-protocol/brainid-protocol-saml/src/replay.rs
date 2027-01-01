use std::collections::HashMap;

use chrono::{DateTime, Duration, Utc};
use parking_lot::Mutex;

use crate::constant::REPLAY_TTL_SECONDS;

pub trait SamlReplayCache: Send + Sync {
    fn mark_processed(&self, app_id: &str, request_id: &str) -> bool;
}

#[derive(Default)]
pub struct InMemorySamlReplayCache {
    processed: Mutex<HashMap<String, DateTime<Utc>>>,
}

impl InMemorySamlReplayCache {
    pub fn new() -> Self {
        Self::default()
    }

    pub(crate) fn mark_processed_at(
        &self,
        app_id: &str,
        request_id: &str,
        now: DateTime<Utc>,
    ) -> bool {
        let key = format!("{app_id}:{request_id}");
        let mut processed = self.processed.lock();
        processed.retain(|_, expires_at| *expires_at >= now);
        if processed.contains_key(&key) {
            return false;
        }
        processed.insert(key, now + Duration::seconds(REPLAY_TTL_SECONDS));
        true
    }
}

impl SamlReplayCache for InMemorySamlReplayCache {
    fn mark_processed(&self, app_id: &str, request_id: &str) -> bool {
        self.mark_processed_at(app_id, request_id, Utc::now())
    }
}
