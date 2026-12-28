"""Pure-Python AES-256 block cipher and CBC + PKCS#7 helpers."""

from __future__ import annotations

import secrets
from typing import List, Sequence


def _gf_mul(a: int, b: int) -> int:
    product = 0
    for _ in range(8):
        if b & 1:
            product ^= a
        high = a & 0x80
        a = (a << 1) & 0xFF
        if high:
            a ^= 0x1B
        b >>= 1
    return product


def _gf_inv(a: int) -> int:
    if a == 0:
        return 0
    result = 1
    base = a
    exponent = 254
    while exponent:
        if exponent & 1:
            result = _gf_mul(result, base)
        base = _gf_mul(base, base)
        exponent >>= 1
    return result


def _rotl8(value: int, bits: int) -> int:
    return ((value << bits) | (value >> (8 - bits))) & 0xFF


def _build_sbox() -> List[int]:
    table = []
    for value in range(256):
        inv = _gf_inv(value)
        s = (
            inv
            ^ _rotl8(inv, 1)
            ^ _rotl8(inv, 2)
            ^ _rotl8(inv, 3)
            ^ _rotl8(inv, 4)
            ^ 0x63
        )
        table.append(s)
    return table


_SBOX = _build_sbox()
_INV_SBOX = [0] * 256
for _i, _v in enumerate(_SBOX):
    _INV_SBOX[_v] = _i

_MUL2 = [_gf_mul(x, 2) for x in range(256)]
_MUL3 = [_gf_mul(x, 3) for x in range(256)]
_MUL9 = [_gf_mul(x, 9) for x in range(256)]
_MUL11 = [_gf_mul(x, 11) for x in range(256)]
_MUL13 = [_gf_mul(x, 13) for x in range(256)]
_MUL14 = [_gf_mul(x, 14) for x in range(256)]

_RCON = [0x00, 0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40]


