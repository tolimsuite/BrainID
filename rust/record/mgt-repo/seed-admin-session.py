#!/usr/bin/env python3
"""Seed the mgt admin session hash that the 17 authenticated recorded cases replay against."""
import json
import os
import socket
import time

REDIS_HOST = os.environ.get("REDIS_HOST", "127.0.0.1")
REDIS_PORT = int(os.environ.get("REDIS_PORT", "6379"))
REDIS_DB = int(os.environ.get("REDIS_DB", "9"))
SESSION_ID = "3a231a14-0365-4251-b23f-73b1bae7c172"
SESSION_KEY = f"brainid:mgt:session:sessions:{SESSION_ID}"

HERE = os.path.dirname(os.path.abspath(__file__))


def encode(*args):
    out = [f"*{len(args)}\r\n".encode()]
    for arg in args:
        data = arg.encode() if isinstance(arg, str) else arg
        out.append(f"${len(data)}\r\n".encode() + data + b"\r\n")
    return b"".join(out)


def main():
    with open(os.path.join(HERE, "admin_security_context.json"), encoding="utf-8") as f:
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
        SESSION_KEY,
        "sessionAttr:SPRING_SECURITY_CONTEXT",
        context,
        "maxInactiveInterval",
        "1800",
        "lastAccessedTime",
        str(now_ms),
        "creationTime",
        str(now_ms - 1000),
    )
    call("EXPIRE", SESSION_KEY, "86400")
    print(f"seeded {SESSION_KEY}")


if __name__ == "__main__":
    main()
