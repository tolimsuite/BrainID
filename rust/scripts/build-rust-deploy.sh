#!/usr/bin/env bash
set -euo pipefail
# Build the Rust BrainID deployment image from prebuilt artifacts.
#
# 1. builds the shared Debian runtime image from Dockerfile (--target runtime),
# 2. builds the three brainid-web SPAs (if their dist/ is missing),
# 3. compiles the four Rust apps for Linux inside the rust:1.95-bookworm image
#    (a host macOS cargo build is Mach-O and cannot run in the Linux runtime image),
# 4. stages artifacts under rust/deploy/artifacts/,
# 5. packages them on the runtime image with Dockerfile.rust.
#
# The rust compile mounts the host cargo registry read-only for offline use.
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT"
ART="$ROOT/rust/deploy/artifacts"
IMAGE="${BRAINID_RUST_IMAGE:-brainid-rust:local}"
RUST_IMAGE="${BRAINID_RUST_BUILDER_IMAGE:-rust:1.95-bookworm}"
CARGO_REGISTRY="${CARGO_REGISTRY:-$HOME/.cargo/registry}"
RUNTIME_IMAGE="${BRAINID_RUST_RUNTIME_IMAGE:-brainid-rust-runtime:local}"

if [ ! -d brainid-web/apps/auth/dist ]; then
  echo '== building brainid-web apps'
  (cd brainid-web && bun install --frozen-lockfile \
    && bun run --filter @brainid/uc build \
    && bun run --filter @brainid/mgt build \
    && bun run --filter @brainid/auth build)
fi

echo '== building shared runtime base from Dockerfile'
docker build -f Dockerfile --target runtime -t "$RUNTIME_IMAGE" "$ROOT"

echo '== Linux release build in the rust image'
docker run --rm \
  -v "$ROOT":/src \
  -v "$CARGO_REGISTRY":/usr/local/cargo/registry:ro \
  -e CARGO_NET_OFFLINE=true \
  -e RUSTUP_TOOLCHAIN=1.95.0 \
  -e CARGO_TARGET_DIR=/src/target-linux \
  -w /src \
  "$RUST_IMAGE" \
  cargo build --locked --release -p brainid-auth -p brainid-uc -p brainid-mgt -p brainid-open-api

rm -rf "$ART"
mkdir -p "$ART/bin" "$ART/frontends/auth" "$ART/frontends/uc" "$ART/frontends/mgt"
cp target-linux/release/brainid-auth target-linux/release/brainid-uc \
   target-linux/release/brainid-mgt target-linux/release/brainid-open-api "$ART/bin/"
for app in auth uc mgt; do
  cp -R "brainid-web/apps/$app/dist/." "$ART/frontends/$app/"
done

echo "== docker build -f Dockerfile.rust -t $IMAGE ."
docker build -f Dockerfile.rust --build-arg "RUNTIME_IMAGE=$RUNTIME_IMAGE" -t "$IMAGE" "$ROOT"
echo "built $IMAGE"
