# syntax=docker/dockerfile:1.7

FROM node:24-alpine AS web
WORKDIR /src/brainid-web
COPY brainid-web ./
RUN npm ci \
 && npm run build -w @brainid/portal \
 && npm run build -w @brainid/mgt \
 && npm run build -w @brainid/auth

FROM eclipse-temurin:25-jdk-noble AS backend
WORKDIR /src
ARG BRAINID_VERSION
COPY . .
COPY --from=web /src/brainid-web/apps/portal/dist/ brainid-portal/src/main/resources/fe/
COPY --from=web /src/brainid-web/apps/mgt/dist/ brainid-mgt/src/main/resources/fe/
COPY --from=web /src/brainid-web/apps/auth/dist/ brainid-auth/src/main/resources/fe/
RUN set -eux; \
    version="${BRAINID_VERSION:-$(sed -n "s/^[[:space:]]*version = '\(.*\)'$/\1/p" build.gradle)}"; \
    test -n "$version"; \
    ./gradlew --no-daemon \
      :brainid-portal:bootJar \
      :brainid-mgt:bootJar \
      :brainid-open-api:bootJar \
      :brainid-auth:bootJar \
 && mkdir -p /out \
 && cp "brainid-portal/build/libs/brainid-portal-${version}.jar" /out/portal.jar \
 && cp "brainid-mgt/build/libs/brainid-mgt-${version}.jar" /out/mgt.jar \
 && cp "brainid-open-api/build/libs/brainid-open-api-${version}.jar" /out/open-api.jar \
 && cp "brainid-auth/build/libs/brainid-auth-${version}.jar" /out/auth.jar

FROM eclipse-temurin:25-jre-noble
ENV TZ=Asia/Shanghai
RUN apt-get update \
 && apt-get install -y --no-install-recommends nginx gettext-base curl supervisor \
 && rm -rf /var/lib/apt/lists/* /etc/nginx/sites-enabled/default /etc/supervisor/conf.d/* \
 && mkdir -p /app/apps /app/logs/mgt /app/logs/portal /app/logs/open-api /app/logs/auth /app/run/nginx /data /etc/nginx/templates \
 && sed -i '/^user www-data;/d; s|pid /run/nginx.pid;|pid /app/run/nginx.pid;|' /etc/nginx/nginx.conf \
 && groupadd --gid 10001 brainid \
 && useradd --uid 10001 --gid brainid --home-dir /data --no-create-home --shell /usr/sbin/nologin brainid \
 && chown -R brainid:brainid /app /data /var/lib/nginx /var/log/nginx /etc/nginx/conf.d
WORKDIR /app
COPY --from=backend /out/ /app/apps/
COPY deploy/supervisord.conf /etc/supervisor/supervisord.conf
COPY --chmod=755 deploy/scripts/ /usr/local/bin/
COPY deploy/nginx/ /etc/nginx/templates/
EXPOSE 8080 8443
HEALTHCHECK --interval=15s --timeout=5s --start-period=180s --retries=5 \
  CMD ["/usr/local/bin/healthcheck.sh"]
USER brainid
CMD ["/usr/bin/supervisord", "-c", "/etc/supervisor/supervisord.conf", "-n"]
