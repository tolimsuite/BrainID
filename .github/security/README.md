# Security scanning and supply-chain policy

This directory holds the CI security tooling. All scanners run from digest-pinned container
images in [docker-compose.yml](docker-compose.yml); the workflows pin third-party GitHub
Actions to full commit SHAs and Dependabot keeps both the SHA pins and the image digests
current.

## Gates in CI

| Check | Workflow | Blocking policy |
| --- | --- | --- |
| Semgrep (`p/default` + `semgrep-rules/`) | `security` | `WARNING` and `ERROR` findings new relative to the base commit block the run; the full report is uploaded as an artifact |
| Trivy filesystem/dependency scan | `security` | `HIGH` and `CRITICAL` fixed vulnerabilities block; `MEDIUM` is reported but tracked separately (see below) |
| gitleaks (full git history) | `security` | Any finding not present in the commit-qualified baseline in [`.gitleaksignore`](../../.gitleaksignore) blocks |
| gitleaks positive control | `security` | Running on commit `7372248d` with the ignore list disabled must report the leaked deploy credentials |
| cargo audit | `supply-chain` | Vulnerabilities block; `RUSTSEC-2023-0071` and `RUSTSEC-2026-0459` are accepted until the tracked upgrades land |
| cargo deny | `supply-chain` | Advisories, licenses and sources are enforced by [`deny.toml`](../../deny.toml) |
| bun audit | `web` | Production dependencies at `high` or `critical` block; `GHSA-x8j4-g9rr-8j87` (react-router 6.30.x, no v6 fix) is accepted upstream |
| dependency review | `dependency-review` | Pull requests introducing `high` or `critical` vulnerable dependencies are blocked |
| Trivy image scan (built e2e image) | `e2e` | `HIGH` and `CRITICAL` fixed vulnerabilities in the runtime image block |
| vendor/bd-token tests + clippy | `vendor-bd-token` | Vendored crate tests and lints run against the vendored lockfile and toolchain |
| SBOM | `security`, `e2e` | CycloneDX SBOMs for the repository and the built image are uploaded as workflow artifacts |

## Severity and remediation policy

- **CRITICAL / HIGH**: block CI. Fix or pin to a patched release before merging; temporary
  ignores require an entry here with an owner and tracking issue.
- **MEDIUM**: the baseline is recorded on every run and triaged in the next scheduled release;
  an accepted MEDIUM must be listed in this file or in `deny.toml` with a concrete reason.
  Current accepted MEDIUM baseline:
  - `RUSTSEC-2023-0071` / `CVE-2023-49092` (`rsa` 0.9.10, Marvin timing sidechannel): upgrade
    to `rsa` 0.10 is tracked; signing paths keep using the approved facade with constant-time
    comparisons.
  - `RUSTSEC-2026-0459` (`libsqlite3-sys` via `sqlx` compile-time macros): BrainID uses
    PostgreSQL only; remove the SQLite macro dependency when `sqlx` features are trimmed.
  - `RUSTSEC-2026-0543` (blanket `chrono` unmaintained notice): no known vulnerability; date
    library migration is tracked separately.
  - Test-only JWT/SAML fixtures under `platform/contract-fixtures/` and SDK test directories
    are fixture data, never production credentials.
- **LOW / INFO**: reviewed during dependency updates; not release blockers.
- Intentional scanner suppressions must carry a justification in the source or ignore file.
  The only accepted suppressions are for the intentional root master process in `Dockerfile`:
  the inline `# nosemgrep: dockerfile.security.missing-user.missing-user` comment on the final
  `CMD` and the `DS-0002` entry in [`.trivyignore`](../../.trivyignore). Supervisord starts as
  root only to drop privileges for the four services and to let the nginx master read the
  root-only TLS key; workers run as `www-data` and services as `brainid`.

## gitleaks baseline and positive control

`.gitleaks.toml` extends the default ruleset (`[extend] useDefault = true`) and adds an
`env-secret-literal` rule for literal `PASSWORD`/`SECRET`/`TOKEN` assignments in compose,
YAML env and dotenv style files. `.gitleaksignore` contains commit-qualified fingerprints for
the historical findings already present in the repository history (including the leaked
credentials in `deploy/docker-compose-1panel.yml` introduced in `7372248d` and removed in
`2abab5bf`). Those historical values must be treated as compromised and rotated; the baseline
only prevents CI from re-reporting the same commits and never suppresses new commits.

Run the history scan and positive control locally (Docker required):

```bash
docker run --rm -v "$PWD:/src" -w /src ghcr.io/gitleaks/gitleaks:v8.30.1@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f \
  git --config=/src/.gitleaks.toml --redact --no-banner
docker run --rm -v "$PWD:/src" -w /src ghcr.io/gitleaks/gitleaks:v8.30.1@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f \
  git --config=/src/.gitleaks.toml --log-opts="-1 7372248d" --gitleaks-ignore-path=/dev/null --redact --no-banner
```

The second command must report the leaked `deploy/docker-compose-1panel.yml` credentials
(4 OIDC secrets plus 3 datasource/Redis/Elasticsearch passwords). When resolving a historical
fingerprint, add only the exact commit-qualified fingerprint to `.gitleaksignore`; never
path-allowlist deployment files or real secret values.

## Pinning and local verification

- Base images in the `Dockerfile`, middleware images in compose files and scanner images are
  pinned by `tag@sha256:<index digest>`. Refresh digests with
  `docker buildx imagetools inspect <image>` and record the update in the same change.
- Run the fast local checks before pushing:

```bash
python3 -m unittest discover -s scripts/tests
bash -n scripts/bootstrap-db.sh deploy/scripts/*.sh
docker compose -f deploy/docker-compose.yml config >/dev/null
docker compose -f deploy/docker-compose-1panel.yml config >/dev/null
cargo deny check advisories licenses sources   # requires cargo-deny installed
```
