#!/usr/bin/env bash
# Usage: deploy.sh <40-character git commit>     deploy.sh --rollback
set -euo pipefail
cd "$(dirname "$0")"

exec 9>.deploy.lock
flock -n 9 || { echo "Another deploy is running." >&2; exit 1; }

current="$(cat .current_tag 2>/dev/null || echo none)"
case "${1:-}" in
  --rollback)
    target="$(cat .previous_tag 2>/dev/null || true)"
    [ -n "$target" ] || { echo "There is no earlier version to roll back to." >&2; exit 1; }
    ;;
  *) target="${1:-}" ;;
esac
[[ "$target" =~ ^[0-9a-f]{40}$ ]] || { echo "usage: deploy.sh <40-character git commit> | --rollback" >&2; exit 2; }

compose() { DUKA_TAG="$1" docker compose -f docker-compose.prod.yml --env-file .env "${@:2}"; }

wait_healthy() {
  local id status
  for _ in $(seq 1 90); do
    id="$(compose "$1" ps -q api || true)"
    if [ -n "$id" ]; then
      status="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' "$id" 2>/dev/null || echo none)"
      [ "$status" = "healthy" ] && return 0
    fi
    sleep 2
  done
  return 1
}

echo "Deploying $target (running now: $current)"

# A dump that fails here stops the deploy. There would be nothing to put back.
if [ -f ./backup.sh ]; then bash ./backup.sh pre-deploy; fi

compose "$target" pull api web
compose "$target" up -d --remove-orphans

if wait_healthy "$target" && ./smoke.sh; then
  if [ "$current" != none ] && [ "$current" != "$target" ]; then echo "$current" > .previous_tag; fi
  echo "$target" > .current_tag
  docker image prune -f >/dev/null
  echo "Deployed $target."
else
  echo "The new version did not come up healthy." >&2
  if [ "$current" != none ] && [ "$current" != "$target" ]; then
    echo "Rolling back to $current ..." >&2
    compose "$current" up -d --remove-orphans
    wait_healthy "$current" && echo "Rolled back to $current." >&2 || echo "ROLLBACK ALSO FAILED. Look at: ./dc.sh logs api" >&2
  fi
  exit 1
fi
