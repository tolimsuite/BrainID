# Local Real-Flow Runbook

Concrete commands for exercising BrainID's real main flows. Use the container path for
end-to-end OIDC/CSRF/session flows; the source path covers backend/SDK calls and non-authenticated
page-level API work. All evidence (screenshots, traces, logs, manifest) goes to a temporary
directory; never commit it. Do not disable CSRF, TLS, auth or rate limiting to make a flow pass.

## Container path (CI E2E layout, recommended for full flows)

This mirrors the `e2e` job in `.github/workflows/ci.yml`, plus a repeatable reset step. It assumes
Docker Desktop (macOS/Windows), where `host.docker.internal` reaches host-loopback middleware. On
native Linux Docker Engine, `host-gateway` cannot reach middleware bound to `127.0.0.1`: expose
the middleware on an address reachable from the Docker bridge or run the app with host networking
and `localhost` URLs before using this path.

0. From the repository root, reset any previous local stack (this deletes local volumes and data).
   Required compose variables are supplied inline so the reset cannot silently no-op when they are
   unset:

   ```bash
   (cd "$(git rev-parse --show-toplevel)" && \
     BRAINID_DATASOURCE_PASSWORD=unused BRAINID_RABBITMQ_PASSWORD=unused \
     BRAINID_AUTH_CLIENTS_UC_SECRET=unused BRAINID_AUTH_CLIENTS_MGT_SECRET=unused \
     BRAINID_AUTH_UC_CLIENT_SECRET=unused BRAINID_AUTH_MGT_CLIENT_SECRET=unused \
     docker compose -f deploy/docker-compose.yml -f deploy/docker-compose.rust.yml \
       down -v --remove-orphans && \
     docker compose -f deploy/docker-compose.local.yml down -v)
   ```

   Verify no BrainID stack containers or volumes remain (`docker ps -a --filter name=brainid`,
   `docker volume ls | grep brainid`) and that the commands exited 0 before continuing; if the
   reset fails, stop and report it instead of continuing with stale state.

1. Start loopback middleware (PostgreSQL, Redis, RabbitMQ, Elasticsearch):

   ```bash
   docker compose -f deploy/docker-compose.local.yml up -d
   ```

2. Build the local image and expose the four `*.localhost` hosts:

   ```bash
   export BRAINID_RUST_IMAGE=brainid-rust:local
   docker buildx build --platform linux/amd64 --load -t brainid-rust:local \
     --build-arg BRAINID_VERSION="$(tr -d '[:space:]' < VERSIONS)" \
     --build-arg BRAINID_REVISION="$(git rev-parse HEAD)" \
     --build-arg SOURCE_DATE_EPOCH="$(git log -1 --format=%ct)" \
     --provenance=false --sbom=false .
   mkdir -p deploy/certs
   grep -q 'sso.localhost' /etc/hosts \
     || echo '127.0.0.1 sso.localhost mgt.localhost uc.localhost openapi.localhost' \
        | sudo tee -a /etc/hosts
   ```

3. Export the runtime configuration (middleware credentials match
   `deploy/docker-compose.local.yml`) and start the hardened stack:

   ```bash
   export BRAINID_HTTP_ONLY=true
   export BRAINID_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/brainid
   export BRAINID_DATASOURCE_USERNAME=brainid
   export BRAINID_DATASOURCE_PASSWORD=brainid
   export BRAINID_REDIS_HOST=host.docker.internal
   export BRAINID_RABBITMQ_HOST=host.docker.internal
   export BRAINID_RABBITMQ_USERNAME=brainid
   export BRAINID_RABBITMQ_PASSWORD=brainid
   export BRAINID_ELASTICSEARCH_URIS=http://host.docker.internal:9200
   export BRAINID_AUTH_CLIENTS_UC_SECRET=local-uc-secret
   export BRAINID_AUTH_CLIENTS_MGT_SECRET=local-mgt-secret
   export BRAINID_AUTH_UC_CLIENT_SECRET=local-uc-secret
   export BRAINID_AUTH_MGT_CLIENT_SECRET=local-mgt-secret
   export BRAINID_INITIAL_PASSWORD_TYPE=value
   export BRAINID_INITIAL_PASSWORD_VALUE=brainid.cn
   docker compose -f deploy/docker-compose.yml -f deploy/docker-compose.rust.yml \
     up -d --wait --wait-timeout 420
   ```

   The Authentication Center runs at `http://sso.localhost:8080`, the Admin Console at
   `http://mgt.localhost:8080`, and the User Center at `http://uc.localhost:8080`; the initial
   administrator is `parsonbyte` with password `brainid.cn` (the first sign-in may force a password
   reset, depending on prior runs). The CI e2e job runs `bash scripts/bootstrap-db.sh` against its
   PostgreSQL service before building; the services also apply pending migrations at startup, so
   on a freshly reset local stack that step is optional (run it from the host only if you want the
   schema pre-applied before the first start).

