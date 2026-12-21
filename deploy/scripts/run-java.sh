#!/usr/bin/env bash
set -euo pipefail

component="${1:?usage: run-java.sh <mgt|portal|open-api|auth>}"

public_scheme() {
  case "${BRAINID_HTTP_ONLY:-false}" in
    true|TRUE|True|1) printf http ;;
    *) printf https ;;
  esac
}

scheme="$(public_scheme)"
public_suffix=

if [[ "${scheme}" == "https" ]]; then
  https_public_port="${BRAINID_HTTPS_PUBLIC_PORT:-8443}"
  if [[ ! "${https_public_port}" =~ ^[0-9]{1,5}$ ]] ||
    (( 10#${https_public_port} < 1 || 10#${https_public_port} > 65535 )); then
    echo "BRAINID_HTTPS_PUBLIC_PORT must be a port number between 1 and 65535" >&2
    exit 64
  fi
  if (( 10#${https_public_port} != 443 )); then
    public_suffix=":${https_public_port}"
  fi
fi

: "${BRAINID_SERVER_PORTALPUBLICBASEURL:=${scheme}://${BRAINID_PORTAL_DOMAIN:?BRAINID_PORTAL_DOMAIN is required}${public_suffix}}"
export BRAINID_SERVER_PORTALPUBLICBASEURL
: "${BRAINID_SERVER_MGTPUBLICBASEURL:=${scheme}://${BRAINID_MGT_DOMAIN:?BRAINID_MGT_DOMAIN is required}${public_suffix}}"
export BRAINID_SERVER_MGTPUBLICBASEURL
: "${BRAINID_SERVER_OPENAPIPUBLICBASEURL:=${scheme}://${BRAINID_OPENAPI_DOMAIN:?BRAINID_OPENAPI_DOMAIN is required}${public_suffix}}"
export BRAINID_SERVER_OPENAPIPUBLICBASEURL
: "${BRAINID_SERVER_AUTHPUBLICBASEURL:=${scheme}://${BRAINID_AUTH_DOMAIN:?BRAINID_AUTH_DOMAIN is required}${public_suffix}}"
export BRAINID_SERVER_AUTHPUBLICBASEURL

case "${component}" in
  auth)
    read -r -a opts <<< "${AUTH_JAVA_OPTS:--Xms192m -Xmx384m -XX:MaxMetaspaceSize=224m -XX:MaxDirectMemorySize=64m -Xss512k -XX:TieredStopAtLevel=1}"
    exec java -Dliquibase.changeLogLockPollRate=1 "${opts[@]}" -cp "/app/apps/auth.jar:/app/libs/auth/*" cn.tolim.brainid.auth.AuthApplication
    ;;
  mgt)
    read -r -a opts <<< "-Duser.home=/data ${MGT_JAVA_OPTS:--Xms192m -Xmx384m -XX:MaxMetaspaceSize=224m -XX:MaxDirectMemorySize=64m -Xss512k -XX:TieredStopAtLevel=1}"
    exec java -Dliquibase.changeLogLockPollRate=1 "${opts[@]}" -cp "/app/apps/mgt.jar:/app/libs/mgt/*" cn.tolim.brainid.mgt.MgtApplication
    ;;
  portal)
    read -r -a opts <<< "${PORTAL_JAVA_OPTS:--Xms192m -Xmx384m -XX:MaxMetaspaceSize=224m -XX:MaxDirectMemorySize=64m -Xss512k -XX:TieredStopAtLevel=1}"
    exec java -Dliquibase.changeLogLockPollRate=1 "${opts[@]}" -cp "/app/apps/portal.jar:/app/libs/portal/*" cn.tolim.brainid.portal.PortalApplication
    ;;
  open-api)
    read -r -a opts <<< "${OPENAPI_JAVA_OPTS:--Xms128m -Xmx256m -XX:MaxMetaspaceSize=224m -XX:MaxDirectMemorySize=48m -Xss512k -XX:TieredStopAtLevel=1}"
    exec java -Dliquibase.changeLogLockPollRate=1 "${opts[@]}" -cp "/app/apps/open-api.jar:/app/libs/open-api/*" cn.tolim.brainid.openapi.OpenApiApplication
    ;;
  *)
    echo "unknown component: ${component}" >&2
    exit 64
    ;;
esac