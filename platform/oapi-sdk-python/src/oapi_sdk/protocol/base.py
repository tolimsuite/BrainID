"""Protocol abstraction and shared protocol context."""

from __future__ import annotations

import uuid
from abc import ABC, abstractmethod
from dataclasses import dataclass
from typing import Any, Callable, Dict, Optional

from ..config import BrainIDConfig
from ..core.jwks import JwksCache
from ..models import Session
from ..store import PendingLoginStore, RevocationStore, SessionStore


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
        self, params: Dict[str, Any], now: Optional[float] = None
    ) -> Dict[str, Any]:
        raise NotImplementedError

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
