# Database bootstrap

BrainID's PostgreSQL schema is managed by Liquibase XML changelogs under `migrations/`.
The Rust applications do not run migrations or seeders on startup. Before the first start against an empty PostgreSQL database, run:

```bash
bash rust/scripts/bootstrap-db.sh
```

The script is safe to run again. Liquibase applies only changesets the database has not seen, and the seed SQL only inserts missing baseline rows; it never overwrites an existing administrator, setting, or default app group.

## What the script applies

- `migrations/db/brainid-changelog-master.xml` — the Liquibase master changelog, including the nine versioned XML changelogs (`1.1.0-changelog.xml` through `1.5.0-changelog.xml`, 11 changesets). These are the original BrainID changelogs from the former Java module. The logical changelog paths (`db/...`) and the original tracking table names `brainid_changelog_table` / `brainid_changelog_lock_table` are preserved, so a database migrated by the former Java application sees the same changesets as already applied. On an empty database Liquibase creates the 34 BrainID application tables and the two tracking tables.
- `rust/db/seed.sql` — the minimum baseline the former initializers and the test fixtures provided, applied in one transaction:
  - root organization (`root`) and the `parsonbyte` root organization membership;
  - the `parsonbyte` administrator with the fixed id `ac130002-a29c-1212-81a2-9c4221750005`; its password is the Argon2id hash of the bootstrap password and `need_change_password` is `true`, matching the Java initializer;
  - the three default app groups with their fixed ids: Development (`ac130002-a29c-1212-81a2-9c4220c10001`), Operations (`ac130002-a29c-1212-81a2-9c4220c70002`), Office (`ac130002-a29c-1212-81a2-9c4220cb0003`);
  - settings `security.aes_secret` (a fresh random 32-byte key, or an explicit override) and `geoip.config` (the ip2region default).

Each seed row is an `INSERT ... SELECT ... WHERE NOT EXISTS (...)` keyed by its natural key (`root`, `parsonbyte`, `development`, `security.aes_secret`, ...), so re-running the script is idempotent. It also works on a database created by the former Java application: existing rows are kept and only missing baseline rows are added.

## Liquibase invocation

The script normalizes `BRAINID_DATASOURCE_URL` to a JDBC URL and runs `liquibase update` with `--search-path=migrations` and `--changelog-file=db/brainid-changelog-master.xml`. If a `liquibase` CLI is on `PATH` it is used directly; otherwise the script runs the official image (`liquibase/liquibase:latest` by default, override with `BRAINID_LIQUIBASE_IMAGE`) through Docker. Both paths pass `--database-changelog-table-name=brainid_changelog_table` and `--database-changelog-lock-table-name=brainid_changelog_lock_table`.

Liquibase needs a PostgreSQL JDBC driver. The script uses `BRAINID_PG_JDBC_JAR` when set, otherwise it downloads `postgresql-42.7.15.jar` from Maven Central into `${XDG_CACHE_HOME:-$HOME/.cache}/brainid` (requires `curl`). The Docker path mounts `migrations/` and the driver read-only and maps `localhost`/`127.0.0.1` in the URL to `host.docker.internal`.

## Environment and prerequisites

| Variable | Required | Purpose |
| --- | --- | --- |
| `BRAINID_DATASOURCE_URL` | yes | `jdbc:postgresql://host:port/db` or `postgresql://host:port/db` |
| `BRAINID_DATASOURCE_USERNAME` | yes | PostgreSQL user |
| `BRAINID_DATASOURCE_PASSWORD` | yes for password auth | PostgreSQL password (passed as `PGPASSWORD`, never printed) |
| `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` | when no `parsonbyte` exists | initial administrator password; `BRAINID_E2E_ADMIN_PASSWORD` is accepted as a fallback |
| `BRAINID_BOOTSTRAP_AES_SECRET` | optional | explicit base64-encoded 32-byte AES key; when absent and no key exists, a fresh random key is generated |
| `BRAINID_PG_JDBC_JAR` | optional | path to the PostgreSQL JDBC driver jar used by Liquibase |
| `BRAINID_LIQUIBASE_IMAGE` | optional | Liquibase Docker image (default `liquibase/liquibase:latest`) |

Requirements: Bash, PostgreSQL `psql` (or Docker as a fallback), Node.js 24.7 or newer when the administrator row or `security.aes_secret` has to be created, and either the `liquibase` CLI or Docker for the schema update. Node is used for `node:crypto.argon2Sync` with the same Argon2id parameters as the applications (m=16384 KiB, t=2, p=1, 32-byte tag) and `node:crypto.randomBytes(32)` for a generated AES key.

