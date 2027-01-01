# Deployment Rules

These rules apply to runtime defaults, the toolchain pin, container image construction and
deployment configuration.

## Runtime defaults and toolchain

- Runtime defaults live in `config/default.toml` under an `[env]` table keyed by environment
  variable name. Each service loads them through `brainid_support::config` at startup; an
  explicit non-empty environment variable always wins, otherwise a non-empty `NAME_FILE` path is
  read (trimmed) as a secret file (`*_FILE` convention), with the `config/default.toml` default
  as the fallback. The
  Rust toolchain is pinned to `1.101.0` in `rust-toolchain.toml`; keep CI and `Dockerfile`
  aligned with it. `BRAINID_CONFIG_FILE` overrides the file path and the container uses
  `/app/config/default.toml`.

## Container deployment

- The root `Dockerfile` builds the Rust deployment image: Bun builds the three SPAs, Cargo builds
  the four Rust applications in release mode with the pinned 1.101.0 toolchain, and the runtime
  stage (Debian with nginx and supervisord) starts as root only to drop privileges: nginx workers
  run as `www-data`, and the four Rust services run as the unprivileged `brainid` user
  (UID/GID 10001). `/app/bin`, `/app/frontends`, `/app/config`, `/app/run`, `/usr/local/bin` and
  the nginx templates are root-owned and read-only to the services; only `/data` and `/app/logs`
  are writable by `brainid`. Base images and scanner images are pinned by digest, and
  `rust-toolchain.toml`, CI and the Dockerfile share the exact Rust version. The image contains
  the four `brainid-{auth,uc,mgt,open-api}` binaries and the static SPAs served by nginx.
  Container images are published manually from a local machine, never by CI: build a multi-arch
  image (`linux/amd64` and `linux/arm64`) for
  `ccr.ccs.tencentyun.com/tolim/brainid:<version>` and `:latest` as described in
  `.agents/rules/release.md`, then generate the signed release manifest / SBOM with
  `scripts/release-sign.sh` and deploy by digest. The Dockerfile cross-compiles both directions
  from an amd64 or arm64 build host. For a locally built image, use the optional overlay:
  `docker compose -f deploy/docker-compose.yml -f deploy/docker-compose.rust.yml up -d`.
- The container uses a read-only root filesystem, drops all Linux capabilities except the
  minimum supervisord needs to drop privileges (`CHOWN`, `DAC_OVERRIDE`, `KILL`, `SETGID`,
  `SETUID`), sets `no-new-privileges:true` and `ulimits.core=0`, and mounts tmpfs over
  `/tmp`, `/app/run`, `/etc/nginx/conf.d`, `/var/lib/nginx` and `/var/log/nginx`; nginx listens
  on `8080`/`8443`. The 1Panel compose file publishes `8080` as host `18080` behind the
  TLS-terminating reverse proxy. Upgrading a deployment created before the unprivileged image
  requires
  `docker run --rm -v <stack>_mgt-home:/data -v <stack>_app-logs:/app/logs alpine:3 chown -R 10001:10001 /data /app/logs`
  so the data and log volumes stay writable. TLS certificates under `deploy/certs/` are read by
  the root nginx master before workers drop to `www-data`, so the private key must be root-only
  (`chown root:root deploy/certs/privkey.pem && chmod 600 deploy/certs/privkey.pem`) and no
  longer needs UID 10001 access.
- Run the application with `docker compose -f deploy/docker-compose.yml up -d` after logging in
  to the registry with `docker login ccr.ccs.tencentyun.com`. That generic compose file runs only
  the application container and expects external middleware: PostgreSQL
  (`jdbc:postgresql://host.docker.internal:5432/brainid` by default), Redis, RabbitMQ, and
  Elasticsearch defaults resolve to `host.docker.internal`, so the shipped defaults work when
  the middleware runs on the Docker host. Every setting — middleware connection settings,
  domains, OIDC client secrets, public base URLs, ports — is an environment variable; required
  secrets have no fallback, so copy `deploy/.env.example` to `deploy/.env`, `chmod 600
  deploy/.env`, and set `BRAINID_DATASOURCE_PASSWORD`, `BRAINID_RABBITMQ_PASSWORD`,
  `BRAINID_AUTH_CLIENTS_UC_SECRET`, `BRAINID_AUTH_CLIENTS_MGT_SECRET`,
  `BRAINID_AUTH_UC_CLIENT_SECRET`, and `BRAINID_AUTH_MGT_CLIENT_SECRET` (the paired auth and
  client values must match). Compose images default to `BRAINID_VERSION` (the OCI projection of
  the current release version, `MAJOR.MINOR.BUILD.PATCH-RYYYY`, for example `1.0.1.1-R2027`) and
  can be pinned to an immutable digest with `BRAINID_IMAGE`; never deploy the mutable `:latest`
  tag. Every setting `NAME` also supports a `NAME_FILE` secret file (explicit non-empty
  `NAME` wins, the file is trimmed) for `docker run`/systemd/Kubernetes deployments; mount secret
  files read-only with mode `0400`. It publishes host `8080`/`8443` and runs in plain-HTTP mode
  on the `*.localhost` domains.
