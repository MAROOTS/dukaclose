#!/usr/bin/env bash
set -euo pipefail
cmd="${SSH_ORIGINAL_COMMAND:-}"
if [[ "$cmd" =~ ^deploy\ ([0-9a-f]{40})$ ]]; then
  exec /opt/duka/deploy.sh "${BASH_REMATCH[1]}"
elif [ "$cmd" = "rollback" ]; then
  exec /opt/duka/deploy.sh --rollback
fi
echo "That command is not allowed." >&2
exit 1