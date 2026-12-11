#!/usr/bin/env bash
set -euo pipefail

component="${1:?usage: run-java.sh <mgt|portal|open-api>}"

public_scheme() {
  case "${BRAINID_HTTP_ONLY:-false}" in
    true|TRUE|1) printf http ;;
    *) printf https ;;
  esac
}

scheme="$(public_scheme)"

case "${component}" in
  mgt)
    : "${BRAINID_SERVER_MGTPUBLICBASEURL:=${scheme}://${BRAINID_MGT_DOMAIN:?BRAINID_MGT_DOMAIN is required}}"
    export BRAINID_SERVER_MGTPUBLICBASEURL
    read -r -a opts <<< "-Duser.home=/data ${MGT_JAVA_OPTS:--Xms256m -Xmx512m}"
    exec java "${opts[@]}" -jar /app/apps/mgt.jar
    ;;
  portal)
    : "${BRAINID_SERVER_PORTALPUBLICBASEURL:=${scheme}://${BRAINID_PORTAL_DOMAIN:?BRAINID_PORTAL_DOMAIN is required}}"
    export BRAINID_SERVER_PORTALPUBLICBASEURL
    /usr/local/bin/wait-for-port.sh 1898 "${MGT_WAIT_SECONDS:-180}"
    read -r -a opts <<< "${PORTAL_JAVA_OPTS:--Xms256m -Xmx512m}"
    exec java "${opts[@]}" -jar /app/apps/portal.jar
    ;;
  open-api)
    : "${BRAINID_SERVER_OPENAPIPUBLICBASEURL:=${scheme}://${BRAINID_OPENAPI_DOMAIN:?BRAINID_OPENAPI_DOMAIN is required}}"
    export BRAINID_SERVER_OPENAPIPUBLICBASEURL
    /usr/local/bin/wait-for-port.sh 1898 "${MGT_WAIT_SECONDS:-180}"
    read -r -a opts <<< "${OPENAPI_JAVA_OPTS:--Xms128m -Xmx384m}"
    exec java "${opts[@]}" -jar /app/apps/open-api.jar
    ;;
  *)
    echo "unknown component: ${component}" >&2
    exit 64
    ;;
esac
