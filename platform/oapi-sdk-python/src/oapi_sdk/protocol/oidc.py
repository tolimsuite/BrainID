"""OIDC authorization-code + PKCE protocol implementation."""

from __future__ import annotations

import json
import urllib.error
import urllib.parse
import urllib.request
from typing import Any, Dict, Optional

from ..core.crypto import (
    base64_standard_encode,
    generate_code_verifier,
    generate_nonce,
    generate_state,
    pkce_challenge,
)
from ..core.http import parse_query_dict, sanitize_redirect_after
from ..core.jwks import verify_jwt_rs256
from ..core.jwt import audience_contains, is_number
from ..errors import (
    InvalidRequest,
    InvalidToken,
    TokenExchangeError,
)
from .base import LoginProtocol, ProtocolContext, verify_pending_state_cookie


def _parse_token_error_body(body: bytes) -> Dict[str, str]:
    if not body:
        return {}
    try:
        parsed = json.loads(body.decode("utf-8"))
    except Exception:
        return {}
    if not isinstance(parsed, dict):
        return {}
    result: Dict[str, str] = {}
    for key in ("error", "error_description"):
        value = parsed.get(key)
        if isinstance(value, str) and value:
            result[key] = value[:300]
    return result


def verify_oidc_id_token(
    context: ProtocolContext,
    id_token: str,
    expected_nonce: Optional[str],
    now: Optional[float] = None,
) -> Dict[str, Any]:
    config = context.config
    current = context.resolve_now(now)
    _, claims = verify_jwt_rs256(
        id_token,
        context.jwks_cache,
        config.app_jwks_uri,
        now=current,
    )
    issuer = claims.get("iss")
    if not isinstance(issuer, str) or issuer.rstrip("/") != config.issuer.rstrip("/"):
        raise InvalidToken("invalid iss")
    if not audience_contains(claims.get("aud"), config.client_id):
        raise InvalidToken("invalid aud")
    subject = claims.get("sub")
    if not isinstance(subject, str) or subject.strip() == "":
        raise InvalidToken("missing sub")
    expiration = claims.get("exp")
    if not is_number(expiration):
        raise InvalidToken("missing exp")
    if not (current - config.clock_skew_seconds < expiration):
        raise InvalidToken("token expired")
    if "iat" in claims:
        issued_at = claims.get("iat")
        if not is_number(issued_at):
            raise InvalidToken("invalid iat")
        if issued_at > current + config.clock_skew_seconds:
            raise InvalidToken("invalid iat")
    nonce = claims.get("nonce")
    if (
        "nonce" not in claims
        or not isinstance(nonce, str)
        or expected_nonce is None
        or nonce != expected_nonce
    ):
        raise InvalidToken("invalid nonce")
    return claims


