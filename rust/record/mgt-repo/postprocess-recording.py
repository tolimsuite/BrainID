#!/usr/bin/env python3
"""Normalise the freshly recorded mgt HTTP cases for deterministic replay.

The Java recorder only wildcards values that differed between its two passes.
For deterministic replay we additionally loosen wall-clock timestamps (except the
fixed 2026-01-01 seed timestamps), generated UUIDs that happened to share a
timestamp prefix between both passes, and the Visit-Id cookie Expires attribute.
"""

import glob
import os
import re

ROOT = os.path.dirname(os.path.abspath(__file__))
HTTP = os.path.join(ROOT, "rust", "app-cases", "http")


def main() -> None:
    for path in glob.glob(os.path.join(HTTP, "*.toml")):
        text = open(path).read()
        patched = re.sub(r"Expires=[^;]+ GMT", "Expires=[..] GMT", text)
        lines = []
        for line in patched.splitlines(keepends=True):
            if line.startswith("set-cookie ="):
                line = re.sub(r"(__Host-Csrf-Cookie-9gw1t3s3|Visit-Id-o8x5anc1)=[^;]+", r"\1=[..]", line)
            lines.append(line)
        patched = "".join(lines)
        if patched != text:
            open(path, "w").write(patched)

    timestamp = re.compile(r'"20\d\d-\d\d-\d\d[T ][^"]*"')
    partial_uuid = re.compile(
        r'"[0-9a-f]{8}-[0-9a-f]{4}-\[\.\.\][^"\n]*"?'
    )
    for path in glob.glob(os.path.join(HTTP, "*.body")):
        text = open(path).read()
        patched = timestamp.sub(
            lambda match: match.group(0)
            if match.group(0) == '"2026-01-01T00:00:00"'
            else '"[..]"',
            text,
        )
        patched = partial_uuid.sub('"[..]"', patched)
        if patched != text:
            open(path, "w").write(patched)


if __name__ == "__main__":
    main()
