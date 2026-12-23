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
The Rust workspace is the only backend implementation.

## Commands

```sh
# from the repository root, with ~/.cargo/bin on PATH
cargo fmt --all --check
cargo clippy --workspace --all-targets -- -D warnings
cargo test --workspace
cargo build --workspace
bash scripts/verify-all.sh   # fmt, clippy, and workspace tests
```

On a fresh PostgreSQL database run `bash scripts/bootstrap-db.sh` before starting an app to apply
the Liquibase schema. `brainid-mgt` creates missing baseline rows and the initial administrator
at startup; the other applications do not migrate or seed. See `docs/DB_BOOTSTRAP.md`.

Run an app (default ports are 1990 for auth, 1989 for UC, 1898 for MGT, 1988 for Open API; `PORT` overrides):

```sh
PORT=1990 cargo run -p brainid-auth
PORT=1898 cargo run -p brainid-mgt
PORT=1989 cargo run -p brainid-uc
PORT=1988 cargo run -p brainid-open-api
```

Configuration uses environment variables (`BRAINID_DATASOURCE_URL` accepts a JDBC `jdbc:postgresql://`
or a plain `postgres://` URL, `BRAINID_DATASOURCE_USERNAME`, `BRAINID_DATASOURCE_PASSWORD`,
`BRAINID_REDIS_HOST`, `BRAINID_REDIS_PORT`, `BRAINID_REDIS_DATABASE` (default 9),
`BRAINID_RABBITMQ_*`, `BRAINID_ELASTICSEARCH_URIS`, `BRAINID_SERVER_*PUBLICBASEURL`,
`BRAINID_SESSION_COOKIE_DOMAIN`, `BRAINID_SESSION_COOKIE_SECURE`). Root
[README.md](../README.md#configuration) has the complete environment table. Without any RabbitMQ
setting the apps start no consumers or connection attempts and mail/SMS publishers keep their
unavailable/log-only fallbacks (see `docs/RABBITMQ_TRANSPORT.md`). With RabbitMQ configured the
mail consumers deliver through SMTP using the stored `message.setting.email_provider` config (see
`docs/MAIL_DELIVERY.md`); SMTP retry settings use `BRAINID_MESSAGE_MAIL_*`. The SMS consumers
deliver through the stored `message.setting.sms_provider` config via Aliyun, Tencent or Qiniu HTTP
APIs (see `docs/SMS_DELIVERY.md`).

## Deployment

- The root `Dockerfile` builds the self-contained Rust image (Bun-built SPAs, Cargo release binaries, nginx and supervisord).
- `deploy/` holds the compose files, nginx templates, supervisord config, and runtime scripts; `docs/DEPLOYMENT.md` documents the image layout, deployment steps, and the fresh-database bootstrap.

## Verification

`bash scripts/verify-all.sh` runs `cargo fmt --all --check`, `cargo clippy --workspace
--all-targets -- -D warnings`, and `cargo test --workspace`, then the Rust-native auth HTTP
contract smoke test (`apps/brainid-auth/tests/http_contract.rs`) against local PostgreSQL and
Redis. End-to-end checks that need a live PostgreSQL/Redis/RabbitMQ/Elasticsearch stack are
separate runnable scripts:

- `python3 scripts/route-coverage.py` — static-prefix OpenAPI route coverage check.
- Auth login E2E: `node scripts/e2e-auth-login.mjs <base-url>` (see `docs/AUTH_E2E.md`).
- Auth residual E2E: `node scripts/e2e-auth-residual.mjs <auth-url>`.
- OIDC authorization-code E2E: `node scripts/e2e-oidc-flow.mjs <base-url>` (see `docs/OIDC_E2E.md`).
- App-scoped OIDC E2E: `node scripts/e2e-oidc-app.mjs <base-url>` (see `docs/OIDC_APP_E2E.md`).
- UC OIDC client login/logout E2E: `node scripts/e2e-uc-oidc-client.mjs <auth-url> <uc-url>` (see `docs/UC_OIDC_E2E.md`).
- MGT OIDC client login/logout E2E: `node scripts/e2e-mgt-oidc-client.mjs <auth-url> <mgt-url>` (see `docs/MGT_OIDC_E2E.md` and `apps/brainid-mgt/MGT_OIDC_CLIENT.md`).
- UC JWT/SAML hosting E2E: `node scripts/e2e-jwt-flow.mjs <auth-url> <uc-url>` (seed `node scripts/e2e-jwt-seed.mjs` first; see `docs/JWT_SAML_E2E.md`).
- UC CAS flow E2E: `node scripts/e2e-cas-flow.mjs <auth-url> <uc-url>` (see `docs/CAS_E2E.md`).
- UC saved-redirect round-trip E2E: `node scripts/e2e-saved-redirect.mjs <auth-url> <uc-url>` (seed `node scripts/e2e-jwt-seed.mjs` first; see `docs/SAVED_REDIRECT_E2E.md`).
- Audit E2E: `node scripts/e2e-audit.mjs <mgt-url>` (see `docs/AUDIT_E2E.md`).
- Identity-source sync E2E: `node scripts/e2e-idp-sync.mjs` (uses Docker PostgreSQL/Redis and a fake provider; see `docs/IDP_SYNC_E2E.md`).
- RabbitMQ live smoke (not part of cargo test): `BRAINID_RABBITMQ_HOST=localhost BRAINID_RABBITMQ_PORT=5672 BRAINID_RABBITMQ_USERNAME=brainid BRAINID_RABBITMQ_PASSWORD=brainid BRAINID_RABBITMQ_VIRTUALHOST=/ cargo run -p brainid-rabbitmq --example amqp_smoke`; consumer smoke: `... cargo run -p brainid-rabbitmq --example consumer_smoke`; session revocation consumer smoke: `... cargo run -p brainid-core --example session_revocation_smoke` (see `docs/RABBITMQ_TRANSPORT.md`).
- Mail delivery (SMTP consumer, template rendering, send records, MGT test endpoint): see `docs/MAIL_DELIVERY.md`.
- SMS delivery (Aliyun/Tencent/Qiniu HTTP providers, template resolution, send records, MGT test endpoint): see `docs/SMS_DELIVERY.md`.
- Scheduled maintenance tasks E2E: `node scripts/e2e-scheduled-tasks.mjs` (temporary Postgres schema + Redis DB 13 + port 1996; see `docs/SCHEDULED_TASKS.md`).
- Open API E2E: `node scripts/e2e-openapi-flow.mjs <openapi-url>` (the script resets the `e2e-openapi-seed.mjs` fixture; clean up with `node scripts/e2e-openapi-seed.mjs --cleanup`); see `docs/OPENAPI_E2E.md`.

## Rust resources

The Rust-owned copies of the i18n bundle, mail templates/content, SMS templates, the ip2region
database and the weak-password dictionary live under `crates/brainid-communal/resources/` and
`crates/brainid-support/resources/`. The Rust code includes only those copies.
