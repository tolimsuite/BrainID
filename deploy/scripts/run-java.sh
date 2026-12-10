#!/usr/bin/env bash
set -euo pipefail

component="${1:?usage: run-java.sh <mgt|portal|open-api>}"

case "${component}" in
  mgt)
    read -r -a opts <<< "-Duser.home=/data ${MGT_JAVA_OPTS:--Xms256m -Xmx512m}"
    exec java "${opts[@]}" -jar /app/apps/mgt.jar
    ;;
  portal)
    /usr/local/bin/wait-for-port.sh 1898 "${MGT_WAIT_SECONDS:-180}"
    read -r -a opts <<< "${PORTAL_JAVA_OPTS:--Xms256m -Xmx512m}"
    exec java "${opts[@]}" -jar /app/apps/portal.jar
    ;;
  open-api)
    /usr/local/bin/wait-for-port.sh 1898 "${MGT_WAIT_SECONDS:-180}"
    read -r -a opts <<< "${OPENAPI_JAVA_OPTS:--Xms128m -Xmx384m}"
    exec java "${opts[@]}" -jar /app/apps/open-api.jar
    ;;
  *)
    echo "unknown component: ${component}" >&2
    exit 64
    ;;
esac
