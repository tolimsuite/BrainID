#!/usr/bin/env bash
set -euo pipefail

for port in 1990 1898 1989 1988; do
  if ! curl -fsS --max-time 5 "http://127.0.0.1:${port}/actuator/health/readiness" >/dev/null; then
    echo "127.0.0.1:${port} is not ready" >&2
    exit 1
  fi
done

curl -fsS -o /dev/null http://127.0.0.1:8080/healthz