- `deploy/docker-compose-1panel.yml` is the private 1Panel deployment: it carries the deployment
  configuration inline (domains, OIDC client secrets, PostgreSQL, Redis, RabbitMQ, and
  Elasticsearch connection settings, the https public base URLs, the `1panel-network`
  attachment, and the host `18080` publication) using placeholders only (no inline secret
  values), and runs only the application container; the middleware services are external and
  resolve by container name on `1panel-network`. It selects the release image via
  `BRAINID_VERSION` (the OCI image tag) / `BRAINID_IMAGE` (no mutable `:latest`), applies the
  same hardening, and defaults `BRAINID_SESSION_COOKIE_SAME_SITE` to `lax`.
- TLS certificates for the four domains go in `deploy/certs/` as `fullchain.pem` and
  `privkey.pem`. The image serves TLS from them by default; `BRAINID_HTTP_ONLY=true` serves
  plain HTTP on `8080` and is the generic stack's local default and the 1Panel mode behind the
  external TLS-terminating proxy. The generic and 1Panel stacks default session cookies to
  `Secure=true` and `SameSite=lax`; when a deployment terminates TLS itself set
  `BRAINID_SESSION_COOKIE_SAME_SITE=none` only if a cross-site POST must carry the session
  cookie, and set `BRAINID_SESSION_COOKIE_DOMAIN` to the shared parent domain of the four hosts.
- Middleware connections default to plaintext (`redis://`, `amqp://`) with validated scheme,
  host and port. Set `BRAINID_REDIS_TLS=true` to connect to Redis over `rediss://` (rustls,
  system trust store, certificate and hostname verification) and `BRAINID_RABBITMQ_TLS=true`
  for `amqps://` with default port `5671`; the Redis crate enables `tokio-rustls-comp` and lapin
  uses its default rustls backend. Custom private CAs must be added to the OS trust store
  (`ca-certificates` is installed in the runtime image).
- Each process derives its public base URL (`brainid.server.*-public-base-url`, used by OIDC
  issuers, SSO callbacks, and email links) from its domain and the TLS mode in
  `deploy/scripts/run-rust.sh`; override `BRAINID_SERVER_[AUTH|MGT|UC|OPENAPI]PUBLICBASEURL`
  in the environment when the external URL differs. When a proxy terminates TLS, always set the
  four URLs to the https addresses: the derived `http://` URLs break OIDC redirect validation.
- All four Rust services apply pending migrations automatically at startup through
  `brainid_core::migrations`, using the same Liquibase XML files and `brainid_changelog_table`
  history, so existing deployments upgrade in place without a manual migration step. The
  optional `bash scripts/bootstrap-db.sh` can pre-apply the same changelogs from a checkout
  (using the `liquibase` CLI when present, otherwise the digest-pinned `liquibase/liquibase`
  Docker image, with the JDBC driver verified against its pinned SHA-256); it reads
  `BRAINID_DATASOURCE_*` and is idempotent. The database password reaches Liquibase through
  `LIQUIBASE_COMMAND_PASSWORD` (`docker run -e LIQUIBASE_COMMAND_PASSWORD`), never through
  command-line arguments. The Rust migrator and the script take the same
  `brainid_changelog_lock_table` lock row as Liquibase, so they wait for each other instead of
  applying DDL concurrently. The script only manages the schema; it does not seed rows.
- `brainid-mgt` runs the Rust system initializers in `apps/brainid-mgt/src/initializer.rs`
  before serving. They create, when missing, the legacy fallback `security.aes_secret` (a random
  32-byte base64 key), the root organization, the `geoip.config` default, the `parsonbyte`
  administrator with root membership, and the three default app groups; existing rows are never
  overwritten. Production deployments should set an external AES-256 master key through
  `BRAINID_SECURITY_AESMASTERKEY` (or `BRAINID_SECURITY_AESMASTERKEY_FILE`); it takes precedence
  over `security.aes_secret`, is validated at startup, and is never stored in the database. New
  ciphertext uses the versioned `v1:` AES-GCM envelope and legacy rows are re-encrypted on
  startup when the master key is present; signing private keys, IdP app secrets and application
  client secrets use AES-GCM envelopes (client secrets additionally store an Argon2id verifier).
  The initial administrator password is random and written to `$HOME/.brainid/secrets/initialAdminPassword`
  (`/data/.brainid/secrets/initialAdminPassword` in the container) with owner-only permissions;
  set `BRAINID_INITIAL_PASSWORD_TYPE=value` and `BRAINID_INITIAL_PASSWORD_VALUE` to use a fixed
  initial password instead. The other applications do not run these initializers. New schema
  changes go into `migrations/db/*.xml` and are included from the master changelog. Outbound
  webhook and logout-notification URLs pass through `brainid_support::security::outbound`
  (HTTPS required except explicitly opted-in loopback, loopback/private/link-local/metadata
  destinations rejected by default, resolved IPs pinned against rebinding).
- Each application exposes `/actuator/health`, `/actuator/health/readiness` and
  `/actuator/health/liveness` on its own port; the container health check probes readiness and
  `/healthz` through nginx (every HTTP and HTTPS domain server serves `/healthz`), and the nginx
  templates return 404 for `/actuator/`. Actuator metrics are not implemented by the Rust
  applications.
