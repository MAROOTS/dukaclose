# syntax=docker/dockerfile:1
# The DigiDuka website: static pages served by Caddy behind the front proxy.
# The build refuses while site.json still has a [PLACEHOLDER], so unfinished legal pages can never be published.
FROM node:22-alpine AS build
WORKDIR /site
COPY . .
RUN node build.mjs --check

FROM caddy:2-alpine
COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=build /site/dist /srv
