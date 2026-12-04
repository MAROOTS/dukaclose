#!/usr/bin/env bash
# Usage (as an admin):  sudo ./server-prepare.sh "<ci deploy public key>"
# For a server that ALREADY runs other sites. It adds only what Duka Close needs and changes nothing else.
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Run with sudo." >&2; exit 1; }
DEPLOY_KEY="${1:?the CI deploy public key (one line from the .pub file) is missing}"
EDGE_NETWORK="${DUKA_EDGE_NETWORK:-edge}"

command -v docker >/dev/null || { echo "Docker is not installed on this server." >&2; exit 1; }
docker compose version >/dev/null

# a user that can run exactly one thing over SSH: the deploy script
id deploy >/dev/null 2>&1 || adduser --disabled-password --gecos "" deploy
usermod -aG docker deploy
install -d -m 700 -o deploy -g deploy /home/deploy/.ssh
echo "command=\"/opt/duka/deploy-entry.sh\",no-port-forwarding,no-agent-forwarding,no-X11-forwarding,no-pty $DEPLOY_KEY" > /home/deploy/.ssh/authorized_keys
chown deploy:deploy /home/deploy/.ssh/authorized_keys
chmod 600 /home/deploy/.ssh/authorized_keys

# where our files and our (secret-free) access log live
install -d -m 750 -o deploy -g deploy /opt/duka
install -d -m 755 /var/log/duka/caddy

# the shared network the front Caddy will use to reach us. Harmless if it already exists.
if ! docker network inspect "$EDGE_NETWORK" >/dev/null 2>&1; then
  docker network create "$EDGE_NETWORK"
  echo "Created Docker network '$EDGE_NETWORK'."
else
  echo "Docker network '$EDGE_NETWORK' already exists. Using it."
fi

echo
echo "Done. This script did NOT touch: SSH settings, the firewall, the Docker daemon, the clock, swap, reboots,"
echo "your other sites, or any certificate."
if sshd -T 2>/dev/null | grep -qi '^allowusers '; then
  if ! sshd -T | grep -i '^allowusers ' | grep -qw deploy; then
    echo
    echo "NOTE: sshd has an AllowUsers list that does not include 'deploy'. GitHub Actions cannot deploy until you"
    echo "add it yourself:  AllowUsers ... deploy   (then: sudo systemctl reload ssh). I did not change it."
  fi
fi