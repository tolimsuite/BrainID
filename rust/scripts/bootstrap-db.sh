#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
MIGRATIONS="$ROOT/migrations"
MASTER_CHANGELOG="db/brainid-changelog-master.xml"
SEED="$ROOT/rust/db/seed.sql"

fail() {
  printf 'bootstrap-db: %s\n' "$*" >&2
  exit 1
}

[ -f "$MIGRATIONS/$MASTER_CHANGELOG" ] || fail "missing Liquibase master changelog: $MIGRATIONS/$MASTER_CHANGELOG"
[ -f "$SEED" ] || fail "missing seed SQL: $SEED"
[ -n "${BRAINID_DATASOURCE_URL:-}" ] || fail 'BRAINID_DATASOURCE_URL is required'

url="${BRAINID_DATASOURCE_URL}"
case "$url" in
  jdbc:postgresql://*) url="postgresql://${url#jdbc:postgresql://}" ;;
  jdbc:postgres://*) url="postgres://${url#jdbc:postgres://}" ;;
  postgresql://*|postgres://*) ;;
  *) fail 'BRAINID_DATASOURCE_URL must be a postgres:// or jdbc:postgresql:// URL' ;;
esac

export PGPASSWORD="${BRAINID_DATASOURCE_PASSWORD:-}"

if command -v psql >/dev/null 2>&1; then
  PSQL=(psql)
  psql_url="$url"
elif command -v docker >/dev/null 2>&1; then
  psql_url="$(printf '%s' "$url" | sed -E 's#^(postgres(ql)?://)([^/@]*@)?(localhost|127\.0\.0\.1)([:/]|$)#\1\3host.docker.internal\5#')"
  PSQL=(docker run --rm -i --add-host=host.docker.internal:host-gateway -e PGPASSWORD "${BRAINID_BOOTSTRAP_PSQL_IMAGE:-postgres:17-alpine}" psql)
else
  fail 'psql (PostgreSQL client) or docker is required'
fi

PSQL_ARGS=(-X -q -v ON_ERROR_STOP=1)
if [ -n "${BRAINID_DATASOURCE_USERNAME:-}" ]; then
  PSQL_ARGS+=(--username "$BRAINID_DATASOURCE_USERNAME")
fi
PSQL_ARGS+=("$psql_url")

# ---- Schema migrations: Liquibase over migrations/db (same changelog files, table names
# ---- and logical paths the former Java/Liquibase setup used).
jdbc_url="$BRAINID_DATASOURCE_URL"
case "$jdbc_url" in
  jdbc:postgresql://*) ;;
  postgresql://*) jdbc_url="jdbc:postgresql://${jdbc_url#postgresql://}" ;;
  postgres://*) jdbc_url="jdbc:postgresql://${jdbc_url#postgres://}" ;;
  *) fail 'BRAINID_DATASOURCE_URL must be a postgres:// or jdbc:postgresql:// URL' ;;
esac

PG_JDBC_JAR="${BRAINID_PG_JDBC_JAR:-}"
if [ -z "$PG_JDBC_JAR" ]; then
  PG_JDBC_JAR="${XDG_CACHE_HOME:-$HOME/.cache}/brainid/postgresql-42.7.15.jar"
  if [ ! -s "$PG_JDBC_JAR" ]; then
    mkdir -p "$(dirname "$PG_JDBC_JAR")"
    command -v curl >/dev/null 2>&1 || fail 'curl is required to download the PostgreSQL JDBC driver (or set BRAINID_PG_JDBC_JAR)'
    curl -fsSL "https://repo1.maven.org/maven2/org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar" -o "$PG_JDBC_JAR" \
      || fail 'failed to download the PostgreSQL JDBC driver (set BRAINID_PG_JDBC_JAR)'
  fi
fi
[ -f "$PG_JDBC_JAR" ] || fail "PostgreSQL JDBC driver not found: $PG_JDBC_JAR"

LIQUIBASE_ARGS=(
  --database-changelog-table-name=brainid_changelog_table
  --database-changelog-lock-table-name=brainid_changelog_lock_table
)
if [ -n "${BRAINID_DATASOURCE_USERNAME:-}" ]; then
  LIQUIBASE_ARGS+=(--username "$BRAINID_DATASOURCE_USERNAME")
fi
LIQUIBASE_ARGS+=(--password "${BRAINID_DATASOURCE_PASSWORD:-}")

