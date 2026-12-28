"""Pure-Python ASN.1/PEM, RSA PKCS#1 v1.5 and RSA-OAEP-SHA1 primitives."""

from __future__ import annotations

import base64
import hashlib
import hmac
import json
import re
import secrets
from dataclasses import dataclass
from typing import Any, Optional, Tuple

_RSA_OID = (1, 2, 840, 113549, 1, 1, 1)
_SHA_OID = (2, 16, 840, 1, 101, 3, 4, 2)

_DIGEST_INFO_PREFIXES = {
    "sha256": bytes.fromhex("3031300d060960864801650304020105000420"),
    "sha384": bytes.fromhex("3041300d060960864801650304020205000430"),
    "sha512": bytes.fromhex("3051300d060960864801650304020305000440"),
}

_PEM_RE = re.compile(
    r"-----BEGIN ([A-Za-z0-9 ]+)-----(.*?)-----END \1-----",
    re.DOTALL,
)


class DerError(ValueError):
    """Raised when DER/PEM key or certificate data is malformed."""


@dataclass(frozen=True)
class RsaPublicKey:
    n: int
    e: int


@dataclass(frozen=True)
class RsaPrivateKey:
    n: int
    e: int
    d: int

    @property
    def public_key(self) -> RsaPublicKey:
        return RsaPublicKey(n=self.n, e=self.e)


def _b64url_decode_nopad(value: str) -> bytes:
    if not isinstance(value, str) or value == "":
        raise DerError("invalid base64url component")
    text = value.rstrip("=")
    text += "=" * ((4 - len(text) % 4) % 4)
    try:
        return base64.urlsafe_b64decode(text.encode("ascii"))
    except Exception:
        raise DerError("invalid base64url component") from None


def _read_tlv(data: bytes, offset: int) -> Tuple[int, bytes, int]:
    if offset >= len(data):
        raise DerError("truncated DER")
    tag = data[offset]
    offset += 1
    if offset >= len(data):
        raise DerError("truncated DER length")
    first = data[offset]
    offset += 1
    if first < 0x80:
        length = first
    else:
        count = first & 0x7F
        if count == 0 or count > 4 or offset + count > len(data):
            raise DerError("invalid DER length")
        length = int.from_bytes(data[offset : offset + count], "big")
        offset += count
    if offset + length > len(data):
        raise DerError("truncated DER value")
    value = data[offset : offset + length]
    return tag, value, offset + length


def _parse_sequence(value: bytes) -> list:
    items = []
    offset = 0
    while offset < len(value):
        tag, item_value, offset = _read_tlv(value, offset)
        items.append((tag, item_value))
    return items


def _parse_der_root(data: bytes) -> Tuple[int, bytes]:
    tag, value, end = _read_tlv(data, 0)
    if end != len(data):
        raise DerError("trailing DER data")
    return tag, value


def _parse_integer(value: bytes, *, positive: bool = True) -> int:
    if not value:
        raise DerError("empty integer")
    if value[0] & 0x80:
        if positive:
            raise DerError("negative integer")
        number = int.from_bytes(value, "big", signed=True)
        return number
    return int.from_bytes(value, "big", signed=False)


