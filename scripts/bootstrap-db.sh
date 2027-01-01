#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MIGRATIONS="$ROOT/migrations"
MASTER_CHANGELOG="db/brainid-changelog-master.xml"

fail() {
  printf 'bootstrap-db: %s\n' "$*" >&2
  exit 1
}

[ -f "$MIGRATIONS/$MASTER_CHANGELOG" ] || fail "missing Liquibase master changelog: $MIGRATIONS/$MASTER_CHANGELOG"
[ -n "${BRAINID_DATASOURCE_URL:-}" ] || fail 'BRAINID_DATASOURCE_URL is required'

jdbc_url="$BRAINID_DATASOURCE_URL"
case "$jdbc_url" in
  jdbc:postgresql://*) ;;
  postgresql://*) jdbc_url="jdbc:postgresql://${jdbc_url#postgresql://}" ;;
  postgres://*) jdbc_url="jdbc:postgresql://${jdbc_url#postgres://}" ;;
  *) fail 'BRAINID_DATASOURCE_URL must be a postgres:// or jdbc:postgresql:// URL' ;;
esac

PG_JDBC_JAR="${BRAINID_PG_JDBC_JAR:-}"
PG_JDBC_SHA256="9776fca62dfc84f312d5c1aff9791f6f3cf56d518a8eca4a3a8dca7a95ef8881"
sha256_file() {
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum "$1" | awk '{print $1}'
  elif command -v shasum >/dev/null 2>&1; then
    shasum -a 256 "$1" | awk '{print $1}'
  else
    fail 'sha256sum or shasum is required to verify the PostgreSQL JDBC driver'
  fi
}
if [ -z "$PG_JDBC_JAR" ]; then
  PG_JDBC_JAR="${XDG_CACHE_HOME:-$HOME/.cache}/brainid/postgresql-42.7.15.jar"
  if [ ! -s "$PG_JDBC_JAR" ]; then
    mkdir -p "$(dirname "$PG_JDBC_JAR")"
    command -v curl >/dev/null 2>&1 || fail 'curl is required to download the PostgreSQL JDBC driver (or set BRAINID_PG_JDBC_JAR)'
    tmp_jar="${PG_JDBC_JAR}.download.$$"
    downloaded=false
    for url in \
      "https://repo.maven.apache.org/maven2/org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar" \
      "https://repo1.maven.org/maven2/org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar" \
      "https://maven-central.storage-download.googleapis.com/maven2/org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar"; do
      if curl -fsSL --retry 3 --retry-delay 2 "$url" -o "$tmp_jar"; then
        actual_sha256="$(sha256_file "$tmp_jar")"
        if [ "$actual_sha256" = "$PG_JDBC_SHA256" ]; then
          mv "$tmp_jar" "$PG_JDBC_JAR"
          downloaded=true
          break
        fi
        printf 'bootstrap-db: checksum mismatch for %s (expected %s, got %s)\n' "$url" "$PG_JDBC_SHA256" "$actual_sha256" >&2
      fi
      rm -f "$tmp_jar"
    done
    rm -f "$tmp_jar"
    [ "$downloaded" = true ] \
      || fail 'failed to download the PostgreSQL JDBC driver (set BRAINID_PG_JDBC_JAR)'
  fi
fi
[ -f "$PG_JDBC_JAR" ] || fail "PostgreSQL JDBC driver not found: $PG_JDBC_JAR"
actual_sha256="$(sha256_file "$PG_JDBC_JAR")"
[ "$actual_sha256" = "$PG_JDBC_SHA256" ] \
  || fail "checksum mismatch for PostgreSQL JDBC driver: $PG_JDBC_JAR (expected $PG_JDBC_SHA256, got $actual_sha256)"

LIQUIBASE_ARGS=(
  --database-changelog-table-name=brainid_changelog_table
  --database-changelog-lock-table-name=brainid_changelog_lock_table
)
if [ -n "${BRAINID_DATASOURCE_USERNAME:-}" ]; then
  LIQUIBASE_ARGS+=(--username "$BRAINID_DATASOURCE_USERNAME")
fi
# Pass the database password to Liquibase through its documented command-scope environment
# variable instead of process arguments, so it does not appear in `ps` output or container
# command lines. For docker, `-e NAME` copies the value from our environment without exposing
# it in the `docker run` argv.
liquibase_password="${BRAINID_DATASOURCE_PASSWORD:-}"

if command -v liquibase >/dev/null 2>&1; then
  LIQUIBASE_COMMAND_PASSWORD="$liquibase_password" \
    liquibase --search-path="$MIGRATIONS" --classpath="$PG_JDBC_JAR" \
    "${LIQUIBASE_ARGS[@]}" --url="$jdbc_url" \
    update --changelog-file="$MASTER_CHANGELOG"
else
  command -v docker >/dev/null 2>&1 || fail 'liquibase CLI or docker is required for migrations'
  docker_jdbc_url="$(printf '%s' "$jdbc_url" | sed -E 's#^(jdbc:postgresql://)([^/]*@)?(localhost|127\.0\.0\.1)([:/])#\1\2host.docker.internal\4#')"
  LIQUIBASE_COMMAND_PASSWORD="$liquibase_password" \
    docker run --rm --add-host=host.docker.internal:host-gateway \
    -e LIQUIBASE_COMMAND_PASSWORD \
    -v "$MIGRATIONS:/liquibase/changelog:ro" \
    -v "$(dirname "$PG_JDBC_JAR"):/liquibase/driver:ro" \
    "${BRAINID_LIQUIBASE_IMAGE:-liquibase/liquibase:5.0.5@sha256:215960c6d9530618ebd13d89fdd350df624b99c6f553d91a8ca4656baea2df1f}" \
    --search-path=/liquibase/changelog \
    --classpath="/liquibase/driver/$(basename "$PG_JDBC_JAR")" \
    "${LIQUIBASE_ARGS[@]}" \
    --url="$docker_jdbc_url" \
    update --changelog-file="$MASTER_CHANGELOG"
fi

printf 'bootstrap-db: schema migrations applied\n'
