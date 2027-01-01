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
- Legacy transition: the current `VERSIONS` value `0.1.14-ga` is a legacy pre-hybrid version.
  The first hybrid release starts a fresh baseline, `1.0.1.1+R<release year>` (for a 2027
  release: `1.0.1.1+R2027`); no arithmetic carries over from legacy values.

## Projections for repository tooling

The canonical hybrid string is authoritative. Tooling that cannot store it verbatim uses these
fixed projections; never invent another spelling.

| Consumer | Form | Example |
| --- | --- | --- |
| `VERSIONS`, release manifest `version`, changelog sections `## [<version>]`, display, release notes | canonical | `1.0.1.1+R2027` |
| Git tags and GitHub releases | `v` + canonical | `v1.0.1.1+R2027` |
| OCI/Docker tags, OpenAPI document filename, artifact directories and URLs (no `+` allowed or safe) | `MAJOR.MINOR.BUILD.PATCH-RYYYY` (canonical with `+` replaced by `-`) | `1.0.1.1-R2027`, `apis_api_1.0.1.1-R2027.json` |
| SemVer-only manifests and lockfiles: root `Cargo.toml`, `web/**/package.json`, `web/bun.lock`, `web/packages/site-ui/src/version.ts`, SDK manifests when aligned | `MAJOR.MINOR.BUILD+RYYYY.PATCH` (3-part SemVer core, year and patch in build metadata) | `1.0.1+R2027.1` |

- SemVer ignores build metadata for precedence, so SemVer tooling cannot order two patch
  releases; compare full canonical strings instead and pin exact versions in deployment.
- `VERSIONS` keeps the canonical string. Every consumer that derives a version must use the
  projection above, never hardcode a version.

## Tooling migration before the first hybrid release

The current tooling assumes SemVer: `web/scripts/sync-version.mjs` rejects four numeric
segments, `scripts/route-coverage.py` and `web/scripts/sync-version.mjs` use
`apis_api_<VERSIONS>.json` literally, and `scripts/release-sign.sh`, `.github/workflows/ci.yml`
and `.github/workflows/release.yml` copy `VERSIONS` into tags, image tags and artifact paths.
Do not write a hybrid value into `VERSIONS` until a single approved release-tooling change
updates all of them together:

- `web/scripts/sync-version.mjs`: validate the hybrid format, write the SemVer projection into
  `package.json`, `bun.lock` and `version.ts`, and check the projected OpenAPI filename.
- `scripts/route-coverage.py`: derive `apis_api_<MAJOR.MINOR.BUILD.PATCH-RYYYY>.json`.
- `scripts/release-sign.sh`: accept `+` in the version and use the OCI projection for artifact
  directory and tag names.
- `.github/workflows/ci.yml` and `release.yml`: keep tag matching `v<canonical>` and pass the
  OCI projection to image builds.
- Rename the OpenAPI document and update `scripts/tests/test_deploy_config.py`,
  `scripts/tests/test_route_coverage.py` and the `.github/scripts/render_release_*.py` tests.

The migration change also updates `VERSIONS`, the workspace/SDK versions, changelog headings and
release documentation, and runs `bun run version:sync`, `bun run version:check`,
`python3 scripts/route-coverage.py` and the script tests.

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