def _expand_key_256(key: bytes) -> List[List[int]]:
    if len(key) != 32:
        raise ValueError("AES-256 requires a 32-byte key")
    words: List[List[int]] = [list(key[i : i + 4]) for i in range(0, 32, 4)]
    total_words = 4 * 15  # 15 round keys of 4 words
    for i in range(8, total_words):
        temp = list(words[i - 1])
        if i % 8 == 0:
            temp = temp[1:] + temp[:1]
            temp = [_SBOX[b] for b in temp]
            temp[0] ^= _RCON[i // 8]
        elif i % 8 == 4:
            temp = [_SBOX[b] for b in temp]
        words.append([words[i - 8][j] ^ temp[j] for j in range(4)])
    round_keys: List[List[int]] = []
    for round_index in range(15):
        key_bytes: List[int] = []
        for word in words[round_index * 4 : round_index * 4 + 4]:
            key_bytes.extend(word)
        round_keys.append(key_bytes)
    return round_keys


def _add_round_key(state: List[int], round_key: Sequence[int]) -> None:
    for i in range(16):
        state[i] ^= round_key[i]


def _sub_bytes(state: List[int], inverse: bool = False) -> None:
    table = _INV_SBOX if inverse else _SBOX
    for i in range(16):
        state[i] = table[state[i]]


def _shift_rows(state: List[int], inverse: bool = False) -> None:
    result = list(state)
    for row in range(4):
        for col in range(4):
            source_col = (col + row) % 4 if not inverse else (col - row) % 4
            result[row + 4 * col] = state[row + 4 * source_col]
    state[:] = result


def _mix_columns(state: List[int], inverse: bool = False) -> None:
    for col in range(4):
        base = 4 * col
        s0, s1, s2, s3 = state[base : base + 4]
        if not inverse:
            state[base] = _MUL2[s0] ^ _MUL3[s1] ^ s2 ^ s3
            state[base + 1] = s0 ^ _MUL2[s1] ^ _MUL3[s2] ^ s3
            state[base + 2] = s0 ^ s1 ^ _MUL2[s2] ^ _MUL3[s3]
            state[base + 3] = _MUL3[s0] ^ s1 ^ s2 ^ _MUL2[s3]
        else:
            state[base] = _MUL14[s0] ^ _MUL11[s1] ^ _MUL13[s2] ^ _MUL9[s3]
            state[base + 1] = _MUL9[s0] ^ _MUL14[s1] ^ _MUL11[s2] ^ _MUL13[s3]
            state[base + 2] = _MUL13[s0] ^ _MUL9[s1] ^ _MUL14[s2] ^ _MUL11[s3]
            state[base + 3] = _MUL11[s0] ^ _MUL13[s1] ^ _MUL9[s2] ^ _MUL14[s3]


def _encrypt_block(block: bytes, round_keys: List[List[int]]) -> bytes:
    if len(block) != 16:
        raise ValueError("AES block must be 16 bytes")
    state = list(block)
    _add_round_key(state, round_keys[0])
    for round_index in range(1, 14):
        _sub_bytes(state)
        _shift_rows(state)
        _mix_columns(state)
        _add_round_key(state, round_keys[round_index])
    _sub_bytes(state)
    _shift_rows(state)
    _add_round_key(state, round_keys[14])
    return bytes(state)


def _decrypt_block(block: bytes, round_keys: List[List[int]]) -> bytes:
    if len(block) != 16:
        raise ValueError("AES block must be 16 bytes")
    state = list(block)
    _add_round_key(state, round_keys[14])
    for round_index in range(13, 0, -1):
        _shift_rows(state, inverse=True)
        _sub_bytes(state, inverse=True)
        _add_round_key(state, round_keys[round_index])
        _mix_columns(state, inverse=True)
    _shift_rows(state, inverse=True)
    _sub_bytes(state, inverse=True)
    _add_round_key(state, round_keys[0])
    return bytes(state)


def aes256_encrypt_block(key: bytes, block: bytes) -> bytes:
    return _encrypt_block(block, _expand_key_256(key))


def aes256_decrypt_block(key: bytes, block: bytes) -> bytes:
    return _decrypt_block(block, _expand_key_256(key))


def pkcs7_pad(data: bytes, block_size: int = 16) -> bytes:
    pad_len = block_size - (len(data) % block_size)
    if pad_len == 0:
        pad_len = block_size
    return data + bytes([pad_len]) * pad_len


def pkcs7_unpad(data: bytes, block_size: int = 16) -> bytes:
    if not data or len(data) % block_size != 0:
        raise ValueError("invalid PKCS#7 padded data")
    pad_len = data[-1]
    if pad_len < 1 or pad_len > block_size:
        raise ValueError("invalid PKCS#7 padding")
    if any(byte != pad_len for byte in data[-pad_len:]):
        raise ValueError("invalid PKCS#7 padding")
    return data[:-pad_len]


def aes256_cbc_encrypt(key: bytes, iv: bytes, plaintext: bytes) -> bytes:
    if len(key) != 32:
        raise ValueError("AES-256 requires a 32-byte key")
    if len(iv) != 16:
        raise ValueError("AES-CBC requires a 16-byte IV")
    round_keys = _expand_key_256(key)
    padded = pkcs7_pad(plaintext)
    previous = iv
    output = bytearray()
    for offset in range(0, len(padded), 16):
        block = bytes(a ^ b for a, b in zip(padded[offset : offset + 16], previous))
        encrypted = _encrypt_block(block, round_keys)
        output.extend(encrypted)
        previous = encrypted
    return bytes(output)


def aes256_cbc_decrypt(key: bytes, iv: bytes, ciphertext: bytes) -> bytes:
    if len(key) != 32:
        raise ValueError("AES-256 requires a 32-byte key")
    if len(iv) != 16:
        raise ValueError("AES-CBC requires a 16-byte IV")
    if not ciphertext or len(ciphertext) % 16 != 0:
        raise ValueError("invalid AES-CBC ciphertext length")
    round_keys = _expand_key_256(key)
    previous = iv
    output = bytearray()
    for offset in range(0, len(ciphertext), 16):
        block = ciphertext[offset : offset + 16]
        decrypted = _decrypt_block(block, round_keys)
        output.extend(a ^ b for a, b in zip(decrypted, previous))
        previous = block
    return pkcs7_unpad(bytes(output))


def aes256_cbc_pkcs7_encrypt(key: bytes, iv: bytes, plaintext: bytes) -> bytes:
    """Alias matching the SDK contract naming."""
    return aes256_cbc_encrypt(key, iv, plaintext)


def aes256_cbc_pkcs7_decrypt(key: bytes, iv: bytes, ciphertext: bytes) -> bytes:
    """Alias matching the SDK contract naming."""
    return aes256_cbc_decrypt(key, iv, ciphertext)


def random_aes_key() -> bytes:
    return secrets.token_bytes(32)


def random_iv() -> bytes:
    return secrets.token_bytes(16)
