#!/usr/bin/env bash
# On the server, as the deploy user. 02:15 Nairobi, after the shops have closed.
#   sudo -u deploy ./install-backup-cron.sh
set -euo pipefail
[ "$(id -un)" = "deploy" ] || { echo "Run as the deploy user: sudo -u deploy $0" >&2; exit 1; }
[ -x /opt/duka/backup.sh ] || { echo "/opt/duka/backup.sh is missing or not executable." >&2; exit 1; }
mkdir -p /opt/duka/backups
chmod 700 /opt/duka/backups
line='15 2 * * * /opt/duka/backup.sh nightly >> /opt/duka/backups/backup.log 2>&1'
( crontab -l 2>/dev/null | grep -v '/opt/duka/backup.sh nightly' | grep -v '^CRON_TZ=Africa/Nairobi$' || true
  echo 'CRON_TZ=Africa/Nairobi'
  echo "$line"
) | crontab -
echo "Nightly server copy at 02:15 Africa/Nairobi. The off-server copy is the pull from your computer."
