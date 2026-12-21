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

# The website (service `site`) runs on its own tag, kept in .current_site_tag: a commit whose
# website image is missing keeps the site that is running, and the app never waits on the site.
site_tag="$(cat .current_site_tag 2>/dev/null || true)"
compose() { DUKA_TAG="$1" DUKA_SITE_TAG="${site_tag:-$1}" docker compose -f docker-compose.prod.yml --env-file .env "${@:2}"; }

site_answers() {
  local addr
  addr="$(compose "$1" port site 80 2>/dev/null || true)"
  [ -n "$addr" ] || return 1
  for _ in $(seq 1 15); do
    grep -q 'DigiDuka' <<<"$(curl -sS --max-time 5 "http://$addr/" 2>/dev/null)" && return 0
    sleep 1
  done
  return 1
}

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

# Step 31 adds backup.sh. When it exists, a failed backup stops the deploy.
if [ -x ./backup.sh ]; then ./backup.sh pre-deploy; fi

compose "$target" pull api web

previous_site="$site_tag"
if pull_out="$(DUKA_TAG="$target" DUKA_SITE_TAG="$target" docker compose -f docker-compose.prod.yml --env-file .env pull -q site 2>&1)"; then
  site_tag="$target"
else
  echo "warning: no website image for $target; the website stays on ${previous_site:-nothing}." >&2
  tail -n 3 <<<"$pull_out" >&2
fi
services=(db api web)
[ -n "$site_tag" ] && services+=(site)

compose "$target" up -d --remove-orphans "${services[@]}"

if [ -n "$site_tag" ]; then
  if site_answers "$target"; then
    echo "$site_tag" > .current_site_tag
  else
    echo "warning: the website $site_tag does not answer." >&2
    if [ -n "$previous_site" ] && [ "$previous_site" != "$site_tag" ]; then
      site_tag="$previous_site"
      compose "$target" up -d site && echo "warning: the website went back to $site_tag." >&2
    fi
  fi
fi

if wait_healthy "$target" && ./smoke.sh; then
  if [ "$current" != none ] && [ "$current" != "$target" ]; then echo "$current" > .previous_tag; fi
  echo "$target" > .current_tag
  docker image prune -f >/dev/null
  echo "Deployed $target."
else
  echo "The new version did not come up healthy." >&2
  if [ "$current" != none ] && [ "$current" != "$target" ]; then
    echo "Rolling back to $current ..." >&2
    # The website is left as it is: only the app goes back.
    compose "$current" up -d --remove-orphans db api web
    wait_healthy "$current" && echo "Rolled back to $current." >&2 || echo "ROLLBACK ALSO FAILED. Look at: ./dc.sh logs api" >&2
  fi
  exit 1
fi