"""JWT protocol implementation (BrainID-issued signed id_token callback)."""

from __future__ import annotations

import hmac
import urllib.parse
from typing import Any, Dict, Optional

from ..core.crypto import generate_nonce, generate_state
from ..core.http import (
    is_safe_redirect_after,
    parse_query_dict,
    sanitize_redirect_after,
)
from ..core.jwt import audience_contains, is_number, verify_rs256_with_public_key
from ..core.rsa import parse_rsa_public_key
from ..errors import ConfigError, InvalidRequest, InvalidToken
from .base import LoginProtocol, pending_cookie_hash


class JwtProtocol(LoginProtocol):
    name = "jwt"

    def __init__(self, context: Any) -> None:
        super().__init__(context)
        try:
            self._public_key = parse_rsa_public_key(self.config.jwt_public_key)
        except Exception:
            raise ConfigError("invalid jwt_public_key") from None

    def start_login(
        self, redirect_after: Optional[str] = None, now: Optional[float] = None
    ) -> Dict[str, str]:
        state = generate_state()
        nonce = generate_nonce()
        current = self.context.resolve_now(now)
        safe_redirect = sanitize_redirect_after(redirect_after)
        self._save_pending(
            state=state,
            nonce=nonce,
            redirect_after=safe_redirect,
            current=current,
        )
        url = self.config.unified_login_endpoint
        params = [("nonce", nonce)]
        if is_safe_redirect_after(redirect_after):
            params.append(("target_url", redirect_after))
        url = f"{url}?{urllib.parse.urlencode(params)}"
        return {"url": url, "state": state}

    def handle_callback(
        self,
        params: Dict[str, Any],
        now: Optional[float] = None,
        *,
        login_state_cookie: Optional[str] = None,
    ) -> Dict[str, Any]:
        params_map = parse_query_dict(params)
        token = params_map.get("id_token")
        if not isinstance(token, str) or token.strip() == "":
            raise InvalidRequest("missing id_token")
        token = token.strip()
        current = self.context.resolve_now(now)
        config = self.config
        _, claims = verify_rs256_with_public_key(token, self._public_key)

        issuer = claims.get("iss")
        if not isinstance(issuer, str) or issuer.rstrip("/") != config.jwt_issuer.rstrip("/"):
            raise InvalidToken("invalid iss")
        if not audience_contains(claims.get("aud"), config.app_code):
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
        jti = claims.get("jti")
        if not isinstance(jti, str) or jti.strip() == "":
            raise InvalidToken("missing jti")

        # A state cookie must match the pending login started by this SDK. Callbacks without
        # a matching pending login (IdP/portal-initiated) require explicit opt-in.
        pending = None
        cookie_hash = pending_cookie_hash(login_state_cookie)
        if cookie_hash is not None:
            pending = self.context.pending_login_store.consume_by_state_cookie_hash(
                cookie_hash, now=current
            )
        if pending is not None:
            nonce = claims.get("nonce")
            if not isinstance(nonce, str) or not hmac.compare_digest(
                nonce.encode("utf-8"), pending.nonce.encode("utf-8")
            ):
                raise InvalidToken("invalid nonce")
            requested = sanitize_redirect_after(params_map.get("target_url"))
            redirect_after = (
                requested
                if requested != "/"
                else (pending.redirect_after or "/")
            )
        elif getattr(config, "jwt_allow_unsolicited", False):
            if "nonce" in claims:
                raise InvalidToken("nonce is not allowed in unsolicited id_token")
            redirect_after = sanitize_redirect_after(params_map.get("target_url"))
        else:
            raise InvalidRequest("missing or expired login state")

        if not self.context.revocation_store.mark_jti_seen(
            jti, config.revocation_ttl_seconds, now=current
        ):
            raise InvalidToken("replayed id_token")

        sid_raw = claims.get("sid")
        sid = sid_raw if isinstance(sid_raw, str) and sid_raw.strip() != "" else None
        return self.create_session(
            subject=subject,
            sid=sid,
            id_token=token,
            access_token="",
            refresh_token=None,
            claims=claims,
            now=current,
            redirect_after=redirect_after,
        )
