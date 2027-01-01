"""Core authentication engine: protocol dispatch, sessions, logout, bearer and RabbitMQ handling."""

from __future__ import annotations

import dataclasses
import hmac
import json
import secrets
import time
import urllib.error
import urllib.parse
import urllib.request
from typing import Any, Dict, Mapping, Optional

from ..config import BrainIDConfig, ProtocolType
from ..core.crypto import base64_standard_encode, compute_test_proof
from ..core.http import (
    get_header,
    json_response,
    parse_cookie_header,
    query_param,
)
from ..core.jwks import JwksCache, verify_jwt_rs256
from ..core.jwt import audience_contains, is_number
from ..core.utils import resolve_now
from ..errors import (
    ConfigError,
    InvalidMessage,
    InvalidRequest,
    InvalidToken,
    ServerError,
    StorageError,
)
from ..models import (
    AuthResult,
    HttpRequest,
    HttpResponse,
    LogoutKind,
    LogoutMessageResult,
    LogoutOutcome,
    Session,
)
from ..models.models import session_subject_aliases
from ..protocol import (
    LoginProtocol,
    ProtocolContext,
    create_protocol,
    verify_oidc_id_token,
)
from ..protocol.base import pending_cookie_hash
from ..store import (
    MemoryPendingLoginStore,
    MemoryRevocationStore,
    MemorySessionStore,
    PendingLoginStore,
    RevocationStore,
    SessionStore,
)

_BODY_SIZE_LIMIT = 128 * 1024


