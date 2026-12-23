#!/usr/bin/env bash
# Full Rust-side verification: format, lint, tests, recorded HTTP replays.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT"
export PATH="$HOME/.cargo/bin:$PATH"
echo "== cargo fmt --all --check"
cargo fmt --all --check
echo "== cargo clippy --workspace --all-targets -- -D warnings"
cargo clippy --workspace --all-targets -- -D warnings
echo "== cargo test --workspace"
cargo test --workspace
echo "== rust-anything app replay (auth, uc, mgt, openapi)"
bash rust/scripts/verify-replays.sh
echo "== all Rust-side verification passed"
