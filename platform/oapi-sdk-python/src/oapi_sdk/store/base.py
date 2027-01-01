"""Store interfaces for pending logins, local sessions and revocations."""

from __future__ import annotations

from abc import ABC, abstractmethod
from typing import Optional

from ..models import PendingLogin, Session


class PendingLoginStore(ABC):
    """Stores pending login state with one-time atomic consumption."""

    @abstractmethod
    def save(self, pending: PendingLogin, ttl_seconds: int, now: Optional[float] = None) -> None:
        raise NotImplementedError

    @abstractmethod
    def consume(self, state: str, now: Optional[float] = None) -> Optional[PendingLogin]:
        raise NotImplementedError

    def consume_by_request_id(
        self, request_id: str, now: Optional[float] = None
    ) -> Optional[PendingLogin]:
        """Optional lookup/consume by protocol request id (used by SAML)."""
        return None

    def consume_by_state_cookie_hash(
        self, cookie_hash: str, now: Optional[float] = None
    ) -> Optional[PendingLogin]:
        """Atomically consume the pending login bound to a browser state cookie hash."""
        return None


class SessionStore(ABC):
    """Stores local application sessions indexed by id, sid and subject."""

    @abstractmethod
    def save(self, session: Session, now: Optional[float] = None) -> None:
        raise NotImplementedError

    @abstractmethod
    def get(self, session_id: str, now: Optional[float] = None) -> Optional[Session]:
        raise NotImplementedError

    @abstractmethod
    def delete(self, session_id: str, now: Optional[float] = None) -> bool:
        raise NotImplementedError

    @abstractmethod
    def delete_sessions_by_sid(self, sid: str, now: Optional[float] = None) -> int:
        raise NotImplementedError

    @abstractmethod
    def delete_sessions_by_subject(self, subject: str, now: Optional[float] = None) -> int:
        raise NotImplementedError


class RevocationStore(ABC):
    """Stores revocation blacklists (sid/sub/jti) with TTLs and jti deduplication."""

    @abstractmethod
    def mark_revoked_sid(self, sid: str, ttl_seconds: int, now: Optional[float] = None) -> None:
        raise NotImplementedError

    @abstractmethod
    def is_revoked_sid(self, sid: str, now: Optional[float] = None) -> bool:
        raise NotImplementedError

    @abstractmethod
    def mark_revoked_subject(
        self, subject: str, ttl_seconds: int, now: Optional[float] = None
    ) -> None:
        raise NotImplementedError

    @abstractmethod
    def is_revoked_subject(self, subject: str, now: Optional[float] = None) -> bool:
        raise NotImplementedError

    @abstractmethod
    def mark_jti_seen(self, jti: str, ttl_seconds: int, now: Optional[float] = None) -> bool:
        """Mark a jti as seen; return True when newly seen, False when already present."""
        raise NotImplementedError

    @abstractmethod
    def is_revoked_jti(self, jti: str, now: Optional[float] = None) -> bool:
        raise NotImplementedError

    def revoked_sid(self, sid: str, now: Optional[float] = None) -> bool:
        return self.is_revoked_sid(sid, now=now)

    def revoked_subject(self, subject: str, now: Optional[float] = None) -> bool:
        return self.is_revoked_subject(subject, now=now)

    def revoked_jti(self, jti: str, now: Optional[float] = None) -> bool:
        return self.is_revoked_jti(jti, now=now)

    def mark_revoked_jti(self, jti: str, ttl_seconds: int, now: Optional[float] = None) -> bool:
        return self.mark_jti_seen(jti, ttl_seconds, now=now)
