"""Protocol abstraction and shared protocol context."""

from __future__ import annotations

import hashlib
import hmac
import uuid
from abc import ABC, abstractmethod
from dataclasses import dataclass
from typing import Any, Callable, Dict, Optional

from ..config import BrainIDConfig
from ..core.jwks import JwksCache
from ..errors import InvalidRequest
from ..models import PendingLogin, Session
from ..store import PendingLoginStore, RevocationStore, SessionStore


def state_cookie_hash(state: str) -> str:
    """SHA-256 hex hash of a browser-bound login state cookie value."""
    return hashlib.sha256(state.encode("utf-8")).hexdigest()


def pending_cookie_hash(cookie_value: Optional[str]) -> Optional[str]:
    if not isinstance(cookie_value, str):
        return None
    value = cookie_value.strip()
    if not value:
        return None
    return state_cookie_hash(value)


def verify_pending_state_cookie(pending: PendingLogin, login_state_cookie: Optional[str]) -> None:
    actual = pending_cookie_hash(login_state_cookie)
    if actual is None:
        raise InvalidRequest("missing login state cookie")
    if not hmac.compare_digest(actual, pending.expected_state_cookie_hash()):
        raise InvalidRequest("login state cookie mismatch")


@dataclass
class ProtocolContext:
    config: BrainIDConfig
    pending_login_store: PendingLoginStore
    session_store: SessionStore
    revocation_store: RevocationStore
    jwks_cache: JwksCache
    clock: Callable[[], float]

    def resolve_now(self, now: Optional[float] = None) -> float:
        return self.clock() if now is None else now


class LoginProtocol(ABC):
    """Base class for login/callback protocol handlers."""

    name: str = "base"

    def __init__(self, context: ProtocolContext) -> None:
        self.context = context
        self.config = context.config

    @abstractmethod
    def start_login(
        self, redirect_after: Optional[str] = None, now: Optional[float] = None
    ) -> Dict[str, str]:
        raise NotImplementedError

    @abstractmethod
    def handle_callback(
        self,
        params: Dict[str, Any],
        now: Optional[float] = None,
        *,
        login_state_cookie: Optional[str] = None,
    ) -> Dict[str, Any]:
        raise NotImplementedError

    def _save_pending(
        self,
        *,
        state: str,
        redirect_after: str,
        current: float,
        nonce: str = "",
        code_verifier: str = "",
        request_id: Optional[str] = None,
    ) -> PendingLogin:
        pending = PendingLogin(
            state=state,
            nonce=nonce,
            code_verifier=code_verifier,
            redirect_after=redirect_after,
            created_at=current,
            request_id=request_id,
            state_cookie_hash=state_cookie_hash(state),
        )
        self.context.pending_login_store.save(
            pending, self.config.pending_login_ttl_seconds, now=current
        )
        return pending

    def create_session(
        self,
        *,
        subject: str,
        sid: Optional[str],
        id_token: str,
        access_token: str,
        refresh_token: Optional[str],
        claims: Dict[str, Any],
        now: float,
        redirect_after: str = "/",
    ) -> Dict[str, Any]:
        session = Session(
            session_id=str(uuid.uuid4()),
            subject=subject,
            sid=sid,
            id_token=id_token,
            access_token=access_token,
            refresh_token=refresh_token,
            claims=dict(claims),
            created_at=now,
            last_accessed_at=now,
            expires_at=now + self.config.session_ttl_seconds,
        )
        self.context.session_store.save(session, now=now)
        return {"session": session, "redirect_after": redirect_after or "/"}
