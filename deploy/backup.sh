#!/usr/bin/env bash
# A dump of duka_close, from the server.
#
#   ./backup.sh pre-deploy     before a deploy. A failure stops the deploy.
#   ./backup.sh nightly        the copy that stays on this machine (seven of them)
#   ./backup.sh pre-restore    one more copy, taken just before a restore replaces the database
#   ./backup.sh stream         the same dump, written to stdout, for the computer at home
#
# stream is the off-server copy. The files under backups/ die with this disk.
set -euo pipefail
cd "$(dirname "$0")"

mode="${1:-}"
case "$mode" in
  pre-deploy|nightly|pre-restore|stream) ;;
  *) echo "usage: backup.sh pre-deploy|nightly|pre-restore|stream" >&2; exit 2 ;;
esac

compose() { docker compose -f docker-compose.prod.yml --env-file "${DUKA_ENV_FILE:-.env}" "$@"; }

umask 077
mkdir -p backups
chmod 700 backups
exec 8>>backups/.lock
flock -w 300 8 || { echo "Another backup is still running." >&2; exit 1; }

[ -n "$(compose ps -q db)" ] || { echo "The database container is not running." >&2; exit 1; }

verify() {
  local base
  base="$(basename "$1")"
  compose cp "$(readlink -f "$1")" "db:/tmp/$base" || return 1
  if ! compose exec -T db pg_restore -l "/tmp/$base" >/dev/null; then
    compose exec -T db rm -f "/tmp/$base" || true
    return 1
  fi
  compose exec -T db rm -f "/tmp/$base" || true
}

write_dump() {
  if ! compose exec -T db pg_dump -U postgres -d duka_close -Fc --serializable-deferrable --lock-wait-timeout=60000 > "$1"; then
    rm -f "$1"
    return 1
  fi
  if ! verify "$1"; then
    rm -f "$1"
    echo "The dump could not be read back. It was not kept." >&2
    return 1
  fi
}

stamp="$(date -u +%Y%m%dT%H%M%SZ)"
if [ "$mode" = "pre-restore" ]; then
  final="backups/duka-pre-restore-${stamp}.dump"
else
  final="backups/duka-${stamp}.dump"
fi

if [ "$mode" = "stream" ]; then
  partial="$(mktemp backups/.stream.XXXXXX)"
  write_dump "$partial"
  cat "$partial"
  rm -f "$partial"
  echo "Streamed a dump at $stamp." >&2
  exit 0
fi

partial="${final}.partial"
write_dump "$partial"
mv "$partial" "$final"
chmod 600 "$final"

if [ "$mode" != "pre-restore" ]; then
  find backups -maxdepth 1 -name 'duka-20*.dump' | sort | head -n -7 | while read -r old; do
    rm -f "$old"
  done
fi

echo "Wrote $final ($(wc -c < "$final" | tr -d ' ') bytes)."
