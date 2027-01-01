"""ASGI middleware adapter."""

from __future__ import annotations

import urllib.parse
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


class BrainIDASGIMiddleware:
    """ASGI middleware serving SDK routes, injecting ``scope['brainid.session']``."""

    def __init__(
        self,
        app: Callable[[Dict[str, Any], Callable[..., Any], Callable[..., Any]], Any],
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

    @staticmethod
    def _scope_headers(scope: Dict[str, Any]) -> Dict[str, str]:
        headers: Dict[str, str] = {}
        for raw_key, raw_value in scope.get("headers") or []:
            key = raw_key.decode("latin-1") if isinstance(raw_key, bytes) else str(raw_key)
            value = raw_value.decode("latin-1") if isinstance(raw_value, bytes) else str(raw_value)
            key = key.lower()
            if key in headers:
                separator = "; " if key == "cookie" else ", "
                headers[key] = headers[key] + separator + value
            else:
                headers[key] = value
        return headers

    @staticmethod
    async def _send_response(send: Callable[..., Any], response: HttpResponse) -> None:
        raw_headers: List[Tuple[bytes, bytes]] = []
        has_length = False
        for key, value in response.headers.items():
            if key.lower() == "content-length":
                has_length = True
            raw_headers.append(
                (key.lower().encode("latin-1"), str(value).encode("latin-1"))
            )
        for cookie in response.cookies:
            raw_headers.append((b"set-cookie", str(cookie).encode("latin-1")))
        if not has_length:
            raw_headers.append((b"content-length", str(len(response.body)).encode("ascii")))
        await send(
            {
                "type": "http.response.start",
                "status": response.status,
                "headers": raw_headers,
            }
        )
        await send(
            {
                "type": "http.response.body",
                "body": response.body,
                "more_body": False,
            }
        )

    async def _read_body(
        self, receive: Callable[..., Any], max_bytes: Optional[int] = None
    ) -> bytes:
        chunks: List[bytes] = []
        total = 0
        while True:
            message = await receive()
            if not isinstance(message, dict):
                break
            if message.get("type") == "http.disconnect":
                break
            if message.get("type") != "http.request":
                continue
            chunk = message.get("body", b"") or b""
            if isinstance(chunk, str):
                chunk = chunk.encode("utf-8")
            if chunk:
                chunks.append(chunk)
                total += len(chunk)
            more_body = bool(message.get("more_body", False))
            if max_bytes is not None and total > max_bytes:
                break
            if not more_body:
                break
        data = b"".join(chunks)
        if max_bytes is not None and len(data) > max_bytes:
            return data[: max_bytes + 1]
        return data

    async def __call__(
        self,
        scope: Dict[str, Any],
        receive: Callable[..., Any],
        send: Callable[..., Any],
    ) -> None:
        if scope.get("type") != "http":
            await self.app(scope, receive, send)
            return

        method = str(scope.get("method", "GET")).upper()
        path = scope.get("path") or "/"
        if not isinstance(path, str) or not path:
            path = "/"
        raw_query = scope.get("query_string", b"")
        if isinstance(raw_query, bytes):
            query_string = raw_query.decode("latin-1")
        else:
            query_string = str(raw_query or "")
        headers = self._scope_headers(scope)

        if self.router.matches_path(path):
            body = b""
            if method == "POST" and path == self.config.callback_path:
                body = await self._read_body(receive)
            elif method == "POST" and path == self.config.logout_notification_path:
                body = await self._read_body(receive, max_bytes=_BODY_SIZE_LIMIT)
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
                await self._send_response(send, response)
                return

        result = self.auth.resolve_authenticated_session(headers)
        scope["brainid.session"] = result.session
        scope["brainid.auth_result"] = result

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
            await self._send_response(send, response)
            return

        await self.app(scope, receive, send)
