# BrainID Rust workspace

The BrainID backend is the repository-root Cargo workspace. It contains 30 library crates under
`crates/` and four application binaries under `apps/`:

- `crates/brainid-support`, `crates/brainid-communal`, `crates/brainid-core`, `crates/brainid-rabbitmq`, `crates/brainid-audit`, `crates/brainid-synchronizer`
- `crates/brainid-application/{brainid-application-all,brainid-application-core,brainid-application-cas,brainid-application-form,brainid-application-jwt,brainid-application-oidc,brainid-application-saml}`
- `crates/brainid-authentication/{brainid-authentication-all,brainid-authentication-core,brainid-authentication-dingtalk,brainid-authentication-feishu,brainid-authentication-mail,brainid-authentication-sms}`
- `crates/brainid-identity-source/{brainid-identity-source-all,brainid-identity-source-core,brainid-identity-source-dingtalk,brainid-identity-source-feishu}`
- `crates/brainid-protocol/{brainid-protocol-all,brainid-protocol-core,brainid-protocol-cas,brainid-protocol-form,brainid-protocol-jwt,brainid-protocol-oidc,brainid-protocol-saml}`
- `apps/brainid-auth`, `apps/brainid-uc`, `apps/brainid-mgt`, `apps/brainid-open-api`

The toolchain is selected by `rust-toolchain.toml` (stable with `rustfmt` and `clippy`).
Dependency versions are declared once in `[workspace.dependencies]` in the root `Cargo.toml`.
The original Java implementation has been removed; the Rust workspace is the only backend.

## Commands

```sh
# from the repository root, with ~/.cargo/bin on PATH
cargo fmt --all --check
cargo clippy --workspace --all-targets -- -D warnings
cargo test --workspace
cargo build --workspace
bash rust/scripts/verify-all.sh   # fmt, clippy, tests, and the four recorded HTTP replays
```

On a fresh PostgreSQL database run `bash rust/scripts/bootstrap-db.sh` before starting an app or
running the replays; the applications never migrate or seed on startup. See `rust/DB_BOOTSTRAP.md`.

Run an app (the original ports are 1990 for auth, 1989 for UC, 1898 for MGT, 1988 for Open API; `PORT` overrides):

```sh
PORT=1990 cargo run -p brainid-auth
PORT=1898 cargo run -p brainid-mgt
PORT=1989 cargo run -p brainid-uc
PORT=1988 cargo run -p brainid-open-api
```

