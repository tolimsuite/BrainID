# Release and Container Image Rules

## Version and SDK packages

- `VERSIONS` is the single source of truth for the application version. The official platform SDK
  packages under `platform/` carry independent distribution versions in their own manifests
  (`platform/oapi-sdk-python/pyproject.toml`, `platform/oapi-sdk-java/build.gradle`,
  `platform/oapi-sdk-rust/Cargo.toml` and `Cargo.lock`); update them together with `VERSIONS`
  when releasing, and run `bash platform/verify.sh` after the version update. `bun run
  version:sync` does not modify SDK manifests.
- Before tagging, move `[Unreleased]` changelog entries into the new `[<version>]` section in
  both changelog files; release notes are rendered from those versioned sections.

## Release workflow

- `.github/workflows/release.yml` only creates the versioned GitHub release/tag from
  `VERSIONS` and sends the Feishu release notification. Keep the workflow limited to that.
- Release jobs must follow least privilege: `verify-ci` waits for a successful `CI` run on the
  release commit, `release` is the only job with `contents: write`, and a separate `notify` job
  with read-only permissions sends the Feishu card. Pass version values through step `env:`
  (`$VERSION`), never by interpolating `${{ steps... }}` into shell scripts. Use
  `persist-credentials: false` on checkout and pin all third-party actions to full commit SHAs.
- Tag-triggered releases use `gh release create --verify-tag`; version bumps on `main` and
  manual dispatches use `--target "$GITHUB_SHA"`. Do not force-rewrite local tags or create
  lightweight tags detached from the release commit.
- The Feishu notification must also work for an existing release: `workflow_dispatch` and
  tag-triggered runs send the notification even when the release-already-exists guard skips
  creating the release again. Use `gh workflow run release.yml --ref main` to resend it.
- Never add container registry logins, Docker build/push steps, or registry credentials to any
  CI workflow. CI must not publish images to `ccr.ccs.tencentyun.com` or any other registry.
- Do not reintroduce `docker push`, `docker login`, registry login actions, or image publishing
  actions into `.github/workflows/release.yml`, and never push `release-v*` tags.

## Manual container publishing and signing

- Container images are built and pushed manually from the local machine by the agent after the
  release version is on `main` and CI is green. CI only creates the tag/release and sends the
  Feishu card; it never waits for or publishes the image, and the release workflow refuses to
  proceed until the `CI` run for the release commit succeeds.
- Log in to `ccr.ccs.tencentyun.com` with the supplied credentials through `--password-stdin`;
  never write credentials, tokens, or webhook URLs into the repository, workflow files, logs, or
  commit messages.
- Build tools and inputs are reproducible: the Rust toolchain is pinned to `1.101.0` in
  `rust-toolchain.toml`, CI and the `Dockerfile`; base images are pinned by tag and multi-arch
  digest; scanner images are pinned by tag and digest in `.github/security/docker-compose.yml`;
  apt packages stay unpinned by design and their resolved versions are recorded in the SBOM. Refresh
  digests with `docker buildx imagetools inspect <image>` in the same change. Set
  `SOURCE_DATE_EPOCH` from the release commit (`git log -1 --format=%ct`); use
  `--output type=image,push=true,rewrite-timestamp=true` when reproducible layer timestamps are
  required. Pass `BRAINID_REVISION` so the OCI `org.opencontainers.image.revision` label matches
  the release commit.
- Build from the release commit on `main` and publish both platforms in one command. Pass
  `BRAINID_VERSION=<version>` and `BRAINID_REVISION=<commit>`, use
  `--platform linux/amd64,linux/arm64`, and tag only
  `ccr.ccs.tencentyun.com/tolim/brainid:<version>` and
  `ccr.ccs.tencentyun.com/tolim/brainid:latest`. Registry provenance/SBOM attestations stay
  disabled (`--provenance=false --sbom=false`) because they add manifests to the OCI index;
  generate and publish the SBOM separately below:

  ```bash
  docker buildx build --platform linux/amd64,linux/arm64 \
    --build-arg BRAINID_VERSION=<version> \
    --build-arg BRAINID_REVISION=<commit> \
    --build-arg SOURCE_DATE_EPOCH=<commit-epoch> \
    -t ccr.ccs.tencentyun.com/tolim/brainid:<version> \
    -t ccr.ccs.tencentyun.com/tolim/brainid:latest \
    --provenance=false --sbom=false \
    --push .
  ```

- Never create or push architecture-suffixed tags such as `<version>-amd64` or
  `<version>-arm64`. These are not release artifacts: platform manifests must only be children of
  the OCI image index, referenced by digest. If a two-step publication is unavoidable, push the
  platform builds by digest (`push-by-digest=true`) and assemble only the `<version>` and
  `latest` tags with `docker buildx imagetools create`; leave no intermediate tags in the
  registry.
- Before reporting success, verify that both tags resolve to the same OCI image index with
  exactly the `linux/amd64` and `linux/arm64` child manifests. Also confirm that neither
  architecture suffix exists for the release (a missing-tag error is expected), and never use a
  single-platform manifest as the release or `latest` tag.
- Generate the release manifest and SBOM, sign, and verify with the local release tooling:

  ```bash
  bash scripts/release-sign.sh all --cosign-key /secure/path/cosign.key --cosign-pubkey /secure/path/cosign.pub
  # or keyless:
  bash scripts/release-sign.sh all --keyless
  ```

  The script writes `out/release/<version>/release-manifest.json` (commit, tag, OCI index and
  per-platform digests, `/app/bin` binary SHA-256 values, SBOM digest), a CycloneDX SBOM
  (`syft` or `trivy`), and the image/manifest signatures. It then verifies both with `cosign
  verify` / `cosign verify-blob`. Attach the manifest, SBOM, signature/bundle, and the binary
  checksums to the GitHub release; keep cosign private keys outside the repository. If the
  registry does not store OCI signatures, the signed manifest remains the verifiable record
  against the recorded digests.
- Deploy by immutable digest: set
  `BRAINID_IMAGE=ccr.ccs.tencentyun.com/tolim/brainid@sha256:<index-digest>` in `deploy/.env`
  (or a version tag via `BRAINID_VERSION`); compose files must never reference mutable `:latest`.
  Consumers can verify with
  `cosign verify --key /secure/path/cosign.pub "ccr.ccs.tencentyun.com/tolim/brainid@sha256:<index-digest>"`
  and `cosign verify-blob --key ... --signature ... release-manifest.json`.
- The repository is public: any credential that ever appeared in git history is considered
  exposed and must be rotated. Do not path-allowlist deployment credentials in `.semgrepignore`
  or `.gitleaks.toml`; historical gitleaks findings are baselined only by commit-qualified
  fingerprints in `.gitleaksignore`.
- Exception for history: `0.1.9-ga-amd64` and `0.1.9-ga-arm64` are legacy aliases from a
  previous two-step publish. They point to manifests already referenced by the `0.1.9-ga` index
  and are not the expected layout. Do not copy that pattern; when cleaning them up, remove only
  their tags, never a manifest digest still referenced by the index.
- Keep temporary local build-only changes out of the release commit. The committed Dockerfile must
  support cross-compiling both directions so the release can be built locally from this arm64
  workstation.
