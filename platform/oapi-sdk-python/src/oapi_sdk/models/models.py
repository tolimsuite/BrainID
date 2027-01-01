"""Data models used across the SDK."""

from __future__ import annotations

import hashlib
import json
from dataclasses import dataclass, field
from enum import Enum
from typing import Any, Dict, List, Mapping, Optional, Union


@dataclass
class PendingLogin:
    state: str
    nonce: str
    code_verifier: str
    redirect_after: str
    created_at: int
    request_id: Optional[str] = None
    # SHA-256 hex hash of the browser-bound login state cookie value.
    state_cookie_hash: str = ""

    def expected_state_cookie_hash(self) -> str:
        if self.state_cookie_hash:
            return self.state_cookie_hash
        digest = hashlib.sha256(self.state.encode("utf-8")).hexdigest()
        return digest

    def __repr__(self) -> str:
        return (
            "PendingLogin(state={!r}, nonce={!r}, code_verifier='<redacted>', "
            "redirect_after={!r}, created_at={!r}, request_id={!r}, "
            "state_cookie_hash='<redacted>')"
        ).format(
            self.state,
            self.nonce,
            self.redirect_after,
            self.created_at,
            self.request_id,
        )


@dataclass
class Session:
    session_id: str
    subject: str
    id_token: str
    access_token: str = ""
    sid: Optional[str] = None
    refresh_token: Optional[str] = None
    claims: Dict[str, Any] = field(default_factory=dict)
    created_at: int = 0
    last_accessed_at: int = 0
    expires_at: int = 0

    def __repr__(self) -> str:
        return (
            "Session(session_id={!r}, subject={!r}, sid={!r}, id_token='<redacted>', "
            "access_token='<redacted>', refresh_token={!r}, claims={!r}, "
            "created_at={!r}, last_accessed_at={!r}, expires_at={!r})"
        ).format(
            self.session_id,
            self.subject,
            self.sid,
            "<redacted>" if self.refresh_token else None,
            self.claims,
            self.created_at,
            self.last_accessed_at,
            self.expires_at,
        )

    def to_dict(self) -> Dict[str, Any]:
        return {
            "session_id": self.session_id,
            "subject": self.subject,
            "sid": self.sid,
            "id_token": self.id_token,
            "access_token": self.access_token,
            "refresh_token": self.refresh_token,
            "claims": dict(self.claims),
            "created_at": self.created_at,
            "last_accessed_at": self.last_accessed_at,
            "expires_at": self.expires_at,
        }


@dataclass
class AuthResult:
    """Result of resolving credentials from a request (session cookie or Bearer token)."""

    authenticated: bool = False
    subject: Optional[str] = None
    sid: Optional[str] = None
    session_id: Optional[str] = None
    session: Optional[Session] = None
    claims: Optional[Dict[str, Any]] = None
    token_type: Optional[str] = None

    @property
    def is_authenticated(self) -> bool:
        return self.authenticated

    def to_session_check_dict(self) -> Dict[str, Any]:
        if not self.authenticated:
            return {"authenticated": False}
        return {
            "authenticated": True,
            "subject": self.subject,
            "sid": self.sid,
            "session_id": self.session_id,
        }


class LogoutKind(str, Enum):
    TEST_CHALLENGE = "test_challenge"
    OK = "ok"
    DUPLICATE = "duplicate"
    TEST = "test_challenge"


@dataclass
class LogoutOutcome:
    kind: LogoutKind
    proof: Optional[str] = None
    deleted_sessions: int = 0
    duplicate: bool = False
    test: bool = False
    jti: Optional[str] = None
    sid: Optional[str] = None
    sub: Optional[str] = None
    claims: Optional[Dict[str, Any]] = None

    @property
    def is_test(self) -> bool:
        return self.kind == LogoutKind.TEST_CHALLENGE

    @property
    def is_duplicate(self) -> bool:
        return self.kind == LogoutKind.DUPLICATE

    @property
    def is_ok(self) -> bool:
        return self.kind == LogoutKind.OK

    def to_dict(self) -> Dict[str, Any]:
        return {
            "kind": self.kind.value if isinstance(self.kind, LogoutKind) else self.kind,
            "proof": self.proof,
            "deleted_sessions": self.deleted_sessions,
            "duplicate": self.duplicate,
            "test": self.test,
            "jti": self.jti,
            "sid": self.sid,
            "sub": self.sub,
        }


@dataclass
class LogoutMessageResult:
    handled: bool
    ignored_reason: Optional[str] = None
    outcome: Optional[LogoutOutcome] = None
    deleted_sessions: int = 0
    duplicate: bool = False
    test: bool = False
    proof: Optional[str] = None

    @property
    def kind(self) -> Optional[LogoutKind]:
        return self.outcome.kind if self.outcome is not None else None

    def to_dict(self) -> Dict[str, Any]:
        result: Dict[str, Any] = {
            "handled": self.handled,
            "ignored_reason": self.ignored_reason,
            "deleted_sessions": self.deleted_sessions,
            "duplicate": self.duplicate,
            "test": self.test,
            "proof": self.proof,
        }
        if self.outcome is not None:
            result["kind"] = self.outcome.kind.value
        return result

    def __getitem__(self, key: str) -> Any:
        return self.to_dict()[key]

    def get(self, key: str, default: Any = None) -> Any:
        return self.to_dict().get(key, default)


@dataclass
class HttpRequest:
    """Framework-neutral request abstraction passed to routing helpers."""

    method: str = "GET"
    path: str = "/"
    query: Union[str, Mapping[str, Any], None] = None
    headers: Mapping[str, str] = field(default_factory=dict)
    body: bytes = b""
    content_type: str = ""


@dataclass
class HttpResponse:
    status: int
    headers: Dict[str, str] = field(default_factory=dict)
    body: bytes = b""
    # Additional Set-Cookie values emitted after the primary `Set-Cookie` header.
    cookies: List[str] = field(default_factory=list)

    @property
    def status_code(self) -> int:
        return self.status

    @property
    def content_type(self) -> Optional[str]:
        return self.header("Content-Type")

    def header(self, name: str, default: Optional[str] = None) -> Optional[str]:
        lower = name.lower()
        for key, value in self.headers.items():
            if key.lower() == lower:
                return value
        return default

    def text(self, encoding: str = "utf-8") -> str:
        return self.body.decode(encoding)

    def json(self) -> Any:
        return json.loads(self.body.decode("utf-8"))


@dataclass
class AccessToken:
    access_token: str
    expires_in: int
    expires_at_unix: int

    def __repr__(self) -> str:
        return "AccessToken(access_token='<redacted>', expires_in={!r}, expires_at_unix={!r})".format(
            self.expires_in, self.expires_at_unix
        )

    @property
    def expires_at(self) -> int:
        return self.expires_at_unix


def session_subject_aliases(session: "Session") -> list:
    """Subjects a logout token `sub` may match: session subject plus identity claim aliases."""
    keys: list = []
    if session.subject:
        keys.append(session.subject)
    for name in ("sub", "userId", "username"):
        value = session.claims.get(name)
        if isinstance(value, str):
            value = value.strip()
            if value and value not in keys:
                keys.append(value)
    return keys
