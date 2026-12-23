# Database migrations and first-start initialization

BrainID's PostgreSQL schema is managed by Liquibase XML changelogs under `migrations/`. Schema
changes are applied separately; the baseline rows and the first administrator are created at
startup by Rust initializers in `apps/brainid-mgt/src/initializer.rs`.

## 1. Apply schema migrations

Before the first start against an empty PostgreSQL database, run the migration script from the
repository root:

```bash
export BRAINID_DATASOURCE_URL=jdbc:postgresql://localhost:5432/brainid
export BRAINID_DATASOURCE_USERNAME=brainid
export BRAINID_DATASOURCE_PASSWORD=brainid
bash scripts/bootstrap-db.sh
```

The script is schema-only and safe to run again: Liquibase applies only changesets the database
has not seen. It does not seed data or create an administrator.

The script normalizes `BRAINID_DATASOURCE_URL` to a JDBC URL and runs `liquibase update` with
`--search-path=migrations` and `--changelog-file=db/brainid-changelog-master.xml`. It uses the
`liquibase` CLI when it is on `PATH`, otherwise the `liquibase/liquibase` Docker image. The
changelog files keep the original `db/...` logical paths and tracking tables
`brainid_changelog_table` / `brainid_changelog_lock_table`, so a database migrated by the former
legacy application matches its recorded changesets.

Liquibase needs a PostgreSQL JDBC driver. The script uses `BRAINID_PG_JDBC_JAR` when set,
otherwise it downloads `postgresql-42.7.15.jar` from Maven Central into
`${XDG_CACHE_HOME:-$HOME/.cache}/brainid`. Requirements: Bash, `curl` when the driver is not
cached, and either the `liquibase` CLI or Docker.

| Variable | Required | Purpose |
| --- | --- | --- |
| `BRAINID_DATASOURCE_URL` | yes | `jdbc:postgresql://host:port/db` or `postgresql://host:port/db` |
| `BRAINID_DATASOURCE_USERNAME` | no | PostgreSQL user passed to Liquibase |
| `BRAINID_DATASOURCE_PASSWORD` | when required by PostgreSQL | PostgreSQL password passed to Liquibase |
| `BRAINID_PG_JDBC_JAR` | optional | Path to the PostgreSQL JDBC driver jar |
| `BRAINID_LIQUIBASE_IMAGE` | optional | Liquibase Docker image (default `liquibase/liquibase:latest`) |

## 2. First-start initialization

`brainid-mgt` runs its initializers after connecting to the database and before it starts
serving. They match the former system initializers and are individually idempotent:

1. Create `security.aes_secret` in `brainid_setting` with a new random 32-byte base64 key when
   no active setting exists.
2. Create the root organization `root` (`BrainID`, code `root`, path `/root`, display path
   `/BrainID`) when missing.
3. Create the default `geoip.config` setting for the bundled `ip2region` provider when missing.
4. Create the `parsonbyte` administrator with a `{argon2}` password hash,
   `need_change_password = true`, and its membership in the root organization when the username
   does not exist. The initial password is described below.
5. Create the default app groups `Development` (code `development`), `Operations` (code `ops`),
   and `Office` (code `office`) when a group with that code is missing.

No seed SQL file is applied, and existing users, settings, organizations, or app groups are
never overwritten. The other applications do not run these initializers; in a fresh environment
start `brainid-mgt` first so the baseline rows exist before users sign in.

### Initial administrator password

If `BRAINID_INITIAL_PASSWORD_TYPE` is not `value`, the initializer generates a random
32-character lowercase hexadecimal password. If it is `value`, `BRAINID_INITIAL_PASSWORD_VALUE`
must be non-empty and is used as the initial password; startup fails with
`error.mgt.initializer.initial_password_missing` otherwise.

When the administrator is created, the same plaintext password is written to
`$HOME/.brainid/secrets/initialAdminPassword` (the `secrets` directory mode `0700`, the file
mode `0600`). In the deployment container `HOME=/data`, so the file is
`/data/.brainid/secrets/initialAdminPassword` and is persisted in the `/data` volume. This also
happens when a fixed initial password is configured. If `parsonbyte` already exists, the
initializer returns without changing the password or rewriting the file.

| Variable | Default | Purpose |
| --- | --- | --- |
| `BRAINID_INITIAL_PASSWORD_TYPE` | empty | Set to `value` to use a fixed initial password; any other value generates a random password |
| `BRAINID_INITIAL_PASSWORD_VALUE` | empty | Fixed initial password; required and non-empty when the type is `value` |

## Local example

```bash
export BRAINID_DATASOURCE_URL=jdbc:postgresql://localhost:5432/brainid
export BRAINID_DATASOURCE_USERNAME=brainid
export BRAINID_DATASOURCE_PASSWORD=brainid
bash scripts/bootstrap-db.sh
export BRAINID_INITIAL_PASSWORD_TYPE=value
export BRAINID_INITIAL_PASSWORD_VALUE=brainid.cn
cargo run -p brainid-mgt
```

The management service then creates the root organization, default app groups, `geoip.config`,
`security.aes_secret`, and `parsonbyte` on first start. On a source run the generated password
file is `~/.brainid/secrets/initialAdminPassword`; in the container it is
`/data/.brainid/secrets/initialAdminPassword` and can be read with
`docker compose -f deploy/docker-compose.yml exec brainid cat /data/.brainid/secrets/initialAdminPassword`.

## CI interface

The `rust` job in `.github/workflows/ci.yml` runs `bash scripts/bootstrap-db.sh` against its
PostgreSQL service before the HTTP contract test. The `e2e` job runs the same script, sets
`BRAINID_INITIAL_PASSWORD_TYPE=value` and `BRAINID_INITIAL_PASSWORD_VALUE=brainid.cn` before
starting the compose stack, and passes the initial password to the Playwright job as
`BRAINID_E2E_ADMIN_PASSWORD`.

## AES secret handling

`security.aes_secret` is generated by the management-service initializer when the setting is
missing, matching the former `EncryptSecretInitializer`. Back up the generated key from
`brainid_setting` before relying on it: mail/SMS/storage/geoip provider secrets and stored
app-account passwords are encrypted with `security.aes_secret`. Do not rotate it after encrypted
settings exist.

## Schema changes

The schema source is `migrations/db/`: the master changelog plus versioned files. The initial
`1.1.0` through `1.5.0` files were restored from the former legacy module's changelogs and keep
its `db/...` include paths. Add schema changes as a new file
`migrations/db/<version>-changelog.xml`, include it at the end of
`migrations/db/brainid-changelog-master.xml`, and never edit a changeset that may already have
run (Liquibase validates its checksum).
