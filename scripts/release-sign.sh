#!/usr/bin/env bash
# Local release tooling for BrainID container images.
#
# CI never logs in to or publishes to a container registry. After the maintainer builds and
# pushes the multi-arch image from the release commit, this script generates a release
# manifest (commit, tag, OCI index/platform digests, binary SHA-256 values and SBOM digest),
# signs the image digest and manifest with cosign (key-based or keyless) and verifies both.
#
# It writes artifacts under out/release/<oci-version>/ (ignored by git) by default. Do not commit
# generated manifests, signatures, keys or SBOM files.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
COMMAND=all
VERSION=
IMAGE_REPO=ccr.ccs.tencentyun.com/tolim/brainid
COMMIT=
OUTPUT_DIR=
COSIGN_KEY="${COSIGN_KEY:-}"
COSIGN_PUBKEY="${COSIGN_PUBKEY:-}"
KEYLESS=false
BINARIES_DIR=
SBOM_FILE=
SKIP_SBOM=false
INDEX_DIGEST=
AMD64_DIGEST=
ARM64_DIGEST=
ALLOW_DIRTY=false

usage() {
  cat <<'EOF'
Usage: scripts/release-sign.sh [manifest|sign|verify|all] [options]

Commands:
  manifest   Generate release-manifest.json and the CycloneDX SBOM (default when omitted: all)
  sign       Sign the image index digest and the manifest with cosign, then verify both
  verify     Verify existing image and manifest signatures
  all        manifest + sign + verify (default)

Options:
  --version <version>       Release version in MAJOR.MINOR.BUILD.PATCH+RYYYY form
                            (default: first line of VERSIONS)
  --image <repository>      Image repository (default: ccr.ccs.tencentyun.com/tolim/brainid)
  --commit <sha>            Release commit (default: git rev-parse HEAD)
  --output-dir <dir>        Artifact directory (default: out/release/<oci-version>)
  --binaries-dir <dir>      Directory containing the four brainid-* binaries to hash
  --sbom-file <file>        Use an existing CycloneDX SBOM instead of generating one
  --skip-sbom               Do not generate an SBOM (testing/manifest-only use)
  --cosign-key <key>        cosign private key for key-based signing/verification
  --cosign-pubkey <key>     cosign public key (default: <private key without .key>.pub)
  --keyless                 Use keyless cosign (requires COSIGN_CERTIFICATE_IDENTITY and
                            COSIGN_CERTIFICATE_OIDC_ISSUER for verification)
  --index-digest <digest>   Override OCI index digest (skips docker imagetools lookup)
  --amd64-digest <digest>   Override linux/amd64 image digest
  --arm64-digest <digest>   Override linux/arm64 image digest
  --allow-dirty             Allow signing from a dirty git working tree (not for releases)
  -h, --help                Show this help

Environment:
  COSIGN_KEY, COSIGN_PUBKEY, COSIGN_CERTIFICATE_IDENTITY, COSIGN_CERTIFICATE_OIDC_ISSUER
EOF
}

fail() {
  printf 'release-sign: %s\n' "$*" >&2
  exit 1
}

while [ $# -gt 0 ]; do
  case "$1" in
    manifest | sign | verify | all)
      COMMAND="$1"
      shift
      ;;
    --version)
      VERSION="${2:?--version requires a value}"
      shift 2
      ;;
    --image)
      IMAGE_REPO="${2:?--image requires a value}"
      shift 2
      ;;
    --commit)
      COMMIT="${2:?--commit requires a value}"
      shift 2
      ;;
    --output-dir)
      OUTPUT_DIR="${2:?--output-dir requires a value}"
      shift 2
      ;;
    --binaries-dir)
      BINARIES_DIR="${2:?--binaries-dir requires a value}"
      shift 2
      ;;
    --sbom-file)
      SBOM_FILE="${2:?--sbom-file requires a value}"
      shift 2
      ;;
    --skip-sbom)
      SKIP_SBOM=true
      shift
      ;;
    --cosign-key)
      COSIGN_KEY="${2:?--cosign-key requires a value}"
      shift 2
      ;;
    --cosign-pubkey)
      COSIGN_PUBKEY="${2:?--cosign-pubkey requires a value}"
      shift 2
      ;;
    --keyless)
      KEYLESS=true
      shift
      ;;
    --index-digest)
      INDEX_DIGEST="${2:?--index-digest requires a value}"
      shift 2
      ;;
    --amd64-digest)
      AMD64_DIGEST="${2:?--amd64-digest requires a value}"
      shift 2
      ;;
    --arm64-digest)
      ARM64_DIGEST="${2:?--arm64-digest requires a value}"
      shift 2
      ;;
    --allow-dirty)
      ALLOW_DIRTY=true
      shift
      ;;
    -h | --help | help)
      usage
      exit 0
      ;;
    *)
      usage >&2
      fail "unknown argument: $1"
      ;;
  esac
