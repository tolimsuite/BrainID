use std::collections::HashMap;
use std::sync::{Arc, Mutex, MutexGuard};

use async_trait::async_trait;

use crate::error::BrainIDError;
use crate::store::{ClockFn, LogoutStore, read_clock, system_now_seconds, write_clock};

fn lock_state<'a, T>(
    mutex: &'a Mutex<T>,
    name: &str,
) -> Result<MutexGuard<'a, T>, BrainIDError> {
    mutex
        .lock()
        .map_err(|_| BrainIDError::StorageError(format!("{name} lock poisoned")))
}

struct LogoutMemoryState {
    /// `jti` seen set, used both for duplicate detection and bearer token revocation.
    jti_seen: HashMap<String, u64>,
    revoked_sids: HashMap<String, u64>,
    revoked_subjects: HashMap<String, u64>,
}

impl LogoutMemoryState {
    fn new() -> Self {
        Self {
            jti_seen: HashMap::new(),
            revoked_sids: HashMap::new(),
            revoked_subjects: HashMap::new(),
        }
    }

    fn purge_expired(&mut self, now: u64) {
        self.jti_seen.retain(|_, expires_at| *expires_at > now);
        self.revoked_sids.retain(|_, expires_at| *expires_at > now);
        self.revoked_subjects
            .retain(|_, expires_at| *expires_at > now);
    }
}

/// Thread-safe in-memory logout/revocation store with TTL cleanup.
#[derive(Clone)]
pub struct InMemoryLogoutStore {
    state: Arc<Mutex<LogoutMemoryState>>,
    clock: Arc<Mutex<ClockFn>>,
}

impl Default for InMemoryLogoutStore {
    fn default() -> Self {
        Self::new()
    }
}

impl InMemoryLogoutStore {
    pub fn new() -> Self {
        Self::with_clock(Arc::new(system_now_seconds))
    }

    pub fn with_clock(clock: ClockFn) -> Self {
        Self {
            state: Arc::new(Mutex::new(LogoutMemoryState::new())),
            clock: Arc::new(Mutex::new(clock)),
        }
    }
}

#[async_trait]
impl LogoutStore for InMemoryLogoutStore {
    fn set_clock(&self, now_fn: ClockFn) {
        write_clock(&self.clock, now_fn);
    }

    async fn mark_jti_seen(&self, jti: &str, ttl_seconds: u64) -> Result<bool, BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "logout store")?;
        guard.purge_expired(now);
        if guard.jti_seen.contains_key(jti) {
            return Ok(false);
        }
        guard
            .jti_seen
            .insert(jti.to_string(), now.saturating_add(ttl_seconds));
        Ok(true)
    }

    async fn revoked_jti(&self, jti: &str) -> Result<bool, BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "logout store")?;
        guard.purge_expired(now);
        Ok(guard.jti_seen.contains_key(jti))
    }

    async fn mark_revoked_sid(&self, sid: &str, ttl_seconds: u64) -> Result<(), BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "logout store")?;
        guard.purge_expired(now);
        guard
            .revoked_sids
            .insert(sid.to_string(), now.saturating_add(ttl_seconds));
        Ok(())
    }

    async fn revoked_sid(&self, sid: &str) -> Result<bool, BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "logout store")?;
        guard.purge_expired(now);
        Ok(guard.revoked_sids.contains_key(sid))
    }

    async fn mark_revoked_subject(
        &self,
        subject: &str,
        ttl_seconds: u64,
    ) -> Result<(), BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "logout store")?;
        guard.purge_expired(now);
        guard
            .revoked_subjects
            .insert(subject.to_string(), now.saturating_add(ttl_seconds));
        Ok(())
    }

    async fn revoked_subject(&self, subject: &str) -> Result<bool, BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "logout store")?;
        guard.purge_expired(now);
        Ok(guard.revoked_subjects.contains_key(subject))
    }
}