class BrainIDAuth:
    """BrainID SSO/SLO engine with pluggable stores, protocols and injectable clock."""

    def __init__(
        self,
        config: BrainIDConfig,
        *,
        session_store: Optional[SessionStore] = None,
        pending_login_store: Optional[PendingLoginStore] = None,
        revocation_store: Optional[RevocationStore] = None,
        clock: Optional[Any] = None,
    ) -> None:
        if isinstance(config, Mapping):
            config = BrainIDConfig.from_mapping(config)
        if not isinstance(config, BrainIDConfig):
            raise ConfigError("config must be a BrainIDConfig")
        self.config = config
        self.session_store: SessionStore = session_store or MemorySessionStore()
        self.pending_login_store: PendingLoginStore = pending_login_store or MemoryPendingLoginStore()
        self.revocation_store: RevocationStore = revocation_store or MemoryRevocationStore()
        self._clock = clock or (lambda: int(time.time()))
        self._jwks_cache = JwksCache(
            timeout_seconds=config.http_timeout_seconds,
            ttl_seconds=config.jwks_cache_ttl_seconds,
            clock=self._clock,
        )
        self._protocol_context = ProtocolContext(
            config=config,
            pending_login_store=self.pending_login_store,
            session_store=self.session_store,
            revocation_store=self.revocation_store,
            jwks_cache=self._jwks_cache,
            clock=self._clock,
        )
        self.protocol: LoginProtocol = create_protocol(config.protocol, self._protocol_context)
        self.protocol_name = (
            config.protocol.value
            if isinstance(config.protocol, ProtocolType)
            else str(config.protocol)
        )

    # ------------------------------------------------------------------
    # Time helper
    # ------------------------------------------------------------------
    def _now(self, now: Optional[float] = None) -> float:
        return resolve_now(self._clock, now)

    # ------------------------------------------------------------------
    # Protocol-dispatched login / callback
    # ------------------------------------------------------------------
    def start_login(
        self, redirect_after: Optional[str] = None, now: Optional[float] = None
    ) -> Dict[str, str]:
        """Start a login flow using the configured protocol."""
        return self.protocol.start_login(redirect_after, now=now)

    def handle_callback(
        self,
        params: Any,
        now: Optional[float] = None,
        *,
        login_state_cookie: Optional[str] = None,
    ) -> Dict[str, Any]:
        """Handle a login callback using the configured protocol."""
        if isinstance(params, HttpRequest):
            from ..core.http import parse_callback_params

            if login_state_cookie is None:
                cookie_header = get_header(params.headers, "Cookie")
                login_state_cookie = parse_cookie_header(cookie_header).get(
                    self.config.login_state_cookie_name
                )
            content_type = (
                params.content_type
                or get_header(params.headers, "Content-Type", "")
                or ""
            )
            body = params.body
            if isinstance(body, str):
                body = body.encode("utf-8")
            method = (params.method or "GET").upper()
            params = parse_callback_params(
                params.query, body if method == "POST" else b"", content_type
            )
        return self.protocol.handle_callback(
            params, now=now, login_state_cookie=login_state_cookie
        )

    def verify_id_token(
        self,
        id_token: str,
        expected_nonce: Optional[str],
        now: Optional[float] = None,
    ) -> Dict[str, Any]:
        """Verify an OIDC ID token signature and claims against app JWKS."""
        return verify_oidc_id_token(
            self._protocol_context, id_token, expected_nonce, now=now
        )

    # ------------------------------------------------------------------
    # Local session authentication
    # ------------------------------------------------------------------
    def authenticate_session(
        self, session_id: Optional[str], now: Optional[float] = None
    ) -> Optional[Session]:
        """Validate and refresh a local session, deleting invalid/revoked sessions."""
        if not session_id or not isinstance(session_id, str):
            return None
        current = self._now(now)
        session = self.session_store.get(session_id, now=current)
        if session is None:
            return None
        if current >= session.expires_at:
            self.session_store.delete(session_id, now=current)
            return None
        if session.sid and self.revocation_store.is_revoked_sid(session.sid, now=current):
            self.session_store.delete(session_id, now=current)
            return None
        for alias in session_subject_aliases(session):
            if self.revocation_store.is_revoked_subject(alias, now=current):
                self.session_store.delete(session_id, now=current)
                return None
        if self.config.introspection_enabled:
            if not session.access_token:
                self.session_store.delete(session_id, now=current)
                return None
            introspection = self._introspect_token(session.access_token)
            if not isinstance(introspection, dict) or introspection.get("active") is not True:
                self.session_store.delete(session_id, now=current)
                return None
        updated = dataclasses.replace(session, last_accessed_at=current)
        self.session_store.save(updated, now=current)
        return updated

    def _introspect_token(self, token: Optional[str]) -> Optional[Dict[str, Any]]:
        if not isinstance(token, str) or token == "":
            return None
        basic = base64_standard_encode(
            f"{self.config.client_id}:{self.config.client_secret}".encode("utf-8")
        )
        form = urllib.parse.urlencode(
            [("token", token), ("token_type_hint", "access_token")]
        ).encode("utf-8")
        request = urllib.request.Request(
            self.config.introspection_endpoint,
            data=form,
            headers={
                "Authorization": f"Basic {basic}",
                "Content-Type": "application/x-www-form-urlencoded",
                "Accept": "application/json",
            },
            method="POST",
        )
        try:
            with urllib.request.urlopen(
                request, timeout=self.config.http_timeout_seconds
            ) as response:
                status = getattr(response, "status", None)
                if status is None:
                    status = response.getcode()
                if status is not None and not (200 <= int(status) < 300):
                    return None
                raw = response.read()
            parsed = json.loads(raw.decode("utf-8"))
        except Exception:
            return None
        return parsed if isinstance(parsed, dict) else None

    # ------------------------------------------------------------------
    # Bearer / JWT validation
    # ------------------------------------------------------------------
    def verify_bearer_token(
        self, token: Optional[str], now: Optional[float] = None
    ) -> Optional[Dict[str, Any]]:
        """Verify a Bearer token; returns claims/introspection result or None."""
        if not isinstance(token, str) or token == "":
            return None
        current = self._now(now)
        is_jwt = token.count(".") == 2
        if is_jwt:
            try:
                _, claims = verify_jwt_rs256(
                    token,
                    self._jwks_cache,
                    self.config.app_jwks_uri,
                    now=current,
                )
                issuer = claims.get("iss")
                if not isinstance(issuer, str) or issuer.rstrip("/") != self.config.issuer.rstrip("/"):
                    return None
                if not audience_contains(claims.get("aud"), self.config.client_id):
                    return None
                expiration = claims.get("exp")
                if not is_number(expiration):
                    return None
                if not (current - self.config.clock_skew_seconds < expiration):
                    return None
                if "nbf" in claims:
                    not_before = claims.get("nbf")
                    if not is_number(not_before):
                        return None
                    if not_before > current + self.config.clock_skew_seconds:
                        return None
                sid = claims.get("sid")
                if isinstance(sid, str) and sid and self.revocation_store.is_revoked_sid(
                    sid, now=current
                ):
                    return None
                subject = claims.get("sub")
                if isinstance(subject, str) and subject and self.revocation_store.is_revoked_subject(
                    subject, now=current
                ):
                    return None
                jti = claims.get("jti")
                if isinstance(jti, str) and jti and self.revocation_store.is_revoked_jti(
                    jti, now=current
                ):
                    return None
                if self.config.introspection_enabled:
                    result = self._introspect_token(token)
                    if not isinstance(result, dict) or result.get("active") is not True:
                        return None
                return claims
            except Exception:
                return None
        else:
            if not self.config.introspection_enabled:
                return None
            result = self._introspect_token(token)
            if isinstance(result, dict) and result.get("active") is True:
                return result
            return None

    # ------------------------------------------------------------------
    # Unified logout notification token processing
    # ------------------------------------------------------------------
    def process_logout_token(
        self,
        token: str,
        jwks_uri_override: Optional[str] = None,
        now: Optional[float] = None,
    ) -> LogoutOutcome:
        """Verify a logout+jwt token and apply session termination semantics."""
        current = self._now(now)
        if not isinstance(token, str) or token.strip() == "":
            raise InvalidToken("missing token")

        if self.config.logout_jwks_uri_explicit:
            jwks_uri = self.config.logout_jwks_uri
        elif isinstance(jwks_uri_override, str) and jwks_uri_override.strip() != "":
            jwks_uri = _validate_jwks_uri_override(jwks_uri_override)
        else:
            jwks_uri = self.config.logout_jwks_uri

        _, claims = verify_jwt_rs256(
            token,
            self._jwks_cache,
            jwks_uri,
            require_typ="logout+jwt",
            now=current,
        )

        issuer = claims.get("iss")
        if not isinstance(issuer, str) or issuer.rstrip("/") != self.config.issuer.rstrip("/"):
            raise InvalidToken("invalid iss")
        if not audience_contains(claims.get("aud"), self.config.client_id):
            raise InvalidToken("invalid aud")
        if "iat" not in claims or not is_number(claims.get("iat")):
            raise InvalidToken("missing iat")
        issued_at = claims["iat"]
        if issued_at > current + self.config.clock_skew_seconds:
            raise InvalidToken("invalid iat")
        if "exp" in claims:
            expiration = claims.get("exp")
            if not is_number(expiration):
                raise InvalidToken("invalid exp")
            if not (current - self.config.clock_skew_seconds < expiration):
                raise InvalidToken("token expired")
        jti = claims.get("jti")
        if not isinstance(jti, str) or jti.strip() == "":
            raise InvalidToken("missing jti")
        if "nonce" in claims:
            raise InvalidToken("nonce not allowed")
        events = claims.get("events")
        if (
            not isinstance(events, dict)
            or "http://schemas.openid.net/event/backchannel-logout" not in events
            or not isinstance(
                events.get("http://schemas.openid.net/event/backchannel-logout"), dict
            )
        ):
            raise InvalidToken("invalid events")

        if "sub" in claims and not isinstance(claims.get("sub"), str):
            raise InvalidToken("invalid sub")
        if "sid" in claims and not isinstance(claims.get("sid"), str):
            raise InvalidToken("invalid sid")
        sub_raw = claims.get("sub")
        sid_raw = claims.get("sid")
        sub_valid = isinstance(sub_raw, str) and sub_raw.strip() != ""
        sid_valid = isinstance(sid_raw, str) and sid_raw.strip() != ""
        if not (sub_valid or sid_valid):
            raise InvalidToken("missing sub or sid")
        sub_value = sub_raw if sub_valid else None
        sid_value = sid_raw if sid_valid else None

        if claims.get("brainid_test") is True or sub_value == "brainid:slo-verification":
            proof = compute_test_proof(jti, self.config.client_secret)
            return LogoutOutcome(
                kind=LogoutKind.TEST_CHALLENGE,
                proof=proof,
                deleted_sessions=0,
                duplicate=False,
                test=True,
                jti=jti,
                sid=sid_value,
                sub=sub_value,
                claims=claims,
            )

        ttl = self.config.revocation_ttl_seconds
        newly_seen = self.revocation_store.mark_jti_seen(jti, ttl, now=current)
        if not newly_seen:
            return LogoutOutcome(
                kind=LogoutKind.DUPLICATE,
                deleted_sessions=0,
                duplicate=True,
                test=False,
                jti=jti,
                sid=sid_value,
                sub=sub_value,
                claims=claims,
            )

        if sid_valid:
            deleted = self.session_store.delete_sessions_by_sid(sid_raw, now=current)
            self.revocation_store.mark_revoked_sid(sid_raw, ttl, now=current)
            # A sid that matches no local session means the protocol did not bind local
            # sessions to the central sid (CAS/JWT/Form): fall back to the subject.
            if deleted == 0 and sub_valid:
                deleted += self.session_store.delete_sessions_by_subject(
                    sub_raw, now=current
                )
                self.revocation_store.mark_revoked_subject(sub_raw, ttl, now=current)
        else:
            deleted = self.session_store.delete_sessions_by_subject(sub_raw, now=current)
            self.revocation_store.mark_revoked_subject(sub_raw, ttl, now=current)
        return LogoutOutcome(
            kind=LogoutKind.OK,
            deleted_sessions=deleted,
            duplicate=False,
            test=False,
            jti=jti,
            sid=sid_value,
            sub=sub_value,
            claims=claims,
        )

    # ------------------------------------------------------------------
    # HTTP endpoint helpers
    # ------------------------------------------------------------------
    def _extract_logout_request(self, request: Any) -> tuple:
        if isinstance(request, HttpRequest):
            headers = request.headers
            content_type = request.content_type or get_header(headers, "Content-Type", "") or ""
            return (
                request.method or "POST",
                content_type,
                request.query,
                request.body,
                headers,
            )
        if isinstance(request, Mapping):
            headers = request.get("headers") or {}
            content_type = request.get("content_type") or get_header(headers, "Content-Type", "") or ""
            return (
                request.get("method") or "POST",
                content_type,
                request.get("query"),
                request.get("body", b""),
                headers,
            )
        headers = getattr(request, "headers", None) or {}
        content_type = (
            getattr(request, "content_type", None) or get_header(headers, "Content-Type", "") or ""
        )
        return (
            getattr(request, "method", None) or "POST",
            content_type,
            getattr(request, "query", None),
            getattr(request, "body", b""),
            headers,
        )

    def handle_logout_notification(
        self,
        request: Any = None,
        *,
        method: Optional[str] = None,
        content_type: Optional[str] = None,
        query: Any = None,
        body: Any = None,
        headers: Optional[Mapping[str, str]] = None,
        now: Optional[float] = None,
    ) -> HttpResponse:
        """Handle the OIDC back-channel logout HTTP endpoint."""
        if request is not None:
            req_method, req_ct, req_query, req_body, req_headers = self._extract_logout_request(
                request
            )
            if content_type:
                req_ct = content_type
        else:
            req_method = method if method is not None else "POST"
            req_headers = headers or {}
            req_ct = content_type if content_type is not None else ""
            if not req_ct:
                req_ct = get_header(req_headers, "Content-Type", "") or ""
            req_query = query
            req_body = body if body is not None else b""

        if str(req_method).upper() != "POST":
            return json_response(
                405,
                {"error": "method_not_allowed"},
                extra_headers={"Allow": "POST"},
            )

        if isinstance(req_body, str):
            body_bytes = req_body.encode("utf-8")
        elif isinstance(req_body, (bytes, bytearray)):
            body_bytes = bytes(req_body)
        elif req_body is None:
            body_bytes = b""
        else:
            body_bytes = str(req_body).encode("utf-8")

        if len(body_bytes) > _BODY_SIZE_LIMIT:
            return json_response(
                400,
                {"error": "invalid_request", "error_description": "body too large"},
            )

        try:
            token = self._extract_logout_token(req_ct, req_query, body_bytes)
        except InvalidRequest as exc:
            return json_response(
                400,
                {"error": "invalid_request", "error_description": str(exc)},
            )

        try:
            outcome = self.process_logout_token(token, now=now)
        except InvalidToken as exc:
            return json_response(
                400,
                {"error": "invalid_request", "error_description": str(exc)},
            )
        except (ServerError, StorageError) as exc:
            return json_response(
                500,
                {"error": "server_error", "error_description": str(exc)},
            )
        except Exception:
            return json_response(
                500,
                {"error": "server_error", "error_description": "logout processing failed"},
            )

        if outcome.kind == LogoutKind.TEST_CHALLENGE:
            return json_response(200, {"proof": outcome.proof, "test": True})
        if outcome.kind == LogoutKind.DUPLICATE:
            return json_response(200, {"ok": True, "duplicate": True})
        return json_response(200, {"ok": True})

    def _extract_logout_token(self, content_type: Optional[str], query: Any, body: bytes) -> str:
        base_type = (content_type or "").split(";", 1)[0].strip().lower()

        if base_type == "application/jwt":
            try:
                token = body.decode("utf-8").strip()
            except UnicodeDecodeError:
                raise InvalidRequest("invalid body encoding") from None
            if not token:
                raise InvalidRequest("missing logout_token")
            return token

        if base_type == "application/json":
            try:
                parsed = json.loads(body.decode("utf-8"))
            except (UnicodeDecodeError, json.JSONDecodeError, ValueError):
                raise InvalidRequest("invalid JSON body") from None
            if not isinstance(parsed, dict):
                raise InvalidRequest("invalid JSON body")
            token = parsed.get("logout_token")
            if not isinstance(token, str) or token.strip() == "":
                raise InvalidRequest("missing logout_token")
            return token.strip()

        if base_type == "application/x-www-form-urlencoded":
            token = self._token_from_form(body)
            if token:
                return token
            query_token = query_param(query, "logout_token")
            if isinstance(query_token, str) and query_token.strip() != "":
                return query_token.strip()
            raise InvalidRequest("missing logout_token")

        token = self._token_from_form(body)
        if token:
            return token
        query_token = query_param(query, "logout_token")
        if isinstance(query_token, str) and query_token.strip() != "":
            return query_token.strip()
        raise InvalidRequest("missing logout_token")

    @staticmethod
    def _token_from_form(body: bytes) -> Optional[str]:
        if not body:
            return None
        try:
            text = body.decode("utf-8")
        except UnicodeDecodeError:
            return None
        parsed = urllib.parse.parse_qs(text, keep_blank_values=True)
        values = parsed.get("logout_token")
        if not values:
            return None
        token = values[0]
        if isinstance(token, str) and token.strip() != "":
            return token.strip()
        return None

    def logout_redirect_url(self, id_token: Optional[str] = None) -> str:
        """Build the BrainID RP-initiated logout URL (OIDC only; plain for other protocols)."""
        is_oidc = self.config.protocol == ProtocolType.OIDC
        if is_oidc and isinstance(id_token, str) and id_token.strip() != "":
            params = urllib.parse.urlencode(
                [
                    ("id_token_hint", id_token),
                    ("client_id", self.config.client_id),
                    ("post_logout_redirect_uri", self.config.post_logout_redirect_uri),
                    ("state", secrets.token_urlsafe(24)),
                ]
            )
            return f"{self.config.end_session_endpoint}?{params}"
        return self.config.end_session_endpoint

    def _clear_session_cookie_header(self) -> str:
        header = (
            f"{self.config.session_cookie_name}=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax"
        )
        if self.config.cookie_secure:
            header += "; Secure"
        return header

    def build_session_cookie_header(self, session_id: str) -> str:
        header = (
            f"{self.config.session_cookie_name}={session_id}; Path=/; "
            f"Max-Age={self.config.session_ttl_seconds}; HttpOnly; SameSite=Lax"
        )
        if self.config.cookie_secure:
            header += "; Secure"
        return header

    def build_state_cookie_header(self, state: str) -> str:
        header = (
            f"{self.config.login_state_cookie_name}={state}; Path=/; "
            f"Max-Age={self.config.pending_login_ttl_seconds}; HttpOnly; SameSite=Lax"
        )
        if self.config.cookie_secure:
            header += "; Secure"
        return header

    def _clear_state_cookie_header(self) -> str:
        header = (
            f"{self.config.login_state_cookie_name}=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax"
        )
        if self.config.cookie_secure:
            header += "; Secure"
        return header

    def handle_local_logout(
        self,
        session_id: Optional[str] = None,
        headers: Any = None,
        cookie_header: Optional[str] = None,
        now: Optional[float] = None,
    ) -> HttpResponse:
        """Delete the local session, revoke its sid/sub and redirect to BrainID logout."""
        if isinstance(session_id, HttpRequest):
            if headers is None:
                headers = session_id.headers
            session_id = None
        elif isinstance(session_id, Mapping):
            if headers is None:
                headers = session_id
            session_id = None
        if isinstance(headers, HttpRequest):
            headers = headers.headers
        if isinstance(headers, str) and cookie_header is None:
            cookie_header = headers
            headers = None
        if isinstance(session_id, str) and "=" in session_id and cookie_header is None and headers is None:
            parsed_cookie = parse_cookie_header(session_id)
            session_id = parsed_cookie.get(self.config.session_cookie_name)
        if session_id is not None and not isinstance(session_id, str):
            session_id = None
        if session_id is None:
            if cookie_header is None and headers is not None:
                cookie_header = get_header(headers, "Cookie")
            if cookie_header:
                cookies = parse_cookie_header(cookie_header)
                value = cookies.get(self.config.session_cookie_name)
                if value:
                    session_id = value

        current = self._now(now)
        id_token: Optional[str] = None
        if session_id:
            session = self.session_store.get(session_id, now=current)
            if session is not None:
                id_token = session.id_token
                self.session_store.delete(session_id, now=current)
                if session.sid:
                    self.revocation_store.mark_revoked_sid(
                        session.sid, self.config.revocation_ttl_seconds, now=current
                    )
                if session.subject:
                    self.revocation_store.mark_revoked_subject(
                        session.subject, self.config.revocation_ttl_seconds, now=current
                    )

        location = self.logout_redirect_url(id_token)
        return HttpResponse(
            status=302,
            headers={
                "Location": location,
                "Cache-Control": "no-store",
                "Set-Cookie": self._clear_session_cookie_header(),
            },
            body=b"",
        )

    def resolve_authenticated_session(
        self,
        headers: Any = None,
        *,
        cookie_header: Optional[str] = None,
        authorization: Optional[str] = None,
        now: Optional[float] = None,
    ) -> AuthResult:
        """Resolve a local session cookie first, then a Bearer token."""
        if isinstance(headers, HttpRequest):
            headers = headers.headers
        current = self._now(now)

        cookie_value = cookie_header
        if cookie_value is None and headers is not None:
            cookie_value = get_header(headers, "Cookie")
        if cookie_value:
            cookies = parse_cookie_header(cookie_value)
            session_id = cookies.get(self.config.session_cookie_name)
            if session_id:
                session = self.authenticate_session(session_id, now=current)
                if session is not None:
                    return AuthResult(
                        authenticated=True,
                        subject=session.subject,
                        sid=session.sid,
                        session_id=session.session_id,
                        session=session,
                        claims=session.claims,
                        token_type="session",
                    )

        auth_header = authorization
        if auth_header is None and headers is not None:
            auth_header = get_header(headers, "Authorization")
        if auth_header and isinstance(auth_header, str):
            parts = auth_header.strip().split(None, 1)
            if len(parts) == 2 and parts[0].lower() == "bearer":
                token = parts[1].strip()
                if token:
                    claims = self.verify_bearer_token(token, now=current)
                    if isinstance(claims, dict):
                        subject = claims.get("sub")
                        sid = claims.get("sid")
                        return AuthResult(
                            authenticated=True,
                            subject=subject if isinstance(subject, str) else None,
                            sid=sid if isinstance(sid, str) else None,
                            session_id=None,
                            session=None,
                            claims=claims,
                            token_type="bearer",
                        )
        return AuthResult()

    authenticate_request = resolve_authenticated_session

    def handle_session_check(
        self,
        headers: Any = None,
        method: str = "GET",
        now: Optional[float] = None,
    ) -> HttpResponse:
        """L2 session check endpoint."""
        if isinstance(headers, HttpRequest):
            method = headers.method or method
            headers = headers.headers
        elif (
            isinstance(headers, Mapping)
            and isinstance(headers.get("headers"), (Mapping, list, tuple))
            and ("method" in headers or "query" in headers or "body" in headers)
        ):
            method = headers.get("method") or method
            headers = headers.get("headers") or {}
        if str(method).upper() not in ("GET", "POST"):
            return json_response(
                405,
                {"error": "method_not_allowed"},
                extra_headers={"Allow": "GET, POST"},
            )
        result = self.resolve_authenticated_session(headers, now=now)
        if not result.authenticated:
            return json_response(401, {"authenticated": False})
        return json_response(200, result.to_session_check_dict())

    # ------------------------------------------------------------------
    # RabbitMQ logout message handling (broker independent)
    # ------------------------------------------------------------------
    def handle_logout_message(self, payload: Any, now: Optional[float] = None) -> LogoutMessageResult:
        """Process a decoded RabbitMQ logout notification payload."""
        if isinstance(payload, (bytes, bytearray)):
            try:
                text = bytes(payload).decode("utf-8")
            except UnicodeDecodeError:
                raise InvalidMessage("invalid message encoding") from None
            try:
                data = json.loads(text)
            except (json.JSONDecodeError, ValueError):
                raise InvalidMessage("invalid JSON message") from None
        elif isinstance(payload, str):
            try:
                data = json.loads(payload)
            except (json.JSONDecodeError, ValueError):
                raise InvalidMessage("invalid JSON message") from None
        elif isinstance(payload, Mapping):
            data = dict(payload)
        else:
            raise InvalidMessage("invalid message payload")

        if not isinstance(data, dict):
            raise InvalidMessage("message must be a JSON object")
        token = data.get("token")
        if not isinstance(token, str) or token.strip() == "":
            raise InvalidMessage("missing token")

        client_id = data.get("clientId")
        if not isinstance(client_id, str) or client_id != self.config.client_id:
            return LogoutMessageResult(handled=False, ignored_reason="client_id_mismatch")
        if self.config.app_id and "appId" in data and data.get("appId") != self.config.app_id:
            return LogoutMessageResult(handled=False, ignored_reason="app_id_mismatch")

        jwks_uri = data.get("jwksUri")
        override = None
        if isinstance(jwks_uri, str) and jwks_uri.strip() != "":
            if self.config.logout_jwks_uri_explicit:
                # Explicit configuration always wins; the message value is ignored.
                override = jwks_uri
            else:
                try:
                    override = _validate_jwks_uri_override(jwks_uri)
                except InvalidRequest as exc:
                    raise InvalidMessage(str(exc)) from None
        try:
            outcome = self.process_logout_token(
                token.strip(), jwks_uri_override=override, now=now
            )
        except InvalidRequest as exc:
            raise InvalidMessage(str(exc)) from None
        return LogoutMessageResult(
            handled=True,
            outcome=outcome,
            deleted_sessions=outcome.deleted_sessions,
            duplicate=outcome.duplicate,
            test=outcome.test,
            proof=outcome.proof,
        )

    def start_rabbitmq_consumer(self, **kwargs: Any) -> Any:
        """Start the optional RabbitMQ logout notification consumer."""
        from ..rabbitmq import start_rabbitmq_consumer

        return start_rabbitmq_consumer(self, **kwargs)


def _is_loopback_host(host: str) -> bool:
    normalized = host.strip().strip("[]").lower()
    return (
        normalized == "localhost"
        or normalized == "127.0.0.1"
        or normalized == "::1"
        or normalized.endswith(".localhost")
    )


def _validate_jwks_uri_override(raw: str) -> str:
    """Validate a message-supplied jwks_uri override (absolute http(s) URL with host;
    plain HTTP only for loopback development hosts)."""
    candidate = raw.strip()
    parts = urllib.parse.urlsplit(candidate)
    scheme = (parts.scheme or "").lower()
    host = (parts.hostname or "").lower()
    if (
        not parts.netloc
        or not host
        or parts.username is not None
        or parts.password is not None
        or scheme not in ("http", "https")
    ):
        raise InvalidRequest("invalid jwks_uri")
    if scheme == "http" and not _is_loopback_host(host):
        raise InvalidRequest("invalid jwks_uri")
    return candidate.rstrip("/")
