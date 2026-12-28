"""Pure-stdlib cryptographic helpers: base64url, PKCE, HMAC proofs and RS256."""

from __future__ import annotations

import base64
import hashlib
import hmac
import re
import secrets

from .rsa import rsa_verify_rs256_raw

_B64URL_RE = re.compile(r"^[A-Za-z0-9_-]*={0,2}$")


def b64url_encode(data: bytes) -> str:
    """Encode bytes as unpadded base64url."""
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def b64url_decode(text: str) -> bytes:
    """Decode padded or unpadded base64url, rejecting malformed input."""
    if not isinstance(text, str) or not _B64URL_RE.match(text):
        raise ValueError("invalid base64url input")
    if "=" in text:
        stripped = text.rstrip("=")
        pad_len = len(text) - len(stripped)
        if pad_len > 2 or len(text) % 4 != 0:
            raise ValueError("invalid base64url padding")
        text = stripped
    remainder = len(text) % 4
    if remainder == 1:
        raise ValueError("invalid base64url length")
    padded = text + "=" * ((4 - remainder) % 4)
    try:
        return base64.urlsafe_b64decode(padded.encode("ascii"))
    except Exception as exc:  # pragma: no cover - defensive
        raise ValueError("invalid base64url input") from exc


def base64_standard_encode(data: bytes) -> str:
    """Encode bytes as standard base64 with padding (for HTTP Basic auth)."""
    return base64.b64encode(data).decode("ascii")


def base64_standard_decode(text: str) -> bytes:
    """Decode standard base64, ignoring surrounding whitespace; reject invalid input."""
    if not isinstance(text, str):
        raise ValueError("invalid base64 input")
    stripped = re.sub(r"\s+", "", text)
    if stripped == "":
        raise ValueError("empty base64 input")
    padded = stripped + "=" * ((4 - len(stripped) % 4) % 4)
    try:
        return base64.b64decode(padded.encode("ascii"), validate=True)
    except Exception:
        raise ValueError("invalid base64 input") from None


def sha256_bytes(data: bytes) -> bytes:
    return hashlib.sha256(data).digest()


def generate_code_verifier() -> str:
    """Create a 43-character PKCE verifier containing only unreserved characters."""
    return b64url_encode(secrets.token_bytes(32))


def pkce_challenge(verifier: str) -> str:
    """Compute the S256 PKCE code challenge."""
    return b64url_encode(sha256_bytes(verifier.encode("ascii")))


def generate_state() -> str:
    """Generate a 32-character URL-safe random state value."""
    return secrets.token_urlsafe(24)


def generate_nonce() -> str:
    """Generate a URL-safe random nonce."""
    return secrets.token_urlsafe(24)


def hmac_sha256_hex(key: bytes, message: bytes) -> str:
    return hmac.new(key, message, hashlib.sha256).hexdigest()


def compute_test_proof(jti: str, client_secret: str) -> str:
    """Compute the L1 SLO verification proof: lowercase hex HMAC-SHA256(secret, jti)."""
    if not isinstance(jti, str) or not isinstance(client_secret, str):
        raise TypeError("jti and client_secret must be strings")
    return hmac_sha256_hex(client_secret.encode("utf-8"), jti.encode("utf-8"))


def verify_test_proof(proof: str, jti: str, client_secret: str) -> bool:
    """Constant-time verification of an L1 SLO challenge proof."""
    if not isinstance(proof, str) or not isinstance(jti, str) or not isinstance(client_secret, str):
        return False
    expected = compute_test_proof(jti, client_secret)
    try:
        return hmac.compare_digest(proof, expected)
    except TypeError:  # non-ASCII strings
        return False


def rsa_verify_rs256(n: int, e: int, signing_input: bytes, signature: bytes) -> bool:
    """Verify an RSASSA-PKCS1-v1_5 SHA-256 signature with raw RSA parameters."""
    return rsa_verify_rs256_raw(n, e, signing_input, signature)


def jwk_component_to_int(value) -> int:
    """Decode a base64url JWK integer component (n/e) into a positive int."""
    if not isinstance(value, str) or value == "":
        raise ValueError("missing JWK component")
    raw = b64url_decode(value)
    if not raw:
        raise ValueError("empty JWK component")
    number = int.from_bytes(raw, "big")
    if number <= 0:
        raise ValueError("invalid JWK component")
    return number
