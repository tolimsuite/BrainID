"""Framework-neutral HTTP utilities: headers, cookies, query/form parsing, JSON responses."""

from __future__ import annotations

import json
from typing import Any, Dict, Iterable, List, Mapping, Optional, Tuple
from urllib.parse import parse_qs

from ..models import HttpResponse


def get_header(headers: Any, name: str, default: Optional[str] = None) -> Optional[str]:
    """Case-insensitive header lookup supporting mappings and pair lists."""
    if headers is None:
        return default
    lower = name.lower()
    if isinstance(headers, Mapping):
        items = headers.items()
    elif hasattr(headers, "items"):
        items = headers.items()
    elif isinstance(headers, (list, tuple)):
        items = headers
    else:
        return default
    for entry in items:
        if isinstance(entry, (list, tuple)) and len(entry) == 2:
            key, value = entry
        else:
            continue
        if isinstance(key, bytes):
            key = key.decode("latin-1")
        if not isinstance(key, str) or key.lower() != lower:
            continue
        if isinstance(value, (list, tuple)):
            value = value[0] if value else ""
        if isinstance(value, bytes):
            value = value.decode("latin-1")
        if value is None:
            return default
        return str(value)
    return default


def headers_to_lower_dict(headers: Any) -> Dict[str, str]:
    """Flatten headers into a lowercase-key dict, combining duplicates."""
    result: Dict[str, str] = {}
    if headers is None:
        return result
    if isinstance(headers, Mapping) or hasattr(headers, "items"):
        items = list(headers.items())
    elif isinstance(headers, (list, tuple)):
        items = list(headers)
    else:
        return result
    for entry in items:
        if not isinstance(entry, (list, tuple)) or len(entry) != 2:
            continue
        key, value = entry
        if isinstance(key, bytes):
            key = key.decode("latin-1")
        if isinstance(value, bytes):
            value = value.decode("latin-1")
        elif isinstance(value, (list, tuple)):
            value = ", ".join(str(v) for v in value)
        key_str = str(key).lower()
        val_str = "" if value is None else str(value)
        if key_str in result:
            separator = "; " if key_str == "cookie" else ", "
            result[key_str] = result[key_str] + separator + val_str
        else:
            result[key_str] = val_str
    return result


def parse_cookie_header(header: Optional[str]) -> Dict[str, str]:
    """Parse a Cookie header value into a name->value dict (first occurrence wins)."""
    cookies: Dict[str, str] = {}
    if not header or not isinstance(header, str):
        return cookies
    for part in header.split(";"):
        item = part.strip()
        if not item or "=" not in item:
            continue
        name, value = item.split("=", 1)
        name = name.strip()
        if not name:
            continue
        value = value.strip()
        if len(value) >= 2 and value[0] == '"' and value[-1] == '"':
            value = value[1:-1]
        if name not in cookies:
            cookies[name] = value
    return cookies


def _first_query_value(value: Any) -> Optional[str]:
    if value is None:
        return ""
    if isinstance(value, (list, tuple)):
        if not value:
            return ""
        value = value[0]
    if value is None:
        return ""
    if isinstance(value, bytes):
        return value.decode("utf-8", errors="replace")
    return str(value)


def parse_query_dict(query: Any) -> Dict[str, str]:
    """Normalize a raw query string or mapping into a decoded single-value map."""
    if query is None:
        return {}
    if isinstance(query, Mapping):
        result: Dict[str, str] = {}
        for key, value in query.items():
            result[str(key)] = _first_query_value(value) or ""
        return result
    if isinstance(query, (list, tuple)):
        result = {}
        for item in query:
            if not isinstance(item, (list, tuple)) or len(item) != 2:
                continue
            key, value = item
            if key is None:
                continue
            key_str = key.decode("utf-8", errors="replace") if isinstance(key, bytes) else str(key)
            result[key_str] = _first_query_value(value) or ""
        return result
    if isinstance(query, bytes):
        query = query.decode("latin-1")
    if not isinstance(query, str):
        return {}
    raw = query[1:] if query.startswith("?") else query
    parsed = parse_qs(raw, keep_blank_values=True)
    result = {}
    for key, values in parsed.items():
        result[key] = values[0] if values else ""
    return result


def parse_form_body(body: Any) -> Dict[str, str]:
    """Decode an application/x-www-form-urlencoded body into a single-value map."""
    if body is None:
        return {}
    if isinstance(body, str):
        body = body.encode("utf-8")
    if not isinstance(body, (bytes, bytearray)) or len(body) == 0:
        return {}
    text = bytes(body).decode("utf-8")
    parsed = parse_qs(text, keep_blank_values=True)
    return {key: values[0] if values else "" for key, values in parsed.items()}


def parse_callback_params(query: Any, body: Any = b"", content_type: str = "") -> Dict[str, str]:
    """Merge URL query parameters with a POST form body (form values take precedence)."""
    params = parse_query_dict(query)
    if body:
        base_type = (content_type or "").split(";", 1)[0].strip().lower()
        if base_type in ("", "application/x-www-form-urlencoded"):
            params.update(parse_form_body(body))
    return params


def query_param(query: Any, key: str) -> Optional[str]:
    """Return a single decoded query parameter value or None when absent."""
    if query is None:
        return None
    if isinstance(query, Mapping):
        if key not in query:
            return None
        return _first_query_value(query.get(key))
    if isinstance(query, bytes):
        query = query.decode("latin-1")
    if isinstance(query, str):
        raw = query[1:] if query.startswith("?") else query
        parsed = parse_qs(raw, keep_blank_values=True)
        if key not in parsed or not parsed[key]:
            return None
        return parsed[key][0]
    return None


def json_response(
    status: int,
    payload: Any,
    extra_headers: Optional[Mapping[str, str]] = None,
) -> HttpResponse:
    """Build a compact JSON response with no-store caching."""
    body = json.dumps(payload, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    headers: Dict[str, str] = {
        "Content-Type": "application/json",
        "Cache-Control": "no-store",
    }
    if extra_headers:
        for key, value in extra_headers.items():
            headers[key] = str(value)
    return HttpResponse(status=status, headers=headers, body=body)


def is_safe_redirect_after(value: Any) -> bool:
    """Return whether value is an allowed safe relative redirect path."""
    if not isinstance(value, str) or value == "":
        return False
    if not value.startswith("/") or value.startswith("//"):
        return False
    if "\\" in value:
        return False
    if any(ord(ch) < 0x20 or ord(ch) == 0x7F for ch in value):
        return False
    return True


def sanitize_redirect_after(value: Any) -> str:
    """Allow only safe same-site relative redirect paths; everything else falls back to '/'."""
    return value if is_safe_redirect_after(value) else "/"


def normalize_path_prefixes(prefixes: Optional[Iterable[str]]) -> Tuple[str, ...]:
    normalized: List[str] = []
    if not prefixes:
        return ()
    for prefix in prefixes:
        if not isinstance(prefix, str) or prefix.strip() == "":
            continue
        item = prefix.strip()
        if not item.startswith("/"):
            item = "/" + item
        normalized.append(item)
    return tuple(normalized)


def path_matches_prefixes(path: str, prefixes: Tuple[str, ...]) -> bool:
    for prefix in prefixes:
        if prefix == "/":
            return True
        base = prefix.rstrip("/")
        if path == base or path == prefix or path.startswith(base + "/"):
            return True
    return False
