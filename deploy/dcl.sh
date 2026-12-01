#!/usr/bin/env bash
cd "$(dirname "$0")"
exec docker compose -f docker-compose.prod.yml -f docker-compose.local.yml --env-file .env.local "$@"
