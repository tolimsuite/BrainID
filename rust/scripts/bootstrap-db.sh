#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SCHEMA="$ROOT/rust/db/schema.sql"
SEED="$ROOT/rust/db/seed.sql"

fail() {
  printf 'bootstrap-db: %s\n' "$*" >&2
  exit 1
}

[ -f "$SCHEMA" ] || fail "missing schema snapshot: $SCHEMA"
[ -f "$SEED" ] || fail "missing seed SQL: $SEED"
[ -n "${SPRING_DATASOURCE_URL:-}" ] || fail 'SPRING_DATASOURCE_URL is required'

url="${SPRING_DATASOURCE_URL}"
case "$url" in
  jdbc:postgresql://*) url="postgresql://${url#jdbc:postgresql://}" ;;
  jdbc:postgres://*) url="postgres://${url#jdbc:postgres://}" ;;
  postgresql://*|postgres://*) ;;
  *) fail 'SPRING_DATASOURCE_URL must be a postgres:// or jdbc:postgresql:// URL' ;;
esac

export PGPASSWORD="${SPRING_DATASOURCE_PASSWORD:-}"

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
if [ -n "${SPRING_DATASOURCE_USERNAME:-}" ]; then
  PSQL_ARGS+=(--username "$SPRING_DATASOURCE_USERNAME")
fi
PSQL_ARGS+=("$psql_url")

schema_state='existing'
if [ "$("${PSQL[@]}" "${PSQL_ARGS[@]}" -Atc "SELECT to_regclass('public.brainid_user') IS NOT NULL")" != 't' ]; then
  "${PSQL[@]}" "${PSQL_ARGS[@]}" --single-transaction < "$SCHEMA" >/dev/null
  schema_state='applied'
fi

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
