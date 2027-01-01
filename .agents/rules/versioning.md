# Versioning and Release-Ask Rules

`VERSIONS` is the single source of truth for the application version. This rule owns the
version number format, how it increments, how it maps onto tooling that cannot hold it verbatim,
and when to ask the user about a release. Release mechanics stay in `.agents/rules/release.md`.

## Version format

BrainID uses a hybrid version:

```text
MAJOR.MINOR.BUILD.PATCH+RYYYY
```

Example: `1.0.1.1+R2027` — `1.0.1.1` + `R2027`.

| Segment | Example | Meaning |
| --- | --- | --- |
| `MAJOR` | `1` | Major version (primary line) |
| `MINOR` | `0` | Minor version (backward-compatible feature line) |
| `BUILD` | `1` | Build number (the Nth build of this `MAJOR.MINOR` line) |
| `PATCH` | `1` | Patch number (the Nth patch on this build) |
| `RYYYY` | `R2027` | Release year marker: 2027 release cycle / calendar year of the release |

- Segments are non-negative integers without leading zeros (only `0` itself); `YYYY` is a
  four-digit Gregorian year.
- The full string matches `^\d+\.\d+\.\d+\.\d+\+R\d{4}$`.
- `RYYYY` is the year of the release date in `Asia/Shanghai` (UTC+8), the project release
  calendar.

## Increment rules

Pick the highest-precedence change class in the release; the order is
`MAJOR` > `MINOR` > `BUILD` > `PATCH`.

| Change since the last release | Bump |
| --- | --- |
| Breaking contract change (public API, protocol, SDK contract, persisted data or configuration incompatibility) | `MAJOR` + 1; `MINOR` reset to `0`; `BUILD` and `PATCH` reset to `1` |
| Backward-compatible user-visible feature or capability | `MINOR` + 1; `BUILD` and `PATCH` reset to `1` |
| New build of the current `MAJOR.MINOR` line: maintenance, internal changes, security hardening or tooling batches with no new feature line | `BUILD` + 1; `PATCH` reset to `1` |
| Fix or hotfix on the current build with no new build | `PATCH` + 1 |
| Release year rollover with no other change | `RYYYY` becomes the new release year; the numeric segments keep incrementing by the rows above |

- A new `MAJOR` or `MINOR` starts a new line at `BUILD=1, PATCH=1`. A new `BUILD` starts at
  `PATCH=1`. Do not skip numbers or reuse a released value.
- The year marker never resets the numeric segments and the numeric segments never encode the
  year.
- Legacy transition: the pre-hybrid line ended at `0.1.14-ga`; the first hybrid release was the
  fresh baseline `1.0.1.1+R2027`; no arithmetic carries over from legacy values.

## Projections for repository tooling

The canonical hybrid string is authoritative. Tooling that cannot store it verbatim uses these
fixed projections; never invent another spelling.

| Consumer | Form | Example |
| --- | --- | --- |
| `VERSIONS`, release manifest `version`, changelog sections `## [<version>]`, release notes, OpenAPI `info.version` and `@brainid/api-client` headers, `web/packages/site-ui/src/version.ts` (`APP_VERSION`), Dockerfile `BRAINID_VERSION` build arg and `org.opencontainers.image.version` label | canonical | `1.0.1.1+R2027` |
| Git tags and GitHub releases | `v` + canonical | `v1.0.1.1+R2027` |
| OCI/Docker image tags, deploy `.env` and compose `BRAINID_VERSION` image tag, OpenAPI document filename, `out/release/<oci-version>/` artifact directories and URLs (`+` not allowed or safe) | `MAJOR.MINOR.BUILD.PATCH-RYYYY` (canonical with `+` replaced by `-`) | `1.0.1.1-R2027`, `apis_api_1.0.1.1-R2027.json` |
| SemVer-only manifests and lockfiles: root `Cargo.toml` and `Cargo.lock`, `web/**/package.json`, `web/bun.lock`, SDK manifests (`pyproject.toml`, `build.gradle`, `Cargo.toml`, `Cargo.lock`) and Python `__version__` when aligned | `MAJOR.MINOR.BUILD+RYYYY.PATCH` (3-part SemVer core, year and patch in build metadata) | `1.0.1+R2027.1` |

- SemVer ignores build metadata for precedence, so SemVer tooling cannot order two patch
  releases; compare full canonical strings instead and pin exact versions in deployment.
- `VERSIONS` keeps the canonical string. Every consumer that derives a version must use the
  projection above, never hardcode a version.

## Tooling support

The hybrid format is implemented across the release tooling:

- `web/scripts/sync-version.mjs` validates the hybrid format, derives the SemVer and OCI
  projections, writes the SemVer projection into `web/**/package.json` and `web/bun.lock`, writes
  the canonical version into `web/packages/site-ui/src/version.ts`, and checks that the
  `apis_api_<oci-version>.json` document exists with `info.version` equal to the canonical version.
- `scripts/route-coverage.py` and `tools/openapi-client-check/src/main.rs` derive
  `apis_api_<MAJOR.MINOR.BUILD.PATCH-RYYYY>.json` from `VERSIONS`.
- `scripts/release-sign.sh` records the canonical `version` and `v<canonical>` Git tag in the
  release manifest, uses the OCI projection for the image reference, image tag and default
  `out/release/<oci-version>/` directory, and rejects versions outside the hybrid format.
- `.github/workflows/ci.yml` passes the canonical version to the image build label and the OCI
  projection to the compose stack environment; `.github/workflows/release.yml` matches and creates
  Git tags as `v<canonical>` and renders release notes/card from the canonical changelog section.
- `scripts/tests/test_deploy_config.py` and `scripts/tests/test_route_coverage.py` assert the
  projections; `.github/scripts/render_release_notes.py` and `render_release_card.py` accept the
  canonical version (verify by rendering the current changelog section).

## Ask before every release

- After completing any change (feature, fix, documentation, rules or tooling) whose verification
  passed, before closing the turn, ask the user whether to release a version and give the next
  version number. Show the current version, the proposed next version in full canonical form,
  each segment old → new, and the increment rule that produced it.
- Use the highest-precedence class of the unreleased changes since the last release (`git log`
  and diff against the commit whose `VERSIONS` was last changed). If the change only touches
  repository internals such as docs, rules or skills, say there is no product behavior change and
  propose a `BUILD` increment or no release; the user decides.
- Do not edit `VERSIONS`, `Cargo.toml`, SDK manifests, `package.json` files, changelog version
  sections, tags, or run release, signing or image-publishing steps until the user approves the
  release.
- On approval, follow `.agents/rules/release.md` and the `tolim-version-release` skill: bump to
  the agreed version, synchronize every consumer, move `[Unreleased]` changelog entries into
  `## [<version>]`, update the OpenAPI document name if the projection changes, and run the full
  verification commands.
- Commit, push, tag, GitHub release and container publishing each require the user's explicit
  instruction per `.agents/rules/commit.md` and `.agents/rules/release.md`; approval to release
  does not by itself authorize a push or publish.
