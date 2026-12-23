#!/usr/bin/env python3
"""Seed the authenticated auth session and internal JWK used by the auth replay cases."""
import json
import os
import socket

REDIS_HOST = os.environ.get("REDIS_HOST", "127.0.0.1")
REDIS_PORT = int(os.environ.get("REDIS_PORT", "6379"))
REDIS_DB = int(os.environ.get("REDIS_DB", "9"))
SESSION_ID = "290bd8c7-13e7-4f1a-bc5b-6e5c84bc5737"
SESSION_KEY = f"brainid:auth:session:sessions:{SESSION_ID}"
INTERNAL_JWK_KEY = "brainid:brainid:oidc:internal:jwk"
HERE = os.path.dirname(os.path.abspath(__file__))


def encode(*args):
    out = [f"*{len(args)}\r\n".encode()]
    for arg in args:
        data = arg.encode() if isinstance(arg, str) else arg
        out.append(f"${len(data)}\r\n".encode() + data + b"\r\n")
    return b"".join(out)


def main():
    document = {
        "attributes": {
            "brainid.auth.authentication": {
                "authenticated": True,
                "needChangePassword": False,
            }
        }
    }
    payload = json.dumps(document, ensure_ascii=False, separators=(",", ":"))
    sock = socket.create_connection((REDIS_HOST, REDIS_PORT), timeout=5)
    reader = sock.makefile("rb")

    def call(*args):
        sock.sendall(encode(*args))
        line = reader.readline()
        if line.startswith(b"-"):
            raise SystemExit(f"redis error: {line.decode(errors='replace').strip()}")
        return line

    call("SELECT", str(REDIS_DB))
    with open(os.path.join(HERE, "replay-internal-jwk.json"), encoding="utf-8") as source:
        call("SET", INTERNAL_JWK_KEY, source.read().strip())
    call("SET", SESSION_KEY, payload, "EX", "86400")
    print(f"seeded {SESSION_KEY} and {INTERNAL_JWK_KEY}")


if __name__ == "__main__":
    main()
