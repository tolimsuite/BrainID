#!/usr/bin/env bash
set -euo pipefail

component="${1:?usage: run-java.sh <mgt|portal|open-api|auth>}"

public_scheme() {
  case "${BRAINID_HTTP_ONLY:-false}" in
    true|TRUE|1) printf http ;;
    *) printf https ;;
  esac
}

scheme="$(public_scheme)"

: "${BRAINID_SERVER_PORTALPUBLICBASEURL:=${scheme}://${BRAINID_PORTAL_DOMAIN:?BRAINID_PORTAL_DOMAIN is required}}"
export BRAINID_SERVER_PORTALPUBLICBASEURL
: "${BRAINID_SERVER_MGTPUBLICBASEURL:=${scheme}://${BRAINID_MGT_DOMAIN:?BRAINID_MGT_DOMAIN is required}}"
export BRAINID_SERVER_MGTPUBLICBASEURL
: "${BRAINID_SERVER_OPENAPIPUBLICBASEURL:=${scheme}://${BRAINID_OPENAPI_DOMAIN:?BRAINID_OPENAPI_DOMAIN is required}}"
export BRAINID_SERVER_OPENAPIPUBLICBASEURL
: "${BRAINID_SERVER_AUTHPUBLICBASEURL:=${scheme}://${BRAINID_AUTH_DOMAIN:?BRAINID_AUTH_DOMAIN is required}}"
export BRAINID_SERVER_AUTHPUBLICBASEURL

case "${component}" in
  auth)
    read -r -a opts <<< "${AUTH_JAVA_OPTS:--Xms192m -Xmx384m -XX:MaxMetaspaceSize=160m -XX:MaxDirectMemorySize=128m -Xss512k -XX:TieredStopAtLevel=1}"
    exec java "${opts[@]}" -cp "/app/apps/auth.jar:/app/libs/*" cn.tolim.brainid.auth.AuthApplication
    ;;
  mgt)
    read -r -a opts <<< "-Duser.home=/data ${MGT_JAVA_OPTS:--Xms192m -Xmx384m -XX:MaxMetaspaceSize=160m -XX:MaxDirectMemorySize=128m -Xss512k -XX:TieredStopAtLevel=1}"
    exec java "${opts[@]}" -cp "/app/apps/mgt.jar:/app/libs/*" cn.tolim.brainid.mgt.MgtApplication
    ;;
  portal)
    /usr/local/bin/wait-for-port.sh 1898 "${MGT_WAIT_SECONDS:-180}"
    read -r -a opts <<< "${PORTAL_JAVA_OPTS:--Xms192m -Xmx384m -XX:MaxMetaspaceSize=160m -XX:MaxDirectMemorySize=128m -Xss512k -XX:TieredStopAtLevel=1}"
    exec java "${opts[@]}" -cp "/app/apps/portal.jar:/app/libs/*" cn.tolim.brainid.portal.PortalApplication
    ;;
  open-api)
    /usr/local/bin/wait-for-port.sh 1898 "${MGT_WAIT_SECONDS:-180}"
    read -r -a opts <<< "${OPENAPI_JAVA_OPTS:--Xms128m -Xmx256m -XX:MaxMetaspaceSize=128m -XX:MaxDirectMemorySize=64m -Xss512k -XX:TieredStopAtLevel=1}"
    exec java "${opts[@]}" -cp "/app/apps/open-api.jar:/app/libs/*" cn.tolim.brainid.openapi.OpenApiApplication
    ;;
  *)
    echo "unknown component: ${component}" >&2
    exit 64
    ;;
esac
