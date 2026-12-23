# BrainID Rust workspace

The Rust rewrite of the BrainID backend lives in this Cargo workspace. The directory tree mirrors the Java Gradle modules one-to-one:

- `crates/brainid-support`, `crates/brainid-communal`, `crates/brainid-core`, `crates/brainid-rabbitmq`, `crates/brainid-audit`, `crates/brainid-synchronizer`
- `crates/brainid-application/{brainid-application-all,brainid-application-core,brainid-application-cas,brainid-application-form,brainid-application-jwt,brainid-application-oidc,brainid-application-saml}`
- `crates/brainid-authentication/{brainid-authentication-all,brainid-authentication-core,brainid-authentication-dingtalk,brainid-authentication-feishu,brainid-authentication-mail,brainid-authentication-sms}`
- `crates/brainid-identity-source/{brainid-identity-source-all,brainid-identity-source-core,brainid-identity-source-dingtalk,brainid-identity-source-feishu}`
- `crates/brainid-protocol/{brainid-protocol-all,brainid-protocol-core,brainid-protocol-cas,brainid-protocol-form,brainid-protocol-jwt,brainid-protocol-oidc,brainid-protocol-saml}`
- `apps/brainid-auth`, `apps/brainid-uc`, `apps/brainid-mgt`, `apps/brainid-open-api`

## Commands

```sh
# from the repository root, with ~/.cargo/bin on PATH
cargo fmt --all --check
cargo clippy --workspace --all-targets -- -D warnings
cargo test --workspace
cargo build --workspace
```

Run an app (the original ports are 1990 for auth, 1989 for UC, 1898 for MGT, 1988 for Open API; `PORT` overrides):

```sh
PORT=1990 cargo run -p brainid-auth
```

Environment variables follow the Java application: `SPRING_DATASOURCE_URL` (JDBC or postgres URL), `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SPRING_DATA_REDIS_HOST`, `SPRING_DATA_REDIS_PORT`, `SPRING_DATA_REDIS_DATABASE` (default 9), `SPRING_RABBITMQ_*`, `BRAINID_ELASTICSEARCH_URIS`, `BRAINID_SERVER_AUTHPUBLICBASEURL`, `BRAINID_SERVER_UCPUBLICBASEURL`, `BRAINID_SERVER_MGTPUBLICBASEURL`, `BRAINID_SERVER_OPENAPIPUBLICBASEURL`, `BRAINID_SESSION_COOKIE_DOMAIN`, `SERVER_SERVLET_SESSION_COOKIE_SECURE`. `SPRING_RABBITMQ_HOST/PORT/USERNAME/PASSWORD/VIRTUALHOST` default to localhost:5672, brainid/brainid and vhost `/`; without any RabbitMQ setting the mail/SMS OTP publishers stay disabled and keep the old unavailable/log-only fallbacks, and the auth/uc/mgt apps start no RabbitMQ consumers or connection attempts (see `rust/RABBITMQ_TRANSPORT.md`). With RabbitMQ configured the mail consumers deliver through SMTP using the stored `message.setting.email_provider` config (see `rust/MAIL_DELIVERY.md`); SMTP retry/interval settings use `BRAINID_MESSAGE_MAIL_*`. The SMS consumers deliver through the stored `message.setting.sms_provider` config via Aliyun, Tencent or Qiniu HTTP APIs (see `rust/SMS_DELIVERY.md`).

## Deployment

- `rust/DEPLOYMENT.md` — Rust drop-in deployment (Dockerfile.rust, nginx static SPA hosting, compose overlay, acceptance evidence).

## Equivalence evidence (rust-anything)

Artifacts live in `rust/`: `RULES.md`, `DECISIONS.md`, `app-cases/`, `record/`, `scripts/`.

```sh
# start the Java original (auth app; needs the local PostgreSQL/Redis/RabbitMQ/Elasticsearch)
rust/scripts/run-java-app.sh auth 1990

# replay the recorded HTTP cases against the Rust binary
SERVER_SERVLET_SESSION_COOKIE_SECURE=false BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1990 \
  rust-anything app replay . --build target/debug/brainid-auth
```

`rust/app-cases/replay-report.md` is the generated report. The Java original remains the recording reference; the Rust tree never calls it.

## Verification evidence

- `rust/EQUIVALENCE.md` — what is proven, by which command, and the known gaps.
- `rust/PARITY.md` — per-app replay cases.
- `rust/SCHEDULED_TASKS.md` — Spring `@Scheduled` runtime, lock keys/leases, wiring, E2E and
  residual gaps; `BRAINID_SCHEDULER_ENABLED=false` disables the auth scheduler during replays,
  `BRAINID_SCHEDULER_CRON_OVERRIDE` is the E2E-only cron hook.
