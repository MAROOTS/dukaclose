# syntax=docker/dockerfile:1
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY . .
RUN npm run build

FROM caddy:2-builder AS caddy
# xcaddy downloads a few hundred Go modules. On a flaky connection one can be reset, so retry, and keep the
# downloaded modules in a cache that survives a failed attempt (each retry resumes where the last one stopped).
RUN --mount=type=cache,target=/go/pkg/mod \
    --mount=type=cache,target=/root/.cache/go-build \
    for attempt in 1 2 3 4 5 6; do \
      xcaddy build --with github.com/mholt/caddy-ratelimit && exit 0; \
      echo "xcaddy attempt $attempt failed, retrying in 15s"; sleep 15; \
    done; exit 1

FROM caddy:2-alpine
COPY --from=caddy /usr/bin/caddy /usr/bin/caddy
COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=build /app/dist /srv
