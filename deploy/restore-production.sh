#!/usr/bin/env bash
# Replace the live database with a dump. Refuses to run unless you pass the flag.
#
#   ./restore-production.sh --replace-live-database /path/to/duka-XXXX.dump
#
# Stops the api, keeps one dump of whatever is there now, loads the file into a
# second database, re-checks the books, and only then renames it over duka_close.
# The old database is left as duka_close_replaced_<time>. Drop it yourself once
# the shop has been used against the restored copy.
set -euo pipefail
cd "$(dirname "$0")"
# shellcheck source=restore-lib.sh
source ./restore-lib.sh

[ "${1:-}" = "--replace-live-database" ] || {
  echo "Refusing. This replaces the live shop database." >&2
  echo "usage: restore-production.sh --replace-live-database <dump>" >&2
  exit 2
}
dump="${2:-}"
[ -f "$dump" ] || { echo "No dump at ${dump:-<missing>}." >&2; exit 2; }
dump="$(readlink -f "$dump")"

[ -x ./dc.sh ] || { echo "Run this on the server, in /opt/duka." >&2; exit 1; }
[ -x ./backup.sh ] || { echo "backup.sh is not here." >&2; exit 1; }

echo "Stopping the api so nothing is written during the restore."
./dc.sh stop api

# Any failure after this starts the api again, unless the rename has already succeeded.
need_api=1
drop_scratch() {
  docker exec "$cid" psql -U postgres -d postgres -v ON_ERROR_STOP=1 -c \
    "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = 'duka_close_restore' AND pid <> pg_backend_pid();" \
    >/dev/null || true
  docker exec "$cid" psql -U postgres -d postgres -v ON_ERROR_STOP=1 -c \
    "DROP DATABASE IF EXISTS duka_close_restore;" >/dev/null || true
}
finish() {
  local status=$?
  if [ "$status" -ne 0 ] && [ "${need_api:-0}" = 1 ]; then
    echo "Restore failed. The live database was not left renamed. Starting the api again." >&2
    if [ -n "${cid:-}" ]; then drop_scratch; fi
    ./dc.sh start api || true
  fi
}
trap finish EXIT

if ! ./backup.sh pre-restore; then
  echo "Could not dump the current database. Nothing was replaced." >&2
  exit 1
fi

exec 8>>backups/.lock
flock -w 600 8 || { echo "Another backup is still running." >&2; exit 1; }

cid="$(./dc.sh ps -q db)"
[ -n "$cid" ] || { echo "The database container is not running." >&2; exit 1; }

stamp="$(date -u +%Y%m%dT%H%M%SZ)"
replaced="duka_close_replaced_${stamp}"

drop_scratch
docker exec "$cid" psql -U postgres -d postgres -v ON_ERROR_STOP=1 \
  -c "CREATE DATABASE duka_close_restore OWNER duka_app;" \
  || { echo "Could not create the scratch database. The live database was not touched." >&2; exit 1; }

if ! restore_into "$cid" "$dump" duka_close_restore; then
  echo "The dump did not restore, or the books did not balance. The live database was not touched." >&2
  exit 1
fi

docker exec "$cid" psql -U postgres -d postgres -v ON_ERROR_STOP=1 -c \
  "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname IN ('duka_close', 'duka_close_restore') AND pid <> pg_backend_pid();" \
  >/dev/null

docker exec "$cid" psql -U postgres -d postgres -v ON_ERROR_STOP=1 \
  -c "ALTER DATABASE duka_close RENAME TO ${replaced};" \
  || { echo "Could not rename the live database. It should still be duka_close." >&2; exit 1; }

if ! docker exec "$cid" psql -U postgres -d postgres -v ON_ERROR_STOP=1 \
    -c "ALTER DATABASE duka_close_restore RENAME TO duka_close;"; then
  echo "The new database did not take the live name. Putting the old one back." >&2
  if ! docker exec "$cid" psql -U postgres -d postgres -v ON_ERROR_STOP=1 \
      -c "ALTER DATABASE ${replaced} RENAME TO duka_close;"; then
    need_api=0
    echo "COULD NOT PUT THE OLD DATABASE BACK. It is named ${replaced}. The api was NOT started." >&2
    exit 1
  fi
  exit 1
fi

# The live name now points at the restored database. Do not undo that on the way out.
need_api=0
echo "Replaced duka_close. The previous database is ${replaced}."
echo "Drop it once you have used the shop:  DROP DATABASE ${replaced};"
./dc.sh start api || { echo "Start it yourself: ./dc.sh start api" >&2; exit 1; }
./smoke.sh || echo "The api started, but the smoke test failed. The database has already been replaced." >&2
