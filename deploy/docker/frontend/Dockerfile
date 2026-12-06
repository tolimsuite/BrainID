# syntax=docker/dockerfile:1.7

FROM node:24-bookworm-slim AS builder

WORKDIR /workspace

COPY assets ./assets
COPY brainid-web ./brainid-web

WORKDIR /workspace/brainid-web

RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund

RUN npm run build --workspace=@brainid/api-client

ARG VITE_UC_URL
ARG VITE_OAUTH_LOGIN_URL
ARG VITE_MGPT_URL
ARG VITE_ALLOWED_REDIRECT_ORIGINS

ENV NODE_OPTIONS=--max-old-space-size=4096

RUN npm run build --workspace=@brainid/oauth \
    && npm run build --workspace=@brainid/mgpt \
    && npm run build --workspace=@brainid/uc

FROM nginx:1.29-alpine AS runtime

COPY deploy/docker/frontend/nginx.conf /etc/nginx/conf.d/default.conf
COPY deploy/docker/frontend/locations.conf /etc/nginx/snippets/brainid-locations.conf

COPY --from=builder /workspace/brainid-web/apps/oauth/dist /usr/share/nginx/html/oauth
COPY --from=builder /workspace/brainid-web/apps/mgpt/dist /usr/share/nginx/html/mgpt
COPY --from=builder /workspace/brainid-web/apps/uc/dist /usr/share/nginx/html/uc

EXPOSE 80 81 82