# Rust deployment

BrainID deploys as one container image that runs the four Rust applications (`brainid-auth`,
`brainid-uc`, `brainid-mgt`, `brainid-open-api`) and nginx under supervisord. nginx serves the
built auth, UC, and console SPAs and proxies API, protocol, and health paths to the applications.
The original Java implementation has been removed; the image requires no Java runtime.

See the root [README](../README.md) for the quick start, environment variables, and TLS setup.

## Files

- `Dockerfile` — self-contained multi-stage image at the repository root. Bun builds the three
  SPAs, Cargo builds the four applications in release mode, and the runtime stage copies the
  binaries, static SPAs, nginx templates, and supervisord configuration into a Debian image with
  nginx and supervisord. The container runs as the unprivileged user `brainid` (UID/GID 10001).
  Build it with `docker build -t ccr.ccs.tencentyun.com/tolim/brainid:$(cat VERSIONS) .`.
- `Dockerfile.rust` — local fast path that packages prebuilt Linux artifacts staged under
  `rust/deploy/artifacts/` into the same runtime image. `bash rust/scripts/build-rust-deploy.sh`
  builds the shared runtime stage (`Dockerfile --target runtime`), builds missing SPAs, compiles
  the four applications for Linux inside a Rust build container, stages the artifacts, and
  builds `brainid-rust:local`.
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
- `rust/scripts/accept-rust-deploy.sh` — Playwright browser smoke against a deployed stack.

## Build and run

```sh
# published image
docker login ccr.ccs.tencentyun.com
docker compose -f deploy/docker-compose.yml up -d

# local image built from prebuilt artifacts (fast path)
bash rust/scripts/build-rust-deploy.sh
docker compose -f deploy/docker-compose.yml -f deploy/docker-compose.rust.yml up -d

# or build the self-contained image directly
docker build -t ccr.ccs.tencentyun.com/tolim/brainid:$(cat VERSIONS) .
BRAINID_VERSION=$(cat VERSIONS) docker compose -f deploy/docker-compose.yml up -d
```

The three SPAs are served on the `sso`, `uc`, and `mgt` domains; Open API has no SPA. The
container health check probes `/actuator/health/readiness` on the four application ports (1990,
1898, 1989, 1988) and `http://127.0.0.1:8080/healthz` through nginx.

## Database bootstrap

The Rust applications never migrate the database or create an administrator at startup. On a
fresh PostgreSQL database run:

```sh
bash rust/scripts/bootstrap-db.sh
```

with `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` set
(the URL accepts the JDBC `jdbc:postgresql://` form or a plain `postgres://` URL) and
`BRAINID_BOOTSTRAP_ADMIN_PASSWORD` set to the password for the baseline `parsonbyte`
administrator (`BRAINID_E2E_ADMIN_PASSWORD` is accepted as a fallback). The script uses `psql`,
or a Dockerized `postgres:17-alpine` client when `psql` is absent, and needs Node.js 24.7+ when
it creates the administrator or the AES secret. It applies `rust/db/schema.sql` when the schema
is absent, seeds the baseline data from `rust/db/seed.sql`, and is idempotent: an existing
administrator is never overwritten.

On a fresh database the bootstrap generates a random 32-byte `security.aes_secret` (base64); the
optional base64 `BRAINID_BOOTSTRAP_AES_SECRET` overrides the generated key. An existing secret
is preserved and never overwritten by later runs. Back it up: provider and account secrets are
encrypted with it, so rotating it after encrypted values exist loses decryptability. See
[DB_BOOTSTRAP.md](DB_BOOTSTRAP.md) for the full procedure and CI interface.

## Verification evidence (recorded 2026-12-23, local Docker)

- `bash rust/scripts/verify-all.sh`: format and clippy clean, `cargo test --workspace` = 1655
  passed, and the four rust-anything HTTP replays = 314/314 (auth 12, UC 25, management 272,
  Open API 5).
- `brainid-web` Playwright smoke: 27 passed against the deployed Rust container
  (`brainid-rust:local` in `brainid-brainid-1`) with `BRAINID_E2E_BROWSER_CHANNEL=chrome`.

## Known differences from the former Java implementation

- Static SPA responses are served by nginx, so the former implementation's `FrontendCacheFilter`
  extras (request-id, Visit-Id cookie, Content-Language on index.html) are not replicated on SPA
  responses; cache headers and the SPA fallback semantics are.
- The Rust apps implement `/actuator/health`, `/actuator/health/readiness`, and
  `/actuator/health/liveness` but not `/actuator/metrics`. Readiness returns `{"status":"UP"}`
  without probing PostgreSQL, Redis, RabbitMQ, or Elasticsearch.
- `GET /` on the Open API domain returns a Rust 404 JSON response instead of a 200 error envelope.
- The Elasticsearch audit client reads `BRAINID_ELASTICSEARCH_URIS` only; the Compose
  `SPRING_ELASTICSEARCH_USERNAME`/`SPRING_ELASTICSEARCH_PASSWORD` values are not used for
  authentication.
- There is no first-boot random administrator password file; the bootstrap seeds the
  administrator with the password supplied in the environment.
