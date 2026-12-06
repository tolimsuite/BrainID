# Docker deployment

This directory runs the full BrainID stack with Docker Compose:

| Service | Container port | Host port | Purpose |
| --- | --- | --- | --- |
| `brainid-web` | 80 / 81 / 82 | 4200 / 4201 / 4202 | Nginx serving the OAuth sign-in, management and user-center SPAs and proxying `/apis` |
| `brainid-gateway` | 9000 | 9000 | Spring Cloud Gateway |
| `brainid` | 9527 | internal | Login, OAuth 2.0 / OIDC, SAML, CAS and user-center APIs |
| `brainid-mgpt` | 9526 | internal | Management API and scheduled jobs |
| `brainid-openapi` | 9525 | internal | REST and SCIM APIs guarded by application credentials |
| `postgres` | 5432 | 5432 | PostgreSQL 18 |
| `redis` | 6379 | 6379 | Redis 8 with AOF persistence |

## Prerequisites

- Docker with Compose v2.
- The BrainID database schema. BrainID does not create or migrate its schema at startup,
  so the schema must be imported before the applications can serve real traffic.

## First start

```bash
cd deploy
cp .env.example .env
```

Edit `.env` and replace every `replace-with-...` value. `JWT_SECRET` and `JWT_REFRESH_SECRET`
must each be at least 64 bytes because tokens are signed with HS512, and the OAuth and management
services must receive the same values.

Generate the OAuth RSA signing key set. The OAuth service refuses to start without it:

```bash
node scripts/generate-jwks.mjs
```

When Node.js is not installed on the host:

```bash
mkdir -p secrets
docker run --rm --user "$(id -u):$(id -g)" \
  -v "$PWD/scripts:/scripts:ro" -v "$PWD/secrets:/out" \
  node:24-bookworm-slim node /scripts/generate-jwks.mjs /out/oauth-jwks.json
```

The file is written to `deploy/secrets/oauth-jwks.json`, is mounted read-only into the OAuth
container and is ignored by Git. Keep it out of source control and back it up with the deployment
secrets.

For a fresh database, place the schema SQL in `deploy/database/init/` before the first start.
PostgreSQL executes every `.sql`, `.sql.gz` and `.sh` file in that directory only when the
`postgres-data` volume is created for the first time.

```bash
docker compose up -d --build
```

For an existing database, start the stack and import the schema manually:

```bash
docker compose exec -T postgres psql -U brainid -d brainid < /path/to/schema.sql
```

Apply the tenant-scoped upload patch documented in `db/ddl/README.md` after the schema import:

```bash
docker compose exec -T postgres psql -U brainid -d brainid < ../db/ddl/brainid_file_upload_instid.sql
```

## Endpoints

- OAuth sign-in: `http://localhost:4200`
- Management console: `http://localhost:4201`
- User center: `http://localhost:4202`
- Gateway API: `http://localhost:9000`
- Gateway health: `http://localhost:9000/actuator/health`

## Configuration

`OAUTH_PUBLIC_URL`, `MGPT_PUBLIC_URL` and `UC_PUBLIC_URL` are compiled into the frontend
bundles, so changing them requires a rebuild:

```bash
docker compose build brainid-web
docker compose up -d brainid-web
```

When the public host or scheme changes, set `BRAINID_AUTHZ_URI`, the CORS origins and the
frontend URLs consistently in `.env`. For HTTPS deployments put a TLS-terminating reverse
proxy in front of `brainid-web` and the gateway, and use the public HTTPS origins in `.env`.

SAML stays disabled (`SAML_ENABLED=false`). To enable it, add the keystore and passwords from
`brainid-mgpt/src/main/resources/config/README-SECRETS.md` to the OAuth service, mount the
keystore read-only and set `SAML_ENABLED=true`.

## Operations

```bash
docker compose ps
docker compose logs -f brainid brainid-mgpt brainid-gateway
docker compose restart brainid-web
docker compose down
docker compose down -v
```

`docker compose down -v` deletes the PostgreSQL and Redis volumes, including all data.