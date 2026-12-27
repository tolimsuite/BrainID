
ARG NODE_IMAGE=node:24-alpine
ARG BUN_IMAGE=oven/bun:1.5.0-alpine
ARG RUST_IMAGE=rust:1.95-bookworm
ARG RUNTIME_IMAGE=debian:bookworm-slim

FROM --platform=$BUILDPLATFORM ${BUN_IMAGE} AS bun

FROM --platform=$BUILDPLATFORM ${NODE_IMAGE} AS web
COPY --from=bun /usr/local/bin/bun /usr/local/bin/bun
WORKDIR /src/web
COPY web/ ./
RUN bun install --frozen-lockfile \
 && bun run --filter @brainid/uc build \
 && bun run --filter @brainid/mgt build \
 && bun run --filter @brainid/auth build

FROM --platform=$BUILDPLATFORM ${RUST_IMAGE} AS backend
ARG TARGETARCH
WORKDIR /src
RUN set -eux; \
    host="$(rustc -vV | sed -n 's/^host: //p')"; \
    case "${TARGETARCH}" in \
      amd64) target="x86_64-unknown-linux-gnu" ;; \
      arm64) target="aarch64-unknown-linux-gnu" ;; \
      *) echo "unsupported target architecture: ${TARGETARCH}" >&2; exit 1 ;; \
    esac; \
    echo "${target}" > /tmp/rust-target; \
    if [ "${target}" != "${host}" ]; then \
      if [ "${host}" = "x86_64-unknown-linux-gnu" ] && [ "${target}" = "aarch64-unknown-linux-gnu" ]; then \
        cross_packages="gcc-aarch64-linux-gnu libc6-dev-arm64-cross"; \
      elif [ "${host}" = "aarch64-unknown-linux-gnu" ] && [ "${target}" = "x86_64-unknown-linux-gnu" ]; then \
        cross_packages="gcc-x86-64-linux-gnu libc6-dev-amd64-cross"; \
      else \
        echo "unsupported cross build: ${host} -> ${target}" >&2; exit 1; \
      fi; \
      apt-get update; \
      apt-get install -y --no-install-recommends ${cross_packages}; \
      rm -rf /var/lib/apt/lists/*; \
      rustup target add "${target}"; \
    fi
COPY Cargo.toml Cargo.lock ./
COPY vendor/ ./vendor/
COPY apps/ ./apps/
COPY crates/ ./crates/
COPY migrations/ ./migrations/
COPY tools/ ./tools/
RUN --mount=type=cache,target=/usr/local/cargo/registry \
    set -eux; \
    target="$(cat /tmp/rust-target)"; \
    host="$(rustc -vV | sed -n 's/^host: //p')"; \
    if [ "${host}" = "x86_64-unknown-linux-gnu" ] && [ "${target}" = "aarch64-unknown-linux-gnu" ]; then \
      export CARGO_TARGET_AARCH64_UNKNOWN_LINUX_GNU_LINKER=aarch64-linux-gnu-gcc; \
      export CC_aarch64_unknown_linux_gnu=aarch64-linux-gnu-gcc; \
      export AR_aarch64_unknown_linux_gnu=aarch64-linux-gnu-ar; \
    fi; \
    if [ "${host}" = "aarch64-unknown-linux-gnu" ] && [ "${target}" = "x86_64-unknown-linux-gnu" ]; then \
      export CARGO_TARGET_X86_64_UNKNOWN_LINUX_GNU_LINKER=x86_64-linux-gnu-gcc; \
      export CC_x86_64_unknown_linux_gnu=x86_64-linux-gnu-gcc; \
      export AR_x86_64_unknown_linux_gnu=x86_64-linux-gnu-ar; \
    fi; \
    cargo build --locked --release --target "${target}" \
      -p brainid-auth -p brainid-uc -p brainid-mgt -p brainid-open-api; \
    mkdir -p /out/bin; \
    for bin in brainid-auth brainid-uc brainid-mgt brainid-open-api; do \
      cp "target/${target}/release/${bin}" "/out/bin/${bin}"; \
    done

FROM ${RUNTIME_IMAGE} AS runtime
ARG BRAINID_VERSION
ENV TZ=Asia/Shanghai
RUN set -eux; \
    export DEBIAN_FRONTEND=noninteractive; \
    apt-get update; \
    apt-get install -y --no-install-recommends nginx gettext-base curl supervisor ca-certificates tzdata libgcc-s1; \
    rm -rf /var/lib/apt/lists/* /etc/nginx/sites-enabled/default /etc/supervisor/conf.d/*; \
    mkdir -p /app/bin /app/frontends/auth /app/frontends/uc /app/frontends/mgt \
      /app/logs/auth /app/logs/mgt /app/logs/uc /app/logs/open-api /app/run/nginx \
      /data /etc/nginx/templates; \
    sed -i -E '/^[[:space:]]*user[[:space:]]+www-data;/d; s|^[[:space:]]*pid[[:space:]]+[^;]*;|pid /app/run/nginx.pid;|' /etc/nginx/nginx.conf; \
    groupadd --gid 10001 brainid; \
    useradd --uid 10001 --gid brainid --home-dir /data --no-create-home --shell /usr/sbin/nologin brainid; \
    chown -R brainid:brainid /app /data /var/lib/nginx /var/log/nginx /etc/nginx/conf.d /etc/nginx/templates
WORKDIR /app
COPY --chown=10001:10001 config/default.toml /app/config/default.toml
RUN chmod 755 /app/config && chmod 644 /app/config/default.toml
ENV BRAINID_CONFIG_FILE=/app/config/default.toml
COPY deploy/supervisord.conf /etc/supervisor/supervisord.conf
COPY --chmod=755 deploy/scripts/ /usr/local/bin/
COPY deploy/nginx/ /etc/nginx/templates/
EXPOSE 8080 8443
HEALTHCHECK --interval=15s --timeout=5s --start-period=180s --retries=5 \
  CMD ["/usr/local/bin/healthcheck.sh"]
USER brainid
CMD ["/usr/bin/supervisord", "-c", "/etc/supervisor/supervisord.conf", "-n"]

FROM runtime AS image
ARG BRAINID_VERSION
LABEL org.opencontainers.image.version="${BRAINID_VERSION}"
COPY --from=web --chown=10001:10001 /src/web/apps/auth/dist/ /app/frontends/auth/
COPY --from=web --chown=10001:10001 /src/web/apps/uc/dist/ /app/frontends/uc/
COPY --from=web --chown=10001:10001 /src/web/apps/mgt/dist/ /app/frontends/mgt/
COPY --from=backend --chown=10001:10001 /out/bin/ /app/bin/