done

if [ -z "$VERSION" ]; then
  VERSION="$(sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//' "$ROOT/VERSIONS" | head -n 1)"
fi
[ -n "$VERSION" ] || fail "no version found in VERSIONS; pass --version"
if ! [[ "$VERSION" =~ ^([0-9]+\.[0-9]+\.[0-9]+\.[0-9]+)\+R([0-9]{4})$ ]]; then
  fail "version must use MAJOR.MINOR.BUILD.PATCH+RYYYY: $VERSION"
fi
OCI_VERSION="${BASH_REMATCH[1]}-R${BASH_REMATCH[2]}"
if [ -z "$COMMIT" ]; then
  COMMIT="$(git -C "$ROOT" rev-parse HEAD)"
fi
if [ -z "$OUTPUT_DIR" ]; then
  OUTPUT_DIR="$ROOT/out/release/$OCI_VERSION"
fi
mkdir -p "$OUTPUT_DIR"

require_cmd() {
  command -v "$1" >/dev/null 2>&1 || fail "required command not found: $1"
}

resolve_digests() {
  INDEX_DIGEST="${INDEX_DIGEST:-}"
  AMD64_DIGEST="${AMD64_DIGEST:-}"
  ARM64_DIGEST="${ARM64_DIGEST:-}"
  if [ -n "$INDEX_DIGEST" ] && [ -n "$AMD64_DIGEST" ] && [ -n "$ARM64_DIGEST" ]; then
    return
  fi
  require_cmd docker
  local reference="${IMAGE_REPO}:${OCI_VERSION}"
  if [ -z "$INDEX_DIGEST" ]; then
    INDEX_DIGEST="$(docker buildx imagetools inspect "$reference" --format '{{.Manifest.Digest}}')"
  fi
  if [ -z "$AMD64_DIGEST" ] || [ -z "$ARM64_DIGEST" ]; then
    local raw
    raw="$(docker buildx imagetools inspect "$reference" --raw)"
    local resolved
    resolved="$(printf '%s' "$raw" | python3 -c '
import json, sys

index = json.load(sys.stdin)
manifests = index.get("manifests")
if not isinstance(manifests, list):
    raise SystemExit("expected a multi-arch OCI image index")
digests = {}
for manifest in manifests:
    platform = manifest.get("platform", {})
    key = "{}/{}".format(platform.get("os", ""), platform.get("architecture", ""))
    if key in ("linux/amd64", "linux/arm64"):
        digests[key] = manifest.get("digest", "")
amd64 = digests.get("linux/amd64", "")
arm64 = digests.get("linux/arm64", "")
if not amd64 or not arm64:
    raise SystemExit("OCI index must contain linux/amd64 and linux/arm64 children")
print(amd64)
print(arm64)
')"
    if [ -z "$AMD64_DIGEST" ]; then
      AMD64_DIGEST="$(printf '%s\n' "$resolved" | sed -n '1p')"
    fi
    if [ -z "$ARM64_DIGEST" ]; then
      ARM64_DIGEST="$(printf '%s\n' "$resolved" | sed -n '2p')"
    fi
  fi
  [ -n "$INDEX_DIGEST" ] || fail "could not resolve OCI index digest for $reference"
  [ -n "$AMD64_DIGEST" ] || fail "could not resolve linux/amd64 digest; pass --amd64-digest"
  [ -n "$ARM64_DIGEST" ] || fail "could not resolve linux/arm64 digest; pass --arm64-digest"
}

CLEANUP_DIR=
CLEANUP_CONTAINER=
cleanup() {
  if [ -n "$CLEANUP_CONTAINER" ]; then
    docker rm -f "$CLEANUP_CONTAINER" >/dev/null 2>&1 || true
  fi
  if [ -n "$CLEANUP_DIR" ]; then
    rm -rf "$CLEANUP_DIR"
  fi
}
trap cleanup EXIT

