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
- PostgreSQL is started empty. The services apply the schema with Liquibase when they start.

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

Liquibase runs at application startup and creates the schema on a fresh database. On an existing
database it baselines the current schema at changeset `1` and does not re-run the baseline. Every
future schema change is a Liquibase changelog under
`brainid-communal/brainid-communal-datasource/src/main/resources/db/changelog`; do not import SQL
manually.

```bash
docker compose up -d --build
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

When the public host or scheme changes, set `SERVER_DOMAIN`, `SERVER_SCHEME`,
`BRAINID_AUTHZ_URI`, the CORS origins and the frontend URLs consistently in `.env`. For HTTPS
deployments put a TLS-terminating reverse proxy in front of `brainid-web` and the gateway, and
use the public HTTPS origins in `.env`.

SAML stays disabled (`SAML_ENABLED=false`). To enable it, add the keystore and passwords from
`brainid-mgpt/src/main/resources/config/README-SECRETS.md` to the OAuth service, mount the
keystore read-only and set `SAML_ENABLED=true`.

## Security defaults

- MFA is enabled by default. Only users who have enrolled a second factor are challenged;
  set `OAUTH_LOGIN_MFA=false` to disable the capability.
- Passkey login and registration are enabled by default. The default relying party is
  `localhost`; set `PASSKEY_RP_ID` and `PASSKEY_ALLOWED_ORIGINS` to the public origins.
- CSRF protection is enabled. Behind HTTPS, set `BRAINID_WEB_CSRF_SECURE=true` and
  `BRAINID_REFRESH_COOKIE_SECURE=true` so both cookies carry the Secure attribute.
- The access token is held in memory only. The refresh token is an HttpOnly cookie and is
  never stored in browser storage.
- Liquibase creates the schema and the default password policy. The initial administrator is
  not seeded automatically; apply `deploy/database/seed-admin.sql` manually (it is gitignored)
  and reset the password before exposing the deployment.

## Operations

```bash
docker compose ps
docker compose logs -f brainid brainid-mgpt brainid-gateway
docker compose restart brainid-web
docker compose down
docker compose down -v
```

`docker compose down -v` deletes the PostgreSQL and Redis volumes, including all data.