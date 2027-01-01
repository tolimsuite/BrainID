#!/usr/bin/env bash
set -euo pipefail

# Never write core dumps for processes that hold session secrets and encryption keys.
ulimit -c 0 2>/dev/null || true
umask 027

component="${1:?usage: run-rust.sh <mgt|uc|open-api|auth>}"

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

: "${BRAINID_SERVER_UCPUBLICBASEURL:=${scheme}://${BRAINID_UC_DOMAIN:?BRAINID_UC_DOMAIN is required}${public_suffix}}"
export BRAINID_SERVER_UCPUBLICBASEURL
: "${BRAINID_SERVER_MGTPUBLICBASEURL:=${scheme}://${BRAINID_MGT_DOMAIN:?BRAINID_MGT_DOMAIN is required}${public_suffix}}"
export BRAINID_SERVER_MGTPUBLICBASEURL
: "${BRAINID_SERVER_OPENAPIPUBLICBASEURL:=${scheme}://${BRAINID_OPENAPI_DOMAIN:?BRAINID_OPENAPI_DOMAIN is required}${public_suffix}}"
export BRAINID_SERVER_OPENAPIPUBLICBASEURL
: "${BRAINID_SERVER_AUTHPUBLICBASEURL:=${scheme}://${BRAINID_AUTH_DOMAIN:?BRAINID_AUTH_DOMAIN is required}${public_suffix}}"
export BRAINID_SERVER_AUTHPUBLICBASEURL
: "${BRAINID_SERVER_AUTHINTERNALBASEURL:=http://127.0.0.1:1990}"
export BRAINID_SERVER_AUTHINTERNALBASEURL

export HOME=/data

case "${component}" in
  auth)
    export PORT=1990
    exec /app/bin/brainid-auth
    ;;
  mgt)
    export PORT=1898
    exec /app/bin/brainid-mgt
    ;;
  uc)
    export PORT=1989
    exec /app/bin/brainid-uc
    ;;
  open-api)
    export PORT=1988
    exec /app/bin/brainid-open-api
    ;;
  *)
    echo "unknown component: ${component}" >&2
    exit 64
    ;;
esac
