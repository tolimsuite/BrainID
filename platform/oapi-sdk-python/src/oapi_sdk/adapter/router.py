"""Framework-neutral router for login/callback/logout/session-check endpoints."""

from __future__ import annotations

from typing import Any, Optional

from ..auth import BrainIDAuth
from ..core.http import (
    get_header,
    json_response,
    parse_callback_params,
    parse_cookie_header,
    parse_query_dict,
)
from ..errors import (
    InvalidMessage,
    InvalidRequest,
    InvalidToken,
    ServerError,
    StorageError,
    TokenExchangeError,
)
from ..models import HttpRequest, HttpResponse


def _method_not_allowed(allow: str) -> HttpResponse:
    return json_response(
        405,
        {"error": "method_not_allowed"},
        extra_headers={"Allow": allow},
    )


class BrainIDRouter:
    """Framework-neutral router for the SDK login/logout/session-check endpoints."""

    def __init__(self, auth: BrainIDAuth) -> None:
        self.auth = auth
        self.config = auth.config

    def matches_path(self, path: str) -> bool:
        return path in (
            self.config.login_path,
            self.config.callback_path,
            self.config.logout_notification_path,
            self.config.logout_path,
            self.config.session_check_path,
        )

    def _login(self, method: str, query: Any) -> HttpResponse:
        if method != "GET":
            return _method_not_allowed("GET")
        params = parse_query_dict(query)
        result = self.auth.start_login(redirect_after=params.get("redirect_after"))
        return HttpResponse(
            status=302,
            headers={
                "Location": result["url"],
                "Set-Cookie": self.auth.build_state_cookie_header(result["state"]),
                "Cache-Control": "no-store",
            },
            body=b"",
        )

    def _callback(
        self, method: str, query: Any, body: bytes, content_type: str, headers: Any = None
    ) -> HttpResponse:
        if method not in ("GET", "POST"):
            return _method_not_allowed("GET, POST")
        try:
            params = parse_callback_params(
                query, body if method == "POST" else b"", content_type
            )
        except UnicodeDecodeError:
            return json_response(
                400,
                {"error": "invalid_request", "error_description": "invalid form body"},
            )
        login_state_cookie = parse_cookie_header(get_header(headers, "Cookie")).get(
            self.config.login_state_cookie_name
        )
        try:
            result = self.auth.handle_callback(
                params, login_state_cookie=login_state_cookie
            )
        except (InvalidRequest, InvalidToken, TokenExchangeError, InvalidMessage) as exc:
            return json_response(
                400,
                {"error": "invalid_request", "error_description": str(exc)},
            )
        except (ServerError, StorageError) as exc:
            return json_response(
                500,
                {"error": "server_error", "error_description": str(exc)},
            )
        session = result["session"]
        redirect_after = result["redirect_after"] or "/"
        return HttpResponse(
            status=302,
            headers={
                "Location": redirect_after,
                "Cache-Control": "no-store",
                "Set-Cookie": self.auth.build_session_cookie_header(session.session_id),
            },
            cookies=[self.auth._clear_state_cookie_header()],
            body=b"",
        )

    def route(self, request: HttpRequest) -> Optional[HttpResponse]:
        method = (request.method or "GET").upper()
        raw_path = request.path or "/"
        path, sep, inline_query = raw_path.partition("?")
        if not path:
            path = "/"
        query = request.query if request.query is not None else (inline_query if sep else None)
        headers = request.headers or {}
        content_type = request.content_type or get_header(headers, "Content-Type", "") or ""
        body = request.body
        if isinstance(body, str):
            body = body.encode("utf-8")
        elif body is None:
            body = b""
        elif isinstance(body, bytearray):
            body = bytes(body)

        if path == self.config.login_path:
            return self._login(method, query)
        if path == self.config.callback_path:
            return self._callback(method, query, body, content_type, headers)
        if path == self.config.logout_notification_path:
            notification_request = HttpRequest(
                method=method,
                path=path,
                query=query,
                headers=headers,
                body=body,
                content_type=content_type,
            )
            return self.auth.handle_logout_notification(notification_request)
        if path == self.config.logout_path:
            if method not in ("GET", "POST"):
                return _method_not_allowed("GET, POST")
            return self.auth.handle_local_logout(headers=headers)
        if path == self.config.session_check_path:
            return self.auth.handle_session_check(headers=headers, method=method)
        return None


def route_request(auth: BrainIDAuth, request: HttpRequest) -> Optional[HttpResponse]:
    return BrainIDRouter(auth).route(request)
