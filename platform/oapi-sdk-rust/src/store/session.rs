use std::collections::{HashMap, HashSet};
use std::sync::{Arc, Mutex, MutexGuard};

use async_trait::async_trait;

use crate::error::BrainIDError;
use crate::model::{subject_aliases, Session};
use crate::store::{ClockFn, SessionStore, read_clock, system_now_seconds, write_clock};


fn lock_state<'a, T>(
    mutex: &'a Mutex<T>,
    name: &str,
) -> Result<MutexGuard<'a, T>, BrainIDError> {
    mutex
        .lock()
        .map_err(|_| BrainIDError::StorageError(format!("{name} lock poisoned")))
}

struct SessionMemoryState {
    sessions: HashMap<String, Session>,
    by_sid: HashMap<String, HashSet<String>>,
    by_subject: HashMap<String, HashSet<String>>,
}

impl SessionMemoryState {
    fn new() -> Self {
        Self {
            sessions: HashMap::new(),
            by_sid: HashMap::new(),
            by_subject: HashMap::new(),
        }
    }

    fn remove_session(&mut self, session_id: &str) -> Option<Session> {
        let session = self.sessions.remove(session_id)?;
        if let Some(sid) = session.sid.as_deref().filter(|sid| !sid.is_empty()) {
            let empty = if let Some(ids) = self.by_sid.get_mut(sid) {
                ids.remove(session_id);
                ids.is_empty()
            } else {
                false
            };
            if empty {
                self.by_sid.remove(sid);
            }
        }
        for subject in subject_aliases(&session) {
            let empty = if let Some(ids) = self.by_subject.get_mut(&subject) {
                ids.remove(session_id);
                ids.is_empty()
            } else {
                false
            };
            if empty {
                self.by_subject.remove(&subject);
            }
        }
        Some(session)
    }

    fn purge_expired(&mut self, now: u64) {
        let expired: Vec<String> = self
            .sessions
            .iter()
            .filter(|(_, session)| now >= session.expires_at)
            .map(|(session_id, _)| session_id.clone())
            .collect();
        for session_id in expired {
            self.remove_session(&session_id);
        }
    }
}

/// Thread-safe in-memory session store with `sid`/`subject` indexes and TTL cleanup.
#[derive(Clone)]
pub struct InMemorySessionStore {
    state: Arc<Mutex<SessionMemoryState>>,
    clock: Arc<Mutex<ClockFn>>,
}

impl Default for InMemorySessionStore {
    fn default() -> Self {
        Self::new()
    }
}

impl InMemorySessionStore {
    pub fn new() -> Self {
        Self::with_clock(Arc::new(system_now_seconds))
    }

    pub fn with_clock(clock: ClockFn) -> Self {
        Self {
            state: Arc::new(Mutex::new(SessionMemoryState::new())),
            clock: Arc::new(Mutex::new(clock)),
        }
    }

    pub async fn len(&self) -> Result<usize, BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "session store")?;
        guard.purge_expired(now);
        Ok(guard.sessions.len())
    }

    pub async fn is_empty(&self) -> Result<bool, BrainIDError> {
        Ok(self.len().await? == 0)
    }
}

#[async_trait]
impl SessionStore for InMemorySessionStore {
    fn set_clock(&self, now_fn: ClockFn) {
        write_clock(&self.clock, now_fn);
    }

    async fn save_session(&self, session: Session) -> Result<(), BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "session store")?;
        guard.purge_expired(now);
        if guard.sessions.contains_key(&session.session_id) {
            guard.remove_session(&session.session_id);
        }
        let session_id = session.session_id.clone();
        if let Some(sid) = session.sid.as_deref().filter(|sid| !sid.is_empty()) {
            guard
                .by_sid
                .entry(sid.to_string())
                .or_default()
                .insert(session_id.clone());
        }
        for subject in subject_aliases(&session) {
            guard
                .by_subject
                .entry(subject)
                .or_default()
                .insert(session_id.clone());
        }
        guard.sessions.insert(session_id, session);
        Ok(())
    }

    async fn get_session(&self, session_id: &str) -> Result<Option<Session>, BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "session store")?;
        guard.purge_expired(now);
        Ok(guard.sessions.get(session_id).cloned())
    }

    async fn delete_session(&self, session_id: &str) -> Result<bool, BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "session store")?;
        guard.purge_expired(now);
        Ok(guard.remove_session(session_id).is_some())
    }

    async fn delete_sessions_by_sid(&self, sid: &str) -> Result<usize, BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "session store")?;
        guard.purge_expired(now);
        let ids: Vec<String> = guard
            .by_sid
            .get(sid)
            .map(|ids| ids.iter().cloned().collect())
            .unwrap_or_default();
        let mut count = 0;
        for id in ids {
            if guard.remove_session(&id).is_some() {
                count += 1;
            }
        }
        Ok(count)
    }

    async fn delete_sessions_by_subject(&self, subject: &str) -> Result<usize, BrainIDError> {
        let now = (read_clock(&self.clock))();
        let mut guard = lock_state(&self.state, "session store")?;
        guard.purge_expired(now);
        let ids: Vec<String> = guard
            .by_subject
            .get(subject)
            .map(|ids| ids.iter().cloned().collect())
            .unwrap_or_default();
        let mut count = 0;
        for id in ids {
            if guard.remove_session(&id).is_some() {
                count += 1;
            }
        }
        Ok(count)
    }
}
