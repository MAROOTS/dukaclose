# Loaded by the drill and by a real restore. Not run on its own.
# restore_into <container> <dump on the host> <database>
# The database must already exist and be empty. duka_app must already be a role,
# because the dump puts the tables back in that role's name.
# Every step returns on failure. Callers invoke this from `if`, where set -e does not apply.

restore_into() {
  local container="$1" dump="$2" database="$3"
  local dir
  dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

  [ -f "$dump" ] || { echo "No dump at $dump" >&2; return 1; }
  [ -s "$dump" ] || { echo "The dump is empty: $dump" >&2; return 1; }

  docker cp "$dump" "$container:/tmp/duka-restore.dump" || return 1
  docker cp "$dir/restore-prepare.sql" "$container:/tmp/duka-restore-prepare.sql" || return 1
  docker cp "$dir/restore-enable.sql" "$container:/tmp/duka-restore-enable.sql" || return 1
  docker cp "$dir/books-check.sql" "$container:/tmp/duka-books-check.sql" || return 1

  docker exec "$container" pg_restore -l /tmp/duka-restore.dump >/dev/null || return 1

  docker exec "$container" psql -v ON_ERROR_STOP=1 -U postgres -d "$database" \
    -c "DROP SCHEMA IF EXISTS public CASCADE;" || return 1

  docker exec "$container" pg_restore --schema-only --exit-on-error \
    -U postgres -d "$database" /tmp/duka-restore.dump || return 1

  docker exec "$container" psql -v ON_ERROR_STOP=1 -U postgres -d "$database" \
    -f /tmp/duka-restore-prepare.sql || return 1

  docker exec "$container" pg_restore --data-only --single-transaction --exit-on-error \
    -U postgres -d "$database" /tmp/duka-restore.dump || return 1

  docker exec "$container" psql -v ON_ERROR_STOP=1 -U postgres -d "$database" \
    -f /tmp/duka-restore-enable.sql || return 1

  docker exec "$container" psql -v ON_ERROR_STOP=1 -U postgres -d "$database" \
    -f /tmp/duka-books-check.sql || return 1

  docker exec "$container" rm -f \
    /tmp/duka-restore.dump /tmp/duka-restore-prepare.sql \
    /tmp/duka-restore-enable.sql /tmp/duka-books-check.sql || true
}