def _parse_oid(value: bytes) -> Tuple[int, ...]:
    if not value:
        raise DerError("empty OID")
    first = value[0]
    parts = [first // 40, first % 40]
    number = 0
    for byte in value[1:]:
        number = (number << 7) | (byte & 0x7F)
        if not (byte & 0x80):
            parts.append(number)
            number = 0
    if value[-1] & 0x80:
        raise DerError("truncated OID")
    return tuple(parts)


def decode_pem(text: str) -> Tuple[str, bytes]:
    if not isinstance(text, str):
        raise DerError("PEM input must be text")
    match = _PEM_RE.search(text)
    if not match:
        raise DerError("missing PEM armor")
    label = match.group(1).strip()
    body = re.sub(r"\s+", "", match.group(2))
    if not body:
        raise DerError("empty PEM body")
    try:
        der = base64.b64decode(body, validate=True)
    except Exception:
        raise DerError("invalid PEM base64") from None
    return label, der


def _decode_bare_base64(text: str) -> bytes:
    if not isinstance(text, str) or text.strip() == "":
        raise DerError("empty base64 input")
    body = re.sub(r"\s+", "", text)
    try:
        return base64.b64decode(body, validate=True)
    except Exception:
        # Some inputs omit padding; try adding padding once.
        try:
            return base64.b64decode(body + "=" * ((4 - len(body) % 4) % 4), validate=True)
        except Exception:
            raise DerError("invalid base64 input") from None


def _parse_rsapublickey_sequence(value: bytes) -> RsaPublicKey:
    items = _parse_sequence(value)
    if len(items) < 2 or items[0][0] != 0x02 or items[1][0] != 0x02:
        raise DerError("invalid RSAPublicKey")
    n = _parse_integer(items[0][1])
    e = _parse_integer(items[1][1])
    if n <= 0 or e <= 1:
        raise DerError("invalid RSA public key values")
    return RsaPublicKey(n=n, e=e)


def _parse_spki_der(der: bytes) -> RsaPublicKey:
    tag, value = _parse_der_root(der)
    if tag != 0x30:
        raise DerError("invalid SubjectPublicKeyInfo")
    items = _parse_sequence(value)
    if len(items) < 2 or items[0][0] != 0x30 or items[1][0] != 0x03:
        raise DerError("invalid SubjectPublicKeyInfo")
    alg_items = _parse_sequence(items[0][1])
    if not alg_items or alg_items[0][0] != 0x06:
        raise DerError("invalid key algorithm")
    if _parse_oid(alg_items[0][1]) != _RSA_OID:
        raise DerError("unsupported public key algorithm")
    bit_string = items[1][1]
    if not bit_string or bit_string[0] not in (0, 1, 2, 3, 4, 5, 6, 7):
        raise DerError("invalid public key bit string")
    if bit_string[0] != 0:
        raise DerError("unsupported public key bit alignment")
    inner = bit_string[1:]
    inner_tag, inner_value = _parse_der_root(inner)
    if inner_tag != 0x30:
        raise DerError("invalid RSAPublicKey")
    return _parse_rsapublickey_sequence(inner_value)


def parse_rsa_public_key_der(der: bytes) -> RsaPublicKey:
    tag, value = _parse_der_root(der)
    if tag != 0x30:
        raise DerError("invalid RSA key DER")
    items = _parse_sequence(value)
    if len(items) == 2 and items[0][0] == 0x02 and items[1][0] == 0x02:
        return _parse_rsapublickey_sequence(value)
    return _parse_spki_der(der)


def parse_x509_certificate_der(der: bytes) -> RsaPublicKey:
    tag, cert_value = _parse_der_root(der)
    if tag != 0x30:
        raise DerError("invalid certificate")
    cert_items = _parse_sequence(cert_value)
    if len(cert_items) < 3 or cert_items[0][0] != 0x30:
        raise DerError("invalid certificate")
    tbs_items = _parse_sequence(cert_items[0][1])
    index = 0
    if tbs_items and tbs_items[0][0] == 0xA0:
        index = 1
    # version(optional), serialNumber, signature, issuer, validity, subject, subjectPublicKeyInfo
    spki_index = index + 5
    if len(tbs_items) <= spki_index or tbs_items[spki_index][0] != 0x30:
        raise DerError("invalid certificate structure")
    # Re-encode the SPKI TLV for _parse_spki_der from its content directly.
    spki_value = tbs_items[spki_index][1]
    spki_items = _parse_sequence(spki_value)
    if len(spki_items) < 2 or spki_items[0][0] != 0x30 or spki_items[1][0] != 0x03:
        raise DerError("invalid certificate public key")
    alg_items = _parse_sequence(spki_items[0][1])
    if not alg_items or alg_items[0][0] != 0x06:
        raise DerError("invalid certificate key algorithm")
    if _parse_oid(alg_items[0][1]) != _RSA_OID:
        raise DerError("unsupported certificate key algorithm")
    bit_string = spki_items[1][1]
    if not bit_string or bit_string[0] != 0:
        raise DerError("invalid certificate public key bit string")
    inner_tag, inner_value = _parse_der_root(bit_string[1:])
    if inner_tag != 0x30:
        raise DerError("invalid certificate RSA key")
    return _parse_rsapublickey_sequence(inner_value)


def parse_certificate_der_from_text(value: str) -> Tuple[bytes, RsaPublicKey]:
    """Load an X.509 certificate from PEM or bare base64 DER."""
    if not isinstance(value, str) or value.strip() == "":
        raise DerError("empty certificate")
    if "-----BEGIN" in value:
        label, der = decode_pem(value)
        if "CERTIFICATE" not in label.upper():
            raise DerError("not a certificate PEM")
    else:
        der = _decode_bare_base64(value)
    public_key = parse_x509_certificate_der(der)
    return der, public_key


def _parse_jwk_json(text: str) -> RsaPublicKey:
    try:
        parsed = json.loads(text)
    except Exception:
        raise DerError("invalid JWK JSON") from None
    jwk: Any = parsed
    if isinstance(parsed, dict) and "keys" in parsed and isinstance(parsed["keys"], list):
        jwk = None
        for candidate in parsed["keys"]:
            if isinstance(candidate, dict) and candidate.get("kty") == "RSA":
                jwk = candidate
                break
        if jwk is None:
            raise DerError("no RSA JWK in key set")
    if not isinstance(jwk, dict) or jwk.get("kty") != "RSA":
        raise DerError("invalid RSA JWK")
    n_raw = _b64url_decode_nopad(jwk.get("n"))  # type: ignore[arg-type]
    e_raw = _b64url_decode_nopad(jwk.get("e"))  # type: ignore[arg-type]
    n = int.from_bytes(n_raw, "big")
    e = int.from_bytes(e_raw, "big")
    if n <= 0 or e <= 1:
        raise DerError("invalid RSA JWK values")
    return RsaPublicKey(n=n, e=e)


def parse_rsa_public_key(value: Any) -> RsaPublicKey:
    """Parse a PEM public key/certificate, bare DER base64 or RSA JWK JSON/dict."""
    if isinstance(value, RsaPublicKey):
        return value
    if isinstance(value, dict):
        return _parse_jwk_json(json.dumps(value))
    if not isinstance(value, str) or value.strip() == "":
        raise DerError("empty public key")
    text = value.strip()
    if text.startswith("{") or '"kty"' in text and '"' in text and not text.startswith("-----"):
        try:
            return _parse_jwk_json(text)
        except DerError:
            if text.startswith("{"):
                raise
    if "-----BEGIN" in text:
        label, der = decode_pem(text)
        upper = label.upper()
        if "CERTIFICATE" in upper:
            return parse_x509_certificate_der(der)
        if upper == "PUBLIC KEY":
            return _parse_spki_der(der)
        if upper == "RSA PUBLIC KEY":
            return parse_rsa_public_key_der(der)
        raise DerError("unsupported public key PEM type")
    # Bare base64 DER: try X.509 certificate first, then SPKI/PKCS#1.
    der = _decode_bare_base64(text)
    try:
        return parse_x509_certificate_der(der)
    except DerError:
        try:
            return parse_rsa_public_key_der(der)
        except DerError:
            raise DerError("invalid public key") from None


def _parse_pkcs1_private(der: bytes) -> RsaPrivateKey:
    tag, value = _parse_der_root(der)
    if tag != 0x30:
        raise DerError("invalid RSA private key")
    items = _parse_sequence(value)
    if len(items) < 4:
        raise DerError("invalid RSA private key")
    for idx in range(4):
        if items[idx][0] != 0x02:
            raise DerError("invalid RSA private key field")
    _version = _parse_integer(items[0][1])
    n = _parse_integer(items[1][1])
    e = _parse_integer(items[2][1])
    d = _parse_integer(items[3][1])
    if n <= 0 or e <= 1 or d <= 0:
        raise DerError("invalid RSA private key values")
    return RsaPrivateKey(n=n, e=e, d=d)


def parse_rsa_private_key(value: Any) -> RsaPrivateKey:
    """Parse an RSA private key from PKCS#1 or PKCS#8 PEM (or bare DER base64)."""
    if isinstance(value, RsaPrivateKey):
        return value
    if not isinstance(value, str) or value.strip() == "":
        raise DerError("empty private key")
    text = value.strip()
    if "-----BEGIN" in text:
        label, der = decode_pem(text)
        upper = label.upper()
        if upper == "RSA PRIVATE KEY":
            return _parse_pkcs1_private(der)
        if upper == "PRIVATE KEY":
            tag, pkcs8_value = _parse_der_root(der)
            if tag != 0x30:
                raise DerError("invalid PKCS#8 private key")
            items = _parse_sequence(pkcs8_value)
            if len(items) < 3 or items[0][0] != 0x02 or items[1][0] != 0x30 or items[2][0] != 0x04:
                raise DerError("invalid PKCS#8 private key")
            alg_items = _parse_sequence(items[1][1])
            if not alg_items or alg_items[0][0] != 0x06:
                raise DerError("invalid PKCS#8 algorithm")
            if _parse_oid(alg_items[0][1]) != _RSA_OID:
                raise DerError("unsupported private key algorithm")
            return _parse_pkcs1_private(items[2][1])
        raise DerError("unsupported private key PEM type")
    der = _decode_bare_base64(text)
    try:
        return _parse_pkcs1_private(der)
    except DerError:
        tag, pkcs8_value = _parse_der_root(der)
        if tag == 0x30:
            items = _parse_sequence(pkcs8_value)
            if len(items) >= 3 and items[2][0] == 0x04:
                return _parse_pkcs1_private(items[2][1])
        raise DerError("invalid private key") from None


def _digest_info_prefix(hash_name: str) -> bytes:
    key = hash_name.lower().replace("-", "")
    if key not in _DIGEST_INFO_PREFIXES:
        raise ValueError(f"unsupported hash algorithm: {hash_name}")
    return _DIGEST_INFO_PREFIXES[key]


def rsa_pkcs1v15_encoded_message(
    key_size: int, hash_name: str, data: bytes
) -> bytes:
    digest_info = _digest_info_prefix(hash_name) + hashlib.new(
        hash_name.lower().replace("-", ""), data
    ).digest()
    padding_len = key_size - len(digest_info) - 3
    if padding_len < 8:
        raise ValueError("RSA key too small for PKCS#1 v1.5")
    return b"\x00\x01" + b"\xff" * padding_len + b"\x00" + digest_info


def rsa_sign_pkcs1v15(private_key: RsaPrivateKey, hash_name: str, data: bytes) -> bytes:
    key_size = (private_key.n.bit_length() + 7) // 8
    encoded = rsa_pkcs1v15_encoded_message(key_size, hash_name, data)
    message_int = int.from_bytes(encoded, "big")
    if message_int >= private_key.n:
        raise ValueError("message representative out of range")
    signature_int = pow(message_int, private_key.d, private_key.n)
    return signature_int.to_bytes(key_size, "big")


def rsa_verify_pkcs1v15(
    public_key: RsaPublicKey, hash_name: str, data: bytes, signature: bytes
) -> bool:
    n = public_key.n
    e = public_key.e
    if not isinstance(n, int) or not isinstance(e, int) or n <= 0 or e <= 1:
        return False
    key_size = (n.bit_length() + 7) // 8
    if key_size <= 0 or len(signature) != key_size:
        return False
    signature_int = int.from_bytes(signature, "big")
    if signature_int >= n:
        return False
    try:
        expected = rsa_pkcs1v15_encoded_message(key_size, hash_name, data)
    except ValueError:
        return False
    actual = pow(signature_int, e, n).to_bytes(key_size, "big")
    return hmac.compare_digest(actual, expected)


def rsa_verify_rs256_raw(n: int, e: int, signing_input: bytes, signature: bytes) -> bool:
    return rsa_verify_pkcs1v15(RsaPublicKey(n=n, e=e), "sha256", signing_input, signature)


def _xor_bytes(left: bytes, right: bytes) -> bytes:
    return bytes(a ^ b for a, b in zip(left, right))


def _mgf1(seed: bytes, length: int, hash_name: str = "sha1") -> bytes:
    output = bytearray()
    counter = 0
    while len(output) < length:
        output.extend(
            hashlib.new(hash_name, seed + counter.to_bytes(4, "big")).digest()
        )
        counter += 1
    return bytes(output[:length])


def rsa_oaep_sha1_encrypt(
    public_key: RsaPublicKey,
    message: bytes,
    *,
    seed: Optional[bytes] = None,
    label: bytes = b"",
) -> bytes:
    hash_name = "sha1"
    h_len = 20
    key_size = (public_key.n.bit_length() + 7) // 8
    if len(message) > key_size - 2 * h_len - 2:
        raise ValueError("message too long for RSA-OAEP")
    l_hash = hashlib.new(hash_name, label).digest()
    ps = b"\x00" * (key_size - len(message) - 2 * h_len - 2)
    db = l_hash + ps + b"\x01" + message
    seed_bytes = seed if seed is not None else secrets.token_bytes(h_len)
    if len(seed_bytes) != h_len:
        raise ValueError("invalid OAEP seed length")
    db_mask = _mgf1(seed_bytes, key_size - h_len - 1, hash_name)
    masked_db = _xor_bytes(db, db_mask)
    seed_mask = _mgf1(masked_db, h_len, hash_name)
    masked_seed = _xor_bytes(seed_bytes, seed_mask)
    encoded = b"\x00" + masked_seed + masked_db
    message_int = int.from_bytes(encoded, "big")
    if message_int >= public_key.n:
        raise ValueError("message representative out of range")
    cipher_int = pow(message_int, public_key.e, public_key.n)
    return cipher_int.to_bytes(key_size, "big")


def rsa_oaep_sha1_decrypt(
    private_key: RsaPrivateKey,
    ciphertext: bytes,
    *,
    label: bytes = b"",
) -> bytes:
    hash_name = "sha1"
    h_len = 20
    n = private_key.n
    key_size = (n.bit_length() + 7) // 8
    if len(ciphertext) != key_size:
        raise ValueError("invalid RSA-OAEP ciphertext length")
    cipher_int = int.from_bytes(ciphertext, "big")
    if cipher_int >= n:
        raise ValueError("ciphertext representative out of range")
    encoded = pow(cipher_int, private_key.d, n).to_bytes(key_size, "big")
    if len(encoded) < 2 * h_len + 2 or encoded[0] != 0:
        raise ValueError("decryption error")
    masked_seed = encoded[1 : 1 + h_len]
    masked_db = encoded[1 + h_len :]
    seed_mask = _mgf1(masked_db, h_len, hash_name)
    seed = _xor_bytes(masked_seed, seed_mask)
    db_mask = _mgf1(seed, key_size - h_len - 1, hash_name)
    db = _xor_bytes(masked_db, db_mask)
    l_hash = hashlib.new(hash_name, label).digest()
    if not hmac.compare_digest(db[:h_len], l_hash):
        raise ValueError("decryption error")
    index = h_len
    while index < len(db):
        byte = db[index]
        if byte == 0x00:
            index += 1
            continue
        if byte == 0x01:
            return db[index + 1 :]
        raise ValueError("decryption error")
    raise ValueError("decryption error")
