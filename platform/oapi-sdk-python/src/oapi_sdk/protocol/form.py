"""Form (POST credential) protocol implementation."""

from __future__ import annotations

from typing import Any, Dict, Optional

from ..core.crypto import generate_state
from ..core.http import parse_query_dict
from ..errors import InvalidRequest
from .base import LoginProtocol, pending_cookie_hash


class FormProtocol(LoginProtocol):
    name = "form"

    def start_login(
        self, redirect_after: Optional[str] = None, now: Optional[float] = None
    ) -> Dict[str, str]:
        state = generate_state()
        current = self.context.resolve_now(now)
        self._save_pending(state=state, redirect_after="/", current=current)
        return {"url": self.config.unified_login_endpoint, "state": state}

    def handle_callback(
        self,
        params: Dict[str, Any],
        now: Optional[float] = None,
        *,
        login_state_cookie: Optional[str] = None,
    ) -> Dict[str, Any]:
        params_map = parse_query_dict(params)
        current = self.context.resolve_now(now)
        cookie_hash = pending_cookie_hash(login_state_cookie)
        if cookie_hash is None:
            raise InvalidRequest("missing login state cookie")
        pending = self.context.pending_login_store.consume_by_state_cookie_hash(
            cookie_hash, now=current
        )
        if pending is None:
            raise InvalidRequest("missing or expired login state")
        config = self.config
        username_field = config.form_username_field
        password_field = config.form_password_field
        username_raw = params_map.get(username_field)
        if (
            not isinstance(username_raw, str)
            or username_raw.strip() == ""
            or username_field == password_field
        ):
            raise InvalidRequest("missing username")
        username = username_raw

        subject_field = config.form_subject_field
        subject_value = username
        if subject_field and subject_field != password_field:
            candidate = params_map.get(subject_field)
            if isinstance(candidate, str) and candidate.strip() != "":
                subject_value = candidate

        claims: Dict[str, Any] = {
            key: value for key, value in params_map.items() if key != password_field
        }
        claims["sub"] = subject_value
        claims["username"] = username

        return self.create_session(
            subject=subject_value,
            sid=None,
            id_token="",
            access_token="",
            refresh_token=None,
            claims=claims,
            now=current,
            redirect_after=pending.redirect_after or "/",
        )