class OidcProtocol(LoginProtocol):
    name = "oidc"

    def start_login(
        self, redirect_after: Optional[str] = None, now: Optional[float] = None
    ) -> Dict[str, str]:
        config = self.config
        current = self.context.resolve_now(now)
        safe_redirect = sanitize_redirect_after(redirect_after)
        state = generate_state()
        nonce = generate_nonce()
        code_verifier = generate_code_verifier()
        code_challenge = pkce_challenge(code_verifier)

        self._save_pending(
            state=state,
            nonce=nonce,
            code_verifier=code_verifier,
            redirect_after=safe_redirect,
            current=current,
        )

        params = [
            ("response_type", "code"),
            ("client_id", config.client_id),
            ("redirect_uri", config.redirect_uri),
            ("scope", " ".join(config.scopes)),
            ("state", state),
            ("nonce", nonce),
            ("code_challenge", code_challenge),
            ("code_challenge_method", "S256"),
        ]
        url = f"{config.authorization_endpoint}?{urllib.parse.urlencode(params)}"
        return {"url": url, "state": state}

    def handle_callback(
        self,
        params: Dict[str, Any],
        now: Optional[float] = None,
        *,
        login_state_cookie: Optional[str] = None,
    ) -> Dict[str, Any]:
        params_map = parse_query_dict(params)
        error = params_map.get("error")
        if isinstance(error, str) and error.strip() != "":
            description = params_map.get("error_description", "")
            message = f"authorization error: {error.strip()}"
            if description:
                message = f"{message}: {description}"
            raise InvalidRequest(message)

        code = params_map.get("code")
        state = params_map.get("state")
        if not isinstance(code, str) or code.strip() == "":
            raise InvalidRequest("missing code or state")
        if not isinstance(state, str) or state.strip() == "":
            raise InvalidRequest("missing code or state")

        current = self.context.resolve_now(now)
        pending = self.context.pending_login_store.consume(state, now=current)
        if pending is None:
            raise InvalidRequest("invalid or expired state")
        verify_pending_state_cookie(pending, login_state_cookie)

        token_data = self._exchange_code(code, pending.code_verifier)

        id_token = token_data.get("id_token")
        if not isinstance(id_token, str) or id_token.strip() == "":
            raise TokenExchangeError(
                "token response missing id_token",
                error="invalid_response",
                error_description="missing id_token",
            )
        if "access_token" in token_data and token_data.get("access_token") is not None:
            access_token = token_data.get("access_token")
            if not isinstance(access_token, str):
                raise TokenExchangeError(
                    "token response has invalid access_token",
                    error="invalid_response",
                    error_description="invalid access_token",
                )
        else:
            access_token = ""
        refresh_raw = token_data.get("refresh_token")
        refresh_token = (
            refresh_raw if isinstance(refresh_raw, str) and refresh_raw != "" else None
        )

        claims = verify_oidc_id_token(
            self.context, id_token, expected_nonce=pending.nonce, now=current
        )
        subject = claims["sub"]
        sid_raw = claims.get("sid")
        sid = sid_raw if isinstance(sid_raw, str) and sid_raw.strip() != "" else None
        return self.create_session(
            subject=subject,
            sid=sid,
            id_token=id_token,
            access_token=access_token,
            refresh_token=refresh_token,
            claims=claims,
            now=current,
            redirect_after=pending.redirect_after or "/",
        )

    def _exchange_code(self, code: str, code_verifier: str) -> Dict[str, Any]:
        config = self.config
        basic = base64_standard_encode(
            f"{config.client_id}:{config.client_secret}".encode("utf-8")
        )
        form = urllib.parse.urlencode(
            [
                ("grant_type", "authorization_code"),
                ("code", code),
                ("redirect_uri", config.redirect_uri),
                ("code_verifier", code_verifier),
            ]
        ).encode("utf-8")
        request = urllib.request.Request(
            config.token_endpoint,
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
                request, timeout=config.http_timeout_seconds
            ) as response:
                status = getattr(response, "status", None)
                if status is None:
                    status = response.getcode()
                raw = response.read()
        except urllib.error.HTTPError as exc:
            error_body = b""
            try:
                error_body = exc.read()
            except Exception:
                pass
            fields = _parse_token_error_body(error_body)
            error = fields.get("error") or "http_error"
            description = (
                fields.get("error_description")
                or f"token endpoint returned HTTP {exc.code}"
            )
            raise TokenExchangeError(
                status_code=exc.code, error=error, error_description=description
            ) from None
        except (urllib.error.URLError, TimeoutError, OSError, ValueError):
            raise TokenExchangeError(
                status_code=None,
                error="network_error",
                error_description="token endpoint request failed",
            ) from None

        if status is not None and not (200 <= int(status) < 300):
            raise TokenExchangeError(
                status_code=int(status),
                error="http_error",
                error_description=f"token endpoint returned HTTP {status}",
            )
        try:
            parsed = json.loads(raw.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError, ValueError):
            raise TokenExchangeError(
                status_code=int(status) if status is not None else None,
                error="invalid_response",
                error_description="token endpoint returned invalid JSON",
            ) from None
        if not isinstance(parsed, dict):
            raise TokenExchangeError(
                status_code=int(status) if status is not None else None,
                error="invalid_response",
                error_description="token endpoint returned invalid response",
            )
        return parsed
