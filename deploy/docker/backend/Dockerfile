# syntax=docker/dockerfile:1.7

FROM eclipse-temurin:25-jdk AS builder

WORKDIR /workspace

COPY gradle ./gradle
COPY gradlew gradlew.bat settings.gradle build.gradle gradle.properties ./
RUN chmod +x gradlew

COPY api-docs ./api-docs
COPY db ./db
COPY brainid-communal ./brainid-communal
COPY brainid-gateway ./brainid-gateway
COPY brainid-mgpt ./brainid-mgpt
COPY brainid-openapi ./brainid-openapi
COPY brainid-platform ./brainid-platform
COPY brainid-oauth ./brainid-oauth

RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon \
    :brainid-oauth:bootJar \
    :brainid-openapi:bootJar \
    :brainid-mgpt:bootJar \
    :brainid-gateway:bootJar

FROM eclipse-temurin:25-jre AS runtime

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

RUN mkdir -p /app/logs \
    && chown -R 10001:10001 /app

WORKDIR /app

ENV HOME=/app
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Dbrainid.log.dir=/app/logs"

USER 10001:10001

ENTRYPOINT ["java", "-jar", "/app/app.jar"]

FROM runtime AS brainid

COPY --from=builder /workspace/brainid-oauth/build/libs/brainid-boot-*.jar /app/app.jar

EXPOSE 9527

FROM runtime AS openapi

COPY --from=builder /workspace/brainid-openapi/build/libs/brainid-openapi-boot-*.jar /app/app.jar

EXPOSE 9525

FROM runtime AS mgpt

COPY --from=builder /workspace/brainid-mgpt/build/libs/brainid-mgpt-boot-*.jar /app/app.jar

EXPOSE 9526

FROM runtime AS gateway

COPY --from=builder /workspace/brainid-gateway/build/libs/brainid-gateway-boot-*.jar /app/app.jar

EXPOSE 9000