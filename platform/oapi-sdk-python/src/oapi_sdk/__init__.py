"""BrainID OAPI SDK for Python (module ``oapi_sdk``).

Provides unified login/logout across five protocols (OIDC, SAML 2.0, CAS, JWT and
Form), local session management, OIDC Back-Channel Logout handling (HTTP and
RabbitMQ), L1 challenge proofs, L2 session checks, stateless Bearer JWT
verification with revocation checks, an Open API client, and WSGI/ASGI/stdlib
HTTP adapters. Core functionality uses only the Python standard library.
"""

from __future__ import annotations

from typing import Any, Optional

from .adapter import (
    BrainIDASGIMiddleware,
    BrainIDHTTPHandler,
    BrainIDHTTPRequestHandler,
    BrainIDRouter,
    BrainIDWSGIMiddleware,
    make_http_handler,
    route_request,
)
from .auth import BrainIDAuth
from .config import BrainIDConfig, ProtocolType
from .core import (
    JwksCache,
    XmlSignatureError,
    base64_standard_encode,
    b64url_decode,
    b64url_encode,
    compute_test_proof,
    get_header,
    is_safe_redirect_after,
    json_response,
    parse_callback_params,
    parse_cookie_header,
    parse_query_dict,
    parse_rsa_private_key,
    parse_rsa_public_key,
    pkce_challenge,
    rsa_verify_rs256,
    sanitize_redirect_after,
    verify_test_proof,
)
from .errors import (
    BrainIDError,
    ConfigError,
    InvalidMessage,
    InvalidRequest,
    InvalidToken,
    OpenApiError,
    ServerError,
    StorageError,
    TokenExchangeError,
)
from .models import (
    AccessToken,
    AuthResult,
    HttpRequest,
    HttpResponse,
    LogoutKind,
    LogoutMessageResult,
    LogoutOutcome,
    PendingLogin,
    Session,
)
from .openapi import BrainIDOpenApiClient
from .protocol import (
    CasProtocol,
    FormProtocol,
    JwtProtocol,
    LoginProtocol,
    OidcProtocol,
    ProtocolContext,
    ProtocolRegistry,
    SamlProtocol,
    create_protocol,
    verify_oidc_id_token,
)
from .rabbitmq import (
    RabbitMQConsumer,
    RabbitMQLogoutConsumer,
    handle_logout_message as _rabbitmq_handle_logout_message,
    start_rabbitmq_consumer,
)
from .store import (
    InMemoryPendingLoginStore,
    InMemoryRevocationStore,
    InMemorySessionStore,
    MemoryPendingLoginStore,
    MemoryRevocationStore,
    MemorySessionStore,
    PendingLoginStore,
    RevocationStore,
    SessionStore,
)

__version__ = "1.0.1+R2027.1"


def resolve_authenticated_session(
    auth: BrainIDAuth,
    headers: Any = None,
    *,
    cookie_header: Optional[str] = None,
    authorization: Optional[str] = None,
    now: Optional[float] = None,
):
    """Resolve credentials from headers using cookie session first, then Bearer token."""
    return auth.resolve_authenticated_session(
        headers,
        cookie_header=cookie_header,
        authorization=authorization,
        now=now,
    )


def handle_logout_message(auth: BrainIDAuth, payload: Any, now: Optional[float] = None) -> LogoutMessageResult:
    """Process a RabbitMQ logout notification payload without a broker connection."""
    return _rabbitmq_handle_logout_message(auth, payload, now=now)


__all__ = [
    "__version__",
    "BrainIDConfig",
    "ProtocolType",
    "BrainIDAuth",
    "BrainIDOpenApiClient",
    "AccessToken",
    "AuthResult",
    "HttpRequest",
    "HttpResponse",
    "LogoutKind",
    "LogoutMessageResult",
    "LogoutOutcome",
    "PendingLogin",
    "Session",
    "PendingLoginStore",
    "SessionStore",
    "RevocationStore",
    "MemoryPendingLoginStore",
    "MemorySessionStore",
    "MemoryRevocationStore",
    "InMemoryPendingLoginStore",
    "InMemorySessionStore",
    "InMemoryRevocationStore",
    "BrainIDRouter",
    "BrainIDWSGIMiddleware",
    "BrainIDASGIMiddleware",
    "BrainIDHTTPRequestHandler",
    "BrainIDHTTPHandler",
    "make_http_handler",
    "route_request",
    "RabbitMQLogoutConsumer",
    "RabbitMQConsumer",
    "start_rabbitmq_consumer",
    "compute_test_proof",
    "verify_test_proof",
    "resolve_authenticated_session",
    "handle_logout_message",
    "sanitize_redirect_after",
    "is_safe_redirect_after",
    "parse_query_dict",
    "parse_callback_params",
    "parse_cookie_header",
    "get_header",
    "json_response",
    "b64url_encode",
    "b64url_decode",
    "base64_standard_encode",
    "pkce_challenge",
    "rsa_verify_rs256",
    "JwksCache",
    "parse_rsa_public_key",
    "parse_rsa_private_key",
    "XmlSignatureError",
    "BrainIDError",
    "ConfigError",
    "InvalidRequest",
    "InvalidToken",
    "InvalidMessage",
    "TokenExchangeError",
    "ServerError",
    "OpenApiError",
    "StorageError",
    "LoginProtocol",
    "ProtocolContext",
    "ProtocolRegistry",
    "create_protocol",
    "OidcProtocol",
    "SamlProtocol",
    "CasProtocol",
    "JwtProtocol",
    "FormProtocol",
    "verify_oidc_id_token",
]