prepare_binaries() {
  if [ -z "$BINARIES_DIR" ]; then
    require_cmd docker
    CLEANUP_DIR="$(mktemp -d)"
    CLEANUP_CONTAINER="$(docker create --platform linux/amd64 "${IMAGE_REPO}@${INDEX_DIGEST}")"
    docker cp "$CLEANUP_CONTAINER:/app/bin/." "$CLEANUP_DIR/" >/dev/null
    BINARIES_DIR="$CLEANUP_DIR"
  fi
  local missing=0
  for bin in brainid-auth brainid-uc brainid-mgt brainid-open-api; do
    [ -f "$BINARIES_DIR/$bin" ] || {
      printf 'release-sign: missing binary: %s\n' "$BINARIES_DIR/$bin" >&2
      missing=1
    }
  done
  [ "$missing" -eq 0 ] || fail "binaries directory must contain all four brainid-* binaries"
}

generate_sbom() {
  local sbom="$OUTPUT_DIR/brainid-sbom.cdx.json"
  SBOM_TOOL=""
  rm -f "$sbom"
  if [ "$SKIP_SBOM" = true ]; then
    SBOM_TOOL="skipped"
    return
  fi
  if [ -n "$SBOM_FILE" ]; then
    [ -f "$SBOM_FILE" ] || fail "SBOM file not found: $SBOM_FILE"
    cp "$SBOM_FILE" "$sbom"
    SBOM_TOOL="provided"
    return
  fi
  if command -v syft >/dev/null 2>&1; then
    syft scan "${IMAGE_REPO}:${OCI_VERSION}" -o "cyclonedx-json=$sbom"
    SBOM_TOOL="syft"
    return
  fi
  if command -v trivy >/dev/null 2>&1; then
    trivy image --quiet --format cyclonedx --output "$sbom" "${IMAGE_REPO}:${OCI_VERSION}"
    SBOM_TOOL="trivy"
    return
  fi
  fail "neither syft nor trivy is installed; install one, pass --sbom-file, or use --skip-sbom for testing"
}

write_manifest() {
  resolve_digests
  prepare_binaries
  generate_sbom
  local manifest="$OUTPUT_DIR/release-manifest.json"
  local sbom="$OUTPUT_DIR/brainid-sbom.cdx.json"
  REL_VERSION="$VERSION" \
    REL_TAG="v$VERSION" \
    REL_COMMIT="$COMMIT" \
    REL_IMAGE_REPO="$IMAGE_REPO" \
    REL_IMAGE_REF="${IMAGE_REPO}:${OCI_VERSION}" \
    REL_INDEX_DIGEST="$INDEX_DIGEST" \
    REL_AMD64_DIGEST="$AMD64_DIGEST" \
    REL_ARM64_DIGEST="$ARM64_DIGEST" \
    REL_BINARIES_DIR="$BINARIES_DIR" \
    REL_SBOM_FILE="$sbom" \
    REL_SBOM_TOOL="$SBOM_TOOL" \
    REL_OUTPUT="$manifest" \
    python3 - <<'PY'
import datetime
import hashlib
import json
import os
from pathlib import Path

binaries = {}
binaries_dir = Path(os.environ["REL_BINARIES_DIR"])
for name in ("brainid-auth", "brainid-uc", "brainid-mgt", "brainid-open-api"):
    path = binaries_dir / name
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    binaries[name] = {"sha256": digest, "size": path.stat().st_size}

sbom = None
sbom_path = Path(os.environ["REL_SBOM_FILE"])
if sbom_path.is_file():
    sbom = {
        "file": sbom_path.name,
        "format": "CycloneDX",
        "sha256": hashlib.sha256(sbom_path.read_bytes()).hexdigest(),
        "tool": os.environ["REL_SBOM_TOOL"],
    }

manifest = {
    "schemaVersion": 1,
    "project": "BrainID",
    "version": os.environ["REL_VERSION"],
    "tag": os.environ["REL_TAG"],
    "commit": os.environ["REL_COMMIT"],
    "image": os.environ["REL_IMAGE_REPO"],
    "imageReference": os.environ["REL_IMAGE_REF"],
    "indexDigest": os.environ["REL_INDEX_DIGEST"],
    "platforms": {
        "linux/amd64": os.environ["REL_AMD64_DIGEST"],
        "linux/arm64": os.environ["REL_ARM64_DIGEST"],
    },
    "binaries": binaries,
    "sbom": sbom,
    "generatedAt": datetime.datetime.now(datetime.timezone.utc)
    .replace(microsecond=0)
    .isoformat()
    .replace("+00:00", "Z"),
}
output = Path(os.environ["REL_OUTPUT"])
output.write_text(json.dumps(manifest, indent=2, sort_keys=True) + "\n", encoding="utf-8")
print(output)
PY
}

