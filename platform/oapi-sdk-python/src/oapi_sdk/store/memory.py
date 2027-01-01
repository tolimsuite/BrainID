"""Thread-safe in-memory store implementations with TTL cleanup on access."""

from __future__ import annotations

import threading
import time
from typing import Dict, Optional, Set, Tuple

from ..models import PendingLogin, Session
from ..models.models import session_subject_aliases
from .base import PendingLoginStore, RevocationStore, SessionStore


def _resolve_now(now: Optional[float]) -> float:
    return time.time() if now is None else now


class MemoryPendingLoginStore(PendingLoginStore):
    def __init__(self) -> None:
        self._lock = threading.RLock()
        self._items: Dict[str, Tuple[PendingLogin, float]] = {}

    def _purge(self, now: float) -> None:
        expired = [key for key, (_, expires_at) in self._items.items() if now >= expires_at]
        for key in expired:
            self._items.pop(key, None)

    def save(self, pending: PendingLogin, ttl_seconds: int, now: Optional[float] = None) -> None:
        current = _resolve_now(now)
        expires_at = current + ttl_seconds
        with self._lock:
            self._purge(current)
            self._items[pending.state] = (pending, expires_at)

    def peek(self, state: str, now: Optional[float] = None) -> Optional[PendingLogin]:
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            entry = self._items.get(state)
            if entry is None:
                return None
            pending, expires_at = entry
            if current >= expires_at:
                return None
            return pending

    def consume(self, state: str, now: Optional[float] = None) -> Optional[PendingLogin]:
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            entry = self._items.pop(state, None)
            if entry is None:
                return None
            pending, expires_at = entry
            if current >= expires_at:
                return None
            return pending

    def consume_by_request_id(
        self, request_id: str, now: Optional[float] = None
    ) -> Optional[PendingLogin]:
        if not request_id:
            return None
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            match_state = None
            for state, (pending, _expires_at) in self._items.items():
                if pending.request_id == request_id:
                    match_state = state
                    break
            if match_state is None:
                return None
            entry = self._items.pop(match_state, None)
            if entry is None:
                return None
            pending, expires_at = entry
            if current >= expires_at:
                return None
            return pending

    def consume_by_state_cookie_hash(
        self, cookie_hash: str, now: Optional[float] = None
    ) -> Optional[PendingLogin]:
        if not cookie_hash:
            return None
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            match_state = None
            for state, (pending, _expires_at) in self._items.items():
                if pending.expected_state_cookie_hash() == cookie_hash:
                    match_state = state
                    break
            if match_state is None:
                return None
            entry = self._items.pop(match_state, None)
            if entry is None:
                return None
            pending, expires_at = entry
            if current >= expires_at:
                return None
            return pending


class MemorySessionStore(SessionStore):
    def __init__(self) -> None:
        self._lock = threading.RLock()
        self._sessions: Dict[str, Session] = {}
        self._sid_index: Dict[str, Set[str]] = {}
        self._subject_index: Dict[str, Set[str]] = {}

    def _unindex(self, session: Session) -> None:
        if session.sid:
            ids = self._sid_index.get(session.sid)
            if ids is not None:
                ids.discard(session.session_id)
                if not ids:
                    self._sid_index.pop(session.sid, None)
        for key in session_subject_aliases(session):
            ids = self._subject_index.get(key)
            if ids is not None:
                ids.discard(session.session_id)
                if not ids:
                    self._subject_index.pop(key, None)

    def _purge(self, now: float) -> None:
        expired = [
            session_id
            for session_id, session in self._sessions.items()
            if now >= session.expires_at
        ]
        for session_id in expired:
            session = self._sessions.pop(session_id, None)
            if session is not None:
                self._unindex(session)

    def save(self, session: Session, now: Optional[float] = None) -> None:
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            existing = self._sessions.get(session.session_id)
            if existing is not None:
                self._unindex(existing)
            self._sessions[session.session_id] = session
            if session.sid:
                self._sid_index.setdefault(session.sid, set()).add(session.session_id)
            for key in session_subject_aliases(session):
                self._subject_index.setdefault(key, set()).add(session.session_id)

    def get(self, session_id: str, now: Optional[float] = None) -> Optional[Session]:
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            return self._sessions.get(session_id)

    def delete(self, session_id: str, now: Optional[float] = None) -> bool:
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            session = self._sessions.pop(session_id, None)
            if session is None:
                return False
            self._unindex(session)
            return True

    def delete_sessions_by_sid(self, sid: str, now: Optional[float] = None) -> int:
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            if not sid:
                return 0
            ids = list(self._sid_index.pop(sid, set()))
            removed = 0
            for session_id in ids:
                session = self._sessions.pop(session_id, None)
                if session is not None:
                    removed += 1
                    self._unindex(session)
            return removed

    def delete_sessions_by_subject(self, subject: str, now: Optional[float] = None) -> int:
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            if not subject:
                return 0
            ids = list(self._subject_index.pop(subject, set()))
            removed = 0
            for session_id in ids:
                session = self._sessions.pop(session_id, None)
                if session is not None:
                    removed += 1
                    self._unindex(session)
            return removed


class MemoryRevocationStore(RevocationStore):
    def __init__(self) -> None:
        self._lock = threading.RLock()
        self._sids: Dict[str, float] = {}
        self._subjects: Dict[str, float] = {}
        self._jtis: Dict[str, float] = {}

    @staticmethod
    def _purge_map(entries: Dict[str, float], now: float) -> None:
        expired = [key for key, expires_at in entries.items() if now >= expires_at]
        for key in expired:
            entries.pop(key, None)

    def _purge(self, now: float) -> None:
        self._purge_map(self._sids, now)
        self._purge_map(self._subjects, now)
        self._purge_map(self._jtis, now)

    def mark_revoked_sid(self, sid: str, ttl_seconds: int, now: Optional[float] = None) -> None:
        if not sid:
            return
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            self._sids[sid] = current + ttl_seconds

    def is_revoked_sid(self, sid: str, now: Optional[float] = None) -> bool:
        if not sid:
            return False
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            return sid in self._sids

    def mark_revoked_subject(
        self, subject: str, ttl_seconds: int, now: Optional[float] = None
    ) -> None:
        if not subject:
            return
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            self._subjects[subject] = current + ttl_seconds

    def is_revoked_subject(self, subject: str, now: Optional[float] = None) -> bool:
        if not subject:
            return False
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            return subject in self._subjects

    def mark_jti_seen(self, jti: str, ttl_seconds: int, now: Optional[float] = None) -> bool:
        if not jti:
            return True
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            if jti in self._jtis:
                return False
            self._jtis[jti] = current + ttl_seconds
            return True

    def is_revoked_jti(self, jti: str, now: Optional[float] = None) -> bool:
        if not jti:
            return False
        current = _resolve_now(now)
        with self._lock:
            self._purge(current)
            return jti in self._jtis
