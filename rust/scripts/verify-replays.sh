#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT"
export PATH="$HOME/.cargo/bin:$PATH"
cargo build -p brainid-auth -p brainid-uc -p brainid-mgt -p brainid-open-api
export SERVER_SERVLET_SESSION_COOKIE_SECURE=false
export SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax
# Background maintenance ticks must not change replay fixtures between recorded cases.
export BRAINID_SCHEDULER_ENABLED=false
export BRAINID_SERVER_AUTHPUBLICBASEURL="${BRAINID_SERVER_AUTHPUBLICBASEURL:-http://localhost:1990}"
export BRAINID_AUTH_UC_CLIENT_SECRET="${BRAINID_AUTH_UC_CLIENT_SECRET:-changemechangeme}"
export BRAINID_AUTH_MGT_CLIENT_SECRET="${BRAINID_AUTH_MGT_CLIENT_SECRET:-changemechangeme}"
python3 "$ROOT/rust/app-cases/seed-auth-session.py"
rust-anything app replay . --build "$ROOT/target/debug/brainid-auth"
python3 "$ROOT/rust/record/uc-repo/seed-uc-session.py"
rust-anything app replay rust/record/uc-repo --build "$ROOT/target/debug/brainid-uc"
python3 "$ROOT/rust/record/mgt-repo/seed-admin-session.py"
BRAINID_SERVER_UCPUBLICBASEURL="${BRAINID_SERVER_UCPUBLICBASEURL:-http://localhost:1989}" \
  BRAINID_SERVER_MGTPUBLICBASEURL="${BRAINID_SERVER_MGTPUBLICBASEURL:-http://localhost:1898}" \
  rust-anything app replay rust/record/mgt-repo --build "$ROOT/target/debug/brainid-mgt"
# The mgt flow recordings mutate rows (profile, users, orgs, settings); remove the flow
# fixtures again (cleanup-only, no re-seeding) so the next verify-replays run sees the
# pristine pre-round-11 baseline that the auth/uc recordings expect.
MGT_DB_RESET_CLEAN_ONLY=1 sh "$ROOT/rust/record/mgt-repo/db-reset-flow.sh"
rust-anything app replay rust/record/openapi-repo --build "$ROOT/target/debug/brainid-open-api"
