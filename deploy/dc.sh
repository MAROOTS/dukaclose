#!/usr/bin/env bash
# Usage: ./dc.sh ps | logs -f api | exec db psql ...   (always the version currently deployed)
set -euo pipefail
cd "$(dirname "$0")"
export DUKA_TAG="${DUKA_TAG:-$(cat .current_tag 2>/dev/null || true)}"
[ -n "$DUKA_TAG" ] || { echo "Nothing is deployed yet (.current_tag is empty)." >&2; exit 1; }
exec docker compose -f docker-compose.prod.yml --env-file "${DUKA_ENV_FILE:-.env}" "$@"