4. From the repository root, run Playwright with the URL overrides used by the CI e2e job
   (subshell keeps the repository root as the working directory for step 5):

   ```bash
   (
     cd web
     bun install --frozen-lockfile
     bunx playwright install chromium   # once per machine
     BRAINID_E2E_AUTH_URL=http://sso.localhost:8080 \
     BRAINID_E2E_MGT_URL=http://mgt.localhost:8080 \
     BRAINID_E2E_UC_URL=http://uc.localhost:8080 \
     BRAINID_E2E_ADMIN_PASSWORD=brainid.cn \
     BRAINID_E2E_TARGET_PASSWORD=Brainid@2026 \
     bun run test:e2e
   )
   ```

5. From the repository root, tear down (same inline variables as step 0):

   ```bash
   (cd "$(git rev-parse --show-toplevel)" && \
     BRAINID_DATASOURCE_PASSWORD=unused BRAINID_RABBITMQ_PASSWORD=unused \
     BRAINID_AUTH_CLIENTS_UC_SECRET=unused BRAINID_AUTH_CLIENTS_MGT_SECRET=unused \
     BRAINID_AUTH_UC_CLIENT_SECRET=unused BRAINID_AUTH_MGT_CLIENT_SECRET=unused \
     docker compose -f deploy/docker-compose.yml -f deploy/docker-compose.rust.yml \
       down -v --remove-orphans && \
     docker compose -f deploy/docker-compose.local.yml down -v)
   ```

## Source path (backend/SDK and non-authenticated page-level API work)

First start the local middleware and wait until PostgreSQL, Redis, RabbitMQ and Elasticsearch are
ready (this is the first part of README "Quick start → Run from source"):

```bash
docker compose -f deploy/docker-compose.local.yml up -d
```

Then use the export block in README "Quick start → Run from source"
(`BRAINID_DATASOURCE_PASSWORD=brainid`, `BRAINID_RABBITMQ_*`, the `local-uc-secret` /
`local-mgt-secret` pairs, and the `http://localhost:1990/1989/1898/1988` public base URLs), and:

```bash
bash scripts/bootstrap-db.sh
BRAINID_INITIAL_PASSWORD_TYPE=value BRAINID_INITIAL_PASSWORD_VALUE=brainid.cn \
  PORT=1898 cargo run -p brainid-mgt     # first: startup initializers
PORT=1990 cargo run -p brainid-auth
PORT=1989 cargo run -p brainid-uc
PORT=1988 cargo run -p brainid-open-api

cd web && bun install --frozen-lockfile
BRAINID_API_PROXY_TARGET=http://localhost:1989 bun run --filter @brainid/uc dev      # :4200
BRAINID_MGT_API_PROXY_TARGET=http://localhost:1898 bun run --filter @brainid/mgt dev # :4300
bun run --filter @brainid/auth dev                                                   # :4400
```

The authentication proxy defaults to `http://localhost:1990`; set `BRAINID_AUTH_PROXY_TARGET`
to override it. **Authenticated browser flows are container-path only by default**: the Umi
dev-server origins (4400/4200/4300) do not match the seeded first-party redirect URIs/public base
URLs, and the source auth URL does not serve the login SPA, so OIDC/CSRF sign-in will not complete
on the source path unless you override the public base URLs and proxies (for example auth public
base `http://localhost:4400` with a `/connect` proxy, UC/MGT public bases
`http://localhost:4200`/`4300`, and matching redirect URIs). Use the source path for backend/SDK
calls, direct API work and non-authenticated page-level rendering only.

## Required flow evidence

- Open the affected page in a real browser (browser MCP tools or Playwright), confirm no console
  errors or failed network requests, click the real button, submit valid and invalid forms,
  navigate forward/back, reload, and check persisted state, cookies, URL and routing.
- Save screenshots, browser console/network logs, server logs, response bodies and DB/Redis/
  RabbitMQ checks under a temporary directory (`mktemp -d`); redact secrets and tokens.
- For HTTP/protocol changes, exercise the real endpoints with cookies and CSRF tokens; the auth
  HTTP contract test is `BRAINID_HTTP_SMOKE=1 cargo test -p brainid-auth --test http_contract`
  with the datasource environment set. Existing scripted flows live in `scripts/e2e-*.mjs` and
  `web/e2e`.
- Re-run the flow after every fix and finish with the full verification commands for the
  affected areas.
