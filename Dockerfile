# syntax=docker/dockerfile:1.7

FROM --platform=$BUILDPLATFORM oven/bun:1.5.0-alpine AS bun

FROM --platform=$BUILDPLATFORM node:25-alpine AS web
COPY --from=bun /usr/local/bin/bun /usr/local/bin/bun
WORKDIR /src/brainid-web
COPY brainid-web ./
RUN bun install --frozen-lockfile \
 && bun run --filter @brainid/uc build \
 && bun run --filter @brainid/mgt build \
 && bun run --filter @brainid/auth build

FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jdk-noble AS backend
WORKDIR /src
ARG BRAINID_VERSION
COPY . .
COPY --from=web /src/brainid-web/apps/uc/dist/ brainid-uc/src/main/resources/fe/
COPY --from=web /src/brainid-web/apps/mgt/dist/ brainid-mgt/src/main/resources/fe/
COPY --from=web /src/brainid-web/apps/auth/dist/ brainid-auth/src/main/resources/fe/
RUN set -eux; \
    version="${BRAINID_VERSION:-$(tr -d '[:space:]' < VERSIONS)}"; \
    test -n "$version"; \
    ./gradlew --no-daemon \
      :brainid-uc:bootJar \
      :brainid-mgt:bootJar \
      :brainid-open-api:bootJar \
      :brainid-auth:bootJar \
 && mkdir -p /out/apps /out/libs /out/lib-store \
 && for app in uc mgt open-api auth; do \
      cp "brainid-${app}/build/libs/brainid-${app}-${version}.jar" "/out/${app}-boot.jar"; \
      java -Djarmode=tools -jar "/out/${app}-boot.jar" extract --layers --destination "/out/extract/${app}"; \
      cp "/out/extract/${app}/application/"*.jar "/out/apps/${app}.jar"; \
      mkdir -p "/out/libs/${app}"; \
      for jar in "/out/extract/${app}/dependencies/lib/"*.jar "/out/extract/${app}/application/lib/"*.jar; do \
        [ -e "$jar" ] || continue; \
        name="$(basename "$jar")"; \
        if [ -e "/out/lib-store/${name}" ] && ! cmp -s "$jar" "/out/lib-store/${name}"; then \
          echo "dependency conflict: ${name} differs for ${app}" >&2; exit 1; \
        fi; \
        cp -n "$jar" "/out/lib-store/${name}"; \
        ln -sfn "../../lib-store/${name}" "/out/libs/${app}/${name}"; \
      done; \
    done \
 && rm -rf /out/extract /out/*-boot.jar

FROM eclipse-temurin:25-jre-noble
ENV TZ=Asia/Shanghai
RUN apt-get update \
 && apt-get install -y --no-install-recommends nginx gettext-base curl supervisor \
 && rm -rf /var/lib/apt/lists/* /etc/nginx/sites-enabled/default /etc/supervisor/conf.d/* \
 && mkdir -p /app/apps /app/libs /app/logs/mgt /app/logs/uc /app/logs/open-api /app/logs/auth /app/run/nginx /data /etc/nginx/templates \
 && sed -i '/^user www-data;/d; s|pid /run/nginx.pid;|pid /app/run/nginx.pid;|' /etc/nginx/nginx.conf \
 && groupadd --gid 10001 brainid \
 && useradd --uid 10001 --gid brainid --home-dir /data --no-create-home --shell /usr/sbin/nologin brainid \
 && chown -R brainid:brainid /app /data /var/lib/nginx /var/log/nginx /etc/nginx/conf.d
WORKDIR /app
COPY --from=backend /out/apps/ /app/apps/
COPY --from=backend /out/lib-store/ /app/lib-store/
COPY --from=backend /out/libs/ /app/libs/
COPY deploy/supervisord.conf /etc/supervisor/supervisord.conf
COPY --chmod=755 deploy/scripts/ /usr/local/bin/
COPY deploy/nginx/ /etc/nginx/templates/
EXPOSE 8080 8443
HEALTHCHECK --interval=15s --timeout=5s --start-period=180s --retries=5 \
  CMD ["/usr/local/bin/healthcheck.sh"]
USER brainid
CMD ["/usr/bin/supervisord", "-c", "/etc/supervisor/supervisord.conf", "-n"]
