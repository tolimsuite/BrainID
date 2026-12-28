"""JWT decoding and direct RS256 verification helpers."""

from __future__ import annotations

import json
import math
from typing import Any, Optional, Tuple

from ..errors import InvalidToken
from .crypto import b64url_decode, b64url_encode
from .rsa import RsaPublicKey, rsa_verify_pkcs1v15

def is_number(value: Any) -> bool:
    return (
        isinstance(value, (int, float))
        and not isinstance(value, bool)
        and math.isfinite(float(value))
    )


def audience_contains(aud: Any, expected: str) -> bool:
    if isinstance(aud, str):
        return aud == expected
    if isinstance(aud, (list, tuple)):
        return any(isinstance(item, str) and item == expected for item in aud)
    return False


def decode_jwt(token: str) -> Tuple[dict, dict, bytes, bytes]:
    """Decode an unverified compact JWT into header, payload, signing input and signature."""
    if not isinstance(token, str) or token.count(".") != 2:
        raise InvalidToken("malformed token")
    header_b64, payload_b64, signature_b64 = token.split(".")
    if not header_b64 or not payload_b64 or not signature_b64:
        raise InvalidToken("malformed token")
    try:
        header_bytes = b64url_decode(header_b64)
        payload_bytes = b64url_decode(payload_b64)
        signature = b64url_decode(signature_b64)
    except ValueError:
        raise InvalidToken("malformed token") from None
    try:
        header = json.loads(header_bytes.decode("utf-8"))
        payload = json.loads(payload_bytes.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError, ValueError):
        raise InvalidToken("malformed token") from None
    if not isinstance(header, dict) or not isinstance(payload, dict):
        raise InvalidToken("malformed token")
    signing_input = f"{header_b64}.{payload_b64}".encode("ascii")
    return header, payload, signing_input, signature


def verify_rs256_with_public_key(
    token: str,
    public_key: RsaPublicKey,
    *,
    require_typ: Optional[str] = None,
) -> Tuple[dict, dict]:
    header, payload, signing_input, signature = decode_jwt(token)
    if header.get("alg") != "RS256":
        raise InvalidToken("unsupported alg")
    if require_typ is not None and header.get("typ") != require_typ:
        raise InvalidToken("invalid typ")
    if not rsa_verify_pkcs1v15(public_key, "sha256", signing_input, signature):
        raise InvalidToken("signature verification failed")
    return header, payload


def encode_jwt_unsigned_parts(header: dict, payload: dict) -> Tuple[str, str, bytes]:
    """Helper used by tests and internal signing to build compact JWT signing input."""
    header_b64 = b64url_encode(
        json.dumps(header, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
    )
    payload_b64 = b64url_encode(
        json.dumps(payload, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
    )
    return header_b64, payload_b64, f"{header_b64}.{payload_b64}".encode("ascii")
