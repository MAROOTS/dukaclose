#!/usr/bin/env bash
# On the server, as root. A key that can only pull a dump. The deploy key is left as it is.
#   sudo ./install-backup-key.sh "ssh-ed25519 AAAA... comment"
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Run with sudo." >&2; exit 1; }
KEY="${1:?the backup public key, one line, is missing}"
case "$KEY" in
  *$'\n'*) echo "Pass one line, not a file with several keys." >&2; exit 2 ;;
esac
case "$KEY" in
  ssh-ed25519\ *|ssh-rsa\ *|ecdsa-sha2-nistp256\ *) ;;
  *) echo "That does not look like a public key." >&2; exit 2 ;;
esac

auth=/home/deploy/.ssh/authorized_keys
[ -f "$auth" ] || { echo "No $auth. Run server-prepare.sh first." >&2; exit 1; }
line="command=\"/opt/duka/backup-entry.sh\",no-port-forwarding,no-agent-forwarding,no-X11-forwarding,no-pty $KEY"
grep -qxF "$line" "$auth" || echo "$line" >> "$auth"
chown deploy:deploy "$auth"
chmod 600 "$auth"
echo "Backup key installed. It can run 'stream' and nothing else."