manifest_index_digest() {
  python3 -c '
import json, sys
print(json.load(open(sys.argv[1], encoding="utf-8"))["indexDigest"])
' "$OUTPUT_DIR/release-manifest.json"
}

fill_verify_args() {
  VERIFY_ARGS=()
  if [ -n "$COSIGN_KEY" ] && [ "$KEYLESS" != true ]; then
    local pubkey="${COSIGN_PUBKEY:-${COSIGN_KEY%.key}.pub}"
    [ -f "$pubkey" ] || fail "cosign public key not found: $pubkey (pass --cosign-pubkey)"
    VERIFY_ARGS=(--key "$pubkey")
    return
  fi
  [ -n "${COSIGN_CERTIFICATE_IDENTITY:-}" ] ||
    fail "keyless verification requires COSIGN_CERTIFICATE_IDENTITY"
  VERIFY_ARGS=(
    --certificate-identity "$COSIGN_CERTIFICATE_IDENTITY"
    --certificate-oidc-issuer "${COSIGN_CERTIFICATE_OIDC_ISSUER:-https://token.actions.githubusercontent.com}"
  )
}

verify_signatures() {
  require_cmd cosign
  local manifest="$OUTPUT_DIR/release-manifest.json"
  [ -f "$manifest" ] || fail "missing $manifest; run the manifest command first"
  local index
  index="$(manifest_index_digest)"
  fill_verify_args
  cosign verify "${VERIFY_ARGS[@]}" "${IMAGE_REPO}@${index}"
  if [ -n "$COSIGN_KEY" ] && [ "$KEYLESS" != true ]; then
    cosign verify-blob "${VERIFY_ARGS[@]}" \
      --signature "$OUTPUT_DIR/release-manifest.sig" "$manifest"
  else
    cosign verify-blob "${VERIFY_ARGS[@]}" \
      --bundle "$OUTPUT_DIR/release-manifest.bundle" "$manifest"
  fi
}

sign_and_verify() {
  if [ -z "$COSIGN_KEY" ] && [ "$KEYLESS" != true ]; then
    fail "provide --cosign-key/--cosign-pubkey for key-based signing or --keyless for keyless cosign"
  fi
  local manifest="$OUTPUT_DIR/release-manifest.json"
  [ -f "$manifest" ] || fail "missing $manifest; run the manifest command first"
  if [ "$ALLOW_DIRTY" != true ] && [ -n "$(git -C "$ROOT" status --porcelain)" ]; then
    fail "git working tree is not clean; commit or stash changes before signing (or pass --allow-dirty for tests)"
  fi
  require_cmd cosign
  local index
  index="$(manifest_index_digest)"
  local -a sign_args
  sign_args=(--yes)
  if [ -n "$COSIGN_KEY" ] && [ "$KEYLESS" != true ]; then
    [ -f "$COSIGN_KEY" ] || fail "cosign private key not found: $COSIGN_KEY"
    sign_args+=(--key "$COSIGN_KEY")
    cosign sign "${sign_args[@]}" "${IMAGE_REPO}@${index}"
    cosign sign-blob "${sign_args[@]}" \
      --output-signature "$OUTPUT_DIR/release-manifest.sig" "$manifest"
  else
    cosign sign "${sign_args[@]}" "${IMAGE_REPO}@${index}"
    cosign sign-blob "${sign_args[@]}" \
      --bundle "$OUTPUT_DIR/release-manifest.bundle" "$manifest"
  fi
  verify_signatures
}

case "$COMMAND" in
  manifest)
    write_manifest
    ;;
  sign)
    sign_and_verify
    ;;
  verify)
    verify_signatures
    ;;
  all)
    write_manifest
    sign_and_verify
    ;;
  *)
    usage >&2
    fail "unknown command: $COMMAND"
    ;;
esac
