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

if [[ "${BRAINID_HTTP_ONLY:-false}" == "true" ]]; then
  template=/etc/nginx/templates/http.conf.template
elif [[ -s /etc/nginx/certs/fullchain.pem && -s /etc/nginx/certs/privkey.pem ]]; then
  template=/etc/nginx/templates/tls.conf.template
else
  echo "TLS certificates are required under /etc/nginx/certs (fullchain.pem, privkey.pem); set BRAINID_HTTP_ONLY=true only behind an external TLS terminator" >&2
  exit 1
fi

envsubst '${BRAINID_PORTAL_DOMAIN} ${BRAINID_MGT_DOMAIN} ${BRAINID_OPENAPI_DOMAIN} ${BRAINID_AUTH_DOMAIN}' \
  < "${template}" > /etc/nginx/conf.d/default.conf
nginx -t
exec nginx -g 'daemon off;'
