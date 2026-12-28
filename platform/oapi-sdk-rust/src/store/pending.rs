use std::collections::HashMap;
use std::sync::{Arc, Mutex, MutexGuard};

use async_trait::async_trait;

use crate::error::BrainIDError;
use crate::model::PendingLogin;
use crate::store::{ClockFn, PendingLoginStore, system_now_seconds};

struct StoredPendingLogin {
    pending: PendingLogin,
    expires_at: u64,
}

/// Thread-safe in-memory pending login store with TTL cleanup.
#[derive(Clone)]
pub struct InMemoryPendingLoginStore {
    state: Arc<Mutex<HashMap<String, StoredPendingLogin>>>,
    clock: ClockFn,
}

impl Default for InMemoryPendingLoginStore {
    fn default() -> Self {
        Self::new()
    }
}

fn lock_state<'a, T>(
    mutex: &'a Mutex<T>,
    name: &str,
) -> Result<MutexGuard<'a, T>, BrainIDError> {
    mutex
        .lock()
        .map_err(|_| BrainIDError::StorageError(format!("{name} lock poisoned")))
}

impl InMemoryPendingLoginStore {
    pub fn new() -> Self {
        Self::with_clock(Arc::new(system_now_seconds))
    }

    pub fn with_clock(clock: ClockFn) -> Self {
        Self {
            state: Arc::new(Mutex::new(HashMap::new())),
            clock,
        }
    }

    fn purge(state: &mut HashMap<String, StoredPendingLogin>, now: u64) {
        state.retain(|_, entry| entry.expires_at > now);
    }

    /// Read a pending login without consuming it (useful for diagnostics and tests).
    pub async fn peek_pending_login(
        &self,
        state_key: &str,
    ) -> Result<Option<PendingLogin>, BrainIDError> {
        let now = (self.clock)();
        let mut guard = lock_state(&self.state, "pending login store")?;
        Self::purge(&mut guard, now);
        Ok(guard.get(state_key).map(|entry| entry.pending.clone()))
    }

    pub async fn len(&self) -> Result<usize, BrainIDError> {
        let now = (self.clock)();
        let mut guard = lock_state(&self.state, "pending login store")?;
        Self::purge(&mut guard, now);
        Ok(guard.len())
    }

    pub async fn is_empty(&self) -> Result<bool, BrainIDError> {
        Ok(self.len().await? == 0)
    }
}

#[async_trait]
impl PendingLoginStore for InMemoryPendingLoginStore {
    async fn save_pending_login(
        &self,
        pending: PendingLogin,
        ttl_seconds: u64,
    ) -> Result<(), BrainIDError> {
        let now = (self.clock)();
        let mut guard = lock_state(&self.state, "pending login store")?;
        Self::purge(&mut guard, now);
        let expires_at = now.saturating_add(ttl_seconds);
        guard.insert(
            pending.state.clone(),
            StoredPendingLogin {
                pending,
                expires_at,
            },
        );
        Ok(())
    }

    async fn consume_pending_login(&self, state: &str) -> Result<Option<PendingLogin>, BrainIDError> {
        let now = (self.clock)();
        let mut guard = lock_state(&self.state, "pending login store")?;
        let removed = guard.remove(state);
        Self::purge(&mut guard, now);
        Ok(removed
            .filter(|entry| entry.expires_at > now)
            .map(|entry| entry.pending))
    }

    async fn consume_pending_login_by_request_id(
        &self,
        request_id: &str,
    ) -> Result<Option<PendingLogin>, BrainIDError> {
        if request_id.trim().is_empty() {
            return Ok(None);
        }
        let now = (self.clock)();
        let mut guard = lock_state(&self.state, "pending login store")?;
        Self::purge(&mut guard, now);
        let key = guard
            .iter()
            .find(|(_, entry)| entry.pending.request_id == request_id)
            .map(|(key, _)| key.clone());
        let removed = key.and_then(|key| guard.remove(&key));
        Ok(removed
            .filter(|entry| entry.expires_at > now)
            .map(|entry| entry.pending))
    }
}
