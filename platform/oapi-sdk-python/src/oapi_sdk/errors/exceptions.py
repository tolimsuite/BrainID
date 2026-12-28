"""Unified exception hierarchy for the SDK."""

from __future__ import annotations

from typing import Any, Optional


class BrainIDError(Exception):
    """Base class for every SDK error."""


class ConfigError(BrainIDError):
    """Raised when the SDK configuration is missing or invalid."""


class InvalidRequest(BrainIDError):
    """Raised for malformed or invalid login/callback requests."""


class InvalidToken(BrainIDError):
    """Raised when a token, assertion or message fails validation."""


class InvalidMessage(BrainIDError):
    """Raised for permanently invalid RabbitMQ logout messages."""


class TokenExchangeError(BrainIDError):
    """Raised when the token endpoint rejects the authorization code exchange."""

    def __init__(
        self,
        message: Optional[str] = None,
        *,
        status_code: Optional[int] = None,
        error: Optional[str] = None,
        error_description: Optional[str] = None,
    ) -> None:
        self.status_code = status_code
        self.error = error
        self.error_description = error_description
        if message is None:
            parts = ["token exchange failed"]
            if status_code is not None:
                parts.append(f"HTTP {status_code}")
            if error:
                parts.append(str(error))
            if error_description:
                parts.append(str(error_description))
            message = ": ".join([parts[0], " ".join(parts[1:])]) if len(parts) > 1 else parts[0]
        super().__init__(message)

    @property
    def status(self) -> Optional[int]:
        return self.status_code


class ServerError(BrainIDError):
    """Retryable server-side failure such as an unreachable or invalid JWKS/metadata."""


class OpenApiError(BrainIDError):
    """Raised when an Open API token operation or generic request fails."""

    def __init__(
        self,
        message: Optional[str] = None,
        *,
        status_code: Optional[int] = None,
        code: Any = None,
        msg: Optional[str] = None,
        body: Any = None,
    ) -> None:
        self.status_code = status_code
        self.code = code
        self.msg = msg
        self.body = body
        if message is None:
            parts = ["Open API error"]
            if status_code is not None:
                parts.append(f"HTTP {status_code}")
            if code not in (None, ""):
                parts.append(f"code={code}")
            if msg:
                parts.append(str(msg))
            message = ": ".join([parts[0], " ".join(parts[1:])]) if len(parts) > 1 else parts[0]
        super().__init__(message)

    @property
    def status(self) -> Optional[int]:
        return self.status_code


class StorageError(BrainIDError):
    """Raised when a session/pending/revocation store operation fails."""
