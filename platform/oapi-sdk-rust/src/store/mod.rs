use std::sync::{Arc, Mutex};
use std::time::{SystemTime, UNIX_EPOCH};

use async_trait::async_trait;

use crate::error::BrainIDError;
use crate::model::{PendingLogin, Session};

mod logout;
mod pending;
mod session;

pub use logout::InMemoryLogoutStore;
pub use pending::InMemoryPendingLoginStore;
pub use session::InMemorySessionStore;

pub type ClockFn = Arc<dyn Fn() -> u64 + Send + Sync>;

pub(crate) fn read_clock(slot: &Mutex<ClockFn>) -> ClockFn {
    match slot.lock() {
        Ok(guard) => guard.clone(),
        Err(poisoned) => poisoned.into_inner().clone(),
    }
}

pub(crate) fn write_clock(slot: &Mutex<ClockFn>, clock: ClockFn) {
    match slot.lock() {
        Ok(mut guard) => *guard = clock,
        Err(poisoned) => *poisoned.into_inner() = clock,
    }
}

/// Current UTC unix time in seconds.
pub fn system_now_seconds() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|duration| duration.as_secs())
        .unwrap_or(0)
}

#[async_trait]
pub trait PendingLoginStore: Send + Sync {
    async fn save_pending_login(
        &self,
        pending: PendingLogin,
        ttl_seconds: u64,
    ) -> Result<(), BrainIDError>;
    /// Atomically fetch and delete a pending login. Expired entries are removed and ignored.
    async fn consume_pending_login(&self, state: &str) -> Result<Option<PendingLogin>, BrainIDError>;

    /// Atomically fetch and delete a pending login by SAML request ID.
    /// Custom stores that do not support SAML may keep the default implementation.
    async fn consume_pending_login_by_request_id(
        &self,
        _request_id: &str,
    ) -> Result<Option<PendingLogin>, BrainIDError> {
        Ok(None)
    }

    /// Atomically fetch and delete a pending login bound to the given browser state
    /// cookie hash (SHA-256 hex of the cookie value). Protocols whose callback carries
    /// no state parameter (CAS, JWT, Form) locate their pending login through this.
    async fn consume_pending_login_by_state_cookie_hash(
        &self,
        _cookie_hash: &str,
    ) -> Result<Option<PendingLogin>, BrainIDError> {
        Ok(None)
    }

    fn set_clock(&self, _now_fn: ClockFn) {}
}

#[async_trait]
pub trait SessionStore: Send + Sync {
    async fn save_session(&self, session: Session) -> Result<(), BrainIDError>;
    async fn get_session(&self, session_id: &str) -> Result<Option<Session>, BrainIDError>;
    async fn delete_session(&self, session_id: &str) -> Result<bool, BrainIDError>;
    async fn delete_sessions_by_sid(&self, sid: &str) -> Result<usize, BrainIDError>;
    async fn delete_sessions_by_subject(&self, subject: &str) -> Result<usize, BrainIDError>;
    fn set_clock(&self, _now_fn: ClockFn) {}
}

#[async_trait]
pub trait LogoutStore: Send + Sync {
    /// Marks a `jti` as seen; returns `true` if it was newly seen, `false` if already present.
    async fn mark_jti_seen(&self, jti: &str, ttl_seconds: u64) -> Result<bool, BrainIDError>;
    async fn revoked_jti(&self, jti: &str) -> Result<bool, BrainIDError>;
    async fn mark_revoked_sid(&self, sid: &str, ttl_seconds: u64) -> Result<(), BrainIDError>;
    async fn revoked_sid(&self, sid: &str) -> Result<bool, BrainIDError>;
    async fn mark_revoked_subject(
        &self,
        subject: &str,
        ttl_seconds: u64,
    ) -> Result<(), BrainIDError>;
    async fn revoked_subject(&self, subject: &str) -> Result<bool, BrainIDError>;
    fn set_clock(&self, _now_fn: ClockFn) {}
}
