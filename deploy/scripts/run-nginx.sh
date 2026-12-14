#!/usr/bin/env bash
set -euo pipefail

/usr/local/bin/wait-for-port.sh 1898 180
/usr/local/bin/wait-for-port.sh 1989 180
/usr/local/bin/wait-for-port.sh 1988 180
/usr/local/bin/wait-for-port.sh 1990 180

: "${BRAINID_PORTAL_DOMAIN:?BRAINID_PORTAL_DOMAIN is required}"
: "${BRAINID_MGT_DOMAIN:?BRAINID_MGT_DOMAIN is required}"
: "${BRAINID_OPENAPI_DOMAIN:?BRAINID_OPENAPI_DOMAIN is required}"
: "${BRAINID_AUTH_DOMAIN:?BRAINID_AUTH_DOMAIN is required}"

case "${BRAINID_HTTP_ONLY:-false}" in
  true|TRUE|True|1)
    template=/etc/nginx/templates/http.conf.template
    ;;
  *)
    if [[ -s /etc/nginx/certs/fullchain.pem && -s /etc/nginx/certs/privkey.pem ]]; then
      template=/etc/nginx/templates/tls.conf.template
      https_public_port="${BRAINID_HTTPS_PUBLIC_PORT:-8443}"
      if [[ ! "${https_public_port}" =~ ^[0-9]{1,5}$ ]] ||
        (( 10#${https_public_port} < 1 || 10#${https_public_port} > 65535 )); then
        echo "BRAINID_HTTPS_PUBLIC_PORT must be a port number between 1 and 65535" >&2
        exit 64
      fi
      if (( 10#${https_public_port} == 443 )); then
        BRAINID_HTTPS_REDIRECT_PORT=
      else
        BRAINID_HTTPS_REDIRECT_PORT=":${https_public_port}"
      fi
      export BRAINID_HTTPS_REDIRECT_PORT
    else
      echo "TLS certificates are required under /etc/nginx/certs (fullchain.pem, privkey.pem); set BRAINID_HTTP_ONLY=true only behind an external TLS terminator" >&2
      exit 1
    fi
    ;;
esac

envsubst '${BRAINID_PORTAL_DOMAIN} ${BRAINID_MGT_DOMAIN} ${BRAINID_OPENAPI_DOMAIN} ${BRAINID_AUTH_DOMAIN} ${BRAINID_HTTPS_REDIRECT_PORT}' \
  < "${template}" > /etc/nginx/conf.d/default.conf
nginx -t
exec nginx -g 'daemon off;'