Configuration uses environment variables; the Spring-compatible names are retained for the
settings that existed before the rewrite (`SPRING_DATASOURCE_URL` accepts a JDBC `jdbc:postgresql://`
or a plain `postgres://` URL, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`,
`SPRING_DATA_REDIS_HOST`, `SPRING_DATA_REDIS_PORT`, `SPRING_DATA_REDIS_DATABASE` (default 9),
`SPRING_RABBITMQ_*`, `BRAINID_ELASTICSEARCH_URIS`, `BRAINID_SERVER_*PUBLICBASEURL`,
`BRAINID_SESSION_COOKIE_DOMAIN`, `SERVER_SERVLET_SESSION_COOKIE_SECURE`). Root
[README.md](../README.md#configuration) has the complete environment table. Without any RabbitMQ
setting the apps start no consumers or connection attempts and mail/SMS publishers keep their
unavailable/log-only fallbacks (see `rust/RABBITMQ_TRANSPORT.md`). With RabbitMQ configured the
mail consumers deliver through SMTP using the stored `message.setting.email_provider` config (see
`rust/MAIL_DELIVERY.md`); SMTP retry settings use `BRAINID_MESSAGE_MAIL_*`. The SMS consumers
deliver through the stored `message.setting.sms_provider` config via Aliyun, Tencent or Qiniu HTTP
APIs (see `rust/SMS_DELIVERY.md`).

## Deployment

- The root `Dockerfile` builds the self-contained Rust image (Bun-built SPAs, Cargo release binaries, nginx and supervisord).
- `Dockerfile.rust` packages prebuilt Linux artifacts from `rust/deploy/artifacts/` into the same runtime image; `bash rust/scripts/build-rust-deploy.sh` stages those artifacts and builds `brainid-rust:local`. Run it with the optional overlay: `docker compose -f deploy/docker-compose.yml -f deploy/docker-compose.rust.yml up -d`.
- `deploy/` holds the compose files, nginx templates, supervisord config, and runtime scripts; `rust/DEPLOYMENT.md` documents the image layout, deployment steps, and the fresh-database bootstrap.

## Recorded verification evidence

The recordings under `rust/app-cases/` and `rust/record/` captured the HTTP behaviour of the former
Java implementation before its removal. The Rust binaries replay those recordings and must match.
Artifacts live in `rust/`: `RULES.md`, `DECISIONS.md`, `app-cases/`, `record/`, `scripts/`.

```sh
# replay the recorded auth suite against the Rust binary
SERVER_SERVLET_SESSION_COOKIE_SECURE=false BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1990 \
  rust-anything app replay . --build target/debug/brainid-auth
```

`rust/app-cases/replay-report.md` is the generated report. `bash rust/scripts/verify-all.sh` runs
all four suites (auth, UC, management, Open API; 314 cases).

## Verification evidence

- `rust/EQUIVALENCE.md` — what is proven, by which command, and the known gaps.
- `rust/PARITY.md` — per-app replay cases.
- `rust/SCHEDULED_TASKS.md` — scheduler runtime, lock keys/leases, wiring, E2E and residual gaps;
  `BRAINID_SCHEDULER_ENABLED=false` disables the auth scheduler during replays, and
  `BRAINID_SCHEDULER_CRON_OVERRIDE` is the E2E-only cron hook.
- `rust/PORT_STATUS.md` — per-crate tests/status.
- `bash rust/scripts/verify-all.sh` — fmt, clippy, workspace tests and the four app replays.
- `python3 rust/scripts/route-coverage.py` — static-prefix OpenAPI route coverage (181/194 literal hits, the other 13 are built dynamically and wired).
- auth replays need `python3 rust/app-cases/seed-auth-session.py` (verify-replays.sh runs it).
- mgt replays need `python3 rust/record/mgt-repo/seed-admin-session.py` (verify-replays.sh runs it) and the `effects.db_reset` script `rust/record/mgt-repo/db-reset-flow.sh` between passes.
- uc replays need `python3 rust/record/uc-repo/seed-uc-session.py` (verify-replays.sh runs it).
- Auth login E2E: `node rust/scripts/e2e-auth-login.mjs <base-url>` (see rust/AUTH_E2E.md).
- Auth residual E2E: `node rust/scripts/e2e-auth-residual.mjs <auth-url>` (see rust/AUTH_RESIDUAL.md).
- OIDC authorization-code E2E: `node rust/scripts/e2e-oidc-flow.mjs <base-url>` (see rust/OIDC_E2E.md).
- App-scoped OIDC E2E: `node rust/scripts/e2e-oidc-app.mjs <base-url>` (see rust/OIDC_APP_E2E.md).
- UC OIDC client login/logout E2E: `node rust/scripts/e2e-uc-oidc-client.mjs <auth-url> <uc-url>` (see rust/UC_OIDC_E2E.md).
- MGT OIDC client login/logout E2E: `node rust/scripts/e2e-mgt-oidc-client.mjs <auth-url> <mgt-url>` (see rust/MGT_OIDC_E2E.md and apps/brainid-mgt/MGT_OIDC_CLIENT.md; restore admin fields with `MGT_DB_RESET_CLEAN_ONLY=1 sh rust/record/mgt-repo/db-reset-flow.sh` after a run).
- UC JWT/SAML hosting E2E: `node rust/scripts/e2e-jwt-flow.mjs <auth-url> <uc-url>` (seed `node rust/scripts/e2e-jwt-seed.mjs` first; see rust/JWT_SAML_E2E.md).
- UC CAS flow E2E: `node rust/scripts/e2e-cas-flow.mjs <auth-url> <uc-url>` (see rust/CAS_E2E.md).
- UC saved-redirect round-trip E2E: `node rust/scripts/e2e-saved-redirect.mjs <auth-url> <uc-url>` (seed `node rust/scripts/e2e-jwt-seed.mjs` first; see rust/SAVED_REDIRECT_E2E.md).
- Audit E2E: `node rust/scripts/e2e-audit.mjs <mgt-url>` (see rust/AUDIT_E2E.md).
- Identity-source sync E2E: `node rust/scripts/e2e-idp-sync.mjs` (uses Docker PostgreSQL/Redis and a fake provider; see rust/IDP_SYNC_E2E.md).
- RabbitMQ live smoke (not part of cargo test): `SPRING_RABBITMQ_HOST=localhost SPRING_RABBITMQ_PORT=5672 SPRING_RABBITMQ_USERNAME=brainid SPRING_RABBITMQ_PASSWORD=brainid SPRING_RABBITMQ_VIRTUALHOST=/ cargo run -p brainid-rabbitmq --example amqp_smoke`; consumer smoke: `... cargo run -p brainid-rabbitmq --example consumer_smoke`; session revocation consumer smoke: `... cargo run -p brainid-core --example session_revocation_smoke` (see rust/RABBITMQ_TRANSPORT.md).
- Mail delivery (SMTP consumer, template rendering, send records, MGT test endpoint): see `rust/MAIL_DELIVERY.md`.
- SMS delivery (Aliyun/Tencent/Qiniu HTTP providers, template resolution, send records, MGT test endpoint): see `rust/SMS_DELIVERY.md`.
- Scheduled maintenance tasks E2E: `node rust/scripts/e2e-scheduled-tasks.mjs` (temporary Postgres schema + Redis DB 13 + port 1996; see `rust/SCHEDULED_TASKS.md`).
- Open API E2E: `node rust/scripts/e2e-openapi-flow.mjs <openapi-url>` (the script resets the `e2e-openapi-seed.mjs` fixture; clean up with `node rust/scripts/e2e-openapi-seed.mjs --cleanup`); see `rust/OPENAPI_E2E.md`.
- `rust/DELIVERY_REPORT.md` — final delivery snapshot and evidence index.

## Rust resources

The Rust-owned copies of the i18n bundle, mail templates/content, SMS templates, the ip2region
database and the weak-password dictionary live under `crates/brainid-communal/resources/` and
`crates/brainid-support/resources/`. The Rust code includes only those copies.
