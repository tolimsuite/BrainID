"""WSGI middleware adapter."""

from __future__ import annotations

import urllib.parse
from http import HTTPStatus
from typing import Any, Callable, Dict, Iterable, List, Optional, Tuple

from ..auth import BrainIDAuth
from ..config import BrainIDConfig
from ..core.http import (
    get_header,
    json_response,
    normalize_path_prefixes,
    path_matches_prefixes,
    sanitize_redirect_after,
)
from ..errors import ConfigError
from ..models import HttpRequest, HttpResponse
from .router import BrainIDRouter

_BODY_SIZE_LIMIT = 128 * 1024


def _coerce_auth(auth: Any, config: Optional[BrainIDConfig]) -> BrainIDAuth:
    if isinstance(auth, BrainIDAuth):
        return auth
    if isinstance(auth, BrainIDConfig):
        return BrainIDAuth(auth)
    if auth is None and isinstance(config, BrainIDConfig):
        return BrainIDAuth(config)
    raise ConfigError("auth must be a BrainIDAuth instance (or pass BrainIDConfig)")


def _resolve_unauthorized_mode(
    unauthorized_mode: str, redirect_to_login: Optional[bool]
) -> str:
    if redirect_to_login is True:
        return "redirect"
    if unauthorized_mode not in ("json", "redirect"):
        raise ValueError("unauthorized_mode must be 'json' or 'redirect'")
    return unauthorized_mode


def _wsgi_headers(environ: Dict[str, Any]) -> Dict[str, str]:
    headers: Dict[str, str] = {}
    for key, value in environ.items():
        if key.startswith("HTTP_"):
            name = key[5:].replace("_", "-").lower()
            headers[name] = "" if value is None else str(value)
        elif key == "CONTENT_TYPE":
            headers["content-type"] = "" if value is None else str(value)
        elif key == "CONTENT_LENGTH":
            headers["content-length"] = "" if value is None else str(value)
    return headers


def _read_wsgi_body(environ: Dict[str, Any], limit: Optional[int] = None) -> bytes:
    raw_length = environ.get("CONTENT_LENGTH")
    try:
        length = int(raw_length) if raw_length not in (None, "") else 0
    except (TypeError, ValueError):
        length = 0
    if length <= 0:
        return b""
    stream = environ.get("wsgi.input")
    if stream is None:
        return b""
    if limit is not None and length > limit:
        length = limit
    data = stream.read(length)
    if isinstance(data, str):
        return data.encode("utf-8")
    return bytes(data or b"")


class BrainIDWSGIMiddleware:
    """WSGI middleware serving SDK routes, injecting ``environ['brainid.session']``."""

    def __init__(
        self,
        app: Callable[[Dict[str, Any], Callable[..., Any]], Iterable[bytes]],
        auth: Any = None,
        *,
        config: Optional[BrainIDConfig] = None,
        protected_prefixes: Optional[Iterable[str]] = None,
        unauthorized_mode: str = "json",
        redirect_to_login: Optional[bool] = None,
    ) -> None:
        self.app = app
        self.auth = _coerce_auth(auth, config)
        self.config = self.auth.config
        self.router = BrainIDRouter(self.auth)
        self.protected_prefixes = normalize_path_prefixes(protected_prefixes)
        self.unauthorized_mode = _resolve_unauthorized_mode(
            unauthorized_mode, redirect_to_login
        )

    def _login_redirect(self, path: str, query_string: str) -> str:
        full = path + ("?" + query_string if query_string else "")
        target = sanitize_redirect_after(full)
        query = urllib.parse.urlencode({"redirect_after": target})
        return f"{self.config.login_path}?{query}"

    def _respond(
        self,
        response: HttpResponse,
        start_response: Callable[..., Any],
    ) -> List[bytes]:
        try:
            phrase = HTTPStatus(response.status).phrase
        except ValueError:
            phrase = ""
        status_line = f"{response.status} {phrase}".strip()
        headers: List[Tuple[str, str]] = list(response.headers.items())
        for cookie in response.cookies:
            headers.append(("Set-Cookie", cookie))
        if not any(key.lower() == "content-length" for key, _ in headers):
            headers.append(("Content-Length", str(len(response.body))))
        start_response(status_line, headers)
        return [response.body]

    def __call__(self, environ: Dict[str, Any], start_response: Callable[..., Any]) -> Iterable[bytes]:
        method = str(environ.get("REQUEST_METHOD", "GET")).upper()
        path = environ.get("PATH_INFO") or "/"
        if not path:
            path = "/"
        query_string = environ.get("QUERY_STRING", "") or ""
        headers = _wsgi_headers(environ)

        if self.router.matches_path(path):
            body = b""
            if method == "POST" and path == self.config.callback_path:
                body = _read_wsgi_body(environ)
            elif method == "POST" and path == self.config.logout_notification_path:
                body = _read_wsgi_body(environ, limit=_BODY_SIZE_LIMIT + 1)
            request = HttpRequest(
                method=method,
                path=path,
                query=query_string,
                headers=headers,
                body=body,
                content_type=get_header(headers, "Content-Type", "") or "",
            )
            response = self.router.route(request)
            if response is not None:
                return self._respond(response, start_response)

        result = self.auth.resolve_authenticated_session(headers)
        environ["brainid.session"] = result.session
        environ["brainid.auth_result"] = result

        if path_matches_prefixes(path, self.protected_prefixes) and not result.authenticated:
            if self.unauthorized_mode == "redirect":
                response = HttpResponse(
                    status=302,
                    headers={
                        "Location": self._login_redirect(path, query_string),
                        "Cache-Control": "no-store",
                    },
                    body=b"",
                )
            else:
                response = json_response(401, {"error": "unauthorized"})
            return self._respond(response, start_response)

        return self.app(environ, start_response)
