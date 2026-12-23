# Rust deployment

BrainID deploys as one container image that runs the four Rust applications (`brainid-auth`,
`brainid-uc`, `brainid-mgt`, `brainid-open-api`) and nginx under supervisord. nginx serves the
built auth, UC, and console SPAs and proxies API, protocol, and health paths to the applications.
The original legacy implementation has been removed; the image requires no legacy runtime.

See the root [README](../README.md) for the quick start, environment variables, and TLS setup.

## Files

- `Dockerfile` — self-contained multi-stage image at the repository root. Bun builds the three
  SPAs, Cargo builds the four applications in release mode, and the runtime stage copies the
  binaries, static SPAs, nginx templates, and supervisord configuration into a Debian image with
  nginx and supervisord. The container runs as the unprivileged user `brainid` (UID/GID 10001).
  Build it with `docker build -t ccr.ccs.tencentyun.com/tolim/brainid:$(cat VERSIONS) .`.
- `deploy/docker-compose.yml` — general-purpose single-container stack; uses
  `ccr.ccs.tencentyun.com/tolim/brainid:${BRAINID_VERSION:-latest}` and expects external
  PostgreSQL, Redis, RabbitMQ, and Elasticsearch (defaults point at `host.docker.internal`).
- `deploy/docker-compose.rust.yml` — optional overlay that changes the image to
  `${BRAINID_RUST_IMAGE:-brainid-rust:local}` for a locally built image.
- `deploy/docker-compose-1panel.yml` — private 1Panel stack on the external `1panel-network`.
- `deploy/scripts/run-rust.sh` — derives the four public base URLs from `BRAINID_*_DOMAIN`,
  `BRAINID_HTTP_ONLY`, and `BRAINID_HTTPS_PUBLIC_PORT`, sets `PORT` (auth 1990, mgt 1898, uc
  1989, open-api 1988), and execs `/app/bin/brainid-<component>`.
- `deploy/nginx/*.template` — nginx templates that serve `/app/frontends/<app>` with SPA
  fallback and reverse-proxy the API and protocol prefixes.
- `deploy/supervisord.conf` — runs auth, mgt, uc, open-api, and nginx.
- `scripts/accept-rust-deploy.sh` — Playwright browser smoke against a deployed stack.

## Build and run

```sh
# published image
docker login ccr.ccs.tencentyun.com
docker compose -f deploy/docker-compose.yml up -d

# local image built from the self-contained Dockerfile
docker build -t ccr.ccs.tencentyun.com/tolim/brainid:$(cat VERSIONS) .
BRAINID_VERSION=$(cat VERSIONS) docker compose -f deploy/docker-compose.yml up -d
```

The three SPAs are served on the `sso`, `uc`, and `mgt` domains; Open API has no SPA. The
container health check probes `/actuator/health/readiness` on the four application ports (1990,
1898, 1989, 1988) and `http://127.0.0.1:8080/healthz` through nginx.

## Database migrations and first-start initialization

The Rust applications do not run Liquibase migrations. On a fresh PostgreSQL database run:

```sh
bash scripts/bootstrap-db.sh
```

with `BRAINID_DATASOURCE_URL`, `BRAINID_DATASOURCE_USERNAME`, and `BRAINID_DATASOURCE_PASSWORD` set
(the URL accepts the JDBC `jdbc:postgresql://` form or a plain `postgres://` URL). The script
runs the Liquibase changelogs in `migrations/` (with the `liquibase` CLI if installed, otherwise
the Liquibase Docker image), only manages the schema, and is idempotent.

At startup, `brainid-mgt` runs the Rust system initializers from
`apps/brainid-mgt/src/initializer.rs`. It creates, when missing, `security.aes_secret` (a random
32-byte base64 key), the root organization, the `geoip.config` setting, the three default app
groups, and the `parsonbyte` administrator with root-organization membership. Existing rows are
never overwritten. The initial password is random and written to
`$HOME/.brainid/secrets/initialAdminPassword` (in the container:
`/data/.brainid/secrets/initialAdminPassword`); set `BRAINID_INITIAL_PASSWORD_TYPE=value` and
`BRAINID_INITIAL_PASSWORD_VALUE` to choose a fixed initial password instead.

Back up the generated `security.aes_secret` from `brainid_setting`: provider and account secrets
are encrypted with it, so rotating it after encrypted values exist loses decryptability. See
[DB_BOOTSTRAP.md](DB_BOOTSTRAP.md) for the full procedure and CI interface.

## Verification evidence (2026-12-23, local Docker)

- `bash scripts/verify-all.sh`: format and clippy clean, `cargo test --workspace` passed.
- `web` Playwright smoke: 27 passed against the deployed Rust container
  (`brainid-rust:local` in `brainid-brainid-1`) with `BRAINID_E2E_BROWSER_CHANNEL=chrome`.

## Known differences from the former legacy implementation

- Static SPA responses are served by nginx, so the former implementation's `FrontendCacheFilter`
  extras (request-id, Visit-Id cookie, Content-Language on index.html) are not replicated on SPA
  responses; cache headers and the SPA fallback semantics are.
- The Rust apps implement `/actuator/health`, `/actuator/health/readiness`, and
  `/actuator/health/liveness` but not `/actuator/metrics`. Readiness returns `{"status":"UP"}`
  without probing PostgreSQL, Redis, RabbitMQ, or Elasticsearch.
- `GET /` on the Open API domain returns a Rust 404 JSON response instead of a 200 error envelope.
- The Elasticsearch audit client reads `BRAINID_ELASTICSEARCH_URIS` only; the Compose
  `BRAINID_ELASTICSEARCH_USERNAME`/`BRAINID_ELASTICSEARCH_PASSWORD` values are not used for
  authentication.
- Liquibase schema migrations are run by `scripts/bootstrap-db.sh` instead of by each
  application at startup; the first-start data initializers run in `brainid-mgt`.
