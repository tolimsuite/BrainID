#!/usr/bin/env bash
# Full Rust-side verification: format, lint, and tests.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
export PATH="$HOME/.cargo/bin:$PATH"
echo "== cargo fmt --all --check"
cargo fmt --all --check
echo "== cargo clippy --workspace --all-targets -- -D warnings"
cargo clippy --workspace --all-targets -- -D warnings
echo "== cargo test --workspace"
cargo test --workspace
echo "== deploy/config regression tests"
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s scripts/tests -p 'test_*.py'
echo "== brainid-auth HTTP contract smoke (live PostgreSQL + Redis)"
BRAINID_HTTP_SMOKE=1 cargo test -p brainid-auth --test http_contract
echo "== all Rust-side verification passed"
