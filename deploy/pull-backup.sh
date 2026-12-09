#!/usr/bin/env bash
# Run this on your computer. Pulls one dump off the server and keeps it here.
# Needs ~/.config/duka-backup.env (see BACKUP.md) and Docker, so the file can be checked.
set -euo pipefail

ENV_FILE="${DUKA_BACKUP_ENV:-$HOME/.config/duka-backup.env}"
if [ -f "$ENV_FILE" ]; then
  set -a
  # shellcheck disable=SC1090
  . "$ENV_FILE"
  set +a
fi

: "${DUKA_SSH:?Set DUKA_SSH (deploy@your-server) in $ENV_FILE}"
: "${DUKA_SSH_KEY:?Set DUKA_SSH_KEY in $ENV_FILE}"
DUKA_BACKUP_DIR="${DUKA_BACKUP_DIR:-$HOME/duka-backups}"
DUKA_KEEP="${DUKA_KEEP:-30}"

[ -f "$DUKA_SSH_KEY" ] || { echo "No key at $DUKA_SSH_KEY" >&2; exit 1; }
command -v docker >/dev/null || { echo "Docker is needed to check the dump." >&2; exit 1; }

umask 077
mkdir -p "$DUKA_BACKUP_DIR"
chmod 700 "$DUKA_BACKUP_DIR"

stamp="$(date -u +%Y%m%dT%H%M%SZ)"
partial="$DUKA_BACKUP_DIR/.partial-${stamp}.dump"
final="$DUKA_BACKUP_DIR/duka-${stamp}.dump"

rm -f "$partial"
if ! ssh -i "$DUKA_SSH_KEY" \
    -o BatchMode=yes \
    -o IdentitiesOnly=yes \
    -o ClearAllForwardings=yes \
    -o ConnectTimeout=20 \
    "$DUKA_SSH" stream > "$partial"; then
  rm -f "$partial"
  echo "The server did not send a dump." >&2
  exit 1
fi

if [ ! -s "$partial" ]; then
  rm -f "$partial"
  echo "The server sent an empty file." >&2
  exit 1
fi

# A cut-off download fails this. The partial is then deleted, and last night's file stays.
if ! docker run --rm --entrypoint pg_restore \
    -v "$partial:/dump:ro" postgres:16 -l /dump >/dev/null; then
  rm -f "$partial"
  echo "The download is not a readable dump. It was not kept." >&2
  exit 1
fi

mv "$partial" "$final"
chmod 600 "$final"

shopt -s nullglob
old=("$DUKA_BACKUP_DIR"/duka-20*.dump)
shopt -u nullglob
if [ "${#old[@]}" -gt "$DUKA_KEEP" ]; then
  printf '%s\n' "${old[@]}" | sort | head -n "$((${#old[@]} - DUKA_KEEP))" | while read -r old_file; do
    rm -f "$old_file"
  done || true
fi

echo "Kept $final"
