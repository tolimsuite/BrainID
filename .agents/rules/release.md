# Release and Container Image Rules

## Version and SDK packages

- `VERSIONS` is the single source of truth for the application version and follows the hybrid
  format `MAJOR.MINOR.BUILD.PATCH+RYYYY` defined in `.agents/rules/versioning.md`; the root
  `Cargo.toml` `[workspace.package].version` mirrors its SemVer projection
  `MAJOR.MINOR.BUILD+RYYYY.PATCH`, while the Dockerfile label, CI workflows, OpenAPI document name
  and image tags derive from it through the projections in that rule. Do not hardcode the
  application version elsewhere; after changing it, update the Cargo workspace version and run
  `bun run version:sync` from `web/`. The official platform SDK packages under `platform/` carry
  independent distribution versions in their own manifests (`platform/oapi-sdk-python/pyproject.toml`
  and `__init__.py`, `platform/oapi-sdk-java/build.gradle`, `platform/oapi-sdk-rust/Cargo.toml` and
  `Cargo.lock`); keep those versions aligned with the SemVer projection of `VERSIONS` when
  changing the application version, but `bun run version:sync` does not update them.
- Before tagging, move `[Unreleased]` changelog entries into the new `[<version>]` section in
  both changelog files; release notes are rendered from those versioned sections.

## Release workflow

- Changing the version in `VERSIONS` on `main`, pushing a matching `v<version>` tag, or running
  `.github/workflows/release.yml` manually triggers the release workflow; its release notes are
  rendered from the versioned sections of `CHANGELOG.zh.md` and `CHANGELOG.md`.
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
  `BRAINID_VERSION=<version>` (the canonical hybrid string) and `BRAINID_REVISION=<commit>`, use
  `--platform linux/amd64,linux/arm64`, and tag only
  `ccr.ccs.tencentyun.com/tolim/brainid:<oci-version>` and
  `ccr.ccs.tencentyun.com/tolim/brainid:latest`, where `<oci-version>` is the OCI projection
  `MAJOR.MINOR.BUILD.PATCH-RYYYY` (`+` is not valid in a Docker tag). Registry provenance/SBOM
  attestations stay disabled (`--provenance=false --sbom=false`) because they add manifests to
  the OCI index; generate and publish the SBOM separately below:

  ```bash
  docker buildx build --platform linux/amd64,linux/arm64 \
    --build-arg BRAINID_VERSION=<version> \
    --build-arg BRAINID_REVISION=<commit> \
    --build-arg SOURCE_DATE_EPOCH=<commit-epoch> \
    -t ccr.ccs.tencentyun.com/tolim/brainid:<oci-version> \
    -t ccr.ccs.tencentyun.com/tolim/brainid:latest \
    --provenance=false --sbom=false \
    --push .
  ```

- Never create or push architecture-suffixed tags such as `<oci-version>-amd64` or
  `<oci-version>-arm64`. These are not release artifacts: platform manifests must only be children
  of the OCI image index, referenced by digest. If a two-step publication is unavoidable, push the
  platform builds by digest (`push-by-digest=true`) and assemble only the `<oci-version>` and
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

  The script writes `out/release/<oci-version>/release-manifest.json` (canonical `version`,
  `v<version>` tag, OCI image reference, commit, OCI index and per-platform digests, `/app/bin`
  binary SHA-256 values, SBOM digest), a CycloneDX SBOM (`syft` or `trivy`), and the
  image/manifest signatures. It then verifies both with `cosign verify` / `cosign verify-blob`.
  Attach the manifest, SBOM, signature/bundle, and the binary checksums to the GitHub release;
  keep cosign private keys outside the repository. If the registry does not store OCI signatures,
  the signed manifest remains the verifiable record against the recorded digests.
- Deploy by immutable digest: set
  `BRAINID_IMAGE=ccr.ccs.tencentyun.com/tolim/brainid@sha256:<index-digest>` in `deploy/.env`
  (or an OCI image tag `<oci-version>` via `BRAINID_VERSION`); compose files must never reference
  mutable `:latest`.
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

## CI workflows

- `.github/workflows/ci.yml` has `rust`, `vendor-bd-token`, `web`, `supply-chain`,
  `dependency-review`, `security`, and `e2e` jobs. All third-party actions are pinned to full
  commit SHAs and maintained by Dependabot.
- `rust` runs `cargo fmt --all --check` with the pinned 1.101.0 toolchain,
  `cargo clippy --workspace --all-targets -- -D warnings`, `cargo test --workspace`,
  `cargo run --locked -p openapi-client-check`, then `bash scripts/bootstrap-db.sh` against
  PostgreSQL, then `BRAINID_HTTP_SMOKE=1 cargo test -p brainid-auth --test http_contract`.
- `vendor-bd-token` runs `cargo clippy` and `cargo test` with
  `--manifest-path vendor/bd-token/Cargo.toml --locked`; keep vendor as an independent workspace
  (never add it to the root workspace).
- `web` runs `bun audit --registry https://registry.npmjs.org --production --audit-level=high
  --ignore=GHSA-x8j4-g9rr-8j87`, `bun run version:check`, `bun run build:api-client`,
  `bun run typecheck`, and `bun run test`.
- `supply-chain` runs `cargo audit` (via `rustsec/audit-check`) and
  `cargo deny check advisories licenses sources` using `deny.toml`; accepted advisories and
  severity policy are documented in `.github/security/README.md`.
- `dependency-review` blocks new high/critical vulnerable dependencies on pull requests.
- `e2e` bootstraps the database, builds the Rust image with `BRAINID_REVISION` and
  `SOURCE_DATE_EPOCH`, scans it with Trivy (`HIGH`/`CRITICAL` fixed vulnerabilities block,
  CycloneDX SBOM artifact), starts the hardened compose stack, and runs the Playwright smoke
  suite.
- `security` runs Semgrep (`p/default` plus `.github/security/semgrep-rules`, `WARNING` and
  `ERROR` findings new versus the base commit; full JSON report artifact), Trivy filesystem
  scans (`HIGH`/`CRITICAL` block, `MEDIUM` reported and tracked by policy, CycloneDX SBOM), and
  gitleaks in full-history `git` mode with the commit-qualified `.gitleaksignore` baseline
  (`.gitleaks.toml` must keep `[extend] useDefault = true` and the `env-secret-literal` rule;
  never path-allowlist deployment files or real secret values). A gitleaks positive control on
  commit `7372248d` with `--gitleaks-ignore-path=/dev/null` must still detect the leaked
  `deploy/docker-compose-1panel.yml` credentials. Scanner images are pinned by tag and multi-arch
  digest in `.github/security/docker-compose.yml` and updated by Dependabot.