If `psql` is not on `PATH` but Docker is available, the script runs the client as `docker run --rm -i postgres:17-alpine psql` and maps `localhost`/`127.0.0.1` in the URL to `host.docker.internal`. Override the client image with `BRAINID_BOOTSTRAP_PSQL_IMAGE`. On GitHub Actions, installing the PostgreSQL client on the runner is preferred (see `.github/workflows/ci.yml`).

If the administrator already exists, the password variables are not needed and are ignored; the existing password hash and fields are never overwritten. The same rule applies to `security.aes_secret`: an existing value is preserved, `BRAINID_BOOTSTRAP_AES_SECRET` is only used when it has to insert the missing row, and a generated random key is never printed. Running the bootstrap again therefore leaves the key unchanged.

## Local example

```bash
export BRAINID_DATASOURCE_URL='jdbc:postgresql://localhost:5432/brainid'
export BRAINID_DATASOURCE_USERNAME=brainid
export BRAINID_DATASOURCE_PASSWORD=brainid
export BRAINID_BOOTSTRAP_ADMIN_PASSWORD=brainid.cn  # local/test value only
bash rust/scripts/bootstrap-db.sh
```

For the local Docker middleware, the Docker-backed `psql` and Liquibase paths mean the same command works without installing `psql` or Liquibase on the host. A fresh database prints `bootstrap-db: schema liquibase, baseline data applied, administrator created, aes_secret created`; later runs report `administrator existing, aes_secret existing`.

## CI interface

Call the script once against the fresh PostgreSQL service before the first application starts, as the `rust` and `e2e` jobs in `.github/workflows/ci.yml` do. Supply the `BRAINID_DATASOURCE_*` variables pointing at the runner's `localhost:5432` and set both `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` and `BRAINID_E2E_ADMIN_PASSWORD`. CI has Docker, so the Liquibase Docker image and JDBC driver download work without an extra install step.


## AES secret handling

The former Java `EncryptSecretInitializer` generated a random AES key when `security.aes_secret` was absent. The Rust bootstrap preserves that behavior: when the setting is missing, `bootstrap-db.sh` generates 32 random bytes with Node and stores their base64 encoding. No fixed test key is shipped in the seed SQL.

For production, an explicit operator-managed key can be supplied for the first bootstrap instead:

```bash
export BRAINID_BOOTSTRAP_AES_SECRET="$(openssl rand -base64 32)"
bash rust/scripts/bootstrap-db.sh
```

Back up the generated key from `brainid_setting` before relying on it: mail/SMS/storage/geoip provider secrets and stored app-account passwords are encrypted with `security.aes_secret`. Do not rotate it after encrypted settings exist — values encrypted with the old key cannot be decrypted. The same care applies to the initial administrator password: set a unique `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` in production, never the CI value `brainid.cn`; the account is flagged for a password change on first sign-in.

## Schema changes

The schema source is `migrations/db/`: the master changelog plus versioned files. The initial `1.1.0` through `1.5.0` files were restored unchanged from the former Java module's `brainid-communal/src/main/resources/db/` and keep its `db/...` include paths. The bootstrap passes `--search-path=migrations` and `--changelog-file=db/brainid-changelog-master.xml` so `brainid_changelog_table.filename` stays `db/<file>.xml`, matching rows written by the Java runner.

Add schema changes as a new file `migrations/db/<version>-changelog.xml`, include it at the end of `migrations/db/brainid-changelog-master.xml`, and never edit a changeset that may already have run (Liquibase validates its checksum). The short-lived `rust/db/schema.sql` snapshot has been removed; a database created from it without Liquibase history is not recognized as migrated and must be recreated.

## Validation evidence (2026-12-23)

1. Empty PostgreSQL 17 database `brainid_liqtest`: `bootstrap-db.sh` ran Liquibase (`11` changesets) and seeded the baseline; output ended with `bootstrap-db: schema liquibase, baseline data applied, administrator created, aes_secret created`. Result: 36 public tables (34 application + `brainid_changelog_table` / `brainid_changelog_lock_table`), 11 rows in `brainid_changelog_table`, one `parsonbyte` administrator and one root organization member, three default app groups, and two settings.
2. Existing database migrated by the former Java Liquibase runner: Liquibase reported `Run: 0, Previously run: 11` and the script finished with `administrator existing, aes_secret existing`.
3. Full local verification after the switch (`bash rust/scripts/verify-all.sh`) passed against the Liquibase-managed local database.