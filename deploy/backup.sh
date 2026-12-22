#!/usr/bin/env bash
# Backs up the Duka Close database to /var/backups/duka on this server and keeps 14 days.
#
#   ./backup.sh              nightly, from /etc/cron.d/duka-backup
#   ./backup.sh pre-deploy   from deploy.sh, which stops the deploy if this fails
#
# These copies are on the same machine as the database: they cover a mistake or a bad deploy, not the
# loss of the server. Until a copy is sent elsewhere every night, download one regularly.
set -euo pipefail
umask 077

mode="${1:-nightly}"
case "$mode" in nightly|pre-deploy) ;; *) echo "usage: backup.sh [pre-deploy]" >&2; exit 2 ;; esac

container="${DUKA_DB_CONTAINER:-duka-db-1}"
db_user="${DUKA_BACKUP_DB_USER:-postgres}"
database=duka_close
dir="${DUKA_BACKUP_DIR:-/var/backups/duka}"
keep_days=14

fail() { echo "BACKUP FAILED: $*" >&2; exit 1; }

[ -d "$dir" ] && [ -w "$dir" ] || fail "$dir is missing or this user cannot write to it."
cd "$dir"   # find needs a folder this user may enter; sudo from /root would leave us in one it may not
exec 8>"$dir/.lock"
flock -w 120 8 || fail "another backup is still running."

name="duka_close_$(date -u +%Y%m%dT%H%M%SZ).dump"
part="$dir/.$name.part"
trap 'rm -f -- "$part"' EXIT

echo "== $(date -u +%FT%TZ) $mode"
docker exec "$container" pg_dump -U "$db_user" -Fc "$database" > "$part" || fail "pg_dump did not finish."

# It must be readable, and it must really hold our tables
listing="$(docker exec -i "$container" pg_restore -l < "$part")" || fail "the dump cannot be read back."
for table in businesses users items sales; do
  grep -qE "TABLE DATA public $table " <<<"$listing" || fail "the dump has no '$table' table."
done
mv -- "$part" "$dir/$name"

# Only after a good run, so a broken backup never eats the older good ones
find "$dir" -maxdepth 1 -type f -name 'duka_close_*.dump' -mtime "+$keep_days" -delete

echo "BACKUP OK: $dir/$name ($(stat -c %s "$dir/$name") bytes)"