- `rust/PORT_STATUS.md` — per-crate tests/status.
- `bash rust/scripts/verify-all.sh` — fmt, clippy, workspace tests and the four app replays.
- `python3 rust/scripts/route-coverage.py` — static-prefix OpenAPI route coverage (181/194 literal hits, the other 13 are built dynamically and wired).
- auth replays need `python3 rust/app-cases/seed-auth-session.py` (verify-replays.sh runs it).
- mgt replays need `python3 rust/record/mgt-repo/seed-admin-session.py` (verify-replays.sh runs it) and the `effects.db_reset` script `rust/record/mgt-repo/db-reset-flow.sh` between passes.
- uc replays need `python3 rust/record/uc-repo/seed-uc-session.py` (verify-replays.sh runs it).
- Auth login E2E: `node rust/scripts/e2e-auth-login.mjs <java-url> <rust-url>` (see rust/AUTH_E2E.md).
- OIDC authorization-code E2E: `node rust/scripts/e2e-oidc-flow.mjs <java-url> <rust-url>` (see rust/OIDC_E2E.md).
- UC OIDC client login/logout E2E: `node rust/scripts/e2e-uc-oidc-client.mjs <java-auth-url> <java-uc-url> <rust-auth-url> <rust-uc-url>` (see rust/UC_OIDC_E2E.md).
- MGT OIDC client login/logout E2E: `node rust/scripts/e2e-mgt-oidc-client.mjs <java-auth-url> <java-mgt-url> <rust-auth-url> <rust-mgt-url>` (see rust/MGT_OIDC_E2E.md and apps/brainid-mgt/MGT_OIDC_CLIENT.md; restore admin fields with `MGT_DB_RESET_CLEAN_ONLY=1 sh rust/record/mgt-repo/db-reset-flow.sh` after a run).
- UC JWT/SAML hosting E2E: `node rust/scripts/e2e-jwt-flow.mjs <java-auth-url> <java-uc-url> <rust-auth-url> <rust-uc-url>` (seed `node rust/scripts/e2e-jwt-seed.mjs` first; see rust/JWT_SAML_E2E.md).
- UC saved-redirect round-trip E2E: `node rust/scripts/e2e-saved-redirect.mjs <java-auth-url> <java-uc-url> <rust-auth-url> <rust-uc-url>` (seed `node rust/scripts/e2e-jwt-seed.mjs` first; see rust/SAVED_REDIRECT_E2E.md).
- RabbitMQ live smoke (not part of cargo test): `SPRING_RABBITMQ_HOST=localhost SPRING_RABBITMQ_PORT=5672 SPRING_RABBITMQ_USERNAME=brainid SPRING_RABBITMQ_PASSWORD=brainid SPRING_RABBITMQ_VIRTUALHOST=/ cargo run -p brainid-rabbitmq --example amqp_smoke`; consumer smoke: `... cargo run -p brainid-rabbitmq --example consumer_smoke`; session revocation consumer smoke: `... cargo run -p brainid-core --example session_revocation_smoke` (see rust/RABBITMQ_TRANSPORT.md).
- Mail delivery (SMTP consumer, template rendering, send records, MGT test endpoint): see `rust/MAIL_DELIVERY.md`.
- SMS delivery (Aliyun/Tencent/Qiniu HTTP providers, template resolution, send records, MGT test endpoint): see `rust/SMS_DELIVERY.md`.
- Scheduled maintenance tasks E2E: `node rust/scripts/e2e-scheduled-tasks.mjs` (temporary Postgres schema + Redis DB 13 + port 1996; see `rust/SCHEDULED_TASKS.md`).
- Open API E2E: `node rust/scripts/e2e-openapi-flow.mjs <java-openapi-url> <rust-openapi-url>` (the script resets the `e2e-openapi-seed.mjs` fixture; clean up with `node rust/scripts/e2e-openapi-seed.mjs --cleanup`); see `rust/OPENAPI_E2E.md`.- `rust/DELIVERY_REPORT.md` — final delivery snapshot and evidence index.

## Rust resources

Rust-owned copies of the i18n bundle, mail templates/content, SMS templates, the ip2region database and the weak-password dictionary live under `crates/brainid-communal/resources/` and `crates/brainid-support/resources/`. Rust code never includes Java `src/main/resources` files.