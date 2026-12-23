# Database bootstrap

The Rust applications do not run migrations or seeders on startup. Before the first start against an empty PostgreSQL database, run:

```bash
bash rust/scripts/bootstrap-db.sh
```

The script is safe to run again. It never drops or alters an existing schema, and it never overwrites an existing administrator, setting, or default app group.

## What the script applies

- `rust/db/schema.sql` — a `pg_dump --schema-only --no-owner --no-privileges` snapshot of a fresh PostgreSQL 17 database after the former Liquibase master changelog reached 1.5.0. It contains the 34 BrainID application tables; Liquibase's own `brainid_changelog_table` and `brainid_changelog_lock_table` are omitted. The schema is applied only when `public.brainid_user` does not exist, in one transaction.
- `rust/db/seed.sql` — the minimum baseline the former Java initializers and the recorded-replay fixtures provided, applied in one transaction:
  - root organization (`root`) and the `parsonbyte` root organization membership;
  - the `parsonbyte` administrator with the recorded fixed id `ac130002-a29c-1212-81a2-9c4221750005`; its password is the Argon2id hash of the bootstrap password and `need_change_password` is `true`, matching the Java initializer;
  - the three default app groups with their recorded fixed ids: Development (`ac130002-a29c-1212-81a2-9c4220c10001`), Operations (`ac130002-a29c-1212-81a2-9c4220c70002`), Office (`ac130002-a29c-1212-81a2-9c4220cb0003`);
  - settings `security.aes_secret` (a fresh random 32-byte key, or an explicit override) and `geoip.config` (the ip2region default).

Each seed row is an `INSERT ... SELECT ... WHERE NOT EXISTS (...)` keyed by its natural key (`root`, `parsonbyte`, `development`, `security.aes_secret`, ...), so re-running the script is idempotent. It also works on a database created by the former Java application: existing rows are kept and only missing baseline rows are added.

## Environment and prerequisites

| Variable | Required | Purpose |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL` | yes | `jdbc:postgresql://host:port/db` or `postgresql://host:port/db` |
| `SPRING_DATASOURCE_USERNAME` | yes | PostgreSQL user |
| `SPRING_DATASOURCE_PASSWORD` | yes for password auth | PostgreSQL password (passed as `PGPASSWORD`, never printed) |
| `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` | when no `parsonbyte` exists | initial administrator password; `BRAINID_E2E_ADMIN_PASSWORD` is accepted as a fallback |
| `BRAINID_BOOTSTRAP_AES_SECRET` | optional | explicit base64-encoded 32-byte AES key; when absent and no key exists, a fresh random key is generated |

Requirements: Bash, PostgreSQL `psql` (or Docker as a fallback), and Node.js 24.7 or newer when the administrator row or `security.aes_secret` has to be created. Node is used for `node:crypto.argon2Sync` with the same Argon2id parameters as the applications (m=16384 KiB, t=2, p=1, 32-byte tag) and `node:crypto.randomBytes(32)` for a generated AES key. The script needs no Redis, Elasticsearch, RabbitMQ, Java, Liquibase CLI, or Docker when `psql` is installed.

If `psql` is not on `PATH` but Docker is available, the script runs the client as `docker run --rm -i postgres:17-alpine psql` and maps `localhost`/`127.0.0.1` in the URL to `host.docker.internal`. Override the client image with `BRAINID_BOOTSTRAP_PSQL_IMAGE`. On GitHub Actions, installing the PostgreSQL client on the runner is preferred (see `.github/workflows/ci.yml`).

If the administrator already exists, the password variables are not needed and are ignored; the existing password hash and fields are never overwritten. The same rule applies to `security.aes_secret`: an existing value is preserved, `BRAINID_BOOTSTRAP_AES_SECRET` is only used when it has to insert the missing row, and a generated random key is never printed. Running the bootstrap again therefore leaves the key unchanged.

## Local example

```bash
export SPRING_DATASOURCE_URL='jdbc:postgresql://localhost:5432/brainid'
export SPRING_DATASOURCE_USERNAME=brainid
export SPRING_DATASOURCE_PASSWORD=brainid
export BRAINID_BOOTSTRAP_ADMIN_PASSWORD=brainid.cn  # local/test value only
bash rust/scripts/bootstrap-db.sh
```

For the existing local Docker middleware, the Dockerized-`psql` fallback above means the same command works without installing `psql` on the host. The script prints one line such as `bootstrap-db: schema applied, baseline data applied, administrator created, aes_secret created`; later runs report `schema existing ... administrator existing, aes_secret existing`.

## CI interface

Call the script once against the fresh PostgreSQL service before the first application starts, as the `rust` and `e2e` jobs in `.github/workflows/ci.yml` do. Supply the `SPRING_DATASOURCE_*` variables pointing at the runner's `localhost:5432` and set both `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` and `BRAINID_E2E_ADMIN_PASSWORD` to the Playwright initial password (CI uses `brainid.cn`). Because the freshly seeded administrator has `need_change_password=true`, the Playwright setup signs in with `BRAINID_E2E_ADMIN_PASSWORD` and completes the forced reset to `BRAINID_E2E_TARGET_PASSWORD` (`Brainid@2026`).

Replay-only fixtures stay in their existing places: `rust/scripts/verify-replays.sh` runs the session seeds (`seed-auth-session.py`, `seed-uc-session.py`, `seed-admin-session.py`) and the mgt `db-reset-flow.sh` fixture script. `seed-auth-session.py` also writes the recorded RSA JWK from `rust/app-cases/replay-internal-jwk.json` to Redis key `brainid:brainid:oidc:internal:jwk`; the auth `/oauth2/jwks` recording expects that exact public key, and a fresh CI Redis has no JWK. That fixture is test data for replay only (the E2E apps generate their own JWK on first signing use). The mgt reset script still uses `BRAINID_MGT_PG_CONTAINER` / `BRAINID_MGT_REDIS_CONTAINER` in CI to name the job's service containers.

