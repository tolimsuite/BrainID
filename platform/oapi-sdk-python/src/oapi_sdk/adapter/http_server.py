"""Standard library http.server adapter."""

from __future__ import annotations

import urllib.parse
from http.server import BaseHTTPRequestHandler
from typing import Any, Callable, Dict, Iterable, Optional, Tuple

from ..auth import BrainIDAuth
from ..config import BrainIDConfig
from ..core.http import (
    get_header,
    json_response,
    normalize_path_prefixes,
    path_matches_prefixes,
    sanitize_redirect_after,
)
from ..models import HttpRequest, HttpResponse
from .router import BrainIDRouter
from .wsgi import _coerce_auth, _resolve_unauthorized_mode

_BODY_SIZE_LIMIT = 128 * 1024


class BrainIDHTTPRequestHandler(BaseHTTPRequestHandler):
    """Stdlib http.server handler serving SDK routes (404 for unknown paths)."""

    brainid_auth: Optional[BrainIDAuth] = None
    brainid_router: Optional[BrainIDRouter] = None
    brainid_delegate: Optional[Callable[[HttpRequest], Optional[HttpResponse]]] = None
    protected_prefixes: Tuple[str, ...] = ()
    unauthorized_mode: str = "json"

    def log_message(self, format: str, *args: Any) -> None:  # noqa: A002
        return None

    def _handle(self, method: str) -> None:
        auth = self.brainid_auth
        if auth is None:
            self.send_error(500)
            return
        router = self.brainid_router or BrainIDRouter(auth)
        config = auth.config
        parsed = urllib.parse.urlsplit(self.path)
        path = urllib.parse.unquote(parsed.path or "/")
        if not path:
            path = "/"
        query_string = parsed.query
        headers: Dict[str, str] = {}
        for key, value in self.headers.items():
            headers[key.lower()] = value

        body = b""
        raw_length = self.headers.get("Content-Length")
        try:
            content_length = int(raw_length) if raw_length not in (None, "") else 0
        except (TypeError, ValueError):
            content_length = 0
        if content_length > 0:
            if method == "POST" and path == config.callback_path:
                body = self.rfile.read(content_length)
            elif method == "POST" and path == config.logout_notification_path:
                body = self.rfile.read(min(content_length, _BODY_SIZE_LIMIT + 1))
            elif self.brainid_delegate is not None and not router.matches_path(path):
                body = self.rfile.read(content_length)

        request = HttpRequest(
            method=method,
            path=path,
            query=query_string,
            headers=headers,
            body=body,
            content_type=get_header(headers, "Content-Type", "") or "",
        )
        response = router.route(request)
        if response is None:
            result = auth.resolve_authenticated_session(headers)
            if path_matches_prefixes(path, self.protected_prefixes) and not result.authenticated:
                if self.unauthorized_mode == "redirect":
                    full = path + ("?" + query_string if query_string else "")
                    target = sanitize_redirect_after(full)
                    location = (
                        f"{config.login_path}?{urllib.parse.urlencode({'redirect_after': target})}"
                    )
                    response = HttpResponse(
                        status=302,
                        headers={"Location": location, "Cache-Control": "no-store"},
                        body=b"",
                    )
                else:
                    response = json_response(401, {"error": "unauthorized"})
            elif self.brainid_delegate is not None:
                response = self.brainid_delegate(request)
            if response is None:
                response = json_response(404, {"error": "not_found"})
        self._send(response, method)

    def _send(self, response: HttpResponse, method: str) -> None:
        self.send_response(response.status)
        has_length = False
        for key, value in response.headers.items():
            if key.lower() == "content-length":
                has_length = True
            self.send_header(key, str(value))
        for cookie in response.cookies:
            self.send_header("Set-Cookie", str(cookie))
        if not has_length:
            self.send_header("Content-Length", str(len(response.body)))
        self.end_headers()
        if method != "HEAD" and response.body:
            self.wfile.write(response.body)

    def do_GET(self) -> None:  # noqa: N802
        self._handle("GET")

    def do_POST(self) -> None:  # noqa: N802
        self._handle("POST")

    def do_PUT(self) -> None:  # noqa: N802
        self._handle("PUT")

    def do_DELETE(self) -> None:  # noqa: N802
        self._handle("DELETE")

    def do_PATCH(self) -> None:  # noqa: N802
        self._handle("PATCH")

    def do_HEAD(self) -> None:  # noqa: N802
        self._handle("HEAD")

    def do_OPTIONS(self) -> None:  # noqa: N802
        self._handle("OPTIONS")


def make_http_handler(
    auth: Any,
    *,
    delegate: Optional[Callable[[HttpRequest], Optional[HttpResponse]]] = None,
    protected_prefixes: Optional[Iterable[str]] = None,
    unauthorized_mode: str = "json",
    redirect_to_login: Optional[bool] = None,
    config: Optional[BrainIDConfig] = None,
) -> type:
    resolved_auth = _coerce_auth(auth, config)
    mode = _resolve_unauthorized_mode(unauthorized_mode, redirect_to_login)
    return type(
        "ConfiguredHTTPRequestHandler",
        (BrainIDHTTPRequestHandler,),
        {
            "brainid_auth": resolved_auth,
            "brainid_router": BrainIDRouter(resolved_auth),
            "brainid_delegate": staticmethod(delegate) if delegate is not None else None,
            "protected_prefixes": normalize_path_prefixes(protected_prefixes),
            "unauthorized_mode": mode,
        },
    )
