#!/usr/bin/env bash
set -euo pipefail

for port in 1898 1989 1988 1990; do
  if ! (exec 3<>"/dev/tcp/127.0.0.1/${port}") 2>/dev/null; then
    echo "127.0.0.1:${port} is not accepting connections" >&2
    exit 1
  fi
done

curl -fsS -o /dev/null http://127.0.0.1:8080/healthz
