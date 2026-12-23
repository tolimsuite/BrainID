#!/usr/bin/env bash
# Run the brainid-web Playwright smoke suite against the deployed Rust stack.
# Defaults: mgt.localhost:8080 / uc.localhost:8080 (the compose nginx).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT/brainid-web"
export BRAINID_E2E_MGT_URL="${BRAINID_E2E_MGT_URL:-http://mgt.localhost:8080}"
export BRAINID_E2E_UC_URL="${BRAINID_E2E_UC_URL:-http://uc.localhost:8080}"
export BRAINID_E2E_BROWSER_CHANNEL="${BRAINID_E2E_BROWSER_CHANNEL:-chrome}"
: "${BRAINID_E2E_ADMIN_PASSWORD:?set BRAINID_E2E_ADMIN_PASSWORD}"
: "${BRAINID_E2E_TARGET_PASSWORD:?set BRAINID_E2E_TARGET_PASSWORD}"
bun run --filter @brainid/e2e test:e2e
