#!/usr/bin/env python3
"""Seed the UC parsonbyte session hashes used by the authenticated uc recordings."""
import json
import os
import socket
import time

REDIS_HOST = os.environ.get("REDIS_HOST", "127.0.0.1")
REDIS_PORT = int(os.environ.get("REDIS_PORT", "6379"))
REDIS_DB = int(os.environ.get("REDIS_DB", "9"))
SESSION_NAMESPACE = "brainid:session"
USERNAME = "parsonbyte"
SESSION_ID = "0b7a5d92-4a56-4f7c-8d19-3e6a2c9f1b44"
OTHER_SESSION_ID = "d1e6f6c8-3f21-4d5e-bb0e-2c7a9b5d6e77"
PRINCIPAL_INDEX_KEY = (
    f"{SESSION_NAMESPACE}:index:"
    "org.springframework.session.FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME:"
    f"{USERNAME}"
)
OTHER_LAST_ACCESSED_TIME = 1797816600000
OTHER_MAX_INACTIVE_INTERVAL = 315360000

HERE = os.path.dirname(os.path.abspath(__file__))


def encode(*args):
    out = [f"*{len(args)}\r\n".encode()]
    for arg in args:
        data = arg.encode() if isinstance(arg, str) else arg
        out.append(f"${len(data)}\r\n".encode() + data + b"\r\n")
    return b"".join(out)


def main():
    with open(os.path.join(HERE, "uc_security_context.json"), encoding="utf-8") as f:
        context = json.dumps(json.load(f), ensure_ascii=False, separators=(",", ":"))
    now_ms = int(time.time() * 1000)
    sock = socket.create_connection((REDIS_HOST, REDIS_PORT), timeout=5)
    reader = sock.makefile("rb")

    def call(*args):
        sock.sendall(encode(*args))
        line = reader.readline()
        if line.startswith(b"-"):
            raise SystemExit(f"redis error: {line.decode(errors='replace').strip()}")
        return line

    call("SELECT", str(REDIS_DB))
    call(
        "HSET",
        f"{SESSION_NAMESPACE}:sessions:{SESSION_ID}",
        "sessionAttr:SPRING_SECURITY_CONTEXT",
        context,
        "maxInactiveInterval",
        "1800",
        "lastAccessedTime",
        str(now_ms),
        "creationTime",
        str(now_ms - 1000),
    )
    call("EXPIRE", f"{SESSION_NAMESPACE}:sessions:{SESSION_ID}", "86400")
    call(
        "HSET",
        f"{SESSION_NAMESPACE}:sessions:{OTHER_SESSION_ID}",
        "sessionAttr:SPRING_SECURITY_CONTEXT",
        context,
        "maxInactiveInterval",
        str(OTHER_MAX_INACTIVE_INTERVAL),
        "lastAccessedTime",
        str(OTHER_LAST_ACCESSED_TIME),
        "creationTime",
        str(OTHER_LAST_ACCESSED_TIME - 1000),
    )
    call("EXPIRE", f"{SESSION_NAMESPACE}:sessions:{OTHER_SESSION_ID}", "86400")
    call("DEL", PRINCIPAL_INDEX_KEY)
    call("SADD", PRINCIPAL_INDEX_KEY, json.dumps(SESSION_ID), json.dumps(OTHER_SESSION_ID))
    call("EXPIRE", PRINCIPAL_INDEX_KEY, "86400")
    print(f"seeded {SESSION_NAMESPACE}:sessions:{SESSION_ID} and session index for {USERNAME}")


if __name__ == "__main__":
    main()
