"""JWKS fetching/caching and RS256 JWT verification."""

from __future__ import annotations

import json
import threading
import time
import urllib.error
import urllib.request
from dataclasses import dataclass
from typing import Callable, Dict, List, Optional, Tuple

from ..errors import InvalidToken, ServerError
from .crypto import jwk_component_to_int, rsa_verify_rs256
from .jwt import decode_jwt


@dataclass(frozen=True)
class RsaJwk:
    kid: Optional[str]
    n: int
    e: int


@dataclass
class _CacheEntry:
    fetched_at: float
    expires_at: float
    keys: List[RsaJwk]


class JwksCache:
    """Thread-safe JWKS cache keyed by JWKS URI with forced refresh support."""

    def __init__(
        self,
        timeout_seconds: int = 10,
        ttl_seconds: int = 300,
        clock: Optional[Callable[[], float]] = None,
    ) -> None:
        self._timeout = timeout_seconds
        self._ttl = ttl_seconds
        self._clock = clock or (lambda: int(time.time()))
        self._lock = threading.RLock()
        self._cache: Dict[str, _CacheEntry] = {}

    def clear(self) -> None:
        with self._lock:
            self._cache.clear()

    def _resolve_now(self, now: Optional[float]) -> float:
        return self._clock() if now is None else now

    def get_keys(
        self,
        jwks_uri: str,
        *,
        force_refresh: bool = False,
        now: Optional[float] = None,
    ) -> List[RsaJwk]:
        current = self._resolve_now(now)
        with self._lock:
            if not force_refresh:
                entry = self._cache.get(jwks_uri)
                if entry is not None and current < entry.expires_at:
                    return list(entry.keys)
            keys = self._fetch_keys(jwks_uri)
            self._cache[jwks_uri] = _CacheEntry(
                fetched_at=current,
                expires_at=current + self._ttl,
                keys=keys,
            )
            return list(keys)

    def _fetch_keys(self, jwks_uri: str) -> List[RsaJwk]:
        if not isinstance(jwks_uri, str) or not jwks_uri:
            raise ServerError("jwks uri is not configured")
        try:
            request = urllib.request.Request(
                jwks_uri,
                headers={"Accept": "application/json"},
                method="GET",
            )
            with urllib.request.urlopen(request, timeout=self._timeout) as response:
                status = getattr(response, "status", None)
                if status is None:
                    status = response.getcode()
                if status is not None and not (200 <= int(status) < 300):
                    raise ServerError(f"jwks request failed with HTTP {status}")
                raw = response.read()
        except ServerError:
            raise
        except urllib.error.HTTPError as exc:
            raise ServerError(f"jwks request failed with HTTP {exc.code}") from None
        except (urllib.error.URLError, TimeoutError, OSError, ValueError):
            raise ServerError("jwks request failed") from None

        try:
            document = json.loads(raw.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError, ValueError):
            raise ServerError("invalid jwks response") from None

        if not isinstance(document, dict):
            raise ServerError("invalid jwks response")
        if isinstance(document.get("keys"), list):
            entries = document["keys"]
        elif "kty" in document:
            entries = [document]
        else:
            raise ServerError("invalid jwks response")

        keys: List[RsaJwk] = []
        for entry in entries:
            if not isinstance(entry, dict) or entry.get("kty") != "RSA":
                continue
            try:
                n = jwk_component_to_int(entry.get("n"))
                e = jwk_component_to_int(entry.get("e"))
            except ValueError:
                continue
            if e <= 1:
                continue
            kid_value = entry.get("kid")
            kid = kid_value if isinstance(kid_value, str) else None
            keys.append(RsaJwk(kid=kid, n=n, e=e))
        return keys


def verify_jwt_rs256(
    token: str,
    cache: JwksCache,
    jwks_uri: str,
    *,
    require_typ: Optional[str] = None,
    now: Optional[float] = None,
) -> Tuple[dict, dict]:
    """Parse and verify an RS256 JWT with key selection and one forced JWKS refresh."""
    header, payload, signing_input, signature = decode_jwt(token)
    if header.get("alg") != "RS256":
        raise InvalidToken("unsupported alg")
    if require_typ is not None and header.get("typ") != require_typ:
        raise InvalidToken("invalid typ")

    kid_raw = header.get("kid")
    if "kid" in header and kid_raw is not None and not isinstance(kid_raw, str):
        raise InvalidToken("invalid kid")
    has_kid = isinstance(kid_raw, str) and kid_raw != ""
    kid = kid_raw if has_kid else None

    def matches(keys: List[RsaJwk]) -> bool:
        if has_kid:
            candidates = [key for key in keys if key.kid == kid]
        else:
            candidates = keys
        for key in candidates:
            if rsa_verify_rs256(key.n, key.e, signing_input, signature):
                return True
        return False

    keys = cache.get_keys(jwks_uri, force_refresh=False, now=now)
    if matches(keys):
        return header, payload

    keys = cache.get_keys(jwks_uri, force_refresh=True, now=now)
    if matches(keys):
        return header, payload
    raise InvalidToken("signature verification failed")
