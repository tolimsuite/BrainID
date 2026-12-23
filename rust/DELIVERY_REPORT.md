# BrainID Rust rewrite — delivery report

Date: 2026-12-23 (goal round 16). Objective: end-to-end rewrite of the BrainID Java Spring backend in Rust,
mirroring the requested directory tree, with reproducible equivalence evidence.

## Result

- All 34 workspace members exist and build: 30 library crates under `crates/` (support, communal, core, audit,
  rabbitmq, synchronizer, application/*, authentication/*, identity-source/*, protocol/*) and 4 HTTP apps
  (`brainid-auth`, `brainid-uc`, `brainid-mgt`, `brainid-open-api`).
- 552 `.rs` files, ~146.9k lines; all 194 OpenAPI paths plus the login/OIDC/protocol/storage/logout routes have
  Rust handlers.
- Verification snapshot: **cargo fmt** ✓, **cargo clippy --workspace --all-targets -- -D warnings** ✓,
  **cargo test --workspace 1564 passed / 0 failed**, **rust-anything app replay 314/314**,
  **./gradlew build** (Java original unchanged) BUILD SUCCESSFUL.

## Evidence (reproducible)

| Check | Command | Result |
| --- | --- | --- |
| Format/lint/tests/replays | `bash rust/scripts/verify-all.sh` | exit 0 |
| Recorded HTTP equivalence | `rust/scripts/verify-replays.sh` (inside verify-all) | auth 12, uc 25, mgt 272, openapi 5 = **314/314** |
| Rust unit/integration tests | `cargo test --workspace` | **1513 passed, 0 failed**, 85 test binaries |
| Java original build | `./gradlew build` | BUILD SUCCESSFUL (149 tasks) |
| Structure | 34 workspace members | 34/34 |

Scripted Java-vs-Rust end-to-end comparisons (all `match: true`):

- `rust/scripts/e2e-auth-login.mjs` — public_secret → AES-256-GCM password → login → current_status → logout
  (10 steps, Java 20/20, Rust 20/20) — see `rust/AUTH_E2E.md`.
- `rust/scripts/e2e-oidc-flow.mjs` — OIDC PKCE authorization code, token, userinfo, introspect, refresh, revoke
  (20 steps, 22/22 each) — see `rust/OIDC_E2E.md`.
- `rust/scripts/e2e-oidc-app.mjs` — app-scoped OIDC, password/implicit grants, device flow (14 steps, 21/21 each;
  Java device flow cannot complete by design) — see `rust/OIDC_APP_E2E.md`.
- `rust/scripts/e2e-uc-oidc-client.mjs` — UC OIDC client login chain (17 steps, 20/20 each) — see `rust/UC_OIDC_E2E.md`.
- `rust/scripts/e2e-cas-flow.mjs` — CAS ticket issue/validate/proxy/logout (30 steps, 30/30 each) — see `rust/CAS_E2E.md`.
- `rust/scripts/e2e-jwt-flow.mjs` — JWT SSO/SLO and SAML metadata/AuthnRequest/SLO (27 steps, 31/31 each) — see `rust/JWT_SAML_E2E.md`.
- `rust/scripts/e2e-openapi-flow.mjs` — all 20 Open API mappings incl. cross-implementation access-token interop
  (116 steps, 113/113 each) — see `rust/OPENAPI_E2E.md`.

Supporting documents: `rust/EQUIVALENCE.md` (evidence summary), `rust/PORT_STATUS.md` (per-crate status),
`rust/PARITY.md` (per-case replay list), `rust/RABBITMQ_TRANSPORT.md`, `rust/MAIL_DELIVERY.md`,
`rust/SMS_DELIVERY.md`, plus per-app GAPS/PORT_COVERAGE docs.

## Reproduce

```sh
cd /Users/byte/Global/Project/BrainID
bash rust/scripts/verify-all.sh      # fmt + clippy + cargo test + four app replays
./gradlew build                        # Java original still green
```

E2E scripts need the local middleware (PostgreSQL 5432, Redis DB 9, ES 9200, RabbitMQ 5672) and the Java bootJars via
`rust/scripts/run-java-app.sh <app>`; each script documents its prerequisites in the matching *E2E.md doc.

## Known residual gaps (not claimed as equivalent)

See `rust/EQUIVALENCE.md` §5. The main open items: audit event publication from Rust mutations (SQL/ES),
identity-source sync post-processors/scheduled tasks, some protocol HTML error-body shapes, and the
rust-anything `app lift` gate (obligations not waived). Recorded HTTP cases exist for 314 requests; unrecorded
behaviour is covered by unit tests and the scripted E2E suites above only.