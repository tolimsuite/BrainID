
# Base images are pinned by tag and multi-arch digest for reproducible builds. Update the
# digests together with Dependabot's docker updates; see .agents/rules/release.md.
ARG NODE_IMAGE=node:24-alpine@sha256:deb5d6677935319519001805859a80efb24b45a7e9e291f574809f3b938eba6f
ARG BUN_IMAGE=oven/bun:1.5.0-alpine@sha256:7e147893b5d516a55e86dddb9e2613c9ff255533f43d88ae870f5fc86e897645
ARG RUST_IMAGE=rust:1.101.0-bookworm@sha256:2c873f08f668851095c2df73442a1a3097ba696d5a3ad46b05b52b69cf6b2e19
ARG RUNTIME_IMAGE=debian:bookworm-slim@sha256:8fc23199a66929a35c183c2592c022cd5a99f07fd512fc0e1b9cee4b7329fe2c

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
# Keep the container toolchain identical to rust-toolchain.toml and CI. The rust image
# installs this exact toolchain, so rustup resolves it without another download.
COPY rust-toolchain.toml ./
RUN set -eux; \
    rustc --version; \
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
ARG BRAINID_REVISION
ENV TZ=Asia/Shanghai \
    PYTHONDONTWRITEBYTECODE=1
# Runtime layout:
#   - supervisord runs as root only to drop privileges and own the process tree;
#   - nginx runs as www-data (master reads TLS keys while still root) and the four Rust
#     services run as the unprivileged brainid user (UID/GID 10001);
#   - /app/bin, /app/frontends, /app/config, /app/run, /usr/local/bin and the nginx
#     templates are root-owned and read-only to the services; only /data and /app/logs are
#     writable by brainid. apt packages stay unpinned; the base image is digest-pinned and
#     the resulting package list is recorded in the SBOM.
RUN set -eux; \
    export DEBIAN_FRONTEND=noninteractive; \
    apt-get update; \
    apt-get install -y --no-install-recommends nginx gettext-base curl supervisor ca-certificates tzdata libgcc-s1; \
    rm -rf /var/lib/apt/lists/* /etc/nginx/sites-enabled/default /etc/supervisor/conf.d/*; \
    mkdir -p /app/bin /app/frontends/auth /app/frontends/uc /app/frontends/mgt /app/config \
      /app/logs/auth /app/logs/mgt /app/logs/uc /app/logs/open-api /app/run \
      /data /etc/nginx/templates /etc/nginx/conf.d; \
    sed -i -E 's|^[[:space:]]*pid[[:space:]]+[^;]*;|pid /app/run/nginx.pid;|' /etc/nginx/nginx.conf; \
    if grep -qE '^[[:space:]]*user[[:space:]]+' /etc/nginx/nginx.conf; then \
      sed -i -E 's|^[[:space:]]*user[[:space:]]+[^;]*;|user www-data;|' /etc/nginx/nginx.conf; \
    else \
      sed -i '1i user www-data;' /etc/nginx/nginx.conf; \
    fi; \
    groupadd --gid 10001 brainid; \
    useradd --uid 10001 --gid brainid --home-dir /data --no-create-home --shell /usr/sbin/nologin brainid; \
    chown -R root:root /app/bin /app/frontends /app/config /app/run /etc/nginx/templates /etc/nginx/conf.d /usr/local/bin /etc/nginx/nginx.conf; \
    chown -R brainid:brainid /data /app/logs; \
    chmod 0755 /app /app/bin /app/frontends /app/config /app/run; \
    chmod 0750 /data /app/logs /app/logs/auth /app/logs/mgt /app/logs/uc /app/logs/open-api
WORKDIR /app
COPY config/default.toml /app/config/default.toml
RUN chmod 0755 /app/config && chmod 0644 /app/config/default.toml
ENV BRAINID_CONFIG_FILE=/app/config/default.toml
COPY deploy/supervisord.conf /etc/supervisor/supervisord.conf
COPY --chmod=755 deploy/scripts/ /usr/local/bin/
COPY deploy/nginx/ /etc/nginx/templates/
EXPOSE 8080 8443
HEALTHCHECK --interval=15s --timeout=5s --start-period=180s --retries=5 \
  CMD ["/usr/local/bin/healthcheck.sh"]
# Supervisord starts as root only to drop privileges for the four brainid services and to let
# the nginx master read the root-only TLS key; workers and services run as www-data/brainid.
# nosemgrep: dockerfile.security.missing-user.missing-user
CMD ["/usr/bin/supervisord", "-c", "/etc/supervisor/supervisord.conf", "-n"]

FROM runtime AS image
ARG BRAINID_VERSION
ARG BRAINID_REVISION
LABEL org.opencontainers.image.title="BrainID" \
      org.opencontainers.image.version="${BRAINID_VERSION}" \
      org.opencontainers.image.revision="${BRAINID_REVISION}" \
      org.opencontainers.image.source="https://github.com/tolimsuite/BrainID" \
      org.opencontainers.image.licenses="GPL-3.0-or-later"
COPY --from=web /src/web/apps/auth/dist/ /app/frontends/auth/
COPY --from=web /src/web/apps/uc/dist/ /app/frontends/uc/
COPY --from=web /src/web/apps/mgt/dist/ /app/frontends/mgt/
COPY --from=backend /out/bin/ /app/bin/
RUN chown -R root:root /app/frontends /app/bin \
 && chmod -R u=rwX,go=rX /app/frontends \
 && chmod 0755 /app/bin/* \
 && chmod 0644 /app/config/default.toml
