# syntax=docker/dockerfile:1.7

FROM node:24-bookworm-slim AS builder

WORKDIR /workspace

COPY assets ./assets
COPY brainid-web ./brainid-web

WORKDIR /workspace/brainid-web

RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund

RUN npm run build --workspace=@brainid/api-client

ARG VITE_PORTAL_URL
ARG VITE_SSO_LOGIN_URL
ARG VITE_MGPT_URL
ARG VITE_ALLOWED_REDIRECT_ORIGINS

ENV NODE_OPTIONS=--max-old-space-size=4096

RUN npm run build --workspace=@brainid/sso \
    && npm run build --workspace=@brainid/mgpt \
    && npm run build --workspace=@brainid/portal

FROM nginx:1.29-alpine AS runtime

COPY deploy/docker/frontend/nginx.conf /etc/nginx/conf.d/default.conf
COPY deploy/docker/frontend/locations.conf /etc/nginx/snippets/brainid-locations.conf

COPY --from=builder /workspace/brainid-web/apps/sso/dist /usr/share/nginx/html/sso
COPY --from=builder /workspace/brainid-web/apps/mgpt/dist /usr/share/nginx/html/mgpt
COPY --from=builder /workspace/brainid-web/apps/portal/dist /usr/share/nginx/html/portal

EXPOSE 80 81 82