## AES secret handling

The former Java `EncryptSecretInitializer` generated a random AES key when `security.aes_secret` was absent. The Rust bootstrap preserves that behavior: when the setting is missing, `bootstrap-db.sh` generates 32 random bytes with Node and stores their base64 encoding. No fixed test key is shipped in `seed.sql`.

For production, an explicit operator-managed key can be supplied for the first bootstrap instead:

```bash
export BRAINID_BOOTSTRAP_AES_SECRET="$(openssl rand -base64 32)"
bash rust/scripts/bootstrap-db.sh
```

Back up the generated key from `brainid_setting` before relying on it: mail/SMS/storage/geoip provider secrets and stored app-account passwords are encrypted with `security.aes_secret`. Do not rotate it after encrypted settings exist — values encrypted with the old key cannot be decrypted. The same care applies to the initial administrator password: set a unique `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` in production, never the CI value `brainid.cn`; the account is flagged for a password change on first sign-in.

## Schema provenance and future changes

`rust/db/schema.sql` was generated from an empty PostgreSQL 17 database created by the former Liquibase changelog master (`db/brainid-changelog-master.xml`, changesets through 1.5.0), then dumped with:

```sh
pg_dump --schema-only --no-owner --no-privileges \
  -T brainid_changelog_table -T brainid_changelog_lock_table \
  --dbname=brainid_bootstrap_probe
```

The `\restrict`/`\unrestrict` lines and the PostgreSQL-17-only `SET transaction_timeout = 0;` line were removed from the dump so older `psql` clients can apply it. The schema is the same as the running local database (verified by diffing both schema-only dumps). The decision is recorded as D9 in `rust/DECISIONS.md`.

After Java/Liquibase removal the Rust-owned snapshot is the schema source. Future schema changes must be recorded as forward SQL alongside `rust/db/schema.sql`; this bootstrap version only creates the schema when it is absent and does not alter an existing schema.

## Validation evidence (2026-12-23)

The fresh path was validated against isolated scratch services, not the shared local database: `postgres:17-alpine` on `localhost:55432` (database `brainid`, user `brainid`), `redis:7-alpine` on `localhost:56379` (DB 9), and `docker.elastic.co/elasticsearch/elasticsearch:9.5.6` on `localhost:59200`.

1. Bootstrap against the empty PostgreSQL 17 instance with `BRAINID_BOOTSTRAP_ADMIN_PASSWORD=brainid.cn`:
   `bootstrap-db: schema applied, baseline data applied, administrator created, aes_secret created`.
   Result: 34 public tables, 1 `parsonbyte` row with id `ac130002-a29c-1212-81a2-9c4221750005` and an Argon2id hash, 1 root organization and member, 3 default app groups with the recorded ids, 2 settings (`geoip.config`, 44-character base64 `security.aes_secret`), and no seed SQL default for the secret.
2. Re-ran the bootstrap with different `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` and `BRAINID_BOOTSTRAP_AES_SECRET` values: output
   `bootstrap-db: schema existing, baseline data applied, administrator existing, aes_secret existing`; the stored admin hash and AES secret were byte-for-byte unchanged.
3. Ran the full replay suite against those fresh services (commands shown with the scratch ports/container names):

```sh
SPRING_DATASOURCE_URL='jdbc:postgresql://localhost:55432/brainid' \
SPRING_DATASOURCE_USERNAME=brainid SPRING_DATASOURCE_PASSWORD=brainid-e2e \
SPRING_DATA_REDIS_HOST=localhost SPRING_DATA_REDIS_PORT=56379 SPRING_DATA_REDIS_DATABASE=9 \
REDIS_HOST=127.0.0.1 REDIS_PORT=56379 REDIS_DB=9 \
BRAINID_MGT_PG_CONTAINER=brainid-bootstrap-verify-pg \
BRAINID_MGT_REDIS_CONTAINER=brainid-bootstrap-verify-redis \
BRAINID_ELASTICSEARCH_URIS=http://localhost:59200 \
bash rust/scripts/verify-replays.sh
```

   Result: auth **12/12**, UC **25/25**, management **272/272**, Open API **5/5** — **314/314 passed**, exit 0. This includes the recorded auth `/oauth2/jwks` case on also-fresh Redis (the replay-only JWK seed above) and all 272 management flows with their seeded fixtures.
4. Playwright: recreated the scratch PostgreSQL and Redis, bootstrapped again, and started the existing `brainid-rust:local` image through the compose files pointed at the scratch services (`host.docker.internal:55432` / `:56379`). Because the host already had a local stack on 8080, this run used a temporary compose project on host port 18081, `http://*.localhost:18081` public URLs, and an ephemeral `/tmp` compose override mapping those four domains to the host gateway IPv4 inside the container (CI uses the standard port 8080 and needs no override). With `BRAINID_E2E_AUTH_URL=http://sso.localhost:18081`, the matching MGT/UC URLs, `BRAINID_E2E_ADMIN_PASSWORD=brainid.cn`, `BRAINID_E2E_TARGET_PASSWORD=Brainid@2026`, and `BRAINID_E2E_BROWSER_CHANNEL=chrome`, `bun run test:e2e` in `brainid-web` reported **27 passed** (including the forced reset and session capture). Afterwards `parsonbyte` had `need_change_password=false` and an Argon2id hash; Redis contained an on-demand generated `brainid:brainid:oidc:internal:jwk`; the database still contained only the two bootstrap settings (no manual prepopulation).

The new/changed files also passed a scoped gitleaks scan (`no leaks found`); the replay JWK fixture is a recorded test key, not a deployment credential.
