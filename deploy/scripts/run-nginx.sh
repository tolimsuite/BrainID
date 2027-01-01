#!/usr/bin/env bash
set -euo pipefail

ulimit -c 0 2>/dev/null || true
umask 022

# Nginx master runs as root and drops workers to www-data. The runtime root filesystem is
# read-only, so the writable nginx state directories are tmpfs mounts prepared here.
install -d -o www-data -g www-data -m 0755 /var/lib/nginx /var/log/nginx
install -d -o root -g root -m 0755 /etc/nginx/conf.d /app/run

/usr/local/bin/wait-for-port.sh 1898 180
/usr/local/bin/wait-for-port.sh 1989 180
/usr/local/bin/wait-for-port.sh 1988 180
/usr/local/bin/wait-for-port.sh 1990 180

: "${BRAINID_UC_DOMAIN:?BRAINID_UC_DOMAIN is required}"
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

envsubst '${BRAINID_UC_DOMAIN} ${BRAINID_MGT_DOMAIN} ${BRAINID_OPENAPI_DOMAIN} ${BRAINID_AUTH_DOMAIN} ${BRAINID_HTTPS_REDIRECT_PORT}' \
  < "${template}" > /etc/nginx/conf.d/default.conf
nginx -t
exec nginx -g 'daemon off;'
