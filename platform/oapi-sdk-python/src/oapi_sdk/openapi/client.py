"""Open API client: application tokens, introspection, revocation and generic requests."""

from __future__ import annotations

import json
import math
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
from typing import Any, Callable, Dict, List, Mapping, Optional, Tuple

from ..config import BrainIDConfig
from ..errors import ConfigError, OpenApiError
from ..models import AccessToken


def _merge_headers(defaults: Mapping[str, str], overrides: Optional[Mapping[str, str]]) -> Dict[str, str]:
    result: Dict[str, str] = {str(k): str(v) for k, v in defaults.items()}
    if not overrides:
        return result
    for key, value in overrides.items():
        key_str = str(key)
        lower = key_str.lower()
        for existing in list(result.keys()):
            if existing.lower() == lower:
                result.pop(existing, None)
        result[key_str] = "" if value is None else str(value)
    return result


def _is_success_code(code_value: Any) -> bool:
    if code_value is None:
        return True
    if isinstance(code_value, bool):
        return False
    if isinstance(code_value, (int, float)):
        return code_value == 0
    if isinstance(code_value, str):
        return code_value == "" or code_value == "0"
    return False


def _send_http(
    method: str,
    url: str,
    headers: Mapping[str, str],
    data: Optional[bytes],
    timeout: float,
) -> Tuple[int, Dict[str, str], bytes]:
    request = urllib.request.Request(
        url, data=data, headers=dict(headers), method=method
    )
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            status = getattr(response, "status", None)
            if status is None:
                status = response.getcode()
            response_headers = dict(response.headers.items()) if response.headers else {}
            body = response.read()
            return int(status), response_headers, body
    except urllib.error.HTTPError as exc:
        response_headers = dict(exc.headers.items()) if exc.headers else {}
        try:
            body = exc.read()
        except Exception:
            body = b""
        return int(exc.code), response_headers, body
    except (urllib.error.URLError, TimeoutError, OSError, ValueError):
        raise OpenApiError(
            status_code=None,
            code="network_error",
            msg="request failed",
        ) from None


def _parse_body(body: bytes) -> Tuple[Any, bool]:
    text = body.decode("utf-8", errors="replace")
    if text.strip() == "":
        return text, False
    try:
        return json.loads(text), True
    except (json.JSONDecodeError, ValueError):
        return text, False


def _extract_error_fields(parsed: Any, is_json: bool, status: int) -> Tuple[Any, str, Any]:
    if is_json and isinstance(parsed, dict):
        code = parsed.get("code") if "code" in parsed else parsed.get("error")
        message = (
            parsed.get("msg")
            or parsed.get("error_description")
            or parsed.get("message")
            or parsed.get("error")
            or ""
        )
        return code, str(message) if message is not None else "", parsed
    if isinstance(parsed, str) and parsed:
        message = parsed
    else:
        message = f"HTTP {status}"
    return None, message, parsed