if command -v liquibase >/dev/null 2>&1; then
  liquibase --search-path="$MIGRATIONS" --classpath="$PG_JDBC_JAR" \
    "${LIQUIBASE_ARGS[@]}" --url="$jdbc_url" \
    update --changelog-file="$MASTER_CHANGELOG"
else
  command -v docker >/dev/null 2>&1 || fail 'liquibase CLI or docker is required for migrations'
  docker_jdbc_url="$(printf '%s' "$jdbc_url" | sed -E 's#^(jdbc:postgresql://)([^/]*@)?(localhost|127\.0\.0\.1)([:/])#\1\2host.docker.internal\4#')"
  docker run --rm --add-host=host.docker.internal:host-gateway \
    -v "$MIGRATIONS:/liquibase/changelog:ro" \
    -v "$(dirname "$PG_JDBC_JAR"):/liquibase/driver:ro" \
    "${BRAINID_LIQUIBASE_IMAGE:-liquibase/liquibase:latest}" \
    --search-path=/liquibase/changelog \
    --classpath="/liquibase/driver/$(basename "$PG_JDBC_JAR")" \
    "${LIQUIBASE_ARGS[@]}" \
    --url="$docker_jdbc_url" \
    update --changelog-file="$MASTER_CHANGELOG"
fi

schema_state='liquibase'
admin_state='existing'
if [ "$("${PSQL[@]}" "${PSQL_ARGS[@]}" -Atc "SELECT EXISTS (SELECT 1 FROM brainid_user WHERE username_ = 'parsonbyte')")" != 't' ]; then
  admin_password="${BRAINID_BOOTSTRAP_ADMIN_PASSWORD:-${BRAINID_E2E_ADMIN_PASSWORD:-}}"
  [ -n "$admin_password" ] || fail 'BRAINID_BOOTSTRAP_ADMIN_PASSWORD (or BRAINID_E2E_ADMIN_PASSWORD) is required to seed parsonbyte'
  command -v node >/dev/null 2>&1 || fail 'node (24.7 or newer) is required to hash the initial administrator password'
  admin_hash="$(BRAINID_BOOTSTRAP_ADMIN_PASSWORD="$admin_password" node - <<'NODE'
const crypto = require('node:crypto');
if (typeof crypto.argon2Sync !== 'function') {
  console.error('bootstrap-db: node:crypto.argon2Sync requires Node.js 24.7 or newer');
  process.exit(1);
}
const password = process.env.BRAINID_BOOTSTRAP_ADMIN_PASSWORD;
const salt = crypto.randomBytes(16);
const hash = crypto.argon2Sync('argon2id', {
  message: Buffer.from(password, 'utf8'),
  nonce: salt,
  memory: 16384,
  passes: 2,
  parallelism: 1,
  tagLength: 32,
});
const b64 = (value) => value.toString('base64').replace(/=+$/u, '');
process.stdout.write('{argon2}$argon2id$v=19$m=16384,t=2,p=1$' + b64(salt) + '$' + b64(hash));
NODE
  )" || fail 'failed to hash the initial administrator password'
  unset admin_password
  admin_state='created'
else
  admin_hash=''
fi

aes_secret="${BRAINID_BOOTSTRAP_AES_SECRET:-}"
secret_state='existing'
if [ "$("${PSQL[@]}" "${PSQL_ARGS[@]}" -Atc "SELECT EXISTS (SELECT 1 FROM brainid_setting WHERE name_ = 'security.aes_secret' AND COALESCE(is_deleted, false) = false)")" != 't' ]; then
  if [ -z "$aes_secret" ]; then
    command -v node >/dev/null 2>&1 || fail 'node is required to generate the initial security.aes_secret'
    aes_secret="$(node -e 'process.stdout.write(require("node:crypto").randomBytes(32).toString("base64"))')" \
      || fail 'failed to generate the initial security.aes_secret'
  fi
  secret_state='created'
fi

"${PSQL[@]}" "${PSQL_ARGS[@]}" --single-transaction \
  -v admin_password_hash="$admin_hash" \
  -v aes_secret="$aes_secret" < "$SEED" >/dev/null
unset aes_secret

printf 'bootstrap-db: schema %s, baseline data applied, administrator %s, aes_secret %s\n' \
  "$schema_state" "$admin_state" "$secret_state"
