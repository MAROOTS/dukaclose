#!/usr/bin/env bash
# Rebuild a dump in a throwaway Postgres and re-check the books.
# The container is not published on a port, and it is removed at the end, pass or fail.
#
#   ./restore-drill.sh                     newest dump in $DUKA_BACKUP_DIR, else ./backups
#   ./restore-drill.sh /path/to/file.dump
set -euo pipefail
cd "$(dirname "$0")"
# shellcheck source=restore-lib.sh
source ./restore-lib.sh

ENV_FILE="${DUKA_BACKUP_ENV:-$HOME/.config/duka-backup.env}"
if [ -f "$ENV_FILE" ]; then
  set -a
  # shellcheck disable=SC1090
  . "$ENV_FILE"
  set +a
fi

abspath() {
  if [ -d "$1" ]; then
    (cd "$1" && pwd)
  else
    printf '%s/%s\n' "$(cd "$(dirname "$1")" && pwd)" "$(basename "$1")"
  fi
}

dump="${1:-}"
if [ -z "$dump" ]; then
  dir="${DUKA_BACKUP_DIR:-}"
  if [ -z "$dir" ] && [ -d /opt/duka/backups ]; then dir=/opt/duka/backups; fi
  if [ -z "$dir" ] && [ -d ./backups ]; then dir=./backups; fi
  [ -n "$dir" ] || { echo "usage: restore-drill.sh <dump>" >&2; exit 2; }
  dump="$(find "$dir" -maxdepth 1 -name 'duka-20*.dump' | sort | tail -n 1)"
  [ -n "$dump" ] || { echo "No dumps in $dir" >&2; exit 1; }
fi

[ -f "$dump" ] || { echo "No dump at $dump" >&2; exit 1; }
command -v docker >/dev/null || { echo "Docker is required." >&2; exit 1; }

name="duka-drill-$$"
cleanup() { docker rm -f -v "$name" >/dev/null 2>&1 || true; }
trap cleanup EXIT

docker run -d --name "$name" \
  -e POSTGRES_HOST_AUTH_METHOD=trust \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=unused \
  postgres:16 >/dev/null

ready=0
for _ in $(seq 1 40); do
  if docker exec "$name" pg_isready -U postgres -q; then ready=1; break; fi
  sleep 0.5
done
[ "$ready" = 1 ] || { echo "The scratch database did not start." >&2; exit 1; }

docker exec "$name" psql -v ON_ERROR_STOP=1 -U postgres -d postgres \
  -c "CREATE ROLE duka_app LOGIN;" \
  -c "CREATE DATABASE duka_close OWNER duka_app;"

echo "Restoring $(basename "$dump") into a scratch database."
restore_into "$name" "$(abspath "$dump")" duka_close
echo "Scratch database removed. The dump was not changed."