class BrainIDOpenApiClient:
    """Client for Open API application tokens and generic authenticated requests."""

    def __init__(
        self,
        config: Optional[BrainIDConfig] = None,
        *,
        base_url: Optional[str] = None,
        client_id: Optional[str] = None,
        client_secret: Optional[str] = None,
        http_timeout_seconds: Optional[float] = None,
        clock: Optional[Callable[[], float]] = None,
    ) -> None:
        if config is not None and not isinstance(config, BrainIDConfig):
            raise ConfigError("config must be a BrainIDConfig")
        if config is not None:
            resolved_base = base_url if base_url is not None else config.openapi_base_url
            resolved_client_id = client_id if client_id is not None else config.client_id
            resolved_secret = client_secret if client_secret is not None else config.client_secret
            resolved_timeout = (
                http_timeout_seconds
                if http_timeout_seconds is not None
                else config.http_timeout_seconds
            )
        else:
            resolved_base = base_url
            resolved_client_id = client_id
            resolved_secret = client_secret
            resolved_timeout = 10 if http_timeout_seconds is None else http_timeout_seconds

        if not isinstance(resolved_base, str) or resolved_base.strip() == "":
            raise ConfigError("missing required config: base_url")
        base_candidate = resolved_base.strip().rstrip("/")
        parts = urllib.parse.urlsplit(base_candidate)
        if parts.scheme not in ("http", "https") or not parts.netloc:
            raise ConfigError("invalid URL for base_url")
        if not isinstance(resolved_client_id, str) or resolved_client_id.strip() == "":
            raise ConfigError("missing required config: client_id")
        if not isinstance(resolved_secret, str) or resolved_secret.strip() == "":
            raise ConfigError("missing required config: client_secret")
        if (
            isinstance(resolved_timeout, bool)
            or not isinstance(resolved_timeout, (int, float))
            or not math.isfinite(float(resolved_timeout))
            or float(resolved_timeout) <= 0
        ):
            raise ConfigError("http_timeout_seconds must be greater than 0")

        self.base_url = base_candidate
        self.client_id = resolved_client_id
        self.client_secret = resolved_secret
        self.http_timeout_seconds = resolved_timeout
        self._clock = clock or (lambda: int(time.time()))
        self._token_lock = threading.RLock()
        self._token: Optional[AccessToken] = None

    def _now(self, now: Optional[float] = None) -> float:
        return self._clock() if now is None else now

    def _join_url(self, path: str) -> str:
        if path.startswith("http://") or path.startswith("https://"):
            return path
        if not path:
            return self.base_url
        return self.base_url.rstrip("/") + "/" + path.lstrip("/")

    def _error_from_response(self, status: int, body: bytes) -> OpenApiError:
        parsed, is_json = _parse_body(body)
        code, message, error_body = _extract_error_fields(parsed, is_json, status)
        return OpenApiError(
            status_code=status,
            code=code,
            msg=message,
            body=error_body,
        )

    def _parse_access_token_response(
        self, status: int, body: bytes, now: float
    ) -> AccessToken:
        parsed, is_json = _parse_body(body)
        if not is_json or not isinstance(parsed, dict):
            raise OpenApiError(
                status_code=status,
                code="invalid_response",
                msg="invalid JSON response",
                body=parsed,
            )
        code_value = parsed.get("code") if "code" in parsed else None
        if not _is_success_code(code_value):
            raise OpenApiError(
                status_code=status,
                code=code_value,
                msg=str(parsed.get("msg") or ""),
                body=parsed,
            )
        access_token = parsed.get("access_token")
        if not isinstance(access_token, str) or access_token == "":
            raise OpenApiError(
                status_code=status,
                code="invalid_response",
                msg=str(parsed.get("msg") or "missing access_token"),
                body=parsed,
            )
        expires_raw = parsed.get("expires_in")
        if (
            isinstance(expires_raw, (int, float))
            and not isinstance(expires_raw, bool)
            and math.isfinite(float(expires_raw))
        ):
            expires_in = int(expires_raw)
        else:
            expires_in = 0
        expires_at = now + expires_in - 60 if expires_in > 60 else now + expires_in
        return AccessToken(
            access_token=access_token,
            expires_in=expires_in,
            expires_at_unix=int(expires_at),
        )

    def _fetch_token_locked(self, now: float) -> AccessToken:
        url = self._join_url("/auth/access_token")
        payload = json.dumps(
            {"client_id": self.client_id, "client_secret": self.client_secret},
            ensure_ascii=False,
            separators=(",", ":"),
        ).encode("utf-8")
        headers = {
            "Content-Type": "application/json",
            "Accept": "application/json",
        }
        status, _, body = _send_http(
            "POST", url, headers, payload, self.http_timeout_seconds
        )
        if not (200 <= status < 300):
            raise self._error_from_response(status, body)
        token = self._parse_access_token_response(status, body, now)
        self._token = token
        return token

    def get_access_token(
        self, force_refresh: bool = False, now: Optional[float] = None
    ) -> AccessToken:
        """Return a cached application access token, fetching/refreshing as needed."""
        with self._token_lock:
            current = self._now(now)
            if (
                not force_refresh
                and self._token is not None
                and current < self._token.expires_at_unix
            ):
                return self._token
            return self._fetch_token_locked(current)

    def _app_token_headers(self, token: str) -> Dict[str, str]:
        return {
            "x-brainid-access-token": token,
            "Accept": "application/json",
        }

    def _parse_management_response(
        self, status: int, body: bytes, *, require_result_type: Optional[type] = None
    ) -> Any:
        parsed, is_json = _parse_body(body)
        if not is_json or not isinstance(parsed, dict):
            raise OpenApiError(
                status_code=status,
                code="invalid_response",
                msg="invalid JSON response",
                body=parsed,
            )
        if "code" in parsed and not _is_success_code(parsed.get("code")):
            raise OpenApiError(
                status_code=status,
                code=parsed.get("code"),
                msg=str(parsed.get("msg") or ""),
                body=parsed,
            )
        result = parsed.get("result")
        if require_result_type is not None and not isinstance(result, require_result_type):
            expected = "object" if require_result_type is dict else "boolean"
            raise OpenApiError(
                status_code=status,
                code="invalid_response",
                msg=f"missing or invalid result ({expected} expected)",
                body=parsed,
            )
        return result

    def introspect_access_token(
        self, token: Optional[str] = None, now: Optional[float] = None
    ) -> Dict[str, Any]:
        app_token = self.get_access_token(now=now).access_token
        url = self._join_url("/auth/access_token/introspect")
        body_payload = {"token": token} if token is not None else {}
        data = json.dumps(body_payload, ensure_ascii=False, separators=(",", ":")).encode(
            "utf-8"
        )
        headers = self._app_token_headers(app_token)
        headers["Content-Type"] = "application/json"
        status, _, body = _send_http(
            "POST", url, headers, data, self.http_timeout_seconds
        )
        if not (200 <= status < 300):
            raise self._error_from_response(status, body)
        return self._parse_management_response(status, body, require_result_type=dict)

    def revoke_access_token(
        self, token: Optional[str] = None, now: Optional[float] = None
    ) -> bool:
        app_token = self.get_access_token(now=now).access_token
        url = self._join_url("/auth/access_token/revoke")
        body_payload = {"token": token} if token is not None else {}
        data = json.dumps(body_payload, ensure_ascii=False, separators=(",", ":")).encode(
            "utf-8"
        )
        headers = self._app_token_headers(app_token)
        headers["Content-Type"] = "application/json"
        status, _, body = _send_http(
            "POST", url, headers, data, self.http_timeout_seconds
        )
        if not (200 <= status < 300):
            raise self._error_from_response(status, body)
        return bool(
            self._parse_management_response(status, body, require_result_type=bool)
        )

    def renew_access_token(self, now: Optional[float] = None) -> AccessToken:
        with self._token_lock:
            current = self._now(now)
            app_token = self.get_access_token(now=current).access_token
            url = self._join_url("/auth/access_token/renew")
            headers = self._app_token_headers(app_token)
            status, _, body = _send_http(
                "POST", url, headers, None, self.http_timeout_seconds
            )
            if not (200 <= status < 300):
                raise self._error_from_response(status, body)
            token = self._parse_access_token_response(status, body, current)
            self._token = token
            return token

    @staticmethod
    def _encode_query(query: Any) -> str:
        if query is None:
            return ""
        if isinstance(query, str):
            return query[1:] if query.startswith("?") else query
        if not isinstance(query, Mapping):
            raise ValueError("query must be a mapping or string")
        pairs: List[Tuple[str, str]] = []

        def encode_value(value: Any) -> str:
            if isinstance(value, bool):
                return "true" if value else "false"
            return str(value)

        for key, value in query.items():
            if value is None:
                continue
            if isinstance(value, (list, tuple)):
                for item in value:
                    if item is None:
                        continue
                    pairs.append((str(key), encode_value(item)))
            else:
                pairs.append((str(key), encode_value(value)))
        return urllib.parse.urlencode(pairs)

    def _build_request_headers(
        self,
        *,
        auth_mode: str,
        bearer_token: Optional[str],
        app_token: Optional[str],
        json_body: Any,
        custom_headers: Optional[Mapping[str, str]],
    ) -> Dict[str, str]:
        defaults: Dict[str, str] = {"Accept": "application/json"}
        if auth_mode == "app" and app_token is not None:
            defaults["x-brainid-access-token"] = app_token
        elif auth_mode == "user" and bearer_token:
            defaults["Authorization"] = f"Bearer {bearer_token}"
        if json_body is not None:
            defaults["Content-Type"] = "application/json"
        return _merge_headers(defaults, custom_headers)

    def request(
        self,
        method: str,
        path: str,
        query: Optional[Mapping[str, Any]] = None,
        json_body: Any = None,
        headers: Optional[Mapping[str, str]] = None,
        auth: str = "app",
        bearer_token: Optional[str] = None,
        now: Optional[float] = None,
    ) -> Any:
        """Send a generic Open API request with app/user/no authentication."""
        if auth not in ("app", "user", "none"):
            raise ValueError("auth must be 'app', 'user' or 'none'")
        if auth == "user" and (not isinstance(bearer_token, str) or bearer_token.strip() == ""):
            raise ValueError("bearer_token is required when auth='user'")

        url = self._join_url(path)
        query_string = self._encode_query(query)
        if query_string:
            url = url + ("&" if "?" in url else "?") + query_string

        data: Optional[bytes] = None
        if json_body is not None:
            data = json.dumps(json_body, ensure_ascii=False, separators=(",", ":")).encode(
                "utf-8"
            )

        method_upper = method.upper()

        app_token: Optional[str] = None
        if auth == "app":
            app_token = self.get_access_token(now=now).access_token

        request_headers = self._build_request_headers(
            auth_mode=auth,
            bearer_token=bearer_token,
            app_token=app_token,
            json_body=json_body,
            custom_headers=headers,
        )
        status, _, body = _send_http(
            method_upper, url, request_headers, data, self.http_timeout_seconds
        )

        if auth == "app" and status == 401:
            refreshed = self.get_access_token(force_refresh=True, now=now).access_token
            request_headers = self._build_request_headers(
                auth_mode=auth,
                bearer_token=bearer_token,
                app_token=refreshed,
                json_body=json_body,
                custom_headers=headers,
            )
            status, _, body = _send_http(
                method_upper, url, request_headers, data, self.http_timeout_seconds
            )

        if not (200 <= status < 300):
            raise self._error_from_response(status, body)

        parsed, is_json = _parse_body(body)
        if is_json:
            return parsed
        return parsed if isinstance(parsed, str) else body.decode("utf-8", errors="replace")
