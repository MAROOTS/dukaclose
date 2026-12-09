#!/usr/bin/env bash
# Forced command for the key that lives on your computer.
# It can pull one dump. It cannot deploy, and it cannot open a shell.
set -euo pipefail
if [ "${SSH_ORIGINAL_COMMAND:-}" != "stream" ]; then
  echo "That command is not allowed." >&2
  exit 1
fi
exec /opt/duka/backup.sh stream
